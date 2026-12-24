# Forest map metrics

The M1 map exposes only metrics stored in precomputed `hex_cell` rows. No request performs raster or spatial aggregation.

| Metric | Definition | Limitation |
|---|---|---|
| Forest cover | Percentage of the cell classified as tree cover | ESA WorldCover class definitions and resolution apply |
| Dominant vegetation | WorldCover class with the greatest cell share | Ties use the stable class order in the ingestion job |
| Observation count | Number of imported biodiversity observations | Sampling effort reflects roads, cities and observer activity, not abundance |
| Biodiversity score | Percentile of species richness among forested cells | Suppressed as insufficient data below the configured observation minimum |

The current DEMO rows are visibly labelled and are not real measurements. Production ingestion must retain source and source ID for every row.
