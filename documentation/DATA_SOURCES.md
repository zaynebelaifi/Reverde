# Forest biodiversity data sources

This document records the primary sources used by the forest map. Administrative boundaries are bundled from the live open-data repository so the UI has a correct Tunisia coastline and governorate geometry even when the external services are unavailable. Cell metrics remain explicitly labelled DEMO until their scheduled ingestion jobs are enabled.

## Primary sources

| Source | Intended use | License / attribution | Status |
|---|---|---|---|
| [Riate Lab Tunisia governorates](https://github.com/riatelab/tunisie/blob/master/data/TN-gouvernorats.geojson) | 24 governorate polygons and coastline | Open geographic data; attribution retained in the API | **Used by map**; bundled GeoJSON, validated as 24 Polygon features |
| [Tunmaps](https://github.com/iyedg/tunmaps) | Tunisia governorate boundaries | MIT; Tunmaps / Data4Tunisia | Candidate alternative for ingestion validation |
| [ESA WorldCover](https://esa-worldcover.org/en/data-access) | 2020/2021 land cover | CC BY 4.0; ESA WorldCover | Candidate; verify tile download and terms in ingestion milestone |
| [OpenStreetMap Overpass](https://overpass-api.de/) | Forests, protected areas and parks | ODbL 1.0; © OpenStreetMap contributors | Candidate; rate-limit and retain attribution |
| [GBIF](https://www.gbif.org/occurrence/search?country=TN) | Live Tunisia species occurrences shown on the map | Per-record license; GBIF attribution | **Used by map** through `/map/live-species`; gracefully empty if unavailable |
| [NASA GIBS](https://earthdata.nasa.gov/eosdis/science-system-description/eosdis-components/gibs) | VIIRS true-color satellite basemap | NASA GIBS; attribution retained in the map | **Used by map** as the Satellite base layer |
| [NASA FIRMS](https://firms.modaps.eosdis.nasa.gov/) | Satellite fire detections | NASA terms; attribution required | Planned; key is environment-only |

## Reference only

[e7mini.org](https://e7mini.org) is a UX/methodology reference only. It is not institutionally validated and is not ingested, mirrored or scraped.
