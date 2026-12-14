CREATE TABLE volunteer (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    email VARCHAR(254) NOT NULL,
    availability VARCHAR(30) NOT NULL,
    CONSTRAINT uq_volunteer_email UNIQUE (email),
    CONSTRAINT ck_volunteer_availability CHECK (availability IN ('AVAILABLE', 'LIMITED', 'UNAVAILABLE'))
);

CREATE TABLE activity (
    id BIGSERIAL PRIMARY KEY,
    recovery_project_id BIGINT,
    name VARCHAR(160) NOT NULL,
    activity_date DATE NOT NULL
);

CREATE TABLE registration (
    id BIGSERIAL PRIMARY KEY,
    volunteer_id BIGINT NOT NULL REFERENCES volunteer(id),
    activity_id BIGINT NOT NULL REFERENCES activity(id),
    attended BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_registration_volunteer_activity UNIQUE (volunteer_id, activity_id)
);

CREATE INDEX ix_activity_recovery_project ON activity(recovery_project_id);
CREATE INDEX ix_registration_activity ON registration(activity_id);
