# Contract: resource-service (MS6) → recovery-service (MS4)

After a fire, recovery-service creates a **recovery project** (replanting, clean-up…).
resource-service owns the **equipment stock** and allocates equipment to those projects.
The two services never share a database: resource-service only stores the project **id** and asks
recovery-service, which stays the owner of the projects.

**resource-service adapts to recovery-service's API as it is.** Nothing was added to recovery-service for this integration.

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

### Provider: recovery-service (unchanged)

```
GET /projects/{projectId}          projectId: UUID
200 OK      → RecoveryProject JSON {id, incidentId, forestZoneId, name, description, status, plannedStartDate, ...}
404 Not Found → unknown project
```

Through the gateway the same endpoint is `GET http://localhost:18080/recovery/projects/{projectId}`.

### Caller: resource-service

* When: in `POST /api/resource-allocations` and `PUT /api/resource-allocations/{id}`, **before** anything is saved,
  only if `recoveryProjectId` is given (an allocation may be unlinked).
* How: `RecoveryProjectClient`, a `@LoadBalanced RestClient`. `http://recovery-service` is resolved by **Eureka**:
  no host or port is written in the code. Timeouts: connect 2 s, read 3 s.
* Type: `recoveryProjectId` is a **UUID**, the same type as `RecoveryProject.id` (`GenerationType.UUID`).

| recovery-service answers | resource-service does | Client receives |
|---|---|---|
| `200 OK` | saves the allocation, reserves stock | `201 Created` + `Location` |
| `404 Not Found` | stops, nothing saved | `404` *Recovery project {id} was not found* |
| other error, timeout, not registered in Eureka | stops, nothing saved | `503` *recovery-service is unavailable* |

Switch: `RECOVERY_VALIDATION_ENABLED` (default `true`). Tests run with it off and test the client alone.

### Why synchronous here

The allocation cannot be accepted before knowing the answer: an allocation to a project that does not exist would be
wrong data. The cost is a dependency: if recovery-service is down, allocations to a project are refused (503),
while the rest of resource-service (inventory, stock, allocations without project) keeps working.

---

## 2. Synchronous read: list of projects for the form

The web and mobile allocation forms call recovery-service's existing `GET /recovery/projects` through the gateway and show
each project by its name (`projectLabel` in `Frontend/shared/resource-model.ts`). A project id can also be pasted.
The allocation table shows the project name instead of its UUID.

---

## 3. Asynchronous events (resource-service side only)

resource-service publishes on RabbitMQ (topic exchange `reverde.events`, durable), **after the database commit**:

| Event | Routing key | Payload |
|---|---|---|
| `ResourceAllocated` | `resource.allocated` | `eventId, type, occurredAt, resourceAllocationId, equipmentId, equipmentName, recoveryProjectId (UUID), quantity` |
| `LowStockDetected` | `resource.low-stock` | `eventId, type, occurredAt, equipmentId, equipmentName, availableUnits, minimumStock` |

It also owns a consumer, ready for when recovery-service publishes `RecoveryProjectCreated`
(key `recovery.project.created`, payload `eventId, type, occurredAt, recoveryProjectId, incidentId, name`):
queue `resources.recovery-project-created` with dead-letter queue `.dlq`, idempotent by `eventId`, read model
`GET /api/recovery-projects`. recovery-service's own asynchronous part (publishing and consuming) belongs to its owner.

---

## 4. How to check the synchronous contract

```powershell
$gw = 'http://localhost:18080'
$p = (Invoke-RestMethod "$gw/recovery/projects")[0].id        # an existing project (recovery-service)
Invoke-RestMethod "$gw/recovery/projects/$p"                  # 200
# allocation linked to it → 201
Invoke-RestMethod "$gw/resources/api/resource-allocations" -Method Post -ContentType application/json -Body (@{equipmentId=1;recoveryProjectId=[string]$p;quantity=1} | ConvertTo-Json)
# unknown project → 404, nothing saved
Invoke-RestMethod "$gw/resources/api/resource-allocations" -Method Post -ContentType application/json -Body '{"equipmentId":1,"recoveryProjectId":"00000000-0000-0000-0000-000000000099","quantity":1}'
# stop recovery-service, try again with $p → 503, stock unchanged
```

| Test | Covers |
|---|---|
| `RecoveryProjectClientTest` | path `/projects/{uuid}` on `http://recovery-service`, 200 / 404 / 503, no call without project, switch off |
| `ResourceAllocationServiceTest` | the check runs before the stock is locked and saved; 404 and 503 stop the allocation |
| `ResourceApiIntegrationTests` | allocation API with UUID project ids |
