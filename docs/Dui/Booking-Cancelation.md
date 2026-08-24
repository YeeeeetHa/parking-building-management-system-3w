# Booking Cancellation

**Date:** 2026-08-24
**Scope:** How a parking booking is cancelled in the SmartParking system — the customer self-service flow (guest + account) and the staff/manager flow — the constraints applied, the conditions that decide whether a refund is recorded, and worked examples.

> Source of truth (verified against the codebase on 2026-08-24): `BookingTrackController` (`POST /api/v1/bookings/customer-cancel`), `BookingEditController` (`DELETE /api/v1/bookings/cancel`), `BookingJpaController.cancel(...)` / `.customerCancel(...)`, `ParkingExceptionPolicy`, `GmailNotifier.sendCancellationRefundEmail`, `CancelBookingPage.tsx`, `TrackPage.tsx`, `useBookingAdmin.ts`, `BookingPage.tsx`.
> Related plan: `docs/Dui/Plans/Refund.md` (configurable refund policy + read-only Refund Logs).

---

## 1. Overview

A booking can be cancelled through **two independent entry points**:

| Actor | Entry point | Endpoint / method | Backend handler | Refund? |
|---|---|---|---|---|
| Customer (guest) | Track Your Booking → Cancel Booking | `POST /api/v1/bookings/customer-cancel` | `BookingTrackController.handleCustomerCancel` → `BookingJpaController.customerCancel(...)` | Yes (VNPay, recorded) |
| Customer (signed-in account) | Track Your Booking (account tab) → Cancel Booking | same `POST /api/v1/bookings/customer-cancel` | same | Yes (VNPay, recorded) |
| Staff / manager | Booking Management → Cancel | `DELETE /api/v1/bookings/cancel?bookingId=&reason=` | `BookingEditController.handleCancel` → `BookingJpaController.cancel(...)` | No |

> **Important:** a cancellation **never redirects the customer to a VNPay page**. The customer stays on the cancellation page with a confirmation summary, and a cancellation/refund email is sent. There is **no real VNPay refund transaction** anywhere in the codebase — the "refund" is a database record (`Refund_exception` row, `status='pending_review'`) surfaced on the admin **Refund Logs** page (`/admin/refund-exceptions`).

---

## 2. Flow (Steps of Cancellation)

### 2.1 Customer self-service cancellation (guest + account — shared page)

```mermaid
sequenceDiagram
    participant C as Customer (guest or account)
    participant T as TrackPage
    participant CB as CancelBookingPage
    participant S as Backend (BookingTrackController)
    participant D as BookingJpaController
    participant M as Email (GmailNotifier)

    C->>T: Open Track Your Booking, enter email or license plate
    T->>S: Request + verify OTP (guest) OR POST /track/account (signed-in)
    S-->>T: List of matching bookings (with status + refund fields)
    C->>T: Click "Cancel Booking" on an active booking
    T->>CB: Cache booking + verification in sessionStorage, navigate /customer/cancel-booking?bookingId=X
    CB->>CB: Load cached booking, validate ID / cancellable status / not started
    CB->>S: Fetch /api/v1/config/public (refund tiers)
    C->>CB: Enter verification (email or plate) → click "Confirm Cancellation"
    CB->>S: POST /api/v1/bookings/customer-cancel (bookingId + emailOrPhone)
    S->>S: Verify booking exists, cancellable, verification matches, arrival not started
    S->>D: customerCancel(bookingId, refundPct)
    D->>D: status = cancelled, sweep unused tickets, release slot
    D-->>S: Refund decision (refund % , amounts, status) + Refund_exception row if eligible
    S->>M: sendCancellationRefundEmail(...)
    S-->>CB: { success, refundPercentage, originalAmount, refundAmount, retainedAmount, refundStatus, emailSent }
    CB-->>C: Stay on page → success panel (refund summary + email note). No VNPay redirect.
```

**Steps in detail (customer):**

1. **Track the booking.** The customer opens *Track Your Booking* (`/customer/track`) and searches by **email** or **license plate**.
   - **Guest (no account):** the system sends an email OTP (`POST /api/v1/bookings/track/request-otp`) and the customer verifies it (`POST /api/v1/bookings/track/verify`) before bookings are shown.
   - **Signed-in account:** the customer searches via `POST /api/v1/bookings/track/account` (bearer token). The search value must belong to the signed-in account (contact or registered/booking plate match) or access is denied.
2. **Select "Cancel Booking".** On an active booking card, the button calls `handleCancelClick(...)`: it caches the booking JSON under `smartparking.cancelBooking` and the search value under `smartparking.cancelVerification` (session storage), then navigates to `/customer/cancel-booking?bookingId=<id>`.
3. **Review on CancelBookingPage.** The page reads the cached booking, checks that `bookingId` matches, the status is cancellable, and the arrival time has not started. It also fetches `/api/v1/config/public` to render the refund policy from `SystemConfig` (fallbacks 24 h / 100 % / 75 %).
4. **Verify identity.** The customer enters the **email or license plate** used for the booking (pre-filled from the tracking search).
5. **Confirm.** Clicking *Confirm Cancellation* sends `POST /api/v1/bookings/customer-cancel` (form-encoded `bookingId` + `emailOrPhone`).
6. **Backend processes** the request (see §2.3), records any eligible refund, and sends the cancellation/refund email.
7. **Success panel.** The page stays put and shows the confirmation: refund percentage, refund/retained amounts, and whether the email was sent. Session-storage cache is cleared. There is **no redirect** to VNPay.

### 2.2 Staff / manager cancellation

```mermaid
sequenceDiagram
    participant M as Manager / Staff (BookingPage)
    participant U as useBookingAdmin
    participant E as BookingEditController
    participant D as BookingJpaController

    M->>U: Open Cancel modal on selected booking(s), enter reason
    U->>E: DELETE /api/v1/bookings/cancel?bookingId=X&reason=...
    E->>E: requireManager (manager role) + validate bookingId + non-empty reason
    E->>D: cancel(bookingId, reason)
    D->>D: status = cancelled, cancellationReason = reason, slot -> Empty (if reserved)
    D-->>E: success
    E->>E: recordAudit(BOOKING_CANCEL)
    E-->>U: { success, refundRequired: false, message }
    U-->>M: Alert "Booking cancelled successfully."
```

**Steps in detail (staff/manager):**

1. In **Booking Management** (`/admin/bookings`), the manager selects booking(s) and opens the cancel modal (`CancelBookingModal`) to enter a **reason**.
2. `useBookingAdmin.cancelBooking(id, reason)` issues `DELETE /api/v1/bookings/cancel?bookingId=<id>&reason=<encoded>` (with `requireManager` on the backend).
3. `BookingEditController.handleCancel` validates `bookingId` and a **non-empty reason**, then calls `BookingJpaController.cancel(bookingId, reason)`.
4. The DAO sets `status='cancelled'`, stores the reason, and — if the linked slot was `reserved` — frees it (`Empty`).
5. An audit entry (`BOOKING_CANCEL`) is recorded. The response hardcodes `refundRequired:false`.
6. **No refund exception is created** and **no refund email is sent** by this endpoint (the frontend checks `res.emailSent`, which is absent for this flow).

### 2.3 What the backend does on a customer cancellation (`customerCancel`)

In a **single transaction** (`BookingJpaController.customerCancel(bookingId, refundPercentage)`):

1. Validates the booking exists and is cancellable; otherwise `BOOKING_NOT_CANCELLABLE`.
2. Sets `status='cancelled'`, `cancellationReason='Customer self-cancellation'`.
3. Sweeps unused tickets for the booking (`CANCEL_UNUSED_TICKETS_FOR_BOOKING`).
4. Releases the slot via `releaseExpiredBookingSlot(...)` — only if the slot is `reserved` **and** there is no other live booking for the same slot whose target time is within the next 30 minutes.
5. Loads the newest ticket → payment → reads `payment.finalAmount` as the original amount.
6. If **eligible** (see §3/§4), computes `refundAmount = originalAmount × pct`, `retainedAmount = original − refund`:
   - rewrites `payment.finalAmount = retainedAmount` and appends a ledger note;
   - persists a `Refund_exception` row: `exception_type='customer_cancellation'`, `exception_category='refund'`, `status='pending_review'`, `priority='medium'`, with original/refund amounts, payment method, customer, plate, and a title like `"Refund request for booking #X"`.
7. Returns a `CustomerCancellationSummary` (original / refund / retained / percentage / status).
8. The controller sends the cancellation email (`GmailNotifier.sendCancellationRefundEmail`) and returns the JSON summary. The tracking page later re-reads the refund fields via `findCustomerCancellationSummary(...)`.

---

## 3. Cancellation Constraints

Constraints apply **before** any cancellation is accepted.

| # | Constraint | Applies to | Where enforced |
|---|---|---|---|
| 1 | **Booking must exist.** | Both | `customerCancel` / `cancel` return `BOOKING_NOT_CANCELLABLE` if `null` |
| 2 | **Status must be cancellable.** Only `active`, `confirmed`, `pending-approval`, `needs-review`. | Both | `BookingJpaController.isCancellable(...)`; mirrored in `CancelBookingPage` |
| 3 | **Arrival must not have started.** `targetTime` must be in the future (`targetTime.after(now)`). | Customer | `handleCustomerCancel` (400: "Cannot cancel a booking that has already started."); also checked in `CancelBookingPage` |
| 4 | **Verification must match** the booking: email equals `booking.customerEmail` (case-insensitive) **or** normalized license plate equals `booking.licensePlate`. | Customer | `handleCustomerCancel` (403 on mismatch) |
| 5 | **Booking ID + verification value required.** | Customer | `handleCustomerCancel` (400) |
| 6 | **Booking ID + non-empty reason required.** | Staff/manager | `BookingEditController.handleCancel` (400) |
| 7 | **Role guard** — manager (staff/manager flows). | Staff/manager | `requireManager` |
| 8 | **Refund eligibility** (only for customer VNPay flow): payment method must be **VNPay / VNPay_Sandbox**, payment status must be **settled** (`ParkingExceptionPolicy.isCheckoutPaymentSettled`), and `originalAmount > 0`. | Customer (refund part) | `BookingJpaController.customerCancel` |
| 9 | **No phantom refunds.** If the configured tier makes `refundAmount == 0`, no `Refund_exception` row is written and `payment.finalAmount` is **not** touched. | Customer (refund part) | `customerCancel` guard |
| 10 | **Slot release is conditional.** Slot freed only when `reserved` and no other near-term live booking exists (customer flow); staff flow frees any `reserved` slot directly. | Both | `releaseExpiredBookingSlot` / `cancel` |
| 11 | **No real money movement.** A "refund" is only a DB record; no VNPay refund API is called (frozen by plan). | Both | n/a |

> **Helper model (not wired to the endpoint):** `ParkingExceptionPolicy.evaluateCancellation(status, now, target, freeCancellationMinutes)` models a single cut-off (`FULL_REFUND` / `FEE_RETAINED` / `NOT_CANCELLABLE`). It is used only in unit tests; the production customer-cancel path uses the config-driven percentage tiers described in §4. The old `FREE_CANCELLATION_MINUTES` key is removed.

---

## 4. Conditions (Refund Decision)

The refund is **config-driven** via `SystemConfig` (admin-editable on System Config page; validated 0–100 for percents, 0–720 h for the threshold):

| SystemConfig key | Default | Meaning |
|---|---|---|
| `REFUND_FULL_REFUND_HOURS` | `24` | Hours before `target_time` for the **full-refund tier**. Boundary **inclusive**: `now ≤ target − 24 h` → full tier. |
| `REFUND_FULL_PERCENT` | `100` | Refund % for the full tier (0–100). |
| `REFUND_PARTIAL_PERCENT` | `75` | Refund % for the partial tier (0–100). |

**Decision table** (customer cancellation, evaluated in `BookingTrackController` then `BookingJpaController`):

| Condition (cancellation request) | Refund |
|---|---|
| Payment method = **VNPay / VNPay_Sandbox** **and** payment **settled** **and** `originalAmount > 0` **and** `now ≤ target_time − REFUND_FULL_REFUND_HOURS` | **`REFUND_FULL_PERCENT`** of `final_amount` (default **100 %**) |
| Same eligibility **but** `now > target_time − REFUND_FULL_REFUND_HOURS` (still before arrival) | **`REFUND_PARTIAL_PERCENT`** (default **75 %**) |
| Configured tier = **0 %** (or refund computes to 0) | **No refund row** — booking cancelled, no `Refund_exception`, `finalAmount` unchanged |
| **Cash / Monthly Pass** / no prepaid payment | **0 %** — no refund exception created |
| Booking **already started** / **not cancellable status** / **verification mismatch** | **Cancellation rejected** (no refund, no state change) |

**How the percentage is computed (back end):**

```java
long diffMs = targetTime.getTime() - now.getTime();
int fullRefundHours = readRefundConfig("REFUND_FULL_REFUND_HOURS", 24, 0, 720);
int fullPercent     = readRefundConfig("REFUND_FULL_PERCENT", 100, 0, 100);
int partialPercent  = readRefundConfig("REFUND_PARTIAL_PERCENT", 75, 0, 100);
long thresholdMs    = fullRefundHours * 60L * 60L * 1000L;
int refundPercent   = diffMs >= thresholdMs ? fullPercent : partialPercent;
double refundPct    = refundPercent / 100.0d;
```

- `refundAmount = originalAmount × refundPct` (scale 2, `HALF_UP`); `retainedAmount = original − refund`.
- When a refund is recorded: `payment.finalAmount = retainedAmount`, a note is appended, and a `Refund_exception` row (`status='pending_review'`) is created — visible on admin **Refund Logs**.
- The customer-facing page mirrors these tiers by reading `/api/v1/config/public` (fallbacks 24 / 100 / 75). A tier set to `0` renders as "No refund" so the UI never contradicts the backend.

---

## 5. Examples

**Example 1 — VNPay, cancelled ≥ 24 h before arrival (full refund).**
- Booking #101, VNPay, `final_amount = 40,000 VND`, arrival 2026-08-25 18:00.
- Customer cancels 2026-08-24 17:00 → `diff = 25 h ≥ 24 h` → tier = full.
- `refund = 40,000 × 100 % = 40,000 VND`, `retained = 0 VND`.
- `Refund_exception` created (`customer_cancellation`, `pending_review`, 40,000 VND). `payment.finalAmount` → 0 VND with note. Email sent with "100% / 40,000 VND". Refund Logs shows the row.

**Example 2 — VNPay, cancelled < 24 h but before arrival (partial refund).**
- Booking #102, VNPay, `final_amount = 40,000 VND`, arrival 2026-08-25 08:00.
- Customer cancels 2026-08-24 18:00 → `diff = 14 h < 24 h` → tier = partial.
- `refund = 40,000 × 75 % = 30,000 VND`, `retained = 10,000 VND`.
- `Refund_exception` created for 30,000 VND; `payment.finalAmount` → 10,000 VND; email "75% / 30,000 VND".

**Example 3 — Boundary is inclusive (exactly at threshold = full tier).**
- Booking #103, VNPay, arrival 2026-08-26 18:00.
- Customer cancels exactly 2026-08-25 18:00 → `diff = 24 h`, `diff >= threshold` → **full 100 %** refund.

**Example 4 — Admin changes the threshold (config-driven tiers move).**
- Admin sets `REFUND_FULL_REFUND_HOURS = 6`, `REFUND_FULL_PERCENT = 100`, `REFUND_PARTIAL_PERCENT = 75`.
- Booking #104 cancelled 10 h before arrival → `diff ≥ 6 h` → now **100 %** (previously 75 % with a 24 h threshold). The cancellation page updates automatically via public config.

**Example 5 — A tier configured to 0 % produces no refund row.**
- Admin sets `REFUND_PARTIAL_PERCENT = 0`.
- Booking #105 (VNPay) cancelled 2 h before arrival → partial tier = 0 %.
- Booking is cancelled and the slot released, but **no** `Refund_exception` is created and `payment.finalAmount` is unchanged. UI shows "No refund" for the second tier.

**Example 6 — Cash booking (no prepayment).**
- Booking #106 paid by Cash.
- Customer cancels → booking cancelled, slot released, `refundStatus = 'not_applicable'`, no refund row. Email says no prepaid amount / no refund due. Page message: "Cash-at-booth booking: no prepaid amount and no refund."

**Example 7 — Staff/manager cancellation (no refund).**
- Manager cancels Booking #107 with reason "Duplicate booking" via `DELETE /api/v1/bookings/cancel`.
- `status = 'cancelled'`, reason stored, `reserved` slot → `Empty`, audit `BOOKING_CANCEL` recorded. Response: `refundRequired:false`. No `Refund_exception`, no refund email.

**Example 8 — Non-cancellable states are rejected.**
- Booking #108 is `occupied` (checked in) or its arrival time has passed.
- Customer tries to cancel → backend rejects (400 "not active and cannot be cancelled" / "already started"); staff flow returns `BOOKING_NOT_CANCELLABLE`. No state change, no refund.

---

## 6. Reference (key files)

| Layer | File |
|---|---|
| Customer cancel controller | `src/java/controller/booking/BookingTrackController.java` (`handleCustomerCancel`, `readRefundConfig`) |
| Staff cancel controller | `src/java/controller/booking/BookingEditController.java` (`handleCancel`) |
| DAO (cancel + refund) | `src/java/dao/BookingJpaController.java` (`cancel`, `customerCancel`, `findCustomerCancellationSummary`, `isCancellable`, `releaseExpiredBookingSlot`) |
| Policy helpers | `src/java/utils/ParkingExceptionPolicy.java` (`isVnpayMethod`, `isCheckoutPaymentSettled`, `evaluateCancellation`) |
| Email | `src/java/utils/GmailNotifier.java` (`sendCancellationRefundEmail`) |
| Config (public keys / validation) | `src/java/controller/SystemConfigController.java` |
| Tracking JSON (refund fields) | `src/java/controller/booking/BookingBaseServlet.java` (`appendTrackingBookingJson`) |
| Customer UI | `SmartParking/src/pages/customer/TrackPage.tsx`, `SmartParking/src/pages/customer/CancelBookingPage.tsx` |
| Staff UI | `SmartParking/src/pages/admin/BookingPage.tsx`, `SmartParking/src/pages/admin/bookings/CancelBookingModal.tsx`, `SmartParking/src/hooks/useBookingAdmin.ts` |
| Admin refund logs | `SmartParking/src/pages/admin/RefundExceptionsPage.tsx` (read-only "Refund Logs") |
| DB seed / config keys | `database/db/MainParkingDB_SeedData.sql` |
