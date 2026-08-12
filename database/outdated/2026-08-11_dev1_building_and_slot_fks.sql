USE [MainParkingDB];
GO

-- =====================================================================
-- Dev1 Migration Script: Building Entity & Slot Foreign Key Alignment
-- =====================================================================

-- 1. Create Building Table if not exists
IF NOT EXISTS (SELECT 1 FROM sys.tables WHERE name = 'Building')
BEGIN
    CREATE TABLE [dbo].[Building] (
        [building_id] INT IDENTITY(1,1) NOT NULL,
        [code] VARCHAR(50) NOT NULL,
        [name] NVARCHAR(255) NOT NULL,
        [address] NVARCHAR(500) NULL,
        [status] VARCHAR(20) NOT NULL CONSTRAINT [DF_Building_status] DEFAULT ('ACTIVE'),
        CONSTRAINT [PK_Building] PRIMARY KEY CLUSTERED ([building_id] ASC),
        CONSTRAINT [UQ_Building_Code] UNIQUE NONCLUSTERED ([code] ASC)
    ) ON [PRIMARY];
END
GO

-- 2. Add building_id FK to Floor table if not exists
IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Floor') AND name = 'building_id')
BEGIN
    ALTER TABLE [dbo].[Floor] ADD [building_id] INT NULL;
    ALTER TABLE [dbo].[Floor] ADD CONSTRAINT [FK_Floor_Building]
        FOREIGN KEY ([building_id]) REFERENCES [dbo].[Building]([building_id]);
END
GO

-- 3. Seed default Building record if empty
IF NOT EXISTS (SELECT 1 FROM [dbo].[Building] WHERE [code] = 'B01')
BEGIN
    INSERT INTO [dbo].[Building] ([code], [name], [address], [status])
    VALUES ('B01', N'Main Parking Building', N'123 Central Boulevard, District 1, HCMC', 'ACTIVE');
END
GO

-- 4. Assign default building_id to any existing floors without a building
DECLARE @DefaultBuildingId INT;
SELECT TOP 1 @DefaultBuildingId = [building_id] FROM [dbo].[Building] WHERE [code] = 'B01';

IF @DefaultBuildingId IS NOT NULL
BEGIN
    UPDATE [dbo].[Floor]
    SET [building_id] = @DefaultBuildingId
    WHERE [building_id] IS NULL;
END
GO

-- 5. Add vehicle_type_id and rate_plan_id to Parking_slot if not exists
IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Parking_slot') AND name = 'vehicle_type_id')
BEGIN
    ALTER TABLE [dbo].[Parking_slot] ADD [vehicle_type_id] INT NULL;
    ALTER TABLE [dbo].[Parking_slot] ADD CONSTRAINT [FK_Parking_slot_Vehicle_type]
        FOREIGN KEY ([vehicle_type_id]) REFERENCES [dbo].[Vehicle_type]([vehicle_type_id]);
END
GO

IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Parking_slot') AND name = 'rate_plan_id')
BEGIN
    ALTER TABLE [dbo].[Parking_slot] ADD [rate_plan_id] INT NULL;
    ALTER TABLE [dbo].[Parking_slot] ADD CONSTRAINT [FK_Parking_slot_Pricing_rules]
        FOREIGN KEY ([rate_plan_id]) REFERENCES [dbo].[Pricing_rules]([rule_id]);
END
GO

-- 6. Backfill existing slots: derive vehicle_type_id from area, and rate_plan_id from active pricing rules
UPDATE s
SET s.[vehicle_type_id] = a.[vehicle_type_id]
FROM [dbo].[Parking_slot] s
INNER JOIN [dbo].[Parking_area] a ON s.[area_id] = a.[area_id]
WHERE s.[vehicle_type_id] IS NULL AND a.[vehicle_type_id] IS NOT NULL;

UPDATE s
SET s.[rate_plan_id] = (
    SELECT TOP 1 r.[rule_id]
    FROM [dbo].[Pricing_rules] r
    WHERE r.[vehicle_type_id] = s.[vehicle_type_id] AND r.[is_active] = 1
    ORDER BY r.[rule_id] ASC
)
FROM [dbo].[Parking_slot] s
-- 7. Seed Hybrid / Multi-Vehicle vehicle type if not present
IF NOT EXISTS (SELECT 1 FROM [dbo].[Vehicle_type] WHERE [type_name] LIKE '%Hybrid%' OR [type_name] LIKE '%Multi-Vehicle%')
BEGIN
    INSERT INTO [dbo].[Vehicle_type] ([type_name], [price_per_hour], [price_per_day], [description])
    VALUES (N'Hybrid / Multi-Vehicle', 0.0, 0.0, N'Mixed vehicle zone supporting multiple vehicle classifications');
END
GO
