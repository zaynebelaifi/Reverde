# ReVerde

ReVerde helps protect forests in Tunisia: it follows forest zones and fire risk, collects fire reports with photos, and
organises the recovery with volunteers and equipment.

## Run the project

You need Docker Desktop and Node.js. From this folder:

```powershell
docker compose up -d --build
```

This starts the databases, Keycloak, RabbitMQ, Eureka, the Gateway and the 7 microservices. The first build takes a while.
After a start, wait about two minutes for the Gateway to find every service.

Then start the website:

```powershell
cd Frontend
npm ci
npm start
```

Open http://localhost:4200. More details are in [DOCKER.md](DOCKER.md). To run the services without Docker, see
[RUN-LOCAL.md](RUN-LOCAL.md).

## Ports

| What | Address |
|---|---|
| Website | http://localhost:4200 |
| Mobile preview (`npm run start:mobile`) | http://localhost:8100 |
| Gateway, and Swagger of every service | http://localhost:18080/swagger-ui.html |
| Eureka | http://localhost:8761 |
| Keycloak | http://localhost:8180 |
| RabbitMQ | http://localhost:15672 |
| PostgreSQL | localhost:5432 |
| Charts, optional | http://localhost:3000 |

The microservices have no port on the PC. They are reached through the Gateway:

| Microservice | Path on the Gateway | Port in its container | Database |
|---|---|---|---|
| Forest and biodiversity | `/forests` | 8081 | `forest_db` (PostGIS) |
| Fire risk | `/fire-risk` | 8082 | `fire_risk_db` |
| Incidents | `/incidents` | 8083 | `incident_db` |
| Recovery | `/recovery` | 8084 | `recovery_db` |
| Volunteers | `/volunteers` | 8085 | `volunteer_db` |
| Resources | `/resources` | 8086 | `resource_db` |
| Analytics (shared, Python) | `/analytics` | 8090 | none |

## Test accounts

| Role | Account | What it can do |
|---|---|---|
| ADMIN | `admin@reverde.tn` / `admin` | Everything, and manage the accounts in Keycloak |
| REPORTER | On the website, choose **Create one** under the sign-in button | Report fires, and see their own reports |
| OFFICER | Create an account, then the admin gives it the `OFFICER` role in Keycloak | Verify incidents and plan the recovery |
| VOLUNTEER | Open **Volunteer coordination**, create or sign in to an account, then choose **Join the volunteer team** | Browse recovery projects and enroll in field activities |

To give a role: http://localhost:8180/admin/reverde/console/, then *Users*, the user, *Role mapping*. The user signs out and
in again. These passwords are for local development only.

## Demo scenario

1. A reporter signs in and reports a fire with a photo. Incidents checks the zone with Forest, reads the risk from Fire risk,
   and Analytics says whether the photo shows a fire.
2. An officer verifies the incident. RabbitMQ sends `incident.verified` to Recovery.
3. The officer creates a recovery project. RabbitMQ sends `recovery.project.created` to Volunteers and Resources.
4. A call without a token gets 401. A reporter who tries to verify an incident gets 403.
5. When Forest is stopped, a new report gets 503 and nothing is saved. When Fire risk is stopped, the report is still saved.

## Changes from the Checkpoint 1 design

| Checkpoint 1 | Now |
|---|---|
| React website | Angular website and Ionic mobile app, with shared code |
| 6 microservices | 7, with the shared Analytics service: a fire photo model and a risk score |
| Config Server with a Git repository | Not used. Docker Compose gives each service its settings as environment variables |
| `IncidentVerified` event from Incidents to Recovery, proposed | Done, and Recovery also informs Volunteers and Resources |
| Forest and incident lookups between services | Done with OpenFeign, plus Fire risk and Analytics |
| Paths such as `/api/incidents` on the Gateway | One prefix for each service, such as `/incidents` |

## Documentation

- [Final architecture and sequence diagrams](documentation/diagrams/checkpoint-2.md)
- [Postman collections](documentation/postman)
- [Keycloak realm export](documentation/keycloak/reverde-realm.json), without passwords or secrets
- [Presentation](documentation/presentation)
- [OpenAPI files](documentation/openapi)
- [Contracts between services](documentation/contracts)
- [Backend](Backend/README.md) and [Frontend](Frontend/README.md)
