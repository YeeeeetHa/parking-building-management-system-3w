USE [MainParkingDB];
GO

SET XACT_ABORT ON;
GO

/*
    2026-08-12_booking_session_overstay_enrichment.sql

    Adds:
      1. expected_check_out_at column to Ticket — enables accurate overstay detection
      2. rescheduled_from_id column to Booking — enables reschedule audit trail
      3. BOOKING_EARLY_ARRIVAL_MINUTES to SystemConfig — controls early check-in window
      4. IX_Booking_Slot_Status_Target index — supports the overlap/availability query

    Safe to run repeatedly (all statements are idempotent).
*/
BEGIN TRY
    BEGIN TRANSACTION;

    -- 1. Add expected_check_out_at to Ticket
    IF COL_LENGTH('dbo.Ticket', 'expected_check_out_at') IS NULL
    BEGIN
        ALTER TABLE dbo.Ticket ADD expected_check_out_at DATETIME NULL;
        PRINT 'Added expected_check_out_at to Ticket.';
    END
    ELSE
        PRINT 'Column expected_check_out_at already exists on Ticket — skipped.';

    -- 2. Add rescheduled_from_id to Booking (self-referencing FK)
    IF COL_LENGTH('dbo.Booking', 'rescheduled_from_id') IS NULL
    BEGIN
        ALTER TABLE dbo.Booking ADD rescheduled_from_id INT NULL;
        ALTER TABLE dbo.Booking
            ADD CONSTRAINT FK_Booking_RescheduledFrom
            FOREIGN KEY (rescheduled_from_id) REFERENCES dbo.Booking(booking_id);
        PRINT 'Added rescheduled_from_id to Booking with self-referencing FK.';
    END
    ELSE
        PRINT 'Column rescheduled_from_id already exists on Booking — skipped.';

    -- 3. Add early-arrival config
    IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'BOOKING_EARLY_ARRIVAL_MINUTES')
    BEGIN
        INSERT INTO dbo.SystemConfig (config_key, config_value, updated_at)
        VALUES ('BOOKING_EARLY_ARRIVAL_MINUTES', '15', SYSDATETIME());
        PRINT 'Added BOOKING_EARLY_ARRIVAL_MINUTES to SystemConfig.';
    END
    ELSE
        PRINT 'Config BOOKING_EARLY_ARRIVAL_MINUTES already exists — skipped.';

    -- 4. (Optional but recommended) Add overlap query index
    IF NOT EXISTS (
        SELECT 1 FROM sys.indexes
        WHERE name = 'IX_Booking_Slot_Status_Target'
          AND object_id = OBJECT_ID('dbo.Booking')
    )
    BEGIN
        CREATE INDEX IX_Booking_Slot_Status_Target
            ON dbo.Booking(slot_id, status, target_time)
            INCLUDE (departure_time);
        PRINT 'Created IX_Booking_Slot_Status_Target index.';
    END
    ELSE
        PRINT 'Index IX_Booking_Slot_Status_Target already exists — skipped.';

    COMMIT TRANSACTION;
    PRINT 'Migration 2026-08-12_booking_session_overstay_enrichment completed successfully.';
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO
