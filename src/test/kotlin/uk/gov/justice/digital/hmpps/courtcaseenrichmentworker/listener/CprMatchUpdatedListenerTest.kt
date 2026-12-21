package uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.listener

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.doAnswer
import org.mockito.Mockito.doReturn
import org.mockito.Mockito.inOrder
import org.mockito.Mockito.mock
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.verifyNoMoreInteractions
import org.mockito.Mockito.`when`
import org.slf4j.LoggerFactory
import org.slf4j.MDC
import reactor.core.publisher.Mono
import tools.jackson.core.JacksonException
import tools.jackson.module.kotlin.jacksonObjectMapper
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.config.ENRICHMENT_SOURCE
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.model.EnrichmentResult
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.model.EnrichmentSourceType
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.model.EnrichmentStatus
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.restclient.CourtCaseServiceClient
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.restclient.model.courtcase.toPersistenceRequest
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.service.DefendantEnrichmentProcessor
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.service.DefendantEnrichmentService
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.service.TelemetryService
import java.time.Instant

class CprMatchUpdatedListenerTest {
  private val jsonMapper = jacksonObjectMapper()
  private val telemetryService = mock(TelemetryService::class.java)
  private val processor = mock(DefendantEnrichmentProcessor::class.java)
  private val listener = CprMatchUpdatedListener(jsonMapper, telemetryService, processor)
  private val logger = LoggerFactory.getLogger(CprMatchUpdatedListener.Companion::class.java) as Logger
  private val appender = ListAppender<ILoggingEvent>()

  @BeforeEach
  fun captureLogs() {
    appender.start()
    logger.addAppender(appender)
  }

  @AfterEach
  fun stopCapturingLogs() {
    logger.detachAppender(appender)
    appender.stop()
  }

  @Test
  fun `deserializes the SNS envelope and all event fields`() {
    val message = notification(
      """
      {
        "eventType": "core-person-record.match.updated",
        "version": 1,
        "occurredAt": "2026-12-17T08:41:15.388002869Z",
        "description": "A person record match has changed",
        "personReference": {
          "identifiers": [
            {"type": "prisonNumber", "value": "A1234BC", "additionalField": true},
            {"type": "CRN", "value": "X123456"}
          ],
          "additionalField": true
        },
        "additionalField": true
      }
      """.trimIndent(),
    )

    assertEquals(
      CprMatchUpdatedEvent(
        eventType = "core-person-record.match.updated",
        version = 1,
        occurredAt = Instant.parse("2026-12-17T08:41:15.388002869Z"),
        description = "A person record match has changed",
        personReference = PersonReference(
          listOf(PersonIdentifier("prisonNumber", "A1234BC"), PersonIdentifier("CRN", "X123456")),
        ),
      ),
      listener.parseMessage(jsonMapper.readValue(message, SnsNotification::class.java)),
    )
    listener.onMessage(message)
  }

  @Test
  fun `accepts a single identifier and preserves other identifier types`() {
    val singleIdentifier = event("""[{"type":"prisonNumber","value":"A1234BC"}]""")
    val defendantId = event("""[{"type":"defendantId","value":"123"},{"type":"CRN","value":"X123456"}]""")
    val unknownIdentifier = event("""[{"type":"futureType","value":"value"}]""")

    assertEquals(listOf(PersonIdentifier("prisonNumber", "A1234BC")), listener.parseMessage(SnsNotification("message-id", singleIdentifier)).personReference.identifiers)
    assertEquals(listOf(PersonIdentifier("defendantId", "123"), PersonIdentifier("CRN", "X123456")), listener.parseMessage(SnsNotification("message-id", defendantId)).personReference.identifiers)
    assertEquals(listOf(PersonIdentifier("futureType", "value")), listener.parseMessage(SnsNotification("message-id", unknownIdentifier)).personReference.identifiers)
  }

  @Test
  fun `logs relevant and ignored events at info without identifier values`() {
    listOf(
      """[{"type":"defendantId","value":"defendant-secret"},{"type":"CRN","value":"crn-secret"}]""",
      """[{"type":"cId","value":"cid-secret"}]""",
      """[{"type":"defendantId","value":"defendant-secret"},{"type":"cId","value":"cid-secret"}]""",
      """[{"type":"prisonNumber","value":"prison-secret"},{"type":"CRN","value":"crn-secret"}]""",
      "[]",
    ).forEach { listener.onMessage(notification(event(it))) }

    assertEquals(List(5) { Level.INFO }, appender.list.map { it.level })
    assertEquals(
      listOf(
        "Received relevant CPR match-updated event messageId=message-id defendantIds=1 cIds=0",
        "Received relevant CPR match-updated event messageId=message-id defendantIds=0 cIds=1",
        "Received relevant CPR match-updated event messageId=message-id defendantIds=1 cIds=1",
        "Ignoring CPR match-updated event messageId=message-id reason=no supported identifiers",
        "Ignoring CPR match-updated event messageId=message-id reason=no supported identifiers",
      ),
      appender.list.map { it.formattedMessage },
    )
    verify(telemetryService).trackCprMatchUpdated("message-id", listOf("defendant-secret"), emptyList())
    verify(telemetryService).trackCprMatchUpdated("message-id", emptyList(), listOf("cid-secret"))
    verify(telemetryService).trackCprMatchUpdated("message-id", listOf("defendant-secret"), listOf("cid-secret"))
    verify(telemetryService, times(2)).trackCprMatchUpdated("message-id", emptyList(), emptyList())
    verifyNoMoreInteractions(telemetryService)
    verify(processor).process(listOf("defendant-secret"), emptyList(), null)
    verify(processor).process(emptyList(), listOf("cid-secret"), null)
    verify(processor).process(listOf("defendant-secret"), listOf("cid-secret"), null)
    verifyNoMoreInteractions(processor)
  }

  @Test
  fun `passes all matching identifier values to telemetry`() {
    listener.onMessage(
      notification(event("""[{"type":"defendantId","value":"d1"},{"type":"defendantId","value":"d2"},{"type":"cId","value":"c1"},{"type":"cId","value":"c2"},{"type":"CRN","value":"crn"}]""")),
    )

    verify(telemetryService).trackCprMatchUpdated("message-id", listOf("d1", "d2"), listOf("c1", "c2"))
    verifyNoMoreInteractions(telemetryService)
    verify(processor).process(listOf("d1", "d2"), listOf("c1", "c2"), null)
  }

  @Test
  fun `scopes CPR match updated queue source to message processing and restores it on failure`() {
    val previous = MDC.get(ENRICHMENT_SOURCE)
    MDC.put(ENRICHMENT_SOURCE, "previous")
    val failure = IllegalStateException("failure")
    try {
      doAnswer {
        assertEquals("cpr-match-updated-queue", MDC.get(ENRICHMENT_SOURCE))
        throw failure
      }.`when`(processor).process(listOf("d1"), emptyList(), null)

      assertSame(
        failure,
        assertThrows(IllegalStateException::class.java) {
          listener.onMessage(notification(event("""[{"type":"defendantId","value":"d1"}]""")))
        },
      )
      assertEquals("cpr-match-updated-queue", appender.list.single().mdcPropertyMap[ENRICHMENT_SOURCE])
      assertEquals("previous", MDC.get(ENRICHMENT_SOURCE))
    } finally {
      if (previous == null) MDC.remove(ENRICHMENT_SOURCE) else MDC.put(ENRICHMENT_SOURCE, previous)
    }
  }

  @Test
  fun `propagates malformed and incomplete messages`() {
    listOf(
      "not json",
      """{"Type":"Notification"}""",
      """{"Message":"{}"}""",
      notification("not json"),
      notification("""{"eventType":"core-person-record.match.updated"}"""),
      notification(event("""[{"type":"CRN"}]""")),
      notification(event("[]").replace(""""version":1,""", "")),
    ).forEach { message ->
      assertThrows(JacksonException::class.java) { listener.onMessage(message) }
    }
    verifyNoInteractions(telemetryService)
    verifyNoInteractions(processor)
  }

  @Test
  fun `enriches and persists each supported identifier before returning`() {
    val enrichment = mock(DefendantEnrichmentService::class.java)
    val ccs = mock(CourtCaseServiceClient::class.java)
    val realListener = CprMatchUpdatedListener(jsonMapper, telemetryService, DefendantEnrichmentProcessor(enrichment, ccs))
    val cp = EnrichmentResult(EnrichmentSourceType.COMMON_PLATFORM, "d1", EnrichmentStatus.ENRICHED)
    val libra = EnrichmentResult(EnrichmentSourceType.LIBRA, "c1", EnrichmentStatus.NO_MATCH)
    `when`(enrichment.enrichCommonPlatformDefendant("d1")).thenReturn(cp)
    `when`(enrichment.enrichLibraDefendant("c1")).thenReturn(libra)
    `when`(ccs.persistEnrichmentResult(cp.toPersistenceRequest(null))).thenReturn(Mono.empty())
    `when`(ccs.persistEnrichmentResult(libra.toPersistenceRequest(null))).thenReturn(Mono.empty())

    realListener.onMessage(notification(event("""[{"type":"cId","value":"c1"},{"type":"defendantId","value":"d1"}]""")))

    val order = inOrder(enrichment, ccs)
    order.verify(enrichment).enrichCommonPlatformDefendant("d1")
    order.verify(ccs).persistEnrichmentResult(cp.toPersistenceRequest(null))
    order.verify(enrichment).enrichLibraDefendant("c1")
    order.verify(ccs).persistEnrichmentResult(libra.toPersistenceRequest(null))
    verifyNoMoreInteractions(enrichment, ccs)
  }

  @Test
  fun `propagates enrichment and persistence failures for retry`() {
    val enrichment = mock(DefendantEnrichmentService::class.java)
    val ccs = mock(CourtCaseServiceClient::class.java)
    val realListener = CprMatchUpdatedListener(jsonMapper, telemetryService, DefendantEnrichmentProcessor(enrichment, ccs))
    val message = notification(event("""[{"type":"defendantId","value":"d1"},{"type":"cId","value":"c1"}]"""))
    val enrichmentError = IllegalStateException("enrichment failed")
    `when`(enrichment.enrichCommonPlatformDefendant("d1")).thenThrow(enrichmentError)

    assertSame(enrichmentError, assertThrows(IllegalStateException::class.java) { realListener.onMessage(message) })
    verifyNoInteractions(ccs)

    val cp = EnrichmentResult(EnrichmentSourceType.COMMON_PLATFORM, "d1", EnrichmentStatus.ENRICHED)
    doReturn(cp).`when`(enrichment).enrichCommonPlatformDefendant("d1")
    val persistenceError = IllegalStateException("persistence failed")
    `when`(ccs.persistEnrichmentResult(cp.toPersistenceRequest(null))).thenReturn(Mono.error(persistenceError))

    assertSame(persistenceError, assertThrows(IllegalStateException::class.java) { realListener.onMessage(message) })
    verify(enrichment, times(2)).enrichCommonPlatformDefendant("d1")
    verify(ccs).persistEnrichmentResult(cp.toPersistenceRequest(null))
    verifyNoMoreInteractions(enrichment, ccs)
  }

  private fun notification(event: String): String = jsonMapper.writeValueAsString(
    mapOf("Type" to "Notification", "MessageId" to "message-id", "Message" to event),
  )

  private fun event(identifiers: String): String = """
    {"eventType":"core-person-record.match.updated","version":1,"occurredAt":"2026-12-17T09:05:51.890371772Z",
     "description":"A person record match has changed","personReference":{"identifiers":$identifiers}}
  """.trimIndent()
}
