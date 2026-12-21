package uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.listener

import io.awspring.cloud.sqs.annotation.SqsListener
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.stereotype.Service
import tools.jackson.databind.ObjectMapper
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.config.EnrichmentOrigin
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.config.withEnrichmentSource
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.service.DefendantEnrichmentProcessor
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.service.TelemetryService

@ConditionalOnProperty(name = ["cpr-match-updated.enabled"], havingValue = "true")
@Service
class CprMatchUpdatedListener(
  private val jsonMapper: ObjectMapper,
  private val telemetryService: TelemetryService,
  private val defendantEnrichmentProcessor: DefendantEnrichmentProcessor,
) {

  @SqsListener("cprmatchupdated", factory = "hmppsQueueContainerFactoryProxy")
  fun onMessage(message: String) = withEnrichmentSource(EnrichmentOrigin.CPR_MATCH_UPDATED_QUEUE) {
    val notification = jsonMapper.readValue(message, SnsNotification::class.java)
    val event = parseMessage(notification)
    val identifiers = event.personReference.identifiers
    val defendantIds = identifiers.filter { it.type == "defendantId" }.map { it.value }
    val cIds = identifiers.filter { it.type == "cId" }.map { it.value }

    telemetryService.trackCprMatchUpdated(notification.messageId, defendantIds, cIds)

    if (defendantIds.isNotEmpty() || cIds.isNotEmpty()) {
      LOG.info(
        "Received relevant CPR match-updated event messageId={} defendantIds={} cIds={}",
        notification.messageId,
        defendantIds.size,
        cIds.size,
      )
      defendantEnrichmentProcessor.process(defendantIds, cIds)
    } else {
      LOG.info(
        "Ignoring CPR match-updated event messageId={} reason=no supported identifiers",
        notification.messageId,
      )
    }
  }

  internal fun parseMessage(notification: SnsNotification): CprMatchUpdatedEvent = jsonMapper.readValue(notification.message, CprMatchUpdatedEvent::class.java)

  companion object {
    private val LOG = LoggerFactory.getLogger(this::class.java)
  }
}
