ALTER TABLE forest_zone
    ALTER COLUMN source SET DEFAULT 'USER',
    ALTER COLUMN source_id SET DEFAULT gen_random_uuid()::text;

UPDATE forest_zone
SET source = 'USER', source_id = 'user-zone-' || id
WHERE source_id = 'demo-zone';

ALTER TABLE species
    ALTER COLUMN source SET DEFAULT 'USER',
    ALTER COLUMN source_id SET DEFAULT gen_random_uuid()::text;

UPDATE species
SET source = 'USER', source_id = 'user-species-' || id
WHERE source_id = 'demo-species';
