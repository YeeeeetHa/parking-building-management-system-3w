SET XACT_ABORT ON;
BEGIN TRANSACTION;

IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'MAX_OVERDUE_DAYS')
    INSERT INTO dbo.SystemConfig (config_key, config_value)
    VALUES ('MAX_OVERDUE_DAYS', '7');

UPDATE dbo.SystemConfig
SET config_value = '7', updated_at = SYSDATETIME()
WHERE config_key = 'MAX_OVERDUE_DAYS'
  AND (
      TRY_CONVERT(int, config_value) IS NULL
      OR TRY_CONVERT(int, config_value) <= 0
  );

COMMIT TRANSACTION;
