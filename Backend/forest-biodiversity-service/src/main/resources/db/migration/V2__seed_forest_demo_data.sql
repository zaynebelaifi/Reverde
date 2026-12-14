INSERT INTO forest_zone (id, name, governorate, latitude, longitude) VALUES
    (1, 'Aïn Draham', 'Jendouba', 36.7781, 8.6880),
    (2, 'El Feija National Park', 'Jendouba', 36.5030, 8.3310),
    (3, 'Djebel Zaghouan', 'Zaghouan', 36.4020, 10.1120);

INSERT INTO species (id, common_name, scientific_name, type) VALUES
    (1, 'Atlas cedar', 'Cedrus atlantica', 'Tree'),
    (2, 'Kermes oak', 'Quercus coccifera', 'Tree'),
    (3, 'Barbary deer', 'Cervus elaphus barbarus', 'Mammal'),
    (4, 'Golden eagle', 'Aquila chrysaetos', 'Bird');

INSERT INTO forest_species (id, forest_zone_id, species_id) VALUES
    (1, 1, 1), (2, 1, 2), (3, 1, 3),
    (4, 2, 2), (5, 2, 3), (6, 2, 4),
    (7, 3, 1), (8, 3, 4);

INSERT INTO biodiversity_observation (id, forest_zone_id, species_id, observed_at, notes) VALUES
    (1, 1, 3, TIMESTAMP '2026-11-18 08:30:00', 'Small herd observed near the forest edge.'),
    (2, 2, 4, TIMESTAMP '2026-11-22 10:15:00', 'Raptor seen circling above the northern ridge.');

SELECT setval(pg_get_serial_sequence('forest_zone', 'id'), (SELECT MAX(id) FROM forest_zone));
SELECT setval(pg_get_serial_sequence('species', 'id'), (SELECT MAX(id) FROM species));
SELECT setval(pg_get_serial_sequence('forest_species', 'id'), (SELECT MAX(id) FROM forest_species));
SELECT setval(pg_get_serial_sequence('biodiversity_observation', 'id'), (SELECT MAX(id) FROM biodiversity_observation));
