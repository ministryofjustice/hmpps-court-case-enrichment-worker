package uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.listener

import io.awspring.cloud.sqs.annotation.SqsListener
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.stereotype.Service

@ConditionalOnProperty(name = ["cpr-match-updated.enabled"], havingValue = "true")
@Service
class CprMatchUpdatedListener {

  @SqsListener("cprmatchupdated", factory = "hmppsQueueContainerFactoryProxy")
  fun onMessage(message: String) {
    LOG.info("Received core-person-record.match.updated event: {}", message)
  }

  companion object {
    private val LOG = LoggerFactory.getLogger(this::class.java)
  }
}
