# Forest Biodiversity Service Revision

This folder records the verified data sources, API surface, architecture, seeded
Tunisia forest places, and test fire-alert workflow for the
`forest-biodiversity-service` module.

## Contents

- [data-sources.md](data-sources.md): primary sources, licenses, attribution, and update behavior.
- [service-architecture.md](service-architecture.md): request flow, storage, jobs, authentication, and boundaries.
- [api-endpoints.md](api-endpoints.md): current Forest endpoints and communication-contract audit.
- [roles-and-permissions.md](roles-and-permissions.md): what guests, users, officers and admins can do, and how it is enforced.
- [forest-zones-and-species.md](forest-zones-and-species.md): seeded real forest places and catalog categories.
- [test-fire-alert.md](test-fire-alert.md): synthetic fire-alert schedule and UI verification steps.

## Scope

This revision covers only the Forest & Biodiversity module and the Forest
frontend workspace, plus the `/forests` access rules of the API Gateway. It does
not change other microservices.

## Verification status

- Forest Maven tests pass.
- Frontend production build passes.
- Migration V10 fixes duplicate `source_id` conflicts.
- Migration V11 seeds Tunisia forest places, catalog species, and test fire alerts.
- Public fallback uses the bundled Tunisia boundary and live GBIF occurrence API.
