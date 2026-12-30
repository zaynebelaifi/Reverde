# Resource Service (MS6) — Equipment management & resource allocation

Owner: **Ahmed** · Port **8086** · Eureka **`RESOURCE-SERVICE`** · Gateway prefix **`/resources`** · Database **`resource_db`** (PostgreSQL)

The service owns the equipment inventory: categories, equipment items and their stock levels, low-stock alerts, and the allocation of equipment to recovery projects.

## Domain model

```text
ResourceCategory 1 ──── 0..* Equipment 1 ──── 0..* ResourceAllocation ┄┄> RecoveryProject (recovery-service, by ID)
```

| Entity | Main fields | Rules |
|---|---|---|
| `ResourceCategory` | id, name (unique), description | Cannot be deleted while it contains equipment |
| `Equipment` | id, category, name, description, **quantity** (units available), **minimumStock**, condition, location, version | Low stock when `quantity <= minimumStock`; `@Version` optimistic locking |
| `ResourceAllocation` | id, equipment, **recoveryProjectId** (UUID), quantity, allocatedOn, returnedOn, status, notes | `ACTIVE` reserves stock; `RETURNED` / `CANCELLED` release it |

* `EquipmentCondition`: `NEW`, `GOOD`, `FAIR` (allocatable), `NEEDS_REPAIR`, `OUT_OF_SERVICE` (not allocatable).
* `recoveryProjectId` is a **cross-service reference**: a plain ID column, not a foreign key, because `RecoveryProject` lives in `recovery_db`.

## REST API

Paths below are the service paths. Through the gateway, prefix them with **`/resources`**: for example, `GET http://localhost:18080/resources/api/equipment`.

| Method | Path | Description |
|---|---|---|
| GET | `/api/resource-categories?search=&sort=` | List categories with their equipment count |
| POST | `/api/resource-categories` | Create (409 on duplicate name) |
| GET/PUT/DELETE | `/api/resource-categories/{id}` | Read / update / delete (409 if not empty) |
| GET | `/api/equipment?name=&categoryId=&condition=&location=&lowStock=&page=&size=&sort=` | Paginated search with filters |
| POST | `/api/equipment` | Add equipment |
| GET/PUT/DELETE | `/api/equipment/{id}` | Read / update / delete (409 if it has allocation history) |
| PATCH | `/api/equipment/{id}/stock` | Adjust stock: `{"delta": 5}` delivery, `{"delta": -2}` loss |
| GET | `/api/equipment/low-stock` | Items at or below their minimum stock |
| GET | `/api/equipment/stats` | Dashboard: units available/allocated, per category, per condition |
| GET | `/api/equipment/{id}/allocations` | Allocation history of one item |
| GET | `/api/resource-allocations?equipmentId=&recoveryProjectId=&status=&search=&sort=` | Paginated search; `search` looks in the equipment name and the notes |
| GET | `/api/equipment/export`, `/api/resource-allocations/export`, `/api/resource-categories/export` | The same lists as a PDF, with the same filters |
| POST | `/api/resource-allocations` | **Allocate** `{equipmentId, recoveryProjectId, quantity}` → 201 + `Location` |
| GET | `/api/recovery-projects` | Recovery projects received through `RecoveryProjectCreated` events published by recovery-service |
| GET/PUT | `/api/resource-allocations/{id}` | Read / change an ACTIVE allocation (stock difference reserved or released) |
| POST | `/api/resource-allocations/{id}/return` | Equipment came back → stock released |
| POST | `/api/resource-allocations/{id}/cancel` | Cancel → stock released |
| DELETE | `/api/resource-allocations/{id}` | Delete a closed allocation (409 if ACTIVE) |
| GET | `/hello` | Instance identity (shared team contract) |

**Who can do what.** The Gateway checks the Keycloak token on every `/resources/**` path except `/hello` and
`/v3/api-docs`. The service checks again with the `X-User-*` headers set by the Gateway (`CallerInterceptor`):
any signed-in user can read, only `OFFICER` and `ADMIN` can create, change or delete.

Errors use RFC 7807 `application/problem+json`: `400` validation (with an `errors` map per field), `401` not signed in, `403` role not allowed, `404` unknown record, `409` insufficient stock / unusable equipment / conflict, `503` recovery-service unavailable.
Behind the gateway, `Location` headers and Swagger server URLs point to `http://<gateway>/resources/...` (forwarded headers).

## Allocation workflow (diagrams 15 and 16)

1. Check the recovery project with `GET http://recovery-service/projects/{id}` (UUID), a synchronous REST call through Eureka with an **OpenFeign** client, `RecoveryServiceApi` (2 s / 3 s timeouts). Unknown project → `404`, recovery-service down → `503`. Switch: `RECOVERY_VALIDATION_ENABLED` (default `true`).
2. Lock the equipment row (`SELECT … FOR UPDATE`) so concurrent requests never allocate the same units.
3. Check the condition and the available quantity (409 `Insufficient stock` with `available` / `requested`).
4. Reserve the stock and insert the `ResourceAllocation` in the same transaction.
5. After commit, publish **`ResourceAllocated`** (`reverde.events`, key `resource.allocated`), plus **`LowStockDetected`** (`resource.low-stock`) when an item crosses its threshold. The service also consumes **`RecoveryProjectCreated`** (queue `resources.recovery-project-created`, read model `GET /api/recovery-projects`), published by recovery-service when a project is created. The synchronous check sends a Keycloak service token (`RESOURCE_OAUTH_CLIENT_SECRET`, created by `Start-Reverde-Platform.ps1`). Full contract: [`documentation/contracts/resource-recovery-contract.md`](../../documentation/contracts/resource-recovery-contract.md).

## Clients

The Angular web app (`Frontend/web.APP`, `http://localhost:4200/#/resources`) and the Ionic mobile app
(`Frontend/mobile.APP`, **Equipment** tab) use this API through the gateway. See `Frontend/README.md`.

## Run

`Backend/run-all.bat` starts PostgreSQL automatically (Docker). To run the service alone:

```powershell
cd Backend
docker compose up -d resource-db          # PostgreSQL 16, resource_db, reverde/reverde
cd resource-service
.\mvnw.cmd spring-boot:run
```

Flyway creates the schema (`V1__create_resource_schema.sql`) and loads demo data (`V2__seed_demo_data.sql`).

| Environment variable | Default |
|---|---|
| `RESOURCE_DB_URL` / `RESOURCE_DB_USER` / `RESOURCE_DB_PASSWORD` | `jdbc:postgresql://localhost:5432/resource_db` / `reverde` / `reverde` |
| `EUREKA_URL` | `http://localhost:8761/eureka/` |
| `RECOVERY_VALIDATION_ENABLED` | `true` |
| `RESOURCE_EVENTS_ENABLED` | `true` (RabbitMQ is started by `Start-Reverde.ps1`; if it is down, REST still works and events are only logged as errors) |

## Tests

```powershell
.\mvnw.cmd test
```

43 tests run on H2 (PostgreSQL mode, same Flyway scripts): API integration tests (CRUD, validation, stock rules, allocation life cycle, gateway prefix in Swagger and `Location`), 401 / 403 and OpenAPI tests, Mockito tests of the allocation rules, the OpenFeign client, the RabbitMQ event contracts, and the shared `/hello` tests.

## Metrics and several copies

With Docker, metrics are on the internal port 9086 (`/actuator/prometheus`), including `reverde_equipment_units` (available / allocated) and `reverde_equipment_low_stock`. See `DOCKER.md` for Prometheus and Grafana.
To run two copies behind the Gateway: `docker compose up -d --no-deps --scale resource-service=2 resource-service`. The row lock on the equipment keeps the stock right whichever copy answers.

## Demo through the gateway

```powershell
# $token: a Keycloak access token of an officer. Get one by signing in to the web app and copying the
# Authorization header of any request (browser tools, Network tab), without the word "Bearer".
$h = @{ Authorization = "Bearer $token" }
Invoke-RestMethod http://localhost:18080/resources/api/equipment/stats -Headers $h
Invoke-RestMethod http://localhost:18080/resources/api/resource-allocations -Headers $h -Method Post -ContentType application/json -Body '{"equipmentId":1,"recoveryProjectId":"<project uuid>","quantity":3}'
Invoke-RestMethod http://localhost:18080/resources/api/equipment/low-stock -Headers $h
```
