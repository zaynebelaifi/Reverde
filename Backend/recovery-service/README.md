# Recovery Service

## Incident validation through OpenFeign

Project creation now calls `incident-service` through Eureka and Spring Cloud LoadBalancer.
The incident must exist, be **VERIFIED**, and belong to the submitted forestZoneId. The existing
request fields remain strings containing positive numeric IDs. REPORTED/CLOSED or a mismatched
zone returns 409; an unknown incident returns 404; an unavailable provider returns 503. Nothing
is saved when validation fails. `GET /projects/{projectId}/damage-assessments` reads the linked
incident's field assessments through Feign. Other project reads remain local.
See the [communication contract](../../documentation/contracts/incident-forest-recovery-contract.md)
for payloads, implementation files, tests and Postman steps.

Purpose: coordinate reforestation and post-fire recovery projects.

- Owner: Zayneb
- Port: 8084
- Eureka name: recovery-service
- Run: mvnw.cmd spring-boot:run
- Direct Swagger UI: http://localhost:8084/swagger-ui.html
- OpenAPI JSON: http://localhost:8084/v3/api-docs
- Through the Gateway: prefix /recovery

## Endpoints

| Method | Service path | Purpose |
| --- | --- | --- |
| POST | /projects | Create a project |
| GET | /notifications/incidents | List recent verified incident notifications received from Incident |
| GET | /projects | List projects |
| GET | /projects/search | Filter, sort and paginate projects |
| GET | /projects/{projectId} | Get one project |
| PUT | /projects/{projectId} | Update project name, description and dates |
| DELETE | /projects/{projectId} | Delete project and planting data; preserve audit history |
| GET | /projects/{projectId}/history | Read append-only project change history |
| GET | /projects/{projectId}/incident-assessments | Read the linked Incident's damage assessments |
| PATCH | /projects/{projectId}/status | Change its status |
| POST | /projects/{projectId}/plantings | Add a planting record |
| GET | /projects/{projectId}/plantings | List its planting records |
| GET | /projects/{projectId}/plantings/search | Filter, sort and paginate planting records |
| GET | /projects/{projectId}/plantings/{plantingId} | Get a planting record |
| PUT | /projects/{projectId}/plantings/{plantingId} | Update a planting record |
| DELETE | /projects/{projectId}/plantings/{plantingId} | Delete a planting record without inspection history |
| POST | /projects/{projectId}/plantings/{plantingId}/inspections | Record a field follow-up inspection |
| GET | /projects/{projectId}/plantings/{plantingId}/inspections | List field inspections |
| GET | /projects/{projectId}/planting-survival | Summarize latest survival observations |
| GET | /projects/{projectId}/damage-assessments | Read assessments from Incident through OpenFeign |
| GET | /projects/{projectId}/incident-context | Read forest name and fire location through Incident; Incident calls Biodiversity |
| GET | /hello | Check service connectivity and instance identity |

Public Gateway paths add the /recovery prefix, for example
GET http://localhost:18080/recovery/projects.

## Incident verified notifications

Incident publishes an `IncidentVerified` JSON event to RabbitMQ exchange
`reverde.events` with routing key `incident.verified` after an officer verifies
a report. Recovery consumes it from durable queue `recovery.incident-verified`,
validates the payload, and stores it in `incident_notifications`. A unique event
ID prevents storing a redelivery twice. The queue uses a dead-letter queue after
four failed deliveries. Officers and administrators can read notifications at
`GET /notifications/incidents?limit=20`.

Incident currently publishes after the database commit without its own outbox.
If RabbitMQ is down at the moment of verification, Incident logs the failure
and does not retry that publication. Once Recovery's durable queue has been
declared, RabbitMQ retains messages while Recovery is temporarily offline.

### Test the notification listener

From `Backend`, start RabbitMQ with `docker compose --profile messaging up -d --wait rabbitmq`. Start Incident and Recovery, with Recovery running before the verification so its durable queue is declared. Then use an OFFICER account to change a REPORTED incident to VERIFIED. Recovery should log `Received IncidentVerified event ...`. Read the stored notification with an OFFICER or ADMIN token:

```powershell
$headers = @{ Authorization = "Bearer $token" }
Invoke-RestMethod "http://localhost:18080/recovery/notifications/incidents?limit=20" -Headers $headers
```

The test endpoint is also available directly at `http://localhost:8084/notifications/incidents?limit=20`. Incident sends the notification only when the status changes to VERIFIED. Its publisher currently has no outbox, so it cannot retry a publish failure that occurs while RabbitMQ is unavailable.
## Incident-service integration

Before saving a project, Recovery validates `incidentId` by calling
`GET /fire-incidents/{id}` through the Eureka service name `incident-service`.
New project requests therefore need a positive numeric Incident ID. If Incident
returns 404, Recovery returns 404 and does not save the project; if Incident
cannot be reached, Recovery returns 503 and does not save it. Recovery persists
the ID as a string in its own schema and never reads Incident's database directly.

Use `GET /projects/{projectId}/incident-assessments` to retrieve the assessment
list owned by Incident. Through the gateway the URL is
`http://localhost:18080/recovery/projects/{projectId}/incident-assessments`.
Project creation requires a VERIFIED incident whose forest zone matches the
submitted zone. Full request/response details are in
[`documentation/contracts/incident-recovery-contract.md`](../../documentation/contracts/incident-recovery-contract.md).

When a project is committed, the same transaction inserts a `RecoveryProjectCreated`
message into the PostgreSQL outbox. A scheduled publisher sends pending messages
to RabbitMQ exchange `reverde.events`, routing key `recovery.project.created`,
and marks them delivered only after broker confirmation. Failed/unroutable
messages retry with exponential backoff; delivery is at least once, so consumers
deduplicate by `eventId`. Resource and Volunteer consume this event to create
their project read models. Their current consumers handle project creation only;
project rename/delete propagation needs an agreed follow-up event contract. For
local runs, start the shared RabbitMQ service. If Recovery runs in Docker while
RabbitMQ runs on Windows, set `RABBITMQ_HOST=host.docker.internal`.

Project status transitions are `PLANNED → IN_PROGRESS → COMPLETED` with
cancellation allowed from `PLANNED` or `IN_PROGRESS`. Completed and cancelled
projects are terminal. Every project create, edit, status change, and deletion
creates an audit-history row. The Gateway supplies `X-User-Id` from the validated
JWT when available; direct local calls without that header record no actor.

Planting inspections are immutable observations. Each records inspected, alive,
and dead quantities; alive plus dead must equal inspected, and inspected cannot
exceed the planting record quantity. The survival summary uses the latest
inspection per planting record and calculates `alive / inspected × 100`; it is
null before any plants have been inspected.

Search endpoints use zero-based `page`, `size` from 1 to 100, `sortBy`, and
`direction=asc|desc`. They return `content`, page metadata, total count, and
navigation flags. Existing list endpoints remain array responses for current
frontend and service consumers.

Recovery stores projects and planting records in PostgreSQL. On first startup,
Flyway runs the versioned migration in `src/main/resources/db/migration`; Hibernate
validates the resulting schema. The local database defaults to `recovery_db` on
`localhost:5432` and user `recovery_app` (password `recovery` for local Docker development). Set `RECOVERY_DB_PASSWORD` in the local
run configuration (do not commit the password). `RECOVERY_DB_URL` and
`RECOVERY_DB_USERNAME` can also override the defaults.

## Run Recovery with Docker Compose

This service folder has its own `docker-compose.yml`, so it does not change the
shared Backend Compose configuration. Docker Desktop and the host Eureka server
on port 8761 must be running first. Create a local `.env` file in this folder
(it is ignored by Git) containing `RECOVERY_DB_PASSWORD=<your-local-password>`.
Then run:

```powershell
docker compose up --build
```

The Compose project starts a Recovery PostgreSQL database and the Recovery
container. The app connects to `recovery-db:5432` on the private Compose network;
port 5433 is published on Windows for optional pgAdmin access, avoiding conflict
with a local PostgreSQL server on port 5432. Recovery is published on port 8084.
Stop the containers with `docker compose down`; the database volume is retained.
Use `docker compose down -v` only when you intentionally want to delete the
containerized Recovery data.

This local setup advertises Recovery to the Eureka server on the Windows host as
`localhost:8084`, allowing a host-run API Gateway to route to it. Start Eureka
before Compose and stop any IntelliJ Recovery process using port 8084.

For the combined local project, initialize the shared server using
`Backend/scripts/Initialize-Databases.ps1` from the repository root. This service selects its
own database on port 5432. Its standalone Compose instructions are an optional alternative.
