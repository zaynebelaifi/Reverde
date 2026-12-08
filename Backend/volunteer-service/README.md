# Volunteer Service

Purpose: manage volunteer profiles, field activities, registrations, and attendance.

- Owner: Chebbi
- Default port: 8085 (local stack with offset 10000: 18085)
- Database: PostgreSQL `volunteer_db` on port 5432; Flyway owns the schema and demo data
- Run from `Backend`: `./run-all.bat -InstallPython`
- Direct Swagger UI: http://localhost:8085/swagger-ui.html
- Gateway Swagger UI: http://localhost:18080/swagger-ui.html, select Volunteer Coordination
- Eureka dashboard: http://localhost:8761/
- Eureka service name: volunteer-service

## Domain endpoints

All browser/mobile requests go through Gateway prefix `/volunteers`, which routes to
`lb://VOLUNTEER-SERVICE` through Eureka. Service-local paths are:

| Method | Path | Purpose |
|---|---|---|
| GET, POST | `/api/volunteers` | List/create a volunteer profile |
| GET, PUT, DELETE | `/api/volunteers/{id}` | Read/update/delete a profile without registrations |
| GET, POST | `/api/activities` | List/create activities, optionally linked to a recovery project (UUID, checked with recovery-service) |
| GET, PUT, DELETE | `/api/activities/{id}` | Read/update/delete an activity without registrations |
| GET, POST | `/api/registrations` | List/register volunteers; duplicate pairs return 409 |
| PUT, DELETE | `/api/registrations/{id}` | Mark attendance or cancel a registration |
| GET | `/api/recovery-projects` | Recovery projects received from recovery-service through RabbitMQ |

For example, `POST http://localhost:18080/volunteers/api/registrations` with
`{"volunteerId":1,"activityId":1}` returns 201 and a `Location` header.

## Integration with recovery-service (MS4)

Full contract: [`documentation/contracts/volunteer-recovery-contract.md`](../../documentation/contracts/volunteer-recovery-contract.md).
recovery-service is used as it is; nothing was changed in it for this integration.

- An activity's `recoveryProjectId` is the **UUID** of a `RecoveryProject` in recovery-service, stored without a
  foreign key (another database). It is optional: an activity can be a general forest activity.
- **Synchronous:** on `POST` and `PUT /api/activities`, volunteer-service calls `GET http://recovery-service/projects/{projectId}`
  (Eureka, `@LoadBalanced RestClient`, connect 2 s / read 3 s) before saving. 200 → saved (201/200),
  404 → 404 and nothing saved, error or timeout → 503 and nothing saved. Switch: `RECOVERY_VALIDATION_ENABLED` (default `true`).
- **Asynchronous (RabbitMQ, exchange `reverde.events`):**
  - publishes `VolunteerRegistered` (key `volunteer.registered`) after a registration to an activity linked to a project,
    only once the transaction is committed;
  - consumes `RecoveryProjectCreated` (key `recovery.project.created`) from `volunteers.recovery-project-created`,
    deduplicated by `eventId`, invalid messages go to `volunteers.recovery-project-created.dlq`. Switch: `VOLUNTEER_EVENTS_ENABLED`.
- The web and mobile forms list projects by name from recovery-service (`GET /recovery/projects` through the gateway).

JWT enforcement is not enabled in this increment.

For the combined local project, initialize the shared server using
`Backend/scripts/Initialize-Databases.ps1` from the repository root. This service selects its
own database on port 5432. Its standalone Compose instructions are an optional alternative.
