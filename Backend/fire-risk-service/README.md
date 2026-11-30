# Fire Risk Service

- Owner: Emna
- Port: 8082
- Run: start Eureka first, then run `mvnw.cmd spring-boot:run`
- Swagger UI: http://localhost:8082/swagger-ui/index.html
- Eureka: http://localhost:8761/ (FIRE-RISK-SERVICE)
- Gateway: http://localhost:18080/fire-risk/hello
- Centralized Swagger: http://localhost:18080/swagger-ui.html (Fire Risk & Weather)

The gateway removes the `/fire-risk` prefix and routes requests to this service through Eureka. For example, `/fire-risk/hello` is forwarded to `/hello` on port 8082. Domain CRUD endpoints are listed below and appear in the Fire Risk OpenAPI document.

## PostgreSQL

The shared database is defined in `Backend/docker-compose.yml` as `fire-risk-db` and listens on host port `5433`, leaving port `5432` for `resource-db`. Start it from the Backend folder with `docker compose up -d fire-risk-db`. The database is `fire_risk_db`; local development credentials default to `fire_risk` / `fire_risk_dev`. Set `DB_PASSWORD` in the environment to override the password. Data persists in `fire-risk-db-data`.

Start the Spring Boot app after PostgreSQL is healthy. Hibernate creates or updates the three tables at startup. Override the connection with `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD`. Local schema changes use `ddl-auto: update`.

## CRUD endpoints

Each resource supports `POST`, `GET` collection, `GET /{id}`, `PUT /{id}`, and `DELETE /{id}`. Direct service paths use port 8082; the gateway prefix is `/fire-risk`.

| Resource | Direct path | Gateway path |
| --- | --- | --- |
| Weather records | `/weather-records` | `/fire-risk/weather-records` |
| Risk assessments | `/risk-assessments` | `/fire-risk/risk-assessments` |
| Risk thresholds | `/risk-thresholds` | `/fire-risk/risk-thresholds` |

A risk assessment can reference a weather row through `weatherRecordId`.

Weather record request:

```json
{
  "forestZone": "North Ridge",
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
