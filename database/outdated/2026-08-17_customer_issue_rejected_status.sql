-- =====================================================================
-- 2026-08-17: Add 'rejected' to the Customer_issue status workflow
-- ---------------------------------------------------------------------
-- The staff "Report Issue Status" control now offers Resolved / Rejected
-- as the two final outcomes. This migration widens the status CHECK
-- constraint so the existing database accepts the new 'rejected' value.
-- =====================================================================

IF EXISTS (
    SELECT 1
    FROM sys.check_constraints
    WHERE name = N'CK_CustomerIssue_status'
      AND parent_object_id = OBJECT_ID(N'dbo.Customer_issue')
)
BEGIN
    ALTER TABLE [dbo].[Customer_issue] DROP CONSTRAINT [CK_CustomerIssue_status];
END
GO

ALTER TABLE [dbo].[Customer_issue] WITH CHECK ADD CONSTRAINT [CK_CustomerIssue_status]
    CHECK ([status] IN ('open','in_progress','resolved','rejected','closed','escalated'));
GO
