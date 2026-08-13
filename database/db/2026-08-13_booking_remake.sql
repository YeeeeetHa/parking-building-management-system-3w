-- =====================================================================
-- 2026-08-13 Booking Remake
--   - Booking.customer_phone becomes optional (no-account bookings)
--   - Ticket gains short ticket_code + rotating QR token columns
--   - SystemConfig gains auto-pick / QR TTL / guest-link settings
-- =====================================================================

-- 1. Make customer phone optional on Booking
IF EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Booking') AND name = 'customer_phone')
BEGIN
    ALTER TABLE [dbo].[Booking] ALTER COLUMN [customer_phone] [varchar](15) NULL;
END
GO

-- 2. Short human-readable ticket code (identifies a ticket; not a credential)
IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Ticket') AND name = 'ticket_code')
BEGIN
    ALTER TABLE [dbo].[Ticket] ADD [ticket_code] [varchar](20) NULL;
END
GO

-- 3. Rotating QR token expiry
IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Ticket') AND name = 'qr_token_expires_at')
BEGIN
    ALTER TABLE [dbo].[Ticket] ADD [qr_token_expires_at] [datetime] NULL;
END
GO

-- 4. Guest "Use booking" email claim token
IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Ticket') AND name = 'guest_claim_token')
BEGIN
    ALTER TABLE [dbo].[Ticket] ADD [guest_claim_token] [varchar](255) NULL;
END
GO

-- 5. Unique index on the short ticket code
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'UQ_Ticket_Code' AND object_id = OBJECT_ID('dbo.Ticket'))
BEGIN
    CREATE UNIQUE NONCLUSTERED INDEX [UQ_Ticket_Code] ON [dbo].[Ticket]([ticket_code])
    WHERE [ticket_code] IS NOT NULL;
END
GO

-- 6. New system configuration keys
IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'AUTO_PICK_SLOT_COUNT')
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('AUTO_PICK_SLOT_COUNT', '5');

IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'QR_TOKEN_TTL_SECONDS')
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('QR_TOKEN_TTL_SECONDS', '60');

IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'GUEST_USE_LINK_TTL_MINUTES')
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('GUEST_USE_LINK_TTL_MINUTES', '1440');

IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'PUBLIC_SITE_BASE_URL')
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('PUBLIC_SITE_BASE_URL', 'http://localhost:5173');
ELSE
    -- Correct any previous default that pointed at the Tomcat context path instead of the React dev server.
    UPDATE dbo.SystemConfig SET config_value = 'http://localhost:5173'
    WHERE config_key = 'PUBLIC_SITE_BASE_URL' AND config_value = 'http://localhost:8080/Parking_Slot';
GO
