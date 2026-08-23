# Implementation Guide: Booking, Availability & Parking Sessions

**Scope owner:** you (per task handoff)
**Depends on:** Vehicle/Owner model, Building → Floor → Parking_area → Parking_slot hierarchy, Vehicle_type (existence only — not pricing logic)
**Hands off to:** Khanh (charge/fee calculation), reads `Ticket`/`Booking` status + timestamps

> **⚠️ Adapted for the actual codebase (2026-08-12).** This is not a greenfield design — the project already runs on **MS SQL Server 2019** with EclipseLink JPA. The `Booking` + `Ticket` + `Parking_log` three-table model already exists. This guide describes what remains to build or refine *on top of* what's already there. Where a feature is already implemented, this guide says so explicitly.

---

## 0. Current State & Suggested Build Order

### 0.1 What Already Exists

| Feature | Status | Location |
|---|---|---|
| `Booking` table with overlap-based slot conflict check | ✅ Done | `BookingJpaController.createAdvanceBooking()` |
| Transaction-safe booking (UPDLOCK/HOLDLOCK on slot row) | ✅ Done | Same method — blacklist, no-show, vehicle, slot checks all in one TX |
| Walk-in check-in (Booking + Ticket + QR card assignment) | ✅ Done | `WalkInJpaController.createAndCheckIn()` |
| Booking check-in (`active` → `occupied` transition) | ✅ Done | `BookingJpaController.checkIn()` |
| Checkout (`occupied` → `completed`, validates payment first) | ✅ Done | `BookingJpaController.checkOut()` |
| No-show sweep (background scheduler, every 60s) | ✅ Done | `BookingExpirationScheduler` (ServletContextListener) |
| Overstay columns (`overstay_minutes`, `overstay_penalty`) | ✅ Columns exist | `Booking` table |
| Slot hold mechanism | ✅ Done | `Slot_hold` table + `Slothold` entity |
| Idempotency key (walk-in dedup) | ✅ Done | `idempotency_key` column on `Booking` |
| Config values: grace period, buffer, max bookings, no-show limits | ✅ Done | `SystemConfig` table |
| `Ticket` table (entry/exit times, QR, vehicle snapshot, check-in/out staff) | ✅ Done | Core physical-session record |
| `Parking_log` table (audit trail of staff actions) | ✅ Done | Append-only event log |

### 0.2 What Still Needs Building

1. **Overstay auto-detection sweep** — columns exist but no automated sweep populates them
2. **Reschedule/change flow** — no endpoint or transaction logic yet
3. **`expected_check_out_at` on Ticket** — column does not exist; needs adding for overstay detection
4. **Buffer-aware availability in the public search/pre-booking view** — the current overlap query in `createAdvanceBooking` doesn't apply `BOOKING_UI_BUFFER_MINUTES`
5. **Early-arrival policy enforcement** — no check exists
6. **Tests** for concurrency edge cases (Section 7)
7. **Handoff doc finalization** with Khanh

### 0.3 Build Order (remaining work)

1. Add `expected_check_out_at` column to `Ticket` (migration script)
2. Add `rescheduled_from_id` column to `Booking` (migration script)
3. Refine the overlap query to incorporate `BOOKING_UI_BUFFER_MINUTES` config
4. Build reschedule transaction (reuses overlap check)
5. Build overstay sweep (reuses existing `BookingExpirationScheduler` pattern)
6. Add early-arrival policy check to `checkIn()`
7. Tests for every gap case from Section 7
8. Handoff doc for Khanh

---

## 1. Data Model (Actual — already in production)

### 1.1 `Booking` (existing table — `dbo.Booking`)

> **Database:** MS SQL Server 2019  \
> **ORM:** EclipseLink JPA  \
> **Entity:** `dto.Booking`  \
> **DAO:** `dao.BookingJpaController`

| Field | Type | Notes |
|---|---|---|
| `booking_id` | INT IDENTITY PK | Auto-increment |
| `customer_name` | NVARCHAR(100) | Denormalized for walk-in/bookings without accounts |
| `customer_phone` | VARCHAR(15) | Required |
| `customer_email` | VARCHAR(100) | Nullable |
| `license_plate` | VARCHAR(20) | Denormalized; normalized for conflict checks |
| `vehicle_type_id` | FK → `Vehicle_type` | Required |
| `slot_id` | FK → `Parking_slot` | Required |
| `target_time` | DATETIME | Arrival time (half-open interval start) |
| `departure_time` | DATETIME | Expected departure (half-open interval end, nullable) |
| `overstay_minutes` | INT | DEFAULT 0 — populated by overstay sweep |
| `overstay_penalty` | DECIMAL(10,2) | DEFAULT 0 — populated by overstay sweep |
| `created_at` | DATETIME | DEFAULT GETDATE() |
| `status` | VARCHAR(20) | See 2.1 — CHECK constraint not yet enforced at DB level |
| `payment_method` | VARCHAR(20) | `Cash`, `VNPay` |
| `vnpay_txn_ref` | VARCHAR(50) | VNPay transaction reference, nullable |
| `cancellation_reason` | NVARCHAR(MAX) | e.g. `No-show: 15 min grace expired` |
| `edit_reason` | NVARCHAR(MAX) | Staff justification for manual edits |
| `source_type` | VARCHAR(20) | `CUSTOMER`, `STAFF`, `WALK_IN` — CHECK constraint exists |
| `created_by_staff_id` | FK → `Staff`, nullable | Set when staff creates the booking |
| `idempotency_key` | VARCHAR(100), nullable | Walk-in dedup |
| `customer_id` | FK → `Customer`, nullable | Linked account (null for unauthenticated guests) |

**Indexes:**
- `PK_Booking` CLUSTERED on `booking_id`
- The overlap query uses `(slot_id, status, target_time, departure_time)` — consider adding a nonclustered index on `(slot_id, status, target_time) INCLUDE (departure_time)` if performance becomes an issue.

### 1.2 `Ticket` (existing table — serves as the physical "parking session")

> **Entity:** `dto.Ticket`  \
> **DAO:** `dao.TicketJpaController`

| Field | Type | Notes |
|---|---|---|
| `ticket_id` | INT IDENTITY PK | |
| `booking_id` | FK → `Booking`, nullable | Null for pure walk-ins (in practice always populated) |
| `vehicle_id` | FK → `Vehicle`, nullable | |
| `check_in_by` | FK → `Staff`, nullable | Staff who performed check-in |
| `entry_time` | DATETIME, nullable | Actual entry timestamp |
| `entry_image_url` | VARCHAR(255) | License plate camera snapshot |
| `license_plate_snapshot` | VARCHAR(20) | Plate as read at entry |
| `qr_code` | VARCHAR(255) | Generated QR, unique |
| `qr_token` | VARCHAR(255) | QR payload token |
| `status` | VARCHAR(20) | `ACTIVE`, `COMPLETED` |
| `ticket_type` | VARCHAR(20) | `BOOKING`, `WALK_IN` |
| `monthly_pass_id` | FK → `Monthly_pass`, nullable | |
| `check_out_time` | DATETIME, nullable | Actual exit timestamp |
| `check_out_by` | FK → `Staff`, nullable | |
| `note` | NVARCHAR(MAX) | |

**Column to add:**
| `expected_check_out_at` | DATETIME, nullable | Copied from `Booking.departure_time` on check-in; used by overstay sweep |

### 1.3 `Parking_log` (existing — audit trail, not a session table)

| Field | Type | Notes |
|---|---|---|
| `log_id` | INT IDENTITY PK | |
| `ticket_id` | FK → `Ticket` | |
| `staff_id` | FK → `Staff` | |
| `action` | VARCHAR(20) | e.g. `check-in`, `check-out` |
| `action_time` | DATETIME | DEFAULT GETDATE() |
| `camera_id` | VARCHAR(50) | Nullable |
| `note` | NVARCHAR(MAX) | |

### 1.4 `Slot_hold` (existing — temporary slot reservation before booking)

| Field | Type | Notes |
|---|---|---|
| `slot_hold_id` | INT IDENTITY PK | |
| `slot_id` | INT | |
| `hold_token` | VARCHAR(255) | Opaque token for the UX to present |
| `arrival_time` | DATETIME | |
| `departure_time` | DATETIME | |
| `hold_until` | DATETIME | Expiry of the hold itself |
| `status` | VARCHAR(20) | `active`, `consumed`, `expired` |
| `created_at` | DATETIME | |
| `release_reason` | VARCHAR(255) | Nullable |

**Why `Ticket` instead of a new `ParkingSession` table:** The existing `Ticket` table already tracks physical occupancy (entry/exit times, vehicle snapshot, linked booking, check-in/out staff). Payments already link to `ticket_id`. Creating a new `ParkingSession` table would require migrating every `Payment` FK and breaking the frontend. Extend `Ticket` with `expected_check_out_at` instead of introducing a parallel table.

---

## 2. Status Values (actual — already in use)

### 2.1 `Booking.status`

```
active             -- Confirmed, counts toward availability (equivalent to APPROVED)
pending-approval   -- Created but awaiting staff approval (blocks slot? → check SystemConfig or team policy)
occupied           -- Vehicle physically present (checked in)
needs-review       -- Flagged for staff attention (e.g. plate mismatch)
expired            -- No-show: grace period expired without check-in
canceled           -- Customer or staff cancelled before check-in
completed          -- Checked out normally
```

**Availability-blocking statuses:** `active`, `occupied`, `pending-approval`, `needs-review` — these are the statuses checked in the overlap query.

### 2.2 `Ticket.status`

```
ACTIVE      -- Vehicle currently in the slot (maps to Booking.status = 'occupied')
COMPLETED   -- Checked out (set at checkout)
```

### 2.3 Overdue (computed, not stored)

A Ticket/Booking is overdue when: `Booking.status = 'occupied' AND Ticket.status = 'ACTIVE' AND COALESCE(Ticket.expected_check_out_at, Booking.departure_time) < GETDATE()`.

For cheap dashboard queries, run the overstay sweep (Section 6.2) to populate `Booking.overstay_minutes` and `Booking.overstay_penalty` — no separate `OVERDUE` status needed.

---

## 3. Availability Check

This is the function everything else calls. Keep it pure (no writes) so it can be reused both for pre-booking search and for the transaction-time re-check.

> **Already partially implemented** in `BookingJpaController.createAdvanceBooking()` — the overlap query exists but does not yet apply the configurable buffer (`BOOKING_UI_BUFFER_MINUTES`). This section describes the refined version.

### 3.1 Signature (Java)

```java
boolean isSlotAvailable(int slotId, Date requestedStart, Date requestedEnd,
                        int bufferBeforeMinutes, int bufferAfterMinutes,
                        Integer excludeBookingId)
```

`excludeBookingId` is needed for reschedule flows (ignoring the booking being modified).

### 3.2 Logic (MS SQL Server)

A slot is unavailable if either of these is true:

**(a) An occupied booking already claims the slot:**
```sql
SELECT 1 FROM dbo.Booking WITH (UPDLOCK, HOLDLOCK)
WHERE slot_id = ?
  AND LOWER(LTRIM(RTRIM(status))) IN ('active','occupied','pending-approval','needs-review')
  AND target_time < ?                          -- existing.target < new.end
  AND COALESCE(departure_time, DATEADD(hour, 2, target_time)) > ?  -- existing.end > new.start
  AND booking_id <> COALESCE(?, -1)            -- excludeBookingId (reschedule)
```

This is the overlap formula — `existing.target < new.end AND new.start < existing.end` — with buffer folded into the requested window rather than into stored data, so buffer changes don't require rewriting existing bookings.

**(b) Walk-in overlap guard for "right now" bookings:**
```sql
-- A walk-in that is 'occupied' and hasn't departed yet blocks the slot.
-- This is already covered by (a) since walk-ins create Booking rows with status='occupied'
-- and departure_time = DATEADD(hour, 2, target_time) (or the actual expected checkout).
-- No separate query needed.
```

### 3.3 Buffer Source

Buffer values come from `SystemConfig` (already seeded):

| Config Key | Default | Meaning |
|---|---|---|
| `BOOKING_LEAD_MINUTES` | `15` | Minimum minutes between booking creation and target_time |
| `BOOKING_UI_BUFFER_MINUTES` | `5` | Buffer applied to overlap queries to prevent back-to-back bookings |

The overlap query should add `BOOKING_UI_BUFFER_MINUTES` to the requested window.

### 3.4 Full Refined Query (MS SQL)

```sql
-- Parameter placeholders: @slotId, @reqStart, @reqEnd, @bufferMin, @excludeId
SELECT COUNT(1) FROM dbo.Booking WITH (UPDLOCK, HOLDLOCK)
WHERE slot_id = @slotId
  AND LOWER(LTRIM(RTRIM(status))) IN ('active','occupied','pending-approval','needs-review')
  AND booking_id <> COALESCE(@excludeId, -1)
  AND target_time < DATEADD(minute, @bufferMin, @reqEnd)
  AND DATEADD(minute, -@bufferMin, @reqStart) < COALESCE(departure_time, DATEADD(hour, 2, target_time))
```

If `COUNT > 0`, the slot is unavailable.

---

## 4. Transaction-Safe Booking Creation

> **Already implemented** in `BookingJpaController.createAdvanceBooking()`. This section documents the existing pattern and describes the reschedule flow that still needs building.

### 4.1 Existing Pattern (MS SQL Server)

The existing code uses `WITH (UPDLOCK, HOLDLOCK)` table hints inside a JPA transaction:

```java
// In BookingJpaController.createAdvanceBooking():
EntityManager em = getEntityManager();
em.getTransaction().begin();

// 1. Blacklist check
Number blacklistMatches = (Number) em.createNativeQuery(
    "SELECT COUNT(1) FROM dbo.Blacklist WITH (UPDLOCK, HOLDLOCK) WHERE ...")
    .getSingleResult();

// 2. No-show check (unless staff-created)
// 3. Active booking count limit
// 4. Vehicle overlap check (license plate, time window)
// 5. Consume slot hold if present
// 6. Slot conflict double-check (WITH UPDLOCK, HOLDLOCK)
// 7. INSERT INTO dbo.Booking ... OUTPUT INSERTED.booking_id
// 8. UPDATE dbo.Parking_slot SET status = 'Reserved' if target within 30 min

em.getTransaction().commit();
```

`UPDLOCK` + `HOLDLOCK` in SQL Server is the equivalent of `SELECT ... FOR UPDATE` in PostgreSQL/MySQL — it takes an update lock on the matched rows and holds it until the transaction completes, serializing concurrent booking attempts for the same slot.

### 4.2 Defense in Depth (Already Present)

The existing approach is already defense-in-depth:
- **Application-level:** The overlap `SELECT` with `UPDLOCK, HOLDLOCK` prevents races.
- **Idempotency key:** `idempotency_key` on walk-ins prevents duplicate submissions.
- **Slot status sync:** After insert, `Parking_slot.status` is set to `'Reserved'` for near-term bookings.

SQL Server does **not** support `EXCLUDE USING gist` (that's PostgreSQL-only). The existing combination of `UPDLOCK, HOLDLOCK` + application-level conflict checks is the correct approach for this platform.

### 4.3 Reschedule / Change Flow (NEW — needs building)

First, add the `rescheduled_from_id` column to `Booking`:
```sql
ALTER TABLE dbo.Booking ADD rescheduled_from_id INT NULL;
ALTER TABLE dbo.Booking ADD CONSTRAINT FK_Booking_RescheduledFrom
    FOREIGN KEY (rescheduled_from_id) REFERENCES dbo.Booking(booking_id);
```

Then the reschedule transaction:
```java
// In BookingJpaController:
public int rescheduleBooking(int oldBookingId, int newSlotId,
                              Date newTargetTime, Date newDepartureTime, String reason) {
    EntityManager em = getEntityManager();
    em.getTransaction().begin();
    
    // 1. Lock and validate old booking
    Booking old = em.find(Booking.class, oldBookingId);
    if (old == null || !isReschedulable(old.getStatus())) {
        em.getTransaction().rollback();
        return -1;
    }
    
    // 2. Run overlap check with excludeBookingId = oldBookingId
    //    (reuse the query from Section 3.4)
    
    // 3. Mark old booking canceled with reschedule reason
    old.setStatus("canceled");
    old.setCancellationReason("Rescheduled: " + reason);
    if (old.getSlotId() != null && "Reserved".equalsIgnoreCase(old.getSlotId().getStatus())) {
        old.getSlotId().setStatus("Empty");
    }
    
    // 4. Create new booking linked to old
    Booking neu = new Booking();
    // ... copy customer/vehicle data from old ...
    neu.setTargetTime(newTargetTime);
    neu.setDepartureTime(newDepartureTime);
    neu.setRescheduledFromId(oldBookingId);
    em.persist(neu);
    
    em.getTransaction().commit();
    return neu.getBookingId();
}
```

Don't reuse a previous search result — always re-run the overlap check inside the transaction.

---

## 5. Check-In / Checkout Flows

### 5.1 Walk-in check-in (✅ Already Implemented)

> **Location:** `WalkInJpaController.createAndCheckIn()`  
> **Endpoint:** `POST /api/v1/walk-ins` (WalkInController)

The existing flow atomically creates a `Booking` (source_type='WALK_IN', status='occupied') + `Ticket` (ticket_type='WALK_IN') + assigns a QR card + writes a `Parking_log` entry:

```
BEGIN TRANSACTION
  -- 1. Idempotency key check
  -- 2. Blacklist check (email + license plate)
  -- 3. Lock QR card row (AVAILABLE → IN_USE)
  -- 4. Lock slot row (WITH UPDLOCK, HOLDLOCK, ROWLOCK) + validate empty + vehicle type match
  -- 5. Vehicle plate conflict check
  -- 6. Find-or-create Customer, find-or-update Vehicle
  -- 7. INSERT Booking (status='occupied', source_type='WALK_IN', target_time=GETDATE(),
  --                    departure_time=DATEADD(hour, 2, GETDATE()))
  -- 8. INSERT Ticket (status='ACTIVE', ticket_type='WALK_IN', entry_time=GETDATE())
  -- 9. INSERT Parking_log (action='check-in')
  -- 10. INSERT QR_card_session
COMMIT
```

The walk-in creates a `Booking` row (not going "straight to a session") so that the overlap query in Section 3 catches walk-in occupied slots without special-casing.

### 5.2 Booking check-in (✅ Already Implemented)

> **Location:** `BookingJpaController.checkIn()`  
> **Endpoint:** `POST /api/v1/bookings/checkin` (BookingAPIController)

Existing flow:
```
BEGIN TRANSACTION
  fetch booking; assert status = 'active'
  assert slot status IN ('Reserved', 'Empty')
  UPDATE booking SET status = 'occupied'
  UPDATE parking_slot SET status = 'Occupied'
  -- A Ticket row should already exist from booking creation;
  -- if not, create one with entry_time = GETDATE()
COMMIT
```

**Missing: early-arrival policy.** Add this check before the transition:
```java
// In checkIn(), before status change:
Date now = new Date();
long earlyWindowMs = Long.parseLong(
    systemConfigDao.getValue("BOOKING_EARLY_ARRIVAL_MINUTES") != null
        ? systemConfigDao.getValue("BOOKING_EARLY_ARRIVAL_MINUTES") : "15"
) * 60L * 1000L;
if (booking.getTargetTime().getTime() - now.getTime() > earlyWindowMs) {
    return rollback(em, "TOO_EARLY", "Cannot check in more than "
        + (earlyWindowMs / 60000) + " minutes before target time.");
}
```
Add `BOOKING_EARLY_ARRIVAL_MINUTES` to `SystemConfig` (default 15).

**Missing: `expected_check_out_at` population.** After `Ticket` gets the new column, set it during check-in:
```sql
UPDATE dbo.Ticket SET expected_check_out_at = (
    SELECT departure_time FROM dbo.Booking WHERE booking_id = ?
) WHERE booking_id = ?
```

If the vehicle presented at check-in doesn't match the booking's license plate, reject and route to the staff exception flow (`LicensePlateOcrController`) — don't silently substitute the vehicle.

### 5.3 Checkout (✅ Already Implemented)

> **Location:** `BookingJpaController.checkOut()`  
> **Endpoint:** `POST /api/v1/bookings/checkout` (BookingAPIController)

Existing flow:
```
BEGIN TRANSACTION
  fetch booking; assert status = 'occupied'
  validate payment is Verified (via Ticket → Payment lookup, or active MonthlyPass)
  UPDATE booking SET status = 'completed'
  UPDATE parking_slot SET status = 'Empty'
  UPDATE ticket SET status = 'COMPLETED', check_out_time = GETDATE()
COMMIT
```

**Missing: overstay flagging at checkout.** After setting `check_out_time`, run the overstay check and populate `Booking.overstay_minutes` and `Booking.overstay_penalty`:
```sql
-- After checkout, if overdue:
UPDATE dbo.Booking
SET overstay_minutes = DATEDIFF(minute,
        COALESCE((SELECT expected_check_out_at FROM dbo.Ticket WHERE booking_id = ?),
                  departure_time),
        GETDATE())
WHERE booking_id = ?
  AND COALESCE((SELECT expected_check_out_at FROM dbo.Ticket WHERE booking_id = ?),
                departure_time) < GETDATE()
```

Keep fee computation out of this function entirely — this task's job is to hand off correct timestamps and status, not to price anything (see Section 8, handoff contract).

---

## 6. No-Show and Overstay Handling

### 6.1 No-show sweep (✅ Already Implemented)

> **Location:** `BookingExpirationScheduler` (ServletContextListener, runs every 60s)  
> **DAO method:** `BookingJpaController.expireAbandonedPayments()` (for VNPay) + the `ExpirationTask` inner class

The existing sweep uses `GRACE_PERIOD_MINUTES` from `SystemConfig` (default 30). It marks bookings as `'expired'` with `cancellation_reason = 'No-show: <N> min grace expired'`.

Existing logic (adapting to MS SQL):
```sql
UPDATE dbo.Booking
SET status = 'expired',
    cancellation_reason = CONCAT('No-show: ',
        CAST(DATEDIFF(minute, target_time, GETDATE()) AS VARCHAR), ' min grace expired')
WHERE LOWER(LTRIM(RTRIM(status))) IN ('active', 'pending-approval')
  AND target_time < DATEADD(minute, -CAST(ISNULL(
      (SELECT config_value FROM dbo.SystemConfig WHERE config_key = 'GRACE_PERIOD_MINUTES'),
      '30') AS INT), GETDATE())
  AND NOT EXISTS (
      SELECT 1 FROM dbo.Ticket t
      WHERE t.booking_id = dbo.Booking.booking_id
        AND LOWER(LTRIM(RTRIM(t.status))) = 'active'
  )
```

The slot is implicitly released because `'expired'` is excluded from the availability-blocking statuses in Section 3.2.

### 6.2 Overstay detection (Columns exist — sweep needs building)

The `Booking` table already has `overstay_minutes` and `overstay_penalty` columns, but no automated sweep populates them. Build a companion scheduled task (or extend `BookingExpirationScheduler`):

```sql
-- Run on the same schedule as the no-show sweep (every 60s)
UPDATE dbo.Booking
SET overstay_minutes = DATEDIFF(minute,
        COALESCE(t.expected_check_out_at, b.departure_time),
        GETDATE()),
    overstay_penalty = 0  -- placeholder; Khanh's calculator fills the real value
FROM dbo.Booking b
JOIN dbo.Ticket t ON t.booking_id = b.booking_id
WHERE LOWER(LTRIM(RTRIM(b.status))) = 'occupied'
  AND LOWER(LTRIM(RTRIM(t.status))) = 'active'
  AND COALESCE(t.expected_check_out_at, b.departure_time) < GETDATE()
  AND (b.overstay_minutes = 0  -- only update rows that changed
       OR DATEDIFF(minute, COALESCE(t.expected_check_out_at, b.departure_time), GETDATE()) > b.overstay_minutes)
```

**Critical invariant:** An overdue session still blocks the slot in the availability check (Section 3.2) — `status = 'occupied'` is still in the blocking set. The overstay sweep does **not** auto-checkout; only an explicit checkout call closes it.

---

## 7. Test Plan (maps to Scope Doc §9, item 4–5)

Write these as actual automated tests (JUnit + in-memory H2 or a dedicated test DB), not manual QA notes.

| # | Case | Assertion |
|---|---|---|
| 1 | Two bookings on the same slot with overlapping intervals (e.g. 09:00–11:00 and 10:30–12:00) | Second booking is rejected (return code -1) |
| 2 | Two bookings on the same slot, back-to-back with no gap (e.g. 09:00–10:00 and 10:00–11:00), buffer = 0 | Both succeed (half-open interval, no overlap) |
| 3 | Same as #2 but `BOOKING_UI_BUFFER_MINUTES` = 10 | Second booking is rejected |
| 4 | Two concurrent requests for the same slot/overlapping time, fired simultaneously | Exactly one succeeds, one gets a conflict error — no double booking |
| 5 | Booking with `target_time` = 09:00, `GRACE_PERIOD_MINUTES` = 15, no check-in by 09:15 | Status flips to `'expired'`; slot becomes available for others |
| 6 | Vehicle checks in late but within grace period | Check-in succeeds normally |
| 7 | Occupied booking with `Ticket.expected_check_out_at` in the past, no checkout yet | Overstay sweep populates `overstay_minutes`; a new booking attempt on that slot is rejected while status is `'occupied'` |
| 8 | Attempt to book a slot that currently has an `'occupied'` walk-in booking (source_type='WALK_IN') | Rejected — walk-in Booking rows with status='occupied' block the slot via the overlap query |
| 9 | Reschedule a booking to a new time that conflicts with a different existing booking | Rejected, old booking untouched (status stays `'active'`) |
| 10 | Reschedule a booking to a new time that's free | Old booking → `'canceled'` with `cancellation_reason LIKE 'Rescheduled:%'`; new booking created with `rescheduled_from_id` linking back; both in one transaction |
| 11 | Check-in attempted more than `BOOKING_EARLY_ARRIVAL_MINUTES` before `target_time` | Rejected with `TOO_EARLY` error |
| 12 | Vehicle at check-in has different license plate than booking | Rejected; routed to `APPROVE_VEHICLE_CHANGE` staff flow |

---

## 8. Handoff Contract for Khanh (Charge Calculation)

Khanh's pricing work needs to read, not write, the following from this module:

- `Ticket.entry_time`, `Ticket.check_out_time` (or `GETDATE()` if still `'ACTIVE'`) — actual duration
- `Ticket.expected_check_out_at` vs `Ticket.check_out_time` — whether/how much overdue time to charge
- `Booking.source_type` — which revenue bucket the payment belongs to (`CUSTOMER`, `STAFF`, `WALK_IN`)
- `Booking.status = 'expired'` with `cancellation_reason LIKE 'No-show:%'` — whether a no-show penalty/refund applies (policy itself is Khanh's/finance's call, this module only exposes the fact)
- `Booking.slot_id` → `Parking_slot.area_id` → `Parking_area.vehicle_type_id` → `Vehicle_type` + `Pricing_rules` for rate lookup (existing facility data, all already available)
  - *Note (2026-08-23):* `Pricing_rules` is now simplified to first_hour_price / next_hour_price / max_daily_price with one active rule per vehicle type (day-type and time-window columns were dropped). `Vehicle_type.price_per_hour/price_per_day` no longer exist — all rate lookups go through `Pricing_rules`.
- `Booking.overstay_minutes` — populated by the overstay sweep (Section 6.2); Khanh's calculator uses this + `Pricing_rules` to fill `overstay_penalty`

This module should **never** write to `Payment` or compute a fee amount — only expose clean, correct status/timestamp data. Confirm this boundary with Khanh before finalizing the `expected_check_out_at` migration so field names line up.

---

## 9. Open Items & Migration Scripts Needed

### 9.1 Migration Scripts Required

Run these in order before building the new features:

```sql
-- 1. Add expected_check_out_at to Ticket
IF COL_LENGTH('dbo.Ticket', 'expected_check_out_at') IS NULL
    ALTER TABLE dbo.Ticket ADD expected_check_out_at DATETIME NULL;

-- 2. Add rescheduled_from_id to Booking
IF COL_LENGTH('dbo.Booking', 'rescheduled_from_id') IS NULL
BEGIN
    ALTER TABLE dbo.Booking ADD rescheduled_from_id INT NULL;
    ALTER TABLE dbo.Booking ADD CONSTRAINT FK_Booking_RescheduledFrom
        FOREIGN KEY (rescheduled_from_id) REFERENCES dbo.Booking(booking_id);
END

-- 3. Add early-arrival config
IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'BOOKING_EARLY_ARRIVAL_MINUTES')
    INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('BOOKING_EARLY_ARRIVAL_MINUTES', '15');

-- 4. (Optional) Add index for the overlap query if performance testing shows it's needed
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_Booking_Slot_Status_Target' AND object_id = OBJECT_ID('dbo.Booking'))
    CREATE INDEX IX_Booking_Slot_Status_Target ON dbo.Booking(slot_id, status, target_time) INCLUDE (departure_time);
```

### 9.2 Existing SystemConfig Keys (already seeded)

| Key | Default | Used By |
|---|---|---|
| `GRACE_PERIOD_MINUTES` | `30` | No-show sweep |
| `BOOKING_LEAD_MINUTES` | `15` | Minimum advance booking window |
| `BOOKING_UI_BUFFER_MINUTES` | `5` | Overlap query buffer |
| `MAX_ACTIVE_BOOKINGS_PER_USER` | `5` | Booking limit check |
| `NO_SHOW_LIMIT` | `3` | No-show block threshold |
| `NO_SHOW_WINDOW_DAYS` | `30` | No-show lookback window |
| `FREE_CANCELLATION_MINUTES` | `60` | Free cancellation window |
| `MAX_OVERDUE_DAYS` | `7` | Maximum overdue days (for Khanh's pricing) |

### 9.3 Policy Questions Still Open

Carried over from the scope doc (§10) — confirm before finalizing constants:

- Buffer duration: currently 5 min globally (`BOOKING_UI_BUFFER_MINUTES`). Should it vary by vehicle type?
- Grace period: currently 30 min (`GRACE_PERIOD_MINUTES`). Is 30 min the final value?
- Does `pending-approval` block availability? (Currently: yes, it's in the blocking set.)
- Early-arrival policy: currently defaulting to 15 min (`BOOKING_EARLY_ARRIVAL_MINUTES`). Final value?

Until confirmed, these are configurable via `SystemConfig` — no code changes needed to adjust them.
