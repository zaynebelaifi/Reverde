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

## Live business workspaces

The Equipment & resources workspace is live in both clients. The Fire Risk & Weather workspace is live in the web client.
Both use typed API clients to read and update their service data through the gateway.

| Client | Where | Features |
|---|---|---|
| Web | Sidebar **Equipment & resources** or `http://localhost:4200/#/resources` | Dashboard (stock, utilisation, condition, low-stock alerts), equipment CRUD with search, filters, sorting and paging, stock adjustment, allocation history, allocation life cycle (allocate, edit, return, cancel, delete), category CRUD |
| Web | Sidebar **Fire risk & weather** or `http://localhost:4200/#/fire-risk` | Risk dashboard, assessment CRUD, weather observation CRUD, risk-threshold CRUD, weather links from assessments |
| Mobile | Bottom tab **Equipment** | Stock overview, search and low-stock filter, equipment details, allocate to a recovery project, record a delivery, return equipment from the field |

Equipment talks to `resource-service` through `/resources` using `shared/resource-api.ts` and `shared/resource-model.ts`.
Fire Risk talks to `fire-risk-service` through `/fire-risk` using `shared/fire-risk-api.ts` and `shared/fire-risk-model.ts`.
Other modules still show their connectivity check until their own workspace is added.
Configure the gateway using Connection settings or each application's `public/config.json`.
Android native source is included. The emulator uses 10.0.2.2:18080; a physical device needs
its computer's LAN gateway address. Native iOS builds require macOS.

See [the integration guide](../documentation/gateway-and-clients.md) for configuration and deployment.
