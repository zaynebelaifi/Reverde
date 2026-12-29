# Checkpoint 2 diagrams

These diagrams show the project as it runs now. The older images in this folder show the Checkpoint 1 design.

## Final architecture

Image: [4-final-architecture.png](4-final-architecture.png)

```mermaid
flowchart LR
    client["Angular website<br/>Ionic mobile app"]
    keycloak["Keycloak<br/>login and roles"]
    gateway["API Gateway<br/>routes and token check"]
    eureka["Eureka<br/>service registry"]

    subgraph services["Microservices, each with its own PostgreSQL database except Analytics"]
        forest["Forest and biodiversity<br/>forest_db"]
        incident["Incidents<br/>incident_db"]
        risk["Fire risk<br/>fire_risk_db"]
        analytics["Analytics<br/>photo AI, risk score"]
        recovery["Recovery<br/>recovery_db"]
        volunteer["Volunteers<br/>volunteer_db"]
        resource["Resources<br/>resource_db"]
    end

    rabbit[["RabbitMQ<br/>reverde.events"]]

    client -->|login| keycloak
    client -->|HTTP with token| gateway
    gateway -->|public keys| keycloak
    gateway -->|finds services| eureka
    gateway -->|"lb:// routes"| services
    services -->|register| eureka

    incident -->|zones| forest
    forest -->|incidents of a zone| incident
    incident -->|risk of a zone| risk
    incident -->|photos| analytics
    risk -->|zone| forest
    risk -->|score| analytics
    recovery -->|verified incident| incident
    volunteer -->|project| recovery
    resource -->|project| recovery

    incident -.->|incident.verified| rabbit
    rabbit -.->|incident.verified| recovery
    recovery -.->|recovery.project.created| rabbit
    rabbit -.->|recovery.project.created| volunteer
    rabbit -.->|recovery.project.created| resource
```

Solid lines are HTTP calls. Dotted lines are RabbitMQ messages.

## Scenario 1: report a fire with a photo

Image: [5-sequence-report-incident.png](5-sequence-report-incident.png)

```mermaid
sequenceDiagram
    actor U as Reporter
    participant W as Website
    participant K as Keycloak
    participant G as Gateway
    participant I as Incidents
    participant F as Forest
    participant R as Fire risk
    participant A as Analytics

    U->>W: Sign in
    W->>K: Login page (PKCE)
    K-->>W: Access token (JWT)
    U->>W: Choose the zone, take the photo, send
    W->>G: POST /incidents/fire-incidents + token
    G->>G: Check the token
    G->>I: POST /fire-incidents
    I->>F: GET /api/forest-zones/{id} (OpenFeign)
    F-->>I: Zone found
    I->>I: Save as REPORTED
    I->>R: Latest risk of the zone (OpenFeign)
    R-->>I: Risk level and score
    I-->>W: 201 Created
    W->>G: POST /incidents/fire-incidents/{id}/photos
    G->>I: Photo
    I->>A: Is it a fire? (load-balanced RestClient)
    A-->>I: Label and confidence
    I-->>W: 201 Created, photo with its analysis
```

## Scenario 2: verify the incident and plan the recovery

Image: [6-sequence-verify-and-recover.png](6-sequence-verify-and-recover.png)

```mermaid
sequenceDiagram
    actor O as Officer
    participant W as Website
    participant G as Gateway
    participant I as Incidents
    participant M as RabbitMQ
    participant R as Recovery
    participant V as Volunteers
    participant S as Resources

    O->>W: Verify the incident
    W->>G: PATCH /incidents/fire-incidents/{id}/status + token
    G->>I: PATCH, with the user's role
    I->>I: REPORTED to VERIFIED
    I-->>W: 200 OK
    I--)M: incident.verified
    M--)R: incident.verified
    R->>R: Save the notification
    O->>W: Create a recovery project
    W->>G: POST /recovery/projects + token
    G->>R: POST /projects
    R->>I: GET /api/incidents/{id} (OpenFeign, service token)
    I-->>R: Status VERIFIED
    R->>R: Save the project and its event
    R-->>W: 201 Created
    R--)M: recovery.project.created
    M--)V: recovery.project.created
    M--)S: recovery.project.created
    V->>V: Save the project reference
    S->>S: Save the project reference
```

## Scenario 3: refused calls and a stopped service

Image: [7-sequence-errors.png](7-sequence-errors.png)

```mermaid
sequenceDiagram
    participant W as Client
    participant G as Gateway
    participant I as Incidents
    participant F as Forest
    participant R as Fire risk

    Note over W,G: No token
    W->>G: GET /incidents/fire-incidents
    G-->>W: 401, the call never reaches Incidents

    Note over W,I: Wrong role
    W->>G: PATCH .../status with a REPORTER token
    G->>I: PATCH, role REPORTER
    I-->>W: 403, only an officer can verify

    Note over I,F: Forest is stopped
    W->>G: POST /incidents/fire-incidents
    G->>I: POST /fire-incidents
    I-xF: Zone lookup fails
    I-->>W: 503, nothing is saved

    Note over I,R: Fire risk is stopped
    W->>G: POST /incidents/fire-incidents
    G->>I: POST /fire-incidents
    I->>F: Zone lookup
    F-->>I: Zone found
    I-xR: Risk lookup fails
    I-->>W: 201 Created, risk marked unavailable
```
