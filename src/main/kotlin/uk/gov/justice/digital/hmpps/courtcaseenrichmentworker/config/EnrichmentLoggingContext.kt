package uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.config

import io.micrometer.context.ContextRegistry
import jakarta.annotation.PostConstruct
import org.slf4j.MDC
import org.springframework.context.annotation.Configuration
import reactor.core.publisher.Hooks

internal const val ENRICHMENT_SOURCE = "enrichmentSource"

internal enum class EnrichmentOrigin(val logValue: String) {
  PUBLIC_REST_API("public-rest-api"),
  CPR_MATCH_UPDATED_QUEUE("cpr-match-updated-queue"),
  ENRICH_DEFENDANTS_BATCH("enrich-defendants-batch"),
}

internal inline fun <T> withEnrichmentSource(source: EnrichmentOrigin, action: () -> T): T {
  val previous = MDC.get(ENRICHMENT_SOURCE)
  MDC.put(ENRICHMENT_SOURCE, source.logValue)
  try {
    return action()
  } finally {
    if (previous == null) MDC.remove(ENRICHMENT_SOURCE) else MDC.put(ENRICHMENT_SOURCE, previous)
  }
}

@Configuration
class EnrichmentLoggingContext {
  @PostConstruct
  fun configureReactorContextPropagation() {
    ContextRegistry.getInstance().registerThreadLocalAccessor(
      ENRICHMENT_SOURCE,
      { MDC.get(ENRICHMENT_SOURCE) },
      { value -> MDC.put(ENRICHMENT_SOURCE, value) },
      { MDC.remove(ENRICHMENT_SOURCE) },
    )
    Hooks.enableAutomaticContextPropagation()
  }
}
