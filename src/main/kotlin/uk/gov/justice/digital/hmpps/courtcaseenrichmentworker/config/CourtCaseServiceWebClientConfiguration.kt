package uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.config

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager
import org.springframework.web.reactive.function.client.WebClient
import uk.gov.justice.hmpps.kotlin.auth.authorisedWebClient
import java.time.Duration

@Configuration
class CourtCaseServiceWebClientConfiguration(
  @param:Value("\${court-case-service.base-url}") private val baseUrl: String,
  // The longest timeout used by the client, so it never pre-empts the per-call timeouts in CourtCaseServiceClient
  @param:Value("\${court-case-service.persistence-timeout:60s}") private val timeout: Duration,
) {
  @Bean
  fun courtCaseServiceWebClient(
    authorizedClientManager: OAuth2AuthorizedClientManager,
    builder: WebClient.Builder,
  ): WebClient = builder.authorisedWebClient(
    authorizedClientManager = authorizedClientManager,
    registrationId = "court-case-service-client",
    url = baseUrl,
    timeout = timeout,
  )
}
