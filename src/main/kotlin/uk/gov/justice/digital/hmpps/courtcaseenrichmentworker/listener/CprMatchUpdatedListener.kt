package uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.listener

import io.awspring.cloud.sqs.annotation.SqsListener
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.stereotype.Service
import tools.jackson.databind.ObjectMapper

@ConditionalOnProperty(name = ["cpr-match-updated.enabled"], havingValue = "true")
@Service
class CprMatchUpdatedListener(private val jsonMapper: ObjectMapper) {

  @SqsListener("cprmatchupdated", factory = "hmppsQueueContainerFactoryProxy")
  fun onMessage(message: String) {
    val notification = jsonMapper.readValue(message, SnsNotification::class.java)
    val event = parseMessage(notification)
    val identifiers = event.personReference.identifiers
    val defendantIdCount = identifiers.count { it.type == "defendantId" }
    val cIdCount = identifiers.count { it.type == "cId" }

    if (defendantIdCount > 0 || cIdCount > 0) {
      LOG.info(
        "Received relevant CPR match-updated event messageId={} defendantIds={} cIds={}; enrichment not yet implemented",
        notification.messageId,
        defendantIdCount,
        cIdCount,
      )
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
