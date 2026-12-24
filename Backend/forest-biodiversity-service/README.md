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
- Database: PostGIS `forest_db` on host port 5433; Flyway owns the production schema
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

For example, `GET http://localhost:18080/forests/api/forest-zones` is routed through Eureka and the gateway load balancer.
Errors use RFC 7807 problem responses. A zone or species referenced by an observation must exist. RabbitMQ events and
JWT authentication shown in the architecture diagrams are proposed integrations and are not enabled in this increment.

For the combined local project, initialize the shared server using
`Backend/scripts/Initialize-Databases.ps1` from the repository root. This service selects its
own database on port 5432. Its standalone Compose instructions are an optional alternative.
