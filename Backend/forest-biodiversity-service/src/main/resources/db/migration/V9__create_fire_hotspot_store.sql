CREATE TABLE IF NOT EXISTS fire_hotspot (
    id BIGSERIAL PRIMARY KEY,
    source VARCHAR(80) NOT NULL,
    source_id VARCHAR(160) NOT NULL,
    detected_at TIMESTAMP WITH TIME ZONE NOT NULL,
    latitude DOUBLE PRECISION NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude DOUBLE PRECISION NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    confidence VARCHAR(20),
    satellite VARCHAR(40),
    brightness DOUBLE PRECISION,
    frp DOUBLE PRECISION,
    day_night VARCHAR(10),
    recorded_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (source, source_id)
);

CREATE INDEX IF NOT EXISTS ix_fire_hotspot_detected_at
    ON fire_hotspot(detected_at DESC);
CREATE INDEX IF NOT EXISTS ix_fire_hotspot_location
    ON fire_hotspot(latitude, longitude);

INSERT INTO data_source(name, url, license, attribution)
VALUES (
    'NASA FIRMS',
    'https://firms.modaps.eosdis.nasa.gov/',
    'NASA FIRMS terms',
    'NASA FIRMS · VIIRS satellite detections'
)
ON CONFLICT (name) DO NOTHING;
