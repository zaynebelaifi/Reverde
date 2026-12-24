CREATE TABLE incident_notifications (
    id UUID PRIMARY KEY,
    event_id VARCHAR(36) NOT NULL UNIQUE,
    incident_id BIGINT NOT NULL,
    forest_zone_id BIGINT NOT NULL,
    fire_date DATE NOT NULL,
    latitude DOUBLE PRECISION,
    longitude DOUBLE PRECISION,
    verified_at TIMESTAMPTZ NOT NULL,
    verified_by_id VARCHAR(100),
    verified_by_name VARCHAR(200),
    received_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT chk_incident_notification_ids CHECK (incident_id > 0 AND forest_zone_id > 0),
    CONSTRAINT chk_incident_notification_latitude CHECK (latitude IS NULL OR latitude BETWEEN -90 AND 90),
    CONSTRAINT chk_incident_notification_longitude CHECK (longitude IS NULL OR longitude BETWEEN -180 AND 180)
);

CREATE INDEX idx_incident_notifications_verified_at
    ON incident_notifications (verified_at DESC);
