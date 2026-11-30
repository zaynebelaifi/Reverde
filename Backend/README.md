# Reverde backend

Six Spring Boot business services, FastAPI analytics, Eureka, and a shared API Gateway.
Set JAVA_HOME to an installed JDK 17+; analytics requires Python 3.10+. Docker Desktop runs the PostgreSQL
databases for resource-service, forest-biodiversity-service, volunteer-service, and recovery-service (`docker-compose.yml`).

```powershell
./run-all.bat -InstallPython -PortOffset 10000
./test-all.ps1 -PortOffset 10000
./stop-all.bat -PortOffset 10000
```

Swagger: http://localhost:18080/swagger-ui.html. Eureka: http://localhost:18761.
The launcher starts `resource-db`, `forest-db`, `volunteer-db`, and `recovery-db` first (ports 5432–5435); pass `-SkipDatabase` if you manage them yourself.
`stop-all.bat` leaves the database running; stop it with `docker compose stop`.
The launcher refuses occupied ports and records owned processes/logs under ignored `.runtime/`.
Stop IDE instances through IntelliJ. All seven services register with Eureka.

Domain implementation: **forest-biodiversity-service**, **volunteer-service**, and **resource-service** have
PostgreSQL + Flyway persistence and basic domain endpoints. Forest observations and volunteer registrations
are synchronous; proposed RabbitMQ events, authentication, and Config Server remain planned.

See [the integration guide](../documentation/gateway-and-clients.md).
