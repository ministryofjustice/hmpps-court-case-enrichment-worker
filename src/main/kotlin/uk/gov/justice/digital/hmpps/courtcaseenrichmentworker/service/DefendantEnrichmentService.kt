package uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.service

import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.model.EnrichedAddress
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.model.EnrichedAlias
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.model.EnrichedDefendant
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.model.EnrichedGroupedOffenderMatches
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.model.EnrichedMatchIdentifiers
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.model.EnrichedName
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.model.EnrichedOffender
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.model.EnrichedOffenderMatch
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.model.EnrichedProbation
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.model.EnrichedSex
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.model.EnrichmentResult
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.model.EnrichmentSourceType
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.model.EnrichmentStatus
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.restclient.CprClient
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.restclient.OffenderSearchClient
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.restclient.model.cprservice.CprDefendant
import uk.gov.justice.digital.hmpps.courtcaseenrichmentworker.restclient.model.offendersearch.SearchResponse
import java.time.LocalDate

@Service
class DefendantEnrichmentService(
  private val cprClient: CprClient,
  private val offenderSearchClient: OffenderSearchClient,
) {
  fun enrichCommonPlatformDefendant(defendantId: String): EnrichmentResult {
    require(defendantId.isNotBlank()) { "defendantId must not be blank" }
    return enrich(EnrichmentSourceType.COMMON_PLATFORM, defendantId, cprClient.getCommonPlatformPerson(defendantId).block())
  }

  fun enrichLibraDefendant(cId: String): EnrichmentResult {
    require(cId.isNotBlank()) { "cId must not be blank" }
    return enrich(EnrichmentSourceType.LIBRA, cId, cprClient.getLibraPerson(cId).block())
  }

  private fun enrich(source: EnrichmentSourceType, targetId: String, cprDefendant: CprDefendant?): EnrichmentResult {
    if (cprDefendant == null) {
      log.debug("No CPR record found for enrichment source={}", source)
      return EnrichmentResult(source, targetId, EnrichmentStatus.NO_MATCH).also(::logEnrichmentResult)
    }

    val crns = cprDefendant.identifiers?.crns.orEmpty()
    check(crns.all { it.isNotBlank() }) { "CPR returned a blank CRN" }
    val offenderSearchResultsByCrn = crns.distinct().associateWith { crn ->
      offenderSearchClient.search(crn).block()?.searchResponses
        ?: error("Offender Search returned no response")
    }

    val offenderMatches = buildOffenderMatches(crns, offenderSearchResultsByCrn, mapAliases(cprDefendant))

    // An exact match only exists when CPR has a single CRN and Offender Search returns a single result for it
    val exactResponse = if (crns.size == 1) offenderSearchResultsByCrn.getValue(crns.single()).singleOrNull() else null
    val exactIds = exactResponse?.otherIds
    if (exactResponse != null) {
      check(exactIds?.crn == crns.single()) { "Offender Search returned missing or inconsistent CRN identifiers" }
    }

    val warnings = buildWarnings(crns, offenderSearchResultsByCrn)
    return EnrichmentResult(
      sourceType = source,
      targetId = targetId,
      status = if (warnings.isEmpty()) EnrichmentStatus.ENRICHED else EnrichmentStatus.NEEDS_REVIEW,
      defendant = mapDefendant(cprDefendant),
      offender = exactIds?.let { EnrichedOffender(it.crn, it.pncNumber, it.croNumber) },
      probation = exactResponse?.let(::mapProbation),
      groupedOffenderMatches = offenderMatches.takeIf { it.isNotEmpty() }?.let(::EnrichedGroupedOffenderMatches),
      warnings = warnings,
    ).also(::logEnrichmentResult)
  }

  private fun mapDefendant(cprDefendant: CprDefendant): EnrichedDefendant {
    val address = cprDefendant.addresses?.firstOrNull { it.endDate.isNullOrEmpty() }
    return EnrichedDefendant(
      cprUUID = cprDefendant.cprUUID,
      name = EnrichedName(cprDefendant.title?.description, cprDefendant.firstName, cprDefendant.middleNames, cprDefendant.lastName),
      dateOfBirth = cprDefendant.dateOfBirth?.let(LocalDate::parse),
      sex = mapSex(cprDefendant.sex?.code),
      address = address?.let {
        EnrichedAddress(it.buildingName, it.buildingNumber, it.thoroughfareName, it.dependentLocality, it.postTown, it.postcode)
      },
    )
  }

  private fun mapSex(code: String?): EnrichedSex? = when (code) {
    null -> null
    "M" -> EnrichedSex.MALE
    "F" -> EnrichedSex.FEMALE
    "N" -> EnrichedSex.NOT_KNOWN
    "NS" -> EnrichedSex.NOT_SPECIFIED
    else -> {
      log.error("Unrecognised CPR sex code mapped to NOT_KNOWN")
      EnrichedSex.NOT_KNOWN
    }
  }

  private fun mapAliases(cprDefendant: CprDefendant): List<EnrichedAlias>? = cprDefendant.aliases?.takeIf { it.isNotEmpty() }?.map {
    EnrichedAlias(it.firstName, it.lastName, it.middleNames?.let(::listOf))
  }

  private fun mapProbation(response: SearchResponse): EnrichedProbation {
    val detail = response.probationStatusDetail
    return EnrichedProbation(
      probationStatus = detail?.status,
      awaitingPsr = detail?.awaitingPsr ?: false,
      breach = detail?.inBreach,
      previouslyKnownTerminationDate = detail?.previouslyKnownTerminationDate,
      preSentenceActivity = detail?.preSentenceActivity ?: false,
    )
  }

  private fun buildOffenderMatches(
    crns: List<String>,
    offenderSearchResultsByCrn: Map<String, List<SearchResponse>>,
    aliases: List<EnrichedAlias>?,
  ): List<EnrichedOffenderMatch> = crns.map { crn ->
    val ids = offenderSearchResultsByCrn.getValue(crn).firstOrNull()?.otherIds
    EnrichedOffenderMatch(
      EnrichedMatchIdentifiers(crn, ids?.pncNumber, ids?.croNumber, aliases),
    )
  }

  private fun buildWarnings(crns: List<String>, offenderSearchResultsByCrn: Map<String, List<SearchResponse>>) = buildList {
    if (crns.size > 1) add("CPR has multiple CRNs; no exact offender or probation details were selected")
    offenderSearchResultsByCrn.forEach { (crn, responses) ->
      when (responses.size) {
        1 -> Unit
        0 -> add("Offender Search returned no records for CPR CRN $crn")
        else -> add("Offender Search returned ${responses.size} records for CPR CRN $crn; expected exactly one")
      }
    }
  }

  private fun logEnrichmentResult(result: EnrichmentResult) {
    val matches = result.groupedOffenderMatches?.matches?.map {
      mapOf(
        "crn" to it.matchIdentifiers.crn,
        "pnc" to it.matchIdentifiers.pnc,
        "cro" to it.matchIdentifiers.cro,
        "matchType" to it.matchType,
        "confirmed" to it.confirmed,
        "rejected" to it.rejected,
      )
    }
    log.info(
      "Enrichment result source={} targetId={} status={} cprUUID={} offender={} probation={} matches={} warnings={} errors={}",
      result.sourceType,
      result.targetId,
      result.status,
      result.defendant?.cprUUID,
      result.offender,
      result.probation,
      matches,
      result.warnings,
      result.errors,
    )
  }

  private companion object {
    val log = LoggerFactory.getLogger(DefendantEnrichmentService::class.java)
  }
}
