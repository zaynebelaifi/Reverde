# Forest biodiversity data sources

This document records the intended primary sources. The M1 implementation does not ingest them yet; the database records source metadata so later jobs can report freshness and attribution.

## Primary sources

| Source | Intended use | License / attribution | Status |
|---|---|---|---|
| [Tunmaps](https://github.com/iyedg/tunmaps) | Tunisia governorate boundaries | MIT; Tunmaps / Data4Tunisia | Candidate; verify delegation coverage before ingestion |
| [ESA WorldCover](https://esa-worldcover.org/en/data-access) | 2020/2021 land cover | CC BY 4.0; ESA WorldCover | Candidate; verify tile download and terms in ingestion milestone |
| [OpenStreetMap Overpass](https://overpass-api.de/) | Forests, protected areas and parks | ODbL 1.0; © OpenStreetMap contributors | Candidate; rate-limit and retain attribution |
| [GBIF](https://www.gbif.org/occurrence/search?country=TN) | Species occurrences and taxonomy | Per-record license; GBIF attribution | Planned for M3 |
| [NASA FIRMS](https://firms.modaps.eosdis.nasa.gov/) | Satellite fire detections | NASA terms; attribution required | Planned for M4; key is environment-only |

## Reference only

[e7mini.org](https://e7mini.org) is a UX/methodology reference only. It is not institutionally validated and is not ingested, mirrored or scraped.
