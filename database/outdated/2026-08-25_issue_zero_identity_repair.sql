-- =====================================================================
-- 2026-08-25: Repair Customer_issue rows stuck at id 0
-- ---------------------------------------------------------------------
-- Running the seed script while Customer_issue had never contained a row
-- reseeds the identity to 0; SQL Server then gives the FIRST newly
-- created issue customer_issue_id = 0 (it uses the reseed value directly
-- for a never-used table). Issue #0 is rejected by the API
-- ("Invalid issue ID.").
--
-- This script:
--   1. renumbers any id=0 issue to the first free positive id, moving
--      its attachments along,
--   2. reseeds the identity to follow the highest existing id.
-- Run it once against MainParkingDB.
-- =====================================================================

SET XACT_ABORT ON;
GO

IF EXISTS (SELECT 1 FROM dbo.Customer_issue WHERE customer_issue_id = 0)
BEGIN
    WHILE EXISTS (SELECT 1 FROM dbo.Customer_issue WHERE customer_issue_id = 0)
    BEGIN
        DECLARE @newId int = 1;
        WHILE EXISTS (SELECT 1 FROM dbo.Customer_issue WHERE customer_issue_id = @newId)
            SET @newId = @newId + 1;

        SET IDENTITY_INSERT dbo.Customer_issue ON;

        INSERT INTO dbo.Customer_issue
            (customer_issue_id, customer_id, booking_id, pass_id, ticket_id,
             issue_type, [description], [status], priority, staff_response,
             staff_note, handled_by_staff_id, created_at, updated_at, resolved_at)
        SELECT TOP (1) @newId, customer_id, booking_id, pass_id, ticket_id,
             issue_type, [description], [status], priority, staff_response,
             staff_note, handled_by_staff_id, created_at, updated_at, resolved_at
        FROM dbo.Customer_issue
        WHERE customer_issue_id = 0;

        IF OBJECT_ID('dbo.Issue_attachment', 'U') IS NOT NULL
            UPDATE dbo.Issue_attachment SET issue_id = @newId WHERE issue_id = 0;

        DELETE FROM dbo.Customer_issue WHERE customer_issue_id = 0;

        SET IDENTITY_INSERT dbo.Customer_issue OFF;
    END
END
GO

DECLARE @maxId int;
SELECT @maxId = ISNULL(MAX(customer_issue_id), 0) FROM dbo.Customer_issue;
IF @maxId > 0
    DBCC CHECKIDENT ('dbo.Customer_issue', RESEED, @maxId);
GO
