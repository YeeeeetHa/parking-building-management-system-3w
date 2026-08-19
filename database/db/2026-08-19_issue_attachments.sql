-- =====================================================================
-- 2026-08-19: Issue Attachments
-- ---------------------------------------------------------------------
-- Adds the Issue_attachment table so customers can upload image/video
-- evidence when reporting an operational issue against a booking or pass.
-- Mirrors the existing FeedbackAttachment table.
-- =====================================================================

IF OBJECT_ID('dbo.Issue_attachment', 'U') IS NULL
BEGIN
    CREATE TABLE [dbo].[Issue_attachment](
        [attachment_id] [int] IDENTITY(1,1) NOT NULL,
        [issue_id] [int] NOT NULL,
        [file_name] [nvarchar](255) NOT NULL,
        [file_path] [nvarchar](500) NOT NULL,
        [file_type] [varchar](50) NOT NULL,
        [file_size] [bigint] NOT NULL,
        [uploaded_at] [datetime] NOT NULL CONSTRAINT [DF_Issue_attachment_uploaded_at] DEFAULT (GETDATE()),
     CONSTRAINT [PK_Issue_attachment] PRIMARY KEY CLUSTERED ([attachment_id] ASC)
    ) ON [PRIMARY];
END
GO

IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_Issue_attachment_CustomerIssue')
    ALTER TABLE [dbo].[Issue_attachment] WITH CHECK ADD CONSTRAINT [FK_Issue_attachment_CustomerIssue]
        FOREIGN KEY ([issue_id]) REFERENCES [dbo].[Customer_issue] ([customer_issue_id]) ON DELETE CASCADE;
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_Issue_attachment_issue' AND object_id = OBJECT_ID('dbo.Issue_attachment'))
    CREATE INDEX [IX_Issue_attachment_issue] ON [dbo].[Issue_attachment]([issue_id]);
GO
