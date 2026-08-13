USE MainParkingDB;
GO
SET QUOTED_IDENTIFIER ON;
GO

-- Adds durable VNPay transaction tracking to existing monthly-pass renewals.
IF COL_LENGTH('dbo.Monthly_pass_renewal','vnpay_txn_ref') IS NULL
    ALTER TABLE dbo.Monthly_pass_renewal ADD vnpay_txn_ref varchar(100) NULL;
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE object_id=OBJECT_ID('dbo.Monthly_pass_renewal')
      AND name='UQ_MonthlyPassRenewal_vnpay_txn_ref'
)
    CREATE UNIQUE INDEX UQ_MonthlyPassRenewal_vnpay_txn_ref
        ON dbo.Monthly_pass_renewal(vnpay_txn_ref)
        WHERE vnpay_txn_ref IS NOT NULL;
GO
