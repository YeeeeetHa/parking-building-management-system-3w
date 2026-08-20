USE [MainParkingDB]
GO

-- =====================================================================
-- Migration: Overstay debt, payment deadline, and financial blacklist
-- Date: 2026-08-19
-- =====================================================================

SET XACT_ABORT ON;
SET ANSI_NULLS ON;
SET ANSI_PADDING ON;
SET ANSI_WARNINGS ON;
SET ARITHABORT ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET QUOTED_IDENTIFIER ON;
SET NUMERIC_ROUNDABORT OFF;

BEGIN TRY
    BEGIN TRANSACTION;

    -- Financial blacklist rows are system-created and point back to a debt.
    IF COL_LENGTH('dbo.Blacklist', 'entry_type') IS NULL
    BEGIN
        ALTER TABLE [dbo].[Blacklist]
            ADD [entry_type] [varchar](20) NOT NULL
                CONSTRAINT [DF_Blacklist_entry_type] DEFAULT ('MANUAL');
    END;

    IF COL_LENGTH('dbo.Blacklist', 'source_debt_id') IS NULL
    BEGIN
        ALTER TABLE [dbo].[Blacklist] ADD [source_debt_id] [int] NULL;
    END;

    -- A system-created FINANCIAL row has no staff creator.
    IF EXISTS (
        SELECT 1
        FROM sys.columns
        WHERE object_id = OBJECT_ID(N'dbo.Blacklist')
          AND name = N'created_by_staff_id'
          AND is_nullable = 0
    )
    BEGIN
        ALTER TABLE [dbo].[Blacklist] ALTER COLUMN [created_by_staff_id] [int] NULL;
    END;

    IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = N'CK_Blacklist_entry_type')
    BEGIN
        EXEC(N'ALTER TABLE [dbo].[Blacklist] WITH CHECK
            ADD CONSTRAINT [CK_Blacklist_entry_type]
            CHECK ([entry_type] IN (''MANUAL'', ''FINANCIAL''));');
    END;

    IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = N'CK_Blacklist_entry_source')
    BEGIN
        EXEC(N'ALTER TABLE [dbo].[Blacklist] WITH CHECK
            ADD CONSTRAINT [CK_Blacklist_entry_source]
            CHECK (
                ([entry_type] = ''MANUAL'' AND [source_debt_id] IS NULL AND [created_by_staff_id] IS NOT NULL)
                OR ([entry_type] = ''FINANCIAL'' AND [source_debt_id] IS NOT NULL)
            );');
    END;

    /*
     * Manual entries remain unique by identifier. Financial entries are
     * intentionally excluded so separate debts for the same customer can be
     * settled and removed independently.
     */
    IF EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID(N'dbo.Blacklist') AND name = N'UQ_Blacklist_Email')
        DROP INDEX [UQ_Blacklist_Email] ON [dbo].[Blacklist];

    IF EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID(N'dbo.Blacklist') AND name = N'UQ_Blacklist_LicensePlate')
        DROP INDEX [UQ_Blacklist_LicensePlate] ON [dbo].[Blacklist];

    EXEC(N'CREATE UNIQUE INDEX [UQ_Blacklist_Email]
        ON [dbo].[Blacklist]([email_normalized])
        WHERE [email] IS NOT NULL AND [entry_type] = ''MANUAL'';');

    EXEC(N'CREATE UNIQUE INDEX [UQ_Blacklist_LicensePlate]
        ON [dbo].[Blacklist]([license_plate_normalized])
        WHERE [license_plate] IS NOT NULL AND [entry_type] = ''MANUAL'';');

    IF OBJECT_ID(N'dbo.Overstay_debt', N'U') IS NULL
    BEGIN
        CREATE TABLE [dbo].[Overstay_debt](
            [overstay_debt_id] [int] IDENTITY(1,1) NOT NULL,
            [booking_id] [int] NOT NULL,
            [ticket_id] [int] NULL,
            [customer_id] [int] NULL,
            [customer_name] [nvarchar](100) NOT NULL,
            [customer_email] [varchar](100) NULL,
            [license_plate] [varchar](20) NOT NULL,
            [amount] [decimal](10,2) NOT NULL,
            [due_at] [datetime] NOT NULL,
            [status] [varchar](20) NOT NULL
                CONSTRAINT [DF_OverstayDebt_status] DEFAULT ('PENDING'),
            [vnpay_txn_ref] [varchar](100) NULL,
            [blacklist_id] [int] NULL,
            [created_at] [datetime] NOT NULL
                CONSTRAINT [DF_OverstayDebt_created_at] DEFAULT (GETDATE()),
            [paid_at] [datetime] NULL,
            CONSTRAINT [PK_Overstay_debt] PRIMARY KEY CLUSTERED ([overstay_debt_id] ASC),
            CONSTRAINT [CK_OverstayDebt_status]
                CHECK ([status] IN ('PENDING', 'PAID', 'BLACKLISTED', 'CANCELLED')),
            CONSTRAINT [CK_OverstayDebt_amount] CHECK ([amount] > 0),
            CONSTRAINT [FK_OverstayDebt_Booking]
                FOREIGN KEY ([booking_id]) REFERENCES [dbo].[Booking]([booking_id]),
            CONSTRAINT [FK_OverstayDebt_Ticket]
                FOREIGN KEY ([ticket_id]) REFERENCES [dbo].[Ticket]([ticket_id]),
            CONSTRAINT [FK_OverstayDebt_Customer]
                FOREIGN KEY ([customer_id]) REFERENCES [dbo].[Customer]([customer_id]),
            CONSTRAINT [FK_OverstayDebt_Blacklist]
                FOREIGN KEY ([blacklist_id]) REFERENCES [dbo].[Blacklist]([blacklist_id]) ON DELETE SET NULL
        );
    END;

    IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID(N'dbo.Overstay_debt') AND name = N'UQ_OverstayDebt_booking')
        CREATE UNIQUE INDEX [UQ_OverstayDebt_booking]
            ON [dbo].[Overstay_debt]([booking_id]);

    IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID(N'dbo.Overstay_debt') AND name = N'UQ_OverstayDebt_vnpay_txn_ref')
        CREATE UNIQUE INDEX [UQ_OverstayDebt_vnpay_txn_ref]
            ON [dbo].[Overstay_debt]([vnpay_txn_ref])
            WHERE [vnpay_txn_ref] IS NOT NULL;

    IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID(N'dbo.Overstay_debt') AND name = N'IX_OverstayDebt_status_due')
        CREATE INDEX [IX_OverstayDebt_status_due]
            ON [dbo].[Overstay_debt]([status], [due_at]);

    IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID(N'dbo.Overstay_debt') AND name = N'IX_OverstayDebt_identifiers')
        CREATE INDEX [IX_OverstayDebt_identifiers]
            ON [dbo].[Overstay_debt]([customer_email], [license_plate]);

    IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = N'FK_Blacklist_SourceDebt')
    BEGIN
        EXEC(N'ALTER TABLE [dbo].[Blacklist] WITH CHECK
            ADD CONSTRAINT [FK_Blacklist_SourceDebt]
            FOREIGN KEY ([source_debt_id])
            REFERENCES [dbo].[Overstay_debt]([overstay_debt_id]);');
    END;

    IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID(N'dbo.Blacklist') AND name = N'UQ_Blacklist_source_debt')
        EXEC(N'CREATE UNIQUE INDEX [UQ_Blacklist_source_debt]
            ON [dbo].[Blacklist]([source_debt_id])
            WHERE [source_debt_id] IS NOT NULL;');

    IF NOT EXISTS (
        SELECT 1 FROM [dbo].[SystemConfig]
        WHERE [config_key] = 'OVERSTAY_PAYMENT_DEADLINE_DAYS'
    )
    BEGIN
        INSERT INTO [dbo].[SystemConfig] ([config_key], [config_value])
        VALUES ('OVERSTAY_PAYMENT_DEADLINE_DAYS', '7');
    END;

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO
