/* Configure the three operational edge cases introduced on 2026-07-16. */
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

-- The exception type itself is stored as varchar and requires no schema change.
-- Supported new values:
--   no_show
--   late_exit_slot_overlap
--   wrong_vehicle_size
