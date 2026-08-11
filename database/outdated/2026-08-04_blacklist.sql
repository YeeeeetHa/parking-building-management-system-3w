USE [MainParkingDB]
GO

SET NOCOUNT ON;
SET XACT_ABORT ON;
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
SET ANSI_PADDING ON;
SET ANSI_WARNINGS ON;
SET ARITHABORT ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET NUMERIC_ROUNDABORT OFF;
GO

BEGIN TRY
    BEGIN TRANSACTION;

    IF OBJECT_ID(N'dbo.Staff', N'U') IS NULL
        THROW 50001, 'dbo.Staff must exist before applying the blacklist migration.', 1;

    IF OBJECT_ID(N'dbo.Blacklist', N'U') IS NULL
    BEGIN
        CREATE TABLE [dbo].[Blacklist](
            [blacklist_id] [int] IDENTITY(1,1) NOT NULL,
            [customer_name] [nvarchar](100) NOT NULL,
            [email] [varchar](255) NULL,
            [license_plate] [varchar](20) NULL,
            [reason] [nvarchar](1000) NULL,
            [email_normalized] AS
                (LOWER(NULLIF(LTRIM(RTRIM([email])), ''))) PERSISTED,
            [license_plate_normalized] AS
                (UPPER(REPLACE(REPLACE(REPLACE(
                    NULLIF(LTRIM(RTRIM([license_plate])), ''), '-', ''), ' ', ''), '.', ''))) PERSISTED,
            [created_by_staff_id] [int] NOT NULL,
            [created_at] [datetime2](7) NOT NULL
                CONSTRAINT [DF_Blacklist_created_at] DEFAULT (SYSDATETIME()),
            [updated_by_staff_id] [int] NULL,
            [updated_at] [datetime2](7) NOT NULL
                CONSTRAINT [DF_Blacklist_updated_at] DEFAULT (SYSDATETIME()),
            CONSTRAINT [PK_Blacklist]
                PRIMARY KEY CLUSTERED ([blacklist_id] ASC),
            CONSTRAINT [CK_Blacklist_identifier] CHECK (
                NULLIF(LTRIM(RTRIM([email])), '') IS NOT NULL
                OR NULLIF(LTRIM(RTRIM([license_plate])), '') IS NOT NULL
            ),
            CONSTRAINT [FK_Blacklist_CreatedBy]
                FOREIGN KEY ([created_by_staff_id]) REFERENCES [dbo].[Staff] ([staff_id]),
            CONSTRAINT [FK_Blacklist_UpdatedBy]
                FOREIGN KEY ([updated_by_staff_id]) REFERENCES [dbo].[Staff] ([staff_id])
        ) ON [PRIMARY];
    END;

    IF NOT EXISTS (
        SELECT 1
        FROM sys.indexes
        WHERE object_id = OBJECT_ID(N'dbo.Blacklist')
          AND name = N'UQ_Blacklist_Email'
    )
    BEGIN
        CREATE UNIQUE INDEX [UQ_Blacklist_Email]
            ON [dbo].[Blacklist] ([email_normalized])
            WHERE [email] IS NOT NULL;
    END;

    IF NOT EXISTS (
        SELECT 1
        FROM sys.indexes
        WHERE object_id = OBJECT_ID(N'dbo.Blacklist')
          AND name = N'UQ_Blacklist_LicensePlate'
    )
    BEGIN
        CREATE UNIQUE INDEX [UQ_Blacklist_LicensePlate]
            ON [dbo].[Blacklist] ([license_plate_normalized])
            WHERE [license_plate] IS NOT NULL;
    END;

    IF NOT EXISTS (
        SELECT 1
        FROM sys.indexes
        WHERE object_id = OBJECT_ID(N'dbo.Blacklist')
          AND name = N'IX_Blacklist_updated_at'
    )
    BEGIN
        CREATE INDEX [IX_Blacklist_updated_at]
            ON [dbo].[Blacklist] ([updated_at] DESC);
    END;

    /* Snapshot of the current MainParkingDB blacklist on 2026-08-04. */
    IF EXISTS (SELECT 1 FROM dbo.Staff WHERE staff_id = 5)
       AND NOT EXISTS (
           SELECT 1
           FROM dbo.Blacklist
           WHERE email_normalized = 'tungduongcgz@icloud.com'
              OR license_plate_normalized = '60AA12345'
       )
    BEGIN
        INSERT INTO dbo.Blacklist
            (customer_name, email, license_plate, reason,
             created_by_staff_id, created_at, updated_by_staff_id, updated_at)
        VALUES
            (N'Duong', 'tungduongcgz@icloud.com', '60AA12345', N'asf',
             5, '2026-08-04T20:38:50.6415698',
             5, '2026-08-04T20:38:50.6415698');
    END;

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF XACT_STATE() <> 0
        ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO
