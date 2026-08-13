    USE [MainParkingDB]
    GO
    SET QUOTED_IDENTIFIER ON;
    SET ANSI_NULLS ON;
    GO

    -- =====================================================================
    -- MainParkingDB Seed Data
    -- Generated seed data for development/testing purposes
    -- =====================================================================

    -- =====================================================================
    -- 0. AUTOMATIC RESET PER RUN
    -- =====================================================================
    EXEC sp_MSforeachtable "ALTER TABLE ? NOCHECK CONSTRAINT ALL";
    GO

    IF OBJECT_ID('dbo.Payment_status_history', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Payment_status_history; DBCC CHECKIDENT ('dbo.Payment_status_history', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Payment_status_override', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Payment_status_override; DBCC CHECKIDENT ('dbo.Payment_status_override', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Revenue_adjustment', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Revenue_adjustment; DBCC CHECKIDENT ('dbo.Revenue_adjustment', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Slot_hold', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Slot_hold; DBCC CHECKIDENT ('dbo.Slot_hold', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Audit_log', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Audit_log; DBCC CHECKIDENT ('dbo.Audit_log', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Refund_exception', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Refund_exception; DBCC CHECKIDENT ('dbo.Refund_exception', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Feedback', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Feedback; DBCC CHECKIDENT ('dbo.Feedback', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Payment', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Payment; DBCC CHECKIDENT ('dbo.Payment', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Damage_incident', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Damage_incident; DBCC CHECKIDENT ('dbo.Damage_incident', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Monthly_pass_renewal', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Monthly_pass_renewal; DBCC CHECKIDENT ('dbo.Monthly_pass_renewal', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Monthly_pass', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Monthly_pass; DBCC CHECKIDENT ('dbo.Monthly_pass', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Monthly_pass_plan', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Monthly_pass_plan; DBCC CHECKIDENT ('dbo.Monthly_pass_plan', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.QR_card_session', 'U') IS NOT NULL BEGIN DELETE FROM dbo.QR_card_session; DBCC CHECKIDENT ('dbo.QR_card_session', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.QR_card', 'U') IS NOT NULL
    BEGIN
        UPDATE dbo.QR_card SET active_ticket_id = NULL, status = 'AVAILABLE';
        DELETE FROM dbo.QR_card;
        DBCC CHECKIDENT ('dbo.QR_card', RESEED, 0);
    END
    GO
    IF OBJECT_ID('dbo.License_plate_ocr_log', 'U') IS NOT NULL
    BEGIN
        DELETE FROM dbo.License_plate_ocr_log;
        DBCC CHECKIDENT ('dbo.License_plate_ocr_log', RESEED, 0);
    END
    GO
    IF OBJECT_ID('dbo.Ticket', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Ticket; DBCC CHECKIDENT ('dbo.Ticket', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Parking_log', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Parking_log; DBCC CHECKIDENT ('dbo.Parking_log', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Booking', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Booking; DBCC CHECKIDENT ('dbo.Booking', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Parking_slot', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Parking_slot; DBCC CHECKIDENT ('dbo.Parking_slot', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Parking_area', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Parking_area; DBCC CHECKIDENT ('dbo.Parking_area', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Floor', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Floor; DBCC CHECKIDENT ('dbo.Floor', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Building', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Building; DBCC CHECKIDENT ('dbo.Building', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Pricing_rules', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Pricing_rules; DBCC CHECKIDENT ('dbo.Pricing_rules', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Vehicle', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Vehicle; DBCC CHECKIDENT ('dbo.Vehicle', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Blacklist', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Blacklist; DBCC CHECKIDENT ('dbo.Blacklist', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Customer', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Customer; DBCC CHECKIDENT ('dbo.Customer', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Vehicle_type', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Vehicle_type; DBCC CHECKIDENT ('dbo.Vehicle_type', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Staff', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Staff; DBCC CHECKIDENT ('dbo.Staff', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Payment_method', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Payment_method; DBCC CHECKIDENT ('dbo.Payment_method', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.SystemConfig', 'U') IS NOT NULL BEGIN DELETE FROM dbo.SystemConfig; END
    GO

    EXEC sp_MSforeachtable "ALTER TABLE ? WITH CHECK CHECK CONSTRAINT ALL";
    GO

    -- =====================================================================
    -- 1. Staff
    -- =====================================================================
    SET IDENTITY_INSERT [dbo].[Staff] ON
    INSERT INTO [dbo].[Staff] ([staff_id],[name],[phone],[email],[role],[create_at],[status],[password]) VALUES (1, N'Nguyen Van An', '0995822412', 'baondq47@gmail.com', 'admin', '2025-01-12 08:00:00', 'active', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=')
    INSERT INTO [dbo].[Staff] ([staff_id],[name],[phone],[email],[role],[create_at],[status],[password]) VALUES (2, N'Tran Thi Binh', '0924942603', 'tranthib@email.com', 'Manager', '2025-01-19 08:00:00', 'active', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=')
    INSERT INTO [dbo].[Staff] ([staff_id],[name],[phone],[email],[role],[create_at],[status],[password]) VALUES (3, N'Le Van Cuong', '0913356886', 'levanc@email.com', 'Staff', '2025-01-26 08:00:00', 'active', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=')
    INSERT INTO [dbo].[Staff] ([staff_id],[name],[phone],[email],[role],[create_at],[status],[password]) VALUES (4, N'Pham Thi Dung', '0946913810', 'phamthid@email.com', 'Manager', '2025-02-02 08:00:00', 'active', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=')
    INSERT INTO [dbo].[Staff] ([staff_id],[name],[phone],[email],[role],[create_at],[status],[password]) VALUES (5, N'Hoang Van Em', '0942868828', 'hoangvane@email.com', 'Staff', '2025-02-09 08:00:00', 'active', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=')
    INSERT INTO [dbo].[Staff] ([staff_id],[name],[phone],[email],[role],[create_at],[status],[password]) VALUES (6, N'Do Thi Phuong', '0912345678', 'dothif@email.com', 'Staff', '2025-03-01 08:00:00', 'active', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=')
    INSERT INTO [dbo].[Staff] ([staff_id],[name],[phone],[email],[role],[create_at],[status],[password]) VALUES (7, N'Bui Van Giang', '0987654321', 'buivang@email.com', 'Staff', '2025-04-15 08:00:00', 'active', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=')
    INSERT INTO [dbo].[Staff] ([staff_id],[name],[phone],[email],[role],[create_at],[status],[password]) VALUES (8, N'Pham An Khang', '0900000002', 'phamankhangcm@gmail.com', 'admin', '2026-07-14 10:07:35.320', 'active', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=')
    INSERT INTO [dbo].[Staff] ([staff_id],[name],[phone],[email],[role],[create_at],[status],[password]) VALUES (9, N'Bao Nguyen', '0900000003', 'quocbaophulong@gmail.com', 'admin', '2026-07-14 10:09:20.453', 'active', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=')
    INSERT INTO [dbo].[Staff] ([staff_id],[name],[phone],[email],[role],[create_at],[status],[password]) VALUES (10, N'Pham Tung Duong', '0900000004', 'dphamtung123@gmail.com', 'admin', '2026-07-16 07:00:00.425', 'active', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=')
    SET IDENTITY_INSERT [dbo].[Staff] OFF
    GO

    -- =====================================================================
    -- 1a. Fixed QR cards for walk-in customers
    -- =====================================================================
    IF OBJECT_ID('dbo.QR_card', 'U') IS NOT NULL
    BEGIN
        INSERT INTO dbo.QR_card (card_code, qr_token, status) VALUES
        ('WALKIN-001', 'walkin-card-001-fixed-token-2026', 'AVAILABLE'),
        ('WALKIN-002', 'walkin-card-002-fixed-token-2026', 'AVAILABLE'),
        ('WALKIN-003', 'walkin-card-003-fixed-token-2026', 'AVAILABLE'),
        ('WALKIN-004', 'walkin-card-004-fixed-token-2026', 'AVAILABLE'),
        ('WALKIN-005', 'walkin-card-005-fixed-token-2026', 'AVAILABLE');
    END
    GO

    -- =====================================================================
    -- 2. SystemConfig
    -- =====================================================================
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('CAPACITY_THRESHOLD', '80');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('CURRENCY_SYMBOL', 'VND');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('GRACE_PERIOD_MINUTES', '30');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('BILLING_ROUNDING_MINUTES', '60');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('FREE_CANCELLATION_MINUTES', '60');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('MAX_OVERDUE_DAYS', '7');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('MAX_OVERNIGHT_CHARGE', '100000');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('MAINTENANCE_MODE', 'FALSE');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('MAX_ACTIVE_BOOKINGS_PER_USER', '5');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('NO_SHOW_LIMIT', '3');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('NO_SHOW_WINDOW_DAYS', '30');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('CAPTCHA_ENABLED', 'true');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('RATE_LIMIT_IP_MAX', '60');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('RATE_LIMIT_CUSTOMER_MAX', '20');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('LOGIN_MAX_FAILED_ATTEMPTS', '5');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('LOGIN_LOCKOUT_MINUTES', '10');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('RATE_LIMIT_LOGIN_IP_MAX', '10');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('RATE_LIMIT_LOGIN_IP_WINDOW_SECONDS', '60');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('VNPAY_REAL_SANDBOX_ENABLED', 'FALSE');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('FEEDBACK_ATTACHMENT_MAX_SIZE_MB', '10');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('FEEDBACK_ATTACHMENT_MAX_COUNT', '5');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('BOOKING_LEAD_MINUTES', '15');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('BOOKING_UI_BUFFER_MINUTES', '5');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('BOOKING_TURNAROUND_BUFFER_MINUTES', '5');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('BOOKING_EARLY_ARRIVAL_MINUTES', '15');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('AUTO_PICK_SLOT_COUNT', '5');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('QR_TOKEN_TTL_SECONDS', '60');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('GUEST_USE_LINK_TTL_MINUTES', '1440');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('PUBLIC_SITE_BASE_URL', 'http://localhost:5173');
    GO

    -- =====================================================================
    -- 3. Vehicle_type
    -- =====================================================================
    SET IDENTITY_INSERT [dbo].[Vehicle_type] ON
    INSERT INTO [dbo].[Vehicle_type] ([vehicle_type_id],[type_name],[price_per_hour],[price_per_day],[description]) VALUES (1, N'Motorbike', 4000.0, 20000.0, N'Standard two-wheel motorbike/scooter')
    INSERT INTO [dbo].[Vehicle_type] ([vehicle_type_id],[type_name],[price_per_hour],[price_per_day],[description]) VALUES (2, N'Sedan', 6000.0, 40000.0, N'Standard 4-seat or 5-seat sedan car')
    INSERT INTO [dbo].[Vehicle_type] ([vehicle_type_id],[type_name],[price_per_hour],[price_per_day],[description]) VALUES (3, N'SUV', 7000.0, 50000.0, N'SUV or large vehicle')
    SET IDENTITY_INSERT [dbo].[Vehicle_type] OFF
    GO

    -- =====================================================================
    -- 4. Pricing rules
    --    Active rules cover weekday daytime, weekday overnight, and weekends.
    --    Inactive rows are retained as realistic pricing history for the admin UI.
    -- =====================================================================
    SET IDENTITY_INSERT dbo.Pricing_rules ON;
    INSERT INTO dbo.Pricing_rules
        (rule_id, vehicle_type_id, start_time, end_time, day_type,
        first_hour_price, next_hour_price, max_daily_price, is_active,
        effective_from, effective_to)
    VALUES
        (1,  1, '06:00:00', '21:59:59.9999999', 'Weekday',  4000.00,  3000.00,  20000.00, 1, '2026-01-01', '2099-12-31'),
        (2,  1, '22:00:00', '05:59:59.9999999', 'Weekday',  5000.00,  4000.00,  25000.00, 1, '2026-01-01', '2099-12-31'),
        (3,  1, '00:00:00', '23:59:59.9999999', 'Weekend',  5000.00,  4000.00,  28000.00, 1, '2026-01-01', '2099-12-31'),
        (4,  2, '06:00:00', '21:59:59.9999999', 'Weekday',  6000.00,  5000.00,  40000.00, 1, '2026-01-01', '2099-12-31'),
        (5,  2, '22:00:00', '05:59:59.9999999', 'Weekday',  8000.00,  6500.00,  50000.00, 1, '2026-01-01', '2099-12-31'),
        (6,  2, '00:00:00', '23:59:59.9999999', 'Weekend',  7500.00,  6000.00,  48000.00, 1, '2026-01-01', '2099-12-31'),
        (7,  3, '06:00:00', '21:59:59.9999999', 'Weekday',  7000.00,  6000.00,  50000.00, 1, '2026-01-01', '2099-12-31'),
        (8,  3, '22:00:00', '05:59:59.9999999', 'Weekday',  9000.00,  7500.00,  62000.00, 1, '2026-01-01', '2099-12-31'),
        (9,  3, '00:00:00', '23:59:59.9999999', 'Weekend',  8500.00,  7000.00,  58000.00, 1, '2026-01-01', '2099-12-31'),
        (10, 1, '00:00:00', '23:59:59.9999999', 'All',      3000.00,  2500.00,  18000.00, 0, '2025-01-01', '2025-12-31'),
        (11, 2, '00:00:00', '23:59:59.9999999', 'All',      5000.00,  4000.00,  35000.00, 0, '2025-01-01', '2025-12-31'),
        (12, 3, '00:00:00', '23:59:59.9999999', 'All',      6000.00,  5000.00,  45000.00, 0, '2025-01-01', '2025-12-31');
    SET IDENTITY_INSERT dbo.Pricing_rules OFF;
    GO

    -- =====================================================================
    -- 4.4. Building
    -- =====================================================================
    SET IDENTITY_INSERT [dbo].[Building] ON;
    INSERT INTO [dbo].[Building] ([building_id],[code],[name],[address],[status]) VALUES
    (1, 'B01', N'Main Parking Building', N'123 Central Boulevard, District 1, HCMC', 'ACTIVE');
    SET IDENTITY_INSERT [dbo].[Building] OFF;
    GO

    -- =====================================================================
    -- 4.5. Floor
    -- =====================================================================
    SET IDENTITY_INSERT [dbo].[Floor] ON;
    INSERT INTO [dbo].[Floor] ([floor_id],[building_id],[floor_code],[name],[description],[is_active]) VALUES
    (1, 1, N'FL-1', N'Ground Floor', N'Main entrance and motorbike parking', 1),
    (2, 1, N'FL-2', N'Second Floor', N'Sedan and compact car parking', 1),
    (3, 1, N'FL-3', N'Third Floor', N'SUV and heavy vehicle parking', 1);
    SET IDENTITY_INSERT [dbo].[Floor] OFF;
    GO

    -- =====================================================================
    -- 5. Parking_area
    -- =====================================================================
    SET IDENTITY_INSERT [dbo].[Parking_area] ON;
    INSERT INTO [dbo].[Parking_area] ([area_id],[area_code],[description],[vehicle_type_id],[floor_id],[is_active],[map_layout]) VALUES
    (1, 'A1', N'Area A1 - Motorbikes', 1, 1, 1, 'MOTORBIKE_COMPACT'),
    (2, 'A2', N'Area A2 - Motorbikes', 1, 1, 1, 'MOTORBIKE_COMPACT'),
    (3, 'B1', N'Area B1 - Sedans', 2, 2, 1, 'STANDARD_CAR'),
    (4, 'B2', N'Area B2 - Sedans', 2, 2, 1, 'STANDARD_CAR'),
    (5, 'C1', N'Area C1 - SUVs/Trucks', 3, 3, 1, 'LARGE_SUV_TRUCK');
    SET IDENTITY_INSERT [dbo].[Parking_area] OFF;
    GO


    -- =====================================================================
    -- 6. Parking_slot
    -- =====================================================================
    SET IDENTITY_INSERT [dbo].[Parking_slot] ON;
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (1, 1, 'A1-001', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (2, 1, 'A1-002', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (3, 1, 'A1-003', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (4, 1, 'A1-004', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (5, 1, 'A1-005', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (6, 1, 'A1-006', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (7, 1, 'A1-007', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (8, 1, 'A1-008', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (9, 1, 'A1-009', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (10, 1, 'A1-010', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (11, 1, 'A1-011', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (12, 1, 'A1-012', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (13, 1, 'A1-013', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (14, 1, 'A1-014', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (15, 1, 'A1-015', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (16, 1, 'A1-016', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (17, 1, 'A1-017', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (18, 1, 'A1-018', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (19, 1, 'A1-019', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (20, 1, 'A1-020', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (21, 1, 'A1-021', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (22, 1, 'A1-022', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (23, 1, 'A1-023', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (24, 1, 'A1-024', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (25, 1, 'A1-025', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (26, 1, 'A1-026', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (27, 1, 'A1-027', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (28, 1, 'A1-028', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (29, 1, 'A1-029', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (30, 1, 'A1-030', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (31, 1, 'A1-031', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (32, 1, 'A1-032', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (33, 1, 'A1-033', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (34, 1, 'A1-034', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (35, 1, 'A1-035', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (36, 1, 'A1-036', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (37, 1, 'A1-037', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (38, 1, 'A1-038', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (39, 1, 'A1-039', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (40, 1, 'A1-040', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (41, 1, 'A1-041', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (42, 1, 'A1-042', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (43, 1, 'A1-043', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (44, 1, 'A1-044', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (45, 1, 'A1-045', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (46, 1, 'A1-046', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (47, 1, 'A1-047', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (48, 1, 'A1-048', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (49, 1, 'A1-049', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (50, 1, 'A1-050', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (51, 1, 'A1-051', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (52, 1, 'A1-052', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (53, 1, 'A1-053', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (54, 1, 'A1-054', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (55, 1, 'A1-055', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (56, 1, 'A1-056', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (57, 1, 'A1-057', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (58, 1, 'A1-058', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (59, 1, 'A1-059', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (60, 1, 'A1-060', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (61, 1, 'A1-061', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (62, 1, 'A1-062', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (63, 1, 'A1-063', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (64, 1, 'A1-064', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (65, 1, 'A1-065', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (66, 1, 'A1-066', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (67, 1, 'A1-067', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (68, 1, 'A1-068', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (69, 1, 'A1-069', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (70, 1, 'A1-070', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (71, 1, 'A1-071', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (72, 1, 'A1-072', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (73, 1, 'A1-073', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (74, 1, 'A1-074', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (75, 1, 'A1-075', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (76, 1, 'A1-076', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (77, 1, 'A1-077', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (78, 1, 'A1-078', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (79, 1, 'A1-079', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (80, 1, 'A1-080', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (81, 1, 'A1-081', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (82, 1, 'A1-082', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (83, 1, 'A1-083', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (84, 1, 'A1-084', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (85, 1, 'A1-085', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (86, 1, 'A1-086', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (87, 1, 'A1-087', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (88, 1, 'A1-088', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (89, 1, 'A1-089', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (90, 1, 'A1-090', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (91, 1, 'A1-091', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (92, 1, 'A1-092', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (93, 1, 'A1-093', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (94, 1, 'A1-094', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (95, 1, 'A1-095', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (96, 1, 'A1-096', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (97, 2, 'A2-001', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (98, 2, 'A2-002', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (99, 2, 'A2-003', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (100, 2, 'A2-004', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (101, 2, 'A2-005', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (102, 2, 'A2-006', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (103, 2, 'A2-007', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (104, 2, 'A2-008', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (105, 2, 'A2-009', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (106, 2, 'A2-010', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (107, 2, 'A2-011', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (108, 2, 'A2-012', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (109, 2, 'A2-013', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (110, 2, 'A2-014', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (111, 2, 'A2-015', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (112, 2, 'A2-016', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (113, 2, 'A2-017', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (114, 2, 'A2-018', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (115, 2, 'A2-019', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (116, 2, 'A2-020', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (117, 2, 'A2-021', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (118, 2, 'A2-022', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (119, 2, 'A2-023', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (120, 2, 'A2-024', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (121, 2, 'A2-025', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (122, 2, 'A2-026', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (123, 2, 'A2-027', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (124, 2, 'A2-028', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (125, 2, 'A2-029', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (126, 2, 'A2-030', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (127, 2, 'A2-031', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (128, 2, 'A2-032', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (129, 2, 'A2-033', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (130, 2, 'A2-034', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (131, 2, 'A2-035', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (132, 2, 'A2-036', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (133, 2, 'A2-037', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (134, 2, 'A2-038', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (135, 2, 'A2-039', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (136, 2, 'A2-040', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (137, 2, 'A2-041', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (138, 2, 'A2-042', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (139, 2, 'A2-043', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (140, 2, 'A2-044', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (141, 2, 'A2-045', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (142, 2, 'A2-046', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (143, 2, 'A2-047', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (144, 2, 'A2-048', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (145, 2, 'A2-049', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (146, 2, 'A2-050', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (147, 2, 'A2-051', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (148, 2, 'A2-052', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (149, 2, 'A2-053', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (150, 2, 'A2-054', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (151, 2, 'A2-055', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (152, 2, 'A2-056', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (153, 2, 'A2-057', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (154, 2, 'A2-058', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (155, 2, 'A2-059', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (156, 2, 'A2-060', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (157, 2, 'A2-061', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (158, 2, 'A2-062', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (159, 2, 'A2-063', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (160, 2, 'A2-064', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (161, 2, 'A2-065', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (162, 2, 'A2-066', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (163, 2, 'A2-067', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (164, 2, 'A2-068', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (165, 2, 'A2-069', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (166, 2, 'A2-070', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (167, 2, 'A2-071', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (168, 2, 'A2-072', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (169, 2, 'A2-073', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (170, 2, 'A2-074', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (171, 2, 'A2-075', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (172, 2, 'A2-076', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (173, 2, 'A2-077', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (174, 2, 'A2-078', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (175, 2, 'A2-079', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (176, 2, 'A2-080', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (177, 2, 'A2-081', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (178, 2, 'A2-082', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (179, 2, 'A2-083', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (180, 2, 'A2-084', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (181, 2, 'A2-085', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (182, 2, 'A2-086', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (183, 2, 'A2-087', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (184, 2, 'A2-088', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (185, 2, 'A2-089', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (186, 2, 'A2-090', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (187, 2, 'A2-091', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (188, 2, 'A2-092', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (189, 2, 'A2-093', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (190, 2, 'A2-094', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (191, 2, 'A2-095', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (192, 2, 'A2-096', 'Motorbike', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (193, 3, 'B1-001', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (194, 3, 'B1-002', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (195, 3, 'B1-003', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (196, 3, 'B1-004', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (197, 3, 'B1-005', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (198, 3, 'B1-006', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (199, 3, 'B1-007', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (200, 3, 'B1-008', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (201, 3, 'B1-009', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (202, 3, 'B1-010', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (203, 3, 'B1-011', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (204, 3, 'B1-012', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (205, 3, 'B1-013', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (206, 3, 'B1-014', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (207, 3, 'B1-015', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (208, 3, 'B1-016', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (209, 3, 'B1-017', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (210, 3, 'B1-018', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (211, 3, 'B1-019', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (212, 3, 'B1-020', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (213, 3, 'B1-021', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (214, 3, 'B1-022', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (215, 3, 'B1-023', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (216, 3, 'B1-024', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (217, 3, 'B1-025', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (218, 3, 'B1-026', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (219, 3, 'B1-027', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (220, 3, 'B1-028', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (221, 3, 'B1-029', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (222, 3, 'B1-030', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (223, 3, 'B1-031', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (224, 3, 'B1-032', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (225, 3, 'B1-033', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (226, 3, 'B1-034', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (227, 3, 'B1-035', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (228, 3, 'B1-036', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (229, 3, 'B1-037', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (230, 3, 'B1-038', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (231, 3, 'B1-039', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (232, 3, 'B1-040', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (233, 3, 'B1-041', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (234, 3, 'B1-042', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (235, 3, 'B1-043', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (236, 3, 'B1-044', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (237, 3, 'B1-045', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (238, 3, 'B1-046', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (239, 3, 'B1-047', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (240, 3, 'B1-048', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (241, 3, 'B1-049', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (242, 3, 'B1-050', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (243, 3, 'B1-051', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (244, 3, 'B1-052', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (245, 3, 'B1-053', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (246, 3, 'B1-054', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (247, 3, 'B1-055', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (248, 3, 'B1-056', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (249, 3, 'B1-057', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (250, 3, 'B1-058', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (251, 3, 'B1-059', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (252, 3, 'B1-060', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (253, 4, 'B2-001', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (254, 4, 'B2-002', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (255, 4, 'B2-003', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (256, 4, 'B2-004', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (257, 4, 'B2-005', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (258, 4, 'B2-006', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (259, 4, 'B2-007', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (260, 4, 'B2-008', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (261, 4, 'B2-009', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (262, 4, 'B2-010', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (263, 4, 'B2-011', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (264, 4, 'B2-012', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (265, 4, 'B2-013', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (266, 4, 'B2-014', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (267, 4, 'B2-015', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (268, 4, 'B2-016', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (269, 4, 'B2-017', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (270, 4, 'B2-018', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (271, 4, 'B2-019', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (272, 4, 'B2-020', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (273, 4, 'B2-021', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (274, 4, 'B2-022', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (275, 4, 'B2-023', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (276, 4, 'B2-024', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (277, 4, 'B2-025', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (278, 4, 'B2-026', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (279, 4, 'B2-027', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (280, 4, 'B2-028', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (281, 4, 'B2-029', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (282, 4, 'B2-030', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (283, 4, 'B2-031', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (284, 4, 'B2-032', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (285, 4, 'B2-033', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (286, 4, 'B2-034', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (287, 4, 'B2-035', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (288, 4, 'B2-036', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (289, 4, 'B2-037', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (290, 4, 'B2-038', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (291, 4, 'B2-039', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (292, 4, 'B2-040', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (293, 4, 'B2-041', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (294, 4, 'B2-042', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (295, 4, 'B2-043', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (296, 4, 'B2-044', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (297, 4, 'B2-045', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (298, 4, 'B2-046', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (299, 4, 'B2-047', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (300, 4, 'B2-048', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (301, 4, 'B2-049', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (302, 4, 'B2-050', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (303, 4, 'B2-051', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (304, 4, 'B2-052', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (305, 4, 'B2-053', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (306, 4, 'B2-054', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (307, 4, 'B2-055', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (308, 4, 'B2-056', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (309, 4, 'B2-057', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (310, 4, 'B2-058', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (311, 4, 'B2-059', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (312, 4, 'B2-060', 'Sedan', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (313, 5, 'C1-001', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (314, 5, 'C1-002', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (315, 5, 'C1-003', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (316, 5, 'C1-004', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (317, 5, 'C1-005', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (318, 5, 'C1-006', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (319, 5, 'C1-007', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (320, 5, 'C1-008', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (321, 5, 'C1-009', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (322, 5, 'C1-010', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (323, 5, 'C1-011', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (324, 5, 'C1-012', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (325, 5, 'C1-013', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (326, 5, 'C1-014', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (327, 5, 'C1-015', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (328, 5, 'C1-016', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (329, 5, 'C1-017', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (330, 5, 'C1-018', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (331, 5, 'C1-019', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (332, 5, 'C1-020', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (333, 5, 'C1-021', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (334, 5, 'C1-022', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (335, 5, 'C1-023', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (336, 5, 'C1-024', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (337, 5, 'C1-025', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (338, 5, 'C1-026', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (339, 5, 'C1-027', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (340, 5, 'C1-028', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (341, 5, 'C1-029', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (342, 5, 'C1-030', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (343, 5, 'C1-031', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (344, 5, 'C1-032', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (345, 5, 'C1-033', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (346, 5, 'C1-034', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (347, 5, 'C1-035', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (348, 5, 'C1-036', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (349, 5, 'C1-037', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (350, 5, 'C1-038', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (351, 5, 'C1-039', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (352, 5, 'C1-040', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (353, 5, 'C1-041', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (354, 5, 'C1-042', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (355, 5, 'C1-043', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (356, 5, 'C1-044', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (357, 5, 'C1-045', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (358, 5, 'C1-046', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (359, 5, 'C1-047', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (360, 5, 'C1-048', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (361, 5, 'C1-049', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (362, 5, 'C1-050', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (363, 5, 'C1-051', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (364, 5, 'C1-052', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (365, 5, 'C1-053', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (366, 5, 'C1-054', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (367, 5, 'C1-055', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (368, 5, 'C1-056', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (369, 5, 'C1-057', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (370, 5, 'C1-058', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (371, 5, 'C1-059', 'SUV', 'Empty');
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status]) VALUES (372, 5, 'C1-060', 'SUV', 'Empty');
    SET IDENTITY_INSERT [dbo].[Parking_slot] OFF;
    GO

    -- Backfill vehicle_type_id and rate_plan_id for Parking_slot based on assigned Parking_area and active Pricing_rules
    UPDATE s
    SET s.[vehicle_type_id] = a.[vehicle_type_id]
    FROM [dbo].[Parking_slot] s
    INNER JOIN [dbo].[Parking_area] a ON s.[area_id] = a.[area_id]
    WHERE s.[vehicle_type_id] IS NULL AND a.[vehicle_type_id] IS NOT NULL AND a.[vehicle_type_id] <> 4;
    GO

    -- Ensure slots in hybrid zones get mapped to concrete vehicle types based on slot_type
    UPDATE s
    SET s.[vehicle_type_id] = (
        CASE
            WHEN s.[slot_type] LIKE '%Motorbike%' THEN 1
            WHEN s.[slot_type] LIKE '%Sedan%' THEN 2
            WHEN s.[slot_type] LIKE '%SUV%' THEN 3
            ELSE 1
        END
    )
    FROM [dbo].[Parking_slot] s
    WHERE s.[vehicle_type_id] IS NULL OR s.[vehicle_type_id] = 4;
    GO

    UPDATE s
    SET s.[rate_plan_id] = (
        SELECT TOP 1 r.[rule_id]
        FROM [dbo].[Pricing_rules] r
        WHERE r.[vehicle_type_id] = s.[vehicle_type_id] AND r.[is_active] = 1
        ORDER BY r.[rule_id] ASC
    )
    FROM [dbo].[Parking_slot] s
    WHERE s.[rate_plan_id] IS NULL AND s.[vehicle_type_id] IS NOT NULL;
    GO



    -- =====================================================================
    -- 8. Bookings
    -- =====================================================================
    SET IDENTITY_INSERT dbo.Booking ON;
    INSERT INTO dbo.Booking
        (booking_id, customer_name, customer_phone, customer_email, license_plate,
        vehicle_type_id, slot_id, target_time, departure_time, created_at, status,
        payment_method, vnpay_txn_ref, cancellation_reason, edit_reason)
    VALUES
    (1, N'Nguyen Minh Anh', '0901000001', 'baondq47@gmail.com', '51A-123.45', 1, 1, '2026-08-08T07:00:00', NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (2, N'Tran Thu Ha', '0901000002', 'phamankhangcm@gmail.com', '30G-456.78', 1, 2, '2026-08-08T07:15:00', '2026-08-08T09:30:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (3, N'Le Quang Huy', '0901000003', 'quocbaophulong@gmail.com', '59P2-789.01', 1, 3, '2026-08-08T07:30:00', NULL, SYSDATETIME(), 'needs-review', 'Cash', NULL, NULL, N'Demo booking requires staff review.'),
    (4, N'Pham Tung Duong', '0943158903', 'dphamtung123@gmail.com', '43A-234.56', 1, 4, '2026-08-08T07:45:00', NULL, SYSDATETIME(), 'occupied', 'Cash', NULL, NULL, NULL),
    (5, N'Vo Ngoc Lan', '0901000005', 'ngoclan@gmail.com', '92F1-567.89', 1, 5, '2026-08-08T08:00:00', '2026-08-08T10:00:00', SYSDATETIME(), 'canceled', 'Cash', NULL, N'Customer requested cancellation.', NULL),
    (6, N'Dang Thanh Nam', '0901000006', 'thanhnam@gmail.com', '60C-345.67', 1, 6, '2026-08-08T08:15:00', NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (7, N'Bui Mai Phuong', '0901000007', 'maiphuong@gmail.com', '37K1-678.90', 1, 7, '2026-08-08T08:30:00', NULL, SYSDATETIME(), 'pending-approval', 'Cash', NULL, NULL, NULL),
    (8, N'Hoang Duc Long', '0901000008', 'duclong@gmail.com', '29H-901.23', 1, 8, '2026-08-08T08:45:00', NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (9, N'Nguyen Kim Oanh', '0901000009', 'kimoanh@gmail.com', '47T-234.56', 1, 9, '2026-08-08T09:00:00', '2026-08-08T11:15:00', SYSDATETIME(), 'completed', 'Cash', NULL, NULL, NULL),
    (10, N'Ta Minh Khoa', '0901000010', 'minhkhoa@gmail.com', '88A-567.89', 1, 10, '2026-08-08T09:15:00', '2026-08-08T11:45:00', SYSDATETIME(), 'completed', 'VNPay', NULL, NULL, NULL),
    (11, N'Ho Hoang Phuong', '0900000011', 'hoangphuong@gmail.com', '15A-719.93', 1, 14, '2026-08-08T09:30:00', '2026-08-08T11:30:00', SYSDATETIME(), 'completed', 'Cash', NULL, NULL, NULL),
    (12, N'Ho Kim Linh', '0900000012', 'kimlinh@gmail.com', '70A-909.60', 1, 27, '2026-08-08T09:45:00', '2026-08-08T11:45:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (13, N'Ngo Van Phong', '0900000013', 'vanphong@gmail.com', '47C-230.76', 3, 313, '2026-08-08T10:00:00', '2026-08-08T12:00:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (14, N'Nguyen Duc Trang', '0900000014', 'ductrang@gmail.com', '94A-365.63', 3, 314, '2026-08-08T07:00:00', '2026-08-08T09:00:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (15, N'Ly Huu Bao', '0900000015', 'huubao@gmail.com', '23C-558.86', 2, 193, '2026-08-08T07:30:00', '2026-08-08T09:30:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (16, N'Ngo Minh Tuan', '0900000016', 'minhtuan@gmail.com', '69C-401.54', 2, 194, '2026-08-08T08:00:00', '2026-08-08T10:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (17, N'Pham Kim Nam', '0900000017', 'kimnam@gmail.com', '23C-773.33', 1, 20, '2026-08-08T08:30:00', '2026-08-08T10:30:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (18, N'Nguyen Mai Bao', '0900000018', 'maibao@gmail.com', '12C-493.49', 1, 26, '2026-08-08T09:00:00', '2026-08-08T11:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (19, N'Nguyen Minh Hien', '0900000019', 'minhhien@gmail.com', '69A-229.16', 1, 30, '2026-08-08T09:30:00', '2026-08-08T11:30:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (20, N'Nguyen Thi Bao', '0900000020', 'thibao@gmail.com', '41C-846.95', 2, 195, '2026-08-08T10:00:00', '2026-08-08T12:00:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (21, N'Do Xuan Kien', '0900000021', 'xuankien@gmail.com', '26C-306.79', 1, 5, '2026-08-08T07:15:00', '2026-08-08T09:15:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (22, N'Ho Gia Long', '0900000022', 'gialong@gmail.com', '73A-902.32', 2, 196, '2026-08-08T07:45:00', '2026-08-08T09:45:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (23, N'Ho Xuan Long', '0900000023', 'xuanlong@gmail.com', '27C-273.87', 1, 33, '2026-08-08T08:15:00', '2026-08-08T10:15:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (24, N'Bui Quang Lan', '0900000024', 'quanglan@gmail.com', '21C-435.21', 3, 315, '2026-08-08T08:45:00', '2026-08-08T10:45:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (25, N'Ly Gia Nam', '0900000025', 'gianam@gmail.com', '14C-840.60', 3, 316, '2026-08-08T09:15:00', '2026-08-08T11:15:00', SYSDATETIME(), 'canceled', 'Cash', NULL, N'Customer requested cancellation.', NULL),
    (26, N'Dang Minh Huy', '0900000026', 'minhhuy@gmail.com', '54A-808.86', 1, 31, '2026-08-08T09:45:00', '2026-08-08T11:45:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (27, N'Phan Thanh Khoa', '0900000027', 'thanhkhoa@gmail.com', '30C-874.45', 2, 197, '2026-08-08T07:00:00', '2026-08-08T09:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (28, N'Le Minh Ha', '0900000028', 'minhha@gmail.com', '38C-579.69', 1, 43, '2026-08-08T08:00:00', '2026-08-08T10:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (29, N'Ho Thanh Oanh', '0900000029', 'thanhoanh@gmail.com', '39A-922.71', 1, 25, '2026-08-08T09:00:00', '2026-08-08T11:00:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (30, N'Ho Kim Huyen', '0900000030', 'kimhuyen@gmail.com', '35A-531.93', 2, 198, '2026-08-08T10:00:00', '2026-08-08T12:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (31, N'Ly Xuan Trang', '0900000031', 'xuantrang@gmail.com', '86A-974.77', 2, 199, '2026-08-08T07:30:00', '2026-08-08T09:30:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (32, N'Bui Minh Lan', '0900000032', 'minhlan@gmail.com', '70A-490.16', 1, 19, '2026-08-08T08:30:00', '2026-08-08T10:30:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (33, N'Ngo Thu Dat', '0900000033', 'thudat@gmail.com', '40C-793.25', 1, 31, '2026-08-08T09:30:00', '2026-08-08T11:30:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (34, N'Ly Thu Hien', '0900000034', 'thuhien@gmail.com', '41C-109.40', 1, 4, '2026-08-07T10:15:00', '2026-08-07T12:15:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (35, N'Ly Thu Ha', '0900000035', 'thuha@gmail.com', '24A-688.11', 3, 317, '2026-08-07T16:00:00', '2026-08-07T18:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (36, N'Phan Duc Phat', '0900000036', 'ducphat@gmail.com', '52A-410.16', 1, 7, '2026-08-07T18:00:00', '2026-08-07T20:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (37, N'Bui Minh Long', '0900000037', 'minhlong@gmail.com', '57C-463.65', 1, 41, '2026-08-07T19:30:00', '2026-08-07T21:30:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (38, N'Bui Van Khoa', '0900000038', 'vankhoa@gmail.com', '83A-866.12', 1, 40, '2026-08-08T11:00:00', '2026-08-08T13:00:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (39, N'Le Minh Trang', '0900000039', 'minhtrang@gmail.com', '25A-187.95', 3, 318, '2026-08-08T12:00:00', '2026-08-08T16:00:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (40, N'Dang Van Long', '0900000040', 'vanlong@gmail.com', '78C-741.17', 3, 319, '2026-08-08T14:00:00', '2026-08-08T18:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (41, N'Le Quang Huyen', '0900000041', 'quanghuyen@gmail.com', '97C-911.18', 2, 200, '2026-08-08T15:00:00', '2026-08-08T17:00:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (42, N'Tran Thu Linh', '0900000042', 'thulinh@gmail.com', '40C-206.12', 1, 19, '2026-08-08T16:00:00', '2026-08-08T18:00:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (43, N'Phan Thanh Huy', '0900000043', 'thanhhuy@gmail.com', '45C-696.60', 1, 28, '2026-08-08T17:00:00', '2026-08-08T19:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (44, N'Phan Minh Huyen', '0900000044', 'minhhuyen@gmail.com', '45A-202.72', 3, 320, '2026-08-08T18:00:00', '2026-08-08T20:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (45, N'Tran Duc Nam', '0900000045', 'ducnam@gmail.com', '42C-948.69', 3, 321, '2026-08-09T08:00:00', '2026-08-09T10:00:00', SYSDATETIME(), 'canceled', 'Cash', NULL, N'Customer requested cancellation.', NULL),
    (46, N'Vu Thu Tuan', '0900000046', 'thutuan@gmail.com', '47A-278.63', 1, 47, '2026-08-09T09:00:00', '2026-08-09T11:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (47, N'Pham Duc Oanh', '0900000047', 'ducoanh@gmail.com', '68C-808.87', 2, 201, '2026-08-09T10:00:00', '2026-08-09T12:00:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (48, N'Pham Mai Hien', '0900000048', 'maihien@gmail.com', '57A-334.73', 3, 322, '2026-08-09T11:00:00', '2026-08-09T13:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (49, N'Pham Quang Nam', '0900000049', 'quangnam@gmail.com', '54C-454.78', 2, 202, '2026-08-09T14:00:00', '2026-08-09T16:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (50, N'Tran Thi Long', '0900000050', 'thilong@gmail.com', '10A-260.18', 3, 323, '2026-08-09T15:00:00', '2026-08-09T17:00:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (51, N'Tran Minh Lan', '0900000051', 'minhlan@gmail.com', '79C-508.97', 2, 203, '2026-08-06T23:00:00', '2026-08-07T05:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (52, N'Tran Quang Linh', '0900000052', 'quanglinh@gmail.com', '66A-280.55', 3, 324, '2026-08-07T22:00:00', '2026-08-08T04:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (53, N'Ho Ngoc Lan', '0900000053', 'ngoclan@gmail.com', '96C-316.41', 1, 49, '2026-07-29T12:00:00', '2026-07-29T22:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (54, N'Tran Kim Huy', '0900000054', 'kimhuy@gmail.com', '56A-873.56', 2, 204, '2026-07-30T11:00:00', '2026-07-30T17:00:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (55, N'Pham Thanh Huyen', '0900000055', 'thanhhuyen@gmail.com', '39C-374.74', 1, 21, '2026-08-08T19:00:00', '2026-08-08T21:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (56, N'Do Mai Huyen', '0900000056', 'maihuyen@gmail.com', '75A-931.60', 1, 22, '2026-08-02T01:00:00', '2026-08-02T03:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (57, N'Bui Kim Kien', '0900000057', 'kimkien@gmail.com', '86C-190.55', 1, 43, '2026-08-11T22:00:00', '2026-08-12T03:00:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (58, N'Le Kim Ha', '0900000058', 'kimha@gmail.com', '34A-348.55', 2, 205, '2026-07-29T10:45:00', '2026-07-29T11:45:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (59, N'Ho Ngoc Lan', '0900000059', 'ngoclan@gmail.com', '71A-208.79', 3, 325, '2026-08-10T20:00:00', '2026-08-11T01:00:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (60, N'Ngo Duc Thao', '0900000060', 'ducthao@gmail.com', '34C-615.69', 1, 4, '2026-07-29T11:00:00', '2026-07-29T12:00:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (61, N'Phan Ngoc Kien', '0900000061', 'ngockien@gmail.com', '70A-294.84', 3, 326, '2026-08-05T17:00:00', '2026-08-05T23:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (62, N'Tran Minh Bao', '0900000062', 'minhbao@gmail.com', '52A-462.13', 2, 206, '2026-08-05T03:00:00', '2026-08-05T06:00:00', SYSDATETIME(), 'canceled', 'Cash', NULL, N'Customer requested cancellation.', NULL),
    (63, N'Dang Minh Hien', '0900000063', 'minhhien@gmail.com', '25C-798.52', 1, 10, '2026-07-31T21:00:00', '2026-08-01T00:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (64, N'Ngo Huu Oanh', '0900000064', 'huuoanh@gmail.com', '23A-899.68', 2, 207, '2026-08-06T05:00:00', '2026-08-06T10:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (65, N'Bui Duc Tuan', '0900000065', 'ductuan@gmail.com', '31A-499.32', 3, 327, '2026-07-29T11:15:00', '2026-07-29T12:15:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (66, N'Nguyen Ngoc Phat', '0900000066', 'ngocphat@gmail.com', '90A-207.77', 3, 328, '2026-08-04T19:00:00', '2026-08-05T01:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (67, N'Nguyen Hoang Linh', '0900000067', 'hoanglinh@gmail.com', '78C-184.59', 2, 208, '2026-07-29T08:00:00', '2026-07-29T10:00:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (68, N'Dang Kim Lan', '0900000068', 'kimlan@gmail.com', '40C-287.80', 2, 209, '2026-07-29T09:00:00', '2026-07-29T21:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (69, N'Vu Hoang Oanh', '0900000069', 'hoangoanh@gmail.com', '43A-668.71', 2, 210, '2026-08-06T09:00:00', '2026-08-06T11:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (70, N'Vu Quang Phuong', '0900000070', 'quangphuong@gmail.com', '58C-287.52', 2, 211, '2026-08-02T07:00:00', '2026-08-02T10:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (71, N'Bui Quang Lan', '0900000071', 'quanglan@gmail.com', '62C-749.38', 3, 329, '2026-08-01T12:00:00', '2026-08-01T15:00:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (72, N'Le Thi Phuong', '0900000072', 'thiphuong@gmail.com', '37C-271.20', 1, 7, '2026-08-02T04:00:00', '2026-08-02T07:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (73, N'Tran Duc Phong', '0900000073', 'ducphong@gmail.com', '58A-780.34', 1, 36, '2026-08-09T21:00:00', '2026-08-09T23:00:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (74, N'Vu Thanh Trang', '0900000074', 'thanhtrang@gmail.com', '18A-537.74', 3, 330, '2026-08-10T11:00:00', '2026-08-10T14:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (75, N'Tran Thanh Khoa', '0900000075', 'thanhkhoa@gmail.com', '36C-956.26', 2, 212, '2026-08-08T00:00:00', '2026-08-08T06:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (76, N'Ngo Gia Phat', '0900000076', 'giaphat@gmail.com', '32A-553.50', 2, 213, '2026-08-02T13:00:00', '2026-08-02T19:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (77, N'Tran Mai Hien', '0900000077', 'maihien@gmail.com', '37C-529.40', 3, 331, '2026-07-29T09:00:00', '2026-07-29T11:00:00', SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (78, N'Le Kim Dat', '0900000078', 'kimdat@gmail.com', '69C-780.39', 1, 37, '2026-08-05T01:00:00', '2026-08-05T03:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (79, N'Le Thu Long', '0900000079', 'thulong@gmail.com', '10C-805.11', 2, 214, '2026-07-31T02:00:00', '2026-07-31T06:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (80, N'Ho Hoang Bao', '0900000080', 'hoangbao@gmail.com', '70C-703.54', 3, 332, '2026-07-29T11:30:00', '2026-07-29T12:30:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (81, N'Dang Xuan Ha', '0902222753', 'haxuan@gmail.com', '59T-305.13', 2, 215, '2026-08-03T14:00:00', '2026-08-03T20:00:00', SYSDATETIME(), 'active', 'VNPay', 'VNP91670', NULL, NULL),
    (82, N'Ho Quang Tuan', '0902538568', 'tuanquang@gmail.com', '48K-389.18', 3, 333, '2026-08-10T10:00:00', '2026-08-10T14:00:00', SYSDATETIME(), 'active', 'VNPay', 'VNP70619', NULL, NULL),
    (83, N'Do Ngoc Oanh', '0902310403', 'oanhngoc@gmail.com', '52P-472.12', 3, 334, '2026-08-03T06:00:00', '2026-08-03T10:00:00', SYSDATETIME(), 'active', 'VNPay', 'VNP96857', NULL, NULL),
    (84, N'Pham Duc Trang', '0902801706', 'trangduc@gmail.com', '82H-979.29', 1, 8, '2026-08-07T13:00:00', '2026-08-07T16:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (85, N'Nguyen Kim Hien', '0902725421', 'hienkim@gmail.com', '16G-275.76', 1, 1, '2026-07-29T11:45:00', '2026-07-29T19:45:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (86, N'Pham Huu Bao', '0902918165', 'baohuu@gmail.com', '57A-811.65', 2, 216, '2026-07-29T10:00:00', '2026-07-29T12:00:00', SYSDATETIME(), 'active', 'VNPay', 'VNP37318', NULL, NULL),
    (87, N'Vo Huu Hien', '0902263902', 'hienhuu@gmail.com', '99A-677.49', 1, 8, '2026-07-29T12:00:00', '2026-07-29T19:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (88, N'Dang Kim Tuan', '0902366034', 'tuankim@gmail.com', '41G-649.49', 1, 40, '2026-08-07T13:00:00', '2026-08-07T15:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (89, N'Nguyen Ngoc Long', '0902460801', 'longngoc@gmail.com', '21T-568.26', 1, 9, '2026-07-29T12:00:00', '2026-07-29T20:00:00', SYSDATETIME(), 'active', 'VNPay', 'VNP17596', NULL, NULL),
    (90, N'Pham Huu Bao', '0902990560', 'baohuu@gmail.com', '80F-704.23', 2, 217, '2026-07-30T15:00:00', '2026-07-30T20:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (91, N'Ngo Thanh Nam', '0902972023', 'namthanh@gmail.com', '29T-551.48', 3, 335, '2026-08-04T16:00:00', '2026-08-04T19:00:00', SYSDATETIME(), 'active', 'VNPay', 'VNP73835', NULL, NULL),
    (92, N'Nguyen Quang Phuong', '0902872478', 'phuongquang@gmail.com', '69A-538.74', 3, 336, '2026-08-01T19:00:00', '2026-08-01T21:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (93, N'Le Quang Bao', '0902827289', 'baoquang@gmail.com', '91H-182.13', 2, 218, '2026-07-29T11:00:00', '2026-07-29T13:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (94, N'Hoang Duc Bao', '0902615145', 'baoduc@gmail.com', '16C-288.35', 3, 337, '2026-07-29T09:00:00', '2026-07-29T21:00:00', SYSDATETIME(), 'active', 'VNPay', 'VNP42418', NULL, NULL),
    (95, N'Dang Thanh Bao', '0902694413', 'baothanh@gmail.com', '29H-162.55', 2, 219, '2026-08-01T19:00:00', '2026-08-02T00:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (96, N'Hoang Minh Nam', '0902137038', 'namminh@gmail.com', '55G-936.24', 3, 338, '2026-07-29T12:00:00', '2026-07-29T21:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (97, N'Do Thanh Phong', '0902448286', 'phongthanh@gmail.com', '74K-482.96', 1, 11, '2026-07-30T12:00:00', '2026-07-30T15:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (98, N'Nguyen Huu Phuong', '0902922748', 'phuonghuu@gmail.com', '17G-167.90', 1, 19, '2026-07-29T09:00:00', '2026-07-29T09:00:00', SYSDATETIME(), 'completed', 'Cash', NULL, NULL, NULL),
    (99, N'Ngo Thi Khoa', '0902114300', 'khoathi@gmail.com', '70T-903.76', 3, 339, '2026-07-29T09:00:00', '2026-07-29T12:00:00', SYSDATETIME(), 'active', 'VNPay', 'VNP31259', NULL, NULL),
    (100, N'Nguyen Quang Ha', '0902280460', 'haquang@gmail.com', '77K-498.47', 3, 340, '2026-07-29T09:00:00', '2026-07-29T09:00:00', SYSDATETIME(), 'completed', 'VNPay', 'VNP87229', NULL, NULL),
    (101, N'Nguyen Quoc An', '0903447457', 'annguyen@gmail.com', '54T-644.31', 1, 12, '2026-07-29T10:00:00', '2026-07-29T12:00:00', SYSDATETIME(), 'completed', 'Cash', NULL, NULL, NULL),
    (102, N'Tran Minh Duc', '0903525783', 'ductran@gmail.com', '85H-450.31', 3, 341, '2026-07-29T09:30:00', '2026-07-29T19:30:00', SYSDATETIME(), 'completed', 'VNPay', 'VNP54611', NULL, NULL),
    (103, N'Le Thi Mai', '0903834388', 'maile@gmail.com', '22F-654.11', 1, 17, '2026-07-29T09:15:00', '2026-07-29T11:15:00', SYSDATETIME(), 'completed', 'VNPay', 'VNP92730', NULL, NULL),
    (104, N'Pham Hoang Kim', '0903912586', 'kimpham@gmail.com', '48T-987.92', 2, 225, '2026-07-29T09:30:00', '2026-07-29T10:30:00', SYSDATETIME(), 'completed', 'VNPay', 'VNP11299', NULL, NULL),
    (105, N'Vo Than Long', '0903925860', 'longvo@gmail.com', '64T-708.35', 3, 344, '2026-07-29T09:00:00', '2026-07-29T10:00:00', SYSDATETIME(), 'occupied', 'Cash', NULL, NULL, NULL),
    (106, N'Dang Bich Phuong', '0903674362', 'phuongdang@gmail.com', '82K-896.83', 3, 345, '2026-07-29T10:00:00', '2026-07-29T11:00:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (107, N'Hoang Van Phuc', '0903745898', 'phuchoang@gmail.com', '77F-504.44', 3, 342, '2026-07-29T09:45:00', '2026-07-29T11:45:00', SYSDATETIME(), 'occupied', 'VNPay', 'VNP54460', NULL, NULL),
    (108, N'Do Viet Anh', '0903266121', 'anhdo@gmail.com', '58B-921.74', 1, 12, '2026-07-29T09:30:00', '2026-07-29T10:30:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (109, N'Bui Cam Tu', '0903566677', 'tubui@gmail.com', '36B-120.67', 3, 343, '2026-07-29T10:00:00', '2026-07-29T11:00:00', SYSDATETIME(), 'active', 'VNPay', 'VNP88304', NULL, NULL),
    (110, N'Ngo Xuan Truong', '0903197421', 'truongngo@gmail.com', '51A-346.59', 2, 220, '2026-07-29T09:00:00', '2026-07-29T10:00:00', SYSDATETIME(), 'occupied', 'Cash', NULL, NULL, NULL),
    (111, N'Duong Thi Hong', '0903513131', 'hongduong@gmail.com', '54C-826.72', 1, 18, '2026-07-29T09:00:00', '2026-07-29T10:00:00', SYSDATETIME(), 'completed', 'Cash', NULL, NULL, NULL),
    (112, N'Ly Ngoc Khanh', '0903640525', 'khanhly@gmail.com', '63C-297.91', 1, 17, '2026-07-29T09:45:00', '2026-07-29T12:45:00', SYSDATETIME(), 'active', 'VNPay', 'VNP43559', NULL, NULL),
    (113, N'Vu Chi Cuong', '0903112763', 'cuongvu@gmail.com', '95P-500.30', 2, 225, '2026-07-29T10:00:00', '2026-07-29T21:00:00', SYSDATETIME(), 'active', 'VNPay', 'VNP66789', NULL, NULL),
    (114, N'Trinh Bao Ngoc', '0903428135', 'ngoctrinh@gmail.com', '45G-580.92', 3, 343, '2026-07-29T09:15:00', '2026-07-29T10:15:00', SYSDATETIME(), 'occupied', 'Cash', NULL, NULL, NULL),
    (115, N'Phan Gia Huy', '0903949251', 'huyphan@gmail.com', '93F-947.16', 3, 341, '2026-07-29T10:00:00', '2026-07-29T11:00:00', SYSDATETIME(), 'occupied', 'Cash', NULL, NULL, NULL),
    (116, N'Nghiem Van Tai', '0903582345', 'tainghiem@gmail.com', '52B-439.70', 2, 221, '2026-07-29T10:00:00', '2026-07-29T11:00:00', SYSDATETIME(), 'completed', 'VNPay', 'VNP97189', NULL, NULL),
    (117, N'Cao Thi Yen', '0903593254', 'yencao@gmail.com', '22B-909.34', 3, 341, '2026-07-29T09:30:00', '2026-07-29T10:30:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (118, N'Truong Hoai Nam', '0903907306', 'namtruong@gmail.com', '12F-530.89', 3, 344, '2026-07-29T09:30:00', '2026-07-29T19:30:00', SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (119, N'Mai Van Thanh', '0903503964', 'thanhmai@gmail.com', '11T-981.82', 2, 220, '2026-07-29T09:45:00', '2026-07-29T10:45:00', SYSDATETIME(), 'active', 'VNPay', 'VNP58747', NULL, NULL),
    (120, N'Dinh Kim Ngan', '0903916667', 'ngandinh@gmail.com', '68P-743.30', 1, 17, '2026-07-29T09:45:00', '2026-07-29T10:45:00', SYSDATETIME(), 'completed', 'VNPay', 'VNP41165', NULL, NULL);
    SET IDENTITY_INSERT dbo.Booking OFF;
    UPDATE dbo.Booking SET departure_time = DATEADD(hour, 2, target_time) WHERE departure_time IS NULL;
    GO

    -- =====================================================================
    -- 9. Synchronize Parking_slot status with Bookings
    -- =====================================================================
    UPDATE dbo.Parking_slot SET status = 'Maintenance' WHERE slot_id = 372;
    UPDATE dbo.Parking_slot SET status = 'Reserved' WHERE slot_id IN (1, 6, 8);
    UPDATE dbo.Parking_slot SET status = 'Occupied' WHERE slot_id = 4;
    GO

    -- =====================================================================
    -- 9.5. Customers (Seed customer accounts matching vehicles and bookings)
    -- =====================================================================
    SET IDENTITY_INSERT dbo.Customer ON;
    INSERT INTO dbo.Customer (customer_id, name, phone, email, password_hash, identity_card, address, status, failed_attempts) VALUES
    (1, N'Nguyen Minh Anh', '0901000001', 'baondq47@gmail.com', '987654', '079090000001', N'Ho Chi Minh City', 'ACTIVE', 0),
    (2, N'Tran Thu Ha', '0901000002', 'phamankhangcm@gmail.com', '987654', '079090000002', N'Ho Chi Minh City', 'ACTIVE', 0),
    (3, N'Le Quang Huy', '0901000003', 'quocbaophulong@gmail.com', '987654', '079090000003', N'Ho Chi Minh City', 'ACTIVE', 0),
    (4, N'Pham Tung Duong', '0943158903', 'dphamtung123@gmail.com', '987654', '079090000004', N'Ho Chi Minh City', 'ACTIVE', 0),
    (5, N'Vo Ngoc Lan', '0901000005', 'ngoclan@gmail.com', '987654', '079090000005', N'Ho Chi Minh City', 'ACTIVE', 0),
    (6, N'Dang Thanh Nam', '0901000006', 'thanhnam@gmail.com', '987654', '079090000006', N'Ho Chi Minh City', 'ACTIVE', 0),
    (7, N'Bui Mai Phuong', '0901000007', 'maiphuong@gmail.com', '987654', '079090000007', N'Ho Chi Minh City', 'ACTIVE', 0),
    (8, N'Hoang Duc Long', '0901000008', 'duclong@gmail.com', '987654', '079090000008', N'Ho Chi Minh City', 'ACTIVE', 0),
    (9, N'Nguyen Kim Oanh', '0901000009', 'kimoanh@gmail.com', '987654', '079090000009', N'Ho Chi Minh City', 'ACTIVE', 0),
    (10, N'Ta Minh Khoa', '0901000010', 'minhkhoa@gmail.com', '987654', '079090000010', N'Ho Chi Minh City', 'ACTIVE', 0),
    (11, N'Ho Hoang Phuong', '0900000011', 'hoangphuong@gmail.com', '987654', '079090000011', N'Ho Chi Minh City', 'ACTIVE', 0),
    (12, N'Ho Kim Linh', '0900000012', 'kimlinh@gmail.com', '987654', '079090000012', N'Ho Chi Minh City', 'ACTIVE', 0),
    (13, N'Ngo Van Phong', '0900000013', 'vanphong@gmail.com', '987654', '079090000013', N'Ho Chi Minh City', 'ACTIVE', 0),
    (14, N'Nguyen Duc Trang', '0900000014', 'ductrang@gmail.com', '987654', '079090000014', N'Ho Chi Minh City', 'ACTIVE', 0),
    (15, N'Ly Huu Bao', '0900000015', 'huubao@gmail.com', '987654', '079090000015', N'Ho Chi Minh City', 'ACTIVE', 0),
    (16, N'Ngo Minh Tuan', '0900000016', 'minhtuan@gmail.com', '987654', '079090000016', N'Ho Chi Minh City', 'ACTIVE', 0),
    (17, N'Pham Kim Nam', '0900000017', 'kimnam@gmail.com', '987654', '079090000017', N'Ho Chi Minh City', 'ACTIVE', 0),
    (18, N'Nguyen Mai Bao', '0900000018', 'maibao@gmail.com', '987654', '079090000018', N'Ho Chi Minh City', 'ACTIVE', 0),
    (19, N'Nguyen Minh Hien', '0900000019', 'minhhien@gmail.com', '987654', '079090000019', N'Ho Chi Minh City', 'ACTIVE', 0);
    SET IDENTITY_INSERT dbo.Customer OFF;

    GO

    -- =====================================================================
    -- =====================================================================
    -- 10. Tickets, Payments, Vehicles, and Methods (For Reports)
    -- =====================================================================

    SET IDENTITY_INSERT dbo.Payment_method ON;
    INSERT INTO dbo.Payment_method (payment_method_id, method_name, is_active) VALUES
    (1, 'Cash', 1),
    (2, 'VNPay', 1);
    SET IDENTITY_INSERT dbo.Payment_method OFF;

    SET IDENTITY_INSERT dbo.Vehicle ON;
    INSERT INTO dbo.Vehicle (vehicle_id, customer_id, vehicle_type_id, license_plate) VALUES
    (1, 2, 2, '30G-456.78'),
    (2, 9, 1, '47T-234.56'),
    (3, 10, 2, '88A-567.89'),
    (4, 11, 1, '15A-719.93'),
    (5, 12, 1, '70A-909.60'),
    (6, 13, 3, '47C-230.76'),
    (7, 14, 3, '94A-365.63'),
    (8, 15, 2, '23C-558.86'),
    (9, 16, 2, '69C-401.54'),
    (10, 17, 1, '23C-773.33'),
    (11, 18, 1, '12C-493.49'),
    (12, 19, 1, '69A-229.16');
    SET IDENTITY_INSERT dbo.Vehicle OFF;

    SET IDENTITY_INSERT dbo.Ticket ON;
    INSERT INTO dbo.Ticket (ticket_id, vehicle_id, entry_time, check_out_time, check_in_by, check_out_by, qr_code, status) VALUES
    (1, 1, DATEADD(hour, -5, SYSDATETIME()), DATEADD(hour, -1, SYSDATETIME()), 1, 1, 'qr_001', 'checked-out'),
    (2, 2, DATEADD(hour, -10, SYSDATETIME()), DATEADD(hour, -2, SYSDATETIME()), 2, 2, 'qr_002', 'checked-out'),
    (3, 3, DATEADD(day, -1, SYSDATETIME()), DATEADD(hour, -5, SYSDATETIME()), 3, 3, 'qr_003', 'checked-out'),
    (4, 4, DATEADD(day, -2, SYSDATETIME()), DATEADD(day, -2, DATEADD(hour, 4, SYSDATETIME())), 3, 5, 'qr_004', 'checked-out'),
    (5, 5, DATEADD(day, -3, SYSDATETIME()), DATEADD(day, -3, DATEADD(hour, 7, SYSDATETIME())), 5, 6, 'qr_005', 'checked-out'),
    (6, 6, DATEADD(day, -4, SYSDATETIME()), DATEADD(day, -4, DATEADD(hour, 10, SYSDATETIME())), 6, 7, 'qr_006', 'checked-out'),
    (7, 7, DATEADD(day, -5, SYSDATETIME()), DATEADD(day, -5, DATEADD(hour, 6, SYSDATETIME())), 7, 3, 'qr_007', 'checked-out'),
    (8, 8, DATEADD(day, -6, SYSDATETIME()), DATEADD(day, -6, DATEADD(hour, 8, SYSDATETIME())), 3, 5, 'qr_008', 'checked-out'),
    (9, 9, DATEADD(day, -7, SYSDATETIME()), DATEADD(day, -7, DATEADD(hour, 3, SYSDATETIME())), 5, 6, 'qr_009', 'checked-out'),
    (10, 10, DATEADD(day, -8, SYSDATETIME()), DATEADD(day, -8, DATEADD(hour, 5, SYSDATETIME())), 6, 7, 'qr_010', 'checked-out'),
    (11, 11, DATEADD(hour, -4, SYSDATETIME()), NULL, 7, NULL, 'qr_011', 'active'),
    (12, 12, DATEADD(hour, -2, SYSDATETIME()), NULL, 3, NULL, 'qr_012', 'active');
    SET IDENTITY_INSERT dbo.Ticket OFF;

    SET IDENTITY_INSERT dbo.Payment ON;
    INSERT INTO dbo.Payment (payment_id, ticket_id, payment_method_id, amount, discount, final_amount, payment_time, status) VALUES
    (1, 1, 1, 50000.00, 0, 50000.00, DATEADD(hour, -1, SYSDATETIME()), 'Verified'),
    (2, 2, 2, 80000.00, 0, 80000.00, DATEADD(hour, -2, SYSDATETIME()), 'Verified'),
    (3, 3, 1, 100000.00, 0, 100000.00, DATEADD(hour, -5, SYSDATETIME()), 'Verified'),
    (4, 4, 1, 20000.00, 0, 20000.00, DATEADD(day, -2, SYSDATETIME()), 'Verified'),
    (5, 5, 2, 28000.00, 3000.00, 25000.00, DATEADD(day, -3, SYSDATETIME()), 'Verified'),
    (6, 6, 2, 58000.00, 0, 58000.00, DATEADD(day, -4, SYSDATETIME()), 'Verified'),
    (7, 7, 1, 50000.00, 5000.00, 45000.00, DATEADD(day, -5, SYSDATETIME()), 'Verified'),
    (8, 8, 2, 40000.00, 0, 40000.00, DATEADD(day, -6, SYSDATETIME()), 'Verified'),
    (9, 9, 1, 18000.00, 0, 18000.00, DATEADD(day, -7, SYSDATETIME()), 'Verified'),
    (10, 10, 2, 20000.00, 2000.00, 18000.00, DATEADD(day, -8, SYSDATETIME()), 'Verified'),
    (11, 11, 2, 16000.00, 0, 16000.00, DATEADD(hour, -1, SYSDATETIME()), 'Pending'),
    (12, 12, 1, 12000.00, 0, 12000.00, SYSDATETIME(), 'Pending');
    SET IDENTITY_INSERT dbo.Payment OFF;
    GO

    -- =====================================================================
    -- 11. Feedback (8 samples covering the admin workflow states)
    -- =====================================================================
    -- Using the same customer info as the bookings above so everything is consistent
    SET IDENTITY_INSERT dbo.Feedback ON;
    INSERT INTO dbo.Feedback
        (feedback_id, customer_name, phone, email, license_plate, feedback_type, content, created_at, status, staff_note, severity)
    VALUES
        (1, N'Tran Thu Ha', '0901000002', 'thuha@gmail.com', '30G-456.78',
        'Wrong Fee',
        N'Wrong fee charged for hours rate. Please re-check.',
        '2026-07-04 12:30:00', 'resolved',
        N'Checked the system logs. The charge is correct per current pricing rules. Explained to customer via phone.', 'Critical'),

        (2, N'Nguyen Minh Anh', '0901000001', 'minhanh@gmail.com', '51A-123.45',
        'Occupied Slot',
        N'I arrived at slot A1-001 at around 8am to find a motorbike already parked there. Finding another spot.',
        '2026-08-03 08:15:00', 'in_progress',
        N'Looking into the slot assignment logs. Will follow up.', 'Medium'),

        (3, N'Ho Hoang Phuong', '0900000011', 'hoangphuong@gmail.com', '15A-719.93',
        'Staff Conduct', N'Check-in was quick and the staff were helpful.',
        '2026-07-23 09:20:00', 'resolved', N'Thanked the customer for the feedback.', 'Low'),

        (4, N'Ho Kim Linh', '0900000012', 'kimlinh@gmail.com', '70A-909.60',
        'Wrong Fee', N'VNPay showed pending even though the bank deducted the amount.',
        '2026-07-23 11:45:00', 'resolved', N'Payment reference has been reconciled.', 'High'),

        (5, N'Ngo Van Phong', '0900000013', 'vanphong@gmail.com', '47C-230.76',
        'Facility Condition', N'The assigned SUV slot had poor lighting at night.',
        '2026-07-22 21:10:00', 'pending', NULL, 'Low'),

        (6, N'Nguyen Duc Trang', '0900000014', 'ductrang@gmail.com', '94A-365.63',
        'Other', N'The scanner needed several attempts to read my booking QR code.',
        '2026-07-21 18:30:00', 'in_progress', N'Scanner logs forwarded to the technical team.', 'Low'),

        (7, N'Ly Huu Bao', '0900000015', 'huubao@gmail.com', '23C-558.86',
        'Wrong Fee', N'The weekend rate was not clear before confirming my booking.',
        '2026-07-20 14:05:00', 'resolved', N'Pricing details were explained and the receipt was resent.', 'Medium'),

        (8, N'Ngo Minh Tuan', '0900000016', 'minhtuan@gmail.com', '69C-401.54',
        'Other', N'Please add more directional signs near zone B2.',
        '2026-07-19 16:40:00', 'pending', NULL, 'Low');
    SET IDENTITY_INSERT dbo.Feedback OFF;
    GO

    UPDATE dbo.Feedback SET status = 'pending' WHERE LOWER(status) IN ('new', 'open');
    UPDATE dbo.Feedback SET status = 'in_progress' WHERE LOWER(status) IN ('processing', 'in-progress');
    GO

    -- =====================================================================
    -- 12. Refund_exception (2 samples only inserted if the table exists
    --     i.e. the 2026-07-10_refund_exception.sql migration has been run)
    -- =====================================================================
    IF OBJECT_ID('dbo.Refund_exception', 'U') IS NOT NULL
    BEGIN
        SET IDENTITY_INSERT dbo.Refund_exception ON;

        INSERT INTO dbo.Refund_exception
            (refund_exception_id, booking_id, ticket_id, payment_id, customer_name, customer_phone, customer_email, license_plate, payment_method,
            original_amount, refund_amount, refund_reason, exception_type, status, retry_count, staff_note,
            created_by, handled_by, created_at, updated_at, resolved_at)
        VALUES
            -- Tran Thu Ha paid via VNPay (booking_id 2, payment_id 2) but staff had to cancel
            -- her booking, so the system flagged the 80,000 VND for a pending refund review.
            (1, 2, NULL, 2, N'Tran Thu Ha', '0901000002', NULL, NULL, 'VNPay',
            80000.00, 80000.00, N'Customer requested cancellation', 'payment_paid_booking_cancelled', 'pending_review', 0,
            NULL, 1, NULL,
            DATEADD(hour, -3, SYSDATETIME()), DATEADD(hour, -3, SYSDATETIME()), NULL),

            -- Nguyen Minh Anh already checked in (booking_id 3, payment_id 3) but there was
            -- an issue with the slot. Manager flagged it for manual review.
            (2, 3, NULL, 3, N'Nguyen Minh Anh', '0901000001', NULL, NULL, 'VNPay',
            100000.00, 100000.00, N'Slot conflicted during check-in', 'checked_in_refund_review', 'manual_required', 0,
            N'Customer checked in but slot assignment conflicted. Holding for manager decision.',
            2, NULL,
            DATEADD(day, -1, SYSDATETIME()), DATEADD(hour, -5, SYSDATETIME()), NULL);

        SET IDENTITY_INSERT dbo.Refund_exception OFF;
    END
    GO


    -- Integrated from 2026-07-08_pricing_and_payment_status_updates.sql

    IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'MIN_PARKING_FEE')
    BEGIN
        INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('MIN_PARKING_FEE', '0');
    END
    GO

    IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'OVERDUE_FEE_PER_HOUR')
    BEGIN
        INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('OVERDUE_FEE_PER_HOUR', '50000');
    END
    GO

    UPDATE dbo.Payment
    SET status = LOWER(LTRIM(RTRIM(status)))
    WHERE status IS NOT NULL;
    GO

    UPDATE dbo.Payment
    SET status = 'canceled'
    WHERE status IN ('cancelled', 'cancel');
    GO

    UPDATE dbo.Payment
    SET status = 'failed'
    WHERE status IN ('error', 'fail');
    GO

    UPDATE dbo.Payment
    SET status = 'pending'
    WHERE status NOT IN ('pending', 'paid', 'failed', 'canceled', 'refunded', 'Verified', 'Collected', 'Pending', 'success', 'completed');
    GO

    -- Normalize legacy 'paid'/'completed'/'success' → 'Verified' for consistency
    UPDATE dbo.Payment
    SET status = 'Verified'
    WHERE LOWER(LTRIM(RTRIM(status))) IN ('paid', 'completed', 'success');
    GO

    -- Normalize legacy 'pending' casing
    UPDATE dbo.Payment
    SET status = 'Pending'
    WHERE LOWER(LTRIM(RTRIM(status))) = 'pending';
    GO

    IF NOT EXISTS (SELECT 1 FROM dbo.Payment_method WHERE LOWER(method_name) = 'vnpay')
    BEGIN
        INSERT INTO dbo.Payment_method (method_name, is_active) VALUES ('VNPay', 1);
    END
    GO

    IF NOT EXISTS (SELECT 1 FROM dbo.Payment_method WHERE LOWER(method_name) = 'cash')
    BEGIN
        INSERT INTO dbo.Payment_method (method_name, is_active) VALUES ('Cash', 1);
    END
    GO

    /* Configure the three operational edge cases introduced on 2026-07-16. */
    IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'EARLY_CHECK_IN_MINUTES')
    BEGIN
        INSERT INTO dbo.SystemConfig (config_key, config_value)
        VALUES ('EARLY_CHECK_IN_MINUTES', '30');
    END
    ELSE
    BEGIN
        UPDATE dbo.SystemConfig
        SET config_value = '30', updated_at = SYSDATETIME()
        WHERE config_key = 'EARLY_CHECK_IN_MINUTES';
    END;

    IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'GRACE_PERIOD_MINUTES')
    BEGIN
        INSERT INTO dbo.SystemConfig (config_key, config_value)
        VALUES ('GRACE_PERIOD_MINUTES', '30');
    END
    ELSE
    BEGIN
        UPDATE dbo.SystemConfig
        SET config_value = '30', updated_at = SYSDATETIME()
        WHERE config_key = 'GRACE_PERIOD_MINUTES';
    END;

    IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'FREE_CANCELLATION_MINUTES')
    BEGIN
        INSERT INTO dbo.SystemConfig (config_key, config_value)
        VALUES ('FREE_CANCELLATION_MINUTES', '60');
    END
    ELSE
    BEGIN
        UPDATE dbo.SystemConfig
        SET config_value = '60', updated_at = SYSDATETIME()
        WHERE config_key = 'FREE_CANCELLATION_MINUTES';
    END;

    -- Booking lead time configuration (idempotent)
    IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'BOOKING_LEAD_MINUTES')
    BEGIN
        INSERT INTO dbo.SystemConfig (config_key, config_value)
        VALUES ('BOOKING_LEAD_MINUTES', '15');
    END;

    IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'BOOKING_UI_BUFFER_MINUTES')
    BEGIN
        INSERT INTO dbo.SystemConfig (config_key, config_value)
        VALUES ('BOOKING_UI_BUFFER_MINUTES', '5');
    END;

    IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'BOOKING_TURNAROUND_BUFFER_MINUTES')
    BEGIN
        INSERT INTO dbo.SystemConfig (config_key, config_value)
        VALUES ('BOOKING_TURNAROUND_BUFFER_MINUTES', '5');
    END;

    -- The exception type itself is stored as varchar and requires no schema change.
    -- Supported new values:
    --   no_show
    --   late_exit_slot_overlap
    --   wrong_vehicle_size

    -- =====================================================================
    -- 12. Monthly Pass Plans & Monthly Passes Seed Data + Account Linking
    -- =====================================================================
    SET IDENTITY_INSERT dbo.Monthly_pass_plan ON;
    INSERT INTO dbo.Monthly_pass_plan (plan_id, plan_name, vehicle_type_id, area_id, monthly_price, description, is_active) VALUES
    (1, N'Monthly Motorbike Pass', 1, NULL, 150000.00, N'Monthly pass for motorbikes, valid across all building floors', 1),
    (2, N'Monthly Sedan Pass', 2, 3, 1200000.00, N'Monthly pass for 4-5 seat sedans', 1),
    (3, N'Monthly SUV / Truck Pass', 3, 5, 1800000.00, N'Monthly pass for SUVs and large vehicles', 1);
    SET IDENTITY_INSERT dbo.Monthly_pass_plan OFF;

    SET IDENTITY_INSERT dbo.Monthly_pass ON;
    INSERT INTO dbo.Monthly_pass (pass_id, pass_code, customer_id, plan_id, license_plate, vehicle_type_id, start_date, end_date, price_paid, total_paid, status, payment_method_id) VALUES
    (1, 'MP-202608-0001', 2, 2, '30G-456.78', 2, DATEADD(day, -10, SYSDATETIME()), DATEADD(day, 20, SYSDATETIME()), 1200000.00, 1200000.00, 'ACTIVE', 2),
    (2, 'MP-202607-0002', 13, 3, '47C-230.76', 3, DATEADD(day, -35, SYSDATETIME()), DATEADD(day, -5, SYSDATETIME()), 1800000.00, 1800000.00, 'EXPIRED', 2),
    (3, 'MP-202608-0003', 9, 1, '47T-234.56', 1, DATEADD(day, -2, SYSDATETIME()), DATEADD(day, 28, SYSDATETIME()), 150000.00, 150000.00, 'ACTIVE', 1);
    SET IDENTITY_INSERT dbo.Monthly_pass OFF;
    GO

    -- Link existing Bookings and Feedbacks to Customer Accounts by matching Phone or Email
    UPDATE b
    SET b.customer_id = c.customer_id
    FROM dbo.Booking b
    JOIN dbo.Customer c ON b.customer_phone = c.phone OR b.customer_email = c.email
    WHERE b.customer_id IS NULL;

    UPDATE f
    SET f.customer_id = c.customer_id
    FROM dbo.Feedback f
    JOIN dbo.Customer c ON f.phone = c.phone OR f.email = c.email
    WHERE f.customer_id IS NULL;
    GO

    -- =====================================================================
    -- 13. Blacklist Seed Data
    -- =====================================================================
    IF EXISTS (SELECT 1 FROM dbo.Staff WHERE staff_id = 5)
    AND NOT EXISTS (
        SELECT 1
        FROM dbo.Blacklist
        WHERE email_normalized = 'tungduongcgz@icloud.com'
            OR license_plate_normalized = '60AA12345'
    )
    BEGIN
        INSERT INTO dbo.Blacklist
            (customer_name, email, license_plate, reason,
            created_by_staff_id, created_at, updated_by_staff_id, updated_at)
        VALUES
            (N'Duong', 'tungduongcgz@icloud.com', '60AA12345', N'Vi phạm nội quy bãi đỗ',
            5, SYSDATETIME(), 5, SYSDATETIME());
    END;
    GO

