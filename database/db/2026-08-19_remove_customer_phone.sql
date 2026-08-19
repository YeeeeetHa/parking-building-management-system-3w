-- =====================================================================
-- 2026-08-19: Remove Customer Phone Number
-- ---------------------------------------------------------------------
-- Removes customer phone columns (and their indexes) across the schema.
-- Staff.phone and the support hotline are intentionally kept.
--
-- Order matters: drop indexes before dropping the columns they reference.
-- =====================================================================

-- Customer: drop the filtered unique index before dropping the column
IF EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'UQ_Customer_Phone_NotNull' AND object_id = OBJECT_ID('dbo.Customer'))
    DROP INDEX UQ_Customer_Phone_NotNull ON dbo.Customer;
GO

IF EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_Customer_phone' AND object_id = OBJECT_ID('dbo.Customer'))
    DROP INDEX IX_Customer_phone ON dbo.Customer;
GO

IF EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Customer') AND name = 'phone')
    ALTER TABLE dbo.Customer DROP COLUMN phone;
GO

-- Booking.customer_phone
IF EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Booking') AND name = 'customer_phone')
    ALTER TABLE dbo.Booking DROP COLUMN customer_phone;
GO

-- Feedback.phone
IF EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Feedback') AND name = 'phone')
    ALTER TABLE dbo.Feedback DROP COLUMN phone;
GO

-- Refund_exception.customer_phone
IF EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Refund_exception') AND name = 'customer_phone')
    ALTER TABLE dbo.Refund_exception DROP COLUMN customer_phone;
GO

-- Damage_incident.customer_phone
IF EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Damage_incident') AND name = 'customer_phone')
    ALTER TABLE dbo.Damage_incident DROP COLUMN customer_phone;
GO
