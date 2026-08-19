-- =====================================================================
-- 2026-08-19: Feedback Status Workflow
-- ---------------------------------------------------------------------
-- Restores the feedback status workflow with a 4-state model:
--   Open -> Processing -> Confirmed / Rejected
--
-- 1. Changes the Feedback.status default from 'pending' to 'Open'.
-- 2. Normalizes existing legacy status values to the new model:
--      pending / new / open                    -> Open
--      in_progress / processing / in-progress  -> Processing
--      resolved / closed / completed           -> Confirmed
--    ('Rejected' is new; nothing maps into it.)
-- =====================================================================

-- 1. Replace the default constraint (idempotent)
IF EXISTS (SELECT 1 FROM sys.default_constraints
           WHERE name = 'DF_Feedback_status'
             AND parent_object_id = OBJECT_ID('dbo.Feedback'))
    ALTER TABLE [dbo].[Feedback] DROP CONSTRAINT [DF_Feedback_status];
GO

ALTER TABLE [dbo].[Feedback] ADD CONSTRAINT [DF_Feedback_status] DEFAULT ('Open') FOR [status];
GO

-- 2. Normalize legacy status values to the new model
UPDATE [dbo].[Feedback] SET [status] = 'Open'
    WHERE LOWER([status]) IN ('pending', 'new', 'open');

UPDATE [dbo].[Feedback] SET [status] = 'Processing'
    WHERE LOWER([status]) IN ('in_progress', 'processing', 'in-progress');

UPDATE [dbo].[Feedback] SET [status] = 'Confirmed'
    WHERE LOWER([status]) IN ('resolved', 'closed', 'completed');
GO
