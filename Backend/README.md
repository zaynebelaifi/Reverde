# Reverde backend

Six Spring Boot business services, FastAPI analytics, Eureka, and a shared API Gateway.
Set JAVA_HOME to an installed JDK 17+; analytics requires Python 3.10+. Docker Desktop runs the PostgreSQL
database of resource-service (`docker-compose.yml`).

```powershell
./run-all.bat -InstallPython
./test-all.ps1
./stop-all.bat
```

Swagger: http://localhost:8080/swagger-ui.html. Eureka: http://localhost:8761.
The launcher starts `resource-db` (PostgreSQL) first; pass `-SkipDatabase` if you run PostgreSQL yourself on 5432.
`stop-all.bat` leaves the database running; stop it with `docker compose stop`.
The launcher refuses occupied ports and records owned processes/logs under ignored `.runtime/`.
Stop IDE instances through IntelliJ. All seven services register with Eureka.

Domain implementation status: **resource-service** has persistence (PostgreSQL + Flyway), CRUD and allocation
workflows ([README](resource-service/README.md)). Other modules, authentication, messaging consumers, and Config
Server remain planned.

See [the integration guide](../documentation/gateway-and-clients.md).
