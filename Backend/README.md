# Reverde backend

Six Spring Boot business services, FastAPI analytics, Eureka, and a shared API Gateway.
Set JAVA_HOME to an installed JDK 17+; analytics requires Python 3.10+. Docker Desktop runs the PostgreSQL
server for all six business databases (`docker-compose.yml`). Each service retains its own database.

```powershell
./run-all.bat -InstallPython
./test-all.ps1
./stop-all.bat
```

Swagger: http://localhost:18080/swagger-ui.html. Eureka: http://localhost:8761.
The launcher calls `scripts/Initialize-Databases.ps1`, which starts `resource-db` and provisions
`forest_db`, `fire_risk_db`, `incident_db`, `recovery_db`, `volunteer_db`, and `resource_db` on 5432.
Pass `-SkipDatabase` only if those databases and credentials are already configured.
`stop-all.bat` leaves the database running; stop it with `docker compose stop`.
The launcher refuses occupied ports and records owned processes/logs under ignored `.runtime/`.
Stop IDE instances through IntelliJ. All seven services register with Eureka.

All six business services have persistence and domain endpoints. Forest and Volunteer provide
web/mobile workspaces; Resources and Incidents provide web/mobile CRUD workflows; Fire Risk
provides web CRUD; Recovery provides project/planting endpoints and its web workspace.
RabbitMQ integrations are active for incident verification, recovery projects, volunteer enrollments and resource allocations.
Config Server remains outside the current deployment.

## Login (Keycloak, port 8180)

Accounts, passwords and roles live in **Keycloak** (`docker compose up -d keycloak`, also started by
`scripts/Start-Reverde.ps1`). The realm `reverde` is imported from [keycloak/reverde-realm.json](keycloak/reverde-realm.json)
on the first start: realm roles `REPORTER` (every new account), `OFFICER` and `ADMIN`, and the public client
`reverde-app` (Authorization Code + PKCE) used by the web and mobile apps. The apps send the user to Keycloak's
sign-in / sign-up page and get an access token back; passwords are never typed in the apps.

- Development admin of the realm: `admin@reverde.tn` / `admin`. In the apps an admin gets an **Accounts** link to
  the realm's admin console (`http://localhost:8180/admin/reverde/console/`): create officers there, or give an
  existing user the `OFFICER` / `ADMIN` role under *Users → Role mapping*. The user signs out and in again to get it.
- Keycloak's own master console: `http://localhost:8180/admin` (`admin` / `admin`, development only).
- Change these passwords before any shared or public deployment.

The gateway checks the token on `/incidents/**` and `/volunteers/api/**` (service health and API docs remain public).
With a valid token it passes checked `X-User-Id`, `X-User-Name`, `X-User-Email` and `X-User-Role` headers to the service,
and removes client-supplied versions of those headers on every route. It verifies the token's signature using the realm
public keys (`KEYCLOAK_URL`, default `http://localhost:8180`), expiry, realm and client; the user id is Keycloak's `sub`.
The displayed role is selected in the order `ADMIN` > `OFFICER` > `VOLUNTEER` > `REPORTER`.

Self-signup through Keycloak still creates a REPORTER account. On the Volunteer Coordination page, that signed-in user
can choose **Join the volunteer team**. The service creates a profile linked to the Keycloak subject and uses its
service account to grant the VOLUNTEER realm role. The page asks the user to sign in again so the new role appears in
their access token. The existing officer and reporter roles remain available.

`keycloak-setup` (also used by `Start-Reverde.ps1`) provisions the VOLUNTEER role and grants the volunteer-service
service account only the Keycloak user-management roles it needs. Its client secret is written to the ignored
`Backend/volunteer-service/.env`; the container reads that file through the existing config mount. For manual setup,
run `node Backend/scripts/Configure-RecoverySecurity.cjs --apply --local-defaults` from the repository root with
Keycloak running. The local defaults are for development only.
If Keycloak is down the gateway answers 503. Another team's route can opt in later by adding its prefix to
`reverde.auth.protected-paths` in the gateway and reading the `X-User-*` headers.

See [the integration guide](../documentation/gateway-and-clients.md).

## Shared local PostgreSQL server

Use `./scripts/Initialize-Databases.ps1` to prepare the six databases independently of the launcher.
It preserves existing databases, records, and passwords. Incident credentials are stored in ignored
`.runtime/incident-postgres/` and `%USERPROFILE%/.reverde/incident-db.properties`.
Normal local connections all use `localhost:5432` with distinct database names. The previous
Fire Risk container is available only through the `legacy-databases` Compose profile for rollback;
its volume is retained. Avoid `docker compose down -v`, which removes database storage.
`recovery-service/docker-compose.yml` remains an optional standalone deployment, not the default shared setup.

## Monitoring (optional)

From the repository root, start the full stack with the monitoring profile enabled:

```powershell
docker compose --profile monitoring up --build -d
```

Prometheus is available at `http://localhost:9090`; Grafana is at `http://localhost:3000`.
The Grafana dashboards include Incident Service and Fire Risk & Weather. Prometheus scrapes
Incident Service on its management port and Fire Risk on port 8082 inside the Compose network.
