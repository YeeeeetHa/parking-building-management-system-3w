USE [MainParkingDB];
GO
SET NOCOUNT ON;
SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
GO

-- =====================================================================
-- MainParkingDB Seed Data (32-Table Normalized Schema)
-- =====================================================================

-- =====================================================================
-- 0. CLEAN DAG RESET (Strict reverse-dependency order; no NOCHECK hacks)
-- =====================================================================
IF OBJECT_ID('dbo.payment', 'U') IS NOT NULL
    UPDATE dbo.payment SET exception_id = NULL, parent_payment_id = NULL
    WHERE exception_id IS NOT NULL OR parent_payment_id IS NOT NULL;
IF OBJECT_ID('dbo.operational_exception', 'U') IS NOT NULL
    UPDATE dbo.operational_exception SET payment_id = NULL WHERE payment_id IS NOT NULL;
IF OBJECT_ID('dbo.booking', 'U') IS NOT NULL
    UPDATE dbo.booking SET rescheduled_from_id = NULL WHERE rescheduled_from_id IS NOT NULL;
IF OBJECT_ID('dbo.pricing_rule', 'U') IS NOT NULL
    UPDATE dbo.pricing_rule SET replaces_rule_id = NULL WHERE replaces_rule_id IS NOT NULL;
GO

IF EXISTS (SELECT 1 FROM dbo.system_notification) BEGIN DELETE FROM dbo.system_notification; DBCC CHECKIDENT ('dbo.system_notification', RESEED, 0); END
DELETE FROM dbo.system_config;
IF EXISTS (SELECT 1 FROM dbo.audit_log) BEGIN DELETE FROM dbo.audit_log; DBCC CHECKIDENT ('dbo.audit_log', RESEED, 0); END
IF EXISTS (SELECT 1 FROM dbo.blacklist_entry) BEGIN DELETE FROM dbo.blacklist_entry; DBCC CHECKIDENT ('dbo.blacklist_entry', RESEED, 0); END
IF EXISTS (SELECT 1 FROM dbo.case_attachment) BEGIN DELETE FROM dbo.case_attachment; DBCC CHECKIDENT ('dbo.case_attachment', RESEED, 0); END
IF EXISTS (SELECT 1 FROM dbo.support_case) BEGIN DELETE FROM dbo.support_case; DBCC CHECKIDENT ('dbo.support_case', RESEED, 0); END
IF EXISTS (SELECT 1 FROM dbo.payment_status_log) BEGIN DELETE FROM dbo.payment_status_log; DBCC CHECKIDENT ('dbo.payment_status_log', RESEED, 0); END
IF EXISTS (SELECT 1 FROM dbo.payment) BEGIN DELETE FROM dbo.payment; DBCC CHECKIDENT ('dbo.payment', RESEED, 0); END
IF EXISTS (SELECT 1 FROM dbo.operational_exception) BEGIN DELETE FROM dbo.operational_exception; DBCC CHECKIDENT ('dbo.operational_exception', RESEED, 0); END
IF EXISTS (SELECT 1 FROM dbo.overstay_debt) BEGIN DELETE FROM dbo.overstay_debt; DBCC CHECKIDENT ('dbo.overstay_debt', RESEED, 0); END
IF EXISTS (SELECT 1 FROM dbo.parking_log) BEGIN DELETE FROM dbo.parking_log; DBCC CHECKIDENT ('dbo.parking_log', RESEED, 0); END
IF EXISTS (SELECT 1 FROM dbo.qr_card_session) BEGIN DELETE FROM dbo.qr_card_session; DBCC CHECKIDENT ('dbo.qr_card_session', RESEED, 0); END
IF EXISTS (SELECT 1 FROM dbo.qr_card) BEGIN DELETE FROM dbo.qr_card; DBCC CHECKIDENT ('dbo.qr_card', RESEED, 0); END
IF EXISTS (SELECT 1 FROM dbo.ticket) BEGIN DELETE FROM dbo.ticket; DBCC CHECKIDENT ('dbo.ticket', RESEED, 0); END
IF EXISTS (SELECT 1 FROM dbo.monthly_pass_renewal) BEGIN DELETE FROM dbo.monthly_pass_renewal; DBCC CHECKIDENT ('dbo.monthly_pass_renewal', RESEED, 0); END
IF EXISTS (SELECT 1 FROM dbo.monthly_pass) BEGIN DELETE FROM dbo.monthly_pass; DBCC CHECKIDENT ('dbo.monthly_pass', RESEED, 0); END
IF EXISTS (SELECT 1 FROM dbo.monthly_pass_plan) BEGIN DELETE FROM dbo.monthly_pass_plan; DBCC CHECKIDENT ('dbo.monthly_pass_plan', RESEED, 0); END
IF EXISTS (SELECT 1 FROM dbo.booking) BEGIN DELETE FROM dbo.booking; DBCC CHECKIDENT ('dbo.booking', RESEED, 0); END
IF EXISTS (SELECT 1 FROM dbo.slot_hold) BEGIN DELETE FROM dbo.slot_hold; DBCC CHECKIDENT ('dbo.slot_hold', RESEED, 0); END
IF EXISTS (SELECT 1 FROM dbo.staff_assignment) BEGIN DELETE FROM dbo.staff_assignment; DBCC CHECKIDENT ('dbo.staff_assignment', RESEED, 0); END
IF EXISTS (SELECT 1 FROM dbo.shift_template) BEGIN DELETE FROM dbo.shift_template; DBCC CHECKIDENT ('dbo.shift_template', RESEED, 0); END
IF EXISTS (SELECT 1 FROM dbo.vehicle_ownership_history) BEGIN DELETE FROM dbo.vehicle_ownership_history; DBCC CHECKIDENT ('dbo.vehicle_ownership_history', RESEED, 0); END
IF EXISTS (SELECT 1 FROM dbo.vehicle) BEGIN DELETE FROM dbo.vehicle; DBCC CHECKIDENT ('dbo.vehicle', RESEED, 0); END
IF EXISTS (SELECT 1 FROM dbo.customer) BEGIN DELETE FROM dbo.customer; DBCC CHECKIDENT ('dbo.customer', RESEED, 0); END
IF EXISTS (SELECT 1 FROM dbo.parking_slot) BEGIN DELETE FROM dbo.parking_slot; DBCC CHECKIDENT ('dbo.parking_slot', RESEED, 0); END
IF EXISTS (SELECT 1 FROM dbo.parking_area) BEGIN DELETE FROM dbo.parking_area; DBCC CHECKIDENT ('dbo.parking_area', RESEED, 0); END
IF EXISTS (SELECT 1 FROM dbo.floor) BEGIN DELETE FROM dbo.floor; DBCC CHECKIDENT ('dbo.floor', RESEED, 0); END
IF EXISTS (SELECT 1 FROM dbo.building) BEGIN DELETE FROM dbo.building; DBCC CHECKIDENT ('dbo.building', RESEED, 0); END
IF EXISTS (SELECT 1 FROM dbo.pricing_rule) BEGIN DELETE FROM dbo.pricing_rule; DBCC CHECKIDENT ('dbo.pricing_rule', RESEED, 0); END
IF EXISTS (SELECT 1 FROM dbo.payment_method) BEGIN DELETE FROM dbo.payment_method; DBCC CHECKIDENT ('dbo.payment_method', RESEED, 0); END
IF EXISTS (SELECT 1 FROM dbo.vehicle_type) BEGIN DELETE FROM dbo.vehicle_type; DBCC CHECKIDENT ('dbo.vehicle_type', RESEED, 0); END
IF EXISTS (SELECT 1 FROM dbo.staff) BEGIN DELETE FROM dbo.staff; DBCC CHECKIDENT ('dbo.staff', RESEED, 0); END
GO

-- =====================================================================
-- 1. Staff (16 accounts: Admin -> Manager -> Staff)
-- =====================================================================
SET IDENTITY_INSERT dbo.staff ON;
INSERT INTO dbo.staff (staff_id, name, phone, email, role, created_at, status, password_hash) VALUES
    (1, N'Nguyen Van An', '0995822412', 'baondq47@gmail.com', 'ADMIN', CAST('2025-01-12 08:00:00' AS DATETIME2(0)), 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (8, N'Pham An Khang', '0900000002', 'phamankhangcm@gmail.com', 'ADMIN', CAST('2026-07-14 10:07:35.320' AS DATETIME2(0)), 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (9, N'Bao Nguyen', '0900000003', 'quocbaophulong@gmail.com', 'ADMIN', CAST('2026-07-14 10:09:20.453' AS DATETIME2(0)), 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (10, N'Pham Tung Duong', '0900000004', 'dphamtung123@gmail.com', 'ADMIN', CAST('2026-07-16 07:00:00.425' AS DATETIME2(0)), 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (2, N'Tran Thi Binh', '0924942603', 'tranthib@email.com', 'MANAGER', CAST('2025-01-19 08:00:00' AS DATETIME2(0)), 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (4, N'Pham Thi Dung', '0946913810', 'phamthid@email.com', 'MANAGER', CAST('2025-02-02 08:00:00' AS DATETIME2(0)), 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (3, N'Le Van Cuong', '0913356886', 'levanc@email.com', 'STAFF', CAST('2025-01-26 08:00:00' AS DATETIME2(0)), 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (5, N'Hoang Van Em', '0942868828', 'hoangvane@email.com', 'STAFF', CAST('2025-02-09 08:00:00' AS DATETIME2(0)), 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (6, N'Do Thi Phuong', '0912345678', 'dothif@email.com', 'STAFF', CAST('2025-03-01 08:00:00' AS DATETIME2(0)), 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (7, N'Bui Van Giang', '0987654321', 'buivang@email.com', 'STAFF', CAST('2025-04-15 08:00:00' AS DATETIME2(0)), 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (11, N'Vo Minh Tam', '0912456789', 'vominhtam@email.com', 'STAFF', CAST('2026-07-20 08:00:00' AS DATETIME2(0)), 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (12, N'Tran Van Bao', '0911222333', 'bruhfunnty@gmail.com', 'STAFF', CAST('2026-07-21 08:00:00' AS DATETIME2(0)), 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (13, N'Le Thi Ngoc', '0911222334', 'lethingoc@email.com', 'STAFF', CAST('2026-07-22 08:00:00' AS DATETIME2(0)), 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (14, N'Pham Van Hoa', '0911222335', 'phamvanhoa@email.com', 'STAFF', CAST('2026-07-23 08:00:00' AS DATETIME2(0)), 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (15, N'Nguyen Thi Mai', '0911222336', 'nguyenthimai@email.com', 'STAFF', CAST('2026-07-24 08:00:00' AS DATETIME2(0)), 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (16, N'Do Van Phat', '0911222337', 'dovanphat@email.com', 'STAFF', CAST('2026-07-25 08:00:00' AS DATETIME2(0)), 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=');
SET IDENTITY_INSERT dbo.staff OFF;
GO

-- =====================================================================
-- 2. Fixed QR Cards for Walk-In Customers (5 cards)
-- =====================================================================
INSERT INTO dbo.qr_card (card_code, qr_token, status) VALUES
    ('WALKIN-001', 'walkin-card-001-fixed-token-2026', 'AVAILABLE'),
    ('WALKIN-002', 'walkin-card-002-fixed-token-2026', 'AVAILABLE'),
    ('WALKIN-003', 'walkin-card-003-fixed-token-2026', 'AVAILABLE'),
    ('WALKIN-004', 'walkin-card-004-fixed-token-2026', 'AVAILABLE'),
    ('WALKIN-005', 'walkin-card-005-fixed-token-2026', 'AVAILABLE');
GO

-- =====================================================================
-- 3. System Configuration (35 keys)
-- =====================================================================
INSERT INTO dbo.system_config (config_key, config_value) VALUES
    ('CAPACITY_THRESHOLD', N'80'),
    ('CURRENCY_SYMBOL', N'VND'),
    ('GRACE_PERIOD_MINUTES', N'15'),
    ('BILLING_ROUNDING_MINUTES', N'60'),
    ('REFUND_FULL_REFUND_HOURS', N'24'),
    ('REFUND_FULL_PERCENT', N'100'),
    ('REFUND_PARTIAL_PERCENT', N'75'),
    ('MAX_OVERDUE_DAYS', N'7'),
    ('OVERSTAY_PAYMENT_DEADLINE_DAYS', N'7'),
    ('MAX_OVERNIGHT_CHARGE', N'100000'),
    ('MAINTENANCE_MODE', N'FALSE'),
    ('MAX_ACTIVE_BOOKINGS_PER_USER', N'5'),
    ('NO_SHOW_LIMIT', N'3'),
    ('NO_SHOW_WINDOW_DAYS', N'30'),
    ('CAPTCHA_ENABLED', N'true'),
    ('RATE_LIMIT_IP_MAX', N'60'),
    ('RATE_LIMIT_CUSTOMER_MAX', N'20'),
    ('LOGIN_MAX_FAILED_ATTEMPTS', N'5'),
    ('LOGIN_LOCKOUT_MINUTES', N'10'),
    ('RATE_LIMIT_LOGIN_IP_MAX', N'10'),
    ('RATE_LIMIT_LOGIN_IP_WINDOW_SECONDS', N'60'),
    ('FEEDBACK_ATTACHMENT_MAX_SIZE_MB', N'10'),
    ('FEEDBACK_ATTACHMENT_MAX_COUNT', N'5'),
    ('BOOKING_LEAD_MINUTES', N'15'),
    ('BOOKING_UI_BUFFER_MINUTES', N'5'),
    ('BOOKING_TURNAROUND_BUFFER_MINUTES', N'5'),
    ('AUTO_PICK_SLOT_COUNT', N'5'),
    ('OVERDUE_FEE_PER_HOUR', N'50000'),
    ('MIN_PARKING_FEE', N'0'),
    ('EARLY_CHECK_IN_MINUTES', N'45'),
    ('GUEST_USE_LINK_TTL_MINUTES', N'1440'),
    ('PUBLIC_SITE_BASE_URL', N'http://localhost:5173'),
    ('FACE_CAPTURE_ENABLED', N'true'),
    ('FACE_CAPTURE_REQUIRED', N'true'),
    ('FACE_IMAGE_RETENTION_DAYS', N'30');
GO

-- =====================================================================
-- 4. Vehicle Types (3 types)
-- =====================================================================
SET IDENTITY_INSERT dbo.vehicle_type ON;
INSERT INTO dbo.vehicle_type (vehicle_type_id, type_name, description, is_active, created_at) VALUES
    (1, N'Motorbike', N'Standard two-wheel motorbike/scooter', 1, '2026-07-01 07:00:00'),
    (2, N'Sedan',     N'Standard 4-seat or 5-seat sedan car',  1, '2026-07-01 07:00:00'),
    (3, N'SUV',       N'SUV or large vehicle',                 1, CAST(SYSDATETIME() AS DATETIME2(0)));
SET IDENTITY_INSERT dbo.vehicle_type OFF;
GO

-- =====================================================================
-- 5. Pricing Rules (3 active rules in whole-unit VND)
-- =====================================================================
SET IDENTITY_INSERT dbo.pricing_rule ON;
INSERT INTO dbo.pricing_rule (rule_id, vehicle_type_id, first_hour_price, next_hour_price, max_daily_price, rounding_minutes, effective_from, effective_to, revision_no, is_active) VALUES
    (1, 1, 14000, 13000, 30000, 60, '2026-01-01', '2099-12-31', 1, 1),
    (2, 2, 16000, 15000, 50000, 60, '2026-01-01', '2099-12-31', 1, 1),
    (3, 3, 17000, 16000, 60000, 60, '2026-01-01', '2099-12-31', 1, 1);
SET IDENTITY_INSERT dbo.pricing_rule OFF;
GO

-- =====================================================================
-- 6. Payment Methods (2 methods)
-- =====================================================================
SET IDENTITY_INSERT dbo.payment_method ON;
INSERT INTO dbo.payment_method (payment_method_id, method_name, is_active) VALUES
    (1, 'Cash',  1),
    (2, 'VNPay', 1);
SET IDENTITY_INSERT dbo.payment_method OFF;
GO

-- =====================================================================
-- 7. Facility Topology (2 Buildings, 8 Floors, 11 Areas, 804 Slots)
-- =====================================================================
SET IDENTITY_INSERT dbo.building ON;
INSERT INTO dbo.building (building_id, code, name, address, status, created_at) VALUES
    (1, 'B01', N'Parking Building 1', N'123 Central Boulevard, District 1, HCMC',       'ACTIVE', '2026-06-01 08:00:00'),
    (2, 'B02', N'Parking Building 2', N'456 Nguyen Van Linh Boulevard, District 7, HCMC','ACTIVE', '2026-07-01 08:00:00');
SET IDENTITY_INSERT dbo.building OFF;
GO

SET IDENTITY_INSERT dbo.floor ON;
INSERT INTO dbo.floor (floor_id, building_id, floor_code, name, description, status, created_at) VALUES
    (1, 1, 'FL-1',  N'Ground Floor',      N'Main entrance and motorbike parking',       'ACTIVE', '2026-06-01 08:15:00'),
    (2, 1, 'FL-2',  N'Second Floor',      N'Sedan and compact car parking',             'ACTIVE', '2026-06-05 09:00:00'),
    (3, 1, 'FL-3',  N'Third Floor',       N'SUV and heavy vehicle parking',             'ACTIVE', '2026-06-15 10:00:00'),
    (8, 1, 'FL-4',  N'Fourth Floor',      N'Hybrid mixed parking floor (zone H1)',      'ACTIVE', '2026-06-25 11:00:00'),
    (4, 2, 'FL2-1', N'Motorbike Floor 1', N'Building 2 motorbike parking (zone D1)',    'ACTIVE', '2026-07-01 08:15:00'),
    (5, 2, 'FL2-2', N'Motorbike Floor 2', N'Building 2 motorbike parking (zone D2)',    'ACTIVE', '2026-07-05 09:00:00'),
    (6, 2, 'FL2-3', N'Sedan Floor',       N'Building 2 sedan parking (zones E1, E2)',   'ACTIVE', '2026-07-10 10:00:00'),
    (7, 2, 'FL2-4', N'SUV Floor',         N'Building 2 SUV parking (zone F1)',          'ACTIVE', '2026-07-15 11:00:00');
SET IDENTITY_INSERT dbo.floor OFF;
GO

SET IDENTITY_INSERT dbo.parking_area ON;
INSERT INTO dbo.parking_area (area_id, floor_id, vehicle_type_id, area_code, description, map_layout, status, created_at) VALUES
    ( 1, 1, 1,    'A1', N'Area A1 - Motorbikes',            'MOTORBIKE_COMPACT', 'ACTIVE', '2026-06-01 08:30:00'),
    ( 2, 1, 1,    'A2', N'Area A2 - Motorbikes',            'MOTORBIKE_COMPACT', 'ACTIVE', '2026-06-01 08:30:00'),
    ( 3, 2, 2,    'B1', N'Area B1 - Sedans',                'STANDARD_CAR',      'ACTIVE', '2026-06-05 09:15:00'),
    ( 4, 2, 2,    'B2', N'Area B2 - Sedans',                'STANDARD_CAR',      'ACTIVE', '2026-06-05 09:15:00'),
    ( 5, 3, 3,    'C1', N'Area C1 - SUVs/Trucks',           'LARGE_SUV_TRUCK',   'ACTIVE', '2026-06-15 10:15:00'),
    (11, 8, NULL, 'H1', N'Area H1 - Hybrid Parking (B1)',   'STANDARD_CAR',      'ACTIVE', '2026-06-25 11:15:00'),
    ( 6, 4, 1,    'D1', N'Area D1 - Motorbikes (B2)',       'MOTORBIKE_COMPACT', 'ACTIVE', '2026-07-01 08:30:00'),
    ( 7, 5, 1,    'D2', N'Area D2 - Motorbikes (B2)',       'MOTORBIKE_COMPACT', 'ACTIVE', '2026-07-05 09:15:00'),
    ( 8, 6, 2,    'E1', N'Area E1 - Sedans (B2)',           'STANDARD_CAR',      'ACTIVE', '2026-07-10 10:15:00'),
    ( 9, 6, 2,    'E2', N'Area E2 - Sedans (B2)',           'STANDARD_CAR',      'ACTIVE', '2026-07-10 10:15:00'),
    (10, 7, 3,    'F1', N'Area F1 - SUVs/Trucks (B2)',      'LARGE_SUV_TRUCK',   'ACTIVE', '2026-07-15 11:15:00');
SET IDENTITY_INSERT dbo.parking_area OFF;
GO

-- 804 Parking Slots (IDs 1..804 generated cleanly via recursive CTE)
SET IDENTITY_INSERT dbo.parking_slot ON;
;WITH Nums(n) AS (
    SELECT 1
    UNION ALL
    SELECT n + 1 FROM Nums WHERE n < 96
)
INSERT INTO dbo.parking_slot (slot_id, area_id, vehicle_type_id, slot_code, status, created_at)
SELECT
    z.base_id + n.n,
    z.area_id,
    CASE WHEN z.area_id = 11 THEN CASE WHEN n.n <= 30 THEN CAST(2 AS TINYINT) ELSE CAST(3 AS TINYINT) END ELSE NULL END,
    z.area_code + '-' + RIGHT('000' + CAST(n.n AS VARCHAR(3)), 3),
    CASE WHEN (z.base_id + n.n) IN (372, 744) THEN 'MAINTENANCE' ELSE 'EMPTY' END,
    z.created_at
FROM (VALUES
    ( 1, 'A1', 96,   0, CAST('2026-06-01 08:45:00' AS DATETIME2(0))),
    ( 2, 'A2', 96,  96, CAST('2026-06-01 08:45:00' AS DATETIME2(0))),
    ( 3, 'B1', 60, 192, CAST('2026-06-05 09:30:00' AS DATETIME2(0))),
    ( 4, 'B2', 60, 252, CAST('2026-06-05 09:30:00' AS DATETIME2(0))),
    ( 5, 'C1', 60, 312, CAST('2026-06-15 10:30:00' AS DATETIME2(0))),
    ( 6, 'D1', 96, 372, CAST('2026-07-01 08:45:00' AS DATETIME2(0))),
    ( 7, 'D2', 96, 468, CAST('2026-07-05 09:30:00' AS DATETIME2(0))),
    ( 8, 'E1', 60, 564, CAST('2026-07-10 10:30:00' AS DATETIME2(0))),
    ( 9, 'E2', 60, 624, CAST('2026-07-10 10:30:00' AS DATETIME2(0))),
    (10, 'F1', 60, 684, CAST('2026-07-15 11:30:00' AS DATETIME2(0))),
    (11, 'H1', 60, 744, CAST('2026-06-25 11:30:00' AS DATETIME2(0)))
) AS z(area_id, area_code, cnt, base_id, created_at)
JOIN Nums n ON n.n <= z.cnt
OPTION (MAXRECURSION 100);
SET IDENTITY_INSERT dbo.parking_slot OFF;
GO

-- =====================================================================
-- 8. Shift Templates & Staff Assignments (Exclusive floor_id scope)
-- =====================================================================
SET IDENTITY_INSERT dbo.shift_template ON;
INSERT INTO dbo.shift_template (shift_template_id, name, start_time, end_time, sort_order, is_active, created_at, updated_at) VALUES
    (1, N'Morning',   '06:00:00', '14:00:00', 1, 1, '2026-08-21 09:00:00', '2026-08-21 09:00:00'),
    (2, N'Afternoon', '14:00:00', '22:00:00', 2, 1, '2026-08-21 09:00:00', '2026-08-21 09:00:00'),
    (3, N'Night',     '22:00:00', '06:00:00', 3, 1, '2026-08-21 09:00:00', '2026-08-21 09:00:00');
SET IDENTITY_INSERT dbo.shift_template OFF;
GO

SET IDENTITY_INSERT dbo.staff_assignment ON;
INSERT INTO dbo.staff_assignment
    (assignment_id, staff_id, assigned_by_staff_id, building_id, floor_id, area_id,
     shift_template_id, duty_type, start_at, end_at, status, note, created_at, updated_at)
SELECT
    src.assignment_id, src.staff_id, src.assigned_by_staff_id,
    NULL, src.floor_id, NULL, src.shift_template_id, 'BOTH',
    CAST(src.start_at AS DATETIME2(0)), CAST(src.end_at AS DATETIME2(0)),
    CASE
        WHEN src.end_at <= SYSDATETIME() THEN 'COMPLETED'
        WHEN src.start_at <= SYSDATETIME() AND src.end_at > SYSDATETIME() THEN 'ACTIVE'
        ELSE 'SCHEDULED'
    END,
    src.note, CAST(src.created_at AS DATETIME2(0)), CAST(src.updated_at AS DATETIME2(0))
FROM (VALUES
    ( 1,  3, 2, 1, 1, CAST('2026-08-24 06:00:00' AS DATETIME2(0)), CAST('2026-08-24 14:00:00' AS DATETIME2(0)), N'Morning — B01 Ground Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    ( 2,  5, 2, 2, 1, CAST('2026-08-24 06:00:00' AS DATETIME2(0)), CAST('2026-08-24 14:00:00' AS DATETIME2(0)), N'Morning — B01 Second Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    ( 3,  6, 2, 3, 1, CAST('2026-08-24 06:00:00' AS DATETIME2(0)), CAST('2026-08-24 14:00:00' AS DATETIME2(0)), N'Morning — B01 Third Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    ( 4,  7, 2, 4, 1, CAST('2026-08-24 06:00:00' AS DATETIME2(0)), CAST('2026-08-24 14:00:00' AS DATETIME2(0)), N'Morning — B02 Motorbike 1', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    ( 5, 11, 2, 6, 1, CAST('2026-08-24 06:00:00' AS DATETIME2(0)), CAST('2026-08-24 14:00:00' AS DATETIME2(0)), N'Morning — B02 Sedan Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    ( 6, 12, 2, 1, 2, CAST('2026-08-24 14:00:00' AS DATETIME2(0)), CAST('2026-08-24 22:00:00' AS DATETIME2(0)), N'Afternoon — B01 Ground Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    ( 7, 13, 2, 2, 2, CAST('2026-08-24 14:00:00' AS DATETIME2(0)), CAST('2026-08-24 22:00:00' AS DATETIME2(0)), N'Afternoon — B01 Second Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    ( 8, 14, 2, 8, 2, CAST('2026-08-24 14:00:00' AS DATETIME2(0)), CAST('2026-08-24 22:00:00' AS DATETIME2(0)), N'Afternoon — B01 Fourth Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    ( 9, 15, 2, 5, 2, CAST('2026-08-24 14:00:00' AS DATETIME2(0)), CAST('2026-08-24 22:00:00' AS DATETIME2(0)), N'Afternoon — B02 Motorbike 2', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (10, 16, 2, 7, 2, CAST('2026-08-24 14:00:00' AS DATETIME2(0)), CAST('2026-08-24 22:00:00' AS DATETIME2(0)), N'Afternoon — B02 SUV Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (11,  3, 2, 1, 3, CAST('2026-08-24 22:00:00' AS DATETIME2(0)), CAST('2026-08-25 06:00:00' AS DATETIME2(0)), N'Night — B01 Ground Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (12,  5, 2, 4, 3, CAST('2026-08-24 22:00:00' AS DATETIME2(0)), CAST('2026-08-25 06:00:00' AS DATETIME2(0)), N'Night — B02 Motorbike 1', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (13,  3, 2, 1, 1, CAST('2026-08-25 06:00:00' AS DATETIME2(0)), CAST('2026-08-25 14:00:00' AS DATETIME2(0)), N'Morning — B01 Ground Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (14,  5, 2, 2, 1, CAST('2026-08-25 06:00:00' AS DATETIME2(0)), CAST('2026-08-25 14:00:00' AS DATETIME2(0)), N'Morning — B01 Second Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (15,  6, 2, 3, 1, CAST('2026-08-25 06:00:00' AS DATETIME2(0)), CAST('2026-08-25 14:00:00' AS DATETIME2(0)), N'Morning — B01 Third Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (16,  7, 2, 4, 1, CAST('2026-08-25 06:00:00' AS DATETIME2(0)), CAST('2026-08-25 14:00:00' AS DATETIME2(0)), N'Morning — B02 Motorbike 1', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (17, 11, 2, 6, 1, CAST('2026-08-25 06:00:00' AS DATETIME2(0)), CAST('2026-08-25 14:00:00' AS DATETIME2(0)), N'Morning — B02 Sedan Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (18, 12, 2, 1, 2, CAST('2026-08-25 14:00:00' AS DATETIME2(0)), CAST('2026-08-25 22:00:00' AS DATETIME2(0)), N'Afternoon — B01 Ground Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (19, 13, 2, 2, 2, CAST('2026-08-25 14:00:00' AS DATETIME2(0)), CAST('2026-08-25 22:00:00' AS DATETIME2(0)), N'Afternoon — B01 Second Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (20, 14, 2, 8, 2, CAST('2026-08-25 14:00:00' AS DATETIME2(0)), CAST('2026-08-25 22:00:00' AS DATETIME2(0)), N'Afternoon — B01 Fourth Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (21, 15, 2, 5, 2, CAST('2026-08-25 14:00:00' AS DATETIME2(0)), CAST('2026-08-25 22:00:00' AS DATETIME2(0)), N'Afternoon — B02 Motorbike 2', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (22, 16, 2, 7, 2, CAST('2026-08-25 14:00:00' AS DATETIME2(0)), CAST('2026-08-25 22:00:00' AS DATETIME2(0)), N'Afternoon — B02 SUV Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (23,  6, 2, 1, 3, CAST('2026-08-25 22:00:00' AS DATETIME2(0)), CAST('2026-08-26 06:00:00' AS DATETIME2(0)), N'Night — B01 Ground Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (24,  7, 2, 4, 3, CAST('2026-08-25 22:00:00' AS DATETIME2(0)), CAST('2026-08-26 06:00:00' AS DATETIME2(0)), N'Night — B02 Motorbike 1', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (25,  3, 2, 1, 1, CAST('2026-08-26 06:00:00' AS DATETIME2(0)), CAST('2026-08-26 14:00:00' AS DATETIME2(0)), N'Morning — B01 Ground Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (26,  5, 2, 2, 1, CAST('2026-08-26 06:00:00' AS DATETIME2(0)), CAST('2026-08-26 14:00:00' AS DATETIME2(0)), N'Morning — B01 Second Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (27,  6, 2, 3, 1, CAST('2026-08-26 06:00:00' AS DATETIME2(0)), CAST('2026-08-26 14:00:00' AS DATETIME2(0)), N'Morning — B01 Third Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (28,  7, 2, 4, 1, CAST('2026-08-26 06:00:00' AS DATETIME2(0)), CAST('2026-08-26 14:00:00' AS DATETIME2(0)), N'Morning — B02 Motorbike 1', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (29, 11, 2, 6, 1, CAST('2026-08-26 06:00:00' AS DATETIME2(0)), CAST('2026-08-26 14:00:00' AS DATETIME2(0)), N'Morning — B02 Sedan Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (30, 12, 2, 1, 2, CAST('2026-08-26 14:00:00' AS DATETIME2(0)), CAST('2026-08-26 22:00:00' AS DATETIME2(0)), N'Afternoon — B01 Ground Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (31, 13, 2, 2, 2, CAST('2026-08-26 14:00:00' AS DATETIME2(0)), CAST('2026-08-26 22:00:00' AS DATETIME2(0)), N'Afternoon — B01 Second Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (32, 14, 2, 8, 2, CAST('2026-08-26 14:00:00' AS DATETIME2(0)), CAST('2026-08-26 22:00:00' AS DATETIME2(0)), N'Afternoon — B01 Fourth Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (33, 15, 2, 5, 2, CAST('2026-08-26 14:00:00' AS DATETIME2(0)), CAST('2026-08-26 22:00:00' AS DATETIME2(0)), N'Afternoon — B02 Motorbike 2', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (34, 16, 2, 7, 2, CAST('2026-08-26 14:00:00' AS DATETIME2(0)), CAST('2026-08-26 22:00:00' AS DATETIME2(0)), N'Afternoon — B02 SUV Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (35,  3, 2, 1, 3, CAST('2026-08-26 22:00:00' AS DATETIME2(0)), CAST('2026-08-27 06:00:00' AS DATETIME2(0)), N'Night — B01 Ground Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (36,  5, 2, 4, 3, CAST('2026-08-26 22:00:00' AS DATETIME2(0)), CAST('2026-08-27 06:00:00' AS DATETIME2(0)), N'Night — B02 Motorbike 1', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (37,  3, 2, 1, 1, CAST('2026-08-27 06:00:00' AS DATETIME2(0)), CAST('2026-08-27 14:00:00' AS DATETIME2(0)), N'Morning — B01 Ground Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (38,  5, 2, 2, 1, CAST('2026-08-27 06:00:00' AS DATETIME2(0)), CAST('2026-08-27 14:00:00' AS DATETIME2(0)), N'Morning — B01 Second Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (39,  6, 2, 3, 1, CAST('2026-08-27 06:00:00' AS DATETIME2(0)), CAST('2026-08-27 14:00:00' AS DATETIME2(0)), N'Morning — B01 Third Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (40,  7, 2, 4, 1, CAST('2026-08-27 06:00:00' AS DATETIME2(0)), CAST('2026-08-27 14:00:00' AS DATETIME2(0)), N'Morning — B02 Motorbike 1', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (41, 11, 2, 6, 1, CAST('2026-08-27 06:00:00' AS DATETIME2(0)), CAST('2026-08-27 14:00:00' AS DATETIME2(0)), N'Morning — B02 Sedan Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (42, 12, 2, 1, 2, CAST('2026-08-27 14:00:00' AS DATETIME2(0)), CAST('2026-08-27 22:00:00' AS DATETIME2(0)), N'Afternoon — B01 Ground Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (43, 13, 2, 2, 2, CAST('2026-08-27 14:00:00' AS DATETIME2(0)), CAST('2026-08-27 22:00:00' AS DATETIME2(0)), N'Afternoon — B01 Second Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (44, 14, 2, 8, 2, CAST('2026-08-27 14:00:00' AS DATETIME2(0)), CAST('2026-08-27 22:00:00' AS DATETIME2(0)), N'Afternoon — B01 Fourth Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (45, 15, 2, 5, 2, CAST('2026-08-27 14:00:00' AS DATETIME2(0)), CAST('2026-08-27 22:00:00' AS DATETIME2(0)), N'Afternoon — B02 Motorbike 2', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (46, 16, 2, 7, 2, CAST('2026-08-27 14:00:00' AS DATETIME2(0)), CAST('2026-08-27 22:00:00' AS DATETIME2(0)), N'Afternoon — B02 SUV Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (47,  6, 2, 1, 3, CAST('2026-08-27 22:00:00' AS DATETIME2(0)), CAST('2026-08-28 06:00:00' AS DATETIME2(0)), N'Night — B01 Ground Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (48,  7, 2, 4, 3, CAST('2026-08-27 22:00:00' AS DATETIME2(0)), CAST('2026-08-28 06:00:00' AS DATETIME2(0)), N'Night — B02 Motorbike 1', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (49,  3, 2, 1, 1, CAST('2026-08-28 06:00:00' AS DATETIME2(0)), CAST('2026-08-28 14:00:00' AS DATETIME2(0)), N'Morning — B01 Ground Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (50,  5, 2, 2, 1, CAST('2026-08-28 06:00:00' AS DATETIME2(0)), CAST('2026-08-28 14:00:00' AS DATETIME2(0)), N'Morning — B01 Second Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (51,  6, 2, 3, 1, CAST('2026-08-28 06:00:00' AS DATETIME2(0)), CAST('2026-08-28 14:00:00' AS DATETIME2(0)), N'Morning — B01 Third Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (52,  7, 2, 4, 1, CAST('2026-08-28 06:00:00' AS DATETIME2(0)), CAST('2026-08-28 14:00:00' AS DATETIME2(0)), N'Morning — B02 Motorbike 1', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (53, 11, 2, 6, 1, CAST('2026-08-28 06:00:00' AS DATETIME2(0)), CAST('2026-08-28 14:00:00' AS DATETIME2(0)), N'Morning — B02 Sedan Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (54, 12, 2, 1, 2, CAST('2026-08-28 14:00:00' AS DATETIME2(0)), CAST('2026-08-28 22:00:00' AS DATETIME2(0)), N'Afternoon — B01 Ground Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (55, 13, 2, 2, 2, CAST('2026-08-28 14:00:00' AS DATETIME2(0)), CAST('2026-08-28 22:00:00' AS DATETIME2(0)), N'Afternoon — B01 Second Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (56, 14, 2, 8, 2, CAST('2026-08-28 14:00:00' AS DATETIME2(0)), CAST('2026-08-28 22:00:00' AS DATETIME2(0)), N'Afternoon — B01 Fourth Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (57, 15, 2, 5, 2, CAST('2026-08-28 14:00:00' AS DATETIME2(0)), CAST('2026-08-28 22:00:00' AS DATETIME2(0)), N'Afternoon — B02 Motorbike 2', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (58, 16, 2, 7, 2, CAST('2026-08-28 14:00:00' AS DATETIME2(0)), CAST('2026-08-28 22:00:00' AS DATETIME2(0)), N'Afternoon — B02 SUV Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (59,  3, 2, 1, 3, CAST('2026-08-28 22:00:00' AS DATETIME2(0)), CAST('2026-08-29 06:00:00' AS DATETIME2(0)), N'Night — B01 Ground Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (60,  5, 2, 4, 3, CAST('2026-08-28 22:00:00' AS DATETIME2(0)), CAST('2026-08-29 06:00:00' AS DATETIME2(0)), N'Night — B02 Motorbike 1', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (61,  3, 2, 1, 1, CAST('2026-08-29 06:00:00' AS DATETIME2(0)), CAST('2026-08-29 14:00:00' AS DATETIME2(0)), N'Morning — B01 Ground Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (62,  5, 2, 2, 1, CAST('2026-08-29 06:00:00' AS DATETIME2(0)), CAST('2026-08-29 14:00:00' AS DATETIME2(0)), N'Morning — B01 Second Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (63,  6, 2, 3, 1, CAST('2026-08-29 06:00:00' AS DATETIME2(0)), CAST('2026-08-29 14:00:00' AS DATETIME2(0)), N'Morning — B01 Third Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (64,  7, 2, 4, 1, CAST('2026-08-29 06:00:00' AS DATETIME2(0)), CAST('2026-08-29 14:00:00' AS DATETIME2(0)), N'Morning — B02 Motorbike 1', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (65, 11, 2, 6, 1, CAST('2026-08-29 06:00:00' AS DATETIME2(0)), CAST('2026-08-29 14:00:00' AS DATETIME2(0)), N'Morning — B02 Sedan Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (66, 12, 2, 1, 2, CAST('2026-08-29 14:00:00' AS DATETIME2(0)), CAST('2026-08-29 22:00:00' AS DATETIME2(0)), N'Afternoon — B01 Ground Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (67, 13, 2, 2, 2, CAST('2026-08-29 14:00:00' AS DATETIME2(0)), CAST('2026-08-29 22:00:00' AS DATETIME2(0)), N'Afternoon — B01 Second Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (68, 14, 2, 8, 2, CAST('2026-08-29 14:00:00' AS DATETIME2(0)), CAST('2026-08-29 22:00:00' AS DATETIME2(0)), N'Afternoon — B01 Fourth Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (69, 15, 2, 5, 2, CAST('2026-08-29 14:00:00' AS DATETIME2(0)), CAST('2026-08-29 22:00:00' AS DATETIME2(0)), N'Afternoon — B02 Motorbike 2', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (70, 16, 2, 7, 2, CAST('2026-08-29 14:00:00' AS DATETIME2(0)), CAST('2026-08-29 22:00:00' AS DATETIME2(0)), N'Afternoon — B02 SUV Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (71,  6, 2, 1, 3, CAST('2026-08-29 22:00:00' AS DATETIME2(0)), CAST('2026-08-30 06:00:00' AS DATETIME2(0)), N'Night — B01 Ground Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (72,  7, 2, 4, 3, CAST('2026-08-29 22:00:00' AS DATETIME2(0)), CAST('2026-08-30 06:00:00' AS DATETIME2(0)), N'Night — B02 Motorbike 1', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (73,  3, 2, 1, 1, CAST('2026-08-30 06:00:00' AS DATETIME2(0)), CAST('2026-08-30 14:00:00' AS DATETIME2(0)), N'Morning — B01 Ground Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (74,  5, 2, 2, 1, CAST('2026-08-30 06:00:00' AS DATETIME2(0)), CAST('2026-08-30 14:00:00' AS DATETIME2(0)), N'Morning — B01 Second Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (75,  6, 2, 3, 1, CAST('2026-08-30 06:00:00' AS DATETIME2(0)), CAST('2026-08-30 14:00:00' AS DATETIME2(0)), N'Morning — B01 Third Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (76,  7, 2, 4, 1, CAST('2026-08-30 06:00:00' AS DATETIME2(0)), CAST('2026-08-30 14:00:00' AS DATETIME2(0)), N'Morning — B02 Motorbike 1', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (77, 11, 2, 6, 1, CAST('2026-08-30 06:00:00' AS DATETIME2(0)), CAST('2026-08-30 14:00:00' AS DATETIME2(0)), N'Morning — B02 Sedan Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (78, 12, 2, 1, 2, CAST('2026-08-30 14:00:00' AS DATETIME2(0)), CAST('2026-08-30 22:00:00' AS DATETIME2(0)), N'Afternoon — B01 Ground Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (79, 13, 2, 2, 2, CAST('2026-08-30 14:00:00' AS DATETIME2(0)), CAST('2026-08-30 22:00:00' AS DATETIME2(0)), N'Afternoon — B01 Second Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (80, 14, 2, 8, 2, CAST('2026-08-30 14:00:00' AS DATETIME2(0)), CAST('2026-08-30 22:00:00' AS DATETIME2(0)), N'Afternoon — B01 Fourth Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (81, 15, 2, 5, 2, CAST('2026-08-30 14:00:00' AS DATETIME2(0)), CAST('2026-08-30 22:00:00' AS DATETIME2(0)), N'Afternoon — B02 Motorbike 2', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (82, 16, 2, 7, 2, CAST('2026-08-30 14:00:00' AS DATETIME2(0)), CAST('2026-08-30 22:00:00' AS DATETIME2(0)), N'Afternoon — B02 SUV Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (83, 11, 2, 1, 3, CAST('2026-08-30 22:00:00' AS DATETIME2(0)), CAST('2026-08-31 06:00:00' AS DATETIME2(0)), N'Night — B01 Ground Floor', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0))),
    (84,  3, 2, 4, 3, CAST('2026-08-30 22:00:00' AS DATETIME2(0)), CAST('2026-08-31 06:00:00' AS DATETIME2(0)), N'Night — B02 Motorbike 1', CAST('2026-08-21 09:00:00' AS DATETIME2(0)), CAST('2026-08-21 09:00:00' AS DATETIME2(0)))
) AS src(assignment_id, staff_id, assigned_by_staff_id, floor_id, shift_template_id, start_at, end_at, note, created_at, updated_at);
SET IDENTITY_INSERT dbo.staff_assignment OFF;
GO

-- =====================================================================
-- 9. Registered Customers (230 accounts) & Explicit Vehicles (12 rows)
-- =====================================================================
SET IDENTITY_INSERT dbo.customer ON;
INSERT INTO dbo.customer (customer_id, account_type, name, email, password_hash, identity_card, address, status, failed_attempts) VALUES
    (1, 'REGISTERED', N'Nguyen Minh Anh', 'baondq47@gmail.com', '987654', '079090000001', N'Ho Chi Minh City', 'ACTIVE', 0),
    (2, 'REGISTERED', N'Tran Thu Ha', 'phamankhangcm@gmail.com', '987654', '079090000002', N'Ho Chi Minh City', 'ACTIVE', 0),
    (3, 'REGISTERED', N'Le Quang Huy', 'quocbaophulong@gmail.com', '987654', '079090000003', N'Ho Chi Minh City', 'ACTIVE', 0),
    (4, 'REGISTERED', N'Pham Tung Duong', 'dphamtung123@gmail.com', '987654', '079090000004', N'Ho Chi Minh City', 'ACTIVE', 0),
    (5, 'REGISTERED', N'Vo Ngoc Lan', 'ngoclan@gmail.com', '987654', '079090000005', N'Ho Chi Minh City', 'ACTIVE', 0),
    (6, 'REGISTERED', N'Dang Thanh Nam', 'thanhnam@gmail.com', '987654', '079090000006', N'Ho Chi Minh City', 'ACTIVE', 0),
    (7, 'REGISTERED', N'Bui Mai Phuong', 'maiphuong@gmail.com', '987654', '079090000007', N'Ho Chi Minh City', 'ACTIVE', 0),
    (8, 'REGISTERED', N'Hoang Duc Long', 'duclong@gmail.com', '987654', '079090000008', N'Ho Chi Minh City', 'ACTIVE', 0),
    (9, 'REGISTERED', N'Nguyen Kim Oanh', 'kimoanh@gmail.com', '987654', '079090000009', N'Ho Chi Minh City', 'ACTIVE', 0),
    (10, 'REGISTERED', N'Ta Minh Khoa', 'minhkhoa@gmail.com', '987654', '079090000010', N'Ho Chi Minh City', 'ACTIVE', 0),
    (11, 'REGISTERED', N'Ho Hoang Phuong', 'hoangphuong@gmail.com', '987654', '079090000011', N'Ho Chi Minh City', 'ACTIVE', 0),
    (12, 'REGISTERED', N'Ho Kim Linh', 'kimlinh@gmail.com', '987654', '079090000012', N'Ho Chi Minh City', 'ACTIVE', 0),
    (13, 'REGISTERED', N'Ngo Van Phong', 'vanphong@gmail.com', '987654', '079090000013', N'Ho Chi Minh City', 'ACTIVE', 0),
    (14, 'REGISTERED', N'Nguyen Duc Trang', 'ductrang@gmail.com', '987654', '079090000014', N'Ho Chi Minh City', 'ACTIVE', 0),
    (15, 'REGISTERED', N'Ly Huu Bao', 'huubao@gmail.com', '987654', '079090000015', N'Ho Chi Minh City', 'ACTIVE', 0),
    (16, 'REGISTERED', N'Ngo Minh Tuan', 'minhtuan@gmail.com', '987654', '079090000016', N'Ho Chi Minh City', 'ACTIVE', 0),
    (17, 'REGISTERED', N'Pham Kim Nam', 'kimnam@gmail.com', '987654', '079090000017', N'Ho Chi Minh City', 'ACTIVE', 0),
    (18, 'REGISTERED', N'Nguyen Mai Bao', 'maibao@gmail.com', '987654', '079090000018', N'Ho Chi Minh City', 'ACTIVE', 0),
    (19, 'REGISTERED', N'Nguyen Minh Hien', 'minhhien@gmail.com', '987654', '079090000019', N'Ho Chi Minh City', 'ACTIVE', 0),
    (20, 'REGISTERED', N'Nguyen Van Hung', 'vanhung@gmail.com', '987654', '079090000020', N'Ho Chi Minh City', 'ACTIVE', 0),
    (21, 'REGISTERED', N'Tran Thi Mai', 'thimai@gmail.com', '987654', '079090000021', N'Ho Chi Minh City', 'ACTIVE', 0),
    (22, 'REGISTERED', N'Le Van Thanh', 'vanthanh@gmail.com', '987654', '079090000022', N'Ho Chi Minh City', 'ACTIVE', 0),
    (23, 'REGISTERED', N'Pham Quoc Bao', 'quocbao@gmail.com', '987654', '079090000023', N'Ho Chi Minh City', 'ACTIVE', 0),
    (24, 'REGISTERED', N'Hoang Thi Lan', 'thilan@gmail.com', '987654', '079090000024', N'Ho Chi Minh City', 'ACTIVE', 0),
    (25, 'REGISTERED', N'Dang Van Duc', 'vanduc@gmail.com', '987654', '079090000025', N'Ho Chi Minh City', 'ACTIVE', 0),
    (26, 'REGISTERED', N'Bui Thi Nga', 'thinga@gmail.com', '987654', '079090000026', N'Ho Chi Minh City', 'ACTIVE', 0),
    (27, 'REGISTERED', N'Ngo Duc Anh', 'ducanh@gmail.com', '987654', '079090000027', N'Ho Chi Minh City', 'ACTIVE', 0),
    (28, 'REGISTERED', N'Do Van Minh', 'vanminh@gmail.com', '987654', '079090000028', N'Ho Chi Minh City', 'ACTIVE', 0),
    (29, 'REGISTERED', N'Vo Thi Thao', 'thithao@gmail.com', '987654', '079090000029', N'Ho Chi Minh City', 'ACTIVE', 0),
    (30, 'REGISTERED', N'Ly Van Phuc', 'vanphuc@gmail.com', '987654', '079090000030', N'Ho Chi Minh City', 'ACTIVE', 0),
    (31, 'REGISTERED', N'Ta Thi Ngoc', 'thingoc@gmail.com', '987654', '079090000031', N'Ho Chi Minh City', 'ACTIVE', 0),
    (32, 'REGISTERED', N'Hoang Van Cuong', 'vancuong@gmail.com', '987654', '079090000032', N'Ho Chi Minh City', 'ACTIVE', 0),
    (33, 'REGISTERED', N'Dinh Van Tai', 'vantai@gmail.com', '987654', '079090000033', N'Ho Chi Minh City', 'ACTIVE', 0),
    (34, 'REGISTERED', N'Trinh Thi Yen', 'thiyen@gmail.com', '987654', '079090000034', N'Ho Chi Minh City', 'ACTIVE', 0),
    (35, 'REGISTERED', N'Mai Van Son', 'vanson@gmail.com', '987654', '079090000035', N'Ho Chi Minh City', 'ACTIVE', 0),
    (36, 'REGISTERED', N'Vuong Thi Quyen', 'thiquyen@gmail.com', '987654', '079090000036', N'Ho Chi Minh City', 'ACTIVE', 0),
    (37, 'REGISTERED', N'Phan Van Trung', 'vantrung@gmail.com', '987654', '079090000037', N'Ho Chi Minh City', 'ACTIVE', 0),
    (38, 'REGISTERED', N'Duong Thi Huong', 'thihuong@gmail.com', '987654', '079090000038', N'Ho Chi Minh City', 'ACTIVE', 0),
    (39, 'REGISTERED', N'Cao Van Luan', 'vanluan@gmail.com', '987654', '079090000039', N'Ho Chi Minh City', 'ACTIVE', 0),
    (40, 'REGISTERED', N'Dam Thi Nhung', 'thinhung@gmail.com', '987654', '079090000040', N'Ho Chi Minh City', 'ACTIVE', 0),
    (41, 'REGISTERED', N'Trieu Van Nam', 'vannam@gmail.com', '987654', '079090000041', N'Ho Chi Minh City', 'ACTIVE', 0),
    (42, 'REGISTERED', N'Ha Thi My', 'thimy@gmail.com', '987654', '079090000042', N'Ho Chi Minh City', 'ACTIVE', 0),
    (43, 'REGISTERED', N'Chau Van Phuoc', 'vanphuoc@gmail.com', '987654', '079090000043', N'Ho Chi Minh City', 'ACTIVE', 0),
    (44, 'REGISTERED', N'Kieu Thi Ngan', 'thingan@gmail.com', '987654', '079090000044', N'Ho Chi Minh City', 'ACTIVE', 0),
    (45, 'REGISTERED', N'Luong Van Quy', 'vanquy@gmail.com', '987654', '079090000045', N'Ho Chi Minh City', 'ACTIVE', 0),
    (46, 'REGISTERED', N'Ninh Thi Sang', 'thisang@gmail.com', '987654', '079090000046', N'Ho Chi Minh City', 'ACTIVE', 0),
    (47, 'REGISTERED', N'Ong Van Tan', 'vantan@gmail.com', '987654', '079090000047', N'Ho Chi Minh City', 'ACTIVE', 0),
    (48, 'REGISTERED', N'Phi Thi Thuy', 'thithuy@gmail.com', '987654', '079090000048', N'Ho Chi Minh City', 'ACTIVE', 0),
    (49, 'REGISTERED', N'Quach Van Tien', 'vantien@gmail.com', '987654', '079090000049', N'Ho Chi Minh City', 'ACTIVE', 0),
    (50, 'REGISTERED', N'To Thi Uyen', 'thiuyen@gmail.com', '987654', '079090000050', N'Ho Chi Minh City', 'ACTIVE', 0),
    (51, 'REGISTERED', N'Nguyen Van An', 'cust051@gmail.com', '987654', '079090000051', N'Ho Chi Minh City', 'ACTIVE', 0),
    (52, 'REGISTERED', N'Tran Van Binh', 'cust052@gmail.com', '987654', '079090000052', N'Ha Noi', 'ACTIVE', 0),
    (53, 'REGISTERED', N'Le Van Cuong', 'cust053@gmail.com', '987654', '079090000053', N'Da Nang', 'ACTIVE', 0),
    (54, 'REGISTERED', N'Pham Van Dung', 'cust054@gmail.com', '987654', '079090000054', N'Can Tho', 'ACTIVE', 0),
    (55, 'REGISTERED', N'Hoang Van Em', 'cust055@gmail.com', '987654', '079090000055', N'Bien Hoa', 'ACTIVE', 0),
    (56, 'REGISTERED', N'Vu Van Phuong', 'cust056@gmail.com', '987654', '079090000056', N'Thu Duc', 'ACTIVE', 0),
    (57, 'REGISTERED', N'Dang Van Giang', 'cust057@gmail.com', '987654', '079090000057', N'Vung Tau', 'ACTIVE', 0),
    (58, 'REGISTERED', N'Bui Van Khang', 'cust058@gmail.com', '987654', '079090000058', N'Nha Trang', 'ACTIVE', 0),
    (59, 'REGISTERED', N'Do Van Lan', 'cust059@gmail.com', '987654', '079090000059', N'Hue', 'ACTIVE', 0),
    (60, 'REGISTERED', N'Ngo Van Long', 'cust060@gmail.com', '987654', '079090000060', N'Da Lat', 'ACTIVE', 0),
    (61, 'REGISTERED', N'Duong Van Nam', 'cust061@gmail.com', '987654', '079090000061', N'Ho Chi Minh City', 'ACTIVE', 0),
    (62, 'REGISTERED', N'Ly Van Oanh', 'cust062@gmail.com', '987654', '079090000062', N'Ha Noi', 'ACTIVE', 0),
    (63, 'REGISTERED', N'Dinh Van Phat', 'cust063@gmail.com', '987654', '079090000063', N'Da Nang', 'ACTIVE', 0),
    (64, 'REGISTERED', N'Ta Van Quan', 'cust064@gmail.com', '987654', '079090000064', N'Can Tho', 'ACTIVE', 0),
    (65, 'REGISTERED', N'Vo Van Sang', 'cust065@gmail.com', '987654', '079090000065', N'Bien Hoa', 'ACTIVE', 0),
    (66, 'REGISTERED', N'Phan Van Tam', 'cust066@gmail.com', '987654', '079090000066', N'Thu Duc', 'ACTIVE', 0),
    (67, 'REGISTERED', N'Cao Van Uyen', 'cust067@gmail.com', '987654', '079090000067', N'Vung Tau', 'ACTIVE', 0),
    (68, 'REGISTERED', N'Mai Van Vinh', 'cust068@gmail.com', '987654', '079090000068', N'Nha Trang', 'ACTIVE', 0),
    (69, 'REGISTERED', N'Trinh Van Yen', 'cust069@gmail.com', '987654', '079090000069', N'Hue', 'ACTIVE', 0),
    (70, 'REGISTERED', N'Kieu Van Bao', 'cust070@gmail.com', '987654', '079090000070', N'Da Lat', 'ACTIVE', 0),
    (71, 'REGISTERED', N'Luong Van Chi', 'cust071@gmail.com', '987654', '079090000071', N'Ho Chi Minh City', 'ACTIVE', 0),
    (72, 'REGISTERED', N'Ninh Van Dat', 'cust072@gmail.com', '987654', '079090000072', N'Ha Noi', 'ACTIVE', 0),
    (73, 'REGISTERED', N'Ong Van Ha', 'cust073@gmail.com', '987654', '079090000073', N'Da Nang', 'ACTIVE', 0),
    (74, 'REGISTERED', N'Phi Van Hung', 'cust074@gmail.com', '987654', '079090000074', N'Can Tho', 'ACTIVE', 0),
    (75, 'REGISTERED', N'Quach Van Khanh', 'cust075@gmail.com', '987654', '079090000075', N'Bien Hoa', 'ACTIVE', 0),
    (76, 'REGISTERED', N'To Van Linh', 'cust076@gmail.com', '987654', '079090000076', N'Thu Duc', 'ACTIVE', 0),
    (77, 'REGISTERED', N'Chau Van My', 'cust077@gmail.com', '987654', '079090000077', N'Vung Tau', 'ACTIVE', 0),
    (78, 'REGISTERED', N'Ha Van Nga', 'cust078@gmail.com', '987654', '079090000078', N'Nha Trang', 'ACTIVE', 0),
    (79, 'REGISTERED', N'Trieu Van Phong', 'cust079@gmail.com', '987654', '079090000079', N'Hue', 'ACTIVE', 0),
    (80, 'REGISTERED', N'Dang Van Quyen', 'cust080@gmail.com', '987654', '079090000080', N'Da Lat', 'ACTIVE', 0),
    (81, 'REGISTERED', N'Nguyen Thi Binh', 'cust081@gmail.com', '987654', '079090000081', N'Ho Chi Minh City', 'ACTIVE', 0),
    (82, 'REGISTERED', N'Tran Thi Cuong', 'cust082@gmail.com', '987654', '079090000082', N'Ha Noi', 'ACTIVE', 0),
    (83, 'REGISTERED', N'Le Thi Dung', 'cust083@gmail.com', '987654', '079090000083', N'Da Nang', 'ACTIVE', 0),
    (84, 'REGISTERED', N'Pham Thi Em', 'cust084@gmail.com', '987654', '079090000084', N'Can Tho', 'ACTIVE', 0),
    (85, 'REGISTERED', N'Hoang Thi Phuong', 'cust085@gmail.com', '987654', '079090000085', N'Bien Hoa', 'ACTIVE', 0),
    (86, 'REGISTERED', N'Vu Thi Giang', 'cust086@gmail.com', '987654', '079090000086', N'Thu Duc', 'ACTIVE', 0),
    (87, 'REGISTERED', N'Dang Thi Khang', 'cust087@gmail.com', '987654', '079090000087', N'Vung Tau', 'ACTIVE', 0),
    (88, 'REGISTERED', N'Bui Thi Lan', 'cust088@gmail.com', '987654', '079090000088', N'Nha Trang', 'ACTIVE', 0),
    (89, 'REGISTERED', N'Do Thi Long', 'cust089@gmail.com', '987654', '079090000089', N'Hue', 'ACTIVE', 0),
    (90, 'REGISTERED', N'Ngo Thi Nam', 'cust090@gmail.com', '987654', '079090000090', N'Da Lat', 'ACTIVE', 0),
    (91, 'REGISTERED', N'Duong Thi Oanh', 'cust091@gmail.com', '987654', '079090000091', N'Ho Chi Minh City', 'ACTIVE', 0),
    (92, 'REGISTERED', N'Ly Thi Phat', 'cust092@gmail.com', '987654', '079090000092', N'Ha Noi', 'ACTIVE', 0),
    (93, 'REGISTERED', N'Dinh Thi Quan', 'cust093@gmail.com', '987654', '079090000093', N'Da Nang', 'ACTIVE', 0),
    (94, 'REGISTERED', N'Ta Thi Sang', 'cust094@gmail.com', '987654', '079090000094', N'Can Tho', 'ACTIVE', 0),
    (95, 'REGISTERED', N'Vo Thi Tam', 'cust095@gmail.com', '987654', '079090000095', N'Bien Hoa', 'ACTIVE', 0),
    (96, 'REGISTERED', N'Phan Thi Uyen', 'cust096@gmail.com', '987654', '079090000096', N'Thu Duc', 'ACTIVE', 0),
    (97, 'REGISTERED', N'Cao Thi Vinh', 'cust097@gmail.com', '987654', '079090000097', N'Vung Tau', 'ACTIVE', 0),
    (98, 'REGISTERED', N'Mai Thi Yen', 'cust098@gmail.com', '987654', '079090000098', N'Nha Trang', 'ACTIVE', 0),
    (99, 'REGISTERED', N'Trinh Thi Bao', 'cust099@gmail.com', '987654', '079090000099', N'Hue', 'ACTIVE', 0),
    (100, 'REGISTERED', N'Kieu Thi Chi', 'cust100@gmail.com', '987654', '079090000100', N'Da Lat', 'ACTIVE', 0),
    (101, 'REGISTERED', N'Luong Thi Dat', 'cust101@gmail.com', '987654', '079090000101', N'Ho Chi Minh City', 'ACTIVE', 0),
    (102, 'REGISTERED', N'Ninh Thi Ha', 'cust102@gmail.com', '987654', '079090000102', N'Ha Noi', 'ACTIVE', 0),
    (103, 'REGISTERED', N'Ong Thi Hung', 'cust103@gmail.com', '987654', '079090000103', N'Da Nang', 'ACTIVE', 0),
    (104, 'REGISTERED', N'Phi Thi Khanh', 'cust104@gmail.com', '987654', '079090000104', N'Can Tho', 'ACTIVE', 0),
    (105, 'REGISTERED', N'Quach Thi Linh', 'cust105@gmail.com', '987654', '079090000105', N'Bien Hoa', 'ACTIVE', 0),
    (106, 'REGISTERED', N'To Thi My', 'cust106@gmail.com', '987654', '079090000106', N'Thu Duc', 'ACTIVE', 0),
    (107, 'REGISTERED', N'Chau Thi Nga', 'cust107@gmail.com', '987654', '079090000107', N'Vung Tau', 'ACTIVE', 0),
    (108, 'REGISTERED', N'Ha Thi Phong', 'cust108@gmail.com', '987654', '079090000108', N'Nha Trang', 'ACTIVE', 0),
    (109, 'REGISTERED', N'Trieu Thi Quyen', 'cust109@gmail.com', '987654', '079090000109', N'Hue', 'ACTIVE', 0),
    (110, 'REGISTERED', N'Dang Thi An', 'cust110@gmail.com', '987654', '079090000110', N'Da Lat', 'ACTIVE', 0),
    (111, 'REGISTERED', N'Nguyen Minh Cuong', 'cust111@gmail.com', '987654', '079090000111', N'Ho Chi Minh City', 'ACTIVE', 0),
    (112, 'REGISTERED', N'Tran Minh Dung', 'cust112@gmail.com', '987654', '079090000112', N'Ha Noi', 'ACTIVE', 0),
    (113, 'REGISTERED', N'Le Minh Em', 'cust113@gmail.com', '987654', '079090000113', N'Da Nang', 'ACTIVE', 0),
    (114, 'REGISTERED', N'Pham Minh Phuong', 'cust114@gmail.com', '987654', '079090000114', N'Can Tho', 'ACTIVE', 0),
    (115, 'REGISTERED', N'Hoang Minh Giang', 'cust115@gmail.com', '987654', '079090000115', N'Bien Hoa', 'ACTIVE', 0),
    (116, 'REGISTERED', N'Vu Minh Khang', 'cust116@gmail.com', '987654', '079090000116', N'Thu Duc', 'ACTIVE', 0),
    (117, 'REGISTERED', N'Dang Minh Lan', 'cust117@gmail.com', '987654', '079090000117', N'Vung Tau', 'ACTIVE', 0),
    (118, 'REGISTERED', N'Bui Minh Long', 'cust118@gmail.com', '987654', '079090000118', N'Nha Trang', 'ACTIVE', 0),
    (119, 'REGISTERED', N'Do Minh Nam', 'cust119@gmail.com', '987654', '079090000119', N'Hue', 'ACTIVE', 0),
    (120, 'REGISTERED', N'Ngo Minh Oanh', 'cust120@gmail.com', '987654', '079090000120', N'Da Lat', 'ACTIVE', 0),
    (121, 'REGISTERED', N'Duong Minh Phat', 'cust121@gmail.com', '987654', '079090000121', N'Ho Chi Minh City', 'ACTIVE', 0),
    (122, 'REGISTERED', N'Ly Minh Quan', 'cust122@gmail.com', '987654', '079090000122', N'Ha Noi', 'ACTIVE', 0),
    (123, 'REGISTERED', N'Dinh Minh Sang', 'cust123@gmail.com', '987654', '079090000123', N'Da Nang', 'ACTIVE', 0),
    (124, 'REGISTERED', N'Ta Minh Tam', 'cust124@gmail.com', '987654', '079090000124', N'Can Tho', 'ACTIVE', 0),
    (125, 'REGISTERED', N'Vo Minh Uyen', 'cust125@gmail.com', '987654', '079090000125', N'Bien Hoa', 'ACTIVE', 0),
    (126, 'REGISTERED', N'Phan Minh Vinh', 'cust126@gmail.com', '987654', '079090000126', N'Thu Duc', 'ACTIVE', 0),
    (127, 'REGISTERED', N'Cao Minh Yen', 'cust127@gmail.com', '987654', '079090000127', N'Vung Tau', 'ACTIVE', 0),
    (128, 'REGISTERED', N'Mai Minh Bao', 'cust128@gmail.com', '987654', '079090000128', N'Nha Trang', 'ACTIVE', 0),
    (129, 'REGISTERED', N'Trinh Minh Chi', 'cust129@gmail.com', '987654', '079090000129', N'Hue', 'ACTIVE', 0),
    (130, 'REGISTERED', N'Kieu Minh Dat', 'cust130@gmail.com', '987654', '079090000130', N'Da Lat', 'ACTIVE', 0),
    (131, 'REGISTERED', N'Luong Minh Ha', 'cust131@gmail.com', '987654', '079090000131', N'Ho Chi Minh City', 'ACTIVE', 0),
    (132, 'REGISTERED', N'Ninh Minh Hung', 'cust132@gmail.com', '987654', '079090000132', N'Ha Noi', 'ACTIVE', 0),
    (133, 'REGISTERED', N'Ong Minh Khanh', 'cust133@gmail.com', '987654', '079090000133', N'Da Nang', 'ACTIVE', 0),
    (134, 'REGISTERED', N'Phi Minh Linh', 'cust134@gmail.com', '987654', '079090000134', N'Can Tho', 'ACTIVE', 0),
    (135, 'REGISTERED', N'Quach Minh My', 'cust135@gmail.com', '987654', '079090000135', N'Bien Hoa', 'ACTIVE', 0),
    (136, 'REGISTERED', N'To Minh Nga', 'cust136@gmail.com', '987654', '079090000136', N'Thu Duc', 'ACTIVE', 0),
    (137, 'REGISTERED', N'Chau Minh Phong', 'cust137@gmail.com', '987654', '079090000137', N'Vung Tau', 'ACTIVE', 0),
    (138, 'REGISTERED', N'Ha Minh Quyen', 'cust138@gmail.com', '987654', '079090000138', N'Nha Trang', 'ACTIVE', 0),
    (139, 'REGISTERED', N'Trieu Minh An', 'cust139@gmail.com', '987654', '079090000139', N'Hue', 'ACTIVE', 0),
    (140, 'REGISTERED', N'Dang Minh Binh', 'cust140@gmail.com', '987654', '079090000140', N'Da Lat', 'ACTIVE', 0),
    (141, 'REGISTERED', N'Nguyen Anh Dung', 'cust141@gmail.com', '987654', '079090000141', N'Ho Chi Minh City', 'ACTIVE', 0),
    (142, 'REGISTERED', N'Tran Anh Em', 'cust142@gmail.com', '987654', '079090000142', N'Ha Noi', 'ACTIVE', 0),
    (143, 'REGISTERED', N'Le Anh Phuong', 'cust143@gmail.com', '987654', '079090000143', N'Da Nang', 'ACTIVE', 0),
    (144, 'REGISTERED', N'Pham Anh Giang', 'cust144@gmail.com', '987654', '079090000144', N'Can Tho', 'ACTIVE', 0),
    (145, 'REGISTERED', N'Hoang Anh Khang', 'cust145@gmail.com', '987654', '079090000145', N'Bien Hoa', 'ACTIVE', 0),
    (146, 'REGISTERED', N'Vu Anh Lan', 'cust146@gmail.com', '987654', '079090000146', N'Thu Duc', 'ACTIVE', 0),
    (147, 'REGISTERED', N'Dang Anh Long', 'cust147@gmail.com', '987654', '079090000147', N'Vung Tau', 'ACTIVE', 0),
    (148, 'REGISTERED', N'Bui Anh Nam', 'cust148@gmail.com', '987654', '079090000148', N'Nha Trang', 'ACTIVE', 0),
    (149, 'REGISTERED', N'Do Anh Oanh', 'cust149@gmail.com', '987654', '079090000149', N'Hue', 'ACTIVE', 0),
    (150, 'REGISTERED', N'Ngo Anh Phat', 'cust150@gmail.com', '987654', '079090000150', N'Da Lat', 'ACTIVE', 0),
    (151, 'REGISTERED', N'Duong Anh Quan', 'cust151@gmail.com', '987654', '079090000151', N'Ho Chi Minh City', 'ACTIVE', 0),
    (152, 'REGISTERED', N'Ly Anh Sang', 'cust152@gmail.com', '987654', '079090000152', N'Ha Noi', 'ACTIVE', 0),
    (153, 'REGISTERED', N'Dinh Anh Tam', 'cust153@gmail.com', '987654', '079090000153', N'Da Nang', 'ACTIVE', 0),
    (154, 'REGISTERED', N'Ta Anh Uyen', 'cust154@gmail.com', '987654', '079090000154', N'Can Tho', 'ACTIVE', 0),
    (155, 'REGISTERED', N'Vo Anh Vinh', 'cust155@gmail.com', '987654', '079090000155', N'Bien Hoa', 'ACTIVE', 0),
    (156, 'REGISTERED', N'Phan Anh Yen', 'cust156@gmail.com', '987654', '079090000156', N'Thu Duc', 'ACTIVE', 0),
    (157, 'REGISTERED', N'Cao Anh Bao', 'cust157@gmail.com', '987654', '079090000157', N'Vung Tau', 'ACTIVE', 0),
    (158, 'REGISTERED', N'Mai Anh Chi', 'cust158@gmail.com', '987654', '079090000158', N'Nha Trang', 'ACTIVE', 0),
    (159, 'REGISTERED', N'Trinh Anh Dat', 'cust159@gmail.com', '987654', '079090000159', N'Hue', 'ACTIVE', 0),
    (160, 'REGISTERED', N'Kieu Anh Ha', 'cust160@gmail.com', '987654', '079090000160', N'Da Lat', 'ACTIVE', 0),
    (161, 'REGISTERED', N'Luong Anh Hung', 'cust161@gmail.com', '987654', '079090000161', N'Ho Chi Minh City', 'ACTIVE', 0),
    (162, 'REGISTERED', N'Ninh Anh Khanh', 'cust162@gmail.com', '987654', '079090000162', N'Ha Noi', 'ACTIVE', 0),
    (163, 'REGISTERED', N'Ong Anh Linh', 'cust163@gmail.com', '987654', '079090000163', N'Da Nang', 'ACTIVE', 0),
    (164, 'REGISTERED', N'Phi Anh My', 'cust164@gmail.com', '987654', '079090000164', N'Can Tho', 'ACTIVE', 0),
    (165, 'REGISTERED', N'Quach Anh Nga', 'cust165@gmail.com', '987654', '079090000165', N'Bien Hoa', 'ACTIVE', 0),
    (166, 'REGISTERED', N'To Anh Phong', 'cust166@gmail.com', '987654', '079090000166', N'Thu Duc', 'ACTIVE', 0),
    (167, 'REGISTERED', N'Chau Anh Quyen', 'cust167@gmail.com', '987654', '079090000167', N'Vung Tau', 'ACTIVE', 0),
    (168, 'REGISTERED', N'Ha Anh An', 'cust168@gmail.com', '987654', '079090000168', N'Nha Trang', 'ACTIVE', 0),
    (169, 'REGISTERED', N'Trieu Anh Binh', 'cust169@gmail.com', '987654', '079090000169', N'Hue', 'ACTIVE', 0),
    (170, 'REGISTERED', N'Dang Anh Cuong', 'cust170@gmail.com', '987654', '079090000170', N'Da Lat', 'ACTIVE', 0),
    (171, 'REGISTERED', N'Nguyen Duc Em', 'cust171@gmail.com', '987654', '079090000171', N'Ho Chi Minh City', 'ACTIVE', 0),
    (172, 'REGISTERED', N'Tran Duc Phuong', 'cust172@gmail.com', '987654', '079090000172', N'Ha Noi', 'ACTIVE', 0),
    (173, 'REGISTERED', N'Le Duc Giang', 'cust173@gmail.com', '987654', '079090000173', N'Da Nang', 'ACTIVE', 0),
    (174, 'REGISTERED', N'Pham Duc Khang', 'cust174@gmail.com', '987654', '079090000174', N'Can Tho', 'ACTIVE', 0),
    (175, 'REGISTERED', N'Hoang Duc Lan', 'cust175@gmail.com', '987654', '079090000175', N'Bien Hoa', 'ACTIVE', 0),
    (176, 'REGISTERED', N'Vu Duc Long', 'cust176@gmail.com', '987654', '079090000176', N'Thu Duc', 'ACTIVE', 0),
    (177, 'REGISTERED', N'Dang Duc Nam', 'cust177@gmail.com', '987654', '079090000177', N'Vung Tau', 'ACTIVE', 0),
    (178, 'REGISTERED', N'Bui Duc Oanh', 'cust178@gmail.com', '987654', '079090000178', N'Nha Trang', 'ACTIVE', 0),
    (179, 'REGISTERED', N'Do Duc Phat', 'cust179@gmail.com', '987654', '079090000179', N'Hue', 'ACTIVE', 0),
    (180, 'REGISTERED', N'Ngo Duc Quan', 'cust180@gmail.com', '987654', '079090000180', N'Da Lat', 'ACTIVE', 0),
    (181, 'REGISTERED', N'Duong Duc Sang', 'cust181@gmail.com', '987654', '079090000181', N'Ho Chi Minh City', 'ACTIVE', 0),
    (182, 'REGISTERED', N'Ly Duc Tam', 'cust182@gmail.com', '987654', '079090000182', N'Ha Noi', 'ACTIVE', 0),
    (183, 'REGISTERED', N'Dinh Duc Uyen', 'cust183@gmail.com', '987654', '079090000183', N'Da Nang', 'ACTIVE', 0),
    (184, 'REGISTERED', N'Ta Duc Vinh', 'cust184@gmail.com', '987654', '079090000184', N'Can Tho', 'ACTIVE', 0),
    (185, 'REGISTERED', N'Vo Duc Yen', 'cust185@gmail.com', '987654', '079090000185', N'Bien Hoa', 'ACTIVE', 0),
    (186, 'REGISTERED', N'Phan Duc Bao', 'cust186@gmail.com', '987654', '079090000186', N'Thu Duc', 'ACTIVE', 0),
    (187, 'REGISTERED', N'Cao Duc Chi', 'cust187@gmail.com', '987654', '079090000187', N'Vung Tau', 'ACTIVE', 0),
    (188, 'REGISTERED', N'Mai Duc Dat', 'cust188@gmail.com', '987654', '079090000188', N'Nha Trang', 'ACTIVE', 0),
    (189, 'REGISTERED', N'Trinh Duc Ha', 'cust189@gmail.com', '987654', '079090000189', N'Hue', 'ACTIVE', 0),
    (190, 'REGISTERED', N'Kieu Duc Hung', 'cust190@gmail.com', '987654', '079090000190', N'Da Lat', 'ACTIVE', 0),
    (191, 'REGISTERED', N'Luong Duc Khanh', 'cust191@gmail.com', '987654', '079090000191', N'Ho Chi Minh City', 'ACTIVE', 0),
    (192, 'REGISTERED', N'Ninh Duc Linh', 'cust192@gmail.com', '987654', '079090000192', N'Ha Noi', 'ACTIVE', 0),
    (193, 'REGISTERED', N'Ong Duc My', 'cust193@gmail.com', '987654', '079090000193', N'Da Nang', 'ACTIVE', 0),
    (194, 'REGISTERED', N'Phi Duc Nga', 'cust194@gmail.com', '987654', '079090000194', N'Can Tho', 'ACTIVE', 0),
    (195, 'REGISTERED', N'Quach Duc Phong', 'cust195@gmail.com', '987654', '079090000195', N'Bien Hoa', 'ACTIVE', 0),
    (196, 'REGISTERED', N'To Duc Quyen', 'cust196@gmail.com', '987654', '079090000196', N'Thu Duc', 'ACTIVE', 0),
    (197, 'REGISTERED', N'Chau Duc An', 'cust197@gmail.com', '987654', '079090000197', N'Vung Tau', 'ACTIVE', 0),
    (198, 'REGISTERED', N'Ha Duc Binh', 'cust198@gmail.com', '987654', '079090000198', N'Nha Trang', 'ACTIVE', 0),
    (199, 'REGISTERED', N'Trieu Duc Cuong', 'cust199@gmail.com', '987654', '079090000199', N'Hue', 'ACTIVE', 0),
    (200, 'REGISTERED', N'Dang Duc Dung', 'cust200@gmail.com', '987654', '079090000200', N'Da Lat', 'ACTIVE', 0),
    (201, 'REGISTERED', N'Nguyen Thanh Phuong', 'cust201@gmail.com', '987654', '079090000201', N'Ho Chi Minh City', 'ACTIVE', 0),
    (202, 'REGISTERED', N'Tran Thanh Giang', 'cust202@gmail.com', '987654', '079090000202', N'Ha Noi', 'ACTIVE', 0),
    (203, 'REGISTERED', N'Le Thanh Khang', 'cust203@gmail.com', '987654', '079090000203', N'Da Nang', 'ACTIVE', 0),
    (204, 'REGISTERED', N'Pham Thanh Lan', 'cust204@gmail.com', '987654', '079090000204', N'Can Tho', 'ACTIVE', 0),
    (205, 'REGISTERED', N'Hoang Thanh Long', 'cust205@gmail.com', '987654', '079090000205', N'Bien Hoa', 'ACTIVE', 0),
    (206, 'REGISTERED', N'Vu Thanh Nam', 'cust206@gmail.com', '987654', '079090000206', N'Thu Duc', 'ACTIVE', 0),
    (207, 'REGISTERED', N'Dang Thanh Oanh', 'cust207@gmail.com', '987654', '079090000207', N'Vung Tau', 'ACTIVE', 0),
    (208, 'REGISTERED', N'Bui Thanh Phat', 'cust208@gmail.com', '987654', '079090000208', N'Nha Trang', 'ACTIVE', 0),
    (209, 'REGISTERED', N'Do Thanh Quan', 'cust209@gmail.com', '987654', '079090000209', N'Hue', 'ACTIVE', 0),
    (210, 'REGISTERED', N'Ngo Thanh Sang', 'cust210@gmail.com', '987654', '079090000210', N'Da Lat', 'ACTIVE', 0),
    (211, 'REGISTERED', N'Duong Thanh Tam', 'cust211@gmail.com', '987654', '079090000211', N'Ho Chi Minh City', 'ACTIVE', 0),
    (212, 'REGISTERED', N'Ly Thanh Uyen', 'cust212@gmail.com', '987654', '079090000212', N'Ha Noi', 'ACTIVE', 0),
    (213, 'REGISTERED', N'Dinh Thanh Vinh', 'cust213@gmail.com', '987654', '079090000213', N'Da Nang', 'ACTIVE', 0),
    (214, 'REGISTERED', N'Ta Thanh Yen', 'cust214@gmail.com', '987654', '079090000214', N'Can Tho', 'ACTIVE', 0),
    (215, 'REGISTERED', N'Vo Thanh Bao', 'cust215@gmail.com', '987654', '079090000215', N'Bien Hoa', 'ACTIVE', 0),
    (216, 'REGISTERED', N'Phan Thanh Chi', 'cust216@gmail.com', '987654', '079090000216', N'Thu Duc', 'ACTIVE', 0),
    (217, 'REGISTERED', N'Cao Thanh Dat', 'cust217@gmail.com', '987654', '079090000217', N'Vung Tau', 'ACTIVE', 0),
    (218, 'REGISTERED', N'Mai Thanh Ha', 'cust218@gmail.com', '987654', '079090000218', N'Nha Trang', 'ACTIVE', 0),
    (219, 'REGISTERED', N'Trinh Thanh Hung', 'cust219@gmail.com', '987654', '079090000219', N'Hue', 'ACTIVE', 0),
    (220, 'REGISTERED', N'Kieu Thanh Khanh', 'cust220@gmail.com', '987654', '079090000220', N'Da Lat', 'ACTIVE', 0),
    (221, 'REGISTERED', N'Luong Thanh Linh', 'cust221@gmail.com', '987654', '079090000221', N'Ho Chi Minh City', 'ACTIVE', 0),
    (222, 'REGISTERED', N'Ninh Thanh My', 'cust222@gmail.com', '987654', '079090000222', N'Ha Noi', 'ACTIVE', 0),
    (223, 'REGISTERED', N'Ong Thanh Nga', 'cust223@gmail.com', '987654', '079090000223', N'Da Nang', 'ACTIVE', 0),
    (224, 'REGISTERED', N'Phi Thanh Phong', 'cust224@gmail.com', '987654', '079090000224', N'Can Tho', 'ACTIVE', 0),
    (225, 'REGISTERED', N'Quach Thanh Quyen', 'cust225@gmail.com', '987654', '079090000225', N'Bien Hoa', 'ACTIVE', 0),
    (226, 'REGISTERED', N'To Thanh An', 'cust226@gmail.com', '987654', '079090000226', N'Thu Duc', 'ACTIVE', 0),
    (227, 'REGISTERED', N'Chau Thanh Binh', 'cust227@gmail.com', '987654', '079090000227', N'Vung Tau', 'ACTIVE', 0),
    (228, 'REGISTERED', N'Ha Thanh Cuong', 'cust228@gmail.com', '987654', '079090000228', N'Nha Trang', 'ACTIVE', 0),
    (229, 'REGISTERED', N'Trieu Thanh Dung', 'cust229@gmail.com', '987654', '079090000229', N'Hue', 'ACTIVE', 0),
    (230, 'REGISTERED', N'Dang Thanh Em', 'cust230@gmail.com', '987654', '079090000230', N'Da Lat', 'ACTIVE', 0);
SET IDENTITY_INSERT dbo.customer OFF;
GO

SET IDENTITY_INSERT dbo.vehicle ON;
INSERT INTO dbo.vehicle (vehicle_id, customer_id, vehicle_type_id, license_plate) VALUES
    ( 1,  2, 2, '30G-456.78'),
    ( 2,  9, 1, '47T-234.56'),
    ( 3, 10, 2, '88A-567.89'),
    ( 4, 11, 1, '15A-719.93'),
    ( 5, 12, 1, '70A-909.60'),
    ( 6, 13, 3, '47C-230.76'),
    ( 7, 14, 3, '94A-365.63'),
    ( 8, 15, 2, '23C-558.86'),
    ( 9, 16, 2, '69C-401.54'),
    (10, 17, 1, '23C-773.33'),
    (11, 18, 1, '12C-493.49'),
    (12, 19, 1, '69A-229.16');
SET IDENTITY_INSERT dbo.vehicle OFF;
GO

-- =====================================================================
-- 10. Bookings (274 rows; resolves canonical customer_id & vehicle_id)
-- =====================================================================
DECLARE @seed_bookings TABLE (
    booking_id          INT           NOT NULL PRIMARY KEY,
    customer_name       NVARCHAR(100) NOT NULL,
    customer_email      VARCHAR(100)  NOT NULL,
    license_plate       VARCHAR(20)   NOT NULL,
    vehicle_type_id     TINYINT       NOT NULL,
    slot_id             INT           NOT NULL,
    target_time         DATETIME2(0)  NOT NULL,
    departure_time      DATETIME2(0)  NULL,
    status              VARCHAR(20)   NOT NULL,
    cancellation_reason NVARCHAR(500) NULL,
    edit_reason         NVARCHAR(500) NULL
);

INSERT INTO @seed_bookings (booking_id, customer_name, customer_email, license_plate, vehicle_type_id, slot_id, target_time, departure_time, status, cancellation_reason, edit_reason) VALUES
    (1, N'Nguyen Minh Anh', 'baondq47@gmail.com', '51A-123.45', 1, 1, DATEADD(minute, -45, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (2, N'Tran Thu Ha', 'phamankhangcm@gmail.com', '30G-456.78', 1, 2, DATEADD(minute, -30, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (3, N'Le Quang Huy', 'quocbaophulong@gmail.com', '59P2-789.01', 1, 3, DATEADD(minute, -20, SYSDATETIME()), NULL, 'NEEDS_REVIEW', NULL, N'Demo booking requires staff review.'),
    (4, N'Pham Tung Duong', 'dphamtung123@gmail.com', '43A-234.56', 1, 4, DATEADD(minute, -5, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (5, N'Vo Ngoc Lan', 'ngoclan@gmail.com', '92F1-567.89', 1, 5, DATEADD(minute, -2, SYSDATETIME()), NULL, 'CANCELLED', N'Customer requested cancellation.', NULL),
    (6, N'Dang Thanh Nam', 'thanhnam@gmail.com', '60C-345.67', 1, 6, DATEADD(minute, 0, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (7, N'Bui Mai Phuong', 'maiphuong@gmail.com', '37K1-678.90', 1, 7, DATEADD(minute, -8, SYSDATETIME()), NULL, 'PENDING_APPROVAL', NULL, NULL),
    (8, N'Hoang Duc Long', 'duclong@gmail.com', '29H-901.23', 1, 8, DATEADD(minute, 15, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (9, N'Nguyen Kim Oanh', 'kimoanh@gmail.com', '47T-234.56', 1, 9, DATEADD(minute, 20, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (10, N'Ta Minh Khoa', 'minhkhoa@gmail.com', '88A-567.89', 1, 10, DATEADD(minute, 25, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (11, N'Ho Hoang Phuong', 'hoangphuong@gmail.com', '15A-719.93', 1, 14, DATEADD(minute, 35, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (12, N'Ho Kim Linh', 'kimlinh@gmail.com', '70A-909.60', 1, 27, DATEADD(minute, 45, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (13, N'Ngo Van Phong', 'vanphong@gmail.com', '47C-230.76', 3, 313, DATEADD(minute, 60, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (14, N'Nguyen Duc Trang', 'ductrang@gmail.com', '94A-365.63', 3, 314, DATEADD(minute, 75, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (15, N'Ly Huu Bao', 'huubao@gmail.com', '23C-558.86', 2, 215, DATEADD(minute, 90, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (16, N'Ngo Minh Tuan', 'minhtuan@gmail.com', '69C-401.54', 2, 194, DATEADD(minute, 110, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (17, N'Pham Kim Nam', 'kimnam@gmail.com', '23C-773.33', 1, 20, DATEADD(minute, 130, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (18, N'Nguyen Mai Bao', 'maibao@gmail.com', '12C-493.49', 1, 26, DATEADD(minute, 150, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (19, N'Nguyen Minh Hien', 'minhhien@gmail.com', '69A-229.16', 1, 30, DATEADD(minute, 175, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (20, N'Nguyen Thi Bao', 'thibao@gmail.com', '41C-846.95', 2, 195, DATEADD(minute, 195, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (21, N'Do Xuan Kien', 'xuankien@gmail.com', '26C-306.79', 1, 5, DATEADD(minute, 215, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (22, N'Ho Gia Long', 'gialong@gmail.com', '73A-902.32', 2, 196, DATEADD(minute, 240, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (23, N'Ho Xuan Long', 'xuanlong@gmail.com', '27C-273.87', 1, 33, DATEADD(minute, 260, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (24, N'Bui Quang Lan', 'quanglan@gmail.com', '21C-435.21', 3, 315, DATEADD(minute, 280, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (25, N'Ly Gia Nam', 'gianam@gmail.com', '14C-840.60', 3, 316, DATEADD(minute, 15, SYSDATETIME()), NULL, 'CANCELLED', N'Customer requested cancellation.', NULL),
    (26, N'Dang Minh Huy', 'minhhuy@gmail.com', '54A-808.86', 1, 31, DATEADD(minute, 295, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (27, N'Phan Thanh Khoa', 'thanhkhoa@gmail.com', '30C-874.45', 2, 197, DATEADD(minute, 310, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (28, N'Le Minh Ha', 'minhha@gmail.com', '38C-579.69', 1, 43, DATEADD(minute, 20, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (29, N'Ho Thanh Oanh', 'thanhoanh@gmail.com', '39A-922.71', 1, 25, DATEADD(minute, 40, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (30, N'Ho Kim Huyen', 'kimhuyen@gmail.com', '35A-531.93', 2, 198, DATEADD(minute, 65, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (31, N'Ly Xuan Trang', 'xuantrang@gmail.com', '86A-974.77', 2, 199, DATEADD(minute, 85, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (32, N'Bui Minh Lan', 'minhlan@gmail.com', '70A-490.16', 1, 19, DATEADD(minute, 120, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (33, N'Ngo Thu Dat', 'thudat@gmail.com', '40C-793.25', 1, 31, DATEADD(minute, 140, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (34, N'Ly Thu Hien', 'thuhien@gmail.com', '41C-109.40', 1, 4, DATEADD(minute, 160, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (35, N'Ly Thu Ha', 'thuha@gmail.com', '24A-688.11', 3, 317, DATEADD(minute, 180, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (36, N'Phan Duc Phat', 'ducphat@gmail.com', '52A-410.16', 1, 7, DATEADD(minute, 205, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (37, N'Bui Minh Long', 'minhlong@gmail.com', '57C-463.65', 1, 41, DATEADD(minute, 225, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (38, N'Bui Van Khoa', 'vankhoa@gmail.com', '83A-866.12', 1, 40, DATEADD(minute, 250, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (39, N'Le Minh Trang', 'minhtrang@gmail.com', '25A-187.95', 3, 318, DATEADD(minute, 270, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (40, N'Dang Van Long', 'vanlong@gmail.com', '78C-741.17', 3, 319, DATEADD(minute, 290, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (41, N'Le Quang Huyen', 'quanghuyen@gmail.com', '97C-911.18', 2, 200, DATEADD(minute, 305, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (42, N'Tran Thu Linh', 'thulinh@gmail.com', '40C-206.12', 1, 19, DATEADD(minute, 18, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (43, N'Phan Thanh Huy', 'thanhhuy@gmail.com', '45C-696.60', 1, 28, DATEADD(minute, 48, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (44, N'Phan Minh Huyen', 'minhhuyen@gmail.com', '45A-202.72', 3, 320, DATEADD(minute, 95, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (45, N'Tran Duc Nam', 'ducnam@gmail.com', '42C-948.69', 3, 321, DATEADD(minute, 135, SYSDATETIME()), NULL, 'CANCELLED', N'Customer requested cancellation.', NULL),
    (46, N'Vu Thu Tuan', 'thutuan@gmail.com', '47A-278.63', 1, 47, DATEADD(minute, 145, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (47, N'Pham Duc Oanh', 'ducoanh@gmail.com', '68C-808.87', 2, 201, DATEADD(minute, 185, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (48, N'Pham Mai Hien', 'maihien@gmail.com', '57A-334.73', 3, 322, DATEADD(minute, 230, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (49, N'Pham Quang Nam', 'quangnam@gmail.com', '54C-454.78', 2, 202, DATEADD(minute, 275, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (50, N'Tran Thi Long', 'thilong@gmail.com', '10A-260.18', 3, 323, DATEADD(minute, 300, SYSDATETIME()), NULL, 'ACTIVE', NULL, NULL),
    (51, N'Tran Minh Lan', 'minhlan@gmail.com', '79C-508.97', 2, 203, DATEADD(day, -7, DATEADD(hour, 8, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'COMPLETED', NULL, NULL),
    (52, N'Tran Quang Linh', 'quanglinh@gmail.com', '66A-280.55', 3, 324, DATEADD(day, -6, DATEADD(hour, 9, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'COMPLETED', NULL, NULL),
    (53, N'Ho Ngoc Lan', 'ngoclan@gmail.com', '96C-316.41', 1, 49, DATEADD(day, -5, DATEADD(hour, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'COMPLETED', NULL, NULL),
    (54, N'Tran Kim Huy', 'kimhuy@gmail.com', '56A-873.56', 2, 204, DATEADD(day, -4, DATEADD(hour, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'COMPLETED', NULL, NULL),
    (55, N'Pham Thanh Huyen', 'thanhhuyen@gmail.com', '39C-374.74', 1, 21, DATEADD(day, -3, DATEADD(hour, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'COMPLETED', NULL, NULL),
    (56, N'Do Mai Huyen', 'maihuyen@gmail.com', '75A-931.60', 1, 22, DATEADD(day, -2, DATEADD(hour, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'COMPLETED', NULL, NULL),
    (57, N'Bui Kim Kien', 'kimkien@gmail.com', '86C-190.55', 1, 43, DATEADD(day, -1, DATEADD(hour, 14, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'COMPLETED', NULL, NULL),
    (58, N'Le Kim Ha', 'kimha@gmail.com', '34A-348.55', 2, 205, DATEADD(day, -1, DATEADD(hour, 15, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'COMPLETED', NULL, NULL),
    (59, N'Ho Ngoc Lan', 'ngoclan@gmail.com', '71A-208.79', 3, 325, DATEADD(day, -1, DATEADD(hour, 16, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'COMPLETED', NULL, NULL),
    (60, N'Ngo Duc Thao', 'ducthao@gmail.com', '34C-615.69', 1, 4, DATEADD(day, -1, DATEADD(hour, 17, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'COMPLETED', NULL, NULL),
    (61, N'Phan Ngoc Kien', 'ngockien@gmail.com', '70A-294.84', 3, 326, DATEADD(day, 1, DATEADD(hour, 9, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'ACTIVE', NULL, NULL),
    (62, N'Tran Minh Bao', 'minhbao@gmail.com', '52A-462.13', 2, 206, DATEADD(day, 1, DATEADD(hour, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'CANCELLED', N'Customer requested cancellation.', NULL),
    (63, N'Dang Minh Hien', 'minhhien@gmail.com', '25C-798.52', 1, 10, DATEADD(day, 1, DATEADD(hour, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'ACTIVE', NULL, NULL),
    (64, N'Ngo Huu Oanh', 'huuoanh@gmail.com', '23A-899.68', 2, 207, DATEADD(day, 1, DATEADD(hour, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'ACTIVE', NULL, NULL),
    (65, N'Bui Duc Tuan', 'ductuan@gmail.com', '31A-499.32', 3, 327, DATEADD(day, 2, DATEADD(hour, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'ACTIVE', NULL, NULL),
    (66, N'Nguyen Ngoc Phat', 'ngocphat@gmail.com', '90A-207.77', 3, 328, DATEADD(day, 2, DATEADD(hour, 14, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'ACTIVE', NULL, NULL),
    (67, N'Nguyen Hoang Linh', 'hoanglinh@gmail.com', '78C-184.59', 2, 208, DATEADD(day, 3, DATEADD(hour, 8, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'ACTIVE', NULL, NULL),
    (68, N'Dang Kim Lan', 'kimlan@gmail.com', '40C-287.80', 2, 209, DATEADD(day, 3, DATEADD(hour, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'ACTIVE', NULL, NULL),
    (69, N'Vu Hoang Oanh', 'hoangoanh@gmail.com', '43A-668.71', 2, 210, DATEADD(day, 4, DATEADD(hour, 9, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'ACTIVE', NULL, NULL),
    (70, N'Vu Quang Phuong', 'quangphuong@gmail.com', '58C-287.52', 2, 211, DATEADD(day, 4, DATEADD(hour, 14, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'ACTIVE', NULL, NULL),
    (71, N'Bui Quang Lan', 'quanglan@gmail.com', '62C-749.38', 3, 329, DATEADD(day, 5, DATEADD(hour, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'ACTIVE', NULL, NULL),
    (72, N'Le Thi Phuong', 'thiphuong@gmail.com', '37C-271.20', 1, 7, DATEADD(day, 5, DATEADD(hour, 15, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'ACTIVE', NULL, NULL),
    (73, N'Tran Duc Phong', 'ducphong@gmail.com', '58A-780.34', 1, 36, DATEADD(day, 6, DATEADD(hour, 9, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'ACTIVE', NULL, NULL),
    (74, N'Vu Thanh Trang', 'thanhtrang@gmail.com', '18A-537.74', 3, 330, DATEADD(day, 6, DATEADD(hour, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'ACTIVE', NULL, NULL),
    (75, N'Tran Thanh Khoa', 'thanhkhoa@gmail.com', '36C-956.26', 2, 212, DATEADD(day, 7, DATEADD(hour, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'ACTIVE', NULL, NULL),
    (76, N'Ngo Gia Phat', 'giaphat@gmail.com', '32A-553.50', 2, 213, DATEADD(day, 7, DATEADD(hour, 15, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'ACTIVE', NULL, NULL),
    (77, N'Tran Mai Hien', 'maihien@gmail.com', '37C-529.40', 3, 331, DATEADD(day, 8, DATEADD(hour, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'ACTIVE', NULL, NULL),
    (78, N'Le Kim Dat', 'kimdat@gmail.com', '69C-780.39', 1, 37, DATEADD(day, 8, DATEADD(hour, 14, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'ACTIVE', NULL, NULL),
    (79, N'Le Thu Long', 'thulong@gmail.com', '10C-805.11', 2, 214, DATEADD(day, 9, DATEADD(hour, 9, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'ACTIVE', NULL, NULL),
    (80, N'Ho Hoang Bao', 'hoangbao@gmail.com', '70C-703.54', 3, 332, DATEADD(day, 10, DATEADD(hour, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, 'ACTIVE', NULL, NULL);

INSERT INTO @seed_bookings (booking_id, customer_name, customer_email, license_plate, vehicle_type_id, slot_id, target_time, departure_time, status, cancellation_reason, edit_reason) VALUES
    (81, N'Nguyen Van An', 'cust051@gmail.com', '22T-537.59', 1, 28, DATEADD(hour, -2, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (82, N'Tran Van Binh', 'cust052@gmail.com', '81P-560.26', 1, 6, DATEADD(hour, -3, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (83, N'Le Van Cuong', 'cust053@gmail.com', '50C-467.58', 1, 53, DATEADD(hour, -4, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (84, N'Pham Van Dung', 'cust054@gmail.com', '71E-786.77', 1, 185, DATEADD(hour, -5, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (85, N'Hoang Van Em', 'cust055@gmail.com', '74I-822.52', 1, 143, DATEADD(hour, -30, SYSDATETIME()), DATEADD(hour, -28, SYSDATETIME()), 'CHECKED_IN', NULL, NULL),
    (86, N'Vu Van Phuong', 'cust056@gmail.com', '32N-288.57', 2, 252, DATEADD(hour, -7, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (87, N'Dang Van Giang', 'cust057@gmail.com', '59V-675.21', 2, 193, DATEADD(hour, -2, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (88, N'Bui Van Khang', 'cust058@gmail.com', '37K-192.86', 2, 220, DATEADD(hour, -3, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (89, N'Do Van Lan', 'cust059@gmail.com', '91R-569.45', 2, 227, DATEADD(hour, -4, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (90, N'Ngo Van Long', 'cust060@gmail.com', '42W-914.34', 2, 264, DATEADD(hour, -5, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (91, N'Duong Van Nam', 'cust061@gmail.com', '56J-582.53', 3, 341, DATEADD(hour, -6, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (92, N'Ly Van Oanh', 'cust062@gmail.com', '92N-938.72', 3, 328, DATEADD(hour, -7, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (93, N'Dinh Van Phat', 'cust063@gmail.com', '17J-268.46', 3, 320, DATEADD(hour, -2, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (94, N'Ta Van Quan', 'cust064@gmail.com', '52S-430.17', 3, 343, DATEADD(hour, -3, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (95, N'Vo Van Sang', 'cust065@gmail.com', '66O-812.32', 3, 319, DATEADD(hour, -4, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (96, N'Phan Van Tam', 'cust066@gmail.com', '53F-952.51', 1, 531, DATEADD(hour, -5, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (97, N'Cao Van Uyen', 'cust067@gmail.com', '48A-337.57', 1, 435, DATEADD(hour, -6, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (98, N'Mai Van Vinh', 'cust068@gmail.com', '45X-450.94', 1, 549, DATEADD(hour, -7, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (99, N'Trinh Van Yen', 'cust069@gmail.com', '94Q-509.95', 1, 508, DATEADD(hour, -2, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (100, N'Kieu Van Bao', 'cust070@gmail.com', '63Z-820.39', 1, 427, DATEADD(hour, -3, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (101, N'Luong Van Chi', 'cust071@gmail.com', '71V-304.89', 2, 647, DATEADD(hour, -4, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (102, N'Ninh Van Dat', 'cust072@gmail.com', '36M-271.40', 2, 642, DATEADD(hour, -5, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (103, N'Ong Van Ha', 'cust073@gmail.com', '61H-700.49', 2, 575, DATEADD(hour, -6, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (104, N'Phi Van Hung', 'cust074@gmail.com', '77X-405.92', 2, 649, DATEADD(hour, -7, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (105, N'Quach Van Khanh', 'cust075@gmail.com', '54I-301.61', 3, 706, DATEADD(hour, -2, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (106, N'To Van Linh', 'cust076@gmail.com', '56L-815.94', 3, 739, DATEADD(hour, -3, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (107, N'Chau Van My', 'cust077@gmail.com', '80S-902.66', 3, 698, DATEADD(hour, -4, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (108, N'Ha Van Nga', 'cust078@gmail.com', '39W-942.73', 3, 695, DATEADD(hour, -5, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (109, N'Nguyen Van An', 'guest001@gmail.com', '85S-250.65', 1, 9, DATEADD(hour, -2, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (110, N'Pham Thanh Khang', 'guest002@gmail.com', '36J-164.18', 1, 20, DATEADD(hour, -3, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (111, N'Dang Hoang Sang', 'guest003@gmail.com', '78B-382.41', 1, 173, DATEADD(hour, -4, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (112, N'Ngo Van Dat', 'guest004@gmail.com', '64W-623.61', 1, 190, DATEADD(hour, -5, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (113, N'Dinh Thanh Phong', 'guest005@gmail.com', '92B-127.24', 2, 276, DATEADD(hour, -6, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (114, N'Phan Hoang Phuong', 'guest006@gmail.com', '63U-506.54', 2, 312, DATEADD(hour, -7, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (115, N'Trinh Van Phat', 'guest007@gmail.com', '11Y-316.88', 2, 212, DATEADD(hour, -2, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (116, N'Ninh Thanh Bao', 'guest008@gmail.com', '89P-123.90', 2, 250, DATEADD(hour, -3, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (117, N'Quach Hoang My', 'guest009@gmail.com', '56I-559.78', 3, 324, DATEADD(hour, -4, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (118, N'Ha Van Dung', 'guest010@gmail.com', '63K-983.71', 3, 340, DATEADD(hour, -5, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (119, N'Nguyen Thanh Nam', 'guest011@gmail.com', '34Y-102.52', 3, 336, DATEADD(hour, -6, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (120, N'Pham Hoang Vinh', 'guest012@gmail.com', '63S-364.62', 3, 354, DATEADD(hour, -7, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (121, N'Dang Van Khanh', 'guest013@gmail.com', '64A-552.29', 1, 424, DATEADD(hour, -2, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (122, N'Ngo Thanh Binh', 'guest014@gmail.com', '71N-145.30', 1, 443, DATEADD(hour, -3, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (123, N'Dinh Hoang Lan', 'guest015@gmail.com', '26O-394.40', 1, 557, DATEADD(hour, -4, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (124, N'Phan Van Tam', 'guest016@gmail.com', '85N-660.68', 1, 521, DATEADD(hour, -5, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (125, N'Trinh Thanh Ha', 'guest017@gmail.com', '46L-207.11', 2, 574, DATEADD(hour, -6, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (126, N'Ninh Hoang Quyen', 'guest018@gmail.com', '51R-223.85', 2, 657, DATEADD(hour, -7, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (127, N'Quach Van Giang', 'guest019@gmail.com', '53C-418.62', 2, 595, DATEADD(hour, -2, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (128, N'Ha Thanh Quan', 'guest020@gmail.com', '72C-504.50', 2, 677, DATEADD(hour, -3, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (129, N'Nguyen Hoang Chi', 'guest021@gmail.com', '15L-105.41', 3, 689, DATEADD(hour, -4, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (130, N'Pham Van Nga', 'guest022@gmail.com', '91H-384.72', 3, 737, DATEADD(hour, -5, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (131, N'Dang Thanh Em', 'guest023@gmail.com', '89Y-267.62', 3, 713, DATEADD(hour, -6, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (132, N'Ngo Hoang Oanh', 'guest024@gmail.com', '54Y-144.11', 3, 742, DATEADD(hour, -7, SYSDATETIME()), NULL, 'CHECKED_IN', NULL, NULL),
    (133, N'Trieu Van Phong', 'cust079@gmail.com', '41I-415.56', 1, 115, DATEADD(minute, 0, DATEADD(hour, 6, DATEADD(day, 0, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (134, N'Dang Van Quyen', 'cust080@gmail.com', '48B-765.64', 1, 72, DATEADD(minute, 7, DATEADD(hour, 9, DATEADD(day, 1, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (135, N'Nguyen Thi Binh', 'cust081@gmail.com', '41J-619.52', 1, 148, DATEADD(minute, 14, DATEADD(hour, 12, DATEADD(day, 2, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (136, N'Tran Thi Cuong', 'cust082@gmail.com', '50Z-191.82', 1, 70, DATEADD(minute, 21, DATEADD(hour, 15, DATEADD(day, 3, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (137, N'Le Thi Dung', 'cust083@gmail.com', '81M-306.28', 1, 77, DATEADD(minute, 28, DATEADD(hour, 18, DATEADD(day, 4, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (138, N'Pham Thi Em', 'cust084@gmail.com', '37M-313.37', 1, 150, DATEADD(minute, 35, DATEADD(hour, 6, DATEADD(day, 5, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (139, N'Hoang Thi Phuong', 'cust085@gmail.com', '47B-298.43', 1, 161, DATEADD(minute, 42, DATEADD(hour, 9, DATEADD(day, 6, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (140, N'Vu Thi Giang', 'cust086@gmail.com', '26R-557.83', 1, 122, DATEADD(minute, 49, DATEADD(hour, 12, DATEADD(day, 7, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (141, N'Dang Thi Khang', 'cust087@gmail.com', '87O-679.36', 1, 18, DATEADD(minute, 56, DATEADD(hour, 15, DATEADD(day, 8, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (142, N'Bui Thi Lan', 'cust088@gmail.com', '18Q-167.30', 1, 17, DATEADD(minute, 3, DATEADD(hour, 18, DATEADD(day, 9, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (143, N'Do Thi Long', 'cust089@gmail.com', '93A-486.97', 1, 145, DATEADD(minute, 10, DATEADD(hour, 6, DATEADD(day, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (144, N'Ngo Thi Nam', 'cust090@gmail.com', '72O-495.86', 1, 114, DATEADD(minute, 17, DATEADD(hour, 9, DATEADD(day, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (145, N'Duong Thi Oanh', 'cust091@gmail.com', '50O-374.27', 1, 78, DATEADD(minute, 24, DATEADD(hour, 12, DATEADD(day, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (146, N'Ly Thi Phat', 'cust092@gmail.com', '60L-194.18', 1, 98, DATEADD(minute, 31, DATEADD(hour, 15, DATEADD(day, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (147, N'Dinh Thi Quan', 'cust093@gmail.com', '65T-864.20', 1, 108, DATEADD(minute, 38, DATEADD(hour, 18, DATEADD(day, 14, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (148, N'Ta Thi Sang', 'cust094@gmail.com', '42Q-711.28', 1, 180, DATEADD(minute, 45, DATEADD(hour, 6, DATEADD(day, 15, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (149, N'Vo Thi Tam', 'cust095@gmail.com', '73C-361.71', 1, 62, DATEADD(minute, 52, DATEADD(hour, 9, DATEADD(day, 16, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (150, N'Phan Thi Uyen', 'cust096@gmail.com', '79Z-241.14', 2, 256, DATEADD(minute, 59, DATEADD(hour, 12, DATEADD(day, 17, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (151, N'Cao Thi Vinh', 'cust097@gmail.com', '30F-918.25', 2, 307, DATEADD(minute, 6, DATEADD(hour, 15, DATEADD(day, 18, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (152, N'Mai Thi Yen', 'cust098@gmail.com', '93S-529.63', 2, 273, DATEADD(minute, 13, DATEADD(hour, 18, DATEADD(day, 19, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (153, N'Trinh Thi Bao', 'cust099@gmail.com', '18S-664.62', 2, 269, DATEADD(minute, 20, DATEADD(hour, 6, DATEADD(day, 0, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (154, N'Kieu Thi Chi', 'cust100@gmail.com', '16P-389.10', 2, 240, DATEADD(minute, 27, DATEADD(hour, 9, DATEADD(day, 1, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (155, N'Luong Thi Dat', 'cust101@gmail.com', '69X-828.56', 2, 270, DATEADD(minute, 34, DATEADD(hour, 12, DATEADD(day, 2, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (156, N'Ninh Thi Ha', 'cust102@gmail.com', '85K-922.68', 2, 262, DATEADD(minute, 41, DATEADD(hour, 15, DATEADD(day, 3, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (157, N'Ong Thi Hung', 'cust103@gmail.com', '83C-204.88', 2, 223, DATEADD(minute, 48, DATEADD(hour, 18, DATEADD(day, 4, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (158, N'Phi Thi Khanh', 'cust104@gmail.com', '75Q-214.47', 2, 241, DATEADD(minute, 55, DATEADD(hour, 6, DATEADD(day, 5, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (159, N'Quach Thi Linh', 'cust105@gmail.com', '50Z-359.24', 2, 285, DATEADD(minute, 2, DATEADD(hour, 9, DATEADD(day, 6, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (160, N'To Thi My', 'cust106@gmail.com', '46O-312.31', 2, 218, DATEADD(minute, 9, DATEADD(hour, 12, DATEADD(day, 7, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL);

INSERT INTO @seed_bookings (booking_id, customer_name, customer_email, license_plate, vehicle_type_id, slot_id, target_time, departure_time, status, cancellation_reason, edit_reason) VALUES
    (161, N'Chau Thi Nga', 'cust107@gmail.com', '96L-349.49', 2, 310, DATEADD(minute, 16, DATEADD(hour, 15, DATEADD(day, 8, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (162, N'Ha Thi Phong', 'cust108@gmail.com', '87M-427.51', 2, 279, DATEADD(minute, 23, DATEADD(hour, 18, DATEADD(day, 9, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (163, N'Trieu Thi Quyen', 'cust109@gmail.com', '33G-573.57', 2, 272, DATEADD(minute, 30, DATEADD(hour, 6, DATEADD(day, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (164, N'Dang Thi An', 'cust110@gmail.com', '30R-594.10', 2, 245, DATEADD(minute, 37, DATEADD(hour, 9, DATEADD(day, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (165, N'Nguyen Minh Cuong', 'cust111@gmail.com', '55K-763.31', 2, 254, DATEADD(minute, 44, DATEADD(hour, 12, DATEADD(day, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (166, N'Tran Minh Dung', 'cust112@gmail.com', '82K-585.76', 2, 196, DATEADD(minute, 51, DATEADD(hour, 15, DATEADD(day, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (167, N'Le Minh Em', 'cust113@gmail.com', '40C-125.92', 3, 317, DATEADD(minute, 58, DATEADD(hour, 18, DATEADD(day, 14, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (168, N'Pham Minh Phuong', 'cust114@gmail.com', '14G-222.96', 3, 349, DATEADD(minute, 5, DATEADD(hour, 6, DATEADD(day, 15, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (169, N'Hoang Minh Giang', 'cust115@gmail.com', '22N-908.24', 3, 350, DATEADD(minute, 12, DATEADD(hour, 9, DATEADD(day, 16, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (170, N'Vu Minh Khang', 'cust116@gmail.com', '94X-908.70', 3, 322, DATEADD(minute, 19, DATEADD(hour, 12, DATEADD(day, 17, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (171, N'Dang Minh Lan', 'cust117@gmail.com', '93B-387.64', 3, 333, DATEADD(minute, 26, DATEADD(hour, 15, DATEADD(day, 18, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (172, N'Bui Minh Long', 'cust118@gmail.com', '65P-425.47', 3, 347, DATEADD(minute, 33, DATEADD(hour, 18, DATEADD(day, 19, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (173, N'Do Minh Nam', 'cust119@gmail.com', '42Y-711.97', 3, 314, DATEADD(minute, 40, DATEADD(hour, 6, DATEADD(day, 0, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (174, N'Ngo Minh Oanh', 'cust120@gmail.com', '59I-933.77', 3, 366, DATEADD(minute, 47, DATEADD(hour, 9, DATEADD(day, 1, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (175, N'Duong Minh Phat', 'cust121@gmail.com', '39Y-915.89', 3, 355, DATEADD(minute, 54, DATEADD(hour, 12, DATEADD(day, 2, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (176, N'Ly Minh Quan', 'cust122@gmail.com', '38R-199.31', 3, 363, DATEADD(minute, 1, DATEADD(hour, 15, DATEADD(day, 3, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (177, N'Dinh Minh Sang', 'cust123@gmail.com', '69I-860.26', 3, 351, DATEADD(minute, 8, DATEADD(hour, 18, DATEADD(day, 4, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (178, N'Ta Minh Tam', 'cust124@gmail.com', '31T-995.36', 3, 330, DATEADD(minute, 15, DATEADD(hour, 6, DATEADD(day, 5, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (179, N'Vo Minh Uyen', 'cust125@gmail.com', '93C-443.80', 3, 352, DATEADD(minute, 22, DATEADD(hour, 9, DATEADD(day, 6, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (180, N'Phan Minh Vinh', 'cust126@gmail.com', '14E-878.54', 3, 367, DATEADD(minute, 29, DATEADD(hour, 12, DATEADD(day, 7, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (181, N'Cao Minh Yen', 'cust127@gmail.com', '18I-223.66', 3, 360, DATEADD(minute, 36, DATEADD(hour, 15, DATEADD(day, 8, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (182, N'Mai Minh Bao', 'cust128@gmail.com', '92R-673.96', 3, 370, DATEADD(minute, 43, DATEADD(hour, 18, DATEADD(day, 9, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (183, N'Trinh Minh Chi', 'cust129@gmail.com', '59C-507.60', 1, 409, DATEADD(minute, 50, DATEADD(hour, 6, DATEADD(day, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (184, N'Kieu Minh Dat', 'cust130@gmail.com', '47V-456.35', 1, 560, DATEADD(minute, 57, DATEADD(hour, 9, DATEADD(day, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (185, N'Luong Minh Ha', 'cust131@gmail.com', '54H-738.16', 1, 533, DATEADD(minute, 4, DATEADD(hour, 12, DATEADD(day, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (186, N'Ninh Minh Hung', 'cust132@gmail.com', '54M-400.92', 1, 482, DATEADD(minute, 11, DATEADD(hour, 15, DATEADD(day, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (187, N'Ong Minh Khanh', 'cust133@gmail.com', '72O-899.71', 1, 457, DATEADD(minute, 18, DATEADD(hour, 18, DATEADD(day, 14, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (188, N'Phi Minh Linh', 'cust134@gmail.com', '20M-467.52', 1, 459, DATEADD(minute, 25, DATEADD(hour, 6, DATEADD(day, 15, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (189, N'Quach Minh My', 'cust135@gmail.com', '44L-693.66', 1, 499, DATEADD(minute, 32, DATEADD(hour, 9, DATEADD(day, 16, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (190, N'To Minh Nga', 'cust136@gmail.com', '75U-860.19', 1, 559, DATEADD(minute, 39, DATEADD(hour, 12, DATEADD(day, 17, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (191, N'Chau Minh Phong', 'cust137@gmail.com', '51E-258.73', 1, 375, DATEADD(minute, 46, DATEADD(hour, 15, DATEADD(day, 18, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (192, N'Ha Minh Quyen', 'cust138@gmail.com', '28J-969.60', 1, 386, DATEADD(minute, 53, DATEADD(hour, 18, DATEADD(day, 19, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (193, N'Trieu Minh An', 'cust139@gmail.com', '71I-270.62', 1, 413, DATEADD(minute, 0, DATEADD(hour, 6, DATEADD(day, 0, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (194, N'Dang Minh Binh', 'cust140@gmail.com', '96P-380.44', 1, 470, DATEADD(minute, 7, DATEADD(hour, 9, DATEADD(day, 1, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (195, N'Nguyen Anh Dung', 'cust141@gmail.com', '19Y-331.11', 1, 536, DATEADD(minute, 14, DATEADD(hour, 12, DATEADD(day, 2, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (196, N'Tran Anh Em', 'cust142@gmail.com', '98S-138.48', 1, 535, DATEADD(minute, 21, DATEADD(hour, 15, DATEADD(day, 3, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (197, N'Le Anh Phuong', 'cust143@gmail.com', '61G-259.17', 1, 530, DATEADD(minute, 28, DATEADD(hour, 18, DATEADD(day, 4, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (198, N'Pham Anh Giang', 'cust144@gmail.com', '67T-415.19', 1, 467, DATEADD(minute, 35, DATEADD(hour, 6, DATEADD(day, 5, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (199, N'Hoang Anh Khang', 'cust145@gmail.com', '33Z-885.38', 2, 626, DATEADD(minute, 42, DATEADD(hour, 9, DATEADD(day, 6, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (200, N'Vu Anh Lan', 'cust146@gmail.com', '37F-607.87', 2, 617, DATEADD(minute, 49, DATEADD(hour, 12, DATEADD(day, 7, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (201, N'Dang Anh Long', 'cust147@gmail.com', '60B-827.13', 2, 596, DATEADD(minute, 56, DATEADD(hour, 15, DATEADD(day, 8, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (202, N'Bui Anh Nam', 'cust148@gmail.com', '90F-354.95', 2, 604, DATEADD(minute, 3, DATEADD(hour, 18, DATEADD(day, 9, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (203, N'Do Anh Oanh', 'cust149@gmail.com', '82F-529.65', 2, 664, DATEADD(minute, 10, DATEADD(hour, 6, DATEADD(day, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (204, N'Ngo Anh Phat', 'cust150@gmail.com', '32I-151.97', 2, 666, DATEADD(minute, 17, DATEADD(hour, 9, DATEADD(day, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (205, N'Duong Anh Quan', 'cust151@gmail.com', '12K-536.38', 2, 673, DATEADD(minute, 24, DATEADD(hour, 12, DATEADD(day, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (206, N'Ly Anh Sang', 'cust152@gmail.com', '86B-783.58', 2, 636, DATEADD(minute, 31, DATEADD(hour, 15, DATEADD(day, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (207, N'Dinh Anh Tam', 'cust153@gmail.com', '88J-108.37', 2, 582, DATEADD(minute, 38, DATEADD(hour, 18, DATEADD(day, 14, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (208, N'Ta Anh Uyen', 'cust154@gmail.com', '18I-789.51', 2, 615, DATEADD(minute, 45, DATEADD(hour, 6, DATEADD(day, 15, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (209, N'Vo Anh Vinh', 'cust155@gmail.com', '55Y-536.67', 2, 576, DATEADD(minute, 52, DATEADD(hour, 9, DATEADD(day, 16, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (210, N'Phan Anh Yen', 'cust156@gmail.com', '78I-796.44', 2, 675, DATEADD(minute, 59, DATEADD(hour, 12, DATEADD(day, 17, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (211, N'Cao Anh Bao', 'cust157@gmail.com', '82R-134.24', 2, 608, DATEADD(minute, 6, DATEADD(hour, 15, DATEADD(day, 18, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (212, N'Mai Anh Chi', 'cust158@gmail.com', '71M-480.50', 2, 674, DATEADD(minute, 13, DATEADD(hour, 18, DATEADD(day, 19, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (213, N'Trinh Anh Dat', 'cust159@gmail.com', '78N-857.97', 2, 637, DATEADD(minute, 20, DATEADD(hour, 6, DATEADD(day, 0, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (214, N'Kieu Anh Ha', 'cust160@gmail.com', '80O-645.61', 2, 672, DATEADD(minute, 27, DATEADD(hour, 9, DATEADD(day, 1, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (215, N'Luong Anh Hung', 'cust161@gmail.com', '27H-959.21', 3, 702, DATEADD(minute, 34, DATEADD(hour, 12, DATEADD(day, 2, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (216, N'Ninh Anh Khanh', 'cust162@gmail.com', '87J-442.41', 3, 712, DATEADD(minute, 41, DATEADD(hour, 15, DATEADD(day, 3, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (217, N'Ong Anh Linh', 'cust163@gmail.com', '15Z-196.72', 3, 736, DATEADD(minute, 48, DATEADD(hour, 18, DATEADD(day, 4, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (218, N'Phi Anh My', 'cust164@gmail.com', '65D-858.85', 3, 735, DATEADD(minute, 55, DATEADD(hour, 6, DATEADD(day, 5, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (219, N'Quach Anh Nga', 'cust165@gmail.com', '66W-102.73', 3, 688, DATEADD(minute, 2, DATEADD(hour, 9, DATEADD(day, 6, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (220, N'To Anh Phong', 'cust166@gmail.com', '24Y-690.95', 3, 723, DATEADD(minute, 9, DATEADD(hour, 12, DATEADD(day, 7, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (221, N'Chau Anh Quyen', 'cust167@gmail.com', '49D-416.94', 3, 728, DATEADD(minute, 16, DATEADD(hour, 15, DATEADD(day, 8, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (222, N'Ha Anh An', 'cust168@gmail.com', '32V-434.23', 3, 743, DATEADD(minute, 23, DATEADD(hour, 18, DATEADD(day, 9, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (223, N'Trieu Anh Binh', 'cust169@gmail.com', '19Z-768.13', 3, 714, DATEADD(minute, 30, DATEADD(hour, 6, DATEADD(day, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (224, N'Dang Anh Cuong', 'cust170@gmail.com', '58I-735.63', 3, 730, DATEADD(minute, 37, DATEADD(hour, 9, DATEADD(day, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (225, N'Nguyen Duc Em', 'cust171@gmail.com', '75H-645.71', 3, 700, DATEADD(minute, 44, DATEADD(hour, 12, DATEADD(day, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (226, N'Tran Duc Phuong', 'cust172@gmail.com', '59I-623.39', 3, 707, DATEADD(minute, 51, DATEADD(hour, 15, DATEADD(day, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (227, N'Le Duc Giang', 'cust173@gmail.com', '20W-827.41', 3, 708, DATEADD(minute, 58, DATEADD(hour, 18, DATEADD(day, 14, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (228, N'Pham Duc Khang', 'cust174@gmail.com', '41F-613.18', 3, 687, DATEADD(minute, 5, DATEADD(hour, 6, DATEADD(day, 15, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (229, N'Hoang Duc Lan', 'cust175@gmail.com', '93F-997.28', 3, 711, DATEADD(minute, 12, DATEADD(hour, 9, DATEADD(day, 16, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (230, N'Dinh Van Yen', 'guest025@gmail.com', '86U-115.90', 1, 12, DATEADD(minute, 0, DATEADD(hour, 6, DATEADD(day, 0, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (231, N'Phan Thanh Linh', 'guest026@gmail.com', '38V-879.51', 1, 60, DATEADD(minute, 7, DATEADD(hour, 9, DATEADD(day, 1, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (232, N'Trinh Hoang Cuong', 'guest027@gmail.com', '81D-586.67', 1, 192, DATEADD(minute, 14, DATEADD(hour, 12, DATEADD(day, 2, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (233, N'Ninh Van Long', 'guest028@gmail.com', '62S-217.58', 1, 160, DATEADD(minute, 21, DATEADD(hour, 15, DATEADD(day, 3, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (234, N'Quach Thanh Uyen', 'guest029@gmail.com', '48X-869.77', 1, 11, DATEADD(minute, 28, DATEADD(hour, 18, DATEADD(day, 4, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (235, N'Ha Hoang Hung', 'guest030@gmail.com', '69I-679.52', 1, 99, DATEADD(minute, 35, DATEADD(hour, 6, DATEADD(day, 5, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (236, N'Nguyen Van An', 'guest031@gmail.com', '76X-823.26', 1, 93, DATEADD(minute, 42, DATEADD(hour, 9, DATEADD(day, 6, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (237, N'Pham Thanh Khang', 'guest032@gmail.com', '56K-803.47', 2, 291, DATEADD(minute, 49, DATEADD(hour, 12, DATEADD(day, 7, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (238, N'Dang Hoang Sang', 'guest033@gmail.com', '41G-171.35', 2, 194, DATEADD(minute, 56, DATEADD(hour, 15, DATEADD(day, 8, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (239, N'Ngo Van Dat', 'guest034@gmail.com', '30O-182.22', 2, 294, DATEADD(minute, 3, DATEADD(hour, 18, DATEADD(day, 9, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (240, N'Dinh Thanh Phong', 'guest035@gmail.com', '94V-769.77', 2, 255, DATEADD(minute, 10, DATEADD(hour, 6, DATEADD(day, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL);

INSERT INTO @seed_bookings (booking_id, customer_name, customer_email, license_plate, vehicle_type_id, slot_id, target_time, departure_time, status, cancellation_reason, edit_reason) VALUES
    (241, N'Phan Hoang Phuong', 'guest036@gmail.com', '47S-274.26', 2, 292, DATEADD(minute, 17, DATEADD(hour, 9, DATEADD(day, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (242, N'Trinh Van Phat', 'guest037@gmail.com', '10I-116.14', 2, 244, DATEADD(minute, 24, DATEADD(hour, 12, DATEADD(day, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (243, N'Ninh Thanh Bao', 'guest038@gmail.com', '44V-940.88', 2, 280, DATEADD(minute, 31, DATEADD(hour, 15, DATEADD(day, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (244, N'Quach Hoang My', 'guest039@gmail.com', '59N-338.53', 3, 353, DATEADD(minute, 38, DATEADD(hour, 18, DATEADD(day, 14, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (245, N'Ha Van Dung', 'guest040@gmail.com', '53D-362.87', 3, 334, DATEADD(minute, 45, DATEADD(hour, 6, DATEADD(day, 15, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (246, N'Nguyen Thanh Nam', 'guest041@gmail.com', '70C-620.56', 3, 337, DATEADD(minute, 52, DATEADD(hour, 9, DATEADD(day, 16, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (247, N'Pham Hoang Vinh', 'guest042@gmail.com', '86W-182.60', 3, 357, DATEADD(minute, 59, DATEADD(hour, 12, DATEADD(day, 17, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (248, N'Dang Van Khanh', 'guest043@gmail.com', '49S-128.88', 3, 331, DATEADD(minute, 6, DATEADD(hour, 15, DATEADD(day, 18, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (249, N'Ngo Thanh Binh', 'guest044@gmail.com', '63I-734.30', 3, 338, DATEADD(minute, 13, DATEADD(hour, 18, DATEADD(day, 19, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (250, N'Dinh Hoang Lan', 'guest045@gmail.com', '36Q-681.17', 3, 327, DATEADD(minute, 20, DATEADD(hour, 6, DATEADD(day, 0, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (251, N'Phan Van Tam', 'guest046@gmail.com', '25Y-472.66', 3, 332, DATEADD(minute, 27, DATEADD(hour, 9, DATEADD(day, 1, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (252, N'Trinh Thanh Ha', 'guest047@gmail.com', '16W-956.30', 1, 561, DATEADD(minute, 34, DATEADD(hour, 12, DATEADD(day, 2, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (253, N'Ninh Hoang Quyen', 'guest048@gmail.com', '57U-412.40', 1, 492, DATEADD(minute, 41, DATEADD(hour, 15, DATEADD(day, 3, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (254, N'Quach Van Giang', 'guest049@gmail.com', '61L-921.90', 1, 394, DATEADD(minute, 48, DATEADD(hour, 18, DATEADD(day, 4, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (255, N'Ha Thanh Quan', 'guest050@gmail.com', '52R-144.71', 1, 518, DATEADD(minute, 55, DATEADD(hour, 6, DATEADD(day, 5, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (256, N'Nguyen Hoang Chi', 'guest051@gmail.com', '33N-211.40', 1, 503, DATEADD(minute, 2, DATEADD(hour, 9, DATEADD(day, 6, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (257, N'Pham Van Nga', 'guest052@gmail.com', '88S-966.91', 1, 543, DATEADD(minute, 9, DATEADD(hour, 12, DATEADD(day, 7, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (258, N'Dang Thanh Em', 'guest053@gmail.com', '72N-268.78', 1, 373, DATEADD(minute, 16, DATEADD(hour, 15, DATEADD(day, 8, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (259, N'Ngo Hoang Oanh', 'guest054@gmail.com', '79L-111.20', 1, 488, DATEADD(minute, 23, DATEADD(hour, 18, DATEADD(day, 9, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (260, N'Dinh Van Yen', 'guest055@gmail.com', '38T-517.25', 2, 591, DATEADD(minute, 30, DATEADD(hour, 6, DATEADD(day, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (261, N'Phan Thanh Linh', 'guest056@gmail.com', '16P-121.61', 2, 678, DATEADD(minute, 37, DATEADD(hour, 9, DATEADD(day, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (262, N'Trinh Hoang Cuong', 'guest057@gmail.com', '70H-970.35', 2, 671, DATEADD(minute, 44, DATEADD(hour, 12, DATEADD(day, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (263, N'Ninh Van Long', 'guest058@gmail.com', '55F-487.38', 2, 652, DATEADD(minute, 51, DATEADD(hour, 15, DATEADD(day, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (264, N'Quach Thanh Uyen', 'guest059@gmail.com', '66A-893.36', 2, 565, DATEADD(minute, 58, DATEADD(hour, 18, DATEADD(day, 14, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (265, N'Ha Hoang Hung', 'guest060@gmail.com', '19N-221.85', 2, 568, DATEADD(minute, 5, DATEADD(hour, 6, DATEADD(day, 15, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (266, N'Nguyen Van An', 'guest061@gmail.com', '25H-542.68', 2, 569, DATEADD(minute, 12, DATEADD(hour, 9, DATEADD(day, 16, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (267, N'Pham Thanh Khang', 'guest062@gmail.com', '14H-584.50', 3, 715, DATEADD(minute, 19, DATEADD(hour, 12, DATEADD(day, 17, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (268, N'Dang Hoang Sang', 'guest063@gmail.com', '57Z-242.58', 3, 699, DATEADD(minute, 26, DATEADD(hour, 15, DATEADD(day, 18, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (269, N'Ngo Van Dat', 'guest064@gmail.com', '32M-871.78', 3, 693, DATEADD(minute, 33, DATEADD(hour, 18, DATEADD(day, 19, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (270, N'Dinh Thanh Phong', 'guest065@gmail.com', '55U-110.26', 3, 729, DATEADD(minute, 40, DATEADD(hour, 6, DATEADD(day, 0, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (271, N'Phan Hoang Phuong', 'guest066@gmail.com', '85I-779.68', 3, 733, DATEADD(minute, 47, DATEADD(hour, 9, DATEADD(day, 1, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (272, N'Trinh Van Phat', 'guest067@gmail.com', '36E-982.80', 3, 709, DATEADD(minute, 54, DATEADD(hour, 12, DATEADD(day, 2, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (273, N'Ninh Thanh Bao', 'guest068@gmail.com', '40J-204.16', 3, 716, DATEADD(minute, 1, DATEADD(hour, 15, DATEADD(day, 3, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL),
    (274, N'Quach Hoang My', 'guest069@gmail.com', '58M-699.16', 3, 692, DATEADD(minute, 8, DATEADD(hour, 18, DATEADD(day, 4, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'ACTIVE', NULL, NULL);

-- Create GUEST customer accounts for booking emails not already registered
INSERT INTO dbo.customer (account_type, name, email, password_hash, status, failed_attempts)
SELECT 'GUEST', MIN(sb.customer_name), sb.customer_email, NULL, 'ACTIVE', 0
FROM @seed_bookings sb
WHERE NOT EXISTS (SELECT 1 FROM dbo.customer c WHERE c.email = sb.customer_email)
GROUP BY sb.customer_email;

-- Register canonical vehicles for plates not yet in dbo.vehicle
INSERT INTO dbo.vehicle (customer_id, vehicle_type_id, license_plate)
SELECT MIN(c.customer_id), MIN(sb.vehicle_type_id), sb.license_plate
FROM @seed_bookings sb
JOIN dbo.customer c ON c.email = sb.customer_email
WHERE NOT EXISTS (SELECT 1 FROM dbo.vehicle v WHERE v.license_plate = sb.license_plate)
GROUP BY sb.license_plate;

SET IDENTITY_INSERT dbo.booking ON;
INSERT INTO dbo.booking (booking_id, customer_id, vehicle_id, slot_id, source_type, target_time, departure_time, status, cancellation_reason, edit_reason)
SELECT
    sb.booking_id,
    c.customer_id,
    v.vehicle_id,
    sb.slot_id,
    'CUSTOMER',
    sb.target_time,
    COALESCE(sb.departure_time, DATEADD(hour, 2, sb.target_time)),
    sb.status,
    sb.cancellation_reason,
    sb.edit_reason
FROM @seed_bookings sb
JOIN dbo.customer c ON c.email = sb.customer_email
JOIN dbo.vehicle  v ON v.license_plate = sb.license_plate
ORDER BY sb.booking_id;
SET IDENTITY_INSERT dbo.booking OFF;

-- Keep occupied demo sessions (81..132 except overstay demo 85) with a future expected departure
UPDATE dbo.booking
SET departure_time = DATEADD(hour, 2, CAST(SYSDATETIME() AS DATETIME2(0)))
WHERE booking_id BETWEEN 81 AND 132
  AND booking_id <> 85
  AND status = 'CHECKED_IN';
GO

-- =====================================================================
-- 11. Monthly Pass Plans, Monthly Passes & Term-1 Renewal Snapshots
-- =====================================================================
SET IDENTITY_INSERT dbo.monthly_pass_plan ON;
INSERT INTO dbo.monthly_pass_plan (plan_id, plan_name, vehicle_type_id, area_id, monthly_price, description, is_active) VALUES
    (1, N'Monthly Motorbike Pass',   1, NULL,  150000, N'Monthly pass for motorbikes, valid across all building floors', 1),
    (2, N'Monthly Sedan Pass',       2, 3,    1200000, N'Monthly pass for 4-5 seat sedans', 1),
    (3, N'Monthly SUV / Truck Pass', 3, 5,    1800000, N'Monthly pass for SUVs and large vehicles', 1);
SET IDENTITY_INSERT dbo.monthly_pass_plan OFF;

SET IDENTITY_INSERT dbo.monthly_pass ON;
INSERT INTO dbo.monthly_pass (pass_id, pass_code, customer_id, vehicle_id, plan_id, start_date, end_date, status) VALUES
    (1, 'MP-202608-0001',  2, 1, 2, CAST(DATEADD(day, -10, SYSDATETIME()) AS DATE), CAST(DATEADD(day, 20, SYSDATETIME()) AS DATE), 'ACTIVE'),
    (2, 'MP-202607-0002', 13, 6, 3, CAST(DATEADD(day, -35, SYSDATETIME()) AS DATE), CAST(DATEADD(day, -5, SYSDATETIME()) AS DATE), 'EXPIRED'),
    (3, 'MP-202608-0003',  9, 2, 1, CAST(DATEADD(day,  -2, SYSDATETIME()) AS DATE), CAST(DATEADD(day, 28, SYSDATETIME()) AS DATE), 'ACTIVE');
SET IDENTITY_INSERT dbo.monthly_pass OFF;

SET IDENTITY_INSERT dbo.monthly_pass_renewal ON;
INSERT INTO dbo.monthly_pass_renewal (renewal_id, pass_id, previous_end_date, new_end_date, price_snapshot) VALUES
    (1, 1, NULL, CAST(DATEADD(day, 20, SYSDATETIME()) AS DATE), 1200000),
    (2, 2, NULL, CAST(DATEADD(day, -5, SYSDATETIME()) AS DATE), 1800000),
    (3, 3, NULL, CAST(DATEADD(day, 28, SYSDATETIME()) AS DATE),  150000);
SET IDENTITY_INSERT dbo.monthly_pass_renewal OFF;
GO

-- =====================================================================
-- 12. Tickets (64 seeded sessions) & Slot Occupancy Sync
-- =====================================================================
SET IDENTITY_INSERT dbo.ticket ON;
INSERT INTO dbo.ticket (ticket_id, booking_id, vehicle_id, ticket_type, ticket_code, qr_code, entry_time, check_out_time, check_in_by_staff_id, check_out_by_staff_id, status)
SELECT
    src.ticket_id, src.booking_id, COALESCE(src.vehicle_id, b.vehicle_id), 'BOOKING',
    src.ticket_code, src.qr_code, CAST(src.entry_time AS DATETIME2(0)), CAST(src.check_out_time AS DATETIME2(0)),
    src.check_in_by_staff_id, src.check_out_by_staff_id, src.status
FROM (VALUES
    ( 1,   2, 1, DATEADD(hour, -5, SYSDATETIME()), DATEADD(hour, -1, SYSDATETIME()), 1, 1, 'SEED0001', 'qr_001', 'CHECKED_OUT'),
    ( 2,   9, 2, DATEADD(hour, -10, SYSDATETIME()), DATEADD(hour, -2, SYSDATETIME()), 2, 2, 'SEED0002', 'qr_002', 'CHECKED_OUT'),
    ( 3,  10, 3, DATEADD(day, -1, SYSDATETIME()), DATEADD(hour, -5, SYSDATETIME()), 3, 3, 'SEED0003', 'qr_003', 'CHECKED_OUT'),
    ( 4,  11, 4, DATEADD(day, -2, SYSDATETIME()), DATEADD(day, -2, DATEADD(hour, 4, SYSDATETIME())), 3, 5, 'SEED0004', 'qr_004', 'CHECKED_OUT'),
    ( 5,  12, 5, DATEADD(day, -3, SYSDATETIME()), DATEADD(day, -3, DATEADD(hour, 7, SYSDATETIME())), 5, 6, 'SEED0005', 'qr_005', 'CHECKED_OUT'),
    ( 6,  13, 6, DATEADD(day, -4, SYSDATETIME()), DATEADD(day, -4, DATEADD(hour, 10, SYSDATETIME())), 6, 7, 'SEED0006', 'qr_006', 'CHECKED_OUT'),
    ( 7,  14, 7, DATEADD(day, -5, SYSDATETIME()), DATEADD(day, -5, DATEADD(hour, 6, SYSDATETIME())), 7, 3, 'SEED0007', 'qr_007', 'CHECKED_OUT'),
    ( 8,  15, 8, DATEADD(day, -6, SYSDATETIME()), DATEADD(day, -6, DATEADD(hour, 8, SYSDATETIME())), 3, 5, 'SEED0008', 'qr_008', 'CHECKED_OUT'),
    ( 9,  16, 9, DATEADD(day, -7, SYSDATETIME()), DATEADD(day, -7, DATEADD(hour, 3, SYSDATETIME())), 5, 6, 'SEED0009', 'qr_009', 'CHECKED_OUT'),
    (10,  17, 10, DATEADD(day, -8, SYSDATETIME()), DATEADD(day, -8, DATEADD(hour, 5, SYSDATETIME())), 6, 7, 'SEED0010', 'qr_010', 'CHECKED_OUT'),
    (11,  18, 11, DATEADD(hour, -4, SYSDATETIME()), NULL, 7, NULL, 'SEED0011', 'qr_011', 'CHECKED_IN'),
    (12,  19, 12, DATEADD(hour, -2, SYSDATETIME()), NULL, 3, NULL, 'SEED0012', 'qr_012', 'CHECKED_IN'),
    (13,  81, NULL, DATEADD(minute, -171, SYSDATETIME()), NULL, 13, NULL, 'SEED0013', 'qr_occ_81', 'CHECKED_IN'),
    (14,  82, NULL, DATEADD(minute, -202, SYSDATETIME()), NULL, 14, NULL, 'SEED0014', 'qr_occ_82', 'CHECKED_IN'),
    (15,  83, NULL, DATEADD(minute, -233, SYSDATETIME()), NULL, 15, NULL, 'SEED0015', 'qr_occ_83', 'CHECKED_IN'),
    (16,  84, NULL, DATEADD(minute, -264, SYSDATETIME()), NULL, 16, NULL, 'SEED0016', 'qr_occ_84', 'CHECKED_IN'),
    (17,  85, NULL, DATEADD(minute, -1770, SYSDATETIME()), NULL, 12, NULL, 'SEED0017', 'qr_occ_85', 'CHECKED_IN'),
    (18,  86, NULL, DATEADD(minute, -326, SYSDATETIME()), NULL, 13, NULL, 'SEED0018', 'qr_occ_86', 'CHECKED_IN'),
    (19,  87, NULL, DATEADD(minute, -357, SYSDATETIME()), NULL, 14, NULL, 'SEED0019', 'qr_occ_87', 'CHECKED_IN'),
    (20,  88, NULL, DATEADD(minute, -388, SYSDATETIME()), NULL, 15, NULL, 'SEED0020', 'qr_occ_88', 'CHECKED_IN'),
    (21,  89, NULL, DATEADD(minute, -419, SYSDATETIME()), NULL, 16, NULL, 'SEED0021', 'qr_occ_89', 'CHECKED_IN'),
    (22,  90, NULL, DATEADD(minute, -450, SYSDATETIME()), NULL, 12, NULL, 'SEED0022', 'qr_occ_90', 'CHECKED_IN'),
    (23,  91, NULL, DATEADD(minute, -481, SYSDATETIME()), NULL, 13, NULL, 'SEED0023', 'qr_occ_91', 'CHECKED_IN'),
    (24,  92, NULL, DATEADD(minute, -512, SYSDATETIME()), NULL, 14, NULL, 'SEED0024', 'qr_occ_92', 'CHECKED_IN'),
    (25,  93, NULL, DATEADD(minute, -543, SYSDATETIME()), NULL, 15, NULL, 'SEED0025', 'qr_occ_93', 'CHECKED_IN'),
    (26,  94, NULL, DATEADD(minute, -574, SYSDATETIME()), NULL, 16, NULL, 'SEED0026', 'qr_occ_94', 'CHECKED_IN'),
    (27,  95, NULL, DATEADD(minute, -605, SYSDATETIME()), NULL, 12, NULL, 'SEED0027', 'qr_occ_95', 'CHECKED_IN'),
    (28,  96, NULL, DATEADD(minute, -636, SYSDATETIME()), NULL, 13, NULL, 'SEED0028', 'qr_occ_96', 'CHECKED_IN'),
    (29,  97, NULL, DATEADD(minute, -67, SYSDATETIME()), NULL, 14, NULL, 'SEED0029', 'qr_occ_97', 'CHECKED_IN'),
    (30,  98, NULL, DATEADD(minute, -98, SYSDATETIME()), NULL, 15, NULL, 'SEED0030', 'qr_occ_98', 'CHECKED_IN'),
    (31,  99, NULL, DATEADD(minute, -129, SYSDATETIME()), NULL, 16, NULL, 'SEED0031', 'qr_occ_99', 'CHECKED_IN'),
    (32, 100, NULL, DATEADD(minute, -160, SYSDATETIME()), NULL, 12, NULL, 'SEED0032', 'qr_occ_100', 'CHECKED_IN'),
    (33, 101, NULL, DATEADD(minute, -191, SYSDATETIME()), NULL, 13, NULL, 'SEED0033', 'qr_occ_101', 'CHECKED_IN'),
    (34, 102, NULL, DATEADD(minute, -222, SYSDATETIME()), NULL, 14, NULL, 'SEED0034', 'qr_occ_102', 'CHECKED_IN'),
    (35, 103, NULL, DATEADD(minute, -253, SYSDATETIME()), NULL, 15, NULL, 'SEED0035', 'qr_occ_103', 'CHECKED_IN'),
    (36, 104, NULL, DATEADD(minute, -284, SYSDATETIME()), NULL, 16, NULL, 'SEED0036', 'qr_occ_104', 'CHECKED_IN'),
    (37, 105, NULL, DATEADD(minute, -315, SYSDATETIME()), NULL, 12, NULL, 'SEED0037', 'qr_occ_105', 'CHECKED_IN'),
    (38, 106, NULL, DATEADD(minute, -346, SYSDATETIME()), NULL, 13, NULL, 'SEED0038', 'qr_occ_106', 'CHECKED_IN'),
    (39, 107, NULL, DATEADD(minute, -377, SYSDATETIME()), NULL, 14, NULL, 'SEED0039', 'qr_occ_107', 'CHECKED_IN'),
    (40, 108, NULL, DATEADD(minute, -408, SYSDATETIME()), NULL, 15, NULL, 'SEED0040', 'qr_occ_108', 'CHECKED_IN'),
    (41, 109, NULL, DATEADD(minute, -439, SYSDATETIME()), NULL, 16, NULL, 'SEED0041', 'qr_occ_109', 'CHECKED_IN'),
    (42, 110, NULL, DATEADD(minute, -470, SYSDATETIME()), NULL, 12, NULL, 'SEED0042', 'qr_occ_110', 'CHECKED_IN'),
    (43, 111, NULL, DATEADD(minute, -501, SYSDATETIME()), NULL, 13, NULL, 'SEED0043', 'qr_occ_111', 'CHECKED_IN'),
    (44, 112, NULL, DATEADD(minute, -532, SYSDATETIME()), NULL, 14, NULL, 'SEED0044', 'qr_occ_112', 'CHECKED_IN'),
    (45, 113, NULL, DATEADD(minute, -563, SYSDATETIME()), NULL, 15, NULL, 'SEED0045', 'qr_occ_113', 'CHECKED_IN'),
    (46, 114, NULL, DATEADD(minute, -594, SYSDATETIME()), NULL, 16, NULL, 'SEED0046', 'qr_occ_114', 'CHECKED_IN'),
    (47, 115, NULL, DATEADD(minute, -625, SYSDATETIME()), NULL, 12, NULL, 'SEED0047', 'qr_occ_115', 'CHECKED_IN'),
    (48, 116, NULL, DATEADD(minute, -656, SYSDATETIME()), NULL, 13, NULL, 'SEED0048', 'qr_occ_116', 'CHECKED_IN'),
    (49, 117, NULL, DATEADD(minute, -87, SYSDATETIME()), NULL, 14, NULL, 'SEED0049', 'qr_occ_117', 'CHECKED_IN'),
    (50, 118, NULL, DATEADD(minute, -118, SYSDATETIME()), NULL, 15, NULL, 'SEED0050', 'qr_occ_118', 'CHECKED_IN'),
    (51, 119, NULL, DATEADD(minute, -149, SYSDATETIME()), NULL, 16, NULL, 'SEED0051', 'qr_occ_119', 'CHECKED_IN'),
    (52, 120, NULL, DATEADD(minute, -180, SYSDATETIME()), NULL, 12, NULL, 'SEED0052', 'qr_occ_120', 'CHECKED_IN'),
    (53, 121, NULL, DATEADD(minute, -211, SYSDATETIME()), NULL, 13, NULL, 'SEED0053', 'qr_occ_121', 'CHECKED_IN'),
    (54, 122, NULL, DATEADD(minute, -242, SYSDATETIME()), NULL, 14, NULL, 'SEED0054', 'qr_occ_122', 'CHECKED_IN'),
    (55, 123, NULL, DATEADD(minute, -273, SYSDATETIME()), NULL, 15, NULL, 'SEED0055', 'qr_occ_123', 'CHECKED_IN'),
    (56, 124, NULL, DATEADD(minute, -304, SYSDATETIME()), NULL, 16, NULL, 'SEED0056', 'qr_occ_124', 'CHECKED_IN'),
    (57, 125, NULL, DATEADD(minute, -335, SYSDATETIME()), NULL, 12, NULL, 'SEED0057', 'qr_occ_125', 'CHECKED_IN'),
    (58, 126, NULL, DATEADD(minute, -366, SYSDATETIME()), NULL, 13, NULL, 'SEED0058', 'qr_occ_126', 'CHECKED_IN'),
    (59, 127, NULL, DATEADD(minute, -397, SYSDATETIME()), NULL, 14, NULL, 'SEED0059', 'qr_occ_127', 'CHECKED_IN'),
    (60, 128, NULL, DATEADD(minute, -428, SYSDATETIME()), NULL, 15, NULL, 'SEED0060', 'qr_occ_128', 'CHECKED_IN'),
    (61, 129, NULL, DATEADD(minute, -459, SYSDATETIME()), NULL, 16, NULL, 'SEED0061', 'qr_occ_129', 'CHECKED_IN'),
    (62, 130, NULL, DATEADD(minute, -490, SYSDATETIME()), NULL, 12, NULL, 'SEED0062', 'qr_occ_130', 'CHECKED_IN'),
    (63, 131, NULL, DATEADD(minute, -521, SYSDATETIME()), NULL, 13, NULL, 'SEED0063', 'qr_occ_131', 'CHECKED_IN'),
    (64, 132, NULL, DATEADD(minute, -552, SYSDATETIME()), NULL, 14, NULL, 'SEED0064', 'qr_occ_132', 'CHECKED_IN')
) AS src(ticket_id, booking_id, vehicle_id, entry_time, check_out_time, check_in_by_staff_id, check_out_by_staff_id, ticket_code, qr_code, status)
JOIN dbo.booking b ON b.booking_id = src.booking_id;
SET IDENTITY_INSERT dbo.ticket OFF;

UPDATE dbo.booking SET status = 'COMPLETED'  WHERE booking_id IN (2, 9, 10, 11, 12, 13, 14, 15, 16, 17);
UPDATE dbo.booking SET status = 'CHECKED_IN' WHERE booking_id IN (18, 19);

UPDATE s
SET s.status = 'OCCUPIED'
FROM dbo.parking_slot s
WHERE EXISTS (
    SELECT 1
    FROM dbo.booking b
    JOIN dbo.ticket t ON t.booking_id = b.booking_id
    WHERE b.slot_id = s.slot_id
      AND t.entry_time IS NOT NULL
      AND t.check_out_time IS NULL
);
GO

-- =====================================================================
-- 13. Unified Financial Ledger (Payments, Pass Charges, Exceptions & Refunds)
-- =====================================================================
SET IDENTITY_INSERT dbo.payment ON;
INSERT INTO dbo.payment (payment_id, ticket_id, pass_renewal_id, payment_method_id, revenue_source, transaction_type, base_fee, discount, payment_time, status) VALUES
    -- Ticket charges (1..12)
    ( 1,  1, NULL, 1, 'STANDARD_BOOKING', 'CHARGE',   50000,    0, DATEADD(hour, -1, SYSDATETIME()), 'VERIFIED'),
    ( 2,  2, NULL, 2, 'STANDARD_BOOKING', 'CHARGE',   80000,    0, DATEADD(hour, -2, SYSDATETIME()), 'VERIFIED'),
    ( 3,  3, NULL, 1, 'STANDARD_BOOKING', 'CHARGE',  100000,    0, DATEADD(hour, -5, SYSDATETIME()), 'VERIFIED'),
    ( 4,  4, NULL, 1, 'STANDARD_BOOKING', 'CHARGE',   20000,    0, DATEADD(day,  -2, SYSDATETIME()), 'VERIFIED'),
    ( 5,  5, NULL, 2, 'STANDARD_BOOKING', 'CHARGE',   28000, 3000, DATEADD(day,  -3, SYSDATETIME()), 'VERIFIED'),
    ( 6,  6, NULL, 2, 'STANDARD_BOOKING', 'CHARGE',   58000,    0, DATEADD(day,  -4, SYSDATETIME()), 'VERIFIED'),
    ( 7,  7, NULL, 1, 'STANDARD_BOOKING', 'CHARGE',   50000, 5000, DATEADD(day,  -5, SYSDATETIME()), 'VERIFIED'),
    ( 8,  8, NULL, 2, 'STANDARD_BOOKING', 'CHARGE',   40000,    0, DATEADD(day,  -6, SYSDATETIME()), 'VERIFIED'),
    ( 9,  9, NULL, 1, 'STANDARD_BOOKING', 'CHARGE',   18000,    0, DATEADD(day,  -7, SYSDATETIME()), 'VERIFIED'),
    (10, 10, NULL, 2, 'STANDARD_BOOKING', 'CHARGE',   20000, 2000, DATEADD(day,  -8, SYSDATETIME()), 'VERIFIED'),
    (11, 11, NULL, 2, 'STANDARD_BOOKING', 'CHARGE',   16000,    0, DATEADD(hour, -1, SYSDATETIME()), 'PENDING'),
    (12, 12, NULL, 1, 'STANDARD_BOOKING', 'CHARGE',   12000,    0, SYSDATETIME(),                    'PENDING'),
    -- Monthly pass Term-1 charges (13..15)
    (13, NULL, 1, 2, 'MONTHLY_PASS', 'CHARGE', 1200000, 0, DATEADD(day, -10, SYSDATETIME()), 'VERIFIED'),
    (14, NULL, 2, 2, 'MONTHLY_PASS', 'CHARGE', 1800000, 0, DATEADD(day, -35, SYSDATETIME()), 'VERIFIED'),
    (15, NULL, 3, 1, 'MONTHLY_PASS', 'CHARGE',  150000, 0, DATEADD(day,  -2, SYSDATETIME()), 'VERIFIED');
SET IDENTITY_INSERT dbo.payment OFF;

SET IDENTITY_INSERT dbo.operational_exception ON;
INSERT INTO dbo.operational_exception
    (exception_id, booking_id, ticket_id, payment_id, exception_category, exception_type, title,
     original_amount, refund_amount, refund_reason, priority, status, retry_count, created_by_staff_id, created_at, updated_at, resolved_at)
VALUES
    (1,  2, NULL, 2, 'REFUND', 'customer_cancellation', N'Refund of booking #2',  80000, 80000, N'Customer refunded before arrival time (100% refund)',                       'MEDIUM', 'RESOLVED',  0, 1,    DATEADD(hour, -3, SYSDATETIME()), DATEADD(hour, -3, SYSDATETIME()), DATEADD(hour, -3, SYSDATETIME())),
    (2,  6, NULL, 6, 'REFUND', 'auto_cancelled',        N'Refund of booking #6',  58000,     0, N'Customer did not cancel before arrival or check-in time; booking auto-canceled','MEDIUM', 'CANCELLED', 0, NULL, DATEADD(day,  -1, SYSDATETIME()), DATEADD(day,  -1, SYSDATETIME()), NULL),
    (3, 10, NULL, 3, 'REFUND', 'customer_cancellation', N'Refund of booking #10',100000, 75000, N'Customer refunded before arrival time (75% refund)',                        'MEDIUM', 'RESOLVED',  0, NULL, DATEADD(day,  -2, SYSDATETIME()), DATEADD(day,  -2, SYSDATETIME()), DATEADD(day,  -2, SYSDATETIME()));
SET IDENTITY_INSERT dbo.operational_exception OFF;

SET IDENTITY_INSERT dbo.payment ON;
INSERT INTO dbo.payment (payment_id, parent_payment_id, exception_id, payment_method_id, revenue_source, transaction_type, base_fee, discount, payment_time, status, note) VALUES
    (16, 2, 1, 2, 'REFUND', 'REFUND', 80000, 0, DATEADD(hour, -3, SYSDATETIME()), 'REFUNDED', N'100% cancellation refund for booking #2'),
    (17, 3, 3, 2, 'REFUND', 'REFUND', 75000, 0, DATEADD(day,  -2, SYSDATETIME()), 'REFUNDED', N'75% cancellation refund for booking #10');
SET IDENTITY_INSERT dbo.payment OFF;
GO

-- =====================================================================
-- 14. Support Cases (74 Feedback items) & Case Attachments (15 files)
-- =====================================================================
SET IDENTITY_INSERT dbo.support_case ON;
INSERT INTO dbo.support_case (case_id, case_category, customer_id, guest_name, guest_email, guest_plate, case_type, content, priority, status, staff_note, created_at, updated_at, resolved_at) VALUES
    ( 1, 'FEEDBACK', 1, NULL, NULL, NULL, 'Wrong Fee', N'Charged more than expected for my parking session.', 'MEDIUM', 'IN_PROGRESS', N'Support team is reviewing this feedback.', DATEADD(hour, -5, SYSDATETIME()), DATEADD(hour, -5, SYSDATETIME()), NULL),
    ( 2, 'FEEDBACK', 2, NULL, NULL, NULL, 'Occupied Slot', N'Found another motorbike parked in my reserved slot.', 'LOW', 'REJECTED', N'Reviewed and dismissed; not actionable.', DATEADD(hour, -10, SYSDATETIME()), DATEADD(hour, -10, SYSDATETIME()), DATEADD(hour, -10, SYSDATETIME())),
    ( 3, 'FEEDBACK', 3, NULL, NULL, NULL, 'Staff Conduct', N'Check-in was quick and the staff were very helpful.', 'HIGH', 'RESOLVED', N'Issue confirmed and resolved; customer notified via email.', DATEADD(hour, -15, SYSDATETIME()), DATEADD(hour, -15, SYSDATETIME()), DATEADD(hour, -15, SYSDATETIME())),
    ( 4, 'FEEDBACK', 4, NULL, NULL, NULL, 'Facility Condition', N'The lighting near my zone is too dim at night.', 'CRITICAL', 'OPEN', NULL, DATEADD(hour, -20, SYSDATETIME()), DATEADD(hour, -20, SYSDATETIME()), NULL),
    ( 5, 'FEEDBACK', 5, NULL, NULL, NULL, 'Other', N'Please add more signs near the entrance.', 'MEDIUM', 'IN_PROGRESS', N'Support team is reviewing this feedback.', DATEADD(hour, -25, SYSDATETIME()), DATEADD(hour, -25, SYSDATETIME()), NULL),
    ( 6, 'FEEDBACK', 6, NULL, NULL, NULL, 'Wrong Fee', N'The weekend rate was not clear before I confirmed the booking.', 'LOW', 'REJECTED', N'Reviewed and dismissed; not actionable.', DATEADD(hour, -30, SYSDATETIME()), DATEADD(hour, -30, SYSDATETIME()), DATEADD(hour, -30, SYSDATETIME())),
    ( 7, 'FEEDBACK', 7, NULL, NULL, NULL, 'Occupied Slot', N'My assigned slot was already taken when I arrived.', 'HIGH', 'RESOLVED', N'Issue confirmed and resolved; customer notified via email.', DATEADD(hour, -35, SYSDATETIME()), DATEADD(hour, -35, SYSDATETIME()), DATEADD(hour, -35, SYSDATETIME())),
    ( 8, 'FEEDBACK', 8, NULL, NULL, NULL, 'Staff Conduct', N'The check-in staff was helpful and courteous.', 'CRITICAL', 'OPEN', NULL, DATEADD(hour, -40, SYSDATETIME()), DATEADD(hour, -40, SYSDATETIME()), NULL),
    ( 9, 'FEEDBACK', 9, NULL, NULL, NULL, 'Facility Condition', N'Floor markings in my zone are faded and hard to see.', 'MEDIUM', 'IN_PROGRESS', N'Support team is reviewing this feedback.', DATEADD(hour, -45, SYSDATETIME()), DATEADD(hour, -45, SYSDATETIME()), NULL),
    (10, 'FEEDBACK', 10, NULL, NULL, NULL, 'Other', N'The QR scanner needed several attempts to read my code.', 'LOW', 'REJECTED', N'Reviewed and dismissed; not actionable.', DATEADD(hour, -50, SYSDATETIME()), DATEADD(hour, -50, SYSDATETIME()), DATEADD(hour, -50, SYSDATETIME())),
    (11, 'FEEDBACK', 11, NULL, NULL, NULL, 'Wrong Fee', N'I was billed for a full hour even though I parked under 20 minutes.', 'MEDIUM', 'IN_PROGRESS', N'Support team is reviewing this feedback.', DATEADD(hour, -55, SYSDATETIME()), DATEADD(hour, -55, SYSDATETIME()), NULL),
    (12, 'FEEDBACK', 12, NULL, NULL, NULL, 'Occupied Slot', N'A car without a booking was parked in my slot.', 'LOW', 'REJECTED', N'Reviewed and dismissed; not actionable.', DATEADD(hour, -60, SYSDATETIME()), DATEADD(hour, -60, SYSDATETIME()), DATEADD(hour, -60, SYSDATETIME())),
    (13, 'FEEDBACK', 13, NULL, NULL, NULL, 'Staff Conduct', N'Staff responded slowly at the payment counter.', 'HIGH', 'RESOLVED', N'Issue confirmed and resolved; customer notified via email.', DATEADD(hour, -65, SYSDATETIME()), DATEADD(hour, -65, SYSDATETIME()), DATEADD(hour, -65, SYSDATETIME())),
    (14, 'FEEDBACK', 14, NULL, NULL, NULL, 'Facility Condition', N'Some ceiling lights on floor 3 are flickering.', 'CRITICAL', 'OPEN', NULL, DATEADD(hour, -70, SYSDATETIME()), DATEADD(hour, -70, SYSDATETIME()), NULL),
    (15, 'FEEDBACK', 15, NULL, NULL, NULL, 'Other', N'Please add more directional signs near the elevator.', 'MEDIUM', 'IN_PROGRESS', N'Support team is reviewing this feedback.', DATEADD(hour, -75, SYSDATETIME()), DATEADD(hour, -75, SYSDATETIME()), NULL),
    (16, 'FEEDBACK', 16, NULL, NULL, NULL, 'Wrong Fee', N'The overnight surcharge seems higher than the advertised price.', 'LOW', 'REJECTED', N'Reviewed and dismissed; not actionable.', DATEADD(hour, -80, SYSDATETIME()), DATEADD(hour, -80, SYSDATETIME()), DATEADD(hour, -80, SYSDATETIME())),
    (17, 'FEEDBACK', 17, NULL, NULL, NULL, 'Occupied Slot', N'Slot was double-booked and I had to wait for a free one.', 'HIGH', 'RESOLVED', N'Issue confirmed and resolved; customer notified via email.', DATEADD(hour, -85, SYSDATETIME()), DATEADD(hour, -85, SYSDATETIME()), DATEADD(hour, -85, SYSDATETIME())),
    (18, 'FEEDBACK', 18, NULL, NULL, NULL, 'Staff Conduct', N'The gate staff greeted me politely and guided me well.', 'CRITICAL', 'OPEN', NULL, DATEADD(hour, -90, SYSDATETIME()), DATEADD(hour, -90, SYSDATETIME()), NULL),
    (19, 'FEEDBACK', 19, NULL, NULL, NULL, 'Facility Condition', N'The ramp surface is slippery when wet.', 'MEDIUM', 'IN_PROGRESS', N'Support team is reviewing this feedback.', DATEADD(hour, -95, SYSDATETIME()), DATEADD(hour, -95, SYSDATETIME()), NULL),
    (20, 'FEEDBACK', 20, NULL, NULL, NULL, 'Other', N'Would like a monthly pass reminder email before expiry.', 'LOW', 'REJECTED', N'Reviewed and dismissed; not actionable.', DATEADD(hour, -100, SYSDATETIME()), DATEADD(hour, -100, SYSDATETIME()), DATEADD(hour, -100, SYSDATETIME())),
    (21, 'FEEDBACK', 21, NULL, NULL, NULL, 'Wrong Fee', N'VNPay showed pending even though my bank deducted the amount.', 'MEDIUM', 'IN_PROGRESS', N'Support team is reviewing this feedback.', DATEADD(hour, -105, SYSDATETIME()), DATEADD(hour, -105, SYSDATETIME()), NULL),
    (22, 'FEEDBACK', 22, NULL, NULL, NULL, 'Occupied Slot', N'My reserved slot was occupied by an unknown vehicle.', 'LOW', 'REJECTED', N'Reviewed and dismissed; not actionable.', DATEADD(hour, -110, SYSDATETIME()), DATEADD(hour, -110, SYSDATETIME()), DATEADD(hour, -110, SYSDATETIME())),
    (23, 'FEEDBACK', 23, NULL, NULL, NULL, 'Staff Conduct', N'Support answered my call promptly and resolved the issue.', 'HIGH', 'RESOLVED', N'Issue confirmed and resolved; customer notified via email.', DATEADD(hour, -115, SYSDATETIME()), DATEADD(hour, -115, SYSDATETIME()), DATEADD(hour, -115, SYSDATETIME())),
    (24, 'FEEDBACK', 24, NULL, NULL, NULL, 'Facility Condition', N'The barrier at the exit was slow to lift.', 'CRITICAL', 'OPEN', NULL, DATEADD(hour, -120, SYSDATETIME()), DATEADD(hour, -120, SYSDATETIME()), NULL),
    (25, 'FEEDBACK', 25, NULL, NULL, NULL, 'Other', N'Please extend operating hours on public holidays.', 'MEDIUM', 'IN_PROGRESS', N'Support team is reviewing this feedback.', DATEADD(hour, -125, SYSDATETIME()), DATEADD(hour, -125, SYSDATETIME()), NULL),
    (26, 'FEEDBACK', 26, NULL, NULL, NULL, 'Wrong Fee', N'The first hour price did not match the displayed rate board.', 'LOW', 'REJECTED', N'Reviewed and dismissed; not actionable.', DATEADD(hour, -130, SYSDATETIME()), DATEADD(hour, -130, SYSDATETIME()), DATEADD(hour, -130, SYSDATETIME())),
    (27, 'FEEDBACK', 27, NULL, NULL, NULL, 'Occupied Slot', N'Another sedan was parked in my B1 slot.', 'HIGH', 'RESOLVED', N'Issue confirmed and resolved; customer notified via email.', DATEADD(hour, -135, SYSDATETIME()), DATEADD(hour, -135, SYSDATETIME()), DATEADD(hour, -135, SYSDATETIME())),
    (28, 'FEEDBACK', 28, NULL, NULL, NULL, 'Staff Conduct', N'Staff member was rude when I asked about the overstay fee.', 'CRITICAL', 'OPEN', NULL, DATEADD(hour, -140, SYSDATETIME()), DATEADD(hour, -140, SYSDATETIME()), NULL),
    (29, 'FEEDBACK', 29, NULL, NULL, NULL, 'Facility Condition', N'CCTV coverage seems missing in zone A2.', 'MEDIUM', 'IN_PROGRESS', N'Support team is reviewing this feedback.', DATEADD(hour, -145, SYSDATETIME()), DATEADD(hour, -145, SYSDATETIME()), NULL),
    (30, 'FEEDBACK', 30, NULL, NULL, NULL, 'Other', N'The mobile site is hard to use for rebooking.', 'LOW', 'REJECTED', N'Reviewed and dismissed; not actionable.', DATEADD(hour, -150, SYSDATETIME()), DATEADD(hour, -150, SYSDATETIME()), DATEADD(hour, -150, SYSDATETIME())),
    (31, 'FEEDBACK', 31, NULL, NULL, NULL, 'Wrong Fee', N'I was charged the SUV rate for a sedan.', 'MEDIUM', 'IN_PROGRESS', N'Support team is reviewing this feedback.', DATEADD(hour, -155, SYSDATETIME()), DATEADD(hour, -155, SYSDATETIME()), NULL),
    (32, 'FEEDBACK', 32, NULL, NULL, NULL, 'Occupied Slot', N'Walk-in vehicle occupied my pre-booked slot.', 'LOW', 'REJECTED', N'Reviewed and dismissed; not actionable.', DATEADD(hour, -160, SYSDATETIME()), DATEADD(hour, -160, SYSDATETIME()), DATEADD(hour, -160, SYSDATETIME())),
    (33, 'FEEDBACK', 33, NULL, NULL, NULL, 'Staff Conduct', N'The security guard was very attentive and helpful.', 'HIGH', 'RESOLVED', N'Issue confirmed and resolved; customer notified via email.', DATEADD(hour, -165, SYSDATETIME()), DATEADD(hour, -165, SYSDATETIME()), DATEADD(hour, -165, SYSDATETIME())),
    (34, 'FEEDBACK', 34, NULL, NULL, NULL, 'Facility Condition', N'Pothole near the level 2 ramp needs repair.', 'CRITICAL', 'OPEN', NULL, DATEADD(hour, -170, SYSDATETIME()), DATEADD(hour, -170, SYSDATETIME()), NULL),
    (35, 'FEEDBACK', 35, NULL, NULL, NULL, 'Other', N'Please add contactless payment at the exit gate.', 'MEDIUM', 'IN_PROGRESS', N'Support team is reviewing this feedback.', DATEADD(hour, -175, SYSDATETIME()), DATEADD(hour, -175, SYSDATETIME()), NULL),
    (36, 'FEEDBACK', 36, NULL, NULL, NULL, 'Wrong Fee', N'Late fee charged even though I exited within the grace period.', 'LOW', 'REJECTED', N'Reviewed and dismissed; not actionable.', DATEADD(hour, -180, SYSDATETIME()), DATEADD(hour, -180, SYSDATETIME()), DATEADD(hour, -180, SYSDATETIME())),
    (37, 'FEEDBACK', 37, NULL, NULL, NULL, 'Occupied Slot', N'Slot A1-020 had a motorbike already parked inside.', 'HIGH', 'RESOLVED', N'Issue confirmed and resolved; customer notified via email.', DATEADD(hour, -185, SYSDATETIME()), DATEADD(hour, -185, SYSDATETIME()), DATEADD(hour, -185, SYSDATETIME())),
    (38, 'FEEDBACK', 38, NULL, NULL, NULL, 'Staff Conduct', N'Cashier processed my payment quickly and politely.', 'CRITICAL', 'OPEN', NULL, DATEADD(hour, -190, SYSDATETIME()), DATEADD(hour, -190, SYSDATETIME()), NULL),
    (39, 'FEEDBACK', 39, NULL, NULL, NULL, 'Facility Condition', N'Water leaking from the ceiling near zone B2.', 'MEDIUM', 'IN_PROGRESS', N'Support team is reviewing this feedback.', DATEADD(hour, -195, SYSDATETIME()), DATEADD(hour, -195, SYSDATETIME()), NULL),
    (40, 'FEEDBACK', 40, NULL, NULL, NULL, 'Other', N'Need clearer instructions for first-time visitors.', 'LOW', 'REJECTED', N'Reviewed and dismissed; not actionable.', DATEADD(hour, -200, SYSDATETIME()), DATEADD(hour, -200, SYSDATETIME()), DATEADD(hour, -200, SYSDATETIME())),
    (41, 'FEEDBACK', 41, NULL, NULL, NULL, 'Wrong Fee', N'The day cap did not apply as advertised.', 'MEDIUM', 'IN_PROGRESS', N'Support team is reviewing this feedback.', DATEADD(hour, -205, SYSDATETIME()), DATEADD(hour, -205, SYSDATETIME()), NULL),
    (42, 'FEEDBACK', 42, NULL, NULL, NULL, 'Occupied Slot', N'Reserved slot was swapped without notice.', 'LOW', 'REJECTED', N'Reviewed and dismissed; not actionable.', DATEADD(hour, -210, SYSDATETIME()), DATEADD(hour, -210, SYSDATETIME()), DATEADD(hour, -210, SYSDATETIME())),
    (43, 'FEEDBACK', 43, NULL, NULL, NULL, 'Staff Conduct', N'Staff explained the refund policy clearly.', 'HIGH', 'RESOLVED', N'Issue confirmed and resolved; customer notified via email.', DATEADD(hour, -215, SYSDATETIME()), DATEADD(hour, -215, SYSDATETIME()), DATEADD(hour, -215, SYSDATETIME())),
    (44, 'FEEDBACK', 44, NULL, NULL, NULL, 'Facility Condition', N'Exit sign is broken and hard to read at night.', 'CRITICAL', 'OPEN', NULL, DATEADD(hour, -220, SYSDATETIME()), DATEADD(hour, -220, SYSDATETIME()), NULL),
    (45, 'FEEDBACK', 45, NULL, NULL, NULL, 'Other', N'Please add a feedback kiosk at the lobby.', 'MEDIUM', 'IN_PROGRESS', N'Support team is reviewing this feedback.', DATEADD(hour, -225, SYSDATETIME()), DATEADD(hour, -225, SYSDATETIME()), NULL),
    (46, 'FEEDBACK', 46, NULL, NULL, NULL, 'Wrong Fee', N'Discount was not applied to my monthly pass renewal.', 'LOW', 'REJECTED', N'Reviewed and dismissed; not actionable.', DATEADD(hour, -230, SYSDATETIME()), DATEADD(hour, -230, SYSDATETIME()), DATEADD(hour, -230, SYSDATETIME())),
    (47, 'FEEDBACK', 47, NULL, NULL, NULL, 'Occupied Slot', N'Found debris blocking my assigned slot.', 'HIGH', 'RESOLVED', N'Issue confirmed and resolved; customer notified via email.', DATEADD(hour, -235, SYSDATETIME()), DATEADD(hour, -235, SYSDATETIME()), DATEADD(hour, -235, SYSDATETIME())),
    (48, 'FEEDBACK', 48, NULL, NULL, NULL, 'Staff Conduct', N'Receptionist was friendly and quick to assist.', 'CRITICAL', 'OPEN', NULL, DATEADD(hour, -240, SYSDATETIME()), DATEADD(hour, -240, SYSDATETIME()), NULL),
    (49, 'FEEDBACK', 49, NULL, NULL, NULL, 'Facility Condition', N'Parking sensor in zone C1 gave false readings.', 'MEDIUM', 'IN_PROGRESS', N'Support team is reviewing this feedback.', DATEADD(hour, -245, SYSDATETIME()), DATEADD(hour, -245, SYSDATETIME()), NULL),
    (50, 'FEEDBACK', 50, NULL, NULL, NULL, 'Other', N'The booking confirmation email arrived late.', 'LOW', 'REJECTED', N'Reviewed and dismissed; not actionable.', DATEADD(hour, -250, SYSDATETIME()), DATEADD(hour, -250, SYSDATETIME()), DATEADD(hour, -250, SYSDATETIME())),
    (51, 'FEEDBACK', 1, NULL, NULL, NULL, 'Wrong Fee', N'My invoice shows an extra service charge I did not use.', 'MEDIUM', 'IN_PROGRESS', N'Support team is reviewing this feedback.', DATEADD(hour, -255, SYSDATETIME()), DATEADD(hour, -255, SYSDATETIME()), NULL),
    (52, 'FEEDBACK', 2, NULL, NULL, NULL, 'Occupied Slot', N'Slot occupied at check-in and I had to find another.', 'LOW', 'REJECTED', N'Reviewed and dismissed; not actionable.', DATEADD(hour, -260, SYSDATETIME()), DATEADD(hour, -260, SYSDATETIME()), DATEADD(hour, -260, SYSDATETIME())),
    (53, 'FEEDBACK', 3, NULL, NULL, NULL, 'Staff Conduct', N'Support staff followed up by phone after my complaint.', 'HIGH', 'RESOLVED', N'Issue confirmed and resolved; customer notified via email.', DATEADD(hour, -265, SYSDATETIME()), DATEADD(hour, -265, SYSDATETIME()), DATEADD(hour, -265, SYSDATETIME())),
    (54, 'FEEDBACK', 4, NULL, NULL, NULL, 'Facility Condition', N'The floor is dusty and needs cleaning.', 'CRITICAL', 'OPEN', NULL, DATEADD(hour, -270, SYSDATETIME()), DATEADD(hour, -270, SYSDATETIME()), NULL),
    (55, 'FEEDBACK', 5, NULL, NULL, NULL, 'Other', N'Please add EV charging spots.', 'MEDIUM', 'IN_PROGRESS', N'Support team is reviewing this feedback.', DATEADD(hour, -275, SYSDATETIME()), DATEADD(hour, -275, SYSDATETIME()), NULL),
    (56, 'FEEDBACK', 6, NULL, NULL, NULL, 'Wrong Fee', N'Charged the overnight rate before 22:00.', 'LOW', 'REJECTED', N'Reviewed and dismissed; not actionable.', DATEADD(hour, -280, SYSDATETIME()), DATEADD(hour, -280, SYSDATETIME()), DATEADD(hour, -280, SYSDATETIME())),
    (57, 'FEEDBACK', NULL, N'Nguyen Huu Thang', 'hthang@gmail.com', '86C-190.55', 'Occupied Slot', N'Guest slot I used was marked as reserved.', 'MEDIUM', 'IN_PROGRESS', N'Support team is reviewing this feedback.', DATEADD(hour, -285, SYSDATETIME()), DATEADD(hour, -285, SYSDATETIME()), NULL),
    (58, 'FEEDBACK', NULL, N'Tran Anh Tuan', 'atuan@gmail.com', '34A-348.55', 'Staff Conduct', N'Gate staff were professional during a busy hour.', 'LOW', 'REJECTED', N'Reviewed and dismissed; not actionable.', DATEADD(hour, -290, SYSDATETIME()), DATEADD(hour, -290, SYSDATETIME()), DATEADD(hour, -290, SYSDATETIME())),
    (59, 'FEEDBACK', NULL, N'Le Thi Cam', 'ltcam@gmail.com', '71A-208.79', 'Facility Condition', N'The lift to floor 3 was out of service.', 'HIGH', 'RESOLVED', N'Issue confirmed and resolved; customer notified via email.', DATEADD(hour, -295, SYSDATETIME()), DATEADD(hour, -295, SYSDATETIME()), DATEADD(hour, -295, SYSDATETIME())),
    (60, 'FEEDBACK', NULL, N'Pham Hoang Nam', 'phnam@gmail.com', '34C-615.69', 'Other', N'Please provide a printed receipt option.', 'CRITICAL', 'OPEN', NULL, DATEADD(hour, -300, SYSDATETIME()), DATEADD(hour, -300, SYSDATETIME()), NULL),
    (61, 'FEEDBACK', NULL, N'Hoang Minh Tri', 'hmtri@gmail.com', '70A-294.84', 'Wrong Fee', N'Payment rounded up more than expected.', 'MEDIUM', 'IN_PROGRESS', N'Support team is reviewing this feedback.', DATEADD(hour, -305, SYSDATETIME()), DATEADD(hour, -305, SYSDATETIME()), NULL),
    (62, 'FEEDBACK', NULL, N'Dang Quoc Huy', 'dqhuy@gmail.com', '52A-462.13', 'Occupied Slot', N'Another vehicle blocked my slot exit.', 'LOW', 'REJECTED', N'Reviewed and dismissed; not actionable.', DATEADD(hour, -310, SYSDATETIME()), DATEADD(hour, -310, SYSDATETIME()), DATEADD(hour, -310, SYSDATETIME())),
    (63, 'FEEDBACK', NULL, N'Bui Thanh Tung', 'bttung@gmail.com', '25C-798.52', 'Staff Conduct', N'Staff handled my lost ticket case well.', 'HIGH', 'RESOLVED', N'Issue confirmed and resolved; customer notified via email.', DATEADD(hour, -315, SYSDATETIME()), DATEADD(hour, -315, SYSDATETIME()), DATEADD(hour, -315, SYSDATETIME())),
    (64, 'FEEDBACK', NULL, N'Ngo Thi Huong', 'nthuong@gmail.com', '23A-899.68', 'Facility Condition', N'Noise from the barrier motor is too loud.', 'CRITICAL', 'OPEN', NULL, DATEADD(hour, -320, SYSDATETIME()), DATEADD(hour, -320, SYSDATETIME()), NULL),
    (65, 'FEEDBACK', NULL, N'Do Van Khoa', 'dvkhoa@gmail.com', '31A-499.32', 'Other', N'Please improve the parking app search feature.', 'MEDIUM', 'IN_PROGRESS', N'Support team is reviewing this feedback.', DATEADD(hour, -325, SYSDATETIME()), DATEADD(hour, -325, SYSDATETIME()), NULL),
    (66, 'FEEDBACK', NULL, N'Vo Minh Quan', 'vmquan@gmail.com', '90A-207.77', 'Wrong Fee', N'I was charged twice for the same session.', 'LOW', 'REJECTED', N'Reviewed and dismissed; not actionable.', DATEADD(hour, -330, SYSDATETIME()), DATEADD(hour, -330, SYSDATETIME()), DATEADD(hour, -330, SYSDATETIME())),
    (67, 'FEEDBACK', NULL, N'Ly Ngoc Diep', 'lndiep@gmail.com', '78C-184.59', 'Occupied Slot', N'Slot was marked empty in the app but was occupied.', 'HIGH', 'RESOLVED', N'Issue confirmed and resolved; customer notified via email.', DATEADD(hour, -335, SYSDATETIME()), DATEADD(hour, -335, SYSDATETIME()), DATEADD(hour, -335, SYSDATETIME())),
    (68, 'FEEDBACK', NULL, N'Ta Duc Thinh', 'tdthinh@gmail.com', '40C-287.80', 'Staff Conduct', N'Hotline did not answer during peak time.', 'CRITICAL', 'OPEN', NULL, DATEADD(hour, -340, SYSDATETIME()), DATEADD(hour, -340, SYSDATETIME()), NULL),
    (69, 'FEEDBACK', NULL, N'Mai Xuan Phuc', 'mxphuc@gmail.com', '43A-668.71', 'Facility Condition', N'Some lights in zone D2 are broken.', 'MEDIUM', 'IN_PROGRESS', N'Support team is reviewing this feedback.', DATEADD(hour, -345, SYSDATETIME()), DATEADD(hour, -345, SYSDATETIME()), NULL),
    (70, 'FEEDBACK', NULL, N'Vuong Thi Nga', 'vtnga@gmail.com', '58C-287.52', 'Other', N'Please add more spaces for large SUVs.', 'LOW', 'REJECTED', N'Reviewed and dismissed; not actionable.', DATEADD(hour, -350, SYSDATETIME()), DATEADD(hour, -350, SYSDATETIME()), DATEADD(hour, -350, SYSDATETIME())),
    (71, 'FEEDBACK', NULL, N'Phan Hoang Anh', 'phanh@gmail.com', '62C-749.38', 'Wrong Fee', N'The fee shown at entry differed from the exit charge.', 'MEDIUM', 'IN_PROGRESS', N'Support team is reviewing this feedback.', DATEADD(hour, -355, SYSDATETIME()), DATEADD(hour, -355, SYSDATETIME()), NULL),
    (72, 'FEEDBACK', NULL, N'Duong Minh Chau', 'dmchau@gmail.com', '37C-271.20', 'Occupied Slot', N'My monthly pass slot was taken by a visitor.', 'LOW', 'REJECTED', N'Reviewed and dismissed; not actionable.', DATEADD(hour, -360, SYSDATETIME()), DATEADD(hour, -360, SYSDATETIME()), DATEADD(hour, -360, SYSDATETIME())),
    (73, 'FEEDBACK', NULL, N'Cao Thi Bich', 'ctbich@gmail.com', '58A-780.34', 'Staff Conduct', N'Staff politely guided me to an alternative slot.', 'HIGH', 'RESOLVED', N'Issue confirmed and resolved; customer notified via email.', DATEADD(hour, -365, SYSDATETIME()), DATEADD(hour, -365, SYSDATETIME()), DATEADD(hour, -365, SYSDATETIME())),
    (74, 'FEEDBACK', NULL, N'Dam Quoc Bao', 'dqbao@gmail.com', '18A-537.74', 'Facility Condition', N'The ramp to floor 4 is too steep for low cars.', 'CRITICAL', 'OPEN', NULL, DATEADD(hour, -370, SYSDATETIME()), DATEADD(hour, -370, SYSDATETIME()), NULL);
SET IDENTITY_INSERT dbo.support_case OFF;

SET IDENTITY_INSERT dbo.case_attachment ON;
INSERT INTO dbo.case_attachment (attachment_id, case_id, file_name, file_path, file_type, file_size_bytes, uploaded_at) VALUES
    ( 1,  5, N'evidence-1.jpg', '/uploads/feedback/5/evidence-1.jpg', 'image/jpeg', 204800, SYSDATETIME()),
    ( 2, 10, N'photo-1.png', '/uploads/feedback/10/photo-1.png', 'image/png', 512000, SYSDATETIME()),
    ( 3, 15, N'receipt-1.jpg', '/uploads/feedback/15/receipt-1.jpg', 'image/jpeg', 310000, SYSDATETIME()),
    ( 4, 20, N'video-1.mp4', '/uploads/feedback/20/video-1.mp4', 'video/mp4', 5400000, SYSDATETIME()),
    ( 5, 25, N'spot-photo.jpg', '/uploads/feedback/25/spot-photo.jpg', 'image/jpeg', 188000, SYSDATETIME()),
    ( 6, 30, N'screenshot.png', '/uploads/feedback/30/screenshot.png', 'image/png', 720000, SYSDATETIME()),
    ( 7, 35, N'invoice.jpg', '/uploads/feedback/35/invoice.jpg', 'image/jpeg', 260000, SYSDATETIME()),
    ( 8, 40, N'sign-photo.jpg', '/uploads/feedback/40/sign-photo.jpg', 'image/jpeg', 145000, SYSDATETIME()),
    ( 9, 45, N'gate-video.mp4', '/uploads/feedback/45/gate-video.mp4', 'video/mp4', 6800000, SYSDATETIME()),
    (10, 50, N'email-ss.png', '/uploads/feedback/50/email-ss.png', 'image/png', 420000, SYSDATETIME()),
    (11, 55, N'receipt-2.jpg', '/uploads/feedback/55/receipt-2.jpg', 'image/jpeg', 233000, SYSDATETIME()),
    (12, 60, N'kiosk.jpg', '/uploads/feedback/60/kiosk.jpg', 'image/jpeg', 175000, SYSDATETIME()),
    (13, 65, N'app-ss.png', '/uploads/feedback/65/app-ss.png', 'image/png', 390000, SYSDATETIME()),
    (14, 70, N'suv-zone.jpg', '/uploads/feedback/70/suv-zone.jpg', 'image/jpeg', 290000, SYSDATETIME()),
    (15, 74, N'ramp-video.mp4', '/uploads/feedback/74/ramp-video.mp4', 'video/mp4', 4800000, SYSDATETIME());
SET IDENTITY_INSERT dbo.case_attachment OFF;
GO

-- =====================================================================
-- 15. Blacklist Entries (1 Active Manual + 1 Pending Review Report)
-- =====================================================================
INSERT INTO dbo.blacklist_entry
    (entry_type, status, subject_name, subject_email, subject_plate, reason, evidence_url, reported_by_staff_id, reviewed_by_staff_id, reviewed_at)
VALUES
    ('MANUAL',   'ACTIVE',         N'Duong',           'tungduongcgz@icloud.com',   '60AA12345',  N'Violation of parking regulations and repeated unauthorized overnight stays', NULL, 5, 5, SYSDATETIME()),
    ('REPORTED', 'PENDING_REVIEW', N'Nguyen Van Long', 'vanlong.nguyen@gmail.com',  '29A-987.65', N'Repeatedly parked across two vehicle spaces in Zone A and ignored attendant warnings.', 'https://images.unsplash.com/photo-1590674899484-d5640e854abe?w=600', 5, NULL, NULL);
GO

-- =====================================================================
-- 16. Monthly Analytics History Seed (2025-01 through current month)
-- =====================================================================
SET XACT_ABORT ON;
BEGIN TRY
    BEGIN TRANSACTION;

    DECLARE @slot_id INT;
    DECLARE @vehicle_type_id TINYINT;
    DECLARE @payment_method_id TINYINT;
    DECLARE @staff_id SMALLINT;

    SELECT TOP (1)
        @slot_id = s.slot_id,
        @vehicle_type_id = COALESCE(s.vehicle_type_id, a.vehicle_type_id)
    FROM dbo.parking_slot AS s
    JOIN dbo.parking_area AS a ON a.area_id = s.area_id
    WHERE s.status <> 'DISABLED'
      AND COALESCE(s.vehicle_type_id, a.vehicle_type_id) IS NOT NULL
    ORDER BY s.slot_id;

    SELECT TOP (1) @payment_method_id = pm.payment_method_id
    FROM dbo.payment_method AS pm
    WHERE pm.is_active = 1
    ORDER BY CASE WHEN UPPER(pm.method_name) = 'CASH' THEN 0 ELSE 1 END, pm.payment_method_id;

    SELECT TOP (1) @staff_id = st.staff_id
    FROM dbo.staff AS st
    WHERE st.status = 'ACTIVE'
    ORDER BY CASE WHEN st.role = 'ADMIN' THEN 0 ELSE 1 END, st.staff_id;

    IF @slot_id IS NULL OR @vehicle_type_id IS NULL
        THROW 50001, 'Monthly analytics seed requires one active typed parking slot.', 1;
    IF @payment_method_id IS NULL
        THROW 50002, 'Monthly analytics seed requires one active payment method.', 1;

    DECLARE @month DATE = DATEFROMPARTS(2025, 1, 1);
    DECLARE @last_month DATE = DATEFROMPARTS(YEAR(GETDATE()), MONTH(GETDATE()), 1);

    WHILE @month <= @last_month
    BEGIN
        DECLARE @month_key CHAR(6) = CONVERT(CHAR(6), @month, 112);
        DECLARE @marker VARCHAR(100) = 'ANALYTICS_MONTHLY_' + @month_key;
        DECLARE @cust_idx INT = DATEDIFF(month, DATEFROMPARTS(2025, 1, 1), @month) % 12;
        DECLARE @cust_name NVARCHAR(100) = CASE @cust_idx
            WHEN 0 THEN N'Nguyen Quoc Bao'
            WHEN 1 THEN N'Tran Minh Tri'
            WHEN 2 THEN N'Le Thi Kim Ngan'
            WHEN 3 THEN N'Pham Hoang Nam'
            WHEN 4 THEN N'Hoang Duc Thang'
            WHEN 5 THEN N'Vu Thi Ngoc Anh'
            WHEN 6 THEN N'Do Van Tuan'
            WHEN 7 THEN N'Ngo Thi Mai'
            WHEN 8 THEN N'Dinh Van Hau'
            WHEN 9 THEN N'Bui Thi Thao'
            WHEN 10 THEN N'Dang Quoc Viet'
            ELSE N'Nguyen Thanh Son'
        END;
        DECLARE @cust_email VARCHAR(100) = CASE @cust_idx
            WHEN 0 THEN 'quocbao.nguyen@gmail.com'
            WHEN 1 THEN 'minhtri.tran@gmail.com'
            WHEN 2 THEN 'kimngan.le@gmail.com'
            WHEN 3 THEN 'hoangnam.pham@gmail.com'
            WHEN 4 THEN 'ducthang.hoang@gmail.com'
            WHEN 5 THEN 'ngocanh.vu@gmail.com'
            WHEN 6 THEN 'dovantuan@gmail.com'
            WHEN 7 THEN 'ngothimai@gmail.com'
            WHEN 8 THEN 'dinhvanhau@gmail.com'
            WHEN 9 THEN 'buithao@gmail.com'
            WHEN 10 THEN 'quocviet.dang@gmail.com'
            ELSE 'thanhson.nguyen@gmail.com'
        END;
        DECLARE @plate VARCHAR(20) = CASE @cust_idx
            WHEN 0 THEN '51F-123.45'
            WHEN 1 THEN '30A-678.90'
            WHEN 2 THEN '59E-234.56'
            WHEN 3 THEN '29B-789.01'
            WHEN 4 THEN '43C-345.67'
            WHEN 5 THEN '60D-890.12'
            WHEN 6 THEN '51G-456.78'
            WHEN 7 THEN '30H-901.23'
            WHEN 8 THEN '65K-567.89'
            WHEN 9 THEN '79L-012.34'
            WHEN 10 THEN '92M-678.90'
            ELSE '51N-123.45'
        END;
        DECLARE @entry_time DATETIME2(0) = DATEADD(hour, 9, CAST(DATEADD(day, 14, @month) AS DATETIME2(0)));
        DECLARE @checkout_time DATETIME2(0) = DATEADD(hour, 2, @entry_time);
        DECLARE @amount DECIMAL(9, 0) = 30000 + (DATEDIFF(month, DATEFROMPARTS(2025, 1, 1), @month) * 2500);
        DECLARE @customer_id INT = NULL;
        DECLARE @vehicle_id INT = NULL;
        DECLARE @booking_id INT = NULL;
        DECLARE @ticket_id INT = NULL;

        SELECT @customer_id = c.customer_id FROM dbo.customer AS c WHERE c.email = @cust_email;
        IF @customer_id IS NULL
        BEGIN
            INSERT INTO dbo.customer (account_type, name, email, password_hash, status, failed_attempts)
            VALUES ('GUEST', @cust_name, @cust_email, NULL, 'ACTIVE', 0);
            SET @customer_id = CONVERT(INT, SCOPE_IDENTITY());
        END;

        SELECT @vehicle_id = v.vehicle_id FROM dbo.vehicle AS v WHERE v.license_plate = @plate;
        IF @vehicle_id IS NULL
        BEGIN
            INSERT INTO dbo.vehicle (customer_id, vehicle_type_id, license_plate)
            VALUES (@customer_id, @vehicle_type_id, @plate);
            SET @vehicle_id = CONVERT(INT, SCOPE_IDENTITY());
        END;

        SELECT @booking_id = b.booking_id FROM dbo.booking AS b WHERE b.idempotency_key = @marker;
        IF @booking_id IS NULL
        BEGIN
            INSERT INTO dbo.booking (customer_id, vehicle_id, slot_id, source_type, created_by_staff_id, idempotency_key, target_time, departure_time, status, created_at)
            VALUES (@customer_id, @vehicle_id, @slot_id, 'CUSTOMER', @staff_id, @marker, @entry_time, @checkout_time, 'COMPLETED', CAST(@month AS DATETIME2(0)));
            SET @booking_id = CONVERT(INT, SCOPE_IDENTITY());
        END;

        SELECT @ticket_id = t.ticket_id FROM dbo.ticket AS t WHERE t.booking_id = @booking_id;
        IF @ticket_id IS NULL
        BEGIN
            INSERT INTO dbo.ticket (booking_id, vehicle_id, ticket_type, ticket_code, qr_code, entry_time, expected_check_out_at, check_out_time, check_in_by_staff_id, check_out_by_staff_id, status, note)
            VALUES (@booking_id, @vehicle_id, 'BOOKING', 'AH' + @month_key, 'analytics-history-' + @month_key, @entry_time, @checkout_time, @checkout_time, @staff_id, @staff_id, 'CHECKED_OUT', N'Monthly analytics history seed');
            SET @ticket_id = CONVERT(INT, SCOPE_IDENTITY());
        END;

        IF NOT EXISTS (SELECT 1 FROM dbo.payment AS p WHERE p.ticket_id = @ticket_id AND p.note = N'Monthly analytics history seed')
        BEGIN
            INSERT INTO dbo.payment (ticket_id, payment_method_id, revenue_source, transaction_type, base_fee, discount, collected_amount, status, payment_time, collected_by_staff_id, verified_by_staff_id, verification_time, note)
            VALUES (@ticket_id, @payment_method_id, 'STANDARD_BOOKING', 'CHARGE', @amount, 0, @amount, 'VERIFIED', @checkout_time, @staff_id, @staff_id, @checkout_time, N'Monthly analytics history seed');
        END;

        SET @month = DATEADD(month, 1, @month);
    END;

    COMMIT TRANSACTION;

    SELECT
        b.idempotency_key,
        b.target_time,
        t.ticket_id,
        p.payment_time,
        p.net_amount,
        p.status,
        p.revenue_source
    FROM dbo.booking AS b
    JOIN dbo.ticket  AS t ON t.booking_id = b.booking_id
    JOIN dbo.payment AS p ON p.ticket_id = t.ticket_id
    WHERE b.idempotency_key LIKE 'ANALYTICS_MONTHLY[_]%'
    ORDER BY b.target_time;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO

-- =====================================================================
-- 17. System Notifications (Role-wide broadcasts; individual reads use target_role='USER')
-- =====================================================================
INSERT INTO dbo.system_notification (event_type, title, body, target_role, customer_id, staff_id, entity_type, entity_id, is_read, created_at) VALUES
    ('FACILITY_STATUS_CHANGE', N'Zone B1 Maintenance Notice',        N'Zone B1 on Floor 2 has been scheduled for routine sensor maintenance.', 'ALL',   NULL, NULL, 'ZONE',     2, 0, DATEADD(hour, -2, SYSDATETIME())),
    ('FACILITY_STATUS_CHANGE', N'Floor 3 Fully Operational',          N'Floor 3 has been reactivated and is now open for bookings.',              'STAFF', NULL, NULL, 'FLOOR',    3, 0, DATEADD(hour, -5, SYSDATETIME())),
    ('CUSTOMER_ISSUE',         N'New Issue Reported: Slot Discrepancy',N'Customer reported slot A-102 occupied by an unregistered vehicle.',        'STAFF', NULL, NULL, 'ISSUE',    1, 0, DATEADD(minute, -30, SYSDATETIME())),
    ('FACILITY_CREATED',       N'New Building B02 Added',             N'Building B02 East Wing has been configured into the parking system.',       'ADMIN', NULL, NULL, 'BUILDING', 2, 0, DATEADD(day, -1, SYSDATETIME()));
GO

-- =====================================================================
-- 18. Dynamic Demo Data Auto-Alignment Helper
--     Call EXEC dbo.sp_AlignDemoDataToCurrentDay; anytime to shift demo
--     bookings/tickets relative to today without re-importing.
-- =====================================================================
CREATE OR ALTER PROCEDURE dbo.sp_AlignDemoDataToCurrentDay
AS
BEGIN
    SET NOCOUNT ON;

    -- 1. Overdue bookings (IDs 1..3)
    UPDATE dbo.booking
    SET target_time = DATEADD(minute, -(15 + booking_id * 12), CAST(SYSDATETIME() AS DATETIME2(0))),
        departure_time = DATEADD(hour, 2, DATEADD(minute, -(15 + booking_id * 12), CAST(SYSDATETIME() AS DATETIME2(0))))
    WHERE booking_id IN (1, 2, 3);

    -- 2. Awaiting Arrival (IDs 4..7)
    UPDATE dbo.booking
    SET target_time = DATEADD(minute, -(booking_id - 4) * 2, CAST(SYSDATETIME() AS DATETIME2(0))),
        departure_time = DATEADD(hour, 2, DATEADD(minute, -(booking_id - 4) * 2, CAST(SYSDATETIME() AS DATETIME2(0))))
    WHERE booking_id IN (4, 5, 6, 7);

    -- 3. Today Upcoming 0 to 5 hours (IDs 8..50)
    UPDATE dbo.booking
    SET target_time = DATEADD(minute, 15 + (booking_id - 8) * 7, CAST(SYSDATETIME() AS DATETIME2(0))),
        departure_time = DATEADD(hour, 2, DATEADD(minute, 15 + (booking_id - 8) * 7, CAST(SYSDATETIME() AS DATETIME2(0))))
    WHERE booking_id BETWEEN 8 AND 50;

    -- 4. Historical Past Bookings (IDs 51..60) to -1..-7 days
    UPDATE dbo.booking
    SET target_time = DATEADD(day, -((booking_id - 50) % 7 + 1), DATEADD(hour, -((booking_id - 50) * 2), CAST(SYSDATETIME() AS DATETIME2(0)))),
        departure_time = DATEADD(hour, 2, DATEADD(day, -((booking_id - 50) % 7 + 1), DATEADD(hour, -((booking_id - 50) * 2), CAST(SYSDATETIME() AS DATETIME2(0)))))
    WHERE booking_id BETWEEN 51 AND 60;

    -- 5. Far Future Scheduled Bookings (IDs 61..80 and 133..274) to +1..+20 days
    UPDATE dbo.booking
    SET target_time = DATEADD(day, ((booking_id % 19) + 1), DATEADD(minute, (booking_id % 60) * 8, CAST(SYSDATETIME() AS DATETIME2(0)))),
        departure_time = DATEADD(hour, 2, DATEADD(day, ((booking_id % 19) + 1), DATEADD(minute, (booking_id % 60) * 8, CAST(SYSDATETIME() AS DATETIME2(0)))))
    WHERE (booking_id BETWEEN 61 AND 80) OR (booking_id BETWEEN 133 AND 274);

    -- 6. Live Occupied Tickets to recent hours
    UPDATE dbo.ticket
    SET entry_time = DATEADD(minute, -((ticket_id % 12 + 1) * 25), CAST(SYSDATETIME() AS DATETIME2(0)))
    WHERE check_out_time IS NULL AND status IN ('ACTIVE', 'CHECKED_IN');

    -- 6b. Keep occupied demo sessions' expected departure in the future (except overstay demo #85)
    UPDATE dbo.booking
    SET departure_time = CASE WHEN DATEADD(hour, 2, CAST(SYSDATETIME() AS DATETIME2(0))) > target_time
                            THEN DATEADD(hour, 2, CAST(SYSDATETIME() AS DATETIME2(0)))
                            ELSE DATEADD(hour, 2, target_time) END
    WHERE booking_id BETWEEN 81 AND 132
      AND booking_id <> 85
      AND status = 'CHECKED_IN';

    -- 7. Synchronize physical parking slot statuses
    UPDATE dbo.parking_slot
    SET status = 'EMPTY'
    WHERE status NOT IN ('MAINTENANCE', 'DISABLED', 'OCCUPIED');

    PRINT 'Successfully aligned all demo bookings and session timestamps dynamically!';
END;
GO

