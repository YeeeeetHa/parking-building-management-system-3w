# Booking, Availability & Parking Sessions — Implementation Report

**Date:** 2026-08-12  
**Scope:** Booking overlap prevention, check-in/checkout, no-show handling, overstay detection, and reschedule flow.

---

## 1. What Was Implemented

### 1.1 Database Migration (`database/db/2026-08-12_booking_session_overstay_enrichment.sql`)

Added three new columns/configs and one performance index:

| Change | Table | Purpose |
|---|---|---|
| `expected_check_out_at` (DATETIME, nullable) | `Ticket` | Stores the expected departure copied from `Booking.departure_time` at check-in; used by the overstay sweep |
| `rescheduled_from_id` (INT, self-referencing FK) | `Booking` | Links a rescheduled booking back to its original, enabling audit trail |
| `BOOKING_EARLY_ARRIVAL_MINUTES` (default: `15`) | `SystemConfig` | Controls how early a vehicle can check in before its `target_time` |
| `IX_Booking_Slot_Status_Target` (nonclustered index) | `Booking` | Speeds up the overlap/availability query on `(slot_id, status, target_time) INCLUDE (departure_time)` |

### 1.2 Entity Changes

**`dto.Booking`** — added `rescheduledFromId` field with getter/setter.

**`dto.Ticket`** — added `expectedCheckOutAt` field with getter/setter.

### 1.3 BookingJpaController Changes

| Method | What Changed |
|---|---|
| `createAdvanceBooking()` | Slot overlap query now applies `BOOKING_TURNAROUND_BUFFER_MINUTES` buffer to the requested window (was: no buffer; now: `target_time < DATEADD(minute, buffer, departureTime)`) |
| `checkIn()` | Added **early-arrival policy gate** — rejects check-in if `now` is more than `BOOKING_EARLY_ARRIVAL_MINUTES` before `target_time`. Added **`expected_check_out_at` population** — copies `Booking.departure_time` into `Ticket.expected_check_out_at`. |
| `checkOut()` | Added **overstay flagging** — after completing the booking, runs a native UPDATE that populates `overstay_minutes` using `COALESCE(Ticket.expected_check_out_at, Booking.departure_time)`. |
| `markOverstayBookings()` | **Rewritten** from JPQL loop to a single native SQL UPDATE that joins `Ticket` and uses `COALESCE(t.expected_check_out_at, b.departure_time)` for accurate overstay calculation. Runs every 60s via the existing scheduler. |
| `rescheduleBooking()` (NEW) | Atomically cancels an old booking and creates a new one with `rescheduled_from_id` link. Re-runs the buffer-aware overlap check inside the transaction. |
| `isReschedulable()` (NEW) | Helper — returns true for `active` and `pending-approval` statuses. |

### 1.4 BookingAPIController Changes

| Change | Details |
|---|---|
| New endpoint: `PUT /api/v1/bookings/reschedule` | Manager-only. Accepts `bookingId`, `newSlotId`, `newTargetTime`, `newDepartureTime`, and `reason`. Returns the old and new booking IDs. |

---

## 2. How the Logic Works

### 2.1 Booking Creation with Buffer-Aware Overlap Prevention

When a booking is created (via `createAdvanceBooking`), the system runs this check inside a single transaction with `UPDLOCK, HOLDLOCK` on the `Booking` table:

```
For the requested slot, is there any existing booking where:
  - status is 'active', 'occupied', 'pending-approval', or 'needs-review'
  - AND existing.target_time < (requested.departure_time + BUFFER)
  - AND (requested.target_time - BUFFER) < existing.departure_time
```

The buffer (`BOOKING_TURNAROUND_BUFFER_MINUTES`, default 5 min) prevents back-to-back bookings with zero gap. Two bookings at 10:00–11:00 and 11:00–12:00 on the same slot would be **rejected** if buffer > 0.

> **Naming note:** This overlap buffer was previously read from `BOOKING_UI_BUFFER_MINUTES`, which was confusing because that key also drives the customer-facing lead-time message. It has now been split — `BOOKING_UI_BUFFER_MINUTES` controls only the UI completion buffer, while the dedicated `BOOKING_TURNAROUND_BUFFER_MINUTES` controls the backend overlap check.

**User-facing behavior:** The slot map now reflects buffer-aware availability — slots that would be blocked by the buffer appear as "Reserved" (yellow) on the map. Additionally, when you click **Continue** after selecting a slot, the system re-validates availability before letting you proceed to the details page. If the slot was taken in the meantime (or would be blocked by the buffer), you'll see a clear, user-friendly message explaining why and what to do next.

### 2.2 Early-Arrival Check at Check-In

When staff checks in a booking (`checkIn`):

1. Validates the booking status is `active`
2. **NEW:** Checks if `now` is more than `BOOKING_EARLY_ARRIVAL_MINUTES` (default 15) before `target_time`
   - If yes → rejects with `TOO_EARLY` error
   - If no → proceeds
3. Validates the slot is `Reserved` or `Empty`
4. Sets booking status → `occupied`, slot status → `Occupied`
5. **NEW:** Copies `Booking.departure_time` into `Ticket.expected_check_out_at`

### 2.3 Overstay Detection (Two-Pronged)

**Continuous sweep (every 60s):** The `BookingExpirationScheduler` calls `markOverstayBookings()`, which runs:

```sql
UPDATE Booking
SET overstay_minutes = DATEDIFF(minute,
      COALESCE(t.expected_check_out_at, departure_time), GETDATE())
FROM Booking b
JOIN Ticket t ON t.booking_id = b.booking_id
WHERE b.status = 'occupied' AND t.status = 'active'
  AND COALESCE(t.expected_check_out_at, b.departure_time) < GETDATE()
```

**At checkout:** When `checkOut()` runs, it also flags overstay if the vehicle is past its expected departure, populating `overstay_minutes` immediately.

The `overstay_penalty` column is set to `0` by the sweep — Khanh's pricing calculator is responsible for filling the actual penalty amount.

### 2.4 No-Show Handling

Already existed. The `BookingExpirationScheduler` runs every 60 seconds and:
- Finds bookings where `status IN ('active', 'pending-approval')` AND `target_time + GRACE_PERIOD_MINUTES < now`
- AND no active `Ticket` exists for that booking
- Sets status → `expired` with `cancellation_reason = 'No-show: N min grace expired'`

The `expired` status is excluded from the overlap query, so the slot is automatically freed.

### 2.5 Reschedule Flow

When a manager reschedules a booking (`PUT /api/v1/bookings/reschedule`):

1. Validates the old booking is `active` or `pending-approval`
2. Runs the buffer-aware overlap check **excluding the old booking** (so the booking doesn't conflict with itself)
3. If conflict → rejects with `SLOT_CONFLICT`
4. Marks old booking → `canceled` with `cancellation_reason = 'Rescheduled: ...'`
5. Creates a new booking with `rescheduled_from_id` pointing back to the old booking
6. Commits both changes atomically

---

## 3. How to Test (as a User)

### 3.1 Testing Buffer-Aware Booking (Prevent Back-to-Back)

**Flow:** The buffer check now happens when you click **Continue** on the "Choose a Parking Space" page — not at final confirmation.

1. **As a customer**, go to the booking page and select a slot (e.g., A-101) with arrival 10:00 and departure 11:00.
2. Fill in your details and complete the booking (it should succeed).
3. **As another customer**, go to the booking page and select the **same slot** (A-101) with arrival 11:00 and departure 12:00.
4. Click **Continue**.
5. **Expected:** A popup message appears at the bottom of the slot map: *"A-101 has just been booked by another customer for a time that overlaps with yours. Please choose a different space or adjust your times so there is at least 5 minutes between bookings."*
6. Change your arrival to 11:05 and departure to 12:00.
7. Click **Continue** again.
8. **Expected:** You proceed to the "Your Details" page successfully (the 5-minute gap satisfies the buffer).

### 3.2 Testing Early-Arrival Policy

1. Create a booking for tomorrow at 14:00.
2. **As staff**, try to check in that booking now (e.g., at 09:00).
3. **Expected:** Check-in is **rejected** with message "Cannot check in more than 15 minutes before target time."
4. Try again at 13:46 (14 minutes before target).
5. **Expected:** Check-in **succeeds**.

### 3.3 Testing Overstay Detection

1. Create a walk-in check-in for a vehicle (this sets `departure_time` = now + 2 hours and `expected_check_out_at` = now + 2 hours).
2. Wait 2+ hours (or manually adjust the `departure_time` in the database to a past time).
3. Wait up to 60 seconds for the background sweep to run.
4. **Check:** The booking's `overstay_minutes` should now be > 0.
5. **As staff**, check out the vehicle.
6. **Check:** The booking status is `completed` and `overstay_minutes` reflects the total overdue duration.

### 3.4 Testing No-Show Sweep

1. Create a booking with `target_time` = 30 minutes ago and `GRACE_PERIOD_MINUTES` = 15 (or use default 30).
2. Do **not** check in the vehicle.
3. Wait up to 60 seconds for the scheduler to run.
4. **Check:** The booking status changes to `expired` with cancellation reason like "No-show: 30 min grace expired".
5. **Check:** The slot is now available for new bookings.

### 3.5 Testing Reschedule

1. Create a booking for Slot A-101 at 10:00–11:00.
2. **As manager**, call `PUT /api/v1/bookings/reschedule` with:
   - `bookingId`: the booking ID
   - `newSlotId`: A-101 (same slot)
   - `newTargetTime`: 12:00
   - `newDepartureTime`: 13:00
   - `reason`: "Customer requested later time"
3. **Expected:** Success. Old booking → `canceled`. New booking created with different ID.
4. Try rescheduling to a time that conflicts with another existing booking.
5. **Expected:** Rejected with `SLOT_CONFLICT`. Old booking remains `active`.

### 3.6 Testing Concurrent Double-Booking Prevention

1. Have two staff members simultaneously try to create a booking for the same slot at the same time.
2. **Expected:** Exactly one succeeds, the other gets a conflict error.
3. No double booking appears in the database.

---

## 4. Files Changed

| File | Change |
|---|---|
| `database/outdated/2026-08-12_booking_session_overstay_enrichment.sql` | **MERGED** — merged into `MainParkingDB.sql` & `MainParkingDB_SeedData.sql` (moved to `outdated/`) |
| `src/java/dto/Booking.java` | Added `rescheduledFromId` field |
| `src/java/dto/Ticket.java` | Added `expectedCheckOutAt` field |
| `src/java/dao/BookingJpaController.java` | Buffer in overlap query, early-arrival check, expected_check_out_at population, overstay at checkout, rewritten `markOverstayBookings()`, new `rescheduleBooking()` + `isReschedulable()` |
| `src/java/controller/PaymentController.java` | Added `GET /validate-slot` endpoint + `handleValidateSlot()` method, added `EntityManager` import |
| `src/java/dao/ParkingslotJpaController.java` | Updated `getAllSlotsForMap()` to apply `BOOKING_TURNAROUND_BUFFER_MINUTES` to the overlap query; added `JpaFactory` import |
| `database/db/MainParkingDB_SeedData.sql` | Seeded new `BOOKING_TURNAROUND_BUFFER_MINUTES` config (default `5`) for the backend overlap buffer |
| `src/java/controller/SystemConfigController.java` | Added `BOOKING_TURNAROUND_BUFFER_MINUTES` to the numeric config validation |
| `SmartParking/src/pages/admin/SystemConfigPage.tsx` | Added admin parameter for `BOOKING_TURNAROUND_BUFFER_MINUTES` |
| `SmartParking/src/hooks/useBookingFlow.ts` | Added `validateSlotForContinue()` method; wired into `goToStep(2)` to check slot availability before proceeding to details page |
| `docs/Dui/Booking, Availability and Parking Sessions.md` | Updated test case 3.1 to reflect the improved UX flow |
