-- Integration with recovery-service (MS4). See documentation/contracts/resource-recovery-contract.md

-- 1. RecoveryProject.id is a UUID in recovery-service, so the cross-service reference becomes a UUID.
--    The old numeric references never matched a real recovery project, so they are cleared.
DROP INDEX idx_allocation_project;
ALTER TABLE resource_allocation DROP COLUMN recovery_project_id;
ALTER TABLE resource_allocation ADD COLUMN recovery_project_id UUID;
CREATE INDEX idx_allocation_project ON resource_allocation (recovery_project_id);

-- 2. Local copy of the recovery projects announced by RecoveryProjectCreated events (asynchronous).
--    It is a read model owned by resource-service: recovery-service stays the owner of the projects.
CREATE TABLE recovery_project_ref (
    id           UUID PRIMARY KEY,
    name         VARCHAR(200) NOT NULL,
    incident_id  VARCHAR(100),
    announced_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    received_at  TIMESTAMP(6) WITH TIME ZONE NOT NULL
);

-- 3. Event ids already processed, so a redelivered message is applied only once (idempotent consumer).
CREATE TABLE processed_event (
    event_id     VARCHAR(64) PRIMARY KEY,
    event_type   VARCHAR(60) NOT NULL,
    processed_at TIMESTAMP(6) WITH TIME ZONE NOT NULL
);
