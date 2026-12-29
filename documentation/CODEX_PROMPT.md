
ROLE
You are a senior full-stack + data engineer on Windows (PowerShell). Work end to end: inspect, design, code, run, test, fix. Stop only when everything is verified. Do not ask questions unless truly blocked; state your assumptions in the final report.

PROJECT
"Reverde": forest-fire management platform for Tunisia, built as microservices (React frontend -> API Gateway -> 6 Spring Boot services + 1 FastAPI service, one database per service, Eureka, Docker Compose, RabbitMQ later). Workspace: C:\Users\User\Desktop\project\Reverde. I am Omar, owner of MODULE 1: forest-biodiversity-service (Spring Boot, port 8081). Its spec: entities ForestZone, Species, ForestSpecies, BiodiversityObservation; interactive map of forest zones; filters by governorate / vegetation type / biodiversity; species profiles with photos; biodiversity statistics per zone; species potentially affected by fires; biodiversity before vs after fires.
SCOPE RULE: modify only forest-biodiversity-service, the Frontend folder, docker-compose (only what my service needs) and docs. Do not touch other members' services. No gateway, RabbitMQ or Config Server.

GOAL
An informative interactive map of Tunisia for my module, with the same design and interaction model as https://soneifos.github.io/tunisiaciv/#l=terrain&v=9.75,35.9372,6.22 (main reference) and https://simd.scot/#/simd2020/BTTTFTT/9/-4.0000/55.9000/ (secondary reference). It is fed by REAL open data collected by scheduled cron jobs in my service, stored in my own PostgreSQL/PostGIS database, and served by my REST API.

WORK IN MILESTONES. After each one: run its tests, verify it works, commit (never push), then continue.
M1 Foundation: Phase 0 + Phase 1 + database + boundaries + hex grid + a basic map showing the hexes.
M2 Land cover, forests, protected areas.
M3 Species and biodiversity metrics.
M4 Fire hotspots, tree cover loss, before/after comparison.
M5 Frontend polish, tests, docs, final report.

PHASE 0 - INSPECT OUR CODE (read-only, before writing anything)
Read the whole repository: Backend (all services, pom.xml files, application.yml, Dockerfiles, docker-compose.yml, scripts, READMEs), Frontend, documentation/ (diagrams, presentation). Write docs/ANALYSIS.md: what exists, versions, ports, conventions (packages, naming), whether Eureka / Docker / tests exist, what is missing, risks. Adapt to what you find: keep Eureka registration if it exists, extend docker-compose.yml if it exists, never break local runs, tests or GET /hello.

PHASE 1 - STUDY THE DESIGN REFERENCES
Open both reference sites with a headless browser (Playwright: npx playwright install chromium). Take desktop (1440x900) and mobile (390x844) screenshots; read the page source, CSS, JS and network requests to extract: palette and color ramps, fonts, hexagon rendering (size, borders, hover, icons), base layer switcher, toggle hexagons/administrative areas, side panel, legend, filters, search, download button, mobile behavior, URL-hash state format. Save screenshots to docs/reference/ and write docs/DESIGN_NOTES.md with design tokens. If browsing is blocked, use this brief: full-screen Civilization-style hexagon map of Tunisia; toggle "Hexagons | Governorates | Delegations"; base layers terrain/standard/satellite; state in the URL hash like #l=terrain&v=<lng></lng>,<lat></lat>,<zoom></zoom>; SIMD-style panel with ranks and percentile filter (All / worst 20% / 10% / 5%), area finder, legend, download of the selection. Reproduce the look and interaction model only; do not copy their code, assets or text.

REFERENCE-ONLY SOURCE: https://e7mini.org
It is an independent citizen observatory of Tunisia (not institutionally validated) with all rights reserved on its original content. Do NOT scrape, mirror or copy its pages, data files, code, images or text. Use it only for methodology and UX inspiration, as a map of the upstream open sources it cites, and for an optional "Methodology inspired by e7mini.org" credit link in the docs and UI footer. Always fetch data from the PRIMARY source. List it in docs/DATA_SOURCES.md under "Reference only (not ingested)".

PHASE 2 - DATA LAYER (in forest-biodiversity-service)

1. Database: add a PostgreSQL + PostGIS container "forest-db" (image postgis/postgis) to docker-compose, host port 5433, own volume, healthcheck; the service depends on it. Add a "local" profile for mvnw against localhost:5433. Use Spring Data JPA + Flyway migrations. Credentials only from environment variables; provide .env.example; .env is gitignored.
2. Model: my 4 entities (ForestZone, Species, ForestSpecies, BiodiversityObservation) plus: administrative_area (level governorate/delegation, code, names, geometry), hex_cell (h3_index, resolution, centroid, governorate, delegation, metric columns), fire_hotspot (source, detected_at, lat/lon, confidence, satellite, h3 cells), data_source (name, url, license, attribution, last_success), ingestion_job_run (job, started_at, finished_at, status, rows_read/inserted/updated, error). Every imported row keeps source and source_id. Upserts are idempotent (unique source + source_id).
3. Hexagons: Uber H3 (Java library com.uber:h3), resolution 5 (country view) and 6 (zoom-in). Aggregate with spatial joins (PostGIS or JTS).
4. DATA SOURCES: verify each one LIVE (endpoint reachable, fields, license, rate limits, status) and document the result in docs/DATA_SOURCES.md (URL, license, attribution text, update frequency, status). If a source is unavailable, find the best open alternative. Never invent data.
   - Administrative boundaries: first choice is the Tunisia-specific "tunmaps" project (github.com/iyedg/tunmaps, data4tunisia, MIT) for the 24 governorates; check whether it also has delegations (about 260); otherwise use geoBoundaries / OCHA COD / OSM. Validate the geometry (valid polygons, coastline).
   - Land cover / vegetation type: ESA WorldCover (10 m, 2020 and 2021, CC BY 4.0). Per H3 cell compute the percentage of each class (tree cover, shrubland, grassland, cropland, built-up, bare, water), forest_cover_pct and dominant_vegetation_type (used by the "vegetation type" filter). Download only the tiles that cover Tunisia, use the lightest reliable approach (for example a small Python helper with rasterio + h3 run by the cron job), make it resumable, never commit rasters. Refresh yearly.
   - Tree cover loss: Global Forest Watch / University of Maryland (Hansen), annual. Compute tree_cover_loss_ha per cell and per year. Verify whether a free GFW API key is needed (read it from .env if so). Refresh yearly.
   - Forests and protected areas: OpenStreetMap via Overpass (landuse=forest, natural=wood, boundary=protected_area, leisure=nature_reserve, national parks) inside Tunisia. Becomes ForestZone records.
   - Species occurrences: GBIF Occurrence API (country=TN, hasCoordinate=true, hasGeospatialIssue=false, paginated, incremental) and iNaturalist API v1 (research-grade, Tunisia). Species profiles: GBIF species API + iNaturalist taxa (scientific and common names, taxonomy, description if available, photos with license and attribution; keep only openly licensed photos).
   - Conservation status (IUCN category): from GBIF if exposed, otherwise the IUCN API if a token is provided in .env (optional).
   - Fire hotspots: NASA FIRMS area API (VIIRS and MODIS, bounding box about 7.5,30.2,11.6,37.6, trimmed to the country polygon), key from env var FIRMS_MAP_KEY. If the key is missing the job logs a clear warning and skips without crashing.
   - Satellite base layer: NASA GIBS (VIIRS true color) with attribution. A cloudless Sentinel-2 layer only if its license fits (EOX s2maps.eu is CC BY-NC-SA, non-commercial): flag it in DATA_SOURCES.md. Do not use Esri World Imagery unless you verified its terms for this use.
   - OUT OF SCOPE (belongs to fire-risk-service): Open-Meteo, ERA5, NASA POWER, SPI drought, heat and flood layers. Leave a documented integration hook only. Also out of scope: Google Earth Engine / AlphaEarth.
5. CRON JOBS: Spring @Scheduled, cron expressions in application.yml (zone Africa/Tunis), each job individually enable/disable-able:
   - boundaries-sync: monthly
   - forests-protected-sync: monthly
   - land-cover-sync (WorldCover): yearly
   - tree-cover-loss-sync (GFW): yearly
   - species-occurrences-sync: weekly (incremental)
   - fire-hotspots-sync: every 3 hours
   - hex-aggregation: nightly and after any sync that changed data
     Each job: idempotent, timeouts, retry with backoff, polite rate limiting, custom User-Agent, pagination, structured logs, one ingestion_job_run record per execution. Bootstrap: on startup run any job whose table is empty (configurable). Manual triggers: POST /api/v1/forest/admin/jobs/{job}/run and GET /api/v1/forest/admin/jobs (dev only; JWT protection comes later via the gateway).
     Principle: heavy computing happens only in the jobs; user visits trigger no heavy calculation, the API serves precomputed results with caching.
6. HEX METRICS (formulas documented in docs/METRICS.md): forest_cover_pct, dominant_vegetation_type, protected_area_pct, tree_cover_loss_ha, observation_count, species_richness, threatened_species_count (CR/EN/VU), fire_hotspots_30d, fire_hotspots_365d, last_fire_date, biodiversity_score (0-100, percentile of species richness among forested cells), fire_pressure (0-100), species_at_risk (threatened species in cells with recent fire detections). State explicitly that observation counts reflect sampling effort (roads, cities), not true abundance.
7. UNCERTAINTY: if a cell has fewer than a configurable minimum of observations (default 10), return "insufficient data" instead of a score; mark differences that are too small as "not significant".
8. REST API (/api/v1/forest, Swagger/OpenAPI, GeoJSON, gzip, ETag, geometry simplified by zoom):
   - GET /map/hexes?res=&metric=&bbox=&percentile=  (FeatureCollection)
   - GET /map/areas?level=governorate|delegation&metric=
   - GET /map/cell/{h3} and GET /map/area/{id}  (full detail: metrics, ranks, top species with photos, threatened species, fire detections, time series)
   - GET /map/search?q=  (governorate, delegation, forest zone, species)
   - GET /map/top?metric=&limit=
   - GET /map/export?level=&metric=&format=csv|geojson
   - GET /compare/fire?cell=&fireDate=&windowDays=  (observations before vs after a fire: species counts, species not seen again, with the sampling-bias note)
   - GET /species/{id} and simple CRUD for my 4 entities
   - GET /meta/layers  (per metric: method, formula, thresholds, sources, licenses, limitations)
   - GET /meta/freshness  (last successful run per source + attributions)
9. FALLBACK: if the sandbox has no internet or a source fails, jobs fail gracefully. Provide a "dev-seed" profile with a SMALL sample clearly labeled source = "DEMO" so the UI can render, and show a visible "DEMO DATA" banner whenever a displayed record is DEMO. Never present demo data as real.
10. PRIVACY: places, never persons. Store no personal data; from GBIF/iNaturalist keep only what each license requires for attribution and do not display observer identities beyond that.

PHASE 3 - FRONTEND (Frontend/forest-map)
React 18 + TypeScript + Vite + Leaflet (react-leaflet) + Chart.js (react-chartjs-2). Reproduce the look and interactions from DESIGN_NOTES.md:

- Full-screen map with Civilization-style hexagons, smooth hover and selection, canvas rendering, viewport-only fetching (bbox, debounced), resolution switching with zoom.
- Top toggle: Hexagons | Governorates | Delegations. Base layers: Terrain (OpenTopoMap or equivalent), Standard (OSM), Satellite (NASA GIBS), all with correct attributions.
- Metric selector: Biodiversity score, Forest cover, Vegetation type, Protected areas, Species richness, Threatened species, Tree cover loss, Fire pressure, Species at risk. The legend uses 5 quantile classes with the thresholds shown.
- SIMD-style percentile filter (All / Top 20% / 10% / 5%), area finder (governorate dropdown + search for delegation, forest zone or species), side panel for the selected cell/area (ranks, Chart.js charts, species list with photos and IUCN badges, fire detections, before/after fire comparison), download of the selection (CSV/GeoJSON).
- A "Method" section for every layer (from /meta/layers): formula, thresholds, sources with licenses, last update, known limits.
- Footer: data freshness per source, attributions, and the disclaimer "Indicative data, not an official alert. In case of danger, follow the instructions of the Protection civile." Fire hotspots are labeled as satellite detections, not confirmed incidents.
- URL hash state like the reference: #l=<layer></layer>&v=<lng></lng>,<lat></lat>,<zoom></zoom>&m=<metric></metric>&u=<hex|gov|del>&s=<selectedId></selectedid>&f=<percentile></percentile>. Opening a link restores the exact view (Leaflet uses lat,lng: convert correctly).
- Responsive (side panel becomes a bottom sheet on mobile), keyboard accessible, English by default with a French toggle.
- API base URL from VITE_API_BASE (default http://localhost:8081) so it can switch to the gateway later. Keep the CORS settings for localhost:3000 and localhost:5173.

PHASE 4 - TESTS AND VERIFICATION (after each milestone, and fully at M5)

1. Backend tests: H3 aggregation, metric formulas, insufficient-data rule, job idempotency (mock external HTTP with WireMock or MockWebServer), controller tests for the GeoJSON shape. Run mvnw clean test and fix everything.
2. Start forest-db + the service. Run every job manually and print a table: source, rows read/inserted/updated, duration, status. If internet is available, report real numbers; otherwise say so explicitly.
3. Call each endpoint; report response size and time. The whole-country hex endpoint must answer in under 2 seconds on warm cache.
4. Frontend: npm run build without errors, a small test for URL-hash parsing, then a Playwright smoke test that opens the map, switches layer and metric, selects a hex, and saves screenshots to docs/screenshots/. Compare them with docs/reference/ and fix visible design gaps.
5. Confirm GET /hello, Swagger, Eureka registration and the other services still work.

PHASE 5 - DOCS AND GIT
Update Backend/README.md and the Frontend README: how to run (Docker and local), env vars (FIRMS_MAP_KEY, optional GFW key, optional IUCN token), the job table with cron schedules, endpoints, data sources with licenses and attributions, and known limitations (sampling bias, single instance, no auth until the gateway). One commit per milestone with a clear message. Never push. Never commit .env, target/, node_modules/, .venv/, rasters.

FINAL REPORT (short)

1. What you found in Phase 0 (3 lines) and your assumptions.
2. Data sources: verified OK / unavailable / replaced, with record counts.
3. Commands: start DB + service, trigger each job, start the frontend, the map URL.
4. Screenshot paths and the main differences from the reference design.
5. Anything that failed and how you fixed it.

RULES

- Real data only; every record carries its source and license; DEMO data is always labeled.
- Minimal, clean, commented code in English; same package structure and naming as the other services.
- If a command or source fails, diagnose, fix or replace it, and continue.

CREDENTIALS & SECRETS

- Never hardcode keys, tokens or passwords in code, docs, tests, commits or logs.
- All secrets live ONLY in .env (gitignored) at the repo root. Provide .env.example with empty placeholders and comments.
- The owner will place the real values in .env before you run the jobs. Read them via Spring @Value / System.getenv, never via application.yml literals.

ENV VARS (exact names to use):

- FIRMS_MAP_KEY        (required)  NASA FIRMS area API key. The owner has already registered one and will put it in .env. If missing at runtime: fire-hotspots-sync logs a WARN and skips, no crash.
- GFW_API_KEY          (optional)  Global Forest Watch Data API key. The owner has a GFW account (email + password) and will obtain the API key by exchanging a JWT for an API key, then place the result in .env. You must NOT ask for or store the GFW password anywhere. If GFW_API_KEY is missing: tree-cover-loss-sync logs a WARN and skips.
- IUCN_REDLIST_KEY     (optional)  NOT PROVIDED. The owner does not want an IUCN account. Leave the env var documented in .env.example as "not configured". threatened_species_count / species_at_risk fall back to GBIF-exposed IUCN status only; if unavailable, return "insufficient data" and say so in /meta/layers.

HOW TO OBTAIN (for docs/DATA_SOURCES.md and README, do not execute):

- FIRMS: https://firms.modaps.eosdis.nasa.gov/api/map_key/ (email delivery, instant). Verify with https://firms.modaps.eosdis.nasa.gov/mapserver/mapkey_status/?MAP_KEY=<key></key>.
- GFW: sign up at https://api.resourcewatch.org/auth/sign-up, POST /auth/token to get a JWT, then POST https://data-api.globalforestwatch.org/auth/apikey with Authorization: Bearer <JWT></jwt> and body {alias, email, organization}. Note: GFW Pro API retires 2026-12-31; standard Data API remains.
- IUCN: https://api.iucnredlist.org/users/sign_up — SKIPPED by owner decision. Document as "optional, not configured".
  docs/CODEX_PROMPT.md fully and execute it milestone by milestone.
