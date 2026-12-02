-- =====================================================================
-- MainParkingDB Seed Data (13-Table Unified Normalized Schema - PostgreSQL)
-- =====================================================================

-- =====================================================================
-- 0. CLEAN DAG RESET (Truncate all 13 tables & restart identity sequences)
-- =====================================================================
TRUNCATE TABLE
    parking_plot_photo,
    parking_plot_amenity,
    parking_plot_vehicle_fee,
    parking_plot,
    vehicle_type,
    system_notification,
    system_config,
    audit_log,
    blacklist_entry,
    case_attachment,
    support_case,
    operational_exception,
    account
RESTART IDENTITY CASCADE;

-- =====================================================================
-- 1. Unified Accounts: Admins (1..4) -> Parking Owners (5..9) -> Customers (10..239)
-- =====================================================================
INSERT INTO account (
    account_id, account_type, name, email, phone, password_hash,
    identity_card, address, business_name, support_email, description,
    profile_completed, profile_completed_at, status, failed_attempts, locked_until, created_at
) VALUES
    -- 1a. ADMIN accounts (4 active)
    (1, 'ADMIN', 'Nguyen Van An',   'baondq47@gmail.com',      '0995822412', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', NULL, NULL, NULL, NULL, 'Platform Lead Administrator', TRUE, TIMESTAMP(0) '2025-01-12 08:00:00', 'ACTIVE', 0, NULL, TIMESTAMP(0) '2025-01-12 08:00:00'),
    (2, 'ADMIN', 'Pham An Khang',   'phamankhangcm@gmail.com', '0900000002', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', NULL, NULL, NULL, NULL, 'Operations Administrator',    TRUE, TIMESTAMP(0) '2026-07-14 10:07:35', 'ACTIVE', 0, NULL, TIMESTAMP(0) '2026-07-14 10:07:35'),
    (3, 'ADMIN', 'Bao Nguyen',      'quocbaophulong@gmail.com','0900000003', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', NULL, NULL, NULL, NULL, 'Super Administrator',         TRUE, TIMESTAMP(0) '2026-07-14 10:09:20', 'ACTIVE', 0, NULL, TIMESTAMP(0) '2026-07-14 10:09:20'),
    (4, 'ADMIN', 'Pham Tung Duong', 'dphamtung123@gmail.com',  '0900000004', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', NULL, NULL, NULL, NULL, 'System Administrator',        TRUE, TIMESTAMP(0) '2026-07-16 07:00:00', 'ACTIVE', 0, NULL, TIMESTAMP(0) '2026-07-16 07:00:00'),

    -- 1b. PARKING_OWNER accounts (3 ACTIVE completed, 1 ACTIVE incomplete, 1 INACTIVE completed)
    (5, 'PARKING_OWNER', 'Tran Minh Quan',   'owner.saigon@smartparking.vn',    '0901112233', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079088001001', '45 Le Loi, District 1, Ho Chi Minh City',         'Saigon Central Parking Co.',   'support@saigonparking.vn', 'Multi-level covered parking across central HCMC.', TRUE,  LOCALTIMESTAMP(0), 'ACTIVE',   0, NULL, LOCALTIMESTAMP(0) - INTERVAL '30 days'),
    (6, 'PARKING_OWNER', 'Le Thi Thu Ha',    'owner.thuduc@smartparking.vn',    '0902223344', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079089001002', '120 D1 Street, High-Tech Park, Thu Duc City',     'Thu Duc Hi-Tech Park Garage',  'help@thuducpark.vn',       '24/7 motorbike, sedan, and EV charging hub.',      TRUE,  LOCALTIMESTAMP(0), 'ACTIVE',   0, NULL, LOCALTIMESTAMP(0) - INTERVAL '25 days'),
    (7, 'PARKING_OWNER', 'Nguyen Hoang Nam', 'owner.phumyhung@smartparking.vn', '0903334455', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079091001003', '88 Nguyen Van Linh, District 7, Ho Chi Minh City', 'South Saigon Mobility Hub',    'care@southsaigonpark.vn',  'Spacious car & SUV lots near Phu My Hung.',        TRUE,  LOCALTIMESTAMP(0), 'ACTIVE',   0, NULL, LOCALTIMESTAMP(0) - INTERVAL '20 days'),
    (8, 'PARKING_OWNER', 'Pham Gia Huy',     'owner.pending@smartparking.vn',   NULL,         'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', NULL,           NULL,                                               NULL,                           NULL,                       NULL,                                               FALSE, NULL,              'ACTIVE',   0, NULL, LOCALTIMESTAMP(0) - INTERVAL '2 days'),
    (9, 'PARKING_OWNER', 'Vo Thanh Tung',    'owner.inactive@smartparking.vn',  '0904445566', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079087001004', '12 Cong Hoa, Tan Binh, Ho Chi Minh City',          'Airport Express Lot (Paused)', 'ops@airportlot.vn',        'Inactive owner account for visibility tests.',     TRUE,  LOCALTIMESTAMP(0), 'INACTIVE', 0, NULL, LOCALTIMESTAMP(0) - INTERVAL '40 days'),

    -- 1c. CUSTOMER accounts (230 deduplicated registered customers; 0 GUEST rows)
    (10, 'CUSTOMER', 'Nguyen Minh Anh', 'cust001@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000001', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (11, 'CUSTOMER', 'Tran Thu Ha', 'cust002@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000002', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (12, 'CUSTOMER', 'Le Quang Huy', 'cust003@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000003', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (13, 'CUSTOMER', 'Pham Tung Duong', 'cust004@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000004', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (14, 'CUSTOMER', 'Vo Ngoc Lan', 'ngoclan@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000005', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (15, 'CUSTOMER', 'Dang Thanh Nam', 'thanhnam@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000006', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (16, 'CUSTOMER', 'Bui Mai Phuong', 'maiphuong@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000007', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (17, 'CUSTOMER', 'Hoang Duc Long', 'duclong@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000008', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (18, 'CUSTOMER', 'Nguyen Kim Oanh', 'kimoanh@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000009', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (19, 'CUSTOMER', 'Ta Minh Khoa', 'minhkhoa@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000010', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (20, 'CUSTOMER', 'Ho Hoang Phuong', 'hoangphuong@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000011', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (21, 'CUSTOMER', 'Ho Kim Linh', 'kimlinh@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000012', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (22, 'CUSTOMER', 'Ngo Van Phong', 'vanphong@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000013', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (23, 'CUSTOMER', 'Nguyen Duc Trang', 'ductrang@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000014', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (24, 'CUSTOMER', 'Ly Huu Bao', 'huubao@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000015', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (25, 'CUSTOMER', 'Ngo Minh Tuan', 'minhtuan@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000016', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (26, 'CUSTOMER', 'Pham Kim Nam', 'kimnam@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000017', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (27, 'CUSTOMER', 'Nguyen Mai Bao', 'maibao@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000018', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (28, 'CUSTOMER', 'Nguyen Minh Hien', 'minhhien@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000019', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (29, 'CUSTOMER', 'Nguyen Van Hung', 'vanhung@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000020', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (30, 'CUSTOMER', 'Tran Thi Mai', 'thimai@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000021', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (31, 'CUSTOMER', 'Le Van Thanh', 'vanthanh@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000022', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (32, 'CUSTOMER', 'Pham Quoc Bao', 'quocbao@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000023', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (33, 'CUSTOMER', 'Hoang Thi Lan', 'thilan@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000024', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (34, 'CUSTOMER', 'Dang Van Duc', 'vanduc@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000025', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (35, 'CUSTOMER', 'Bui Thi Nga', 'thinga@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000026', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (36, 'CUSTOMER', 'Ngo Duc Anh', 'ducanh@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000027', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (37, 'CUSTOMER', 'Do Van Minh', 'vanminh@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000028', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (38, 'CUSTOMER', 'Vo Thi Thao', 'thithao@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000029', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (39, 'CUSTOMER', 'Ly Van Phuc', 'vanphuc@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000030', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (40, 'CUSTOMER', 'Ta Thi Ngoc', 'thingoc@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000031', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (41, 'CUSTOMER', 'Hoang Van Cuong', 'vancuong@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000032', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (42, 'CUSTOMER', 'Dinh Van Tai', 'vantai@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000033', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (43, 'CUSTOMER', 'Trinh Thi Yen', 'thiyen@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000034', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (44, 'CUSTOMER', 'Mai Van Son', 'vanson@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000035', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (45, 'CUSTOMER', 'Vuong Thi Quyen', 'thiquyen@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000036', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (46, 'CUSTOMER', 'Phan Van Trung', 'vantrung@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000037', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (47, 'CUSTOMER', 'Duong Thi Huong', 'thihuong@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000038', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (48, 'CUSTOMER', 'Cao Van Luan', 'vanluan@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000039', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (49, 'CUSTOMER', 'Dam Thi Nhung', 'thinhung@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000040', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (50, 'CUSTOMER', 'Trieu Van Nam', 'vannam@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000041', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (51, 'CUSTOMER', 'Ha Thi My', 'thimy@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000042', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (52, 'CUSTOMER', 'Chau Van Phuoc', 'vanphuoc@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000043', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (53, 'CUSTOMER', 'Kieu Thi Ngan', 'thingan@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000044', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (54, 'CUSTOMER', 'Luong Van Quy', 'vanquy@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000045', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (55, 'CUSTOMER', 'Ninh Thi Sang', 'thisang@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000046', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (56, 'CUSTOMER', 'Ong Van Tan', 'vantan@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000047', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (57, 'CUSTOMER', 'Phi Thi Thuy', 'thithuy@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000048', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (58, 'CUSTOMER', 'Quach Van Tien', 'vantien@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000049', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (59, 'CUSTOMER', 'To Thi Uyen', 'thiuyen@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000050', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (60, 'CUSTOMER', 'Nguyen Van An', 'cust051@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000051', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (61, 'CUSTOMER', 'Tran Van Binh', 'cust052@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000052', 'Ha Noi', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (62, 'CUSTOMER', 'Le Van Cuong', 'cust053@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000053', 'Da Nang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (63, 'CUSTOMER', 'Pham Van Dung', 'cust054@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000054', 'Can Tho', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (64, 'CUSTOMER', 'Hoang Van Em', 'cust055@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000055', 'Bien Hoa', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (65, 'CUSTOMER', 'Vu Van Phuong', 'cust056@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000056', 'Thu Duc', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (66, 'CUSTOMER', 'Dang Van Giang', 'cust057@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000057', 'Vung Tau', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (67, 'CUSTOMER', 'Bui Van Khang', 'cust058@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000058', 'Nha Trang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (68, 'CUSTOMER', 'Do Van Lan', 'cust059@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000059', 'Hue', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (69, 'CUSTOMER', 'Ngo Van Long', 'cust060@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000060', 'Da Lat', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (70, 'CUSTOMER', 'Duong Van Nam', 'cust061@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000061', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (71, 'CUSTOMER', 'Ly Van Oanh', 'cust062@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000062', 'Ha Noi', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (72, 'CUSTOMER', 'Dinh Van Phat', 'cust063@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000063', 'Da Nang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (73, 'CUSTOMER', 'Ta Van Quan', 'cust064@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000064', 'Can Tho', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (74, 'CUSTOMER', 'Vo Van Sang', 'cust065@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000065', 'Bien Hoa', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (75, 'CUSTOMER', 'Phan Van Tam', 'cust066@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000066', 'Thu Duc', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (76, 'CUSTOMER', 'Cao Van Uyen', 'cust067@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000067', 'Vung Tau', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (77, 'CUSTOMER', 'Mai Van Vinh', 'cust068@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000068', 'Nha Trang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (78, 'CUSTOMER', 'Trinh Van Yen', 'cust069@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000069', 'Hue', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (79, 'CUSTOMER', 'Kieu Van Bao', 'cust070@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000070', 'Da Lat', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (80, 'CUSTOMER', 'Luong Van Chi', 'cust071@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000071', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (81, 'CUSTOMER', 'Ninh Van Dat', 'cust072@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000072', 'Ha Noi', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (82, 'CUSTOMER', 'Ong Van Ha', 'cust073@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000073', 'Da Nang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (83, 'CUSTOMER', 'Phi Van Hung', 'cust074@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000074', 'Can Tho', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (84, 'CUSTOMER', 'Quach Van Khanh', 'cust075@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000075', 'Bien Hoa', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (85, 'CUSTOMER', 'To Van Linh', 'cust076@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000076', 'Thu Duc', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (86, 'CUSTOMER', 'Chau Van My', 'cust077@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000077', 'Vung Tau', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (87, 'CUSTOMER', 'Ha Van Nga', 'cust078@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000078', 'Nha Trang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (88, 'CUSTOMER', 'Trieu Van Phong', 'cust079@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000079', 'Hue', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (89, 'CUSTOMER', 'Dang Van Quyen', 'cust080@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000080', 'Da Lat', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (90, 'CUSTOMER', 'Nguyen Thi Binh', 'cust081@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000081', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (91, 'CUSTOMER', 'Tran Thi Cuong', 'cust082@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000082', 'Ha Noi', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (92, 'CUSTOMER', 'Le Thi Dung', 'cust083@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000083', 'Da Nang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (93, 'CUSTOMER', 'Pham Thi Em', 'cust084@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000084', 'Can Tho', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (94, 'CUSTOMER', 'Hoang Thi Phuong', 'cust085@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000085', 'Bien Hoa', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (95, 'CUSTOMER', 'Vu Thi Giang', 'cust086@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000086', 'Thu Duc', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (96, 'CUSTOMER', 'Dang Thi Khang', 'cust087@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000087', 'Vung Tau', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (97, 'CUSTOMER', 'Bui Thi Lan', 'cust088@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000088', 'Nha Trang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (98, 'CUSTOMER', 'Do Thi Long', 'cust089@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000089', 'Hue', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (99, 'CUSTOMER', 'Ngo Thi Nam', 'cust090@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000090', 'Da Lat', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (100, 'CUSTOMER', 'Duong Thi Oanh', 'cust091@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000091', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (101, 'CUSTOMER', 'Ly Thi Phat', 'cust092@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000092', 'Ha Noi', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (102, 'CUSTOMER', 'Dinh Thi Quan', 'cust093@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000093', 'Da Nang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (103, 'CUSTOMER', 'Ta Thi Sang', 'cust094@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000094', 'Can Tho', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (104, 'CUSTOMER', 'Vo Thi Tam', 'cust095@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000095', 'Bien Hoa', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (105, 'CUSTOMER', 'Phan Thi Uyen', 'cust096@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000096', 'Thu Duc', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (106, 'CUSTOMER', 'Cao Thi Vinh', 'cust097@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000097', 'Vung Tau', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (107, 'CUSTOMER', 'Mai Thi Yen', 'cust098@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000098', 'Nha Trang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (108, 'CUSTOMER', 'Trinh Thi Bao', 'cust099@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000099', 'Hue', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (109, 'CUSTOMER', 'Kieu Thi Chi', 'cust100@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000100', 'Da Lat', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (110, 'CUSTOMER', 'Luong Thi Dat', 'cust101@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000101', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (111, 'CUSTOMER', 'Ninh Thi Ha', 'cust102@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000102', 'Ha Noi', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (112, 'CUSTOMER', 'Ong Thi Hung', 'cust103@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000103', 'Da Nang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (113, 'CUSTOMER', 'Phi Thi Khanh', 'cust104@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000104', 'Can Tho', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (114, 'CUSTOMER', 'Quach Thi Linh', 'cust105@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000105', 'Bien Hoa', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (115, 'CUSTOMER', 'To Thi My', 'cust106@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000106', 'Thu Duc', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (116, 'CUSTOMER', 'Chau Thi Nga', 'cust107@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000107', 'Vung Tau', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (117, 'CUSTOMER', 'Ha Thi Phong', 'cust108@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000108', 'Nha Trang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (118, 'CUSTOMER', 'Trieu Thi Quyen', 'cust109@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000109', 'Hue', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (119, 'CUSTOMER', 'Dang Thi An', 'cust110@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000110', 'Da Lat', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (120, 'CUSTOMER', 'Nguyen Minh Cuong', 'cust111@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000111', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (121, 'CUSTOMER', 'Tran Minh Dung', 'cust112@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000112', 'Ha Noi', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (122, 'CUSTOMER', 'Le Minh Em', 'cust113@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000113', 'Da Nang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (123, 'CUSTOMER', 'Pham Minh Phuong', 'cust114@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000114', 'Can Tho', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (124, 'CUSTOMER', 'Hoang Minh Giang', 'cust115@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000115', 'Bien Hoa', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (125, 'CUSTOMER', 'Vu Minh Khang', 'cust116@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000116', 'Thu Duc', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (126, 'CUSTOMER', 'Dang Minh Lan', 'cust117@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000117', 'Vung Tau', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (127, 'CUSTOMER', 'Bui Minh Long', 'cust118@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000118', 'Nha Trang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (128, 'CUSTOMER', 'Do Minh Nam', 'cust119@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000119', 'Hue', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (129, 'CUSTOMER', 'Ngo Minh Oanh', 'cust120@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000120', 'Da Lat', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (130, 'CUSTOMER', 'Duong Minh Phat', 'cust121@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000121', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (131, 'CUSTOMER', 'Ly Minh Quan', 'cust122@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000122', 'Ha Noi', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (132, 'CUSTOMER', 'Dinh Minh Sang', 'cust123@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000123', 'Da Nang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (133, 'CUSTOMER', 'Ta Minh Tam', 'cust124@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000124', 'Can Tho', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (134, 'CUSTOMER', 'Vo Minh Uyen', 'cust125@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000125', 'Bien Hoa', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (135, 'CUSTOMER', 'Phan Minh Vinh', 'cust126@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000126', 'Thu Duc', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (136, 'CUSTOMER', 'Cao Minh Yen', 'cust127@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000127', 'Vung Tau', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (137, 'CUSTOMER', 'Mai Minh Bao', 'cust128@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000128', 'Nha Trang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (138, 'CUSTOMER', 'Trinh Minh Chi', 'cust129@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000129', 'Hue', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (139, 'CUSTOMER', 'Kieu Minh Dat', 'cust130@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000130', 'Da Lat', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (140, 'CUSTOMER', 'Luong Minh Ha', 'cust131@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000131', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (141, 'CUSTOMER', 'Ninh Minh Hung', 'cust132@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000132', 'Ha Noi', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (142, 'CUSTOMER', 'Ong Minh Khanh', 'cust133@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000133', 'Da Nang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (143, 'CUSTOMER', 'Phi Minh Linh', 'cust134@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000134', 'Can Tho', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (144, 'CUSTOMER', 'Quach Minh My', 'cust135@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000135', 'Bien Hoa', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (145, 'CUSTOMER', 'To Minh Nga', 'cust136@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000136', 'Thu Duc', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (146, 'CUSTOMER', 'Chau Minh Phong', 'cust137@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000137', 'Vung Tau', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (147, 'CUSTOMER', 'Ha Minh Quyen', 'cust138@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000138', 'Nha Trang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (148, 'CUSTOMER', 'Trieu Minh An', 'cust139@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000139', 'Hue', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (149, 'CUSTOMER', 'Dang Minh Binh', 'cust140@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000140', 'Da Lat', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (150, 'CUSTOMER', 'Nguyen Anh Dung', 'cust141@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000141', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (151, 'CUSTOMER', 'Tran Anh Em', 'cust142@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000142', 'Ha Noi', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (152, 'CUSTOMER', 'Le Anh Phuong', 'cust143@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000143', 'Da Nang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (153, 'CUSTOMER', 'Pham Anh Giang', 'cust144@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000144', 'Can Tho', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (154, 'CUSTOMER', 'Hoang Anh Khang', 'cust145@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000145', 'Bien Hoa', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (155, 'CUSTOMER', 'Vu Anh Lan', 'cust146@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000146', 'Thu Duc', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (156, 'CUSTOMER', 'Dang Anh Long', 'cust147@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000147', 'Vung Tau', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (157, 'CUSTOMER', 'Bui Anh Nam', 'cust148@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000148', 'Nha Trang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (158, 'CUSTOMER', 'Do Anh Oanh', 'cust149@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000149', 'Hue', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (159, 'CUSTOMER', 'Ngo Anh Phat', 'cust150@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000150', 'Da Lat', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (160, 'CUSTOMER', 'Duong Anh Quan', 'cust151@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000151', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (161, 'CUSTOMER', 'Ly Anh Sang', 'cust152@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000152', 'Ha Noi', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (162, 'CUSTOMER', 'Dinh Anh Tam', 'cust153@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000153', 'Da Nang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (163, 'CUSTOMER', 'Ta Anh Uyen', 'cust154@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000154', 'Can Tho', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (164, 'CUSTOMER', 'Vo Anh Vinh', 'cust155@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000155', 'Bien Hoa', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (165, 'CUSTOMER', 'Phan Anh Yen', 'cust156@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000156', 'Thu Duc', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (166, 'CUSTOMER', 'Cao Anh Bao', 'cust157@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000157', 'Vung Tau', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (167, 'CUSTOMER', 'Mai Anh Chi', 'cust158@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000158', 'Nha Trang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (168, 'CUSTOMER', 'Trinh Anh Dat', 'cust159@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000159', 'Hue', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (169, 'CUSTOMER', 'Kieu Anh Ha', 'cust160@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000160', 'Da Lat', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (170, 'CUSTOMER', 'Luong Anh Hung', 'cust161@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000161', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (171, 'CUSTOMER', 'Ninh Anh Khanh', 'cust162@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000162', 'Ha Noi', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (172, 'CUSTOMER', 'Ong Anh Linh', 'cust163@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000163', 'Da Nang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (173, 'CUSTOMER', 'Phi Anh My', 'cust164@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000164', 'Can Tho', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (174, 'CUSTOMER', 'Quach Anh Nga', 'cust165@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000165', 'Bien Hoa', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (175, 'CUSTOMER', 'To Anh Phong', 'cust166@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000166', 'Thu Duc', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (176, 'CUSTOMER', 'Chau Anh Quyen', 'cust167@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000167', 'Vung Tau', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (177, 'CUSTOMER', 'Ha Anh An', 'cust168@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000168', 'Nha Trang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (178, 'CUSTOMER', 'Trieu Anh Binh', 'cust169@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000169', 'Hue', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (179, 'CUSTOMER', 'Dang Anh Cuong', 'cust170@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000170', 'Da Lat', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (180, 'CUSTOMER', 'Nguyen Duc Em', 'cust171@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000171', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (181, 'CUSTOMER', 'Tran Duc Phuong', 'cust172@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000172', 'Ha Noi', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (182, 'CUSTOMER', 'Le Duc Giang', 'cust173@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000173', 'Da Nang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (183, 'CUSTOMER', 'Pham Duc Khang', 'cust174@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000174', 'Can Tho', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (184, 'CUSTOMER', 'Hoang Duc Lan', 'cust175@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000175', 'Bien Hoa', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (185, 'CUSTOMER', 'Vu Duc Long', 'cust176@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000176', 'Thu Duc', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (186, 'CUSTOMER', 'Dang Duc Nam', 'cust177@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000177', 'Vung Tau', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (187, 'CUSTOMER', 'Bui Duc Oanh', 'cust178@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000178', 'Nha Trang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (188, 'CUSTOMER', 'Do Duc Phat', 'cust179@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000179', 'Hue', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (189, 'CUSTOMER', 'Ngo Duc Quan', 'cust180@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000180', 'Da Lat', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (190, 'CUSTOMER', 'Duong Duc Sang', 'cust181@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000181', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (191, 'CUSTOMER', 'Ly Duc Tam', 'cust182@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000182', 'Ha Noi', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (192, 'CUSTOMER', 'Dinh Duc Uyen', 'cust183@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000183', 'Da Nang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (193, 'CUSTOMER', 'Ta Duc Vinh', 'cust184@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000184', 'Can Tho', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (194, 'CUSTOMER', 'Vo Duc Yen', 'cust185@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000185', 'Bien Hoa', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (195, 'CUSTOMER', 'Phan Duc Bao', 'cust186@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000186', 'Thu Duc', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (196, 'CUSTOMER', 'Cao Duc Chi', 'cust187@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000187', 'Vung Tau', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (197, 'CUSTOMER', 'Mai Duc Dat', 'cust188@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000188', 'Nha Trang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (198, 'CUSTOMER', 'Trinh Duc Ha', 'cust189@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000189', 'Hue', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (199, 'CUSTOMER', 'Kieu Duc Hung', 'cust190@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000190', 'Da Lat', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (200, 'CUSTOMER', 'Luong Duc Khanh', 'cust191@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000191', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (201, 'CUSTOMER', 'Ninh Duc Linh', 'cust192@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000192', 'Ha Noi', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (202, 'CUSTOMER', 'Ong Duc My', 'cust193@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000193', 'Da Nang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (203, 'CUSTOMER', 'Phi Duc Nga', 'cust194@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000194', 'Can Tho', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (204, 'CUSTOMER', 'Quach Duc Phong', 'cust195@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000195', 'Bien Hoa', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (205, 'CUSTOMER', 'To Duc Quyen', 'cust196@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000196', 'Thu Duc', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (206, 'CUSTOMER', 'Chau Duc An', 'cust197@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000197', 'Vung Tau', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (207, 'CUSTOMER', 'Ha Duc Binh', 'cust198@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000198', 'Nha Trang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (208, 'CUSTOMER', 'Trieu Duc Cuong', 'cust199@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000199', 'Hue', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (209, 'CUSTOMER', 'Dang Duc Dung', 'cust200@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000200', 'Da Lat', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (210, 'CUSTOMER', 'Nguyen Thanh Phuong', 'cust201@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000201', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (211, 'CUSTOMER', 'Tran Thanh Giang', 'cust202@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000202', 'Ha Noi', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (212, 'CUSTOMER', 'Le Thanh Khang', 'cust203@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000203', 'Da Nang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (213, 'CUSTOMER', 'Pham Thanh Lan', 'cust204@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000204', 'Can Tho', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (214, 'CUSTOMER', 'Hoang Thanh Long', 'cust205@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000205', 'Bien Hoa', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (215, 'CUSTOMER', 'Vu Thanh Nam', 'cust206@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000206', 'Thu Duc', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (216, 'CUSTOMER', 'Dang Thanh Oanh', 'cust207@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000207', 'Vung Tau', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (217, 'CUSTOMER', 'Bui Thanh Phat', 'cust208@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000208', 'Nha Trang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (218, 'CUSTOMER', 'Do Thanh Quan', 'cust209@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000209', 'Hue', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (219, 'CUSTOMER', 'Ngo Thanh Sang', 'cust210@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000210', 'Da Lat', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (220, 'CUSTOMER', 'Duong Thanh Tam', 'cust211@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000211', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (221, 'CUSTOMER', 'Ly Thanh Uyen', 'cust212@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000212', 'Ha Noi', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (222, 'CUSTOMER', 'Dinh Thanh Vinh', 'cust213@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000213', 'Da Nang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (223, 'CUSTOMER', 'Ta Thanh Yen', 'cust214@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000214', 'Can Tho', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (224, 'CUSTOMER', 'Vo Thanh Bao', 'cust215@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000215', 'Bien Hoa', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (225, 'CUSTOMER', 'Phan Thanh Chi', 'cust216@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000216', 'Thu Duc', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (226, 'CUSTOMER', 'Cao Thanh Dat', 'cust217@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000217', 'Vung Tau', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (227, 'CUSTOMER', 'Mai Thanh Ha', 'cust218@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000218', 'Nha Trang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (228, 'CUSTOMER', 'Trinh Thanh Hung', 'cust219@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000219', 'Hue', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (229, 'CUSTOMER', 'Kieu Thanh Khanh', 'cust220@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000220', 'Da Lat', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (230, 'CUSTOMER', 'Luong Thanh Linh', 'cust221@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000221', 'Ho Chi Minh City', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (231, 'CUSTOMER', 'Ninh Thanh My', 'cust222@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000222', 'Ha Noi', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (232, 'CUSTOMER', 'Ong Thanh Nga', 'cust223@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000223', 'Da Nang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (233, 'CUSTOMER', 'Phi Thanh Phong', 'cust224@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000224', 'Can Tho', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (234, 'CUSTOMER', 'Quach Thanh Quyen', 'cust225@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000225', 'Bien Hoa', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (235, 'CUSTOMER', 'To Thanh An', 'cust226@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000226', 'Thu Duc', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (236, 'CUSTOMER', 'Chau Thanh Binh', 'cust227@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000227', 'Vung Tau', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (237, 'CUSTOMER', 'Ha Thanh Cuong', 'cust228@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000228', 'Nha Trang', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (238, 'CUSTOMER', 'Trieu Thanh Dung', 'cust229@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000229', 'Hue', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'ACTIVE', 0, NULL, LOCALTIMESTAMP(0)),
    (239, 'CUSTOMER', 'Dang Thanh Em', 'cust230@gmail.com', NULL, 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079090000230', 'Da Lat', NULL, NULL, NULL, TRUE, LOCALTIMESTAMP(0), 'LOCKED', 5, LOCALTIMESTAMP(0) + INTERVAL '10 minutes', LOCALTIMESTAMP(0));

-- =====================================================================
-- 2. System Configuration (14 keys: 9 core + 5 image upload policy keys)
-- =====================================================================
INSERT INTO system_config (config_key, config_value) VALUES
    ('RATE_LIMIT_IP_MAX', '60'),
    ('RATE_LIMIT_CUSTOMER_MAX', '20'),
    ('LOGIN_MAX_FAILED_ATTEMPTS', '5'),
    ('LOGIN_LOCKOUT_MINUTES', '10'),
    ('RATE_LIMIT_LOGIN_IP_MAX', '10'),
    ('RATE_LIMIT_LOGIN_IP_WINDOW_SECONDS', '60'),
    ('FEEDBACK_ATTACHMENT_MAX_SIZE_MB', '10'),
    ('FEEDBACK_ATTACHMENT_MAX_COUNT', '5'),
    ('PUBLIC_SITE_BASE_URL', 'http://localhost:5173'),
    ('PARKING_IMAGE_MAX_SIZE_MB', '5'),
    ('PROFILE_IMAGE_MAX_SIZE_MB', '5'),
    ('PARKING_IMAGE_ALLOWED_TYPES', '.jpg,.jpeg,.png,.webp'),
    ('PROFILE_IMAGE_ALLOWED_TYPES', '.jpg,.jpeg,.png,.webp'),
    ('PARKING_IMAGE_MAX_COUNT', '5');

-- =====================================================================
-- 3. Vehicle Types (7 standard lookup types)
-- =====================================================================
INSERT INTO vehicle_type (vehicle_type_id, code, display_name, icon_name, sort_order, is_active) VALUES
    (1, 'MOTORBIKE',     'Motorbike / Scooter', 'bi-bicycle',               1, TRUE),
    (2, 'BICYCLE',       'Bicycle',             'bi-bicycle',               2, TRUE),
    (3, 'CAR_4_SEAT',    '4-Seat Car / Sedan',  'bi-car-front-fill',        3, TRUE),
    (4, 'CAR_7_SEAT',    '7-Seat Car / SUV',    'bi-car-front',             4, TRUE),
    (5, 'ELECTRIC_BIKE', 'Electric Bike',       'bi-lightning-charge-fill', 5, TRUE),
    (6, 'ELECTRIC_CAR',  'Electric Car (EV)',   'bi-ev-front-fill',         6, TRUE),
    (7, 'VAN_TRUCK',     'Van / Light Truck',   'bi-truck',                 7, TRUE);

-- =====================================================================
-- 4. Parking Plots (11 HCMC plots across all statuses & visibility cases)
-- =====================================================================
INSERT INTO parking_plot (
    plot_id, owner_account_id, name, address_line, ward_district, city,
    latitude, longitude, total_capacity, operating_hours, is_open_24h,
    contact_phone, additional_info, status, moderation_note, moderated_by_account_id, published_at
) VALUES
    (1, 5, 'Ben Thanh Underground Parking',      '45 Le Loi Boulevard',           'Ben Nghe, District 1',        'Ho Chi Minh City', 10.772540, 106.698020, 220, '24/7',                TRUE,  '0901112233', 'Enter via Pasteur ramp. 2.1m max clearance. VietQR accepted at exit.',               'PUBLISHED', NULL, NULL, LOCALTIMESTAMP(0) - INTERVAL '14 days'),
    (2, 5, 'Nguyen Hue Walking Street Garage',   '18 Ton That Thiep',             'Ben Nghe, District 1',        'Ho Chi Minh City', 10.774120, 106.703410, 150, '06:00 - 23:30 Daily', FALSE, '0901112233', 'Motorbike & bicycle zone on B1; 4-seat cars on B2. Free helmet check.',              'PUBLISHED', NULL, NULL, LOCALTIMESTAMP(0) - INTERVAL '12 days'),
    (3, 6, 'Saigon Hi-Tech Safe Parking',        '120 D1 Street, High-Tech Park', 'Tang Nhon Phu, Thu Duc City', 'Ho Chi Minh City', 10.841250, 106.809920, 180, '24/7',                TRUE,  '0902223344', 'Gate B next to pharmacy. Dedicated EV fast-charging bays & 24/7 CCTV.',              'PUBLISHED', NULL, NULL, LOCALTIMESTAMP(0) - INTERVAL '10 days'),
    (4, 6, 'Landmark 81 Riverside Lot',          '208 Nguyen Huu Canh',           'Ward 22, Binh Thanh',         'Ho Chi Minh City', 10.794890, 106.721850, 300, '24/7',                TRUE,  '0902223344', 'Basement B2/B3. Direct elevator access to park & mall. Daily cap applies.',          'PUBLISHED', NULL, NULL, LOCALTIMESTAMP(0) - INTERVAL '8 days'),
    (5, 7, 'Crescent Mall South Garage',         '101 Ton Dat Tien',              'Tan Phu, District 7',         'Ho Chi Minh City', 10.728950, 106.718620, 260, '07:00 - 22:30 Daily', FALSE, '0903334455', 'Free bicycle parking. Wide SUV & van lanes on Ground Floor.',                        'PUBLISHED', NULL, NULL, LOCALTIMESTAMP(0) - INTERVAL '6 days'),
    (6, 7, 'Tan Son Nhat Airport Overnight Hub', '60 Truong Son Street',          'Ward 2, Tan Binh',            'Ho Chi Minh City', 10.813420, 106.664180, 140, '24/7',                TRUE,  '0903334455', '3-minute walk to Domestic Terminal. Flat daily rate for multi-day travelers.',       'PUBLISHED', NULL, NULL, LOCALTIMESTAMP(0) - INTERVAL '4 days'),
    (7, 5, 'Turtle Lake Draft Lot',              '12 Pham Ngoc Thach',            'Vo Thi Sau, District 3',      'Ho Chi Minh City', 10.782710, 106.695930,  90, '06:00 - 22:00 Daily', FALSE, '0901112233', 'Draft listing awaiting final fee confirmation.',                                     'DRAFT',     NULL, NULL, NULL),
    (8, 6, 'Thao Dien Weekend Lot (Paused)',     '25 Xuan Thuy',                  'Thao Dien, Thu Duc City',     'Ho Chi Minh City', 10.803540, 106.733610,  75, '07:00 - 23:00 Daily', FALSE, '0902223344', 'Temporarily paused for roof maintenance.',                                           'PAUSED',    NULL, NULL, LOCALTIMESTAMP(0) - INTERVAL '20 days'),
    (9, 7, 'District 5 Market Annex Lot',        '150 Hung Vuong',                'Ward 9, District 5',          'Ho Chi Minh City', 10.757920, 106.668450,  60, '05:30 - 21:30 Daily', FALSE, '0903334455', 'Near An Dong Market.',                                                               'SUSPENDED', 'Suspended pending fire-safety clearance verification.', 1, LOCALTIMESTAMP(0) - INTERVAL '25 days'),
    (10, 5,'Old Wharf Archived Lot',             '5 Ton Duc Thang',               'Ben Nghe, District 1',        'Ho Chi Minh City', 10.779850, 106.706190,  50, '06:00 - 20:00 Daily', FALSE, '0901112233', 'Decommissioned lot.',                                                                'ARCHIVED',  NULL, NULL, LOCALTIMESTAMP(0) - INTERVAL '60 days'),
    (11, 9,'Cong Hoa Inactive-Owner Lot',        '12 Cong Hoa Street',            'Ward 4, Tan Binh',            'Ho Chi Minh City', 10.801210, 106.652840,  80, '06:00 - 22:00 Daily', FALSE, '0904445566', 'Hidden from /map because owner_account_id = 9 has status = INACTIVE.',               'PUBLISHED', NULL, NULL, LOCALTIMESTAMP(0) - INTERVAL '30 days');

-- =====================================================================
-- 5. Vehicle Fees per Plot (22 rules covering HOURLY, FLAT_PER_ENTRY, DAILY, FREE)
-- =====================================================================
INSERT INTO parking_plot_vehicle_fee (
    plot_id, vehicle_type_id, capacity, pricing_model, base_fee, extra_hour_fee,
    daily_max_fee, overnight_fee, monthly_fee, currency, fee_note
) VALUES
    (1, 1, 140, 'FLAT_PER_ENTRY',   5000,   NULL,    NULL,  15000,  150000, 'VND', '5,000 VND daytime entry; 15,000 VND overnight'),
    (1, 3,  60, 'HOURLY',          25000,  20000,  180000,   NULL, 2200000, 'VND', 'First hour 25k, extra 20k/h, capped at 180k/day'),
    (1, 4,  20, 'HOURLY',          30000,  25000,  220000,   NULL, 2600000, 'VND', 'SUV / 7-seat basement bay'),
    (2, 1, 110, 'FLAT_PER_ENTRY',   6000,   NULL,    NULL,  20000,  180000, 'VND', 'Central District 1 motorbike rate'),
    (2, 2,  20, 'FREE',                0,   NULL,    NULL,   NULL,    NULL, 'VND', 'Complimentary bicycle rack'),
    (2, 3,  20, 'HOURLY',          30000,  25000,  200000,   NULL,    NULL, 'VND', 'Short-term sedan parking'),
    (3, 1,  90, 'FLAT_PER_ENTRY',   5000,   NULL,    NULL,  15000,  120000, 'VND', 'Flat 5,000 VND per daytime entry'),
    (3, 3,  50, 'HOURLY',          20000,  15000,  150000,   NULL, 1500000, 'VND', 'First hour 20k; 15k each additional hour'),
    (3, 5,  20, 'FLAT_PER_ENTRY',   5000,   NULL,    NULL,  15000,  120000, 'VND', 'Electric bike charging outlet available'),
    (3, 6,  20, 'HOURLY',          25000,  20000,  180000,   NULL, 1800000, 'VND', 'Includes EV bay access (charging billed separately)'),
    (4, 1, 160, 'FLAT_PER_ENTRY',   5000,   NULL,    NULL,  15000,  150000, 'VND', 'Basement B2 motorbike zone'),
    (4, 3, 100, 'HOURLY',          20000,  15000,  160000,   NULL, 1900000, 'VND', 'Mall & riverside visitors'),
    (4, 6,  40, 'HOURLY',          20000,  15000,  160000,   NULL, 1900000, 'VND', 'EV charging stations on B3'),
    (5, 2,  40, 'FREE',                0,   NULL,    NULL,   NULL,    NULL, 'VND', 'Free bicycle parking near South Gate'),
    (5, 3, 120, 'HOURLY',          15000,  10000,  120000,   NULL, 1400000, 'VND', '4-seat sedan rate'),
    (5, 4,  70, 'HOURLY',          20000,  15000,  150000,   NULL, 1700000, 'VND', '7-seat SUV rate'),
    (5, 7,  30, 'DAILY',          120000,   NULL,    NULL,   NULL, 2500000, 'VND', 'Ground floor van / light truck bay'),
    (6, 3,  90, 'DAILY',          100000,   NULL,    NULL,   NULL, 2000000, 'VND', 'Flat 100,000 VND per 24h day for airport trips'),
    (6, 4,  50, 'DAILY',          130000,   NULL,    NULL,   NULL, 2400000, 'VND', 'Flat 130,000 VND per 24h day for SUVs'),
    (8, 1,  50, 'FLAT_PER_ENTRY',   5000,   NULL,    NULL,   NULL,    NULL, 'VND', 'Paused lot motorbike rate'),
    (9, 1,  60, 'FLAT_PER_ENTRY',   5000,   NULL,    NULL,   NULL,    NULL, 'VND', 'Suspended lot motorbike rate'),
    (11, 1, 80, 'FLAT_PER_ENTRY',   5000,   NULL,    NULL,   NULL,    NULL, 'VND', 'Inactive-owner visibility test rate');

-- =====================================================================
-- 6. Plot Amenities (all 8 amenity codes covered)
-- =====================================================================
INSERT INTO parking_plot_amenity (plot_id, amenity_code) VALUES
    (1, 'COVERED'), (1, 'CCTV'), (1, 'SECURITY_24_7'), (1, 'LIGHTING'), (1, 'CASHLESS_PAYMENT'),
    (2, 'COVERED'), (2, 'CCTV'), (2, 'LIGHTING'), (2, 'CASHLESS_PAYMENT'),
    (3, 'COVERED'), (3, 'CCTV'), (3, 'SECURITY_24_7'), (3, 'EV_CHARGING'), (3, 'CASHLESS_PAYMENT'),
    (4, 'COVERED'), (4, 'CCTV'), (4, 'SECURITY_24_7'), (4, 'EV_CHARGING'), (4, 'WHEELCHAIR_ACCESS'), (4, 'CASHLESS_PAYMENT'),
    (5, 'COVERED'), (5, 'CCTV'), (5, 'LIGHTING'), (5, 'WHEELCHAIR_ACCESS'), (5, 'CAR_WASH'), (5, 'CASHLESS_PAYMENT'),
    (6, 'CCTV'), (6, 'SECURITY_24_7'), (6, 'LIGHTING'), (6, 'CAR_WASH'), (6, 'CASHLESS_PAYMENT');

-- =====================================================================
-- 7. Plot Photos (Sample cover photos in /storage/parking_image/{plotId}/cover.jpg)
-- =====================================================================
INSERT INTO parking_plot_photo (plot_id, file_name, file_path, file_type, file_size_bytes, is_cover, sort_order) VALUES
    (1, 'cover.jpg', '/storage/parking_image/1/cover.jpg', 'image/jpeg', 134, TRUE, 0),
    (2, 'cover.jpg', '/storage/parking_image/2/cover.jpg', 'image/jpeg', 134, TRUE, 0),
    (3, 'cover.jpg', '/storage/parking_image/3/cover.jpg', 'image/jpeg', 134, TRUE, 0),
    (4, 'cover.jpg', '/storage/parking_image/4/cover.jpg', 'image/jpeg', 134, TRUE, 0),
    (5, 'cover.jpg', '/storage/parking_image/5/cover.jpg', 'image/jpeg', 134, TRUE, 0),
    (6, 'cover.jpg', '/storage/parking_image/6/cover.jpg', 'image/jpeg', 134, TRUE, 0);

-- =====================================================================
-- 8. Support Cases (56 Authenticated Customer Feedback items; 0 guest rows)
-- =====================================================================
INSERT INTO support_case (case_id, case_category, account_id, case_type, content, priority, status, staff_note, handled_by_account_id, created_at, updated_at, resolved_at) VALUES
    ( 1, 'FEEDBACK',  10, 'Wrong Fee', 'Charged more than expected for my parking session.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', 1, (LOCALTIMESTAMP(0) - INTERVAL '5 hours'), (LOCALTIMESTAMP(0) - INTERVAL '5 hours'), NULL),
    ( 2, 'FEEDBACK',  11, 'Occupied Slot', 'Found another motorbike parked in my reserved slot.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', 1, (LOCALTIMESTAMP(0) - INTERVAL '10 hours'), (LOCALTIMESTAMP(0) - INTERVAL '10 hours'), (LOCALTIMESTAMP(0) - INTERVAL '10 hours')),
    ( 3, 'FEEDBACK',  12, 'Staff Conduct', 'Check-in was quick and the staff were very helpful.', 'HIGH', 'RESOLVED', 'Issue confirmed and resolved; customer notified via email.', 1, (LOCALTIMESTAMP(0) - INTERVAL '15 hours'), (LOCALTIMESTAMP(0) - INTERVAL '15 hours'), (LOCALTIMESTAMP(0) - INTERVAL '15 hours')),
    ( 4, 'FEEDBACK',  13, 'Facility Condition', 'The lighting near my zone is too dim at night.', 'CRITICAL', 'OPEN', NULL, NULL, (LOCALTIMESTAMP(0) - INTERVAL '20 hours'), (LOCALTIMESTAMP(0) - INTERVAL '20 hours'), NULL),
    ( 5, 'FEEDBACK',  14, 'Other', 'Please add more signs near the entrance.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', 1, (LOCALTIMESTAMP(0) - INTERVAL '25 hours'), (LOCALTIMESTAMP(0) - INTERVAL '25 hours'), NULL),
    ( 6, 'FEEDBACK',  15, 'Wrong Fee', 'The weekend rate was not clear before I confirmed the booking.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', 1, (LOCALTIMESTAMP(0) - INTERVAL '30 hours'), (LOCALTIMESTAMP(0) - INTERVAL '30 hours'), (LOCALTIMESTAMP(0) - INTERVAL '30 hours')),
    ( 7, 'FEEDBACK',  16, 'Occupied Slot', 'My assigned slot was already taken when I arrived.', 'HIGH', 'RESOLVED', 'Issue confirmed and resolved; customer notified via email.', 1, (LOCALTIMESTAMP(0) - INTERVAL '35 hours'), (LOCALTIMESTAMP(0) - INTERVAL '35 hours'), (LOCALTIMESTAMP(0) - INTERVAL '35 hours')),
    ( 8, 'FEEDBACK',  17, 'Staff Conduct', 'The check-in staff was helpful and courteous.', 'CRITICAL', 'OPEN', NULL, NULL, (LOCALTIMESTAMP(0) - INTERVAL '40 hours'), (LOCALTIMESTAMP(0) - INTERVAL '40 hours'), NULL),
    ( 9, 'FEEDBACK',  18, 'Facility Condition', 'Floor markings in my zone are faded and hard to see.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', 1, (LOCALTIMESTAMP(0) - INTERVAL '45 hours'), (LOCALTIMESTAMP(0) - INTERVAL '45 hours'), NULL),
    (10, 'FEEDBACK',  19, 'Other', 'The QR scanner needed several attempts to read my code.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', 1, (LOCALTIMESTAMP(0) - INTERVAL '50 hours'), (LOCALTIMESTAMP(0) - INTERVAL '50 hours'), (LOCALTIMESTAMP(0) - INTERVAL '50 hours')),
    (11, 'FEEDBACK',  20, 'Wrong Fee', 'I was billed for a full hour even though I parked under 20 minutes.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', 1, (LOCALTIMESTAMP(0) - INTERVAL '55 hours'), (LOCALTIMESTAMP(0) - INTERVAL '55 hours'), NULL),
    (12, 'FEEDBACK',  21, 'Occupied Slot', 'A car without a booking was parked in my slot.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', 1, (LOCALTIMESTAMP(0) - INTERVAL '60 hours'), (LOCALTIMESTAMP(0) - INTERVAL '60 hours'), (LOCALTIMESTAMP(0) - INTERVAL '60 hours')),
    (13, 'FEEDBACK',  22, 'Staff Conduct', 'Staff responded slowly at the payment counter.', 'HIGH', 'RESOLVED', 'Issue confirmed and resolved; customer notified via email.', 1, (LOCALTIMESTAMP(0) - INTERVAL '65 hours'), (LOCALTIMESTAMP(0) - INTERVAL '65 hours'), (LOCALTIMESTAMP(0) - INTERVAL '65 hours')),
    (14, 'FEEDBACK',  23, 'Facility Condition', 'Some ceiling lights on floor 3 are flickering.', 'CRITICAL', 'OPEN', NULL, NULL, (LOCALTIMESTAMP(0) - INTERVAL '70 hours'), (LOCALTIMESTAMP(0) - INTERVAL '70 hours'), NULL),
    (15, 'FEEDBACK',  24, 'Other', 'Please add more directional signs near the elevator.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', 1, (LOCALTIMESTAMP(0) - INTERVAL '75 hours'), (LOCALTIMESTAMP(0) - INTERVAL '75 hours'), NULL),
    (16, 'FEEDBACK',  25, 'Wrong Fee', 'The overnight surcharge seems higher than the advertised price.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', 1, (LOCALTIMESTAMP(0) - INTERVAL '80 hours'), (LOCALTIMESTAMP(0) - INTERVAL '80 hours'), (LOCALTIMESTAMP(0) - INTERVAL '80 hours')),
    (17, 'FEEDBACK',  26, 'Occupied Slot', 'Slot was double-booked and I had to wait for a free one.', 'HIGH', 'RESOLVED', 'Issue confirmed and resolved; customer notified via email.', 1, (LOCALTIMESTAMP(0) - INTERVAL '85 hours'), (LOCALTIMESTAMP(0) - INTERVAL '85 hours'), (LOCALTIMESTAMP(0) - INTERVAL '85 hours')),
    (18, 'FEEDBACK',  27, 'Staff Conduct', 'The gate staff greeted me politely and guided me well.', 'CRITICAL', 'OPEN', NULL, NULL, (LOCALTIMESTAMP(0) - INTERVAL '90 hours'), (LOCALTIMESTAMP(0) - INTERVAL '90 hours'), NULL),
    (19, 'FEEDBACK',  28, 'Facility Condition', 'The ramp surface is slippery when wet.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', 1, (LOCALTIMESTAMP(0) - INTERVAL '95 hours'), (LOCALTIMESTAMP(0) - INTERVAL '95 hours'), NULL),
    (20, 'FEEDBACK',  29, 'Other', 'Would like a monthly pass reminder email before expiry.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', 1, (LOCALTIMESTAMP(0) - INTERVAL '100 hours'), (LOCALTIMESTAMP(0) - INTERVAL '100 hours'), (LOCALTIMESTAMP(0) - INTERVAL '100 hours')),
    (21, 'FEEDBACK',  30, 'Gate Timing', 'Exit barrier took several seconds to open after scanning.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', 1, (LOCALTIMESTAMP(0) - INTERVAL '105 hours'), (LOCALTIMESTAMP(0) - INTERVAL '105 hours'), NULL),
    (22, 'FEEDBACK',  31, 'Occupied Slot', 'My reserved slot was occupied by an unknown vehicle.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', 1, (LOCALTIMESTAMP(0) - INTERVAL '110 hours'), (LOCALTIMESTAMP(0) - INTERVAL '110 hours'), (LOCALTIMESTAMP(0) - INTERVAL '110 hours')),
    (23, 'FEEDBACK',  32, 'Staff Conduct', 'Support answered my call promptly and resolved the issue.', 'HIGH', 'RESOLVED', 'Issue confirmed and resolved; customer notified via email.', 1, (LOCALTIMESTAMP(0) - INTERVAL '115 hours'), (LOCALTIMESTAMP(0) - INTERVAL '115 hours'), (LOCALTIMESTAMP(0) - INTERVAL '115 hours')),
    (24, 'FEEDBACK',  33, 'Facility Condition', 'The barrier at the exit was slow to lift.', 'CRITICAL', 'OPEN', NULL, NULL, (LOCALTIMESTAMP(0) - INTERVAL '120 hours'), (LOCALTIMESTAMP(0) - INTERVAL '120 hours'), NULL),
    (25, 'FEEDBACK',  34, 'Other', 'Please extend operating hours on public holidays.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', 1, (LOCALTIMESTAMP(0) - INTERVAL '125 hours'), (LOCALTIMESTAMP(0) - INTERVAL '125 hours'), NULL),
    (26, 'FEEDBACK',  35, 'Wrong Fee', 'The first hour price did not match the displayed rate board.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', 1, (LOCALTIMESTAMP(0) - INTERVAL '130 hours'), (LOCALTIMESTAMP(0) - INTERVAL '130 hours'), (LOCALTIMESTAMP(0) - INTERVAL '130 hours')),
    (27, 'FEEDBACK',  36, 'Occupied Slot', 'Another sedan was parked in my B1 slot.', 'HIGH', 'RESOLVED', 'Issue confirmed and resolved; customer notified via email.', 1, (LOCALTIMESTAMP(0) - INTERVAL '135 hours'), (LOCALTIMESTAMP(0) - INTERVAL '135 hours'), (LOCALTIMESTAMP(0) - INTERVAL '135 hours')),
    (28, 'FEEDBACK',  37, 'Staff Conduct', 'Staff member was rude when I asked about the overstay fee.', 'CRITICAL', 'OPEN', NULL, NULL, (LOCALTIMESTAMP(0) - INTERVAL '140 hours'), (LOCALTIMESTAMP(0) - INTERVAL '140 hours'), NULL),
    (29, 'FEEDBACK',  38, 'Facility Condition', 'CCTV coverage seems missing in zone A2.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', 1, (LOCALTIMESTAMP(0) - INTERVAL '145 hours'), (LOCALTIMESTAMP(0) - INTERVAL '145 hours'), NULL),
    (30, 'FEEDBACK',  39, 'Other', 'The mobile site is hard to use for rebooking.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', 1, (LOCALTIMESTAMP(0) - INTERVAL '150 hours'), (LOCALTIMESTAMP(0) - INTERVAL '150 hours'), (LOCALTIMESTAMP(0) - INTERVAL '150 hours')),
    (31, 'FEEDBACK',  40, 'Wrong Fee', 'I was charged the SUV rate for a sedan.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', 1, (LOCALTIMESTAMP(0) - INTERVAL '155 hours'), (LOCALTIMESTAMP(0) - INTERVAL '155 hours'), NULL),
    (32, 'FEEDBACK',  41, 'Occupied Slot', 'Walk-in vehicle occupied my pre-booked slot.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', 1, (LOCALTIMESTAMP(0) - INTERVAL '160 hours'), (LOCALTIMESTAMP(0) - INTERVAL '160 hours'), (LOCALTIMESTAMP(0) - INTERVAL '160 hours')),
    (33, 'FEEDBACK',  42, 'Staff Conduct', 'The security guard was very attentive and helpful.', 'HIGH', 'RESOLVED', 'Issue confirmed and resolved; customer notified via email.', 1, (LOCALTIMESTAMP(0) - INTERVAL '165 hours'), (LOCALTIMESTAMP(0) - INTERVAL '165 hours'), (LOCALTIMESTAMP(0) - INTERVAL '165 hours')),
    (34, 'FEEDBACK',  43, 'Facility Condition', 'Pothole near the level 2 ramp needs repair.', 'CRITICAL', 'OPEN', NULL, NULL, (LOCALTIMESTAMP(0) - INTERVAL '170 hours'), (LOCALTIMESTAMP(0) - INTERVAL '170 hours'), NULL),
    (35, 'FEEDBACK',  44, 'Other', 'Please add contactless payment at the exit gate.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', 1, (LOCALTIMESTAMP(0) - INTERVAL '175 hours'), (LOCALTIMESTAMP(0) - INTERVAL '175 hours'), NULL),
    (36, 'FEEDBACK',  45, 'Wrong Fee', 'Late fee charged even though I exited within the grace period.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', 1, (LOCALTIMESTAMP(0) - INTERVAL '180 hours'), (LOCALTIMESTAMP(0) - INTERVAL '180 hours'), (LOCALTIMESTAMP(0) - INTERVAL '180 hours')),
    (37, 'FEEDBACK',  46, 'Occupied Slot', 'Slot A1-020 had a motorbike already parked inside.', 'HIGH', 'RESOLVED', 'Issue confirmed and resolved; customer notified via email.', 1, (LOCALTIMESTAMP(0) - INTERVAL '185 hours'), (LOCALTIMESTAMP(0) - INTERVAL '185 hours'), (LOCALTIMESTAMP(0) - INTERVAL '185 hours')),
    (38, 'FEEDBACK',  47, 'Staff Conduct', 'Cashier processed my payment quickly and politely.', 'CRITICAL', 'OPEN', NULL, NULL, (LOCALTIMESTAMP(0) - INTERVAL '190 hours'), (LOCALTIMESTAMP(0) - INTERVAL '190 hours'), NULL),
    (39, 'FEEDBACK',  48, 'Facility Condition', 'Water leaking from the ceiling near zone B2.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', 1, (LOCALTIMESTAMP(0) - INTERVAL '195 hours'), (LOCALTIMESTAMP(0) - INTERVAL '195 hours'), NULL),
    (40, 'FEEDBACK',  49, 'Other', 'Need clearer instructions for first-time visitors.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', 1, (LOCALTIMESTAMP(0) - INTERVAL '200 hours'), (LOCALTIMESTAMP(0) - INTERVAL '200 hours'), (LOCALTIMESTAMP(0) - INTERVAL '200 hours')),
    (41, 'FEEDBACK',  50, 'Wrong Fee', 'The day cap did not apply as advertised.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', 1, (LOCALTIMESTAMP(0) - INTERVAL '205 hours'), (LOCALTIMESTAMP(0) - INTERVAL '205 hours'), NULL),
    (42, 'FEEDBACK',  51, 'Occupied Slot', 'Reserved slot was swapped without notice.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', 1, (LOCALTIMESTAMP(0) - INTERVAL '210 hours'), (LOCALTIMESTAMP(0) - INTERVAL '210 hours'), (LOCALTIMESTAMP(0) - INTERVAL '210 hours')),
    (43, 'FEEDBACK',  52, 'Staff Conduct', 'Staff explained the refund policy clearly.', 'HIGH', 'RESOLVED', 'Issue confirmed and resolved; customer notified via email.', 1, (LOCALTIMESTAMP(0) - INTERVAL '215 hours'), (LOCALTIMESTAMP(0) - INTERVAL '215 hours'), (LOCALTIMESTAMP(0) - INTERVAL '215 hours')),
    (44, 'FEEDBACK',  53, 'Facility Condition', 'Exit sign is broken and hard to read at night.', 'CRITICAL', 'OPEN', NULL, NULL, (LOCALTIMESTAMP(0) - INTERVAL '220 hours'), (LOCALTIMESTAMP(0) - INTERVAL '220 hours'), NULL),
    (45, 'FEEDBACK',  54, 'Other', 'Please add a feedback kiosk at the lobby.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', 1, (LOCALTIMESTAMP(0) - INTERVAL '225 hours'), (LOCALTIMESTAMP(0) - INTERVAL '225 hours'), NULL),
    (46, 'FEEDBACK',  55, 'Wrong Fee', 'Discount was not applied to my monthly pass renewal.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', 1, (LOCALTIMESTAMP(0) - INTERVAL '230 hours'), (LOCALTIMESTAMP(0) - INTERVAL '230 hours'), (LOCALTIMESTAMP(0) - INTERVAL '230 hours')),
    (47, 'FEEDBACK',  56, 'Occupied Slot', 'Found debris blocking my assigned slot.', 'HIGH', 'RESOLVED', 'Issue confirmed and resolved; customer notified via email.', 1, (LOCALTIMESTAMP(0) - INTERVAL '235 hours'), (LOCALTIMESTAMP(0) - INTERVAL '235 hours'), (LOCALTIMESTAMP(0) - INTERVAL '235 hours')),
    (48, 'FEEDBACK',  57, 'Staff Conduct', 'Receptionist was friendly and quick to assist.', 'CRITICAL', 'OPEN', NULL, NULL, (LOCALTIMESTAMP(0) - INTERVAL '240 hours'), (LOCALTIMESTAMP(0) - INTERVAL '240 hours'), NULL),
    (49, 'FEEDBACK',  58, 'Facility Condition', 'Parking sensor in zone C1 gave false readings.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', 1, (LOCALTIMESTAMP(0) - INTERVAL '245 hours'), (LOCALTIMESTAMP(0) - INTERVAL '245 hours'), NULL),
    (50, 'FEEDBACK',  59, 'Other', 'The booking confirmation email arrived late.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', 1, (LOCALTIMESTAMP(0) - INTERVAL '250 hours'), (LOCALTIMESTAMP(0) - INTERVAL '250 hours'), (LOCALTIMESTAMP(0) - INTERVAL '250 hours')),
    (51, 'FEEDBACK',  10, 'Wrong Fee', 'My invoice shows an extra service charge I did not use.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', 1, (LOCALTIMESTAMP(0) - INTERVAL '255 hours'), (LOCALTIMESTAMP(0) - INTERVAL '255 hours'), NULL),
    (52, 'FEEDBACK',  11, 'Occupied Slot', 'Slot occupied at check-in and I had to find another.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', 1, (LOCALTIMESTAMP(0) - INTERVAL '260 hours'), (LOCALTIMESTAMP(0) - INTERVAL '260 hours'), (LOCALTIMESTAMP(0) - INTERVAL '260 hours')),
    (53, 'FEEDBACK',  12, 'Staff Conduct', 'Support staff followed up by phone after my complaint.', 'HIGH', 'RESOLVED', 'Issue confirmed and resolved; customer notified via email.', 1, (LOCALTIMESTAMP(0) - INTERVAL '265 hours'), (LOCALTIMESTAMP(0) - INTERVAL '265 hours'), (LOCALTIMESTAMP(0) - INTERVAL '265 hours')),
    (54, 'FEEDBACK',  13, 'Facility Condition', 'The floor is dusty and needs cleaning.', 'CRITICAL', 'OPEN', NULL, NULL, (LOCALTIMESTAMP(0) - INTERVAL '270 hours'), (LOCALTIMESTAMP(0) - INTERVAL '270 hours'), NULL),
    (55, 'FEEDBACK',  14, 'Other', 'Please add EV charging spots.', 'MEDIUM', 'IN_PROGRESS', 'Support team is reviewing this feedback.', 1, (LOCALTIMESTAMP(0) - INTERVAL '275 hours'), (LOCALTIMESTAMP(0) - INTERVAL '275 hours'), NULL),
    (56, 'FEEDBACK',  15, 'Wrong Fee', 'Charged the overnight rate before 22:00.', 'LOW', 'REJECTED', 'Reviewed and dismissed; not actionable.', 1, (LOCALTIMESTAMP(0) - INTERVAL '280 hours'), (LOCALTIMESTAMP(0) - INTERVAL '280 hours'), (LOCALTIMESTAMP(0) - INTERVAL '280 hours'));

-- =====================================================================
-- 9. Case Attachments (11 attachments linked to authenticated support cases)
-- =====================================================================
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
    (11, 55, 'receipt-2.jpg', '/uploads/feedback/55/receipt-2.jpg', 'image/jpeg', 233000, LOCALTIMESTAMP(0));

-- =====================================================================
-- 10. Blacklist Entries (Remapped to unified ADMIN account_id)
-- =====================================================================
INSERT INTO blacklist_entry
    (entry_type, status, subject_account_id, subject_name, subject_email, subject_plate, reason, evidence_url, reported_by_account_id, reviewed_by_account_id, reviewed_at)
VALUES
    ('MANUAL',   'ACTIVE',         NULL, 'Duong',           'tungduongcgz@icloud.com',   '60AA12345',  'Violation of parking regulations and repeated unauthorized overnight stays', NULL, 1, 1, LOCALTIMESTAMP(0)),
    ('REPORTED', 'PENDING_REVIEW', 15,   'Dang Thanh Nam',  'thanhnam@gmail.com',        '29A-987.65', 'Repeatedly parked across two vehicle spaces and ignored attendant warnings.', 'https://images.unsplash.com/photo-1590674899484-d5640e854abe?w=600', 2, NULL, NULL);

-- =====================================================================
-- 11. Operational Exceptions & Audit Logs
-- =====================================================================
INSERT INTO operational_exception
    (exception_category, exception_type, title, description, priority, status, staff_note, created_by_account_id, handled_by_account_id)
VALUES
    ('OTHER', 'SAFETY_REVIEW', 'District 5 Fire Clearance Inspection', 'Pending annual fire-safety documentation from District 5 Market Annex Lot.', 'HIGH', 'PENDING_REVIEW', 'Plot 9 suspended until clearance certificate is uploaded.', 1, 1);

INSERT INTO audit_log (account_id, action, target_type, target_id, detail, created_at) VALUES
    (1, 'SUSPEND_PARKING_PLOT', 'PARKING_PLOT', '9', 'Suspended District 5 Market Annex Lot pending fire-safety clearance verification.', LOCALTIMESTAMP(0) - INTERVAL '1 day'),
    (1, 'UPDATE_SYSTEM_CONFIG', 'SYSTEM_CONFIG', 'PARKING_IMAGE_MAX_COUNT', 'Configured parking plot image upload limit to 5 photos (max 5 MB each).', LOCALTIMESTAMP(0) - INTERVAL '2 days');

-- =====================================================================
-- 12. System Notifications (Role-wide broadcasts + targeted owner alert)
-- =====================================================================
INSERT INTO system_notification (event_type, title, body, target_role, account_id, entity_type, entity_id, is_read, created_at) VALUES
    ('SYSTEM_ANNOUNCEMENT', 'Platform Map Discovery Live',       'Explore verified parking plots across Ho Chi Minh City on the interactive map.', 'ALL',           NULL, NULL, NULL, FALSE, LOCALTIMESTAMP(0) - INTERVAL '2 hours'),
    ('SYSTEM_ANNOUNCEMENT', 'Customer Safety Reminder',          'Sign in to save your profile, estimate parking fees, and launch Google Maps directions.', 'CUSTOMER', NULL, NULL, NULL, FALSE, LOCALTIMESTAMP(0) - INTERVAL '3 hours'),
    ('SYSTEM_ANNOUNCEMENT', 'Owner Setup & Photo Policy Update', 'Owners can upload up to 5 high-resolution photos per parking plot in /storage/parking_image.', 'PARKING_OWNER', NULL, NULL, NULL, FALSE, LOCALTIMESTAMP(0) - INTERVAL '4 hours'),
    ('SYSTEM_ANNOUNCEMENT', 'Admin Moderation Queue Ready',      'Review newly published parking plots and customer feedback from the Admin Console.', 'ADMIN',        NULL, NULL, NULL, FALSE, LOCALTIMESTAMP(0) - INTERVAL '5 hours'),
    ('PLOT_MODERATED',      'Parking Plot Suspended',            'District 5 Market Annex Lot was suspended: Suspended pending fire-safety clearance verification.', 'USER', 7, 'PARKING_PLOT', 9, FALSE, LOCALTIMESTAMP(0) - INTERVAL '1 day');

-- =====================================================================
-- 13. Synchronize all identity sequences to current MAX(pk)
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
