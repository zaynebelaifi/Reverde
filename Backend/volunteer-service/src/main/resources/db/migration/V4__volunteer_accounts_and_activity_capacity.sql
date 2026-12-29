ALTER TABLE volunteer ADD COLUMN keycloak_subject VARCHAR(80);
CREATE UNIQUE INDEX uq_volunteer_keycloak_subject ON volunteer (keycloak_subject) WHERE keycloak_subject IS NOT NULL;

ALTER TABLE activity ADD COLUMN location VARCHAR(240) NOT NULL DEFAULT 'Location to be confirmed';
ALTER TABLE activity ADD COLUMN capacity INTEGER NOT NULL DEFAULT 20;
ALTER TABLE activity ADD CONSTRAINT ck_activity_capacity_positive CHECK (capacity > 0);
