# hmpps-court-case-enrichment-worker

[![Ministry of Justice Repository Compliance Badge](https://github-community.service.justice.gov.uk/repository-standards/api/hmpps-court-case-enrichment-worker/badge?style=flat)](https://github-community.service.justice.gov.uk/repository-standards/hmpps-court-case-enrichment-worker)
[![Docker Repository on ghcr](https://img.shields.io/badge/ghcr.io-repository-2496ED.svg?logo=docker)](https://ghcr.io/ministryofjustice/hmpps-court-case-enrichment-worker)
[![API docs](https://img.shields.io/badge/API_docs_-view-85EA2D.svg?logo=swagger)](https://court-case-enrichment-worker-dev.hmpps.service.justice.gov.uk/swagger-ui/index.html)

Template github repo used for new Kotlin based projects.

# Instructions

If this is a HMPPS project then the project will be created as part of bootstrapping -
see [hmpps-project-bootstrap](https://github.com/ministryofjustice/hmpps-project-bootstrap). You are able to specify a
template application using the `github_template_repo` attribute to clone without the need to manually do this yourself
within GitHub.

This project is community managed by the mojdt `#kotlin-dev` slack channel.
Please raise any questions or queries there. Contributions welcome!

Our security policy is located [here](https://github.com/ministryofjustice/hmpps-court-case-enrichment-worker/security/policy).

Documentation to create new service is located [here](https://tech-docs.hmpps.service.justice.gov.uk/creating-new-services/).

## Creating a Cloud Platform namespace

When deploying to a new namespace, you may wish to use the
[templates project namespace](https://github.com/ministryofjustice/cloud-platform-environments/tree/main/namespaces/live.cloud-platform.service.justice.gov.uk/hmpps-templates-dev)
as the basis for your new namespace. This namespace contains both the kotlin and typescript template projects,
which is the usual way that projects are setup.

Copy this folder and update all the existing namespace references to correspond to the environment to which you're deploying.

If you only need the kotlin configuration then remove all typescript references and remove the elasticache configuration.

To ensure the correct github teams can approve releases, you will need to make changes to the configuration in `resources/service-account-github` where the appropriate team names will need to be added (based on [lines 98-100](https://github.com/ministryofjustice/cloud-platform-environments/blob/main/namespaces/live.cloud-platform.service.justice.gov.uk/hmpps-templates-dev/resources/serviceaccount-github.tf#L98) and the reference appended to the teams list below [line 112](https://github.com/ministryofjustice/cloud-platform-environments/blob/main/namespaces/live.cloud-platform.service.justice.gov.uk/hmpps-templates-dev/resources/serviceaccount-github.tf#L112)). Note: hmpps-sre is in this list to assist with deployment issues.

Submit a PR to the Cloud Platform team in [#ask-cloud-platform](https://moj.enterprise.slack.com/archives/C57UPMZLY).
Further instructions from the Cloud Platform team can be found in the [Cloud Platform User Guide](https://user-guide.cloud-platform.service.justice.gov.uk/#cloud-platform-user-guide)

## Renaming from HMPPS Court Case Enrichment Worker - github Actions

Once the new repository is deployed. Navigate to the repository in github, and select the `Actions` tab.
Click the link to `Enable Actions on this repository`.

Find the Action workflow named: `rename-project-create-pr` and click `Run workflow`. This workflow will
execute the `rename-project.bash` and create Pull Request for you to review. Review the PR and merge.

Note: ideally this workflow would run automatically however due to a recent change github Actions are not
enabled by default on newly created repos. There is no way to enable Actions other then to click the button in the UI.
If this situation changes we will update this project so that the workflow is triggered during the bootstrap project.
Further reading: <https://github.community/t/workflow-isnt-enabled-in-repos-generated-from-template/136421>

The script takes six arguments:

### New project name

This should start with `hmpps-` e.g. `hmpps-prison-visits` so that it can be easily distinguished in github from
other departments projects. Try to avoid using abbreviations so that others can understand easily what your project is.

### Slack channel for release notifications

By default, release notifications are only enabled for production. The circleci configuration can be amended to send
release notifications for deployments to other environments if required. Note that if the configuration is amended,
the slack channel should then be amended to your own team's channel as `dps-releases` is strictly for production release
notifications. If the slack channel is set to something other than `dps-releases`, production release notifications
will still automatically go to `dps-releases` as well. This is configured by `releases-slack-channel` in
`.circleci/config.yml`.

### Slack channel for pipeline security notifications

Ths channel should be specific to your team and is for daily / weekly security scanning job results. It is your team's
responsibility to keep up-to-date with security issues and update your application so that these jobs pass. You will
only be notified if the jobs fail. The scan results can always be found in circleci for your project. This is
configured by `alerts-slack-channel` in `.circleci/config.yml`.

### Non production kubernetes alerts

By default Prometheus alerts are created in the application namespaces to monitor your application e.g. if your
application is crash looping, there are a significant number of errors from the ingress. Since Prometheus runs in
cloud platform AlertManager needs to be setup first with your channel. Please see
[Create your own custom alerts](https://user-guide.cloud-platform.service.justice.gov.uk/documentation/monitoring-an-app/how-to-create-alarms.html)
in the Cloud Platform user guide. Once that is set up, the `custom severity label` can be used for
`alertSeverityOverride` in the `helm_deploy/values-*.yaml` configuration. The existing overrides preserve this
service's custom alert routing. Without an override, the chart uses `hmpps_alerts_prod` for production and
`hmpps_alerts_nonprod` for other environments, with alerts forwarded through the HMPPS Slack relay.

Normally it is worth setting up two separate labels and therefore two separate slack channels - one for your production
alerts and one for your non-production alerts. Using the same channel can mean that production alerts are sometimes
lost within non-production issues.

### Production kubernetes alerts

This is the severity label for production, determined by the `custom severity label`. See the above
[Non production kubernetes alerts section](non-production-kubernetes-alerts) for more information. This is configured in `helm_deploy/values-prod.yaml`.

### Product ID

This is so that we can link a component to a product and thus provide team and product information in the Developer
Portal. Refer to the developer portal at <https://developer-portal.hmpps.service.justice.gov.uk/products> to find your
product id. This is configured in `helm_deploy/<project_name>/values.yaml`.

## Manually branding from template app

Run the `rename-project.bash` without any arguments. This will prompt for the six required parameters and create a PR.
The script requires a recent version of `bash` to be installed, as well as GNU `sed` in the path.

## Common Kotlin patterns

Many patterns have evolved for HMPPS Kotlin applications. Using these patterns provides consistency across our suite of
Kotlin microservices and allows you to concentrate on building your business needs rather than reinventing the
technical approach.

Documentation for these patterns can be found in the [HMPPS tech docs](https://tech-docs.hmpps.service.justice.gov.uk/common-kotlin-patterns/).
If this documentation is incorrect or needs improving please report to [#ask-prisons-digital-sre](https://moj.enterprise.slack.com/archives/C06MWP0UKDE)
or [raise a PR](https://github.com/ministryofjustice/hmpps-tech-docs).

## Validating a deployment

Enrichment logs include the MDC field `enrichmentSource`: `public-rest-api` for enrichment
API requests, `cpr-match-updated-queue` for CPR match-updated messages, and
`enrich-defendants-batch` for the defendant enrichment batch job. The source is
propagated to reactive downstream-client logs.

### CPR match-updated listener

When enabled, the listener deserializes the SNS envelope and its JSON `Message`
into a typed match-updated event, including all person identifiers. Identifier
types are preserved as received; a CRN is not required. The listener logs at INFO
whether an event contains a `defendantId` or `cId`, or is ignored because it has
neither. Logs include the SNS message ID and counts, not identifier values.
For relevant events, it enriches and persists each supported identifier using the
same processing as the batch job, without a batch job ID. A CCS persistence 404
is logged without a stack trace and the missing target is skipped; remaining
identifiers are still processed and the message can be acknowledged. Batch jobs
also skip persistence 404s, excluding skipped targets from persisted results.
Invalid messages and all other enrichment
or persistence failures fail processing so the message can be retried.
Retries may repeat work already completed for earlier identifiers.
It also sends `PiCCprMatchUpdatedRelevant` or `PiCCprMatchUpdatedIgnored` custom
events to Application Insights, with the SNS message ID and any `defendantIds`
and `cIds` as comma-separated values. These identifier values are personal data;
the events do not include CRNs or prison numbers. They represent message
deliveries, not completed enrichment, and retries can produce duplicate events.

### Defendant enrichment batch job

The generic-service CronJob starts the application with `BATCH_ENABLED=true` and
`BATCH_TYPE=ENRICH_DEFENDANTS`, runs defendant enrichment, then closes the application.
The configured schedules use Europe/London time: 07:00 in dev and preprod, and
03:00 in prod. Dev and prod schedules are suspended; preprod is enabled.
Once deployed, a suspended job can be run manually, for example:

```bash
kubectl create job --from=cronjob/enrichment-worker-enrich-defendants enrichment-worker-enrich-defendants-manual-<user>
```

Configure the comma-separated
`DEFENDANT_ENRICHMENT_COURT_CODES` environment variable separately in each
`helm_deploy/values-<environment>.yaml` file. The job fails when invoked if the
list is missing or contains a blank court code. Common Platform and Libra
enrichment are enabled.

The workflow fetches all Common Platform defendant IDs and Libra cIDs from CCS
in one request per source and court for 14 days starting today: `fromDate` is today
(inclusive) and `toDate` is today plus 14 days (exclusive).
`EnrichmentTargetService` owns these CCS target calls. Courts are processed in
configuration order. For each court,
the worker fetches both target lists, then enriches and posts each target to CCS
before moving to the next court, including `NO_MATCH` and `NEEDS_REVIEW` outcomes.
CCS target-fetch, enrichment, and persistence failures fail the job.

The enrichment implementation processes Common Platform and then Libra targets synchronously
using `DefendantEnrichmentService`,
keeping Common Platform and Libra CPR lookups separate. CPR CRNs are looked up in
Offender Search once per distinct CRN per target. No name-based `/match` fallback
is performed; this follows CCM's existing `CprService`.

Enrichment builds clean results.
Defendant sex uses the CPR code to produce `MALE`, `FEMALE`, `NOT_KNOWN`, or
`NOT_SPECIFIED` in both the enrichment response and CCS persistence request.
An absent code remains null; an unrecognised code is logged and mapped to `NOT_KNOWN`.
A CPR 404 produces `NO_MATCH`. A CPR record without
CRNs still enriches defendant details. Multiple CRNs or zero/multiple Offender
Search responses produce `NEEDS_REVIEW` with candidate matches, but no selected
offender or probation details. Only one CPR CRN with exactly one search response
supplies those details. Grouped matches use `NAME_DOB_ALIAS`, with confirmed and
rejected both false, and use the first search response for candidate PNC/CRO,
matching the existing CCM behavior.

Downstream errors, empty successful response bodies, invalid dates, blank CRNs,
and inconsistent exact-match identifiers fail the job instead of becoming
`NO_MATCH`. Processing stops on the first error. Earlier acknowledged writes are
not rolled back if a later target fails.
Kubernetes can retry a failed batch Job, and a retry may repeat writes already
accepted by CCS. Suspending the schedule does not prevent retries of a manually
started Job; agree replay and idempotency behaviour before running it.

`GET /ping` returns HTTP 200 with the following JSON for a valid HMPPS Auth bearer token.
No specific role is required. Requests without a valid token return HTTP 401.

```json
{"message":"HMPPS Court Case Enrichment Worker is running"}
```

Set `TOKEN` to an access token from HMPPS Auth for the environment being checked:

```bash
curl --fail-with-body -H "Authorization: Bearer $TOKEN" \
  https://court-case-enrichment-worker-dev.hmpps.service.justice.gov.uk/ping

curl --fail-with-body -H "Authorization: Bearer $TOKEN" \
  https://court-case-enrichment-worker-preprod.hmpps.service.justice.gov.uk/ping
```

The existing ingress IP allowlists still apply. This endpoint confirms that the application
is responding; use `/health` to check its dependencies.

## Running the application locally

### Offender Search client

`OffenderSearchClient.match(MatchRequest)` posts JSON to `/match`.
`search(crn)` posts a typed JSON request to `/search`, deserializes the response
array, and returns a `SearchResponses` wrapper. API models do not include the
other service's domain conversions or application-side match probability.
Callers supply the match request; the other service's domain-dependent factory
has not been copied.

Both operations use the `offender-search-client` OAuth client-credentials
registration, a 10-second timeout per attempt, and the shared `http-client.retry`
settings (exponential backoff with jitter) for transport errors, timeouts, and HTTP 5xx responses.
HTTP 4xx (including 429), malformed responses, and empty response bodies are
propagated without retrying. A JSON `[]` is a valid empty search result.
Retry logs do not include personal data or request bodies.

CPR and Offender Search calls log a DEBUG start and completion with the operation,
a per-call correlation ID, and elapsed milliseconds (including retries). CPR
completion distinguishes `RECORD_RECEIVED` from `NOT_FOUND`; Offender Search
completion includes the result count, including zero results. Completion is logged
only after the response is successfully decoded. Final failures log a WARN with
the exception type and downstream HTTP status when available; token-acquisition
and transport failures may have no downstream status. These logs exclude
identifiers, payloads, credentials, tokens, and exception messages.

Each job emits one INFO connector summary for CPR and one for Offender Search,
including when the run fails partway through. Summaries include the run ID, logical
call count, completed calls, empty results, final failures, and cumulative call time
(including retries). CPR `emptyResults` counts not-found responses; Offender Search
counts successful responses containing zero results. A connector with zero calls
was not exercised. Retries are not counted as additional logical calls.
Enable `logging.level.ServiceClientLogging=DEBUG` temporarily for per-call detail.

Helm `namespace_secrets` maps the Offender Search, Court Case Service, and
Person Record Search client ID and secret variables to the
`nomis-oauth-client-id` and `nomis-oauth-client-secret` keys in
`hmpps-court-case-enrichment-worker-secrets`. That secret must exist in the
worker's namespace in each deployed environment.
The registration name `offender-search-client` is an internal alias; it does
not need to match the registration name used by Court Case Service.
The worker requests service-only client-credentials tokens from
`${hmpps-auth.url}/oauth/token`, without a username. The OAuth client must
support requests without a username and have access to Offender Search.
Do not use a username-required client or fabricate a user identity for the batch.
Preprod and prod require these variables at startup.
Local dev credentials are placeholders and must be overridden for live calls.
`OFFENDER_SEARCH_BASE_URL` is configured for each environment in Helm.

### Court Case Service client

`CourtCaseServiceClient.getDefendantIds` and `getCids` fetch all targets from
`/enrichment-targets/defendant-ids` and `/enrichment-targets/cids` respectively.
Both require an inclusive `fromDate`, exclusive `toDate`, and a single `courtCode`.

Requests use a service token obtained from HMPPS Auth with the
`court-case-service-client` OAuth registration, not the caller's bearer token.
Before deploying, provision this worker's own credentials and map them to
`COURT_CASE_SERVICE_CLIENT_ID` and `COURT_CASE_SERVICE_CLIENT_SECRET` through
Helm `namespace_secrets` from `hmpps-court-case-enrichment-worker-secrets`.
Preprod and prod require these variables at startup.
The local `dev` profile has placeholder credentials that must be overridden
to call the deployed service.

`COURT_CASE_SERVICE_BASE_URL` is configured per environment in Helm.
`court-case-service.timeout` defaults to 10 seconds per attempt.
Transport failures, timeouts, and HTTP 5xx responses are retried using the shared `http-client.retry` settings;
other HTTP errors and malformed/empty responses are propagated.

#### Enrichment persistence

`CourtCaseServiceClient.persistEnrichmentResult(PersistEnrichmentResultRequest)`
posts one clean result per target using the same CCS service OAuth registration.
The path is **`POST /enrichment-results`**, configurable with
`court-case-service.post-enrichment-url`. The batch job calls this method
immediately after enriching each target.

The request distinguishes `COMMON_PLATFORM` defendant IDs from `LIBRA` cIDs
using `sourceType` and `targetId`. It carries an enrichment status, normalized
defendant details (CPR UUID, name, date of birth, sex, address), offender identifiers,
probation details (including termination date and pre-sentence activity), and
grouped CRN matches with normalized aliases and confirmation/rejection flags.
It also includes warnings, errors, `enrichedBy`, and an optional `jobRunId`.
No raw CPR or Offender Search response objects are part of the contract.

Any 2xx response acknowledges the write; the response body is discarded.
Non-2xx responses, including redirects, and transport/timeouts are propagated.
Rejected HTTP writes are logged with `sourceType` and `targetId` (the Common Platform
defendantId or Libra cId) to identify the failing target. These identifiers are
personal data; response bodies remain excluded from logs.
Writes have a 60-second default timeout and **no automatic retries** because CCS write
idempotency is not defined. A timeout may mean the write succeeded at CCS; do not
blindly replay it.

Before production use, confirm the accepted statuses, null/omitted
field semantics (preserve versus clear), missing-CPR behavior, protection of
existing confirmed matches, and idempotency with CCS. In particular, the current
`CprService` preserves existing date of birth and address when CPR supplies no
replacement; a nullable DTO alone does not define that update behavior.

The application comes with a `dev` spring profile that includes default settings for running locally. This is not
necessary when deploying to kubernetes as these values are included in the helm configuration templates -
e.g. `values-dev.yaml`.

There is also a `docker-compose.yml` that can be used to run a local instance of the template in docker and also an
instance of HMPPS Auth (required if your service calls out to other services using a token).

```bash
docker compose pull && docker compose up
```

will run the application and HMPPS Auth within a local docker instance.

### Running the application in Intellij

```bash
docker compose pull && docker compose up --scale hmpps-court-case-enrichment-worker=0
```

will just start a docker instance of HMPPS Auth. The application should then be started with a `dev` active profile
in Intellij. Set `DEFENDANT_ENRICHMENT_COURT_CODES` in the run configuration
to a comma-separated list such as `B03DE,B06IS,B20BL,B47CL` to run the job.

### Building and running the docker image locally

The `Dockerfile` relies on the application being built first. Steps to build the docker image:
1. Build the jar files
```
./gradlew clean assemble
```
2. Copy the jar files to the base directory so that the docker build can find them
```
cp build/libs/*.jar .
```
3. Build the docker image with required arguments
```
docker build --build-arg GIT_REF=21345 --build-arg GIT_BRANCH=bob --build-arg BUILD_NUMBER=$(date '+%Y-%m-%d') .
```
4. Run the docker image, setting the auth url so that it starts up
```
docker run -e HMPPS_AUTH_URL="https://sign-in-dev.hmpps.service.justice.gov.uk/auth" <sha from step 3>
```
