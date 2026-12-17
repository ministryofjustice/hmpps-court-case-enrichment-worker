package uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.listener

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty
import java.time.Instant

@JsonIgnoreProperties(ignoreUnknown = true)
data class SnsNotification(
  @param:JsonProperty("MessageId")
  val messageId: String,
  @param:JsonProperty("Message")
  val message: String,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class CprMatchUpdatedEvent(
  val eventType: String,
  @param:JsonProperty(value = "version", required = true)
  val version: Int,
  val occurredAt: Instant,
  val description: String,
  val personReference: PersonReference,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class PersonReference(
  val identifiers: List<PersonIdentifier>,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class PersonIdentifier(
  val type: String,
  val value: String,
)
