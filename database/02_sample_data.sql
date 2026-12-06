-- =============================================================
-- Academic ERP - Use Case 6.2 (CRUD Fee Details)
-- Sample data. Run after 01_schema.sql.
-- Demo passwords (BCrypt-hashed below):
--   Accounts employees : Accounts@123
--   Other employees    : Faculty@123
-- =============================================================

INSERT INTO domains (domain_id, domain_name) VALUES
 (1, 'M.Tech CSE'),
 (2, 'M.Tech ECE'),
 (3, 'iM.Tech CSE'),
 (4, 'iM.Tech ECE'),
 (5, 'M.Sc Digital Society');   -- intentionally has no students (edge-case demo)

INSERT INTO students (roll_number, student_name, domain_id) VALUES
 ('MT2025001', 'Aarav Mehta',        1),
 ('MT2025002', 'Ishita Rao',         1),
 ('MT2025003', 'Rohan Kulkarni',     1),
 ('MT2025004', 'Sneha Iyer',         1),
 ('MT2025005', 'Vikram Singh',       1),
 ('MT2025006', 'Ananya Gupta',       1),
 ('ME2025001', 'Karthik Nair',       2),
 ('ME2025002', 'Priya Deshmukh',     2),
 ('ME2025003', 'Arjun Reddy',        2),
 ('ME2025004', 'Meera Joshi',        2),
 ('ME2025005', 'Siddharth Banerjee', 2),
 ('IMT2025001', 'Neha Patil',        3),
 ('IMT2025002', 'Aditya Verma',      3),
 ('IMT2025003', 'Pooja Hegde',       3),
 ('IMT2025004', 'Rahul Menon',       3),
 ('IMT2025005', 'Divya Krishnan',    3),
 ('IMT2025006', 'Harsh Agarwal',     3),
 ('IMT2025007', 'Tanvi Shah',        3),
 ('IME2025001', 'Manish Pandey',     4),
 ('IME2025002', 'Kavya Srinivasan',  4),
 ('IME2025003', 'Nikhil Jain',       4),
 ('IME2025004', 'Ritika Bose',       4),
 ('IME2025005', 'Yash Chauhan',      4);

INSERT INTO employees (employee_code, full_name, email, password_hash, department, active) VALUES
 ('ACC001', 'Suresh Kumar',   'suresh.kumar@erp.local',   '$2a$10$vLM7JarihFCj.aGbiHYDh.a0sYniAxklNOHa9geIe0OIoSn3WfEEi', 'ACCOUNTS',  b'1'),
 ('ACC002', 'Lakshmi Narayan','lakshmi.narayan@erp.local','$2a$10$vLM7JarihFCj.aGbiHYDh.a0sYniAxklNOHa9geIe0OIoSn3WfEEi', 'ACCOUNTS',  b'1'),
 ('FAC001', 'Dr. Ramesh Iyer','ramesh.iyer@erp.local',    '$2a$10$D1BFOPEMmZPRoDT5jYwBFek2s8y/LxmU4MfgMumNRhKEzhN3mt0mC', 'ACADEMICS', b'1'),
 ('ADM001', 'Farah Khan',     'farah.khan@erp.local',     '$2a$10$D1BFOPEMmZPRoDT5jYwBFek2s8y/LxmU4MfgMumNRhKEzhN3mt0mC', 'ADMINISTRATION', b'1');

-- A few existing fee records so the screens are not empty on first launch
INSERT INTO fees (student_id, fee_category, description, amount, assignment_scope, created_by, created_at) VALUES
 (1,  'TUITION', 'Semester 1 Tuition Fee 2025-26', 125000.00, 'DOMAIN', 1, '2025-07-15 10:00:00'),
 (2,  'TUITION', 'Semester 1 Tuition Fee 2025-26', 125000.00, 'DOMAIN', 1, '2025-07-15 10:00:00'),
 (3,  'TUITION', 'Semester 1 Tuition Fee 2025-26', 125000.00, 'DOMAIN', 1, '2025-07-15 10:00:00'),
 (4,  'TUITION', 'Semester 1 Tuition Fee 2025-26', 125000.00, 'DOMAIN', 1, '2025-07-15 10:00:00'),
 (5,  'TUITION', 'Semester 1 Tuition Fee 2025-26', 125000.00, 'DOMAIN', 1, '2025-07-15 10:00:00'),
 (6,  'TUITION', 'Semester 1 Tuition Fee 2025-26', 125000.00, 'DOMAIN', 1, '2025-07-15 10:00:00'),
 (2,  'HOSTEL',  'Hostel Room Rent Semester 1 2025-26', 30000.00, 'INDIVIDUAL', 1, '2025-07-20 11:30:00'),
 (8,  'LIBRARY', 'Library Late Return Fine', 500.00, 'INDIVIDUAL', 2, '2025-09-02 15:45:00'),
 (12, 'EXAMINATION', 'Supplementary Exam Fee', 2000.00, 'INDIVIDUAL', 2, '2025-10-10 09:15:00');
