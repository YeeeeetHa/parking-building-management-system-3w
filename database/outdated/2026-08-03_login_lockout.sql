-- =====================================================================
-- 2026-08-03: Login failed-attempt rate limiting & temporary lockout
--
-- Adds tracking columns to the Staff table and the corresponding
-- System_config entries so that repeated failed logins result in a
-- temporary account lockout.
-- =====================================================================

USE [MainParkingDB]
GO

-- 1. Extend Staff table with lockout-tracking columns -----------------
IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Staff') AND name = 'failed_attempts')
BEGIN
    ALTER TABLE [dbo].[Staff] ADD [failed_attempts] [int] NOT NULL DEFAULT 0;
END
GO

IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Staff') AND name = 'locked_until')
BEGIN
    ALTER TABLE [dbo].[Staff] ADD [locked_until] [datetime] NULL;
END
GO

-- 2. SystemConfig entries for tunable lockout parameters -------------

-- Maximum consecutive failed login attempts before lockout
IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'LOGIN_MAX_FAILED_ATTEMPTS')
    INSERT INTO dbo.SystemConfig (config_key, config_value, updated_at)
    VALUES ('LOGIN_MAX_FAILED_ATTEMPTS', '5', GETDATE());
GO

-- Duration of the temporary lockout in minutes
IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'LOGIN_LOCKOUT_MINUTES')
    INSERT INTO dbo.SystemConfig (config_key, config_value, updated_at)
    VALUES ('LOGIN_LOCKOUT_MINUTES', '15', GETDATE());
GO

-- Per-IP rate limit: max login POST requests per window
IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'RATE_LIMIT_LOGIN_IP_MAX')
    INSERT INTO dbo.SystemConfig (config_key, config_value, updated_at)
    VALUES ('RATE_LIMIT_LOGIN_IP_MAX', '10', GETDATE());
GO

-- Per-IP rate limit: sliding window length in seconds
IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'RATE_LIMIT_LOGIN_IP_WINDOW_SECONDS')
    INSERT INTO dbo.SystemConfig (config_key, config_value, updated_at)
    VALUES ('RATE_LIMIT_LOGIN_IP_WINDOW_SECONDS', '60', GETDATE());
GO

PRINT 'Login lockout migration applied successfully.';
GO
