package uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.service

import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.web.reactive.function.client.WebClientResponseException
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.model.EnrichmentResult
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.restclient.CourtCaseServiceClient
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.restclient.model.courtcase.toPersistenceRequest

@Service
class DefendantEnrichmentProcessor(
  private val defendantEnrichmentService: DefendantEnrichmentService,
  private val courtCaseServiceClient: CourtCaseServiceClient,
) {
  fun process(
    defendantIds: List<String>,
    cIds: List<String>,
    jobRunId: String? = null,
  ): List<EnrichmentResult> = defendantIds.mapNotNull { defendantId ->
    persist(defendantEnrichmentService.enrichCommonPlatformDefendant(defendantId), jobRunId)
  } + cIds.mapNotNull { cId ->
    persist(defendantEnrichmentService.enrichLibraDefendant(cId), jobRunId)
  }

  private fun persist(result: EnrichmentResult, jobRunId: String?): EnrichmentResult? = try {
    courtCaseServiceClient.persistEnrichmentResult(result.toPersistenceRequest(jobRunId)).block()
    result
  } catch (_: WebClientResponseException.NotFound) {
    log.info("Skipping enrichment target not found in CCS sourceType={} targetId={}", result.sourceType, result.targetId)
    null
  }

  companion object {
    private val log = LoggerFactory.getLogger(DefendantEnrichmentProcessor::class.java)
  }
}
