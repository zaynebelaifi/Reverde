# Forest API Endpoints

All browser paths use the gateway prefix `/forests`. The service-local path is
shown below. Access per role: [roles-and-permissions.md](roles-and-permissions.md).

## Forest zones

| Method | Service path | Purpose |
|---|---|---|
| GET | `/api/forest-zones` | List zones |
| POST | `/api/forest-zones` | Create zone |
| GET | `/api/forest-zones/{id}` | Get zone |
| PUT | `/api/forest-zones/{id}` | Update zone |
| DELETE | `/api/forest-zones/{id}` | Delete unused zone |
| GET | `/api/forest-zones/{id}/species` | List linked species |
| POST | `/api/forest-zones/{id}/species` | Link species |
| DELETE | `/api/forest-zones/{id}/species/{speciesId}` | Remove link |

## Species

| Method | Service path | Purpose |
|---|---|---|
| GET | `/api/species` | List species |
| POST | `/api/species` | Create species |
| GET | `/api/species/{id}` | Get species |
| PUT | `/api/species/{id}` | Update species |
| DELETE | `/api/species/{id}` | Delete unused species |

## Observations

| Method | Service path | Purpose |
|---|---|---|
| GET | `/api/biodiversity-observations` | Role-filtered observation list |
| POST | `/api/biodiversity-observations` | Submit observation |
| POST | `/api/biodiversity-observations/{id}/review` | OFFICER/ADMIN approve or deny |

## Map

| Method | Service path | Purpose |
|---|---|---|
| GET | `/api/v1/forest/map/boundaries` | Governorate boundary dataset |
| GET | `/api/v1/forest/map/areas?level=` | Governorate or delegation GeoJSON |
| GET | `/api/v1/forest/map/hexes` | H3 metric cells |
| GET | `/api/v1/forest/map/cell/{h3}` | Cell detail |
| GET | `/api/v1/forest/map/live-species` | Stored GBIF occurrences |
| GET | `/api/v1/forest/map/fire-hotspots?days=` | NASA FIRMS or test fire alerts |
| GET | `/api/v1/forest/map/search?q=` | Search areas, zones, and species |
| GET | `/api/v1/forest/map/top` | Ranked cells |
| GET | `/api/v1/forest/map/export` | CSV or GeoJSON export |

## Ingestion administration

| Method | Service path | Purpose |
|---|---|---|
| GET | `/api/v1/forest/admin/jobs` | Jobs, schedules, enabled state, latest runs |
| POST | `/api/v1/forest/admin/jobs/{job}/run` | OFFICER/ADMIN manual run |

## Communication-matrix audit

- C1 `incident-service -> forest-biodiversity-service GET /api/forest-zones`: implemented.
- C2 `incident-service -> forest-biodiversity-service GET /api/forest-zones/{id}`: implemented.
- C3 `forest-biodiversity-service -> incident-service GET /api/incidents`: implemented and tested.
- C4 `forest-biodiversity-service -> incident-service GET /api/incidents/{id}`: implemented and tested.
- C16 is listed as proposed in the contract document and is not an implemented Forest obligation.

## Asynchronous event

| Exchange | Routing key | Event |
|---|---|---|
| `reverde.events` | `forest.observation.approved` | `BiodiversityObservationApproved` |

The event is emitted after an observation is approved. It is not emitted for
pending observations or denied observations.
