ALTER TABLE biodiversity_observation
    ADD COLUMN IF NOT EXISTS submitted_by VARCHAR(120),
    ADD COLUMN IF NOT EXISTS review_status VARCHAR(20) NOT NULL DEFAULT 'PENDING';

UPDATE biodiversity_observation
SET review_status = 'APPROVED'
WHERE submitted_by IS NULL;

ALTER TABLE biodiversity_observation
    DROP CONSTRAINT IF EXISTS ck_biodiversity_observation_review_status;
ALTER TABLE biodiversity_observation
    ADD CONSTRAINT ck_biodiversity_observation_review_status
    CHECK (review_status IN ('PENDING', 'APPROVED', 'DENIED'));
CREATE INDEX IF NOT EXISTS ix_biodiversity_observation_review_status
    ON biodiversity_observation(review_status, observed_at DESC);
