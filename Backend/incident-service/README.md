# Incident Service

[![Incident service](https://github.com/zaynebelaifi/Reverde/actions/workflows/incident-service.yml/badge.svg)](https://github.com/zaynebelaifi/Reverde/actions/workflows/incident-service.yml)

Manages fire reports in ReVerde: users report a fire with photos, officers verify it and record the damage.

| | |
|---|---|
| Owner | Ela |
| Port | 8083 |
| Database | PostgreSQL `incident_db` |
| Name in Eureka | `INCIDENT-SERVICE` |
| Through the Gateway | http://localhost:18080/incidents |
| Swagger | http://localhost:18080/swagger-ui.html, then "Fire Incidents" |

Built with Java 17, Spring Boot 3.3, Spring Cloud (Eureka, OpenFeign, LoadBalancer), PostgreSQL and RabbitMQ.

## Life of an incident

```text
REPORTED --> VERIFIED --> CLOSED
```

1. A user reports a fire: forest zone, date, location in Tunisia and photos.
2. Analytics checks each photo.
3. An officer verifies the incident. Recovery is told through RabbitMQ.
4. The officer records the damage, then closes the incident.

The forest zone is locked once the incident is verified.

## Roles

Users sign in with Keycloak. The Gateway checks the token and sends the user to this service.

| Action | REPORTER | OFFICER / ADMIN |
|---|:-:|:-:|
| Report a fire and add photos | yes | yes |
| See incidents | their own | all |
| Edit an incident | their own, while `REPORTED` | yes |
| Verify, close or delete an incident | no | yes |
| Add, edit or delete damage assessments | no | yes |
| See the fire risk and similar reports | no | yes |

## Endpoints

Paths are the service's own. Through the Gateway, add `/incidents` in front.

### Incidents

| Method | Path | Purpose |
|---|---|---|
| GET | `/fire-incidents` | List incidents, filter by `forestZoneId` and `status` |
| POST | `/fire-incidents` | Report a fire |
| GET | `/fire-incidents/{id}` | Get an incident |
| PUT | `/fire-incidents/{id}` | Edit an incident |
| DELETE | `/fire-incidents/{id}` | Delete an incident without assessments |
| PATCH | `/fire-incidents/{id}/status` | Verify or close |
| GET | `/fire-incidents/{id}/history` | Who did what, and when |
| GET | `/fire-incidents/{id}/fire-risk` | Fire risk of the incident's zone |
| GET | `/fire-incidents/fire-risk?forestZoneIds=5,7` | Fire risk of several zones |
| GET | `/fire-incidents/{id}/same-fire` | Reports that are probably the same fire |

### Photos

| Method | Path | Purpose |
|---|---|---|
| GET | `/fire-incidents/{id}/photos` | List photos and their analysis |
| POST | `/fire-incidents/{id}/photos` | Add a photo |
| GET | `/fire-incidents/{id}/photos/{photoId}` | Get one photo's details |
| GET | `/fire-incidents/{id}/photos/{photoId}/file` | Get the image |
| POST | `/fire-incidents/{id}/photos/{photoId}/analysis` | Analyse a photo again |

### Damage assessments

| Method | Path | Purpose |
|---|---|---|
| GET | `/damage-assessments` | List assessments |
| POST | `/damage-assessments` | Add an assessment |
| GET | `/damage-assessments/{id}` | Get an assessment |
| PUT | `/damage-assessments/{id}` | Edit an assessment |
| DELETE | `/damage-assessments/{id}` | Delete an assessment |

### For the report form and other services

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/forest-zones` | Forest zones for the report form |
| GET | `/api/incidents` | Short list of incidents |
| GET | `/api/incidents/{id}` | Short version of an incident |
| GET | `/api/incidents/{id}/damage-assessments` | Its damage assessments |
| GET | `/api/incidents/{id}/context` | The incident with its forest name |
| GET | `/hello` | Check that the service is running |

`/api/incidents/**` needs a Keycloak token from recovery-service, or from an OFFICER or ADMIN.

### Errors

Errors are returned as `application/problem+json` with a `detail` message.

| Code | Meaning |
|---|---|
| 400 | Invalid data |
| 401 | Not signed in |
| 403 | The role does not allow it |
| 404 | Not found |
| 409 | Not allowed in the current state |
| 413 | Photo larger than 10 MB |
| 502 | Another service sent an invalid answer |
| 503 | A required service is not available |

## Communication with other services

### Synchronous

Services are found by name through Eureka, and LoadBalancer chooses the instance.

| Service | Endpoint called | Used for | If it is down |
|---|---|---|---|
| Forest & Biodiversity | `GET /api/forest-zones` | Zone list in the report form | 503 |
| Forest & Biodiversity | `GET /api/forest-zones/{id}` | Check the zone before saving | 503, nothing is saved |
| Fire Risk | `GET /risk-assessments/latest` | Fire risk of the zone | Shown as `UNAVAILABLE` |
| Analytics | `POST /predict/fire-image`, `/photos/fingerprint`, `/incidents/group` | Photo analysis and similar reports | The photo is kept and can be analysed again |

Forest and Fire Risk are called with OpenFeign, Analytics with an HTTP client.

### Asynchronous

When an incident is verified, the service publishes an event on RabbitMQ. Recovery receives it.

| | |
|---|---|
| Exchange | `reverde.events` |
| Routing key | `incident.verified` |
| Event | `IncidentVerified` |

```json
{
  "eventId": "7b0f6c1e-2f5d-4c37-9a52-0f7a3a1f9d10",
  "type": "IncidentVerified",
  "occurredAt": "2026-12-15T16:35:32Z",
  "incidentId": 25,
  "forestZoneId": 7,
  "fireDate": "2026-12-14",
  "latitude": 36.78,
  "longitude": 8.69,
  "verifiedById": "Keycloak user id",
  "verifiedByName": "Officer name"
}
```

The event is sent only after the database has saved the change. If RabbitMQ is down, the incident is still verified, but
the event is not sent.

## Photos

- JPEG, PNG or WEBP, 10 MB at most, 10 photos per incident.
- Images are stored in `%USERPROFILE%/.reverde/incident-photos`. The database keeps their details.
- Each photo is saved first, then analysed. The result helps the officer, who always decides.

## Database

| Table | Content |
|---|---|
| `fire_incidents` | Fire reports |
| `damage_assessments` | Burned area and severity |
| `incident_photos` | Photo details and analysis |
| `incident_events` | History of each incident |

The tables are created by `schema.sql`. `forest_zone_id` is only the id of a zone owned by the Forest service, so it has
no foreign key.

## Run

Docker Desktop must be running. The first time, from the repository root:

```powershell
./Backend/incident-service/database/start-postgres.ps1 -DatabaseOnly
```

This creates the database and its password in `%USERPROFILE%/.reverde/incident-db.properties`.

### With IntelliJ

Start Eureka, then `IncidentApplication`.

### With Docker

Stop the IntelliJ run first, because both use port 8083.

```powershell
docker compose -f Backend/compose.incident.yml up -d --build incident-service
```

```powershell
docker compose -f Backend/compose.incident.yml stop incident-service
```

Both ways use the same database and photos.

### Two copies (load balancing)

With the whole project running in Docker (see [DOCKER.md](../../DOCKER.md)), start a second copy:

```powershell
docker compose up -d --no-deps --scale incident-service=2 incident-service
```

The Gateway shares the requests between the copies. `instance` shows which one answered:

```powershell
1..6 | ForEach-Object { (Invoke-RestMethod http://localhost:18080/incidents/hello).instance }
```

Stop one copy and run the same command again. The other one answers everything:

```powershell
docker kill backend-incident-service-2
```

Start it again, or go back to one copy:

```powershell
docker start backend-incident-service-2
```

```powershell
docker compose up -d --no-deps --scale incident-service=1 incident-service
```

- Each copy registers in Eureka with its own id. A crashed copy is removed after about 15 seconds.
- Until then, the Gateway tries another copy when it cannot connect. It does this for `GET` requests only, so nothing is
  saved twice.
- The copies share the same database and photo folder.

### Monitoring

Prometheus and Grafana are optional. With the project running in Docker:

```powershell
docker compose --profile monitoring up -d --no-deps prometheus grafana
```

Open http://localhost:3000. No login is needed. The page shows the running copies, the incidents by status, the requests
of each copy, the response time, the refused requests and errors, and the memory.

```powershell
docker compose --profile monitoring stop prometheus grafana
```

- The service publishes its numbers on `/actuator/prometheus`, on port 9083, which only the containers can reach.
- Prometheus reads every copy every 5 seconds and keeps the numbers for one day. Grafana draws them.
- `IncidentMetrics` adds the number of incidents by status. The other numbers come from Spring Boot.
- The files are in `Backend/docker/monitoring`.

### Settings

| Variable | Default |
|---|---|
| `SERVER_PORT` | `8083` |
| `EUREKA_URL` | `http://localhost:8761/eureka/` |
| `INCIDENT_DB_URL`, `INCIDENT_DB_USER`, `INCIDENT_DB_PASSWORD` | from `incident-db.properties` |
| `RABBITMQ_HOST`, `RABBITMQ_PORT` | `localhost`, `5672` |
| `INCIDENT_EVENTS_ENABLED` | `true` |
| `INCIDENT_PHOTOS_DIR` | `%USERPROFILE%/.reverde/incident-photos` |
| `REVERDE_SECURITY_JWK_URI` | Keycloak's public keys on `localhost:8180` |

## Tests

From `Backend/incident-service`:

```powershell
./mvnw.cmd test
```

The tests use an in-memory database, so your data is not touched.

### GitHub Actions

`.github/workflows/incident-service.yml` runs on every push or pull request that changes this service:

1. Run all the tests.
2. Test the database code on PostgreSQL.
3. Build the Docker image and start it with an empty database.
4. Check that it answers, and that `/api/incidents` refuses a call without a token.

The test reports are kept for 7 days on the run's page.
