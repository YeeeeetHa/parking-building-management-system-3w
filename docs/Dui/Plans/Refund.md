# Refund Flow — Configurable Refund Policy (SystemConfig) + Read-only "Refund Logs" Admin Page — Implementation Plan

**Date:** 2026-08-24 (updated)
**Scope:** Keep the current customer cancellation/refund flow exactly as-is (**VNPay-only; ≥ 24 h before arrival → 100 %, < 24 h → 75 %**). This plan only:
1. Makes the refund threshold and percentages **configurable via SystemConfig** instead of hardcoded.
2. Converts the **`/admin/refund-exceptions`** page into a **read-only "Refund Logs"** page that logs customers who cancelled a booking paid with **VNPay online payment** (removes manual creation / workflow actions on that page).

**Not in scope (frozen):** no real VNPay refund API call is executed. The refund stays a recorded DB entry (`Refund_exception`), exactly as today. The customer cancellation flow, response shape, and confirmation email are **unchanged**.

> This document is the **plan** (not the implementation). It is ordered as requested:
> 1. Current state of the refund flow
> 2. Things to implement
> 3. Phases for implementation
> 4. Recommendations / open decisions
>
> All file paths, endpoint URLs, roles, config keys and rule values below were verified against the codebase on 2026-08-24.

---

## 1. Current State of the Refund Flow

### 1.1 Architecture & key files

| Layer | Stack | Notes |
|---|---|---|
| Backend | Java 8 servlets (`javax.servlet`), EclipseLink JPA, MS SQL Server | Controllers are plain `@WebServlet` classes; no Spring |
| Frontend | React + TypeScript + Vite (`SmartParking/`) | Bootstrap UI; SPA with React Router |
| DB | MS SQL Server (`database/db/MainParkingDB.sql` + `MainParkingDB_SeedData.sql`) | `Booking`, `Ticket`, `Payment`, `Refund_exception`, `SystemConfig`, … |

Key files:

- **Customer cancellation (backend):** `src/java/controller/booking/BookingTrackController.java` (`POST /api/v1/bookings/customer-cancel`), `src/java/controller/booking/BookingBaseServlet.java` (tracking JSON), `src/java/dao/BookingJpaController.java` (`customerCancel(...)`, `findCustomerCancellationSummary(...)`).
- **Cancellation policy helper:** `src/java/utils/ParkingExceptionPolicy.java` (`CancellationDecision`, `evaluateCancellation(...)`).
- **VNPay:** `src/java/utils/VNPayService.java` (build URL + verify return hash — **no refund support**), `src/java/controller/payment/PaymentVnPayController.java` (return callback), `src/java/controller/payment/PaymentCreateController.java` (sets `booking.vnpay_txn_ref`).
- **Admin refund page:** `SmartParking/src/pages/admin/RefundExceptionsPage.tsx`; backend `src/java/controller/RefundExceptionController.java` + `src/java/dao/RefundexceptionJpaController.java` + `src/java/constants/SQLCommands.java` (`REFUND_EXCEPTION_LIST`).
- **Customer cancellation UI:** `SmartParking/src/pages/customer/TrackPage.tsx`, `SmartParking/src/pages/customer/CancelBookingPage.tsx`.
- **Config:** `src/java/controller/SystemConfigController.java` (public + admin config), `src/java/dao/SystemConfigJpaController.java`, `SmartParking/src/pages/admin/SystemConfigPage.tsx`.
- **Emails / assistant:** `src/java/utils/GmailNotifier.java` (`sendCancellationRefundEmail`), `src/java/utils/AIChatboxContent.java` (`ANSWER_CANCEL_REFUND`).

### 1.2 Refund policy today

The current policy (hardcoded, no config): refund only when payment method is **VNPay**; percentage is a sliding scale based on time before arrival:

| Cancellation time before `target_time` | Refund |
|---|---|
| ≥ 24 h | **100%** |
| < 24 h (but before arrival) | **75%** |
| Cash / Monthly Pass | **0%** (no refund exception created) |

Where enforced:

- `BookingTrackController.handleCustomerCancel` (line ~235): `double refundPct = diffMs >= 24L * 60L * 60L * 1000L ? 1.0 : 0.75;`
- UI mirror: `CancelBookingPage.tsx` shows "24 hours or more before arrival → 100% / Less than 24 hours → 75%".

> Note: the 24 h / 75 % rule is **hardcoded** in `handleCustomerCancel` and mirrored in `CancelBookingPage.tsx`. The existing `FREE_CANCELLATION_MINUTES` key (seeded 60) is **unused** by the cancellation endpoint and contradicts this policy — this plan **removes** it and replaces it with the new refund keys in §2.1 (removal checklist in §2.7).

### 1.3 Cancellation entry points

| Flow | Path | Refund handling today |
|---|---|---|
| **Guest (no account)** | `TrackPage` (email+OTP) → `CancelBookingPage` → `POST /api/v1/bookings/customer-cancel` | `customerCancel(bookingId, refundPct)` creates a `Refund_exception` (`exception_type='customer_cancellation'`, `category='refund'`, `status='pending_review'`) for VNPay |
| **Customer with account** | `TrackPage` (`/track/account`) → same `CancelBookingPage` → same `POST /api/v1/bookings/customer-cancel` | Identical — single backend endpoint serves both |
| **Staff / manager** | `BookingPage` → `DELETE /api/v1/bookings/cancel?bookingId=&reason=` → `BookingEditController.handleCancel` → `bookingDao.cancel(...)` | Cancels booking + releases slot. **No refund exception**; response hardcodes `refundRequired:false` |
| **System maintenance** | `ParkingslotJpaController.updateSlotOperationalState` | Marks payments `refund_pending`/`canceled` (`MARK_PAYMENTS_REFUND_FOR_BOOKING`) but **never creates** a `Refund_exception` row (`RefundexceptionJpaController.createFromBooking(...)` is defined but **unused**) |

### 1.4 What `customerCancel(...)` does today

`BookingJpaController.customerCancel(bookingId, refundPercentage)` (single transaction):

1. Validates booking is cancellable; sets `status='cancelled'`, releases slot, cancels unused tickets.
2. Loads newest `Ticket` → `Payment`.
3. Only if `paymentMethod = VNPay` **and** `ParkingExceptionPolicy.isCheckoutPaymentSettled(payment.status)` **and** `originalAmount > 0`:
   - computes `refundAmount = originalAmount × pct`, `retainedAmount = original − refund`;
   - rewrites `payment.finalAmount = retainedAmount` and appends a note;
   - persists a `Refund_exception` with `status='pending_review'`, `exception_type='customer_cancellation'`, `exception_category='refund'`, `priority='medium'`.
4. Returns a `CustomerCancellationSummary` (original / refund / retained / pct / status).
5. `BookingTrackController` then sends the cancellation/refund email.

**Note (kept as-is):** the refund is only a **database record** (a `Refund_exception` row with `status='pending_review'`). No real VNPay refund transaction is executed anywhere in the codebase — this is **intentional and unchanged** by this plan (§2.3). The admin Refund Logs page surfaces these records.

### 1.5 Admin `/admin/refund-exceptions` today

`RefundExceptionsPage.tsx` (role `manager`) currently supports **full CRUD + workflow**:

- **List** — `GET /api/v1/admin/refund-exceptions?status=&type=&payment=&category=&priority=&q=`, default filter `category='refund'`. Columns: ID, priority, title/type, reference, status, created, actions.
- **Create** — "New Refund Exception" button → modal → `POST /api/v1/admin/refund-exceptions` (manual creation, requires `booking_id` for category `refund`).
- **Workflow** — "Resolve" quick button + "Handle" dropdown calling `PUT /api/v1/admin/refund-exceptions/{id}/{action}` with actions `acknowledge | approve | start | hold | escalate | retry | resolve | fine | fail | reject | cancel | reopen`. `RefundexceptionJpaController.applyAction(...)` transitions status and also flips linked payment status (`refund_pending` / `refunded` / `refund_rejected` / `refund_failed`).
- **Detail** — `GET /api/v1/admin/refund-exceptions/{id}` returns item + audit timeline.

**Critical dependency:** the **same backend API** is also used by `SmartParking/src/pages/admin/CustomerManagementPage.tsx` for **plate-approval / ownership-dispute** workflows:
- `POST /api/v1/admin/refund-exceptions` (create `PLATE_APPROVAL` / `OWNERSHIP_CONFLICT` requests — these use `exception_category='vehicle'`),
- `PUT .../{id}/resolve` and `PUT .../{id}/reject` (approve/reject plate claims).

So `exception_category='refund'` rows = customer refunds; `exception_category='vehicle'` rows = plate approvals (must keep working).

### 1.6 VNPay — no real refund executed today (kept as-is)

- `PaymentCreateController.handleCreate` (line ~208): for VNPay it sets `booking.vnpay_txn_ref = "TEMP-<ts>"`, then (later in the flow) `BookingJpaController` generates `txnRef = VNPayService.generateTxnRef(bookingId)` (`SP<bookingId><timestamp>`) and updates `booking.vnpay_txn_ref`.
- `PaymentVnPayController` (return callback `/api/v1/payment/return`) verifies the hash and amount, creates the ticket, sends the email. **It does not persist `vnp_TransactionNo` / `vnp_TransactionDate`** from the VNPay response.
- **No VNPay refund call exists** (`vnp_Command=refund`, `vnp_RequestId`, …).

**This plan does NOT change any of the above.** The "refund" is a DB record only (a `Refund_exception` row created by `customerCancel`), and the admin page will surface those records as **Refund Logs**. Implementing a real VNPay refund (`vnp_Command=refund`) is **out of scope** (see §2.3).

### 1.7 System config keys (relevant)

| Key | Default | Present in | Notes |
|---|---|---|---|
| `REFUND_FULL_REFUND_HOURS` *(new)* | **24** | to add: seed + `SystemConfigPage.tsx` + `SystemConfigController.validate` + `PUBLIC_KEYS` | Hours before `target_time` for the full-refund tier (boundary inclusive) |
| `REFUND_FULL_PERCENT` *(new)* | **100** | to add: seed + `SystemConfigPage.tsx` + `SystemConfigController.validate` + `PUBLIC_KEYS` | Refund % for the first tier (0–100) |
| `REFUND_PARTIAL_PERCENT` *(new)* | **75** | to add: seed + `SystemConfigPage.tsx` + `SystemConfigController.validate` + `PUBLIC_KEYS` | Refund % for the second tier (0–100) |
| `FRONTEND_URL` | `http://localhost:5173` | read by `PaymentSupport.getFrontendUrl()` | Used to build redirect URLs |

> `FREE_CANCELLATION_MINUTES` (seeded 60) is **removed** by this plan — it is unused by the cancellation endpoint and contradicts the enforced 24 h/75 % policy. Full removal checklist in §2.7.

`SystemConfigController.PUBLIC_KEYS` currently exposes only: `BOOKING_LEAD_MINUTES`, `BOOKING_UI_BUFFER_MINUTES`, `CURRENCY_SYMBOL`, `FEEDBACK_ATTACHMENT_MAX_SIZE_MB`, `FEEDBACK_ATTACHMENT_MAX_COUNT`.

---

## 2. Things to Implement

### 2.1 Configurable refund policy (keep the current model)

**Decision:** keep the **current two-tier policy** (VNPay only; percentage based on time before arrival) and replace every hardcoded value with **SystemConfig keys** so the threshold and percentages are admin-editable. The refund model itself does not change.

**Rule (config-driven):**

| Condition (cancellation request) | Refund |
|---|---|
| Payment method = **VNPay** (or `VNPay_Sandbox`) **and** payment settled **and** `now ≤ target_time − REFUND_FULL_REFUND_HOURS` | **`REFUND_FULL_PERCENT`** of paid `final_amount` (default 100 %) |
| Payment method = **VNPay** but `now > target_time − REFUND_FULL_REFUND_HOURS` (and before arrival) | **`REFUND_PARTIAL_PERCENT`** (default 75 %) |
| Cash / Monthly Pass | **0%** — unchanged |

**New SystemConfig keys** (defaults reproduce today's behaviour exactly):

| Key | Default | Meaning |
|---|---|---|
| `REFUND_FULL_REFUND_HOURS` | `24` | Hours before `target_time` for the full-refund tier. Boundary **inclusive**: `now ≤ target − 24 h` → full tier (matches the repo's `EARLY_CHECK_IN_MINUTES` boundary convention) |
| `REFUND_FULL_PERCENT` | `100` | Refund % for the first tier (clamped 0–100) |
| `REFUND_PARTIAL_PERCENT` | `75` | Refund % for the second tier (clamped 0–100) |

- With these defaults the behaviour is **identical to today** (≥ 24 h → 100 %, < 24 h → 75 %), so this is a drop-in configurable replacement, not a policy change.
- The controller computes `refundAmount = originalAmount × pct / 100` and reports `refundPercentage = pct`.
- The unused `FREE_CANCELLATION_MINUTES` key (seeded 60) is **removed** by this plan — it is not read by the cancellation endpoint and contradicts the enforced 24 h/75 % policy. It is removed from every location it appears (seed, admin page, config whitelist, AI assistant copy, Postman collection, docs — see §2.7), using the same approach as the earlier `BOOKING_EARLY_ARRIVAL_MINUTES` consolidation.
- `ParkingExceptionPolicy.evaluateCancellation(...)` (a single cut-off `FULL_REFUND`/`FEE_RETAINED`/`NOT_CANCELLABLE` model) is **not** used here — the current model has no no-refund cut-off; the plan only parameterizes the percentage computation.

### 2.2 Backend — read the policy from SystemConfig

**`src/java/controller/booking/BookingTrackController.java` (`handleCustomerCancel`)**

1. Read the three keys from `SystemConfigJpaController.getValue(...)` with defaults `24` / `100` / `75`:
   - `REFUND_FULL_REFUND_HOURS` (int, clamp ≥ 0)
   - `REFUND_FULL_PERCENT` (int, clamp 0–100)
   - `REFUND_PARTIAL_PERCENT` (int, clamp 0–100)
2. Replace the hardcoded line:
   ```java
   double refundPct = diffMs >= 24L * 60L * 60L * 1000L ? 1.0 : 0.75;
   ```
   with a config-driven computation (optionally extracted to a small `RefundPolicy` helper in `utils/` for unit testing):
   ```java
   long thresholdMs = fullRefundHours * 60L * 60L * 1000L;
   int pct = diffMs >= thresholdMs ? fullPercent : partialPercent;
   double refundPct = pct / 100.0d;
   ```
3. Keep returning the same response shape (`refundPercentage`, `originalAmount`, `refundAmount`, `retainedAmount`, `refundStatus`, `emailSent`) so `CancelBookingPage` keeps working.

**`src/java/dao/BookingJpaController.java` (`customerCancel`)**

- No behavioural change for the defaults: `refundAmount = originalAmount × refundPercentage` already scales with the percentage and `effectiveRefundPercentage` is already returned.
- **Defensive guard:** when a config tier is set to `0`, the existing `originalAmount > 0` check must also ensure `refundAmount > 0` before persisting a `Refund_exception`, so a 0 % tier never writes a phantom refund row or zeroes `payment.finalAmount`.
- Boundary is **inclusive** at `target_time − threshold` (consistent with the repo's `EARLY_CHECK_IN_MINUTES` boundary convention).

**`src/java/controller/SystemConfigController.java` (`validate`)** — add validation for the three new keys:
- `REFUND_FULL_REFUND_HOURS` → numeric, `0 ≤ value ≤ 720` (30 days).
- `REFUND_FULL_PERCENT` / `REFUND_PARTIAL_PERCENT` → numeric, `0 ≤ value ≤ 100`.

**Optional (consistency, flag for team):** apply the same config-driven percentages to staff cancellation (`BookingEditController.handleCancel` → `bookingDao.cancel(...)`) and to the unused `RefundexceptionJpaController.createFromBooking(...)`. Recommended to leave staff/system flows out of scope unless requested — they are currently refund-free by design.

### 2.3 VNPay — no real refund executed (out of scope, frozen)

The customer cancellation flow is **kept as-is**. A VNPay "refund" today means the system:
1. records a `Refund_exception` row (`exception_type='customer_cancellation'`, `category='refund'`, `status='pending_review'`) with the computed refund amount, and
2. rewrites `payment.finalAmount` to the retained amount and appends a note,
3. sends the cancellation/refund email.

**No real VNPay refund transaction (`vnp_Command=refund`) is executed, and this plan does NOT add one.** This is deliberate:
- The current system cancellation behaviour is considered good enough and is unchanged.
- The admin page will simply **log** these VNPay refund records (see §2.5).

> **Customer-facing behaviour:** a successful cancellation **never redirects the customer to any VNPay page**. The customer stays on the cancellation page with the confirmation summary, and the cancellation/refund email is sent (already implemented via `GmailNotifier.sendCancellationRefundEmail`).

### 2.4 Frontend — customer cancellation UI (guest + account)

**`src/java/controller/SystemConfigController.java`**
- Add `REFUND_FULL_REFUND_HOURS`, `REFUND_FULL_PERCENT`, `REFUND_PARTIAL_PERCENT` to `PUBLIC_KEYS` so the public page can render the correct policy (all non-sensitive, safe to expose).

**`SmartParking/src/pages/customer/CancelBookingPage.tsx`**
- Fetch `/api/v1/config/public` on mount and read the three keys (fallbacks `24` / `100` / `75`).
- Replace the `estimatedRefund` computation (`hoursRemaining >= 24 ? 100 : 75`) with a config-driven one:
  `hoursRemaining >= REFUND_FULL_REFUND_HOURS ? REFUND_FULL_PERCENT : REFUND_PARTIAL_PERCENT`.
- Replace the "Refund policy" box with config-driven copy, e.g.:
  - VNPay + **≥ X hours** before arrival → **P1% refund**;
  - VNPay + **< X hours** before arrival → **P2% refund**;
  - Cash → no refund (unchanged).
- If a config tier is set to `0`, show a matching "No refund" note so the UI never contradicts the backend.
- **On success: stay on the page** — show the cancellation confirmation (refund percentage / amount / status) and send the cancellation/refund email. **No redirect to any VNPay page**; the refund is recorded server-side as a log entry and shown only in the tracking / Refund Logs views.
- Since **guests and account customers share this page** (via `TrackPage`), both flows are covered by one change.

**`SmartParking/src/pages/admin/SystemConfigPage.tsx`**
- Add the three new keys with labels/descriptions (e.g. "Full Refund Threshold (Hours)", "Full Refund Percent", "Partial Refund Percent"), `type: 'number'` with `min`/`max` (0–100 for percents).
- **Remove** the `FREE_CANCELLATION_MINUTES` entry.

**`SmartParking/src/pages/customer/TrackPage.tsx` / `BookingBaseServlet.appendTrackingBookingJson`**
- No structural change needed — `refundPercentage`/`refundStatus`/`refundAmount` are already returned and rendered. They update automatically once the backend reads the config.

### 2.5 Admin `/admin/refund-exceptions` → read-only "Refund Logs"

Scope: the **page** becomes a **read-only Refund Logs** viewer that logs customers who cancelled a VNPay-paid booking (refund record created in §1.4). The **backend API stays intact** because `CustomerManagementPage` still needs POST + `resolve`/`reject` for plate approvals.

**`SmartParking/src/pages/admin/RefundExceptionsPage.tsx`**
- **Remove** the "New Refund Exception" header button and the `CreateModal` (no more manual refund creation on this page).
- **Remove** the "Resolve" quick action and the "Handle" action menu (no workflow transitions from this page).
- **Keep:** search + filters (default `category='refund'`), the list table, and the **detail modal with audit timeline** (read-only).
- Update the page title/description to **"Refund Logs"**: e.g. "Log of customers who refunded their booking using VNPay online payment."
- Optionally add a "source" column (already implied by `exception_type = customer_cancellation`).

**`src/java/controller/RefundExceptionController.java` (optional hardening)**
- Leave `doPost`/`doPut` in place (CustomerManagementPage dependency) — **do not** delete them.
- If desired, add a `source` filter param on the GET list (`exception_type=customer_cancellation`) and/or server-side default so the page only ever returns `category='refund'` rows; the frontend already defaults the filter to `refund`.

### 2.6 Emails & AI assistant

- **`src/java/utils/GmailNotifier.java` (`sendCancellationRefundEmail`)** — the refund rate/amount text is already driven by the returned summary, so it adapts automatically once percentages are config-driven. Keep the "no prepaid amount" branch as-is (cash/no-payment case).
- **`src/java/utils/AIChatboxContent.java` (`ANSWER_CANCEL_REFUND`)** — currently says *"free up to 60 minutes"*, which does **not** match the enforced 24 h/75 % policy. Update the copy to describe the config-driven policy (e.g. *"A full refund applies when you cancel at least 24 hours before arrival; a partial refund (75 %) applies before arrival."*) and keep it in sync with the new defaults. **Also remove** the `FREE_CANCELLATION_MINUTES` reference from the knowledge-base text (currently *"free cancellation <value> min before arrival"*).

### 2.7 Database changes (summary)

1. **`Refund_exception` / `Payment` / `Booking` — no schema change** (no VNPay refund columns are added; no migration file is created).
2. **SystemConfig** — in `MainParkingDB_SeedData.sql` add guarded `IF NOT EXISTS` inserts for the three new keys (defaults `24` / `100` / `75`), and **remove `FREE_CANCELLATION_MINUTES` from every location it appears**:
   - `database/db/MainParkingDB_SeedData.sql` — plain seed insert (line ~135) and guarded `IF NOT EXISTS` block (lines ~1707–1716);
   - `SmartParking/src/pages/admin/SystemConfigPage.tsx` — config entry ("Free Cancellation Window (Minutes)");
   - `src/java/controller/SystemConfigController.java` — update whitelist (line ~211);
   - `src/java/utils/AIChatboxContent.java` — knowledge-base text (line ~314);
   - `docs/SmartParking.postman_collection.json` — config key list (line ~917);
   - `docs/Dui/Plans/Booking.md` — key list (line ~84).

   (Same consolidation approach as the earlier `BOOKING_EARLY_ARRIVAL_MINUTES` removal.)

---

## 3. Phases for Implementation

### Phase 0 — Decision freeze
- Confirm the three SystemConfig key names + defaults (recommended `REFUND_FULL_REFUND_HOURS=24`, `REFUND_FULL_PERCENT=100`, `REFUND_PARTIAL_PERCENT=75` — identical to today's behaviour).
- **`FREE_CANCELLATION_MINUTES` removal is frozen** (no third "no-refund" tier in scope; full removal checklist in §2.7).
- **No real VNPay refund execution is frozen** — the current DB-record refund stays as-is (§2.3).
- Confirm staff/system cancellation stays out of scope.

### Phase 1 — Database (config only, no schema change)
- No new migration / no `Payment` / `Booking` column changes.
- Add guarded seed inserts for `REFUND_FULL_REFUND_HOURS` / `REFUND_FULL_PERCENT` / `REFUND_PARTIAL_PERCENT`; remove `FREE_CANCELLATION_MINUTES` from seed, admin page, config whitelist, AI assistant copy, Postman collection, and docs (per §2.7).

### Phase 2 — Backend policy (config-driven percentages)
- `BookingTrackController.handleCustomerCancel`: read `REFUND_FULL_REFUND_HOURS` / `REFUND_FULL_PERCENT` / `REFUND_PARTIAL_PERCENT`, compute `refundPct` from config (defaults 24/100/75 = today's behaviour).
- `BookingJpaController.customerCancel`: defensive guard so a 0 % tier never writes a refund row.
- `SystemConfigController`: add the three keys to `PUBLIC_KEYS` + `validate(...)`.
- `SystemConfigPage.tsx`: add the three keys, remove `FREE_CANCELLATION_MINUTES`.
- Unit-check boundary (`now == target − 24 h` → full tier) and the cash path.

### Phase 3 — Frontend
- `CancelBookingPage.tsx`: read the three public-config keys, render the policy + `estimatedRefund` from config (fallbacks 24/100/75).
- `RefundExceptionsPage.tsx`: strip create + workflow → read-only **Refund Logs** list/detail/timeline (page title/description updated).
- Update any copy referencing hardcoded "24 hours / 75%" (search `75`, `24`, `100%` on the cancel/track pages).

### Phase 4 — Emails, assistant, tests
- `GmailNotifier.sendCancellationRefundEmail` wording for the no-refund case (adapts automatically from the returned summary).
- `AIChatboxContent.ANSWER_CANCEL_REFUND` sync (and remove the `FREE_CANCELLATION_MINUTES` reference).
- Manual QA matrix:
  - Guest VNPay ≥ 24 h → 100 % refund, refund log row created, Refund Logs page shows it. Customer stays on the page with the summary + receives the refund email — **no VNPay redirect**.
  - Account VNPay ≥ 24 h → same.
  - VNPay < 24 h → cancelled, 75 % refund (partial), log row reflects the partial amount.
  - Change `REFUND_FULL_REFUND_HOURS` to e.g. 6 → tiers move; change percents → amounts and UI follow.
  - Cash → cancelled, 0 % refund (unchanged, no log row).
  - Refund Logs page: no create button, no action buttons, detail + timeline visible.
  - CustomerManagementPage plate approval resolve/reject still works.

### Phase 5 — Rollout & docs
- Apply seed/config changes to all environments; update `README`/plan docs; seed/config verification.

---

## 4. Recommendations / Open Decisions

1. **Keep the current two-tier model; only parameterize it.** Defaults `REFUND_FULL_REFUND_HOURS=24`, `REFUND_FULL_PERCENT=100`, `REFUND_PARTIAL_PERCENT=75` reproduce today's behaviour exactly, so the change is safe and reversible.
2. **`FREE_CANCELLATION_MINUTES` is removed** (decision frozen) — it is unused by the cancellation endpoint and contradicts the enforced policy. It is removed from the seed, admin page, config whitelist, AI assistant copy, Postman collection, and docs (checklist in §2.7). If a future "no refund below X minutes" tier is wanted, add it later as a third config key rather than reviving this one.
3. **No real VNPay refund execution** (decision frozen) — the current system cancellation/refund behaviour is good enough and stays as-is; a VNPay cancellation simply records a `Refund_exception` log row. Adding a real `vnp_Command=refund` call is out of scope (future work if required).
4. **Admin page scope** → convert `RefundExceptionsPage.tsx` into a read-only **Refund Logs** page, but **keep the shared backend POST/PUT** for `CustomerManagementPage`'s plate-approval / ownership-dispute flows (`exception_category='vehicle'`). Do not delete the API.
5. **Staff / system cancellations** → currently produce no refund; keep out of scope unless explicitly requested. (Note `RefundexceptionJpaController.createFromBooking(...)` exists but is unused — a future hook if system cancellations should also refund.)
