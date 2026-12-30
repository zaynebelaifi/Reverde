#!/bin/sh
# forest-biodiversity-service migration V11 adds eight forest zones and recognises existing ones by (source, source_id).
# A zone typed by a user with the same name and governorate has another source_id, so V11 stops on the unique name.
# This gives those zones the reference V11 expects, before the service starts. Ids and linked records are kept.
set -eu

# On its first start PostgreSQL restarts once after creating its files, so "healthy" can come a moment too early.
tries=0
until pg_isready -q; do
  tries=$((tries + 1))
  [ "$tries" -lt 60 ] || { echo "PostgreSQL does not answer." >&2; exit 1; }
  sleep 1
done

psql -q -v ON_ERROR_STOP=1 <<'SQL'
DO $$
BEGIN
  IF to_regclass('public.forest_zone') IS NULL OR to_regclass('public.flyway_schema_history') IS NULL
     OR NOT EXISTS (SELECT 1 FROM information_schema.columns
                    WHERE table_schema = 'public' AND table_name = 'forest_zone' AND column_name = 'source_id') THEN
    RETURN; -- new database: the migrations create everything
  END IF;
  IF EXISTS (SELECT 1 FROM flyway_schema_history WHERE version = '11' AND success) THEN
    RETURN; -- already migrated
  END IF;
  UPDATE forest_zone z SET source = 'OSM', source_id = v.source_id
  FROM (VALUES
    ('Ichkeul National Park', 'Bizerte', 'osm:relation:8307763'),
    ('Bou Hedma National Park', 'Sidi Bouzid', 'osm:relation:bou-hedma'),
    ('Chambi National Park', 'Kasserine', 'osm:relation:chambi'),
    ('Ain Draham forest', 'Jendouba', 'osm:place:ain-draham'),
    ('Tabarka forest coast', 'Jendouba', 'osm:place:tabarka'),
    ('Djebel Zaghouan', 'Zaghouan', 'osm:place:djebel-zaghouan'),
    ('Beni Mtir forest lake', 'Jendouba', 'osm:place:beni-mtir'),
    ('Bulla Regia woodland', 'Jendouba', 'osm:place:bulla-regia')
  ) AS v(name, governorate, source_id)
  WHERE z.name = v.name AND z.governorate = v.governorate AND z.source <> 'DEMO'
    AND NOT EXISTS (SELECT 1 FROM forest_zone o WHERE o.source = 'OSM' AND o.source_id = v.source_id);
END $$;
SQL
echo "Forest data is ready."
