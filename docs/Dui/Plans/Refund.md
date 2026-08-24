# Update Refund Flow (VNPay-only, configurable refund policy) + Read-only Admin Refund View — Implementation Plan

**Date:** 2026-08-24
**Scope:** Keep the current customer refund policy (**VNPay-only; ≥ 24 h before arrival → 100 %, < 24 h → 75 %**) but make the threshold and percentages **configurable via SystemConfig** instead of hardcoded. Also convert the **`/admin/refund-exceptions`** page into a **read-only viewer of customer refunds** (remove manual creation / workflow actions on that page).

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

> Note: the 24 h / 75 % rule is **hardcoded** in `handleCustomerCancel` and mirrored in `CancelBookingPage.tsx`. The existing `FREE_CANCELLATION_MINUTES` key (seeded 60) is **unused** by the cancellation endpoint and contradicts this policy — it should be retired and replaced by the new refund keys in §2.1.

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

**Gap:** the refund is only a **database status** (`pending_review`). No real VNPay refund transaction is executed anywhere in the codebase.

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

### 1.6 VNPay payment capture & refund gap

- `PaymentCreateController.handleCreate` (line ~208): for VNPay it sets `booking.vnpay_txn_ref = "TEMP-<ts>"`, then (later in the flow) `BookingJpaController` generates `txnRef = VNPayService.generateTxnRef(bookingId)` (`SP<bookingId><timestamp>`) and updates `booking.vnpay_txn_ref`.
- `PaymentVnPayController` (return callback `/api/v1/payment/return`) verifies the hash and amount, creates the ticket, sends the email. **It does not persist `vnp_TransactionNo` / `vnp_TransactionDate`** from the VNPay response.
- **No VNPay refund call exists** (`vnp_Command=refund`, `vnp_RequestId`, …). The VNPay refund API requires the **original** `vnp_TxnRef` (have it) **and** `vnp_TransactionNo` / `vnp_TransactionDate` (not stored).

### 1.7 System config keys (relevant)

| Key | Default | Present in | Notes |
|---|---|---|---|
| `FREE_CANCELLATION_MINUTES` | **60** | seeded in `MainParkingDB_SeedData.sql` (lines 135, 1678–1687); admin `SystemConfigPage.tsx` ("Free Cancellation Window (Minutes)") | **Obsolete** — unused by the cancellation endpoint; to be retired (§2.1, §2.7) |
| `REFUND_FULL_REFUND_HOURS` *(new)* | **24** | to add: seed + `SystemConfigPage.tsx` + `SystemConfigController.validate` + `PUBLIC_KEYS` | Hours before `target_time` for the full-refund tier (boundary inclusive) |
| `REFUND_FULL_PERCENT` *(new)* | **100** | to add: seed + `SystemConfigPage.tsx` + `SystemConfigController.validate` + `PUBLIC_KEYS` | Refund % for the first tier (0–100) |
| `REFUND_PARTIAL_PERCENT` *(new)* | **75** | to add: seed + `SystemConfigPage.tsx` + `SystemConfigController.validate` + `PUBLIC_KEYS` | Refund % for the second tier (0–100) |
| `FRONTEND_URL` | `http://localhost:5173` | read by `PaymentSupport.getFrontendUrl()` | Used to build redirect URLs |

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
- The unused `FREE_CANCELLATION_MINUTES` key (seeded 60) becomes **obsolete** — it is not read by the cancellation endpoint and contradicts the enforced 24 h/75 % policy. Retire it from the admin page and seed (same approach as the earlier `BOOKING_EARLY_ARRIVAL_MINUTES` consolidation) unless a third "no-refund" tier is requested later.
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

### 2.3 VNPay — actually execute the refund

The requirement "we will refund if the customer is using VNPay online payment" implies the money must be returned via VNPay, not just flagged in the DB. This is the **biggest new piece**.

**2.3.1 Capture the original VNPay transaction (prerequisite)**

`PaymentVnPayController` (return callback) currently discards `vnp_TransactionNo`, `vnp_TransactionDate`, `vnp_Amount`. Add a DB migration to store them so refunds can be built:

- New columns on `dbo.Payment` (recommended) or `dbo.Booking`:
  - `vnp_transaction_no varchar(50) NULL`
  - `vnp_transaction_date varchar(14) NULL` (format `yyyyMMddHHmmss`)
- In `PaymentVnPayController` success branch, write `vnp_TransactionNo` / `vnp_TransactionDate` onto the ticket's `Payment` row before redirecting.
- Migration file following the repo convention: `database/db/2026-08-24_vnpay_refund_flow.sql` (mirror `database/db/outdated/...` naming; keep it in `database/db/` like the active migrations).

**2.3.2 Add a VNPay refund call**

Extend `src/java/utils/VNPayService.java` with a `refund(...)` method using the VNPay refund API (`POST https://sandbox.vnpayment.vn/merchantv1/api/refund`, `vnp_Version=2.1.0`, `vnp_Command=refund`, `vnp_TxnRef` = `booking.vnpay_txn_ref`, `vnp_TransactionNo` + `vnp_TransactionDate` from the payment record, `vnp_Amount` = refund amount × 100, `vnp_TransactionType` = `02` full refund, `vnp_CreateBy`, `vnp_CreateDate`, `vnp_IpAddr`, `vnp_SecureHash` HMAC-SHA512 over sorted fields), and a `verifyRefundResult(...)` helper.

- **Verify exact field names against current VNPay docs before coding** (sandbox keys in `constants/ParkingConstants`).
- New small service (e.g. `src/java/service/VnPayRefundService.java`) or a method in `BookingJpaController`/`RefundexceptionJpaController` that:
  1. finds the payment + `vnpay_txn_ref`,
  2. calls `VNPayService.refund(...)`,
  3. on `vnp_ResponseCode == "00"` → set `Refund_exception.status='resolved'`, `payment.status='refunded'`, `resolved_at=now`, record audit;
  4. on failure → `status='failed'` (existing `retry` action / manual review can handle it), `payment.status='refund_failed'`.

**2.3.3 When to call it (decision — see §4)**

Two options:
- **(A, recommended)** **Automatic at cancellation time.** Inside `customerCancel(...)` (or right after it returns) for any eligible refund (`refundAmount > 0` — i.e. whichever config tier applied), fire the VNPay refund asynchronously and update the `Refund_exception` status from the result. This matches "admin page = view only" (nothing for the manager to approve — the refund just happens and is shown).
- **(B)** Keep the current `pending_review` workflow and execute the VNPay refund when a manager approves (keeps the `approve` action but makes it actually call VNPay).

The plan below assumes **(A)** for the customer flow; §4 lists it as the main decision to confirm.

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
- Since **guests and account customers share this page** (via `TrackPage`), both flows are covered by one change.

**`SmartParking/src/pages/admin/SystemConfigPage.tsx`**
- Add the three new keys with labels/descriptions (e.g. "Full Refund Threshold (Hours)", "Full Refund Percent", "Partial Refund Percent"), `type: 'number'` with `min`/`max` (0–100 for percents).
- Remove the now-obsolete `FREE_CANCELLATION_MINUTES` entry.

**`SmartParking/src/pages/customer/TrackPage.tsx` / `BookingBaseServlet.appendTrackingBookingJson`**
- No structural change needed — `refundPercentage`/`refundStatus`/`refundAmount` are already returned and rendered. They update automatically once the backend reads the config.

### 2.5 Admin `/admin/refund-exceptions` → read-only viewer

Scope: the **page** becomes a viewer of customer refunds only. The **backend API stays intact** because `CustomerManagementPage` still needs POST + `resolve`/`reject` for plate approvals.

**`SmartParking/src/pages/admin/RefundExceptionsPage.tsx`**
- **Remove** the "New Refund Exception" header button and the `CreateModal` (no more manual refund creation on this page).
- **Remove** the "Resolve" quick action and the "Handle" action menu (no workflow transitions from this page).
- **Keep:** search + filters (default `category='refund'`), the list table, and the **detail modal with audit timeline** (read-only).
- Update the header description: e.g. "View customer-initiated VNPay refunds and their status."
- Optionally add a "source" column (already implied by `exception_type = customer_cancellation`).

**`src/java/controller/RefundExceptionController.java` (optional hardening)**
- Leave `doPost`/`doPut` in place (CustomerManagementPage dependency) — **do not** delete them.
- If desired, add a `source` filter param on the GET list (`exception_type=customer_cancellation`) and/or server-side default so the page only ever returns `category='refund'` rows; the frontend already defaults the filter to `refund`.

### 2.6 Emails & AI assistant

- **`src/java/utils/GmailNotifier.java` (`sendCancellationRefundEmail`)** — the refund rate/amount text is already driven by the returned summary, so it adapts automatically once percentages are config-driven. Keep the "no prepaid amount" branch as-is (cash/no-payment case).
- **`src/java/utils/AIChatboxContent.java` (`ANSWER_CANCEL_REFUND`)** — currently says *"free up to 60 minutes"*, which does **not** match the enforced 24 h/75 % policy. Update the copy to describe the config-driven policy (e.g. *"A full refund applies when you cancel at least 24 hours before arrival; a partial refund (75 %) applies before arrival."*) and keep it in sync with the new defaults.

### 2.7 Database changes (summary)

1. `Payment` (+2 columns): `vnp_transaction_no`, `vnp_transaction_date` (for VNPay refunds) — migration `database/db/2026-08-24_vnpay_refund_flow.sql`.
2. `Refund_exception` — **no schema change** (already has status, amounts, timeline fields).
3. **SystemConfig seed** — in `MainParkingDB_SeedData.sql` add guarded `IF NOT EXISTS` inserts for the three new keys (defaults `24` / `100` / `75`), and remove/obsolete `FREE_CANCELLATION_MINUTES` (lines ~135 and ~1678–1687).

---

## 3. Phases for Implementation

### Phase 0 — Decision freeze
- Confirm the three SystemConfig key names + defaults (recommended `REFUND_FULL_REFUND_HOURS=24`, `REFUND_FULL_PERCENT=100`, `REFUND_PARTIAL_PERCENT=75` — identical to today's behaviour).
- Confirm whether to retire the unused `FREE_CANCELLATION_MINUTES` key.
- Confirm §2.3.3: **automatic** refund at cancellation (A) vs **manager-approval** refund (B).
- Confirm staff/system cancellation stays out of scope.

### Phase 1 — Database
- Create `database/db/2026-08-24_vnpay_refund_flow.sql` (Payment columns) + apply to dev DB.
- Update `MainParkingDB.sql` (base schema) and any entity mapping (`dto/Payment.java`) for the new columns.
- Add guarded seed inserts for `REFUND_FULL_REFUND_HOURS` / `REFUND_FULL_PERCENT` / `REFUND_PARTIAL_PERCENT`; remove `FREE_CANCELLATION_MINUTES` from seed + admin page.

### Phase 2 — Backend policy (no VNPay call yet)
- `BookingTrackController.handleCustomerCancel`: read `REFUND_FULL_REFUND_HOURS` / `REFUND_FULL_PERCENT` / `REFUND_PARTIAL_PERCENT`, compute `refundPct` from config (defaults 24/100/75 = today's behaviour).
- `BookingJpaController.customerCancel`: defensive guard so a 0 % tier never writes a refund row.
- `SystemConfigController`: add the three keys to `PUBLIC_KEYS` + `validate(...)`.
- `SystemConfigPage.tsx`: add the three keys, remove `FREE_CANCELLATION_MINUTES`.
- Unit-check boundary (`now == target − 24 h` → full tier) and the cash path.

### Phase 3 — VNPay refund execution
- Capture `vnp_TransactionNo` / `vnp_TransactionDate` in `PaymentVnPayController`.
- Add `VNPayService.refund(...)` + result verify (verify field names against VNPay docs).
- Add refund executor wired into the customer-cancel path (auto, per decision) that updates `Refund_exception` + `Payment.status` + audit on success/failure.

### Phase 4 — Frontend
- `CancelBookingPage.tsx`: read the three public-config keys, render the policy + `estimatedRefund` from config (fallbacks 24/100/75).
- `RefundExceptionsPage.tsx`: strip create + workflow → read-only list/detail/timeline.
- Update any copy referencing hardcoded "24 hours / 75%" (search `75`, `24`, `100%` on the cancel/track pages).

### Phase 5 — Emails, assistant, tests
- `GmailNotifier.sendCancellationRefundEmail` wording for the no-refund case.
- `AIChatboxContent.ANSWER_CANCEL_REFUND` sync.
- Manual QA matrix:
  - Guest VNPay ≥ 24 h → 100 % refund, refund row created (status per §2.3.3 decision), admin page shows it.
  - Account VNPay ≥ 24 h → same.
  - VNPay < 24 h → cancelled, 75 % refund (partial), refund row reflects the partial amount.
  - Change `REFUND_FULL_REFUND_HOURS` to e.g. 6 → tiers move; change percents → amounts and UI follow.
  - Cash → cancelled, 0 % refund (unchanged).
  - Admin page: no create button, no action buttons, detail + timeline visible.
  - CustomerManagementPage plate approval resolve/reject still works.

### Phase 6 — Rollout & docs
- Apply migration to all environments; update `README`/plan docs; seed/config verification.

---

## 4. Recommendations / Open Decisions

1. **Keep the current two-tier model; only parameterize it.** Defaults `REFUND_FULL_REFUND_HOURS=24`, `REFUND_FULL_PERCENT=100`, `REFUND_PARTIAL_PERCENT=75` reproduce today's behaviour exactly, so the change is safe and reversible.
2. **Retire `FREE_CANCELLATION_MINUTES`** — it is unused by the cancellation endpoint and contradicts the enforced policy. If a future "no refund below X minutes" tier is wanted, add it later as a third config key rather than reviving this one.
3. **Automatic vs manual refund execution** → recommended **automatic** at cancellation time (matches "admin page = view only"). If the team wants a human check first, keep the `approve` workflow but make it call the real VNPay refund API (option B in §2.3.3).
4. **Admin page scope** → make `RefundExceptionsPage.tsx` read-only, but **keep the shared backend POST/PUT** for `CustomerManagementPage`'s plate-approval / ownership-dispute flows (`exception_category='vehicle'`). Do not delete the API.
5. **Staff / system cancellations** → currently produce no refund; keep out of scope unless explicitly requested. (Note `RefundexceptionJpaController.createFromBooking(...)` exists but is unused — a future hook if system cancellations should also refund.)
6. **VNPay sandbox details** → confirm exact refund request/response field names and the full-vs-partial `vnp_TransactionType` value with current VNPay documentation before implementing `VNPayService.refund(...)`.
