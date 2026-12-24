# Reverde repository analysis

## Phase 0 baseline

- The repository contains `Backend` with Eureka, gateway, authentication, analytics, fire-risk, incident, recovery, resource, volunteer, and forest-biodiversity services. The requested ownership boundary is `Backend/forest-biodiversity-service`, `Frontend`, the Compose file changes required by that service, and documentation.
- `forest-biodiversity-service` is Spring Boot 3.3.5 on Java 17, uses Spring Web, Validation, Data JPA, PostgreSQL, Flyway, Actuator, Spring Cloud Eureka/OpenFeign/LoadBalancer, and springdoc OpenAPI. Its default port is 8081 and its application name is `forest-biodiversity-service`.
- The service already has the four core domain types (`ForestZone`, `Species`, `ForestSpecies`, and `BiodiversityObservation`), repositories, controllers, a domain service, exception handling, CORS, Swagger, and an incident-service Feign integration. Flyway migrations create and seed the existing schema.
- Existing conventions are package-based under `com.reverde.forestbiodiversity`, classes use PascalCase, repositories are Spring Data interfaces, controllers expose `/api/...`, configuration is environment-variable driven, and persistence validation is delegated to Flyway with Hibernate `ddl-auto: validate`.
- Eureka registration and registry fetching are enabled. `/hello` is a compatibility endpoint and must remain unchanged. The existing service README documents gateway routing and local database assumptions.
- The current `Backend/docker-compose.yml` is a shared legacy/local infrastructure file. It has `resource-db` on host port 5432, an optional legacy `fire-risk-db` on host port 5433, RabbitMQ, and reserved volume names including `forest-db-data`; it does not currently define a dedicated PostGIS `forest-db`.
- The current frontend is Angular 22/Ionic 9 with web and mobile workspaces, not React 18/Vite. Existing package scripts build both workspaces and the frontend has shared gateway clients and tests. The implementation must therefore extend the existing Angular web application unless a separate React app is deliberately introduced without breaking the current workspaces.
- Existing documentation includes architecture, gateway/client setup, contracts, OpenAPI, Postman, diagrams, and presentation material. The repository has Maven wrapper scripts and frontend npm scripts; no dedicated forest map test suite or Playwright setup was found during the initial inventory.

## Missing for the requested module

- PostGIS-specific schema and geometry handling, administrative boundaries, H3 cells, source metadata, ingestion-run tracking, scheduled ingestion jobs, precomputed metrics, map GeoJSON endpoints, export/compare/meta endpoints, and a dev-only DEMO seed profile.
- A dedicated `forest-db` PostGIS container on host port 5433 with credentials supplied by environment variables and a healthcheck.
- Verified primary data-source documentation and a design study of both reference sites.
- A map UI with hex-cell rendering, layer/metric controls, viewport fetching, URL-hash restoration, legends, details, freshness/method disclosures, and responsive behavior.

## Risks and assumptions

- The prompt names `C:\Users\User\Desktop\project\Reverde`, while the active workspace is `C:\Users\User\Desktop\web\webproject\Reverde`; the active workspace is treated as authoritative.
- The existing frontend stack differs from the target specification. Existing Angular/Ionic applications must continue to build; the map will be integrated into the web workspace using its current conventions unless dependency or build constraints require a narrowly scoped compatibility approach.
- External data services may require credentials, rate limits, or network access unavailable in the execution environment. Jobs must remain resumable and fail gracefully, and DEMO data must be visibly labeled.
- Existing shared Compose services and other members' services are out of scope. Changes will be limited to the forest service, frontend, required Compose additions, and documentation.
- No secrets, rasters, build outputs, node modules, virtual environments, or generated local state may be committed.

