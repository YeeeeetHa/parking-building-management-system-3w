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

    IF OBJECT_ID('dbo.System_notification', 'U') IS NOT NULL BEGIN DELETE FROM dbo.System_notification; DBCC CHECKIDENT ('dbo.System_notification', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Issue_attachment', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Issue_attachment; DBCC CHECKIDENT ('dbo.Issue_attachment', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.CustomerIssueAttachment', 'U') IS NOT NULL BEGIN DELETE FROM dbo.CustomerIssueAttachment; DBCC CHECKIDENT ('dbo.CustomerIssueAttachment', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Customer_issue', 'U') IS NOT NULL
    BEGIN
        DELETE FROM dbo.Customer_issue;
        DBCC CHECKIDENT ('dbo.Customer_issue', RESEED, 0);
        -- SQL Server starts a table that has NEVER contained a row at the
        -- reseed value itself (0), which would make the next created issue
        -- #0 instead of #1. Inserting and removing one dummy row forces the
        -- next generated customer_issue_id to be 1. All constraints are
        -- disabled during this reset pass (see step 0), so the dummy row
        -- needs no real customer or booking.
        IF IDENT_CURRENT('dbo.Customer_issue') = 0
           AND NOT EXISTS (SELECT 1 FROM dbo.Customer_issue)
        BEGIN
            SET IDENTITY_INSERT dbo.Customer_issue ON;
            INSERT INTO dbo.Customer_issue
                (customer_issue_id, customer_id, issue_type, [status], priority)
            VALUES (1, 1, 'other', 'closed', 'low');
            SET IDENTITY_INSERT dbo.Customer_issue OFF;
            DELETE FROM dbo.Customer_issue;
            DBCC CHECKIDENT ('dbo.Customer_issue', RESEED, 0);
        END
    END
    GO
    IF OBJECT_ID('dbo.Overstay_debt', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Overstay_debt; DBCC CHECKIDENT ('dbo.Overstay_debt', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Blacklist_report', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Blacklist_report; DBCC CHECKIDENT ('dbo.Blacklist_report', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Staff_assignment', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Staff_assignment; DBCC CHECKIDENT ('dbo.Staff_assignment', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Shift_template', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Shift_template; DBCC CHECKIDENT ('dbo.Shift_template', RESEED, 0); END
    GO
    IF OBJECT_ID('dbo.Vehicle_ownership_history', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Vehicle_ownership_history; DBCC CHECKIDENT ('dbo.Vehicle_ownership_history', RESEED, 0); END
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

    -- =====================================================================
    -- 1. Staff
    --    Rows are inserted in role order: Admin → Manager → Staff → Attendant.
    --    Seeds at least 5 Staff and 5 Attendant accounts.
    -- =====================================================================
    SET IDENTITY_INSERT [dbo].[Staff] ON
    -- Admin
    INSERT INTO [dbo].[Staff] ([staff_id],[name],[phone],[email],[role],[create_at],[status],[password]) VALUES (1, N'Nguyen Van An', '0995822412', 'baondq47@gmail.com', 'admin', '2025-01-12 08:00:00', 'active', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=')
    INSERT INTO [dbo].[Staff] ([staff_id],[name],[phone],[email],[role],[create_at],[status],[password]) VALUES (8, N'Pham An Khang', '0900000002', 'phamankhangcm@gmail.com', 'admin', '2026-07-14 10:07:35.320', 'active', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=')
    INSERT INTO [dbo].[Staff] ([staff_id],[name],[phone],[email],[role],[create_at],[status],[password]) VALUES (9, N'Bao Nguyen', '0900000003', 'quocbaophulong@gmail.com', 'admin', '2026-07-14 10:09:20.453', 'active', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=')
    INSERT INTO [dbo].[Staff] ([staff_id],[name],[phone],[email],[role],[create_at],[status],[password]) VALUES (10, N'Pham Tung Duong', '0900000004', 'dphamtung123@gmail.com', 'admin', '2026-07-16 07:00:00.425', 'active', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=')
    -- Manager
    INSERT INTO [dbo].[Staff] ([staff_id],[name],[phone],[email],[role],[create_at],[status],[password]) VALUES (2, N'Tran Thi Binh', '0924942603', 'tranthib@email.com', 'Manager', '2025-01-19 08:00:00', 'active', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=')
    INSERT INTO [dbo].[Staff] ([staff_id],[name],[phone],[email],[role],[create_at],[status],[password]) VALUES (4, N'Pham Thi Dung', '0946913810', 'phamthid@email.com', 'Manager', '2025-02-02 08:00:00', 'active', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=')
    -- Staff
    INSERT INTO [dbo].[Staff] ([staff_id],[name],[phone],[email],[role],[create_at],[status],[password]) VALUES (3, N'Le Van Cuong', '0913356886', 'levanc@email.com', 'Staff', '2025-01-26 08:00:00', 'active', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=')
    INSERT INTO [dbo].[Staff] ([staff_id],[name],[phone],[email],[role],[create_at],[status],[password]) VALUES (5, N'Hoang Van Em', '0942868828', 'hoangvane@email.com', 'Staff', '2025-02-09 08:00:00', 'active', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=')
    INSERT INTO [dbo].[Staff] ([staff_id],[name],[phone],[email],[role],[create_at],[status],[password]) VALUES (6, N'Do Thi Phuong', '0912345678', 'dothif@email.com', 'Staff', '2025-03-01 08:00:00', 'active', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=')
    INSERT INTO [dbo].[Staff] ([staff_id],[name],[phone],[email],[role],[create_at],[status],[password]) VALUES (7, N'Bui Van Giang', '0987654321', 'buivang@email.com', 'Staff', '2025-04-15 08:00:00', 'active', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=')
    INSERT INTO [dbo].[Staff] ([staff_id],[name],[phone],[email],[role],[create_at],[status],[password]) VALUES (11, N'Vo Minh Tam', '0912456789', 'vominhtam@email.com', 'Staff', '2026-07-20 08:00:00', 'active', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=')
    INSERT INTO [dbo].[Staff] ([staff_id],[name],[phone],[email],[role],[create_at],[status],[password]) VALUES (12, N'Tran Van Bao', '0911222333', 'bruhfunnty@gmail.com', 'Staff', '2026-07-21 08:00:00', 'active', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=')
    INSERT INTO [dbo].[Staff] ([staff_id],[name],[phone],[email],[role],[create_at],[status],[password]) VALUES (13, N'Le Thi Ngoc', '0911222334', 'lethingoc@email.com', 'Staff', '2026-07-22 08:00:00', 'active', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=')
    INSERT INTO [dbo].[Staff] ([staff_id],[name],[phone],[email],[role],[create_at],[status],[password]) VALUES (14, N'Pham Van Hoa', '0911222335', 'phamvanhoa@email.com', 'Staff', '2026-07-23 08:00:00', 'active', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=')
    INSERT INTO [dbo].[Staff] ([staff_id],[name],[phone],[email],[role],[create_at],[status],[password]) VALUES (15, N'Nguyen Thi Mai', '0911222336', 'nguyenthimai@email.com', 'Staff', '2026-07-24 08:00:00', 'active', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=')
    INSERT INTO [dbo].[Staff] ([staff_id],[name],[phone],[email],[role],[create_at],[status],[password]) VALUES (16, N'Do Van Phat', '0911222337', 'dovanphat@email.com', 'Staff', '2026-07-25 08:00:00', 'active', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=')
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
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('GRACE_PERIOD_MINUTES', '15');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('BILLING_ROUNDING_MINUTES', '60');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('REFUND_FULL_REFUND_HOURS', '24');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('REFUND_FULL_PERCENT', '100');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('REFUND_PARTIAL_PERCENT', '75');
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
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('AUTO_PICK_SLOT_COUNT', '5');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('GUEST_USE_LINK_TTL_MINUTES', '1440');
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('PUBLIC_SITE_BASE_URL', 'http://localhost:5173');
    GO

    -- =====================================================================
    -- 3. Vehicle_type
    -- =====================================================================
    SET IDENTITY_INSERT [dbo].[Vehicle_type] ON
    INSERT INTO [dbo].[Vehicle_type] ([vehicle_type_id],[type_name],[description],[created_at]) VALUES (1, N'Motorbike', N'Standard two-wheel motorbike/scooter', '2026-07-01 07:00:00')
    INSERT INTO [dbo].[Vehicle_type] ([vehicle_type_id],[type_name],[description],[created_at]) VALUES (2, N'Sedan', N'Standard 4-seat or 5-seat sedan car', '2026-07-01 07:00:00')
    INSERT INTO [dbo].[Vehicle_type] ([vehicle_type_id],[type_name],[description],[created_at]) VALUES (3, N'SUV', N'SUV or large vehicle', GETDATE())
    SET IDENTITY_INSERT [dbo].[Vehicle_type] OFF
    GO

    -- =====================================================================
    -- 4. Pricing rules
    --    One ACTIVE rule per vehicle type (first-hour / next-hour / daily
    --    cap) applied uniformly at any time of day, any day of the week.
    --    Inactive rows are retained as realistic pricing history for the
    --    admin UI and the revision/snapshot audit trail.
    -- =====================================================================
    SET IDENTITY_INSERT dbo.Pricing_rules ON;
    INSERT INTO dbo.Pricing_rules
        (rule_id, vehicle_type_id,
        first_hour_price, next_hour_price, max_daily_price, is_active,
        effective_from, effective_to)
    VALUES
        (1, 1, 14000.00, 13000.00, 30000.00, 1, '2026-01-01', '2099-12-31'),
        (2, 2, 16000.00, 15000.00, 50000.00, 1, '2026-01-01', '2099-12-31'),
        (3, 3, 17000.00, 16000.00, 60000.00, 1, '2026-01-01', '2099-12-31'),
        (4, 1, 13000.00, 12500.00, 28000.00, 0, '2025-01-01', '2025-12-31'),
        (5, 2, 15000.00, 14000.00, 45000.00, 0, '2025-01-01', '2025-12-31'),
        (6, 3, 16000.00, 15000.00, 55000.00, 0, '2025-01-01', '2025-12-31');
    SET IDENTITY_INSERT dbo.Pricing_rules OFF;
    GO

    -- =====================================================================
    -- 4.4. Building
    -- =====================================================================
    SET IDENTITY_INSERT [dbo].[Building] ON;
    INSERT INTO [dbo].[Building] ([building_id],[code],[name],[address],[status],[created_at]) VALUES
    (1, 'B01', N'Parking Building 1', N'123 Central Boulevard, District 1, HCMC', 'ACTIVE', '2026-06-01 08:00:00'),
    (2, 'B02', N'Parking Building 2', N'456 Nguyen Van Linh Boulevard, District 7, HCMC', 'ACTIVE', '2026-07-01 08:00:00');
    SET IDENTITY_INSERT [dbo].[Building] OFF;
    GO

    -- =====================================================================
    -- 4.5. Floor (Building 1 floors FL-1, FL-2, FL-3, FL-4; Building 2 floors FL2-1..FL2-4)
    -- =====================================================================
    SET IDENTITY_INSERT [dbo].[Floor] ON;
    INSERT INTO [dbo].[Floor] ([floor_id],[building_id],[floor_code],[name],[description],[is_active],[created_at]) VALUES
    (1, 1, N'FL-1', N'Ground Floor', N'Main entrance and motorbike parking', 1, '2026-06-01 08:15:00'),
    (2, 1, N'FL-2', N'Second Floor', N'Sedan and compact car parking', 1, '2026-06-05 09:00:00'),
    (3, 1, N'FL-3', N'Third Floor', N'SUV and heavy vehicle parking', 1, '2026-06-15 10:00:00'),
    (8, 1, N'FL-4', N'Fourth Floor', N'Hybrid mixed parking floor (zone H1)', 1, '2026-06-25 11:00:00'),
    (4, 2, N'FL2-1', N'Motorbike Floor 1', N'Building 2 motorbike parking (zone D1)', 1, '2026-07-01 08:15:00'),
    (5, 2, N'FL2-2', N'Motorbike Floor 2', N'Building 2 motorbike parking (zone D2)', 1, '2026-07-05 09:00:00'),
    (6, 2, N'FL2-3', N'Sedan Floor', N'Building 2 sedan parking (zones E1, E2)', 1, '2026-07-10 10:00:00'),
    (7, 2, N'FL2-4', N'SUV Floor', N'Building 2 SUV parking (zone F1)', 1, '2026-07-15 11:00:00');
    SET IDENTITY_INSERT [dbo].[Floor] OFF;
    GO

    -- =====================================================================
    -- 5. Parking_area (A1..B2, C1, H1 for Building 1; D1..F1 for Building 2)
    -- =====================================================================
    SET IDENTITY_INSERT [dbo].[Parking_area] ON;
    INSERT INTO [dbo].[Parking_area] ([area_id],[area_code],[description],[vehicle_type_id],[floor_id],[is_active],[map_layout],[created_at]) VALUES
    (1, 'A1', N'Area A1 - Motorbikes', 1, 1, 1, 'MOTORBIKE_COMPACT', '2026-06-01 08:30:00'),
    (2, 'A2', N'Area A2 - Motorbikes', 1, 1, 1, 'MOTORBIKE_COMPACT', '2026-06-01 08:30:00'),
    (3, 'B1', N'Area B1 - Sedans', 2, 2, 1, 'STANDARD_CAR', '2026-06-05 09:15:00'),
    (4, 'B2', N'Area B2 - Sedans', 2, 2, 1, 'STANDARD_CAR', '2026-06-05 09:15:00'),
    (5, 'C1', N'Area C1 - SUVs/Trucks', 3, 3, 1, 'LARGE_SUV_TRUCK', '2026-06-15 10:15:00'),
    (11, 'H1', N'Area H1 - Hybrid Parking (B1)', NULL, 8, 1, 'STANDARD_CAR', '2026-06-25 11:15:00'),
    (6, 'D1', N'Area D1 - Motorbikes (B2)', 1, 4, 1, 'MOTORBIKE_COMPACT', '2026-07-01 08:30:00'),
    (7, 'D2', N'Area D2 - Motorbikes (B2)', 1, 5, 1, 'MOTORBIKE_COMPACT', '2026-07-05 09:15:00'),
    (8, 'E1', N'Area E1 - Sedans (B2)', 2, 6, 1, 'STANDARD_CAR', '2026-07-10 10:15:00'),
    (9, 'E2', N'Area E2 - Sedans (B2)', 2, 6, 1, 'STANDARD_CAR', '2026-07-10 10:15:00'),
    (10, 'F1', N'Area F1 - SUVs/Trucks (B2)', 3, 7, 1, 'LARGE_SUV_TRUCK', '2026-07-15 11:15:00');
    SET IDENTITY_INSERT [dbo].[Parking_area] OFF;
    GO

    -- =====================================================================
    -- 5a. Shift_template (reusable shift hours)
    --     Ids match MainParkingDB.sql: Morning / Afternoon / Night
    -- =====================================================================
    SET IDENTITY_INSERT [dbo].[Shift_template] ON;
    INSERT INTO [dbo].[Shift_template]
        ([shift_template_id],[name],[start_time],[end_time],[crosses_midnight],[sort_order],[is_active],[created_at],[updated_at])
    VALUES
        (1, N'Morning',   '06:00:00', '14:00:00', 0, 1, 1, '2026-08-21 09:00:00', '2026-08-21 09:00:00'),
        (2, N'Afternoon', '14:00:00', '22:00:00', 0, 2, 1, '2026-08-21 09:00:00', '2026-08-21 09:00:00'),
        (3, N'Night',     '22:00:00', '06:00:00', 1, 3, 1, '2026-08-21 09:00:00', '2026-08-21 09:00:00');
    SET IDENTITY_INSERT [dbo].[Shift_template] OFF;
    GO

    -- =====================================================================
    -- 5b. Staff_assignment (ISO week Mon 24 Aug – Sun 30 Aug 2026)
    --     Morning  06:00–14:00  staff 3,5,6,7,11  on 5 floors
    --     Afternoon 14:00–22:00  staff 12,13,14,15,16 on 5 floors
    --     Night    22:00–06:00  2 main gates, rotating pair
    --     assigned_by = Manager Tran Thi Binh (staff_id 2)
    -- =====================================================================
    SET IDENTITY_INSERT [dbo].[Staff_assignment] ON;
    INSERT INTO [dbo].[Staff_assignment]
        ([assignment_id],[staff_id],[assigned_by_staff_id],[building_id],[floor_id],[area_id],
         [shift_template_id],[duty_type],[start_at],[end_at],[status],[note],[created_at],[updated_at])
    SELECT
        src.assignment_id,
        src.staff_id,
        src.assigned_by_staff_id,
        src.building_id,
        src.floor_id,
        NULL,
        src.shift_template_id,
        'BOTH',
        src.start_at,
        src.end_at,
        CASE
            WHEN src.end_at <= GETDATE() THEN 'COMPLETED'
            WHEN src.start_at <= GETDATE() AND src.end_at > GETDATE() THEN 'ACTIVE'
            ELSE 'SCHEDULED'
        END,
        src.note,
        src.created_at,
        src.updated_at
    FROM (VALUES
        -- Mon 24 Aug — Morning
        ( 1,  3, 2, 1, 1, 1, CAST('2026-08-24 06:00:00' AS datetime), CAST('2026-08-24 14:00:00' AS datetime), N'Morning — B01 Ground Floor',   CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        ( 2,  5, 2, 1, 2, 1, CAST('2026-08-24 06:00:00' AS datetime), CAST('2026-08-24 14:00:00' AS datetime), N'Morning — B01 Second Floor',   CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        ( 3,  6, 2, 1, 3, 1, CAST('2026-08-24 06:00:00' AS datetime), CAST('2026-08-24 14:00:00' AS datetime), N'Morning — B01 Third Floor',    CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        ( 4,  7, 2, 2, 4, 1, CAST('2026-08-24 06:00:00' AS datetime), CAST('2026-08-24 14:00:00' AS datetime), N'Morning — B02 Motorbike 1',    CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        ( 5, 11, 2, 2, 6, 1, CAST('2026-08-24 06:00:00' AS datetime), CAST('2026-08-24 14:00:00' AS datetime), N'Morning — B02 Sedan Floor',    CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        -- Mon 24 Aug — Afternoon
        ( 6, 12, 2, 1, 1, 2, CAST('2026-08-24 14:00:00' AS datetime), CAST('2026-08-24 22:00:00' AS datetime), N'Afternoon — B01 Ground Floor', CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        ( 7, 13, 2, 1, 2, 2, CAST('2026-08-24 14:00:00' AS datetime), CAST('2026-08-24 22:00:00' AS datetime), N'Afternoon — B01 Second Floor', CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        ( 8, 14, 2, 1, 8, 2, CAST('2026-08-24 14:00:00' AS datetime), CAST('2026-08-24 22:00:00' AS datetime), N'Afternoon — B01 Fourth Floor', CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        ( 9, 15, 2, 2, 5, 2, CAST('2026-08-24 14:00:00' AS datetime), CAST('2026-08-24 22:00:00' AS datetime), N'Afternoon — B02 Motorbike 2',  CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (10, 16, 2, 2, 7, 2, CAST('2026-08-24 14:00:00' AS datetime), CAST('2026-08-24 22:00:00' AS datetime), N'Afternoon — B02 SUV Floor',    CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        -- Mon 24 Aug — Night (staff 3, 5)
        (11,  3, 2, 1, 1, 3, CAST('2026-08-24 22:00:00' AS datetime), CAST('2026-08-25 06:00:00' AS datetime), N'Night — B01 Ground Floor',     CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (12,  5, 2, 2, 4, 3, CAST('2026-08-24 22:00:00' AS datetime), CAST('2026-08-25 06:00:00' AS datetime), N'Night — B02 Motorbike 1',      CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),

        -- Tue 25 Aug — Morning
        (13,  3, 2, 1, 1, 1, CAST('2026-08-25 06:00:00' AS datetime), CAST('2026-08-25 14:00:00' AS datetime), N'Morning — B01 Ground Floor',   CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (14,  5, 2, 1, 2, 1, CAST('2026-08-25 06:00:00' AS datetime), CAST('2026-08-25 14:00:00' AS datetime), N'Morning — B01 Second Floor',   CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (15,  6, 2, 1, 3, 1, CAST('2026-08-25 06:00:00' AS datetime), CAST('2026-08-25 14:00:00' AS datetime), N'Morning — B01 Third Floor',    CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (16,  7, 2, 2, 4, 1, CAST('2026-08-25 06:00:00' AS datetime), CAST('2026-08-25 14:00:00' AS datetime), N'Morning — B02 Motorbike 1',    CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (17, 11, 2, 2, 6, 1, CAST('2026-08-25 06:00:00' AS datetime), CAST('2026-08-25 14:00:00' AS datetime), N'Morning — B02 Sedan Floor',    CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        -- Tue 25 Aug — Afternoon
        (18, 12, 2, 1, 1, 2, CAST('2026-08-25 14:00:00' AS datetime), CAST('2026-08-25 22:00:00' AS datetime), N'Afternoon — B01 Ground Floor', CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (19, 13, 2, 1, 2, 2, CAST('2026-08-25 14:00:00' AS datetime), CAST('2026-08-25 22:00:00' AS datetime), N'Afternoon — B01 Second Floor', CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (20, 14, 2, 1, 8, 2, CAST('2026-08-25 14:00:00' AS datetime), CAST('2026-08-25 22:00:00' AS datetime), N'Afternoon — B01 Fourth Floor', CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (21, 15, 2, 2, 5, 2, CAST('2026-08-25 14:00:00' AS datetime), CAST('2026-08-25 22:00:00' AS datetime), N'Afternoon — B02 Motorbike 2',  CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (22, 16, 2, 2, 7, 2, CAST('2026-08-25 14:00:00' AS datetime), CAST('2026-08-25 22:00:00' AS datetime), N'Afternoon — B02 SUV Floor',    CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        -- Tue 25 Aug — Night (staff 6, 7)
        (23,  6, 2, 1, 1, 3, CAST('2026-08-25 22:00:00' AS datetime), CAST('2026-08-26 06:00:00' AS datetime), N'Night — B01 Ground Floor',     CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (24,  7, 2, 2, 4, 3, CAST('2026-08-25 22:00:00' AS datetime), CAST('2026-08-26 06:00:00' AS datetime), N'Night — B02 Motorbike 1',      CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),

        -- Wed 26 Aug — Morning
        (25,  3, 2, 1, 1, 1, CAST('2026-08-26 06:00:00' AS datetime), CAST('2026-08-26 14:00:00' AS datetime), N'Morning — B01 Ground Floor',   CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (26,  5, 2, 1, 2, 1, CAST('2026-08-26 06:00:00' AS datetime), CAST('2026-08-26 14:00:00' AS datetime), N'Morning — B01 Second Floor',   CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (27,  6, 2, 1, 3, 1, CAST('2026-08-26 06:00:00' AS datetime), CAST('2026-08-26 14:00:00' AS datetime), N'Morning — B01 Third Floor',    CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (28,  7, 2, 2, 4, 1, CAST('2026-08-26 06:00:00' AS datetime), CAST('2026-08-26 14:00:00' AS datetime), N'Morning — B02 Motorbike 1',    CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (29, 11, 2, 2, 6, 1, CAST('2026-08-26 06:00:00' AS datetime), CAST('2026-08-26 14:00:00' AS datetime), N'Morning — B02 Sedan Floor',    CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        -- Wed 26 Aug — Afternoon
        (30, 12, 2, 1, 1, 2, CAST('2026-08-26 14:00:00' AS datetime), CAST('2026-08-26 22:00:00' AS datetime), N'Afternoon — B01 Ground Floor', CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (31, 13, 2, 1, 2, 2, CAST('2026-08-26 14:00:00' AS datetime), CAST('2026-08-26 22:00:00' AS datetime), N'Afternoon — B01 Second Floor', CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (32, 14, 2, 1, 8, 2, CAST('2026-08-26 14:00:00' AS datetime), CAST('2026-08-26 22:00:00' AS datetime), N'Afternoon — B01 Fourth Floor', CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (33, 15, 2, 2, 5, 2, CAST('2026-08-26 14:00:00' AS datetime), CAST('2026-08-26 22:00:00' AS datetime), N'Afternoon — B02 Motorbike 2',  CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (34, 16, 2, 2, 7, 2, CAST('2026-08-26 14:00:00' AS datetime), CAST('2026-08-26 22:00:00' AS datetime), N'Afternoon — B02 SUV Floor',    CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        -- Wed 26 Aug — Night (staff 3, 5)
        (35,  3, 2, 1, 1, 3, CAST('2026-08-26 22:00:00' AS datetime), CAST('2026-08-27 06:00:00' AS datetime), N'Night — B01 Ground Floor',     CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (36,  5, 2, 2, 4, 3, CAST('2026-08-26 22:00:00' AS datetime), CAST('2026-08-27 06:00:00' AS datetime), N'Night — B02 Motorbike 1',      CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),

        -- Thu 27 Aug — Morning
        (37,  3, 2, 1, 1, 1, CAST('2026-08-27 06:00:00' AS datetime), CAST('2026-08-27 14:00:00' AS datetime), N'Morning — B01 Ground Floor',   CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (38,  5, 2, 1, 2, 1, CAST('2026-08-27 06:00:00' AS datetime), CAST('2026-08-27 14:00:00' AS datetime), N'Morning — B01 Second Floor',   CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (39,  6, 2, 1, 3, 1, CAST('2026-08-27 06:00:00' AS datetime), CAST('2026-08-27 14:00:00' AS datetime), N'Morning — B01 Third Floor',    CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (40,  7, 2, 2, 4, 1, CAST('2026-08-27 06:00:00' AS datetime), CAST('2026-08-27 14:00:00' AS datetime), N'Morning — B02 Motorbike 1',    CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (41, 11, 2, 2, 6, 1, CAST('2026-08-27 06:00:00' AS datetime), CAST('2026-08-27 14:00:00' AS datetime), N'Morning — B02 Sedan Floor',    CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        -- Thu 27 Aug — Afternoon
        (42, 12, 2, 1, 1, 2, CAST('2026-08-27 14:00:00' AS datetime), CAST('2026-08-27 22:00:00' AS datetime), N'Afternoon — B01 Ground Floor', CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (43, 13, 2, 1, 2, 2, CAST('2026-08-27 14:00:00' AS datetime), CAST('2026-08-27 22:00:00' AS datetime), N'Afternoon — B01 Second Floor', CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (44, 14, 2, 1, 8, 2, CAST('2026-08-27 14:00:00' AS datetime), CAST('2026-08-27 22:00:00' AS datetime), N'Afternoon — B01 Fourth Floor', CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (45, 15, 2, 2, 5, 2, CAST('2026-08-27 14:00:00' AS datetime), CAST('2026-08-27 22:00:00' AS datetime), N'Afternoon — B02 Motorbike 2',  CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (46, 16, 2, 2, 7, 2, CAST('2026-08-27 14:00:00' AS datetime), CAST('2026-08-27 22:00:00' AS datetime), N'Afternoon — B02 SUV Floor',    CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        -- Thu 27 Aug — Night (staff 6, 7)
        (47,  6, 2, 1, 1, 3, CAST('2026-08-27 22:00:00' AS datetime), CAST('2026-08-28 06:00:00' AS datetime), N'Night — B01 Ground Floor',     CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (48,  7, 2, 2, 4, 3, CAST('2026-08-27 22:00:00' AS datetime), CAST('2026-08-28 06:00:00' AS datetime), N'Night — B02 Motorbike 1',      CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),

        -- Fri 28 Aug — Morning
        (49,  3, 2, 1, 1, 1, CAST('2026-08-28 06:00:00' AS datetime), CAST('2026-08-28 14:00:00' AS datetime), N'Morning — B01 Ground Floor',   CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (50,  5, 2, 1, 2, 1, CAST('2026-08-28 06:00:00' AS datetime), CAST('2026-08-28 14:00:00' AS datetime), N'Morning — B01 Second Floor',   CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (51,  6, 2, 1, 3, 1, CAST('2026-08-28 06:00:00' AS datetime), CAST('2026-08-28 14:00:00' AS datetime), N'Morning — B01 Third Floor',    CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (52,  7, 2, 2, 4, 1, CAST('2026-08-28 06:00:00' AS datetime), CAST('2026-08-28 14:00:00' AS datetime), N'Morning — B02 Motorbike 1',    CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (53, 11, 2, 2, 6, 1, CAST('2026-08-28 06:00:00' AS datetime), CAST('2026-08-28 14:00:00' AS datetime), N'Morning — B02 Sedan Floor',    CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        -- Fri 28 Aug — Afternoon
        (54, 12, 2, 1, 1, 2, CAST('2026-08-28 14:00:00' AS datetime), CAST('2026-08-28 22:00:00' AS datetime), N'Afternoon — B01 Ground Floor', CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (55, 13, 2, 1, 2, 2, CAST('2026-08-28 14:00:00' AS datetime), CAST('2026-08-28 22:00:00' AS datetime), N'Afternoon — B01 Second Floor', CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (56, 14, 2, 1, 8, 2, CAST('2026-08-28 14:00:00' AS datetime), CAST('2026-08-28 22:00:00' AS datetime), N'Afternoon — B01 Fourth Floor', CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (57, 15, 2, 2, 5, 2, CAST('2026-08-28 14:00:00' AS datetime), CAST('2026-08-28 22:00:00' AS datetime), N'Afternoon — B02 Motorbike 2',  CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (58, 16, 2, 2, 7, 2, CAST('2026-08-28 14:00:00' AS datetime), CAST('2026-08-28 22:00:00' AS datetime), N'Afternoon — B02 SUV Floor',    CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        -- Fri 28 Aug — Night (staff 3, 5)
        (59,  3, 2, 1, 1, 3, CAST('2026-08-28 22:00:00' AS datetime), CAST('2026-08-29 06:00:00' AS datetime), N'Night — B01 Ground Floor',     CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (60,  5, 2, 2, 4, 3, CAST('2026-08-28 22:00:00' AS datetime), CAST('2026-08-29 06:00:00' AS datetime), N'Night — B02 Motorbike 1',      CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),

        -- Sat 29 Aug — Morning
        (61,  3, 2, 1, 1, 1, CAST('2026-08-29 06:00:00' AS datetime), CAST('2026-08-29 14:00:00' AS datetime), N'Morning — B01 Ground Floor',   CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (62,  5, 2, 1, 2, 1, CAST('2026-08-29 06:00:00' AS datetime), CAST('2026-08-29 14:00:00' AS datetime), N'Morning — B01 Second Floor',   CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (63,  6, 2, 1, 3, 1, CAST('2026-08-29 06:00:00' AS datetime), CAST('2026-08-29 14:00:00' AS datetime), N'Morning — B01 Third Floor',    CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (64,  7, 2, 2, 4, 1, CAST('2026-08-29 06:00:00' AS datetime), CAST('2026-08-29 14:00:00' AS datetime), N'Morning — B02 Motorbike 1',    CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (65, 11, 2, 2, 6, 1, CAST('2026-08-29 06:00:00' AS datetime), CAST('2026-08-29 14:00:00' AS datetime), N'Morning — B02 Sedan Floor',    CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        -- Sat 29 Aug — Afternoon
        (66, 12, 2, 1, 1, 2, CAST('2026-08-29 14:00:00' AS datetime), CAST('2026-08-29 22:00:00' AS datetime), N'Afternoon — B01 Ground Floor', CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (67, 13, 2, 1, 2, 2, CAST('2026-08-29 14:00:00' AS datetime), CAST('2026-08-29 22:00:00' AS datetime), N'Afternoon — B01 Second Floor', CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (68, 14, 2, 1, 8, 2, CAST('2026-08-29 14:00:00' AS datetime), CAST('2026-08-29 22:00:00' AS datetime), N'Afternoon — B01 Fourth Floor', CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (69, 15, 2, 2, 5, 2, CAST('2026-08-29 14:00:00' AS datetime), CAST('2026-08-29 22:00:00' AS datetime), N'Afternoon — B02 Motorbike 2',  CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (70, 16, 2, 2, 7, 2, CAST('2026-08-29 14:00:00' AS datetime), CAST('2026-08-29 22:00:00' AS datetime), N'Afternoon — B02 SUV Floor',    CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        -- Sat 29 Aug — Night (staff 6, 7)
        (71,  6, 2, 1, 1, 3, CAST('2026-08-29 22:00:00' AS datetime), CAST('2026-08-30 06:00:00' AS datetime), N'Night — B01 Ground Floor',     CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (72,  7, 2, 2, 4, 3, CAST('2026-08-29 22:00:00' AS datetime), CAST('2026-08-30 06:00:00' AS datetime), N'Night — B02 Motorbike 1',      CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),

        -- Sun 30 Aug — Morning
        (73,  3, 2, 1, 1, 1, CAST('2026-08-30 06:00:00' AS datetime), CAST('2026-08-30 14:00:00' AS datetime), N'Morning — B01 Ground Floor',   CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (74,  5, 2, 1, 2, 1, CAST('2026-08-30 06:00:00' AS datetime), CAST('2026-08-30 14:00:00' AS datetime), N'Morning — B01 Second Floor',   CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (75,  6, 2, 1, 3, 1, CAST('2026-08-30 06:00:00' AS datetime), CAST('2026-08-30 14:00:00' AS datetime), N'Morning — B01 Third Floor',    CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (76,  7, 2, 2, 4, 1, CAST('2026-08-30 06:00:00' AS datetime), CAST('2026-08-30 14:00:00' AS datetime), N'Morning — B02 Motorbike 1',    CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (77, 11, 2, 2, 6, 1, CAST('2026-08-30 06:00:00' AS datetime), CAST('2026-08-30 14:00:00' AS datetime), N'Morning — B02 Sedan Floor',    CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        -- Sun 30 Aug — Afternoon
        (78, 12, 2, 1, 1, 2, CAST('2026-08-30 14:00:00' AS datetime), CAST('2026-08-30 22:00:00' AS datetime), N'Afternoon — B01 Ground Floor', CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (79, 13, 2, 1, 2, 2, CAST('2026-08-30 14:00:00' AS datetime), CAST('2026-08-30 22:00:00' AS datetime), N'Afternoon — B01 Second Floor', CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (80, 14, 2, 1, 8, 2, CAST('2026-08-30 14:00:00' AS datetime), CAST('2026-08-30 22:00:00' AS datetime), N'Afternoon — B01 Fourth Floor', CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (81, 15, 2, 2, 5, 2, CAST('2026-08-30 14:00:00' AS datetime), CAST('2026-08-30 22:00:00' AS datetime), N'Afternoon — B02 Motorbike 2',  CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (82, 16, 2, 2, 7, 2, CAST('2026-08-30 14:00:00' AS datetime), CAST('2026-08-30 22:00:00' AS datetime), N'Afternoon — B02 SUV Floor',    CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        -- Sun 30 Aug — Night (staff 11, 3)
        (83, 11, 2, 1, 1, 3, CAST('2026-08-30 22:00:00' AS datetime), CAST('2026-08-31 06:00:00' AS datetime), N'Night — B01 Ground Floor',     CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime)),
        (84,  3, 2, 2, 4, 3, CAST('2026-08-30 22:00:00' AS datetime), CAST('2026-08-31 06:00:00' AS datetime), N'Night — B02 Motorbike 1',      CAST('2026-08-21 09:00:00' AS datetime), CAST('2026-08-21 09:00:00' AS datetime))
    ) AS src(assignment_id, staff_id, assigned_by_staff_id, building_id, floor_id, shift_template_id, start_at, end_at, note, created_at, updated_at);
    SET IDENTITY_INSERT [dbo].[Staff_assignment] OFF;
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

    -- =====================================================================
    -- 6c. Parking_slot for Building 1 Fourth Floor (Zone H1 - Hybrid Parking)
    --     H1-001..H1-030: 30 Sedan slots
    --     H1-031..H1-060: 30 SUV slots
    --     Zero seed session/booking records attached (100% Available for full removal testing)
    -- =====================================================================
    SET IDENTITY_INSERT [dbo].[Parking_slot] ON;

    ;WITH Nums(n) AS (
        SELECT 1
        UNION ALL
        SELECT n + 1 FROM Nums WHERE n < 60
    )
    INSERT INTO [dbo].[Parking_slot] ([slot_id],[area_id],[slot_code],[slot_type],[status])
    SELECT
        744 + n.n,
        11 AS area_id,
        'H1-' + RIGHT('000' + CAST(n.n AS varchar(3)), 3),
        CASE WHEN n.n <= 30 THEN 'Sedan' ELSE 'SUV' END,
        'Empty'
    FROM Nums n
    OPTION (MAXRECURSION 100);

    SET IDENTITY_INSERT [dbo].[Parking_slot] OFF;
    GO

    -- Synchronize slot created_at timestamps with facility container hierarchy:
    UPDATE [dbo].[Parking_slot] SET [created_at] = '2026-06-01 08:45:00' WHERE [area_id] IN (1, 2);
    UPDATE [dbo].[Parking_slot] SET [created_at] = '2026-06-05 09:30:00' WHERE [area_id] IN (3, 4);
    UPDATE [dbo].[Parking_slot] SET [created_at] = '2026-06-15 10:30:00' WHERE [area_id] = 5;
    UPDATE [dbo].[Parking_slot] SET [created_at] = '2026-06-25 11:30:00' WHERE [area_id] = 11;
    UPDATE [dbo].[Parking_slot] SET [created_at] = '2026-07-01 08:45:00' WHERE [area_id] = 6;
    UPDATE [dbo].[Parking_slot] SET [created_at] = '2026-07-05 09:30:00' WHERE [area_id] = 7;
    UPDATE [dbo].[Parking_slot] SET [created_at] = '2026-07-10 10:30:00' WHERE [area_id] IN (8, 9);
    UPDATE [dbo].[Parking_slot] SET [created_at] = '2026-07-15 11:30:00' WHERE [area_id] = 10;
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
    -- 8. Bookings (Dynamic Relative Times: Overdue, Awaiting, Next 0-5 hours, Historical, and Far Future)
    -- =====================================================================
    SET IDENTITY_INSERT dbo.Booking ON;
    INSERT INTO dbo.Booking
        (booking_id, customer_name, customer_email, license_plate,
        vehicle_type_id, slot_id, target_time, departure_time, created_at, status,
        payment_method, vnpay_txn_ref, cancellation_reason, edit_reason)
    VALUES
    -- A. Overdue arrivals (missed arrival window today)
    (1, N'Nguyen Minh Anh', 'baondq47@gmail.com', '51A-123.45', 1, 1, DATEADD(minute, -45, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (2, N'Tran Thu Ha', 'phamankhangcm@gmail.com', '30G-456.78', 1, 2, DATEADD(minute, -30, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (3, N'Le Quang Huy', 'quocbaophulong@gmail.com', '59P2-789.01', 1, 3, DATEADD(minute, -20, SYSDATETIME()), NULL, SYSDATETIME(), 'needs-review', 'Cash', NULL, NULL, N'Demo booking requires staff review.'),

    -- B. Current / Awaiting Arrival (due right now / within grace period)
    (4, N'Pham Tung Duong', 'dphamtung123@gmail.com', '43A-234.56', 1, 4, DATEADD(minute, -5, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (5, N'Vo Ngoc Lan', 'ngoclan@gmail.com', '92F1-567.89', 1, 5, DATEADD(minute, -2, SYSDATETIME()), NULL, SYSDATETIME(), 'canceled', 'Cash', NULL, N'Customer requested cancellation.', NULL),
    (6, N'Dang Thanh Nam', 'thanhnam@gmail.com', '60C-345.67', 1, 6, DATEADD(minute, 0, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (7, N'Bui Mai Phuong', 'maiphuong@gmail.com', '37K1-678.90', 1, 7, DATEADD(minute, -8, SYSDATETIME()), NULL, SYSDATETIME(), 'pending-approval', 'Cash', NULL, NULL, NULL),

    -- C. Upcoming Reservations (Span of next 15m to 5 hours - varying times)
    (8, N'Hoang Duc Long', 'duclong@gmail.com', '29H-901.23', 1, 8, DATEADD(minute, 15, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (9, N'Nguyen Kim Oanh', 'kimoanh@gmail.com', '47T-234.56', 1, 9, DATEADD(minute, 20, SYSDATETIME()), NULL, SYSDATETIME(), 'occupied', 'Cash', NULL, NULL, NULL),
    (10, N'Ta Minh Khoa', 'minhkhoa@gmail.com', '88A-567.89', 1, 10, DATEADD(minute, 25, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (11, N'Ho Hoang Phuong', 'hoangphuong@gmail.com', '15A-719.93', 1, 14, DATEADD(minute, 35, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (12, N'Ho Kim Linh', 'kimlinh@gmail.com', '70A-909.60', 1, 27, DATEADD(minute, 45, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (13, N'Ngo Van Phong', 'vanphong@gmail.com', '47C-230.76', 3, 313, DATEADD(minute, 60, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (14, N'Nguyen Duc Trang', 'ductrang@gmail.com', '94A-365.63', 3, 314, DATEADD(minute, 75, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (15, N'Ly Huu Bao', 'huubao@gmail.com', '23C-558.86', 2, 193, DATEADD(minute, 90, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (16, N'Ngo Minh Tuan', 'minhtuan@gmail.com', '69C-401.54', 2, 194, DATEADD(minute, 110, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (17, N'Pham Kim Nam', 'kimnam@gmail.com', '23C-773.33', 1, 20, DATEADD(minute, 130, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (18, N'Nguyen Mai Bao', 'maibao@gmail.com', '12C-493.49', 1, 26, DATEADD(minute, 150, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (19, N'Nguyen Minh Hien', 'minhhien@gmail.com', '69A-229.16', 1, 30, DATEADD(minute, 175, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (20, N'Nguyen Thi Bao', 'thibao@gmail.com', '41C-846.95', 2, 195, DATEADD(minute, 195, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (21, N'Do Xuan Kien', 'xuankien@gmail.com', '26C-306.79', 1, 5, DATEADD(minute, 215, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (22, N'Ho Gia Long', 'gialong@gmail.com', '73A-902.32', 2, 196, DATEADD(minute, 240, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (23, N'Ho Xuan Long', 'xuanlong@gmail.com', '27C-273.87', 1, 33, DATEADD(minute, 260, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (24, N'Bui Quang Lan', 'quanglan@gmail.com', '21C-435.21', 3, 315, DATEADD(minute, 280, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (25, N'Ly Gia Nam', 'gianam@gmail.com', '14C-840.60', 3, 316, DATEADD(minute, 15, SYSDATETIME()), NULL, SYSDATETIME(), 'canceled', 'Cash', NULL, N'Customer requested cancellation.', NULL),
    (26, N'Dang Minh Huy', 'minhhuy@gmail.com', '54A-808.86', 1, 31, DATEADD(minute, 295, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (27, N'Phan Thanh Khoa', 'thanhkhoa@gmail.com', '30C-874.45', 2, 197, DATEADD(minute, 310, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (28, N'Le Minh Ha', 'minhha@gmail.com', '38C-579.69', 1, 43, DATEADD(minute, 20, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (29, N'Ho Thanh Oanh', 'thanhoanh@gmail.com', '39A-922.71', 1, 25, DATEADD(minute, 40, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (30, N'Ho Kim Huyen', 'kimhuyen@gmail.com', '35A-531.93', 2, 198, DATEADD(minute, 65, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (31, N'Ly Xuan Trang', 'xuantrang@gmail.com', '86A-974.77', 2, 199, DATEADD(minute, 85, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (32, N'Bui Minh Lan', 'minhlan@gmail.com', '70A-490.16', 1, 19, DATEADD(minute, 120, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (33, N'Ngo Thu Dat', 'thudat@gmail.com', '40C-793.25', 1, 31, DATEADD(minute, 140, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (34, N'Ly Thu Hien', 'thuhien@gmail.com', '41C-109.40', 1, 4, DATEADD(minute, 160, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (35, N'Ly Thu Ha', 'thuha@gmail.com', '24A-688.11', 3, 317, DATEADD(minute, 180, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (36, N'Phan Duc Phat', 'ducphat@gmail.com', '52A-410.16', 1, 7, DATEADD(minute, 205, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (37, N'Bui Minh Long', 'minhlong@gmail.com', '57C-463.65', 1, 41, DATEADD(minute, 225, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (38, N'Bui Van Khoa', 'vankhoa@gmail.com', '83A-866.12', 1, 40, DATEADD(minute, 250, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (39, N'Le Minh Trang', 'minhtrang@gmail.com', '25A-187.95', 3, 318, DATEADD(minute, 270, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (40, N'Dang Van Long', 'vanlong@gmail.com', '78C-741.17', 3, 319, DATEADD(minute, 290, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (41, N'Le Quang Huyen', 'quanghuyen@gmail.com', '97C-911.18', 2, 200, DATEADD(minute, 305, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (42, N'Tran Thu Linh', 'thulinh@gmail.com', '40C-206.12', 1, 19, DATEADD(minute, 18, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (43, N'Phan Thanh Huy', 'thanhhuy@gmail.com', '45C-696.60', 1, 28, DATEADD(minute, 48, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (44, N'Phan Minh Huyen', 'minhhuyen@gmail.com', '45A-202.72', 3, 320, DATEADD(minute, 95, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (45, N'Tran Duc Nam', 'ducnam@gmail.com', '42C-948.69', 3, 321, DATEADD(minute, 135, SYSDATETIME()), NULL, SYSDATETIME(), 'canceled', 'Cash', NULL, N'Customer requested cancellation.', NULL),
    (46, N'Vu Thu Tuan', 'thutuan@gmail.com', '47A-278.63', 1, 47, DATEADD(minute, 145, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (47, N'Pham Duc Oanh', 'ducoanh@gmail.com', '68C-808.87', 2, 201, DATEADD(minute, 185, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),
    (48, N'Pham Mai Hien', 'maihien@gmail.com', '57A-334.73', 3, 322, DATEADD(minute, 230, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (49, N'Pham Quang Nam', 'quangnam@gmail.com', '54C-454.78', 2, 202, DATEADD(minute, 275, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'Cash', NULL, NULL, NULL),
    (50, N'Tran Thi Long', 'thilong@gmail.com', '10A-260.18', 3, 323, DATEADD(minute, 300, SYSDATETIME()), NULL, SYSDATETIME(), 'active', 'VNPay', NULL, NULL, NULL),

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
    -- 8b. Additional bookings:
    --     52 occupied (28 account + 24 guest, with open tickets in 10b)
    --     142 reserved (97 account + 45 guest, spread over the next 20 days)
    --     Spread across both buildings and all three vehicle types.
    -- =====================================================================
    SET IDENTITY_INSERT dbo.Booking ON;
    INSERT INTO [dbo].[Booking] ([booking_id],[customer_name],[customer_email],[license_plate],[vehicle_type_id],[slot_id],[target_time],[departure_time],[status],[payment_method]) VALUES
    (81, N'Nguyen Van An', 'cust051@gmail.com', '22T-537.59', 1, 28, DATEADD(hour, -2, SYSDATETIME()), NULL, 'occupied', 'VNPay'),
    (82, N'Tran Van Binh', 'cust052@gmail.com', '81P-560.26', 1, 6, DATEADD(hour, -3, SYSDATETIME()), NULL, 'occupied', 'Cash'),
    (83, N'Le Van Cuong', 'cust053@gmail.com', '50C-467.58', 1, 53, DATEADD(hour, -4, SYSDATETIME()), NULL, 'occupied', 'VNPay'),
    (84, N'Pham Van Dung', 'cust054@gmail.com', '71E-786.77', 1, 185, DATEADD(hour, -5, SYSDATETIME()), NULL, 'occupied', 'Cash'),
    (85, N'Hoang Van Em', 'cust055@gmail.com', '74I-822.52', 1, 143, DATEADD(hour, -30, SYSDATETIME()), DATEADD(hour, -28, SYSDATETIME()), 'occupied', 'VNPay'),
    (86, N'Vu Van Phuong', 'cust056@gmail.com', '32N-288.57', 2, 252, DATEADD(hour, -7, SYSDATETIME()), NULL, 'occupied', 'Cash'),
    (87, N'Dang Van Giang', 'cust057@gmail.com', '59V-675.21', 2, 193, DATEADD(hour, -2, SYSDATETIME()), NULL, 'occupied', 'VNPay'),
    (88, N'Bui Van Khang', 'cust058@gmail.com', '37K-192.86', 2, 220, DATEADD(hour, -3, SYSDATETIME()), NULL, 'occupied', 'Cash'),
    (89, N'Do Van Lan', 'cust059@gmail.com', '91R-569.45', 2, 227, DATEADD(hour, -4, SYSDATETIME()), NULL, 'occupied', 'VNPay'),
    (90, N'Ngo Van Long', 'cust060@gmail.com', '42W-914.34', 2, 264, DATEADD(hour, -5, SYSDATETIME()), NULL, 'occupied', 'Cash'),
    (91, N'Duong Van Nam', 'cust061@gmail.com', '56J-582.53', 3, 341, DATEADD(hour, -6, SYSDATETIME()), NULL, 'occupied', 'VNPay'),
    (92, N'Ly Van Oanh', 'cust062@gmail.com', '92N-938.72', 3, 328, DATEADD(hour, -7, SYSDATETIME()), NULL, 'occupied', 'Cash'),
    (93, N'Dinh Van Phat', 'cust063@gmail.com', '17J-268.46', 3, 320, DATEADD(hour, -2, SYSDATETIME()), NULL, 'occupied', 'VNPay'),
    (94, N'Ta Van Quan', 'cust064@gmail.com', '52S-430.17', 3, 343, DATEADD(hour, -3, SYSDATETIME()), NULL, 'occupied', 'Cash'),
    (95, N'Vo Van Sang', 'cust065@gmail.com', '66O-812.32', 3, 319, DATEADD(hour, -4, SYSDATETIME()), NULL, 'occupied', 'VNPay'),
    (96, N'Phan Van Tam', 'cust066@gmail.com', '53F-952.51', 1, 531, DATEADD(hour, -5, SYSDATETIME()), NULL, 'occupied', 'Cash'),
    (97, N'Cao Van Uyen', 'cust067@gmail.com', '48A-337.57', 1, 435, DATEADD(hour, -6, SYSDATETIME()), NULL, 'occupied', 'VNPay'),
    (98, N'Mai Van Vinh', 'cust068@gmail.com', '45X-450.94', 1, 549, DATEADD(hour, -7, SYSDATETIME()), NULL, 'occupied', 'Cash'),
    (99, N'Trinh Van Yen', 'cust069@gmail.com', '94Q-509.95', 1, 508, DATEADD(hour, -2, SYSDATETIME()), NULL, 'occupied', 'VNPay'),
    (100, N'Kieu Van Bao', 'cust070@gmail.com', '63Z-820.39', 1, 427, DATEADD(hour, -3, SYSDATETIME()), NULL, 'occupied', 'Cash'),
    (101, N'Luong Van Chi', 'cust071@gmail.com', '71V-304.89', 2, 647, DATEADD(hour, -4, SYSDATETIME()), NULL, 'occupied', 'VNPay'),
    (102, N'Ninh Van Dat', 'cust072@gmail.com', '36M-271.40', 2, 642, DATEADD(hour, -5, SYSDATETIME()), NULL, 'occupied', 'Cash'),
    (103, N'Ong Van Ha', 'cust073@gmail.com', '61H-700.49', 2, 575, DATEADD(hour, -6, SYSDATETIME()), NULL, 'occupied', 'VNPay'),
    (104, N'Phi Van Hung', 'cust074@gmail.com', '77X-405.92', 2, 649, DATEADD(hour, -7, SYSDATETIME()), NULL, 'occupied', 'Cash'),
    (105, N'Quach Van Khanh', 'cust075@gmail.com', '54I-301.61', 3, 706, DATEADD(hour, -2, SYSDATETIME()), NULL, 'occupied', 'VNPay'),
    (106, N'To Van Linh', 'cust076@gmail.com', '56L-815.94', 3, 739, DATEADD(hour, -3, SYSDATETIME()), NULL, 'occupied', 'Cash'),
    (107, N'Chau Van My', 'cust077@gmail.com', '80S-902.66', 3, 698, DATEADD(hour, -4, SYSDATETIME()), NULL, 'occupied', 'VNPay'),
    (108, N'Ha Van Nga', 'cust078@gmail.com', '39W-942.73', 3, 695, DATEADD(hour, -5, SYSDATETIME()), NULL, 'occupied', 'Cash'),
    (109, N'Nguyen Van An', 'guest001@gmail.com', '85S-250.65', 1, 9, DATEADD(hour, -2, SYSDATETIME()), NULL, 'occupied', 'Cash'),
    (110, N'Pham Thanh Khang', 'guest002@gmail.com', '36J-164.18', 1, 20, DATEADD(hour, -3, SYSDATETIME()), NULL, 'occupied', 'VNPay'),
    (111, N'Dang Hoang Sang', 'guest003@gmail.com', '78B-382.41', 1, 173, DATEADD(hour, -4, SYSDATETIME()), NULL, 'occupied', 'Cash'),
    (112, N'Ngo Van Dat', 'guest004@gmail.com', '64W-623.61', 1, 190, DATEADD(hour, -5, SYSDATETIME()), NULL, 'occupied', 'VNPay'),
    (113, N'Dinh Thanh Phong', 'guest005@gmail.com', '92B-127.24', 2, 276, DATEADD(hour, -6, SYSDATETIME()), NULL, 'occupied', 'Cash'),
    (114, N'Phan Hoang Phuong', 'guest006@gmail.com', '63U-506.54', 2, 312, DATEADD(hour, -7, SYSDATETIME()), NULL, 'occupied', 'VNPay'),
    (115, N'Trinh Van Phat', 'guest007@gmail.com', '11Y-316.88', 2, 212, DATEADD(hour, -2, SYSDATETIME()), NULL, 'occupied', 'Cash'),
    (116, N'Ninh Thanh Bao', 'guest008@gmail.com', '89P-123.90', 2, 250, DATEADD(hour, -3, SYSDATETIME()), NULL, 'occupied', 'VNPay'),
    (117, N'Quach Hoang My', 'guest009@gmail.com', '56I-559.78', 3, 324, DATEADD(hour, -4, SYSDATETIME()), NULL, 'occupied', 'Cash'),
    (118, N'Ha Van Dung', 'guest010@gmail.com', '63K-983.71', 3, 340, DATEADD(hour, -5, SYSDATETIME()), NULL, 'occupied', 'VNPay'),
    (119, N'Nguyen Thanh Nam', 'guest011@gmail.com', '34Y-102.52', 3, 336, DATEADD(hour, -6, SYSDATETIME()), NULL, 'occupied', 'Cash'),
    (120, N'Pham Hoang Vinh', 'guest012@gmail.com', '63S-364.62', 3, 354, DATEADD(hour, -7, SYSDATETIME()), NULL, 'occupied', 'VNPay'),
    (121, N'Dang Van Khanh', 'guest013@gmail.com', '64A-552.29', 1, 424, DATEADD(hour, -2, SYSDATETIME()), NULL, 'occupied', 'Cash'),
    (122, N'Ngo Thanh Binh', 'guest014@gmail.com', '71N-145.30', 1, 443, DATEADD(hour, -3, SYSDATETIME()), NULL, 'occupied', 'VNPay'),
    (123, N'Dinh Hoang Lan', 'guest015@gmail.com', '26O-394.40', 1, 557, DATEADD(hour, -4, SYSDATETIME()), NULL, 'occupied', 'Cash'),
    (124, N'Phan Van Tam', 'guest016@gmail.com', '85N-660.68', 1, 521, DATEADD(hour, -5, SYSDATETIME()), NULL, 'occupied', 'VNPay'),
    (125, N'Trinh Thanh Ha', 'guest017@gmail.com', '46L-207.11', 2, 574, DATEADD(hour, -6, SYSDATETIME()), NULL, 'occupied', 'Cash'),
    (126, N'Ninh Hoang Quyen', 'guest018@gmail.com', '51R-223.85', 2, 657, DATEADD(hour, -7, SYSDATETIME()), NULL, 'occupied', 'VNPay'),
    (127, N'Quach Van Giang', 'guest019@gmail.com', '53C-418.62', 2, 595, DATEADD(hour, -2, SYSDATETIME()), NULL, 'occupied', 'Cash'),
    (128, N'Ha Thanh Quan', 'guest020@gmail.com', '72C-504.50', 2, 677, DATEADD(hour, -3, SYSDATETIME()), NULL, 'occupied', 'VNPay'),
    (129, N'Nguyen Hoang Chi', 'guest021@gmail.com', '15L-105.41', 3, 689, DATEADD(hour, -4, SYSDATETIME()), NULL, 'occupied', 'Cash'),
    (130, N'Pham Van Nga', 'guest022@gmail.com', '91H-384.72', 3, 737, DATEADD(hour, -5, SYSDATETIME()), NULL, 'occupied', 'VNPay'),
    (131, N'Dang Thanh Em', 'guest023@gmail.com', '89Y-267.62', 3, 713, DATEADD(hour, -6, SYSDATETIME()), NULL, 'occupied', 'Cash'),
    (132, N'Ngo Hoang Oanh', 'guest024@gmail.com', '54Y-144.11', 3, 742, DATEADD(hour, -7, SYSDATETIME()), NULL, 'occupied', 'VNPay'),
    (133, N'Trieu Van Phong', 'cust079@gmail.com', '41I-415.56', 1, 115, DATEADD(minute, 0, DATEADD(hour, 6, DATEADD(day, 0, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (134, N'Dang Van Quyen', 'cust080@gmail.com', '48B-765.64', 1, 72, DATEADD(minute, 7, DATEADD(hour, 9, DATEADD(day, 1, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (135, N'Nguyen Thi Binh', 'cust081@gmail.com', '41J-619.52', 1, 148, DATEADD(minute, 14, DATEADD(hour, 12, DATEADD(day, 2, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (136, N'Tran Thi Cuong', 'cust082@gmail.com', '50Z-191.82', 1, 70, DATEADD(minute, 21, DATEADD(hour, 15, DATEADD(day, 3, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (137, N'Le Thi Dung', 'cust083@gmail.com', '81M-306.28', 1, 77, DATEADD(minute, 28, DATEADD(hour, 18, DATEADD(day, 4, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (138, N'Pham Thi Em', 'cust084@gmail.com', '37M-313.37', 1, 150, DATEADD(minute, 35, DATEADD(hour, 6, DATEADD(day, 5, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (139, N'Hoang Thi Phuong', 'cust085@gmail.com', '47B-298.43', 1, 161, DATEADD(minute, 42, DATEADD(hour, 9, DATEADD(day, 6, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (140, N'Vu Thi Giang', 'cust086@gmail.com', '26R-557.83', 1, 122, DATEADD(minute, 49, DATEADD(hour, 12, DATEADD(day, 7, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (141, N'Dang Thi Khang', 'cust087@gmail.com', '87O-679.36', 1, 18, DATEADD(minute, 56, DATEADD(hour, 15, DATEADD(day, 8, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (142, N'Bui Thi Lan', 'cust088@gmail.com', '18Q-167.30', 1, 17, DATEADD(minute, 3, DATEADD(hour, 18, DATEADD(day, 9, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (143, N'Do Thi Long', 'cust089@gmail.com', '93A-486.97', 1, 145, DATEADD(minute, 10, DATEADD(hour, 6, DATEADD(day, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (144, N'Ngo Thi Nam', 'cust090@gmail.com', '72O-495.86', 1, 114, DATEADD(minute, 17, DATEADD(hour, 9, DATEADD(day, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (145, N'Duong Thi Oanh', 'cust091@gmail.com', '50O-374.27', 1, 78, DATEADD(minute, 24, DATEADD(hour, 12, DATEADD(day, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (146, N'Ly Thi Phat', 'cust092@gmail.com', '60L-194.18', 1, 98, DATEADD(minute, 31, DATEADD(hour, 15, DATEADD(day, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (147, N'Dinh Thi Quan', 'cust093@gmail.com', '65T-864.20', 1, 108, DATEADD(minute, 38, DATEADD(hour, 18, DATEADD(day, 14, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (148, N'Ta Thi Sang', 'cust094@gmail.com', '42Q-711.28', 1, 180, DATEADD(minute, 45, DATEADD(hour, 6, DATEADD(day, 15, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (149, N'Vo Thi Tam', 'cust095@gmail.com', '73C-361.71', 1, 62, DATEADD(minute, 52, DATEADD(hour, 9, DATEADD(day, 16, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (150, N'Phan Thi Uyen', 'cust096@gmail.com', '79Z-241.14', 2, 256, DATEADD(minute, 59, DATEADD(hour, 12, DATEADD(day, 17, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (151, N'Cao Thi Vinh', 'cust097@gmail.com', '30F-918.25', 2, 307, DATEADD(minute, 6, DATEADD(hour, 15, DATEADD(day, 18, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (152, N'Mai Thi Yen', 'cust098@gmail.com', '93S-529.63', 2, 273, DATEADD(minute, 13, DATEADD(hour, 18, DATEADD(day, 19, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (153, N'Trinh Thi Bao', 'cust099@gmail.com', '18S-664.62', 2, 269, DATEADD(minute, 20, DATEADD(hour, 6, DATEADD(day, 0, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (154, N'Kieu Thi Chi', 'cust100@gmail.com', '16P-389.10', 2, 240, DATEADD(minute, 27, DATEADD(hour, 9, DATEADD(day, 1, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (155, N'Luong Thi Dat', 'cust101@gmail.com', '69X-828.56', 2, 270, DATEADD(minute, 34, DATEADD(hour, 12, DATEADD(day, 2, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (156, N'Ninh Thi Ha', 'cust102@gmail.com', '85K-922.68', 2, 262, DATEADD(minute, 41, DATEADD(hour, 15, DATEADD(day, 3, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (157, N'Ong Thi Hung', 'cust103@gmail.com', '83C-204.88', 2, 223, DATEADD(minute, 48, DATEADD(hour, 18, DATEADD(day, 4, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (158, N'Phi Thi Khanh', 'cust104@gmail.com', '75Q-214.47', 2, 241, DATEADD(minute, 55, DATEADD(hour, 6, DATEADD(day, 5, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (159, N'Quach Thi Linh', 'cust105@gmail.com', '50Z-359.24', 2, 285, DATEADD(minute, 2, DATEADD(hour, 9, DATEADD(day, 6, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (160, N'To Thi My', 'cust106@gmail.com', '46O-312.31', 2, 218, DATEADD(minute, 9, DATEADD(hour, 12, DATEADD(day, 7, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (161, N'Chau Thi Nga', 'cust107@gmail.com', '96L-349.49', 2, 310, DATEADD(minute, 16, DATEADD(hour, 15, DATEADD(day, 8, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (162, N'Ha Thi Phong', 'cust108@gmail.com', '87M-427.51', 2, 279, DATEADD(minute, 23, DATEADD(hour, 18, DATEADD(day, 9, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (163, N'Trieu Thi Quyen', 'cust109@gmail.com', '33G-573.57', 2, 272, DATEADD(minute, 30, DATEADD(hour, 6, DATEADD(day, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (164, N'Dang Thi An', 'cust110@gmail.com', '30R-594.10', 2, 245, DATEADD(minute, 37, DATEADD(hour, 9, DATEADD(day, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (165, N'Nguyen Minh Cuong', 'cust111@gmail.com', '55K-763.31', 2, 254, DATEADD(minute, 44, DATEADD(hour, 12, DATEADD(day, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (166, N'Tran Minh Dung', 'cust112@gmail.com', '82K-585.76', 2, 196, DATEADD(minute, 51, DATEADD(hour, 15, DATEADD(day, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (167, N'Le Minh Em', 'cust113@gmail.com', '40C-125.92', 3, 317, DATEADD(minute, 58, DATEADD(hour, 18, DATEADD(day, 14, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (168, N'Pham Minh Phuong', 'cust114@gmail.com', '14G-222.96', 3, 349, DATEADD(minute, 5, DATEADD(hour, 6, DATEADD(day, 15, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (169, N'Hoang Minh Giang', 'cust115@gmail.com', '22N-908.24', 3, 350, DATEADD(minute, 12, DATEADD(hour, 9, DATEADD(day, 16, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (170, N'Vu Minh Khang', 'cust116@gmail.com', '94X-908.70', 3, 322, DATEADD(minute, 19, DATEADD(hour, 12, DATEADD(day, 17, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (171, N'Dang Minh Lan', 'cust117@gmail.com', '93B-387.64', 3, 333, DATEADD(minute, 26, DATEADD(hour, 15, DATEADD(day, 18, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (172, N'Bui Minh Long', 'cust118@gmail.com', '65P-425.47', 3, 347, DATEADD(minute, 33, DATEADD(hour, 18, DATEADD(day, 19, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (173, N'Do Minh Nam', 'cust119@gmail.com', '42Y-711.97', 3, 314, DATEADD(minute, 40, DATEADD(hour, 6, DATEADD(day, 0, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (174, N'Ngo Minh Oanh', 'cust120@gmail.com', '59I-933.77', 3, 366, DATEADD(minute, 47, DATEADD(hour, 9, DATEADD(day, 1, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (175, N'Duong Minh Phat', 'cust121@gmail.com', '39Y-915.89', 3, 355, DATEADD(minute, 54, DATEADD(hour, 12, DATEADD(day, 2, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (176, N'Ly Minh Quan', 'cust122@gmail.com', '38R-199.31', 3, 363, DATEADD(minute, 1, DATEADD(hour, 15, DATEADD(day, 3, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (177, N'Dinh Minh Sang', 'cust123@gmail.com', '69I-860.26', 3, 351, DATEADD(minute, 8, DATEADD(hour, 18, DATEADD(day, 4, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (178, N'Ta Minh Tam', 'cust124@gmail.com', '31T-995.36', 3, 330, DATEADD(minute, 15, DATEADD(hour, 6, DATEADD(day, 5, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (179, N'Vo Minh Uyen', 'cust125@gmail.com', '93C-443.80', 3, 352, DATEADD(minute, 22, DATEADD(hour, 9, DATEADD(day, 6, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (180, N'Phan Minh Vinh', 'cust126@gmail.com', '14E-878.54', 3, 367, DATEADD(minute, 29, DATEADD(hour, 12, DATEADD(day, 7, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (181, N'Cao Minh Yen', 'cust127@gmail.com', '18I-223.66', 3, 360, DATEADD(minute, 36, DATEADD(hour, 15, DATEADD(day, 8, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (182, N'Mai Minh Bao', 'cust128@gmail.com', '92R-673.96', 3, 370, DATEADD(minute, 43, DATEADD(hour, 18, DATEADD(day, 9, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (183, N'Trinh Minh Chi', 'cust129@gmail.com', '59C-507.60', 1, 409, DATEADD(minute, 50, DATEADD(hour, 6, DATEADD(day, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (184, N'Kieu Minh Dat', 'cust130@gmail.com', '47V-456.35', 1, 560, DATEADD(minute, 57, DATEADD(hour, 9, DATEADD(day, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (185, N'Luong Minh Ha', 'cust131@gmail.com', '54H-738.16', 1, 533, DATEADD(minute, 4, DATEADD(hour, 12, DATEADD(day, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (186, N'Ninh Minh Hung', 'cust132@gmail.com', '54M-400.92', 1, 482, DATEADD(minute, 11, DATEADD(hour, 15, DATEADD(day, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (187, N'Ong Minh Khanh', 'cust133@gmail.com', '72O-899.71', 1, 457, DATEADD(minute, 18, DATEADD(hour, 18, DATEADD(day, 14, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (188, N'Phi Minh Linh', 'cust134@gmail.com', '20M-467.52', 1, 459, DATEADD(minute, 25, DATEADD(hour, 6, DATEADD(day, 15, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (189, N'Quach Minh My', 'cust135@gmail.com', '44L-693.66', 1, 499, DATEADD(minute, 32, DATEADD(hour, 9, DATEADD(day, 16, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (190, N'To Minh Nga', 'cust136@gmail.com', '75U-860.19', 1, 559, DATEADD(minute, 39, DATEADD(hour, 12, DATEADD(day, 17, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (191, N'Chau Minh Phong', 'cust137@gmail.com', '51E-258.73', 1, 375, DATEADD(minute, 46, DATEADD(hour, 15, DATEADD(day, 18, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (192, N'Ha Minh Quyen', 'cust138@gmail.com', '28J-969.60', 1, 386, DATEADD(minute, 53, DATEADD(hour, 18, DATEADD(day, 19, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (193, N'Trieu Minh An', 'cust139@gmail.com', '71I-270.62', 1, 413, DATEADD(minute, 0, DATEADD(hour, 6, DATEADD(day, 0, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (194, N'Dang Minh Binh', 'cust140@gmail.com', '96P-380.44', 1, 470, DATEADD(minute, 7, DATEADD(hour, 9, DATEADD(day, 1, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (195, N'Nguyen Anh Dung', 'cust141@gmail.com', '19Y-331.11', 1, 536, DATEADD(minute, 14, DATEADD(hour, 12, DATEADD(day, 2, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (196, N'Tran Anh Em', 'cust142@gmail.com', '98S-138.48', 1, 535, DATEADD(minute, 21, DATEADD(hour, 15, DATEADD(day, 3, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (197, N'Le Anh Phuong', 'cust143@gmail.com', '61G-259.17', 1, 530, DATEADD(minute, 28, DATEADD(hour, 18, DATEADD(day, 4, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (198, N'Pham Anh Giang', 'cust144@gmail.com', '67T-415.19', 1, 467, DATEADD(minute, 35, DATEADD(hour, 6, DATEADD(day, 5, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (199, N'Hoang Anh Khang', 'cust145@gmail.com', '33Z-885.38', 2, 626, DATEADD(minute, 42, DATEADD(hour, 9, DATEADD(day, 6, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (200, N'Vu Anh Lan', 'cust146@gmail.com', '37F-607.87', 2, 617, DATEADD(minute, 49, DATEADD(hour, 12, DATEADD(day, 7, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (201, N'Dang Anh Long', 'cust147@gmail.com', '60B-827.13', 2, 596, DATEADD(minute, 56, DATEADD(hour, 15, DATEADD(day, 8, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (202, N'Bui Anh Nam', 'cust148@gmail.com', '90F-354.95', 2, 604, DATEADD(minute, 3, DATEADD(hour, 18, DATEADD(day, 9, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (203, N'Do Anh Oanh', 'cust149@gmail.com', '82F-529.65', 2, 664, DATEADD(minute, 10, DATEADD(hour, 6, DATEADD(day, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (204, N'Ngo Anh Phat', 'cust150@gmail.com', '32I-151.97', 2, 666, DATEADD(minute, 17, DATEADD(hour, 9, DATEADD(day, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (205, N'Duong Anh Quan', 'cust151@gmail.com', '12K-536.38', 2, 673, DATEADD(minute, 24, DATEADD(hour, 12, DATEADD(day, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (206, N'Ly Anh Sang', 'cust152@gmail.com', '86B-783.58', 2, 636, DATEADD(minute, 31, DATEADD(hour, 15, DATEADD(day, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (207, N'Dinh Anh Tam', 'cust153@gmail.com', '88J-108.37', 2, 582, DATEADD(minute, 38, DATEADD(hour, 18, DATEADD(day, 14, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (208, N'Ta Anh Uyen', 'cust154@gmail.com', '18I-789.51', 2, 615, DATEADD(minute, 45, DATEADD(hour, 6, DATEADD(day, 15, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (209, N'Vo Anh Vinh', 'cust155@gmail.com', '55Y-536.67', 2, 576, DATEADD(minute, 52, DATEADD(hour, 9, DATEADD(day, 16, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (210, N'Phan Anh Yen', 'cust156@gmail.com', '78I-796.44', 2, 675, DATEADD(minute, 59, DATEADD(hour, 12, DATEADD(day, 17, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (211, N'Cao Anh Bao', 'cust157@gmail.com', '82R-134.24', 2, 608, DATEADD(minute, 6, DATEADD(hour, 15, DATEADD(day, 18, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (212, N'Mai Anh Chi', 'cust158@gmail.com', '71M-480.50', 2, 674, DATEADD(minute, 13, DATEADD(hour, 18, DATEADD(day, 19, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (213, N'Trinh Anh Dat', 'cust159@gmail.com', '78N-857.97', 2, 637, DATEADD(minute, 20, DATEADD(hour, 6, DATEADD(day, 0, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (214, N'Kieu Anh Ha', 'cust160@gmail.com', '80O-645.61', 2, 672, DATEADD(minute, 27, DATEADD(hour, 9, DATEADD(day, 1, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (215, N'Luong Anh Hung', 'cust161@gmail.com', '27H-959.21', 3, 702, DATEADD(minute, 34, DATEADD(hour, 12, DATEADD(day, 2, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (216, N'Ninh Anh Khanh', 'cust162@gmail.com', '87J-442.41', 3, 712, DATEADD(minute, 41, DATEADD(hour, 15, DATEADD(day, 3, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (217, N'Ong Anh Linh', 'cust163@gmail.com', '15Z-196.72', 3, 736, DATEADD(minute, 48, DATEADD(hour, 18, DATEADD(day, 4, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (218, N'Phi Anh My', 'cust164@gmail.com', '65D-858.85', 3, 735, DATEADD(minute, 55, DATEADD(hour, 6, DATEADD(day, 5, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (219, N'Quach Anh Nga', 'cust165@gmail.com', '66W-102.73', 3, 688, DATEADD(minute, 2, DATEADD(hour, 9, DATEADD(day, 6, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (220, N'To Anh Phong', 'cust166@gmail.com', '24Y-690.95', 3, 723, DATEADD(minute, 9, DATEADD(hour, 12, DATEADD(day, 7, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (221, N'Chau Anh Quyen', 'cust167@gmail.com', '49D-416.94', 3, 728, DATEADD(minute, 16, DATEADD(hour, 15, DATEADD(day, 8, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (222, N'Ha Anh An', 'cust168@gmail.com', '32V-434.23', 3, 743, DATEADD(minute, 23, DATEADD(hour, 18, DATEADD(day, 9, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (223, N'Trieu Anh Binh', 'cust169@gmail.com', '19Z-768.13', 3, 714, DATEADD(minute, 30, DATEADD(hour, 6, DATEADD(day, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (224, N'Dang Anh Cuong', 'cust170@gmail.com', '58I-735.63', 3, 730, DATEADD(minute, 37, DATEADD(hour, 9, DATEADD(day, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (225, N'Nguyen Duc Em', 'cust171@gmail.com', '75H-645.71', 3, 700, DATEADD(minute, 44, DATEADD(hour, 12, DATEADD(day, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (226, N'Tran Duc Phuong', 'cust172@gmail.com', '59I-623.39', 3, 707, DATEADD(minute, 51, DATEADD(hour, 15, DATEADD(day, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (227, N'Le Duc Giang', 'cust173@gmail.com', '20W-827.41', 3, 708, DATEADD(minute, 58, DATEADD(hour, 18, DATEADD(day, 14, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (228, N'Pham Duc Khang', 'cust174@gmail.com', '41F-613.18', 3, 687, DATEADD(minute, 5, DATEADD(hour, 6, DATEADD(day, 15, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (229, N'Hoang Duc Lan', 'cust175@gmail.com', '93F-997.28', 3, 711, DATEADD(minute, 12, DATEADD(hour, 9, DATEADD(day, 16, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (230, N'Dinh Van Yen', 'guest025@gmail.com', '86U-115.90', 1, 12, DATEADD(minute, 0, DATEADD(hour, 6, DATEADD(day, 0, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (231, N'Phan Thanh Linh', 'guest026@gmail.com', '38V-879.51', 1, 60, DATEADD(minute, 7, DATEADD(hour, 9, DATEADD(day, 1, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (232, N'Trinh Hoang Cuong', 'guest027@gmail.com', '81D-586.67', 1, 192, DATEADD(minute, 14, DATEADD(hour, 12, DATEADD(day, 2, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (233, N'Ninh Van Long', 'guest028@gmail.com', '62S-217.58', 1, 160, DATEADD(minute, 21, DATEADD(hour, 15, DATEADD(day, 3, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (234, N'Quach Thanh Uyen', 'guest029@gmail.com', '48X-869.77', 1, 11, DATEADD(minute, 28, DATEADD(hour, 18, DATEADD(day, 4, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (235, N'Ha Hoang Hung', 'guest030@gmail.com', '69I-679.52', 1, 99, DATEADD(minute, 35, DATEADD(hour, 6, DATEADD(day, 5, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (236, N'Nguyen Van An', 'guest031@gmail.com', '76X-823.26', 1, 93, DATEADD(minute, 42, DATEADD(hour, 9, DATEADD(day, 6, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (237, N'Pham Thanh Khang', 'guest032@gmail.com', '56K-803.47', 2, 291, DATEADD(minute, 49, DATEADD(hour, 12, DATEADD(day, 7, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (238, N'Dang Hoang Sang', 'guest033@gmail.com', '41G-171.35', 2, 194, DATEADD(minute, 56, DATEADD(hour, 15, DATEADD(day, 8, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (239, N'Ngo Van Dat', 'guest034@gmail.com', '30O-182.22', 2, 294, DATEADD(minute, 3, DATEADD(hour, 18, DATEADD(day, 9, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (240, N'Dinh Thanh Phong', 'guest035@gmail.com', '94V-769.77', 2, 255, DATEADD(minute, 10, DATEADD(hour, 6, DATEADD(day, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (241, N'Phan Hoang Phuong', 'guest036@gmail.com', '47S-274.26', 2, 292, DATEADD(minute, 17, DATEADD(hour, 9, DATEADD(day, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (242, N'Trinh Van Phat', 'guest037@gmail.com', '10I-116.14', 2, 244, DATEADD(minute, 24, DATEADD(hour, 12, DATEADD(day, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (243, N'Ninh Thanh Bao', 'guest038@gmail.com', '44V-940.88', 2, 280, DATEADD(minute, 31, DATEADD(hour, 15, DATEADD(day, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (244, N'Quach Hoang My', 'guest039@gmail.com', '59N-338.53', 3, 353, DATEADD(minute, 38, DATEADD(hour, 18, DATEADD(day, 14, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (245, N'Ha Van Dung', 'guest040@gmail.com', '53D-362.87', 3, 334, DATEADD(minute, 45, DATEADD(hour, 6, DATEADD(day, 15, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (246, N'Nguyen Thanh Nam', 'guest041@gmail.com', '70C-620.56', 3, 337, DATEADD(minute, 52, DATEADD(hour, 9, DATEADD(day, 16, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (247, N'Pham Hoang Vinh', 'guest042@gmail.com', '86W-182.60', 3, 357, DATEADD(minute, 59, DATEADD(hour, 12, DATEADD(day, 17, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (248, N'Dang Van Khanh', 'guest043@gmail.com', '49S-128.88', 3, 331, DATEADD(minute, 6, DATEADD(hour, 15, DATEADD(day, 18, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (249, N'Ngo Thanh Binh', 'guest044@gmail.com', '63I-734.30', 3, 338, DATEADD(minute, 13, DATEADD(hour, 18, DATEADD(day, 19, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (250, N'Dinh Hoang Lan', 'guest045@gmail.com', '36Q-681.17', 3, 327, DATEADD(minute, 20, DATEADD(hour, 6, DATEADD(day, 0, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (251, N'Phan Van Tam', 'guest046@gmail.com', '25Y-472.66', 3, 332, DATEADD(minute, 27, DATEADD(hour, 9, DATEADD(day, 1, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (252, N'Trinh Thanh Ha', 'guest047@gmail.com', '16W-956.30', 1, 561, DATEADD(minute, 34, DATEADD(hour, 12, DATEADD(day, 2, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (253, N'Ninh Hoang Quyen', 'guest048@gmail.com', '57U-412.40', 1, 492, DATEADD(minute, 41, DATEADD(hour, 15, DATEADD(day, 3, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (254, N'Quach Van Giang', 'guest049@gmail.com', '61L-921.90', 1, 394, DATEADD(minute, 48, DATEADD(hour, 18, DATEADD(day, 4, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (255, N'Ha Thanh Quan', 'guest050@gmail.com', '52R-144.71', 1, 518, DATEADD(minute, 55, DATEADD(hour, 6, DATEADD(day, 5, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (256, N'Nguyen Hoang Chi', 'guest051@gmail.com', '33N-211.40', 1, 503, DATEADD(minute, 2, DATEADD(hour, 9, DATEADD(day, 6, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (257, N'Pham Van Nga', 'guest052@gmail.com', '88S-966.91', 1, 543, DATEADD(minute, 9, DATEADD(hour, 12, DATEADD(day, 7, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (258, N'Dang Thanh Em', 'guest053@gmail.com', '72N-268.78', 1, 373, DATEADD(minute, 16, DATEADD(hour, 15, DATEADD(day, 8, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (259, N'Ngo Hoang Oanh', 'guest054@gmail.com', '79L-111.20', 1, 488, DATEADD(minute, 23, DATEADD(hour, 18, DATEADD(day, 9, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (260, N'Dinh Van Yen', 'guest055@gmail.com', '38T-517.25', 2, 591, DATEADD(minute, 30, DATEADD(hour, 6, DATEADD(day, 10, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (261, N'Phan Thanh Linh', 'guest056@gmail.com', '16P-121.61', 2, 678, DATEADD(minute, 37, DATEADD(hour, 9, DATEADD(day, 11, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (262, N'Trinh Hoang Cuong', 'guest057@gmail.com', '70H-970.35', 2, 671, DATEADD(minute, 44, DATEADD(hour, 12, DATEADD(day, 12, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (263, N'Ninh Van Long', 'guest058@gmail.com', '55F-487.38', 2, 652, DATEADD(minute, 51, DATEADD(hour, 15, DATEADD(day, 13, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (264, N'Quach Thanh Uyen', 'guest059@gmail.com', '66A-893.36', 2, 565, DATEADD(minute, 58, DATEADD(hour, 18, DATEADD(day, 14, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (265, N'Ha Hoang Hung', 'guest060@gmail.com', '19N-221.85', 2, 568, DATEADD(minute, 5, DATEADD(hour, 6, DATEADD(day, 15, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (266, N'Nguyen Van An', 'guest061@gmail.com', '25H-542.68', 2, 569, DATEADD(minute, 12, DATEADD(hour, 9, DATEADD(day, 16, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (267, N'Pham Thanh Khang', 'guest062@gmail.com', '14H-584.50', 3, 715, DATEADD(minute, 19, DATEADD(hour, 12, DATEADD(day, 17, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (268, N'Dang Hoang Sang', 'guest063@gmail.com', '57Z-242.58', 3, 699, DATEADD(minute, 26, DATEADD(hour, 15, DATEADD(day, 18, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (269, N'Ngo Van Dat', 'guest064@gmail.com', '32M-871.78', 3, 693, DATEADD(minute, 33, DATEADD(hour, 18, DATEADD(day, 19, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (270, N'Dinh Thanh Phong', 'guest065@gmail.com', '55U-110.26', 3, 729, DATEADD(minute, 40, DATEADD(hour, 6, DATEADD(day, 0, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (271, N'Phan Hoang Phuong', 'guest066@gmail.com', '85I-779.68', 3, 733, DATEADD(minute, 47, DATEADD(hour, 9, DATEADD(day, 1, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (272, N'Trinh Van Phat', 'guest067@gmail.com', '36E-982.80', 3, 709, DATEADD(minute, 54, DATEADD(hour, 12, DATEADD(day, 2, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash'),
    (273, N'Ninh Thanh Bao', 'guest068@gmail.com', '40J-204.16', 3, 716, DATEADD(minute, 1, DATEADD(hour, 15, DATEADD(day, 3, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'VNPay'),
    (274, N'Quach Hoang My', 'guest069@gmail.com', '58M-699.16', 3, 692, DATEADD(minute, 8, DATEADD(hour, 18, DATEADD(day, 4, CAST(CAST(GETDATE() AS DATE) AS DATETIME)))), NULL, 'active', 'Cash');
    SET IDENTITY_INSERT dbo.Booking OFF;
    UPDATE dbo.Booking SET departure_time = DATEADD(hour, 2, target_time)
        WHERE departure_time IS NULL AND booking_id BETWEEN 133 AND 274;
    GO

    -- =====================================================================
    -- 8c. Occupied demo sessions must keep a FUTURE expected departure.
    --     The customer slot map and every conflict check resolve the end of
    --     a session as COALESCE(departure_time, target_time + 2h). Bookings
    --     81..132 were inserted as 'occupied' with departure_time = NULL
    --     (vehicles currently parked), so the fallback resolved to a time in
    --     the past and those slots rendered as AVAILABLE on the booking page
    --     even though a live CHECKED_IN ticket occupied them. Anchor their
    --     expected departure to a future point so the seeded slots stay
    --     Reserved for the current/future booking window.
    --     Booking 85 is the intentional overstay demo: its departure stays
    --     ~28h in the past so checkout keeps charging the overdue fee (the
    --     slot map still keeps it reserved via its live open ticket).
    -- =====================================================================
    UPDATE dbo.Booking
    SET departure_time = DATEADD(hour, 2, SYSDATETIME())
    WHERE booking_id BETWEEN 81 AND 132
      AND booking_id <> 85
      AND LOWER(LTRIM(RTRIM(status))) = 'occupied';
    GO

    -- =====================================================================
    -- 9. Synchronize Parking_slot status with Bookings
    -- Reset all slots to Empty first so no stale Occupied/Reserved states survive a re-run;
    -- Real reservations are dynamically tracked and styled by the booking radar.
    -- Zero manual reserved holds exist at startup.
    -- =====================================================================
    UPDATE dbo.Parking_slot SET status = 'Empty'
        WHERE status NOT IN ('Maintenance', 'Removed', 'Disabled');
    UPDATE dbo.Parking_slot SET status = 'Maintenance' WHERE slot_id IN (372, 744);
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

    -- =====================================================================
    -- 9.6. Additional customer accounts (180 more, ids 51..230)
    -- =====================================================================
    SET IDENTITY_INSERT dbo.Customer ON;
    INSERT INTO [dbo].[Customer] ([customer_id],[name],[email],[password_hash],[identity_card],[address],[status],[failed_attempts]) VALUES
    (51, N'Nguyen Van An', 'cust051@gmail.com', '987654', '079090000051', N'Ho Chi Minh City', 'ACTIVE', 0),
    (52, N'Tran Van Binh', 'cust052@gmail.com', '987654', '079090000052', N'Ha Noi', 'ACTIVE', 0),
    (53, N'Le Van Cuong', 'cust053@gmail.com', '987654', '079090000053', N'Da Nang', 'ACTIVE', 0),
    (54, N'Pham Van Dung', 'cust054@gmail.com', '987654', '079090000054', N'Can Tho', 'ACTIVE', 0),
    (55, N'Hoang Van Em', 'cust055@gmail.com', '987654', '079090000055', N'Bien Hoa', 'ACTIVE', 0),
    (56, N'Vu Van Phuong', 'cust056@gmail.com', '987654', '079090000056', N'Thu Duc', 'ACTIVE', 0),
    (57, N'Dang Van Giang', 'cust057@gmail.com', '987654', '079090000057', N'Vung Tau', 'ACTIVE', 0),
    (58, N'Bui Van Khang', 'cust058@gmail.com', '987654', '079090000058', N'Nha Trang', 'ACTIVE', 0),
    (59, N'Do Van Lan', 'cust059@gmail.com', '987654', '079090000059', N'Hue', 'ACTIVE', 0),
    (60, N'Ngo Van Long', 'cust060@gmail.com', '987654', '079090000060', N'Da Lat', 'ACTIVE', 0),
    (61, N'Duong Van Nam', 'cust061@gmail.com', '987654', '079090000061', N'Ho Chi Minh City', 'ACTIVE', 0),
    (62, N'Ly Van Oanh', 'cust062@gmail.com', '987654', '079090000062', N'Ha Noi', 'ACTIVE', 0),
    (63, N'Dinh Van Phat', 'cust063@gmail.com', '987654', '079090000063', N'Da Nang', 'ACTIVE', 0),
    (64, N'Ta Van Quan', 'cust064@gmail.com', '987654', '079090000064', N'Can Tho', 'ACTIVE', 0),
    (65, N'Vo Van Sang', 'cust065@gmail.com', '987654', '079090000065', N'Bien Hoa', 'ACTIVE', 0),
    (66, N'Phan Van Tam', 'cust066@gmail.com', '987654', '079090000066', N'Thu Duc', 'ACTIVE', 0),
    (67, N'Cao Van Uyen', 'cust067@gmail.com', '987654', '079090000067', N'Vung Tau', 'ACTIVE', 0),
    (68, N'Mai Van Vinh', 'cust068@gmail.com', '987654', '079090000068', N'Nha Trang', 'ACTIVE', 0),
    (69, N'Trinh Van Yen', 'cust069@gmail.com', '987654', '079090000069', N'Hue', 'ACTIVE', 0),
    (70, N'Kieu Van Bao', 'cust070@gmail.com', '987654', '079090000070', N'Da Lat', 'ACTIVE', 0),
    (71, N'Luong Van Chi', 'cust071@gmail.com', '987654', '079090000071', N'Ho Chi Minh City', 'ACTIVE', 0),
    (72, N'Ninh Van Dat', 'cust072@gmail.com', '987654', '079090000072', N'Ha Noi', 'ACTIVE', 0),
    (73, N'Ong Van Ha', 'cust073@gmail.com', '987654', '079090000073', N'Da Nang', 'ACTIVE', 0),
    (74, N'Phi Van Hung', 'cust074@gmail.com', '987654', '079090000074', N'Can Tho', 'ACTIVE', 0),
    (75, N'Quach Van Khanh', 'cust075@gmail.com', '987654', '079090000075', N'Bien Hoa', 'ACTIVE', 0),
    (76, N'To Van Linh', 'cust076@gmail.com', '987654', '079090000076', N'Thu Duc', 'ACTIVE', 0),
    (77, N'Chau Van My', 'cust077@gmail.com', '987654', '079090000077', N'Vung Tau', 'ACTIVE', 0),
    (78, N'Ha Van Nga', 'cust078@gmail.com', '987654', '079090000078', N'Nha Trang', 'ACTIVE', 0),
    (79, N'Trieu Van Phong', 'cust079@gmail.com', '987654', '079090000079', N'Hue', 'ACTIVE', 0),
    (80, N'Dang Van Quyen', 'cust080@gmail.com', '987654', '079090000080', N'Da Lat', 'ACTIVE', 0),
    (81, N'Nguyen Thi Binh', 'cust081@gmail.com', '987654', '079090000081', N'Ho Chi Minh City', 'ACTIVE', 0),
    (82, N'Tran Thi Cuong', 'cust082@gmail.com', '987654', '079090000082', N'Ha Noi', 'ACTIVE', 0),
    (83, N'Le Thi Dung', 'cust083@gmail.com', '987654', '079090000083', N'Da Nang', 'ACTIVE', 0),
    (84, N'Pham Thi Em', 'cust084@gmail.com', '987654', '079090000084', N'Can Tho', 'ACTIVE', 0),
    (85, N'Hoang Thi Phuong', 'cust085@gmail.com', '987654', '079090000085', N'Bien Hoa', 'ACTIVE', 0),
    (86, N'Vu Thi Giang', 'cust086@gmail.com', '987654', '079090000086', N'Thu Duc', 'ACTIVE', 0),
    (87, N'Dang Thi Khang', 'cust087@gmail.com', '987654', '079090000087', N'Vung Tau', 'ACTIVE', 0),
    (88, N'Bui Thi Lan', 'cust088@gmail.com', '987654', '079090000088', N'Nha Trang', 'ACTIVE', 0),
    (89, N'Do Thi Long', 'cust089@gmail.com', '987654', '079090000089', N'Hue', 'ACTIVE', 0),
    (90, N'Ngo Thi Nam', 'cust090@gmail.com', '987654', '079090000090', N'Da Lat', 'ACTIVE', 0),
    (91, N'Duong Thi Oanh', 'cust091@gmail.com', '987654', '079090000091', N'Ho Chi Minh City', 'ACTIVE', 0),
    (92, N'Ly Thi Phat', 'cust092@gmail.com', '987654', '079090000092', N'Ha Noi', 'ACTIVE', 0),
    (93, N'Dinh Thi Quan', 'cust093@gmail.com', '987654', '079090000093', N'Da Nang', 'ACTIVE', 0),
    (94, N'Ta Thi Sang', 'cust094@gmail.com', '987654', '079090000094', N'Can Tho', 'ACTIVE', 0),
    (95, N'Vo Thi Tam', 'cust095@gmail.com', '987654', '079090000095', N'Bien Hoa', 'ACTIVE', 0),
    (96, N'Phan Thi Uyen', 'cust096@gmail.com', '987654', '079090000096', N'Thu Duc', 'ACTIVE', 0),
    (97, N'Cao Thi Vinh', 'cust097@gmail.com', '987654', '079090000097', N'Vung Tau', 'ACTIVE', 0),
    (98, N'Mai Thi Yen', 'cust098@gmail.com', '987654', '079090000098', N'Nha Trang', 'ACTIVE', 0),
    (99, N'Trinh Thi Bao', 'cust099@gmail.com', '987654', '079090000099', N'Hue', 'ACTIVE', 0),
    (100, N'Kieu Thi Chi', 'cust100@gmail.com', '987654', '079090000100', N'Da Lat', 'ACTIVE', 0),
    (101, N'Luong Thi Dat', 'cust101@gmail.com', '987654', '079090000101', N'Ho Chi Minh City', 'ACTIVE', 0),
    (102, N'Ninh Thi Ha', 'cust102@gmail.com', '987654', '079090000102', N'Ha Noi', 'ACTIVE', 0),
    (103, N'Ong Thi Hung', 'cust103@gmail.com', '987654', '079090000103', N'Da Nang', 'ACTIVE', 0),
    (104, N'Phi Thi Khanh', 'cust104@gmail.com', '987654', '079090000104', N'Can Tho', 'ACTIVE', 0),
    (105, N'Quach Thi Linh', 'cust105@gmail.com', '987654', '079090000105', N'Bien Hoa', 'ACTIVE', 0),
    (106, N'To Thi My', 'cust106@gmail.com', '987654', '079090000106', N'Thu Duc', 'ACTIVE', 0),
    (107, N'Chau Thi Nga', 'cust107@gmail.com', '987654', '079090000107', N'Vung Tau', 'ACTIVE', 0),
    (108, N'Ha Thi Phong', 'cust108@gmail.com', '987654', '079090000108', N'Nha Trang', 'ACTIVE', 0),
    (109, N'Trieu Thi Quyen', 'cust109@gmail.com', '987654', '079090000109', N'Hue', 'ACTIVE', 0),
    (110, N'Dang Thi An', 'cust110@gmail.com', '987654', '079090000110', N'Da Lat', 'ACTIVE', 0),
    (111, N'Nguyen Minh Cuong', 'cust111@gmail.com', '987654', '079090000111', N'Ho Chi Minh City', 'ACTIVE', 0),
    (112, N'Tran Minh Dung', 'cust112@gmail.com', '987654', '079090000112', N'Ha Noi', 'ACTIVE', 0),
    (113, N'Le Minh Em', 'cust113@gmail.com', '987654', '079090000113', N'Da Nang', 'ACTIVE', 0),
    (114, N'Pham Minh Phuong', 'cust114@gmail.com', '987654', '079090000114', N'Can Tho', 'ACTIVE', 0),
    (115, N'Hoang Minh Giang', 'cust115@gmail.com', '987654', '079090000115', N'Bien Hoa', 'ACTIVE', 0),
    (116, N'Vu Minh Khang', 'cust116@gmail.com', '987654', '079090000116', N'Thu Duc', 'ACTIVE', 0),
    (117, N'Dang Minh Lan', 'cust117@gmail.com', '987654', '079090000117', N'Vung Tau', 'ACTIVE', 0),
    (118, N'Bui Minh Long', 'cust118@gmail.com', '987654', '079090000118', N'Nha Trang', 'ACTIVE', 0),
    (119, N'Do Minh Nam', 'cust119@gmail.com', '987654', '079090000119', N'Hue', 'ACTIVE', 0),
    (120, N'Ngo Minh Oanh', 'cust120@gmail.com', '987654', '079090000120', N'Da Lat', 'ACTIVE', 0),
    (121, N'Duong Minh Phat', 'cust121@gmail.com', '987654', '079090000121', N'Ho Chi Minh City', 'ACTIVE', 0),
    (122, N'Ly Minh Quan', 'cust122@gmail.com', '987654', '079090000122', N'Ha Noi', 'ACTIVE', 0),
    (123, N'Dinh Minh Sang', 'cust123@gmail.com', '987654', '079090000123', N'Da Nang', 'ACTIVE', 0),
    (124, N'Ta Minh Tam', 'cust124@gmail.com', '987654', '079090000124', N'Can Tho', 'ACTIVE', 0),
    (125, N'Vo Minh Uyen', 'cust125@gmail.com', '987654', '079090000125', N'Bien Hoa', 'ACTIVE', 0),
    (126, N'Phan Minh Vinh', 'cust126@gmail.com', '987654', '079090000126', N'Thu Duc', 'ACTIVE', 0),
    (127, N'Cao Minh Yen', 'cust127@gmail.com', '987654', '079090000127', N'Vung Tau', 'ACTIVE', 0),
    (128, N'Mai Minh Bao', 'cust128@gmail.com', '987654', '079090000128', N'Nha Trang', 'ACTIVE', 0),
    (129, N'Trinh Minh Chi', 'cust129@gmail.com', '987654', '079090000129', N'Hue', 'ACTIVE', 0),
    (130, N'Kieu Minh Dat', 'cust130@gmail.com', '987654', '079090000130', N'Da Lat', 'ACTIVE', 0),
    (131, N'Luong Minh Ha', 'cust131@gmail.com', '987654', '079090000131', N'Ho Chi Minh City', 'ACTIVE', 0),
    (132, N'Ninh Minh Hung', 'cust132@gmail.com', '987654', '079090000132', N'Ha Noi', 'ACTIVE', 0),
    (133, N'Ong Minh Khanh', 'cust133@gmail.com', '987654', '079090000133', N'Da Nang', 'ACTIVE', 0),
    (134, N'Phi Minh Linh', 'cust134@gmail.com', '987654', '079090000134', N'Can Tho', 'ACTIVE', 0),
    (135, N'Quach Minh My', 'cust135@gmail.com', '987654', '079090000135', N'Bien Hoa', 'ACTIVE', 0),
    (136, N'To Minh Nga', 'cust136@gmail.com', '987654', '079090000136', N'Thu Duc', 'ACTIVE', 0),
    (137, N'Chau Minh Phong', 'cust137@gmail.com', '987654', '079090000137', N'Vung Tau', 'ACTIVE', 0),
    (138, N'Ha Minh Quyen', 'cust138@gmail.com', '987654', '079090000138', N'Nha Trang', 'ACTIVE', 0),
    (139, N'Trieu Minh An', 'cust139@gmail.com', '987654', '079090000139', N'Hue', 'ACTIVE', 0),
    (140, N'Dang Minh Binh', 'cust140@gmail.com', '987654', '079090000140', N'Da Lat', 'ACTIVE', 0),
    (141, N'Nguyen Anh Dung', 'cust141@gmail.com', '987654', '079090000141', N'Ho Chi Minh City', 'ACTIVE', 0),
    (142, N'Tran Anh Em', 'cust142@gmail.com', '987654', '079090000142', N'Ha Noi', 'ACTIVE', 0),
    (143, N'Le Anh Phuong', 'cust143@gmail.com', '987654', '079090000143', N'Da Nang', 'ACTIVE', 0),
    (144, N'Pham Anh Giang', 'cust144@gmail.com', '987654', '079090000144', N'Can Tho', 'ACTIVE', 0),
    (145, N'Hoang Anh Khang', 'cust145@gmail.com', '987654', '079090000145', N'Bien Hoa', 'ACTIVE', 0),
    (146, N'Vu Anh Lan', 'cust146@gmail.com', '987654', '079090000146', N'Thu Duc', 'ACTIVE', 0),
    (147, N'Dang Anh Long', 'cust147@gmail.com', '987654', '079090000147', N'Vung Tau', 'ACTIVE', 0),
    (148, N'Bui Anh Nam', 'cust148@gmail.com', '987654', '079090000148', N'Nha Trang', 'ACTIVE', 0),
    (149, N'Do Anh Oanh', 'cust149@gmail.com', '987654', '079090000149', N'Hue', 'ACTIVE', 0),
    (150, N'Ngo Anh Phat', 'cust150@gmail.com', '987654', '079090000150', N'Da Lat', 'ACTIVE', 0),
    (151, N'Duong Anh Quan', 'cust151@gmail.com', '987654', '079090000151', N'Ho Chi Minh City', 'ACTIVE', 0),
    (152, N'Ly Anh Sang', 'cust152@gmail.com', '987654', '079090000152', N'Ha Noi', 'ACTIVE', 0),
    (153, N'Dinh Anh Tam', 'cust153@gmail.com', '987654', '079090000153', N'Da Nang', 'ACTIVE', 0),
    (154, N'Ta Anh Uyen', 'cust154@gmail.com', '987654', '079090000154', N'Can Tho', 'ACTIVE', 0),
    (155, N'Vo Anh Vinh', 'cust155@gmail.com', '987654', '079090000155', N'Bien Hoa', 'ACTIVE', 0),
    (156, N'Phan Anh Yen', 'cust156@gmail.com', '987654', '079090000156', N'Thu Duc', 'ACTIVE', 0),
    (157, N'Cao Anh Bao', 'cust157@gmail.com', '987654', '079090000157', N'Vung Tau', 'ACTIVE', 0),
    (158, N'Mai Anh Chi', 'cust158@gmail.com', '987654', '079090000158', N'Nha Trang', 'ACTIVE', 0),
    (159, N'Trinh Anh Dat', 'cust159@gmail.com', '987654', '079090000159', N'Hue', 'ACTIVE', 0),
    (160, N'Kieu Anh Ha', 'cust160@gmail.com', '987654', '079090000160', N'Da Lat', 'ACTIVE', 0),
    (161, N'Luong Anh Hung', 'cust161@gmail.com', '987654', '079090000161', N'Ho Chi Minh City', 'ACTIVE', 0),
    (162, N'Ninh Anh Khanh', 'cust162@gmail.com', '987654', '079090000162', N'Ha Noi', 'ACTIVE', 0),
    (163, N'Ong Anh Linh', 'cust163@gmail.com', '987654', '079090000163', N'Da Nang', 'ACTIVE', 0),
    (164, N'Phi Anh My', 'cust164@gmail.com', '987654', '079090000164', N'Can Tho', 'ACTIVE', 0),
    (165, N'Quach Anh Nga', 'cust165@gmail.com', '987654', '079090000165', N'Bien Hoa', 'ACTIVE', 0),
    (166, N'To Anh Phong', 'cust166@gmail.com', '987654', '079090000166', N'Thu Duc', 'ACTIVE', 0),
    (167, N'Chau Anh Quyen', 'cust167@gmail.com', '987654', '079090000167', N'Vung Tau', 'ACTIVE', 0),
    (168, N'Ha Anh An', 'cust168@gmail.com', '987654', '079090000168', N'Nha Trang', 'ACTIVE', 0),
    (169, N'Trieu Anh Binh', 'cust169@gmail.com', '987654', '079090000169', N'Hue', 'ACTIVE', 0),
    (170, N'Dang Anh Cuong', 'cust170@gmail.com', '987654', '079090000170', N'Da Lat', 'ACTIVE', 0),
    (171, N'Nguyen Duc Em', 'cust171@gmail.com', '987654', '079090000171', N'Ho Chi Minh City', 'ACTIVE', 0),
    (172, N'Tran Duc Phuong', 'cust172@gmail.com', '987654', '079090000172', N'Ha Noi', 'ACTIVE', 0),
    (173, N'Le Duc Giang', 'cust173@gmail.com', '987654', '079090000173', N'Da Nang', 'ACTIVE', 0),
    (174, N'Pham Duc Khang', 'cust174@gmail.com', '987654', '079090000174', N'Can Tho', 'ACTIVE', 0),
    (175, N'Hoang Duc Lan', 'cust175@gmail.com', '987654', '079090000175', N'Bien Hoa', 'ACTIVE', 0),
    (176, N'Vu Duc Long', 'cust176@gmail.com', '987654', '079090000176', N'Thu Duc', 'ACTIVE', 0),
    (177, N'Dang Duc Nam', 'cust177@gmail.com', '987654', '079090000177', N'Vung Tau', 'ACTIVE', 0),
    (178, N'Bui Duc Oanh', 'cust178@gmail.com', '987654', '079090000178', N'Nha Trang', 'ACTIVE', 0),
    (179, N'Do Duc Phat', 'cust179@gmail.com', '987654', '079090000179', N'Hue', 'ACTIVE', 0),
    (180, N'Ngo Duc Quan', 'cust180@gmail.com', '987654', '079090000180', N'Da Lat', 'ACTIVE', 0),
    (181, N'Duong Duc Sang', 'cust181@gmail.com', '987654', '079090000181', N'Ho Chi Minh City', 'ACTIVE', 0),
    (182, N'Ly Duc Tam', 'cust182@gmail.com', '987654', '079090000182', N'Ha Noi', 'ACTIVE', 0),
    (183, N'Dinh Duc Uyen', 'cust183@gmail.com', '987654', '079090000183', N'Da Nang', 'ACTIVE', 0),
    (184, N'Ta Duc Vinh', 'cust184@gmail.com', '987654', '079090000184', N'Can Tho', 'ACTIVE', 0),
    (185, N'Vo Duc Yen', 'cust185@gmail.com', '987654', '079090000185', N'Bien Hoa', 'ACTIVE', 0),
    (186, N'Phan Duc Bao', 'cust186@gmail.com', '987654', '079090000186', N'Thu Duc', 'ACTIVE', 0),
    (187, N'Cao Duc Chi', 'cust187@gmail.com', '987654', '079090000187', N'Vung Tau', 'ACTIVE', 0),
    (188, N'Mai Duc Dat', 'cust188@gmail.com', '987654', '079090000188', N'Nha Trang', 'ACTIVE', 0),
    (189, N'Trinh Duc Ha', 'cust189@gmail.com', '987654', '079090000189', N'Hue', 'ACTIVE', 0),
    (190, N'Kieu Duc Hung', 'cust190@gmail.com', '987654', '079090000190', N'Da Lat', 'ACTIVE', 0),
    (191, N'Luong Duc Khanh', 'cust191@gmail.com', '987654', '079090000191', N'Ho Chi Minh City', 'ACTIVE', 0),
    (192, N'Ninh Duc Linh', 'cust192@gmail.com', '987654', '079090000192', N'Ha Noi', 'ACTIVE', 0),
    (193, N'Ong Duc My', 'cust193@gmail.com', '987654', '079090000193', N'Da Nang', 'ACTIVE', 0),
    (194, N'Phi Duc Nga', 'cust194@gmail.com', '987654', '079090000194', N'Can Tho', 'ACTIVE', 0),
    (195, N'Quach Duc Phong', 'cust195@gmail.com', '987654', '079090000195', N'Bien Hoa', 'ACTIVE', 0),
    (196, N'To Duc Quyen', 'cust196@gmail.com', '987654', '079090000196', N'Thu Duc', 'ACTIVE', 0),
    (197, N'Chau Duc An', 'cust197@gmail.com', '987654', '079090000197', N'Vung Tau', 'ACTIVE', 0),
    (198, N'Ha Duc Binh', 'cust198@gmail.com', '987654', '079090000198', N'Nha Trang', 'ACTIVE', 0),
    (199, N'Trieu Duc Cuong', 'cust199@gmail.com', '987654', '079090000199', N'Hue', 'ACTIVE', 0),
    (200, N'Dang Duc Dung', 'cust200@gmail.com', '987654', '079090000200', N'Da Lat', 'ACTIVE', 0),
    (201, N'Nguyen Thanh Phuong', 'cust201@gmail.com', '987654', '079090000201', N'Ho Chi Minh City', 'ACTIVE', 0),
    (202, N'Tran Thanh Giang', 'cust202@gmail.com', '987654', '079090000202', N'Ha Noi', 'ACTIVE', 0),
    (203, N'Le Thanh Khang', 'cust203@gmail.com', '987654', '079090000203', N'Da Nang', 'ACTIVE', 0),
    (204, N'Pham Thanh Lan', 'cust204@gmail.com', '987654', '079090000204', N'Can Tho', 'ACTIVE', 0),
    (205, N'Hoang Thanh Long', 'cust205@gmail.com', '987654', '079090000205', N'Bien Hoa', 'ACTIVE', 0),
    (206, N'Vu Thanh Nam', 'cust206@gmail.com', '987654', '079090000206', N'Thu Duc', 'ACTIVE', 0),
    (207, N'Dang Thanh Oanh', 'cust207@gmail.com', '987654', '079090000207', N'Vung Tau', 'ACTIVE', 0),
    (208, N'Bui Thanh Phat', 'cust208@gmail.com', '987654', '079090000208', N'Nha Trang', 'ACTIVE', 0),
    (209, N'Do Thanh Quan', 'cust209@gmail.com', '987654', '079090000209', N'Hue', 'ACTIVE', 0),
    (210, N'Ngo Thanh Sang', 'cust210@gmail.com', '987654', '079090000210', N'Da Lat', 'ACTIVE', 0),
    (211, N'Duong Thanh Tam', 'cust211@gmail.com', '987654', '079090000211', N'Ho Chi Minh City', 'ACTIVE', 0),
    (212, N'Ly Thanh Uyen', 'cust212@gmail.com', '987654', '079090000212', N'Ha Noi', 'ACTIVE', 0),
    (213, N'Dinh Thanh Vinh', 'cust213@gmail.com', '987654', '079090000213', N'Da Nang', 'ACTIVE', 0),
    (214, N'Ta Thanh Yen', 'cust214@gmail.com', '987654', '079090000214', N'Can Tho', 'ACTIVE', 0),
    (215, N'Vo Thanh Bao', 'cust215@gmail.com', '987654', '079090000215', N'Bien Hoa', 'ACTIVE', 0),
    (216, N'Phan Thanh Chi', 'cust216@gmail.com', '987654', '079090000216', N'Thu Duc', 'ACTIVE', 0),
    (217, N'Cao Thanh Dat', 'cust217@gmail.com', '987654', '079090000217', N'Vung Tau', 'ACTIVE', 0),
    (218, N'Mai Thanh Ha', 'cust218@gmail.com', '987654', '079090000218', N'Nha Trang', 'ACTIVE', 0),
    (219, N'Trinh Thanh Hung', 'cust219@gmail.com', '987654', '079090000219', N'Hue', 'ACTIVE', 0),
    (220, N'Kieu Thanh Khanh', 'cust220@gmail.com', '987654', '079090000220', N'Da Lat', 'ACTIVE', 0),
    (221, N'Luong Thanh Linh', 'cust221@gmail.com', '987654', '079090000221', N'Ho Chi Minh City', 'ACTIVE', 0),
    (222, N'Ninh Thanh My', 'cust222@gmail.com', '987654', '079090000222', N'Ha Noi', 'ACTIVE', 0),
    (223, N'Ong Thanh Nga', 'cust223@gmail.com', '987654', '079090000223', N'Da Nang', 'ACTIVE', 0),
    (224, N'Phi Thanh Phong', 'cust224@gmail.com', '987654', '079090000224', N'Can Tho', 'ACTIVE', 0),
    (225, N'Quach Thanh Quyen', 'cust225@gmail.com', '987654', '079090000225', N'Bien Hoa', 'ACTIVE', 0),
    (226, N'To Thanh An', 'cust226@gmail.com', '987654', '079090000226', N'Thu Duc', 'ACTIVE', 0),
    (227, N'Chau Thanh Binh', 'cust227@gmail.com', '987654', '079090000227', N'Vung Tau', 'ACTIVE', 0),
    (228, N'Ha Thanh Cuong', 'cust228@gmail.com', '987654', '079090000228', N'Nha Trang', 'ACTIVE', 0),
    (229, N'Trieu Thanh Dung', 'cust229@gmail.com', '987654', '079090000229', N'Hue', 'ACTIVE', 0),
    (230, N'Dang Thanh Em', 'cust230@gmail.com', '987654', '079090000230', N'Da Lat', 'ACTIVE', 0);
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

    -- =====================================================================
    -- 10b. Open tickets for the 52 additional occupied bookings (ids 13..64)
    -- =====================================================================
    SET IDENTITY_INSERT dbo.Ticket ON;
    INSERT INTO [dbo].[Ticket] ([ticket_id],[booking_id],[vehicle_id],[entry_time],[check_out_time],[check_in_by],[check_out_by],[license_plate_snapshot],[qr_code],[status]) VALUES
    (13, 81, NULL, DATEADD(minute, -171, SYSDATETIME()), NULL, 13, NULL, '22T-537.59', 'qr_occ_81', 'active'),
    (14, 82, NULL, DATEADD(minute, -202, SYSDATETIME()), NULL, 14, NULL, '81P-560.26', 'qr_occ_82', 'active'),
    (15, 83, NULL, DATEADD(minute, -233, SYSDATETIME()), NULL, 15, NULL, '50C-467.58', 'qr_occ_83', 'active'),
    (16, 84, NULL, DATEADD(minute, -264, SYSDATETIME()), NULL, 16, NULL, '71E-786.77', 'qr_occ_84', 'active'),
    -- Booking 85 is the seeded overstay demo: arrival ~30h ago, entry ~30min later,
    -- expected departure ~28h ago, so checkout always charges an overdue fee.
    (17, 85, NULL, DATEADD(minute, -1770, SYSDATETIME()), NULL, 12, NULL, '74I-822.52', 'qr_occ_85', 'active'),
    (18, 86, NULL, DATEADD(minute, -326, SYSDATETIME()), NULL, 13, NULL, '32N-288.57', 'qr_occ_86', 'active'),
    (19, 87, NULL, DATEADD(minute, -357, SYSDATETIME()), NULL, 14, NULL, '59V-675.21', 'qr_occ_87', 'active'),
    (20, 88, NULL, DATEADD(minute, -388, SYSDATETIME()), NULL, 15, NULL, '37K-192.86', 'qr_occ_88', 'active'),
    (21, 89, NULL, DATEADD(minute, -419, SYSDATETIME()), NULL, 16, NULL, '91R-569.45', 'qr_occ_89', 'active'),
    (22, 90, NULL, DATEADD(minute, -450, SYSDATETIME()), NULL, 12, NULL, '42W-914.34', 'qr_occ_90', 'active'),
    (23, 91, NULL, DATEADD(minute, -481, SYSDATETIME()), NULL, 13, NULL, '56J-582.53', 'qr_occ_91', 'active'),
    (24, 92, NULL, DATEADD(minute, -512, SYSDATETIME()), NULL, 14, NULL, '92N-938.72', 'qr_occ_92', 'active'),
    (25, 93, NULL, DATEADD(minute, -543, SYSDATETIME()), NULL, 15, NULL, '17J-268.46', 'qr_occ_93', 'active'),
    (26, 94, NULL, DATEADD(minute, -574, SYSDATETIME()), NULL, 16, NULL, '52S-430.17', 'qr_occ_94', 'active'),
    (27, 95, NULL, DATEADD(minute, -605, SYSDATETIME()), NULL, 12, NULL, '66O-812.32', 'qr_occ_95', 'active'),
    (28, 96, NULL, DATEADD(minute, -636, SYSDATETIME()), NULL, 13, NULL, '53F-952.51', 'qr_occ_96', 'active'),
    (29, 97, NULL, DATEADD(minute, -67, SYSDATETIME()), NULL, 14, NULL, '48A-337.57', 'qr_occ_97', 'active'),
    (30, 98, NULL, DATEADD(minute, -98, SYSDATETIME()), NULL, 15, NULL, '45X-450.94', 'qr_occ_98', 'active'),
    (31, 99, NULL, DATEADD(minute, -129, SYSDATETIME()), NULL, 16, NULL, '94Q-509.95', 'qr_occ_99', 'active'),
    (32, 100, NULL, DATEADD(minute, -160, SYSDATETIME()), NULL, 12, NULL, '63Z-820.39', 'qr_occ_100', 'active'),
    (33, 101, NULL, DATEADD(minute, -191, SYSDATETIME()), NULL, 13, NULL, '71V-304.89', 'qr_occ_101', 'active'),
    (34, 102, NULL, DATEADD(minute, -222, SYSDATETIME()), NULL, 14, NULL, '36M-271.40', 'qr_occ_102', 'active'),
    (35, 103, NULL, DATEADD(minute, -253, SYSDATETIME()), NULL, 15, NULL, '61H-700.49', 'qr_occ_103', 'active'),
    (36, 104, NULL, DATEADD(minute, -284, SYSDATETIME()), NULL, 16, NULL, '77X-405.92', 'qr_occ_104', 'active'),
    (37, 105, NULL, DATEADD(minute, -315, SYSDATETIME()), NULL, 12, NULL, '54I-301.61', 'qr_occ_105', 'active'),
    (38, 106, NULL, DATEADD(minute, -346, SYSDATETIME()), NULL, 13, NULL, '56L-815.94', 'qr_occ_106', 'active'),
    (39, 107, NULL, DATEADD(minute, -377, SYSDATETIME()), NULL, 14, NULL, '80S-902.66', 'qr_occ_107', 'active'),
    (40, 108, NULL, DATEADD(minute, -408, SYSDATETIME()), NULL, 15, NULL, '39W-942.73', 'qr_occ_108', 'active'),
    (41, 109, NULL, DATEADD(minute, -439, SYSDATETIME()), NULL, 16, NULL, '85S-250.65', 'qr_occ_109', 'active'),
    (42, 110, NULL, DATEADD(minute, -470, SYSDATETIME()), NULL, 12, NULL, '36J-164.18', 'qr_occ_110', 'active'),
    (43, 111, NULL, DATEADD(minute, -501, SYSDATETIME()), NULL, 13, NULL, '78B-382.41', 'qr_occ_111', 'active'),
    (44, 112, NULL, DATEADD(minute, -532, SYSDATETIME()), NULL, 14, NULL, '64W-623.61', 'qr_occ_112', 'active'),
    (45, 113, NULL, DATEADD(minute, -563, SYSDATETIME()), NULL, 15, NULL, '92B-127.24', 'qr_occ_113', 'active'),
    (46, 114, NULL, DATEADD(minute, -594, SYSDATETIME()), NULL, 16, NULL, '63U-506.54', 'qr_occ_114', 'active'),
    (47, 115, NULL, DATEADD(minute, -625, SYSDATETIME()), NULL, 12, NULL, '11Y-316.88', 'qr_occ_115', 'active'),
    (48, 116, NULL, DATEADD(minute, -656, SYSDATETIME()), NULL, 13, NULL, '89P-123.90', 'qr_occ_116', 'active'),
    (49, 117, NULL, DATEADD(minute, -87, SYSDATETIME()), NULL, 14, NULL, '56I-559.78', 'qr_occ_117', 'active'),
    (50, 118, NULL, DATEADD(minute, -118, SYSDATETIME()), NULL, 15, NULL, '63K-983.71', 'qr_occ_118', 'active'),
    (51, 119, NULL, DATEADD(minute, -149, SYSDATETIME()), NULL, 16, NULL, '34Y-102.52', 'qr_occ_119', 'active'),
    (52, 120, NULL, DATEADD(minute, -180, SYSDATETIME()), NULL, 12, NULL, '63S-364.62', 'qr_occ_120', 'active'),
    (53, 121, NULL, DATEADD(minute, -211, SYSDATETIME()), NULL, 13, NULL, '64A-552.29', 'qr_occ_121', 'active'),
    (54, 122, NULL, DATEADD(minute, -242, SYSDATETIME()), NULL, 14, NULL, '71N-145.30', 'qr_occ_122', 'active'),
    (55, 123, NULL, DATEADD(minute, -273, SYSDATETIME()), NULL, 15, NULL, '26O-394.40', 'qr_occ_123', 'active'),
    (56, 124, NULL, DATEADD(minute, -304, SYSDATETIME()), NULL, 16, NULL, '85N-660.68', 'qr_occ_124', 'active'),
    (57, 125, NULL, DATEADD(minute, -335, SYSDATETIME()), NULL, 12, NULL, '46L-207.11', 'qr_occ_125', 'active'),
    (58, 126, NULL, DATEADD(minute, -366, SYSDATETIME()), NULL, 13, NULL, '51R-223.85', 'qr_occ_126', 'active'),
    (59, 127, NULL, DATEADD(minute, -397, SYSDATETIME()), NULL, 14, NULL, '53C-418.62', 'qr_occ_127', 'active'),
    (60, 128, NULL, DATEADD(minute, -428, SYSDATETIME()), NULL, 15, NULL, '72C-504.50', 'qr_occ_128', 'active'),
    (61, 129, NULL, DATEADD(minute, -459, SYSDATETIME()), NULL, 16, NULL, '15L-105.41', 'qr_occ_129', 'active'),
    (62, 130, NULL, DATEADD(minute, -490, SYSDATETIME()), NULL, 12, NULL, '91H-384.72', 'qr_occ_130', 'active'),
    (63, 131, NULL, DATEADD(minute, -521, SYSDATETIME()), NULL, 13, NULL, '89Y-267.62', 'qr_occ_131', 'active'),
    (64, 132, NULL, DATEADD(minute, -552, SYSDATETIME()), NULL, 14, NULL, '54Y-144.11', 'qr_occ_132', 'active');
    SET IDENTITY_INSERT dbo.Ticket OFF;

    -- 10c. Repair seeded in-progress tickets (QR + state)
    -- =====================================================================
    -- (1) Seeded tickets were inserted WITHOUT ticket_code, so getQrDetails fell back to
    --     the placeholder qr_code (e.g. 'qr_occ_85') instead of a scannable
    --     PARKING_TICKET:TICKET_ID=<id>;TOKEN=<token> value. The static QR token is
    --     derived from ticket_code at runtime (QRUtils.deriveToken), so a unique code
    --     per ticket is all that is needed for BOTH display (getQrDetails) and scan
    --     validation (processQrScanInternal). Codes are deterministic: SEED + 4-digit id.
    UPDATE t
    SET t.ticket_code = 'SEED' + RIGHT('0000' + CAST(t.ticket_id AS varchar(4)), 4)
    FROM dbo.Ticket t
    WHERE NULLIF(LTRIM(RTRIM(t.ticket_code)), '') IS NULL;

    -- (2) Seeded occupied sessions (bookings 18-19 and 81-132) were inserted with
    --     ticket status 'active' even though entry_time is already set. The scan
    --     engine treats status 'active' as a FIRST check-in scan and re-evaluates the
    --     arrival window; for the seeded past arrivals this returns NO_SHOW and cancels
    --     the ticket ("Customer arrived after the holding period — the booking/ticket
    --     was cancelled") instead of starting a checkout. Sessions already in progress
    --     must be 'CHECKED_IN' so the scan takes the check-out path.
    UPDATE t
    SET t.status = 'CHECKED_IN'
    FROM dbo.Ticket t
    WHERE t.entry_time IS NOT NULL
      AND t.check_out_time IS NULL
      AND LOWER(LTRIM(RTRIM(t.status))) = 'active';

    UPDATE dbo.Booking SET status = 'completed' WHERE booking_id IN (2, 9, 10, 11, 12, 13, 14, 15, 16, 17);
    UPDATE dbo.Booking SET status = 'occupied' WHERE booking_id IN (18, 19);
    UPDATE dbo.Parking_slot SET status = 'Occupied' WHERE slot_id IN (
        6,9,20,26,28,30,53,143,173,185,190,193,212,220,227,250,252,264,276,312,
        319,320,324,328,336,340,341,343,354,424,427,435,443,508,521,531,549,557,574,575,
        595,642,647,649,657,677,689,695,698,706,713,737,739,742
    );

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
    -- 12. Refund_exception (3 refund-log samples only inserted if the table
    --     exists, i.e. the 2026-07-10_refund_exception.sql migration has been
    --     run). The admin Refund Logs page (/admin/refund-exceptions) derives
    --     its display status from exception_category/exception_type
    --     (RefundExceptionController.refundStatus): "Refunded" means the
    --     customer cancelled before arrival; "Auto-Canceled" means they did
    --     not cancel before arrival / check-in time.
    --     The stored status column must instead use the workflow statuses
    --     enforced by CK_RefundException_status ('resolved'/'cancelled').
    -- =====================================================================
    IF OBJECT_ID('dbo.Refund_exception', 'U') IS NOT NULL
    BEGIN
        SET IDENTITY_INSERT dbo.Refund_exception ON;

        INSERT INTO dbo.Refund_exception
            (refund_exception_id, booking_id, ticket_id, payment_id, customer_name, customer_email, license_plate, payment_method,
            original_amount, refund_amount, refund_reason, exception_type, title, status, retry_count, staff_note,
            created_by, handled_by, created_at, updated_at, resolved_at)
        VALUES
            -- Tran Thu Ha paid via VNPay and cancelled well before arrival
            -- (>= 24h), so the full 80,000 VND was refunded (100%).
            (1, 2, NULL, 2, N'Tran Thu Ha', N'phamankhangcm@gmail.com', N'30G-456.78', 'VNPay',
            80000.00, 80000.00, N'Customer refunded before arrival time (100% refund)', 'customer_cancellation', N'Refund of booking #2', 'resolved', 0,
            NULL, 1, NULL,
            DATEADD(hour, -3, SYSDATETIME()), DATEADD(hour, -3, SYSDATETIME()), DATEADD(hour, -3, SYSDATETIME())),

            -- Dang Thanh Nam did not cancel before arrival / check-in, so the
            -- booking was auto-canceled and nothing was refunded (0%).
            (2, 6, NULL, 6, N'Dang Thanh Nam', N'thanhnam@gmail.com', N'60C-345.67', 'VNPay',
            58000.00, 0.00, N'Customer did not cancel before arrival or check-in time; booking auto-canceled', 'auto_cancelled', N'Refund of booking #6', 'cancelled', 0,
            NULL, NULL, NULL,
            DATEADD(day, -1, SYSDATETIME()), DATEADD(day, -1, SYSDATETIME()), NULL),

            -- Ta Minh Khoa cancelled less than 24h before arrival, so 75% of
            -- the 100,000 VND payment was refunded.
            (3, 10, NULL, 3, N'Ta Minh Khoa', N'minhkhoa@gmail.com', N'88A-567.89', 'VNPay',
            100000.00, 75000.00, N'Customer refunded before arrival time (75% refund)', 'customer_cancellation', N'Refund of booking #10', 'resolved', 0,
            NULL, NULL, NULL,
            DATEADD(day, -2, SYSDATETIME()), DATEADD(day, -2, SYSDATETIME()), DATEADD(day, -2, SYSDATETIME()));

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
        VALUES ('EARLY_CHECK_IN_MINUTES', '45');
    END
    ELSE
    BEGIN
        UPDATE dbo.SystemConfig
        SET config_value = '45', updated_at = SYSDATETIME()
        WHERE config_key = 'EARLY_CHECK_IN_MINUTES';
    END;

    IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'GRACE_PERIOD_MINUTES')
    BEGIN
        INSERT INTO dbo.SystemConfig (config_key, config_value)
        VALUES ('GRACE_PERIOD_MINUTES', '15');
    END
    ELSE
    BEGIN
        UPDATE dbo.SystemConfig
        SET config_value = '15', updated_at = SYSDATETIME()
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

    IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'REFUND_FULL_REFUND_HOURS')
    BEGIN
        INSERT INTO dbo.SystemConfig (config_key, config_value)
        VALUES ('REFUND_FULL_REFUND_HOURS', '24');
    END;

    IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'REFUND_FULL_PERCENT')
    BEGIN
        INSERT INTO dbo.SystemConfig (config_key, config_value)
        VALUES ('REFUND_FULL_PERCENT', '100');
    END;

    IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'REFUND_PARTIAL_PERCENT')
    BEGIN
        INSERT INTO dbo.SystemConfig (config_key, config_value)
        VALUES ('REFUND_PARTIAL_PERCENT', '75');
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
            (@seed_blacklist_id, N'Duong', 'tungduongcgz@icloud.com', '60AA12345', N'Violation of parking regulations and repeated unauthorized overnight stays',
            5, SYSDATETIME(), 5, SYSDATETIME());
        SET IDENTITY_INSERT dbo.Blacklist OFF;
    END;
    ELSE
    BEGIN
        UPDATE dbo.Blacklist
        SET reason = N'Violation of parking regulations and repeated unauthorized overnight stays'
        WHERE reason LIKE N'%Vi phạm%' OR reason LIKE N'%nội quy%';
    END;
    GO

    -- =====================================================================
    -- 13b. Blacklist Violation Reports Seed Data (Sample Pending Report)
    -- =====================================================================
    IF OBJECT_ID('dbo.Blacklist_report', 'U') IS NOT NULL
    AND NOT EXISTS (SELECT 1 FROM dbo.Blacklist_report WHERE email_normalized = 'vanlongnguyen@gmail.com' OR license_plate_normalized = '29A98765')
    BEGIN
        INSERT INTO dbo.Blacklist_report
            (customer_name, email, license_plate, reason, evidence_url, booking_id, status, reported_by_staff_id, created_at)
        VALUES
            (N'Nguyen Van Long', 'vanlong.nguyen@gmail.com', '29A-987.65',
             N'Repeatedly parked across two vehicle spaces in Zone A and ignored attendant warnings.',
             'https://images.unsplash.com/photo-1590674899484-d5640e854abe?w=600',
             NULL, 'PENDING', 5, DATEADD(hour, -4, SYSDATETIME()));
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
        DECLARE @cust_idx int = DATEDIFF(month, DATEFROMPARTS(2025, 1, 1), @month) % 12;
        DECLARE @cust_name nvarchar(100) = CASE @cust_idx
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
        DECLARE @cust_email varchar(255) = CASE @cust_idx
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
        DECLARE @plate varchar(20) = CASE @cust_idx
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
                (@cust_name,
                 @cust_email, @plate,
                 @vehicle_type_id, @slot_id, @entry_time, @checkout_time, @month,
                 'completed', 'Cash', 'CUSTOMER', @staff_id, @marker);

            SET @booking_id = CONVERT(int, SCOPE_IDENTITY());
        END
        ELSE
        BEGIN
            UPDATE dbo.Booking
            SET customer_name = @cust_name,
                customer_email = @cust_email,
                license_plate = @plate
            WHERE booking_id = @booking_id
              AND (customer_name = N'Analytics Monthly Sample' OR customer_email = 'analytics-seed@example.test' OR license_plate LIKE 'AN-%');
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
        END
        ELSE
        BEGIN
            UPDATE dbo.Ticket
            SET license_plate_snapshot = @plate
            WHERE ticket_id = @ticket_id AND license_plate_snapshot LIKE 'AN-%';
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

    -- =====================================================================
    -- 24. Dynamic Demo Data Auto-Alignment Helper
    --     Call EXEC dbo.sp_AlignDemoDataToCurrentDay; anytime to shift all
    --     demo seed bookings to varying dynamic times (overdue, awaiting,
    --     next 0-5 hours, and far future) without re-importing!
    -- =====================================================================
    CREATE OR ALTER PROCEDURE dbo.sp_AlignDemoDataToCurrentDay
    AS
    BEGIN
        SET NOCOUNT ON;

        -- 1. Overdue bookings (IDs 1..3)
        UPDATE dbo.Booking
        SET target_time = DATEADD(minute, - (15 + booking_id * 12), SYSDATETIME()),
            departure_time = DATEADD(hour, 2, DATEADD(minute, - (15 + booking_id * 12), SYSDATETIME()))
        WHERE booking_id IN (1, 2, 3);

        -- 2. Awaiting Arrival (IDs 4..7)
        UPDATE dbo.Booking
        SET target_time = DATEADD(minute, - (booking_id - 4) * 2, SYSDATETIME()),
            departure_time = DATEADD(hour, 2, DATEADD(minute, - (booking_id - 4) * 2, SYSDATETIME()))
        WHERE booking_id IN (4, 5, 6, 7);

        -- 3. Today Upcoming 0 to 5 hours (IDs 8..50) with varying offsets
        UPDATE dbo.Booking
        SET target_time = DATEADD(minute, 15 + (booking_id - 8) * 7, SYSDATETIME()),
            departure_time = DATEADD(hour, 2, DATEADD(minute, 15 + (booking_id - 8) * 7, SYSDATETIME()))
        WHERE booking_id BETWEEN 8 AND 50;

        -- 4. Historical Past Bookings (IDs 51..60) to -1 to -7 days
        UPDATE dbo.Booking
        SET target_time = DATEADD(day, -((booking_id - 50) % 7 + 1), DATEADD(hour, -((booking_id - 50) * 2), SYSDATETIME())),
            departure_time = DATEADD(hour, 2, DATEADD(day, -((booking_id - 50) % 7 + 1), DATEADD(hour, -((booking_id - 50) * 2), SYSDATETIME())))
        WHERE booking_id BETWEEN 51 AND 60;

        -- 5. Far Future Scheduled Bookings (IDs 61..80 and 133..274) to +1 to +20 days
        UPDATE dbo.Booking
        SET target_time = DATEADD(day, ((booking_id % 19) + 1), DATEADD(minute, (booking_id % 60) * 8, SYSDATETIME())),
            departure_time = DATEADD(hour, 2, DATEADD(day, ((booking_id % 19) + 1), DATEADD(minute, (booking_id % 60) * 8, SYSDATETIME())))
        WHERE (booking_id BETWEEN 61 AND 80) OR (booking_id BETWEEN 133 AND 274);

        -- 6. Live Occupied Tickets to recent hours
        UPDATE dbo.Ticket
        SET entry_time = DATEADD(minute, -((ticket_id % 12 + 1) * 25), SYSDATETIME())
        WHERE check_out_time IS NULL AND status IN ('active', 'CHECKED_IN');

        -- 6b. Keep the occupied demo sessions' expected departure in the future
        --     so the slot map / conflict checks never see them as already-
        --     departed (COALESCE(departure_time, target_time + 2h)). Booking 85
        --     is the overstay demo and intentionally keeps a past departure.
        UPDATE dbo.Booking
        SET departure_time = DATEADD(hour, 2, SYSDATETIME())
        WHERE booking_id BETWEEN 81 AND 132
          AND booking_id <> 85
          AND LOWER(LTRIM(RTRIM(status))) = 'occupied';

        -- 7. Synchronize physical parking slot statuses (all non-occupied slots reset to Empty, bookings driven dynamically by radar)
        UPDATE dbo.Parking_slot SET status = 'Empty'
        WHERE status NOT IN ('Maintenance', 'Removed', 'Disabled', 'Occupied');

        PRINT 'Successfully aligned all demo bookings and session timestamps dynamically!';
    END;
    GO

    -- =====================================================================
    -- Re-enable all database foreign key and check constraints
    -- =====================================================================
    EXEC sp_MSforeachtable "ALTER TABLE ? WITH CHECK CHECK CONSTRAINT ALL";
    GO



