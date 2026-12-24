DELETE FROM biodiversity_observation WHERE forest_zone_id IN (SELECT id FROM forest_zone WHERE source = 'DEMO');
DELETE FROM forest_species WHERE forest_zone_id IN (SELECT id FROM forest_zone WHERE source = 'DEMO')
    OR species_id IN (SELECT id FROM species WHERE source = 'DEMO');
DELETE FROM forest_zone WHERE source = 'DEMO';
DELETE FROM species WHERE source = 'DEMO';
DELETE FROM hex_cell WHERE source = 'DEMO';
