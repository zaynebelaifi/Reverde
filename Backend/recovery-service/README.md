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
| GET | /projects | List projects |
| GET | /projects/{projectId} | Get one project |
| GET | /projects/{projectId}/incident-assessments | Read the linked Incident's damage assessments |
| PATCH | /projects/{projectId}/status | Change its status |
| POST | /projects/{projectId}/plantings | Add a planting record |
| GET | /projects/{projectId}/plantings | List its planting records |
| GET | /projects/{projectId}/damage-assessments | Read assessments from Incident through OpenFeign |
| GET | /projects/{projectId}/incident-context | Read forest name and fire location through Incident; Incident calls Biodiversity |
| GET | /hello | Check service connectivity and instance identity |

Public Gateway paths add the /recovery prefix, for example
GET http://localhost:18080/recovery/projects.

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
The current integration does not block project creation based on incident
status. Full request/response details are in
[`documentation/contracts/incident-recovery-contract.md`](../../documentation/contracts/incident-recovery-contract.md).

After a project is committed, Recovery publishes `RecoveryProjectCreated` to
RabbitMQ exchange `reverde.events` with routing key `recovery.project.created`.
Resource and Volunteer consume that event to populate their local project
references. For local stack runs, start the shared RabbitMQ service. If Recovery
runs in Docker while RabbitMQ runs on Windows, set `RABBITMQ_HOST=host.docker.internal`.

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
