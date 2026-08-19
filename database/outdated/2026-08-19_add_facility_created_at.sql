USE [MainParkingDB]
GO

-- =====================================================================
-- Migration: Add created_at timestamp columns to Facility Management tables
-- Date: 2026-08-19
-- =====================================================================

-- 1. Building created_at
IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Building') AND name = 'created_at')
BEGIN
    ALTER TABLE [dbo].[Building] ADD [created_at] [datetime] NOT NULL CONSTRAINT [DF_Building_created_at] DEFAULT (getdate());
END
GO

-- 2. Floor created_at
IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Floor') AND name = 'created_at')
BEGIN
    ALTER TABLE [dbo].[Floor] ADD [created_at] [datetime] NOT NULL CONSTRAINT [DF_Floor_created_at] DEFAULT (getdate());
END
GO

-- 3. Parking_area created_at
IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Parking_area') AND name = 'created_at')
BEGIN
    ALTER TABLE [dbo].[Parking_area] ADD [created_at] [datetime] NOT NULL CONSTRAINT [DF_Parking_area_created_at] DEFAULT (getdate());
END
GO

-- 4. Parking_slot created_at
IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Parking_slot') AND name = 'created_at')
BEGIN
    ALTER TABLE [dbo].[Parking_slot] ADD [created_at] [datetime] NOT NULL CONSTRAINT [DF_Parking_slot_created_at] DEFAULT (getdate());
END
GO

-- 5. Vehicle_type created_at
IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Vehicle_type') AND name = 'created_at')
BEGIN
    ALTER TABLE [dbo].[Vehicle_type] ADD [created_at] [datetime] NOT NULL CONSTRAINT [DF_VehicleType_created_at] DEFAULT (getdate());
END
GO
