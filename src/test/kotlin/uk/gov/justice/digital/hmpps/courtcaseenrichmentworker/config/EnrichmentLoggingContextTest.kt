package uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.config

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.slf4j.LoggerFactory
import org.slf4j.MDC
import reactor.core.publisher.Mono
import reactor.core.scheduler.Schedulers
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.restclient.ServiceClientRetry
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.restclient.logServiceCall
import java.time.Duration
import java.util.concurrent.TimeoutException

class EnrichmentLoggingContextTest {
  @Test
  fun `propagates source across reactor threads without leaking it to subsequent work`() {
    EnrichmentLoggingContext().configureReactorContextPropagation()
    val scheduler = Schedulers.newSingle("enrichment-context-test")
    try {
      for (source in EnrichmentOrigin.entries) {
        val observed = withEnrichmentSource(source) {
          Mono.fromCallable { MDC.get(ENRICHMENT_SOURCE) ?: "missing" }
            .subscribeOn(scheduler)
            .block()
        }
        assertThat(observed).isEqualTo(source.logValue)
      }
      val after = Mono.fromCallable { MDC.get(ENRICHMENT_SOURCE) ?: "missing" }
        .subscribeOn(scheduler)
        .block()
      assertThat(after).isEqualTo("missing")
    } finally {
      scheduler.dispose()
    }
  }

  @Test
  fun `downstream retry and completion logs retain the source after thread switches`() {
    EnrichmentLoggingContext().configureReactorContextPropagation()
    val scheduler = Schedulers.newSingle("enrichment-logging-test")
    val clientLogger = LoggerFactory.getLogger("ServiceClientLogging") as Logger
    val retryLogger = LoggerFactory.getLogger("ServiceClientRetry") as Logger
    val originalLevel = clientLogger.level
    val appender = object : ListAppender<ILoggingEvent>() {
      override fun append(eventObject: ILoggingEvent) {
        eventObject.prepareForDeferredProcessing()
        super.append(eventObject)
      }
    }
    appender.start()
    clientLogger.level = Level.DEBUG
    clientLogger.addAppender(appender)
    retryLogger.addAppender(appender)
    try {
      var attempts = 0
      val retry = ServiceClientRetry(1, Duration.ofMillis(1), Duration.ofMillis(1))
      val result = withEnrichmentSource(EnrichmentOrigin.CPR_MATCH_UPDATED_QUEUE) {
        logServiceCall(
          "test",
          {
            Mono.defer {
              attempts++
              if (attempts == 1) Mono.error(TimeoutException()) else Mono.just("result")
            }.subscribeOn(scheduler).retryWhen(retry.forService("test"))
          },
        ) { "SUCCESS" }.block()
      }
      assertThat(result).isEqualTo("result")
      assertThat(appender.list.map { it.formattedMessage })
        .anyMatch { it.startsWith("Retrying") }
        .anyMatch { it.startsWith("Completed downstream call") }
      assertThat(appender.list.map { it.mdcPropertyMap[ENRICHMENT_SOURCE] }).containsOnly("cpr-match-updated-queue")
    } finally {
      clientLogger.level = originalLevel
      clientLogger.detachAppender(appender)
      retryLogger.detachAppender(appender)
      appender.stop()
      scheduler.dispose()
    }
  }
}
