USE [MainParkingDB]
GO

SET NOCOUNT ON;
SET XACT_ABORT ON;
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
SET ANSI_PADDING ON;
SET ANSI_WARNINGS ON;
SET ARITHABORT ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET NUMERIC_ROUNDABORT OFF;
GO

-- =====================================================================
-- 2026-08-23 — Simplify Pricing_rules; remove pricing columns from
-- Vehicle_type.
--
-- Decision: Pricing_rules is the SINGLE source of truth for parking
-- fees, reduced to first-hour / next-hour / max-daily only. The
-- time-window (start_time / end_time) and day-type (day_type) tariff
-- model is retired: one active rule per vehicle type applies uniformly
-- at any time of day, any day of the week.
--
-- Vehicle_type loses its redundant price_per_hour / price_per_day
-- mirrors and becomes a pure classification/identity table.
--
-- Kept intentionally:
--   - Fee logic (rounding, min fee, daily cap, overstay, grace)
--   - Revision chain (revision_no / replaces_rule_id)
--   - Payment immutable snapshots (snapshot_* columns, pricing_rule_id)
--   - Parking_slot.rate_plan_id FK
--
-- Idempotent: safe to re-run.
-- =====================================================================

BEGIN TRY
    BEGIN TRANSACTION;

    -- ── Guard: both tables must exist before we reshape them ─────────
    IF OBJECT_ID(N'dbo.Pricing_rules', N'U') IS NULL
        THROW 50001, 'dbo.Pricing_rules must exist before applying the pricing simplification migration.', 1;
    IF OBJECT_ID(N'dbo.Vehicle_type', N'U') IS NULL
        THROW 50002, 'dbo.Vehicle_type must exist before applying the pricing simplification migration.', 1;

    -- ── 1. Pricing_rules: collapse time-window / day-type rules ──────
    -- Before dropping the columns, deactivate every rule that is NOT the
    -- canonical rule for its vehicle type so exactly ONE active rule
    -- remains per vehicle type.
    --
    -- Canonical rule = the active rule whose first_hour_price mirrors the
    -- Vehicle_type.price_per_hour value (the rate displayed everywhere in
    -- the old model, e.g. Motorbike 4,000). This preserves the intended
    -- daytime tariff when the time-window/day-type columns disappear.
    UPDATE pr
    SET pr.is_active = 0
    FROM dbo.Pricing_rules pr
    INNER JOIN dbo.Vehicle_type vt ON vt.vehicle_type_id = pr.vehicle_type_id
    WHERE pr.is_active = 1
      AND vt.price_per_hour IS NOT NULL
      AND pr.first_hour_price <> vt.price_per_hour
      AND EXISTS (
          SELECT 1
          FROM dbo.Pricing_rules mirror
          WHERE mirror.vehicle_type_id = pr.vehicle_type_id
            AND mirror.is_active = 1
            AND mirror.first_hour_price = vt.price_per_hour
      );

    -- Safety net: for any vehicle type where no active rule mirrors the
    -- Vehicle_type price (custom data), keep only the highest-rule_id
    -- active row as the billing rule.
    UPDATE pr
    SET pr.is_active = 0
    FROM dbo.Pricing_rules pr
    WHERE pr.is_active = 1
      AND EXISTS (
          SELECT 1
          FROM dbo.Pricing_rules peer
          WHERE peer.vehicle_type_id = pr.vehicle_type_id
            AND peer.is_active = 1
            AND peer.rule_id > pr.rule_id
      );

    -- ── 2. Drop time-window and day-type columns from Pricing_rules ──
    IF EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Pricing_rules') AND name = 'start_time')
        ALTER TABLE dbo.Pricing_rules DROP COLUMN start_time;
    IF EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Pricing_rules') AND name = 'end_time')
        ALTER TABLE dbo.Pricing_rules DROP COLUMN end_time;
    IF EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Pricing_rules') AND name = 'day_type')
        ALTER TABLE dbo.Pricing_rules DROP COLUMN day_type;

    -- ── 3. Drop redundant pricing columns from Vehicle_type ──────────
    -- No backfill needed: Pricing_rules already holds the authoritative
    -- prices; the dropped values were mirrors of it.
    IF EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Vehicle_type') AND name = 'price_per_hour')
        ALTER TABLE dbo.Vehicle_type DROP COLUMN price_per_hour;
    IF EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Vehicle_type') AND name = 'price_per_day')
        ALTER TABLE dbo.Vehicle_type DROP COLUMN price_per_day;

    -- ── 4. Re-point slots whose rate_plan_id references a rule that is
    --       no longer active (weekend/overnight rows) to the surviving
    --       active rule of the same vehicle type.
    UPDATE s
    SET s.rate_plan_id = (
        SELECT TOP 1 winner.rule_id
        FROM dbo.Pricing_rules winner
        WHERE winner.vehicle_type_id = s.vehicle_type_id
          AND winner.is_active = 1
        ORDER BY winner.rule_id DESC
    )
    FROM dbo.Parking_slot s
    WHERE s.rate_plan_id IS NOT NULL
      AND s.vehicle_type_id IS NOT NULL
      AND NOT EXISTS (
          SELECT 1 FROM dbo.Pricing_rules active
          WHERE active.rule_id = s.rate_plan_id AND active.is_active = 1
      );

    COMMIT TRANSACTION;
    PRINT 'Pricing simplification migration applied: Pricing_rules is now first-hour/next-hour/max-daily only; Vehicle_type price columns removed.';
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0
        ROLLBACK TRANSACTION;
    THROW;
END CATCH
GO
