# Forest Biodiversity Service

## Synchronous incident lookups

`GET /api/forest-zones/{zoneId}/incidents?status=VERIFIED` lists live incident summaries;
the status filter is optional. `GET /api/forest-zones/{zoneId}/incidents/{incidentId}` reads
one incident and checks it belongs to the zone. Both use OpenFeign, Eureka and LoadBalancer
to call `incident-service`. Basic zone reads stay local, so Incident's zone validation does
not create a circular call. See the [communication contract](../../documentation/contracts/incident-forest-recovery-contract.md)
and the dedicated Postman collection for a complete demonstration.

Purpose: manage forest zones, the species catalog, zone-species links, and biodiversity observations.

- Owner: Omar
- Default port: 8081 (local stack with offset 10000: 18081)
- Database: PostGIS `forest_db` on host port 5434 (`FOREST_DB_PORT`); Flyway owns the production schema
- Demo run without Docker: `./mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=demo` (H2, visibly labelled DEMO data)
- Run from `Backend`: `./run-all.bat -InstallPython`
- Direct Swagger UI: http://localhost:8081/swagger-ui.html
- Gateway Swagger UI: http://localhost:18080/swagger-ui.html, select Forest & Biodiversity
- Eureka dashboard: http://localhost:8761/
- Eureka service name: forest-biodiversity-service

## Map demo

With the `demo` profile running, the map GeoJSON is available at
`http://localhost:8081/api/v1/forest/map/hexes?res=5&metric=biodiversityScore`.
The Angular client is `http://localhost:4200/#/forests`. Demo records are not real measurements.

## Domain endpoints

All browser/mobile requests go through the Gateway prefix `/forests`; the Gateway strips that prefix and uses
Eureka's `lb://FOREST-BIODIVERSITY-SERVICE` route. Service-local paths are:

| Method | Path | Purpose |
|---|---|---|
| GET, POST | `/api/forest-zones` | List or create a zone |
| GET, PUT, DELETE | `/api/forest-zones/{id}` | Read, update, or delete an unused zone |
| GET, POST | `/api/forest-zones/{id}/species` | List/link species in a zone |
| DELETE | `/api/forest-zones/{id}/species/{speciesId}` | Remove a link without observations |
| GET, POST | `/api/species` | List or create catalog species |
| GET, PUT, DELETE | `/api/species/{id}` | Read, update, or delete an unused species |
| GET | `/api/biodiversity-observations?forestZoneId={id}` | List observations, optionally filtered |
| POST | `/api/biodiversity-observations` | Record an observation; returns 201 and `Location` |
| POST | `/api/biodiversity-observations/{id}/review` | OFFICER/ADMIN approve or deny a reporter observation |
| GET | `/api/v1/forest/admin/jobs` | List cron schedules, enabled state, and latest ingestion runs |
| POST | `/api/v1/forest/admin/jobs/{job}/run` | OFFICER/ADMIN manual run; scheduled jobs remain controlled by environment configuration |

For example, `GET http://localhost:18080/forests/api/forest-zones` is routed through Eureka and the gateway load balancer.
Errors use RFC 7807 problem responses. A zone or species referenced by an observation must exist.
Gateway JWT validation and Forest role enforcement are enabled. Approved biodiversity
observations publish `BiodiversityObservationApproved` asynchronously to the shared
`reverde.events` topic exchange using routing key `forest.observation.approved`.
The event is sent after the database transaction commits. RabbitMQ outage is logged
and does not undo the approval or fail the HTTP response.

The event envelope contains `eventId`, `type`, `occurredAt`, observation/zone/species
IDs, observed time, submitter ID, and reviewer ID/name. It contains no password or
other personal account data. A consumer can deduplicate on `eventId`.

## Real-data ingestion

The service has scheduled adapters for boundaries, GBIF occurrences, forests/protected areas,
land cover, tree-cover loss, fire hotspots, and H3 aggregation. Their cron expressions use
the `Africa/Tunis` zone and can be overridden by `FOREST_JOB_*` variables.

GBIF, OpenStreetMap Overpass, ESA WorldCover and Hansen tree-loss adapters are implemented.
See [raster setup, source attribution and sampling limits](ingestion/README.md).
An OFFICER or ADMIN can trigger GBIF from
the Forest workspace or with `POST /api/v1/forest/admin/jobs/species-occurrences-sync/run`.
Manual runs intentionally bypass the schedule-enable flag, so an administrator can verify
the adapter without changing the server environment. The GBIF cron is enabled by default;
set `FOREST_JOB_SPECIES_OCCURRENCES_SYNC_ENABLED=false` to disable scheduled execution.

Useful variables:

- `FOREST_GBIF_PAGE_SIZE` (default `100`)
- `FOREST_GBIF_MAX_ROWS` (default `500`)
- `FOREST_JOB_SPECIES_OCCURRENCES_SYNC_ENABLED`
- `FOREST_JOB_SPECIES` (cron expression)

## Fire alerts

The `fire-hotspots-sync` adapter reads NASA FIRMS VIIRS detections for Tunisia.
It requires `FIRMS_MAP_KEY` and stores only the source ID, time, coordinates,
confidence, satellite, brightness, fire radiative power, and day/night flag.

The map endpoint is `GET /api/v1/forest/map/fire-hotspots?days=2`.
The frontend shows a pulsing red marker, an alert banner, and a detail card.
The UI labels these records as satellite detections, not confirmed incidents.

When `FIRMS_MAP_KEY` is absent, the job records a configuration message. Real detections
and synthetic test alerts are counted separately; tests are hidden by default.

Forest uses its dedicated PostGIS container. From the repository root, run
`docker compose -f Backend/docker-compose.yml up -d --wait forest-db`.
The default host port is 5434; ordinary PostgreSQL on 5432 cannot replace PostGIS.
`FOREST_DB_URL` may select another existing PostGIS database.
