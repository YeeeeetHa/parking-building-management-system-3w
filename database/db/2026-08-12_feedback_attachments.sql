-- ============================================================================
-- Migration: Feedback Attachments & Guest/Auth Flow Rework
-- Date: 2026-08-12
-- Description:
--   1. Makes customer_name, phone, license_plate nullable (authenticated users
--      don't send these — backend fills from account).
--   2. Creates FeedbackAttachment table for image/video evidence uploads.
--   3. Inserts SystemConfig keys for attachment limits.
-- ============================================================================

-- 1. Nullable personal-info columns -------------------------------------------
ALTER TABLE [dbo].[Feedback] ALTER COLUMN [customer_name] [nvarchar](100) NULL;
ALTER TABLE [dbo].[Feedback] ALTER COLUMN [phone] [varchar](15) NULL;
ALTER TABLE [dbo].[Feedback] ALTER COLUMN [license_plate] [varchar](20) NULL;

-- 2. FeedbackAttachment table -------------------------------------------------
IF OBJECT_ID('dbo.FeedbackAttachment', 'U') IS NULL
BEGIN
    CREATE TABLE [dbo].[FeedbackAttachment](
        [attachment_id] [int] IDENTITY(1,1) NOT NULL,
        [feedback_id] [int] NOT NULL,
        [file_name] [nvarchar](255) NOT NULL,
        [file_path] [nvarchar](500) NOT NULL,
        [file_type] [varchar](50) NOT NULL,
        [file_size] [bigint] NOT NULL,
        [uploaded_at] [datetime] NOT NULL
            CONSTRAINT [DF_FeedbackAttachment_uploaded_at] DEFAULT (GETDATE()),
        CONSTRAINT [PK_FeedbackAttachment] PRIMARY KEY ([attachment_id]),
        CONSTRAINT [FK_FeedbackAttachment_Feedback] FOREIGN KEY ([feedback_id])
            REFERENCES [dbo].[Feedback] ([feedback_id]) ON DELETE CASCADE
    );
END

-- 3. SystemConfig keys for attachment limits ----------------------------------
IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'FEEDBACK_ATTACHMENT_MAX_SIZE_MB')
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('FEEDBACK_ATTACHMENT_MAX_SIZE_MB', '10');

IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'FEEDBACK_ATTACHMENT_MAX_COUNT')
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('FEEDBACK_ATTACHMENT_MAX_COUNT', '5');
