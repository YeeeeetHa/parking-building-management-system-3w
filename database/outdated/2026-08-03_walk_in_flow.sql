USE [MainParkingDB];
GO

SET XACT_ABORT ON;
GO

/*
    Walk-in customer flow migration.

    Adds explicit booking/ticket source metadata, the staff actor, and a
    database-enforced idempotency key. This script is safe to run repeatedly.

    Recovery: restore the pre-migration backup if application rollout fails.
    A manual rollback may drop FK_Booking_CreatedByStaff,
    UQ_Booking_IdempotencyKey, CK_Booking_SourceType, CK_Ticket_Type, and the
    three Booking columns plus Ticket.ticket_type only after confirming that no
    WALK_IN records need to be retained.
*/
BEGIN TRY
    BEGIN TRANSACTION;

    IF OBJECT_ID('dbo.Booking', 'U') IS NULL
       OR OBJECT_ID('dbo.Ticket', 'U') IS NULL
       OR OBJECT_ID('dbo.Staff', 'U') IS NULL
       OR OBJECT_ID('dbo.Customer', 'U') IS NULL
       OR OBJECT_ID('dbo.Vehicle', 'U') IS NULL
       OR OBJECT_ID('dbo.Vehicle_type', 'U') IS NULL
       OR OBJECT_ID('dbo.Parking_slot', 'U') IS NULL
       OR OBJECT_ID('dbo.Parking_log', 'U') IS NULL
       OR OBJECT_ID('dbo.Audit_log', 'U') IS NULL
        THROW 51200, 'Core booking, vehicle, parking, staff, and audit tables are required.', 1;

    IF COL_LENGTH('dbo.Booking', 'source_type') IS NULL
        ALTER TABLE dbo.Booking ADD source_type varchar(20) NOT NULL
            CONSTRAINT DF_Booking_source_type DEFAULT ('CUSTOMER');

    IF COL_LENGTH('dbo.Booking', 'created_by_staff_id') IS NULL
        ALTER TABLE dbo.Booking ADD created_by_staff_id int NULL;

    IF COL_LENGTH('dbo.Booking', 'idempotency_key') IS NULL
        ALTER TABLE dbo.Booking ADD idempotency_key varchar(100) NULL;

    IF COL_LENGTH('dbo.Ticket', 'ticket_type') IS NULL
        ALTER TABLE dbo.Ticket ADD ticket_type varchar(20) NOT NULL
            CONSTRAINT DF_Ticket_ticket_type DEFAULT ('BOOKING');

    -- Dynamic SQL is required here because SQL Server compiles the whole batch
    -- before the conditional ALTER TABLE statements above have added the columns.
    EXEC(N'UPDATE dbo.Booking
           SET source_type = UPPER(LTRIM(RTRIM(source_type)))');
    EXEC(N'UPDATE dbo.Ticket
           SET ticket_type = UPPER(LTRIM(RTRIM(ticket_type)))');

    IF OBJECT_ID('dbo.CK_Booking_SourceType', 'C') IS NULL
        EXEC(N'ALTER TABLE dbo.Booking WITH CHECK
               ADD CONSTRAINT CK_Booking_SourceType
               CHECK (source_type IN (''CUSTOMER'', ''STAFF'', ''WALK_IN''))');

    IF OBJECT_ID('dbo.CK_Ticket_Type', 'C') IS NULL
        EXEC(N'ALTER TABLE dbo.Ticket WITH CHECK
               ADD CONSTRAINT CK_Ticket_Type
               CHECK (ticket_type IN (''BOOKING'', ''WALK_IN''))');

    IF OBJECT_ID('dbo.FK_Booking_CreatedByStaff', 'F') IS NULL
        EXEC(N'ALTER TABLE dbo.Booking WITH CHECK
               ADD CONSTRAINT FK_Booking_CreatedByStaff
               FOREIGN KEY (created_by_staff_id) REFERENCES dbo.Staff(staff_id)');

    IF NOT EXISTS (
        SELECT 1 FROM sys.indexes
        WHERE object_id = OBJECT_ID('dbo.Booking')
          AND name = 'UQ_Booking_IdempotencyKey'
    )
        EXEC(N'CREATE UNIQUE INDEX UQ_Booking_IdempotencyKey
               ON dbo.Booking(idempotency_key)
               WHERE idempotency_key IS NOT NULL');

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO
