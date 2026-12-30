# MS6 resource-service — evaluation guide (Ahmed)

## 1. What the microservice does
It manages **equipment** (pumps, hoses, protective suits, vehicles…) and its **allocation** to recovery projects.
- Inventory: categories, equipment items, available stock, condition (NEW → OUT_OF_SERVICE), location.
- **Low-stock** alerts: `quantity <= minimumStock`.
- **Allocation** of a quantity of one equipment item to a `RecoveryProject` (Zayneb's service), which can then be returned or cancelled.

## 2. Data — `resource_db` (PostgreSQL, one database per service)
| Table | Role |
|---|---|
| `resource_category` | categories (unique name) |
| `equipment` | inventory, FK to the category, `version` column for optimistic locking |
| `resource_allocation` | allocations, FK to the equipment, `recovery_project_id` **without an FK** |

Why no FK to `RecoveryProject`? It lives in another database (`recovery_db`). Across microservices we only store the **ID**, and the check goes through recovery-service's **REST API** (diagram 3).

The schema is versioned with **Flyway** (`V1` = tables, `V2` = demo data). Hibernate only **validates** it (`ddl-auto: validate`).

## 3. Layered architecture
`Controller` (REST + validation) → `Service` (business rules, transactions) → `Repository` (Spring Data JPA) → PostgreSQL.
- **DTOs** (Java records) keep the API separate from the JPA entities.
- A `GlobalExceptionHandler` returns every error in the **RFC 7807** format (`problem+json`).
- **Pagination**, **sorting** and **filters** use `Pageable` and JPA `Specification`s.

## 4. Key scenario: allocate 3 units of equipment 1 to project 45 (diagram 15)
1. Angular / Ionic app → `POST /resources/api/resource-allocations` → **Gateway** (port 18080).
2. The Gateway asks **Eureka** where `RESOURCE-SERVICE` runs (`lb://RESOURCE-SERVICE`) and forwards the request.
3. **Synchronous**: resource-service calls `GET http://recovery-service/projects/{uuid}` through Eureka. Unknown project → **404**, service down → **503**.
4. **Pessimistic** lock on the equipment row (`SELECT … FOR UPDATE`): two simultaneous requests cannot take the same stock.
5. Checks: usable condition and enough units. Otherwise → **409 Insufficient stock** (with `available` and `requested`).
6. Stock is reserved and the allocation is inserted **in the same transaction**.
7. **After commit**, the `ResourceAllocated` event is published (RabbitMQ, key `resource.allocated`, diagram 16). Response: **201 Created** with a `Location` header.

The allocation form lists the projects with recovery-service's own `GET /recovery/projects`. Full contract: [`contracts/resource-recovery-contract.md`](contracts/resource-recovery-contract.md).

Why the REST call before the lock? So a database lock is never held during a network call.
Why publish after commit? So no consumer ever receives an event about an allocation that was rolled back.

## 5. Eureka, Gateway, documentation (evaluation on 02/12)
- **Eureka** = the service registry. At startup each service registers itself (`RESOURCE-SERVICE`); the dashboard is at http://localhost:8761.
- **Gateway** = the single entry point. Its route `/resources/**` goes to `lb://RESOURCE-SERVICE` and removes the prefix (`StripPrefix=1`): `GET /resources/api/equipment` reaches the service as `GET /api/equipment`. It also handles CORS for the Angular web and Ionic mobile apps.
- **The difference**: Eureka tells *where* a service runs; the Gateway *receives* the client request and *forwards* it to an instance.
- **Centralized documentation**: http://localhost:18080/swagger-ui.html. The drop-down shows each service's Swagger, loaded through the Gateway (`/resources/v3/api-docs`). Each service still owns its own documentation.

## 6. Frontend (Angular web + Ionic mobile)
- `shared/resource-api.ts`: one typed client for both apps, always through the Gateway (`/resources/...`), never the service port.
- **Web** (`http://localhost:4200/#/resources`): Dashboard, Equipment, Allocations and Categories tabs. Every CRUD operation, stock adjustment, allocation life cycle, search, filters, sorting, paging and PDF export.
- **Mobile** (`http://localhost:8100`, **Equipment** tab): field view to check stock, allocate, record a delivery and return equipment.
- Business errors from the API (409, 400, 404) are displayed as readable messages; destructive actions ask for confirmation.

## 7. Demo (5 minutes)
1. Run `docker compose --profile web up -d --build` from the project root, then show Eureka (RESOURCE-SERVICE and API-GATEWAY are `UP`).
2. Open the centralized Swagger, pick *Equipment & Resources*, click **Authorize** and paste an officer's access token (without it every call answers 401), run `GET /api/equipment/stats` (Try it out sends it to `/resources/api/equipment/stats`).
3. `POST /resources/api/resource-allocations` with `{"equipmentId":1,"recoveryProjectId":"<uuid of a project created in recovery>","quantity":3}` → 201, then show that the stock went down.
4. Same request with `"quantity":999` → 409 Insufficient stock.
5. `POST /resources/api/resource-allocations/{id}/return` → the stock goes back up.
6. `GET /resources/api/equipment/low-stock` → the alerts.
7. Frontend: open `http://localhost:4200`, click **Check all services** (7/7), then **Equipment & resources**:
   dashboard → add an item → allocate more than available (409 shown) → allocate 3 → return it → stock is back.
8. Mobile: `npm run start:mobile`, open `http://localhost:8100` (phone size), **Equipment** tab → allocate and return from the field.

## 8. Likely questions
- *Who can change the stock?* Only an OFFICER or ADMIN (403 otherwise). Any signed-in user can read; without a token the Gateway answers 401.
- *Why one database per service?* Independence: each service owns its data and can evolve or be deployed on its own.
- *What happens if recovery-service is down?* An allocation linked to a project is refused with 503 (nothing saved); inventory, stock and allocations without a project keep working.
- *What if a message arrives twice?* Each event has an `eventId`, stored in `processed_event` in the same transaction: the second copy is skipped.
- *What if a message is invalid?* It is rejected without requeue and goes to the dead-letter queue (`….dlq`).
- *How do you prevent over-allocation?* A pessimistic lock when allocating, `@Version` (optimistic lock) on updates, and a database constraint `CHECK (quantity >= 0)`.
- *Why RabbitMQ in addition to REST?* REST when the answer is needed right away (does the project exist?); RabbitMQ to inform other services, which process the information later.
