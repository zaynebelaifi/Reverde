# Run Reverde locally on Windows

Start Docker Desktop first. Install JDK 17 or newer, Node.js with npm, and Python 3.10 or newer. Use a Node version supported by the Angular version in `Frontend/package.json`.

From the repository root in IntelliJ PowerShell run

```powershell
.\run-all.bat
```

The launcher starts PostgreSQL, Keycloak and RabbitMQ with Docker Compose. It builds and starts Eureka, the API Gateway, six Spring business services and the Python Analytics service on the host, then starts the Angular web frontend. The first run may download dependencies and take several minutes. Missing frontend and Python dependencies are installed automatically. Local Keycloak service accounts are provisioned if their local secret files are missing. If you use a custom Keycloak administrator, set `KEYCLOAK_ADMIN_USER` and `KEYCLOAK_ADMIN_PASSWORD` in the current environment before starting.

Open [the web app](http://localhost:4200/), [Gateway Swagger](http://localhost:18080/swagger-ui.html), [Eureka](http://localhost:8761/) or [Keycloak](http://localhost:8180/).

Stop IntelliJ instances on the application ports before starting. The launcher refuses occupied ports and never terminates those instances. Docker infrastructure already running on the project's ports may be reused by Compose. PostgreSQL uses port 5432, Keycloak 8180 and RabbitMQ 5672. A separate Windows PostgreSQL server on 5432 can conflict with the project container.

To stop the applications launched by this file

```powershell
.\stop-all.bat
```

Docker infrastructure and database volumes remain intact. To stop the project infrastructure separately, from `Backend` run

```powershell
docker compose --profile messaging stop
```

Only run that command when you no longer need the shared local infrastructure. Avoid `docker compose down -v` if you need the stored data.

Application logs are in `Backend/.runtime/stack-0/` and `Backend/.runtime/platform/`. To check the routed APIs after startup run `Backend\test-all.ps1` from the repository root. Optional `-SkipBuild` reuses existing Java build outputs and `-SkipDatabase` skips database provisioning when already configured.
