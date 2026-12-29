CREATE TABLE osm_landscape (
    source_id VARCHAR(100) PRIMARY KEY,
    name VARCHAR(500),
    kind VARCHAR(30) NOT NULL CHECK (kind IN ('forest', 'protected')),
    geometry geometry(MultiPolygon, 4326) NOT NULL,
    imported_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX ix_osm_landscape_geometry ON osm_landscape USING GIST (geometry);
ALTER TABLE hex_cell ADD COLUMN metric_metadata JSONB NOT NULL DEFAULT '{}';
INSERT INTO data_source(name, url, license, attribution) VALUES
 ('Hansen Global Forest Change', 'https://storage.googleapis.com/earthenginepartners-hansen/GFC-2025-v1.13/download.html',
  'CC BY 4.0', 'Hansen/UMD/Google/USGS/NASA; 2001–2025 mapped loss, sampled estimate'),
 ('GBIF', 'https://www.gbif.org/', 'Per-record license', 'GBIF occurrence publishers'),
 ('Riate Lab', 'https://github.com/riatelab/tunisie', 'Open geographic data', 'Riate Lab / Tunisia administrative boundaries')
ON CONFLICT (name) DO NOTHING;
