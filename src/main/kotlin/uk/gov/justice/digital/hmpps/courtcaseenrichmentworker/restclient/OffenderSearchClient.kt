package uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.restclient

import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.core.ParameterizedTypeReference
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.reactive.function.client.WebClient
import reactor.core.publisher.Mono
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.restclient.model.offendersearch.MatchRequest
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.restclient.model.offendersearch.MatchResponse
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.restclient.model.offendersearch.SearchRequest
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.restclient.model.offendersearch.SearchResponse
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.restclient.model.offendersearch.SearchResponses

@Component
class OffenderSearchClient(
  @param:Qualifier("offenderSearchWebClient") private val webClient: WebClient,
  private val retry: ServiceClientRetry,
) {
  fun match(body: MatchRequest): Mono<MatchResponse> = logServiceCall(
    operation = "Offender Search POST match",
    connector = EnrichmentConnector.OFFENDER_SEARCH,
    emptyResult = { it == null || it.matchCount == 0 },
    call = { requestMatch(body) },
    outcome = { "MATCHES_RECEIVED count=${it?.matchCount ?: 0}" },
  )

  private fun requestMatch(body: MatchRequest): Mono<MatchResponse> = Mono.defer {
    require(body.surname.isNotBlank()) { "No surname provided" }
    post("/match").bodyValue(body).retrieve().bodyToMono(MatchResponse::class.java)
      .switchIfEmpty(Mono.error(IllegalStateException("Offender Search returned an empty match response")))
  }
    .retryWhen(retry.forService("Offender Search match"))

  fun search(crn: String): Mono<SearchResponses> = logServiceCall(
    operation = "Offender Search POST search",
    connector = EnrichmentConnector.OFFENDER_SEARCH,
    emptyResult = { it == null || it.searchResponses.isEmpty() },
    call = { requestSearch(crn) },
    outcome = { "SEARCH_RESULTS_RECEIVED count=${it?.searchResponses?.size ?: 0}" },
  )

  private fun requestSearch(crn: String): Mono<SearchResponses> = Mono.defer {
    require(crn.isNotBlank()) { "CRN must not be blank" }
    post("/search").bodyValue(SearchRequest(crn)).retrieve()
      .bodyToMono(object : ParameterizedTypeReference<List<SearchResponse>>() {})
      .switchIfEmpty(Mono.error(IllegalStateException("Offender Search returned an empty search response")))
      .map { SearchResponses(it) }
  }
    .retryWhen(retry.forService("Offender Search search"))

  private fun post(path: String): WebClient.RequestBodySpec = webClient.post().uri(path)
    .contentType(MediaType.APPLICATION_JSON)
    .accept(MediaType.APPLICATION_JSON)
}
