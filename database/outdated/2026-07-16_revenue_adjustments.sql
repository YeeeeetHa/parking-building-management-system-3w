/* Immediate showcase ledger for revenue changes caused by exception actions. */
IF OBJECT_ID('dbo.Revenue_adjustment', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.Revenue_adjustment (
        adjustment_id bigint IDENTITY(1,1) NOT NULL PRIMARY KEY,
        exception_id int NOT NULL,
        booking_id int NULL,
        payment_id int NULL,
        adjustment_type varchar(20) NOT NULL,
        amount decimal(12,2) NOT NULL,
        status varchar(20) NOT NULL CONSTRAINT DF_RevenueAdjustment_status DEFAULT ('posted'),
        reference varchar(100) NULL,
        created_at datetime2 NOT NULL CONSTRAINT DF_RevenueAdjustment_created_at DEFAULT SYSDATETIME(),
        updated_at datetime2 NOT NULL CONSTRAINT DF_RevenueAdjustment_updated_at DEFAULT SYSDATETIME(),
        CONSTRAINT UQ_RevenueAdjustment_exception_type UNIQUE (exception_id, adjustment_type),
        CONSTRAINT CK_RevenueAdjustment_type CHECK (adjustment_type IN ('refund', 'fine')),
        CONSTRAINT CK_RevenueAdjustment_status CHECK (status IN ('posted', 'voided'))
    );
END;
GO
