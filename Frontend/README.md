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

Start the backend first with `Backend\run-all.bat -InstallPython -PortOffset 10000`. The local
gateway uses port 18080 to avoid the common 8080 conflict. Both clients call the API Gateway,
never individual service ports.
They inspect actual connectivity and responses for every module.

## Implemented domain workspaces

Each workspace uses a typed client under `shared` and talks through its public gateway prefix.

| Client | Where | Features |
|---|---|---|
| Web | Sidebar **Forest & biodiversity** or `http://localhost:4200/#/forests` | Forest zones, species catalog, zone-species links, biodiversity observation entry and history |
| Mobile | Bottom tab **Forest** | Browse/add zones and species, link a species to a zone, record field observations |
| Web | Sidebar **Volunteer coordination** or `http://localhost:4200/#/volunteers` | Volunteer profiles and availability, activity calendar, registrations, attendance |
| Mobile | Bottom tab **People** | Browse/add volunteers and activities, register for an activity, record attendance |
| Web | Sidebar **Equipment & resources** or `http://localhost:4200/#/resources` | Dashboard (stock, utilisation, condition, low-stock alerts), equipment CRUD with search, filters, sorting and paging, stock adjustment, allocation history, allocation life cycle (allocate, edit, return, cancel, delete), category CRUD |
| Mobile | Bottom tab **Equipment** | Stock overview, search and low-stock filter, equipment details, allocate to a recovery project, record a delivery, return equipment from the field |

Server validation and conflict rules are shown as readable messages. Other modules currently show their connectivity check.
Configure the gateway using Connection settings or each application's `public/config.json`.
Android native source is included. The emulator uses 10.0.2.2:18080; a physical device needs
its computer's LAN gateway address. Native iOS builds require macOS.

See [the integration guide](../documentation/gateway-and-clients.md) for configuration and deployment.
