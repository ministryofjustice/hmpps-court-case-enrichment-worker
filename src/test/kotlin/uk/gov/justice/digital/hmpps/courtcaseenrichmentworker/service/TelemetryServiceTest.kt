package uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.service

import com.microsoft.applicationinsights.TelemetryClient
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoMoreInteractions

class TelemetryServiceTest {
  private val client = mock(TelemetryClient::class.java)
  private val service = TelemetryService(client)

  @Test
  fun `tracks relevant events with all identifiers`() {
    service.trackCprMatchUpdated("message-id", listOf("d1", "d2"), listOf("c1", "c2"))

    verify(client).trackEvent(
      "PiCCprMatchUpdatedRelevant",
      mapOf("messageId" to "message-id", "defendantIds" to "d1,d2", "cIds" to "c1,c2"),
      emptyMap(),
    )
    verifyNoMoreInteractions(client)
  }

  @Test
  fun `tracks ignored events`() {
    service.trackCprMatchUpdated("message-id", emptyList(), emptyList())

    verify(client).trackEvent(
      "PiCCprMatchUpdatedIgnored",
      mapOf("messageId" to "message-id"),
      emptyMap(),
    )
    verifyNoMoreInteractions(client)
  }

  @Test
  fun `omits missing identifier types`() {
    service.trackCprMatchUpdated("message-id-1", listOf("d1"), emptyList())
    service.trackCprMatchUpdated("message-id-2", emptyList(), listOf("c1"))

    verify(client).trackEvent(
      "PiCCprMatchUpdatedRelevant",
      mapOf("messageId" to "message-id-1", "defendantIds" to "d1"),
      emptyMap(),
    )
    verify(client).trackEvent(
      "PiCCprMatchUpdatedRelevant",
      mapOf("messageId" to "message-id-2", "cIds" to "c1"),
      emptyMap(),
    )
    verifyNoMoreInteractions(client)
  }
}
