# Recovery Service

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
| PATCH | /projects/{projectId}/status | Change its status |
| POST | /projects/{projectId}/plantings | Add a planting record |
| GET | /projects/{projectId}/plantings | List its planting records |
| GET | /hello | Check service connectivity and instance identity |

Public Gateway paths add the /recovery prefix, for example
GET http://localhost:18080/recovery/projects.

Recovery stores projects and planting records in PostgreSQL. On first startup,
Flyway runs the versioned migration in `src/main/resources/db/migration`; Hibernate
validates the resulting schema. The local database defaults to `recovery_db` on
`localhost:5435` and user `recovery_app` (password `recovery` for local Docker development). Set `RECOVERY_DB_PASSWORD` in the local
run configuration (do not commit the password). `RECOVERY_DB_URL` and
`RECOVERY_DB_USERNAME` can also override the defaults.
