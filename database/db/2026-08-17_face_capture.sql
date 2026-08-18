-- =====================================================================
-- 2026-08-17 — Face capture at the gate (2-camera remake)
-- Adds the face-image column to Ticket and seeds the face-capture config.
-- Idempotent: safe to run more than once.
-- =====================================================================

-- 1. Face image path (check-in face photo, disk path only — never base64).
IF NOT EXISTS (
    SELECT 1 FROM sys.columns
    WHERE object_id = OBJECT_ID('dbo.Ticket') AND name = 'face_image_path'
)
BEGIN
    ALTER TABLE dbo.Ticket ADD face_image_path NVARCHAR(500) NULL;
END
GO

-- 2. Face capture configuration keys.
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
GO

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
GO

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
GO
