ALTER TABLE species ADD COLUMN IF NOT EXISTS source VARCHAR(80) NOT NULL DEFAULT 'DEMO';
ALTER TABLE species ADD COLUMN IF NOT EXISTS source_id VARCHAR(160) NOT NULL DEFAULT 'demo-species';
ALTER TABLE species ADD COLUMN IF NOT EXISTS license VARCHAR(240);
UPDATE species SET source_id = 'demo-species-' || id WHERE source = 'DEMO';
CREATE UNIQUE INDEX IF NOT EXISTS uq_species_source ON species(source, source_id);

CREATE TABLE IF NOT EXISTS species_occurrence (
    id BIGSERIAL PRIMARY KEY,
    source VARCHAR(80) NOT NULL,
    source_id VARCHAR(160) NOT NULL,
    species_key BIGINT,
    scientific_name VARCHAR(240) NOT NULL,
    common_name VARCHAR(240),
    latitude DOUBLE PRECISION NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude DOUBLE PRECISION NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    observed_at TIMESTAMP WITH TIME ZONE,
    license VARCHAR(240),
    recorded_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (source, source_id)
);
CREATE INDEX IF NOT EXISTS ix_species_occurrence_point ON species_occurrence(latitude, longitude);
CREATE INDEX IF NOT EXISTS ix_species_occurrence_name ON species_occurrence(scientific_name);
