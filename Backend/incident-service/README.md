# Incident service: PostgreSQL and Docker

Owner: Ela. Database: PostgreSQL 18, incident_db. Only the two entity tables are created;
there is no Flyway/history table.

## Start

Docker Desktop must be running. From the repository root in PowerShell:

```powershell
./Backend/incident-service/database/start-postgres.ps1
```

The script generates local passwords under ignored `Backend/.runtime/incident-postgres/` and
starts the PostgreSQL database, pgAdmin, and the Docker incident service. It never recreates
existing passwords or removes volumes. Credentials for a local IntelliJ run are written to
`%USERPROFILE%/.reverde/incident-db.properties`. The previous MariaDB connection file is
preserved as `incident-db.properties.mariadb-backup`.

For only PostgreSQL and pgAdmin, use `-DatabaseOnly`, reload Maven, then run IncidentApplication
in IntelliJ. Native service default remains 8083. The Docker service uses 18083 to avoid that port.
Stop the old MariaDB-backed incident instance before using the gateway, so traffic doesn't reach
both the old database and the new one. Eureka remains on the host at localhost:8761.
The container contacts it via host.docker.internal and advertises localhost:18083 for the host gateway.

## Connections

| Component | Address |
|---|---|
| Docker PostgreSQL from Windows/desktop pgAdmin | 127.0.0.1:5433 |
| Database | incident_db |
| Application/database user | incident_app |
| Application password | Backend/.runtime/incident-postgres/app-password.txt |
| Browser pgAdmin | http://localhost:5050 |
| pgAdmin login | ela@example.com |
| pgAdmin login password | Backend/.runtime/incident-postgres/pgadmin-password.txt |
| Docker incident Swagger | http://localhost:18083/swagger-ui/index.html |
| Docker incidents API | http://localhost:18083/fire-incidents |
| Docker damage API | http://localhost:18083/damage-assessments |

The preconfigured server inside browser pgAdmin uses host `incident-db`, port 5432, and user
incident_app. Enter the database password from app-password.txt when opening that server.
Desktop pgAdmin instead connects to 127.0.0.1:5433. Never commit any generated passwords.

The existing Windows PostgreSQL service on 5432 is separate. It was already installed and running;
the installer screenshot rejected that server's postgres password. Its password was not reset.
You do not need to finish an optional/add-on installer to use this Docker environment.

## Tables

`fire_incidents` and `damage_assessments` are created by schema.sql using PostgreSQL identity
columns. Hibernate validates the tables. Existing rows are not dropped on startup.
The assessment incident_id foreign key stays within this database; forest_zone_id is an external
service reference, without a cross-database foreign key. Future structural changes require
explicit SQL changes because no migration-history framework is enabled.

## MariaDB data transfer

The old XAMPP database remains unchanged as a fallback. To transfer records once into an EMPTY
PostgreSQL target (after starting the database):

```powershell
python Backend/incident-service/database/migrate-xampp-to-postgres.py
```

This exports a private timestamped JSON backup, imports both tables in a PostgreSQL transaction,
preserves IDs, and advances identity sequences. It refuses to overwrite a nonempty target.
Do not rerun it after the initial migration. XAMPP must be running only for the export.
PostgreSQL is the active application database after setup.

## Verify

From Backend/incident-service:

```powershell
./mvnw.cmd clean test
$env:INCIDENT_POSTGRES_TEST='true'
./mvnw.cmd '-Dtest=PostgresPersistenceIT' test
```

Default tests use H2 PostgreSQL mode; live tests use the real PostgreSQL connection and roll
back test records. Database checks cover IDs, entity reload, enum storage, foreign keys, and
nonnegative burned area. CRUD controller documentation tests target the current API, not /hello.

Docker commands from the repository root:

```powershell
docker compose -f Backend/compose.incident.yml ps
docker compose -f Backend/compose.incident.yml logs --tail 100 incident-service
docker compose -f Backend/compose.incident.yml stop
docker compose -f Backend/compose.incident.yml up -d
```

Persistent named volumes keep the database and pgAdmin settings across restarts. Do not use
`down -v` unless you intentionally want to delete that data.
