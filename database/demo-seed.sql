-- BC Manager DEMO DATA. All names and phone numbers are fictional.
-- !! Deletes every group, member, payment, winner and office entry. Run ONLY on the demo database. !!
-- Run AFTER the backend has started once (Flyway creates the tables, the bootstrap runner creates user 'demo').
-- Dates are relative to today, so the demo always looks current. Safe to re-run (it resets everything).

SET FOREIGN_KEY_CHECKS = 0;
DELETE FROM office_entries;
DELETE FROM winner_payouts;
DELETE FROM winners;
DELETE FROM notifications;
DELETE FROM message_log;
DELETE FROM campaign_members;
DELETE FROM campaigns;
DELETE FROM month_exports;
DELETE FROM payments;
DELETE FROM monthly_collections;
DELETE FROM members;
DELETE FROM bc_groups;
DELETE FROM audit_logs;
SET FOREIGN_KEY_CHECKS = 1;

-- Admins: 'demo' (created by the bootstrap runner) and 'partner'. Password for both: Demo@Portfolio2026
INSERT INTO admins (username, password_hash, full_name, role, enabled, must_change_password, failed_attempts, created_at, updated_at)
VALUES
 ('demo',    '$2a$12$MitxzCgwFobDJcxd3U/BSOMx0qLI1n9gaXBjxpS2gQvOqAdLMjoz6', 'Demo Admin',    'SUPER_ADMIN', TRUE, FALSE, 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)),
 ('partner', '$2a$12$MitxzCgwFobDJcxd3U/BSOMx0qLI1n9gaXBjxpS2gQvOqAdLMjoz6', 'Partner Admin', 'SUPER_ADMIN', TRUE, FALSE, 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))
ON DUPLICATE KEY UPDATE password_hash = VALUES(password_hash), enabled = TRUE, must_change_password = FALSE,
                        failed_attempts = 0, locked_until = NULL, updated_at = UTC_TIMESTAMP(6);
DELETE FROM refresh_tokens;

SET @admin1 = (SELECT id FROM admins WHERE username = 'demo');
SET @admin2 = (SELECT id FROM admins WHERE username = 'partner');
SET @m0 = CAST(DATE_FORMAT(CURDATE() - INTERVAL 3 MONTH, '%Y-%m-01') AS DATE);   -- first month of the running group

UPDATE settings SET setting_value = 'false', updated_at = UTC_TIMESTAMP(6) WHERE setting_key IN ('backup.auto.enabled', 'reminders.enabled');
UPDATE settings SET setting_value = 'BC Manager Demo', updated_at = UTC_TIMESTAMP(6) WHERE setting_key = 'organization.name';

-- Group 1: running, 12 seats x 5,000, month 4 of 12 (3 months locked and paid, current month part-paid)
INSERT INTO bc_groups (name, monthly_amount, seats, duration_months, start_month, bc_day, due_day, status, notes, version, created_at, updated_at)
VALUES ('Demo BC - 60K', 5000.00, 12, 12, @m0, 5, 10, 'ACTIVE', 'Fictional demo group', 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6));
SET @g1 = LAST_INSERT_ID();

-- Group 2: small group that has not started yet
INSERT INTO bc_groups (name, monthly_amount, seats, duration_months, start_month, bc_day, due_day, status, notes, version, created_at, updated_at)
VALUES ('Demo BC - 20K', 2000.00, 10, 10, DATE_FORMAT(CURDATE() + INTERVAL 1 MONTH, '%Y-%m-01'), 15, 20, 'ACTIVE', 'Fictional demo group', 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6));
SET @g2 = LAST_INSERT_ID();

-- 12 members for group 1, 10 for group 2 (fictional names, 90000000xx numbers)
INSERT INTO members (group_id, seat_no, name, phone, details, monthly_amount, joining_date, status, version, created_at, updated_at)
SELECT @g1, n.seat, ELT(n.seat, 'Aarav Sharma','Priya Nair','Rohan Mehta','Sneha Kulkarni','Vikram Singh','Anjali Desai',
                                'Karthik Reddy','Meera Iyer','Arjun Patil','Divya Joshi','Nikhil Rao','Kavya Menon'),
       CONCAT('90000000', LPAD(n.seat, 2, '0')), 'Demo member', 5000.00, @m0, 'ACTIVE', 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
FROM (SELECT 1 seat UNION SELECT 2 UNION SELECT 3 UNION SELECT 4 UNION SELECT 5 UNION SELECT 6 UNION SELECT 7
      UNION SELECT 8 UNION SELECT 9 UNION SELECT 10 UNION SELECT 11 UNION SELECT 12) n;

INSERT INTO members (group_id, seat_no, name, phone, details, monthly_amount, joining_date, status, version, created_at, updated_at)
SELECT @g2, n.seat, ELT(n.seat, 'Rahul Verma','Pooja Shetty','Sanjay Gupta','Neha Kapoor','Amit Bhat',
                                'Ritu Malhotra','Suresh Naik','Lakshmi Pillai','Varun Jain','Isha Banerjee'),
       CONCAT('90000001', LPAD(n.seat, 2, '0')), 'Demo member', 2000.00, CURDATE(), 'ACTIVE', 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
FROM (SELECT 1 seat UNION SELECT 2 UNION SELECT 3 UNION SELECT 4 UNION SELECT 5 UNION SELECT 6 UNION SELECT 7
      UNION SELECT 8 UNION SELECT 9 UNION SELECT 10) n;

-- Months 0..3 of group 1 (0..2 locked, 3 = current and open)
INSERT INTO monthly_collections (group_id, month_start, bc_date, due_date, status, locked_at, manually_unlocked, created_at, updated_at)
SELECT @g1, @m0 + INTERVAL k.k MONTH, @m0 + INTERVAL k.k MONTH + INTERVAL 4 DAY, @m0 + INTERVAL k.k MONTH + INTERVAL 9 DAY,
       IF(k.k < 3, 'LOCKED', 'OPEN'), IF(k.k < 3, UTC_TIMESTAMP(6), NULL), FALSE, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
FROM (SELECT 0 k UNION SELECT 1 UNION SELECT 2 UNION SELECT 3) k;

-- Payments: everything paid in locked months; in the current month seats 1-8 paid, 9-12 pending
INSERT INTO payments (collection_id, member_id, amount_due, amount_paid, status, paid_date, paid_to_admin_id, receipt_no, version, created_at, updated_at)
SELECT c.id, m.id, 5000.00,
       IF(c.status = 'LOCKED' OR m.seat_no <= 8, 5000.00, 0),
       IF(c.status = 'LOCKED' OR m.seat_no <= 8, 'PAID', 'PENDING'),
       IF(c.status = 'LOCKED' OR m.seat_no <= 8, c.bc_date + INTERVAL (m.seat_no MOD 4) DAY, NULL),
       IF(c.status = 'LOCKED' OR m.seat_no <= 8, IF(m.seat_no MOD 2 = 0, @admin1, @admin2), NULL),
       NULL, 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
FROM monthly_collections c JOIN members m ON m.group_id = c.group_id
WHERE c.group_id = @g1;
UPDATE payments SET receipt_no = CONCAT('RC-', YEAR(paid_date), '-', LPAD(id, 6, '0')) WHERE status = 'PAID' AND receipt_no IS NULL;

-- Winners for the three locked months (seats 3, 7, 10), paid out 3,000 less than the pot: office keeps the difference
INSERT INTO winners (group_id, collection_id, member_id, selected_by_admin_id, payout_amount, notes, created_at)
SELECT @g1, c.id, m.id, @admin1, 57000.00, 'Demo winner', UTC_TIMESTAMP(6)
FROM monthly_collections c
JOIN members m ON m.group_id = c.group_id AND m.seat_no = ELT(TIMESTAMPDIFF(MONTH, @m0, c.month_start) + 1, 3, 7, 10)
WHERE c.group_id = @g1 AND c.status = 'LOCKED';

INSERT INTO winner_payouts (winner_id, amount_paid, paid_on, paid_by_admin_id, notes, created_at, updated_at)
SELECT w.id, 57000.00, c.bc_date + INTERVAL 1 DAY, IF(MONTH(c.month_start) MOD 2 = 0, @admin1, @admin2), 'Demo payout', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
FROM winners w JOIN monthly_collections c ON c.id = w.collection_id;

INSERT INTO office_entries (entry_type, amount, entry_date, handled_by_admin_id, notes, created_at, updated_at)
VALUES ('EXPENSE', 1200.00, CURDATE() - INTERVAL 20 DAY, @admin1, 'Demo: office stationery', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6));
