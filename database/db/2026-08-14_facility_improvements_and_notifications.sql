-- =====================================================================
-- 2026-08-14 Facility Improvements and Global Notifications Migration
-- =====================================================================
USE [MainParkingDB];
GO

-- 1. Ensure Floor table has status column
IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Floor') AND name = 'status')
BEGIN
    ALTER TABLE [dbo].[Floor] ADD [status] [varchar](20) NOT NULL CONSTRAINT [DF_Floor_status] DEFAULT ('ACTIVE');
END
GO
UPDATE [dbo].[Floor] SET [status] = CASE WHEN [is_active] = 1 THEN 'ACTIVE' ELSE 'INACTIVE' END WHERE [status] IS NULL;
GO

-- 2. Ensure Parking_area table has status column
IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Parking_area') AND name = 'status')
BEGIN
    ALTER TABLE [dbo].[Parking_area] ADD [status] [varchar](20) NOT NULL CONSTRAINT [DF_Parking_area_status] DEFAULT ('ACTIVE');
END
GO
UPDATE [dbo].[Parking_area] SET [status] = CASE WHEN [is_active] = 1 THEN 'ACTIVE' ELSE 'INACTIVE' END WHERE [status] IS NULL;
GO

-- 3. Create System_notification table if not exists
IF OBJECT_ID(N'dbo.System_notification', N'U') IS NULL
BEGIN
    CREATE TABLE [dbo].[System_notification](
        [notification_id] [int] IDENTITY(1,1) NOT NULL,
        [event_type]      [varchar](50) NOT NULL,
        [title]           [nvarchar](200) NOT NULL,
        [body]            [nvarchar](1000) NULL,
        [target_role]     [varchar](20) NOT NULL CONSTRAINT [DF_SysNotif_target_role] DEFAULT ('ALL'),
        [customer_id]     [int] NULL,
        [entity_type]     [varchar](50) NULL,
        [entity_id]       [int] NULL,
        [created_at]      [datetime2](7) NOT NULL CONSTRAINT [DF_SysNotif_created_at] DEFAULT (SYSDATETIME()),
        [is_read]         [bit] NOT NULL CONSTRAINT [DF_SysNotif_is_read] DEFAULT ((0)),
     CONSTRAINT [PK_System_notification] PRIMARY KEY CLUSTERED ([notification_id] ASC),
     CONSTRAINT [FK_SysNotif_Customer] FOREIGN KEY([customer_id]) REFERENCES [dbo].[Customer]([customer_id]) ON DELETE CASCADE
    ) ON [PRIMARY];

    CREATE INDEX [IX_SysNotif_role_created] ON [dbo].[System_notification]([target_role], [created_at] DESC);
    CREATE INDEX [IX_SysNotif_customer] ON [dbo].[System_notification]([customer_id], [created_at] DESC);
END
GO
