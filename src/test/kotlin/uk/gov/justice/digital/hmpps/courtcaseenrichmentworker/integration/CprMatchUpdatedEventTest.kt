package uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.integration

import com.microsoft.applicationinsights.TelemetryClient
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.Mockito.verify
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.context.bean.override.mockito.MockitoBean
import tools.jackson.databind.ObjectMapper
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.listener.CprMatchUpdatedListener
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.listener.PersonIdentifier
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.listener.SnsNotification
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.service.DefendantEnrichmentProcessor
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.service.TelemetryService

class CprMatchUpdatedEventTest : IntegrationTestBase() {
  @Autowired
  private lateinit var jsonMapper: ObjectMapper

  @Autowired
  private lateinit var telemetryService: TelemetryService

  @MockitoBean
  private lateinit var telemetryClient: TelemetryClient

  @MockitoBean
  private lateinit var defendantEnrichmentProcessor: DefendantEnrichmentProcessor

  @Test
  fun `application mapper deserializes an SNS match updated event`() {
    val event = """
      {"eventType":"core-person-record.match.updated","version":1,"occurredAt":"2026-12-17T08:41:15.388002869Z",
       "description":"A person record match has changed",
       "personReference":{"identifiers":[{"type":"defendantId","value":"123"},{"type":"CRN","value":"X123456"}]}}
    """.trimIndent()
    val notification = jsonMapper.writeValueAsString(mapOf("Type" to "Notification", "MessageId" to "message-id", "Message" to event))
    val listener = CprMatchUpdatedListener(jsonMapper, telemetryService, defendantEnrichmentProcessor)

    assertEquals(
      listOf(PersonIdentifier("defendantId", "123"), PersonIdentifier("CRN", "X123456")),
      listener.parseMessage(jsonMapper.readValue(notification, SnsNotification::class.java)).personReference.identifiers,
    )
    listener.onMessage(notification)
    verify(defendantEnrichmentProcessor).process(listOf("123"), emptyList(), null)
    verify(telemetryClient).trackEvent(
      "PiCCprMatchUpdatedRelevant",
      mapOf("messageId" to "message-id", "defendantIds" to "123"),
      emptyMap(),
    )
  }
}
