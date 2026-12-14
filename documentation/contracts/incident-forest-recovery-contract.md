# Synchronous communication: Forest, Incident and Recovery

## Implemented scope

These communications follow the teacher's [Chapter_06 OpenFeign example](https://github.com/badi3a/AWD-Training/tree/Chapter_06):
declare a Java client with `@FeignClient(name = "...")`, enable `@EnableFeignClients`,
inject the client into a service, and make the HTTP call before the local save when validation is needed.
Each service defines its own response DTO; JPA entities and database connections are not shared.
Analytics and ML integration are deferred. No asynchronous event flow was added in this increment.

| Caller | Provider | Provider's service-local endpoint | Purpose |
|---|---|---|---|
| Incident | Forest & Biodiversity | `GET /api/forest-zones/{id}` | Validate the zone before incident creation or a zone change |
| Incident | Forest & Biodiversity | `GET /api/forest-zones` | Fetch named choices for the web and mobile report dropdown |
| Forest & Biodiversity | Incident | `GET /api/incidents?forestZoneId={id}&status=VERIFIED` | View incident history for a forest zone; status is optional |
| Forest & Biodiversity | Incident | `GET /api/incidents/{incidentId}` | Read one incident's identity, status and zone |
| Recovery | Incident | `GET /api/incidents/{incidentId}` | Validate an incident before creating a recovery project |
| Recovery | Incident | `GET /api/incidents/{incidentId}/damage-assessments` | Read recorded field assessments for recovery planning |
| Recovery | Incident | `GET /api/incidents/{incidentId}/context` | Read the live forest-zone name plus the fire date and coordinates |

The provider owns and implements each endpoint. Consumers call it through their own Feign interface.
The existing Forest zone endpoint is reused. Incident's new `/api/incidents` routes are read-only
integration contracts; existing `/fire-incidents` and `/damage-assessments` CRUD routes remain available.

## Discovery and request paths

Eureka service names are `forest-biodiversity-service`, `incident-service`, and `recovery-service`.
Feign clients have no hardcoded host or port. Spring Cloud LoadBalancer selects an instance returned
by service discovery. Calls between backend services go directly to the selected provider; browser
and mobile requests enter through the API Gateway.

```text
Browser -> Gateway /incidents/fire-incidents
                   -> Incident -> Feign("forest-biodiversity-service") -> Forest zone read -> forest_db
                               -> validate -> save -> incident_db

Browser -> Gateway /forests/api/forest-zones/{id}/incidents
                   -> Forest -> Feign("incident-service") -> incident summaries -> incident_db

Browser -> Gateway /recovery/projects
                   -> Recovery -> Feign("incident-service") -> incident summary -> incident_db
                               -> validate -> save -> recovery_db
```

The basic Forest zone read and Incident summary/assessment reads use only their own databases.
They never call the consumer back, so these flows have no circular HTTP chain.
Each service still owns a separate database, even when PostgreSQL hosts all databases on port 5432.

## Incident summary contract

### Named forest-zone choices and Recovery context

The web and mobile Incident forms call `GET /incidents/api/forest-zones` through the Gateway.
Incident uses OpenFeign to call Biodiversity's existing `GET /api/forest-zones`, validates the
response, and returns choices sorted by name. Options display the name/governorate and submit
the numeric ID. Empty lists and unavailable Biodiversity have explicit messages and retry actions;
the form cannot submit an unavailable choice. Incident still validates the selected ID on save.
Listing existing incidents remains available if Biodiversity is down, with ID labels as a fallback.

`GET /api/incidents/{incidentId}/context` returns, for example:

```json
{"id":31,"status":"VERIFIED","forestZoneId":7,"forestZoneName":"Ain Draham","fireDate":"2026-01-01","latitude":36.95,"longitude":8.75}
```

The name is retrieved live from Biodiversity through OpenFeign. Coordinates are the **fire's location**
stored in Incident, not Biodiversity's forest-zone reference coordinates. No name copy or database
migration is introduced; renaming a zone is reflected on the next successful lookup.
This context route returns 404 if the incident or its forest zone no longer exists, 502 for invalid
provider data and 503 when Biodiversity is unavailable. The compact summary below stays local.

Recovery exposes `GET /projects/{projectId}/incident-context`, calls Incident's context endpoint,
and checks that the returned IDs match the local project. A changed zone returns 409 rather than
silently relabeling the project. CLOSED incidents remain readable here; only **creation** requires
VERIFIED. Malformed/unavailable upstream context is reported as 502/503. Recovery has no direct
Biodiversity client. Its web detail view displays the name/date/fire coordinates with an independent
loading/error/retry state; existing project and planting reads do not depend on context availability.

Through the gateway:

```http
GET http://localhost:18080/incidents/api/forest-zones
GET http://localhost:18080/incidents/api/incidents/31/context
GET http://localhost:18080/recovery/projects/{projectUuid}/incident-context
```

The longer context lookup can involve two Feign calls (Recovery -> Incident -> Biodiversity).
It is separate from project validation and local summary reads, so Biodiversity incident-history
lookups do not call back into Biodiversity.

### Compact validation summary

`GET /api/incidents/31` returns HTTP 200:

```json
{"id":31,"status":"VERIFIED","forestZoneId":7}
```

Both IDs are positive JSON integers (`Long`). Status is `REPORTED`, `VERIFIED` or `CLOSED`.
An unknown incident returns 404. The collection endpoint returns an array of the same objects,
optionally filtered by `forestZoneId` and/or `status`. No matches returns `[]`.
It does not validate the zone remotely. Invalid query values return 400.

The assessment endpoint returns an array:

```json
[{"id":5,"incidentId":31,"burnedAreaHa":2.5,"severity":"HIGH","notes":"Field review"}]
```

An existing incident with no assessments returns `[]`; an unknown incident returns 404.
The assessments are the existing stored records, not generated estimates or ML predictions.

## Business rules and failures

**Incident creation:** Forest must confirm the requested zone exists before Incident saves a record.
A zone change on update is also validated. An update retaining the same zone makes no remote call.
Existing Incident reads, status changes and damage CRUD remain independent of Forest availability.

**Biodiversity views:** `GET /api/forest-zones/{zoneId}/incidents` first checks the zone locally,
then fetches Incident summaries. Optional `status` filters are forwarded. The single-incident route
`GET /api/forest-zones/{zoneId}/incidents/{incidentId}` returns 404 if the incident belongs to another zone.
These routes read Incident data live and do not copy it into `forest_db`.

**Recovery creation:** `POST /projects` first validates required fields, positive numeric reference IDs,
and dates. It then fetches Incident's summary and requires status **VERIFIED** and a matching zone.
REPORTED and CLOSED currently return 409, following the agreed contract requiring VERIFIED.
An eligible CLOSED incident would require an explicit future contract change.
The existing Recovery request uses strings for references (for example `"incidentId":"31"`);
the service parses them to positive numbers for Feign and preserves the existing database schema.
Successful creation returns 201 and the saved project's UUID.

`GET /projects/{projectId}/damage-assessments` finds the local project and requests assessments for
its stored incident ID. It returns `[]` if none exist. Existing project listing/details/status and
planting operations do not depend on Incident being reachable. Existing rows are not rewritten;
an old project with a nonnumeric incident reference returns 409 on the assessment lookup.

| Status | Meaning |
|---|---|
| 400 | Invalid local input, reference ID, date or status filter |
| 404 | Requested local resource or provider's incident/zone does not exist |
| 409 | Recovery incident not VERIFIED, zone mismatch, or unusable legacy project reference |
| 502 | Provider returned malformed JSON or an inconsistent/incomplete contract payload |
| 503 | Provider unavailable, no discovered instance, connection failure, timeout, or other provider HTTP failure |

Errors use Spring `ProblemDetail`, including a readable `detail`. Failed remote validation occurs
before entity mutation/save. It does not create a placeholder incident or recovery project.
This is validation at request time, not a distributed database transaction: later incident status
changes or zone deletion do not automatically update dependent records. Authentication and officer
authorization are not introduced here.

OpenFeign default connect timeout is 2 seconds and read timeout is 3 seconds, with no automatic retry.
LoadBalancer's extra cache is disabled because Eureka already caches its registry.
Changes to provider availability may still take time to appear in Eureka's client registry.

## Files to explain during validation

For each of the three services:

- `pom.xml`: OpenFeign and LoadBalancer dependencies, using the existing Spring Cloud BOM.
- `*Application.java`: `@EnableFeignClients`.
- `client/`: Feign HTTP interfaces and consumer-owned response records.
- `application.yml`: Eureka service name and Feign timeouts.

Incident: `ForestZoneLookup`, `FireIncidentService`, `IncidentReadController`, and `dto/IncidentSummary`.
Forest: `ForestIncidentService` and `ForestIncidentController`.
Recovery: `IncidentLookup`, `RecoveryProjectService`, and `RecoveryProjectController`.
Gateway routes are already present in `Backend/api-gateway/src/main/resources/application.yml`:
`/forests/**`, `/incidents/**`, `/recovery/**`, each with `StripPrefix=1` and an `lb://` URI.
No extra gateway route is needed for the new nested paths.

## Run and demonstrate

1. Start the service-owned databases and Eureka (8761).
2. Reload Maven in IntelliJ, then start Forest (8081), Incident (8083), Recovery (8084), and Gateway (18080).
   Restart existing app processes after recompiling so they serve the new code.
3. Confirm the three service names are UP in Eureka. Use host-run services together for the standard
   local setup. Container callers also need every advertised Eureka hostname/port reachable from their
   container; `localhost` inside a container refers to that container.
4. Open [Gateway Swagger](http://localhost:18080/swagger-ui.html), select Forest, Incident or Recovery.
   Direct Swagger is at `http://localhost:<service-port>/swagger-ui.html`.
5. Import `documentation/postman/Reverde-Incident-Communications.postman_collection.json` into Postman.
   Requests use `gatewayUrl=http://localhost:18080`. Run them in order to create demo records; the
   collection saves their IDs as collection variables. Existing database records are not removed.
6. Create a zone, report an incident, and read its summary and forest history. Recovery creation while
   REPORTED must return 409. Mark the incident VERIFIED, record an assessment, and create its recovery
   project. Fetch the project's assessments. A nonexistent zone must fail incident creation with 404.
7. For an availability demonstration, stop **all** Incident instances, allow registry refresh, and try
   the forest incident-history route or new Recovery creation: expect 503. Basic Forest zone reads and
   existing Recovery project reads still work. Restart Incident afterwards.

Example gateway reads:

```http
GET http://localhost:18080/incidents/api/incidents/31
GET http://localhost:18080/incidents/api/incidents?forestZoneId=7&status=VERIFIED
GET http://localhost:18080/forests/api/forest-zones/7/incidents
GET http://localhost:18080/recovery/projects/{projectUuid}/damage-assessments
```

## Automated verification

Run `./mvnw.cmd test` from each of the three module directories. Default tests use isolated H2 databases,
not project PostgreSQL data. Communication tests exercise real Feign HTTP requests through Spring
Cloud's discovery and LoadBalancer using local HTTP stub providers registered by SimpleDiscoveryClient
(Eureka is disabled only in tests). They cover the route/payload contracts, success, unknown resources,
unavailability, malformed responses, rejected Recovery statuses/zone mismatches, no writes on failed
validation, filtered history, and local reads without circular dependency calls. These tests do not
claim to test a running Eureka server or real production network availability.
