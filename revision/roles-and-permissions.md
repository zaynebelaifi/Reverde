# Forest & Biodiversity: Roles and Permissions

Updated 29 December 2026. Covers the Forest & Biodiversity module only: its service, its screens (web and mobile),
and the `/forests` rules of the API Gateway.

## Who can do what

| Action | Guest | REPORTER (normal user) | OFFICER | ADMIN |
|---|:-:|:-:|:-:|:-:|
| View the map, its layers, fire alerts and the zone list | yes | yes | yes | yes |
| Read species, and the species of a zone | no | yes | yes | yes |
| Read observations | no | approved ones + their own, with status | all | all |
| Submit an observation | no | yes | yes | yes |
| Approve or deny an observation | no | no | yes | yes |
| Create, update, delete zones and species; link species | no | no | yes | yes |
| Read a zone's incident history | no | no | yes | yes |
| See and run the data import jobs | no | no | yes | yes |

- Nobody can edit or delete an observation: the service has no endpoint for it.
- A new account is a REPORTER. An administrator gives the OFFICER or ADMIN role in Keycloak.
- A user with several roles gets the strongest one. An unknown role counts as REPORTER.

## How it is enforced

```text
Browser / mobile --(Keycloak token)--> API Gateway --(X-User-Id, X-User-Role)--> Forest service
```

1. **API Gateway** (`AuthenticationFilter`, rules in its `application.yml`). It removes any `X-User-*` header sent by the
   client, checks the token, answers `401` without a valid login and `403` when the role is too low, then adds the
   verified user headers.
2. **Forest service** (`ForestWriteAuthorizationFilter`). It checks the role again for every change and for the import
   jobs: `401` without a user, `403` for a REPORTER.
3. **Forest service** (`ForestDomainService.observations`). It filters observations by user: approved ones and their own
   for a REPORTER, all of them for an OFFICER or ADMIN.
4. **Screens.** They hide what the role cannot use. This is for comfort only; steps 1 to 3 are the protection.

Other microservices call Forest directly through Eureka, without user headers. They can still read zones as before.

### Gateway rules for `/forests`

| List in `application.yml` | Paths | Meaning |
|---|---|---|
| `protected-paths` | `/api/biodiversity-observations/**`, `/api/species/**`, `/api/forest-zones/*/species/**`, `/api/forest-zones/*/incidents/**`, `/api/v1/forest/admin/**` | login needed, reads included |
| `protected-write-paths` | `/api/forest-zones`, `/api/forest-zones/**` | login needed to change |
| `officer-paths` | `/api/biodiversity-observations/*/**`, `/api/forest-zones/*/incidents/**`, `/api/v1/forest/admin/**` | OFFICER or ADMIN, reads included |
| `officer-write-paths` (new) | `/api/forest-zones/**`, `/api/species/**` | OFFICER or ADMIN to change |
| `admin-paths` | none | no Forest feature is reserved for ADMIN |

Map data (`/api/v1/forest/map/**`, `/api/v1/forest/meta/**`), `GET /api/forest-zones`, `/hello` and `/v3/api-docs` stay
public.

## Problems found and fixed

1. **Observations lost their user.** The Gateway only adds the user headers on protected paths, and reading observations
   was not one. The service saw every reader as a guest: officers did not receive pending observations to review, and
   reporters did not see their own. Reading observations now needs a login, so the headers are sent.
2. **Guests could read more than the map**: species, approved observations and the list of import jobs. They now get `401`.
3. **Officers could not use the import jobs**, which were ADMIN only. They now can, on the server and on the web screen.
4. **Zone incident history had no role check** in Forest, although incident data is for officers. It is now OFFICER/ADMIN.
5. **The mobile Forest screen ignored roles.** It showed the officer forms to everyone. It now asks guests to sign in,
   shows officer forms only to officers and admins, and shows the status of each observation.

## Files changed

| File | Change |
|---|---|
| `Backend/api-gateway/.../AuthenticationFilter.java` | new `officer-write-paths` list: officer needed for changes only |
| `Backend/api-gateway/src/main/resources/application.yml` | the `/forests` rules above; other modules unchanged |
| `Backend/api-gateway/.../GatewayRoutingTest.java` | Forest tests for guest, reporter, officer and admin |
| `Backend/forest-biodiversity-service/.../ForestWriteAuthorizationFilter.java` | import jobs: OFFICER or ADMIN, status included |
| `Backend/forest-biodiversity-service/.../ForestBiodiversityTests.java` | new test `onlyOfficersAndAdminsManageForestDataAndJobs` |
| `Frontend/web.APP/src/forest/forest-workspace.ts`, `.html` | guests load only the zones; import jobs shown to officers |
| `Frontend/mobile.APP/src/forest/field-forest.ts`, `.html` | sign-in panel, officer-only forms, observation status |

No file was deleted. There is no new dependency, environment variable or database migration for the roles.

## Verification

| Check | Result |
|---|---|
| API Gateway tests | 13 of 13 pass |
| Forest service tests | 16 of 16 pass |
| Frontend tests | 25 of 25 pass |
| Web and mobile builds | both succeed |
| Guest, through a real Gateway and the running Forest service | as expected |

As a guest, `200`: hexes, areas, fire hotspots, live species, zone list, `/hello`, `/v3/api-docs`.
As a guest, `401`: species, observations, species of a zone, incidents of a zone, import jobs.

The REPORTER, OFFICER and ADMIN rules are covered by the automated tests, which use signed test tokens. They were **not**
checked by signing in with three real Keycloak accounts, and the screens were not checked by hand for each role.

### Run the tests

```powershell
cd Backend/api-gateway; ./mvnw.cmd test
cd Backend/forest-biodiversity-service; ./mvnw.cmd test
cd Frontend; npm test
```

### Check by hand

Restart the API Gateway and the Forest service first. Then open `http://localhost:4200/#/forests`:

1. Signed out: only the map and the sign-in panel.
2. As a REPORTER: submit an observation. It appears as "Pending review", with no review desk and no import jobs.
3. As an OFFICER: approve that observation in the review desk. The import jobs are visible.
4. As the REPORTER again: the observation is "Approved".

## Known limits

- The web and mobile screens have no edit or delete buttons for zones and species yet. Officers can do it through the API.
- There is no statistics dashboard reserved for ADMIN in this module.
- The Forest service trusts the `X-User-*` headers, so port 8081 must not be reachable from outside in production.
