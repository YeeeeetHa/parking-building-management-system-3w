-- 2026-08-03_add_floor_area_slot_feedback.sql
-- Add Floor table, link Parking_area to Floor, add is_active flags and unique codes,
-- add booking.created_by_staff_id, and extend Feedback table.
-- WARNING: Run backups before applying to non-development databases.

BEGIN TRANSACTION;

-- Create Floor table
IF NOT EXISTS (SELECT * FROM sys.objects WHERE object_id = OBJECT_ID(N'dbo.Floor') AND type in (N'U'))
BEGIN
CREATE TABLE dbo.Floor (
    floor_id INT IDENTITY PRIMARY KEY,
    floor_code NVARCHAR(100) NOT NULL,
    name        NVARCHAR(255) NULL,
    description NVARCHAR(1000) NULL,
    is_active   BIT NOT NULL DEFAULT 1
);
CREATE UNIQUE INDEX UQ_Floor_floor_code ON dbo.Floor(floor_code);
END;

-- Add columns to Parking_area
IF COL_LENGTH('dbo.Parking_area', 'floor_id') IS NULL
BEGIN
    ALTER TABLE dbo.Parking_area ADD
        floor_id INT NULL,
        area_code NVARCHAR(100) NULL,
        is_active BIT NOT NULL DEFAULT 1;
    ALTER TABLE dbo.Parking_area ADD CONSTRAINT FK_ParkingArea_Floor FOREIGN KEY (floor_id) REFERENCES dbo.Floor(floor_id);
    CREATE INDEX IX_Parking_area_area_code ON dbo.Parking_area(area_code);
END;

-- Add columns to Parking_slot
IF COL_LENGTH('dbo.Parking_slot', 'slot_code') IS NULL
BEGIN
    ALTER TABLE dbo.Parking_slot ADD
        slot_code NVARCHAR(100) NULL,
        is_active BIT NOT NULL DEFAULT 1;
    CREATE INDEX IX_Parking_slot_slot_code ON dbo.Parking_slot(slot_code);
END;

-- Normalization helper: set default area_code/slot_code for existing rows if null
UPDATE dbo.Parking_area SET area_code = 'AREA_' + CAST(area_id AS VARCHAR(20)) WHERE area_code IS NULL;
UPDATE dbo.Parking_slot SET slot_code = 'SLOT_' + CAST(slot_id AS VARCHAR(20)) WHERE slot_code IS NULL;

-- Create unique scoped indexes
IF NOT EXISTS (SELECT * FROM sys.indexes WHERE name = 'UQ_Area_floor_code' AND object_id = OBJECT_ID('dbo.Parking_area'))
BEGIN
    CREATE UNIQUE INDEX UQ_Area_floor_code ON dbo.Parking_area (floor_id, area_code);
END;

IF NOT EXISTS (SELECT * FROM sys.indexes WHERE name = 'UQ_Slot_area_slot_code' AND object_id = OBJECT_ID('dbo.Parking_slot'))
BEGIN
    CREATE UNIQUE INDEX UQ_Slot_area_slot_code ON dbo.Parking_slot (area_id, slot_code);
END;

-- Stored procedure to safely disable a parking slot (blocks if OCCUPIED)
IF OBJECT_ID('dbo.sp_disable_parking_slot', 'P') IS NULL
BEGIN
    EXEC('CREATE PROCEDURE dbo.sp_disable_parking_slot @slot_id INT AS BEGIN SET NOCOUNT ON; IF EXISTS (SELECT 1 FROM dbo.Parking_slot WHERE slot_id = @slot_id AND status = ''OCCUPIED'') BEGIN RAISERROR (''Cannot disable an occupied slot'', 16, 1); RETURN; END; UPDATE dbo.Parking_slot SET is_active = 0 WHERE slot_id = @slot_id; END');
END;

-- Add created_by_staff_id to Booking
IF COL_LENGTH('dbo.Booking', 'created_by_staff_id') IS NULL
BEGIN
    ALTER TABLE dbo.Booking ADD created_by_staff_id INT NULL;
    ALTER TABLE dbo.Booking ADD CONSTRAINT FK_Booking_Staff_created_by FOREIGN KEY (created_by_staff_id) REFERENCES dbo.Staff(staff_id);
END;

-- Feedback enhancements
IF COL_LENGTH('dbo.Feedback', 'severity') IS NULL
BEGIN
    ALTER TABLE dbo.Feedback ADD
        severity NVARCHAR(20) NULL,
        handled_by_staff_id INT NULL,
        resolved_at DATETIME2 NULL,
        updated_at DATETIME2 NULL;
    ALTER TABLE dbo.Feedback ADD CONSTRAINT FK_Feedback_HandledBy_Staff FOREIGN KEY (handled_by_staff_id) REFERENCES dbo.Staff(staff_id);
    CREATE INDEX IX_Feedback_severity ON dbo.Feedback(severity);
    CREATE INDEX IX_Feedback_handled_by ON dbo.Feedback(handled_by_staff_id);
END;

COMMIT TRANSACTION;

-- DOWN rollback is intentionally omitted. Use backups and manual rollback steps if necessary.
