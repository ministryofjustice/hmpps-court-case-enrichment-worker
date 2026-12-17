package uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.config

import com.microsoft.applicationinsights.TelemetryClient
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class TelemetryConfiguration {
  @Bean
  @ConditionalOnMissingBean(TelemetryClient::class)
  fun telemetryClient(): TelemetryClient = TelemetryClient()
}
