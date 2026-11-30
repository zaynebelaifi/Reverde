CREATE TABLE recovery_projects (
    id UUID PRIMARY KEY,
    incident_id VARCHAR(100) NOT NULL,
    forest_zone_id VARCHAR(100) NOT NULL,
    name VARCHAR(200) NOT NULL,
    description TEXT,
    status VARCHAR(30) NOT NULL,
    planned_start_date DATE NOT NULL,
    target_completion_date DATE NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT chk_recovery_project_dates
        CHECK (target_completion_date >= planned_start_date),
    CONSTRAINT chk_recovery_project_status
        CHECK (status IN ('PLANNED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED'))
);

CREATE TABLE planting_records (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL,
    species_id VARCHAR(100) NOT NULL,
    quantity INTEGER NOT NULL,
    planted_on DATE NOT NULL,
    latitude DOUBLE PRECISION,
    longitude DOUBLE PRECISION,
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_planting_records_project
        FOREIGN KEY (project_id) REFERENCES recovery_projects (id) ON DELETE CASCADE,
    CONSTRAINT chk_planting_quantity CHECK (quantity > 0),
    CONSTRAINT chk_planting_coordinates_pair CHECK ((latitude IS NULL) = (longitude IS NULL)),
    CONSTRAINT chk_planting_latitude CHECK (latitude IS NULL OR latitude BETWEEN -90 AND 90),
    CONSTRAINT chk_planting_longitude CHECK (longitude IS NULL OR longitude BETWEEN -180 AND 180)
);

CREATE INDEX idx_planting_records_project_id ON planting_records (project_id);
