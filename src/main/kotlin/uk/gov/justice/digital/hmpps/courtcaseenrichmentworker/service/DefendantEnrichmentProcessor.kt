package uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.service

import org.springframework.stereotype.Service
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.model.EnrichmentResult
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.restclient.CourtCaseServiceClient
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.restclient.model.courtcase.toPersistenceRequest

@Service
class DefendantEnrichmentProcessor(
  private val defendantEnrichmentService: DefendantEnrichmentService,
  private val courtCaseServiceClient: CourtCaseServiceClient,
) {
  fun process(defendantIds: List<String>, cIds: List<String>, jobRunId: String? = null): List<EnrichmentResult> = defendantIds.map { defendantId ->
    defendantEnrichmentService.enrichCommonPlatformDefendant(defendantId).also {
      courtCaseServiceClient.persistEnrichmentResult(it.toPersistenceRequest(jobRunId)).block()
    }
  } + cIds.map { cId ->
    defendantEnrichmentService.enrichLibraDefendant(cId).also {
      courtCaseServiceClient.persistEnrichmentResult(it.toPersistenceRequest(jobRunId)).block()
    }
  }
}
