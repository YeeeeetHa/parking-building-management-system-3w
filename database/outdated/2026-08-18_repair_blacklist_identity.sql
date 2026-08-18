/*
 * A seed run against a newly empty table can create blacklist_id = 0 after
 * DBCC CHECKIDENT(..., RESEED, 0). The API correctly accepts positive IDs
 * only, so move that legacy row to the next valid positive identity value.
 */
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
