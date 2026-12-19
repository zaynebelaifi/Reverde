CREATE TABLE recovery_project_history (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL,
    action VARCHAR(30) NOT NULL,
    previous_status VARCHAR(30),
    new_status VARCHAR(30),
    details TEXT,
    actor_id VARCHAR(100),
    occurred_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_recovery_history_project_time
    ON recovery_project_history (project_id, occurred_at);

CREATE TABLE planting_inspections (
    id UUID PRIMARY KEY,
    planting_record_id UUID NOT NULL,
    inspected_on DATE NOT NULL,
    inspected_quantity INTEGER NOT NULL,
    alive_quantity INTEGER NOT NULL,
    dead_quantity INTEGER NOT NULL,
    notes TEXT,
    inspector_id VARCHAR(100),
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_planting_inspection_record
        FOREIGN KEY (planting_record_id) REFERENCES planting_records (id) ON DELETE CASCADE,
    CONSTRAINT chk_inspection_quantity CHECK (inspected_quantity > 0),
    CONSTRAINT chk_inspection_alive CHECK (alive_quantity >= 0),
    CONSTRAINT chk_inspection_dead CHECK (dead_quantity >= 0),
    CONSTRAINT chk_inspection_outcomes CHECK (alive_quantity + dead_quantity = inspected_quantity)
);

CREATE INDEX idx_planting_inspection_record_date
    ON planting_inspections (planting_record_id, inspected_on DESC, created_at DESC);

CREATE TABLE recovery_outbox (
    id UUID PRIMARY KEY,
    event_id VARCHAR(36) NOT NULL UNIQUE,
    event_type VARCHAR(100) NOT NULL,
    routing_key VARCHAR(160) NOT NULL,
    payload TEXT NOT NULL,
    status VARCHAR(16) NOT NULL,
    attempt_count INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    published_at TIMESTAMPTZ,
    last_error TEXT,
    CONSTRAINT chk_recovery_outbox_status CHECK (status IN ('PENDING', 'PUBLISHED'))
);

CREATE INDEX idx_recovery_outbox_due
    ON recovery_outbox (status, next_attempt_at, created_at);
