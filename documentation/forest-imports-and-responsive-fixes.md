# Forest imports and responsive fixes

Verified locally on 29 December 2026. These changes are local and have not been pushed.

## Implemented imports

| Job | Actual source | Verified result |
|---|---|---|
| forests-protected-sync | OpenStreetMap Overpass | SUCCESS: 1,152 forest/wood polygons and 16 protected-area polygons |
| land-cover-sync | ESA WorldCover 2021 v200 | SUCCESS: all 100 H3 cells updated |
| tree-cover-loss-sync | Hansen GFC 2025 v1.13 | SUCCESS: all 100 H3 cells updated |

Protected coverage uses the union of mapped polygons intersecting each cell.
Land cover and cumulative 2001–2025 mapped tree-loss values use a latitude-weighted
128 × 128 raster sample per cell. These are approximate mapped estimates, not exact
inventory measurements or proof that loss was caused by fire. Sources, periods and
methods are displayed in cell details. See the [importer setup and attribution](../Backend/forest-biodiversity-service/ingestion/README.md).

Jobs now return HTTP 202 immediately and process in a serial background queue. The
admin screen polls QUEUED/RUNNING/final status, blocks duplicate active requests,
and refreshes metric data after completion. Duplicate active requests were verified
to return HTTP 409. Failed imports retain previous raster metrics.

## Frontend fixes

- Replaced absolute-positioned toolbar, banners, legends and detail panels with a
  flow layout that adapts to the map container's width.
- Verified phone (390 px), tablet (768 px) and desktop (1280 px) layouts. The phone
  document has no horizontal overflow, and fire detail cards fit its width.
- Added map resize handling and proper destruction of Leaflet, timers, listeners
  and pending requests when leaving the workspace.
- Preserved the Forest route, filters and selected cell in shared links and refreshes.
- Prevented stale responses from replacing a more recent map request/selection.
- Separated real NASA detections from synthetic fixtures; tests are hidden by
  default and future-dated detections are excluded.
- Moved public map access ahead of the sign-in panel; management still requires login.
- Applied source-aware labels, units, metric colors and data-availability states.
- Fixed ranking/search response handling for cells without assigned governorates.

## Runtime and validation

The dedicated PostGIS container now uses port **5434**, preserving its existing
volume. Port 5433 was occupied by the legacy Fire Risk database after Docker
restarted; that database was left running. Migration V12 is applied successfully.

- Backend: the existing suite and both new ranking/recovery regression tests passed
  (15 distinct tests across the verification runs).
- Frontend: 25 Node tests and the production web build passed.
- Raster worker: four offline tests passed, plus real ESA/Hansen reads and complete
  imports for all 39 resolution-5 and 61 resolution-6 cells.
- Ranking, metric layers, cell provenance and source metadata APIs returned HTTP 200.

Open http://localhost:4200/#/forests. The local launcher is
`Backend/.runtime/forest-feature-launch/Start-ForestFeatures.ps1`; it loads the
configured worker, schedules and the locally stored NASA key. Operational evidence
is under that ignored directory. No key was added to tracked source files.

## Remaining limitations

The inherited governorate dataset contains 24 features but only 13 unique
identifiers; its metadata still needs replacement/correction. The UI now reports
the actual stored feature count. Delegation boundaries, threatened-species counts,
fire-pressure calculations and species-at-risk calculations remain unavailable and
are labelled accordingly. Forest-to-Incident authentication is a separate existing
integration issue; this change does not alter Incident's security policy.
