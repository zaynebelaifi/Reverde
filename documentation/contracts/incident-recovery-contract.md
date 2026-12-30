# Incident–Recovery API Contract

**ReVerde · Backend service integration · Draft for team agreement**  
Provider: `incident-service` (MS3) · Consumer: `recovery-service` (MS4)  
Transport: synchronous REST through Eureka / Spring Cloud LoadBalancer  
Gateway prefixes: `/incidents` and `/recovery`

## 1. Purpose and service ownership

`incident-service` owns fire incidents and damage assessments. `recovery-service`
owns recovery projects and planting records. Recovery stores the external
incident identifier as a reference; it does not create a cross-service database
foreign key or read the Incident database directly.

Relationship: one fire incident may be referenced by zero or more recovery
projects. A recovery project references one incident. Damage assessments remain
owned by Incident and are read by Recovery when needed.

```text
Client → API Gateway → recovery-service
                           ├─ REST via Eureka → incident-service (validate incident)
                           ├─ PostgreSQL recovery_db (projects, plantings)
                           └─ RabbitMQ reverde.events (project-created event)
                                  ├─ resource-service read model
                                  └─ volunteer-service read model
```

## 2. Contract summary

| Concern | Agreed contract |
|---|---|
| Incident service name | `incident-service` (Eureka logical name) |
| Incident API prefix | `/fire-incidents` |
| Recovery service name | `recovery-service` |
| Recovery API prefix | `/projects` |
| Incident ID | Positive numeric `Long` in Incident; sent in Recovery request as a decimal string because Recovery's existing column is `VARCHAR(100)` |
| Authentication | None configured in the current local implementation |
| Synchronous calls | Recovery → Incident: validate incident on create; retrieve assessments on demand |
| Asynchronous event | Recovery → Resource and Volunteer: `RecoveryProjectCreated` after project DB commit |
| Persistence boundary | Each service uses its own database; no shared tables or cross-database joins |

## 3. Incident REST endpoints Recovery consumes

### 3.1 Validate incident before creating a recovery project

```http
GET /fire-incidents/{id}
```

Direct local URL: `http://localhost:8083/fire-incidents/{id}`  
Gateway URL: `http://localhost:18080/incidents/fire-incidents/{id}`  
Recovery calls the Eureka URI `http://incident-service/fire-incidents/{id}`. The
load balancer resolves the logical name to a healthy registered instance.

Successful response (`200`, representative fields from the current Incident entity):

```json
{
  "id": 42,
  "forestZoneId": 7,
  "fireDate": "2026-11-30",
  "latitude": 36.8,
  "longitude": 10.2,
  "status": "VERIFIED"
}
```

Recovery relies on `id` to confirm the incident exists. The remaining fields are
owned by Incident and are not copied into Recovery. Recovery does not currently
require `status` to equal `VERIFIED`; adding such a business rule needs agreement
from both service owners.

### 3.2 Read incident damage assessments

```http
GET /fire-incidents/{id}/damage-assessments
```

Direct local URL: `http://localhost:8083/fire-incidents/{id}/damage-assessments`  
Gateway URL: `http://localhost:18080/incidents/fire-incidents/{id}/damage-assessments`

Response is `200` with a JSON array (empty when the incident exists but has no
assessment records):

```json
[
  {
    "id": 81,
    "incidentId": 42,
    "burnedAreaHa": 18.5,
    "severity": "HIGH",
    "notes": "North slope affected"
  }
]
```

Recovery exposes a convenience endpoint that resolves its project ID to the
Incident ID and then returns this list without storing or changing it:

```http
GET /projects/{projectId}/incident-assessments
```

Gateway URL: `http://localhost:18080/recovery/projects/{projectId}/incident-assessments`.

## 4. Recovery project creation and cross-service validation

### Request

```http
POST /projects
Content-Type: application/json
```

```json
{
  "incidentId": "42",
  "forestZoneId": "7",
  "name": "Tabarka north slope restoration",
  "description": "Restore native vegetation in the burned area",
  "plannedStartDate": "2026-12-10",
  "targetCompletionDate": "2027-06-30"
}
```

`incidentId` must be a positive decimal string that maps to the Incident service's
`Long` ID. `forestZoneId` stays a string in the current Recovery model. Dates use
ISO `YYYY-MM-DD`, and target completion must not precede the planned start.

### Workflow and outcomes

1. Gateway routes `/recovery/**` to the Recovery instance discovered in Eureka.
2. Recovery validates required fields and parses `incidentId` as a positive number.
3. Recovery makes a synchronous `GET /fire-incidents/{id}` call using the
   Eureka service name `incident-service`; connect/read timeouts are 2/3 seconds.
4. If Incident confirms the same ID, Recovery saves its project in `recovery_db`.
5. After the database transaction commits, Recovery publishes
   `RecoveryProjectCreated` to RabbitMQ. A broker outage is logged and does not
   undo an already committed project or change its successful HTTP response.

| Condition | Recovery response | Project persisted? |
|---|---:|---|
| Valid request and Incident found | `201 Created` | Yes |
| Missing, invalid, zero, or nonnumeric `incidentId` | `400 Bad Request` | No |
| Incident service says ID does not exist | `404 Not Found` | No |
| Incident cannot be reached / times out | `503 Service Unavailable` | No |
| Incident responds with a different ID or invalid empty body | `502 Bad Gateway` | No |

The current Incident endpoint returns `404` when the requested incident does not
exist. Its assessments endpoint returns `404` for an unknown incident and `200 []`
when an existing incident has no assessments.

## 5. Asynchronous event Recovery publishes

This is the existing downstream contract expected by both Resource and Volunteer;
it complements the direct Incident REST calls and is not a request to those
services.

| Property | Value |
|---|---|
| Broker | RabbitMQ |
| Exchange | `reverde.events` (durable topic exchange) |
| Routing key | `recovery.project.created` |
| Consumers | `resource-service`, `volunteer-service` |
| Consumer queues | `resources.recovery-project-created`, `volunteers.recovery-project-created` |
| Delivery point | After Recovery DB commit |

Payload:

```json
{
  "eventId": "f268c953-ae55-49a0-9ef7-8786d36f5f2b",
  "type": "RecoveryProjectCreated",
  "occurredAt": "2026-12-08T13:00:00Z",
  "recoveryProjectId": "d1419ca4-f0fc-4ec0-9d18-409c7b6b2973",
  "incidentId": "42",
  "name": "Tabarka north slope restoration"
}
```

Consumers should deduplicate on `eventId`. This implementation uses best-effort
publishing after commit; it logs broker errors but does not currently persist an
outbox for automatic retry. If reliable delivery across broker outages is
required, the team should add an outbox/retry contract in a later change.

## 6. Identifier compatibility and migration note

Incident's key is generated as a numeric `Long`, while the existing Recovery
schema and request DTO use a string `incidentId`. This implementation preserves
that schema and API shape, accepts only positive numeric strings for new
integrated project creation, and stores their canonical decimal form (for
example, request `"0042"` is stored as `"42"`). No DB migration or Incident
schema change is needed.

Older local/test project rows with placeholder values such as `docker-test-001`
or `123456789AAABBB` are not rewritten. Such rows cannot be used to fetch
assessments until their Incident IDs are corrected to real numeric IDs.

## 7. Local integration verification

Start Eureka on `8761`, Incident on `8083`, Recovery on `8084`, Gateway on
`18080`, PostgreSQL for both services, and the shared RabbitMQ broker on `5672`
when verifying downstream event delivery. Ensure Eureka shows both Incident and
Recovery as `UP`.

```powershell
# Confirm Incident itself
Invoke-RestMethod http://localhost:18080/incidents/fire-incidents/42

# Create through the gateway using a real Incident ID
$body = @{
  incidentId = "42"; forestZoneId = "7"; name = "Contract test restoration"
  description = "Integration check"; plannedStartDate = "2026-12-10"
  targetCompletionDate = "2027-06-30"
} | ConvertTo-Json
$project = Invoke-RestMethod -Method Post `
  -Uri http://localhost:18080/recovery/projects `
  -ContentType application/json -Body $body
$project

# Fetch the assessments owned by Incident for that Recovery project
Invoke-RestMethod "http://localhost:18080/recovery/projects/$($project.id)/incident-assessments"

# Verify downstream read models after RabbitMQ delivery
# (both need a signed-in user: $token is a Keycloak access token)
Invoke-RestMethod http://localhost:18080/resources/api/recovery-projects -Headers @{ Authorization = "Bearer $token" }
Invoke-RestMethod http://localhost:18080/volunteers/api/recovery-projects -Headers @{ Authorization = "Bearer $token" }
```

Expected: creation returns `201` with a Recovery project UUID; assessment read
returns a JSON array; Resource and Volunteer eventually show the project after
consuming the event. For a not-found validation, use a positive but nonexistent
Incident ID and expect `404` with no new Recovery project. If Incident is stopped,
expect `503` and no new project. Use the shared Gateway Swagger UI at
`http://localhost:18080/swagger-ui.html` to inspect the published operations.

## 8. Agreement checklist

- [ ] Incident owner confirms the endpoint paths and response fields above.
- [ ] Recovery and Incident owners agree new project references use positive numeric IDs.
- [ ] Team confirms no `VERIFIED`-status gate is required at project creation.
- [ ] Resource and Volunteer owners confirm the Recovery event name, routing key, and payload remain compatible.
- [ ] Team accepts best-effort event delivery for now or schedules an outbox/retry enhancement.
