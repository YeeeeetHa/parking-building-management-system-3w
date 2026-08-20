USE [MainParkingDB]
GO

-- =====================================================================
-- Migration: Staff shift assignment (roster by building / time window)
-- Date: 2026-08-21
-- ---------------------------------------------------------------------
-- Adds dbo.Staff_assignment for manager-driven shift scheduling.
-- Idempotent: safe to re-run if the table already exists.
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

    IF OBJECT_ID(N'dbo.Staff_assignment', N'U') IS NULL
    BEGIN
        CREATE TABLE [dbo].[Staff_assignment](
            [assignment_id]         [int] IDENTITY(1,1) NOT NULL,
            [staff_id]              [int] NOT NULL,
            [assigned_by_staff_id]  [int] NOT NULL,
            [building_id]           [int] NOT NULL,
            [floor_id]              [int] NULL,
            [area_id]               [int] NULL,
            [duty_type]             [varchar](20) NOT NULL
                CONSTRAINT [DF_StaffAssignment_duty_type] DEFAULT ('BOTH'),
            [start_at]              [datetime] NOT NULL,
            [end_at]                [datetime] NOT NULL,
            [status]                [varchar](20) NOT NULL
                CONSTRAINT [DF_StaffAssignment_status] DEFAULT ('SCHEDULED'),
            [note]                  [nvarchar](500) NULL,
            [created_at]            [datetime] NOT NULL
                CONSTRAINT [DF_StaffAssignment_created_at] DEFAULT (GETDATE()),
            [updated_at]            [datetime] NOT NULL
                CONSTRAINT [DF_StaffAssignment_updated_at] DEFAULT (GETDATE()),
            CONSTRAINT [PK_Staff_assignment] PRIMARY KEY CLUSTERED ([assignment_id] ASC),
            CONSTRAINT [CK_StaffAssignment_time_range] CHECK ([end_at] > [start_at]),
            CONSTRAINT [CK_StaffAssignment_duty_type] CHECK ([duty_type] IN ('ENTRY', 'EXIT', 'BOTH')),
            CONSTRAINT [CK_StaffAssignment_status] CHECK ([status] IN ('SCHEDULED', 'ACTIVE', 'COMPLETED', 'CANCELLED')),
            CONSTRAINT [FK_StaffAssignment_Staff] FOREIGN KEY([staff_id])
                REFERENCES [dbo].[Staff] ([staff_id]),
            CONSTRAINT [FK_StaffAssignment_AssignedBy] FOREIGN KEY([assigned_by_staff_id])
                REFERENCES [dbo].[Staff] ([staff_id]),
            CONSTRAINT [FK_StaffAssignment_Building] FOREIGN KEY([building_id])
                REFERENCES [dbo].[Building] ([building_id]),
            CONSTRAINT [FK_StaffAssignment_Floor] FOREIGN KEY([floor_id])
                REFERENCES [dbo].[Floor] ([floor_id]),
            CONSTRAINT [FK_StaffAssignment_Area] FOREIGN KEY([area_id])
                REFERENCES [dbo].[Parking_area] ([area_id])
        ) ON [PRIMARY];

        CREATE INDEX [IX_StaffAssignment_staff_time]
            ON [dbo].[Staff_assignment]([staff_id], [start_at], [end_at]);
        CREATE INDEX [IX_StaffAssignment_building_start]
            ON [dbo].[Staff_assignment]([building_id], [start_at]);
        CREATE INDEX [IX_StaffAssignment_status_start]
            ON [dbo].[Staff_assignment]([status], [start_at]);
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
