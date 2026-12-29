# ReVerde launch verification — 2026-12-26

## Result

The platform was launched successfully after fixing one startup defect: `forest-db`
was declared in `Backend/docker-compose.yml` but was never started by
`Backend/scripts/Start-Reverde.ps1`. The Forest biodiversity service therefore
failed on its first launch with `Connection to localhost:5433 refused`.

The startup script now starts and waits for `forest-db` before initializing the
application databases.

## Verification

- C: drive: approximately 2.87 GB free after image pulls and builds.
- Docker Desktop: recovered; `docker ps` works.
- Healthy infrastructure at shutdown:
  - Forest PostgreSQL: `localhost:5433`
  - Resource PostgreSQL: `localhost:5432`
  - RabbitMQ: `localhost:5672`
  - Keycloak container: `localhost:8180` mapped and reported healthy by Docker
- Frontend tests: 22 passed.
- Frontend web build: passed.
- Backend Maven tests: all eight service modules exited successfully.
- Repository black-box verification:
  - Seven routed APIs: passed.
  - Resource inventory: passed (`11` equipment items, `385` available units).
  - Gateway unauthenticated incident check: passed (`401`).
  - Keycloak realm check: failed because the HTTP endpoint timed out, although
    the container health check reported healthy.

## Forest API checks through the gateway

The following returned HTTP 200:

- `/forests/hello`
- `/forests/api/forest-zones`
- `/forests/api/species`
- `/forests/api/biodiversity-observations`
- `/forests/api/v1/forest/map/boundaries`
- `/forests/api/v1/forest/map/areas`
- `/forests/api/v1/forest/map/live-species`

The list endpoints returned empty arrays because the newly initialized database
contains no application records. The map endpoints returned data successfully.
No separate `protected-area` route is present in the current Forest OpenAPI
contract; protected-area metrics are fields in the map data.

## Remaining action

Free at least 10–20 GB on C: before another full launch. Investigate the
Keycloak HTTP timeout after storage cleanup/restart. Docker data was not reset;
the backup remains at `C:\Users\User\Desktop\docker_data-backup.vhdx`.
