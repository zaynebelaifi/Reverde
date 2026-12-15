ALTER TABLE forest_zone ADD COLUMN IF NOT EXISTS zone_type VARCHAR(40) NOT NULL DEFAULT 'forest';
ALTER TABLE forest_zone ADD COLUMN IF NOT EXISTS source VARCHAR(80) NOT NULL DEFAULT 'DEMO';
ALTER TABLE forest_zone ADD COLUMN IF NOT EXISTS source_id VARCHAR(160) NOT NULL DEFAULT 'demo-zone';
ALTER TABLE forest_zone ADD COLUMN IF NOT EXISTS license VARCHAR(160);
ALTER TABLE forest_zone ADD COLUMN IF NOT EXISTS geometry geometry(MultiPolygon, 4326);
UPDATE forest_zone SET source_id = 'demo-zone-' || id WHERE source = 'DEMO';
CREATE UNIQUE INDEX IF NOT EXISTS uq_forest_zone_source ON forest_zone(source, source_id);
CREATE INDEX IF NOT EXISTS ix_forest_zone_geometry ON forest_zone USING GIST (geometry);

ALTER TABLE hex_cell ADD COLUMN IF NOT EXISTS dominant_vegetation_type VARCHAR(40);
ALTER TABLE hex_cell ADD COLUMN IF NOT EXISTS tree_cover_pct DOUBLE PRECISION;
ALTER TABLE hex_cell ADD COLUMN IF NOT EXISTS shrubland_pct DOUBLE PRECISION;
ALTER TABLE hex_cell ADD COLUMN IF NOT EXISTS grassland_pct DOUBLE PRECISION;
ALTER TABLE hex_cell ADD COLUMN IF NOT EXISTS cropland_pct DOUBLE PRECISION;
ALTER TABLE hex_cell ADD COLUMN IF NOT EXISTS built_up_pct DOUBLE PRECISION;
ALTER TABLE hex_cell ADD COLUMN IF NOT EXISTS protected_area_pct DOUBLE PRECISION;

CREATE TABLE IF NOT EXISTS data_source (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(120) NOT NULL UNIQUE,
    url VARCHAR(500) NOT NULL,
    license VARCHAR(240),
    attribution VARCHAR(500),
    last_success TIMESTAMP WITH TIME ZONE
);

CREATE TABLE IF NOT EXISTS ingestion_job_run (
    id BIGSERIAL PRIMARY KEY,
    job VARCHAR(100) NOT NULL,
    started_at TIMESTAMP WITH TIME ZONE NOT NULL,
    finished_at TIMESTAMP WITH TIME ZONE,
    status VARCHAR(20) NOT NULL,
    rows_read INTEGER NOT NULL DEFAULT 0,
    rows_inserted INTEGER NOT NULL DEFAULT 0,
    rows_updated INTEGER NOT NULL DEFAULT 0,
    error TEXT
);
CREATE INDEX IF NOT EXISTS ix_ingestion_job_run_job_started ON ingestion_job_run(job, started_at DESC);

INSERT INTO data_source(name, url, license, attribution)
VALUES
 ('ESA WorldCover', 'https://esa-worldcover.org/en/data-access', 'CC BY 4.0', 'ESA WorldCover 2020/2021'),
 ('OpenStreetMap', 'https://www.openstreetmap.org/copyright', 'ODbL 1.0', '© OpenStreetMap contributors'),
 ('Tunmaps', 'https://github.com/iyedg/tunmaps', 'MIT', 'Tunmaps / Data4Tunisia')
ON CONFLICT (name) DO NOTHING;
