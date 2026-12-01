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
| GET, POST | `/api/activities` | List/create activities, optionally linked by recovery project ID |
| GET, PUT, DELETE | `/api/activities/{id}` | Read/update/delete an activity without registrations |
| GET, POST | `/api/registrations` | List/register volunteers; duplicate pairs return 409 |
| PUT, DELETE | `/api/registrations/{id}` | Mark attendance or cancel a registration |

For example, `POST http://localhost:18080/volunteers/api/registrations` with
`{"volunteerId":1,"activityId":1}` returns 201 and a `Location` header. The activity's
`recoveryProjectId` is a plain cross-service ID, not a database foreign key. The proposed
`VolunteerRegistered` RabbitMQ event and JWT enforcement are not enabled in this increment.

For the combined local project, initialize the shared server using
`Backend/scripts/Initialize-Databases.ps1` from the repository root. This service selects its
own database on port 5432. Its standalone Compose instructions are an optional alternative.
