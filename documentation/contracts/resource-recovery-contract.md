# Contract: resource-service (MS6) → recovery-service (MS4)

After a fire, recovery-service creates a **recovery project** (replanting, clean-up…).
resource-service owns the **equipment stock** and allocates equipment to those projects.
The two services never share a database: resource-service only stores the project **id** and asks
recovery-service, which stays the owner of the projects.

**resource-service adapts to recovery-service's API as it is.** recovery-service accepts only authenticated calls: see
[Security](#security-keycloak-token).

| # | Kind | Caller → Provider | Endpoint | Used for |
|---|------|-------------------|----------|----------|
| 1 | Sync REST, through Eureka | resource-service → recovery-service | `GET /projects/{projectId}` | Refuse an allocation for a project that does not exist |
| 2 | Sync REST, through the gateway | web / mobile client → recovery-service | `GET /recovery/projects` | Fill the project picker of the allocation form |

```
 web / mobile ──(2) GET /recovery/projects──▶ api-gateway ──▶ recovery-service
      │                                                            ▲
      │ POST /resources/api/resource-allocations                    │ (1) GET /projects/{id}
      ▼                                                            │     http://recovery-service (Eureka)
 api-gateway ──▶ resource-service ─────────────────────────────────┘
                      │ 200 → save, 201   404 → 404   down → 503
                      ▼
                 resource_db (recovery_project_id UUID, no foreign key)
```

---

## 1. Synchronous check: does the recovery project exist?

### Provider: recovery-service

```
GET /projects/{projectId}          projectId: UUID
200 OK      → RecoveryProject JSON {id, incidentId, forestZoneId, name, description, status, plannedStartDate, ...}
404 Not Found → unknown project
401 / 403   → no valid Keycloak token, or a caller that is not allowed
```

Through the gateway the same endpoint is `GET http://localhost:18080/recovery/projects/{projectId}`.

### Caller: resource-service

* When: in `POST /api/resource-allocations` and `PUT /api/resource-allocations/{id}`, **before** anything is saved,
  only if `recoveryProjectId` is given (an allocation may be unlinked).
* How: `RecoveryProjectClient` uses the **OpenFeign** client `RecoveryServiceApi`. The name `recovery-service` is resolved by **Eureka**:
  no host or port is written in the code. Timeouts: connect 2 s, read 3 s.
* Type: `recoveryProjectId` is a **UUID**, the same type as `RecoveryProject.id` (`GenerationType.UUID`).

| recovery-service answers | resource-service does | Client receives |
|---|---|---|
| `200 OK` | saves the allocation, reserves stock | `201 Created` + `Location` |
| `404 Not Found` | stops, nothing saved | `404` *Recovery project {id} was not found* |
| `401` / `403`, other error, timeout, not registered in Eureka, no token available | stops, nothing saved | `503` *recovery-service is unavailable* |

Switch: `RECOVERY_VALIDATION_ENABLED` (default `true`). Tests run with it off and test the client alone.

### Security (Keycloak token)

recovery-service checks a JWT on every business endpoint. Two kinds of callers exist:

| Caller | Token | What recovery-service allows |
|---|---|---|
| resource-service (backend) | Its own service token: `client_credentials` grant, client `resource-service` | Only `GET /projects/{projectId}` |
| Signed-in user (web / mobile) | User token of the `reverde-app` client | `OFFICER` everything except delete, `ADMIN` everything |

`ServiceTokenProvider` requests the service token from Keycloak, keeps it until 30 s before it expires, and
`RecoveryServiceApiConfig` adds it to each Feign call as `Authorization: Bearer ...`. The secret is `RESOURCE_OAUTH_CLIENT_SECRET`, read from
`Backend/resource-service/.env` (not committed). `Start-Reverde-Platform.ps1` (or `run-all.bat`) creates the Keycloak
client and this file when they are missing. Without the secret, or with Keycloak down and no cached token, an allocation
linked to a project answers `503`; an allocation without project still works.

### Why synchronous here

The allocation cannot be accepted before knowing the answer: an allocation to a project that does not exist would be
wrong data. The cost is a dependency: if recovery-service is down, allocations to a project are refused (503),
while the rest of resource-service (inventory, stock, allocations without project) keeps working.

---

## 2. Synchronous read: list of projects for the form

The web and mobile allocation forms call recovery-service's existing `GET /recovery/projects` through the gateway and show
each project by its name (`projectLabel` in `Frontend/shared/resource-model.ts`). A project id can also be pasted.
The allocation table shows the project name instead of its UUID.
This call uses the signed-in user's token. When nobody is signed in, or the role is not `OFFICER` / `ADMIN`, the form says
so and offers **Sign in** (`projectsProblem` in `resource-model.ts`) instead of showing an empty list.

---

## 3. Asynchronous events

resource-service publishes on RabbitMQ (topic exchange `reverde.events`, durable), **after the database commit**:

| Event | Routing key | Payload |
|---|---|---|
| `ResourceAllocated` | `resource.allocated` | `eventId, type, occurredAt, resourceAllocationId, equipmentId, equipmentName, recoveryProjectId (UUID), quantity` |
| `LowStockDetected` | `resource.low-stock` | `eventId, type, occurredAt, equipmentId, equipmentName, availableUnits, minimumStock` |

No service consumes these two events yet.

resource-service consumes `RecoveryProjectCreated`, published by recovery-service when a project is created
(key `recovery.project.created`, payload `eventId, type, occurredAt, recoveryProjectId, incidentId, name`):
queue `resources.recovery-project-created` with dead-letter queue `.dlq`, idempotent by `eventId`, read model
`GET /api/recovery-projects`. recovery-service writes the event in an outbox table in the same transaction as the project,
then publishes it, so a broker outage delays the event instead of losing it.

---

## 4. How to check the synchronous contract

```powershell
$gw = 'http://localhost:18080'
$h = @{ Authorization = "Bearer $token" }                       # $token: access token of an officer or admin
$p = '<id of an existing project>'                            # copy it from the web app: Recovery, signed in as officer or admin
# allocation linked to it → 201
Invoke-RestMethod "$gw/resources/api/resource-allocations" -Headers $h -Method Post -ContentType application/json -Body (@{equipmentId=1;recoveryProjectId=[string]$p;quantity=1} | ConvertTo-Json)
# unknown project → 404, nothing saved
Invoke-RestMethod "$gw/resources/api/resource-allocations" -Headers $h -Method Post -ContentType application/json -Body '{"equipmentId":1,"recoveryProjectId":"00000000-0000-0000-0000-000000000099","quantity":1}'
# stop recovery-service, try again with $p → 503, stock unchanged
```

| Test | Covers |
|---|---|
| `RecoveryProjectClientTest` | Feign client `recovery-service`, path `/projects/{uuid}`, token header, 200 / 404, and 503 (5xx, refused token, timeout, service stopped, no token), no call without project, switch off |
| `ResourceAllocationServiceTest` | the check runs before the stock is locked and saved; 404 and 503 stop the allocation |
| `ResourceApiIntegrationTests` | allocation API with UUID project ids |
