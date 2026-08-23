# Plan — Simplify `Pricing_rules` and Remove Pricing Columns from `Vehicle_type`

> **Status:** Draft for implementation
> **Date:** 2026-08-23
> **Scope:** Database, Backend (Java), Frontend (React/Vite `SmartParking`)
> **Goal:** Keep `Pricing_rules` as the **single source of truth** for parking fees, simplified to **first-hour / next-hour / max-daily** prices only. Remove the time-window (`start_time`/`end_time`) and day-type (`day_type`) concepts. Delete the redundant pricing columns (`price_per_hour`, `price_per_day`) from `Vehicle_type`. **Keep** the fee-calculation *logic* (overstay fees, grace window, billing rounding, minimum fee, daily cap, immutable payment snapshots, revision chain).

---

## 1. Context

Today the system has **two** places that store prices:

| Table | Columns | Current role |
|---|---|---|
| `Vehicle_type` | `price_per_hour`, `price_per_day` | Redundant display mirror + one legacy walk-in estimate (`StaffBookingController`) |
| `Pricing_rules` | `first_hour_price`, `next_hour_price`, `max_daily_price`, `day_type`, `start_time`, `end_time`, `effective_from/to`, `revision_no` | **Authoritative billing source** (quotes, booking pre-auth, checkout) |

All real fee computation flows through `PricingrulesJpaController.calculateFee(...)`, which looks up an applicable row in `Pricing_rules`, builds an immutable `FeeCalculator.Snapshot`, and stores that snapshot on `Payment` so later tariff edits never change historical tickets.

The decision: **keep `Pricing_rules` as the single source of truth, but drop the time-window and day-type model.** A vehicle type will have **one active rule** (first-hour, next-hour, max-daily) applied uniformly at any time of day, any day of the week. `Vehicle_type` loses its redundant price columns and becomes a pure classification/identity table. The rich fee *logic* (rounding, daily cap, min fee, overstay, immutable snapshots, revision chain) is preserved.

---

## 2. Current Architecture (As-Is)

### 2.1 Database
- `Vehicle_type` — `vehicle_type_id`, `type_name`, `price_per_hour decimal(10,2)`, `price_per_day decimal(10,2)`, `description`, `is_active`, `created_at`.
- `Pricing_rules` — `rule_id`, `vehicle_type_id` (FK), `start_time`, `end_time`, `day_type` (`Weekday`/`Weekend`/`All`), `first_hour_price`, `next_hour_price`, `max_daily_price`, `is_active`, `effective_from`, `effective_to`, `revision_no`, `replaces_rule_id`, `created_at`.
- `Parking_slot.rate_plan_id` — nullable FK → `Pricing_rules.rule_id` (`FK_Parking_slot_Pricing_rules`, added by `database/outdated/2026-08-11_dev1_building_and_slot_fks.sql`).
- `Payment` — snapshot columns `pricing_rule_id` (FK → `Pricing_rules.rule_id`, `FK_Payment_PricingRule`), `rate_revision`, `snapshot_first_hour_price`, `snapshot_next_hour_price`, `snapshot_max_daily_price`, `snapshot_rounding_minutes`, `price_snapshot_at`, plus breakdown `base_fee`, `extra_hours_fee`, `peak_surcharge`, `overdue_fee`, `billed_hours`.

### 2.2 Backend (Java)
- **Fee engine:** `src/java/dao/PricingrulesJpaController.java`
  - `calculateFee(vehicleTypeId, entry, exit, targetTime, configDao)` — the only entry point used by quotes/booking/checkout.
  - `findApplicableRule(...)` / `findBaselineRule(...)` — query `Pricing_rules` (`SQLCommands.PRICING_RULE_APPLICABLE`) by vehicle type + active + effective date + day type + time window (narrowest window wins → peak/off-peak surcharge/discount).
  - `fallbackPrice(vehicleTypeId)` — hardcoded `4000/6000/7000/10000` when no rule exists (does **not** read `Vehicle_type`).
  - `FeeBreakdown` inner class — the result/snapshot payload consumed everywhere.
- **Pure math:** `src/java/utils/FeeCalculator.java` — rounding to `BILLING_ROUNDING_MINUTES`, `firstHourPrice`/`nextHourPrice`/`maxDailyPrice` per-day cap, `MIN_PARKING_FEE` floor, overdue fee, discount, peak surcharge. **Database-free, keep as-is.**
- **Callers of `calculateFee`:**
  - `src/java/controller/payment/PaymentSupport.java` (`calculateQuote`, `calculateAmount`) → used by `PaymentQuoteController` (public quote) and booking.
  - `src/java/dao/TicketJpaController.java` — booking-time snapshot (`ensurePayment`), checkout re-pricing (`calculateCheckoutFee`, `applyCheckoutPayment`) from the stored snapshot.
- **Admin / public endpoints:**
  - `src/java/controller/PricingRuleController.java` — `GET/POST /api/v1/admin/pricing-rules` (list + `reviseRuleAndVehicleInfo` revision logic).
  - `src/java/controller/PricingRulePublicController.java` — `GET /api/v1/pricing-rules/public` (homepage, groups active rules per vehicle type).
  - `src/java/controller/VehicleTypeAPIController.java` — `GET /api/v1/vehicle-types` (already returns `pricePerHour`/`pricePerDay` from `Vehicle_type`).
  - `src/java/controller/FacilityManagementController.java` — vehicle-type CRUD **creates/syncs 3 `Pricing_rules` rows per type**; slot create/bulk/zone change-type assigns `rate_plan_id`; list vehicle types `LEFT JOIN`s `Pricing_rules`.
- **Entities / wiring:**
  - `src/java/dto/Pricingrules.java` (`@Table(name = "Pricing_rules")`), registered in `src/conf/persistence.xml` and `web/WEB-INF/classes/META-INF/persistence.xml`.
  - `src/java/dto/Vehicletype.java` (`@Table(name = "Vehicle_type")`), `pricingrulesList` back-ref.
  - `src/java/dto/Parkingslot.java` — `ratePlanId` `@ManyToOne` → `Pricingrules`.
  - `src/java/dto/Payment.java` — `pricingRuleId`, `rateRevision`, snapshot columns.
  - `src/java/dao/ParkingslotJpaController.java` — `editNative` writes `rate_plan_id`.
  - `src/java/constants/SQLCommands.java` — `PRICING_RULE_LIST`, `PRICING_RULE_LIST_ACTIVE`, `PRICING_RULE_APPLICABLE`.
  - `src/java/utils/AIChatboxContent.java`, `GeminiChatAssistant.java` — assistant knowledge base built from `Pricing_rules`.
  - `src/java/utils/JpaFactory.java` — `getPricingrulesController()`.
- **Tests:** `src/java/test/PricingRuleDaoTest.java`, `src/java/test/RatePlanSnapshotTest.java`.

### 2.3 Frontend (React)
- `SmartParking/src/hooks/usePricingRules.ts` → `/api/v1/pricing-rules/public` (HomePage pricing tiers).
- `SmartParking/src/hooks/useVehicleTypes.ts` → `/api/v1/vehicle-types` (CustomerEntryPage rates, QrScanner, booking).
- `SmartParking/src/types/slot.ts` — `VehicleType`, `PricingRule`, `VehicleTypeWithRules`.
- `SmartParking/src/pages/public/HomePage.tsx` — pricing cards render per-rule day-type/time-window breakdown.
- `SmartParking/src/pages/admin/SystemConfigPage.tsx` — "Pricing Rules Management" block (edit `dayType`/`firstHourPrice`/`nextHourPrice`/`maxDailyPrice` per rule via `/api/v1/admin/pricing-rules`).
- `SmartParking/src/pages/admin/facility/VehicleTypeTab.tsx` — vehicle type & pricing form (`firstHourPrice`/`nextHourPrice`/`maxDailyPrice` **and** `pricePerHour`/`pricePerDay`).
- `SmartParking/src/pages/admin/facility/types.ts` — `ratePlanId` on slot types.
- `SmartParking/src/pages/customer/CustomerEntryPage.tsx` — shows `pricePerHour` (already from `Vehicle_type`).
- `SmartParking/src/hooks/useAuth.ts` — `pricing_rules: ['admin','manager']` permission entry.
- `SmartParking/src/pages/public/TermsOfServicePage.tsx` — prose mentioning "pricing rules".

---

## 3. Target Architecture (To-Be)

```
Booking / Quote / Checkout
   └─> PricingrulesJpaController.calculateFee(vehicleTypeId, ...)
          └─> Pricing_rules.first_hour_price  → snapshot.firstHourPrice
          └─> Pricing_rules.next_hour_price   → snapshot.nextHourPrice
          └─> Pricing_rules.max_daily_price   → snapshot.maxDailyPrice
          └─> FeeCalculator.calculate(...)    ← KEPT (rounding, min fee, overdue, daily cap)
          └─> snapshot stored on Payment      ← KEPT (immutable history)
```

### 3.1 Simplified `Pricing_rules` model

| Column | Status | Notes |
|---|---|---|
| `rule_id` | KEEP | PK |
| `vehicle_type_id` | KEEP | FK → `Vehicle_type` (one active rule per vehicle type) |
| `first_hour_price` | KEEP | authoritative first-hour price |
| `next_hour_price` | KEEP | authoritative subsequent-hour price |
| `max_daily_price` | KEEP | daily cap |
| `is_active` | KEEP | rule on/off |
| `effective_from` / `effective_to` | KEEP | date-range validity (supports revision history) |
| `revision_no` / `replaces_rule_id` | KEEP | revision chain → keeps `Payment` snapshots immutable |
| `created_at` | KEEP | audit |
| `start_time` / `end_time` | **DROP** | time windows no longer supported |
| `day_type` (`Weekday`/`Weekend`/`All`) | **DROP** | day-type tariffs no longer supported |

### 3.2 Simplified `Vehicle_type` model

| Column | Status |
|---|---|
| `vehicle_type_id`, `type_name`, `description`, `is_active`, `created_at` | KEEP (classification only) |
| `price_per_hour`, `price_per_day` | **DROP** — pricing lives only in `Pricing_rules` |

### 3.3 Intentional behavior changes (call these out in release notes)
1. **No time-window tariffs** — pricing no longer varies by hour of day.
2. **No day-type tariffs** — same price on weekdays and weekends; the single active rule applies at all times.
3. **No peak/off-peak surcharge/discount** — the baseline-rule comparison is removed (`peakSurcharge`/`discount` stay `0`).
4. **Revision chain retained** — editing a price creates a new revision (old rule deactivated); **paid/confirmed tickets keep their stored `Payment` snapshot** (immutability preserved).
5. **`Parking_slot.rate_plan_id` and `Payment.pricing_rule_id` FKs are kept** — they continue to reference `Pricing_rules`.

### 3.4 Logic that is KEPT (must not regress)
- `FeeCalculator` engine: billing rounding, per-day cap, base + extra-hour fee, `MIN_PARKING_FEE` floor.
- Overstay fee: `OVERDUE_FEE_PER_HOUR` × overdue hours after `GRACE_PERIOD_MINUTES` (computed in `calculateFee`).
- `MAX_OVERDUE_DAYS` / abandoned-vehicle logic — **KEPT (do NOT remove).** It is a live config consumed by:
  - `src/java/controller/SystemConfigController.java` — range validation (`1–365` days),
  - `SmartParking/src/pages/admin/SystemConfigPage.tsx` — admin config UI entry,
  - `src/java/utils/AIChatboxContent.java` — AI assistant knowledge base.
  This plan does **not** delete it or change its behavior.
- Booking-time snapshot stored on `Payment`; checkout re-prices from that snapshot (`calculateFeeFromSnapshotWithRateMetadata`).
- `FeeBreakdown` JSON shape consumed by payment/ticket controllers (unchanged).

---

## 4. Implementation Phases

### Phase 1 — Database migration
Create **`database/outdated/2026-08-23_pricing_rules_simplify.sql`** (idempotent, follows existing migration conventions):

1. **Drop time-window and day-type columns from `Pricing_rules`** (values become uniform; the highest-revision active rule per vehicle type is the billing rule):
   ```sql
   IF EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Pricing_rules') AND name = 'start_time')
       ALTER TABLE dbo.Pricing_rules DROP COLUMN start_time;
   IF EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Pricing_rules') AND name = 'end_time')
       ALTER TABLE dbo.Pricing_rules DROP COLUMN end_time;
   IF EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Pricing_rules') AND name = 'day_type')
       ALTER TABLE dbo.Pricing_rules DROP COLUMN day_type;
   ```
2. **Drop redundant pricing columns from `Vehicle_type`**:
   ```sql
   IF EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Vehicle_type') AND name = 'price_per_hour')
       ALTER TABLE dbo.Vehicle_type DROP COLUMN price_per_hour;
   IF EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Vehicle_type') AND name = 'price_per_day')
       ALTER TABLE dbo.Vehicle_type DROP COLUMN price_per_day;
   ```
   > No backfill is needed: `Pricing_rules` already holds the authoritative prices (the dropped `Vehicle_type` values were mirrors of it).
3. Update **`database/db/MainParkingDB.sql`** (master schema): remove the three `Pricing_rules` columns (`start_time`, `end_time`, `day_type`) and the two `Vehicle_type` price columns (`price_per_hour`, `price_per_day`) from the DDL.
4. Update **`database/db/MainParkingDB_SeedData.sql`**: stop inserting time-window/day-type rules; seed **one active rule per vehicle type** (`first_hour_price`/`next_hour_price`/`max_daily_price`); remove `price_per_hour`/`price_per_day` from `Vehicle_type` seeding.
5. Leave historical files (`2026-08-11_dev1_building_and_slot_fks.sql`, `2026-08-13_rate_payment_monthly_pass.sql`, etc.) untouched — they describe the past.

### Phase 2 — Backend (Java)

**2A. Fee engine simplification (`PricingrulesJpaController.java`)**
- Keep the public API (`calculateFee`, `calculateFeeFromSnapshot`, `calculateFeeFromSnapshotWithRateMetadata`, `FeeBreakdown`) so **all callers are untouched**.
- Simplify `findApplicableRule(vehicleTypeId, when)`: drop the `day_type` computation and time-window matching; select the **active rule for the vehicle type valid on the entry date** (latest/highest `rule_id` wins). Remove `findBaselineRule`, `matchesTimeWindow`, `windowMinutes`.
- Remove the peak/off-peak baseline comparison block in `calculateFee` (surcharge/discount stay `0`); `ruleDayType` becomes `"All"` (or drop the field).
- Keep `OVERDUE_FEE_PER_HOUR`, `GRACE_PERIOD_MINUTES`, `MIN_PARKING_FEE`, `BILLING_ROUNDING_MINUTES` reads exactly as-is.
- Keep `fallbackPrice` as a safety net when no active rule exists.
- Keep the revision logic in `reviseRuleAndVehicleInfo` (drop the `dayType` parameter; still creates a new revision row and repoints `Parking_slot.rate_plan_id`).

**2B. Entities & wiring**
- `src/java/dto/Pricingrules.java` — remove `startTime`, `endTime`, `dayType` fields + their `@NamedQuery` entries; keep everything else.
- `src/java/dto/Vehicletype.java` — remove `pricePerHour`, `pricePerDay` fields, constructor args, and `findByPricePerHour`/`findByPricePerDay` named queries; keep the `pricingrulesList` back-ref (still valid).
- `src/java/constants/SQLCommands.java` — simplify `PRICING_RULE_APPLICABLE` (drop `day_type`/time-window conditions; keep `vehicleTypeId` + `is_active` + effective-date range). `PRICING_RULE_LIST` / `PRICING_RULE_LIST_ACTIVE` stay.
- `src/java/dto/Parkingslot.java` — **unchanged** (`ratePlanId` still maps to `Pricing_rules`).
- `src/java/dto/Payment.java` — **unchanged** (`pricing_rule_id`, snapshots still reference `Pricing_rules`).
- `src/java/utils/JpaFactory.java`, `src/conf/persistence.xml`, `web/WEB-INF/classes/META-INF/persistence.xml` — **unchanged** (`Pricingrules` entity stays registered).

**2C. Admin / public endpoints**
- `PricingRuleController.java` (`/api/v1/admin/pricing-rules`) — **keep**, but drop `dayType`/`startTime`/`endTime` from the JSON and the POST payload (keep `ruleId`, `vehicleTypeId`, `firstHourPrice`, `nextHourPrice`, `maxDailyPrice`, `isActive`, `description`).
- `PricingRulePublicController.java` (`/api/v1/pricing-rules/public`) — **keep**, but remove `dayType`/`startTime`/`endTime` from rule entries and remove the `vt.getPricePerHour()`/`vt.getPricePerDay()` reads (those columns no longer exist); the single active rule per type carries `firstHourPrice`/`nextHourPrice`/`maxDailyPrice`.
- `VehicleTypeAPIController.java` (`/api/v1/vehicle-types`) — remove `pricePerHour`/`pricePerDay` from the JSON (columns deleted); return identity fields only (`typeId`, `typeName`, `description`). Frontends that need rates must use `/api/v1/pricing-rules/public`.
- `FacilityManagementController.java`:
  - `createVehicleType` — create **one** `Pricing_rules` row per type (`firstHourPrice`/`nextHourPrice`/`maxDailyPrice`, `is_active`, effective dates, `revision_no = 1`); **no** 3 default rules, **no** time windows / day types; no `Vehicle_type` price columns.
  - `updateVehicleType` — sync the single active `Pricing_rules` row (first/next/max + is_active) via revision; drop the `Vehicle_type` price-column updates and the 3-rule fallback.
  - List vehicle types SQL — drop `vt.price_per_hour`/`vt.price_per_day` from the SELECT; keep the `LEFT JOIN dbo.Pricing_rules` for first/next/max.
  - `deleteVehicleType` — **keep** the "blocked by pricing-rule FK" check (still valid; `Pricing_rules` is kept).
  - Slot create / bulk create / zone change-type — **unchanged** (`rate_plan_id` still assigned from `Pricing_rules`).

**2D. Callers / checkout**
- `TicketJpaController.java` — no structural change (uses `calculateFee` + stored snapshot).
- `PaymentSupport.java` / `PaymentQuoteController.java` — unchanged (call `calculateFee`).
- `StaffBookingController.java` — **must change**: `vt.getPricePerHour()` no longer exists. Route the initial walk-in ticket amount through `PricingrulesJpaController.calculateFee(...)` (or the quote helper) so it matches checkout.

**2E. AI assistant**
- `AIChatboxContent.java` — keep building the `PRICING:` knowledge base from `PricingrulesJpaController.listActive()`, but stop printing day-type/time-window; print `firstHourPrice` / `nextHourPrice` / `maxDailyPrice` per vehicle type.
- `GeminiChatAssistant.java` — keyword routing unchanged.

### Phase 3 — Frontend (React)

1. `SmartParking/src/types/slot.ts` — `PricingRule`: remove `dayType`/`startTime`/`endTime`; `VehicleTypeWithRules`: remove `pricePerHour`/`pricePerDay` (keep `description` + `rules`); `VehicleType`: remove `pricePerHour`.
2. `SmartParking/src/hooks/usePricingRules.ts` — keep (still consumes `/api/v1/pricing-rules/public`; updated JSON shape).
3. `SmartParking/src/hooks/useVehicleTypes.ts` — remove the `pricePerHour` mapping; this hook now returns classification-only vehicle types (`typeId`/`typeName`).
4. `SmartParking/src/pages/public/HomePage.tsx` — simplify pricing cards: drop the `dayType` filtering (`weekdayRules`/`weekendRule`) and time-window labels; show the active rule's **1st hr / next hr / max per day** per vehicle type.
5. `SmartParking/src/pages/admin/SystemConfigPage.tsx` — keep "Pricing Rules Management"; remove the `dayType` (and start/end time if shown) editor; keep editing `firstHourPrice`/`nextHourPrice`/`maxDailyPrice` + `isActive` + `description` per rule.
6. `SmartParking/src/pages/admin/facility/VehicleTypeTab.tsx` — keep the three price fields (First/Next/Max Daily); **remove all `pricePerHour`/`pricePerDay` fallbacks**: table cells use `firstHourPrice`/`nextHourPrice`/`maxDailyPrice` directly; `handleToggleStatus` sends `firstHourPrice`/`nextHourPrice`/`maxDailyPrice`; form `defaultValue`s use only the rule fields.
7. `SmartParking/src/pages/admin/facility/types.ts` — `VehicleType`: remove `pricePerHour`/`pricePerDay`; keep `firstHourPrice`/`nextHourPrice`/`maxDailyPrice` and `ratePlanId`.
8. `SmartParking/src/pages/customer/CustomerEntryPage.tsx` — stop reading `pricePerHour` from `useVehicleTypes`; show rates from `usePricingRules` (e.g., first-hour price as the hourly rate and max-daily as the daily cap).
9. `SmartParking/src/hooks/useAuth.ts` — keep the `pricing_rules: ['admin','manager']` permission row.
10. `SmartParking/src/pages/public/TermsOfServicePage.tsx` — prose already references pricing rules; update to "first-hour, next-hour, and daily-cap pricing rules" wording if needed.

### Phase 4 — Docs cleanup (no code decommission)
- `Pricing_rules` is kept — no entity/controller/endpoint removal.
- Update docs that describe time-window / day-type tariffs or `Vehicle_type` pricing:
  - `docs/facility_management_logic.md`, `docs/facility_management_actions_audit.md`, `docs/final-document-contents.md`, `README.md` (table list), `docs/primary_diagrams/*` (ERD/conceptual/checkout sequence).
  - `docs/Dui/Plans/booking-availability-sessions-implementation.md` (pricing lookup description).
- Update `SmartParking.postman_collection.json` pricing endpoints (drop dayType/time-window fields).

### Phase 5 — Tests & verification
- Update `src/java/test/PricingRuleDaoTest.java` — build/expect rules without `dayType`/time windows; assert `calculateFee` picks the active rule by vehicle type + effective date.
- Update `src/java/test/RatePlanSnapshotTest.java` — snapshots unchanged (first/next/max + rounding); assert rounding/daily-cap/overdue behavior unchanged.
- Update `src/java/test/VehicleTypeDaoTest.java` — remove `pricePerHour`/`pricePerDay` assertions.
- Manual/API regression checklist:
  1. `GET /api/v1/payment/quote?vehicleType=1&arrival=...&departure=...` returns amount from `Pricing_rules.first_hour_price`/`next_hour_price`/`max_daily_price` (no day/time dependence — same amount on weekday vs weekend).
  2. Booking → payment row stores the rule snapshot; later rule edit (new revision) does **not** change the paid ticket at checkout.
  3. Checkout beyond `departure + GRACE_PERIOD_MINUTES` still adds `OVERDUE_FEE_PER_HOUR` (overstay preserved).
  4. Walk-in staff booking amount consistent with quote endpoint.
  5. Homepage and CustomerEntryPage show rule-based prices; admin edits prices in `VehicleTypeTab` and `SystemConfigPage` without day-type/time-window fields.
  6. `Payment` records remain queryable; `Parking_slot.rate_plan_id` still resolves; reports (revenue by vehicle type) unaffected.

---

## 5. File-by-File Change Matrix

### Database
| File | Change |
|---|---|
| `database/outdated/2026-08-23_pricing_rules_simplify.sql` | **New.** Drop `Pricing_rules.start_time`/`end_time`/`day_type`; drop `Vehicle_type.price_per_hour`/`price_per_day` |
| `database/db/MainParkingDB.sql` | Remove the 3 `Pricing_rules` columns + 2 `Vehicle_type` price columns from DDL |
| `database/db/MainParkingDB_SeedData.sql` | Seed one active rule per type (first/next/max); remove `Vehicle_type` price seeding |

### Backend
| File | Change |
|---|---|
| `src/java/dao/PricingrulesJpaController.java` | Remove time-window/day-type lookup + peak/off-peak; keep fee logic + revision chain |
| `src/java/dto/Pricingrules.java` | Remove `startTime`/`endTime`/`dayType` fields + named queries |
| `src/java/dto/Vehicletype.java` | Remove `pricePerHour`/`pricePerDay` fields + named queries |
| `src/java/constants/SQLCommands.java` | Simplify `PRICING_RULE_APPLICABLE` |
| `src/java/controller/PricingRuleController.java` | Drop `dayType`/time-window from payload/JSON |
| `src/java/controller/PricingRulePublicController.java` | Drop `dayType`/time-window + `Vehicle_type` price reads |
| `src/java/controller/VehicleTypeAPIController.java` | Remove `pricePerHour`/`pricePerDay` from JSON |
| `src/java/controller/FacilityManagementController.java` | Create/sync **one** rule per type; drop `Vehicle_type` price updates; keep `rate_plan_id` |
| `src/java/controller/StaffBookingController.java` | Route initial amount through `calculateFee` (remove `vt.getPricePerHour()`) |
| `src/java/utils/AIChatboxContent.java`, `GeminiChatAssistant.java` | Drop day-type/time-window from pricing text |
| `src/java/test/PricingRuleDaoTest.java`, `RatePlanSnapshotTest.java`, `VehicleTypeDaoTest.java` | Align with simplified rule model |

### Frontend
| File | Change |
|---|---|
| `SmartParking/src/types/slot.ts` | Remove `dayType`/`startTime`/`endTime` from `PricingRule`; remove `pricePerHour`/`pricePerDay` from vehicle-type types |
| `SmartParking/src/hooks/usePricingRules.ts` | Keep (consumes simplified public payload) |
| `SmartParking/src/hooks/useVehicleTypes.ts` | Remove `pricePerHour` mapping |
| `SmartParking/src/pages/public/HomePage.tsx` | Drop day-type/time-window breakdown from pricing cards |
| `SmartParking/src/pages/admin/SystemConfigPage.tsx` | Remove `dayType` editor from Pricing Rules Management |
| `SmartParking/src/pages/admin/facility/VehicleTypeTab.tsx` | Keep 3 price fields; remove `pricePerHour`/`pricePerDay` fallbacks |
| `SmartParking/src/pages/admin/facility/types.ts` | Remove `pricePerHour`/`pricePerDay`; keep `firstHourPrice`/`nextHourPrice`/`maxDailyPrice`/`ratePlanId` |
| `SmartParking/src/pages/customer/CustomerEntryPage.tsx` | Show rates from `usePricingRules` instead of `pricePerHour` |
| `SmartParking/src/pages/public/TermsOfServicePage.tsx` | Wording update (optional) |

### Configuration — NO CHANGES (do not remove)
| Item | Status |
|---|---|
| `MAX_OVERDUE_DAYS` config (seed + `2026-07-15_max_overdue_days_config.sql`) | **KEPT** — abandoned-vehicle threshold still used by `SystemConfigController`, `SystemConfigPage`, `AIChatboxContent` |
| `OVERDUE_FEE_PER_HOUR`, `GRACE_PERIOD_MINUTES`, `MIN_PARKING_FEE`, `BILLING_ROUNDING_MINUTES` | **KEPT** — fee logic unchanged |

---

## 6. Risks & Rollback

| Risk | Mitigation |
|---|---|
| **Fee amounts change** (time-window/day-type tariffs removed) | Accepted, intentional. Verify the single active rule per vehicle type reflects the intended rate before rollout. Publish a rate table. |
| **`Vehicle_type` price columns dropped** while some code still reads them | Removed in the same backend change (`StaffBookingController`, `PricingRulePublicController`, `FacilityManagementController`, `VehicleTypeAPIController`); no runtime reads remain. |
| **Historical tickets** referencing old rules | `Payment` already stores immutable snapshots; `Pricing_rules` rows are kept (only columns dropped), so history/audit is intact. |
| **Frontend/backend deploy skew** | Two-step: deploy backend first (endpoints stop emitting/consuming the removed fields), then DB migration, then frontend. |
| **Overdue/min-fee logic regressions** | Those paths live in `FeeCalculator` + config reads, which are untouched. Cover with `RatePlanSnapshotTest` updates. |
| **Rollback** | Re-add the dropped columns (`ALTER TABLE ... ADD`) and backfill `Vehicle_type` prices from `Pricing_rules`; re-add `day_type`/time-window columns. Low risk because no data is deleted (only columns), and rules remain the source. |

---

## 7. Definition of Done (Acceptance Criteria)

- [ ] `Pricing_rules` is the **only** pricing source; `Vehicle_type.price_per_hour` / `price_per_day` are deleted.
- [ ] `Pricing_rules.start_time` / `end_time` / `day_type` are deleted; each vehicle type has one active rule (first/next/max-daily).
- [ ] `calculateFee` returns amounts from `Pricing_rules` regardless of time of day or weekday/weekend (no day/time dependence).
- [ ] Overstay fees, grace window, billing rounding, minimum fee, daily cap, revision chain, and payment snapshot immutability all still work (verified by tests + manual API checks).
- [ ] `MAX_OVERDUE_DAYS` config remains present and functional (not removed); abandoned-vehicle logic unchanged.
- [ ] `Payment.pricing_rule_id` + snapshot columns remain populated; `Parking_slot.rate_plan_id` still resolves.
- [ ] Admin edits prices in `VehicleTypeTab` and `SystemConfigPage` without day-type/time-window fields.
- [ ] Homepage, CustomerEntryPage, and AI assistant show rule-based prices (`firstHourPrice`/`nextHourPrice`/`maxDailyPrice`).
- [ ] `StaffBookingController` walk-in amount consistent with the quote endpoint.
- [ ] Full regression: booking, walk-in, checkout, monthly pass (unchanged), reports by vehicle type.
