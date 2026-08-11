SET XACT_ABORT ON;
SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
SET ANSI_PADDING ON;
SET ANSI_WARNINGS ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET ARITHABORT ON;
SET NUMERIC_ROUNDABORT OFF;
BEGIN TRANSACTION;

IF EXISTS (SELECT booking_id FROM dbo.Ticket WHERE booking_id IS NOT NULL GROUP BY booking_id HAVING COUNT(*) > 1)
    THROW 51020, 'Duplicate Ticket.booking_id rows must be reconciled before this migration.', 1;
IF EXISTS (SELECT ticket_id FROM dbo.Payment GROUP BY ticket_id HAVING COUNT(*) > 1)
    THROW 51021, 'Duplicate Payment.ticket_id rows must be reconciled before this migration.', 1;

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'UQ_Ticket_Booking' AND object_id = OBJECT_ID('dbo.Ticket'))
    CREATE UNIQUE INDEX UQ_Ticket_Booking ON dbo.Ticket(booking_id) WHERE booking_id IS NOT NULL;
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'UQ_Payment_Ticket' AND object_id = OBJECT_ID('dbo.Payment'))
    CREATE UNIQUE INDEX UQ_Payment_Ticket ON dbo.Payment(ticket_id);

COMMIT TRANSACTION;
