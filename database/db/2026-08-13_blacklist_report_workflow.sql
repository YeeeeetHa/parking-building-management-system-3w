USE [MainParkingDB];
GO

IF OBJECT_ID(N'dbo.Blacklist_report', N'U') IS NULL
BEGIN
    CREATE TABLE [dbo].[Blacklist_report](
        [report_id] [int] IDENTITY(1,1) NOT NULL,
        [customer_name] [nvarchar](100) NOT NULL,
        [email] [varchar](255) NULL,
        [license_plate] [varchar](20) NULL,
        [reason] [nvarchar](1000) NOT NULL,
        [evidence_url] [nvarchar](2000) NULL,
        [booking_id] [int] NULL,
        [email_normalized] AS (LOWER(NULLIF(LTRIM(RTRIM([email])), ''))) PERSISTED,
        [license_plate_normalized] AS (CAST(UPPER(REPLACE(REPLACE(REPLACE(NULLIF(LTRIM(RTRIM([license_plate])), ''), '-', ''), ' ', ''), '.', '')) AS varchar(20))) PERSISTED,
        [status] [varchar](20) NOT NULL CONSTRAINT [DF_BlacklistReport_status] DEFAULT ('PENDING'),
        [reported_by_staff_id] [int] NOT NULL,
        [created_at] [datetime2](7) NOT NULL CONSTRAINT [DF_BlacklistReport_created_at] DEFAULT (SYSDATETIME()),
        [reviewed_by_staff_id] [int] NULL,
        [reviewed_at] [datetime2](7) NULL,
        [review_note] [nvarchar](1000) NULL,
        [blacklist_id] [int] NULL,
        CONSTRAINT [PK_Blacklist_report] PRIMARY KEY CLUSTERED ([report_id] ASC),
        CONSTRAINT [CK_BlacklistReport_identifier] CHECK (NULLIF(LTRIM(RTRIM([email])), '') IS NOT NULL OR NULLIF(LTRIM(RTRIM([license_plate])), '') IS NOT NULL),
        CONSTRAINT [CK_BlacklistReport_status] CHECK ([status] IN ('PENDING', 'APPROVED', 'REJECTED')),
        CONSTRAINT [FK_BlacklistReport_Booking] FOREIGN KEY([booking_id]) REFERENCES [dbo].[Booking] ([booking_id]),
        CONSTRAINT [FK_BlacklistReport_Reporter] FOREIGN KEY([reported_by_staff_id]) REFERENCES [dbo].[Staff] ([staff_id]),
        CONSTRAINT [FK_BlacklistReport_Reviewer] FOREIGN KEY([reviewed_by_staff_id]) REFERENCES [dbo].[Staff] ([staff_id]),
        CONSTRAINT [FK_BlacklistReport_Blacklist] FOREIGN KEY([blacklist_id]) REFERENCES [dbo].[Blacklist] ([blacklist_id]) ON DELETE SET NULL
    );

    CREATE UNIQUE INDEX [UQ_BlacklistReport_PendingEmail]
        ON [dbo].[Blacklist_report]([email_normalized], [status])
        WHERE [email] IS NOT NULL AND [status] = 'PENDING';
    CREATE UNIQUE INDEX [UQ_BlacklistReport_PendingPlate]
        ON [dbo].[Blacklist_report]([license_plate_normalized], [status])
        WHERE [license_plate] IS NOT NULL AND [status] = 'PENDING';
    CREATE INDEX [IX_BlacklistReport_status_created]
        ON [dbo].[Blacklist_report]([status], [created_at] DESC);
    CREATE INDEX [IX_BlacklistReport_reporter]
        ON [dbo].[Blacklist_report]([reported_by_staff_id], [created_at] DESC);
END;
GO
