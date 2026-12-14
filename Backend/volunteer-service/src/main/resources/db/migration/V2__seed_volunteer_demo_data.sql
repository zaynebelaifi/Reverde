INSERT INTO volunteer (id, name, email, availability) VALUES
    (1, 'Amira Ben Salem', 'amira.bensalem@example.tn', 'AVAILABLE'),
    (2, 'Youssef Trabelsi', 'youssef.trabelsi@example.tn', 'LIMITED'),
    (3, 'Meriem Gharbi', 'meriem.gharbi@example.tn', 'AVAILABLE');

INSERT INTO activity (id, recovery_project_id, name, activity_date) VALUES
    (1, 45, 'Aïn Draham seedling day', DATE '2026-12-05'),
    (2, 45, 'Forest trail clean-up', DATE '2026-12-12'),
    (3, NULL, 'Native species survey', DATE '2026-12-19');

INSERT INTO registration (id, volunteer_id, activity_id, attended) VALUES
    (1, 1, 1, FALSE),
    (2, 2, 1, FALSE),
    (3, 3, 2, TRUE);

SELECT setval(pg_get_serial_sequence('volunteer', 'id'), (SELECT MAX(id) FROM volunteer));
SELECT setval(pg_get_serial_sequence('activity', 'id'), (SELECT MAX(id) FROM activity));
SELECT setval(pg_get_serial_sequence('registration', 'id'), (SELECT MAX(id) FROM registration));
