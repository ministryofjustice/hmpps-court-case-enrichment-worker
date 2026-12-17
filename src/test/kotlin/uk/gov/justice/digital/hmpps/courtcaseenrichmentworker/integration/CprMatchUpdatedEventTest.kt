package uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.integration

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import tools.jackson.databind.ObjectMapper
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.listener.CprMatchUpdatedListener
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.listener.PersonIdentifier
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.listener.SnsNotification

class CprMatchUpdatedEventTest : IntegrationTestBase() {
  @Autowired
  private lateinit var jsonMapper: ObjectMapper

  @Test
  fun `application mapper deserializes an SNS match updated event`() {
    val event = """
      {"eventType":"core-person-record.match.updated","version":1,"occurredAt":"2026-12-17T08:41:15.388002869Z",
       "description":"A person record match has changed",
       "personReference":{"identifiers":[{"type":"defendantId","value":"123"},{"type":"CRN","value":"X123456"}]}}
    """.trimIndent()
    val notification = jsonMapper.writeValueAsString(mapOf("Type" to "Notification", "MessageId" to "message-id", "Message" to event))
    val listener = CprMatchUpdatedListener(jsonMapper)

    assertEquals(
      listOf(PersonIdentifier("defendantId", "123"), PersonIdentifier("CRN", "X123456")),
      listener.parseMessage(jsonMapper.readValue(notification, SnsNotification::class.java)).personReference.identifiers,
    )
    listener.onMessage(notification)
  }
}
