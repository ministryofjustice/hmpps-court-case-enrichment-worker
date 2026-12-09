package uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.restclient

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import org.springframework.web.reactive.function.client.WebClientRequestException
import org.springframework.web.reactive.function.client.WebClientResponseException
import reactor.util.retry.Retry
import java.time.Duration
import java.util.concurrent.TimeoutException

@Component
class ServiceClientRetry(
  @param:Value("\${http-client.retry.max-retries}") private val maxRetries: Long,
  @param:Value("\${http-client.retry.initial-backoff}") private val initialBackoff: Duration,
  @param:Value("\${http-client.retry.max-backoff}") private val maxBackoff: Duration,
) {
  fun forService(serviceName: String): Retry = build(serviceName) { error ->
    error is WebClientRequestException ||
      error is TimeoutException ||
      (error is WebClientResponseException && error.statusCode.is5xxServerError)
  }

  private fun build(serviceName: String, retryable: (Throwable) -> Boolean): Retry = Retry
    .backoff(maxRetries, initialBackoff)
    .maxBackoff(maxBackoff)
    .jitter(0.5)
    .filter(retryable)
    .doBeforeRetry { retry ->
      LoggerFactory.getLogger("ServiceClientRetry").warn(
        "Retrying {} request after transient failure (retry {}/{}): {}",
        serviceName,
        retry.totalRetries() + 1,
        maxRetries,
        retry.failure().javaClass.simpleName,
      )
    }
    .onRetryExhaustedThrow { _, retry -> retry.failure() }
}
