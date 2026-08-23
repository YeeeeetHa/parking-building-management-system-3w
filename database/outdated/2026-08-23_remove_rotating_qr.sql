-- 2026-08-23: Remove rotating QR token (static QR derived from ticket_code)

-- 1. Drop the config that drove token rotation
IF EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'QR_TOKEN_TTL_SECONDS')
    DELETE FROM dbo.SystemConfig WHERE config_key = 'QR_TOKEN_TTL_SECONDS';
GO

-- 2. Drop the rotating-token columns (validation is now derived from ticket_code)
IF COL_LENGTH('dbo.Ticket', 'qr_token') IS NOT NULL
    ALTER TABLE dbo.Ticket DROP COLUMN qr_token;
GO
IF COL_LENGTH('dbo.Ticket', 'qr_token_expires_at') IS NOT NULL
    ALTER TABLE dbo.Ticket DROP COLUMN qr_token_expires_at;
GO
