/*
 * Damage incident merge migration (2026-08-18)
 * ---------------------------------------------------------------
 * 1. Adds classification columns (damage_type, source_type, source_id)
 * 2. Makes booking_id nullable so infrastructure/feedback incidents exist
 * 3. Collapses the legacy state machine into a 2-state lifecycle
 *    (submitted/approved -> open, charged/rejected -> resolved)
 * 4. Enforces the new states with a CHECK constraint
 * 5. Adds a queue-filtering index
 *
 * Idempotent — safe to run multiple times.
 */

/* ── 1. Classification columns ─────────────────────────────── */
IF COL_LENGTH('dbo.Damage_incident', 'damage_type') IS NULL
BEGIN
    ALTER TABLE dbo.Damage_incident ADD damage_type VARCHAR(20) NOT NULL
        CONSTRAINT DF_DamageIncident_damage_type DEFAULT ('vehicle');
END
GO

IF COL_LENGTH('dbo.Damage_incident', 'source_type') IS NULL
BEGIN
    ALTER TABLE dbo.Damage_incident ADD source_type VARCHAR(20) NULL;
END
GO

IF COL_LENGTH('dbo.Damage_incident', 'source_id') IS NULL
BEGIN
    ALTER TABLE dbo.Damage_incident ADD source_id INT NULL;
END
GO

/* ── 2. Allow infrastructure/feedback incidents (no booking) ── */
IF EXISTS (
    SELECT 1 FROM sys.columns
    WHERE object_id = OBJECT_ID('dbo.Damage_incident')
      AND name = 'booking_id' AND is_nullable = 0
)
BEGIN
    ALTER TABLE dbo.Damage_incident ALTER COLUMN booking_id INT NULL;
END
GO

/* ── 3. Migrate legacy status values ───────────────────────── */
UPDATE dbo.Damage_incident SET status = 'open'     WHERE LOWER(status) IN ('submitted', 'approved');
UPDATE dbo.Damage_incident SET status = 'resolved' WHERE LOWER(status) IN ('charged', 'rejected');
GO

/* ── 4. Backfill classification columns ────────────────────── */
UPDATE dbo.Damage_incident SET damage_type = 'vehicle' WHERE damage_type IS NULL;
UPDATE dbo.Damage_incident SET source_type = 'manual'  WHERE source_type IS NULL;
GO

/* ── 5. Replace the status default with 'open' ─────────────── */
IF OBJECT_ID('dbo.DF_DamageIncident_status', 'D') IS NOT NULL
BEGIN
    ALTER TABLE dbo.Damage_incident DROP CONSTRAINT DF_DamageIncident_status;
END
GO

ALTER TABLE dbo.Damage_incident ADD CONSTRAINT DF_DamageIncident_status
    DEFAULT ('open') FOR status;
GO

/* ── 6. Enforce the 2-state lifecycle ──────────────────────── */
IF NOT EXISTS (
    SELECT 1 FROM sys.check_constraints
    WHERE name = 'CK_DamageIncident_status'
      AND parent_object_id = OBJECT_ID('dbo.Damage_incident')
)
BEGIN
    ALTER TABLE dbo.Damage_incident WITH CHECK ADD CONSTRAINT CK_DamageIncident_status
        CHECK (status IN ('open', 'resolved'));
END
GO

/* ── 7. Queue-filtering index ──────────────────────────────── */
IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = 'IX_DamageIncident_damageType'
      AND object_id = OBJECT_ID('dbo.Damage_incident')
)
BEGIN
    CREATE INDEX IX_DamageIncident_damageType
        ON dbo.Damage_incident(damage_type, status, created_at DESC);
END
GO
