CREATE TABLE forest_zone (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    governorate VARCHAR(100) NOT NULL,
    latitude DOUBLE PRECISION,
    longitude DOUBLE PRECISION,
    CONSTRAINT uq_forest_zone_name_governorate UNIQUE (name, governorate),
    CONSTRAINT ck_forest_zone_latitude CHECK (latitude IS NULL OR latitude BETWEEN -90 AND 90),
    CONSTRAINT ck_forest_zone_longitude CHECK (longitude IS NULL OR longitude BETWEEN -180 AND 180)
);

CREATE TABLE species (
    id BIGSERIAL PRIMARY KEY,
    common_name VARCHAR(120) NOT NULL,
    scientific_name VARCHAR(160) NOT NULL,
    type VARCHAR(60) NOT NULL,
    source VARCHAR(80) NOT NULL DEFAULT 'DEMO',
    source_id VARCHAR(160) NOT NULL DEFAULT 'demo-species',
    license VARCHAR(240),
    CONSTRAINT uq_species_scientific_name UNIQUE (scientific_name)
);

CREATE TABLE forest_species (
    id BIGSERIAL PRIMARY KEY,
    forest_zone_id BIGINT NOT NULL REFERENCES forest_zone(id),
    species_id BIGINT NOT NULL REFERENCES species(id),
    CONSTRAINT uq_forest_species_zone_species UNIQUE (forest_zone_id, species_id)
);

CREATE TABLE biodiversity_observation (
    id BIGSERIAL PRIMARY KEY,
    forest_zone_id BIGINT NOT NULL REFERENCES forest_zone(id),
    species_id BIGINT NOT NULL REFERENCES species(id),
    observed_at TIMESTAMP NOT NULL,
    notes VARCHAR(1000)
);

CREATE INDEX ix_forest_species_zone ON forest_species(forest_zone_id);
CREATE INDEX ix_forest_species_species ON forest_species(species_id);
CREATE INDEX ix_biodiversity_observation_zone_date ON biodiversity_observation(forest_zone_id, observed_at DESC);
