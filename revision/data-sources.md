# Data Sources

## GBIF occurrence API

- Source: https://api.gbif.org/v1/occurrence/search
- Website: https://www.gbif.org/
- Use: Tunisia occurrence records, coordinates, scientific names, common names, licenses.
- Query: country=TN, hasCoordinate=true, hasGeospatialIssue=false.
- Attribution: per-record GBIF license and attribution retained.
- Behavior: frontend requests 200 records directly for anonymous public use. The
  Forest backend stored occurrence endpoint remains the preferred server path
  when it is available.

## OpenStreetMap and Nominatim

- Nominatim: https://nominatim.openstreetmap.org/
- OSM website: https://www.openstreetmap.org/
- License: ODbL 1.0.
- Use: verified coordinates and place names for Tunisia forest spots.
- Attribution: Data © OpenStreetMap contributors, ODbL 1.0.
- Policy: coordinates are approximate public place locations, not managed-zone boundaries.

## Tunisia governorate boundary

- Source repository: https://github.com/riatelab/tunisie
- Bundled file: `Backend/forest-biodiversity-service/src/main/resources/data/tunisia-governorates.geojson`
- Public frontend copy: `Frontend/web.APP/public/tunisia-governorates.geojson`
- Use: 24 governorate polygons and coastline.
- Attribution: Riate Lab / Tunisia open geographic data.

## NASA GIBS

- Website: https://www.earthdata.nasa.gov/eosdis/science-system-description/eosdis-components/gibs
- Use: VIIRS true-color satellite basemap.
- Attribution: NASA GIBS, VIIRS true color.

## NASA FIRMS

- Website: https://firms.modaps.eosdis.nasa.gov/
- Use: VIIRS fire detections for Tunisia.
- Required environment variable: `FIRMS_MAP_KEY`.
- Behavior: if the key is absent, the job records `SKIPPED` and the UI shows
  an unavailable feed instead of fabricated real fire data.

## Test fire alerts

- Source: `TEST-FIRMS`.
- Use: UI verification only.
- Schedule: 13 records, one every five minutes, starting from migration application time
  and continuing for 60 minutes.
- Label: test alerts are clearly identified in the map card and banner.
