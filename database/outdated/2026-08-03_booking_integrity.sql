USE [MainParkingDB];
GO

SET XACT_ABORT ON;
GO

BEGIN TRY
    BEGIN TRANSACTION;

    IF OBJECT_ID('dbo.SystemConfig', 'U') IS NULL
        THROW 51300, 'SystemConfig table is required.', 1;

    -- Add MAX_ACTIVE_BOOKINGS_PER_USER
    IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'MAX_ACTIVE_BOOKINGS_PER_USER')
        INSERT INTO dbo.SystemConfig (config_key, config_value, updated_at)
        VALUES ('MAX_ACTIVE_BOOKINGS_PER_USER', '5', GETDATE());

    -- Add NO_SHOW_LIMIT
    IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'NO_SHOW_LIMIT')
        INSERT INTO dbo.SystemConfig (config_key, config_value, updated_at)
        VALUES ('NO_SHOW_LIMIT', '3', GETDATE());

    -- Add NO_SHOW_WINDOW_DAYS
    IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'NO_SHOW_WINDOW_DAYS')
        INSERT INTO dbo.SystemConfig (config_key, config_value, updated_at)
        VALUES ('NO_SHOW_WINDOW_DAYS', '30', GETDATE());

    -- Add CAPTCHA_ENABLED
    IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'CAPTCHA_ENABLED')
        INSERT INTO dbo.SystemConfig (config_key, config_value, updated_at)
        VALUES ('CAPTCHA_ENABLED', 'true', GETDATE());

    -- Add RATE_LIMIT_IP_MAX
    IF EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'RATE_LIMIT_IP_MAX')
        UPDATE dbo.SystemConfig
        SET config_value = '60', updated_at = GETDATE()
        WHERE config_key = 'RATE_LIMIT_IP_MAX';
    ELSE
        INSERT INTO dbo.SystemConfig (config_key, config_value, updated_at)
        VALUES ('RATE_LIMIT_IP_MAX', '60', GETDATE());

    -- Add RATE_LIMIT_CUSTOMER_MAX
    IF EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'RATE_LIMIT_CUSTOMER_MAX')
        UPDATE dbo.SystemConfig
        SET config_value = '20', updated_at = GETDATE()
        WHERE config_key = 'RATE_LIMIT_CUSTOMER_MAX';
    ELSE
        INSERT INTO dbo.SystemConfig (config_key, config_value, updated_at)
        VALUES ('RATE_LIMIT_CUSTOMER_MAX', '20', GETDATE());

    COMMIT TRANSACTION;
    PRINT 'SystemConfig configuration values successfully initialized.';
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO
