CREATE TABLE recovery_biodiversity_observations (
    id UUID PRIMARY KEY,
    event_id VARCHAR(36) NOT NULL UNIQUE,
    observation_id BIGINT NOT NULL UNIQUE,
    forest_zone_id BIGINT NOT NULL,
    species_id BIGINT NOT NULL,
    observed_at TIMESTAMP NOT NULL,
    approved_at TIMESTAMPTZ NOT NULL,
    received_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT chk_recovery_observation_ids CHECK (observation_id > 0 AND forest_zone_id > 0 AND species_id > 0)
);

CREATE INDEX idx_recovery_observations_zone_date
    ON recovery_biodiversity_observations (forest_zone_id, observed_at DESC, id);
