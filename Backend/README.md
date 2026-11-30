# Reverde backend

Six Spring Boot business services, FastAPI analytics, Eureka, and a shared API Gateway.
Set JAVA_HOME to an installed JDK 17+; analytics requires Python 3.10+. Docker Desktop runs the PostgreSQL
databases for resource-service and fire-risk-service (`docker-compose.yml`).

```powershell
./run-all.bat -InstallPython
./test-all.ps1
./stop-all.bat
```

Swagger: http://localhost:18080/swagger-ui.html. Eureka: http://localhost:8761.
The launcher starts `resource-db` and `fire-risk-db` (PostgreSQL) first; pass `-SkipDatabase` if you manage both databases yourself.
`stop-all.bat` leaves the database running; stop it with `docker compose stop`.
The launcher refuses occupied ports and records owned processes/logs under ignored `.runtime/`.
Stop IDE instances through IntelliJ. All seven services register with Eureka.

Domain implementation status: **resource-service** has persistence (PostgreSQL + Flyway), CRUD and allocation
workflows ([README](resource-service/README.md)). Fire-risk-service now has PostgreSQL CRUD ([README](fire-risk-service/README.md)). Authentication, messaging consumers, and Config
Server remain planned.

See [the integration guide](../documentation/gateway-and-clients.md).
