# Landscape imports

`forests-protected-sync` reads forest/wood and protected-area polygons for Tunisia
from OpenStreetMap Overpass. PostGIS calculates the union of protected polygons
intersecting each H3 cell. This is mapped OSM coverage, not evidence of official
designation or a complete forest inventory. Attribution: OpenStreetMap contributors,
ODbL 1.0. `FOREST_OVERPASS_URL` selects an Overpass instance.

`land-cover-sync` samples the public [ESA WorldCover 2021 v200 COG tiles](https://esa-worldcover.org/en/data-access).
Tree cover combines classes 10 and 95; shrubland, grassland, cropland and built-up
percentages are also stored. Attribution: © ESA WorldCover project 2021 / Contains
modified Copernicus Sentinel data (2021) processed by ESA WorldCover consortium.
These are 2021 estimates, not current satellite observations.

`tree-cover-loss-sync` uses the public [Hansen GFC 2025 v1.13 loss-year tiles](https://storage.googleapis.com/earthenginepartners-hansen/GFC-2025-v1.13/download.html).
No GFW API key is needed. Values estimate the cumulative mapped 2001–2025 loss
footprint in hectares, and do not identify fire causes. Source:
Hansen/UMD/Google/USGS/NASA; CC BY 4.0. The provider cautions against treating pixel
counts as definitive area estimates.

Raster sampling uses a latitude-weighted 128 × 128 systematic grid per H3 polygon
(`FOREST_RASTER_SAMPLE_SIZE`, range 32–256). These approximate mapped estimates can
miss small patches. At least 95% sample coverage is required. Failed/incomplete jobs
preserve previous metrics. Dataset, period, sample count and method are stored in
`hex_cell.metric_metadata` and exposed in cell details.

Install the worker with Python 3.11+ (a version supported by Rasterio), from the
Forest service directory:

```powershell
python -m venv .venv-raster
./.venv-raster/Scripts/python.exe -m pip install -r ingestion/requirements.txt
$env:FOREST_RASTER_PYTHON = (Resolve-Path .venv-raster/Scripts/python.exe).Path
$env:FOREST_RASTER_SCRIPT = (Resolve-Path ingestion/raster_metrics.py).Path
```

Start Forest with those variables. Its dedicated PostGIS database now defaults to
port **5434** (`FOREST_DB_PORT`) to avoid the legacy Fire Risk database on 5433.
The existing Docker data volume is retained.

Job requests return HTTP 202 immediately. A serial background worker reports
QUEUED, RUNNING, then SUCCESS, FAILED or SKIPPED; duplicate active requests return
409. The admin UI polls progress and refreshes metrics on completion. Scheduled jobs
respect `FOREST_JOB_<JOB_NAME>_ENABLED`. Run GBIF, then H3 aggregation before raster
jobs. The raster worker is stopped if it exceeds 15 minutes.

Tests:

```powershell
./mvnw.cmd test
./.venv-raster/Scripts/python.exe -m unittest discover -s ingestion -p 'test_*.py'
```
