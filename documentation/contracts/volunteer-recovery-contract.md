# Contract: volunteer-service (MS5) → recovery-service (MS4)

After a fire, recovery-service creates a **recovery project** (replanting, clean-up…).
volunteer-service owns **volunteers, field activities and registrations**. An activity can support a recovery
project: volunteers then come to work on that project.
The two services never share a database: volunteer-service only stores the project **id** and asks
recovery-service, which stays the owner of the projects.

**volunteer-service adapts to recovery-service's API as it is.** Nothing was added to recovery-service for this integration.

| # | Kind | Caller → Provider | Endpoint / message | Used for |
|---|------|-------------------|--------------------|----------|
| 1 | Sync REST, through Eureka | volunteer-service → recovery-service | `GET /projects/{projectId}` | Refuse an activity linked to a project that does not exist |
| 2 | Sync REST, through the gateway | web / mobile client → recovery-service | `GET /recovery/projects` | Fill the project picker of the activity form |
| 3 | Async, RabbitMQ | volunteer-service → any subscriber | `VolunteerRegistered`, key `volunteer.registered` | Announce a registration on a project activity |
| 4 | Async, RabbitMQ | recovery-service → volunteer-service | `RecoveryProjectCreated`, key `recovery.project.created` | Keep a local list of the projects (published by recovery-service when a project is created) |

```
 web / mobile ──(2) GET /recovery/projects──▶ api-gateway ──▶ recovery-service
      │                                                            ▲
      │ POST /volunteers/api/activities                             │ (1) GET /projects/{id}
      ▼                                                            │     http://recovery-service (Eureka)
 api-gateway ──▶ volunteer-service ────────────────────────────────┘
                      │ 200 → save, 201   404 → 404   down → 503
                      ▼
                 volunteer_db (activity.recovery_project_id UUID, no foreign key)
```

## Relationship

```
RecoveryProject (recovery-service, recovery_db)  1 ───── 0..*  Activity (volunteer-service, volunteer_db)
                                                                   1 ───── 0..*  Registration ───── 1 Volunteer
```

* `Activity.recoveryProjectId` (UUID, optional) = `RecoveryProject.id`. A null value means a general forest activity.
* A registration belongs to a project **through its activity**: `Registration → Activity → recoveryProjectId`.
* Only volunteer-service calls recovery-service. recovery-service never calls volunteer-service.

---

## 1. Synchronous check: does the recovery project exist?

### Provider: recovery-service (unchanged)

```
GET /projects/{projectId}          projectId: UUID
200 OK        → RecoveryProject JSON {id, incidentId, forestZoneId, name, description, status, plannedStartDate,
                                      targetCompletionDate, createdAt, updatedAt}
404 Not Found → unknown project
```

Through the gateway the same endpoint is `GET http://localhost:18080/recovery/projects/{projectId}`.

### Caller: volunteer-service

* When: in `POST /api/activities` and `PUT /api/activities/{id}`, **before** anything is saved,
  only if `recoveryProjectId` is given (an activity may be general).
* How: the **OpenFeign** interface `RecoveryServiceApi` (`@FeignClient(name = "recovery-service")`), wrapped by
  `RecoveryProjectClient`, which turns its errors into 404 / 503. The name is resolved by **Eureka**:
  no host or port is written in the code. Timeouts: connect 2 s, read 3 s.
* Type: `recoveryProjectId` is a **UUID**, the same type as `RecoveryProject.id`. A number (old format, e.g. `45`) is
  rejected with 400.

| recovery-service answers | volunteer-service does | Client receives |
|---|---|---|
| `200 OK` | saves the activity | `201 Created` + `Location` (or `200` on update) |
| `404 Not Found` | stops, nothing saved | `404` *Recovery project {id} was not found.* |
| other error, timeout, not registered in Eureka | stops, nothing saved | `503` *recovery-service is unavailable* |

Switch: `RECOVERY_VALIDATION_ENABLED` (default `true`). Tests run with it off and test the client alone.

### Why synchronous here

An activity linked to a project that does not exist would be wrong data, so the answer is needed before saving.
The cost is a dependency: if recovery-service is down, activities linked to a project are refused (503), while the
rest of volunteer-service (volunteers, registrations, general activities) keeps working.

### Fields volunteer-service takes from recovery-service

| From recovery-service | Used by volunteer-service for |
|---|---|
| HTTP status of `GET /projects/{projectId}` (200 / 404) | accept or refuse the activity |
| `id` (UUID) | stored in `activity.recovery_project_id` |
| `name` | shown in the web / mobile project picker and activity lists (read by the client, not stored) |

recovery-service takes nothing from volunteer-service synchronously.

---

## 2. Asynchronous events (RabbitMQ)

Exchange `reverde.events` (topic, durable), dead-letter exchange `reverde.events.dlx` (direct).
Events are JSON with ISO-8601 dates and are **published only after the database transaction commits**.

### 2.1 Published by volunteer-service: `VolunteerRegistered`

Routing key `volunteer.registered`. Sent after `POST /api/registrations` when the activity has a recovery project.

```json
{ "eventId": "7c1e…", "type": "VolunteerRegistered", "occurredAt": "2026-12-08T20:15:00Z",
  "registrationId": 58, "volunteerId": 3, "activityId": 12,
  "recoveryProjectId": "28012ae7-6c30-499e-b32c-a9f43f8df673" }
```

recovery-service does not consume it today: its owner decides whether to bind a queue to `volunteer.registered`.

### 2.2 Consumed by volunteer-service: `RecoveryProjectCreated`

Queue `volunteers.recovery-project-created` (bound with `recovery.project.created`),
dead-letter queue `volunteers.recovery-project-created.dlq`. Same payload as the one resource-service consumes:

```json
{ "eventId": "…", "type": "RecoveryProjectCreated", "occurredAt": "2026-12-08T19:11:07Z",
  "recoveryProjectId": "28012ae7-6c30-499e-b32c-a9f43f8df673", "incidentId": "6", "name": "Tabarka replanting - demo" }
```

* Stored in `recovery_project_ref` and listed by `GET /api/recovery-projects`.
* Deduplicated by `eventId` (table `processed_event`, same transaction).
* Missing `eventId`, project id or name → rejected without requeue → dead-letter queue.

recovery-service publishes this event through its outbox table when a project is created (resource-service receives
its own copy in another queue). The synchronous flow above does not depend on it.

Switch: `VOLUNTEER_EVENTS_ENABLED` (default `true`). RabbitMQ health is not part of `/actuator/health`, so a broker
outage does not mark volunteer-service DOWN in Eureka.

---

## 3. Endpoints

### volunteer-service (gateway prefix `/volunteers`)

| Method | Path | Purpose |
|---|---|---|
| GET, POST | `/api/volunteers/me` | Read or create the current volunteer profile and activate the Keycloak VOLUNTEER role |
| GET, POST | `/api/registrations/me` | Read own enrollments / enroll using `{activityId}` |
| GET, DELETE | `/api/registrations/me/{id}` | Read / cancel the current volunteer's own enrollment |
| GET | `/api/activities` | List activities with location, capacity and live enrollment counts |
| GET | `/api/activities/{id}` | Read one activity and its current capacity |
| GET, POST | `/api/volunteers` | Officer-only list / create volunteer profiles |
| GET, PUT, DELETE | `/api/volunteers/{id}` | Officer-only profile management |
| POST, PUT, DELETE | `/api/activities`, `/api/activities/{id}` | Officer-only activity management; linked projects checked with recovery-service |
| GET, POST | `/api/registrations` | Officer-only list / register; publishes `VolunteerRegistered` |
| GET, PUT, DELETE | `/api/registrations/{id}` | Officer-only read / attendance update / cancellation |
| GET | `/api/recovery-projects` | Projects received through `RecoveryProjectCreated`; consumed project read model |
| GET | `/hello` | Service identity |

### recovery-service (gateway prefix `/recovery`, owned by MS4, unchanged)

| Method | Path | Purpose |
|---|---|---|
| GET, POST | `/projects` | List / create recovery projects |
| GET | `/projects/{projectId}` | Get one project: **the endpoint volunteer-service calls** |
| PATCH | `/projects/{projectId}/status` | Change status (`PLANNED`, `IN_PROGRESS`, `COMPLETED`, `CANCELLED`) |
| GET, POST | `/projects/{projectId}/plantings` | List / add planting records |
| GET | `/hello` | Service identity |

---

## 4. What must stay stable

For recovery-service: the path `GET /projects/{projectId}`, the UUID id, the 404 for an unknown project, and the
`id` / `name` fields of `GET /projects`.
For volunteer-service: the `VolunteerRegistered` payload and routing key above.

## 5. Verification

* Unit / integration tests: `RecoveryProjectClientTest` (200, 404, 5xx, timeout, no project, switch off) and
  `VolunteerRecoveryIntegrationTests` (201 / 404 / 503 with nothing saved, 400 for a numeric id, update check,
  event on registration, consumer dedup, dead-letter, JSON shape).
* End to end through the gateway against the real recovery-service, including recovery-service stopped and restarted.
