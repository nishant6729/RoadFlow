-- RoadFlow V2 — seed data
-- ALL demo users share ONE password: RoadFlow@123 (BCrypt hash below).
-- $2a$10$TQsbl5nCO3pn9lz9Lex0OepAQisgU1zKbr/vG6A3fa0iFaeQvQ8X6 is replaced at build time by the real BCrypt hash.

-- ---------------------------------------------------------------- users
INSERT INTO users (id, email, password_hash, full_name, role, company, active, created_at) VALUES
(1, 'admin@roadflow.in', '$2a$10$TQsbl5nCO3pn9lz9Lex0OepAQisgU1zKbr/vG6A3fa0iFaeQvQ8X6', 'Admin User',        'ADMIN',           'RoadFlow',          TRUE, '2026-09-01 09:00:00+00'),
(2, 'pm@roadflow.in',    '$2a$10$TQsbl5nCO3pn9lz9Lex0OepAQisgU1zKbr/vG6A3fa0iFaeQvQ8X6', 'Priya Sharma',      'PROJECT_MANAGER', 'RoadFlow',          TRUE, '2026-09-01 09:00:00+00'),
(3, 'eng1@roadflow.in',  '$2a$10$TQsbl5nCO3pn9lz9Lex0OepAQisgU1zKbr/vG6A3fa0iFaeQvQ8X6', 'Arjun Mehta',       'ENGINEER',        'RoadFlow',          TRUE, '2026-09-01 09:00:00+00'),
(4, 'eng2@roadflow.in',  '$2a$10$TQsbl5nCO3pn9lz9Lex0OepAQisgU1zKbr/vG6A3fa0iFaeQvQ8X6', 'Kavya Nair',        'ENGINEER',        'RoadFlow',          TRUE, '2026-09-01 09:00:00+00'),
(5, 'eng3@roadflow.in',  '$2a$10$TQsbl5nCO3pn9lz9Lex0OepAQisgU1zKbr/vG6A3fa0iFaeQvQ8X6', 'Rohit Verma',       'ENGINEER',        'RoadFlow',          TRUE, '2026-09-01 09:00:00+00'),
(6, 'con1@roadflow.in',  '$2a$10$TQsbl5nCO3pn9lz9Lex0OepAQisgU1zKbr/vG6A3fa0iFaeQvQ8X6', 'Apex Infra',        'CONTRACTOR',      'Apex Infra',        TRUE, '2026-09-01 09:00:00+00'),
(7, 'con2@roadflow.in',  '$2a$10$TQsbl5nCO3pn9lz9Lex0OepAQisgU1zKbr/vG6A3fa0iFaeQvQ8X6', 'Shree Constructions','CONTRACTOR',     'Shree Constructions',TRUE, '2026-09-01 09:00:00+00'),
(8, 'con3@roadflow.in',  '$2a$10$TQsbl5nCO3pn9lz9Lex0OepAQisgU1zKbr/vG6A3fa0iFaeQvQ8X6', 'Vikas Builders',    'CONTRACTOR',      'Vikas Builders',    TRUE, '2026-09-01 09:00:00+00');

-- ---------------------------------------------------------------- layers (bottom-to-top)
INSERT INTO layers (id, name, code, order_index) VALUES
(1, 'Embankment', 'EMB', 1),
(2, 'Subgrade',   'SG',  2),
(3, 'GSB',        'GSB', 3),
(4, 'WMM',        'WMM', 4),
(5, 'DBM',        'DBM', 5),
(6, 'BC',         'BC',  6);

-- ---------------------------------------------------------------- packages (all 0+000 – 20+000)
INSERT INTO packages (id, code, name, start_chainage_m, end_chainage_m, active, created_at) VALUES
(1, 'PKG-1', 'NH-48 Section A', 0, 20000, TRUE, '2026-09-01 09:00:00+00'),
(2, 'PKG-2', 'NH-48 Section B', 0, 20000, TRUE, '2026-09-01 09:00:00+00'),
(3, 'PKG-3', 'Ring Road East',  0, 20000, TRUE, '2026-09-01 09:00:00+00');

-- ---------------------------------------------------------------- assignments
INSERT INTO package_assignments (package_id, user_id, assignment_role) VALUES
(1, 6, 'CONTRACTOR'), (1, 3, 'ENGINEER'),
(2, 7, 'CONTRACTOR'), (2, 4, 'ENGINEER'),
(3, 8, 'CONTRACTOR'), (3, 5, 'ENGINEER');

-- ---------------------------------------------------------------- RFIs
-- PKG-1 Embankment (all approved)
INSERT INTO rfis (id, rfi_number, package_id, layer_id, sequence_no, revision, status,
    start_chainage_m, end_chainage_m, description, created_by_id, assigned_engineer_id,
    submitted_at, scheduled_at, inspected_at, decided_at, version, created_at, updated_at) VALUES
(1, 'PKG-1/EMB/0001/R0', 1, 1, 1, 0, 'APPROVED', 0, 5000, 'Embankment filling and compaction 0+000 to 5+000', 6, 3,
    '2026-10-15 09:00:00+00', '2026-10-16 09:00:00+00', '2026-10-19 10:00:00+00', '2026-10-20 11:00:00+00', 4, '2026-10-15 09:00:00+00', '2026-10-20 11:00:00+00'),
(2, 'PKG-1/EMB/0002/R0', 1, 1, 2, 0, 'APPROVED', 5000, 10000, 'Embankment filling and compaction 5+000 to 10+000', 6, 3,
    '2026-11-01 09:00:00+00', '2026-11-02 09:00:00+00', '2026-11-04 10:00:00+00', '2026-11-05 11:00:00+00', 4, '2026-11-01 09:00:00+00', '2026-11-05 11:00:00+00'),
(3, 'PKG-1/EMB/0003/R0', 1, 1, 3, 0, 'APPROVED', 10000, 15000, 'Embankment filling and compaction 10+000 to 15+000', 6, 3,
    '2026-11-14 09:00:00+00', '2026-11-15 09:00:00+00', '2026-11-17 10:00:00+00', '2026-11-18 11:00:00+00', 4, '2026-11-14 09:00:00+00', '2026-11-18 11:00:00+00'),
(4, 'PKG-1/EMB/0004/R0', 1, 1, 4, 0, 'APPROVED', 15000, 20000, 'Embankment filling and compaction 15+000 to 20+000', 6, 3,
    '2026-10-24 09:00:00+00', '2026-10-25 09:00:00+00', '2026-10-27 10:00:00+00', '2026-10-28 11:00:00+00', 4, '2026-10-24 09:00:00+00', '2026-10-28 11:00:00+00'),
-- PKG-1 Subgrade
(5, 'PKG-1/SG/0001/R0', 1, 2, 1, 0, 'APPROVED', 5000, 10000, 'Subgrade preparation and compaction 5+000 to 10+000', 6, 3,
    '2026-11-16 09:00:00+00', '2026-11-17 09:00:00+00', '2026-11-19 10:00:00+00', '2026-11-20 11:00:00+00', 4, '2026-11-16 09:00:00+00', '2026-11-20 11:00:00+00'),
(6, 'PKG-1/SG/0002/R0', 1, 2, 2, 0, 'APPROVED', 10000, 14000, 'Subgrade preparation and compaction 10+000 to 14+000', 6, 3,
    '2026-11-24 09:00:00+00', '2026-11-25 09:00:00+00', '2026-11-27 10:00:00+00', '2026-11-28 11:00:00+00', 4, '2026-11-24 09:00:00+00', '2026-11-28 11:00:00+00'),
(7, 'PKG-1/SG/0003/R0', 1, 2, 3, 0, 'SUBMITTED', 0, 5000, 'Subgrade preparation 0+000 to 5+000 (awaiting inspection — overdue)', 6, 3,
    '2026-12-01 09:00:00+00', NULL, NULL, NULL, 1, '2026-12-01 09:00:00+00', '2026-12-01 09:00:00+00'),
-- PKG-1 GSB — PANEL SCENARIO: approved 10+000–10+500 and 10+700–11+000
(8,  'PKG-1/GSB/0001/R0', 1, 3, 1, 0, 'APPROVED', 10000, 10500, 'GSB laying 10+000 to 10+500', 6, 3,
    '2026-11-30 09:00:00+00', '2026-12-01 09:00:00+00', '2026-12-02 10:00:00+00', '2026-12-02 11:00:00+00', 4, '2026-11-30 09:00:00+00', '2026-12-02 11:00:00+00'),
(9,  'PKG-1/GSB/0002/R0', 1, 3, 2, 0, 'APPROVED', 10700, 11000, 'GSB laying 10+700 to 11+000', 6, 3,
    '2026-11-30 09:30:00+00', '2026-12-01 09:30:00+00', '2026-12-02 10:30:00+00', '2026-12-02 11:30:00+00', 4, '2026-11-30 09:30:00+00', '2026-12-02 11:30:00+00'),
(10, 'PKG-1/GSB/0003/R0', 1, 3, 3, 0, 'DRAFT', 10500, 10700, 'GSB laying 10+500 to 10+700 — gap-filling draft between the two approved stretches', 6, 3,
    NULL, NULL, NULL, NULL, 0, '2026-12-03 09:00:00+00', '2026-12-03 09:00:00+00'),
(11, 'PKG-1/GSB/0004/R0', 1, 3, 4, 0, 'SUBMITTED', 11000, 12000, 'GSB laying 11+000 to 12+000 (awaiting inspection — overdue)', 6, 3,
    '2026-12-02 10:00:00+00', NULL, NULL, NULL, 1, '2026-12-02 10:00:00+00', '2026-12-02 10:00:00+00'),
(12, 'PKG-1/GSB/0005/R0', 1, 3, 5, 0, 'PARTLY_APPROVED', 12000, 13000, 'GSB laying 12+000 to 13+000 — partly approved (12+000 to 12+600)', 6, 3,
    '2026-12-01 09:00:00+00', '2026-12-02 09:00:00+00', '2026-12-03 10:00:00+00', '2026-12-03 11:00:00+00', 4, '2026-12-01 09:00:00+00', '2026-12-03 11:00:00+00'),
(13, 'PKG-1/GSB/0005/R1', 1, 3, 5, 1, 'DRAFT', 12600, 13000, 'Rework for rejected portion of PKG-1/GSB/0005/R0', 6, 3,
    NULL, NULL, NULL, NULL, 0, '2026-12-03 11:00:00+00', '2026-12-03 11:00:00+00'),
(14, 'PKG-1/GSB/0006/R0', 1, 3, 6, 0, 'REJECTED', 13000, 14000, 'GSB laying 13+000 to 14+000 — rejected: thickness shortfall', 6, 3,
    '2026-11-29 09:00:00+00', '2026-11-30 09:00:00+00', '2026-12-01 10:00:00+00', '2026-12-01 11:00:00+00', 4, '2026-11-29 09:00:00+00', '2026-12-01 11:00:00+00'),
(15, 'PKG-1/GSB/0006/R1', 1, 3, 6, 1, 'SUBMITTED', 13000, 14000, 'GSB laying 13+000 to 14+000 — resubmitted after rework', 6, 3,
    '2026-12-03 14:00:00+00', NULL, NULL, NULL, 1, '2026-12-03 14:00:00+00', '2026-12-03 14:00:00+00'),
-- PKG-1 WMM
(16, 'PKG-1/WMM/0001/R0', 1, 4, 1, 0, 'SCHEDULED', 10000, 10500, 'WMM laying 10+000 to 10+500 (scheduled, awaiting inspection — overdue)', 6, 3,
    '2026-12-01 09:00:00+00', '2026-12-01 10:00:00+00', NULL, NULL, 2, '2026-12-01 09:00:00+00', '2026-12-01 10:00:00+00'),
(17, 'PKG-1/WMM/0002/R0', 1, 4, 2, 0, 'INSPECTED', 10700, 11000, 'WMM laying 10+700 to 11+000 (inspected, awaiting decision)', 6, 3,
    '2026-12-02 09:00:00+00', '2026-12-02 10:00:00+00', '2026-12-03 10:00:00+00', NULL, 3, '2026-12-02 09:00:00+00', '2026-12-03 10:00:00+00'),
-- PKG-2
(18, 'PKG-2/EMB/0001/R0', 2, 1, 1, 0, 'APPROVED', 0, 8000, 'Embankment filling 0+000 to 8+000', 7, 4,
    '2026-10-21 09:00:00+00', '2026-10-22 09:00:00+00', '2026-10-24 10:00:00+00', '2026-10-25 11:00:00+00', 4, '2026-10-21 09:00:00+00', '2026-10-25 11:00:00+00'),
(19, 'PKG-2/SG/0001/R0', 2, 2, 1, 0, 'APPROVED', 8000, 12000, 'Subgrade preparation 8+000 to 12+000', 7, 4,
    '2026-11-18 09:00:00+00', '2026-11-19 09:00:00+00', '2026-11-21 10:00:00+00', '2026-11-22 11:00:00+00', 4, '2026-11-18 09:00:00+00', '2026-11-22 11:00:00+00'),
(20, 'PKG-2/GSB/0001/R0', 2, 3, 1, 0, 'DRAFT', 8000, 9000, 'GSB laying 8+000 to 9+000', 7, 4,
    NULL, NULL, NULL, NULL, 0, '2026-12-03 09:00:00+00', '2026-12-03 09:00:00+00'),
-- PKG-3
(21, 'PKG-3/EMB/0001/R0', 3, 1, 1, 0, 'APPROVED', 0, 3000, 'Embankment filling 0+000 to 3+000', 8, 5,
    '2026-11-26 09:00:00+00', '2026-11-27 09:00:00+00', '2026-11-29 10:00:00+00', '2026-11-30 11:00:00+00', 4, '2026-11-26 09:00:00+00', '2026-11-30 11:00:00+00'),
(22, 'PKG-3/SG/0001/R0', 3, 2, 1, 0, 'REJECTED', 0, 3000, 'Subgrade preparation 0+000 to 3+000 — rejected: compaction failed', 8, 5,
    '2026-12-01 09:00:00+00', '2026-12-01 10:00:00+00', '2026-12-02 10:00:00+00', '2026-12-02 11:00:00+00', 4, '2026-12-01 09:00:00+00', '2026-12-02 11:00:00+00');

-- ---------------------------------------------------------------- approved segments
INSERT INTO approved_segments (rfi_id, package_id, layer_id, start_chainage_m, end_chainage_m, approved_by_id, approved_at) VALUES
(1, 1, 1, 0, 5000, 3, '2026-10-20 11:00:00+00'),
(2, 1, 1, 5000, 10000, 3, '2026-11-05 11:00:00+00'),
(3, 1, 1, 10000, 15000, 3, '2026-11-18 11:00:00+00'),
(4, 1, 1, 15000, 20000, 3, '2026-10-28 11:00:00+00'),
(5, 1, 2, 5000, 10000, 3, '2026-11-20 11:00:00+00'),
(6, 1, 2, 10000, 14000, 3, '2026-11-28 11:00:00+00'),
(8, 1, 3, 10000, 10500, 3, '2026-12-02 11:00:00+00'),
(9, 1, 3, 10700, 11000, 3, '2026-12-02 11:30:00+00'),
(12, 1, 3, 12000, 12600, 3, '2026-12-03 11:00:00+00'),
(18, 2, 1, 0, 8000, 4, '2026-10-25 11:00:00+00'),
(19, 2, 2, 8000, 12000, 4, '2026-11-22 11:00:00+00'),
(21, 3, 1, 0, 3000, 5, '2026-11-30 11:00:00+00');

-- ---------------------------------------------------------------- rejected segments
INSERT INTO rejected_segments (rfi_id, package_id, layer_id, start_chainage_m, end_chainage_m, reason, rejected_at) VALUES
(12, 1, 3, 12600, 13000, 'Partly approved — GSB thickness shortfall 12+600 to 13+000', '2026-12-03 11:00:00+00'),
(14, 1, 3, 13000, 14000, 'Rejected — GSB thickness shortfall', '2026-12-01 11:00:00+00'),
(22, 3, 2, 0, 3000, 'Rejected — compaction failed', '2026-12-02 11:00:00+00');

-- ---------------------------------------------------------------- inspections
INSERT INTO inspections (rfi_id, inspector_id, inspected_at, result, remarks) VALUES
(1, 3, '2026-10-19 10:00:00+00', 'PASS', 'Compaction as per spec'),
(2, 3, '2026-11-04 10:00:00+00', 'PASS', 'Compaction as per spec'),
(3, 3, '2026-11-17 10:00:00+00', 'PASS', 'Compaction as per spec'),
(4, 3, '2026-10-27 10:00:00+00', 'PASS', 'Compaction as per spec'),
(5, 3, '2026-11-19 10:00:00+00', 'PASS', 'Density OK'),
(6, 3, '2026-11-27 10:00:00+00', 'PASS', 'Density OK'),
(8, 3, '2026-12-02 10:00:00+00', 'PASS', 'Thickness and grading OK'),
(9, 3, '2026-12-02 10:30:00+00', 'PASS', 'Thickness and grading OK'),
(12, 3, '2026-12-03 10:00:00+00', 'PARTIAL', 'Approved 12+000 to 12+600; thickness shortfall beyond'),
(14, 3, '2026-12-01 10:00:00+00', 'FAIL', 'Thickness shortfall across the stretch'),
(17, 3, '2026-12-03 10:00:00+00', 'PASS', 'Awaiting approval decision'),
(18, 4, '2026-10-24 10:00:00+00', 'PASS', 'Compaction as per spec'),
(19, 4, '2026-11-21 10:00:00+00', 'PASS', 'Density OK'),
(21, 5, '2026-11-29 10:00:00+00', 'PASS', 'Compaction as per spec'),
(22, 5, '2026-12-02 10:00:00+00', 'FAIL', 'Compaction failed — rework required');

-- ---------------------------------------------------------------- monthly plans
INSERT INTO progress_plans (package_id, layer_id, month, planned_cumulative_km, created_by_id) VALUES
(1, 1, '2026-09', 5.0, 2),
(1, 1, '2026-10', 12.0, 2),
(1, 1, '2026-11', 20.0, 2),
(1, 2, '2026-10', 3.0, 2),
(1, 2, '2026-11', 11.0, 2),
(1, 2, '2026-12', 15.0, 2),
(1, 3, '2026-11', 1.0, 2),
(1, 3, '2026-12', 3.0, 2),
(1, 3, '2027-01', 6.0, 2),
(1, 4, '2026-12', 1.0, 2),
(1, 4, '2027-01', 4.0, 2),
(2, 1, '2026-10', 8.0, 2),
(2, 1, '2026-11', 14.0, 2),
(2, 1, '2026-12', 20.0, 2),
(2, 2, '2026-11', 4.0, 2),
(2, 2, '2026-12', 8.0, 2);

-- ---------------------------------------------------------------- audit trail (seed)
INSERT INTO audit_logs (user_id, action, entity_type, entity_id, old_value, new_value, timestamp) VALUES
(6, 'RFI_CREATED', 'RFI', 8, NULL, 'PKG-1/GSB/0001/R0 DRAFT', '2026-11-30 09:00:00+00'),
(6, 'RFI_SUBMITTED', 'RFI', 8, 'DRAFT', 'SUBMITTED', '2026-11-30 09:00:00+00'),
(3, 'RFI_APPROVED', 'RFI', 8, 'INSPECTED', 'APPROVED', '2026-12-02 11:00:00+00'),
(6, 'RFI_CREATED', 'RFI', 12, NULL, 'PKG-1/GSB/0005/R0 DRAFT', '2026-12-01 09:00:00+00'),
(3, 'RFI_PARTLY_APPROVED', 'RFI', 12, 'INSPECTED', 'PARTLY_APPROVED', '2026-12-03 11:00:00+00'),
(3, 'RFI_REVISION_CREATED', 'RFI', 13, 'PKG-1/GSB/0005/R0', 'PKG-1/GSB/0005/R1 DRAFT', '2026-12-03 11:00:00+00'),
(3, 'RFI_REJECTED', 'RFI', 14, 'INSPECTED', 'REJECTED', '2026-12-01 11:00:00+00'),
(6, 'RFI_RESUBMITTED', 'RFI', 15, 'PKG-1/GSB/0006/R0 REJECTED', 'PKG-1/GSB/0006/R1 SUBMITTED', '2026-12-03 14:00:00+00');

-- ---------------------------------------------------------------- reset sequences for explicit ids
SELECT setval('users_id_seq', (SELECT MAX(id) FROM users));
SELECT setval('layers_id_seq', (SELECT MAX(id) FROM layers));
SELECT setval('packages_id_seq', (SELECT MAX(id) FROM packages));
SELECT setval('rfis_id_seq', (SELECT MAX(id) FROM rfis));
SELECT setval('approved_segments_id_seq', (SELECT MAX(id) FROM approved_segments));
SELECT setval('rejected_segments_id_seq', (SELECT MAX(id) FROM rejected_segments));
SELECT setval('inspections_id_seq', (SELECT MAX(id) FROM inspections));
SELECT setval('progress_plans_id_seq', (SELECT MAX(id) FROM progress_plans));
SELECT setval('audit_logs_id_seq', (SELECT MAX(id) FROM audit_logs));
SELECT setval('package_assignments_id_seq', (SELECT MAX(id) FROM package_assignments));
