-- Integration with recovery-service (MS4). See documentation/contracts/volunteer-recovery-contract.md

-- 1. recovery-service identifies its projects with UUIDs (RecoveryProject.id). The previous BIGINT column only
--    held demo numbers (45) that never existed in recovery-service, so they are cleared: the activities stay,
--    without a project link.
DROP INDEX ix_activity_recovery_project;
ALTER TABLE activity DROP COLUMN recovery_project_id;
ALTER TABLE activity ADD COLUMN recovery_project_id UUID;
CREATE INDEX ix_activity_recovery_project ON activity (recovery_project_id);

-- 2. Local read model of the projects announced by recovery-service (RecoveryProjectCreated event).
CREATE TABLE recovery_project_ref (
    id           UUID PRIMARY KEY,
    name         VARCHAR(200) NOT NULL,
    incident_id  VARCHAR(100),
    announced_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    received_at  TIMESTAMP(6) WITH TIME ZONE NOT NULL
);

-- 3. Event ids already handled: a message delivered twice by RabbitMQ is applied once.
CREATE TABLE processed_event (
    event_id     VARCHAR(64) PRIMARY KEY,
    event_type   VARCHAR(60) NOT NULL,
    processed_at TIMESTAMP(6) WITH TIME ZONE NOT NULL
);
