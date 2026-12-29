# Fire Risk Service

- Owner: Emna
- Port: 8082
- Run: start Eureka first, then run `mvnw.cmd spring-boot:run`
- Swagger UI: http://localhost:8082/swagger-ui/index.html
- Eureka: http://localhost:8761/ (FIRE-RISK-SERVICE)
- Gateway: http://localhost:18080/fire-risk/hello
- Centralized Swagger: http://localhost:18080/swagger-ui.html (Fire Risk & Weather)

The gateway removes the `/fire-risk` prefix and routes requests to this service through Eureka. For example, `/fire-risk/hello` is forwarded to `/hello` on port 8082. Domain CRUD endpoints are listed below and appear in the Fire Risk OpenAPI document.

## Docker

With Docker Desktop running and `resource-db` (the shared PostgreSQL), Eureka and the Gateway started, stop the
IntelliJ run of this service (both use port 8082), then from the repository root:

```powershell
docker compose -f Backend/compose.fire-risk.yml up -d --build
docker compose -f Backend/compose.fire-risk.yml logs --tail 100 fire-risk-service
docker compose -f Backend/compose.fire-risk.yml stop
```

The container uses the same `fire_risk_db` as the IntelliJ run. It reaches PostgreSQL, Eureka, Forest and Analytics
through `host.docker.internal` (`REVERDE_DOCKER_HOST`, see `DockerHostConfig`).

## PostgreSQL

Fire Risk uses its own `fire_risk_db` database on the shared project PostgreSQL server at
`localhost:5432`. Initialize all databases from the repository root with
`./Backend/scripts/Initialize-Databases.ps1`. The local account remains `fire_risk` / `fire_risk_dev`;
`DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` still override the connection.
Hibernate creates or updates the three tables with `ddl-auto: update`.
The previous dedicated `fire-risk-db` container/volume is retained only for rollback via
`--profile legacy-databases`; normal services use the shared server. Existing source records
must be backed up and transferred before changing a machine's populated 5433 database connection.

## CRUD endpoints

Each resource supports `POST`, `GET` collection, `GET /{id}`, `PUT /{id}`, and `DELETE /{id}`. Risk assessments also support the latest-by-zone lookup. Direct service paths use port 8082; the gateway prefix is `/fire-risk`. Weather and assessment writes require a positive `forestZoneId` and validate it through `forest-biodiversity-service` using Eureka.

| Resource | Direct path | Gateway path |
| --- | --- | --- |
| Weather records | `/weather-records` | `/fire-risk/weather-records` |
| Risk assessments | `/risk-assessments` | `/fire-risk/risk-assessments` |
| Latest risk assessment by zone | `/risk-assessments/latest?forestZoneId={id}` | `/fire-risk/risk-assessments/latest?forestZoneId={id}` |
| Risk thresholds | `/risk-thresholds` | `/fire-risk/risk-thresholds` |

A risk assessment can reference a weather row through `weatherRecordId`. The Fire Risk service stores only `forestZoneId`; it does not copy Biodiversity zone details. The existing `RiskLevel` values include `VERY_HIGH` (not `EXTREME`).

Weather record request:

```json
{
  "forestZoneId": 1,
  "temperatureCelsius": 31.5,
  "humidityPercent": 28,
  "windSpeedKph": 22,
  "rainfallMm": 0,
  "recordedAt": "2026-11-30T12:00:00Z"
}
```

Risk assessment request:

```json
{
  "forestZone": "North Ridge",
  "riskScore": 78,
  "riskLevel": "HIGH",
  "assessedAt": "2026-11-30T12:05:00Z",
  "weatherRecordId": 1
}
```

Threshold request:

```json
{
  "riskLevel": "HIGH",
  "minimumScore": 61,
  "maximumScore": 80
}
```

Supported risk levels are `LOW`, `MODERATE`, `HIGH`, and `VERY_HIGH`. Threshold scores range from 0 to 100; there can be one threshold per level. Scores and levels are currently supplied by the client; automatic risk calculation is not implemented yet.

## Inter-service contracts

- **C15 (provider to Incident):** `GET /risk-assessments/latest?forestZoneId={id}` returns the most recent assessment.
- **C16 (consumer of Biodiversity):** `GET /api/forest-zones/{id}` validates `forestZoneId` before saving weather records and assessments.
- **C17 (consumer of Analytics):** `POST /risk-assessments/calculate` with `{"weatherRecordId": 1}` asks Analytics for a score, saves a
  `RiskAssessment` and returns it with `source` (`ANALYTICS`, or `RULES` when Analytics is unavailable and the local rules are used).
  The level comes from the `RiskThreshold` rows, with default cut-offs (30/55/75) if none matches.

End-to-end check through the gateway: `Backend/scripts/Test-FireRisk.ps1`.

## Roles (Keycloak login)

The gateway requires a Keycloak login for `/fire-risk/**` (except `/fire-risk/hello` and the OpenAPI documents) and sends the
user as `X-User-Id`, `X-User-Name` and `X-User-Role`. Fire Risk enforces the team's role table in
`security/RoleInterceptor.java`:

| Role | What it may do |
| --- | --- |
| REPORTER | view weather records, risk assessments and thresholds |
| OFFICER | the above, plus enter, edit, delete and calculate weather records and risk assessments |
| ADMIN | the above, plus change the risk thresholds (score ranges and rules) |
| other services (no user headers) | trusted, as in incident-service (Incident reads `/risk-assessments/latest` this way) |

A role outside these gets `403` with a short explanation; a request without a valid token gets `401` from the gateway.

## Business rules

- **The level always follows the score.** A risk assessment is saved with a score; its level is calculated from the score with
  the thresholds (the matching threshold row, or the default cut-offs 30 / 55 / 75 when the score falls in a gap). Sending a
  level that contradicts the score is refused with `400`; leaving it out is the normal way.
- **Thresholds stay consistent.** A range cannot overlap another level's range, and the levels keep their order
  LOW < MODERATE < HIGH < VERY_HIGH (otherwise `409`). One threshold per level; the minimum cannot exceed the maximum.
- **No dates in the future.** `recordedAt` and `assessedAt` may not be later than now (5 minutes of clock difference allowed).
- **Realistic values.** Temperature -100 to 100 C, humidity 0 to 100 %, wind 0 to 400 km/h, rainfall 0 to 1000 mm.
- **"Latest" means the freshest weather.** A calculated assessment is dated with its weather record's observation time, so
  calculating from an old record cannot replace a more recent assessment as the zone's latest (Incident reads the latest one).
- **Every assessment says where it came from** (`source`): `MANUAL` (an officer typed or edited it), `ANALYTICS` (calculated by
  Analytics) or `RULES` (calculated by the local formula because Analytics was unavailable). The page shows it as a label, and
  the button for typing one is called "Manual assessment" (an officer override). Assessments that existed before this field are `MANUAL`.
- **No duplicates.** Calculating the same weather record again updates its assessment. Calculate again after editing a weather
  record, or after changing thresholds, to refresh it.
- **A weather record that is used cannot be deleted.** `409` "used by N risk assessments": delete the assessments first.
