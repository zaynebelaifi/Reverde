# Volunteer and Resource microservices: what, how, where

This guide follows the tasks of the Checkpoint 2 grid for the two microservices. For each task it gives what was done,
how, where to show it, and how it works.

| | volunteer-service (MS5) | resource-service (MS6) |
|---|---|---|
| Purpose | Volunteers, field activities, registrations | Equipment stock, categories, allocations |
| Port in its container | 8085 | 8086 |
| Path on the Gateway | `/volunteers` | `/resources` |
| Database | `volunteer_db` | `resource_db` |
| Name in Eureka | `VOLUNTEER-SERVICE` | `RESOURCE-SERVICE` |

Short names used below:

- **V** = `Backend/volunteer-service/src/main/java/com/reverde/volunteer`
- **R** = `Backend/resource-service/src/main/java/com/reverde/resource`

---

## Part 1. volunteer-service

### 1.1 Data model and own database

- **What:** three tables, `volunteer`, `activity` and `registration`, plus `recovery_project_ref` and `processed_event`
  for the messages.
- **How:** PostgreSQL. Flyway creates the tables, and Hibernate only checks them (`ddl-auto: validate`).
- **Where:** `V/domain`, `V/repository`, `src/main/resources/db/migration/V1` to `V4`.
- **How it works:** at startup Flyway runs the scripts that were not run yet. `activity.recovery_project_id` is a UUID
  without a foreign key, because the project belongs to the database of recovery-service.

### 1.2 Layers and DTO

- **What:** controller, service, repository, entity. The API never returns an entity.
- **How:** the DTO are Java records.
- **Where:** `V/controller`, `V/service/VolunteerDomainService.java`, `V/repository`, `V/domain`, `V/dto/VolunteerDtos.java`.
- **How it works:** the controller checks the role and the input, the service applies the rules in a transaction, the
  repository talks to the database, and the service builds the response DTO.

### 1.3 CRUD

- **What:** full CRUD on volunteers, activities and registrations.
- **Where:** `VolunteerController`, `ActivityController`, `RegistrationController`.
- **How it works:** `POST` answers 201 with a `Location` header, `GET` and `PUT` answer 200, `DELETE` answers 204.

| Path | Who |
|---|---|
| `/api/volunteers`, `/api/volunteers/{id}` | Officer |
| `/api/volunteers/me` | The signed-in user: read the profile, or join as a volunteer |
| `/api/activities`, `/api/activities/{id}` | Read: any signed-in user. Change: officer |
| `/api/registrations`, `/api/registrations/{id}` | Officer |
| `/api/registrations/me`, `/api/registrations/me/{id}` | The volunteer, for their own registrations only |

**Search, sort and PDF**

- **What:** each list can be searched, sorted and downloaded as a PDF.
- **How:** JPA `Specification` for the search, a fixed list of allowed sort fields, and OpenPDF for the file.
- **Where:** `V/service/ListQuery.java`, `V/export/PdfReport.java`, `V/export/VolunteerExportService.java`; on the website,
  `Frontend/shared/volunteer-api.ts` and the volunteer pages.
- **How it works:** `GET /api/volunteers?search=ami&availability=AVAILABLE&sort=name,desc` filters in the database, not in the
  browser. `/api/volunteers/export` takes the same parameters, so the PDF contains what the screen shows. The same exists for
  `/api/activities` and `/api/registrations`, and `/api/registrations/me/export` gives a volunteer their own list. An unknown
  sort field answers 400. The PDF font includes Arabic.

### 1.4 Business rules

- **Where:** `VolunteerDomainService.java`, and constraints in the database.

| Rule | How it works | Answer |
|---|---|---|
| An email is used once | Checked without looking at upper or lower case, plus a unique constraint | 409 |
| One registration per volunteer and activity | Checked, plus a unique constraint | 409 |
| An activity never takes more people than its capacity | The activity row is locked (`findByIdForUpdate`) while the places are counted, so two people cannot take the last place | 409 |
| The capacity cannot go below the current registrations | Compared in `updateActivity` | 409 |
| An activity or a volunteer with registrations cannot be deleted | Checked before the deletion | 409 |
| A volunteer only sees and cancels their own registrations | The user comes from the token, never from the request | 404 |

### 1.5 Validation, errors and HTTP codes

- **What:** all errors, including 401, 403 and 405, use Problem Details (`application/problem+json`).
- **How:** Bean Validation on the DTO (`@NotBlank`, `@Email`, `@Pattern`, `@Size`, `@Min`) and one `@RestControllerAdvice`.
- **Where:** `V/dto/VolunteerDtos.java`, `V/exception/GlobalExceptionHandler.java`.
- **How it works:** `@Valid` stops a bad request before the service. The handler answers 400 with an `errors` object that
  gives the message of each field. Other codes: 401 not signed in, 403 wrong role, 404 not found, 409 rule broken, 503
  another service is down.

### 1.6 Security

- **What:** a token is required everywhere except `/hello` and the API documentation.
- **Where:** `AuthenticationFilter.java` and `application.yml` in `Backend/api-gateway`, then `V/security/VolunteerCaller.java`.
- **How it works:** the Gateway checks the Keycloak token, removes any `X-User-*` header sent by the client, and adds its own.
  The service reads the role in these headers. `POST /api/volunteers/me` also gives the `VOLUNTEER` role in Keycloak
  (`V/client/KeycloakAdminClient.java`); the user signs in again to use it.

### 1.7 Call to another service with OpenFeign

- **What:** an activity can only be linked to a recovery project that exists.
- **How:** `@FeignClient(name = "recovery-service")`. The name is found in Eureka, so there is no address in the code.
- **Where:** `V/client/RecoveryServiceApi.java` (the interface), `RecoveryServiceApiConfig.java` (adds the service's own token),
  `RecoveryProjectClient.java` (errors), and the time limits in `application.yml`.
- **How it works:** the check runs before saving. 200: the activity is saved. 404: the answer is 404. Service down, error or
  too slow (2 s to connect, 3 s to read): the answer is 503. In the last two cases nothing is saved.

### 1.8 RabbitMQ

- **What:** receives `RecoveryProjectCreated`, sends `VolunteerRegistered`.
- **Where:** `V/config/RabbitConfig.java`, `V/event`, `V/service/RecoveryProjectRefService.java`.
- **How it works:**
  1. recovery-service creates a project and publishes on the exchange `reverde.events` with the key `recovery.project.created`.
  2. The queue `volunteers.recovery-project-created` receives a copy.
  3. The listener saves the project, shown by `GET /api/recovery-projects`.
  4. The id of each event is kept in `processed_event`, so a message that arrives twice is applied once.
  5. An invalid message goes to the queue ending in `.dlq`.
- `VolunteerRegistered` is sent only after the registration is saved. No service listens to it yet: show
  `RecoveryProjectCreated` in the demonstration.

### 1.9 API documentation

- **Where:** `V/config/OpenApiConfig.java`, and `@Operation`, `@ApiResponse`, `@Schema` in the controllers and DTO.
- **How it works:** the Gateway Swagger page loads `/volunteers/v3/api-docs`. **Authorize** takes a token, and each operation
  lists its codes and examples.

### 1.10 Docker, metrics, several copies, CI

- **Where:** `Backend/docker/volunteer-service.Dockerfile`, `docker-compose.yml`, `V/config/VolunteerMetrics.java`,
  `Backend/docker/monitoring`, `.github/workflows/volunteer-service.yml`.
- **How it works:** the image is built in two steps and runs without administrator rights. Prometheus reads port 9085, which
  the Gateway does not expose. Each copy has its own id in Eureka. On each push, GitHub Actions runs the tests, builds the
  image and starts it with PostgreSQL.

---

## Part 2. resource-service

### 2.1 Data model and own database

- **What:** `resource_category`, `equipment`, `resource_allocation`, plus `recovery_project_ref` and `processed_event`.
- **How:** PostgreSQL, Flyway, Hibernate in `validate` mode.
- **Where:** `R/entity`, `R/repository`, `src/main/resources/db/migration/V1` to `V3`.
- **How it works:** a category has several items of equipment, and an item has several allocations. The database itself refuses
  a negative stock (`CHECK (quantity >= 0)`). The recovery project is a UUID without a foreign key.

### 2.2 Layers and DTO

- **Where:** `R/controller`, `R/service`, `R/repository`, `R/entity`, `R/dto`, `R/mapper/ResourceMapper.java`.
- **How it works:** same path as volunteer-service, with a mapper that turns entities into DTO.

### 2.3 CRUD, search and dashboard

- **Where:** `ResourceCategoryController`, `EquipmentController`, `ResourceAllocationController`.

| Path | What it does |
|---|---|
| `/api/resource-categories`, `/{id}` | CRUD of the categories |
| `/api/equipment`, `/{id}` | CRUD, with filters (name, category, condition, location, low stock), sorting and pages |
| `PATCH /api/equipment/{id}/stock` | Add or remove units |
| `/api/equipment/low-stock`, `/api/equipment/stats` | Alerts and dashboard figures |
| `/api/resource-allocations`, `/{id}` | CRUD of the allocations |
| `POST /api/resource-allocations/{id}/return` and `/cancel` | Put the units back in stock |

**Search, sort and PDF**

- **Where:** `R/repository` (specifications), `R/export/PdfReport.java`, `R/export/ResourceExportService.java`.
- **How it works:** allocations have `search` (equipment name and notes) and `sort`; categories have `search` and `sort`
  (`name`, `equipmentCount`, `createdAt`). `/api/equipment/export`, `/api/resource-allocations/export` and
  `/api/resource-categories/export` return the filtered list as a PDF, all pages included.

### 2.4 Business rules

- **Where:** `R/service/ResourceAllocationService.java`, `EquipmentService.java`, `ResourceCategoryService.java`.

| Rule | How it works | Answer |
|---|---|---|
| Never allocate more than the stock | The equipment row is locked (`SELECT ... FOR UPDATE`), the stock is checked and reduced in the same transaction | 409 |
| Broken equipment cannot be allocated | Condition `NEEDS_REPAIR` or `OUT_OF_SERVICE` is refused | 409 |
| Changing an allocation moves only the difference | From 5 to 7 takes 2 more units, from 5 to 3 gives 2 back | 200 |
| Returning or cancelling gives the units back once | Only an `ACTIVE` allocation can be closed | 409 the second time |
| An active allocation cannot be deleted | Return or cancel it first, so stock is never lost | 409 |
| Equipment with allocations, or a category with equipment, cannot be deleted | Checked before the deletion | 409 |
| Two people editing the same item | `@Version`: the second save is refused | 409 |

### 2.5 Validation, errors and HTTP codes

- **Where:** `R/dto`, `R/exception/GlobalExceptionHandler.java`.
- **How it works:** same format and codes as volunteer-service. The insufficient stock error also gives the `available` and
  `requested` quantities. Sorting by an unknown field answers 400.

### 2.6 Security

- **What:** any signed-in user can read. Only `OFFICER` and `ADMIN` can change data.
- **Where:** `/resources/**` in the Gateway `application.yml`, `R/security/CallerInterceptor.java`, registered in
  `R/config/WebConfig.java`.
- **How it works:** the Gateway checks the token (401). The interceptor then runs before every `/api/**` controller and reads the
  role (403), so a refused request never reaches the validation or the stock.

### 2.7 Call to another service with OpenFeign

- **What:** an allocation can only be linked to a recovery project that exists.
- **Where:** `R/client/RecoveryServiceApi.java`, `RecoveryServiceApiConfig.java`, `RecoveryProjectClient.java`.
- **How it works:** same answers as volunteer-service: 404 for an unknown project, 503 when recovery-service is down. The call is
  made before the stock row is locked, so a slow network never blocks the other users. Allocations without a project still work
  when recovery-service is down.

### 2.8 RabbitMQ

- **What:** receives `RecoveryProjectCreated`, sends `ResourceAllocated` and `LowStockDetected`.
- **Where:** `R/config/RabbitConfig.java`, `R/event`, `R/service/RecoveryProjectRefService.java`.
- **How it works:** its queue `resources.recovery-project-created` gets its own copy of the message that volunteer-service also
  receives. An event is applied once, and an invalid one goes to `.dlq`. The two events it sends leave after the transaction is
  saved, and no service listens to them yet.

### 2.9 API documentation

- **Where:** `R/config/OpenApiConfig.java` and the annotations of the controllers and DTO.
- **How it works:** the Gateway serves it at `/resources/v3/api-docs`. Reads list 401, changes list 401 and 403.

### 2.10 Docker, metrics, several copies, CI

- **Where:** `Backend/docker/resource-service.Dockerfile`, `docker-compose.yml`, `R/config/ResourceMetrics.java`,
  `Backend/docker/monitoring`, `.github/workflows/resource-service.yml`.
- **How it works:** as for volunteer-service, with the metrics on port 9086. With two copies, the Gateway shares the requests
  between them. When a copy stops, a read is sent to the other one.

---

## Part 3. What was changed for the grid

| Before | Now |
|---|---|
| `/resources/**` was open: anyone could change the stock without signing in | 401 without a token, 403 without the right role |
| volunteer-service called recovery-service with a load-balanced `RestClient` | OpenFeign, as the grid asks |
| Several errors (401, 403, 405) were not in Problem Details | All errors are |
| `Location` of a new registration pointed to an address that did not exist | `GET /api/registrations/{id}` and `/me/{id}` were added |
| Swagger had no token button, few codes and few examples | Bearer scheme, codes and examples |
| No metrics, no CI, only one copy possible | Prometheus, a Grafana dashboard, GitHub Actions, several copies |
| The `VOLUNTEER` role was missing from the realm files | Added to both |
| The equipment pages worked without signing in | Sign-in panel, and the change buttons only for officers |
| A first `docker compose up` from a new copy stopped volunteer, resource and recovery: they could not read the secret written by `keycloak-setup` | `Backend/scripts/Configure-RecoverySecurity.cjs` makes the file readable by the services |
| No search or sort on the volunteer lists, on allocations and on categories | Search and sort in the database, and buttons on the web and mobile pages |
| No PDF | An **Export PDF** button on every list of the two services |
| The website needed Node.js on each PC | `docker compose --profile web up` also builds and starts it |
| Some first starts failed: the health check of RabbitMQ created a file that RabbitMQ could not read | The check waits for RabbitMQ, and all checks give slow PCs more time |
| A rebuilt service could stay unreachable for minutes | Its current address is published in Eureka (Compose settings) |
| Old databases from another copy of the project stopped incident-service and forest-biodiversity-service | `db-setup` and `forest-db-setup` repair them at start-up |
| No cloud or Kubernetes files | [deployment.md](deployment.md) |

---

## Part 4. The sample questions of the grid

**Q1. Where does your service register with Eureka, and what if Eureka stops?**
In `application.yml`, `eureka.client.service-url.defaultZone`, with the dependency
`spring-cloud-starter-netflix-eureka-client`. If Eureka stops, the Gateway and the services keep their last list in memory,
so calls continue. New or restarted copies are not seen until Eureka is back.

**Q2. Follow a request from the front end to the database.**
Angular sends `POST /resources/api/resource-allocations` with the token. The Gateway checks the token, adds `X-User-*`, asks
Eureka for `RESOURCE-SERVICE` and removes `/resources`. Then: `CallerInterceptor`, `ResourceAllocationController`,
`ResourceAllocationService` (OpenFeign call, then the lock and the stock), the repository, PostgreSQL.

**Q3. Where is the JWT checked? Why 401 or 403?**
In the Gateway, `AuthenticationFilter`, with the public keys of Keycloak. 401: we do not know who you are, the token is missing,
wrong or expired. 403: we know who you are, but your role is not enough.

**Q4. OpenFeign calls a service that is down: what does the user get?**
503 with a Problem Details message, and nothing is saved. `RecoveryProjectClient` catches the Feign error. We do not save,
because we cannot confirm that the project exists. The time limits avoid a long wait.

**Q5. Why its own database? How do you get data of another service?**
So each service can change and be deployed alone. We only keep the id of the project. We ask recovery-service with OpenFeign when
the answer is needed now, or keep a small copy received through RabbitMQ.

**Q6. Add a validation constraint and show the 400.**
In `V/dto/VolunteerDtos.java`, change the name in `VolunteerRequest` to `@NotBlank @Size(min = 3, max = 120) String name`. Rebuild
with `docker compose up -d --build volunteer-service`, then send a name of 2 letters: 400, with `errors.name`.

**Q7. Why the container name of the database and not localhost?**
Inside a container, `localhost` is that container. Compose gives all containers one network where the service name is the
address, so the URL is `jdbc:postgresql://resource-db:5432/resource_db`.

**Q8. Which route serves your documentation, and how do you try a secured endpoint?**
The route `resource-service` (`/resources/**`) or `volunteer-service` (`/volunteers/**`) of the Gateway. Open
http://localhost:18080/swagger-ui.html, choose the service, click **Authorize**, paste an access token, then **Try it out**.

To get a token: sign in on the website, open the browser tools, **Network** tab, choose a request to `/resources`, and copy the
`Authorization` header without the word `Bearer`. It lasts 15 minutes.

---

## Part 5. Demonstration (about 5 minutes)

Before: one officer account, one reporter account, and one recovery project.

1. Swagger without a token, `GET /api/equipment`: 401. With the token of the reporter, `POST /api/equipment`: 403.
2. As officer, create a recovery project on the website. It appears in `GET /resources/api/recovery-projects` and
   `GET /volunteers/api/recovery-projects`: this is RabbitMQ.
3. Allocate 3 units to this project: 201, and the stock goes down. Ask for 999: 409.
4. Create an activity for the project with 1 place. Register one volunteer: 201. Register a second: 409.
5. Stop recovery-service, then allocate to the project again: 503, and the stock did not change. Start it again.

```powershell
docker compose stop recovery-service
```

```powershell
docker compose start recovery-service
```

The Postman collection `documentation/postman/Reverde-Volunteers-Resources.postman_collection.json` does the same checks.
