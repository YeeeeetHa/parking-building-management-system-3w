-- =====================================================================
-- 2026-08-25: Staff issue action flow (Relocate / Check-out / Reject)
-- ---------------------------------------------------------------------
-- The staff issue pop-up now offers issue-type specific action buttons:
--   * occupied_slot / slot_maintenance -> "Relocate" + "Reject"
--   * cannot_checkout / lost_ticket   -> "Check-out" + "Reject"
-- The action the staff member performed is recorded on the issue so the
-- status can later be explained ("Resolved by staff relocation", etc.).
-- =====================================================================

IF COL_LENGTH('dbo.Customer_issue', 'staff_action') IS NULL
BEGIN
    ALTER TABLE [dbo].[Customer_issue]
        ADD [staff_action] [varchar](20) NULL;
END
GO

IF EXISTS (
    SELECT 1
    FROM sys.check_constraints
    WHERE name = N'CK_CustomerIssue_staff_action'
      AND parent_object_id = OBJECT_ID(N'dbo.Customer_issue')
)
BEGIN
    ALTER TABLE [dbo].[Customer_issue] DROP CONSTRAINT [CK_CustomerIssue_staff_action];
END
GO

ALTER TABLE [dbo].[Customer_issue] WITH CHECK ADD CONSTRAINT [CK_CustomerIssue_staff_action]
    CHECK ([staff_action] IS NULL OR [staff_action] IN ('relocate','checkout','reject'));
GO
