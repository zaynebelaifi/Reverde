# Reverde clients

Angular web (`web.APP`) and Ionic Angular/Capacitor mobile (`mobile.APP`) share a typed gateway client in `shared`.

```powershell
npm ci
npm start                  # web: localhost:4200
npm run start:mobile       # mobile preview: localhost:8100
npm test
npm run build
npm run mobile:sync
npm run mobile:android     # Android Studio/SDK required
```

Start the backend first. Both clients call the API Gateway, never individual service ports.
They inspect actual connectivity and responses for every module.

## Equipment & resources workspace (resource-service)

The equipment business workspace is live in both clients. It talks to `resource-service` through the gateway
prefix `/resources` with the typed client `shared/resource-api.ts` (contract and helpers in `shared/resource-model.ts`).

| Client | Where | Features |
|---|---|---|
| Web | Sidebar **Equipment & resources** or `http://localhost:4200/#/resources` | Dashboard (stock, utilisation, condition, low-stock alerts), equipment CRUD with search, filters, sorting and paging, stock adjustment, allocation history, allocation life cycle (allocate, edit, return, cancel, delete), category CRUD |
| Mobile | Bottom tab **Equipment** | Stock overview, search and low-stock filter, equipment details, allocate to a recovery project, record a delivery, return equipment from the field |

Server rules are shown to the user as readable messages (for example `Insufficient stock: 4 units available, 10 requested.`).
Fire incidents also has its own workspace; remaining modules show connectivity checks.
Configure the gateway using Connection settings or each application's `public/config.json`.
The development proxy forwards to `http://localhost:18080`, matching the current gateway.
Android native source is included. The emulator uses 10.0.2.2:18080; a physical device needs
its computer's LAN gateway address. Native iOS builds require macOS.

See [the integration guide](../documentation/gateway-and-clients.md) for configuration and deployment.

## Fire incidents workspace (incident-service)

Web: sidebar **Fire incidents**, the overview module card, or
`http://localhost:4200/#/incidents`. Mobile: the **Incidents** bottom tab or the module card.
Both use the same responsive Angular workspace and typed API client, always through
the gateway's `/incidents` prefix.

- Dashboard counts by status, recent reports, and recent assessments.
- Incident create/read/update/delete, search, status/date filters, sorting, and local paging.
- Incident details with forest zone, coordinates, external location link, and linked assessments.
- Damage-assessment create/read/update/delete, incident/severity filters, burned area and notes.
- Reported → Verified → Closed actions; closed incidents cannot be reopened.
- Deletion confirmation; incidents with assessments must have their assessments removed first.
- Required-field validation, readable backend conflict messages, loading/error/empty states,
  and accessible native dialogs with keyboard focus containment.

Incident service still exposes `/hello` for the shared connectivity checks alongside its
business API. Analytics must be started separately using
`Backend/analytics-service/start.ps1`; Eureka registration and gateway refresh take a short time.
Photos, archiving, and recovery-project linking are not exposed by the current incident API.
