USE [MainParkingDB]
GO

-- =====================================================================
-- Migration: Shift templates + optional FK on Staff_assignment
-- Date: 2026-08-21
-- ---------------------------------------------------------------------
-- Adds dbo.Shift_template (reusable shift hours) and a nullable
-- shift_template_id on dbo.Staff_assignment. Idempotent.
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

    IF OBJECT_ID(N'dbo.Shift_template', N'U') IS NULL
    BEGIN
        CREATE TABLE [dbo].[Shift_template](
            [shift_template_id] [int] IDENTITY(1,1) NOT NULL,
            [name]              [nvarchar](50) NOT NULL,
            [start_time]        [time](0) NOT NULL,
            [end_time]          [time](0) NOT NULL,
            [crosses_midnight]  [bit] NOT NULL
                CONSTRAINT [DF_ShiftTemplate_crosses_midnight] DEFAULT ((0)),
            [sort_order]        [int] NOT NULL
                CONSTRAINT [DF_ShiftTemplate_sort_order] DEFAULT ((0)),
            [is_active]         [bit] NOT NULL
                CONSTRAINT [DF_ShiftTemplate_is_active] DEFAULT ((1)),
            [created_at]        [datetime] NOT NULL
                CONSTRAINT [DF_ShiftTemplate_created_at] DEFAULT (GETDATE()),
            [updated_at]        [datetime] NOT NULL
                CONSTRAINT [DF_ShiftTemplate_updated_at] DEFAULT (GETDATE()),
            CONSTRAINT [PK_Shift_template] PRIMARY KEY CLUSTERED ([shift_template_id] ASC)
        ) ON [PRIMARY];
    END;

    IF NOT EXISTS (
        SELECT 1 FROM sys.indexes
        WHERE name = N'UQ_ShiftTemplate_ActiveName'
          AND object_id = OBJECT_ID(N'dbo.Shift_template')
    )
    BEGIN
        CREATE UNIQUE INDEX [UQ_ShiftTemplate_ActiveName]
            ON [dbo].[Shift_template]([name])
            WHERE [is_active] = 1;
    END;

    IF OBJECT_ID(N'dbo.Staff_assignment', N'U') IS NOT NULL
       AND NOT EXISTS (
            SELECT 1 FROM sys.columns
            WHERE object_id = OBJECT_ID(N'dbo.Staff_assignment')
              AND name = N'shift_template_id'
       )
    BEGIN
        ALTER TABLE [dbo].[Staff_assignment]
            ADD [shift_template_id] [int] NULL;
    END;

    IF OBJECT_ID(N'dbo.Staff_assignment', N'U') IS NOT NULL
       AND NOT EXISTS (
            SELECT 1 FROM sys.foreign_keys
            WHERE name = N'FK_StaffAssignment_ShiftTemplate'
       )
    BEGIN
        ALTER TABLE [dbo].[Staff_assignment]
            ADD CONSTRAINT [FK_StaffAssignment_ShiftTemplate]
            FOREIGN KEY ([shift_template_id])
            REFERENCES [dbo].[Shift_template] ([shift_template_id]);
    END;

    IF OBJECT_ID(N'dbo.Staff_assignment', N'U') IS NOT NULL
       AND NOT EXISTS (
            SELECT 1 FROM sys.indexes
            WHERE name = N'IX_StaffAssignment_template'
              AND object_id = OBJECT_ID(N'dbo.Staff_assignment')
       )
    BEGIN
        CREATE INDEX [IX_StaffAssignment_template]
            ON [dbo].[Staff_assignment]([shift_template_id], [start_at]);
    END;

    IF NOT EXISTS (SELECT 1 FROM [dbo].[Shift_template] WHERE [name] = N'Morning')
    BEGIN
        INSERT INTO [dbo].[Shift_template]
            ([name], [start_time], [end_time], [crosses_midnight], [sort_order], [is_active])
        VALUES (N'Morning', '06:00:00', '14:00:00', 0, 1, 1);
    END;

    IF NOT EXISTS (SELECT 1 FROM [dbo].[Shift_template] WHERE [name] = N'Afternoon')
    BEGIN
        INSERT INTO [dbo].[Shift_template]
            ([name], [start_time], [end_time], [crosses_midnight], [sort_order], [is_active])
        VALUES (N'Afternoon', '14:00:00', '22:00:00', 0, 2, 1);
    END;

    IF NOT EXISTS (SELECT 1 FROM [dbo].[Shift_template] WHERE [name] = N'Night')
    BEGIN
        INSERT INTO [dbo].[Shift_template]
            ([name], [start_time], [end_time], [crosses_midnight], [sort_order], [is_active])
        VALUES (N'Night', '22:00:00', '06:00:00', 1, 3, 1);
    END;

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    DECLARE @ErrMsg nvarchar(4000) = ERROR_MESSAGE();
    DECLARE @ErrSeverity int = ERROR_SEVERITY();
    RAISERROR(@ErrMsg, @ErrSeverity, 1);
END CATCH
GO
