package uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.service

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.verifyNoMoreInteractions
import org.mockito.Mockito.`when`
import org.slf4j.LoggerFactory
import org.springframework.http.HttpHeaders
import org.springframework.web.reactive.function.client.WebClientResponseException
import reactor.core.publisher.Mono
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.model.EnrichmentResult
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.model.EnrichmentSourceType
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.model.EnrichmentStatus
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.restclient.CourtCaseServiceClient
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.restclient.model.courtcase.toPersistenceRequest

class DefendantEnrichmentProcessorTest {
  private val enrichment = mock(DefendantEnrichmentService::class.java)
  private val ccs = mock(CourtCaseServiceClient::class.java)
  private val processor = DefendantEnrichmentProcessor(enrichment, ccs)
  private val logger = LoggerFactory.getLogger(DefendantEnrichmentProcessor::class.java) as Logger
  private val appender = ListAppender<ILoggingEvent>()
  private val cp = EnrichmentResult(EnrichmentSourceType.COMMON_PLATFORM, "cp1", EnrichmentStatus.ENRICHED)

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

  @ParameterizedTest
  @EnumSource(EnrichmentSourceType::class)
  fun `skips missing CCS targets without a stack trace and continues processing`(missingSource: EnrichmentSourceType) {
    val results = listOf(
      cp,
      cp.copy(targetId = "cp2"),
      EnrichmentResult(EnrichmentSourceType.LIBRA, "c1", EnrichmentStatus.ENRICHED),
      EnrichmentResult(EnrichmentSourceType.LIBRA, "c2", EnrichmentStatus.NO_MATCH),
    )
    val missing = results.first { it.sourceType == missingSource }
    results.forEach { result ->
      when (result.sourceType) {
        EnrichmentSourceType.COMMON_PLATFORM -> `when`(enrichment.enrichCommonPlatformDefendant(result.targetId)).thenReturn(result)
        EnrichmentSourceType.LIBRA -> `when`(enrichment.enrichLibraDefendant(result.targetId)).thenReturn(result)
      }
      `when`(ccs.persistEnrichmentResult(result.toPersistenceRequest(null)))
        .thenReturn(if (result == missing) Mono.error(httpError(404)) else Mono.empty())
    }

    val persisted = processor.process(listOf("cp1", "cp2"), listOf("c1", "c2"))

    assertThat(persisted).containsExactlyElementsOf(results - missing)
    results.forEach { verify(ccs).persistEnrichmentResult(it.toPersistenceRequest(null)) }
    verifyNoMoreInteractions(ccs)
    assertThat(appender.list).hasSize(1)
    assertThat(appender.list.single().formattedMessage)
      .isEqualTo("Skipping enrichment target not found in CCS sourceType=$missingSource targetId=${missing.targetId}")
    assertThat(appender.list.single().throwableProxy).isNull()
  }

  @ParameterizedTest
  @ValueSource(ints = [400, 401, 403, 409, 429, 500, 503])
  fun `other HTTP failures still propagate when skipping missing targets`(status: Int) {
    `when`(enrichment.enrichCommonPlatformDefendant("cp1")).thenReturn(cp)
    val error = httpError(status)
    `when`(ccs.persistEnrichmentResult(cp.toPersistenceRequest(null))).thenReturn(Mono.error(error))

    assertSame(
      error,
      assertThrows(WebClientResponseException::class.java) {
        processor.process(listOf("cp1", "cp2"), listOf("c1"))
      },
    )
    verify(enrichment).enrichCommonPlatformDefendant("cp1")
    verifyNoMoreInteractions(enrichment)
  }

  @Test
  fun `batch processing skips persistence 404s and retains the run ID for other targets`() {
    `when`(enrichment.enrichCommonPlatformDefendant("cp1")).thenReturn(cp)
    val next = cp.copy(targetId = "cp2")
    `when`(enrichment.enrichCommonPlatformDefendant("cp2")).thenReturn(next)
    val error = httpError(404)
    `when`(ccs.persistEnrichmentResult(cp.toPersistenceRequest("run"))).thenReturn(Mono.error(error))
    `when`(ccs.persistEnrichmentResult(next.toPersistenceRequest("run"))).thenReturn(Mono.empty())

    assertThat(processor.process(listOf("cp1", "cp2"), emptyList(), "run")).containsExactly(next)
    verify(ccs).persistEnrichmentResult(next.toPersistenceRequest("run"))
  }

  @Test
  fun `does not swallow enrichment 404s`() {
    val error = httpError(404)
    `when`(enrichment.enrichCommonPlatformDefendant("cp1")).thenThrow(error)

    assertSame(
      error,
      assertThrows(WebClientResponseException.NotFound::class.java) {
        processor.process(listOf("cp1"), emptyList())
      },
    )
    verifyNoInteractions(ccs)
  }

  private fun httpError(status: Int) = WebClientResponseException.create(status, "Rejected", HttpHeaders.EMPTY, byteArrayOf(), null)
}
