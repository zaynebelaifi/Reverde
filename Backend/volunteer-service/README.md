# Volunteer Service

Purpose: support volunteer self-service enrollment while preserving the officer coordination workspace.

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
| GET, POST | `/api/volunteers/me` | Get or create the signed-in volunteer profile; joining grants the VOLUNTEER Keycloak role |
| GET, POST | `/api/registrations/me` | List own enrollments / enroll using only an activity id |
| DELETE | `/api/registrations/me/{id}` | Cancel an enrollment owned by the signed-in volunteer |
| GET | `/api/activities` | List activities with location, capacity, enrolled and remaining counts |
| GET | `/api/activities/{id}` | Read one activity and its current availability |
| GET, POST | `/api/volunteers` | Officer-only list/create volunteer profiles |
| GET, PUT, DELETE | `/api/volunteers/{id}` | Officer-only profile management |
| POST, PUT, DELETE | `/api/activities`, `/api/activities/{id}` | Officer-only activity management; project links are checked with recovery-service |
| GET, POST | `/api/registrations` | Officer-only registration list/create; duplicate or full activity returns 409 |
| PUT, DELETE | `/api/registrations/{id}` | Officer-only attendance update or registration cancellation |
| GET | `/api/recovery-projects` | Recovery projects received from recovery-service through RabbitMQ |

For example, a volunteer enrolls with `POST http://localhost:18080/volunteers/api/registrations/me` and
`{"activityId":1}`. The backend gets the volunteer identity from the Gateway-verified Keycloak subject, so a client
cannot enroll as another volunteer by changing a `volunteerId`.

All `/volunteers/api/**` routes require a Keycloak token at the Gateway. Officer-only writes and volunteer self-service
are checked again using the sanitized `X-User-*` identity headers. The VOLUNTEER role is granted after a signed-in
REPORTER chooses **Join the volunteer team**. The user signs in again to receive a token containing the new role.

Activities store a location and positive capacity. Enrollment locks the activity row, checks for a duplicate and checks
the remaining places inside one transaction. A database unique constraint also prevents duplicate volunteer/activity
pairs. Concurrent enrollments therefore cannot exceed capacity. Cancelling an enrollment releases its place. Existing
activities are migrated with “Location to be confirmed” and capacity 20.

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
- The officer planner can look up recovery projects synchronously for validation. The volunteer portal reads its project
  list from `/api/recovery-projects`, the local read model updated by the asynchronous `RecoveryProjectCreated` consumer.
  Enrollments and remaining places are read from the volunteer service after each action.

## Verification

From this directory, run `./mvnw test` (or `.\mvnw.cmd test` in PowerShell). Tests cover the existing recovery
integration, project-event deduplication, Keycloak identity linking, self-enrollment/cancellation, role restrictions,
duplicate/full enrollment and concurrent requests against a one-place activity.

For the combined local project, initialize the shared server using
`Backend/scripts/Initialize-Databases.ps1` from the repository root. This service selects its
own database on port 5432. Its standalone Compose instructions are an optional alternative.
