-- Demo data for the technical evaluation (Tunisian forest fire context).

INSERT INTO resource_category (name, description, created_at, updated_at) VALUES
('Fire suppression',    'Pumps, hoses, extinguishers and water tanks',      CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('Protective gear',     'Helmets, fire-resistant suits, masks and gloves',  CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('Reforestation tools', 'Shovels, planting bars, seedling trays',           CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('Vehicles',            'Tankers, 4x4 pick-ups and transport trucks',       CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('Communication',       'Radios, satellite phones and drones',              CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO equipment (category_id, name, description, quantity, minimum_stock, equipment_condition, location, created_at, updated_at) VALUES
((SELECT id FROM resource_category WHERE name = 'Fire suppression'),    'Portable water pump',      'Petrol pump, 600 L/min',        12,  3, 'GOOD',         'Ain Draham depot',    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
((SELECT id FROM resource_category WHERE name = 'Fire suppression'),    'Fire hose 25 m',           'Reinforced 45 mm hose',          40, 10, 'GOOD',         'Ain Draham depot',    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
((SELECT id FROM resource_category WHERE name = 'Fire suppression'),    'Backpack water sprayer',   '20 L backpack pump',              4,  5, 'FAIR',         'Tabarka station',     CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
((SELECT id FROM resource_category WHERE name = 'Protective gear'),     'Fire-resistant suit',      'Nomex suit, sizes M-XL',         60, 15, 'NEW',          'Jendouba warehouse',  CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
((SELECT id FROM resource_category WHERE name = 'Protective gear'),     'Respirator mask',          'P3 filter mask',                  8, 20, 'NEW',          'Jendouba warehouse',  CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
((SELECT id FROM resource_category WHERE name = 'Reforestation tools'), 'Planting shovel',          'Steel shovel for seedlings',     80, 20, 'GOOD',         'Bizerte nursery',     CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
((SELECT id FROM resource_category WHERE name = 'Reforestation tools'), 'Seedling tray (50 cells)', 'Reusable nursery tray',         150, 30, 'NEW',          'Bizerte nursery',     CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
((SELECT id FROM resource_category WHERE name = 'Vehicles'),            'Water tanker truck',       '8000 L forest fire tanker',       3,  1, 'GOOD',         'Jendouba warehouse',  CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
((SELECT id FROM resource_category WHERE name = 'Vehicles'),            '4x4 pick-up',              'Off-road crew transport',         2,  2, 'NEEDS_REPAIR', 'Tabarka station',     CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
((SELECT id FROM resource_category WHERE name = 'Communication'),       'VHF radio',                'Handheld radio with charger',    25,  5, 'GOOD',         'Ain Draham depot',    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
((SELECT id FROM resource_category WHERE name = 'Communication'),       'Surveillance drone',       'Thermal camera drone',            1,  1, 'OUT_OF_SERVICE','Tabarka station',     CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- Stock above already reflects these reservations.
INSERT INTO resource_allocation (equipment_id, recovery_project_id, quantity, allocated_on, returned_on, status, notes, created_at, updated_at) VALUES
((SELECT id FROM equipment WHERE name = 'Planting shovel'),        45, 20, DATE '2026-11-10', NULL,              'ACTIVE',   'Replanting of zone 4 after incident 6', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
((SELECT id FROM equipment WHERE name = 'Portable water pump'),    45,  3, DATE '2026-11-10', NULL,              'ACTIVE',   'Irrigation of new seedlings',           CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
((SELECT id FROM equipment WHERE name = 'Seedling tray (50 cells)'), 46, 30, DATE '2026-10-02', DATE '2026-11-01', 'RETURNED', 'Autumn planting campaign',              CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);
