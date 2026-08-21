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
    IF OBJECT_ID('dbo.FeedbackAttachment', 'U') IS NOT NULL BEGIN DELETE FROM dbo.FeedbackAttachment; DBCC CHECKIDENT ('dbo.FeedbackAttachment', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Feedback', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Feedback; DBCC CHECKIDENT ('dbo.Feedback', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Payment', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Payment; DBCC CHECKIDENT ('dbo.Payment', RESEED, 0); END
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
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('OVERSTAY_PAYMENT_DEADLINE_DAYS', '7');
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
    INSERT INTO [dbo].[Vehicle_type] ([vehicle_type_id],[type_name],[price_per_hour],[price_per_day],[description],[created_at]) VALUES (1, N'Motorbike', 4000.0, 20000.0, N'Standard two-wheel motorbike/scooter', '2026-07-01 07:00:00')
    INSERT INTO [dbo].[Vehicle_type] ([vehicle_type_id],[type_name],[price_per_hour],[price_per_day],[description],[created_at]) VALUES (2, N'Sedan', 6000.0, 40000.0, N'Standard 4-seat or 5-seat sedan car', '2026-07-01 07:00:00')
    INSERT INTO [dbo].[Vehicle_type] ([vehicle_type_id],[type_name],[price_per_hour],[price_per_day],[description],[created_at]) VALUES (3, N'SUV', 7000.0, 50000.0, N'SUV or large vehicle', GETDATE())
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
    INSERT INTO [dbo].[Building] ([building_id],[code],[name],[address],[status],[created_at]) VALUES
    (1, 'B01', N'Parking Building 1', N'123 Central Boulevard, District 1, HCMC', 'ACTIVE', '2026-07-01 07:00:00'),
    (2, 'B02', N'Parking Building 2', N'456 Nguyen Van Linh Boulevard, District 7, HCMC', 'ACTIVE', GETDATE());
    SET IDENTITY_INSERT [dbo].[Building] OFF;
    GO

    -- =====================================================================
    -- 4.5. Floor (FL-1 and FL-2 created at 2026-07-01 07:05:00; FL-3 housing SUV created at execution time;
    --       FL2-1..FL2-4 for Building 2 created at execution time)
    -- =====================================================================
    SET IDENTITY_INSERT [dbo].[Floor] ON;
    INSERT INTO [dbo].[Floor] ([floor_id],[building_id],[floor_code],[name],[description],[is_active],[created_at]) VALUES
    (1, 1, N'FL-1', N'Ground Floor', N'Main entrance and motorbike parking', 1, '2026-07-01 07:05:00'),
    (2, 1, N'FL-2', N'Second Floor', N'Sedan and compact car parking', 1, '2026-07-01 07:05:00'),
    (3, 1, N'FL-3', N'Third Floor', N'SUV and heavy vehicle parking', 1, GETDATE()),
    (4, 2, N'FL2-1', N'Motorbike Floor 1', N'Building 2 motorbike parking (zone D1)', 1, GETDATE()),
    (5, 2, N'FL2-2', N'Motorbike Floor 2', N'Building 2 motorbike parking (zone D2)', 1, GETDATE()),
    (6, 2, N'FL2-3', N'Sedan Floor', N'Building 2 sedan parking (zones E1, E2)', 1, GETDATE()),
    (7, 2, N'FL2-4', N'SUV Floor', N'Building 2 SUV parking (zone F1)', 1, GETDATE());
    SET IDENTITY_INSERT [dbo].[Floor] OFF;
    GO

    -- =====================================================================
    -- 5. Parking_area (A1..B2 created at 2026-07-01 07:10:00; C1 SUV zone created at execution time;
    --    D1..F1 for Building 2 created at execution time)
    -- =====================================================================
    SET IDENTITY_INSERT [dbo].[Parking_area] ON;
    INSERT INTO [dbo].[Parking_area] ([area_id],[area_code],[description],[vehicle_type_id],[floor_id],[is_active],[map_layout],[created_at]) VALUES
    (1, 'A1', N'Area A1 - Motorbikes', 1, 1, 1, 'MOTORBIKE_COMPACT', '2026-07-01 07:10:00'),
    (2, 'A2', N'Area A2 - Motorbikes', 1, 1, 1, 'MOTORBIKE_COMPACT', '2026-07-01 07:10:00'),
    (3, 'B1', N'Area B1 - Sedans', 2, 2, 1, 'STANDARD_CAR', '2026-07-01 07:10:00'),
    (4, 'B2', N'Area B2 - Sedans', 2, 2, 1, 'STANDARD_CAR', '2026-07-01 07:10:00'),
    (5, 'C1', N'Area C1 - SUVs/Trucks', 3, 3, 1, 'LARGE_SUV_TRUCK', DATEADD(second, 5, GETDATE())),
    (6, 'D1', N'Area D1 - Motorbikes (B2)', 1, 4, 1, 'MOTORBIKE_COMPACT', DATEADD(second, 10, GETDATE())),
    (7, 'D2', N'Area D2 - Motorbikes (B2)', 1, 5, 1, 'MOTORBIKE_COMPACT', DATEADD(second, 15, GETDATE())),
    (8, 'E1', N'Area E1 - Sedans (B2)', 2, 6, 1, 'STANDARD_CAR', DATEADD(second, 20, GETDATE())),
    (9, 'E2', N'Area E2 - Sedans (B2)', 2, 6, 1, 'STANDARD_CAR', DATEADD(second, 25, GETDATE())),
    (10, 'F1', N'Area F1 - SUVs/Trucks (B2)', 3, 7, 1, 'LARGE_SUV_TRUCK', DATEADD(second, 30, GETDATE()));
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

    -- =====================================================================
    -- 6b. Parking_slot for Building 2 (mirrors Building 1 zone/slot layout)
    --     D1, D2: 96 motorbike slots each (one per motorbike floor)
    --     E1, E2: 60 sedan slots each (single sedan floor)
    --     F1:     60 SUV slots (single SUV floor)
    -- =====================================================================
    SET IDENTITY_INSERT [dbo].[Parking_slot] ON;

    ;WITH Nums(n) AS (
        SELECT 1
        UNION ALL
        SELECT n + 1 FROM Nums WHERE n < 96
    )
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status])
    SELECT
        z.base + n.n,
        z.area_id,
        z.zone_code + '-' + RIGHT('000' + CAST(n.n AS varchar(3)), 3),
        z.slot_type,
        'Empty'
    FROM (
        SELECT 6 AS area_id, 'D1' AS zone_code, 'Motorbike' AS slot_type, 96 AS cnt, 372 AS base
        UNION ALL SELECT 7, 'D2', 'Motorbike', 96, 468
        UNION ALL SELECT 8, 'E1', 'Sedan', 60, 564
        UNION ALL SELECT 9, 'E2', 'Sedan', 60, 624
        UNION ALL SELECT 10, 'F1', 'SUV', 60, 684
    ) z
    JOIN Nums n ON n.n <= z.cnt
    OPTION (MAXRECURSION 100);

    SET IDENTITY_INSERT [dbo].[Parking_slot] OFF;
    GO

    -- Synchronize slot created_at timestamps with facility container hierarchy:
    -- Non-SUV slots (Areas 1 to 4) inherit parent zone creation time ('2026-07-01 07:15:00')
    UPDATE [dbo].[Parking_slot]
    SET [created_at] = '2026-07-01 07:15:00'
    WHERE [area_id] IN (1, 2, 3, 4);
    GO

    -- SUV slots (Area 5) created at execution time with parent Zone C1
    UPDATE [dbo].[Parking_slot]
    SET [created_at] = DATEADD(second, 10, GETDATE())
    WHERE [area_id] = 5;
    GO

    -- Building 2 slots (Areas 6 to 10) created at execution time with their zones
    UPDATE [dbo].[Parking_slot]
    SET [created_at] = DATEADD(second, 35, GETDATE())
    WHERE [area_id] IN (6, 7, 8, 9, 10);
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
    -- 8. Bookings (Times aligned: majority tomorrow 10:30-14:00, with historical and future sets)
    -- =====================================================================
    SET IDENTITY_INSERT dbo.Booking ON;
    INSERT INTO dbo.Booking
        (booking_id, customer_name, customer_email, license_plate,
        vehicle_type_id, slot_id, target_time, departure_time, created_at, status,
        payment_method, vnpay_txn_ref, cancellation_reason, edit_reason)
    VALUES
    -- Today Peak Block (10:30 - 14:00 today)
    (1, N'Nguyen Minh Anh', 'baondq47@gmail.com', '51A-123.45', 1, 1, DATEADD(minute, 30, DATEADD(hour, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (2, N'Tran Thu Ha', 'phamankhangcm@gmail.com', '30G-456.78', 1, 2, DATEADD(minute, 45, DATEADD(hour, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (3, N'Le Quang Huy', 'quocbaophulong@gmail.com', '59P2-789.01', 1, 3, DATEADD(minute, 0, DATEADD(hour, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'needs-review', 'Cash', NULL, NULL, N'Demo booking requires staff review.'),
    (4, N'Pham Tung Duong', 'dphamtung123@gmail.com', '43A-234.56', 1, 4, DATEADD(minute, 15, DATEADD(hour, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (5, N'Vo Ngoc Lan', 'ngoclan@gmail.com', '92F1-567.89', 1, 5, DATEADD(minute, 30, DATEADD(hour, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'canceled', 'Cash', NULL, N'Customer requested cancellation.', NULL),
    (6, N'Dang Thanh Nam', 'thanhnam@gmail.com', '60C-345.67', 1, 6, DATEADD(minute, 45, DATEADD(hour, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (7, N'Bui Mai Phuong', 'maiphuong@gmail.com', '37K1-678.90', 1, 7, DATEADD(minute, 0, DATEADD(hour, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'pending-approval', 'Cash', NULL, NULL, NULL),
    (8, N'Hoang Duc Long', 'duclong@gmail.com', '29H-901.23', 1, 8, DATEADD(minute, 15, DATEADD(hour, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (9, N'Nguyen Kim Oanh', 'kimoanh@gmail.com', '47T-234.56', 1, 9, DATEADD(minute, 30, DATEADD(hour, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'occupied', 'Cash', NULL, NULL, NULL),
    (10, N'Ta Minh Khoa', 'minhkhoa@gmail.com', '88A-567.89', 1, 10, DATEADD(minute, 45, DATEADD(hour, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (11, N'Ho Hoang Phuong', 'hoangphuong@gmail.com', '15A-719.93', 1, 14, DATEADD(minute, 0, DATEADD(hour, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (12, N'Ho Kim Linh', 'kimlinh@gmail.com', '70A-909.60', 1, 27, DATEADD(minute, 15, DATEADD(hour, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (13, N'Ngo Van Phong', 'vanphong@gmail.com', '47C-230.76', 3, 313, DATEADD(minute, 30, DATEADD(hour, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (14, N'Nguyen Duc Trang', 'ductrang@gmail.com', '94A-365.63', 3, 314, DATEADD(minute, 45, DATEADD(hour, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (15, N'Ly Huu Bao', 'huubao@gmail.com', '23C-558.86', 2, 193, DATEADD(minute, 0, DATEADD(hour, 14, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (16, N'Ngo Minh Tuan', 'minhtuan@gmail.com', '69C-401.54', 2, 194, DATEADD(minute, 30, DATEADD(hour, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (17, N'Pham Kim Nam', 'kimnam@gmail.com', '23C-773.33', 1, 20, DATEADD(minute, 45, DATEADD(hour, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (18, N'Nguyen Mai Bao', 'maibao@gmail.com', '12C-493.49', 1, 26, DATEADD(minute, 15, DATEADD(hour, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (19, N'Nguyen Minh Hien', 'minhhien@gmail.com', '69A-229.16', 1, 30, DATEADD(minute, 30, DATEADD(hour, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (20, N'Nguyen Thi Bao', 'thibao@gmail.com', '41C-846.95', 2, 195, DATEADD(minute, 0, DATEADD(hour, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (21, N'Do Xuan Kien', 'xuankien@gmail.com', '26C-306.79', 1, 5, DATEADD(minute, 15, DATEADD(hour, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (22, N'Ho Gia Long', 'gialong@gmail.com', '73A-902.32', 2, 196, DATEADD(minute, 30, DATEADD(hour, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (23, N'Ho Xuan Long', 'xuanlong@gmail.com', '27C-273.87', 1, 33, DATEADD(minute, 45, DATEADD(hour, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (24, N'Bui Quang Lan', 'quanglan@gmail.com', '21C-435.21', 3, 315, DATEADD(minute, 0, DATEADD(hour, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (25, N'Ly Gia Nam', 'gianam@gmail.com', '14C-840.60', 3, 316, DATEADD(minute, 15, DATEADD(hour, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'canceled', 'Cash', NULL, N'Customer requested cancellation.', NULL),
    (26, N'Dang Minh Huy', 'minhhuy@gmail.com', '54A-808.86', 1, 31, DATEADD(minute, 30, DATEADD(hour, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (27, N'Phan Thanh Khoa', 'thanhkhoa@gmail.com', '30C-874.45', 2, 197, DATEADD(minute, 45, DATEADD(hour, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (28, N'Le Minh Ha', 'minhha@gmail.com', '38C-579.69', 1, 43, DATEADD(minute, 0, DATEADD(hour, 14, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (29, N'Ho Thanh Oanh', 'thanhoanh@gmail.com', '39A-922.71', 1, 25, DATEADD(minute, 15, DATEADD(hour, 14, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (30, N'Ho Kim Huyen', 'kimhuyen@gmail.com', '35A-531.93', 2, 198, DATEADD(minute, 30, DATEADD(hour, 14, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (31, N'Ly Xuan Trang', 'xuantrang@gmail.com', '86A-974.77', 2, 199, DATEADD(minute, 30, DATEADD(hour, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (32, N'Bui Minh Lan', 'minhlan@gmail.com', '70A-490.16', 1, 19, DATEADD(minute, 45, DATEADD(hour, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (33, N'Ngo Thu Dat', 'thudat@gmail.com', '40C-793.25', 1, 31, DATEADD(minute, 15, DATEADD(hour, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (34, N'Ly Thu Hien', 'thuhien@gmail.com', '41C-109.40', 1, 4, DATEADD(minute, 30, DATEADD(hour, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (35, N'Ly Thu Ha', 'thuha@gmail.com', '24A-688.11', 3, 317, DATEADD(minute, 0, DATEADD(hour, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (36, N'Phan Duc Phat', 'ducphat@gmail.com', '52A-410.16', 1, 7, DATEADD(minute, 15, DATEADD(hour, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (37, N'Bui Minh Long', 'minhlong@gmail.com', '57C-463.65', 1, 41, DATEADD(minute, 30, DATEADD(hour, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (38, N'Bui Van Khoa', 'vankhoa@gmail.com', '83A-866.12', 1, 40, DATEADD(minute, 45, DATEADD(hour, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (39, N'Le Minh Trang', 'minhtrang@gmail.com', '25A-187.95', 3, 318, DATEADD(minute, 0, DATEADD(hour, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (40, N'Dang Van Long', 'vanlong@gmail.com', '78C-741.17', 3, 319, DATEADD(minute, 15, DATEADD(hour, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (41, N'Le Quang Huyen', 'quanghuyen@gmail.com', '97C-911.18', 2, 200, DATEADD(minute, 30, DATEADD(hour, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (42, N'Tran Thu Linh', 'thulinh@gmail.com', '40C-206.12', 1, 19, DATEADD(minute, 45, DATEADD(hour, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (43, N'Phan Thanh Huy', 'thanhhuy@gmail.com', '45C-696.60', 1, 28, DATEADD(minute, 0, DATEADD(hour, 14, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (44, N'Phan Minh Huyen', 'minhhuyen@gmail.com', '45A-202.72', 3, 320, DATEADD(minute, 15, DATEADD(hour, 14, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (45, N'Tran Duc Nam', 'ducnam@gmail.com', '42C-948.69', 3, 321, DATEADD(minute, 30, DATEADD(hour, 14, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'canceled', 'Cash', NULL, N'Customer requested cancellation.', NULL),
    (46, N'Vu Thu Tuan', 'thutuan@gmail.com', '47A-278.63', 1, 47, DATEADD(minute, 30, DATEADD(hour, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (47, N'Pham Duc Oanh', 'ducoanh@gmail.com', '68C-808.87', 2, 201, DATEADD(minute, 45, DATEADD(hour, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (48, N'Pham Mai Hien', 'maihien@gmail.com', '57A-334.73', 3, 322, DATEADD(minute, 0, DATEADD(hour, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (49, N'Pham Quang Nam', 'quangnam@gmail.com', '54C-454.78', 2, 202, DATEADD(minute, 15, DATEADD(hour, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (50, N'Tran Thi Long', 'thilong@gmail.com', '10A-260.18', 3, 323, DATEADD(minute, 30, DATEADD(hour, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),

    -- Historical Past Block (1 to 7 days ago)
    (51, N'Tran Minh Lan', 'minhlan@gmail.com', '79C-508.97', 2, 203, DATEADD(day, -7, DATEADD(hour, 8, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'completed', 'Cash', NULL, NULL, NULL),
    (52, N'Tran Quang Linh', 'quanglinh@gmail.com', '66A-280.55', 3, 324, DATEADD(day, -6, DATEADD(hour, 9, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'completed', 'Cash', NULL, NULL, NULL),
    (53, N'Ho Ngoc Lan', 'ngoclan@gmail.com', '96C-316.41', 1, 49, DATEADD(day, -5, DATEADD(hour, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'completed', 'Cash', NULL, NULL, NULL),
    (54, N'Tran Kim Huy', 'kimhuy@gmail.com', '56A-873.56', 2, 204, DATEADD(day, -4, DATEADD(hour, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'completed', 'VNPay', NULL, NULL, NULL),
    (55, N'Pham Thanh Huyen', 'thanhhuyen@gmail.com', '39C-374.74', 1, 21, DATEADD(day, -3, DATEADD(hour, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'completed', 'Cash', NULL, NULL, NULL),
    (56, N'Do Mai Huyen', 'maihuyen@gmail.com', '75A-931.60', 1, 22, DATEADD(day, -2, DATEADD(hour, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'completed', 'Cash', NULL, NULL, NULL),
    (57, N'Bui Kim Kien', 'kimkien@gmail.com', '86C-190.55', 1, 43, DATEADD(day, -1, DATEADD(hour, 14, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'completed', 'VNPay', NULL, NULL, NULL),
    (58, N'Le Kim Ha', 'kimha@gmail.com', '34A-348.55', 2, 205, DATEADD(day, -1, DATEADD(hour, 15, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'completed', 'VNPay', NULL, NULL, NULL),
    (59, N'Ho Ngoc Lan', 'ngoclan@gmail.com', '71A-208.79', 3, 325, DATEADD(day, -1, DATEADD(hour, 16, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'completed', 'VNPay', NULL, NULL, NULL),
    (60, N'Ngo Duc Thao', 'ducthao@gmail.com', '34C-615.69', 1, 4, DATEADD(day, -1, DATEADD(hour, 17, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'completed', 'VNPay', NULL, NULL, NULL),

    -- Future Schedule Block (Tomorrow through Next Week)
    (61, N'Phan Ngoc Kien', 'ngockien@gmail.com', '70A-294.84', 3, 326, DATEADD(day, 1, DATEADD(hour, 9, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (62, N'Tran Minh Bao', 'minhbao@gmail.com', '52A-462.13', 2, 206, DATEADD(day, 1, DATEADD(hour, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'canceled', 'Cash', NULL, N'Customer requested cancellation.', NULL),
    (63, N'Dang Minh Hien', 'minhhien@gmail.com', '25C-798.52', 1, 10, DATEADD(day, 1, DATEADD(hour, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (64, N'Ngo Huu Oanh', 'huuoanh@gmail.com', '23A-899.68', 2, 207, DATEADD(day, 1, DATEADD(hour, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (65, N'Bui Duc Tuan', 'ductuan@gmail.com', '31A-499.32', 3, 327, DATEADD(day, 2, DATEADD(hour, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (66, N'Nguyen Ngoc Phat', 'ngocphat@gmail.com', '90A-207.77', 3, 328, DATEADD(day, 2, DATEADD(hour, 14, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (67, N'Nguyen Hoang Linh', 'hoanglinh@gmail.com', '78C-184.59', 2, 208, DATEADD(day, 3, DATEADD(hour, 8, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (68, N'Dang Kim Lan', 'kimlan@gmail.com', '40C-287.80', 2, 209, DATEADD(day, 3, DATEADD(hour, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (69, N'Vu Hoang Oanh', 'hoangoanh@gmail.com', '43A-668.71', 2, 210, DATEADD(day, 4, DATEADD(hour, 9, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (70, N'Vu Quang Phuong', 'quangphuong@gmail.com', '58C-287.52', 2, 211, DATEADD(day, 4, DATEADD(hour, 14, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (71, N'Bui Quang Lan', 'quanglan@gmail.com', '62C-749.38', 3, 329, DATEADD(day, 5, DATEADD(hour, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (72, N'Le Thi Phuong', 'thiphuong@gmail.com', '37C-271.20', 1, 7, DATEADD(day, 5, DATEADD(hour, 15, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (73, N'Tran Duc Phong', 'ducphong@gmail.com', '58A-780.34', 1, 36, DATEADD(day, 6, DATEADD(hour, 9, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (74, N'Vu Thanh Trang', 'thanhtrang@gmail.com', '18A-537.74', 3, 330, DATEADD(day, 6, DATEADD(hour, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (75, N'Tran Thanh Khoa', 'thanhkhoa@gmail.com', '36C-956.26', 2, 212, DATEADD(day, 7, DATEADD(hour, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (76, N'Ngo Gia Phat', 'giaphat@gmail.com', '32A-553.50', 2, 213, DATEADD(day, 7, DATEADD(hour, 15, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (77, N'Tran Mai Hien', 'maihien@gmail.com', '37C-529.40', 3, 331, DATEADD(day, 8, DATEADD(hour, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (78, N'Le Kim Dat', 'kimdat@gmail.com', '69C-780.39', 1, 37, DATEADD(day, 8, DATEADD(hour, 14, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (79, N'Le Thu Long', 'thulong@gmail.com', '10C-805.11', 2, 214, DATEADD(day, 9, DATEADD(hour, 9, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (80, N'Ho Hoang Bao', 'hoangbao@gmail.com', '70C-703.54', 3, 332, DATEADD(day, 10, DATEADD(hour, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME))), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL);
    SET IDENTITY_INSERT dbo.Booking OFF;
    UPDATE dbo.Booking SET departure_time = DATEADD(hour, 2, target_time) WHERE departure_time IS NULL;
    GO

    -- =====================================================================
    -- 9. Synchronize Parking_slot status with Bookings
    -- Reset all slots to Empty first so no stale Occupied/Reserved states survive a re-run;
    -- status will be set exclusively from real booking/ticket data below.
    -- =====================================================================
    UPDATE dbo.Parking_slot SET status = 'Empty'
        WHERE status NOT IN ('Maintenance', 'Removed', 'Disabled');
    UPDATE dbo.Parking_slot SET status = 'Maintenance' WHERE slot_id IN (372, 744);
    -- Reserve only slots that have active future bookings (tomorrow onwards)
    UPDATE dbo.Parking_slot SET status = 'Reserved' WHERE slot_id IN (1, 4, 6, 8, 373, 376, 378, 380);
    GO

    -- =====================================================================
    -- 9.5. Customers (Seed customer accounts matching vehicles and bookings)
    -- =====================================================================
    SET IDENTITY_INSERT dbo.Customer ON;
    INSERT INTO dbo.Customer (customer_id, name, email, password_hash, identity_card, address, status, failed_attempts) VALUES
    (1, N'Nguyen Minh Anh', 'baondq47@gmail.com', '987654', '079090000001', N'Ho Chi Minh City', 'ACTIVE', 0),
    (2, N'Tran Thu Ha', 'phamankhangcm@gmail.com', '987654', '079090000002', N'Ho Chi Minh City', 'ACTIVE', 0),
    (3, N'Le Quang Huy', 'quocbaophulong@gmail.com', '987654', '079090000003', N'Ho Chi Minh City', 'ACTIVE', 0),
    (4, N'Pham Tung Duong', 'dphamtung123@gmail.com', '987654', '079090000004', N'Ho Chi Minh City', 'ACTIVE', 0),
    (5, N'Vo Ngoc Lan', 'ngoclan@gmail.com', '987654', '079090000005', N'Ho Chi Minh City', 'ACTIVE', 0),
    (6, N'Dang Thanh Nam', 'thanhnam@gmail.com', '987654', '079090000006', N'Ho Chi Minh City', 'ACTIVE', 0),
    (7, N'Bui Mai Phuong', 'maiphuong@gmail.com', '987654', '079090000007', N'Ho Chi Minh City', 'ACTIVE', 0),
    (8, N'Hoang Duc Long', 'duclong@gmail.com', '987654', '079090000008', N'Ho Chi Minh City', 'ACTIVE', 0),
    (9, N'Nguyen Kim Oanh', 'kimoanh@gmail.com', '987654', '079090000009', N'Ho Chi Minh City', 'ACTIVE', 0),
    (10, N'Ta Minh Khoa', 'minhkhoa@gmail.com', '987654', '079090000010', N'Ho Chi Minh City', 'ACTIVE', 0),
    (11, N'Ho Hoang Phuong', 'hoangphuong@gmail.com', '987654', '079090000011', N'Ho Chi Minh City', 'ACTIVE', 0),
    (12, N'Ho Kim Linh', 'kimlinh@gmail.com', '987654', '079090000012', N'Ho Chi Minh City', 'ACTIVE', 0),
    (13, N'Ngo Van Phong', 'vanphong@gmail.com', '987654', '079090000013', N'Ho Chi Minh City', 'ACTIVE', 0),
    (14, N'Nguyen Duc Trang', 'ductrang@gmail.com', '987654', '079090000014', N'Ho Chi Minh City', 'ACTIVE', 0),
    (15, N'Ly Huu Bao', 'huubao@gmail.com', '987654', '079090000015', N'Ho Chi Minh City', 'ACTIVE', 0),
    (16, N'Ngo Minh Tuan', 'minhtuan@gmail.com', '987654', '079090000016', N'Ho Chi Minh City', 'ACTIVE', 0),
    (17, N'Pham Kim Nam', 'kimnam@gmail.com', '987654', '079090000017', N'Ho Chi Minh City', 'ACTIVE', 0),
    (18, N'Nguyen Mai Bao', 'maibao@gmail.com', '987654', '079090000018', N'Ho Chi Minh City', 'ACTIVE', 0),
    (19, N'Nguyen Minh Hien', 'minhhien@gmail.com', '987654', '079090000019', N'Ho Chi Minh City', 'ACTIVE', 0),
    (20, N'Nguyen Van Hung', 'vanhung@gmail.com', '987654', '079090000020', N'Ho Chi Minh City', 'ACTIVE', 0),
    (21, N'Tran Thi Mai', 'thimai@gmail.com', '987654', '079090000021', N'Ho Chi Minh City', 'ACTIVE', 0),
    (22, N'Le Van Thanh', 'vanthanh@gmail.com', '987654', '079090000022', N'Ho Chi Minh City', 'ACTIVE', 0),
    (23, N'Pham Quoc Bao', 'quocbao@gmail.com', '987654', '079090000023', N'Ho Chi Minh City', 'ACTIVE', 0),
    (24, N'Hoang Thi Lan', 'thilan@gmail.com', '987654', '079090000024', N'Ho Chi Minh City', 'ACTIVE', 0),
    (25, N'Dang Van Duc', 'vanduc@gmail.com', '987654', '079090000025', N'Ho Chi Minh City', 'ACTIVE', 0),
    (26, N'Bui Thi Nga', 'thinga@gmail.com', '987654', '079090000026', N'Ho Chi Minh City', 'ACTIVE', 0),
    (27, N'Ngo Duc Anh', 'ducanh@gmail.com', '987654', '079090000027', N'Ho Chi Minh City', 'ACTIVE', 0),
    (28, N'Do Van Minh', 'vanminh@gmail.com', '987654', '079090000028', N'Ho Chi Minh City', 'ACTIVE', 0),
    (29, N'Vo Thi Thao', 'thithao@gmail.com', '987654', '079090000029', N'Ho Chi Minh City', 'ACTIVE', 0),
    (30, N'Ly Van Phuc', 'vanphuc@gmail.com', '987654', '079090000030', N'Ho Chi Minh City', 'ACTIVE', 0),
    (31, N'Ta Thi Ngoc', 'thingoc@gmail.com', '987654', '079090000031', N'Ho Chi Minh City', 'ACTIVE', 0),
    (32, N'Hoang Van Cuong', 'vancuong@gmail.com', '987654', '079090000032', N'Ho Chi Minh City', 'ACTIVE', 0),
    (33, N'Dinh Van Tai', 'vantai@gmail.com', '987654', '079090000033', N'Ho Chi Minh City', 'ACTIVE', 0),
    (34, N'Trinh Thi Yen', 'thiyen@gmail.com', '987654', '079090000034', N'Ho Chi Minh City', 'ACTIVE', 0),
    (35, N'Mai Van Son', 'vanson@gmail.com', '987654', '079090000035', N'Ho Chi Minh City', 'ACTIVE', 0),
    (36, N'Vuong Thi Quyen', 'thiquyen@gmail.com', '987654', '079090000036', N'Ho Chi Minh City', 'ACTIVE', 0),
    (37, N'Phan Van Trung', 'vantrung@gmail.com', '987654', '079090000037', N'Ho Chi Minh City', 'ACTIVE', 0),
    (38, N'Duong Thi Huong', 'thihuong@gmail.com', '987654', '079090000038', N'Ho Chi Minh City', 'ACTIVE', 0),
    (39, N'Cao Van Luan', 'vanluan@gmail.com', '987654', '079090000039', N'Ho Chi Minh City', 'ACTIVE', 0),
    (40, N'Dam Thi Nhung', 'thinhung@gmail.com', '987654', '079090000040', N'Ho Chi Minh City', 'ACTIVE', 0),
    (41, N'Trieu Van Nam', 'vannam@gmail.com', '987654', '079090000041', N'Ho Chi Minh City', 'ACTIVE', 0),
    (42, N'Ha Thi My', 'thimy@gmail.com', '987654', '079090000042', N'Ho Chi Minh City', 'ACTIVE', 0),
    (43, N'Chau Van Phuoc', 'vanphuoc@gmail.com', '987654', '079090000043', N'Ho Chi Minh City', 'ACTIVE', 0),
    (44, N'Kieu Thi Ngan', 'thingan@gmail.com', '987654', '079090000044', N'Ho Chi Minh City', 'ACTIVE', 0),
    (45, N'Luong Van Quy', 'vanquy@gmail.com', '987654', '079090000045', N'Ho Chi Minh City', 'ACTIVE', 0),
    (46, N'Ninh Thi Sang', 'thisang@gmail.com', '987654', '079090000046', N'Ho Chi Minh City', 'ACTIVE', 0),
    (47, N'Ong Van Tan', 'vantan@gmail.com', '987654', '079090000047', N'Ho Chi Minh City', 'ACTIVE', 0),
    (48, N'Phi Thi Thuy', 'thithuy@gmail.com', '987654', '079090000048', N'Ho Chi Minh City', 'ACTIVE', 0),
    (49, N'Quach Van Tien', 'vantien@gmail.com', '987654', '079090000049', N'Ho Chi Minh City', 'ACTIVE', 0),
    (50, N'To Thi Uyen', 'thiuyen@gmail.com', '987654', '079090000050', N'Ho Chi Minh City', 'ACTIVE', 0);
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
    INSERT INTO dbo.Ticket (ticket_id, booking_id, vehicle_id, entry_time, check_out_time,
        check_in_by, check_out_by, license_plate_snapshot, qr_code, status) VALUES
    (1, 2, 1, DATEADD(hour, -5, SYSDATETIME()), DATEADD(hour, -1, SYSDATETIME()), 1, 1, '30G-456.78', 'qr_001', 'checked-out'),
    (2, 9, 2, DATEADD(hour, -10, SYSDATETIME()), DATEADD(hour, -2, SYSDATETIME()), 2, 2, '47T-234.56', 'qr_002', 'checked-out'),
    (3, 10, 3, DATEADD(day, -1, SYSDATETIME()), DATEADD(hour, -5, SYSDATETIME()), 3, 3, '88A-567.89', 'qr_003', 'checked-out'),
    (4, 11, 4, DATEADD(day, -2, SYSDATETIME()), DATEADD(day, -2, DATEADD(hour, 4, SYSDATETIME())), 3, 5, '15A-719.93', 'qr_004', 'checked-out'),
    (5, 12, 5, DATEADD(day, -3, SYSDATETIME()), DATEADD(day, -3, DATEADD(hour, 7, SYSDATETIME())), 5, 6, '70A-909.60', 'qr_005', 'checked-out'),
    (6, 13, 6, DATEADD(day, -4, SYSDATETIME()), DATEADD(day, -4, DATEADD(hour, 10, SYSDATETIME())), 6, 7, '47C-230.76', 'qr_006', 'checked-out'),
    (7, 14, 7, DATEADD(day, -5, SYSDATETIME()), DATEADD(day, -5, DATEADD(hour, 6, SYSDATETIME())), 7, 3, '94A-365.63', 'qr_007', 'checked-out'),
    (8, 15, 8, DATEADD(day, -6, SYSDATETIME()), DATEADD(day, -6, DATEADD(hour, 8, SYSDATETIME())), 3, 5, '23C-558.86', 'qr_008', 'checked-out'),
    (9, 16, 9, DATEADD(day, -7, SYSDATETIME()), DATEADD(day, -7, DATEADD(hour, 3, SYSDATETIME())), 5, 6, '69C-401.54', 'qr_009', 'checked-out'),
    (10, 17, 10, DATEADD(day, -8, SYSDATETIME()), DATEADD(day, -8, DATEADD(hour, 5, SYSDATETIME())), 6, 7, '23C-773.33', 'qr_010', 'checked-out'),
    (11, 18, 11, DATEADD(hour, -4, SYSDATETIME()), NULL, 7, NULL, '12C-493.49', 'qr_011', 'active'),
    (12, 19, 12, DATEADD(hour, -2, SYSDATETIME()), NULL, 3, NULL, '69A-229.16', 'qr_012', 'active');
    SET IDENTITY_INSERT dbo.Ticket OFF;

    UPDATE dbo.Booking SET status = 'completed' WHERE booking_id IN (2, 9, 10, 11, 12, 13, 14, 15, 16, 17);
    UPDATE dbo.Booking SET status = 'occupied' WHERE booking_id IN (18, 19);
    UPDATE dbo.Parking_slot SET status = 'Occupied' WHERE slot_id IN (26, 30);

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
    -- 11. Feedback (74 samples: 56 from registered customers, 18 from guests)
    --     Statuses spread across Open / Processing / Confirmed / Rejected.
    --     ~20% of feedbacks (15 rows) have file attachments (section 11b).
    -- =====================================================================
    SET IDENTITY_INSERT dbo.Feedback ON;
    INSERT INTO dbo.Feedback
        (feedback_id, customer_name, email, license_plate, feedback_type, content, created_at, status, staff_note, severity, customer_id)
    VALUES
        (1, N'Nguyen Minh Anh', 'baondq47@gmail.com', '51A-123.45', 'Wrong Fee', N'Charged more than expected for my parking session.', DATEADD(hour, -5, SYSDATETIME()), 'Processing', N'Support team is reviewing this feedback.', 'Medium', 1),
        (2, N'Tran Thu Ha', 'phamankhangcm@gmail.com', '30G-456.78', 'Occupied Slot', N'Found another motorbike parked in my reserved slot.', DATEADD(hour, -10, SYSDATETIME()), 'Rejected', N'Reviewed and dismissed; not actionable.', 'Low', 2),
        (3, N'Le Quang Huy', 'quocbaophulong@gmail.com', '59P2-789.01', 'Staff Conduct', N'Check-in was quick and the staff were very helpful.', DATEADD(hour, -15, SYSDATETIME()), 'Confirmed', N'Issue confirmed and resolved; customer notified via email.', 'High', 3),
        (4, N'Pham Tung Duong', 'dphamtung123@gmail.com', '43A-234.56', 'Facility Condition', N'The lighting near my zone is too dim at night.', DATEADD(hour, -20, SYSDATETIME()), 'Open', NULL, 'Critical', 4),
        (5, N'Vo Ngoc Lan', 'ngoclan@gmail.com', '92F1-567.89', 'Other', N'Please add more signs near the entrance.', DATEADD(hour, -25, SYSDATETIME()), 'Processing', N'Support team is reviewing this feedback.', 'Medium', 5),
        (6, N'Dang Thanh Nam', 'thanhnam@gmail.com', '60C-345.67', 'Wrong Fee', N'The weekend rate was not clear before I confirmed the booking.', DATEADD(hour, -30, SYSDATETIME()), 'Rejected', N'Reviewed and dismissed; not actionable.', 'Low', 6),
        (7, N'Bui Mai Phuong', 'maiphuong@gmail.com', '37K1-678.90', 'Occupied Slot', N'My assigned slot was already taken when I arrived.', DATEADD(hour, -35, SYSDATETIME()), 'Confirmed', N'Issue confirmed and resolved; customer notified via email.', 'High', 7),
        (8, N'Hoang Duc Long', 'duclong@gmail.com', '29H-901.23', 'Staff Conduct', N'The check-in staff was helpful and courteous.', DATEADD(hour, -40, SYSDATETIME()), 'Open', NULL, 'Critical', 8),
        (9, N'Nguyen Kim Oanh', 'kimoanh@gmail.com', '47T-234.56', 'Facility Condition', N'Floor markings in my zone are faded and hard to see.', DATEADD(hour, -45, SYSDATETIME()), 'Processing', N'Support team is reviewing this feedback.', 'Medium', 9),
        (10, N'Ta Minh Khoa', 'minhkhoa@gmail.com', '88A-567.89', 'Other', N'The QR scanner needed several attempts to read my code.', DATEADD(hour, -50, SYSDATETIME()), 'Rejected', N'Reviewed and dismissed; not actionable.', 'Low', 10),
        (11, N'Ho Hoang Phuong', 'hoangphuong@gmail.com', '15A-719.93', 'Wrong Fee', N'I was billed for a full hour even though I parked under 20 minutes.', DATEADD(hour, -55, SYSDATETIME()), 'Processing', N'Support team is reviewing this feedback.', 'Medium', 11),
        (12, N'Ho Kim Linh', 'kimlinh@gmail.com', '70A-909.60', 'Occupied Slot', N'A car without a booking was parked in my slot.', DATEADD(hour, -60, SYSDATETIME()), 'Rejected', N'Reviewed and dismissed; not actionable.', 'Low', 12),
        (13, N'Ngo Van Phong', 'vanphong@gmail.com', '47C-230.76', 'Staff Conduct', N'Staff responded slowly at the payment counter.', DATEADD(hour, -65, SYSDATETIME()), 'Confirmed', N'Issue confirmed and resolved; customer notified via email.', 'High', 13),
        (14, N'Nguyen Duc Trang', 'ductrang@gmail.com', '94A-365.63', 'Facility Condition', N'Some ceiling lights on floor 3 are flickering.', DATEADD(hour, -70, SYSDATETIME()), 'Open', NULL, 'Critical', 14),
        (15, N'Ly Huu Bao', 'huubao@gmail.com', '23C-558.86', 'Other', N'Please add more directional signs near the elevator.', DATEADD(hour, -75, SYSDATETIME()), 'Processing', N'Support team is reviewing this feedback.', 'Medium', 15),
        (16, N'Ngo Minh Tuan', 'minhtuan@gmail.com', '69C-401.54', 'Wrong Fee', N'The overnight surcharge seems higher than the advertised price.', DATEADD(hour, -80, SYSDATETIME()), 'Rejected', N'Reviewed and dismissed; not actionable.', 'Low', 16),
        (17, N'Pham Kim Nam', 'kimnam@gmail.com', '23C-773.33', 'Occupied Slot', N'Slot was double-booked and I had to wait for a free one.', DATEADD(hour, -85, SYSDATETIME()), 'Confirmed', N'Issue confirmed and resolved; customer notified via email.', 'High', 17),
        (18, N'Nguyen Mai Bao', 'maibao@gmail.com', '12C-493.49', 'Staff Conduct', N'The gate staff greeted me politely and guided me well.', DATEADD(hour, -90, SYSDATETIME()), 'Open', NULL, 'Critical', 18),
        (19, N'Nguyen Minh Hien', 'minhhien@gmail.com', '69A-229.16', 'Facility Condition', N'The ramp surface is slippery when wet.', DATEADD(hour, -95, SYSDATETIME()), 'Processing', N'Support team is reviewing this feedback.', 'Medium', 19),
        (20, N'Nguyen Van Hung', 'vanhung@gmail.com', '41C-846.95', 'Other', N'Would like a monthly pass reminder email before expiry.', DATEADD(hour, -100, SYSDATETIME()), 'Rejected', N'Reviewed and dismissed; not actionable.', 'Low', 20),
        (21, N'Tran Thi Mai', 'thimai@gmail.com', '26C-306.79', 'Wrong Fee', N'VNPay showed pending even though my bank deducted the amount.', DATEADD(hour, -105, SYSDATETIME()), 'Processing', N'Support team is reviewing this feedback.', 'Medium', 21),
        (22, N'Le Van Thanh', 'vanthanh@gmail.com', '73A-902.32', 'Occupied Slot', N'My reserved slot was occupied by an unknown vehicle.', DATEADD(hour, -110, SYSDATETIME()), 'Rejected', N'Reviewed and dismissed; not actionable.', 'Low', 22),
        (23, N'Pham Quoc Bao', 'quocbao@gmail.com', '27C-273.87', 'Staff Conduct', N'Support answered my call promptly and resolved the issue.', DATEADD(hour, -115, SYSDATETIME()), 'Confirmed', N'Issue confirmed and resolved; customer notified via email.', 'High', 23),
        (24, N'Hoang Thi Lan', 'thilan@gmail.com', '21C-435.21', 'Facility Condition', N'The barrier at the exit was slow to lift.', DATEADD(hour, -120, SYSDATETIME()), 'Open', NULL, 'Critical', 24),
        (25, N'Dang Van Duc', 'vanduc@gmail.com', '14C-840.60', 'Other', N'Please extend operating hours on public holidays.', DATEADD(hour, -125, SYSDATETIME()), 'Processing', N'Support team is reviewing this feedback.', 'Medium', 25),
        (26, N'Bui Thi Nga', 'thinga@gmail.com', '54A-808.86', 'Wrong Fee', N'The first hour price did not match the displayed rate board.', DATEADD(hour, -130, SYSDATETIME()), 'Rejected', N'Reviewed and dismissed; not actionable.', 'Low', 26),
        (27, N'Ngo Duc Anh', 'ducanh@gmail.com', '30C-874.45', 'Occupied Slot', N'Another sedan was parked in my B1 slot.', DATEADD(hour, -135, SYSDATETIME()), 'Confirmed', N'Issue confirmed and resolved; customer notified via email.', 'High', 27),
        (28, N'Do Van Minh', 'vanminh@gmail.com', '38C-579.69', 'Staff Conduct', N'Staff member was rude when I asked about the overstay fee.', DATEADD(hour, -140, SYSDATETIME()), 'Open', NULL, 'Critical', 28),
        (29, N'Vo Thi Thao', 'thithao@gmail.com', '39A-922.71', 'Facility Condition', N'CCTV coverage seems missing in zone A2.', DATEADD(hour, -145, SYSDATETIME()), 'Processing', N'Support team is reviewing this feedback.', 'Medium', 29),
        (30, N'Ly Van Phuc', 'vanphuc@gmail.com', '35A-531.93', 'Other', N'The mobile site is hard to use for rebooking.', DATEADD(hour, -150, SYSDATETIME()), 'Rejected', N'Reviewed and dismissed; not actionable.', 'Low', 30),
        (31, N'Ta Thi Ngoc', 'thingoc@gmail.com', '86A-974.77', 'Wrong Fee', N'I was charged the SUV rate for a sedan.', DATEADD(hour, -155, SYSDATETIME()), 'Processing', N'Support team is reviewing this feedback.', 'Medium', 31),
        (32, N'Hoang Van Cuong', 'vancuong@gmail.com', '70A-490.16', 'Occupied Slot', N'Walk-in vehicle occupied my pre-booked slot.', DATEADD(hour, -160, SYSDATETIME()), 'Rejected', N'Reviewed and dismissed; not actionable.', 'Low', 32),
        (33, N'Dinh Van Tai', 'vantai@gmail.com', '40C-793.25', 'Staff Conduct', N'The security guard was very attentive and helpful.', DATEADD(hour, -165, SYSDATETIME()), 'Confirmed', N'Issue confirmed and resolved; customer notified via email.', 'High', 33),
        (34, N'Trinh Thi Yen', 'thiyen@gmail.com', '41C-109.40', 'Facility Condition', N'Pothole near the level 2 ramp needs repair.', DATEADD(hour, -170, SYSDATETIME()), 'Open', NULL, 'Critical', 34),
        (35, N'Mai Van Son', 'vanson@gmail.com', '24A-688.11', 'Other', N'Please add contactless payment at the exit gate.', DATEADD(hour, -175, SYSDATETIME()), 'Processing', N'Support team is reviewing this feedback.', 'Medium', 35),
        (36, N'Vuong Thi Quyen', 'thiquyen@gmail.com', '52A-410.16', 'Wrong Fee', N'Late fee charged even though I exited within the grace period.', DATEADD(hour, -180, SYSDATETIME()), 'Rejected', N'Reviewed and dismissed; not actionable.', 'Low', 36),
        (37, N'Phan Van Trung', 'vantrung@gmail.com', '57C-463.65', 'Occupied Slot', N'Slot A1-020 had a motorbike already parked inside.', DATEADD(hour, -185, SYSDATETIME()), 'Confirmed', N'Issue confirmed and resolved; customer notified via email.', 'High', 37),
        (38, N'Duong Thi Huong', 'thihuong@gmail.com', '83A-866.12', 'Staff Conduct', N'Cashier processed my payment quickly and politely.', DATEADD(hour, -190, SYSDATETIME()), 'Open', NULL, 'Critical', 38),
        (39, N'Cao Van Luan', 'vanluan@gmail.com', '25A-187.95', 'Facility Condition', N'Water leaking from the ceiling near zone B2.', DATEADD(hour, -195, SYSDATETIME()), 'Processing', N'Support team is reviewing this feedback.', 'Medium', 39),
        (40, N'Dam Thi Nhung', 'thinhung@gmail.com', '78C-741.17', 'Other', N'Need clearer instructions for first-time visitors.', DATEADD(hour, -200, SYSDATETIME()), 'Rejected', N'Reviewed and dismissed; not actionable.', 'Low', 40),
        (41, N'Trieu Van Nam', 'vannam@gmail.com', '97C-911.18', 'Wrong Fee', N'The day cap did not apply as advertised.', DATEADD(hour, -205, SYSDATETIME()), 'Processing', N'Support team is reviewing this feedback.', 'Medium', 41),
        (42, N'Ha Thi My', 'thimy@gmail.com', '40C-206.12', 'Occupied Slot', N'Reserved slot was swapped without notice.', DATEADD(hour, -210, SYSDATETIME()), 'Rejected', N'Reviewed and dismissed; not actionable.', 'Low', 42),
        (43, N'Chau Van Phuoc', 'vanphuoc@gmail.com', '45C-696.60', 'Staff Conduct', N'Staff explained the refund policy clearly.', DATEADD(hour, -215, SYSDATETIME()), 'Confirmed', N'Issue confirmed and resolved; customer notified via email.', 'High', 43),
        (44, N'Kieu Thi Ngan', 'thingan@gmail.com', '45A-202.72', 'Facility Condition', N'Exit sign is broken and hard to read at night.', DATEADD(hour, -220, SYSDATETIME()), 'Open', NULL, 'Critical', 44),
        (45, N'Luong Van Quy', 'vanquy@gmail.com', '42C-948.69', 'Other', N'Please add a feedback kiosk at the lobby.', DATEADD(hour, -225, SYSDATETIME()), 'Processing', N'Support team is reviewing this feedback.', 'Medium', 45),
        (46, N'Ninh Thi Sang', 'thisang@gmail.com', '47A-278.63', 'Wrong Fee', N'Discount was not applied to my monthly pass renewal.', DATEADD(hour, -230, SYSDATETIME()), 'Rejected', N'Reviewed and dismissed; not actionable.', 'Low', 46),
        (47, N'Ong Van Tan', 'vantan@gmail.com', '68C-808.87', 'Occupied Slot', N'Found debris blocking my assigned slot.', DATEADD(hour, -235, SYSDATETIME()), 'Confirmed', N'Issue confirmed and resolved; customer notified via email.', 'High', 47),
        (48, N'Phi Thi Thuy', 'thithuy@gmail.com', '57A-334.73', 'Staff Conduct', N'Receptionist was friendly and quick to assist.', DATEADD(hour, -240, SYSDATETIME()), 'Open', NULL, 'Critical', 48),
        (49, N'Quach Van Tien', 'vantien@gmail.com', '54C-454.78', 'Facility Condition', N'Parking sensor in zone C1 gave false readings.', DATEADD(hour, -245, SYSDATETIME()), 'Processing', N'Support team is reviewing this feedback.', 'Medium', 49),
        (50, N'To Thi Uyen', 'thiuyen@gmail.com', '10A-260.18', 'Other', N'The booking confirmation email arrived late.', DATEADD(hour, -250, SYSDATETIME()), 'Rejected', N'Reviewed and dismissed; not actionable.', 'Low', 50),
        (51, N'Nguyen Minh Anh', 'baondq47@gmail.com', '79C-508.97', 'Wrong Fee', N'My invoice shows an extra service charge I did not use.', DATEADD(hour, -255, SYSDATETIME()), 'Processing', N'Support team is reviewing this feedback.', 'Medium', 1),
        (52, N'Tran Thu Ha', 'phamankhangcm@gmail.com', '66A-280.55', 'Occupied Slot', N'Slot occupied at check-in and I had to find another.', DATEADD(hour, -260, SYSDATETIME()), 'Rejected', N'Reviewed and dismissed; not actionable.', 'Low', 2),
        (53, N'Le Quang Huy', 'quocbaophulong@gmail.com', '96C-316.41', 'Staff Conduct', N'Support staff followed up by phone after my complaint.', DATEADD(hour, -265, SYSDATETIME()), 'Confirmed', N'Issue confirmed and resolved; customer notified via email.', 'High', 3),
        (54, N'Pham Tung Duong', 'dphamtung123@gmail.com', '56A-873.56', 'Facility Condition', N'The floor is dusty and needs cleaning.', DATEADD(hour, -270, SYSDATETIME()), 'Open', NULL, 'Critical', 4),
        (55, N'Vo Ngoc Lan', 'ngoclan@gmail.com', '39C-374.74', 'Other', N'Please add EV charging spots.', DATEADD(hour, -275, SYSDATETIME()), 'Processing', N'Support team is reviewing this feedback.', 'Medium', 5),
        (56, N'Dang Thanh Nam', 'thanhnam@gmail.com', '75A-931.60', 'Wrong Fee', N'Charged the overnight rate before 22:00.', DATEADD(hour, -280, SYSDATETIME()), 'Rejected', N'Reviewed and dismissed; not actionable.', 'Low', 6),
        (57, N'Nguyen Huu Thang', 'hthang@gmail.com', '86C-190.55', 'Occupied Slot', N'Guest slot I used was marked as reserved.', DATEADD(hour, -285, SYSDATETIME()), 'Processing', N'Support team is reviewing this feedback.', 'Medium', NULL),
        (58, N'Tran Anh Tuan', 'atuan@gmail.com', '34A-348.55', 'Staff Conduct', N'Gate staff were professional during a busy hour.', DATEADD(hour, -290, SYSDATETIME()), 'Rejected', N'Reviewed and dismissed; not actionable.', 'Low', NULL),
        (59, N'Le Thi Cam', 'ltcam@gmail.com', '71A-208.79', 'Facility Condition', N'The lift to floor 3 was out of service.', DATEADD(hour, -295, SYSDATETIME()), 'Confirmed', N'Issue confirmed and resolved; customer notified via email.', 'High', NULL),
        (60, N'Pham Hoang Nam', 'phnam@gmail.com', '34C-615.69', 'Other', N'Please provide a printed receipt option.', DATEADD(hour, -300, SYSDATETIME()), 'Open', NULL, 'Critical', NULL),
        (61, N'Hoang Minh Tri', 'hmtri@gmail.com', '70A-294.84', 'Wrong Fee', N'Payment rounded up more than expected.', DATEADD(hour, -305, SYSDATETIME()), 'Processing', N'Support team is reviewing this feedback.', 'Medium', NULL),
        (62, N'Dang Quoc Huy', 'dqhuy@gmail.com', '52A-462.13', 'Occupied Slot', N'Another vehicle blocked my slot exit.', DATEADD(hour, -310, SYSDATETIME()), 'Rejected', N'Reviewed and dismissed; not actionable.', 'Low', NULL),
        (63, N'Bui Thanh Tung', 'bttung@gmail.com', '25C-798.52', 'Staff Conduct', N'Staff handled my lost ticket case well.', DATEADD(hour, -315, SYSDATETIME()), 'Confirmed', N'Issue confirmed and resolved; customer notified via email.', 'High', NULL),
        (64, N'Ngo Thi Huong', 'nthuong@gmail.com', '23A-899.68', 'Facility Condition', N'Noise from the barrier motor is too loud.', DATEADD(hour, -320, SYSDATETIME()), 'Open', NULL, 'Critical', NULL),
        (65, N'Do Van Khoa', 'dvkhoa@gmail.com', '31A-499.32', 'Other', N'Please improve the parking app search feature.', DATEADD(hour, -325, SYSDATETIME()), 'Processing', N'Support team is reviewing this feedback.', 'Medium', NULL),
        (66, N'Vo Minh Quan', 'vmquan@gmail.com', '90A-207.77', 'Wrong Fee', N'I was charged twice for the same session.', DATEADD(hour, -330, SYSDATETIME()), 'Rejected', N'Reviewed and dismissed; not actionable.', 'Low', NULL),
        (67, N'Ly Ngoc Diep', 'lndiep@gmail.com', '78C-184.59', 'Occupied Slot', N'Slot was marked empty in the app but was occupied.', DATEADD(hour, -335, SYSDATETIME()), 'Confirmed', N'Issue confirmed and resolved; customer notified via email.', 'High', NULL),
        (68, N'Ta Duc Thinh', 'tdthinh@gmail.com', '40C-287.80', 'Staff Conduct', N'Hotline did not answer during peak time.', DATEADD(hour, -340, SYSDATETIME()), 'Open', NULL, 'Critical', NULL),
        (69, N'Mai Xuan Phuc', 'mxphuc@gmail.com', '43A-668.71', 'Facility Condition', N'Some lights in zone D2 are broken.', DATEADD(hour, -345, SYSDATETIME()), 'Processing', N'Support team is reviewing this feedback.', 'Medium', NULL),
        (70, N'Vuong Thi Nga', 'vtnga@gmail.com', '58C-287.52', 'Other', N'Please add more spaces for large SUVs.', DATEADD(hour, -350, SYSDATETIME()), 'Rejected', N'Reviewed and dismissed; not actionable.', 'Low', NULL),
        (71, N'Phan Hoang Anh', 'phanh@gmail.com', '62C-749.38', 'Wrong Fee', N'The fee shown at entry differed from the exit charge.', DATEADD(hour, -355, SYSDATETIME()), 'Processing', N'Support team is reviewing this feedback.', 'Medium', NULL),
        (72, N'Duong Minh Chau', 'dmchau@gmail.com', '37C-271.20', 'Occupied Slot', N'My monthly pass slot was taken by a visitor.', DATEADD(hour, -360, SYSDATETIME()), 'Rejected', N'Reviewed and dismissed; not actionable.', 'Low', NULL),
        (73, N'Cao Thi Bich', 'ctbich@gmail.com', '58A-780.34', 'Staff Conduct', N'Staff politely guided me to an alternative slot.', DATEADD(hour, -365, SYSDATETIME()), 'Confirmed', N'Issue confirmed and resolved; customer notified via email.', 'High', NULL),
        (74, N'Dam Quoc Bao', 'dqbao@gmail.com', '18A-537.74', 'Facility Condition', N'The ramp to floor 4 is too steep for low cars.', DATEADD(hour, -370, SYSDATETIME()), 'Open', NULL, 'Critical', NULL);
    SET IDENTITY_INSERT dbo.Feedback OFF;

    -- =====================================================================
    -- 11b. Feedback attachments (~20% of the 74 feedbacks = 15 rows)
    --      Physical files live under web/uploads/feedback/{feedback_id}/.
    -- =====================================================================
    SET IDENTITY_INSERT dbo.FeedbackAttachment ON;
    INSERT INTO dbo.FeedbackAttachment
        (attachment_id, feedback_id, file_name, file_path, file_type, file_size, uploaded_at)
    VALUES
        (1, 5, 'evidence-1.jpg', '/uploads/feedback/5/evidence-1.jpg', 'image/jpeg', 204800, SYSDATETIME()),
        (2, 10, 'photo-1.png', '/uploads/feedback/10/photo-1.png', 'image/png', 512000, SYSDATETIME()),
        (3, 15, 'receipt-1.jpg', '/uploads/feedback/15/receipt-1.jpg', 'image/jpeg', 310000, SYSDATETIME()),
        (4, 20, 'video-1.mp4', '/uploads/feedback/20/video-1.mp4', 'video/mp4', 5400000, SYSDATETIME()),
        (5, 25, 'spot-photo.jpg', '/uploads/feedback/25/spot-photo.jpg', 'image/jpeg', 188000, SYSDATETIME()),
        (6, 30, 'screenshot.png', '/uploads/feedback/30/screenshot.png', 'image/png', 720000, SYSDATETIME()),
        (7, 35, 'invoice.jpg', '/uploads/feedback/35/invoice.jpg', 'image/jpeg', 260000, SYSDATETIME()),
        (8, 40, 'sign-photo.jpg', '/uploads/feedback/40/sign-photo.jpg', 'image/jpeg', 145000, SYSDATETIME()),
        (9, 45, 'gate-video.mp4', '/uploads/feedback/45/gate-video.mp4', 'video/mp4', 6800000, SYSDATETIME()),
        (10, 50, 'email-ss.png', '/uploads/feedback/50/email-ss.png', 'image/png', 420000, SYSDATETIME()),
        (11, 55, 'receipt-2.jpg', '/uploads/feedback/55/receipt-2.jpg', 'image/jpeg', 233000, SYSDATETIME()),
        (12, 60, 'kiosk.jpg', '/uploads/feedback/60/kiosk.jpg', 'image/jpeg', 175000, SYSDATETIME()),
        (13, 65, 'app-ss.png', '/uploads/feedback/65/app-ss.png', 'image/png', 390000, SYSDATETIME()),
        (14, 70, 'suv-zone.jpg', '/uploads/feedback/70/suv-zone.jpg', 'image/jpeg', 290000, SYSDATETIME()),
        (15, 74, 'ramp-video.mp4', '/uploads/feedback/74/ramp-video.mp4', 'video/mp4', 4800000, SYSDATETIME());
    SET IDENTITY_INSERT dbo.FeedbackAttachment OFF;
    GO

    UPDATE dbo.Feedback SET status = 'Open' WHERE LOWER(status) IN ('pending', 'new', 'open');
    UPDATE dbo.Feedback SET status = 'Processing' WHERE LOWER(status) IN ('in_progress', 'processing', 'in-progress');
    UPDATE dbo.Feedback SET status = 'Confirmed' WHERE LOWER(status) IN ('resolved', 'closed', 'completed');
    GO

    -- =====================================================================
    -- 12. Refund_exception (2 samples only inserted if the table exists
    --     i.e. the 2026-07-10_refund_exception.sql migration has been run)
    -- =====================================================================
    IF OBJECT_ID('dbo.Refund_exception', 'U') IS NOT NULL
    BEGIN
        SET IDENTITY_INSERT dbo.Refund_exception ON;

        INSERT INTO dbo.Refund_exception
            (refund_exception_id, booking_id, ticket_id, payment_id, customer_name, customer_email, license_plate, payment_method,
            original_amount, refund_amount, refund_reason, exception_type, status, retry_count, staff_note,
            created_by, handled_by, created_at, updated_at, resolved_at)
        VALUES
            -- Tran Thu Ha paid via VNPay (booking_id 2, payment_id 2) but staff had to cancel
            -- her booking, so the system flagged the 80,000 VND for a pending refund review.
            (1, 2, NULL, 2, N'Tran Thu Ha', NULL, NULL, 'VNPay',
            80000.00, 80000.00, N'Customer requested cancellation', 'payment_paid_booking_cancelled', 'pending_review', 0,
            NULL, 1, NULL,
            DATEADD(hour, -3, SYSDATETIME()), DATEADD(hour, -3, SYSDATETIME()), NULL),

            -- Nguyen Minh Anh already checked in (booking_id 3, payment_id 3) but there was
            -- an issue with the slot. Manager flagged it for manual review.
            (2, 3, NULL, 3, N'Nguyen Minh Anh', NULL, NULL, 'VNPay',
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

    /* Face capture at the gate (2-camera remake, 2026-08-17). */
    IF NOT EXISTS (
        SELECT 1 FROM sys.columns
        WHERE object_id = OBJECT_ID('dbo.Ticket') AND name = 'face_image_path'
    )
    BEGIN
        ALTER TABLE dbo.Ticket ADD face_image_path NVARCHAR(500) NULL;
    END;

    IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'FACE_CAPTURE_ENABLED')
    BEGIN
        INSERT INTO dbo.SystemConfig (config_key, config_value)
        VALUES ('FACE_CAPTURE_ENABLED', 'true');
    END
    ELSE
    BEGIN
        UPDATE dbo.SystemConfig SET config_value = 'true', updated_at = SYSDATETIME()
        WHERE config_key = 'FACE_CAPTURE_ENABLED';
    END;

    IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'FACE_CAPTURE_REQUIRED')
    BEGIN
        INSERT INTO dbo.SystemConfig (config_key, config_value)
        VALUES ('FACE_CAPTURE_REQUIRED', 'true');
    END
    ELSE
    BEGIN
        UPDATE dbo.SystemConfig SET config_value = 'true', updated_at = SYSDATETIME()
        WHERE config_key = 'FACE_CAPTURE_REQUIRED';
    END;

    IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'FACE_IMAGE_RETENTION_DAYS')
    BEGIN
        INSERT INTO dbo.SystemConfig (config_key, config_value)
        VALUES ('FACE_IMAGE_RETENTION_DAYS', '30');
    END
    ELSE
    BEGIN
        UPDATE dbo.SystemConfig SET config_value = '30', updated_at = SYSDATETIME()
        WHERE config_key = 'FACE_IMAGE_RETENTION_DAYS';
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

    -- Link existing Bookings and Feedbacks to Customer Accounts by matching Email
    UPDATE b
    SET b.customer_id = c.customer_id
    FROM dbo.Booking b
    JOIN dbo.Customer c ON b.customer_email = c.email
    WHERE b.customer_id IS NULL;

    UPDATE f
    SET f.customer_id = c.customer_id
    FROM dbo.Feedback f
    JOIN dbo.Customer c ON f.email = c.email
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
        DECLARE @seed_blacklist_id int = ISNULL((SELECT MAX(blacklist_id) FROM dbo.Blacklist), 0) + 1;
        IF @seed_blacklist_id <= 0 SET @seed_blacklist_id = 1;

        SET IDENTITY_INSERT dbo.Blacklist ON;
        INSERT INTO dbo.Blacklist
            (blacklist_id, customer_name, email, license_plate, reason,
            created_by_staff_id, created_at, updated_by_staff_id, updated_at)
        VALUES
            (@seed_blacklist_id, N'Duong', 'tungduongcgz@icloud.com', '60AA12345', N'Vi phạm nội quy bãi đỗ',
            5, SYSDATETIME(), 5, SYSDATETIME());
        SET IDENTITY_INSERT dbo.Blacklist OFF;
    END;
    GO

-- =====================================================================
-- 14. Repair legacy blacklist identity values (2026-08-18)
-- =====================================================================
SET XACT_ABORT ON;

BEGIN TRY
    BEGIN TRANSACTION;

    IF EXISTS (SELECT 1 FROM dbo.Blacklist WHERE blacklist_id = 0)
    BEGIN
        DECLARE @new_blacklist_id int =
            ISNULL((SELECT MAX(blacklist_id) FROM dbo.Blacklist WHERE blacklist_id > 0), 0) + 1;

        SELECT customer_name, email, license_plate, reason, created_by_staff_id,
               created_at, updated_by_staff_id, updated_at
        INTO #blacklist_zero
        FROM dbo.Blacklist
        WHERE blacklist_id = 0;

        /* Free the unique email/plate values while preserving the FK target. */
        UPDATE dbo.Blacklist
        SET email = NULL,
            license_plate = '__ID0_MIGRATION__'
        WHERE blacklist_id = 0;

        SET IDENTITY_INSERT dbo.Blacklist ON;
        INSERT INTO dbo.Blacklist
            (blacklist_id, customer_name, email, license_plate, reason,
             created_by_staff_id, created_at, updated_by_staff_id, updated_at)
        SELECT @new_blacklist_id, customer_name, email, license_plate, reason,
               created_by_staff_id, created_at, updated_by_staff_id, updated_at
        FROM #blacklist_zero;
        SET IDENTITY_INSERT dbo.Blacklist OFF;

        UPDATE dbo.Blacklist_report
        SET blacklist_id = @new_blacklist_id
        WHERE blacklist_id = 0;

        UPDATE dbo.Audit_log
        SET target_id = CAST(@new_blacklist_id AS varchar(20))
        WHERE target_type = 'Blacklist' AND target_id = '0';

        DELETE FROM dbo.Blacklist WHERE blacklist_id = 0;
    END;

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    BEGIN TRY
        SET IDENTITY_INSERT dbo.Blacklist OFF;
    END TRY
    BEGIN CATCH
        /* IDENTITY_INSERT may not have been enabled before the original error. */
    END CATCH;
    THROW;
END CATCH;
GO

-- =====================================================================
-- 15. Repair ticket/booking analytics links and slot state (2026-08-18)
-- =====================================================================
SET XACT_ABORT ON;

BEGIN TRY
    BEGIN TRANSACTION;

    UPDATE t
    SET t.license_plate_snapshot = v.license_plate
    FROM dbo.Ticket t
    JOIN dbo.Vehicle v ON v.vehicle_id = t.vehicle_id
    WHERE NULLIF(LTRIM(RTRIM(t.license_plate_snapshot)), '') IS NULL
      AND NULLIF(LTRIM(RTRIM(v.license_plate)), '') IS NOT NULL;

    /* First honor the legacy explicit BOOKING_ID=<id> note contract. */
    UPDATE t
    SET t.booking_id = b.booking_id
    FROM dbo.Ticket t
    JOIN dbo.Booking b
      ON t.note = 'BOOKING_ID=' + CAST(b.booking_id AS varchar(20))
    WHERE t.booking_id IS NULL
      AND NOT EXISTS (
          SELECT 1 FROM dbo.Ticket linked WHERE linked.booking_id = b.booking_id
      );

    /* Then match only plates that identify exactly one orphan ticket and one free booking. */
    ;WITH TicketPlate AS (
        SELECT t.ticket_id,
               UPPER(REPLACE(REPLACE(REPLACE(LTRIM(RTRIM(t.license_plate_snapshot)), '-', ''), ' ', ''), '.', '')) AS plate
        FROM dbo.Ticket t
        WHERE t.booking_id IS NULL
          AND NULLIF(LTRIM(RTRIM(t.license_plate_snapshot)), '') IS NOT NULL
    ),
    UniqueTicketPlate AS (
        SELECT plate, MIN(ticket_id) AS ticket_id
        FROM TicketPlate
        GROUP BY plate
        HAVING COUNT(*) = 1
    ),
    BookingPlate AS (
        SELECT b.booking_id,
               UPPER(REPLACE(REPLACE(REPLACE(LTRIM(RTRIM(b.license_plate)), '-', ''), ' ', ''), '.', '')) AS plate
        FROM dbo.Booking b
        WHERE NULLIF(LTRIM(RTRIM(b.license_plate)), '') IS NOT NULL
          AND NOT EXISTS (
              SELECT 1 FROM dbo.Ticket linked WHERE linked.booking_id = b.booking_id
          )
    ),
    UniqueBookingPlate AS (
        SELECT plate, MIN(booking_id) AS booking_id
        FROM BookingPlate
        GROUP BY plate
        HAVING COUNT(*) = 1
    )
    UPDATE t
    SET t.booking_id = b.booking_id
    FROM dbo.Ticket t
    JOIN UniqueTicketPlate tp ON tp.ticket_id = t.ticket_id
    JOIN UniqueBookingPlate b ON b.plate = tp.plate
    WHERE t.booking_id IS NULL;

    /* Ticket state is the authoritative session state for its linked booking. */
    UPDATE b
    SET b.status = CASE
        WHEN t.entry_time IS NOT NULL AND t.check_out_time IS NULL THEN 'occupied'
        WHEN t.check_out_time IS NOT NULL THEN 'completed'
        ELSE b.status
    END
    FROM dbo.Booking b
    JOIN dbo.Ticket t ON t.booking_id = b.booking_id
    WHERE t.entry_time IS NOT NULL;

    /* Every open, slot-backed session must occupy exactly its booking's slot. */
    UPDATE s
    SET s.status = 'Occupied'
    FROM dbo.Parking_slot s
    WHERE EXISTS (
        SELECT 1
        FROM dbo.Booking b
        JOIN dbo.Ticket t ON t.booking_id = b.booking_id
        WHERE b.slot_id = s.slot_id
          AND t.entry_time IS NOT NULL
          AND t.check_out_time IS NULL
    );

    /* Release stale Occupied flags that have no open session behind them. */
    UPDATE s
    SET s.status = CASE
        WHEN EXISTS (
            SELECT 1 FROM dbo.Booking b
            WHERE b.slot_id = s.slot_id
              AND LOWER(LTRIM(RTRIM(b.status))) IN
                  ('active', 'reserved', 'pending-approval', 'needs-review')
        ) THEN 'Reserved'
        ELSE 'Empty'
    END
    FROM dbo.Parking_slot s
    WHERE UPPER(LTRIM(RTRIM(s.status))) = 'OCCUPIED'
      AND NOT EXISTS (
          SELECT 1
          FROM dbo.Booking b
          JOIN dbo.Ticket t ON t.booking_id = b.booking_id
          WHERE b.slot_id = s.slot_id
            AND t.entry_time IS NOT NULL
            AND t.check_out_time IS NULL
      );

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO

-- =====================================================================
-- 16. Monthly analytics history seed (2025-01 through current month)
-- =====================================================================
SET NOCOUNT ON;
SET XACT_ABORT ON;

BEGIN TRY
    BEGIN TRANSACTION;

    DECLARE @slot_id int;
    DECLARE @vehicle_type_id int;
    DECLARE @payment_method_id int;
    DECLARE @staff_id int;

    SELECT TOP (1)
        @slot_id = s.slot_id,
        @vehicle_type_id = s.vehicle_type_id
    FROM dbo.Parking_slot AS s
    WHERE s.is_active = 1
      AND s.vehicle_type_id IS NOT NULL
    ORDER BY s.slot_id;

    SELECT TOP (1) @payment_method_id = pm.payment_method_id
    FROM dbo.Payment_method AS pm
    WHERE pm.is_active = 1
    ORDER BY CASE WHEN UPPER(pm.method_name) = 'CASH' THEN 0 ELSE 1 END,
             pm.payment_method_id;

    SELECT TOP (1) @staff_id = st.staff_id
    FROM dbo.Staff AS st
    WHERE UPPER(st.status) = 'ACTIVE'
    ORDER BY CASE WHEN LOWER(st.role) = 'admin' THEN 0 ELSE 1 END,
             st.staff_id;

    IF @slot_id IS NULL OR @vehicle_type_id IS NULL
        THROW 50001, 'Monthly analytics seed requires one active typed parking slot.', 1;

    IF @payment_method_id IS NULL
        THROW 50002, 'Monthly analytics seed requires one active payment method.', 1;

    DECLARE @month date = DATEFROMPARTS(2025, 1, 1);
    DECLARE @last_month date = DATEFROMPARTS(YEAR(GETDATE()), MONTH(GETDATE()), 1);

    WHILE @month <= @last_month
    BEGIN
        DECLARE @month_key char(6) = CONVERT(char(6), @month, 112);
        DECLARE @marker varchar(100) = 'ANALYTICS_MONTHLY_' + @month_key;
        DECLARE @plate varchar(20) = 'AN-' + @month_key;
        DECLARE @entry_time datetime = DATEADD(hour, 9, CAST(DATEADD(day, 14, @month) AS datetime));
        DECLARE @checkout_time datetime = DATEADD(hour, 2, @entry_time);
        DECLARE @amount decimal(10, 2) = 30000.00
            + (DATEDIFF(month, DATEFROMPARTS(2025, 1, 1), @month) * 2500.00);
        DECLARE @booking_id int;
        DECLARE @ticket_id int;

        /* SELECT assignment keeps an old value when no row is found. */
        SET @booking_id = NULL;
        SET @ticket_id = NULL;

        SELECT @booking_id = b.booking_id
        FROM dbo.Booking AS b
        WHERE b.idempotency_key = @marker;

        IF @booking_id IS NULL
        BEGIN
            INSERT INTO dbo.Booking
                (customer_name, customer_email, license_plate,
                 vehicle_type_id, slot_id, target_time, departure_time, created_at,
                 status, payment_method, source_type, created_by_staff_id,
                 idempotency_key)
            VALUES
                (N'Analytics Monthly Sample',
                 'analytics-seed@example.test', @plate,
                 @vehicle_type_id, @slot_id, @entry_time, @checkout_time, @month,
                 'completed', 'Cash', 'CUSTOMER', @staff_id, @marker);

            SET @booking_id = CONVERT(int, SCOPE_IDENTITY());
        END;

        SELECT @ticket_id = t.ticket_id
        FROM dbo.Ticket AS t
        WHERE t.booking_id = @booking_id;

        IF @ticket_id IS NULL
        BEGIN
            INSERT INTO dbo.Ticket
                (booking_id, check_in_by, entry_time, license_plate_snapshot,
                 qr_code, ticket_code, status, ticket_type,
                 expected_check_out_at, check_out_time, check_out_by, note)
            VALUES
                (@booking_id, @staff_id, @entry_time, @plate,
                 'analytics-history-' + @month_key, 'AH' + @month_key,
                 'checked-out', 'BOOKING', @checkout_time,
                 @checkout_time, @staff_id, N'Monthly analytics history seed');

            SET @ticket_id = CONVERT(int, SCOPE_IDENTITY());
        END;

        IF NOT EXISTS (
            SELECT 1
            FROM dbo.Payment AS p
            WHERE p.ticket_id = @ticket_id
              AND p.note = N'Monthly analytics history seed'
        )
        BEGIN
            INSERT INTO dbo.Payment
                (ticket_id, payment_method_id, amount, discount, final_amount,
                 payment_time, status, note, collected_by_staff_id,
                 verified_by_staff_id, verification_time, collected_amount,
                 revenue_source, base_fee)
            VALUES
                (@ticket_id, @payment_method_id, @amount, 0, @amount,
                 @checkout_time, 'Verified', N'Monthly analytics history seed',
                 @staff_id, @staff_id, @checkout_time, @amount,
                 'STANDARD_BOOKING', @amount);
        END;

        SET @month = DATEADD(month, 1, @month);
    END;

    COMMIT TRANSACTION;

    SELECT
        b.idempotency_key,
        b.target_time,
        t.ticket_id,
        p.payment_time,
        p.final_amount,
        p.status,
        p.revenue_source
    FROM dbo.Booking AS b
    JOIN dbo.Ticket AS t ON t.booking_id = b.booking_id
    JOIN dbo.Payment AS p ON p.ticket_id = t.ticket_id
    WHERE b.idempotency_key LIKE 'ANALYTICS_MONTHLY[_]%'
    ORDER BY b.target_time;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO

    -- =====================================================================
    -- 22. System Notifications (Broadcast & Role notifications)
    -- =====================================================================
    IF OBJECT_ID('dbo.System_notification', 'U') IS NOT NULL
    BEGIN
        DELETE FROM dbo.System_notification;
        DBCC CHECKIDENT ('dbo.System_notification', RESEED, 0);

        INSERT INTO dbo.System_notification
            (event_type, title, body, target_role, customer_id, entity_type, entity_id, created_at, is_read)
        VALUES
        ('FACILITY_STATUS_CHANGE', N'Zone B1 Maintenance Notice', N'Zone B1 on Floor 2 has been scheduled for routine sensor maintenance.', 'ALL', NULL, 'ZONE', 2, DATEADD(hour, -2, SYSDATETIME()), 0),
        ('FACILITY_STATUS_CHANGE', N'Floor 3 Fully Operational', N'Floor 3 has been reactivated and is now open for bookings.', 'STAFF', NULL, 'FLOOR', 3, DATEADD(hour, -5, SYSDATETIME()), 0),
        ('CUSTOMER_ISSUE', N'New Issue Reported: Slot Discrepancy', N'Customer reported slot A-102 occupied by an unregistered vehicle.', 'STAFF', NULL, 'ISSUE', 1, DATEADD(minute, -30, SYSDATETIME()), 0),
        ('FACILITY_CREATED', N'New Building B02 Added', N'Building B02 East Wing has been configured into the parking system.', 'ADMIN', NULL, 'BUILDING', 2, DATEADD(day, -1, SYSDATETIME()), 1);
    END;
    GO

    -- =====================================================================
    -- 23. Facility Timestamp Fallback Sync (ensures non-null created_at)
    -- =====================================================================
    UPDATE dbo.Building SET created_at = GETDATE() WHERE created_at IS NULL;
    UPDATE dbo.Floor SET created_at = GETDATE() WHERE created_at IS NULL;
    UPDATE dbo.Parking_area SET created_at = GETDATE() WHERE created_at IS NULL;
    UPDATE dbo.Parking_slot SET created_at = GETDATE() WHERE created_at IS NULL;
    GO


