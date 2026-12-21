package uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.batch

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.Mockito.doAnswer
import org.mockito.Mockito.mock
import org.slf4j.MDC
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.config.ENRICHMENT_SOURCE
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.service.DefendantEnrichmentJobService

class BatchManagerTest {
  @Test
  fun `scopes enrich defendants batch source to job and restores it on failure`() {
    val job = mock(DefendantEnrichmentJobService::class.java)
    val manager = BatchManager(BatchType.ENRICH_DEFENDANTS, job)
    val previous = MDC.get(ENRICHMENT_SOURCE)
    val failure = IllegalStateException("failure")
    MDC.put(ENRICHMENT_SOURCE, "previous")
    try {
      doAnswer {
        assertThat(MDC.get(ENRICHMENT_SOURCE)).isEqualTo("enrich-defendants-batch")
        throw failure
      }.`when`(job).enrichDefendants()

      assertSame(failure, assertThrows(IllegalStateException::class.java) { manager.runBatchJob(BatchType.ENRICH_DEFENDANTS) })
      assertThat(MDC.get(ENRICHMENT_SOURCE)).isEqualTo("previous")
    } finally {
      if (previous == null) MDC.remove(ENRICHMENT_SOURCE) else MDC.put(ENRICHMENT_SOURCE, previous)
    }
  }
}
