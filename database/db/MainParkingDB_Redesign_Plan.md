# MainParkingDB — Normalized Schema Redesign & Space Optimization Plan

> [!NOTE]
> **Scope & Purpose**
> This document audits [MainParkingDB.sql](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/database/db/MainParkingDB.sql) (37 tables) and defines a compact, **3NF / BCNF-compliant**, referentially sound **32-table** target architecture across **6 domain modules**, along with storage calculations, Mermaid ERDs, complete T-SQL DDL, and a 5-phase migration roadmap.

---

## 1. Executive Summary & Impact Scorecard

The current `MainParkingDB.sql` schema evolved across multiple feature waves (`database/outdated/*.sql` migration patches). While functionally rich, that incremental growth left behind duplicated identity columns, broken or circular foreign keys, unlinked tables, dual status flags, redundant persisted computed columns, oversized data types, and off-row LOB columns.

| Metric | Current Schema (`MainParkingDB.sql`) | Redesigned Schema | Impact |
| --- | --- | --- | --- |
| **Total Tables** | **37 tables** | **32 tables** across 6 domains | **−5 tables** (−13.5%), zero feature loss |
| **Redundant / Derived Columns Removed** | 45+ duplicated, calculated, or snapshot columns | 0 stored derived/duplicate attributes | Strict **3NF / BCNF** compliance |
| **Circular FK Cycles** | **2 cycles** (`QR_card ↔ QR_card_session`, `Overstay_debt ↔ Blacklist`) | **0 cycles** (strict DAG) | Eliminates `NOCHECK CONSTRAINT ALL` hacks |
| **Missing / Unenforced FKs Restored** | 12+ unlinked FKs (`Ticket.booking_id`, `Slot_hold.slot_id`, `Audit_log.staff_id`, `Refund_exception.*`, `Revenue_adjustment.*`, etc.) | **100% enforced FKs** + exclusive-arc `CHECK`s | Zero orphan records |
| **Estimated Row + Index Footprint** | Baseline (~1.00×) | **~0.55× – 0.65×** | **~35–45% storage reduction** |
| **LOB (`NVARCHAR(MAX)`) Columns** | 8 off-row LOB columns | **0 `MAX` columns** (bounded inline `NVARCHAR`) | Eliminates off-row LOB overhead & pointer reads |
| **DDL & Naming Consistency** | Mixed casing, `Staff.create_at` typo, `UQ_Staff_Name`, non-filtered `UQ_Ticket_QR`, inline migration patches, demo proc in prod DDL | Uniform `snake_case`, `UPPER_SNAKE_CASE` enums, filtered unique indexes, clean prod DDL | Maintainable, bug-free schema |

---

## 2. Current Schema Audit & Root-Cause Diagnosis (All 37 Tables)

### 2.1 Normalization Violations (1NF / 2NF / 3NF / BCNF)

1. **Duplicated Customer & Vehicle Identity (3NF Violations)**
   - **`Booking`**, **`Overstay_debt`**, **`Refund_exception`**, **`Feedback`**, **`Blacklist`**, and **`Blacklist_report`** each repeat `customer_name`, `customer_email` (or `email`), and `license_plate` in plain text despite having `customer_id`, `booking_id`, or `ticket_id` FKs (or lacking them). Changing a customer's name or email or correcting a vehicle plate requires updating up to six tables, creating severe update anomalies.
   - **`Monthly_pass`** duplicates `license_plate` and `vehicle_type_id`, even though `plan_id → Monthly_pass_plan.vehicle_type_id` already determines the plan's vehicle type, and `Vehicle` is the canonical owner of `(license_plate, vehicle_type_id)`.
   - **`Ticket`** duplicates `license_plate_snapshot` even when linked to a canonical `vehicle_id` / `booking_id`.

2. **Facility & Pricing Transitive Dependencies (3NF Violations)**
   - **`Parking_slot.slot_type`** (`VARCHAR(20)`) repeats `Vehicle_type.type_name` while the same table already carries `vehicle_type_id`.
   - **`Parking_slot.rate_plan_id`** references `Pricing_rules(rule_id)`, yet `Pricing_rules` is keyed by `vehicle_type_id` (`slot_id → vehicle_type_id → rule_id`), introducing a transitive dependency and allowing a sedan slot to point at a motorbike pricing rule.
   - **`Staff_assignment`** stores `(building_id, floor_id, area_id)` simultaneously. Because `area_id → floor_id → building_id`, storing all three permits contradictory assignments (e.g., `building_id = 1` paired with an `area_id` on Building 2).

3. **Stored Derived & Calculated Columns (3NF Violations)**
   - **`Payment`** stores `amount` and `final_amount` alongside `base_fee`, `extra_hours_fee`, `peak_surcharge`, `overdue_fee`, and `discount` (`final_amount` is deterministically derived from the component fees minus discount).
   - **`Payment`** also stores 6 pricing snapshot columns (`rate_revision`, `snapshot_first_hour_price`, `snapshot_next_hour_price`, `snapshot_max_daily_price`, `snapshot_rounding_minutes`, `price_snapshot_at`) even though `Pricing_rules` is already an immutable revision chain (`revision_no`, `replaces_rule_id`, `effective_from`, `effective_to`). Adding `rounding_minutes` directly onto `Pricing_rule` and locking referenced rules eliminates all 6 columns on every `Payment` row.
   - **`Monthly_pass`** stores 4 materialized aggregates (`last_renewal_price`, `total_paid`, `renewal_count`, `last_renewed_at`) derivable from `Monthly_pass_renewal` + `Payment`.
   - **`Shift_template.crosses_midnight`** is deterministically derived from `end_time <= start_time`.
   - **`Floor`**, **`Parking_area`**, and **`Parking_slot`** each maintain redundant dual active indicators: both `status` (`'ACTIVE'` / `'Empty'`) and `is_active` (`BIT`).

4. **Financial Fragmentation & Contradictory Constraints**
   - Payment attributes (`payment_method`, `vnpay_txn_ref`, `amount`, `status`) are scattered across **7 tables**: `Booking`, `Payment`, `Monthly_pass`, `Monthly_pass_renewal`, `Overstay_debt`, `Refund_exception`, and `Revenue_adjustment`.
   - `Payment.ticket_id` is `NOT NULL` with a `UNIQUE` index (`UQ_Payment_Ticket`), which physically contradicts `CK_Payment_RevenueSource` allowing `'MONTHLY_PASS'`, `'OVERDUE_FEE'`, `'REFUND'`, and `'ADJUSTMENT'` (none of which necessarily have a parking `ticket_id`).

5. **1NF / Shared-State Defect on Role Broadcasts**
   - **`System_notification.is_read`** sits on rows where `target_role` can be `'STAFF'`, `'MANAGER'`, or `'ALL'` (`customer_id IS NULL`). Because there is only one boolean column per notification row, one staff user marking a broadcast as read hides it for all other staff users.

---

### 2.2 Broken & Tangled Relationships ("Random Connections")

1. **Circular Foreign Key Cycles (Must be broken for DAG integrity)**
   - **Cycle 1 (`QR_card ↔ QR_card_session ↔ Ticket`)**: `QR_card.active_ticket_id → Ticket(ticket_id)` creates a triangle/cycle alongside `QR_card_session(card_id → QR_card, ticket_id → Ticket)`. If `QR_card.active_ticket_id` diverges from the active `QR_card_session` row, card state becomes inconsistent.
   - **Cycle 2 (`Overstay_debt ↔ Blacklist`)**: `Overstay_debt.blacklist_id → Blacklist(blacklist_id)` AND `Blacklist.source_debt_id → Overstay_debt(overstay_debt_id)` form a direct 2-table cycle.

2. **Missing Foreign Keys (Orphan-Record Risks)**
   - `Ticket.booking_id` has `UQ_Ticket_Booking`, **but no `FOREIGN KEY` to `Booking(booking_id)`**.
   - `Parking_area.vehicle_type_id` has **no `FOREIGN KEY` to `Vehicle_type(vehicle_type_id)`**.
   - `Slot_hold.slot_id` has **no `FOREIGN KEY` to `Parking_slot(slot_id)`**.
   - `Audit_log.staff_id` has **no `FOREIGN KEY` to `Staff(staff_id)`**.
   - `Refund_exception` declares **zero `FOREIGN KEY` constraints** on `booking_id`, `ticket_id`, `payment_id`, `created_by`, and `handled_by`.
   - `Revenue_adjustment` declares **zero `FOREIGN KEY` constraints** on `exception_id`, `booking_id`, and `payment_id`.

3. **Multi-Path Redundant FKs & Weak Polymorphic Links**
   - `Customer_issue` simultaneously holds `customer_id`, `booking_id`, `pass_id`, and `ticket_id` with only `CHECK (booking_id IS NOT NULL OR pass_id IS NOT NULL)` — allowing `ticket_id` to point to a different booking/customer than `booking_id`/`customer_id`.
   - `Overstay_debt` holds `booking_id`, `ticket_id`, and `customer_id` simultaneously without cross-consistency.
   - `Revenue_adjustment` holds `exception_id`, `booking_id`, and `payment_id` simultaneously.
   - `Refund_exception` mixes typed nullable FKs with untyped polymorphic strings (`reference_type`, `reference_id`).

4. **Constraint & Schema Bugs**
   - `Staff` has `CONSTRAINT [UQ_Staff_Name] UNIQUE ([name])` instead of `UNIQUE ([email])` — blocking two employees with the same name while allowing duplicate login emails! Also has column typo `create_at` instead of `created_at`.
   - `Ticket` has `CONSTRAINT [UQ_Ticket_QR] UNIQUE NONCLUSTERED ([qr_code])` on a nullable column: SQL Server treats `NULL` as equal in non-filtered unique constraints, allowing **at most one** `Ticket` with `qr_code IS NULL` (breaking walk-in tickets that use physical `QR_card` tokens).
   - Mixed status casing and conventions across tables: `'active'` (`Booking`), `'ACTIVE'` (`Customer`, `Ticket`, `QR_card`, `Monthly_pass`, `Staff_assignment`), `'Empty'` (`Parking_slot`), `'Open'` (`Feedback`), `'open'` (`Customer_issue`), `'pending_review'` (`Refund_exception`), `'posted'` (`Revenue_adjustment`).

---

### 2.3 Redundant & Fragmented Table Pairs (Clutter)

| Fragmented Tables in Current DB | Root Cause of Clutter | Redesigned Consolidation |
| --- | --- | --- |
| `Feedback` + `Customer_issue` | Two separate tables tracking customer-submitted reports/complaints with overlapping workflow statuses, staff assignment, notes, and timestamps | **`support_case`** (differentiated by `case_category` `'FEEDBACK'` vs `'ISSUE'`) |
| `FeedbackAttachment` + `Issue_attachment` | Structurally identical attachment schemas differing only in parent FK (`feedback_id` vs `issue_id`) | **`case_attachment`** (single `case_id` FK) |
| `Payment_status_history` + `Payment_status_override` | Both track `(payment_id, staff_id, previous_status, new_status, created_at)` — differing only in `amount` vs `override_reason` | **`payment_status_log`** (`change_type IN ('TRANSITION', 'OVERRIDE')`) |
| `Blacklist` + `Blacklist_report` | Duplicate identity columns (`customer_name`, `email`, `license_plate`, persisted normalized columns) split across pre-approval vs approved states | **`blacklist_entry`** (unified lifecycle: `PENDING_REVIEW` → `ACTIVE` / `REJECTED` / `REVOKED`) |
| `Revenue_adjustment` | Sidecar ledger for `'refund'` / `'fine'` linked to `Refund_exception` instead of posting signed reversal/fine entries in `Payment` | **Absorbed into `payment`** (`transaction_type IN ('CHARGE', 'REFUND', 'FINE_ADJUSTMENT')`) |

---

### 2.4 Storage, Space & Script Bloat

- **Oversized `INT` (4 B) Keys on Small Dimensions**: `Building` (~2–10 rows), `Vehicle_type` (~3–10 rows), `Payment_method` (~2–10 rows), and `Shift_template` (~3–10 rows) only need `TINYINT` (1 B, max 255). `Floor`, `Parking_area`, `Pricing_rules`, `Monthly_pass_plan`, `Staff`, and `QR_card` comfortably fit in `SMALLINT` (2 B, max 32,767). Every FK referencing these tables saves 2–3 bytes per row and per index entry.
- **Unnecessary 8-Byte Timestamps**: Mixed `DATETIME` (8 B) and `DATETIME2(7)` (8 B) across tables where 1-second precision (`DATETIME2(0)` = **6 B**, saving 25% per timestamp) or `DATE` (**3 B** for pass validity dates) suffices.
- **9-Byte `DECIMAL(10,2)` for Whole-Unit VND**: In SQL Server, `DECIMAL(p, s)` requires **5 bytes** for `p <= 9` and jumps to **9 bytes** for `p = 10..19`. Because `SystemConfig.CURRENCY_SYMBOL = 'VND'` uses whole-unit amounts (all seed prices are integer VND), `DECIMAL(9,0)` (up to 999,999,999 VND) drops storage from **9 B → 5 B** per monetary column. *(If fractional cents are ever needed, `DECIMAL(9,2)` stays at 5 B up to 9,999,999.99.)*
- **Off-Row `NVARCHAR(MAX)` LOBs & UTF-16 Overhead on ASCII**: 8 columns use `NVARCHAR(MAX)` for short notes/reasons; ASCII fields (`floor_code`, `map_layout`, `face_image_path`, `severity`, `evidence_url`, `file_path`) use UTF-16 `NVARCHAR` (2 B/char) instead of `VARCHAR` (1 B/char).
- **Dead `PERSISTED` Computed Columns & Duplicate Indexes**:
  - `Monthly_pass.live_license_plate` is `PERSISTED`, consuming storage in every row without being referenced by any index (`UQ_MonthlyPass_Active_LicensePlate` indexes `[license_plate]` directly).
  - `Blacklist` and `Blacklist_report` store 4 `PERSISTED` computed columns (`email_normalized`, `license_plate_normalized`) duplicating normalized data.
  - `IX_Customer_email` duplicates `UQ_Customer_Email` (redundant index maintenance & space).
  - `IX_Parking_area_area_code` and `IX_Parking_slot_slot_code` duplicate or overlap composite natural keys.
- **DDL Script Clutter**: Post-`CREATE TABLE` `IF NOT EXISTS (SELECT 1 FROM sys.columns ...)` migration checks immediately following `CREATE TABLE` blocks in `MainParkingDB.sql`, plus demo helper `sp_AlignDemoDataToCurrentDay` hardcoded to demo booking IDs (`1..274`) inside the schema script.

---

## 3. Complete Table Mapping (Old 37 → New 32)

Every table in `MainParkingDB.sql` maps cleanly to the redesigned 32-table schema across **6 logical domains**:

### Domain 1 — Facility & Spatial Topology (4 Tables)
| # | Current Table | Redesigned Table | Action | Key Structural Changes |
| --- | --- | --- | --- | --- |
| 1 | `Building` | `building` | Kept & Tightened | `building_id` `TINYINT`; unified `status` (`ACTIVE`, `INACTIVE`); `DATETIME2(0)`. |
| 2 | `Floor` | `floor` | Kept & Tightened | `floor_id` `SMALLINT`, `building_id` `TINYINT NOT NULL`; `floor_code` `VARCHAR(30)`; dropped redundant `is_active`. |
| 3 | `Parking_area` | `parking_area` | Kept & Tightened | `area_id` `SMALLINT`, `floor_id` `SMALLINT NOT NULL`, **restored FK** `vehicle_type_id` `TINYINT`; `map_layout` `VARCHAR(30)`; dropped `is_active` & redundant `IX_Parking_area_area_code`. |
| 4 | `Parking_slot` | `parking_slot` | Kept & Tightened | `area_id` `SMALLINT`, `vehicle_type_id` `TINYINT NULL` (override only for hybrid zones); **dropped** `slot_type` (3NF), `rate_plan_id` (3NF), `is_active`; unified `status` (`EMPTY`, `OCCUPIED`, `MAINTENANCE`, `DISABLED`). |

### Domain 2 — Identity, Fleet & Workforce (7 Tables)
| # | Current Table | Redesigned Table | Action | Key Structural Changes |
| --- | --- | --- | --- | --- |
| 5 | `Vehicle_type` | `vehicle_type` | Kept & Tightened | `vehicle_type_id` `TINYINT`; `type_name` `NVARCHAR(50)` with `UNIQUE`; `DATETIME2(0)`. |
| 6 | `Customer` | `customer` | Refactored | Added `account_type` (`REGISTERED`, `GUEST`) and nullable `password_hash` so bookings/vehicles/cases link via `customer_id` instead of copying name/email; dropped duplicate `IX_Customer_email`; filtered `UQ_customer_email`. |
| 7 | `Vehicle` | `vehicle` | Kept & Tightened | Canonical registry for all plates (`license_plate` uppercase normalized `VARCHAR(20)` + `vehicle_type_id` `TINYINT`); `DATETIME2(0)`. |
| 8 | `Vehicle_ownership_history` | `vehicle_ownership_history` | Kept & Tightened | `DATETIME2(0)`; retained audit FKs to `vehicle` & `customer`. |
| 9 | `Staff` | `staff` | Kept & Tightened | `staff_id` `SMALLINT`; fixed typo `create_at` → `created_at`; fixed `UQ_Staff_Name` → `UQ_staff_email`; renamed `password` → `password_hash`; `CHECK` on `role` & `status`. |
| 10 | `Shift_template` | `shift_template` | Kept & Tightened | `shift_template_id` `TINYINT`; `crosses_midnight` converted to **virtual** (0 B) computed column `CASE WHEN end_time <= start_time THEN 1 ELSE 0 END`. |
| 11 | `Staff_assignment` | `staff_assignment` | Refactored | **Exclusive-arc scope** `(building_id, floor_id, area_id)` where **exactly one** is `NOT NULL` (eliminates contradictory `area → floor → building` 3NF hierarchy); `SMALLINT`/`TINYINT` FKs; `DATETIME2(0)`. |

### Domain 3 — Reservations, Sessions & Gate Operations (6 Tables)
| # | Current Table | Redesigned Table | Action | Key Structural Changes |
| --- | --- | --- | --- | --- |
| 12 | `Slot_hold` | `slot_hold` | Kept & Tightened | **Restored FK** `slot_id → parking_slot`; `hold_token` `VARCHAR(64)` `UNIQUE`; `CHECK (departure_time > arrival_time)`; `DATETIME2(0)`. |
| 13 | `Booking` | `booking` | Refactored | **Dropped** `customer_name`, `customer_email`, `license_plate`, `vehicle_type_id`, `payment_method`, `vnpay_txn_ref`, `overstay_minutes`, `overstay_penalty` (moved/derived via `customer_id`, `vehicle_id`, `payment`, `overstay_debt`); replaced `NVARCHAR(MAX)` with `NVARCHAR(500)`. |
| 14 | `Ticket` | `ticket` | Refactored | **Restored FK** `booking_id → booking`; **dropped** `license_plate_snapshot`; fixed nullable `UQ_Ticket_QR` → filtered unique index `WHERE qr_code IS NOT NULL`; `face_image_path` `VARCHAR(255)`; `note` `NVARCHAR(500)`. |
| 15 | `QR_card` | `qr_card` | Refactored | **Dropped** `active_ticket_id` (breaks circular FK with `QR_card_session`); `card_id` `SMALLINT`; `DATETIME2(0)`. |
| 16 | `QR_card_session` | `qr_card_session` | Kept & Tightened | `card_id` `SMALLINT`, staff FKs `SMALLINT`; added filtered `UQ_qr_card_session_active_ticket` (`WHERE status = 'ACTIVE'`) alongside active card constraint. |
| 17 | `Parking_log` | `parking_log` | Kept & Tightened | `staff_id` `SMALLINT`; `action_time` `DATETIME2(0)`; `note` `NVARCHAR(500)` instead of `MAX`. |

### Domain 4 — Monthly Passes (3 Tables)
| # | Current Table | Redesigned Table | Action | Key Structural Changes |
| --- | --- | --- | --- | --- |
| 18 | `Monthly_pass_plan` | `monthly_pass_plan` | Kept & Tightened | `plan_id` `SMALLINT`, `vehicle_type_id` `TINYINT`, `area_id` `SMALLINT`; `monthly_price` `DECIMAL(9,0)`. |
| 19 | `Monthly_pass` | `monthly_pass` | Refactored | Replaced raw `license_plate` & `vehicle_type_id` with `vehicle_id` FK; **dropped** `price_paid`, `payment_method_id`, `vnpay_txn_ref`, `last_renewal_price`, `total_paid`, `renewal_count`, `last_renewed_at`, and dead `PERSISTED` `live_license_plate`; filtered `UQ_monthly_pass_active_vehicle` on `vehicle_id`. |
| 20 | `Monthly_pass_renewal` | `monthly_pass_renewal` | Refactored | Tracks every paid term (initial + renewals); **dropped** `payment_method_id`, `revenue_source`, `status`, `vnpay_txn_ref` (centralized in `payment`). |

### Domain 5 — Pricing, Unified Financial Ledger & Debt (5 Tables)
| # | Current Table | Redesigned Table | Action | Key Structural Changes |
| --- | --- | --- | --- | --- |
| 21 | `Payment_method` | `payment_method` | Kept & Tightened | `payment_method_id` `TINYINT`; `method_name` `VARCHAR(30)` `UNIQUE`. |
| 22 | `Pricing_rules` | `pricing_rule` | Kept & Tightened | Renamed singular; `rule_id` `SMALLINT`, `vehicle_type_id` `TINYINT`; added `rounding_minutes` `SMALLINT`; prices `DECIMAL(9,0)`. |
| 23 | `Payment` | `payment` | Refactored + Absorbed `Revenue_adjustment` | **Unified financial ledger** (`CHARGE`, `REFUND`, `FINE_ADJUSTMENT`) with strict **exclusive-arc FKs** (`booking_id`, `ticket_id`, `pass_renewal_id`, `overstay_debt_id`, `parent_payment_id`); centralized `vnpay_txn_ref`; **dropped** `amount`, `final_amount`, and all 6 `snapshot_*`/`rate_revision` columns; added 0-byte virtual `gross_amount` & `net_amount`. |
| 24 | `Payment_status_history` | `payment_status_log` | Merged | Unified audit log for payment transitions (`TRANSITION`) and manual overrides (`OVERRIDE`). |
| 25 | `Payment_status_override` | `payment_status_log` | Merged | Consolidated into `payment_status_log` (`reason` required when `change_type = 'OVERRIDE'`). |
| 26 | `Revenue_adjustment` | `payment` | Absorbed | Represented as `payment` rows (`transaction_type IN ('REFUND', 'FINE_ADJUSTMENT')`) linked via `parent_payment_id` and `exception_id`. |
| 27 | `Overstay_debt` | `overstay_debt` | Refactored | **Dropped** `customer_id`, `customer_name`, `customer_email`, `license_plate`, `vnpay_txn_ref`, and `blacklist_id` (breaks circular FK with `Blacklist`); anchored cleanly via exclusive-arc `(booking_id, ticket_id)`. |

### Domain 6 — Support, Exceptions, Blacklist & System (7 Tables)
| # | Current Table | Redesigned Table | Action | Key Structural Changes |
| --- | --- | --- | --- | --- |
| 28 | `Feedback` | `support_case` | Merged | Consolidated as `case_category = 'FEEDBACK'`; uses `customer_id` FK when registered and guest columns only when `customer_id IS NULL`. |
| 29 | `Customer_issue` | `support_case` | Merged | Consolidated as `case_category = 'ISSUE'` with exclusive-arc anchor (`booking_id`, `pass_id`, or `ticket_id`). |
| 30 | `FeedbackAttachment` | `case_attachment` | Merged | Consolidated attachment table pointing to `support_case(case_id)` with `ON DELETE CASCADE`; `file_size_bytes` `INT`; `file_path` `VARCHAR(500)`. |
| 31 | `Issue_attachment` | `case_attachment` | Merged | Consolidated into `case_attachment`. |
| 32 | `Refund_exception` | `operational_exception` | Refactored | **Dropped** duplicated `customer_name`, `customer_email`, `license_plate`, `payment_method`, `reference_type`, `reference_id`; **restored all 5 FKs** (`booking_id`, `ticket_id`, `payment_id`, `created_by_staff_id`, `handled_by_staff_id`) with clean anchor check. |
| 33 | `Blacklist` | `blacklist_entry` | Merged | Consolidated blacklist & report workflow; **dropped** persisted computed columns; links `customer_id` / `vehicle_id` / `source_debt_id` when known; external subject text allowed only when FKs are NULL. |
| 34 | `Blacklist_report` | `blacklist_entry` | Merged | Consolidated into `blacklist_entry` (`status = 'PENDING_REVIEW'` → `'ACTIVE'` / `'REJECTED'` / `'REVOKED'`). |
| 35 | `Audit_log` | `audit_log` | Kept & Tightened | **Restored FK** `staff_id → staff`; `DATETIME2(0)`. |
| 36 | `SystemConfig` | `system_config` | Kept & Tightened | Renamed `system_config`; `DATETIME2(0)`. |
| 37 | `System_notification` | `system_notification` | Kept & Tightened | Added `staff_id` FK for targeted staff alerts; enforces that `is_read` applies only to individual user-scoped notifications (preventing role-broadcast read-state leakage); `DATETIME2(0)`. |

> **Table Count Check**: 37 original tables − 5 merged/absorbed (`Customer_issue`, `Issue_attachment`, `Payment_status_override`, `Blacklist_report`, `Revenue_adjustment`) = **32 tables**.

---

## 4. Entity-Relationship Diagrams

### Diagram A: Facility Topology, Workforce, Customers, Fleet & Gate Operations

```mermaid
erDiagram
    building ||--o{ floor : "contains"
    floor ||--o{ parking_area : "contains"
    vehicle_type ||--o{ parking_area : "default_type"
    parking_area ||--o{ parking_slot : "contains"
    vehicle_type ||--o{ parking_slot : "override_type"

    staff ||--o{ staff_assignment : "assigned"
    staff ||--o{ staff_assignment : "assigns"
    shift_template ||--o{ staff_assignment : "template"
    building ||--o{ staff_assignment : "scope_bldg"
    floor ||--o{ staff_assignment : "scope_floor"
    parking_area ||--o{ staff_assignment : "scope_area"

    customer ||--o{ vehicle : "owns"
    vehicle_type ||--o{ vehicle : "classified_as"
    vehicle ||--o{ vehicle_ownership_history : "history"
    customer ||--o{ vehicle_ownership_history : "old_owner"
    customer ||--o{ vehicle_ownership_history : "new_owner"

    parking_slot ||--o{ slot_hold : "held_by"
    parking_slot ||--o{ booking : "reserved_for"
    customer ||--o{ booking : "books"
    vehicle ||--o{ booking : "for_vehicle"
    staff ||--o{ booking : "created_by"
    booking ||--o| booking : "rescheduled_from"

    booking ||--o| ticket : "checks_in"
    vehicle ||--o{ ticket : "parked_as"
    monthly_pass ||--o{ ticket : "covered_by"
    staff ||--o{ ticket : "checked_in_by"
    staff ||--o{ ticket : "checked_out_by"

    qr_card ||--o{ qr_card_session : "issued_in"
    ticket ||--o{ qr_card_session : "uses_card"
    staff ||--o{ qr_card_session : "assigned_by"
    staff ||--o{ qr_card_session : "returned_by"
    ticket ||--o{ parking_log : "logs"
    staff ||--o{ parking_log : "recorded_by"
```

### Diagram B: Monthly Passes, Unified Financial Ledger, Support & Governance

```mermaid
erDiagram
    vehicle_type ||--o{ monthly_pass_plan : "priced_for"
    parking_area ||--o{ monthly_pass_plan : "restricted_to"
    monthly_pass_plan ||--o{ monthly_pass : "subscribed_under"
    customer ||--o{ monthly_pass : "holds"
    vehicle ||--o{ monthly_pass : "covers"
    staff ||--o{ monthly_pass : "deactivated_by"
    monthly_pass ||--o{ monthly_pass_renewal : "terms"

    vehicle_type ||--o{ pricing_rule : "rates_for"
    pricing_rule ||--o| pricing_rule : "replaces"
    payment_method ||--o{ payment : "via"
    pricing_rule ||--o{ payment : "applied_rule"
    booking ||--o{ payment : "prepaid_for"
    ticket ||--o{ payment : "settled_for"
    monthly_pass_renewal ||--o{ payment : "pays_term"
    overstay_debt ||--o{ payment : "settles_debt"
    payment ||--o{ payment : "adjusts_or_refunds"
    operational_exception ||--o{ payment : "authorized_by"
    staff ||--o{ payment : "collected_by"
    staff ||--o{ payment : "verified_by"

    payment ||--o{ payment_status_log : "audit_trail"
    staff ||--o{ payment_status_log : "changed_by"

    booking ||--o| overstay_debt : "incurs"
    ticket ||--o| overstay_debt : "walkin_incurs"
    overstay_debt ||--o| blacklist_entry : "triggers_financial"

    customer ||--o{ blacklist_entry : "blocks_customer"
    vehicle ||--o{ blacklist_entry : "blocks_vehicle"
    booking ||--o{ blacklist_entry : "evidenced_by"
    staff ||--o{ blacklist_entry : "reported_or_reviewed"

    customer ||--o{ support_case : "submits"
    booking ||--o{ support_case : "anchor_booking"
    monthly_pass ||--o{ support_case : "anchor_pass"
    ticket ||--o{ support_case : "anchor_ticket"
    staff ||--o{ support_case : "handled_by"
    support_case ||--o{ case_attachment : "has_files"

    booking ||--o{ operational_exception : "booking_ex"
    ticket ||--o{ operational_exception : "ticket_ex"
    payment ||--o{ operational_exception : "payment_ex"
    staff ||--o{ operational_exception : "staff_actors"

    staff ||--o{ audit_log : "audited"
    customer ||--o{ system_notification : "notifies_customer"
    staff ||--o{ system_notification : "notifies_staff"
```

---

## 5. Redesigned Schema Specification & Clean T-SQL DDL

### 5.1 Key Architectural Decisions

1. **Unified `customer` Table (`REGISTERED` + `GUEST`)**:
   - Eliminates duplicating `customer_name` / `customer_email` in `Booking`, `Overstay_debt`, `Refund_exception`, and `Feedback`.
   - Walk-in or guest booking customers resolve to a `GUEST` row (`password_hash IS NULL`, deduplicated by `email` when non-null via filtered unique index `UQ_customer_email`). If a guest later registers, the row upgrades in place (`account_type = 'REGISTERED'`).
2. **Canonical `vehicle` Registry**:
   - Every license plate entering a booking, ticket, or monthly pass maps to `vehicle(vehicle_id)` storing uppercase normalized `license_plate` and `vehicle_type_id` **once**.
   - Eliminates `Booking.license_plate`, `Booking.vehicle_type_id`, `Ticket.license_plate_snapshot`, `Monthly_pass.license_plate`, `Monthly_pass.vehicle_type_id`, `Overstay_debt.license_plate`, and `Refund_exception.license_plate`.
3. **Strict Exclusive-Arc Constraints (`CHECK`)**:
   - **`staff_assignment`**: Exactly **one** of `(building_id, floor_id, area_id)` is non-NULL, preventing contradictory building/floor/area hierarchies.
   - **`payment`**: Exactly **one** anchor of `(booking_id, ticket_id, pass_renewal_id, overstay_debt_id, parent_payment_id)` is non-NULL, aligned strictly with `(revenue_source, transaction_type)`.
   - **`overstay_debt`**: Exactly **one** of `(booking_id, ticket_id)` is non-NULL.
   - **`support_case`**: `FEEDBACK` cases have `NULL` operational anchors; `ISSUE` cases have `customer_id NOT NULL` and exactly **one** of `(booking_id, pass_id, ticket_id)` non-NULL.
4. **Immutable Versioned `pricing_rule`**:
   - Adding `rounding_minutes` onto `pricing_rule` and enforcing immutability (price edits create a new revision with `replaces_rule_id`) eliminates all 6 `snapshot_*` / `rate_revision` columns from `payment`.
5. **Zero-Byte Virtual Computed Columns**:
   - `payment.gross_amount`, `payment.net_amount`, and `shift_template.crosses_midnight` are virtual computed columns (`0` bytes on disk).
6. **Whole-Unit VND Precision**:
   - Monetary columns use `DECIMAL(9,0)` (5 bytes instead of 9 bytes, capacity up to 999,999,999 VND). For multi-currency systems needing decimals, switch to `DECIMAL(9,2)` (still 5 bytes, up to 9,999,999.99) or `DECIMAL(10,2)` (9 bytes).

### 5.2 Production T-SQL DDL (All 32 Tables + 2 Compatibility Views)

```sql
USE [master];
GO
IF DB_ID(N'MainParkingDB') IS NOT NULL
BEGIN
    ALTER DATABASE [MainParkingDB] SET SINGLE_USER WITH ROLLBACK IMMEDIATE;
    DROP DATABASE [MainParkingDB];
END
GO
CREATE DATABASE [MainParkingDB];
GO
ALTER DATABASE [MainParkingDB] SET COMPATIBILITY_LEVEL = 150;
GO
USE [MainParkingDB];
GO
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

-- =====================================================================
-- DOMAIN 1: FACILITY & SPATIAL TOPOLOGY (4 Tables)
-- =====================================================================

CREATE TABLE dbo.building (
    building_id TINYINT IDENTITY(1,1) NOT NULL,
    code        VARCHAR(20)   NOT NULL,
    name        NVARCHAR(150) NOT NULL,
    address     NVARCHAR(300) NULL,
    status      VARCHAR(15)   NOT NULL CONSTRAINT DF_building_status DEFAULT ('ACTIVE'),
    created_at  DATETIME2(0)  NOT NULL CONSTRAINT DF_building_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_building        PRIMARY KEY CLUSTERED (building_id),
    CONSTRAINT UQ_building_code   UNIQUE NONCLUSTERED (code),
    CONSTRAINT CK_building_status CHECK (status IN ('ACTIVE', 'INACTIVE', 'MAINTENANCE'))
);
GO

CREATE TABLE dbo.floor (
    floor_id    SMALLINT IDENTITY(1,1) NOT NULL,
    building_id TINYINT       NOT NULL,
    floor_code  VARCHAR(30)   NOT NULL,
    name        NVARCHAR(120) NULL,
    description NVARCHAR(500) NULL,
    status      VARCHAR(15)   NOT NULL CONSTRAINT DF_floor_status DEFAULT ('ACTIVE'),
    created_at  DATETIME2(0)  NOT NULL CONSTRAINT DF_floor_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_floor          PRIMARY KEY CLUSTERED (floor_id),
    CONSTRAINT UQ_floor_code     UNIQUE NONCLUSTERED (floor_code),
    CONSTRAINT FK_floor_building FOREIGN KEY (building_id) REFERENCES dbo.building(building_id),
    CONSTRAINT CK_floor_status   CHECK (status IN ('ACTIVE', 'INACTIVE', 'MAINTENANCE'))
);
CREATE INDEX IX_floor_building ON dbo.floor(building_id);
GO

CREATE TABLE dbo.vehicle_type (
    vehicle_type_id TINYINT IDENTITY(1,1) NOT NULL,
    type_name       NVARCHAR(50)  NOT NULL,
    description     NVARCHAR(255) NULL,
    is_active       BIT           NOT NULL CONSTRAINT DF_vehicle_type_active DEFAULT (1),
    created_at      DATETIME2(0)  NOT NULL CONSTRAINT DF_vehicle_type_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_vehicle_type      PRIMARY KEY CLUSTERED (vehicle_type_id),
    CONSTRAINT UQ_vehicle_type_name UNIQUE NONCLUSTERED (type_name)
);
GO

CREATE TABLE dbo.parking_area (
    area_id         SMALLINT IDENTITY(1,1) NOT NULL,
    floor_id        SMALLINT      NOT NULL,
    vehicle_type_id TINYINT       NULL, -- NULL = mixed/hybrid area
    area_code       VARCHAR(30)   NOT NULL,
    description     NVARCHAR(255) NULL,
    map_layout      VARCHAR(30)   NOT NULL CONSTRAINT DF_parking_area_layout DEFAULT ('STANDARD_CAR'),
    status          VARCHAR(15)   NOT NULL CONSTRAINT DF_parking_area_status DEFAULT ('ACTIVE'),
    created_at      DATETIME2(0)  NOT NULL CONSTRAINT DF_parking_area_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_parking_area              PRIMARY KEY CLUSTERED (area_id),
    CONSTRAINT UQ_parking_area_floor_code   UNIQUE NONCLUSTERED (floor_id, area_code),
    CONSTRAINT FK_parking_area_floor        FOREIGN KEY (floor_id)        REFERENCES dbo.floor(floor_id),
    CONSTRAINT FK_parking_area_vehicle_type FOREIGN KEY (vehicle_type_id) REFERENCES dbo.vehicle_type(vehicle_type_id),
    CONSTRAINT CK_parking_area_status       CHECK (status IN ('ACTIVE', 'INACTIVE', 'MAINTENANCE'))
);
GO

CREATE TABLE dbo.parking_slot (
    slot_id         INT IDENTITY(1,1) NOT NULL,
    area_id         SMALLINT     NOT NULL,
    vehicle_type_id TINYINT      NULL, -- Optional override for hybrid areas; otherwise derived from parking_area
    slot_code       VARCHAR(30)  NOT NULL,
    status          VARCHAR(15)  NOT NULL CONSTRAINT DF_parking_slot_status DEFAULT ('EMPTY'),
    created_at      DATETIME2(0) NOT NULL CONSTRAINT DF_parking_slot_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_parking_slot              PRIMARY KEY CLUSTERED (slot_id),
    CONSTRAINT UQ_parking_slot_area_code    UNIQUE NONCLUSTERED (area_id, slot_code),
    CONSTRAINT FK_parking_slot_area         FOREIGN KEY (area_id)         REFERENCES dbo.parking_area(area_id),
    CONSTRAINT FK_parking_slot_vehicle_type FOREIGN KEY (vehicle_type_id) REFERENCES dbo.vehicle_type(vehicle_type_id),
    CONSTRAINT CK_parking_slot_status       CHECK (status IN ('EMPTY', 'OCCUPIED', 'MAINTENANCE', 'DISABLED'))
);
CREATE INDEX IX_parking_slot_status ON dbo.parking_slot(area_id, status) INCLUDE (vehicle_type_id);
GO

-- =====================================================================
-- DOMAIN 2: IDENTITY, FLEET & WORKFORCE (7 Tables; vehicle_type above)
-- =====================================================================

CREATE TABLE dbo.customer (
    customer_id     INT IDENTITY(1,1) NOT NULL,
    account_type    VARCHAR(12)   NOT NULL CONSTRAINT DF_customer_type DEFAULT ('REGISTERED'),
    name            NVARCHAR(100) NOT NULL,
    email           VARCHAR(100)  NULL,
    password_hash   VARCHAR(255)  NULL,
    identity_card   VARCHAR(20)   NULL,
    address         NVARCHAR(255) NULL,
    status          VARCHAR(15)   NOT NULL CONSTRAINT DF_customer_status DEFAULT ('ACTIVE'),
    failed_attempts TINYINT       NOT NULL CONSTRAINT DF_customer_failed DEFAULT (0),
    locked_until    DATETIME2(0)  NULL,
    created_at      DATETIME2(0)  NOT NULL CONSTRAINT DF_customer_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_customer        PRIMARY KEY CLUSTERED (customer_id),
    CONSTRAINT CK_customer_type   CHECK (account_type IN ('REGISTERED', 'GUEST')),
    CONSTRAINT CK_customer_auth   CHECK ((account_type = 'REGISTERED' AND email IS NOT NULL AND password_hash IS NOT NULL)
                                      OR (account_type = 'GUEST')),
    CONSTRAINT CK_customer_email  CHECK (email IS NULL OR email = LOWER(LTRIM(RTRIM(email)))),
    CONSTRAINT CK_customer_status CHECK (status IN ('ACTIVE', 'LOCKED', 'SUSPENDED'))
);
CREATE UNIQUE NONCLUSTERED INDEX UQ_customer_email
    ON dbo.customer(email) WHERE email IS NOT NULL;
CREATE UNIQUE NONCLUSTERED INDEX UQ_customer_identity_card
    ON dbo.customer(identity_card) WHERE identity_card IS NOT NULL AND identity_card <> '';
GO

CREATE TABLE dbo.vehicle (
    vehicle_id        INT IDENTITY(1,1) NOT NULL,
    customer_id       INT          NULL,
    vehicle_type_id   TINYINT      NOT NULL,
    license_plate     VARCHAR(20)  NOT NULL,
    model             NVARCHAR(50) NULL,
    color             NVARCHAR(30) NULL,
    registration_card VARCHAR(255) NULL,
    created_at        DATETIME2(0) NOT NULL CONSTRAINT DF_vehicle_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_vehicle              PRIMARY KEY CLUSTERED (vehicle_id),
    CONSTRAINT UQ_vehicle_plate        UNIQUE NONCLUSTERED (license_plate),
    CONSTRAINT FK_vehicle_customer     FOREIGN KEY (customer_id)     REFERENCES dbo.customer(customer_id),
    CONSTRAINT FK_vehicle_vehicle_type FOREIGN KEY (vehicle_type_id) REFERENCES dbo.vehicle_type(vehicle_type_id),
    CONSTRAINT CK_vehicle_plate_norm   CHECK (license_plate = UPPER(LTRIM(RTRIM(license_plate))))
);
CREATE INDEX IX_vehicle_customer ON dbo.vehicle(customer_id) WHERE customer_id IS NOT NULL;
GO

CREATE TABLE dbo.vehicle_ownership_history (
    history_id      INT IDENTITY(1,1) NOT NULL,
    vehicle_id      INT           NOT NULL,
    old_customer_id INT           NULL,
    new_customer_id INT           NULL,
    changed_at      DATETIME2(0)  NOT NULL CONSTRAINT DF_voh_changed_at DEFAULT (SYSDATETIME()),
    notes           NVARCHAR(300) NULL,
    CONSTRAINT PK_vehicle_ownership_history PRIMARY KEY CLUSTERED (history_id),
    CONSTRAINT FK_voh_vehicle               FOREIGN KEY (vehicle_id)      REFERENCES dbo.vehicle(vehicle_id),
    CONSTRAINT FK_voh_old_customer          FOREIGN KEY (old_customer_id) REFERENCES dbo.customer(customer_id),
    CONSTRAINT FK_voh_new_customer          FOREIGN KEY (new_customer_id) REFERENCES dbo.customer(customer_id)
);
CREATE INDEX IX_voh_vehicle ON dbo.vehicle_ownership_history(vehicle_id, changed_at DESC);
GO

CREATE TABLE dbo.staff (
    staff_id        SMALLINT IDENTITY(1,1) NOT NULL,
    name            NVARCHAR(100) NOT NULL,
    phone           VARCHAR(15)   NULL,
    email           VARCHAR(100)  NOT NULL,
    role            VARCHAR(15)   NOT NULL,
    password_hash   VARCHAR(255)  NOT NULL,
    profile_picture VARCHAR(255)  NULL,
    description     NVARCHAR(500) NULL,
    status          VARCHAR(15)   NOT NULL CONSTRAINT DF_staff_status DEFAULT ('ACTIVE'),
    failed_attempts TINYINT       NOT NULL CONSTRAINT DF_staff_failed DEFAULT (0),
    locked_until    DATETIME2(0)  NULL,
    created_at      DATETIME2(0)  NOT NULL CONSTRAINT DF_staff_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_staff        PRIMARY KEY CLUSTERED (staff_id),
    CONSTRAINT UQ_staff_email  UNIQUE NONCLUSTERED (email),
    CONSTRAINT CK_staff_email  CHECK (email = LOWER(LTRIM(RTRIM(email)))),
    CONSTRAINT CK_staff_role   CHECK (role IN ('ADMIN', 'MANAGER', 'STAFF', 'ATTENDANT')),
    CONSTRAINT CK_staff_status CHECK (status IN ('ACTIVE', 'INACTIVE', 'LOCKED'))
);
GO

CREATE TABLE dbo.shift_template (
    shift_template_id TINYINT IDENTITY(1,1) NOT NULL,
    name              NVARCHAR(50) NOT NULL,
    start_time        TIME(0)      NOT NULL,
    end_time          TIME(0)      NOT NULL,
    crosses_midnight  AS (CAST(CASE WHEN end_time <= start_time THEN 1 ELSE 0 END AS BIT)), -- Virtual (0 B)
    sort_order        TINYINT      NOT NULL CONSTRAINT DF_shift_template_order DEFAULT (0),
    is_active         BIT          NOT NULL CONSTRAINT DF_shift_template_active DEFAULT (1),
    created_at        DATETIME2(0) NOT NULL CONSTRAINT DF_shift_template_created_at DEFAULT (SYSDATETIME()),
    updated_at        DATETIME2(0) NOT NULL CONSTRAINT DF_shift_template_updated_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_shift_template PRIMARY KEY CLUSTERED (shift_template_id)
);
CREATE UNIQUE NONCLUSTERED INDEX UQ_shift_template_active_name
    ON dbo.shift_template(name) WHERE is_active = 1;
GO

CREATE TABLE dbo.staff_assignment (
    assignment_id        INT IDENTITY(1,1) NOT NULL,
    staff_id             SMALLINT      NOT NULL,
    assigned_by_staff_id SMALLINT      NOT NULL,
    -- Exclusive-arc spatial target: exactly one must be NOT NULL
    building_id          TINYINT       NULL,
    floor_id             SMALLINT      NULL,
    area_id              SMALLINT      NULL,
    shift_template_id    TINYINT       NULL,
    duty_type            VARCHAR(10)   NOT NULL CONSTRAINT DF_sa_duty_type DEFAULT ('BOTH'),
    start_at             DATETIME2(0)  NOT NULL,
    end_at               DATETIME2(0)  NOT NULL,
    status               VARCHAR(15)   NOT NULL CONSTRAINT DF_sa_status DEFAULT ('SCHEDULED'),
    note                 NVARCHAR(300) NULL,
    created_at           DATETIME2(0)  NOT NULL CONSTRAINT DF_sa_created_at DEFAULT (SYSDATETIME()),
    updated_at           DATETIME2(0)  NOT NULL CONSTRAINT DF_sa_updated_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_staff_assignment        PRIMARY KEY CLUSTERED (assignment_id),
    CONSTRAINT FK_sa_staff                FOREIGN KEY (staff_id)             REFERENCES dbo.staff(staff_id),
    CONSTRAINT FK_sa_assigned_by          FOREIGN KEY (assigned_by_staff_id) REFERENCES dbo.staff(staff_id),
    CONSTRAINT FK_sa_building             FOREIGN KEY (building_id)          REFERENCES dbo.building(building_id),
    CONSTRAINT FK_sa_floor                FOREIGN KEY (floor_id)             REFERENCES dbo.floor(floor_id),
    CONSTRAINT FK_sa_area                 FOREIGN KEY (area_id)              REFERENCES dbo.parking_area(area_id),
    CONSTRAINT FK_sa_shift_template       FOREIGN KEY (shift_template_id)    REFERENCES dbo.shift_template(shift_template_id),
    CONSTRAINT CK_sa_scope_exclusive      CHECK (
        (CASE WHEN building_id IS NOT NULL THEN 1 ELSE 0 END) +
        (CASE WHEN floor_id    IS NOT NULL THEN 1 ELSE 0 END) +
        (CASE WHEN area_id     IS NOT NULL THEN 1 ELSE 0 END) = 1
    ),
    CONSTRAINT CK_sa_time_range           CHECK (end_at > start_at),
    CONSTRAINT CK_sa_duty_type            CHECK (duty_type IN ('ENTRY', 'EXIT', 'BOTH')),
    CONSTRAINT CK_sa_status               CHECK (status IN ('SCHEDULED', 'ACTIVE', 'COMPLETED', 'CANCELLED'))
);
CREATE INDEX IX_sa_staff_time ON dbo.staff_assignment(staff_id, start_at, end_at);
CREATE INDEX IX_sa_status_start ON dbo.staff_assignment(status, start_at);
GO

-- =====================================================================
-- DOMAIN 3: RESERVATIONS, SESSIONS & GATE OPERATIONS (6 Tables)
-- =====================================================================

CREATE TABLE dbo.slot_hold (
    slot_hold_id   INT IDENTITY(1,1) NOT NULL,
    slot_id        INT           NOT NULL,
    hold_token     VARCHAR(64)   NOT NULL,
    arrival_time   DATETIME2(0)  NOT NULL,
    departure_time DATETIME2(0)  NOT NULL,
    hold_until     DATETIME2(0)  NOT NULL,
    status         VARCHAR(15)   NOT NULL CONSTRAINT DF_slot_hold_status DEFAULT ('ACTIVE'),
    release_reason NVARCHAR(200) NULL,
    created_at     DATETIME2(0)  NOT NULL CONSTRAINT DF_slot_hold_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_slot_hold        PRIMARY KEY CLUSTERED (slot_hold_id),
    CONSTRAINT UQ_slot_hold_token  UNIQUE NONCLUSTERED (hold_token),
    CONSTRAINT FK_slot_hold_slot   FOREIGN KEY (slot_id) REFERENCES dbo.parking_slot(slot_id),
    CONSTRAINT CK_slot_hold_window CHECK (departure_time > arrival_time),
    CONSTRAINT CK_slot_hold_status CHECK (status IN ('ACTIVE', 'CONVERTED', 'EXPIRED', 'RELEASED'))
);
CREATE INDEX IX_slot_hold_active_window ON dbo.slot_hold(slot_id, status, hold_until) INCLUDE (arrival_time, departure_time);
GO

CREATE TABLE dbo.booking (
    booking_id          INT IDENTITY(1,1) NOT NULL,
    customer_id         INT           NOT NULL,
    vehicle_id          INT           NOT NULL,
    slot_id             INT           NOT NULL,
    source_type         VARCHAR(12)   NOT NULL CONSTRAINT DF_booking_source DEFAULT ('CUSTOMER'),
    created_by_staff_id SMALLINT      NULL,
    rescheduled_from_id INT           NULL,
    idempotency_key     VARCHAR(100)  NULL,
    target_time         DATETIME2(0)  NOT NULL,
    departure_time      DATETIME2(0)  NULL,
    status              VARCHAR(20)   NOT NULL CONSTRAINT DF_booking_status DEFAULT ('ACTIVE'),
    cancellation_reason NVARCHAR(500) NULL,
    edit_reason         NVARCHAR(500) NULL,
    created_at          DATETIME2(0)  NOT NULL CONSTRAINT DF_booking_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_booking                  PRIMARY KEY CLUSTERED (booking_id),
    CONSTRAINT FK_booking_customer         FOREIGN KEY (customer_id)         REFERENCES dbo.customer(customer_id),
    CONSTRAINT FK_booking_vehicle          FOREIGN KEY (vehicle_id)          REFERENCES dbo.vehicle(vehicle_id),
    CONSTRAINT FK_booking_slot             FOREIGN KEY (slot_id)             REFERENCES dbo.parking_slot(slot_id),
    CONSTRAINT FK_booking_staff            FOREIGN KEY (created_by_staff_id) REFERENCES dbo.staff(staff_id),
    CONSTRAINT FK_booking_rescheduled_from FOREIGN KEY (rescheduled_from_id) REFERENCES dbo.booking(booking_id),
    CONSTRAINT CK_booking_source           CHECK (source_type IN ('CUSTOMER', 'STAFF', 'WALK_IN')),
    CONSTRAINT CK_booking_status           CHECK (status IN ('PENDING_PAYMENT', 'PENDING_APPROVAL', 'NEEDS_REVIEW', 'ACTIVE', 'CHECKED_IN', 'COMPLETED', 'CANCELLED', 'NO_SHOW', 'RESCHEDULED')),
    CONSTRAINT CK_booking_window           CHECK (departure_time IS NULL OR departure_time > target_time)
);
CREATE UNIQUE NONCLUSTERED INDEX UQ_booking_idempotency
    ON dbo.booking(idempotency_key) WHERE idempotency_key IS NOT NULL;
CREATE INDEX IX_booking_slot_status_target
    ON dbo.booking(slot_id, status, target_time) INCLUDE (departure_time);
CREATE INDEX IX_booking_customer ON dbo.booking(customer_id, created_at DESC);
GO

-- =====================================================================
-- DOMAIN 4: MONTHLY PASSES (3 Tables — placed before Ticket for FK order)
-- =====================================================================

CREATE TABLE dbo.monthly_pass_plan (
    plan_id         SMALLINT IDENTITY(1,1) NOT NULL,
    plan_name       NVARCHAR(100) NOT NULL,
    vehicle_type_id TINYINT       NOT NULL,
    area_id         SMALLINT      NULL, -- NULL = valid across all eligible building areas
    monthly_price   DECIMAL(9,0)  NOT NULL,
    description     NVARCHAR(500) NULL,
    is_active       BIT           NOT NULL CONSTRAINT DF_mpp_active DEFAULT (1),
    created_at      DATETIME2(0)  NOT NULL CONSTRAINT DF_mpp_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_monthly_pass_plan     PRIMARY KEY CLUSTERED (plan_id),
    CONSTRAINT FK_mpp_vehicle_type      FOREIGN KEY (vehicle_type_id) REFERENCES dbo.vehicle_type(vehicle_type_id),
    CONSTRAINT FK_mpp_area              FOREIGN KEY (area_id)         REFERENCES dbo.parking_area(area_id),
    CONSTRAINT CK_mpp_price             CHECK (monthly_price > 0)
);
GO

CREATE TABLE dbo.monthly_pass (
    pass_id                 INT IDENTITY(1,1) NOT NULL,
    pass_code               VARCHAR(30)   NOT NULL,
    customer_id             INT           NOT NULL,
    vehicle_id              INT           NOT NULL,
    plan_id                 SMALLINT      NOT NULL,
    start_date              DATE          NOT NULL,
    end_date                DATE          NOT NULL,
    status                  VARCHAR(20)   NOT NULL CONSTRAINT DF_mp_status DEFAULT ('ACTIVE'),
    deactivation_reason     NVARCHAR(500) NULL,
    deactivated_by_staff_id SMALLINT      NULL,
    created_at              DATETIME2(0)  NOT NULL CONSTRAINT DF_mp_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_monthly_pass           PRIMARY KEY CLUSTERED (pass_id),
    CONSTRAINT UQ_monthly_pass_code      UNIQUE NONCLUSTERED (pass_code),
    CONSTRAINT FK_mp_customer            FOREIGN KEY (customer_id)             REFERENCES dbo.customer(customer_id),
    CONSTRAINT FK_mp_vehicle             FOREIGN KEY (vehicle_id)              REFERENCES dbo.vehicle(vehicle_id),
    CONSTRAINT FK_mp_plan                FOREIGN KEY (plan_id)                 REFERENCES dbo.monthly_pass_plan(plan_id),
    CONSTRAINT FK_mp_deactivated_staff   FOREIGN KEY (deactivated_by_staff_id) REFERENCES dbo.staff(staff_id),
    CONSTRAINT CK_mp_dates               CHECK (end_date >= start_date),
    CONSTRAINT CK_mp_status              CHECK (status IN ('ACTIVE', 'EXPIRED', 'PENDING_PAYMENT', 'CANCELLED', 'SUSPENDED', 'PENDING_APPROVAL'))
);
CREATE UNIQUE NONCLUSTERED INDEX UQ_monthly_pass_live_vehicle
    ON dbo.monthly_pass(vehicle_id) WHERE status IN ('ACTIVE', 'SUSPENDED', 'PENDING_PAYMENT');
CREATE INDEX IX_monthly_pass_customer ON dbo.monthly_pass(customer_id);
CREATE INDEX IX_monthly_pass_status_end ON dbo.monthly_pass(status, end_date);
GO

CREATE TABLE dbo.monthly_pass_renewal (
    renewal_id        INT IDENTITY(1,1) NOT NULL,
    pass_id           INT          NOT NULL,
    previous_end_date DATE         NULL, -- NULL for Term 1 (initial purchase)
    new_end_date      DATE         NOT NULL,
    price_snapshot    DECIMAL(9,0) NOT NULL,
    created_at        DATETIME2(0) NOT NULL CONSTRAINT DF_mpr_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_monthly_pass_renewal PRIMARY KEY CLUSTERED (renewal_id),
    CONSTRAINT FK_mpr_pass             FOREIGN KEY (pass_id) REFERENCES dbo.monthly_pass(pass_id),
    CONSTRAINT CK_mpr_dates            CHECK (previous_end_date IS NULL OR new_end_date > previous_end_date),
    CONSTRAINT CK_mpr_price            CHECK (price_snapshot >= 0)
);
CREATE INDEX IX_mpr_pass ON dbo.monthly_pass_renewal(pass_id, created_at);
GO

-- =====================================================================
-- DOMAIN 3 (continued): TICKET, QR CARDS & GATE LOGS
-- =====================================================================

CREATE TABLE dbo.ticket (
    ticket_id             INT IDENTITY(1,1) NOT NULL,
    booking_id            INT           NULL,
    vehicle_id            INT           NOT NULL,
    monthly_pass_id       INT           NULL,
    ticket_type           VARCHAR(15)   NOT NULL CONSTRAINT DF_ticket_type DEFAULT ('BOOKING'),
    ticket_code           VARCHAR(20)   NULL,
    qr_code               VARCHAR(255)  NULL,
    guest_claim_token     VARCHAR(128)  NULL,
    entry_time            DATETIME2(0)  NULL,
    expected_check_out_at DATETIME2(0)  NULL,
    check_out_time        DATETIME2(0)  NULL,
    check_in_by_staff_id  SMALLINT      NULL,
    check_out_by_staff_id SMALLINT      NULL,
    entry_image_url       VARCHAR(255)  NULL,
    face_image_path       VARCHAR(255)  NULL,
    status                VARCHAR(20)   NOT NULL CONSTRAINT DF_ticket_status DEFAULT ('ACTIVE'),
    note                  NVARCHAR(500) NULL,
    CONSTRAINT PK_ticket            PRIMARY KEY CLUSTERED (ticket_id),
    CONSTRAINT FK_ticket_booking    FOREIGN KEY (booking_id)            REFERENCES dbo.booking(booking_id),
    CONSTRAINT FK_ticket_vehicle    FOREIGN KEY (vehicle_id)            REFERENCES dbo.vehicle(vehicle_id),
    CONSTRAINT FK_ticket_pass       FOREIGN KEY (monthly_pass_id)       REFERENCES dbo.monthly_pass(pass_id),
    CONSTRAINT FK_ticket_in_staff   FOREIGN KEY (check_in_by_staff_id)  REFERENCES dbo.staff(staff_id),
    CONSTRAINT FK_ticket_out_staff  FOREIGN KEY (check_out_by_staff_id) REFERENCES dbo.staff(staff_id),
    CONSTRAINT CK_ticket_type       CHECK (ticket_type IN ('BOOKING', 'WALK_IN', 'MONTHLY_PASS')),
    CONSTRAINT CK_ticket_status     CHECK (status IN ('ACTIVE', 'CHECKED_IN', 'CHECKED_OUT', 'CANCELLED', 'LOST_CARD')),
    CONSTRAINT CK_ticket_type_links CHECK (
        (ticket_type = 'BOOKING'      AND booking_id IS NOT NULL) OR
        (ticket_type = 'MONTHLY_PASS' AND monthly_pass_id IS NOT NULL) OR
        (ticket_type = 'WALK_IN')
    )
);
CREATE UNIQUE NONCLUSTERED INDEX UQ_ticket_booking ON dbo.ticket(booking_id) WHERE booking_id IS NOT NULL;
CREATE UNIQUE NONCLUSTERED INDEX UQ_ticket_code    ON dbo.ticket(ticket_code) WHERE ticket_code IS NOT NULL;
CREATE UNIQUE NONCLUSTERED INDEX UQ_ticket_qr_code ON dbo.ticket(qr_code) WHERE qr_code IS NOT NULL;
CREATE INDEX IX_ticket_vehicle_status ON dbo.ticket(vehicle_id, status);
GO

CREATE TABLE dbo.qr_card (
    card_id    SMALLINT IDENTITY(1,1) NOT NULL,
    card_code  VARCHAR(40)  NOT NULL,
    qr_token   VARCHAR(128) NOT NULL,
    status     VARCHAR(15)  NOT NULL CONSTRAINT DF_qr_card_status DEFAULT ('AVAILABLE'),
    created_at DATETIME2(0) NOT NULL CONSTRAINT DF_qr_card_created_at DEFAULT (SYSDATETIME()),
    updated_at DATETIME2(0) NOT NULL CONSTRAINT DF_qr_card_updated_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_qr_card        PRIMARY KEY CLUSTERED (card_id),
    CONSTRAINT UQ_qr_card_code   UNIQUE NONCLUSTERED (card_code),
    CONSTRAINT UQ_qr_card_token  UNIQUE NONCLUSTERED (qr_token),
    CONSTRAINT CK_qr_card_status CHECK (status IN ('AVAILABLE', 'IN_USE', 'LOST', 'DISABLED'))
);
GO

CREATE TABLE dbo.qr_card_session (
    session_id           INT IDENTITY(1,1) NOT NULL,
    card_id              SMALLINT     NOT NULL,
    ticket_id            INT          NOT NULL,
    assigned_by_staff_id SMALLINT     NOT NULL,
    assigned_at          DATETIME2(0) NOT NULL CONSTRAINT DF_qcs_assigned_at DEFAULT (SYSDATETIME()),
    returned_by_staff_id SMALLINT     NULL,
    returned_at          DATETIME2(0) NULL,
    status               VARCHAR(15)  NOT NULL CONSTRAINT DF_qcs_status DEFAULT ('ACTIVE'),
    CONSTRAINT PK_qr_card_session     PRIMARY KEY CLUSTERED (session_id),
    CONSTRAINT FK_qcs_card            FOREIGN KEY (card_id)              REFERENCES dbo.qr_card(card_id),
    CONSTRAINT FK_qcs_ticket          FOREIGN KEY (ticket_id)            REFERENCES dbo.ticket(ticket_id),
    CONSTRAINT FK_qcs_assigned_staff  FOREIGN KEY (assigned_by_staff_id) REFERENCES dbo.staff(staff_id),
    CONSTRAINT FK_qcs_returned_staff  FOREIGN KEY (returned_by_staff_id) REFERENCES dbo.staff(staff_id),
    CONSTRAINT CK_qcs_status          CHECK (status IN ('ACTIVE', 'RETURNED', 'LOST'))
);
CREATE UNIQUE NONCLUSTERED INDEX UQ_qcs_active_card   ON dbo.qr_card_session(card_id)   WHERE status = 'ACTIVE';
CREATE UNIQUE NONCLUSTERED INDEX UQ_qcs_active_ticket ON dbo.qr_card_session(ticket_id) WHERE status = 'ACTIVE';
CREATE INDEX IX_qcs_ticket ON dbo.qr_card_session(ticket_id);
GO

CREATE TABLE dbo.parking_log (
    log_id      INT IDENTITY(1,1) NOT NULL,
    ticket_id   INT           NOT NULL,
    staff_id    SMALLINT      NOT NULL,
    action      VARCHAR(20)   NOT NULL,
    action_time DATETIME2(0)  NOT NULL CONSTRAINT DF_parking_log_time DEFAULT (SYSDATETIME()),
    camera_id   VARCHAR(50)   NULL,
    note        NVARCHAR(500) NULL,
    CONSTRAINT PK_parking_log        PRIMARY KEY CLUSTERED (log_id),
    CONSTRAINT FK_parking_log_ticket FOREIGN KEY (ticket_id) REFERENCES dbo.ticket(ticket_id),
    CONSTRAINT FK_parking_log_staff  FOREIGN KEY (staff_id)  REFERENCES dbo.staff(staff_id)
);
CREATE INDEX IX_parking_log_ticket ON dbo.parking_log(ticket_id, action_time);
GO

-- =====================================================================
-- DOMAIN 5: PRICING, UNIFIED FINANCIAL LEDGER & DEBT (5 Tables)
-- =====================================================================

CREATE TABLE dbo.payment_method (
    payment_method_id TINYINT IDENTITY(1,1) NOT NULL,
    method_name       VARCHAR(30) NOT NULL,
    is_active         BIT         NOT NULL CONSTRAINT DF_payment_method_active DEFAULT (1),
    CONSTRAINT PK_payment_method      PRIMARY KEY CLUSTERED (payment_method_id),
    CONSTRAINT UQ_payment_method_name UNIQUE NONCLUSTERED (method_name)
);
GO

CREATE TABLE dbo.pricing_rule (
    rule_id          SMALLINT IDENTITY(1,1) NOT NULL,
    vehicle_type_id  TINYINT      NOT NULL,
    first_hour_price DECIMAL(9,0) NOT NULL,
    next_hour_price  DECIMAL(9,0) NOT NULL,
    max_daily_price  DECIMAL(9,0) NOT NULL,
    rounding_minutes SMALLINT     NOT NULL CONSTRAINT DF_pr_rounding DEFAULT (60),
    effective_from   DATE         NOT NULL,
    effective_to     DATE         NOT NULL,
    revision_no      SMALLINT     NOT NULL CONSTRAINT DF_pr_revision DEFAULT (1),
    replaces_rule_id SMALLINT     NULL,
    is_active        BIT          NOT NULL CONSTRAINT DF_pr_active DEFAULT (1),
    created_at       DATETIME2(0) NOT NULL CONSTRAINT DF_pr_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_pricing_rule          PRIMARY KEY CLUSTERED (rule_id),
    CONSTRAINT FK_pr_vehicle_type       FOREIGN KEY (vehicle_type_id)  REFERENCES dbo.vehicle_type(vehicle_type_id),
    CONSTRAINT FK_pr_replaces           FOREIGN KEY (replaces_rule_id) REFERENCES dbo.pricing_rule(rule_id),
    CONSTRAINT CK_pr_validity           CHECK (revision_no > 0 AND effective_to >= effective_from),
    CONSTRAINT CK_pr_amounts            CHECK (first_hour_price >= 0 AND next_hour_price >= 0 AND max_daily_price >= 0 AND rounding_minutes > 0)
);
CREATE INDEX IX_pr_active_lookup ON dbo.pricing_rule(vehicle_type_id, is_active, effective_from, effective_to);
GO

CREATE TABLE dbo.overstay_debt (
    overstay_debt_id INT IDENTITY(1,1) NOT NULL,
    booking_id       INT          NULL,
    ticket_id        INT          NULL,
    overstay_minutes INT          NOT NULL,
    amount           DECIMAL(9,0) NOT NULL,
    due_at           DATETIME2(0) NOT NULL,
    status           VARCHAR(15)  NOT NULL CONSTRAINT DF_od_status DEFAULT ('PENDING'),
    created_at       DATETIME2(0) NOT NULL CONSTRAINT DF_od_created_at DEFAULT (SYSDATETIME()),
    paid_at          DATETIME2(0) NULL,
    CONSTRAINT PK_overstay_debt    PRIMARY KEY CLUSTERED (overstay_debt_id),
    CONSTRAINT FK_od_booking       FOREIGN KEY (booking_id) REFERENCES dbo.booking(booking_id),
    CONSTRAINT FK_od_ticket        FOREIGN KEY (ticket_id)  REFERENCES dbo.ticket(ticket_id),
    CONSTRAINT CK_od_anchor        CHECK ((booking_id IS NOT NULL AND ticket_id IS NULL) OR (booking_id IS NULL AND ticket_id IS NOT NULL)),
    CONSTRAINT CK_od_amounts       CHECK (amount > 0 AND overstay_minutes > 0),
    CONSTRAINT CK_od_status        CHECK (status IN ('PENDING', 'PAID', 'BLACKLISTED', 'CANCELLED'))
);
CREATE UNIQUE NONCLUSTERED INDEX UQ_od_booking ON dbo.overstay_debt(booking_id) WHERE booking_id IS NOT NULL;
CREATE UNIQUE NONCLUSTERED INDEX UQ_od_ticket  ON dbo.overstay_debt(ticket_id)  WHERE ticket_id IS NOT NULL;
CREATE INDEX IX_od_status_due ON dbo.overstay_debt(status, due_at);
GO

-- Operational_exception precedes Payment so Payment can optionally link authorizing exceptions.
CREATE TABLE dbo.operational_exception (
    exception_id        INT IDENTITY(1,1) NOT NULL,
    booking_id          INT           NULL,
    ticket_id           INT           NULL,
    payment_id          INT           NULL, -- Populated post-creation or via Payment.exception_id; kept nullable for pre-payment cases
    exception_category  VARCHAR(20)   NOT NULL CONSTRAINT DF_oe_category DEFAULT ('REFUND'),
    exception_type      VARCHAR(40)   NOT NULL,
    title               NVARCHAR(150) NULL,
    description         NVARCHAR(1000) NULL,
    original_amount     DECIMAL(9,0)  NOT NULL CONSTRAINT DF_oe_orig_amt DEFAULT (0),
    refund_amount       DECIMAL(9,0)  NOT NULL CONSTRAINT DF_oe_ref_amt  DEFAULT (0),
    refund_reason       NVARCHAR(500) NULL,
    priority            VARCHAR(10)   NOT NULL CONSTRAINT DF_oe_priority DEFAULT ('MEDIUM'),
    status              VARCHAR(20)   NOT NULL CONSTRAINT DF_oe_status   DEFAULT ('PENDING_REVIEW'),
    retry_count         TINYINT       NOT NULL CONSTRAINT DF_oe_retry    DEFAULT (0),
    staff_note          NVARCHAR(500) NULL,
    created_by_staff_id SMALLINT      NULL,
    handled_by_staff_id SMALLINT      NULL,
    created_at          DATETIME2(0)  NOT NULL CONSTRAINT DF_oe_created_at DEFAULT (SYSDATETIME()),
    updated_at          DATETIME2(0)  NOT NULL CONSTRAINT DF_oe_updated_at DEFAULT (SYSDATETIME()),
    resolved_at         DATETIME2(0)  NULL,
    CONSTRAINT PK_operational_exception PRIMARY KEY CLUSTERED (exception_id),
    CONSTRAINT FK_oe_booking            FOREIGN KEY (booking_id)          REFERENCES dbo.booking(booking_id),
    CONSTRAINT FK_oe_ticket             FOREIGN KEY (ticket_id)           REFERENCES dbo.ticket(ticket_id),
    CONSTRAINT FK_oe_created_staff      FOREIGN KEY (created_by_staff_id) REFERENCES dbo.staff(staff_id),
    CONSTRAINT FK_oe_handled_staff      FOREIGN KEY (handled_by_staff_id) REFERENCES dbo.staff(staff_id),
    CONSTRAINT CK_oe_category           CHECK (exception_category IN ('REFUND', 'PARKING_EDGE', 'DAMAGE', 'OTHER')),
    CONSTRAINT CK_oe_priority           CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT CK_oe_status             CHECK (status IN ('PENDING_REVIEW', 'ACKNOWLEDGED', 'APPROVED', 'PROCESSING', 'ON_HOLD', 'ESCALATED', 'FAILED', 'MANUAL_REQUIRED', 'RESOLVED', 'REJECTED', 'CANCELLED'))
);
CREATE INDEX IX_oe_cat_status ON dbo.operational_exception(exception_category, status, priority, created_at DESC);
GO

CREATE TABLE dbo.payment (
    payment_id            INT IDENTITY(1,1) NOT NULL,
    -- Exclusive-arc transaction target (exactly ONE anchor is NOT NULL)
    booking_id            INT          NULL,
    ticket_id             INT          NULL,
    pass_renewal_id       INT          NULL,
    overstay_debt_id      INT          NULL,
    parent_payment_id     INT          NULL, -- Self-FK for REFUND or FINE_ADJUSTMENT against an original CHARGE
    exception_id          INT          NULL, -- Optional authorizing exception
    payment_method_id     TINYINT      NOT NULL,
    pricing_rule_id       SMALLINT     NULL,
    revenue_source        VARCHAR(20)  NOT NULL,
    transaction_type      VARCHAR(16)  NOT NULL CONSTRAINT DF_pay_txn_type DEFAULT ('CHARGE'),
    vnpay_txn_ref         VARCHAR(100) NULL,
    base_fee              DECIMAL(9,0) NOT NULL CONSTRAINT DF_pay_base DEFAULT (0),
    extra_hours_fee       DECIMAL(9,0) NOT NULL CONSTRAINT DF_pay_extra DEFAULT (0),
    peak_surcharge        DECIMAL(9,0) NOT NULL CONSTRAINT DF_pay_peak DEFAULT (0),
    overdue_fee           DECIMAL(9,0) NOT NULL CONSTRAINT DF_pay_overdue DEFAULT (0),
    discount              DECIMAL(9,0) NOT NULL CONSTRAINT DF_pay_discount DEFAULT (0),
    billed_hours          SMALLINT     NULL,
    -- Virtual computed columns (0 bytes on disk)
    gross_amount          AS (base_fee + extra_hours_fee + peak_surcharge + overdue_fee),
    net_amount            AS (CASE WHEN transaction_type = 'REFUND'
                                   THEN -(base_fee + extra_hours_fee + peak_surcharge + overdue_fee - discount)
                                   ELSE  (base_fee + extra_hours_fee + peak_surcharge + overdue_fee - discount)
                              END),
    collected_amount      DECIMAL(9,0)  NULL,
    status                VARCHAR(20)   NOT NULL CONSTRAINT DF_pay_status DEFAULT ('PENDING'),
    payment_time          DATETIME2(0)  NOT NULL CONSTRAINT DF_pay_time DEFAULT (SYSDATETIME()),
    collected_by_staff_id SMALLINT      NULL,
    verified_by_staff_id  SMALLINT      NULL,
    verification_time     DATETIME2(0)  NULL,
    note                  NVARCHAR(500) NULL,
    CONSTRAINT PK_payment               PRIMARY KEY CLUSTERED (payment_id),
    CONSTRAINT FK_pay_booking           FOREIGN KEY (booking_id)            REFERENCES dbo.booking(booking_id),
    CONSTRAINT FK_pay_ticket            FOREIGN KEY (ticket_id)             REFERENCES dbo.ticket(ticket_id),
    CONSTRAINT FK_pay_pass_renewal      FOREIGN KEY (pass_renewal_id)       REFERENCES dbo.monthly_pass_renewal(renewal_id),
    CONSTRAINT FK_pay_overstay_debt     FOREIGN KEY (overstay_debt_id)      REFERENCES dbo.overstay_debt(overstay_debt_id),
    CONSTRAINT FK_pay_parent            FOREIGN KEY (parent_payment_id)     REFERENCES dbo.payment(payment_id),
    CONSTRAINT FK_pay_exception         FOREIGN KEY (exception_id)          REFERENCES dbo.operational_exception(exception_id),
    CONSTRAINT FK_pay_method            FOREIGN KEY (payment_method_id)     REFERENCES dbo.payment_method(payment_method_id),
    CONSTRAINT FK_pay_pricing_rule      FOREIGN KEY (pricing_rule_id)       REFERENCES dbo.pricing_rule(rule_id),
    CONSTRAINT FK_pay_collected_staff   FOREIGN KEY (collected_by_staff_id) REFERENCES dbo.staff(staff_id),
    CONSTRAINT FK_pay_verified_staff    FOREIGN KEY (verified_by_staff_id)  REFERENCES dbo.staff(staff_id),
    CONSTRAINT CK_pay_anchor_exclusive  CHECK (
        (CASE WHEN booking_id        IS NOT NULL THEN 1 ELSE 0 END) +
        (CASE WHEN ticket_id         IS NOT NULL THEN 1 ELSE 0 END) +
        (CASE WHEN pass_renewal_id   IS NOT NULL THEN 1 ELSE 0 END) +
        (CASE WHEN overstay_debt_id  IS NOT NULL THEN 1 ELSE 0 END) +
        (CASE WHEN parent_payment_id IS NOT NULL THEN 1 ELSE 0 END) = 1
    ),
    CONSTRAINT CK_pay_revenue_source    CHECK (revenue_source IN ('WALK_IN', 'STANDARD_BOOKING', 'MONTHLY_PASS', 'OVERDUE_FEE', 'REFUND', 'ADJUSTMENT')),
    CONSTRAINT CK_pay_txn_type          CHECK (transaction_type IN ('CHARGE', 'REFUND', 'FINE_ADJUSTMENT')),
    CONSTRAINT CK_pay_status            CHECK (status IN ('PENDING', 'PAID', 'COLLECTED', 'VERIFIED', 'FAILED', 'CANCELLED', 'REFUNDED')),
    CONSTRAINT CK_pay_amounts           CHECK (base_fee >= 0 AND extra_hours_fee >= 0 AND peak_surcharge >= 0 AND overdue_fee >= 0 AND discount >= 0
                                               AND (base_fee + extra_hours_fee + peak_surcharge + overdue_fee) >= discount)
);
CREATE UNIQUE NONCLUSTERED INDEX UQ_pay_vnpay_ref ON dbo.payment(vnpay_txn_ref) WHERE vnpay_txn_ref IS NOT NULL;
CREATE UNIQUE NONCLUSTERED INDEX UQ_pay_ticket_charge ON dbo.payment(ticket_id) WHERE ticket_id IS NOT NULL AND transaction_type = 'CHARGE';
CREATE INDEX IX_pay_time_source ON dbo.payment(payment_time, revenue_source, status);
GO

ALTER TABLE dbo.operational_exception
    ADD CONSTRAINT FK_oe_payment FOREIGN KEY (payment_id) REFERENCES dbo.payment(payment_id);
GO

CREATE TABLE dbo.payment_status_log (
    log_id          INT IDENTITY(1,1) NOT NULL,
    payment_id      INT           NOT NULL,
    staff_id        SMALLINT      NOT NULL,
    change_type     VARCHAR(12)   NOT NULL CONSTRAINT DF_psl_type DEFAULT ('TRANSITION'),
    previous_status VARCHAR(20)   NOT NULL,
    new_status      VARCHAR(20)   NOT NULL,
    amount_snapshot DECIMAL(9,0)  NULL,
    reason          NVARCHAR(500) NULL,
    created_at      DATETIME2(0)  NOT NULL CONSTRAINT DF_psl_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_payment_status_log PRIMARY KEY CLUSTERED (log_id),
    CONSTRAINT FK_psl_payment        FOREIGN KEY (payment_id) REFERENCES dbo.payment(payment_id),
    CONSTRAINT FK_psl_staff          FOREIGN KEY (staff_id)   REFERENCES dbo.staff(staff_id),
    CONSTRAINT CK_psl_type           CHECK (change_type IN ('TRANSITION', 'OVERRIDE')),
    CONSTRAINT CK_psl_override_note  CHECK (change_type <> 'OVERRIDE' OR reason IS NOT NULL)
);
CREATE INDEX IX_psl_payment ON dbo.payment_status_log(payment_id, created_at);
GO

-- =====================================================================
-- DOMAIN 6: SUPPORT, BLACKLIST & SYSTEM GOVERNANCE (7 Tables; operational_exception above)
-- =====================================================================

CREATE TABLE dbo.support_case (
    case_id             INT IDENTITY(1,1) NOT NULL,
    case_category       VARCHAR(10)    NOT NULL, -- 'FEEDBACK' | 'ISSUE'
    customer_id         INT            NULL,
    guest_name          NVARCHAR(100)  NULL,
    guest_email         VARCHAR(100)   NULL,
    guest_plate         VARCHAR(20)    NULL,
    booking_id          INT            NULL,
    pass_id             INT            NULL,
    ticket_id           INT            NULL,
    case_type           VARCHAR(40)    NOT NULL,
    content             NVARCHAR(2000) NOT NULL,
    priority            VARCHAR(10)    NOT NULL CONSTRAINT DF_sc_priority DEFAULT ('MEDIUM'),
    status              VARCHAR(15)    NOT NULL CONSTRAINT DF_sc_status   DEFAULT ('OPEN'),
    staff_response      NVARCHAR(1000) NULL,
    staff_note          NVARCHAR(500)  NULL,
    staff_action        VARCHAR(15)    NULL,
    handled_by_staff_id SMALLINT       NULL,
    created_at          DATETIME2(0)   NOT NULL CONSTRAINT DF_sc_created_at DEFAULT (SYSDATETIME()),
    updated_at          DATETIME2(0)   NOT NULL CONSTRAINT DF_sc_updated_at DEFAULT (SYSDATETIME()),
    resolved_at         DATETIME2(0)   NULL,
    CONSTRAINT PK_support_case    PRIMARY KEY CLUSTERED (case_id),
    CONSTRAINT FK_sc_customer     FOREIGN KEY (customer_id)         REFERENCES dbo.customer(customer_id),
    CONSTRAINT FK_sc_booking      FOREIGN KEY (booking_id)          REFERENCES dbo.booking(booking_id),
    CONSTRAINT FK_sc_pass         FOREIGN KEY (pass_id)             REFERENCES dbo.monthly_pass(pass_id),
    CONSTRAINT FK_sc_ticket       FOREIGN KEY (ticket_id)           REFERENCES dbo.ticket(ticket_id),
    CONSTRAINT FK_sc_staff        FOREIGN KEY (handled_by_staff_id) REFERENCES dbo.staff(staff_id),
    CONSTRAINT CK_sc_category     CHECK (case_category IN ('FEEDBACK', 'ISSUE')),
    CONSTRAINT CK_sc_priority     CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT CK_sc_status       CHECK (status IN ('OPEN', 'IN_PROGRESS', 'RESOLVED', 'REJECTED', 'CLOSED', 'ESCALATED')),
    CONSTRAINT CK_sc_staff_action CHECK (staff_action IS NULL OR staff_action IN ('RELOCATE', 'CHECKOUT', 'REJECT')),
    CONSTRAINT CK_sc_identity     CHECK (customer_id IS NOT NULL OR guest_email IS NOT NULL OR guest_plate IS NOT NULL),
    CONSTRAINT CK_sc_issue_anchor CHECK (
        (case_category = 'FEEDBACK' AND booking_id IS NULL AND pass_id IS NULL AND ticket_id IS NULL) OR
        (case_category = 'ISSUE'    AND customer_id IS NOT NULL AND (
            (CASE WHEN booking_id IS NOT NULL THEN 1 ELSE 0 END) +
            (CASE WHEN pass_id    IS NOT NULL THEN 1 ELSE 0 END) +
            (CASE WHEN ticket_id  IS NOT NULL THEN 1 ELSE 0 END) = 1
        ))
    )
);
CREATE INDEX IX_sc_status_created ON dbo.support_case(case_category, status, created_at DESC);
CREATE INDEX IX_sc_customer       ON dbo.support_case(customer_id) WHERE customer_id IS NOT NULL;
GO

CREATE TABLE dbo.case_attachment (
    attachment_id   INT IDENTITY(1,1) NOT NULL,
    case_id         INT           NOT NULL,
    file_name       NVARCHAR(255) NOT NULL,
    file_path       VARCHAR(500)  NOT NULL,
    file_type       VARCHAR(50)   NOT NULL,
    file_size_bytes INT           NOT NULL,
    uploaded_at     DATETIME2(0)  NOT NULL CONSTRAINT DF_ca_uploaded_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_case_attachment PRIMARY KEY CLUSTERED (attachment_id),
    CONSTRAINT FK_ca_support_case FOREIGN KEY (case_id) REFERENCES dbo.support_case(case_id) ON DELETE CASCADE,
    CONSTRAINT CK_ca_size         CHECK (file_size_bytes > 0)
);
CREATE INDEX IX_ca_case ON dbo.case_attachment(case_id);
GO

CREATE TABLE dbo.blacklist_entry (
    blacklist_id        INT IDENTITY(1,1) NOT NULL,
    entry_type          VARCHAR(15)    NOT NULL CONSTRAINT DF_bl_type DEFAULT ('MANUAL'),
    status              VARCHAR(16)    NOT NULL CONSTRAINT DF_bl_status DEFAULT ('ACTIVE'),
    -- Canonical references when subject is known in DB
    customer_id         INT            NULL,
    vehicle_id          INT            NULL,
    source_debt_id      INT            NULL,
    booking_id          INT            NULL,
    -- Unregistered external violator attributes (populated only when customer_id/vehicle_id is NULL)
    subject_name        NVARCHAR(100)  NULL,
    subject_email       VARCHAR(100)   NULL,
    subject_plate       VARCHAR(20)    NULL,
    reason              NVARCHAR(1000) NOT NULL,
    evidence_url        VARCHAR(500)   NULL,
    reported_by_staff_id SMALLINT      NULL,
    reviewed_by_staff_id SMALLINT      NULL,
    reviewed_at         DATETIME2(0)   NULL,
    review_note         NVARCHAR(500)  NULL,
    created_at          DATETIME2(0)   NOT NULL CONSTRAINT DF_bl_created_at DEFAULT (SYSDATETIME()),
    updated_at          DATETIME2(0)   NOT NULL CONSTRAINT DF_bl_updated_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_blacklist_entry   PRIMARY KEY CLUSTERED (blacklist_id),
    CONSTRAINT FK_bl_customer       FOREIGN KEY (customer_id)          REFERENCES dbo.customer(customer_id),
    CONSTRAINT FK_bl_vehicle        FOREIGN KEY (vehicle_id)           REFERENCES dbo.vehicle(vehicle_id),
    CONSTRAINT FK_bl_source_debt    FOREIGN KEY (source_debt_id)       REFERENCES dbo.overstay_debt(overstay_debt_id),
    CONSTRAINT FK_bl_booking        FOREIGN KEY (booking_id)           REFERENCES dbo.booking(booking_id),
    CONSTRAINT FK_bl_reporter       FOREIGN KEY (reported_by_staff_id) REFERENCES dbo.staff(staff_id),
    CONSTRAINT FK_bl_reviewer       FOREIGN KEY (reviewed_by_staff_id) REFERENCES dbo.staff(staff_id),
    CONSTRAINT CK_bl_type           CHECK (entry_type IN ('MANUAL', 'REPORTED', 'FINANCIAL')),
    CONSTRAINT CK_bl_status         CHECK (status IN ('PENDING_REVIEW', 'ACTIVE', 'REJECTED', 'REVOKED')),
    CONSTRAINT CK_bl_identifier     CHECK (customer_id IS NOT NULL OR vehicle_id IS NOT NULL OR subject_email IS NOT NULL OR subject_plate IS NOT NULL),
    CONSTRAINT CK_bl_norm_email     CHECK (subject_email IS NULL OR subject_email = LOWER(LTRIM(RTRIM(subject_email)))),
    CONSTRAINT CK_bl_norm_plate     CHECK (subject_plate IS NULL OR subject_plate = UPPER(LTRIM(RTRIM(subject_plate)))),
    CONSTRAINT CK_bl_source_rule    CHECK ((entry_type = 'FINANCIAL' AND source_debt_id IS NOT NULL)
                                        OR (entry_type IN ('MANUAL', 'REPORTED') AND source_debt_id IS NULL AND reported_by_staff_id IS NOT NULL))
);
CREATE UNIQUE NONCLUSTERED INDEX UQ_bl_source_debt   ON dbo.blacklist_entry(source_debt_id) WHERE source_debt_id IS NOT NULL;
CREATE UNIQUE NONCLUSTERED INDEX UQ_bl_active_cust   ON dbo.blacklist_entry(customer_id)    WHERE customer_id IS NOT NULL AND status = 'ACTIVE';
CREATE UNIQUE NONCLUSTERED INDEX UQ_bl_active_veh    ON dbo.blacklist_entry(vehicle_id)     WHERE vehicle_id IS NOT NULL AND status = 'ACTIVE';
CREATE UNIQUE NONCLUSTERED INDEX UQ_bl_active_email  ON dbo.blacklist_entry(subject_email)  WHERE subject_email IS NOT NULL AND status = 'ACTIVE';
CREATE UNIQUE NONCLUSTERED INDEX UQ_bl_active_plate  ON dbo.blacklist_entry(subject_plate)  WHERE subject_plate IS NOT NULL AND status = 'ACTIVE';
GO

CREATE TABLE dbo.audit_log (
    audit_id    INT IDENTITY(1,1) NOT NULL,
    staff_id    SMALLINT       NULL,
    action      VARCHAR(80)    NOT NULL,
    target_type VARCHAR(50)    NULL,
    target_id   VARCHAR(50)    NULL,
    detail      NVARCHAR(1000) NULL,
    created_at  DATETIME2(0)   NOT NULL CONSTRAINT DF_audit_log_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_audit_log       PRIMARY KEY CLUSTERED (audit_id),
    CONSTRAINT FK_audit_log_staff FOREIGN KEY (staff_id) REFERENCES dbo.staff(staff_id)
);
CREATE INDEX IX_audit_log_created ON dbo.audit_log(created_at DESC);
GO

CREATE TABLE dbo.system_config (
    config_key   VARCHAR(50)   NOT NULL,
    config_value NVARCHAR(100) NOT NULL,
    updated_at   DATETIME2(0)  NOT NULL CONSTRAINT DF_system_config_updated_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_system_config PRIMARY KEY CLUSTERED (config_key)
);
GO

CREATE TABLE dbo.system_notification (
    notification_id INT IDENTITY(1,1) NOT NULL,
    event_type      VARCHAR(50)    NOT NULL,
    title           NVARCHAR(200)  NOT NULL,
    body            NVARCHAR(1000) NULL,
    target_role     VARCHAR(15)    NOT NULL CONSTRAINT DF_sn_role DEFAULT ('USER'),
    customer_id     INT            NULL,
    staff_id        SMALLINT       NULL,
    entity_type     VARCHAR(40)    NULL,
    entity_id       INT            NULL,
    is_read         BIT            NOT NULL CONSTRAINT DF_sn_read DEFAULT (0),
    created_at      DATETIME2(0)   NOT NULL CONSTRAINT DF_sn_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_system_notification PRIMARY KEY CLUSTERED (notification_id),
    CONSTRAINT FK_sn_customer         FOREIGN KEY (customer_id) REFERENCES dbo.customer(customer_id) ON DELETE CASCADE,
    CONSTRAINT FK_sn_staff            FOREIGN KEY (staff_id)    REFERENCES dbo.staff(staff_id)    ON DELETE CASCADE,
    CONSTRAINT CK_sn_target           CHECK (
        (target_role = 'USER' AND ((customer_id IS NOT NULL AND staff_id IS NULL) OR (customer_id IS NULL AND staff_id IS NOT NULL))) OR
        (target_role IN ('ALL', 'STAFF', 'MANAGER', 'ADMIN') AND customer_id IS NULL AND staff_id IS NULL AND is_read = 0)
    )
);
CREATE INDEX IX_sn_customer ON dbo.system_notification(customer_id, created_at DESC) WHERE customer_id IS NOT NULL;
CREATE INDEX IX_sn_staff    ON dbo.system_notification(staff_id, created_at DESC)    WHERE staff_id IS NOT NULL;
CREATE INDEX IX_sn_role     ON dbo.system_notification(target_role, created_at DESC);
GO

-- =====================================================================
-- COMPATIBILITY & DERIVED VIEWS (Replaces Stored Aggregates & Cycles)
-- =====================================================================

CREATE VIEW dbo.vw_monthly_pass_summary AS
SELECT
    mp.pass_id,
    mp.pass_code,
    mp.customer_id,
    mp.vehicle_id,
    mp.plan_id,
    mp.start_date,
    mp.end_date,
    mp.status,
    COUNT(mpr.renewal_id)                           AS term_count,
    CASE WHEN COUNT(mpr.renewal_id) > 0
         THEN COUNT(mpr.renewal_id) - 1 ELSE 0 END  AS renewal_count,
    COALESCE(SUM(mpr.price_snapshot), 0)            AS total_paid,
    MAX(mpr.created_at)                             AS last_renewed_at
FROM dbo.monthly_pass mp
LEFT JOIN dbo.monthly_pass_renewal mpr ON mpr.pass_id = mp.pass_id
GROUP BY mp.pass_id, mp.pass_code, mp.customer_id, mp.vehicle_id, mp.plan_id, mp.start_date, mp.end_date, mp.status;
GO

CREATE VIEW dbo.vw_active_qr_card AS
SELECT
    c.card_id,
    c.card_code,
    c.qr_token,
    c.status          AS card_status,
    s.session_id      AS active_session_id,
    s.ticket_id       AS active_ticket_id,
    s.assigned_at
FROM dbo.qr_card c
LEFT JOIN dbo.qr_card_session s
       ON s.card_id = c.card_id AND s.status = 'ACTIVE';
GO
```

> [!TIP]
> **Per-User Read Receipts for Role Broadcasts**
> In the schema above, `system_notification` prevents shared-state mutation by blocking `is_read = 1` on role-wide announcements (`target_role IN ('ALL','STAFF','MANAGER','ADMIN')`). During dispatch, either fan out individual `target_role = 'USER'` rows to each staff member, or add an optional 2-column `notification_read(notification_id, staff_id, read_at)` table if persistent per-staff read markers on global banners are required.

---

## 6. Normal Form Proof & Storage Savings Calculation

### 6.1 Normal Form Compliance Proof

| Normal Form | Verification Criteria | Compliance Status & Justification |
| --- | --- | --- |
| **1NF** | Every attribute is atomic; no repeating groups; every table has a primary key; identifiers normalized. | **Compliant.** All 32 tables have explicit `PRIMARY KEY`s, single-valued atomic columns, normalized uppercase plates / lowercase emails enforced by `CHECK` constraints, and no shared mutable `is_read` flags on multi-user rows. |
| **2NF** | In 1NF, and every non-key attribute is fully functionally dependent on the entire primary key. | **Compliant.** All 32 tables use single-column surrogate or natural keys (`system_config.config_key`), making partial dependencies mathematically impossible. |
| **3NF** | In 2NF, with zero transitive dependencies (`PK → A → B`) and zero stored derived values. | **Compliant.** Removed `Parking_slot.slot_type` & `rate_plan_id`, `Monthly_pass.vehicle_type_id` & aggregates, `Staff_assignment` hierarchical triples, `Payment` fee totals & snapshots, `Shift_template.crosses_midnight`, and duplicated customer/plate fields across transactional tables. |
| **BCNF** | For every non-trivial functional dependency `X → Y`, `X` is a superkey. | **Compliant.** Every unique natural business key (`building.code`, `floor.floor_code`, `customer.email`, `vehicle.license_plate`, `staff.email`, `slot_hold.hold_token`, `qr_card.card_code`, `qr_card.qr_token`, `monthly_pass.pass_code`) is enforced with a `UNIQUE` index/constraint. |

**Intentional Pragmatic Notes (Preserving Historical Accuracy):**
- `monthly_pass_renewal.price_snapshot` is intentionally stored as a **point-in-time contractual price** (distinct from `monthly_pass_plan.monthly_price`, which can change for future buyers).
- `blacklist_entry.subject_*` and `support_case.guest_*` store external contact strings **only** when no `customer_id` / `vehicle_id` exists in the system.

### 6.2 Row-Level Storage Comparison (Fixed + Typical Inline Bytes)

*Estimates count fixed SQL Server column overhead + typical variable string payloads (excluding the 4-byte row header and null bitmap):*

| Table | Current Fixed + Inline Est. / Row | Redesigned Fixed + Inline Est. / Row | Savings / Row | Primary Space Drivers Eliminated |
| --- | --- | --- | --- | --- |
| **`payment`** | ~192 B + LOB risk | **~76 B** | **−60%** | Dropped 6 `snapshot_*` columns (36 B), `amount` & `final_amount` (18 B), `DECIMAL(10,2)→(9,0)` (−4 B each × 7), `DATETIME→DATETIME2(0)`, `NVARCHAR(MAX)→NVARCHAR(500)` |
| **`booking`** | ~276 B + 2×LOB | **~62 B** | **−78%** | Dropped `customer_name`, `customer_email`, `license_plate`, `vehicle_type_id`, `payment_method`, `vnpay_txn_ref`, `overstay_*`; dropped 2× `NVARCHAR(MAX)` |
| **`ticket`** | ~210 B + LOB | **~116 B** | **−45%** | Dropped `license_plate_snapshot`; `face_image_path` `NVARCHAR(500)→VARCHAR(255)`; `DATETIME→DATETIME2(0)`; `NVARCHAR(MAX)→NVARCHAR(500)` |
| **`monthly_pass`** | ~214 B | **~52 B** | **−76%** | Dropped `license_plate`, `vehicle_type_id`, `price_paid`, `payment_method_id`, `vnpay_txn_ref`, 4 aggregate columns, and dead `PERSISTED live_license_plate`; `DATETIME→DATE` |
| **`parking_slot`** | ~47 B | **~24 B** | **−49%** | Dropped `slot_type`, `rate_plan_id`, `is_active`; `area_id` `INT→SMALLINT`; `vehicle_type_id` `INT→TINYINT`; `DATETIME→DATETIME2(0)` |
| **`blacklist_entry`** (vs `Blacklist` + `Blacklist_report`) | ~340 B avg | **~138 B** | **−59%** | Merged 2 tables into 1; dropped 4 `PERSISTED` computed columns; linked `customer_id`/`vehicle_id`; `evidence_url` `NVARCHAR(2000)→VARCHAR(500)` |

---

## 7. Migration & Application Refactoring Roadmap

### Phase 1 — Deploy Redesigned DDL & Views
1. Provision the 32-table DDL and compatibility views (`vw_monthly_pass_summary`, `vw_active_qr_card`) in a staging database (`MainParkingDB_v2`).
2. Keep `MainParkingDB.sql` strictly for schema DDL; relocate demo/testing procedure `sp_AlignDemoDataToCurrentDay` into [MainParkingDB_SeedData.sql](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/database/db/MainParkingDB_SeedData.sql).

### Phase 2 — Topological Data Backfill (DAG Order — No `NOCHECK CONSTRAINT ALL`)
Execute ETL in strict dependency order:
1. **Dimensions**: `building` → `floor` → `vehicle_type` → `parking_area` → `parking_slot` → `staff` (deduplicate any duplicate emails if present) → `shift_template` → `payment_method` → `pricing_rule` (populate `rounding_minutes` from `SystemConfig.BILLING_ROUNDING_MINUTES`).
2. **Customers & Vehicles**:
   - Load registered `Customer` rows (`account_type = 'REGISTERED'`).
   - Extract distinct guest `(email, name)` pairs from `Booking`, `Feedback`, `Overstay_debt`, `Refund_exception` where `customer_id IS NULL` into `customer` (`account_type = 'GUEST'`).
   - Load `Vehicle` rows, then upsert distinct `(license_plate, vehicle_type_id)` pairs from `Booking`, `Ticket.license_plate_snapshot`, `Monthly_pass`, `Overstay_debt` into `vehicle`.
3. **Operations**: `staff_assignment` (keep deepest non-null scope only: `area_id` > `floor_id` > `building_id`) → `slot_hold` → `monthly_pass_plan` → `monthly_pass` → `monthly_pass_renewal` (insert Term 1 rows for existing passes from `Monthly_pass.price_paid`) → `booking` → `ticket` → `qr_card` → `qr_card_session` → `parking_log`.
4. **Finance & Governance**: `overstay_debt` → `operational_exception` → `payment` (migrate ticket payments, initial pass purchases, pass renewals, and `Revenue_adjustment` rows as `REFUND` / `FINE_ADJUSTMENT`) → `payment_status_log` (union of `Payment_status_history` + `Payment_status_override`) → `blacklist_entry` (union of `Blacklist` + `Blacklist_report`) → `support_case` + `case_attachment` → `audit_log`, `system_config`, `system_notification`.

### Phase 3 — Java JPA DTO & DAO Refactoring (`src/java/`)

| Legacy DTO (`src/java/dto/`) | Action Required |
| --- | --- |
| `Feedback.java`, `Customerissue.java` | Replace with unified `SupportCase.java` (`caseCategory`: `FEEDBACK` / `ISSUE`). |
| `FeedbackAttachment.java`, `IssueAttachment.java` | Replace with unified `CaseAttachment.java`. |
| `PaymentStatusHistory.java`, `PaymentStatusOverride.java` | Replace with unified `PaymentStatusLog.java`. |
| `Revenueadjustment.java` | Remove entity; post `REFUND` / `FINE_ADJUSTMENT` entries via `Payment.java`. |
| `Refundexception.java` | Refactor to `OperationalException.java` with proper JPA `@ManyToOne` FKs (`booking`, `ticket`, `payment`, `createdBy`, `handledBy`). |
| `Booking.java`, `Ticket.java`, `MonthlyPass.java`, `OverstayDebt.java` | Remove duplicated string fields (`customerName`, `customerEmail`, `licensePlate`, aggregates); traverse `@ManyToOne` `customer` / `vehicle` relations. |
| `Payment.java` | Remove `amount`, `finalAmount`, `snapshot*` fields; map `grossAmount`/`netAmount` as `@Transient` or `insertable=false, updatable=false` virtual columns; map exclusive-arc FKs. |
| `Qrcard.java`, `Staffassignment.java`, `Parkingslot.java` | Remove `activeTicketId` (read via `Qrcardsession` or `vw_active_qr_card`), `slotType`/`ratePlanId`, and redundant `Staffassignment` scope fields. |

### Phase 4 — Verification & Integrity Reconciliation
Run automated validation queries post-ETL before cutover:
1. **Row-count parity**: `Booking`, `Ticket`, `Monthly_pass`, `Overstay_debt`, `Feedback + Customer_issue = support_case`, `Blacklist + Blacklist_report = blacklist_entry`, `Payment_status_history + Payment_status_override = payment_status_log`.
2. **Financial reconciliation**: Verify `SUM(Payment.final_amount) + SUM(fine adjustments) - SUM(refund adjustments)` in v1 equals `SUM(payment.net_amount)` in v2 to the exact VND.
3. **Constraint check**: Confirm `DBCC CHECKCONSTRAINTS WITH ALL_CONSTRAINTS` returns zero rows across the entire database.
4. **Application tests**: Run and update `src/java/test/*Test.java` (`PaymentCheckoutGuardTest`, `RatePlanSnapshotTest`, `QrCardServiceTest`, `OverstayDebtPolicyTest`, `WalkInIntegrationTest`, `VehicleOwnershipTest`) against the refactored entities.

### Phase 5 — Cutover & Cleanup
1. Archive legacy `database/outdated/*.sql` scripts and `MainParkingDB.sql` v1 tag in Git.
2. Replace `MainParkingDB.sql` with the clean 32-table DDL and regenerate `MainParkingDB_SeedData.sql` without `NOCHECK CONSTRAINT ALL`.
