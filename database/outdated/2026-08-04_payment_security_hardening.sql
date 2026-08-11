-- =====================================================================
-- Payment Security Hardening Migration
-- Date: 2026-08-04
-- Description: Adds payment status state machine, audit trail, and
--              override records for cash payment verification.
-- =====================================================================

USE [MainParkingDB]
GO

-- =====================================================================
-- 1. Add new columns to Payment table for staff attribution
-- =====================================================================
IF COL_LENGTH('dbo.Payment', 'collected_by_staff_id') IS NULL
    ALTER TABLE [dbo].[Payment] ADD [collected_by_staff_id] [int] NULL;
GO

IF COL_LENGTH('dbo.Payment', 'verified_by_staff_id') IS NULL
    ALTER TABLE [dbo].[Payment] ADD [verified_by_staff_id] [int] NULL;
GO

IF COL_LENGTH('dbo.Payment', 'verification_time') IS NULL
    ALTER TABLE [dbo].[Payment] ADD [verification_time] [datetime] NULL;
GO

IF COL_LENGTH('dbo.Payment', 'collected_amount') IS NULL
    ALTER TABLE [dbo].[Payment] ADD [collected_amount] [decimal](10, 2) NULL;
GO

-- Add foreign keys for new staff columns
IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_Payment_CollectedBy')
    ALTER TABLE [dbo].[Payment] WITH CHECK ADD CONSTRAINT [FK_Payment_CollectedBy]
        FOREIGN KEY([collected_by_staff_id]) REFERENCES [dbo].[Staff] ([staff_id]);
GO

IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_Payment_VerifiedBy')
    ALTER TABLE [dbo].[Payment] WITH CHECK ADD CONSTRAINT [FK_Payment_VerifiedBy]
        FOREIGN KEY([verified_by_staff_id]) REFERENCES [dbo].[Staff] ([staff_id]);
GO

-- =====================================================================
-- 2. Payment_status_history table — immutable audit trail
-- =====================================================================
IF NOT EXISTS (SELECT 1 FROM sys.tables WHERE name = 'Payment_status_history')
BEGIN
    CREATE TABLE [dbo].[Payment_status_history](
        [history_id] [int] IDENTITY(1,1) NOT NULL PRIMARY KEY,
        [payment_id] [int] NOT NULL,
        [previous_status] [varchar](30) NOT NULL,
        [new_status] [varchar](30) NOT NULL,
        [staff_id] [int] NOT NULL,
        [amount] [decimal](10, 2) NOT NULL,
        [note] [nvarchar](500) NULL,
        [created_at] [datetime] NOT NULL CONSTRAINT [DF_PaymentStatusHistory_created_at] DEFAULT GETDATE(),

        CONSTRAINT [FK_PaymentStatusHistory_Payment]
            FOREIGN KEY([payment_id]) REFERENCES [dbo].[Payment] ([payment_id]),
        CONSTRAINT [FK_PaymentStatusHistory_Staff]
            FOREIGN KEY([staff_id]) REFERENCES [dbo].[Staff] ([staff_id])
    ) ON [PRIMARY];
END
GO

CREATE INDEX [IX_PaymentStatusHistory_payment_id] ON [dbo].[Payment_status_history]([payment_id]);
GO
CREATE INDEX [IX_PaymentStatusHistory_staff_id] ON [dbo].[Payment_status_history]([staff_id]);
GO

-- =====================================================================
-- 3. Payment_status_override table — manager/admin override audit
-- =====================================================================
IF NOT EXISTS (SELECT 1 FROM sys.tables WHERE name = 'Payment_status_override')
BEGIN
    CREATE TABLE [dbo].[Payment_status_override](
        [override_id] [int] IDENTITY(1,1) NOT NULL PRIMARY KEY,
        [payment_id] [int] NOT NULL,
        [staff_id] [int] NOT NULL,
        [previous_status] [varchar](30) NOT NULL,
        [new_status] [varchar](30) NOT NULL,
        [override_reason] [nvarchar](500) NOT NULL,
        [created_at] [datetime] NOT NULL CONSTRAINT [DF_PaymentStatusOverride_created_at] DEFAULT GETDATE(),

        CONSTRAINT [FK_PaymentStatusOverride_Payment]
            FOREIGN KEY([payment_id]) REFERENCES [dbo].[Payment] ([payment_id]),
        CONSTRAINT [FK_PaymentStatusOverride_Staff]
            FOREIGN KEY([staff_id]) REFERENCES [dbo].[Staff] ([staff_id])
    ) ON [PRIMARY];
END
GO

CREATE INDEX [IX_PaymentStatusOverride_payment_id] ON [dbo].[Payment_status_override]([payment_id]);
GO
CREATE INDEX [IX_PaymentStatusOverride_staff_id] ON [dbo].[Payment_status_override]([staff_id]);
GO

-- =====================================================================
-- 4. Add check constraint on Payment.status for valid cash states
--    (VNPay settled states "paid","completed","success" remain valid)
-- =====================================================================
-- Existing rows with legacy statuses are grandfathered; new inserts/updates
-- are enforced at the application layer via PaymentStatus enum.

-- =====================================================================
-- 5. Normalize existing VNPay payment statuses
--    "paid"/"completed"/"success" → "Verified" for consistency
-- =====================================================================
UPDATE [dbo].[Payment]
SET [status] = 'Verified'
WHERE LOWER(LTRIM(RTRIM([status]))) IN ('paid', 'completed', 'success');
GO

PRINT 'Payment security hardening migration completed successfully.';
GO
