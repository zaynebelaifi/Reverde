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

For a standalone forest map demo when Docker/PostGIS is unavailable, start the service with
`Backend\forest-biodiversity-service\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=demo`,
then open `http://localhost:4200/#/forests`. The map displays clearly labelled DEMO data.

When the Forest backend is unavailable, the public Forest map still loads the bundled
Tunisia governorate boundary and real GBIF occurrence records directly from the public
GBIF API. It displays a "REAL DATA" banner and never substitutes demo metrics.

Start the backend first with `Backend\run-all.bat -InstallPython`. The local
gateway uses port 18080 to avoid the common 8080 conflict. Both clients call the API Gateway,
never individual service ports.
They inspect actual connectivity and responses for every module.

## Live business workspaces

Forest, Volunteers, Resources, and Incidents have web and mobile workspaces.
Fire Risk and Recovery have web workspaces. All use typed gateway API clients;
incident UI files live in each application's `incidents` folder.

Incident reporting on web and mobile uses a named forest-zone dropdown. Its API call goes through
the Gateway to Incident (`/incidents/api/forest-zones`), then through OpenFeign/Eureka to Biodiversity.
The selected numeric zone ID is validated again when the incident is saved. Loading, empty-list,
unavailable-service and retry states are shown without blocking existing incident reads.
Recovery's web detail view fetches `/recovery/projects/{id}/incident-context`; Recovery calls Incident,
which combines Biodiversity's current forest name with the incident's fire date and coordinates.
The forest name is not duplicated in the database. See the [communication contract](../documentation/contracts/incident-forest-recovery-contract.md).

| Client | Where | Features |
|---|---|---|
| Web | Sidebar **Forest & biodiversity** or `http://localhost:4200/#/forests` | Interactive real map, clickable forest/GBIF/cell cards, forest zones, species catalog, zone-species links, moderated observations, and ADMIN ingestion-job controls |
| Mobile | Bottom tab **Forest** | Browse/add zones and species, link a species to a zone, record field observations |
| Web | Sidebar **Volunteer coordination** or `http://localhost:4200/#/volunteers` | Officers manage volunteer profiles, activities, registrations and attendance; volunteers use a separate project browser with activity capacity, self-enrollment and cancellation |
| Mobile | Bottom tab **People** | Browse/add volunteers and activities, register for an activity, record attendance |
| Web | Sidebar **Equipment & resources** or `http://localhost:4200/#/resources` | Dashboard (stock, utilisation, condition, low-stock alerts), equipment CRUD with search, filters, sorting and paging, stock adjustment, allocation history, allocation life cycle (allocate, edit, return, cancel, delete), category CRUD |
| Web | Sidebar **Fire risk & weather** or `http://localhost:4200/#/fire-risk` | Risk dashboard, assessment CRUD, weather observation CRUD, risk-threshold CRUD, weather links from assessments |
| Web | Sidebar **Fire incidents** or `http://localhost:4200/#/incidents` | Incident and damage-assessment CRUD, dashboard, search, filters, status workflow, and location links |
| Web | Sidebar **Recovery & reforestation** or `http://localhost:4200/#/recovery` | Projects, project details, planting records, and live totals |
| Mobile | Bottom tab **Incidents** | Responsive incident and damage-assessment CRUD, status actions, filters, and details |
| Mobile | Bottom tab **Gear** | Stock overview, search and low-stock filter, equipment details, allocate to a recovery project, record a delivery, return equipment from the field |

The Forest map always includes eight public Tunisian forest place markers (Ichkeul,
Bou Hedma, Chambi, Ain Draham, Tabarka, Djebel Zaghouan, Beni Mtir, and Bulla Regia).
They use OSM place coordinates and are shown with a forest emoji. A dedicated toggle
shows or hides them; clicking a marker opens the place card.

Server validation and conflict messages are displayed to users. Typed clients in `shared`
cover Forest (`forest-api.ts`), Volunteers (`volunteer-api.ts`), Resources (`resource-api.ts`),
Fire Risk (`fire-risk-api.ts`), and Incidents (`incident-api.ts`). Recovery uses `web.APP/src/recovery-api.ts`.
Analytics currently provides connectivity and health endpoints.
Configure the gateway using Connection settings or each application's `public/config.json`.
The development proxy forwards to `http://localhost:18080`.
Android native source is included. The emulator uses 10.0.2.2:18080; a physical device needs
its computer's LAN gateway address. Native iOS builds require macOS.

See [the integration guide](../documentation/gateway-and-clients.md) for configuration and deployment.

## Fire incidents workspace (incident-service)

Web: sidebar **Fire incidents**, the overview module card, or
`http://localhost:4200/#/incidents`. Mobile: the **Incidents** bottom tab or the module card.
Web UI files are in `web.APP/src/incidents/`; mobile UI files are in `mobile.APP/src/incidents/`.
Both reuse `shared/incident-api.ts` and `shared/incident-model.ts`, always through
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
