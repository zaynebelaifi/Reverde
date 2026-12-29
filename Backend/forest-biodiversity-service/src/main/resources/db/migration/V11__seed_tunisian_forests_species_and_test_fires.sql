INSERT INTO forest_zone(name, governorate, latitude, longitude, zone_type, source, source_id, license)
VALUES
    ('Ichkeul National Park', 'Bizerte', 37.1423527, 9.6586803, 'national_park', 'OSM', 'osm:relation:8307763', 'ODbL 1.0'),
    ('Bou Hedma National Park', 'Sidi Bouzid', 34.5119092, 9.4875831, 'national_park', 'OSM', 'osm:relation:bou-hedma', 'ODbL 1.0'),
    ('Chambi National Park', 'Kasserine', 35.1939714, 8.6670448, 'national_park', 'OSM', 'osm:relation:chambi', 'ODbL 1.0'),
    ('Ain Draham forest', 'Jendouba', 36.7774877, 8.6879509, 'forest', 'OSM', 'osm:place:ain-draham', 'ODbL 1.0'),
    ('Tabarka forest coast', 'Jendouba', 36.9545614, 8.7573829, 'forest', 'OSM', 'osm:place:tabarka', 'ODbL 1.0'),
    ('Djebel Zaghouan', 'Zaghouan', 36.3519188, 10.1121530, 'mountain_forest', 'OSM', 'osm:place:djebel-zaghouan', 'ODbL 1.0'),
    ('Beni Mtir forest lake', 'Jendouba', 36.7541756, 8.7437118, 'forest_lake', 'OSM', 'osm:place:beni-mtir', 'ODbL 1.0'),
    ('Bulla Regia woodland', 'Jendouba', 36.5529350, 8.7727827, 'woodland', 'OSM', 'osm:place:bulla-regia', 'ODbL 1.0')
ON CONFLICT (source, source_id) DO UPDATE
SET name = EXCLUDED.name, governorate = EXCLUDED.governorate,
    latitude = EXCLUDED.latitude, longitude = EXCLUDED.longitude,
    zone_type = EXCLUDED.zone_type, license = EXCLUDED.license;

INSERT INTO species(common_name, scientific_name, type, source, source_id, license)
VALUES
    ('Atlas cedar', 'Cedrus atlantica', 'Tree', 'CURATED', 'catalog:cedrus-atlantica', 'CC BY 4.0'),
    ('Aleppo pine', 'Pinus halepensis', 'Tree', 'CURATED', 'catalog:pinus-halepensis', 'CC BY 4.0'),
    ('Cork oak', 'Quercus suber', 'Tree', 'CURATED', 'catalog:quercus-suber', 'CC BY 4.0'),
    ('Holm oak', 'Quercus ilex', 'Tree', 'CURATED', 'catalog:quercus-ilex', 'CC BY 4.0'),
    ('Barbary sheep', 'Ammotragus lervia', 'Mammal', 'CURATED', 'catalog:ammotragus-lervia', 'CC BY 4.0'),
    ('Wild boar', 'Sus scrofa', 'Mammal', 'CURATED', 'catalog:sus-scrofa', 'CC BY 4.0'),
    ('Moussier''s redstart', 'Phoenicurus moussieri', 'Bird', 'CURATED', 'catalog:phoenicurus-moussieri', 'CC BY 4.0'),
    ('Common raven', 'Corvus corax', 'Bird', 'CURATED', 'catalog:corvus-corax', 'CC BY 4.0'),
    ('Greater flamingo', 'Phoenicopterus roseus', 'Bird', 'CURATED', 'catalog:phoenicopterus-roseus', 'CC BY 4.0'),
    ('Mediterranean chameleon', 'Chamaeleo chamaeleon', 'Reptile', 'CURATED', 'catalog:chamaeleo-chamaeleon', 'CC BY 4.0'),
    ('Spur-thighed tortoise', 'Testudo graeca', 'Reptile', 'CURATED', 'catalog:testudo-graeca', 'CC BY 4.0'),
    ('European bee-eater', 'Merops apiaster', 'Bird', 'CURATED', 'catalog:merops-apiaster', 'CC BY 4.0')
ON CONFLICT (scientific_name) DO UPDATE
SET common_name = EXCLUDED.common_name, type = EXCLUDED.type,
    source = EXCLUDED.source, source_id = EXCLUDED.source_id,
    license = EXCLUDED.license;

INSERT INTO fire_hotspot(source, source_id, detected_at, latitude, longitude,
                         confidence, satellite, brightness, frp, day_night)
SELECT 'TEST-FIRMS',
       'test-fire-' || n,
       CURRENT_TIMESTAMP + (n * INTERVAL '5 minutes'),
       36.7774877 + (n * 0.0008),
       8.6879509 + (n * 0.0008),
       'h',
       'VIIRS_TEST',
       330.0 + n,
       12.0 + n,
       CASE WHEN n % 2 = 0 THEN 'D' ELSE 'N' END
FROM generate_series(0, 12) AS n
ON CONFLICT (source, source_id) DO UPDATE
SET detected_at = EXCLUDED.detected_at,
    latitude = EXCLUDED.latitude,
    longitude = EXCLUDED.longitude,
    confidence = EXCLUDED.confidence,
    satellite = EXCLUDED.satellite,
    brightness = EXCLUDED.brightness,
    frp = EXCLUDED.frp,
    day_night = EXCLUDED.day_night;
