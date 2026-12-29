CREATE EXTENSION IF NOT EXISTS postgis;

CREATE TABLE administrative_area (
    id BIGSERIAL PRIMARY KEY,
    level VARCHAR(20) NOT NULL CHECK (level IN ('governorate', 'delegation')),
    code VARCHAR(40) NOT NULL,
    name VARCHAR(160) NOT NULL,
    name_ar VARCHAR(160),
    source VARCHAR(80) NOT NULL,
    source_id VARCHAR(160) NOT NULL,
    geometry geometry(MultiPolygon, 4326),
    UNIQUE (source, source_id), UNIQUE (level, code)
);

CREATE TABLE hex_cell (
    id BIGSERIAL PRIMARY KEY,
    h3_index VARCHAR(32) NOT NULL UNIQUE,
    resolution SMALLINT NOT NULL CHECK (resolution IN (5, 6)),
    centroid geometry(Point, 4326) NOT NULL,
    boundary geometry(Polygon, 4326) NOT NULL,
    governorate VARCHAR(160), delegation VARCHAR(160),
    forest_cover_pct DOUBLE PRECISION, biodiversity_score DOUBLE PRECISION,
    observation_count INTEGER NOT NULL DEFAULT 0,
    source VARCHAR(80) NOT NULL DEFAULT 'DEMO', source_id VARCHAR(160) NOT NULL DEFAULT 'demo'
);
CREATE INDEX ix_hex_cell_boundary ON hex_cell USING GIST (boundary);
CREATE INDEX ix_hex_cell_centroid ON hex_cell USING GIST (centroid);

INSERT INTO hex_cell (h3_index, resolution, centroid, boundary, governorate, forest_cover_pct, biodiversity_score, observation_count, source, source_id)
VALUES
('850e0b73fffffff', 5, ST_SetSRID(ST_Point(9.2, 36.2), 4326), ST_GeomFromText('POLYGON((9.05 36.2,9.125 36.33,9.275 36.33,9.35 36.2,9.275 36.07,9.125 36.07,9.05 36.2))',4326), 'Jendouba',72,81,18,'DEMO','demo-jendouba-1'),
('850e0b73ffffffe', 5, ST_SetSRID(ST_Point(9.55, 36.2), 4326), ST_GeomFromText('POLYGON((9.4 36.2,9.475 36.33,9.625 36.33,9.7 36.2,9.625 36.07,9.475 36.07,9.4 36.2))',4326), 'Béja',48,57,9,'DEMO','demo-beja-1')
ON CONFLICT (h3_index) DO NOTHING;
