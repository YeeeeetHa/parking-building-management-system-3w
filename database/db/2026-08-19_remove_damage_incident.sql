-- =====================================================================
-- 2026-08-19: Remove Damage Incident Feature
-- ---------------------------------------------------------------------
-- Drops the Payment linkage to Damage_incident, then the table itself.
-- Idempotent: safe to run repeatedly.
-- =====================================================================

-- 1. Drop the Payment -> Damage_incident FK and column
IF EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_Payment_DamageIncident'
           AND parent_object_id = OBJECT_ID('dbo.Payment'))
    ALTER TABLE dbo.Payment DROP CONSTRAINT FK_Payment_DamageIncident;
GO

IF COL_LENGTH('dbo.Payment', 'damage_incident_id') IS NOT NULL
    ALTER TABLE dbo.Payment DROP COLUMN damage_incident_id;
GO

-- 2. Drop the table (its CHECK constraint and indexes are dropped with it)
IF OBJECT_ID('dbo.Damage_incident', 'U') IS NOT NULL
    DROP TABLE dbo.Damage_incident;
GO
