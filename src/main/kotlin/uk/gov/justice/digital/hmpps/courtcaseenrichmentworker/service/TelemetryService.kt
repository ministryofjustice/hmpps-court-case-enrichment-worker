package uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.service

import com.microsoft.applicationinsights.TelemetryClient
import org.springframework.stereotype.Service

@Service
class TelemetryService(private val telemetryClient: TelemetryClient) {
  fun trackCprMatchUpdated(messageId: String, defendantIds: List<String>, cIds: List<String>) {
    val event = if (defendantIds.isNotEmpty() || cIds.isNotEmpty()) {
      TelemetryEventType.CPR_MATCH_UPDATED_RELEVANT
    } else {
      TelemetryEventType.CPR_MATCH_UPDATED_IGNORED
    }
    telemetryClient.trackEvent(
      event.eventName,
      buildMap {
        put("messageId", messageId)
        if (defendantIds.isNotEmpty()) put("defendantIds", defendantIds.joinToString(","))
        if (cIds.isNotEmpty()) put("cIds", cIds.joinToString(","))
      },
      emptyMap(),
    )
  }
}

enum class TelemetryEventType(val eventName: String) {
  CPR_MATCH_UPDATED_RELEVANT("PiCCprMatchUpdatedRelevant"),
  CPR_MATCH_UPDATED_IGNORED("PiCCprMatchUpdatedIgnored"),
}
