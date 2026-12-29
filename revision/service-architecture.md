# Forest Service Architecture

## Runtime flow

```text
Browser / mobile
    -> Angular Forest workspace
    -> API Gateway /forests
    -> Eureka discovery
    -> forest-biodiversity-service
    -> PostgreSQL / PostGIS forest_db
```

The frontend uses the gateway origin, never a direct service port.

## Forest service responsibilities

- Forest zone CRUD.
- Species catalog CRUD.
- Zone/species association CRUD.
- Biodiversity observation creation and moderation.
- Map data: governorates, H3 cells, live GBIF occurrences, forest spots, fire alerts.
- Scheduled ingestion jobs with latest-run records.
- Incident history lookup through OpenFeign/Eureka.

## Database ownership

The Forest service owns `forest_db`. It does not query another service database.
Cross-service references are resolved through REST and Eureka.

## Authentication and roles

- Guest (not signed in): the map only.
- REPORTER: create observations; see approved records and their own, with status.
- OFFICER: every Forest feature: review observations, manage zones/species, run ingestion jobs.
- ADMIN: officer permissions, plus account administration in Keycloak.

See [roles-and-permissions.md](roles-and-permissions.md) for the full table.

The gateway removes client-supplied identity headers and adds verified
`X-User-Id` and `X-User-Role` values from Keycloak.

## Map behavior

- Leaflet uses real OSM/GIBS base layers.
- Governorate and delegation polygons come from the backend or bundled public boundary.
- GBIF occurrence points are category-aware.
- Forest spots use public OSM place coordinates.
- Fire alerts use NASA FIRMS records or clearly labelled test records.
- Anonymous users receive the public boundary and live GBIF fallback.

## Asynchronous Forest event

After a biodiversity observation is approved, the Forest service publishes
`BiodiversityObservationApproved` to RabbitMQ exchange `reverde.events` with
routing key `forest.observation.approved`.

The event is published after the database transaction commits. RabbitMQ failure
is logged and does not fail the approval HTTP request. The event has a unique
`eventId` for consumer deduplication.

The current Forest service is the producer only. A downstream service such
as Recovery can bind a durable queue to the routing key and process the event
later without a synchronous HTTP dependency.
