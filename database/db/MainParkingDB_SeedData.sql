-- =====================================================================
-- MainParkingDB Seed Data (32-Table Normalized Schema - PostgreSQL)
-- =====================================================================

-- =====================================================================
-- 0. CLEAN DAG RESET (Truncate all 32 tables & restart identity sequences)
-- =====================================================================
TRUNCATE TABLE
    system_notification,
    system_config,
    audit_log,
    blacklist_entry,
    case_attachment,
    support_case,
    payment_status_log,
    payment,
    operational_exception,
    overstay_debt,
    pricing_rule,
    payment_method,
    parking_log,
    qr_card_session,
    qr_card,
    ticket,
    monthly_pass_renewal,
    monthly_pass,
    monthly_pass_plan,
    booking,
    slot_hold,
    staff_assignment,
    shift_template,
    staff,
    vehicle_ownership_history,
    vehicle,
    customer,
    parking_slot,
    parking_area,
    vehicle_type,
    floor,
    building
RESTART IDENTITY CASCADE;

-- =====================================================================

-- 1. Staff (16 accounts: Admin -> Manager -> Staff)
-- =====================================================================
INSERT INTO staff (staff_id, name, phone, email, role, created_at, status, password_hash) VALUES
    (1, 'Nguyen Van An', '0995822412', 'baondq47@gmail.com', 'ADMIN', TIMESTAMP(0) '2025-01-12 08:00:00', 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (8, 'Pham An Khang', '0900000002', 'phamankhangcm@gmail.com', 'ADMIN', TIMESTAMP(0) '2026-07-14 10:07:35.320', 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (9, 'Bao Nguyen', '0900000003', 'quocbaophulong@gmail.com', 'ADMIN', TIMESTAMP(0) '2026-07-14 10:09:20.453', 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (10, 'Pham Tung Duong', '0900000004', 'dphamtung123@gmail.com', 'ADMIN', TIMESTAMP(0) '2026-07-16 07:00:00.425', 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (2, 'Tran Thi Binh', '0924942603', 'tranthib@email.com', 'MANAGER', TIMESTAMP(0) '2025-01-19 08:00:00', 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (4, 'Pham Thi Dung', '0946913810', 'phamthid@email.com', 'MANAGER', TIMESTAMP(0) '2025-02-02 08:00:00', 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (3, 'Le Van Cuong', '0913356886', 'levanc@email.com', 'STAFF', TIMESTAMP(0) '2025-01-26 08:00:00', 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (5, 'Hoang Van Em', '0942868828', 'hoangvane@email.com', 'STAFF', TIMESTAMP(0) '2025-02-09 08:00:00', 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (6, 'Do Thi Phuong', '0912345678', 'dothif@email.com', 'STAFF', TIMESTAMP(0) '2025-03-01 08:00:00', 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (7, 'Bui Van Giang', '0987654321', 'buivang@email.com', 'STAFF', TIMESTAMP(0) '2025-04-15 08:00:00', 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (11, 'Vo Minh Tam', '0912456789', 'vominhtam@email.com', 'STAFF', TIMESTAMP(0) '2026-07-20 08:00:00', 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (12, 'Tran Van Bao', '0911222333', 'bruhfunnty@gmail.com', 'STAFF', TIMESTAMP(0) '2026-07-21 08:00:00', 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (13, 'Le Thi Ngoc', '0911222334', 'lethingoc@email.com', 'STAFF', TIMESTAMP(0) '2026-07-22 08:00:00', 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (14, 'Pham Van Hoa', '0911222335', 'phamvanhoa@email.com', 'STAFF', TIMESTAMP(0) '2026-07-23 08:00:00', 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (15, 'Nguyen Thi Mai', '0911222336', 'nguyenthimai@email.com', 'STAFF', TIMESTAMP(0) '2026-07-24 08:00:00', 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g='),
    (16, 'Do Van Phat', '0911222337', 'dovanphat@email.com', 'STAFF', TIMESTAMP(0) '2026-07-25 08:00:00', 'ACTIVE', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=');
-- =====================================================================
-- 2. Fixed QR Cards for Walk-In Customers (5 cards)
-- =====================================================================
INSERT INTO qr_card (card_code, qr_token, status) VALUES
    ('WALKIN-001', 'walkin-card-001-fixed-token-2026', 'AVAILABLE'),
    ('WALKIN-002', 'walkin-card-002-fixed-token-2026', 'AVAILABLE'),
    ('WALKIN-003', 'walkin-card-003-fixed-token-2026', 'AVAILABLE'),
    ('WALKIN-004', 'walkin-card-004-fixed-token-2026', 'AVAILABLE'),
    ('WALKIN-005', 'walkin-card-005-fixed-token-2026', 'AVAILABLE');
-- =====================================================================
-- 3. System Configuration (35 keys)
-- =====================================================================
INSERT INTO system_config (config_key, config_value) VALUES
    ('CAPACITY_THRESHOLD', '80'),
    ('CURRENCY_SYMBOL', 'VND'),
    ('GRACE_PERIOD_MINUTES', '15'),
    ('BILLING_ROUNDING_MINUTES', '60'),
    ('REFUND_FULL_REFUND_HOURS', '24'),
    ('REFUND_FULL_PERCENT', '100'),
    ('REFUND_PARTIAL_PERCENT', '75'),
    ('MAX_OVERDUE_DAYS', '7'),
    ('OVERSTAY_PAYMENT_DEADLINE_DAYS', '7'),
    ('MAX_OVERNIGHT_CHARGE', '100000'),
    ('MAINTENANCE_MODE', 'FALSE'),
    ('MAX_ACTIVE_BOOKINGS_PER_USER', '5'),
    ('NO_SHOW_LIMIT', '3'),
    ('NO_SHOW_WINDOW_DAYS', '30'),
    ('CAPTCHA_ENABLED', 'true'),
    ('RATE_LIMIT_IP_MAX', '60'),
    ('RATE_LIMIT_CUSTOMER_MAX', '20'),
    ('LOGIN_MAX_FAILED_ATTEMPTS', '5'),
    ('LOGIN_LOCKOUT_MINUTES', '10'),
    ('RATE_LIMIT_LOGIN_IP_MAX', '10'),
    ('RATE_LIMIT_LOGIN_IP_WINDOW_SECONDS', '60'),
    ('FEEDBACK_ATTACHMENT_MAX_SIZE_MB', '10'),
    ('FEEDBACK_ATTACHMENT_MAX_COUNT', '5'),
    ('BOOKING_LEAD_MINUTES', '15'),
    ('BOOKING_UI_BUFFER_MINUTES', '5'),
    ('BOOKING_TURNAROUND_BUFFER_MINUTES', '5'),
    ('AUTO_PICK_SLOT_COUNT', '5'),
    ('OVERDUE_FEE_PER_HOUR', '50000'),
    ('MIN_PARKING_FEE', '0'),
    ('EARLY_CHECK_IN_MINUTES', '45'),
    ('GUEST_USE_LINK_TTL_MINUTES', '1440'),
    ('PUBLIC_SITE_BASE_URL', 'http://localhost:5173'),
    ('FACE_CAPTURE_ENABLED', 'true'),
    ('FACE_CAPTURE_REQUIRED', 'true'),
    ('FACE_IMAGE_RETENTION_DAYS', '30');
-- =====================================================================

-- 4. Vehicle Types (3 types)
-- =====================================================================
INSERT INTO vehicle_type (vehicle_type_id, type_name, description, is_active, created_at) VALUES
    (1, 'Motorbike', 'Standard two-wheel motorbike/scooter', TRUE, '2026-07-01 07:00:00'),
    (2, 'Sedan',     'Standard 4-seat or 5-seat sedan car', TRUE, '2026-07-01 07:00:00'),
    (3, 'SUV',       'SUV or large vehicle', TRUE, LOCALTIMESTAMP(0));
-- =====================================================================

-- 5. Pricing Rules (3 active rules in whole-unit VND)
-- =====================================================================
INSERT INTO pricing_rule (rule_id, vehicle_type_id, first_hour_price, next_hour_price, max_daily_price, rounding_minutes, effective_from, effective_to, revision_no, is_active) VALUES
    (1, 1, 14000, 13000, 30000, 60, '2026-01-01', '2099-12-31', 1, TRUE),
    (2, 2, 16000, 15000, 50000, 60, '2026-01-01', '2099-12-31', 1, TRUE),
    (3, 3, 17000, 16000, 60000, 60, '2026-01-01', '2099-12-31', 1, TRUE);
-- =====================================================================

-- 6. Payment Methods (2 methods)
-- =====================================================================
INSERT INTO payment_method (payment_method_id, method_name, is_active) VALUES
    (1, 'Cash', TRUE),
    (2, 'VNPay', TRUE);
-- =====================================================================

-- 7. Facility Topology (2 Buildings, 8 Floors, 11 Areas, 804 Slots)
-- =====================================================================
INSERT INTO building (building_id, code, name, address, status, created_at) VALUES
    (1, 'B01', 'Parking Building 1', '123 Central Boulevard, District 1, HCMC',       'ACTIVE', '2026-06-01 08:00:00'),
    (2, 'B02', 'Parking Building 2', '456 Nguyen Van Linh Boulevard, District 7, HCMC','ACTIVE', '2026-07-01 08:00:00');
INSERT INTO floor (floor_id, building_id, floor_code, name, description, status, created_at) VALUES
    (1, 1, 'FL-1',  'Ground Floor',      'Main entrance and motorbike parking',       'ACTIVE', '2026-06-01 08:15:00'),
    (2, 1, 'FL-2',  'Second Floor',      'Sedan and compact car parking',             'ACTIVE', '2026-06-05 09:00:00'),
    (3, 1, 'FL-3',  'Third Floor',       'SUV and heavy vehicle parking',             'ACTIVE', '2026-06-15 10:00:00'),
    (8, 1, 'FL-4',  'Fourth Floor',      'Hybrid mixed parking floor (zone H1)',      'ACTIVE', '2026-06-25 11:00:00'),
    (4, 2, 'FL2-1', 'Motorbike Floor 1', 'Building 2 motorbike parking (zone D1)',    'ACTIVE', '2026-07-01 08:15:00'),
    (5, 2, 'FL2-2', 'Motorbike Floor 2', 'Building 2 motorbike parking (zone D2)',    'ACTIVE', '2026-07-05 09:00:00'),
    (6, 2, 'FL2-3', 'Sedan Floor',       'Building 2 sedan parking (zones E1, E2)',   'ACTIVE', '2026-07-10 10:00:00'),
    (7, 2, 'FL2-4', 'SUV Floor',         'Building 2 SUV parking (zone F1)',          'ACTIVE', '2026-07-15 11:00:00');
INSERT INTO parking_area (area_id, floor_id, vehicle_type_id, area_code, description, map_layout, status, created_at) VALUES
    ( 1, 1, 1,    'A1', 'Area A1 - Motorbikes',            'MOTORBIKE_COMPACT', 'ACTIVE', '2026-06-01 08:30:00'),
    ( 2, 1, 1,    'A2', 'Area A2 - Motorbikes',            'MOTORBIKE_COMPACT', 'ACTIVE', '2026-06-01 08:30:00'),
    ( 3, 2, 2,    'B1', 'Area B1 - Sedans',                'STANDARD_CAR',      'ACTIVE', '2026-06-05 09:15:00'),
    ( 4, 2, 2,    'B2', 'Area B2 - Sedans',                'STANDARD_CAR',      'ACTIVE', '2026-06-05 09:15:00'),
    ( 5, 3, 3,    'C1', 'Area C1 - SUVs/Trucks',           'LARGE_SUV_TRUCK',   'ACTIVE', '2026-06-15 10:15:00'),
    (11, 8, NULL, 'H1', 'Area H1 - Hybrid Parking (B1)',   'STANDARD_CAR',      'ACTIVE', '2026-06-25 11:15:00'),
    ( 6, 4, 1,    'D1', 'Area D1 - Motorbikes (B2)',       'MOTORBIKE_COMPACT', 'ACTIVE', '2026-07-01 08:30:00'),
    ( 7, 5, 1,    'D2', 'Area D2 - Motorbikes (B2)',       'MOTORBIKE_COMPACT', 'ACTIVE', '2026-07-05 09:15:00'),
    ( 8, 6, 2,    'E1', 'Area E1 - Sedans (B2)',           'STANDARD_CAR',      'ACTIVE', '2026-07-10 10:15:00'),
    ( 9, 6, 2,    'E2', 'Area E2 - Sedans (B2)',           'STANDARD_CAR',      'ACTIVE', '2026-07-10 10:15:00'),
    (10, 7, 3,    'F1', 'Area F1 - SUVs/Trucks (B2)',      'LARGE_SUV_TRUCK',   'ACTIVE', '2026-07-15 11:15:00');
-- 804 Parking Slots (IDs 1..804 generated cleanly via generate_series)
INSERT INTO parking_slot (slot_id, area_id, vehicle_type_id, slot_code, status, created_at)
SELECT
    z.base_id + n,
    z.area_id,
    CASE WHEN z.area_id = 11 THEN CASE WHEN n <= 30 THEN 2::SMALLINT ELSE 3::SMALLINT END ELSE NULL END,
    z.area_code || '-' || LPAD(n::TEXT, 3, '0'),
    CASE WHEN (z.base_id + n) IN (372, 744) THEN 'MAINTENANCE' ELSE 'EMPTY' END,
    z.created_at
FROM (VALUES
    ( 1, 'A1', 96,   0, TIMESTAMP(0) '2026-06-01 08:45:00'),
    ( 2, 'A2', 96,  96, TIMESTAMP(0) '2026-06-01 08:45:00'),
    ( 3, 'B1', 60, 192, TIMESTAMP(0) '2026-06-05 09:30:00'),
    ( 4, 'B2', 60, 252, TIMESTAMP(0) '2026-06-05 09:30:00'),
    ( 5, 'C1', 60, 312, TIMESTAMP(0) '2026-06-15 10:30:00'),
    ( 6, 'D1', 96, 372, TIMESTAMP(0) '2026-07-01 08:45:00'),
    ( 7, 'D2', 96, 468, TIMESTAMP(0) '2026-07-05 09:30:00'),
    ( 8, 'E1', 60, 564, TIMESTAMP(0) '2026-07-10 10:30:00'),
    ( 9, 'E2', 60, 624, TIMESTAMP(0) '2026-07-10 10:30:00'),
    (10, 'F1', 60, 684, TIMESTAMP(0) '2026-07-15 11:30:00'),
    (11, 'H1', 60, 744, TIMESTAMP(0) '2026-06-25 11:30:00')
) AS z(area_id, area_code, cnt, base_id, created_at)
CROSS JOIN generate_series(1, 96) AS n
WHERE n <= z.cnt;

-- 8. Shift Templates & Staff Assignments (Exclusive floor_id scope)
-- =====================================================================
INSERT INTO shift_template (shift_template_id, name, start_time, end_time, sort_order, is_active, created_at, updated_at) VALUES
    (1, 'Morning',   '06:00:00', '14:00:00', 1, TRUE, '2026-08-21 09:00:00', '2026-08-21 09:00:00'),
    (2, 'Afternoon', '14:00:00', '22:00:00', 2, TRUE, '2026-08-21 09:00:00', '2026-08-21 09:00:00'),
    (3, 'Night',     '22:00:00', '06:00:00', 3, TRUE, '2026-08-21 09:00:00', '2026-08-21 09:00:00');
INSERT INTO staff_assignment
    (assignment_id, staff_id, assigned_by_staff_id, building_id, floor_id, area_id,
     shift_template_id, duty_type, start_at, end_at, status, note, created_at, updated_at)
SELECT
    src.assignment_id, src.staff_id, src.assigned_by_staff_id,
    NULL, src.floor_id, NULL, src.shift_template_id, 'BOTH',
    src.start_at, src.end_at,
    CASE
        WHEN src.end_at <= LOCALTIMESTAMP(0) THEN 'COMPLETED'
        WHEN src.start_at <= LOCALTIMESTAMP(0) AND src.end_at > LOCALTIMESTAMP(0) THEN 'ACTIVE'
        ELSE 'SCHEDULED'
    END,
    src.note, src.created_at, src.updated_at
FROM (VALUES
    ( 1,  3, 2, 1, 1, TIMESTAMP(0) '2026-08-24 06:00:00', TIMESTAMP(0) '2026-08-24 14:00:00', 'Morning — B01 Ground Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    ( 2,  5, 2, 2, 1, TIMESTAMP(0) '2026-08-24 06:00:00', TIMESTAMP(0) '2026-08-24 14:00:00', 'Morning — B01 Second Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    ( 3,  6, 2, 3, 1, TIMESTAMP(0) '2026-08-24 06:00:00', TIMESTAMP(0) '2026-08-24 14:00:00', 'Morning — B01 Third Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    ( 4,  7, 2, 4, 1, TIMESTAMP(0) '2026-08-24 06:00:00', TIMESTAMP(0) '2026-08-24 14:00:00', 'Morning — B02 Motorbike 1', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    ( 5, 11, 2, 6, 1, TIMESTAMP(0) '2026-08-24 06:00:00', TIMESTAMP(0) '2026-08-24 14:00:00', 'Morning — B02 Sedan Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    ( 6, 12, 2, 1, 2, TIMESTAMP(0) '2026-08-24 14:00:00', TIMESTAMP(0) '2026-08-24 22:00:00', 'Afternoon — B01 Ground Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    ( 7, 13, 2, 2, 2, TIMESTAMP(0) '2026-08-24 14:00:00', TIMESTAMP(0) '2026-08-24 22:00:00', 'Afternoon — B01 Second Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    ( 8, 14, 2, 8, 2, TIMESTAMP(0) '2026-08-24 14:00:00', TIMESTAMP(0) '2026-08-24 22:00:00', 'Afternoon — B01 Fourth Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    ( 9, 15, 2, 5, 2, TIMESTAMP(0) '2026-08-24 14:00:00', TIMESTAMP(0) '2026-08-24 22:00:00', 'Afternoon — B02 Motorbike 2', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (10, 16, 2, 7, 2, TIMESTAMP(0) '2026-08-24 14:00:00', TIMESTAMP(0) '2026-08-24 22:00:00', 'Afternoon — B02 SUV Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (11,  3, 2, 1, 3, TIMESTAMP(0) '2026-08-24 22:00:00', TIMESTAMP(0) '2026-08-25 06:00:00', 'Night — B01 Ground Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (12,  5, 2, 4, 3, TIMESTAMP(0) '2026-08-24 22:00:00', TIMESTAMP(0) '2026-08-25 06:00:00', 'Night — B02 Motorbike 1', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (13,  3, 2, 1, 1, TIMESTAMP(0) '2026-08-25 06:00:00', TIMESTAMP(0) '2026-08-25 14:00:00', 'Morning — B01 Ground Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (14,  5, 2, 2, 1, TIMESTAMP(0) '2026-08-25 06:00:00', TIMESTAMP(0) '2026-08-25 14:00:00', 'Morning — B01 Second Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (15,  6, 2, 3, 1, TIMESTAMP(0) '2026-08-25 06:00:00', TIMESTAMP(0) '2026-08-25 14:00:00', 'Morning — B01 Third Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (16,  7, 2, 4, 1, TIMESTAMP(0) '2026-08-25 06:00:00', TIMESTAMP(0) '2026-08-25 14:00:00', 'Morning — B02 Motorbike 1', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (17, 11, 2, 6, 1, TIMESTAMP(0) '2026-08-25 06:00:00', TIMESTAMP(0) '2026-08-25 14:00:00', 'Morning — B02 Sedan Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (18, 12, 2, 1, 2, TIMESTAMP(0) '2026-08-25 14:00:00', TIMESTAMP(0) '2026-08-25 22:00:00', 'Afternoon — B01 Ground Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (19, 13, 2, 2, 2, TIMESTAMP(0) '2026-08-25 14:00:00', TIMESTAMP(0) '2026-08-25 22:00:00', 'Afternoon — B01 Second Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (20, 14, 2, 8, 2, TIMESTAMP(0) '2026-08-25 14:00:00', TIMESTAMP(0) '2026-08-25 22:00:00', 'Afternoon — B01 Fourth Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (21, 15, 2, 5, 2, TIMESTAMP(0) '2026-08-25 14:00:00', TIMESTAMP(0) '2026-08-25 22:00:00', 'Afternoon — B02 Motorbike 2', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (22, 16, 2, 7, 2, TIMESTAMP(0) '2026-08-25 14:00:00', TIMESTAMP(0) '2026-08-25 22:00:00', 'Afternoon — B02 SUV Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (23,  6, 2, 1, 3, TIMESTAMP(0) '2026-08-25 22:00:00', TIMESTAMP(0) '2026-08-26 06:00:00', 'Night — B01 Ground Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (24,  7, 2, 4, 3, TIMESTAMP(0) '2026-08-25 22:00:00', TIMESTAMP(0) '2026-08-26 06:00:00', 'Night — B02 Motorbike 1', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (25,  3, 2, 1, 1, TIMESTAMP(0) '2026-08-26 06:00:00', TIMESTAMP(0) '2026-08-26 14:00:00', 'Morning — B01 Ground Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (26,  5, 2, 2, 1, TIMESTAMP(0) '2026-08-26 06:00:00', TIMESTAMP(0) '2026-08-26 14:00:00', 'Morning — B01 Second Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (27,  6, 2, 3, 1, TIMESTAMP(0) '2026-08-26 06:00:00', TIMESTAMP(0) '2026-08-26 14:00:00', 'Morning — B01 Third Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (28,  7, 2, 4, 1, TIMESTAMP(0) '2026-08-26 06:00:00', TIMESTAMP(0) '2026-08-26 14:00:00', 'Morning — B02 Motorbike 1', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (29, 11, 2, 6, 1, TIMESTAMP(0) '2026-08-26 06:00:00', TIMESTAMP(0) '2026-08-26 14:00:00', 'Morning — B02 Sedan Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (30, 12, 2, 1, 2, TIMESTAMP(0) '2026-08-26 14:00:00', TIMESTAMP(0) '2026-08-26 22:00:00', 'Afternoon — B01 Ground Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (31, 13, 2, 2, 2, TIMESTAMP(0) '2026-08-26 14:00:00', TIMESTAMP(0) '2026-08-26 22:00:00', 'Afternoon — B01 Second Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (32, 14, 2, 8, 2, TIMESTAMP(0) '2026-08-26 14:00:00', TIMESTAMP(0) '2026-08-26 22:00:00', 'Afternoon — B01 Fourth Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (33, 15, 2, 5, 2, TIMESTAMP(0) '2026-08-26 14:00:00', TIMESTAMP(0) '2026-08-26 22:00:00', 'Afternoon — B02 Motorbike 2', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (34, 16, 2, 7, 2, TIMESTAMP(0) '2026-08-26 14:00:00', TIMESTAMP(0) '2026-08-26 22:00:00', 'Afternoon — B02 SUV Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (35,  3, 2, 1, 3, TIMESTAMP(0) '2026-08-26 22:00:00', TIMESTAMP(0) '2026-08-27 06:00:00', 'Night — B01 Ground Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (36,  5, 2, 4, 3, TIMESTAMP(0) '2026-08-26 22:00:00', TIMESTAMP(0) '2026-08-27 06:00:00', 'Night — B02 Motorbike 1', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (37,  3, 2, 1, 1, TIMESTAMP(0) '2026-08-27 06:00:00', TIMESTAMP(0) '2026-08-27 14:00:00', 'Morning — B01 Ground Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (38,  5, 2, 2, 1, TIMESTAMP(0) '2026-08-27 06:00:00', TIMESTAMP(0) '2026-08-27 14:00:00', 'Morning — B01 Second Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (39,  6, 2, 3, 1, TIMESTAMP(0) '2026-08-27 06:00:00', TIMESTAMP(0) '2026-08-27 14:00:00', 'Morning — B01 Third Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (40,  7, 2, 4, 1, TIMESTAMP(0) '2026-08-27 06:00:00', TIMESTAMP(0) '2026-08-27 14:00:00', 'Morning — B02 Motorbike 1', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (41, 11, 2, 6, 1, TIMESTAMP(0) '2026-08-27 06:00:00', TIMESTAMP(0) '2026-08-27 14:00:00', 'Morning — B02 Sedan Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (42, 12, 2, 1, 2, TIMESTAMP(0) '2026-08-27 14:00:00', TIMESTAMP(0) '2026-08-27 22:00:00', 'Afternoon — B01 Ground Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (43, 13, 2, 2, 2, TIMESTAMP(0) '2026-08-27 14:00:00', TIMESTAMP(0) '2026-08-27 22:00:00', 'Afternoon — B01 Second Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (44, 14, 2, 8, 2, TIMESTAMP(0) '2026-08-27 14:00:00', TIMESTAMP(0) '2026-08-27 22:00:00', 'Afternoon — B01 Fourth Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (45, 15, 2, 5, 2, TIMESTAMP(0) '2026-08-27 14:00:00', TIMESTAMP(0) '2026-08-27 22:00:00', 'Afternoon — B02 Motorbike 2', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (46, 16, 2, 7, 2, TIMESTAMP(0) '2026-08-27 14:00:00', TIMESTAMP(0) '2026-08-27 22:00:00', 'Afternoon — B02 SUV Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (47,  6, 2, 1, 3, TIMESTAMP(0) '2026-08-27 22:00:00', TIMESTAMP(0) '2026-08-28 06:00:00', 'Night — B01 Ground Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (48,  7, 2, 4, 3, TIMESTAMP(0) '2026-08-27 22:00:00', TIMESTAMP(0) '2026-08-28 06:00:00', 'Night — B02 Motorbike 1', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (49,  3, 2, 1, 1, TIMESTAMP(0) '2026-08-28 06:00:00', TIMESTAMP(0) '2026-08-28 14:00:00', 'Morning — B01 Ground Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (50,  5, 2, 2, 1, TIMESTAMP(0) '2026-08-28 06:00:00', TIMESTAMP(0) '2026-08-28 14:00:00', 'Morning — B01 Second Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (51,  6, 2, 3, 1, TIMESTAMP(0) '2026-08-28 06:00:00', TIMESTAMP(0) '2026-08-28 14:00:00', 'Morning — B01 Third Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (52,  7, 2, 4, 1, TIMESTAMP(0) '2026-08-28 06:00:00', TIMESTAMP(0) '2026-08-28 14:00:00', 'Morning — B02 Motorbike 1', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (53, 11, 2, 6, 1, TIMESTAMP(0) '2026-08-28 06:00:00', TIMESTAMP(0) '2026-08-28 14:00:00', 'Morning — B02 Sedan Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (54, 12, 2, 1, 2, TIMESTAMP(0) '2026-08-28 14:00:00', TIMESTAMP(0) '2026-08-28 22:00:00', 'Afternoon — B01 Ground Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (55, 13, 2, 2, 2, TIMESTAMP(0) '2026-08-28 14:00:00', TIMESTAMP(0) '2026-08-28 22:00:00', 'Afternoon — B01 Second Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (56, 14, 2, 8, 2, TIMESTAMP(0) '2026-08-28 14:00:00', TIMESTAMP(0) '2026-08-28 22:00:00', 'Afternoon — B01 Fourth Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (57, 15, 2, 5, 2, TIMESTAMP(0) '2026-08-28 14:00:00', TIMESTAMP(0) '2026-08-28 22:00:00', 'Afternoon — B02 Motorbike 2', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (58, 16, 2, 7, 2, TIMESTAMP(0) '2026-08-28 14:00:00', TIMESTAMP(0) '2026-08-28 22:00:00', 'Afternoon — B02 SUV Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (59,  3, 2, 1, 3, TIMESTAMP(0) '2026-08-28 22:00:00', TIMESTAMP(0) '2026-08-29 06:00:00', 'Night — B01 Ground Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (60,  5, 2, 4, 3, TIMESTAMP(0) '2026-08-28 22:00:00', TIMESTAMP(0) '2026-08-29 06:00:00', 'Night — B02 Motorbike 1', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (61,  3, 2, 1, 1, TIMESTAMP(0) '2026-08-29 06:00:00', TIMESTAMP(0) '2026-08-29 14:00:00', 'Morning — B01 Ground Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (62,  5, 2, 2, 1, TIMESTAMP(0) '2026-08-29 06:00:00', TIMESTAMP(0) '2026-08-29 14:00:00', 'Morning — B01 Second Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (63,  6, 2, 3, 1, TIMESTAMP(0) '2026-08-29 06:00:00', TIMESTAMP(0) '2026-08-29 14:00:00', 'Morning — B01 Third Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (64,  7, 2, 4, 1, TIMESTAMP(0) '2026-08-29 06:00:00', TIMESTAMP(0) '2026-08-29 14:00:00', 'Morning — B02 Motorbike 1', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (65, 11, 2, 6, 1, TIMESTAMP(0) '2026-08-29 06:00:00', TIMESTAMP(0) '2026-08-29 14:00:00', 'Morning — B02 Sedan Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (66, 12, 2, 1, 2, TIMESTAMP(0) '2026-08-29 14:00:00', TIMESTAMP(0) '2026-08-29 22:00:00', 'Afternoon — B01 Ground Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (67, 13, 2, 2, 2, TIMESTAMP(0) '2026-08-29 14:00:00', TIMESTAMP(0) '2026-08-29 22:00:00', 'Afternoon — B01 Second Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (68, 14, 2, 8, 2, TIMESTAMP(0) '2026-08-29 14:00:00', TIMESTAMP(0) '2026-08-29 22:00:00', 'Afternoon — B01 Fourth Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (69, 15, 2, 5, 2, TIMESTAMP(0) '2026-08-29 14:00:00', TIMESTAMP(0) '2026-08-29 22:00:00', 'Afternoon — B02 Motorbike 2', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (70, 16, 2, 7, 2, TIMESTAMP(0) '2026-08-29 14:00:00', TIMESTAMP(0) '2026-08-29 22:00:00', 'Afternoon — B02 SUV Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (71,  6, 2, 1, 3, TIMESTAMP(0) '2026-08-29 22:00:00', TIMESTAMP(0) '2026-08-30 06:00:00', 'Night — B01 Ground Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (72,  7, 2, 4, 3, TIMESTAMP(0) '2026-08-29 22:00:00', TIMESTAMP(0) '2026-08-30 06:00:00', 'Night — B02 Motorbike 1', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (73,  3, 2, 1, 1, TIMESTAMP(0) '2026-08-30 06:00:00', TIMESTAMP(0) '2026-08-30 14:00:00', 'Morning — B01 Ground Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (74,  5, 2, 2, 1, TIMESTAMP(0) '2026-08-30 06:00:00', TIMESTAMP(0) '2026-08-30 14:00:00', 'Morning — B01 Second Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (75,  6, 2, 3, 1, TIMESTAMP(0) '2026-08-30 06:00:00', TIMESTAMP(0) '2026-08-30 14:00:00', 'Morning — B01 Third Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (76,  7, 2, 4, 1, TIMESTAMP(0) '2026-08-30 06:00:00', TIMESTAMP(0) '2026-08-30 14:00:00', 'Morning — B02 Motorbike 1', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (77, 11, 2, 6, 1, TIMESTAMP(0) '2026-08-30 06:00:00', TIMESTAMP(0) '2026-08-30 14:00:00', 'Morning — B02 Sedan Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (78, 12, 2, 1, 2, TIMESTAMP(0) '2026-08-30 14:00:00', TIMESTAMP(0) '2026-08-30 22:00:00', 'Afternoon — B01 Ground Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (79, 13, 2, 2, 2, TIMESTAMP(0) '2026-08-30 14:00:00', TIMESTAMP(0) '2026-08-30 22:00:00', 'Afternoon — B01 Second Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (80, 14, 2, 8, 2, TIMESTAMP(0) '2026-08-30 14:00:00', TIMESTAMP(0) '2026-08-30 22:00:00', 'Afternoon — B01 Fourth Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (81, 15, 2, 5, 2, TIMESTAMP(0) '2026-08-30 14:00:00', TIMESTAMP(0) '2026-08-30 22:00:00', 'Afternoon — B02 Motorbike 2', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (82, 16, 2, 7, 2, TIMESTAMP(0) '2026-08-30 14:00:00', TIMESTAMP(0) '2026-08-30 22:00:00', 'Afternoon — B02 SUV Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (83, 11, 2, 1, 3, TIMESTAMP(0) '2026-08-30 22:00:00', TIMESTAMP(0) '2026-08-31 06:00:00', 'Night — B01 Ground Floor', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00'),
    (84,  3, 2, 4, 3, TIMESTAMP(0) '2026-08-30 22:00:00', TIMESTAMP(0) '2026-08-31 06:00:00', 'Night — B02 Motorbike 1', TIMESTAMP(0) '2026-08-21 09:00:00', TIMESTAMP(0) '2026-08-21 09:00:00')
) AS src(assignment_id, staff_id, assigned_by_staff_id, floor_id, shift_template_id, start_at, end_at, note, created_at, updated_at);
-- =====================================================================

-- 9. Registered Customers (230 accounts) & Explicit Vehicles (12 rows)
-- =====================================================================
INSERT INTO customer (customer_id, account_type, name, email, password_hash, identity_card, address, status, failed_attempts) VALUES
    (1, 'REGISTERED', 'Nguyen Minh Anh', 'baondq47@gmail.com', '987654', '079090000001', 'Ho Chi Minh City', 'ACTIVE', 0),
    (2, 'REGISTERED', 'Tran Thu Ha', 'phamankhangcm@gmail.com', '987654', '079090000002', 'Ho Chi Minh City', 'ACTIVE', 0),
    (3, 'REGISTERED', 'Le Quang Huy', 'quocbaophulong@gmail.com', '987654', '079090000003', 'Ho Chi Minh City', 'ACTIVE', 0),
    (4, 'REGISTERED', 'Pham Tung Duong', 'dphamtung123@gmail.com', '987654', '079090000004', 'Ho Chi Minh City', 'ACTIVE', 0),
    (5, 'REGISTERED', 'Vo Ngoc Lan', 'ngoclan@gmail.com', '987654', '079090000005', 'Ho Chi Minh City', 'ACTIVE', 0),
    (6, 'REGISTERED', 'Dang Thanh Nam', 'thanhnam@gmail.com', '987654', '079090000006', 'Ho Chi Minh City', 'ACTIVE', 0),
    (7, 'REGISTERED', 'Bui Mai Phuong', 'maiphuong@gmail.com', '987654', '079090000007', 'Ho Chi Minh City', 'ACTIVE', 0),
    (8, 'REGISTERED', 'Hoang Duc Long', 'duclong@gmail.com', '987654', '079090000008', 'Ho Chi Minh City', 'ACTIVE', 0),
    (9, 'REGISTERED', 'Nguyen Kim Oanh', 'kimoanh@gmail.com', '987654', '079090000009', 'Ho Chi Minh City', 'ACTIVE', 0),
    (10, 'REGISTERED', 'Ta Minh Khoa', 'minhkhoa@gmail.com', '987654', '079090000010', 'Ho Chi Minh City', 'ACTIVE', 0),
    (11, 'REGISTERED', 'Ho Hoang Phuong', 'hoangphuong@gmail.com', '987654', '079090000011', 'Ho Chi Minh City', 'ACTIVE', 0),
    (12, 'REGISTERED', 'Ho Kim Linh', 'kimlinh@gmail.com', '987654', '079090000012', 'Ho Chi Minh City', 'ACTIVE', 0),
    (13, 'REGISTERED', 'Ngo Van Phong', 'vanphong@gmail.com', '987654', '079090000013', 'Ho Chi Minh City', 'ACTIVE', 0),
    (14, 'REGISTERED', 'Nguyen Duc Trang', 'ductrang@gmail.com', '987654', '079090000014', 'Ho Chi Minh City', 'ACTIVE', 0),
    (15, 'REGISTERED', 'Ly Huu Bao', 'huubao@gmail.com', '987654', '079090000015', 'Ho Chi Minh City', 'ACTIVE', 0),
    (16, 'REGISTERED', 'Ngo Minh Tuan', 'minhtuan@gmail.com', '987654', '079090000016', 'Ho Chi Minh City', 'ACTIVE', 0),
    (17, 'REGISTERED', 'Pham Kim Nam', 'kimnam@gmail.com', '987654', '079090000017', 'Ho Chi Minh City', 'ACTIVE', 0),
    (18, 'REGISTERED', 'Nguyen Mai Bao', 'maibao@gmail.com', '987654', '079090000018', 'Ho Chi Minh City', 'ACTIVE', 0),
    (19, 'REGISTERED', 'Nguyen Minh Hien', 'minhhien@gmail.com', '987654', '079090000019', 'Ho Chi Minh City', 'ACTIVE', 0),
    (20, 'REGISTERED', 'Nguyen Van Hung', 'vanhung@gmail.com', '987654', '079090000020', 'Ho Chi Minh City', 'ACTIVE', 0),
    (21, 'REGISTERED', 'Tran Thi Mai', 'thimai@gmail.com', '987654', '079090000021', 'Ho Chi Minh City', 'ACTIVE', 0),
    (22, 'REGISTERED', 'Le Van Thanh', 'vanthanh@gmail.com', '987654', '079090000022', 'Ho Chi Minh City', 'ACTIVE', 0),
    (23, 'REGISTERED', 'Pham Quoc Bao', 'quocbao@gmail.com', '987654', '079090000023', 'Ho Chi Minh City', 'ACTIVE', 0),
    (24, 'REGISTERED', 'Hoang Thi Lan', 'thilan@gmail.com', '987654', '079090000024', 'Ho Chi Minh City', 'ACTIVE', 0),
    (25, 'REGISTERED', 'Dang Van Duc', 'vanduc@gmail.com', '987654', '079090000025', 'Ho Chi Minh City', 'ACTIVE', 0),
    (26, 'REGISTERED', 'Bui Thi Nga', 'thinga@gmail.com', '987654', '079090000026', 'Ho Chi Minh City', 'ACTIVE', 0),
    (27, 'REGISTERED', 'Ngo Duc Anh', 'ducanh@gmail.com', '987654', '079090000027', 'Ho Chi Minh City', 'ACTIVE', 0),
    (28, 'REGISTERED', 'Do Van Minh', 'vanminh@gmail.com', '987654', '079090000028', 'Ho Chi Minh City', 'ACTIVE', 0),
    (29, 'REGISTERED', 'Vo Thi Thao', 'thithao@gmail.com', '987654', '079090000029', 'Ho Chi Minh City', 'ACTIVE', 0),
    (30, 'REGISTERED', 'Ly Van Phuc', 'vanphuc@gmail.com', '987654', '079090000030', 'Ho Chi Minh City', 'ACTIVE', 0),
    (31, 'REGISTERED', 'Ta Thi Ngoc', 'thingoc@gmail.com', '987654', '079090000031', 'Ho Chi Minh City', 'ACTIVE', 0),
    (32, 'REGISTERED', 'Hoang Van Cuong', 'vancuong@gmail.com', '987654', '079090000032', 'Ho Chi Minh City', 'ACTIVE', 0),
    (33, 'REGISTERED', 'Dinh Van Tai', 'vantai@gmail.com', '987654', '079090000033', 'Ho Chi Minh City', 'ACTIVE', 0),
    (34, 'REGISTERED', 'Trinh Thi Yen', 'thiyen@gmail.com', '987654', '079090000034', 'Ho Chi Minh City', 'ACTIVE', 0),
    (35, 'REGISTERED', 'Mai Van Son', 'vanson@gmail.com', '987654', '079090000035', 'Ho Chi Minh City', 'ACTIVE', 0),
    (36, 'REGISTERED', 'Vuong Thi Quyen', 'thiquyen@gmail.com', '987654', '079090000036', 'Ho Chi Minh City', 'ACTIVE', 0),
    (37, 'REGISTERED', 'Phan Van Trung', 'vantrung@gmail.com', '987654', '079090000037', 'Ho Chi Minh City', 'ACTIVE', 0),
    (38, 'REGISTERED', 'Duong Thi Huong', 'thihuong@gmail.com', '987654', '079090000038', 'Ho Chi Minh City', 'ACTIVE', 0),
    (39, 'REGISTERED', 'Cao Van Luan', 'vanluan@gmail.com', '987654', '079090000039', 'Ho Chi Minh City', 'ACTIVE', 0),
    (40, 'REGISTERED', 'Dam Thi Nhung', 'thinhung@gmail.com', '987654', '079090000040', 'Ho Chi Minh City', 'ACTIVE', 0),
    (41, 'REGISTERED', 'Trieu Van Nam', 'vannam@gmail.com', '987654', '079090000041', 'Ho Chi Minh City', 'ACTIVE', 0),
    (42, 'REGISTERED', 'Ha Thi My', 'thimy@gmail.com', '987654', '079090000042', 'Ho Chi Minh City', 'ACTIVE', 0),
    (43, 'REGISTERED', 'Chau Van Phuoc', 'vanphuoc@gmail.com', '987654', '079090000043', 'Ho Chi Minh City', 'ACTIVE', 0),
    (44, 'REGISTERED', 'Kieu Thi Ngan', 'thingan@gmail.com', '987654', '079090000044', 'Ho Chi Minh City', 'ACTIVE', 0),
    (45, 'REGISTERED', 'Luong Van Quy', 'vanquy@gmail.com', '987654', '079090000045', 'Ho Chi Minh City', 'ACTIVE', 0),
    (46, 'REGISTERED', 'Ninh Thi Sang', 'thisang@gmail.com', '987654', '079090000046', 'Ho Chi Minh City', 'ACTIVE', 0),
    (47, 'REGISTERED', 'Ong Van Tan', 'vantan@gmail.com', '987654', '079090000047', 'Ho Chi Minh City', 'ACTIVE', 0),
    (48, 'REGISTERED', 'Phi Thi Thuy', 'thithuy@gmail.com', '987654', '079090000048', 'Ho Chi Minh City', 'ACTIVE', 0),
    (49, 'REGISTERED', 'Quach Van Tien', 'vantien@gmail.com', '987654', '079090000049', 'Ho Chi Minh City', 'ACTIVE', 0),
    (50, 'REGISTERED', 'To Thi Uyen', 'thiuyen@gmail.com', '987654', '079090000050', 'Ho Chi Minh City', 'ACTIVE', 0),
    (51, 'REGISTERED', 'Nguyen Van An', 'cust051@gmail.com', '987654', '079090000051', 'Ho Chi Minh City', 'ACTIVE', 0),
    (52, 'REGISTERED', 'Tran Van Binh', 'cust052@gmail.com', '987654', '079090000052', 'Ha Noi', 'ACTIVE', 0),
    (53, 'REGISTERED', 'Le Van Cuong', 'cust053@gmail.com', '987654', '079090000053', 'Da Nang', 'ACTIVE', 0),
    (54, 'REGISTERED', 'Pham Van Dung', 'cust054@gmail.com', '987654', '079090000054', 'Can Tho', 'ACTIVE', 0),
    (55, 'REGISTERED', 'Hoang Van Em', 'cust055@gmail.com', '987654', '079090000055', 'Bien Hoa', 'ACTIVE', 0),
    (56, 'REGISTERED', 'Vu Van Phuong', 'cust056@gmail.com', '987654', '079090000056', 'Thu Duc', 'ACTIVE', 0),
    (57, 'REGISTERED', 'Dang Van Giang', 'cust057@gmail.com', '987654', '079090000057', 'Vung Tau', 'ACTIVE', 0),
    (58, 'REGISTERED', 'Bui Van Khang', 'cust058@gmail.com', '987654', '079090000058', 'Nha Trang', 'ACTIVE', 0),
    (59, 'REGISTERED', 'Do Van Lan', 'cust059@gmail.com', '987654', '079090000059', 'Hue', 'ACTIVE', 0),
    (60, 'REGISTERED', 'Ngo Van Long', 'cust060@gmail.com', '987654', '079090000060', 'Da Lat', 'ACTIVE', 0),
    (61, 'REGISTERED', 'Duong Van Nam', 'cust061@gmail.com', '987654', '079090000061', 'Ho Chi Minh City', 'ACTIVE', 0),
    (62, 'REGISTERED', 'Ly Van Oanh', 'cust062@gmail.com', '987654', '079090000062', 'Ha Noi', 'ACTIVE', 0),
    (63, 'REGISTERED', 'Dinh Van Phat', 'cust063@gmail.com', '987654', '079090000063', 'Da Nang', 'ACTIVE', 0),
    (64, 'REGISTERED', 'Ta Van Quan', 'cust064@gmail.com', '987654', '079090000064', 'Can Tho', 'ACTIVE', 0),
    (65, 'REGISTERED', 'Vo Van Sang', 'cust065@gmail.com', '987654', '079090000065', 'Bien Hoa', 'ACTIVE', 0),
    (66, 'REGISTERED', 'Phan Van Tam', 'cust066@gmail.com', '987654', '079090000066', 'Thu Duc', 'ACTIVE', 0),
    (67, 'REGISTERED', 'Cao Van Uyen', 'cust067@gmail.com', '987654', '079090000067', 'Vung Tau', 'ACTIVE', 0),
    (68, 'REGISTERED', 'Mai Van Vinh', 'cust068@gmail.com', '987654', '079090000068', 'Nha Trang', 'ACTIVE', 0),
    (69, 'REGISTERED', 'Trinh Van Yen', 'cust069@gmail.com', '987654', '079090000069', 'Hue', 'ACTIVE', 0),
    (70, 'REGISTERED', 'Kieu Van Bao', 'cust070@gmail.com', '987654', '079090000070', 'Da Lat', 'ACTIVE', 0),
    (71, 'REGISTERED', 'Luong Van Chi', 'cust071@gmail.com', '987654', '079090000071', 'Ho Chi Minh City', 'ACTIVE', 0),
    (72, 'REGISTERED', 'Ninh Van Dat', 'cust072@gmail.com', '987654', '079090000072', 'Ha Noi', 'ACTIVE', 0),
    (73, 'REGISTERED', 'Ong Van Ha', 'cust073@gmail.com', '987654', '079090000073', 'Da Nang', 'ACTIVE', 0),
    (74, 'REGISTERED', 'Phi Van Hung', 'cust074@gmail.com', '987654', '079090000074', 'Can Tho', 'ACTIVE', 0),
    (75, 'REGISTERED', 'Quach Van Khanh', 'cust075@gmail.com', '987654', '079090000075', 'Bien Hoa', 'ACTIVE', 0),
    (76, 'REGISTERED', 'To Van Linh', 'cust076@gmail.com', '987654', '079090000076', 'Thu Duc', 'ACTIVE', 0),
    (77, 'REGISTERED', 'Chau Van My', 'cust077@gmail.com', '987654', '079090000077', 'Vung Tau', 'ACTIVE', 0),
    (78, 'REGISTERED', 'Ha Van Nga', 'cust078@gmail.com', '987654', '079090000078', 'Nha Trang', 'ACTIVE', 0),
    (79, 'REGISTERED', 'Trieu Van Phong', 'cust079@gmail.com', '987654', '079090000079', 'Hue', 'ACTIVE', 0),
    (80, 'REGISTERED', 'Dang Van Quyen', 'cust080@gmail.com', '987654', '079090000080', 'Da Lat', 'ACTIVE', 0),
    (81, 'REGISTERED', 'Nguyen Thi Binh', 'cust081@gmail.com', '987654', '079090000081', 'Ho Chi Minh City', 'ACTIVE', 0),
    (82, 'REGISTERED', 'Tran Thi Cuong', 'cust082@gmail.com', '987654', '079090000082', 'Ha Noi', 'ACTIVE', 0),
    (83, 'REGISTERED', 'Le Thi Dung', 'cust083@gmail.com', '987654', '079090000083', 'Da Nang', 'ACTIVE', 0),
    (84, 'REGISTERED', 'Pham Thi Em', 'cust084@gmail.com', '987654', '079090000084', 'Can Tho', 'ACTIVE', 0),
    (85, 'REGISTERED', 'Hoang Thi Phuong', 'cust085@gmail.com', '987654', '079090000085', 'Bien Hoa', 'ACTIVE', 0),
    (86, 'REGISTERED', 'Vu Thi Giang', 'cust086@gmail.com', '987654', '079090000086', 'Thu Duc', 'ACTIVE', 0),
    (87, 'REGISTERED', 'Dang Thi Khang', 'cust087@gmail.com', '987654', '079090000087', 'Vung Tau', 'ACTIVE', 0),
    (88, 'REGISTERED', 'Bui Thi Lan', 'cust088@gmail.com', '987654', '079090000088', 'Nha Trang', 'ACTIVE', 0),
    (89, 'REGISTERED', 'Do Thi Long', 'cust089@gmail.com', '987654', '079090000089', 'Hue', 'ACTIVE', 0),
    (90, 'REGISTERED', 'Ngo Thi Nam', 'cust090@gmail.com', '987654', '079090000090', 'Da Lat', 'ACTIVE', 0),
    (91, 'REGISTERED', 'Duong Thi Oanh', 'cust091@gmail.com', '987654', '079090000091', 'Ho Chi Minh City', 'ACTIVE', 0),
    (92, 'REGISTERED', 'Ly Thi Phat', 'cust092@gmail.com', '987654', '079090000092', 'Ha Noi', 'ACTIVE', 0),
    (93, 'REGISTERED', 'Dinh Thi Quan', 'cust093@gmail.com', '987654', '079090000093', 'Da Nang', 'ACTIVE', 0),
    (94, 'REGISTERED', 'Ta Thi Sang', 'cust094@gmail.com', '987654', '079090000094', 'Can Tho', 'ACTIVE', 0),
    (95, 'REGISTERED', 'Vo Thi Tam', 'cust095@gmail.com', '987654', '079090000095', 'Bien Hoa', 'ACTIVE', 0),
    (96, 'REGISTERED', 'Phan Thi Uyen', 'cust096@gmail.com', '987654', '079090000096', 'Thu Duc', 'ACTIVE', 0),
    (97, 'REGISTERED', 'Cao Thi Vinh', 'cust097@gmail.com', '987654', '079090000097', 'Vung Tau', 'ACTIVE', 0),
    (98, 'REGISTERED', 'Mai Thi Yen', 'cust098@gmail.com', '987654', '079090000098', 'Nha Trang', 'ACTIVE', 0),
    (99, 'REGISTERED', 'Trinh Thi Bao', 'cust099@gmail.com', '987654', '079090000099', 'Hue', 'ACTIVE', 0),
    (100, 'REGISTERED', 'Kieu Thi Chi', 'cust100@gmail.com', '987654', '079090000100', 'Da Lat', 'ACTIVE', 0),
    (101, 'REGISTERED', 'Luong Thi Dat', 'cust101@gmail.com', '987654', '079090000101', 'Ho Chi Minh City', 'ACTIVE', 0),
    (102, 'REGISTERED', 'Ninh Thi Ha', 'cust102@gmail.com', '987654', '079090000102', 'Ha Noi', 'ACTIVE', 0),
    (103, 'REGISTERED', 'Ong Thi Hung', 'cust103@gmail.com', '987654', '079090000103', 'Da Nang', 'ACTIVE', 0),
    (104, 'REGISTERED', 'Phi Thi Khanh', 'cust104@gmail.com', '987654', '079090000104', 'Can Tho', 'ACTIVE', 0),
    (105, 'REGISTERED', 'Quach Thi Linh', 'cust105@gmail.com', '987654', '079090000105', 'Bien Hoa', 'ACTIVE', 0),
    (106, 'REGISTERED', 'To Thi My', 'cust106@gmail.com', '987654', '079090000106', 'Thu Duc', 'ACTIVE', 0),
    (107, 'REGISTERED', 'Chau Thi Nga', 'cust107@gmail.com', '987654', '079090000107', 'Vung Tau', 'ACTIVE', 0),
    (108, 'REGISTERED', 'Ha Thi Phong', 'cust108@gmail.com', '987654', '079090000108', 'Nha Trang', 'ACTIVE', 0),
    (109, 'REGISTERED', 'Trieu Thi Quyen', 'cust109@gmail.com', '987654', '079090000109', 'Hue', 'ACTIVE', 0),
    (110, 'REGISTERED', 'Dang Thi An', 'cust110@gmail.com', '987654', '079090000110', 'Da Lat', 'ACTIVE', 0),
    (111, 'REGISTERED', 'Nguyen Minh Cuong', 'cust111@gmail.com', '987654', '079090000111', 'Ho Chi Minh City', 'ACTIVE', 0),
    (112, 'REGISTERED', 'Tran Minh Dung', 'cust112@gmail.com', '987654', '079090000112', 'Ha Noi', 'ACTIVE', 0),
    (113, 'REGISTERED', 'Le Minh Em', 'cust113@gmail.com', '987654', '079090000113', 'Da Nang', 'ACTIVE', 0),
    (114, 'REGISTERED', 'Pham Minh Phuong', 'cust114@gmail.com', '987654', '079090000114', 'Can Tho', 'ACTIVE', 0),
    (115, 'REGISTERED', 'Hoang Minh Giang', 'cust115@gmail.com', '987654', '079090000115', 'Bien Hoa', 'ACTIVE', 0),
    (116, 'REGISTERED', 'Vu Minh Khang', 'cust116@gmail.com', '987654', '079090000116', 'Thu Duc', 'ACTIVE', 0),
    (117, 'REGISTERED', 'Dang Minh Lan', 'cust117@gmail.com', '987654', '079090000117', 'Vung Tau', 'ACTIVE', 0),
    (118, 'REGISTERED', 'Bui Minh Long', 'cust118@gmail.com', '987654', '079090000118', 'Nha Trang', 'ACTIVE', 0),
    (119, 'REGISTERED', 'Do Minh Nam', 'cust119@gmail.com', '987654', '079090000119', 'Hue', 'ACTIVE', 0),
    (120, 'REGISTERED', 'Ngo Minh Oanh', 'cust120@gmail.com', '987654', '079090000120', 'Da Lat', 'ACTIVE', 0),
    (121, 'REGISTERED', 'Duong Minh Phat', 'cust121@gmail.com', '987654', '079090000121', 'Ho Chi Minh City', 'ACTIVE', 0),
    (122, 'REGISTERED', 'Ly Minh Quan', 'cust122@gmail.com', '987654', '079090000122', 'Ha Noi', 'ACTIVE', 0),
    (123, 'REGISTERED', 'Dinh Minh Sang', 'cust123@gmail.com', '987654', '079090000123', 'Da Nang', 'ACTIVE', 0),
    (124, 'REGISTERED', 'Ta Minh Tam', 'cust124@gmail.com', '987654', '079090000124', 'Can Tho', 'ACTIVE', 0),
    (125, 'REGISTERED', 'Vo Minh Uyen', 'cust125@gmail.com', '987654', '079090000125', 'Bien Hoa', 'ACTIVE', 0),
    (126, 'REGISTERED', 'Phan Minh Vinh', 'cust126@gmail.com', '987654', '079090000126', 'Thu Duc', 'ACTIVE', 0),
    (127, 'REGISTERED', 'Cao Minh Yen', 'cust127@gmail.com', '987654', '079090000127', 'Vung Tau', 'ACTIVE', 0),
    (128, 'REGISTERED', 'Mai Minh Bao', 'cust128@gmail.com', '987654', '079090000128', 'Nha Trang', 'ACTIVE', 0),
    (129, 'REGISTERED', 'Trinh Minh Chi', 'cust129@gmail.com', '987654', '079090000129', 'Hue', 'ACTIVE', 0),
    (130, 'REGISTERED', 'Kieu Minh Dat', 'cust130@gmail.com', '987654', '079090000130', 'Da Lat', 'ACTIVE', 0),
    (131, 'REGISTERED', 'Luong Minh Ha', 'cust131@gmail.com', '987654', '079090000131', 'Ho Chi Minh City', 'ACTIVE', 0),
    (132, 'REGISTERED', 'Ninh Minh Hung', 'cust132@gmail.com', '987654', '079090000132', 'Ha Noi', 'ACTIVE', 0),
    (133, 'REGISTERED', 'Ong Minh Khanh', 'cust133@gmail.com', '987654', '079090000133', 'Da Nang', 'ACTIVE', 0),
    (134, 'REGISTERED', 'Phi Minh Linh', 'cust134@gmail.com', '987654', '079090000134', 'Can Tho', 'ACTIVE', 0),
    (135, 'REGISTERED', 'Quach Minh My', 'cust135@gmail.com', '987654', '079090000135', 'Bien Hoa', 'ACTIVE', 0),
    (136, 'REGISTERED', 'To Minh Nga', 'cust136@gmail.com', '987654', '079090000136', 'Thu Duc', 'ACTIVE', 0),
    (137, 'REGISTERED', 'Chau Minh Phong', 'cust137@gmail.com', '987654', '079090000137', 'Vung Tau', 'ACTIVE', 0),
    (138, 'REGISTERED', 'Ha Minh Quyen', 'cust138@gmail.com', '987654', '079090000138', 'Nha Trang', 'ACTIVE', 0),
    (139, 'REGISTERED', 'Trieu Minh An', 'cust139@gmail.com', '987654', '079090000139', 'Hue', 'ACTIVE', 0),
    (140, 'REGISTERED', 'Dang Minh Binh', 'cust140@gmail.com', '987654', '079090000140', 'Da Lat', 'ACTIVE', 0),
    (141, 'REGISTERED', 'Nguyen Anh Dung', 'cust141@gmail.com', '987654', '079090000141', 'Ho Chi Minh City', 'ACTIVE', 0),
    (142, 'REGISTERED', 'Tran Anh Em', 'cust142@gmail.com', '987654', '079090000142', 'Ha Noi', 'ACTIVE', 0),
    (143, 'REGISTERED', 'Le Anh Phuong', 'cust143@gmail.com', '987654', '079090000143', 'Da Nang', 'ACTIVE', 0),
    (144, 'REGISTERED', 'Pham Anh Giang', 'cust144@gmail.com', '987654', '079090000144', 'Can Tho', 'ACTIVE', 0),
    (145, 'REGISTERED', 'Hoang Anh Khang', 'cust145@gmail.com', '987654', '079090000145', 'Bien Hoa', 'ACTIVE', 0),
    (146, 'REGISTERED', 'Vu Anh Lan', 'cust146@gmail.com', '987654', '079090000146', 'Thu Duc', 'ACTIVE', 0),
    (147, 'REGISTERED', 'Dang Anh Long', 'cust147@gmail.com', '987654', '079090000147', 'Vung Tau', 'ACTIVE', 0),
    (148, 'REGISTERED', 'Bui Anh Nam', 'cust148@gmail.com', '987654', '079090000148', 'Nha Trang', 'ACTIVE', 0),
    (149, 'REGISTERED', 'Do Anh Oanh', 'cust149@gmail.com', '987654', '079090000149', 'Hue', 'ACTIVE', 0),
    (150, 'REGISTERED', 'Ngo Anh Phat', 'cust150@gmail.com', '987654', '079090000150', 'Da Lat', 'ACTIVE', 0),
    (151, 'REGISTERED', 'Duong Anh Quan', 'cust151@gmail.com', '987654', '079090000151', 'Ho Chi Minh City', 'ACTIVE', 0),
    (152, 'REGISTERED', 'Ly Anh Sang', 'cust152@gmail.com', '987654', '079090000152', 'Ha Noi', 'ACTIVE', 0),
    (153, 'REGISTERED', 'Dinh Anh Tam', 'cust153@gmail.com', '987654', '079090000153', 'Da Nang', 'ACTIVE', 0),
    (154, 'REGISTERED', 'Ta Anh Uyen', 'cust154@gmail.com', '987654', '079090000154', 'Can Tho', 'ACTIVE', 0),
    (155, 'REGISTERED', 'Vo Anh Vinh', 'cust155@gmail.com', '987654', '079090000155', 'Bien Hoa', 'ACTIVE', 0),
    (156, 'REGISTERED', 'Phan Anh Yen', 'cust156@gmail.com', '987654', '079090000156', 'Thu Duc', 'ACTIVE', 0),
    (157, 'REGISTERED', 'Cao Anh Bao', 'cust157@gmail.com', '987654', '079090000157', 'Vung Tau', 'ACTIVE', 0),
    (158, 'REGISTERED', 'Mai Anh Chi', 'cust158@gmail.com', '987654', '079090000158', 'Nha Trang', 'ACTIVE', 0),
    (159, 'REGISTERED', 'Trinh Anh Dat', 'cust159@gmail.com', '987654', '079090000159', 'Hue', 'ACTIVE', 0),
    (160, 'REGISTERED', 'Kieu Anh Ha', 'cust160@gmail.com', '987654', '079090000160', 'Da Lat', 'ACTIVE', 0),
    (161, 'REGISTERED', 'Luong Anh Hung', 'cust161@gmail.com', '987654', '079090000161', 'Ho Chi Minh City', 'ACTIVE', 0),
    (162, 'REGISTERED', 'Ninh Anh Khanh', 'cust162@gmail.com', '987654', '079090000162', 'Ha Noi', 'ACTIVE', 0),
    (163, 'REGISTERED', 'Ong Anh Linh', 'cust163@gmail.com', '987654', '079090000163', 'Da Nang', 'ACTIVE', 0),
    (164, 'REGISTERED', 'Phi Anh My', 'cust164@gmail.com', '987654', '079090000164', 'Can Tho', 'ACTIVE', 0),
    (165, 'REGISTERED', 'Quach Anh Nga', 'cust165@gmail.com', '987654', '079090000165', 'Bien Hoa', 'ACTIVE', 0),
    (166, 'REGISTERED', 'To Anh Phong', 'cust166@gmail.com', '987654', '079090000166', 'Thu Duc', 'ACTIVE', 0),
    (167, 'REGISTERED', 'Chau Anh Quyen', 'cust167@gmail.com', '987654', '079090000167', 'Vung Tau', 'ACTIVE', 0),
    (168, 'REGISTERED', 'Ha Anh An', 'cust168@gmail.com', '987654', '079090000168', 'Nha Trang', 'ACTIVE', 0),
    (169, 'REGISTERED', 'Trieu Anh Binh', 'cust169@gmail.com', '987654', '079090000169', 'Hue', 'ACTIVE', 0),
    (170, 'REGISTERED', 'Dang Anh Cuong', 'cust170@gmail.com', '987654', '079090000170', 'Da Lat', 'ACTIVE', 0),
    (171, 'REGISTERED', 'Nguyen Duc Em', 'cust171@gmail.com', '987654', '079090000171', 'Ho Chi Minh City', 'ACTIVE', 0),
    (172, 'REGISTERED', 'Tran Duc Phuong', 'cust172@gmail.com', '987654', '079090000172', 'Ha Noi', 'ACTIVE', 0),
    (173, 'REGISTERED', 'Le Duc Giang', 'cust173@gmail.com', '987654', '079090000173', 'Da Nang', 'ACTIVE', 0),
    (174, 'REGISTERED', 'Pham Duc Khang', 'cust174@gmail.com', '987654', '079090000174', 'Can Tho', 'ACTIVE', 0),
    (175, 'REGISTERED', 'Hoang Duc Lan', 'cust175@gmail.com', '987654', '079090000175', 'Bien Hoa', 'ACTIVE', 0),
    (176, 'REGISTERED', 'Vu Duc Long', 'cust176@gmail.com', '987654', '079090000176', 'Thu Duc', 'ACTIVE', 0),
    (177, 'REGISTERED', 'Dang Duc Nam', 'cust177@gmail.com', '987654', '079090000177', 'Vung Tau', 'ACTIVE', 0),
    (178, 'REGISTERED', 'Bui Duc Oanh', 'cust178@gmail.com', '987654', '079090000178', 'Nha Trang', 'ACTIVE', 0),
    (179, 'REGISTERED', 'Do Duc Phat', 'cust179@gmail.com', '987654', '079090000179', 'Hue', 'ACTIVE', 0),
    (180, 'REGISTERED', 'Ngo Duc Quan', 'cust180@gmail.com', '987654', '079090000180', 'Da Lat', 'ACTIVE', 0),
    (181, 'REGISTERED', 'Duong Duc Sang', 'cust181@gmail.com', '987654', '079090000181', 'Ho Chi Minh City', 'ACTIVE', 0),
    (182, 'REGISTERED', 'Ly Duc Tam', 'cust182@gmail.com', '987654', '079090000182', 'Ha Noi', 'ACTIVE', 0),
    (183, 'REGISTERED', 'Dinh Duc Uyen', 'cust183@gmail.com', '987654', '079090000183', 'Da Nang', 'ACTIVE', 0),
    (184, 'REGISTERED', 'Ta Duc Vinh', 'cust184@gmail.com', '987654', '079090000184', 'Can Tho', 'ACTIVE', 0),
    (185, 'REGISTERED', 'Vo Duc Yen', 'cust185@gmail.com', '987654', '079090000185', 'Bien Hoa', 'ACTIVE', 0),
    (186, 'REGISTERED', 'Phan Duc Bao', 'cust186@gmail.com', '987654', '079090000186', 'Thu Duc', 'ACTIVE', 0),
    (187, 'REGISTERED', 'Cao Duc Chi', 'cust187@gmail.com', '987654', '079090000187', 'Vung Tau', 'ACTIVE', 0),
    (188, 'REGISTERED', 'Mai Duc Dat', 'cust188@gmail.com', '987654', '079090000188', 'Nha Trang', 'ACTIVE', 0),
    (189, 'REGISTERED', 'Trinh Duc Ha', 'cust189@gmail.com', '987654', '079090000189', 'Hue', 'ACTIVE', 0),
    (190, 'REGISTERED', 'Kieu Duc Hung', 'cust190@gmail.com', '987654', '079090000190', 'Da Lat', 'ACTIVE', 0),
    (191, 'REGISTERED', 'Luong Duc Khanh', 'cust191@gmail.com', '987654', '079090000191', 'Ho Chi Minh City', 'ACTIVE', 0),
    (192, 'REGISTERED', 'Ninh Duc Linh', 'cust192@gmail.com', '987654', '079090000192', 'Ha Noi', 'ACTIVE', 0),
    (193, 'REGISTERED', 'Ong Duc My', 'cust193@gmail.com', '987654', '079090000193', 'Da Nang', 'ACTIVE', 0),
    (194, 'REGISTERED', 'Phi Duc Nga', 'cust194@gmail.com', '987654', '079090000194', 'Can Tho', 'ACTIVE', 0),
    (195, 'REGISTERED', 'Quach Duc Phong', 'cust195@gmail.com', '987654', '079090000195', 'Bien Hoa', 'ACTIVE', 0),
    (196, 'REGISTERED', 'To Duc Quyen', 'cust196@gmail.com', '987654', '079090000196', 'Thu Duc', 'ACTIVE', 0),
    (197, 'REGISTERED', 'Chau Duc An', 'cust197@gmail.com', '987654', '079090000197', 'Vung Tau', 'ACTIVE', 0),
    (198, 'REGISTERED', 'Ha Duc Binh', 'cust198@gmail.com', '987654', '079090000198', 'Nha Trang', 'ACTIVE', 0),
    (199, 'REGISTERED', 'Trieu Duc Cuong', 'cust199@gmail.com', '987654', '079090000199', 'Hue', 'ACTIVE', 0),
    (200, 'REGISTERED', 'Dang Duc Dung', 'cust200@gmail.com', '987654', '079090000200', 'Da Lat', 'ACTIVE', 0),
    (201, 'REGISTERED', 'Nguyen Thanh Phuong', 'cust201@gmail.com', '987654', '079090000201', 'Ho Chi Minh City', 'ACTIVE', 0),
    (202, 'REGISTERED', 'Tran Thanh Giang', 'cust202@gmail.com', '987654', '079090000202', 'Ha Noi', 'ACTIVE', 0),
    (203, 'REGISTERED', 'Le Thanh Khang', 'cust203@gmail.com', '987654', '079090000203', 'Da Nang', 'ACTIVE', 0),
    (204, 'REGISTERED', 'Pham Thanh Lan', 'cust204@gmail.com', '987654', '079090000204', 'Can Tho', 'ACTIVE', 0),
    (205, 'REGISTERED', 'Hoang Thanh Long', 'cust205@gmail.com', '987654', '079090000205', 'Bien Hoa', 'ACTIVE', 0),
    (206, 'REGISTERED', 'Vu Thanh Nam', 'cust206@gmail.com', '987654', '079090000206', 'Thu Duc', 'ACTIVE', 0),
    (207, 'REGISTERED', 'Dang Thanh Oanh', 'cust207@gmail.com', '987654', '079090000207', 'Vung Tau', 'ACTIVE', 0),
    (208, 'REGISTERED', 'Bui Thanh Phat', 'cust208@gmail.com', '987654', '079090000208', 'Nha Trang', 'ACTIVE', 0),
    (209, 'REGISTERED', 'Do Thanh Quan', 'cust209@gmail.com', '987654', '079090000209', 'Hue', 'ACTIVE', 0),
    (210, 'REGISTERED', 'Ngo Thanh Sang', 'cust210@gmail.com', '987654', '079090000210', 'Da Lat', 'ACTIVE', 0),
    (211, 'REGISTERED', 'Duong Thanh Tam', 'cust211@gmail.com', '987654', '079090000211', 'Ho Chi Minh City', 'ACTIVE', 0),
    (212, 'REGISTERED', 'Ly Thanh Uyen', 'cust212@gmail.com', '987654', '079090000212', 'Ha Noi', 'ACTIVE', 0),
    (213, 'REGISTERED', 'Dinh Thanh Vinh', 'cust213@gmail.com', '987654', '079090000213', 'Da Nang', 'ACTIVE', 0),
    (214, 'REGISTERED', 'Ta Thanh Yen', 'cust214@gmail.com', '987654', '079090000214', 'Can Tho', 'ACTIVE', 0),
    (215, 'REGISTERED', 'Vo Thanh Bao', 'cust215@gmail.com', '987654', '079090000215', 'Bien Hoa', 'ACTIVE', 0),
    (216, 'REGISTERED', 'Phan Thanh Chi', 'cust216@gmail.com', '987654', '079090000216', 'Thu Duc', 'ACTIVE', 0),
    (217, 'REGISTERED', 'Cao Thanh Dat', 'cust217@gmail.com', '987654', '079090000217', 'Vung Tau', 'ACTIVE', 0),
    (218, 'REGISTERED', 'Mai Thanh Ha', 'cust218@gmail.com', '987654', '079090000218', 'Nha Trang', 'ACTIVE', 0),
    (219, 'REGISTERED', 'Trinh Thanh Hung', 'cust219@gmail.com', '987654', '079090000219', 'Hue', 'ACTIVE', 0),
    (220, 'REGISTERED', 'Kieu Thanh Khanh', 'cust220@gmail.com', '987654', '079090000220', 'Da Lat', 'ACTIVE', 0),
    (221, 'REGISTERED', 'Luong Thanh Linh', 'cust221@gmail.com', '987654', '079090000221', 'Ho Chi Minh City', 'ACTIVE', 0),
    (222, 'REGISTERED', 'Ninh Thanh My', 'cust222@gmail.com', '987654', '079090000222', 'Ha Noi', 'ACTIVE', 0),
    (223, 'REGISTERED', 'Ong Thanh Nga', 'cust223@gmail.com', '987654', '079090000223', 'Da Nang', 'ACTIVE', 0),
    (224, 'REGISTERED', 'Phi Thanh Phong', 'cust224@gmail.com', '987654', '079090000224', 'Can Tho', 'ACTIVE', 0),
    (225, 'REGISTERED', 'Quach Thanh Quyen', 'cust225@gmail.com', '987654', '079090000225', 'Bien Hoa', 'ACTIVE', 0),
    (226, 'REGISTERED', 'To Thanh An', 'cust226@gmail.com', '987654', '079090000226', 'Thu Duc', 'ACTIVE', 0),
    (227, 'REGISTERED', 'Chau Thanh Binh', 'cust227@gmail.com', '987654', '079090000227', 'Vung Tau', 'ACTIVE', 0),
    (228, 'REGISTERED', 'Ha Thanh Cuong', 'cust228@gmail.com', '987654', '079090000228', 'Nha Trang', 'ACTIVE', 0),
    (229, 'REGISTERED', 'Trieu Thanh Dung', 'cust229@gmail.com', '987654', '079090000229', 'Hue', 'ACTIVE', 0),
    (230, 'REGISTERED', 'Dang Thanh Em', 'cust230@gmail.com', '987654', '079090000230', 'Da Lat', 'ACTIVE', 0);
INSERT INTO vehicle (vehicle_id, customer_id, vehicle_type_id, license_plate) VALUES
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
-- =====================================================================

SELECT setval(pg_get_serial_sequence('customer', 'customer_id'), COALESCE((SELECT MAX(customer_id) FROM customer), 1));
SELECT setval(pg_get_serial_sequence('vehicle', 'vehicle_id'),   COALESCE((SELECT MAX(vehicle_id)  FROM vehicle),  1));

-- 10. Bookings (274 rows; resolves canonical customer_id & vehicle_id)
-- =====================================================================
DROP TABLE IF EXISTS pg_temp.seed_bookings;
CREATE TEMP TABLE seed_bookings (
    booking_id          INTEGER      NOT NULL PRIMARY KEY,
    customer_name       VARCHAR(100) NOT NULL,
    customer_email      VARCHAR(100) NOT NULL,
    license_plate       VARCHAR(20)  NOT NULL,
    vehicle_type_id     SMALLINT     NOT NULL,
    slot_id             INTEGER      NOT NULL,
    target_time         TIMESTAMP(0) NOT NULL,
    departure_time      TIMESTAMP(0) NULL,
    status              VARCHAR(20)  NOT NULL,
    cancellation_reason VARCHAR(500) NULL,
    edit_reason         VARCHAR(500) NULL
);
INSERT INTO seed_bookings (booking_id, customer_name, customer_email, license_plate, vehicle_type_id, slot_id, target_time, departure_time, status, cancellation_reason, edit_reason) VALUES
    (1, 'Nguyen Minh Anh', 'baondq47@gmail.com', '51A-123.45', 1, 1, (LOCALTIMESTAMP(0) - INTERVAL '45 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (2, 'Tran Thu Ha', 'phamankhangcm@gmail.com', '30G-456.78', 1, 2, (LOCALTIMESTAMP(0) - INTERVAL '30 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (3, 'Le Quang Huy', 'quocbaophulong@gmail.com', '59P2-789.01', 1, 3, (LOCALTIMESTAMP(0) - INTERVAL '20 minutes'), NULL, 'NEEDS_REVIEW', NULL, 'Demo booking requires staff review.'),
    (4, 'Pham Tung Duong', 'dphamtung123@gmail.com', '43A-234.56', 1, 4, (LOCALTIMESTAMP(0) - INTERVAL '5 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (5, 'Vo Ngoc Lan', 'ngoclan@gmail.com', '92F1-567.89', 1, 5, (LOCALTIMESTAMP(0) - INTERVAL '2 minutes'), NULL, 'CANCELLED', 'Customer requested cancellation.', NULL),
    (6, 'Dang Thanh Nam', 'thanhnam@gmail.com', '60C-345.67', 1, 6, LOCALTIMESTAMP(0), NULL, 'ACTIVE', NULL, NULL),
    (7, 'Bui Mai Phuong', 'maiphuong@gmail.com', '37K1-678.90', 1, 7, (LOCALTIMESTAMP(0) - INTERVAL '8 minutes'), NULL, 'PENDING_APPROVAL', NULL, NULL),
    (8, 'Hoang Duc Long', 'duclong@gmail.com', '29H-901.23', 1, 8, (LOCALTIMESTAMP(0) + INTERVAL '15 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (9, 'Nguyen Kim Oanh', 'kimoanh@gmail.com', '47T-234.56', 1, 9, (LOCALTIMESTAMP(0) + INTERVAL '20 minutes'), NULL, 'CHECKED_IN', NULL, NULL),
    (10, 'Ta Minh Khoa', 'minhkhoa@gmail.com', '88A-567.89', 1, 10, (LOCALTIMESTAMP(0) + INTERVAL '25 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (11, 'Ho Hoang Phuong', 'hoangphuong@gmail.com', '15A-719.93', 1, 14, (LOCALTIMESTAMP(0) + INTERVAL '35 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (12, 'Ho Kim Linh', 'kimlinh@gmail.com', '70A-909.60', 1, 27, (LOCALTIMESTAMP(0) + INTERVAL '45 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (13, 'Ngo Van Phong', 'vanphong@gmail.com', '47C-230.76', 3, 313, (LOCALTIMESTAMP(0) + INTERVAL '60 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (14, 'Nguyen Duc Trang', 'ductrang@gmail.com', '94A-365.63', 3, 314, (LOCALTIMESTAMP(0) + INTERVAL '75 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (15, 'Ly Huu Bao', 'huubao@gmail.com', '23C-558.86', 2, 215, (LOCALTIMESTAMP(0) + INTERVAL '90 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (16, 'Ngo Minh Tuan', 'minhtuan@gmail.com', '69C-401.54', 2, 194, (LOCALTIMESTAMP(0) + INTERVAL '110 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (17, 'Pham Kim Nam', 'kimnam@gmail.com', '23C-773.33', 1, 20, (LOCALTIMESTAMP(0) + INTERVAL '130 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (18, 'Nguyen Mai Bao', 'maibao@gmail.com', '12C-493.49', 1, 26, (LOCALTIMESTAMP(0) + INTERVAL '150 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (19, 'Nguyen Minh Hien', 'minhhien@gmail.com', '69A-229.16', 1, 30, (LOCALTIMESTAMP(0) + INTERVAL '175 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (20, 'Nguyen Thi Bao', 'thibao@gmail.com', '41C-846.95', 2, 195, (LOCALTIMESTAMP(0) + INTERVAL '195 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (21, 'Do Xuan Kien', 'xuankien@gmail.com', '26C-306.79', 1, 5, (LOCALTIMESTAMP(0) + INTERVAL '215 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (22, 'Ho Gia Long', 'gialong@gmail.com', '73A-902.32', 2, 196, (LOCALTIMESTAMP(0) + INTERVAL '240 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (23, 'Ho Xuan Long', 'xuanlong@gmail.com', '27C-273.87', 1, 33, (LOCALTIMESTAMP(0) + INTERVAL '260 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (24, 'Bui Quang Lan', 'quanglan@gmail.com', '21C-435.21', 3, 315, (LOCALTIMESTAMP(0) + INTERVAL '280 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (25, 'Ly Gia Nam', 'gianam@gmail.com', '14C-840.60', 3, 316, (LOCALTIMESTAMP(0) + INTERVAL '15 minutes'), NULL, 'CANCELLED', 'Customer requested cancellation.', NULL),
    (26, 'Dang Minh Huy', 'minhhuy@gmail.com', '54A-808.86', 1, 31, (LOCALTIMESTAMP(0) + INTERVAL '295 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (27, 'Phan Thanh Khoa', 'thanhkhoa@gmail.com', '30C-874.45', 2, 197, (LOCALTIMESTAMP(0) + INTERVAL '310 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (28, 'Le Minh Ha', 'minhha@gmail.com', '38C-579.69', 1, 43, (LOCALTIMESTAMP(0) + INTERVAL '20 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (29, 'Ho Thanh Oanh', 'thanhoanh@gmail.com', '39A-922.71', 1, 25, (LOCALTIMESTAMP(0) + INTERVAL '40 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (30, 'Ho Kim Huyen', 'kimhuyen@gmail.com', '35A-531.93', 2, 198, (LOCALTIMESTAMP(0) + INTERVAL '65 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (31, 'Ly Xuan Trang', 'xuantrang@gmail.com', '86A-974.77', 2, 199, (LOCALTIMESTAMP(0) + INTERVAL '85 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (32, 'Bui Minh Lan', 'minhlan@gmail.com', '70A-490.16', 1, 19, (LOCALTIMESTAMP(0) + INTERVAL '120 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (33, 'Ngo Thu Dat', 'thudat@gmail.com', '40C-793.25', 1, 31, (LOCALTIMESTAMP(0) + INTERVAL '140 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (34, 'Ly Thu Hien', 'thuhien@gmail.com', '41C-109.40', 1, 4, (LOCALTIMESTAMP(0) + INTERVAL '160 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (35, 'Ly Thu Ha', 'thuha@gmail.com', '24A-688.11', 3, 317, (LOCALTIMESTAMP(0) + INTERVAL '180 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (36, 'Phan Duc Phat', 'ducphat@gmail.com', '52A-410.16', 1, 7, (LOCALTIMESTAMP(0) + INTERVAL '205 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (37, 'Bui Minh Long', 'minhlong@gmail.com', '57C-463.65', 1, 41, (LOCALTIMESTAMP(0) + INTERVAL '225 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (38, 'Bui Van Khoa', 'vankhoa@gmail.com', '83A-866.12', 1, 40, (LOCALTIMESTAMP(0) + INTERVAL '250 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (39, 'Le Minh Trang', 'minhtrang@gmail.com', '25A-187.95', 3, 318, (LOCALTIMESTAMP(0) + INTERVAL '270 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (40, 'Dang Van Long', 'vanlong@gmail.com', '78C-741.17', 3, 319, (LOCALTIMESTAMP(0) + INTERVAL '290 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (41, 'Le Quang Huyen', 'quanghuyen@gmail.com', '97C-911.18', 2, 200, (LOCALTIMESTAMP(0) + INTERVAL '305 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (42, 'Tran Thu Linh', 'thulinh@gmail.com', '40C-206.12', 1, 19, (LOCALTIMESTAMP(0) + INTERVAL '18 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (43, 'Phan Thanh Huy', 'thanhhuy@gmail.com', '45C-696.60', 1, 28, (LOCALTIMESTAMP(0) + INTERVAL '48 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (44, 'Phan Minh Huyen', 'minhhuyen@gmail.com', '45A-202.72', 3, 320, (LOCALTIMESTAMP(0) + INTERVAL '95 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (45, 'Tran Duc Nam', 'ducnam@gmail.com', '42C-948.69', 3, 321, (LOCALTIMESTAMP(0) + INTERVAL '135 minutes'), NULL, 'CANCELLED', 'Customer requested cancellation.', NULL),
    (46, 'Vu Thu Tuan', 'thutuan@gmail.com', '47A-278.63', 1, 47, (LOCALTIMESTAMP(0) + INTERVAL '145 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (47, 'Pham Duc Oanh', 'ducoanh@gmail.com', '68C-808.87', 2, 201, (LOCALTIMESTAMP(0) + INTERVAL '185 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (48, 'Pham Mai Hien', 'maihien@gmail.com', '57A-334.73', 3, 322, (LOCALTIMESTAMP(0) + INTERVAL '230 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (49, 'Pham Quang Nam', 'quangnam@gmail.com', '54C-454.78', 2, 202, (LOCALTIMESTAMP(0) + INTERVAL '275 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (50, 'Tran Thi Long', 'thilong@gmail.com', '10A-260.18', 3, 323, (LOCALTIMESTAMP(0) + INTERVAL '300 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (51, 'Tran Minh Lan', 'minhlan@gmail.com', '79C-508.97', 2, 203, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '8 hours') - INTERVAL '7 days'), NULL, 'COMPLETED', NULL, NULL),
    (52, 'Tran Quang Linh', 'quanglinh@gmail.com', '66A-280.55', 3, 324, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '9 hours') - INTERVAL '6 days'), NULL, 'COMPLETED', NULL, NULL),
    (53, 'Ho Ngoc Lan', 'ngoclan@gmail.com', '96C-316.41', 1, 49, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '10 hours') - INTERVAL '5 days'), NULL, 'COMPLETED', NULL, NULL),
    (54, 'Tran Kim Huy', 'kimhuy@gmail.com', '56A-873.56', 2, 204, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '11 hours') - INTERVAL '4 days'), NULL, 'COMPLETED', NULL, NULL),
    (55, 'Pham Thanh Huyen', 'thanhhuyen@gmail.com', '39C-374.74', 1, 21, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '12 hours') - INTERVAL '3 days'), NULL, 'COMPLETED', NULL, NULL),
    (56, 'Do Mai Huyen', 'maihuyen@gmail.com', '75A-931.60', 1, 22, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '13 hours') - INTERVAL '2 days'), NULL, 'COMPLETED', NULL, NULL),
    (57, 'Bui Kim Kien', 'kimkien@gmail.com', '86C-190.55', 1, 43, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '14 hours') - INTERVAL '1 day'), NULL, 'COMPLETED', NULL, NULL),
    (58, 'Le Kim Ha', 'kimha@gmail.com', '34A-348.55', 2, 205, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '15 hours') - INTERVAL '1 day'), NULL, 'COMPLETED', NULL, NULL),
    (59, 'Ho Ngoc Lan', 'ngoclan@gmail.com', '71A-208.79', 3, 325, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '16 hours') - INTERVAL '1 day'), NULL, 'COMPLETED', NULL, NULL),
    (60, 'Ngo Duc Thao', 'ducthao@gmail.com', '34C-615.69', 1, 4, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '17 hours') - INTERVAL '1 day'), NULL, 'COMPLETED', NULL, NULL),
    (61, 'Phan Ngoc Kien', 'ngockien@gmail.com', '70A-294.84', 3, 326, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '9 hours') + INTERVAL '1 day'), NULL, 'ACTIVE', NULL, NULL),
    (62, 'Tran Minh Bao', 'minhbao@gmail.com', '52A-462.13', 2, 206, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '10 hours') + INTERVAL '1 day'), NULL, 'CANCELLED', 'Customer requested cancellation.', NULL),
    (63, 'Dang Minh Hien', 'minhhien@gmail.com', '25C-798.52', 1, 10, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '11 hours') + INTERVAL '1 day'), NULL, 'ACTIVE', NULL, NULL),
    (64, 'Ngo Huu Oanh', 'huuoanh@gmail.com', '23A-899.68', 2, 207, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '13 hours') + INTERVAL '1 day'), NULL, 'ACTIVE', NULL, NULL),
    (65, 'Bui Duc Tuan', 'ductuan@gmail.com', '31A-499.32', 3, 327, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '10 hours') + INTERVAL '2 days'), NULL, 'ACTIVE', NULL, NULL),
    (66, 'Nguyen Ngoc Phat', 'ngocphat@gmail.com', '90A-207.77', 3, 328, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '14 hours') + INTERVAL '2 days'), NULL, 'ACTIVE', NULL, NULL),
    (67, 'Nguyen Hoang Linh', 'hoanglinh@gmail.com', '78C-184.59', 2, 208, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '8 hours') + INTERVAL '3 days'), NULL, 'ACTIVE', NULL, NULL),
    (68, 'Dang Kim Lan', 'kimlan@gmail.com', '40C-287.80', 2, 209, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '11 hours') + INTERVAL '3 days'), NULL, 'ACTIVE', NULL, NULL),
    (69, 'Vu Hoang Oanh', 'hoangoanh@gmail.com', '43A-668.71', 2, 210, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '9 hours') + INTERVAL '4 days'), NULL, 'ACTIVE', NULL, NULL),
    (70, 'Vu Quang Phuong', 'quangphuong@gmail.com', '58C-287.52', 2, 211, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '14 hours') + INTERVAL '4 days'), NULL, 'ACTIVE', NULL, NULL),
    (71, 'Bui Quang Lan', 'quanglan@gmail.com', '62C-749.38', 3, 329, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '10 hours') + INTERVAL '5 days'), NULL, 'ACTIVE', NULL, NULL),
    (72, 'Le Thi Phuong', 'thiphuong@gmail.com', '37C-271.20', 1, 7, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '15 hours') + INTERVAL '5 days'), NULL, 'ACTIVE', NULL, NULL),
    (73, 'Tran Duc Phong', 'ducphong@gmail.com', '58A-780.34', 1, 36, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '9 hours') + INTERVAL '6 days'), NULL, 'ACTIVE', NULL, NULL),
    (74, 'Vu Thanh Trang', 'thanhtrang@gmail.com', '18A-537.74', 3, 330, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '13 hours') + INTERVAL '6 days'), NULL, 'ACTIVE', NULL, NULL),
    (75, 'Tran Thanh Khoa', 'thanhkhoa@gmail.com', '36C-956.26', 2, 212, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '10 hours') + INTERVAL '7 days'), NULL, 'ACTIVE', NULL, NULL),
    (76, 'Ngo Gia Phat', 'giaphat@gmail.com', '32A-553.50', 2, 213, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '15 hours') + INTERVAL '7 days'), NULL, 'ACTIVE', NULL, NULL),
    (77, 'Tran Mai Hien', 'maihien@gmail.com', '37C-529.40', 3, 331, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '11 hours') + INTERVAL '8 days'), NULL, 'ACTIVE', NULL, NULL),
    (78, 'Le Kim Dat', 'kimdat@gmail.com', '69C-780.39', 1, 37, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '14 hours') + INTERVAL '8 days'), NULL, 'ACTIVE', NULL, NULL),
    (79, 'Le Thu Long', 'thulong@gmail.com', '10C-805.11', 2, 214, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '9 hours') + INTERVAL '9 days'), NULL, 'ACTIVE', NULL, NULL),
    (80, 'Ho Hoang Bao', 'hoangbao@gmail.com', '70C-703.54', 3, 332, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '12 hours') + INTERVAL '10 days'), NULL, 'ACTIVE', NULL, NULL);

INSERT INTO seed_bookings (booking_id, customer_name, customer_email, license_plate, vehicle_type_id, slot_id, target_time, departure_time, status, cancellation_reason, edit_reason) VALUES
    (81, 'Nguyen Van An', 'cust051@gmail.com', '22T-537.59', 1, 28, (LOCALTIMESTAMP(0) - INTERVAL '2 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (82, 'Tran Van Binh', 'cust052@gmail.com', '81P-560.26', 1, 6, (LOCALTIMESTAMP(0) - INTERVAL '3 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (83, 'Le Van Cuong', 'cust053@gmail.com', '50C-467.58', 1, 53, (LOCALTIMESTAMP(0) - INTERVAL '4 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (84, 'Pham Van Dung', 'cust054@gmail.com', '71E-786.77', 1, 185, (LOCALTIMESTAMP(0) - INTERVAL '5 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (85, 'Hoang Van Em', 'cust055@gmail.com', '74I-822.52', 1, 143, (LOCALTIMESTAMP(0) - INTERVAL '30 hours'), (LOCALTIMESTAMP(0) - INTERVAL '28 hours'), 'CHECKED_IN', NULL, NULL),
    (86, 'Vu Van Phuong', 'cust056@gmail.com', '32N-288.57', 2, 252, (LOCALTIMESTAMP(0) - INTERVAL '7 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (87, 'Dang Van Giang', 'cust057@gmail.com', '59V-675.21', 2, 193, (LOCALTIMESTAMP(0) - INTERVAL '2 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (88, 'Bui Van Khang', 'cust058@gmail.com', '37K-192.86', 2, 220, (LOCALTIMESTAMP(0) - INTERVAL '3 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (89, 'Do Van Lan', 'cust059@gmail.com', '91R-569.45', 2, 227, (LOCALTIMESTAMP(0) - INTERVAL '4 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (90, 'Ngo Van Long', 'cust060@gmail.com', '42W-914.34', 2, 264, (LOCALTIMESTAMP(0) - INTERVAL '5 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (91, 'Duong Van Nam', 'cust061@gmail.com', '56J-582.53', 3, 341, (LOCALTIMESTAMP(0) - INTERVAL '6 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (92, 'Ly Van Oanh', 'cust062@gmail.com', '92N-938.72', 3, 328, (LOCALTIMESTAMP(0) - INTERVAL '7 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (93, 'Dinh Van Phat', 'cust063@gmail.com', '17J-268.46', 3, 320, (LOCALTIMESTAMP(0) - INTERVAL '2 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (94, 'Ta Van Quan', 'cust064@gmail.com', '52S-430.17', 3, 343, (LOCALTIMESTAMP(0) - INTERVAL '3 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (95, 'Vo Van Sang', 'cust065@gmail.com', '66O-812.32', 3, 319, (LOCALTIMESTAMP(0) - INTERVAL '4 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (96, 'Phan Van Tam', 'cust066@gmail.com', '53F-952.51', 1, 531, (LOCALTIMESTAMP(0) - INTERVAL '5 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (97, 'Cao Van Uyen', 'cust067@gmail.com', '48A-337.57', 1, 435, (LOCALTIMESTAMP(0) - INTERVAL '6 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (98, 'Mai Van Vinh', 'cust068@gmail.com', '45X-450.94', 1, 549, (LOCALTIMESTAMP(0) - INTERVAL '7 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (99, 'Trinh Van Yen', 'cust069@gmail.com', '94Q-509.95', 1, 508, (LOCALTIMESTAMP(0) - INTERVAL '2 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (100, 'Kieu Van Bao', 'cust070@gmail.com', '63Z-820.39', 1, 427, (LOCALTIMESTAMP(0) - INTERVAL '3 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (101, 'Luong Van Chi', 'cust071@gmail.com', '71V-304.89', 2, 647, (LOCALTIMESTAMP(0) - INTERVAL '4 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (102, 'Ninh Van Dat', 'cust072@gmail.com', '36M-271.40', 2, 642, (LOCALTIMESTAMP(0) - INTERVAL '5 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (103, 'Ong Van Ha', 'cust073@gmail.com', '61H-700.49', 2, 575, (LOCALTIMESTAMP(0) - INTERVAL '6 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (104, 'Phi Van Hung', 'cust074@gmail.com', '77X-405.92', 2, 649, (LOCALTIMESTAMP(0) - INTERVAL '7 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (105, 'Quach Van Khanh', 'cust075@gmail.com', '54I-301.61', 3, 706, (LOCALTIMESTAMP(0) - INTERVAL '2 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (106, 'To Van Linh', 'cust076@gmail.com', '56L-815.94', 3, 739, (LOCALTIMESTAMP(0) - INTERVAL '3 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (107, 'Chau Van My', 'cust077@gmail.com', '80S-902.66', 3, 698, (LOCALTIMESTAMP(0) - INTERVAL '4 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (108, 'Ha Van Nga', 'cust078@gmail.com', '39W-942.73', 3, 695, (LOCALTIMESTAMP(0) - INTERVAL '5 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (109, 'Nguyen Van An', 'guest001@gmail.com', '85S-250.65', 1, 9, (LOCALTIMESTAMP(0) - INTERVAL '2 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (110, 'Pham Thanh Khang', 'guest002@gmail.com', '36J-164.18', 1, 20, (LOCALTIMESTAMP(0) - INTERVAL '3 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (111, 'Dang Hoang Sang', 'guest003@gmail.com', '78B-382.41', 1, 173, (LOCALTIMESTAMP(0) - INTERVAL '4 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (112, 'Ngo Van Dat', 'guest004@gmail.com', '64W-623.61', 1, 190, (LOCALTIMESTAMP(0) - INTERVAL '5 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (113, 'Dinh Thanh Phong', 'guest005@gmail.com', '92B-127.24', 2, 276, (LOCALTIMESTAMP(0) - INTERVAL '6 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (114, 'Phan Hoang Phuong', 'guest006@gmail.com', '63U-506.54', 2, 312, (LOCALTIMESTAMP(0) - INTERVAL '7 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (115, 'Trinh Van Phat', 'guest007@gmail.com', '11Y-316.88', 2, 212, (LOCALTIMESTAMP(0) - INTERVAL '2 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (116, 'Ninh Thanh Bao', 'guest008@gmail.com', '89P-123.90', 2, 250, (LOCALTIMESTAMP(0) - INTERVAL '3 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (117, 'Quach Hoang My', 'guest009@gmail.com', '56I-559.78', 3, 324, (LOCALTIMESTAMP(0) - INTERVAL '4 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (118, 'Ha Van Dung', 'guest010@gmail.com', '63K-983.71', 3, 340, (LOCALTIMESTAMP(0) - INTERVAL '5 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (119, 'Nguyen Thanh Nam', 'guest011@gmail.com', '34Y-102.52', 3, 336, (LOCALTIMESTAMP(0) - INTERVAL '6 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (120, 'Pham Hoang Vinh', 'guest012@gmail.com', '63S-364.62', 3, 354, (LOCALTIMESTAMP(0) - INTERVAL '7 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (121, 'Dang Van Khanh', 'guest013@gmail.com', '64A-552.29', 1, 424, (LOCALTIMESTAMP(0) - INTERVAL '2 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (122, 'Ngo Thanh Binh', 'guest014@gmail.com', '71N-145.30', 1, 443, (LOCALTIMESTAMP(0) - INTERVAL '3 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (123, 'Dinh Hoang Lan', 'guest015@gmail.com', '26O-394.40', 1, 557, (LOCALTIMESTAMP(0) - INTERVAL '4 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (124, 'Phan Van Tam', 'guest016@gmail.com', '85N-660.68', 1, 521, (LOCALTIMESTAMP(0) - INTERVAL '5 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (125, 'Trinh Thanh Ha', 'guest017@gmail.com', '46L-207.11', 2, 574, (LOCALTIMESTAMP(0) - INTERVAL '6 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (126, 'Ninh Hoang Quyen', 'guest018@gmail.com', '51R-223.85', 2, 657, (LOCALTIMESTAMP(0) - INTERVAL '7 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (127, 'Quach Van Giang', 'guest019@gmail.com', '53C-418.62', 2, 595, (LOCALTIMESTAMP(0) - INTERVAL '2 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (128, 'Ha Thanh Quan', 'guest020@gmail.com', '72C-504.50', 2, 677, (LOCALTIMESTAMP(0) - INTERVAL '3 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (129, 'Nguyen Hoang Chi', 'guest021@gmail.com', '15L-105.41', 3, 689, (LOCALTIMESTAMP(0) - INTERVAL '4 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (130, 'Pham Van Nga', 'guest022@gmail.com', '91H-384.72', 3, 737, (LOCALTIMESTAMP(0) - INTERVAL '5 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (131, 'Dang Thanh Em', 'guest023@gmail.com', '89Y-267.62', 3, 713, (LOCALTIMESTAMP(0) - INTERVAL '6 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (132, 'Ngo Hoang Oanh', 'guest024@gmail.com', '54Y-144.11', 3, 742, (LOCALTIMESTAMP(0) - INTERVAL '7 hours'), NULL, 'CHECKED_IN', NULL, NULL),
    (133, 'Trieu Van Phong', 'cust079@gmail.com', '41I-415.56', 1, 115, (CURRENT_DATE::TIMESTAMP(0) + INTERVAL '6 hours'), NULL, 'ACTIVE', NULL, NULL),
    (134, 'Dang Van Quyen', 'cust080@gmail.com', '48B-765.64', 1, 72, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '1 day') + INTERVAL '9 hours') + INTERVAL '7 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (135, 'Nguyen Thi Binh', 'cust081@gmail.com', '41J-619.52', 1, 148, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '2 days') + INTERVAL '12 hours') + INTERVAL '14 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (136, 'Tran Thi Cuong', 'cust082@gmail.com', '50Z-191.82', 1, 70, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '3 days') + INTERVAL '15 hours') + INTERVAL '21 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (137, 'Le Thi Dung', 'cust083@gmail.com', '81M-306.28', 1, 77, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '4 days') + INTERVAL '18 hours') + INTERVAL '28 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (138, 'Pham Thi Em', 'cust084@gmail.com', '37M-313.37', 1, 150, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '5 days') + INTERVAL '6 hours') + INTERVAL '35 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (139, 'Hoang Thi Phuong', 'cust085@gmail.com', '47B-298.43', 1, 161, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '6 days') + INTERVAL '9 hours') + INTERVAL '42 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (140, 'Vu Thi Giang', 'cust086@gmail.com', '26R-557.83', 1, 122, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '7 days') + INTERVAL '12 hours') + INTERVAL '49 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (141, 'Dang Thi Khang', 'cust087@gmail.com', '87O-679.36', 1, 18, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '8 days') + INTERVAL '15 hours') + INTERVAL '56 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (142, 'Bui Thi Lan', 'cust088@gmail.com', '18Q-167.30', 1, 17, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '9 days') + INTERVAL '18 hours') + INTERVAL '3 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (143, 'Do Thi Long', 'cust089@gmail.com', '93A-486.97', 1, 145, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '10 days') + INTERVAL '6 hours') + INTERVAL '10 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (144, 'Ngo Thi Nam', 'cust090@gmail.com', '72O-495.86', 1, 114, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '11 days') + INTERVAL '9 hours') + INTERVAL '17 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (145, 'Duong Thi Oanh', 'cust091@gmail.com', '50O-374.27', 1, 78, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '12 days') + INTERVAL '12 hours') + INTERVAL '24 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (146, 'Ly Thi Phat', 'cust092@gmail.com', '60L-194.18', 1, 98, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '13 days') + INTERVAL '15 hours') + INTERVAL '31 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (147, 'Dinh Thi Quan', 'cust093@gmail.com', '65T-864.20', 1, 108, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '14 days') + INTERVAL '18 hours') + INTERVAL '38 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (148, 'Ta Thi Sang', 'cust094@gmail.com', '42Q-711.28', 1, 180, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '15 days') + INTERVAL '6 hours') + INTERVAL '45 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (149, 'Vo Thi Tam', 'cust095@gmail.com', '73C-361.71', 1, 62, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '16 days') + INTERVAL '9 hours') + INTERVAL '52 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (150, 'Phan Thi Uyen', 'cust096@gmail.com', '79Z-241.14', 2, 256, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '17 days') + INTERVAL '12 hours') + INTERVAL '59 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (151, 'Cao Thi Vinh', 'cust097@gmail.com', '30F-918.25', 2, 307, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '18 days') + INTERVAL '15 hours') + INTERVAL '6 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (152, 'Mai Thi Yen', 'cust098@gmail.com', '93S-529.63', 2, 273, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '19 days') + INTERVAL '18 hours') + INTERVAL '13 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (153, 'Trinh Thi Bao', 'cust099@gmail.com', '18S-664.62', 2, 269, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '6 hours') + INTERVAL '20 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (154, 'Kieu Thi Chi', 'cust100@gmail.com', '16P-389.10', 2, 240, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '1 day') + INTERVAL '9 hours') + INTERVAL '27 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (155, 'Luong Thi Dat', 'cust101@gmail.com', '69X-828.56', 2, 270, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '2 days') + INTERVAL '12 hours') + INTERVAL '34 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (156, 'Ninh Thi Ha', 'cust102@gmail.com', '85K-922.68', 2, 262, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '3 days') + INTERVAL '15 hours') + INTERVAL '41 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (157, 'Ong Thi Hung', 'cust103@gmail.com', '83C-204.88', 2, 223, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '4 days') + INTERVAL '18 hours') + INTERVAL '48 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (158, 'Phi Thi Khanh', 'cust104@gmail.com', '75Q-214.47', 2, 241, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '5 days') + INTERVAL '6 hours') + INTERVAL '55 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (159, 'Quach Thi Linh', 'cust105@gmail.com', '50Z-359.24', 2, 285, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '6 days') + INTERVAL '9 hours') + INTERVAL '2 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (160, 'To Thi My', 'cust106@gmail.com', '46O-312.31', 2, 218, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '7 days') + INTERVAL '12 hours') + INTERVAL '9 minutes'), NULL, 'ACTIVE', NULL, NULL);

INSERT INTO seed_bookings (booking_id, customer_name, customer_email, license_plate, vehicle_type_id, slot_id, target_time, departure_time, status, cancellation_reason, edit_reason) VALUES
    (161, 'Chau Thi Nga', 'cust107@gmail.com', '96L-349.49', 2, 310, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '8 days') + INTERVAL '15 hours') + INTERVAL '16 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (162, 'Ha Thi Phong', 'cust108@gmail.com', '87M-427.51', 2, 279, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '9 days') + INTERVAL '18 hours') + INTERVAL '23 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (163, 'Trieu Thi Quyen', 'cust109@gmail.com', '33G-573.57', 2, 272, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '10 days') + INTERVAL '6 hours') + INTERVAL '30 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (164, 'Dang Thi An', 'cust110@gmail.com', '30R-594.10', 2, 245, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '11 days') + INTERVAL '9 hours') + INTERVAL '37 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (165, 'Nguyen Minh Cuong', 'cust111@gmail.com', '55K-763.31', 2, 254, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '12 days') + INTERVAL '12 hours') + INTERVAL '44 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (166, 'Tran Minh Dung', 'cust112@gmail.com', '82K-585.76', 2, 196, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '13 days') + INTERVAL '15 hours') + INTERVAL '51 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (167, 'Le Minh Em', 'cust113@gmail.com', '40C-125.92', 3, 317, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '14 days') + INTERVAL '18 hours') + INTERVAL '58 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (168, 'Pham Minh Phuong', 'cust114@gmail.com', '14G-222.96', 3, 349, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '15 days') + INTERVAL '6 hours') + INTERVAL '5 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (169, 'Hoang Minh Giang', 'cust115@gmail.com', '22N-908.24', 3, 350, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '16 days') + INTERVAL '9 hours') + INTERVAL '12 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (170, 'Vu Minh Khang', 'cust116@gmail.com', '94X-908.70', 3, 322, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '17 days') + INTERVAL '12 hours') + INTERVAL '19 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (171, 'Dang Minh Lan', 'cust117@gmail.com', '93B-387.64', 3, 333, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '18 days') + INTERVAL '15 hours') + INTERVAL '26 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (172, 'Bui Minh Long', 'cust118@gmail.com', '65P-425.47', 3, 347, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '19 days') + INTERVAL '18 hours') + INTERVAL '33 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (173, 'Do Minh Nam', 'cust119@gmail.com', '42Y-711.97', 3, 314, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '6 hours') + INTERVAL '40 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (174, 'Ngo Minh Oanh', 'cust120@gmail.com', '59I-933.77', 3, 366, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '1 day') + INTERVAL '9 hours') + INTERVAL '47 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (175, 'Duong Minh Phat', 'cust121@gmail.com', '39Y-915.89', 3, 355, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '2 days') + INTERVAL '12 hours') + INTERVAL '54 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (176, 'Ly Minh Quan', 'cust122@gmail.com', '38R-199.31', 3, 363, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '3 days') + INTERVAL '15 hours') + INTERVAL '1 minute'), NULL, 'ACTIVE', NULL, NULL),
    (177, 'Dinh Minh Sang', 'cust123@gmail.com', '69I-860.26', 3, 351, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '4 days') + INTERVAL '18 hours') + INTERVAL '8 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (178, 'Ta Minh Tam', 'cust124@gmail.com', '31T-995.36', 3, 330, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '5 days') + INTERVAL '6 hours') + INTERVAL '15 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (179, 'Vo Minh Uyen', 'cust125@gmail.com', '93C-443.80', 3, 352, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '6 days') + INTERVAL '9 hours') + INTERVAL '22 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (180, 'Phan Minh Vinh', 'cust126@gmail.com', '14E-878.54', 3, 367, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '7 days') + INTERVAL '12 hours') + INTERVAL '29 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (181, 'Cao Minh Yen', 'cust127@gmail.com', '18I-223.66', 3, 360, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '8 days') + INTERVAL '15 hours') + INTERVAL '36 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (182, 'Mai Minh Bao', 'cust128@gmail.com', '92R-673.96', 3, 370, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '9 days') + INTERVAL '18 hours') + INTERVAL '43 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (183, 'Trinh Minh Chi', 'cust129@gmail.com', '59C-507.60', 1, 409, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '10 days') + INTERVAL '6 hours') + INTERVAL '50 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (184, 'Kieu Minh Dat', 'cust130@gmail.com', '47V-456.35', 1, 560, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '11 days') + INTERVAL '9 hours') + INTERVAL '57 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (185, 'Luong Minh Ha', 'cust131@gmail.com', '54H-738.16', 1, 533, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '12 days') + INTERVAL '12 hours') + INTERVAL '4 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (186, 'Ninh Minh Hung', 'cust132@gmail.com', '54M-400.92', 1, 482, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '13 days') + INTERVAL '15 hours') + INTERVAL '11 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (187, 'Ong Minh Khanh', 'cust133@gmail.com', '72O-899.71', 1, 457, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '14 days') + INTERVAL '18 hours') + INTERVAL '18 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (188, 'Phi Minh Linh', 'cust134@gmail.com', '20M-467.52', 1, 459, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '15 days') + INTERVAL '6 hours') + INTERVAL '25 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (189, 'Quach Minh My', 'cust135@gmail.com', '44L-693.66', 1, 499, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '16 days') + INTERVAL '9 hours') + INTERVAL '32 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (190, 'To Minh Nga', 'cust136@gmail.com', '75U-860.19', 1, 559, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '17 days') + INTERVAL '12 hours') + INTERVAL '39 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (191, 'Chau Minh Phong', 'cust137@gmail.com', '51E-258.73', 1, 375, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '18 days') + INTERVAL '15 hours') + INTERVAL '46 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (192, 'Ha Minh Quyen', 'cust138@gmail.com', '28J-969.60', 1, 386, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '19 days') + INTERVAL '18 hours') + INTERVAL '53 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (193, 'Trieu Minh An', 'cust139@gmail.com', '71I-270.62', 1, 413, (CURRENT_DATE::TIMESTAMP(0) + INTERVAL '6 hours'), NULL, 'ACTIVE', NULL, NULL),
    (194, 'Dang Minh Binh', 'cust140@gmail.com', '96P-380.44', 1, 470, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '1 day') + INTERVAL '9 hours') + INTERVAL '7 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (195, 'Nguyen Anh Dung', 'cust141@gmail.com', '19Y-331.11', 1, 536, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '2 days') + INTERVAL '12 hours') + INTERVAL '14 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (196, 'Tran Anh Em', 'cust142@gmail.com', '98S-138.48', 1, 535, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '3 days') + INTERVAL '15 hours') + INTERVAL '21 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (197, 'Le Anh Phuong', 'cust143@gmail.com', '61G-259.17', 1, 530, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '4 days') + INTERVAL '18 hours') + INTERVAL '28 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (198, 'Pham Anh Giang', 'cust144@gmail.com', '67T-415.19', 1, 467, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '5 days') + INTERVAL '6 hours') + INTERVAL '35 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (199, 'Hoang Anh Khang', 'cust145@gmail.com', '33Z-885.38', 2, 626, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '6 days') + INTERVAL '9 hours') + INTERVAL '42 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (200, 'Vu Anh Lan', 'cust146@gmail.com', '37F-607.87', 2, 617, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '7 days') + INTERVAL '12 hours') + INTERVAL '49 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (201, 'Dang Anh Long', 'cust147@gmail.com', '60B-827.13', 2, 596, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '8 days') + INTERVAL '15 hours') + INTERVAL '56 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (202, 'Bui Anh Nam', 'cust148@gmail.com', '90F-354.95', 2, 604, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '9 days') + INTERVAL '18 hours') + INTERVAL '3 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (203, 'Do Anh Oanh', 'cust149@gmail.com', '82F-529.65', 2, 664, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '10 days') + INTERVAL '6 hours') + INTERVAL '10 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (204, 'Ngo Anh Phat', 'cust150@gmail.com', '32I-151.97', 2, 666, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '11 days') + INTERVAL '9 hours') + INTERVAL '17 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (205, 'Duong Anh Quan', 'cust151@gmail.com', '12K-536.38', 2, 673, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '12 days') + INTERVAL '12 hours') + INTERVAL '24 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (206, 'Ly Anh Sang', 'cust152@gmail.com', '86B-783.58', 2, 636, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '13 days') + INTERVAL '15 hours') + INTERVAL '31 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (207, 'Dinh Anh Tam', 'cust153@gmail.com', '88J-108.37', 2, 582, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '14 days') + INTERVAL '18 hours') + INTERVAL '38 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (208, 'Ta Anh Uyen', 'cust154@gmail.com', '18I-789.51', 2, 615, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '15 days') + INTERVAL '6 hours') + INTERVAL '45 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (209, 'Vo Anh Vinh', 'cust155@gmail.com', '55Y-536.67', 2, 576, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '16 days') + INTERVAL '9 hours') + INTERVAL '52 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (210, 'Phan Anh Yen', 'cust156@gmail.com', '78I-796.44', 2, 675, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '17 days') + INTERVAL '12 hours') + INTERVAL '59 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (211, 'Cao Anh Bao', 'cust157@gmail.com', '82R-134.24', 2, 608, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '18 days') + INTERVAL '15 hours') + INTERVAL '6 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (212, 'Mai Anh Chi', 'cust158@gmail.com', '71M-480.50', 2, 674, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '19 days') + INTERVAL '18 hours') + INTERVAL '13 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (213, 'Trinh Anh Dat', 'cust159@gmail.com', '78N-857.97', 2, 637, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '6 hours') + INTERVAL '20 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (214, 'Kieu Anh Ha', 'cust160@gmail.com', '80O-645.61', 2, 672, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '1 day') + INTERVAL '9 hours') + INTERVAL '27 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (215, 'Luong Anh Hung', 'cust161@gmail.com', '27H-959.21', 3, 702, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '2 days') + INTERVAL '12 hours') + INTERVAL '34 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (216, 'Ninh Anh Khanh', 'cust162@gmail.com', '87J-442.41', 3, 712, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '3 days') + INTERVAL '15 hours') + INTERVAL '41 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (217, 'Ong Anh Linh', 'cust163@gmail.com', '15Z-196.72', 3, 736, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '4 days') + INTERVAL '18 hours') + INTERVAL '48 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (218, 'Phi Anh My', 'cust164@gmail.com', '65D-858.85', 3, 735, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '5 days') + INTERVAL '6 hours') + INTERVAL '55 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (219, 'Quach Anh Nga', 'cust165@gmail.com', '66W-102.73', 3, 688, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '6 days') + INTERVAL '9 hours') + INTERVAL '2 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (220, 'To Anh Phong', 'cust166@gmail.com', '24Y-690.95', 3, 723, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '7 days') + INTERVAL '12 hours') + INTERVAL '9 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (221, 'Chau Anh Quyen', 'cust167@gmail.com', '49D-416.94', 3, 728, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '8 days') + INTERVAL '15 hours') + INTERVAL '16 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (222, 'Ha Anh An', 'cust168@gmail.com', '32V-434.23', 3, 743, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '9 days') + INTERVAL '18 hours') + INTERVAL '23 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (223, 'Trieu Anh Binh', 'cust169@gmail.com', '19Z-768.13', 3, 714, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '10 days') + INTERVAL '6 hours') + INTERVAL '30 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (224, 'Dang Anh Cuong', 'cust170@gmail.com', '58I-735.63', 3, 730, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '11 days') + INTERVAL '9 hours') + INTERVAL '37 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (225, 'Nguyen Duc Em', 'cust171@gmail.com', '75H-645.71', 3, 700, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '12 days') + INTERVAL '12 hours') + INTERVAL '44 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (226, 'Tran Duc Phuong', 'cust172@gmail.com', '59I-623.39', 3, 707, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '13 days') + INTERVAL '15 hours') + INTERVAL '51 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (227, 'Le Duc Giang', 'cust173@gmail.com', '20W-827.41', 3, 708, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '14 days') + INTERVAL '18 hours') + INTERVAL '58 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (228, 'Pham Duc Khang', 'cust174@gmail.com', '41F-613.18', 3, 687, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '15 days') + INTERVAL '6 hours') + INTERVAL '5 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (229, 'Hoang Duc Lan', 'cust175@gmail.com', '93F-997.28', 3, 711, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '16 days') + INTERVAL '9 hours') + INTERVAL '12 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (230, 'Dinh Van Yen', 'guest025@gmail.com', '86U-115.90', 1, 12, (CURRENT_DATE::TIMESTAMP(0) + INTERVAL '6 hours'), NULL, 'ACTIVE', NULL, NULL),
    (231, 'Phan Thanh Linh', 'guest026@gmail.com', '38V-879.51', 1, 60, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '1 day') + INTERVAL '9 hours') + INTERVAL '7 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (232, 'Trinh Hoang Cuong', 'guest027@gmail.com', '81D-586.67', 1, 192, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '2 days') + INTERVAL '12 hours') + INTERVAL '14 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (233, 'Ninh Van Long', 'guest028@gmail.com', '62S-217.58', 1, 160, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '3 days') + INTERVAL '15 hours') + INTERVAL '21 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (234, 'Quach Thanh Uyen', 'guest029@gmail.com', '48X-869.77', 1, 11, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '4 days') + INTERVAL '18 hours') + INTERVAL '28 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (235, 'Ha Hoang Hung', 'guest030@gmail.com', '69I-679.52', 1, 99, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '5 days') + INTERVAL '6 hours') + INTERVAL '35 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (236, 'Nguyen Van An', 'guest031@gmail.com', '76X-823.26', 1, 93, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '6 days') + INTERVAL '9 hours') + INTERVAL '42 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (237, 'Pham Thanh Khang', 'guest032@gmail.com', '56K-803.47', 2, 291, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '7 days') + INTERVAL '12 hours') + INTERVAL '49 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (238, 'Dang Hoang Sang', 'guest033@gmail.com', '41G-171.35', 2, 194, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '8 days') + INTERVAL '15 hours') + INTERVAL '56 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (239, 'Ngo Van Dat', 'guest034@gmail.com', '30O-182.22', 2, 294, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '9 days') + INTERVAL '18 hours') + INTERVAL '3 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (240, 'Dinh Thanh Phong', 'guest035@gmail.com', '94V-769.77', 2, 255, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '10 days') + INTERVAL '6 hours') + INTERVAL '10 minutes'), NULL, 'ACTIVE', NULL, NULL);

INSERT INTO seed_bookings (booking_id, customer_name, customer_email, license_plate, vehicle_type_id, slot_id, target_time, departure_time, status, cancellation_reason, edit_reason) VALUES
    (241, 'Phan Hoang Phuong', 'guest036@gmail.com', '47S-274.26', 2, 292, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '11 days') + INTERVAL '9 hours') + INTERVAL '17 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (242, 'Trinh Van Phat', 'guest037@gmail.com', '10I-116.14', 2, 244, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '12 days') + INTERVAL '12 hours') + INTERVAL '24 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (243, 'Ninh Thanh Bao', 'guest038@gmail.com', '44V-940.88', 2, 280, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '13 days') + INTERVAL '15 hours') + INTERVAL '31 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (244, 'Quach Hoang My', 'guest039@gmail.com', '59N-338.53', 3, 353, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '14 days') + INTERVAL '18 hours') + INTERVAL '38 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (245, 'Ha Van Dung', 'guest040@gmail.com', '53D-362.87', 3, 334, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '15 days') + INTERVAL '6 hours') + INTERVAL '45 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (246, 'Nguyen Thanh Nam', 'guest041@gmail.com', '70C-620.56', 3, 337, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '16 days') + INTERVAL '9 hours') + INTERVAL '52 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (247, 'Pham Hoang Vinh', 'guest042@gmail.com', '86W-182.60', 3, 357, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '17 days') + INTERVAL '12 hours') + INTERVAL '59 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (248, 'Dang Van Khanh', 'guest043@gmail.com', '49S-128.88', 3, 331, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '18 days') + INTERVAL '15 hours') + INTERVAL '6 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (249, 'Ngo Thanh Binh', 'guest044@gmail.com', '63I-734.30', 3, 338, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '19 days') + INTERVAL '18 hours') + INTERVAL '13 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (250, 'Dinh Hoang Lan', 'guest045@gmail.com', '36Q-681.17', 3, 327, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '6 hours') + INTERVAL '20 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (251, 'Phan Van Tam', 'guest046@gmail.com', '25Y-472.66', 3, 332, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '1 day') + INTERVAL '9 hours') + INTERVAL '27 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (252, 'Trinh Thanh Ha', 'guest047@gmail.com', '16W-956.30', 1, 561, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '2 days') + INTERVAL '12 hours') + INTERVAL '34 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (253, 'Ninh Hoang Quyen', 'guest048@gmail.com', '57U-412.40', 1, 492, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '3 days') + INTERVAL '15 hours') + INTERVAL '41 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (254, 'Quach Van Giang', 'guest049@gmail.com', '61L-921.90', 1, 394, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '4 days') + INTERVAL '18 hours') + INTERVAL '48 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (255, 'Ha Thanh Quan', 'guest050@gmail.com', '52R-144.71', 1, 518, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '5 days') + INTERVAL '6 hours') + INTERVAL '55 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (256, 'Nguyen Hoang Chi', 'guest051@gmail.com', '33N-211.40', 1, 503, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '6 days') + INTERVAL '9 hours') + INTERVAL '2 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (257, 'Pham Van Nga', 'guest052@gmail.com', '88S-966.91', 1, 543, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '7 days') + INTERVAL '12 hours') + INTERVAL '9 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (258, 'Dang Thanh Em', 'guest053@gmail.com', '72N-268.78', 1, 373, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '8 days') + INTERVAL '15 hours') + INTERVAL '16 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (259, 'Ngo Hoang Oanh', 'guest054@gmail.com', '79L-111.20', 1, 488, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '9 days') + INTERVAL '18 hours') + INTERVAL '23 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (260, 'Dinh Van Yen', 'guest055@gmail.com', '38T-517.25', 2, 591, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '10 days') + INTERVAL '6 hours') + INTERVAL '30 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (261, 'Phan Thanh Linh', 'guest056@gmail.com', '16P-121.61', 2, 678, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '11 days') + INTERVAL '9 hours') + INTERVAL '37 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (262, 'Trinh Hoang Cuong', 'guest057@gmail.com', '70H-970.35', 2, 671, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '12 days') + INTERVAL '12 hours') + INTERVAL '44 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (263, 'Ninh Van Long', 'guest058@gmail.com', '55F-487.38', 2, 652, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '13 days') + INTERVAL '15 hours') + INTERVAL '51 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (264, 'Quach Thanh Uyen', 'guest059@gmail.com', '66A-893.36', 2, 565, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '14 days') + INTERVAL '18 hours') + INTERVAL '58 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (265, 'Ha Hoang Hung', 'guest060@gmail.com', '19N-221.85', 2, 568, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '15 days') + INTERVAL '6 hours') + INTERVAL '5 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (266, 'Nguyen Van An', 'guest061@gmail.com', '25H-542.68', 2, 569, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '16 days') + INTERVAL '9 hours') + INTERVAL '12 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (267, 'Pham Thanh Khang', 'guest062@gmail.com', '14H-584.50', 3, 715, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '17 days') + INTERVAL '12 hours') + INTERVAL '19 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (268, 'Dang Hoang Sang', 'guest063@gmail.com', '57Z-242.58', 3, 699, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '18 days') + INTERVAL '15 hours') + INTERVAL '26 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (269, 'Ngo Van Dat', 'guest064@gmail.com', '32M-871.78', 3, 693, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '19 days') + INTERVAL '18 hours') + INTERVAL '33 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (270, 'Dinh Thanh Phong', 'guest065@gmail.com', '55U-110.26', 3, 729, ((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '6 hours') + INTERVAL '40 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (271, 'Phan Hoang Phuong', 'guest066@gmail.com', '85I-779.68', 3, 733, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '1 day') + INTERVAL '9 hours') + INTERVAL '47 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (272, 'Trinh Van Phat', 'guest067@gmail.com', '36E-982.80', 3, 709, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '2 days') + INTERVAL '12 hours') + INTERVAL '54 minutes'), NULL, 'ACTIVE', NULL, NULL),
    (273, 'Ninh Thanh Bao', 'guest068@gmail.com', '40J-204.16', 3, 716, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '3 days') + INTERVAL '15 hours') + INTERVAL '1 minute'), NULL, 'ACTIVE', NULL, NULL),
    (274, 'Quach Hoang My', 'guest069@gmail.com', '58M-699.16', 3, 692, (((CURRENT_DATE::TIMESTAMP(0) + INTERVAL '4 days') + INTERVAL '18 hours') + INTERVAL '8 minutes'), NULL, 'ACTIVE', NULL, NULL);

-- Create GUEST customer accounts for booking emails not already registered
INSERT INTO customer (account_type, name, email, password_hash, status, failed_attempts)
SELECT 'GUEST', MIN(sb.customer_name), sb.customer_email, NULL, 'ACTIVE', 0
FROM seed_bookings sb
WHERE NOT EXISTS (SELECT 1 FROM customer c WHERE c.email = sb.customer_email)
GROUP BY sb.customer_email;

-- Register canonical vehicles for plates not yet in vehicle
INSERT INTO vehicle (customer_id, vehicle_type_id, license_plate)
SELECT MIN(c.customer_id), MIN(sb.vehicle_type_id), sb.license_plate
FROM seed_bookings sb
JOIN customer c ON c.email = sb.customer_email
WHERE NOT EXISTS (SELECT 1 FROM vehicle v WHERE v.license_plate = sb.license_plate)
GROUP BY sb.license_plate;
INSERT INTO booking (booking_id, customer_id, vehicle_id, slot_id, source_type, target_time, departure_time, status, cancellation_reason, edit_reason)
SELECT
    sb.booking_id,
    c.customer_id,
    v.vehicle_id,
    sb.slot_id,
    'CUSTOMER',
    sb.target_time,
    COALESCE(sb.departure_time, (sb.target_time + INTERVAL '2 hours')),
    sb.status,
    sb.cancellation_reason,
    sb.edit_reason
FROM seed_bookings sb
JOIN customer c ON c.email = sb.customer_email
JOIN vehicle  v ON v.license_plate = sb.license_plate
ORDER BY sb.booking_id;
-- Keep occupied demo sessions (81..132 except overstay demo 85) with a future expected departure
UPDATE booking
SET departure_time = (LOCALTIMESTAMP(0) + INTERVAL '2 hours')
WHERE booking_id BETWEEN 81 AND 132
  AND booking_id <> 85
  AND status = 'CHECKED_IN';
-- =====================================================================

DROP TABLE IF EXISTS pg_temp.seed_bookings;

-- 11. Monthly Pass Plans, Monthly Passes & Term-1 Renewal Snapshots
-- =====================================================================
INSERT INTO monthly_pass_plan (plan_id, plan_name, vehicle_type_id, area_id, monthly_price, description, is_active) VALUES
    (1, 'Monthly Motorbike Pass',   1, NULL,  150000, 'Monthly pass for motorbikes, valid across all building floors', TRUE),
    (2, 'Monthly Sedan Pass',       2, 3,    1200000, 'Monthly pass for 4-5 seat sedans', TRUE),
    (3, 'Monthly SUV / Truck Pass', 3, 5,    1800000, 'Monthly pass for SUVs and large vehicles', TRUE);
INSERT INTO monthly_pass (pass_id, pass_code, customer_id, vehicle_id, plan_id, start_date, end_date, status) VALUES
    (1, 'MP-202608-0001',  2, 1, 2, ((LOCALTIMESTAMP(0) - INTERVAL '10 days'))::DATE, ((LOCALTIMESTAMP(0) + INTERVAL '20 days'))::DATE, 'ACTIVE'),
    (2, 'MP-202607-0002', 13, 6, 3, ((LOCALTIMESTAMP(0) - INTERVAL '35 days'))::DATE, ((LOCALTIMESTAMP(0) - INTERVAL '5 days'))::DATE, 'EXPIRED'),
    (3, 'MP-202608-0003',  9, 2, 1, ((LOCALTIMESTAMP(0) - INTERVAL '2 days'))::DATE, ((LOCALTIMESTAMP(0) + INTERVAL '28 days'))::DATE, 'ACTIVE');
INSERT INTO monthly_pass_renewal (renewal_id, pass_id, previous_end_date, new_end_date, price_snapshot) VALUES
    (1, 1, NULL, ((LOCALTIMESTAMP(0) + INTERVAL '20 days'))::DATE, 1200000),
    (2, 2, NULL, ((LOCALTIMESTAMP(0) - INTERVAL '5 days'))::DATE, 1800000),
    (3, 3, NULL, ((LOCALTIMESTAMP(0) + INTERVAL '28 days'))::DATE,  150000);
-- =====================================================================

-- 12. Tickets (64 seeded sessions) & Slot Occupancy Sync
-- =====================================================================
INSERT INTO ticket (ticket_id, booking_id, vehicle_id, ticket_type, ticket_code, qr_code, entry_time, check_out_time, check_in_by_staff_id, check_out_by_staff_id, status)
SELECT
    src.ticket_id, src.booking_id, COALESCE(src.vehicle_id, b.vehicle_id), 'BOOKING',
    src.ticket_code, src.qr_code, src.entry_time::TIMESTAMP(0), src.check_out_time::TIMESTAMP(0),
    src.check_in_by_staff_id::SMALLINT, src.check_out_by_staff_id::SMALLINT, src.status
FROM (VALUES
    ( 1,   2, 1, (LOCALTIMESTAMP(0) - INTERVAL '5 hours'), (LOCALTIMESTAMP(0) - INTERVAL '1 hour'), 1, 1, 'SEED0001', 'qr_001', 'CHECKED_OUT'),
    ( 2,   9, 2, (LOCALTIMESTAMP(0) - INTERVAL '10 hours'), (LOCALTIMESTAMP(0) - INTERVAL '2 hours'), 2, 2, 'SEED0002', 'qr_002', 'CHECKED_OUT'),
    ( 3,  10, 3, (LOCALTIMESTAMP(0) - INTERVAL '1 day'), (LOCALTIMESTAMP(0) - INTERVAL '5 hours'), 3, 3, 'SEED0003', 'qr_003', 'CHECKED_OUT'),
    ( 4,  11, 4, (LOCALTIMESTAMP(0) - INTERVAL '2 days'), ((LOCALTIMESTAMP(0) + INTERVAL '4 hours') - INTERVAL '2 days'), 3, 5, 'SEED0004', 'qr_004', 'CHECKED_OUT'),
    ( 5,  12, 5, (LOCALTIMESTAMP(0) - INTERVAL '3 days'), ((LOCALTIMESTAMP(0) + INTERVAL '7 hours') - INTERVAL '3 days'), 5, 6, 'SEED0005', 'qr_005', 'CHECKED_OUT'),
    ( 6,  13, 6, (LOCALTIMESTAMP(0) - INTERVAL '4 days'), ((LOCALTIMESTAMP(0) + INTERVAL '10 hours') - INTERVAL '4 days'), 6, 7, 'SEED0006', 'qr_006', 'CHECKED_OUT'),
    ( 7,  14, 7, (LOCALTIMESTAMP(0) - INTERVAL '5 days'), ((LOCALTIMESTAMP(0) + INTERVAL '6 hours') - INTERVAL '5 days'), 7, 3, 'SEED0007', 'qr_007', 'CHECKED_OUT'),
    ( 8,  15, 8, (LOCALTIMESTAMP(0) - INTERVAL '6 days'), ((LOCALTIMESTAMP(0) + INTERVAL '8 hours') - INTERVAL '6 days'), 3, 5, 'SEED0008', 'qr_008', 'CHECKED_OUT'),
    ( 9,  16, 9, (LOCALTIMESTAMP(0) - INTERVAL '7 days'), ((LOCALTIMESTAMP(0) + INTERVAL '3 hours') - INTERVAL '7 days'), 5, 6, 'SEED0009', 'qr_009', 'CHECKED_OUT'),
    (10,  17, 10, (LOCALTIMESTAMP(0) - INTERVAL '8 days'), ((LOCALTIMESTAMP(0) + INTERVAL '5 hours') - INTERVAL '8 days'), 6, 7, 'SEED0010', 'qr_010', 'CHECKED_OUT'),
    (11,  18, 11, (LOCALTIMESTAMP(0) - INTERVAL '4 hours'), NULL, 7, NULL, 'SEED0011', 'qr_011', 'CHECKED_IN'),
    (12,  19, 12, (LOCALTIMESTAMP(0) - INTERVAL '2 hours'), NULL, 3, NULL, 'SEED0012', 'qr_012', 'CHECKED_IN'),
    (13,  81, NULL, (LOCALTIMESTAMP(0) - INTERVAL '171 minutes'), NULL, 13, NULL, 'SEED0013', 'qr_occ_81', 'CHECKED_IN'),
    (14,  82, NULL, (LOCALTIMESTAMP(0) - INTERVAL '202 minutes'), NULL, 14, NULL, 'SEED0014', 'qr_occ_82', 'CHECKED_IN'),
    (15,  83, NULL, (LOCALTIMESTAMP(0) - INTERVAL '233 minutes'), NULL, 15, NULL, 'SEED0015', 'qr_occ_83', 'CHECKED_IN'),
    (16,  84, NULL, (LOCALTIMESTAMP(0) - INTERVAL '264 minutes'), NULL, 16, NULL, 'SEED0016', 'qr_occ_84', 'CHECKED_IN'),
    (17,  85, NULL, (LOCALTIMESTAMP(0) - INTERVAL '1770 minutes'), NULL, 12, NULL, 'SEED0017', 'qr_occ_85', 'CHECKED_IN'),
    (18,  86, NULL, (LOCALTIMESTAMP(0) - INTERVAL '326 minutes'), NULL, 13, NULL, 'SEED0018', 'qr_occ_86', 'CHECKED_IN'),
    (19,  87, NULL, (LOCALTIMESTAMP(0) - INTERVAL '357 minutes'), NULL, 14, NULL, 'SEED0019', 'qr_occ_87', 'CHECKED_IN'),
    (20,  88, NULL, (LOCALTIMESTAMP(0) - INTERVAL '388 minutes'), NULL, 15, NULL, 'SEED0020', 'qr_occ_88', 'CHECKED_IN'),
    (21,  89, NULL, (LOCALTIMESTAMP(0) - INTERVAL '419 minutes'), NULL, 16, NULL, 'SEED0021', 'qr_occ_89', 'CHECKED_IN'),
    (22,  90, NULL, (LOCALTIMESTAMP(0) - INTERVAL '450 minutes'), NULL, 12, NULL, 'SEED0022', 'qr_occ_90', 'CHECKED_IN'),
    (23,  91, NULL, (LOCALTIMESTAMP(0) - INTERVAL '481 minutes'), NULL, 13, NULL, 'SEED0023', 'qr_occ_91', 'CHECKED_IN'),
    (24,  92, NULL, (LOCALTIMESTAMP(0) - INTERVAL '512 minutes'), NULL, 14, NULL, 'SEED0024', 'qr_occ_92', 'CHECKED_IN'),
    (25,  93, NULL, (LOCALTIMESTAMP(0) - INTERVAL '543 minutes'), NULL, 15, NULL, 'SEED0025', 'qr_occ_93', 'CHECKED_IN'),
    (26,  94, NULL, (LOCALTIMESTAMP(0) - INTERVAL '574 minutes'), NULL, 16, NULL, 'SEED0026', 'qr_occ_94', 'CHECKED_IN'),
    (27,  95, NULL, (LOCALTIMESTAMP(0) - INTERVAL '605 minutes'), NULL, 12, NULL, 'SEED0027', 'qr_occ_95', 'CHECKED_IN'),
    (28,  96, NULL, (LOCALTIMESTAMP(0) - INTERVAL '636 minutes'), NULL, 13, NULL, 'SEED0028', 'qr_occ_96', 'CHECKED_IN'),
    (29,  97, NULL, (LOCALTIMESTAMP(0) - INTERVAL '67 minutes'), NULL, 14, NULL, 'SEED0029', 'qr_occ_97', 'CHECKED_IN'),
    (30,  98, NULL, (LOCALTIMESTAMP(0) - INTERVAL '98 minutes'), NULL, 15, NULL, 'SEED0030', 'qr_occ_98', 'CHECKED_IN'),
    (31,  99, NULL, (LOCALTIMESTAMP(0) - INTERVAL '129 minutes'), NULL, 16, NULL, 'SEED0031', 'qr_occ_99', 'CHECKED_IN'),
    (32, 100, NULL, (LOCALTIMESTAMP(0) - INTERVAL '160 minutes'), NULL, 12, NULL, 'SEED0032', 'qr_occ_100', 'CHECKED_IN'),
    (33, 101, NULL, (LOCALTIMESTAMP(0) - INTERVAL '191 minutes'), NULL, 13, NULL, 'SEED0033', 'qr_occ_101', 'CHECKED_IN'),
    (34, 102, NULL, (LOCALTIMESTAMP(0) - INTERVAL '222 minutes'), NULL, 14, NULL, 'SEED0034', 'qr_occ_102', 'CHECKED_IN'),
    (35, 103, NULL, (LOCALTIMESTAMP(0) - INTERVAL '253 minutes'), NULL, 15, NULL, 'SEED0035', 'qr_occ_103', 'CHECKED_IN'),
    (36, 104, NULL, (LOCALTIMESTAMP(0) - INTERVAL '284 minutes'), NULL, 16, NULL, 'SEED0036', 'qr_occ_104', 'CHECKED_IN'),
    (37, 105, NULL, (LOCALTIMESTAMP(0) - INTERVAL '315 minutes'), NULL, 12, NULL, 'SEED0037', 'qr_occ_105', 'CHECKED_IN'),
    (38, 106, NULL, (LOCALTIMESTAMP(0) - INTERVAL '346 minutes'), NULL, 13, NULL, 'SEED0038', 'qr_occ_106', 'CHECKED_IN'),
    (39, 107, NULL, (LOCALTIMESTAMP(0) - INTERVAL '377 minutes'), NULL, 14, NULL, 'SEED0039', 'qr_occ_107', 'CHECKED_IN'),
    (40, 108, NULL, (LOCALTIMESTAMP(0) - INTERVAL '408 minutes'), NULL, 15, NULL, 'SEED0040', 'qr_occ_108', 'CHECKED_IN'),
    (41, 109, NULL, (LOCALTIMESTAMP(0) - INTERVAL '439 minutes'), NULL, 16, NULL, 'SEED0041', 'qr_occ_109', 'CHECKED_IN'),
    (42, 110, NULL, (LOCALTIMESTAMP(0) - INTERVAL '470 minutes'), NULL, 12, NULL, 'SEED0042', 'qr_occ_110', 'CHECKED_IN'),
    (43, 111, NULL, (LOCALTIMESTAMP(0) - INTERVAL '501 minutes'), NULL, 13, NULL, 'SEED0043', 'qr_occ_111', 'CHECKED_IN'),
    (44, 112, NULL, (LOCALTIMESTAMP(0) - INTERVAL '532 minutes'), NULL, 14, NULL, 'SEED0044', 'qr_occ_112', 'CHECKED_IN'),
    (45, 113, NULL, (LOCALTIMESTAMP(0) - INTERVAL '563 minutes'), NULL, 15, NULL, 'SEED0045', 'qr_occ_113', 'CHECKED_IN'),
    (46, 114, NULL, (LOCALTIMESTAMP(0) - INTERVAL '594 minutes'), NULL, 16, NULL, 'SEED0046', 'qr_occ_114', 'CHECKED_IN'),
    (47, 115, NULL, (LOCALTIMESTAMP(0) - INTERVAL '625 minutes'), NULL, 12, NULL, 'SEED0047', 'qr_occ_115', 'CHECKED_IN'),
    (48, 116, NULL, (LOCALTIMESTAMP(0) - INTERVAL '656 minutes'), NULL, 13, NULL, 'SEED0048', 'qr_occ_116', 'CHECKED_IN'),
    (49, 117, NULL, (LOCALTIMESTAMP(0) - INTERVAL '87 minutes'), NULL, 14, NULL, 'SEED0049', 'qr_occ_117', 'CHECKED_IN'),
    (50, 118, NULL, (LOCALTIMESTAMP(0) - INTERVAL '118 minutes'), NULL, 15, NULL, 'SEED0050', 'qr_occ_118', 'CHECKED_IN'),
    (51, 119, NULL, (LOCALTIMESTAMP(0) - INTERVAL '149 minutes'), NULL, 16, NULL, 'SEED0051', 'qr_occ_119', 'CHECKED_IN'),
    (52, 120, NULL, (LOCALTIMESTAMP(0) - INTERVAL '180 minutes'), NULL, 12, NULL, 'SEED0052', 'qr_occ_120', 'CHECKED_IN'),
    (53, 121, NULL, (LOCALTIMESTAMP(0) - INTERVAL '211 minutes'), NULL, 13, NULL, 'SEED0053', 'qr_occ_121', 'CHECKED_IN'),
    (54, 122, NULL, (LOCALTIMESTAMP(0) - INTERVAL '242 minutes'), NULL, 14, NULL, 'SEED0054', 'qr_occ_122', 'CHECKED_IN'),
    (55, 123, NULL, (LOCALTIMESTAMP(0) - INTERVAL '273 minutes'), NULL, 15, NULL, 'SEED0055', 'qr_occ_123', 'CHECKED_IN'),
    (56, 124, NULL, (LOCALTIMESTAMP(0) - INTERVAL '304 minutes'), NULL, 16, NULL, 'SEED0056', 'qr_occ_124', 'CHECKED_IN'),
    (57, 125, NULL, (LOCALTIMESTAMP(0) - INTERVAL '335 minutes'), NULL, 12, NULL, 'SEED0057', 'qr_occ_125', 'CHECKED_IN'),
    (58, 126, NULL, (LOCALTIMESTAMP(0) - INTERVAL '366 minutes'), NULL, 13, NULL, 'SEED0058', 'qr_occ_126', 'CHECKED_IN'),
    (59, 127, NULL, (LOCALTIMESTAMP(0) - INTERVAL '397 minutes'), NULL, 14, NULL, 'SEED0059', 'qr_occ_127', 'CHECKED_IN'),
    (60, 128, NULL, (LOCALTIMESTAMP(0) - INTERVAL '428 minutes'), NULL, 15, NULL, 'SEED0060', 'qr_occ_128', 'CHECKED_IN'),
    (61, 129, NULL, (LOCALTIMESTAMP(0) - INTERVAL '459 minutes'), NULL, 16, NULL, 'SEED0061', 'qr_occ_129', 'CHECKED_IN'),
    (62, 130, NULL, (LOCALTIMESTAMP(0) - INTERVAL '490 minutes'), NULL, 12, NULL, 'SEED0062', 'qr_occ_130', 'CHECKED_IN'),
    (63, 131, NULL, (LOCALTIMESTAMP(0) - INTERVAL '521 minutes'), NULL, 13, NULL, 'SEED0063', 'qr_occ_131', 'CHECKED_IN'),
    (64, 132, NULL, (LOCALTIMESTAMP(0) - INTERVAL '552 minutes'), NULL, 14, NULL, 'SEED0064', 'qr_occ_132', 'CHECKED_IN')
) AS src(ticket_id, booking_id, vehicle_id, entry_time, check_out_time, check_in_by_staff_id, check_out_by_staff_id, ticket_code, qr_code, status)
JOIN booking b ON b.booking_id = src.booking_id;
UPDATE booking SET status = 'COMPLETED'  WHERE booking_id IN (2, 9, 10, 11, 12, 13, 14, 15, 16, 17);
UPDATE booking SET status = 'CHECKED_IN' WHERE booking_id IN (18, 19);

UPDATE parking_slot AS s
SET status = 'OCCUPIED'
WHERE EXISTS (
    SELECT 1
    FROM booking b
    JOIN ticket t ON t.booking_id = b.booking_id
    WHERE b.slot_id = s.slot_id
      AND t.entry_time IS NOT NULL
      AND t.check_out_time IS NULL
);
-- =====================================================================

-- 13. Unified Financial Ledger (Payments, Pass Charges, Exceptions & Refunds)
-- =====================================================================
INSERT INTO payment (payment_id, ticket_id, pass_renewal_id, payment_method_id, revenue_source, transaction_type, base_fee, discount, payment_time, status) VALUES
    -- Ticket charges (1..12)
    ( 1,  1, NULL, 1, 'STANDARD_BOOKING', 'CHARGE',   50000,    0, (LOCALTIMESTAMP(0) - INTERVAL '1 hour'), 'VERIFIED'),
    ( 2,  2, NULL, 2, 'STANDARD_BOOKING', 'CHARGE',   80000,    0, (LOCALTIMESTAMP(0) - INTERVAL '2 hours'), 'VERIFIED'),
    ( 3,  3, NULL, 1, 'STANDARD_BOOKING', 'CHARGE',  100000,    0, (LOCALTIMESTAMP(0) - INTERVAL '5 hours'), 'VERIFIED'),
    ( 4,  4, NULL, 1, 'STANDARD_BOOKING', 'CHARGE',   20000,    0, (LOCALTIMESTAMP(0) - INTERVAL '2 days'), 'VERIFIED'),
    ( 5,  5, NULL, 2, 'STANDARD_BOOKING', 'CHARGE',   28000, 3000, (LOCALTIMESTAMP(0) - INTERVAL '3 days'), 'VERIFIED'),
    ( 6,  6, NULL, 2, 'STANDARD_BOOKING', 'CHARGE',   58000,    0, (LOCALTIMESTAMP(0) - INTERVAL '4 days'), 'VERIFIED'),
    ( 7,  7, NULL, 1, 'STANDARD_BOOKING', 'CHARGE',   50000, 5000, (LOCALTIMESTAMP(0) - INTERVAL '5 days'), 'VERIFIED'),
    ( 8,  8, NULL, 2, 'STANDARD_BOOKING', 'CHARGE',   40000,    0, (LOCALTIMESTAMP(0) - INTERVAL '6 days'), 'VERIFIED'),
    ( 9,  9, NULL, 1, 'STANDARD_BOOKING', 'CHARGE',   18000,    0, (LOCALTIMESTAMP(0) - INTERVAL '7 days'), 'VERIFIED'),
    (10, 10, NULL, 2, 'STANDARD_BOOKING', 'CHARGE',   20000, 2000, (LOCALTIMESTAMP(0) - INTERVAL '8 days'), 'VERIFIED'),
    (11, 11, NULL, 2, 'STANDARD_BOOKING', 'CHARGE',   16000,    0, (LOCALTIMESTAMP(0) - INTERVAL '1 hour'), 'PENDING'),
    (12, 12, NULL, 1, 'STANDARD_BOOKING', 'CHARGE',   12000,    0, LOCALTIMESTAMP(0),                    'PENDING'),
    -- Monthly pass Term-1 charges (13..15)
    (13, NULL, 1, 2, 'MONTHLY_PASS', 'CHARGE', 1200000, 0, (LOCALTIMESTAMP(0) - INTERVAL '10 days'), 'VERIFIED'),
    (14, NULL, 2, 2, 'MONTHLY_PASS', 'CHARGE', 1800000, 0, (LOCALTIMESTAMP(0) - INTERVAL '35 days'), 'VERIFIED'),
    (15, NULL, 3, 1, 'MONTHLY_PASS', 'CHARGE',  150000, 0, (LOCALTIMESTAMP(0) - INTERVAL '2 days'), 'VERIFIED');
INSERT INTO operational_exception
    (exception_id, booking_id, ticket_id, payment_id, exception_category, exception_type, title,
     original_amount, refund_amount, refund_reason, priority, status, retry_count, created_by_staff_id, created_at, updated_at, resolved_at)
VALUES
    (1,  2, NULL, 2, 'REFUND', 'customer_cancellation', 'Refund of booking #2',  80000, 80000, 'Customer refunded before arrival time (100% refund)',                       'MEDIUM', 'RESOLVED',  0, 1,    (LOCALTIMESTAMP(0) - INTERVAL '3 hours'), (LOCALTIMESTAMP(0) - INTERVAL '3 hours'), (LOCALTIMESTAMP(0) - INTERVAL '3 hours')),
    (2,  6, NULL, 6, 'REFUND', 'auto_cancelled',        'Refund of booking #6',  58000,     0, 'Customer did not cancel before arrival or check-in time; booking auto-canceled','MEDIUM', 'CANCELLED', 0, NULL, (LOCALTIMESTAMP(0) - INTERVAL '1 day'), (LOCALTIMESTAMP(0) - INTERVAL '1 day'), NULL),
    (3, 10, NULL, 3, 'REFUND', 'customer_cancellation', 'Refund of booking #10',100000, 75000, 'Customer refunded before arrival time (75% refund)',                        'MEDIUM', 'RESOLVED',  0, NULL, (LOCALTIMESTAMP(0) - INTERVAL '2 days'), (LOCALTIMESTAMP(0) - INTERVAL '2 days'), (LOCALTIMESTAMP(0) - INTERVAL '2 days'));
INSERT INTO payment (payment_id, parent_payment_id, exception_id, payment_method_id, revenue_source, transaction_type, base_fee, discount, payment_time, status, note) VALUES
    (16, 2, 1, 2, 'REFUND', 'REFUND', 80000, 0, (LOCALTIMESTAMP(0) - INTERVAL '3 hours'), 'REFUNDED', '100% cancellation refund for booking #2'),
    (17, 3, 3, 2, 'REFUND', 'REFUND', 75000, 0, (LOCALTIMESTAMP(0) - INTERVAL '2 days'), 'REFUNDED', '75% cancellation refund for booking #10');
-- =====================================================================
-- 14. Support Cases (74 Feedback items) & Case Attachments (15 files)
-- =====================================================================
INSERT INTO support_case (case_id, case_category, customer_id, guest_name, guest_email, guest_plate, case_type, content, priority, status, staff_note, created_at, updated_at, resolved_at) VALUES
    ( 1, 'FEEDBACK', 1, NULL, NULL, NULL, 'Wrong Fee', 'Charged more than expected for my parking session.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', (LOCALTIMESTAMP(0) - INTERVAL '5 hours'), (LOCALTIMESTAMP(0) - INTERVAL '5 hours'), NULL),
    ( 2, 'FEEDBACK', 2, NULL, NULL, NULL, 'Occupied Slot', 'Found another motorbike parked in my reserved slot.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', (LOCALTIMESTAMP(0) - INTERVAL '10 hours'), (LOCALTIMESTAMP(0) - INTERVAL '10 hours'), (LOCALTIMESTAMP(0) - INTERVAL '10 hours')),
    ( 3, 'FEEDBACK', 3, NULL, NULL, NULL, 'Staff Conduct', 'Check-in was quick and the staff were very helpful.', 'HIGH', 'RESOLVED', 'Issue confirmed and resolved; customer notified via email.', (LOCALTIMESTAMP(0) - INTERVAL '15 hours'), (LOCALTIMESTAMP(0) - INTERVAL '15 hours'), (LOCALTIMESTAMP(0) - INTERVAL '15 hours')),
    ( 4, 'FEEDBACK', 4, NULL, NULL, NULL, 'Facility Condition', 'The lighting near my zone is too dim at night.', 'CRITICAL', 'OPEN', NULL, (LOCALTIMESTAMP(0) - INTERVAL '20 hours'), (LOCALTIMESTAMP(0) - INTERVAL '20 hours'), NULL),
    ( 5, 'FEEDBACK', 5, NULL, NULL, NULL, 'Other', 'Please add more signs near the entrance.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', (LOCALTIMESTAMP(0) - INTERVAL '25 hours'), (LOCALTIMESTAMP(0) - INTERVAL '25 hours'), NULL),
    ( 6, 'FEEDBACK', 6, NULL, NULL, NULL, 'Wrong Fee', 'The weekend rate was not clear before I confirmed the booking.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', (LOCALTIMESTAMP(0) - INTERVAL '30 hours'), (LOCALTIMESTAMP(0) - INTERVAL '30 hours'), (LOCALTIMESTAMP(0) - INTERVAL '30 hours')),
    ( 7, 'FEEDBACK', 7, NULL, NULL, NULL, 'Occupied Slot', 'My assigned slot was already taken when I arrived.', 'HIGH', 'RESOLVED', 'Issue confirmed and resolved; customer notified via email.', (LOCALTIMESTAMP(0) - INTERVAL '35 hours'), (LOCALTIMESTAMP(0) - INTERVAL '35 hours'), (LOCALTIMESTAMP(0) - INTERVAL '35 hours')),
    ( 8, 'FEEDBACK', 8, NULL, NULL, NULL, 'Staff Conduct', 'The check-in staff was helpful and courteous.', 'CRITICAL', 'OPEN', NULL, (LOCALTIMESTAMP(0) - INTERVAL '40 hours'), (LOCALTIMESTAMP(0) - INTERVAL '40 hours'), NULL),
    ( 9, 'FEEDBACK', 9, NULL, NULL, NULL, 'Facility Condition', 'Floor markings in my zone are faded and hard to see.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', (LOCALTIMESTAMP(0) - INTERVAL '45 hours'), (LOCALTIMESTAMP(0) - INTERVAL '45 hours'), NULL),
    (10, 'FEEDBACK', 10, NULL, NULL, NULL, 'Other', 'The QR scanner needed several attempts to read my code.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', (LOCALTIMESTAMP(0) - INTERVAL '50 hours'), (LOCALTIMESTAMP(0) - INTERVAL '50 hours'), (LOCALTIMESTAMP(0) - INTERVAL '50 hours')),
    (11, 'FEEDBACK', 11, NULL, NULL, NULL, 'Wrong Fee', 'I was billed for a full hour even though I parked under 20 minutes.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', (LOCALTIMESTAMP(0) - INTERVAL '55 hours'), (LOCALTIMESTAMP(0) - INTERVAL '55 hours'), NULL),
    (12, 'FEEDBACK', 12, NULL, NULL, NULL, 'Occupied Slot', 'A car without a booking was parked in my slot.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', (LOCALTIMESTAMP(0) - INTERVAL '60 hours'), (LOCALTIMESTAMP(0) - INTERVAL '60 hours'), (LOCALTIMESTAMP(0) - INTERVAL '60 hours')),
    (13, 'FEEDBACK', 13, NULL, NULL, NULL, 'Staff Conduct', 'Staff responded slowly at the payment counter.', 'HIGH', 'RESOLVED', 'Issue confirmed and resolved; customer notified via email.', (LOCALTIMESTAMP(0) - INTERVAL '65 hours'), (LOCALTIMESTAMP(0) - INTERVAL '65 hours'), (LOCALTIMESTAMP(0) - INTERVAL '65 hours')),
    (14, 'FEEDBACK', 14, NULL, NULL, NULL, 'Facility Condition', 'Some ceiling lights on floor 3 are flickering.', 'CRITICAL', 'OPEN', NULL, (LOCALTIMESTAMP(0) - INTERVAL '70 hours'), (LOCALTIMESTAMP(0) - INTERVAL '70 hours'), NULL),
    (15, 'FEEDBACK', 15, NULL, NULL, NULL, 'Other', 'Please add more directional signs near the elevator.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', (LOCALTIMESTAMP(0) - INTERVAL '75 hours'), (LOCALTIMESTAMP(0) - INTERVAL '75 hours'), NULL),
    (16, 'FEEDBACK', 16, NULL, NULL, NULL, 'Wrong Fee', 'The overnight surcharge seems higher than the advertised price.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', (LOCALTIMESTAMP(0) - INTERVAL '80 hours'), (LOCALTIMESTAMP(0) - INTERVAL '80 hours'), (LOCALTIMESTAMP(0) - INTERVAL '80 hours')),
    (17, 'FEEDBACK', 17, NULL, NULL, NULL, 'Occupied Slot', 'Slot was double-booked and I had to wait for a free one.', 'HIGH', 'RESOLVED', 'Issue confirmed and resolved; customer notified via email.', (LOCALTIMESTAMP(0) - INTERVAL '85 hours'), (LOCALTIMESTAMP(0) - INTERVAL '85 hours'), (LOCALTIMESTAMP(0) - INTERVAL '85 hours')),
    (18, 'FEEDBACK', 18, NULL, NULL, NULL, 'Staff Conduct', 'The gate staff greeted me politely and guided me well.', 'CRITICAL', 'OPEN', NULL, (LOCALTIMESTAMP(0) - INTERVAL '90 hours'), (LOCALTIMESTAMP(0) - INTERVAL '90 hours'), NULL),
    (19, 'FEEDBACK', 19, NULL, NULL, NULL, 'Facility Condition', 'The ramp surface is slippery when wet.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', (LOCALTIMESTAMP(0) - INTERVAL '95 hours'), (LOCALTIMESTAMP(0) - INTERVAL '95 hours'), NULL),
    (20, 'FEEDBACK', 20, NULL, NULL, NULL, 'Other', 'Would like a monthly pass reminder email before expiry.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', (LOCALTIMESTAMP(0) - INTERVAL '100 hours'), (LOCALTIMESTAMP(0) - INTERVAL '100 hours'), (LOCALTIMESTAMP(0) - INTERVAL '100 hours')),
    (21, 'FEEDBACK', 21, NULL, NULL, NULL, 'Wrong Fee', 'VNPay showed pending even though my bank deducted the amount.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', (LOCALTIMESTAMP(0) - INTERVAL '105 hours'), (LOCALTIMESTAMP(0) - INTERVAL '105 hours'), NULL),
    (22, 'FEEDBACK', 22, NULL, NULL, NULL, 'Occupied Slot', 'My reserved slot was occupied by an unknown vehicle.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', (LOCALTIMESTAMP(0) - INTERVAL '110 hours'), (LOCALTIMESTAMP(0) - INTERVAL '110 hours'), (LOCALTIMESTAMP(0) - INTERVAL '110 hours')),
    (23, 'FEEDBACK', 23, NULL, NULL, NULL, 'Staff Conduct', 'Support answered my call promptly and resolved the issue.', 'HIGH', 'RESOLVED', 'Issue confirmed and resolved; customer notified via email.', (LOCALTIMESTAMP(0) - INTERVAL '115 hours'), (LOCALTIMESTAMP(0) - INTERVAL '115 hours'), (LOCALTIMESTAMP(0) - INTERVAL '115 hours')),
    (24, 'FEEDBACK', 24, NULL, NULL, NULL, 'Facility Condition', 'The barrier at the exit was slow to lift.', 'CRITICAL', 'OPEN', NULL, (LOCALTIMESTAMP(0) - INTERVAL '120 hours'), (LOCALTIMESTAMP(0) - INTERVAL '120 hours'), NULL),
    (25, 'FEEDBACK', 25, NULL, NULL, NULL, 'Other', 'Please extend operating hours on public holidays.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', (LOCALTIMESTAMP(0) - INTERVAL '125 hours'), (LOCALTIMESTAMP(0) - INTERVAL '125 hours'), NULL),
    (26, 'FEEDBACK', 26, NULL, NULL, NULL, 'Wrong Fee', 'The first hour price did not match the displayed rate board.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', (LOCALTIMESTAMP(0) - INTERVAL '130 hours'), (LOCALTIMESTAMP(0) - INTERVAL '130 hours'), (LOCALTIMESTAMP(0) - INTERVAL '130 hours')),
    (27, 'FEEDBACK', 27, NULL, NULL, NULL, 'Occupied Slot', 'Another sedan was parked in my B1 slot.', 'HIGH', 'RESOLVED', 'Issue confirmed and resolved; customer notified via email.', (LOCALTIMESTAMP(0) - INTERVAL '135 hours'), (LOCALTIMESTAMP(0) - INTERVAL '135 hours'), (LOCALTIMESTAMP(0) - INTERVAL '135 hours')),
    (28, 'FEEDBACK', 28, NULL, NULL, NULL, 'Staff Conduct', 'Staff member was rude when I asked about the overstay fee.', 'CRITICAL', 'OPEN', NULL, (LOCALTIMESTAMP(0) - INTERVAL '140 hours'), (LOCALTIMESTAMP(0) - INTERVAL '140 hours'), NULL),
    (29, 'FEEDBACK', 29, NULL, NULL, NULL, 'Facility Condition', 'CCTV coverage seems missing in zone A2.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', (LOCALTIMESTAMP(0) - INTERVAL '145 hours'), (LOCALTIMESTAMP(0) - INTERVAL '145 hours'), NULL),
    (30, 'FEEDBACK', 30, NULL, NULL, NULL, 'Other', 'The mobile site is hard to use for rebooking.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', (LOCALTIMESTAMP(0) - INTERVAL '150 hours'), (LOCALTIMESTAMP(0) - INTERVAL '150 hours'), (LOCALTIMESTAMP(0) - INTERVAL '150 hours')),
    (31, 'FEEDBACK', 31, NULL, NULL, NULL, 'Wrong Fee', 'I was charged the SUV rate for a sedan.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', (LOCALTIMESTAMP(0) - INTERVAL '155 hours'), (LOCALTIMESTAMP(0) - INTERVAL '155 hours'), NULL),
    (32, 'FEEDBACK', 32, NULL, NULL, NULL, 'Occupied Slot', 'Walk-in vehicle occupied my pre-booked slot.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', (LOCALTIMESTAMP(0) - INTERVAL '160 hours'), (LOCALTIMESTAMP(0) - INTERVAL '160 hours'), (LOCALTIMESTAMP(0) - INTERVAL '160 hours')),
    (33, 'FEEDBACK', 33, NULL, NULL, NULL, 'Staff Conduct', 'The security guard was very attentive and helpful.', 'HIGH', 'RESOLVED', 'Issue confirmed and resolved; customer notified via email.', (LOCALTIMESTAMP(0) - INTERVAL '165 hours'), (LOCALTIMESTAMP(0) - INTERVAL '165 hours'), (LOCALTIMESTAMP(0) - INTERVAL '165 hours')),
    (34, 'FEEDBACK', 34, NULL, NULL, NULL, 'Facility Condition', 'Pothole near the level 2 ramp needs repair.', 'CRITICAL', 'OPEN', NULL, (LOCALTIMESTAMP(0) - INTERVAL '170 hours'), (LOCALTIMESTAMP(0) - INTERVAL '170 hours'), NULL),
    (35, 'FEEDBACK', 35, NULL, NULL, NULL, 'Other', 'Please add contactless payment at the exit gate.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', (LOCALTIMESTAMP(0) - INTERVAL '175 hours'), (LOCALTIMESTAMP(0) - INTERVAL '175 hours'), NULL),
    (36, 'FEEDBACK', 36, NULL, NULL, NULL, 'Wrong Fee', 'Late fee charged even though I exited within the grace period.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', (LOCALTIMESTAMP(0) - INTERVAL '180 hours'), (LOCALTIMESTAMP(0) - INTERVAL '180 hours'), (LOCALTIMESTAMP(0) - INTERVAL '180 hours')),
    (37, 'FEEDBACK', 37, NULL, NULL, NULL, 'Occupied Slot', 'Slot A1-020 had a motorbike already parked inside.', 'HIGH', 'RESOLVED', 'Issue confirmed and resolved; customer notified via email.', (LOCALTIMESTAMP(0) - INTERVAL '185 hours'), (LOCALTIMESTAMP(0) - INTERVAL '185 hours'), (LOCALTIMESTAMP(0) - INTERVAL '185 hours')),
    (38, 'FEEDBACK', 38, NULL, NULL, NULL, 'Staff Conduct', 'Cashier processed my payment quickly and politely.', 'CRITICAL', 'OPEN', NULL, (LOCALTIMESTAMP(0) - INTERVAL '190 hours'), (LOCALTIMESTAMP(0) - INTERVAL '190 hours'), NULL),
    (39, 'FEEDBACK', 39, NULL, NULL, NULL, 'Facility Condition', 'Water leaking from the ceiling near zone B2.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', (LOCALTIMESTAMP(0) - INTERVAL '195 hours'), (LOCALTIMESTAMP(0) - INTERVAL '195 hours'), NULL),
    (40, 'FEEDBACK', 40, NULL, NULL, NULL, 'Other', 'Need clearer instructions for first-time visitors.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', (LOCALTIMESTAMP(0) - INTERVAL '200 hours'), (LOCALTIMESTAMP(0) - INTERVAL '200 hours'), (LOCALTIMESTAMP(0) - INTERVAL '200 hours')),
    (41, 'FEEDBACK', 41, NULL, NULL, NULL, 'Wrong Fee', 'The day cap did not apply as advertised.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', (LOCALTIMESTAMP(0) - INTERVAL '205 hours'), (LOCALTIMESTAMP(0) - INTERVAL '205 hours'), NULL),
    (42, 'FEEDBACK', 42, NULL, NULL, NULL, 'Occupied Slot', 'Reserved slot was swapped without notice.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', (LOCALTIMESTAMP(0) - INTERVAL '210 hours'), (LOCALTIMESTAMP(0) - INTERVAL '210 hours'), (LOCALTIMESTAMP(0) - INTERVAL '210 hours')),
    (43, 'FEEDBACK', 43, NULL, NULL, NULL, 'Staff Conduct', 'Staff explained the refund policy clearly.', 'HIGH', 'RESOLVED', 'Issue confirmed and resolved; customer notified via email.', (LOCALTIMESTAMP(0) - INTERVAL '215 hours'), (LOCALTIMESTAMP(0) - INTERVAL '215 hours'), (LOCALTIMESTAMP(0) - INTERVAL '215 hours')),
    (44, 'FEEDBACK', 44, NULL, NULL, NULL, 'Facility Condition', 'Exit sign is broken and hard to read at night.', 'CRITICAL', 'OPEN', NULL, (LOCALTIMESTAMP(0) - INTERVAL '220 hours'), (LOCALTIMESTAMP(0) - INTERVAL '220 hours'), NULL),
    (45, 'FEEDBACK', 45, NULL, NULL, NULL, 'Other', 'Please add a feedback kiosk at the lobby.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', (LOCALTIMESTAMP(0) - INTERVAL '225 hours'), (LOCALTIMESTAMP(0) - INTERVAL '225 hours'), NULL),
    (46, 'FEEDBACK', 46, NULL, NULL, NULL, 'Wrong Fee', 'Discount was not applied to my monthly pass renewal.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', (LOCALTIMESTAMP(0) - INTERVAL '230 hours'), (LOCALTIMESTAMP(0) - INTERVAL '230 hours'), (LOCALTIMESTAMP(0) - INTERVAL '230 hours')),
    (47, 'FEEDBACK', 47, NULL, NULL, NULL, 'Occupied Slot', 'Found debris blocking my assigned slot.', 'HIGH', 'RESOLVED', 'Issue confirmed and resolved; customer notified via email.', (LOCALTIMESTAMP(0) - INTERVAL '235 hours'), (LOCALTIMESTAMP(0) - INTERVAL '235 hours'), (LOCALTIMESTAMP(0) - INTERVAL '235 hours')),
    (48, 'FEEDBACK', 48, NULL, NULL, NULL, 'Staff Conduct', 'Receptionist was friendly and quick to assist.', 'CRITICAL', 'OPEN', NULL, (LOCALTIMESTAMP(0) - INTERVAL '240 hours'), (LOCALTIMESTAMP(0) - INTERVAL '240 hours'), NULL),
    (49, 'FEEDBACK', 49, NULL, NULL, NULL, 'Facility Condition', 'Parking sensor in zone C1 gave false readings.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', (LOCALTIMESTAMP(0) - INTERVAL '245 hours'), (LOCALTIMESTAMP(0) - INTERVAL '245 hours'), NULL),
    (50, 'FEEDBACK', 50, NULL, NULL, NULL, 'Other', 'The booking confirmation email arrived late.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', (LOCALTIMESTAMP(0) - INTERVAL '250 hours'), (LOCALTIMESTAMP(0) - INTERVAL '250 hours'), (LOCALTIMESTAMP(0) - INTERVAL '250 hours')),
    (51, 'FEEDBACK', 1, NULL, NULL, NULL, 'Wrong Fee', 'My invoice shows an extra service charge I did not use.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', (LOCALTIMESTAMP(0) - INTERVAL '255 hours'), (LOCALTIMESTAMP(0) - INTERVAL '255 hours'), NULL),
    (52, 'FEEDBACK', 2, NULL, NULL, NULL, 'Occupied Slot', 'Slot occupied at check-in and I had to find another.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', (LOCALTIMESTAMP(0) - INTERVAL '260 hours'), (LOCALTIMESTAMP(0) - INTERVAL '260 hours'), (LOCALTIMESTAMP(0) - INTERVAL '260 hours')),
    (53, 'FEEDBACK', 3, NULL, NULL, NULL, 'Staff Conduct', 'Support staff followed up by phone after my complaint.', 'HIGH', 'RESOLVED', 'Issue confirmed and resolved; customer notified via email.', (LOCALTIMESTAMP(0) - INTERVAL '265 hours'), (LOCALTIMESTAMP(0) - INTERVAL '265 hours'), (LOCALTIMESTAMP(0) - INTERVAL '265 hours')),
    (54, 'FEEDBACK', 4, NULL, NULL, NULL, 'Facility Condition', 'The floor is dusty and needs cleaning.', 'CRITICAL', 'OPEN', NULL, (LOCALTIMESTAMP(0) - INTERVAL '270 hours'), (LOCALTIMESTAMP(0) - INTERVAL '270 hours'), NULL),
    (55, 'FEEDBACK', 5, NULL, NULL, NULL, 'Other', 'Please add EV charging spots.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', (LOCALTIMESTAMP(0) - INTERVAL '275 hours'), (LOCALTIMESTAMP(0) - INTERVAL '275 hours'), NULL),
    (56, 'FEEDBACK', 6, NULL, NULL, NULL, 'Wrong Fee', 'Charged the overnight rate before 22:00.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', (LOCALTIMESTAMP(0) - INTERVAL '280 hours'), (LOCALTIMESTAMP(0) - INTERVAL '280 hours'), (LOCALTIMESTAMP(0) - INTERVAL '280 hours')),
    (57, 'FEEDBACK', NULL, 'Nguyen Huu Thang', 'hthang@gmail.com', '86C-190.55', 'Occupied Slot', 'Guest slot I used was marked as reserved.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', (LOCALTIMESTAMP(0) - INTERVAL '285 hours'), (LOCALTIMESTAMP(0) - INTERVAL '285 hours'), NULL),
    (58, 'FEEDBACK', NULL, 'Tran Anh Tuan', 'atuan@gmail.com', '34A-348.55', 'Staff Conduct', 'Gate staff were professional during a busy hour.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', (LOCALTIMESTAMP(0) - INTERVAL '290 hours'), (LOCALTIMESTAMP(0) - INTERVAL '290 hours'), (LOCALTIMESTAMP(0) - INTERVAL '290 hours')),
    (59, 'FEEDBACK', NULL, 'Le Thi Cam', 'ltcam@gmail.com', '71A-208.79', 'Facility Condition', 'The lift to floor 3 was out of service.', 'HIGH', 'RESOLVED', 'Issue confirmed and resolved; customer notified via email.', (LOCALTIMESTAMP(0) - INTERVAL '295 hours'), (LOCALTIMESTAMP(0) - INTERVAL '295 hours'), (LOCALTIMESTAMP(0) - INTERVAL '295 hours')),
    (60, 'FEEDBACK', NULL, 'Pham Hoang Nam', 'phnam@gmail.com', '34C-615.69', 'Other', 'Please provide a printed receipt option.', 'CRITICAL', 'OPEN', NULL, (LOCALTIMESTAMP(0) - INTERVAL '300 hours'), (LOCALTIMESTAMP(0) - INTERVAL '300 hours'), NULL),
    (61, 'FEEDBACK', NULL, 'Hoang Minh Tri', 'hmtri@gmail.com', '70A-294.84', 'Wrong Fee', 'Payment rounded up more than expected.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', (LOCALTIMESTAMP(0) - INTERVAL '305 hours'), (LOCALTIMESTAMP(0) - INTERVAL '305 hours'), NULL),
    (62, 'FEEDBACK', NULL, 'Dang Quoc Huy', 'dqhuy@gmail.com', '52A-462.13', 'Occupied Slot', 'Another vehicle blocked my slot exit.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', (LOCALTIMESTAMP(0) - INTERVAL '310 hours'), (LOCALTIMESTAMP(0) - INTERVAL '310 hours'), (LOCALTIMESTAMP(0) - INTERVAL '310 hours')),
    (63, 'FEEDBACK', NULL, 'Bui Thanh Tung', 'bttung@gmail.com', '25C-798.52', 'Staff Conduct', 'Staff handled my lost ticket case well.', 'HIGH', 'RESOLVED', 'Issue confirmed and resolved; customer notified via email.', (LOCALTIMESTAMP(0) - INTERVAL '315 hours'), (LOCALTIMESTAMP(0) - INTERVAL '315 hours'), (LOCALTIMESTAMP(0) - INTERVAL '315 hours')),
    (64, 'FEEDBACK', NULL, 'Ngo Thi Huong', 'nthuong@gmail.com', '23A-899.68', 'Facility Condition', 'Noise from the barrier motor is too loud.', 'CRITICAL', 'OPEN', NULL, (LOCALTIMESTAMP(0) - INTERVAL '320 hours'), (LOCALTIMESTAMP(0) - INTERVAL '320 hours'), NULL),
    (65, 'FEEDBACK', NULL, 'Do Van Khoa', 'dvkhoa@gmail.com', '31A-499.32', 'Other', 'Please improve the parking app search feature.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', (LOCALTIMESTAMP(0) - INTERVAL '325 hours'), (LOCALTIMESTAMP(0) - INTERVAL '325 hours'), NULL),
    (66, 'FEEDBACK', NULL, 'Vo Minh Quan', 'vmquan@gmail.com', '90A-207.77', 'Wrong Fee', 'I was charged twice for the same session.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', (LOCALTIMESTAMP(0) - INTERVAL '330 hours'), (LOCALTIMESTAMP(0) - INTERVAL '330 hours'), (LOCALTIMESTAMP(0) - INTERVAL '330 hours')),
    (67, 'FEEDBACK', NULL, 'Ly Ngoc Diep', 'lndiep@gmail.com', '78C-184.59', 'Occupied Slot', 'Slot was marked empty in the app but was occupied.', 'HIGH', 'RESOLVED', 'Issue confirmed and resolved; customer notified via email.', (LOCALTIMESTAMP(0) - INTERVAL '335 hours'), (LOCALTIMESTAMP(0) - INTERVAL '335 hours'), (LOCALTIMESTAMP(0) - INTERVAL '335 hours')),
    (68, 'FEEDBACK', NULL, 'Ta Duc Thinh', 'tdthinh@gmail.com', '40C-287.80', 'Staff Conduct', 'Hotline did not answer during peak time.', 'CRITICAL', 'OPEN', NULL, (LOCALTIMESTAMP(0) - INTERVAL '340 hours'), (LOCALTIMESTAMP(0) - INTERVAL '340 hours'), NULL),
    (69, 'FEEDBACK', NULL, 'Mai Xuan Phuc', 'mxphuc@gmail.com', '43A-668.71', 'Facility Condition', 'Some lights in zone D2 are broken.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', (LOCALTIMESTAMP(0) - INTERVAL '345 hours'), (LOCALTIMESTAMP(0) - INTERVAL '345 hours'), NULL),
    (70, 'FEEDBACK', NULL, 'Vuong Thi Nga', 'vtnga@gmail.com', '58C-287.52', 'Other', 'Please add more spaces for large SUVs.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', (LOCALTIMESTAMP(0) - INTERVAL '350 hours'), (LOCALTIMESTAMP(0) - INTERVAL '350 hours'), (LOCALTIMESTAMP(0) - INTERVAL '350 hours')),
    (71, 'FEEDBACK', NULL, 'Phan Hoang Anh', 'phanh@gmail.com', '62C-749.38', 'Wrong Fee', 'The fee shown at entry differed from the exit charge.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', (LOCALTIMESTAMP(0) - INTERVAL '355 hours'), (LOCALTIMESTAMP(0) - INTERVAL '355 hours'), NULL),
    (72, 'FEEDBACK', NULL, 'Duong Minh Chau', 'dmchau@gmail.com', '37C-271.20', 'Occupied Slot', 'My monthly pass slot was taken by a visitor.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', (LOCALTIMESTAMP(0) - INTERVAL '360 hours'), (LOCALTIMESTAMP(0) - INTERVAL '360 hours'), (LOCALTIMESTAMP(0) - INTERVAL '360 hours')),
    (73, 'FEEDBACK', NULL, 'Cao Thi Bich', 'ctbich@gmail.com', '58A-780.34', 'Staff Conduct', 'Staff politely guided me to an alternative slot.', 'HIGH', 'RESOLVED', 'Issue confirmed and resolved; customer notified via email.', (LOCALTIMESTAMP(0) - INTERVAL '365 hours'), (LOCALTIMESTAMP(0) - INTERVAL '365 hours'), (LOCALTIMESTAMP(0) - INTERVAL '365 hours')),
    (74, 'FEEDBACK', NULL, 'Dam Quoc Bao', 'dqbao@gmail.com', '18A-537.74', 'Facility Condition', 'The ramp to floor 4 is too steep for low cars.', 'CRITICAL', 'OPEN', NULL, (LOCALTIMESTAMP(0) - INTERVAL '370 hours'), (LOCALTIMESTAMP(0) - INTERVAL '370 hours'), NULL);
INSERT INTO case_attachment (attachment_id, case_id, file_name, file_path, file_type, file_size_bytes, uploaded_at) VALUES
    ( 1,  5, 'evidence-1.jpg', '/uploads/feedback/5/evidence-1.jpg', 'image/jpeg', 204800, LOCALTIMESTAMP(0)),
    ( 2, 10, 'photo-1.png', '/uploads/feedback/10/photo-1.png', 'image/png', 512000, LOCALTIMESTAMP(0)),
    ( 3, 15, 'receipt-1.jpg', '/uploads/feedback/15/receipt-1.jpg', 'image/jpeg', 310000, LOCALTIMESTAMP(0)),
    ( 4, 20, 'video-1.mp4', '/uploads/feedback/20/video-1.mp4', 'video/mp4', 5400000, LOCALTIMESTAMP(0)),
    ( 5, 25, 'spot-photo.jpg', '/uploads/feedback/25/spot-photo.jpg', 'image/jpeg', 188000, LOCALTIMESTAMP(0)),
    ( 6, 30, 'screenshot.png', '/uploads/feedback/30/screenshot.png', 'image/png', 720000, LOCALTIMESTAMP(0)),
    ( 7, 35, 'invoice.jpg', '/uploads/feedback/35/invoice.jpg', 'image/jpeg', 260000, LOCALTIMESTAMP(0)),
    ( 8, 40, 'sign-photo.jpg', '/uploads/feedback/40/sign-photo.jpg', 'image/jpeg', 145000, LOCALTIMESTAMP(0)),
    ( 9, 45, 'gate-video.mp4', '/uploads/feedback/45/gate-video.mp4', 'video/mp4', 6800000, LOCALTIMESTAMP(0)),
    (10, 50, 'email-ss.png', '/uploads/feedback/50/email-ss.png', 'image/png', 420000, LOCALTIMESTAMP(0)),
    (11, 55, 'receipt-2.jpg', '/uploads/feedback/55/receipt-2.jpg', 'image/jpeg', 233000, LOCALTIMESTAMP(0)),
    (12, 60, 'kiosk.jpg', '/uploads/feedback/60/kiosk.jpg', 'image/jpeg', 175000, LOCALTIMESTAMP(0)),
    (13, 65, 'app-ss.png', '/uploads/feedback/65/app-ss.png', 'image/png', 390000, LOCALTIMESTAMP(0)),
    (14, 70, 'suv-zone.jpg', '/uploads/feedback/70/suv-zone.jpg', 'image/jpeg', 290000, LOCALTIMESTAMP(0)),
    (15, 74, 'ramp-video.mp4', '/uploads/feedback/74/ramp-video.mp4', 'video/mp4', 4800000, LOCALTIMESTAMP(0));
-- =====================================================================
-- 15. Blacklist Entries (1 Active Manual + 1 Pending Review Report)
-- =====================================================================
INSERT INTO blacklist_entry
    (entry_type, status, subject_name, subject_email, subject_plate, reason, evidence_url, reported_by_staff_id, reviewed_by_staff_id, reviewed_at)
VALUES
    ('MANUAL',   'ACTIVE',         'Duong',           'tungduongcgz@icloud.com',   '60AA12345',  'Violation of parking regulations and repeated unauthorized overnight stays', NULL, 5, 5, LOCALTIMESTAMP(0)),
    ('REPORTED', 'PENDING_REVIEW', 'Nguyen Van Long', 'vanlong.nguyen@gmail.com',  '29A-987.65', 'Repeatedly parked across two vehicle spaces in Zone A and ignored attendant warnings.', 'https://images.unsplash.com/photo-1590674899484-d5640e854abe?w=600', 5, NULL, NULL);
-- =====================================================================

-- Synchronize identity sequences before Section 16 implicit inserts
SELECT setval(pg_get_serial_sequence('customer', 'customer_id'), COALESCE((SELECT MAX(customer_id) FROM customer), 1));
SELECT setval(pg_get_serial_sequence('vehicle',  'vehicle_id'),  COALESCE((SELECT MAX(vehicle_id)  FROM vehicle),  1));
SELECT setval(pg_get_serial_sequence('booking',  'booking_id'),  COALESCE((SELECT MAX(booking_id)  FROM booking),  1));
SELECT setval(pg_get_serial_sequence('ticket',   'ticket_id'),   COALESCE((SELECT MAX(ticket_id)   FROM ticket),   1));
SELECT setval(pg_get_serial_sequence('payment',  'payment_id'),  COALESCE((SELECT MAX(payment_id)  FROM payment),  1));

-- =====================================================================
-- 16. Monthly Analytics History Seed (2025-01 through current month)
-- =====================================================================
DO $$
DECLARE
    v_slot_id           INTEGER;
    v_vehicle_type_id   SMALLINT;
    v_payment_method_id SMALLINT;
    v_staff_id          SMALLINT;
    v_month             DATE := DATE '2025-01-01';
    v_last_month        DATE := DATE_TRUNC('month', CURRENT_DATE)::DATE;
    v_month_idx         INTEGER;
    v_month_key         CHAR(6);
    v_marker            VARCHAR(100);
    v_cust_idx          INTEGER;
    v_cust_name         VARCHAR(100);
    v_cust_email        VARCHAR(100);
    v_plate             VARCHAR(20);
    v_entry_time        TIMESTAMP(0);
    v_checkout_time     TIMESTAMP(0);
    v_amount            NUMERIC(9,0);
    v_customer_id       INTEGER;
    v_vehicle_id        INTEGER;
    v_booking_id        INTEGER;
    v_ticket_id         INTEGER;
BEGIN
    SELECT
        s.slot_id,
        COALESCE(s.vehicle_type_id, a.vehicle_type_id)
    INTO v_slot_id, v_vehicle_type_id
    FROM parking_slot AS s
    JOIN parking_area AS a ON a.area_id = s.area_id
    WHERE s.status <> 'DISABLED'
      AND COALESCE(s.vehicle_type_id, a.vehicle_type_id) IS NOT NULL
    ORDER BY s.slot_id
    LIMIT 1;

    SELECT pm.payment_method_id
    INTO v_payment_method_id
    FROM payment_method AS pm
    WHERE pm.is_active = TRUE
    ORDER BY CASE WHEN UPPER(pm.method_name) = 'CASH' THEN 0 ELSE 1 END, pm.payment_method_id
    LIMIT 1;

    SELECT st.staff_id
    INTO v_staff_id
    FROM staff AS st
    WHERE st.status = 'ACTIVE'
    ORDER BY CASE WHEN st.role = 'ADMIN' THEN 0 ELSE 1 END, st.staff_id
    LIMIT 1;

    IF v_slot_id IS NULL OR v_vehicle_type_id IS NULL THEN
        RAISE EXCEPTION 'Monthly analytics seed requires one active typed parking slot.';
    END IF;
    IF v_payment_method_id IS NULL THEN
        RAISE EXCEPTION 'Monthly analytics seed requires one active payment method.';
    END IF;

    WHILE v_month <= v_last_month LOOP
        v_month_key := TO_CHAR(v_month, 'YYYYMM');
        v_marker    := 'ANALYTICS_MONTHLY_' || v_month_key;
        v_month_idx := (EXTRACT(YEAR FROM v_month)::INTEGER - 2025) * 12
                     + (EXTRACT(MONTH FROM v_month)::INTEGER - 1);
        v_cust_idx  := v_month_idx % 12;

        v_cust_name := CASE v_cust_idx
            WHEN 0 THEN 'Nguyen Quoc Bao'
            WHEN 1 THEN 'Tran Minh Tri'
            WHEN 2 THEN 'Le Thi Kim Ngan'
            WHEN 3 THEN 'Pham Hoang Nam'
            WHEN 4 THEN 'Hoang Duc Thang'
            WHEN 5 THEN 'Vu Thi Ngoc Anh'
            WHEN 6 THEN 'Do Van Tuan'
            WHEN 7 THEN 'Ngo Thi Mai'
            WHEN 8 THEN 'Dinh Van Hau'
            WHEN 9 THEN 'Bui Thi Thao'
            WHEN 10 THEN 'Dang Quoc Viet'
            ELSE 'Nguyen Thanh Son'
        END;

        v_cust_email := CASE v_cust_idx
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

        v_plate := CASE v_cust_idx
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

        v_entry_time    := ((v_month + 14)::TIMESTAMP(0)) + INTERVAL '9 hours';
        v_checkout_time := v_entry_time + INTERVAL '2 hours';
        v_amount        := 30000 + (v_month_idx * 2500);

        v_customer_id := NULL;
        v_vehicle_id  := NULL;
        v_booking_id  := NULL;
        v_ticket_id   := NULL;

        SELECT c.customer_id INTO v_customer_id FROM customer AS c WHERE c.email = v_cust_email;
        IF v_customer_id IS NULL THEN
            INSERT INTO customer (account_type, name, email, password_hash, status, failed_attempts)
            VALUES ('GUEST', v_cust_name, v_cust_email, NULL, 'ACTIVE', 0)
            RETURNING customer_id INTO v_customer_id;
        END IF;

        SELECT v.vehicle_id INTO v_vehicle_id FROM vehicle AS v WHERE v.license_plate = v_plate;
        IF v_vehicle_id IS NULL THEN
            INSERT INTO vehicle (customer_id, vehicle_type_id, license_plate)
            VALUES (v_customer_id, v_vehicle_type_id, v_plate)
            RETURNING vehicle_id INTO v_vehicle_id;
        END IF;

        SELECT b.booking_id INTO v_booking_id FROM booking AS b WHERE b.idempotency_key = v_marker;
        IF v_booking_id IS NULL THEN
            INSERT INTO booking (customer_id, vehicle_id, slot_id, source_type, created_by_staff_id, idempotency_key, target_time, departure_time, status, created_at)
            VALUES (v_customer_id, v_vehicle_id, v_slot_id, 'CUSTOMER', v_staff_id, v_marker, v_entry_time, v_checkout_time, 'COMPLETED', v_month::TIMESTAMP(0))
            RETURNING booking_id INTO v_booking_id;
        END IF;

        SELECT t.ticket_id INTO v_ticket_id FROM ticket AS t WHERE t.booking_id = v_booking_id;
        IF v_ticket_id IS NULL THEN
            INSERT INTO ticket (booking_id, vehicle_id, ticket_type, ticket_code, qr_code, entry_time, expected_check_out_at, check_out_time, check_in_by_staff_id, check_out_by_staff_id, status, note)
            VALUES (v_booking_id, v_vehicle_id, 'BOOKING', 'AH' || v_month_key, 'analytics-history-' || v_month_key, v_entry_time, v_checkout_time, v_checkout_time, v_staff_id, v_staff_id, 'CHECKED_OUT', 'Monthly analytics history seed')
            RETURNING ticket_id INTO v_ticket_id;
        END IF;

        IF NOT EXISTS (SELECT 1 FROM payment AS p WHERE p.ticket_id = v_ticket_id AND p.note = 'Monthly analytics history seed') THEN
            INSERT INTO payment (ticket_id, payment_method_id, revenue_source, transaction_type, base_fee, discount, collected_amount, status, payment_time, collected_by_staff_id, verified_by_staff_id, verification_time, note)
            VALUES (v_ticket_id, v_payment_method_id, 'STANDARD_BOOKING', 'CHARGE', v_amount, 0, v_amount, 'VERIFIED', v_checkout_time, v_staff_id, v_staff_id, v_checkout_time, 'Monthly analytics history seed');
        END IF;

        v_month := (v_month + INTERVAL '1 month')::DATE;
    END LOOP;
END $$;

SELECT
    b.idempotency_key,
    b.target_time,
    t.ticket_id,
    p.payment_time,
    p.net_amount,
    p.status,
    p.revenue_source
FROM booking AS b
JOIN ticket  AS t ON t.booking_id = b.booking_id
JOIN payment AS p ON p.ticket_id = t.ticket_id
WHERE b.idempotency_key LIKE 'ANALYTICS\_MONTHLY\_%' ESCAPE '\'
ORDER BY b.target_time;

-- 17. System Notifications (Role-wide broadcasts; individual reads use target_role='USER')
-- =====================================================================
INSERT INTO system_notification (event_type, title, body, target_role, customer_id, staff_id, entity_type, entity_id, is_read, created_at) VALUES
    ('FACILITY_STATUS_CHANGE', 'Zone B1 Maintenance Notice',        'Zone B1 on Floor 2 has been scheduled for routine sensor maintenance.', 'ALL',   NULL, NULL, 'ZONE',     2, FALSE, (LOCALTIMESTAMP(0) - INTERVAL '2 hours')),
    ('FACILITY_STATUS_CHANGE', 'Floor 3 Fully Operational',          'Floor 3 has been reactivated and is now open for bookings.',              'STAFF', NULL, NULL, 'FLOOR',    3, FALSE, (LOCALTIMESTAMP(0) - INTERVAL '5 hours')),
    ('CUSTOMER_ISSUE',         'New Issue Reported: Slot Discrepancy','Customer reported slot A-102 occupied by an unregistered vehicle.',        'STAFF', NULL, NULL, 'ISSUE',    1, FALSE, (LOCALTIMESTAMP(0) - INTERVAL '30 minutes')),
    ('FACILITY_CREATED',       'New Building B02 Added',             'Building B02 East Wing has been configured into the parking system.',       'ADMIN', NULL, NULL, 'BUILDING', 2, FALSE, (LOCALTIMESTAMP(0) - INTERVAL '1 day'));
-- =====================================================================

-- =====================================================================
-- 18. Dynamic Demo Data Auto-Alignment Helper
--     Call CALL sp_aligndemodatatocurrentday(); anytime to shift demo
--     bookings/tickets relative to today without re-importing.
-- =====================================================================
CREATE OR REPLACE PROCEDURE sp_aligndemodatatocurrentday()
LANGUAGE plpgsql
AS $$
DECLARE
    v_now TIMESTAMP(0) := LOCALTIMESTAMP(0);
BEGIN
    -- 1. Overdue bookings (IDs 1..3)
    UPDATE booking
    SET target_time    = v_now - MAKE_INTERVAL(mins => 15 + booking_id * 12),
        departure_time = (v_now - MAKE_INTERVAL(mins => 15 + booking_id * 12)) + INTERVAL '2 hours'
    WHERE booking_id IN (1, 2, 3);

    -- 2. Awaiting Arrival (IDs 4..7)
    UPDATE booking
    SET target_time    = v_now - MAKE_INTERVAL(mins => (booking_id - 4) * 2),
        departure_time = (v_now - MAKE_INTERVAL(mins => (booking_id - 4) * 2)) + INTERVAL '2 hours'
    WHERE booking_id IN (4, 5, 6, 7);

    -- 3. Today Upcoming 0 to 5 hours (IDs 8..50)
    UPDATE booking
    SET target_time    = v_now + MAKE_INTERVAL(mins => 15 + (booking_id - 8) * 7),
        departure_time = (v_now + MAKE_INTERVAL(mins => 15 + (booking_id - 8) * 7)) + INTERVAL '2 hours'
    WHERE booking_id BETWEEN 8 AND 50;

    -- 4. Historical Past Bookings (IDs 51..60) to -1..-7 days
    UPDATE booking
    SET target_time    = v_now - MAKE_INTERVAL(days => ((booking_id - 50) % 7 + 1), hours => ((booking_id - 50) * 2)),
        departure_time = (v_now - MAKE_INTERVAL(days => ((booking_id - 50) % 7 + 1), hours => ((booking_id - 50) * 2))) + INTERVAL '2 hours'
    WHERE booking_id BETWEEN 51 AND 60;

    -- 5. Far Future Scheduled Bookings (IDs 61..80 and 133..274) to +1..+20 days
    UPDATE booking
    SET target_time    = v_now + MAKE_INTERVAL(days => ((booking_id % 19) + 1), mins => (booking_id % 60) * 8),
        departure_time = (v_now + MAKE_INTERVAL(days => ((booking_id % 19) + 1), mins => (booking_id % 60) * 8)) + INTERVAL '2 hours'
    WHERE (booking_id BETWEEN 61 AND 80) OR (booking_id BETWEEN 133 AND 274);

    -- 6. Live Occupied Tickets to recent hours
    UPDATE ticket
    SET entry_time = v_now - MAKE_INTERVAL(mins => (ticket_id % 12 + 1) * 25)
    WHERE check_out_time IS NULL AND status IN ('ACTIVE', 'CHECKED_IN');

    -- 6b. Keep occupied demo sessions' expected departure in the future (except overstay demo #85)
    UPDATE booking
    SET departure_time = CASE WHEN (v_now + INTERVAL '2 hours') > target_time
                            THEN v_now + INTERVAL '2 hours'
                            ELSE target_time + INTERVAL '2 hours' END
    WHERE booking_id BETWEEN 81 AND 132
      AND booking_id <> 85
      AND status = 'CHECKED_IN';

    -- 7. Synchronize physical parking slot statuses
    UPDATE parking_slot
    SET status = 'EMPTY'
    WHERE status NOT IN ('MAINTENANCE', 'DISABLED', 'OCCUPIED');

    RAISE NOTICE 'Successfully aligned all demo bookings and session timestamps dynamically!';
END;
$$;

-- =====================================================================
-- 19. Synchronize all identity sequences to current MAX(pk)
-- =====================================================================
DO $$
DECLARE
    rec RECORD;
    v_max BIGINT;
BEGIN
    FOR rec IN
        SELECT
            c.table_name,
            c.column_name,
            pg_get_serial_sequence(quote_ident(c.table_schema) || '.' || quote_ident(c.table_name), c.column_name) AS seq_name
        FROM information_schema.columns c
        WHERE c.table_schema = 'public'
          AND c.is_identity = 'YES'
    LOOP
        IF rec.seq_name IS NOT NULL THEN
            EXECUTE format('SELECT MAX(%I) FROM %I', rec.column_name, rec.table_name) INTO v_max;
            IF v_max IS NULL THEN
                PERFORM setval(rec.seq_name, 1, false);
            ELSE
                PERFORM setval(rec.seq_name, v_max, true);
            END IF;
        END IF;
    END LOOP;
END $$;
