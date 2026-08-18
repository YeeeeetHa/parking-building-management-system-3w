# Remake Check-in / Check-out QR Scanner — Implementation Plan

**Date:** 2026-08-17
**Scope:** Remake the gate QR scanner so it uses only **2 cameras** — one for **QR decoding**, one for **capturing the customer's face at check-in** — and re-plan how all existing check-in/check-out information, business rules and payment flows map onto that simpler hardware setup.

> This document is the **plan** (not the implementation). It is ordered as requested:
> 1. Current state of the QR scanner
> 2. Things to implement for the remake
> 3. Phases for implementation
> 4. Recommendations
>
> All file paths, endpoint URLs, roles, config keys and rule values below were verified against the codebase on 2026-08-17.

---

## 1. Current State of the QR Scanner

### 1.1 Architecture & files

| Layer | Stack | Notes |
|---|---|---|
| Backend | Java 8 servlets (`javax.servlet`), EclipseLink JPA, MS SQL Server 2019 | Controllers are plain `@WebServlet` classes; no Spring |
| Frontend | React + TypeScript + Vite (`SmartParking/`) | Bootstrap UI, `html5-qrcode` loaded from `https://unpkg.com/html5-qrcode` |
| DB | MS SQL Server (`database/db/MainParkingDB.sql` + `MainParkingDB_SeedData.sql`) | `Booking`, `Ticket`, `QR_card`, `Payment`, `Parking_slot`, `SystemConfig`, … |

Key files:

- `SmartParking/src/components/QrScanner.tsx` — the entire scanner logic (cameras, OCR, evidence, decisions).
- `SmartParking/src/pages/staff/QrScannerPage.tsx` — `/staff/qr-scanner` (roles: `manager`, `staff`, `attendant`).
- `SmartParking/src/pages/admin/QrScannerPage.tsx` — `/admin/qr-scanner` (role: `manager` only).
- `SmartParking/src/pages/staff/WalkInPage.tsx` — `/staff/walk-in` (separate manual walk-in form, **no cameras**).
- Customer QR pages: `pages/customer/BookingQrPage.tsx`, `UseBookingPage.tsx`, `CustomerDashboardPage.tsx`, `MyBookingsPassesPage.tsx`.
- `src/java/controller/QRScanController.java` — `POST /api/v1/scan/qr`.
- `src/java/controller/QRScanPreviewController.java` — `POST /api/v1/scan/qr/preview`.
- `src/java/controller/QRScanEvidenceController.java` — `GET|POST /api/v1/scan/evidence`.
- `src/java/controller/LicensePlateOcrController.java` — `POST /api/v1/ocr/license-plate`.
- `src/java/dao/TicketJpaController.java` — `processQrScan(...)` is the core check-in/check-out engine (~line 682).
- `src/java/service/QrPreviewService.java`, `service/QrCardService.java`, `service/LicensePlateOcrService.java`.
- `src/java/utils/QRUtils.java`, `utils/ParkingExceptionPolicy.java`, `utils/PaymentStatus.java`, `utils/PaymentValidationService.java`.

### 1.2 Cameras today — **3 cameras**, no face capture

| # | Internal name | Storage key | Purpose today |
|---|---|---|---|
| 1 | QR camera (`selectedCameraId`) | `sp_selected_camera_id` | Decodes QR via `html5-qrcode` (`fps: 15`, `qrbox` 350×350). |
| 2 | Camera 1 (`cameraA`) | `sp_evidence_camera_a_id` | Evidence photo **and** source for license-plate OCR ("Reads from Camera 1"). |
| 3 | Camera 2 (`cameraB`) | `sp_evidence_camera_b_id` | Second evidence photo only (no OCR). |

> **Correction to the assumed state:** the project does **not** currently have a dedicated face-capture camera. The three cameras are QR + two generic evidence cameras, where Camera 1 doubles as the license-plate OCR source. If `cameraA` and `cameraB` resolve to the same device, only one photo is taken and duplicated. Preferred devices are auto-detected by label (`iriun webcam`, `droidcam`, …).
>
> **Camera hardware note (final):** these labels are only *device-name hints*, not hard requirements. After the remake the QR camera will be the **iriun webcam** device (a phone-as-webcam), and the face camera will be a **normal built-in/external webcam**.

### 1.3 Frontend flow / state machine (`QrScanner.tsx`)

States: `Idle → Loading cameras → Camera ready → Starting → Scanning → Processing → (AwaitingDecision | ManualCheckInOverride) → success/error → resume`.

On a successful decode (`onScanSuccess` → `submitScan`):

1. **Decode** — `html5-qrcode` fires `onScanSuccess(decodedString)`; a cooldown (`POST_SCAN_COOLDOWN_MS`, **3 s** after the remake) ignores the same QR re-decoded too fast.
2. **Preview** — `POST /api/v1/scan/qr/preview` `{ qrText }` returns `action`.
   - If `action === 'CHECK_IN'`:
     - capture evidence from Camera 1 + Camera 2 (`captureEvidencePhotos`),
     - run OCR on Camera 1's frame (`runLicensePlateOcr`),
     - if OCR `≠ MATCH` → stop and show **manual check-in override** ("Staff visual confirmation" → `handleManualCheckInOverride` → resubmit with `bypassOcrCheckIn = true`).
3. **Commit** — `POST /api/v1/scan/qr` `{ qrText, observedVehicleType?, scanDecision?, observedPlate? }`.
4. **CHECK_OUT** — load stored check-in evidence (`GET /api/v1/scan/evidence?ticketId=`), capture check-out evidence, run OCR again after checkout.
5. **PAYMENT_REQUIRED** — show `Paid` / `Unpaid` buttons; `Paid` resubmits with `scanDecision='paid'` (staff-confirmed cash payment); `Unpaid` resets to scanning.
6. **Success/error** — show result, auto-resume scanning after cooldown.

### 1.4 Manual inputs supported

- **Manual QR text** — textarea + "Submit QR text" (placeholder `PARKING_TICKET:TICKET_ID=...;TOKEN=...`).
- **Observed vehicle type** — `<select>` (`Motorbike` / `Sedan / Car` / `SUV / Van / Truck`) → sent as `observedVehicleType`.
- **OCR image upload** — file input that calls `runLicensePlateOcr(file)` (manual plate photo upload).
- **Decision buttons** — `Paid` / `Unpaid` at the payment gate.
- **Confirm check-in** — manual override when OCR blocks check-in.

### 1.5 Backend endpoints (scanner)

| Endpoint | Method | Payload | Purpose |
|---|---|---|---|
| `/api/v1/scan/qr/preview` | POST | `{ qrText }` | Resolve ticket/token, return `CHECK_IN` vs `CHECK_OUT` + booking metadata |
| `/api/v1/scan/qr` | POST | `{ qrText, observedVehicleType?, scanDecision?, observedPlate?, observedSlot? }` | Execute check-in/check-out |
| `/api/v1/scan/evidence` | POST | `{ ticketId, action, cameraA (base64), cameraB (base64) }` | Save evidence JPEGs to disk (per-ticket folder, max 4 MB each) |
| `/api/v1/scan/evidence?ticketId=` | GET | query | Return saved evidence photos as base64 data URLs |
| `/api/v1/ocr/license-plate` | POST | multipart `image`, `ticketId?`, `action?`, `expectedPlate?` | License plate OCR + match result |

Roles for scan endpoints: `manager`, `staff`, `parking_staff`, `attendant` (`utils/AuthUtils.requireRole`).

### 1.6 Core scan logic — `TicketJpaController.processQrScan(...)`

Single transaction, native SQL with `UPDLOCK, ROWLOCK` on `Ticket`:

- Parse & validate: ticket exists, `qr_token` matches, token not expired (`QR_EXPIRED`), booking not `expired`/`cancelled`/`completed`, ticket not already `CHECKED_OUT`.
- **CHECK_IN** (first scan, ticket `ACTIVE`):
  1. Optional plate match → `VEHICLE_CHANGE_APPROVAL_REQUIRED` on mismatch.
  2. Optional slot match → `WRONG_SLOT`.
  3. Arrival window via `ParkingExceptionPolicy.evaluateArrival(now, target, EARLY_CHECK_IN_MINUTES, GRACE_PERIOD_MINUTES)`:
     - `TOO_EARLY` → `EARLY_ARRIVAL`.
     - `NO_SHOW` → expire booking + cancel ticket + release slot (`LATE_NO_SHOW` / `BOOKING_WINDOW_ENDED`).
  4. Booking must be `active` (`BOOKING_NOT_ACTIVE`).
  5. Vehicle type match → `VEHICLE_TYPE_CHANGE_APPROVAL_REQUIRED`; slot/type fit → `WRONG_VEHICLE_SIZE`.
  6. Slot availability → alternative-slot relocation (`LATE_EXIT_SLOT_OVERLAP`), then set slot `Occupied`, ticket `CHECKED_IN` + `entry_time`, booking `occupied`, write `Parking_log CHECK_IN`.
- **CHECK_OUT** (ticket `CHECKED_IN`, booking `occupied`):
  1. Compute fee (`calculateCheckoutFee`, with booking-time rate snapshot replay) + `overdueFee`.
  2. If settled amount < fee → treat as unpaid.
  3. **Payment gate:** if unpaid and no `decisionPaid` → HTTP 402 `PAYMENT_REQUIRED` (action `PAYMENT_REQUIRED`).
  4. If `decisionPaid` → `markManualPaymentReceived` (cash `Verified`).
  5. Set ticket `CHECKED_OUT` + `check_out_time`, finalize `Payment` (fee breakdown: `base_fee`, `extra_hours_fee`, `peak_surcharge`, `overdue_fee`, `discount`, `final_amount`, `billed_hours`).
  6. `overstay_minutes` + `overstay_penalty` written to `Booking`; message `"Overstay conflict penalty: X VND"`.
  7. Slot → `Reserved` if a next booking exists, else `Empty`; write `Parking_log CHECK_OUT`.

### 1.7 Business rules (exact values)

| Rule | Source | Default | Enforced at |
|---|---|---|---|
| QR token TTL / rotation | `SystemConfig.QR_TOKEN_TTL_SECONDS` | **60 s** (min 5) | `ensureFreshQrToken()` / scan `QR_EXPIRED` check; frontend auto-refreshes |
| Check-in late grace | `GRACE_PERIOD_MINUTES` | **30 min** | `processQrScan` → `evaluateArrival` |
| Check-in early window | `EARLY_CHECK_IN_MINUTES` | **30 min** | `processQrScan` → `evaluateArrival` (`TOO_EARLY` before target − 30) |
| Manual check-in early gate | `BOOKING_EARLY_ARRIVAL_MINUTES` | **15 min** | `BookingJpaController.checkIn()` (manual ledger) |
| Turnaround buffer | `BOOKING_TURNAROUND_BUFFER_MINUTES` | **5 min** | `createAdvanceBooking()` |
| No-show limits | `NO_SHOW_LIMIT` / `NO_SHOW_WINDOW_DAYS` | **3** / **30 days** | `createAdvanceBooking()` |
| Max active bookings | `MAX_ACTIVE_BOOKINGS_PER_USER` | **5** | `createAdvanceBooking()` |
| Slot hold during booking | `SLOT_HOLD_MINUTES` | **10 min** | `PaymentController` |
| Scan cooldown | `POST_SCAN_COOLDOWN_MS` (frontend const) | **3000 ms** (today 5000; reduced per remake) | `QrScanner.tsx` |

QR formats (`utils/QRUtils`):

- Ticket: `PARKING_TICKET:TICKET_ID=<id>;TOKEN=<token>` (token = 43-char URL-safe base64 from 32 random bytes).
- Walk-in card: `WALKIN_CARD:CARD_CODE=<code>;TOKEN=<token>`.
- Short human code: 8-char Crockford base-32 (no `0/O/1/I/L`).

Payment rules (`utils/PaymentStatus`, `utils/PaymentValidationService`):

- Cash: `Pending → Collected → Verified` only; checkout allowed only when `Verified`.
- VNPay: set directly to `Verified` (`paid`/`success`/`completed` also map to Verified).
- "No checkout path can bypass required payment verification."

### 1.8 Data model relevant to evidence/face

- `Ticket`: `entry_image_url`, `license_plate_snapshot`, `qr_code`, `qr_token`, `qr_token_expires_at`, `ticket_code`, `status` (`ACTIVE`/`CHECKED_IN`/`CHECKED_OUT`/`CANCELLED`), `ticket_type` (`BOOKING`/`WALK_IN`), `monthly_pass_id`, `expected_check_out_at`, `note`.
- `Booking`: `customer_name`, `customer_phone`, `license_plate`, `vehicle_type_id`, `slot_id`, `target_time`, `departure_time`, `status`, `payment_method` (`Cash`/`VNPay`), `source_type` (`CUSTOMER`/`STAFF`/`WALK_IN`), `overstay_minutes`, `overstay_penalty`.
- `Payment`: fee snapshot columns + `status` + `collected_by_staff_id` / `verified_by_staff_id`.
- `QR_card` + `QR_card_session` (fixed walk-in cards).
- `License_plate_ocr_log`: `event_type`, `expected_plate`, `detected_plate`, `confidence`, `match_result`, `ocr_status`, `image_path`, `provider`.
- `Parking_log`: `ticket_id`, `staff_id`, `action`, `action_time`, `note` (audit trail of `CHECK_IN` / `CHECK_OUT`).

### 1.9 What is **not needed** / **missing** (gap analysis)

| # | Item | Current | Gap / verdict |
|---|---|---|---|
| 1 | Face capture at check-in | **None** — no face camera, no face storage, no face endpoint | Must be built from scratch |
| 2 | Dedicated face image storage | `Ticket.entry_image_url` exists but is **not used by the scanner** | Add `Ticket.face_image_path` (disk path of the check-in face photo); reuse `entry_image_url` for the exit photo |
| 3 | 3-camera dependency | QR + Camera 1 + Camera 2 | Reduce to 2 (remove Camera 2, repurpose Camera 1) |
| 4 | License-plate OCR | Blocks check-in when OCR ≠ `MATCH` (Camera 1 frame) | **Removed entirely** — only face is captured, plate capture is not needed |
| 5 | Check-out evidence | Captures Camera 1 + Camera 2 | Accepted: capture the **QR camera frame** at exit; face is check-in only |
| 6 | Monthly-pass checkout payment | `processQrScan` has **no monthly-pass branch**; monthly-pass tickets have **no `Payment` row** (`createTicketForMonthlyPass` skips `ensurePayment`) | **Bug:** monthly-pass checkout wrongly returns `PAYMENT_REQUIRED` (`is_paid = 0`). Fix: **price = 0** (pass already bought) and **no overstay policy** for monthly passes |
| 7 | Walk-in face capture | Walk-in is a separate manual form (`WalkInPage.tsx`), no cameras | **Must add face capture** to the walk-in page |
| 8 | Face privacy/retention | n/a | No consent/retention policy in code; needs cleanup scheduler + policy page + audit |
| 9 | Human-readable scan errors | Backend returns raw codes (`TOKEN_MISMATCH`, `QR_EXPIRED`, …) | Add a friendly error map on the scanner page |
| 10 | Problem-slot check-in | `processQrScan` silently auto-relocates a `Maintenance` slot | Add a **Relocate** button (staff must select a reason first, then relocate; the reason + staff + slot change are logged) instead of surfacing distinct slot-problem codes |

---

## 2. Things to Implement for the Remake

### 2.1 Target camera layout — **2 cameras**

| # | Internal name | Device | Purpose after remake |
|---|---|---|---|
| 1 | QR camera | **iriun webcam** (label only) | Decode QR (unchanged — `html5-qrcode`). |
| 2 | Face camera | **normal webcam** | Capture the customer's face **at check-in** (repurposed from old `cameraA`). |

Removed: old **Camera 2 (`cameraB`)** and its storage key, preview tile, and capture path.

> "iriun webcam" / "normal webcam" are just **device-label hints** for the camera dropdown, not a hard dependency — staff can still pick any available device.

### 2.2 Changes per layer

#### Frontend — `SmartParking/src/components/QrScanner.tsx`

- **Remove** all `cameraB` state, refs, storage key (`sp_evidence_camera_b_id`), preview `<video>`, select, tile, and `captureEvidencePhotos` dual-camera logic.
- **Rename/repurpose** `cameraA` → face camera:
  - storage key → `sp_face_camera_id`;
  - label "Camera 1" → "Face camera" (normal webcam);
  - capture semantics → "capture customer face", not "evidence + plate OCR".
- **Remove license-plate OCR entirely** (plate capture is not needed):
  - delete `runLicensePlateOcr`, `ocrAllowsCheckIn`, `ocrBlockMessage`, `handleOcrFile`, `ManualCheckInOverride`, the OCR panel and the "Read plate / Upload" controls;
  - no `observedPlate` is sent from the scanner anymore (the backend plate check is simply skipped).
- **Reduce cooldown:** `POST_SCAN_COOLDOWN_MS` `5000 → 3000`.
- **Check-in flow (new):** preview → if `CHECK_IN`, capture **one face photo** from the face camera → `POST /api/v1/scan/face` → commit `POST /api/v1/scan/qr`.
- **Check-out flow (new):** preview → `CHECK_OUT` → load stored check-in face photo (`GET /api/v1/scan/face?ticketId=`) for on-screen reference → commit; capture the **QR camera frame** as exit evidence (`POST /api/v1/scan/evidence`).
- **Manual inputs kept:** manual QR text, observed vehicle type, Paid/Unpaid. (OCR upload removed.)
- Update the right-hand panel: single "Face capture" section (live preview + captured thumbnail) replacing the two "Camera 1 / Camera 2" tiles and the 4-tile evidence grid (becomes 2 tiles: Check-in face, Check-out exit photo).
- **Human-readable messages:** add a centralized error-code → friendly text map (**English**) in `QrScanner.tsx`; always show friendly text, never raw codes like `TOKEN_MISMATCH` (see §2.7).
- **Relocate button (reason + audit):** show a **Relocate** button on the scanner (available at check-in, and whenever a slot problem is detected). Before staff can relocate they must pick a **reason** from a dropdown — draft list: "Incorrect Vehicle Type", "Slot is in maintenance", "Slot is blocked", "Slot is unavailable", "Previous vehicle has not left", "Wrong slot", "Vehicle does not fit the slot", "Equipment / sensor issue", "Customer request", "Safety / obstruction", "Other" (see §2.8, list is for review/edit). After the relocate completes, the chosen reason, staff, booking and from/to slots are written to the audit log (`Parking_log` / `Audit_log`).
- **Two pages share this component:** `staff/QrScannerPage.tsx` and `admin/QrScannerPage.tsx` both render `<QrScanner />`, so the remake is done once here and both routes update automatically (see §2.9).

#### Backend — Java controllers/services

**Controller package reorganization (readability — school project):**

- Introduce a `controller.scan` subpackage and move the gate controllers there: `QRScanController`, `QRScanPreviewController`, `QRScanEvidenceController`, and the new `FaceCaptureController`. `@WebServlet` URL patterns stay the same, so no frontend changes are needed.
- **Split large multi-API controllers into smaller, single-purpose controllers.** Candidates (exact split finalized during implementation):
  - `PaymentController` (`/api/v1/payment/*` — creation, VNPay build/return, slot hold, quote, CAPTCHA, monthly-pass eligibility) → `controller/payment/` with e.g. `PaymentCreateController`, `PaymentVnPayController`, `PaymentHoldController`, `PaymentQuoteController`.
  - `MonthlyPassAPIController` (`/api/v1/monthly-pass/*` — plans, purchase, renew, vnpay-return) → `controller/monthlypass/` with `MonthlyPassPlanController`, `MonthlyPassPurchaseController`, `MonthlyPassRenewController`.
  - Existing `controller/booking/`, `controller/feedback/`, `controller/issue/` packages already follow this pattern — extend it.
- Keep `dao/`, `service/`, `utils/` unchanged; only controller files move/split.

**Face capture:**

- **New `controller/scan/FaceCaptureController`** — `POST /api/v1/scan/face`:
  - payload `{ ticketId, action, image (base64 JPEG) }`;
  - validate staff role (`manager`, `staff`, `parking_staff`, `attendant`);
  - save to the face-image directory (see §2.2 Database), max ~4 MB;
  - update `Ticket.face_image_path` with the saved disk path (check-in only);
  - write `Parking_log` (`FACE_CAPTURED`) and `Audit_log`.
  - `GET /api/v1/scan/face?ticketId=` → return the stored face photo (base64 data URL) for check-out reference.
- **Remove license-plate OCR** from the gate flow: delete/deprecate `LicensePlateOcrController` and `LicensePlateOcrService` usage by the scanner (the `License_plate_ocr_log` table can be kept for historical data or dropped in the migration).
- **Slim `QRScanEvidenceController`:** drop the `cameraA`/`cameraB` contract; keep a single-image contract for the **exit photo** (`{ ticketId, action: 'CHECK_OUT', image }`) and reuse `Ticket.entry_image_url` to store it.

**Fix monthly-pass checkout** in `TicketJpaController.processQrScan`:

- include `t.monthly_pass_id` in the scan SELECT and add `isMonthlyPass` to the logic;
- when `isMonthlyPass`:
  - **price = 0** (the pass was already bought) → skip `calculateCheckoutFee` and `PAYMENT_REQUIRED`;
  - **no overstay policy** → skip `overstay_minutes` / `overstay_penalty` / overdue fee for monthly-pass tickets;
  - checkout completes without a manual "Paid" click.

**Keep unchanged:** `processQrScan`'s slot/vehicle-type checks driven by `observedSlot` / `observedVehicleType` (manual inputs). The `observedPlate` check becomes dormant since the scanner no longer sends it.
- **Relocate action with reason + audit:** stop silently auto-relocating problem slots. Add an explicit relocate action for the scanner that requires a staff-selected **reason**; extend `/api/v1/bookings/relocate*` to accept `active` (check-in) bookings and a `reason` parameter, and persist every relocate (staff, reason, from-slot → to-slot) to `Parking_log` / `Audit_log` (see §2.8).
- **Ensure every scan error carries a friendly `message`** in the JSON response so the scanner can always display readable text (see §2.7).

#### Database

- New migration file `database/outdated/2026-08-17_face_capture.sql`:
  - `ALTER TABLE dbo.Ticket ADD face_image_path NVARCHAR(500) NULL;` — stores the **check-in face photo disk path**.
  - (Optional) `ALTER TABLE dbo.Ticket ADD exit_image_path NVARCHAR(500) NULL;` — only if we don't reuse `entry_image_url`; recommended to **reuse `entry_image_url`** for the exit photo instead.
- New `SystemConfig` keys (seeded in `MainParkingDB_SeedData.sql`):
  - `FACE_CAPTURE_ENABLED` (default `true`);
  - `FACE_CAPTURE_REQUIRED` (default `true`; missing face photo blocks check-in, with manual override);
  - `FACE_IMAGE_RETENTION_DAYS` (default `30`; cleanup window).

#### Where face images are stored

- **Disk:** under the existing scan-evidence data directory (same root used by `QRScanEvidenceController`), in a per-ticket subfolder:
  `<app-data>/scan-evidence/<ticketId>/CHECK_IN_face.jpg` (and `<ticketId>/CHECK_OUT_exit.jpg` for the exit photo).
- **DB:** the **relative or absolute path** is written to `Ticket.face_image_path` (check-in) and `Ticket.entry_image_url` (exit). Do not store raw base64 in the DB — only the path.
- **Serve/read:** `GET /api/v1/scan/face?ticketId=` reads the file from disk and returns it as a base64 data URL (staff-only), so the DB only ever holds a path.

#### Face capture cleanup & policy

- **Cleanup scheduler** (`controller/BookingExpirationScheduler` is the existing pattern): add a periodic job (e.g. hourly/daily) that deletes face/exit images older than `FACE_IMAGE_RETENTION_DAYS` and nulls the corresponding `face_image_path` / `entry_image_url`.
- **Policy page change** (`SmartParking/src/pages/admin/SystemConfigPage.tsx`, route `/admin/system-config`, roles admin write / manager read-only):
  1. Add entries to the `PARAMETERS` array for `FACE_CAPTURE_ENABLED` (type `select`), `FACE_CAPTURE_REQUIRED` (type `select`), `FACE_IMAGE_RETENTION_DAYS` (type `number`, min 1).
  2. The page already reads `GET /api/v1/admin/config` and saves via `POST /api/v1/admin/config` (`key` + `value`), so **no new API is needed** — only the `PARAMETERS` entries plus the seeded DB rows.
  3. (Optional) Add the keys to the public `PUBLIC_KEYS` list in `SystemConfigController` only if customers need to see them; by default keep them admin-only.
- **Privacy notice:** append a line to `SmartParking/src/pages/public/PrivacyPolicyPage.tsx` about face image collection at the gate and the retention period.

### 2.3 How each existing piece of information is handled

| Existing info | Where it lives | After remake |
|---|---|---|
| Customer type (guest / account) | `Booking.source_type`, `Customer.customer_id`, `BookingTrackController` (guest) | Unchanged — scan path is identical; face capture applies to both |
| Walk-in customers | `WalkInController` / `WalkInJpaController.createAndCheckIn` | **Add face capture** (same `POST /api/v1/scan/face` contract) and **auto-select slot** (reference the customer book page's Auto-pick Slot) |
| Normal booking vs monthly pass | `Ticket.monthly_pass_id`, `Booking.payment_method` | Same QR; monthly pass: **price = 0, no overstay policy** (fixed in §2.2) |
| Rotating ticket QR | `Ticket.qr_token` + `qr_token_expires_at` (`QR_TOKEN_TTL_SECONDS=60`) | Unchanged — face capture is orthogonal to token rotation |
| Payment (VNPay vs cash) | `Payment.status`, `PaymentStatus` machine | Unchanged gate at checkout; face capture is check-in only, so it does not interact with payment |
| Check-in too soon / no-show | `EARLY_CHECK_IN_MINUTES`, `GRACE_PERIOD_MINUTES`, `evaluateArrival` | Unchanged; face photo captured only after arrival is `ALLOWED` |
| Penalty for overstay | `overstay_minutes`, `overstay_penalty`, `overdueFee` | Unchanged; still shown in scan result |
| License plate verification | `LicensePlateOcrService` (Plate Recognizer), `License_plate_ocr_log` | **Removed** — only face is captured; plate capture not needed |
| Evidence photos | `QRScanEvidenceController` (disk) | Face capture at check-in; QR-camera exit photo at check-out |

### 2.4 Decision points (resolved)

1. **Check-out evidence — ACCEPTED:** capture the **QR camera frame** as exit evidence; the stored check-in face is shown as reference.
2. **OCR — RESOLVED:** no plate capture. License-plate OCR is **removed entirely**; only the face is captured.
3. **Monthly-pass fee at checkout — ACCEPTED:** **price = 0** (pass already bought) and **no overstay policy** for monthly passes.
4. **Face capture failure — ACCEPTED:** if `FACE_CAPTURE_REQUIRED=true` and no face photo, block check-in with a manual override ("Staff visual confirmation → confirm check-in").

### 2.5 Business rules & constraints to implement

This section lists every rule the remake will enforce — **what it applies to, how it is implemented, and the exact condition that triggers it.** Values come from `SystemConfig` (seeded defaults shown). **[existing]** = already enforced in `TicketJpaController.processQrScan` / `WalkInJpaController.createAndCheckIn` and kept; **[new]** = added by this remake; **removed** = dropped.

#### 2.5.1 Shared scan validation (every scan, before any action)

| Rule | On what | How | Condition (when it triggers) |
|---|---|---|---|
| QR token match **[existing]** | `Ticket.qr_token` vs scanned token | string compare | scanned token ≠ stored token → `403 TOKEN_MISMATCH` |
| QR token freshness **[existing]** | `Ticket.qr_token_expires_at` | expiry vs now | token expired → `403 QR_EXPIRED` (customer refreshes) |
| Ticket exists **[existing]** | `Ticket.ticket_id` | DB lookup | not found → `404 TICKET_NOT_FOUND` |
| Booking not expired **[existing]** | `Booking.status = 'expired'` | status check | expired → `409 BOOKING_EXPIRED` (create a walk-in instead) |
| Not cancelled **[existing]** | `Booking` / `Ticket` status | status check | cancelled → `409 BOOKING_CANCELLED` / `TICKET_CANCELLED` |
| Not already exited **[existing]** | `Ticket.check_out_time`, `Ticket.status` | has-exit / status check | already checked out → `409 ALREADY_CHECKED_OUT` |

#### 2.5.2 CHECK-IN rules

| Rule | On what | How | Condition |
|---|---|---|---|
| Arrival window **[existing]** | `Booking.target_time` vs now | `ParkingExceptionPolicy.evaluateArrival(now, target, EARLY_CHECK_IN_MINUTES=30, GRACE_PERIOD_MINUTES=30)` | `now < target − 30 min` → `409 EARLY_ARRIVAL`; `now > target + 30 min` → no-show (next row); else proceed |
| No-show handling **[existing]** | booking + ticket + slot | expire booking (`status='expired'`), cancel ticket, release slot | arrival = `NO_SHOW` → `409 LATE_NO_SHOW` (or `BOOKING_WINDOW_ENDED` if `now > departure_time`) |
| Booking must be active **[existing]** | `Booking.status` | status check | not `active` → `409 BOOKING_NOT_ACTIVE` |
| Vehicle type match **[existing]** | `observedVehicleType` vs booked type | `vehicleTypeMatches` (normalize `car→sedan`, `van/large→truck`; `truck ⇄ suv` compatible) | only when staff provides observed type; mismatch → `409 VEHICLE_TYPE_CHANGE_APPROVAL_REQUIRED` |
| Slot fits vehicle **[existing]** | slot type vs vehicle type | `slotFitsVehicle` | incompatible → `409 WRONG_VEHICLE_SIZE` |
| Slot availability **[existing]** | `Parking_slot.status` | must be `reserved`/`empty`; else `findAlternativeSlot` + reassign booking | slot not free → relocate; no alternative → `409 LATE_EXIT_SLOT_OVERLAP` |
| Slot relocate **[new]** | problem slot (maintenance, blocked, unavailable, overlap, wrong/incorrect vehicle type, wrong slot, …) | staff selects a **relocate reason**, then confirms relocate (reuse `findAlternativeSlot` / relocate-suggest); the reason + staff + from/to slot are written to `Parking_log` / `Audit_log` | staff decides the booked slot must be changed → pick reason → relocate → action logged → proceed with check-in |
| Slot lock **[existing]** | `Parking_slot` row | `UPDATE … WHERE status IN ('reserved','empty')` | update affects 0 rows → `409 SLOT_UNAVAILABLE` |
| Face photo **[new]** | `FACE_CAPTURE_ENABLED`, `FACE_CAPTURE_REQUIRED` | require a saved face photo before commit | enabled + required + no face photo → block with manual override ("Confirm check-in") |
| Plate match **removed** | (was `observedPlate`) | n/a | no longer enforced — OCR/plate capture removed |

#### 2.5.3 CHECK-OUT rules

| Rule | On what | How | Condition |
|---|---|---|---|
| Ticket is inside **[existing]** | `Ticket.entry_time`, `Booking.status` | `hasEntry` + booking `occupied` | not checked-in / not occupied → `409 INVALID_TICKET_STATE` / `BOOKING_NOT_OCCUPIED` |
| Fee computation **[existing]** | vehicle type + entry→checkout duration | `calculateCheckoutFee` = first-hour + next-hour + max-daily cap, rounded (`BILLING_ROUNDING_MINUTES`), replayed from booking-time rate snapshot | always at checkout (non-pass) |
| Payment gate **[existing]** | `Payment.status` + `scanDecision` | settled? else require `scanDecision='paid'` | unpaid and not `paid` → `402 PAYMENT_REQUIRED` |
| Cash verification **[existing]** | `Payment.status` (cash) | `Pending → Collected → Verified` | only `Verified` allows checkout; `Paid` button → `markManualPaymentReceived` |
| Overstay penalty **[existing, non-pass only]** | `Booking.departure_time` vs checkout time | `overstay_minutes = max(0, (checkoutAt − departure_time) / 60000)`; `overstay_penalty = overdueFee` | `checkoutAt > departure_time` |
| Monthly pass **[existing bug → fix]** | `Ticket.monthly_pass_id` | skip fee, skip overstay, skip payment gate → **price = 0** | `monthly_pass_id IS NOT NULL` |
| Slot release **[existing]** | `Parking_slot` | → `Reserved` if a next booking exists, else `Empty` | after successful checkout |

#### 2.5.4 Walk-in rules (`WalkInJpaController.createAndCheckIn`)

| Rule | On what | How | Condition |
|---|---|---|---|
| Idempotency **[existing]** | `Idempotency-Key` header | store key + replay | duplicate key → return the identical result |
| Blacklist **[existing]** | email + plate + account | blacklist lookup | any match → reject |
| Conflict check **[existing]** | plate / vehicle type / slot | overlap & ownership checks | conflict → reject |
| QR card lock **[existing]** | `QR_card.status` | `AVAILABLE → IN_USE` | card unavailable → reject |
| Default duration **[existing]** | `Booking.departure_time` | `now + 2h` | on walk-in creation |
| Face photo **[new]** | face camera | `POST /api/v1/scan/face` at creation | same face rules as QR check-in |
| Auto-select slot **[new]** | slot assignment | "Auto-select slot" button → auto-pick endpoint (`findAutoPickSlots`, batch size `AUTO_PICK_SLOT_COUNT`) | staff chooses auto-pick instead of manual slot selection |

#### 2.5.5 Payment state machine (context, unchanged)

- Cash: `Pending → Collected → Verified` — checkout only on `Verified` (`PaymentStatus.allowsCheckout()`).
- VNPay: set directly to `Verified` (`paid` / `success` / `completed` also map to Verified).
- Enforced by `PaymentValidationService`: "No checkout path can bypass required payment verification."

### 2.6 How a scanned QR is classified: CHECK-IN vs CHECK-OUT

The scanner does **not** decide — the backend decides from the **Ticket's current database state**. Two server-side stages:

1. **Preview** — `POST /api/v1/scan/qr/preview` → `QrPreviewService.loadPreview(...)`:
   - load `Ticket` by id, resolve the booking (via `booking_id` or `note = "BOOKING_ID=…"`);
   - compute `hasEntry = entry_time != null` and `hasExit = check_out_time != null`;
   - `action = (!hasEntry && !hasExit && status active) ? "CHECK_IN" : "CHECK_OUT"`.
2. **Commit** — `POST /api/v1/scan/qr` → `TicketJpaController.processQrScan(...)`:
   - re-derives `firstScan = "ACTIVE".equalsIgnoreCase(ticketStatus)` and branches: `firstScan` → CHECK-IN branch, otherwise → CHECK-OUT branch.

Classification table:

| Ticket DB state | Preview action | Commit result |
|---|---|---|
| `status = ACTIVE`, `entry_time = NULL`, `check_out_time = NULL` | `CHECK_IN` | runs check-in |
| `status = CHECKED_IN`, `entry_time` set, `check_out_time = NULL` | `CHECK_OUT` | runs check-out |
| `status = CHECKED_OUT` or `check_out_time` set | `CHECK_OUT` | rejected `ALREADY_CHECKED_OUT` |
| `status = CANCELLED` / `EXPIRED` | — | rejected (`TICKET_CANCELLED` / `BOOKING_EXPIRED`) |

Practical rule for gate staff: a **fresh, never-entered** ticket scans as **CHECK-IN**; a ticket that is **already inside** (`CHECKED_IN`) scans as **CHECK-OUT**.

Walk-in fixed cards: the `WALKIN_CARD:CARD_CODE=…;TOKEN=…` QR is first resolved by `QrCardService.resolveForScan(...)` into a `ticketId` + token, then the exact same classification applies.

### 2.7 Human-readable scan messages

The backend already returns a `message` in every scan response, but several are raw code-like strings, and the current page still contains a few Vietnamese strings (e.g. "Mã QR không hợp lệ"). The remake adds a **centralized error map** in `QrScanner.tsx` so the page always shows friendly **English** text instead of raw codes like `TOKEN_MISMATCH`. `data.message` remains the fallback for unmapped codes.

| Error code (backend) | Human-readable text shown on the scanner |
|---|---|
| `INVALID_QR` | "Invalid QR code — could not be read." |
| `TOKEN_MISMATCH` | "Invalid QR code — security token does not match." |
| `QR_EXPIRED` | "QR code expired — ask the customer to refresh their QR." |
| `TICKET_NOT_FOUND` | "Ticket not found in the system." |
| `BOOKING_EXPIRED` | "Booking has expired — create a walk-in ticket and assign another slot." |
| `BOOKING_CANCELLED` / `TICKET_CANCELLED` | "Booking / ticket has been cancelled." |
| `ALREADY_CHECKED_OUT` | "This ticket has already been checked out." |
| `EARLY_ARRIVAL` | "Arrived too early — check-in is not open yet." |
| `LATE_NO_SHOW` | "Customer arrived after the holding period — the booking/ticket was cancelled." |
| `BOOKING_WINDOW_ENDED` | "The booking window has ended." |
| `BOOKING_NOT_ACTIVE` | "Booking is not in an active state." |
| `VEHICLE_TYPE_CHANGE_APPROVAL_REQUIRED` | "Actual vehicle type differs from the booking — manager approval required." |
| `INVALID_TICKET_STATE` | "Ticket has not been checked in yet." |
| `BOOKING_NOT_OCCUPIED` | "Booking has no vehicle checked in." |
| `PAYMENT_REQUIRED` | "Customer has an outstanding balance — choose Paid / Unpaid." |
| `SYSTEM_UNAVAILABLE` | "System is temporarily offline — do not open the barrier; use the manual outage procedure." |

Implementation: a single `SCAN_ERROR_MESSAGES` map keyed by `error` / `errorCode`, consumed by `showError(...)` in `QrScanner.tsx`.

> Slot-problem situations (`WRONG_VEHICLE_SIZE`, `WRONG_SLOT`, `LATE_EXIT_SLOT_OVERLAP`, `SLOT_UNAVAILABLE`, maintenance / blocked) are **not shown as blocking error codes** — the scanner routes staff to the **Relocate** button flow instead (see §2.8), so they are intentionally absent from the map above.

### 2.8 Slot problem → Relocate button (reason + audit)

When check-in hits a **problem slot** (or staff decide the slot must be changed), the scanner offers a **Relocate** button. Relocate is **not** gated on specific backend result codes such as `SLOT_IN_MAINTENANCE`, `SLOT_UNAVAILABLE`, `LATE_EXIT_SLOT_OVERLAP` or `WRONG_VEHICLE_SIZE` being returned. Instead:

1. **Select reason (required)** — before Relocate runs, staff must pick a reason from a dropdown. The dropdown is a **draft list** (review/edit before implementation):

   | # | Relocate reason (draft) | Notes |
   |---|---|---|
   | 1 | Incorrect Vehicle Type | booked/assigned type does not match the actual vehicle |
   | 2 | Slot is in maintenance | slot status `Maintenance` |
   | 3 | Slot is blocked | slot status `Blocked` |
   | 4 | Slot is unavailable | slot already occupied / not free |
   | 5 | Previous vehicle has not left | overlap with a vehicle that has not checked out |
   | 6 | Wrong slot | vehicle is at a different slot than booked |
   | 7 | Vehicle does not fit the slot | size / type mismatch |
   | 8 | Equipment / sensor issue | gate or slot hardware problem |
   | 9 | Customer request | customer prefers a different slot |
   | 10 | Safety / obstruction | slot not usable for safety reasons |
   | 11 | Other | free-text note required |

2. **Relocate** — after the reason is selected, the Relocate button becomes enabled; staff confirm to relocate.
3. **Log the action** — every relocate writes an audit entry (`staff_id`, `booking_id` / `ticket_id`, `reason`, `from_slot_id`, `to_slot_id`, `action_time`, `note`) into `Parking_log` (action `RELOCATE`) and `Audit_log`.

- **Current behaviour:** `processQrScan`'s `isAvailableForCheckIn` only accepts `reserved`/`empty`, so these cases currently fall into `findAlternativeSlot` and are **silently** reassigned. The remake makes them **explicit, staff-driven, audited actions**.
- **Backend:**
  - stop returning slot-problem codes as the trigger; instead provide a relocate action the scanner can call explicitly;
  - reuse `findAlternativeSlot` / `findAutoPickSlots` (and the existing relocate-suggest endpoint) to suggest a compatible slot;
  - **extend `/api/v1/bookings/relocate*` to accept `active` (check-in) bookings** — today it only accepts `occupied` bookings — and add a `reason` parameter;
  - persist the relocate action (staff + reason + from/to slot) to `Parking_log` / `Audit_log`.
- **Frontend:** show a **Relocate** button → staff selects a **reason** (dropdown must be chosen before Relocate is clickable) → suggest a compatible slot (`slot_code` + `area_code`) → staff confirms → the relocate runs and the scan proceeds.
- **Reference (UI pattern + endpoints):** the **Relocate** button in the issue pop-up of `SmartParking/src/pages/staff/CustomerIssuesPage.tsx`:
  - `suggestRelocate()` → `GET /api/v1/bookings/relocate/suggest?bookingId=`
  - `executeRelocate()` → `POST /api/v1/bookings/relocate?bookingId=&newSlotId=&reason=`
  - backend: `BookingOpsController.handleRelocateSuggest` / `handleRelocate` → `ParkingslotJpaController.findRelocatableSlots` + `BookingJpaController.relocate`.

### 2.9 Two QR scanner pages (roles) — confirmed

There are **two** QR scanner pages, both thin wrappers around the shared `SmartParking/src/components/QrScanner.tsx`:

| Page | Route | Roles | Notes |
|---|---|---|---|
| `pages/staff/QrScannerPage.tsx` | `/staff/qr-scanner` | `manager`, `staff`, `attendant` | header "Staff scanner" |
| `pages/admin/QrScannerPage.tsx` | `/admin/qr-scanner` | `manager` | header "Admin scanner" + Dashboard link |

Because **all scanner logic lives in `QrScanner.tsx`**, updating the shared component updates both pages automatically. During implementation:
1. make all feature / error-map / button changes in `QrScanner.tsx`;
2. only touch the two page files if a header / role / link change is needed;
3. re-test **both** routes after the remake.

### 2.10 Walk-in check-in: auto-select slot (reference: customer book page)

- **Current:** `WalkInPage.tsx` lists available slots via `GET /api/v1/walk-ins/slots?vehicleTypeId=` → `WalkInJpaController.findAvailableSlots`, and staff picks a slot manually.
- **Add:** an **"Auto-select slot"** button that picks a suitable slot automatically, reusing the same algorithm as the customer booking flow:
  - reference: `SmartParking/src/pages/customer/BookPage.tsx` → `SlotSelectionStep.tsx` "Auto-pick Slot" → `useBookingFlow.autoPickSlot()` → `GET /api/v1/payment/slots/auto-pick?vehicleTypeId=&arrivalTime=&departureTime=&exclude=&limit=` → `PaymentController.handleAutoPick` → `ParkingslotJpaController.findAutoPickSlots`.
  - for walk-in, expose the equivalent endpoint (e.g. `GET /api/v1/walk-ins/slots/auto-pick?vehicleTypeId=`), reusing `findAutoPickSlots` with a configurable batch size (`AUTO_PICK_SLOT_COUNT`).
- Keep the manual slot dropdown as a fallback; the auto-picked slot is shown for staff confirmation before creating the walk-in.

---

## 3. Phases for Implementation

### Phase 0 — Design & contract freeze
- Confirm the decisions in §2.4 (all four are now resolved).
- Define the face capture API contract (`POST/GET /api/v1/scan/face`) and storage layout (disk folder + `face_image_path` + reuse `entry_image_url` for exit).
- Finalize config keys (`FACE_CAPTURE_ENABLED`, `FACE_CAPTURE_REQUIRED`, `FACE_IMAGE_RETENTION_DAYS`).
- Write migration SQL (`face_image_path`) and seed config entries.

### Phase 1 — Backend
- **Reorganize controllers into subpackages** (`controller/scan`, `controller/payment`, `controller/monthlypass`, …) and split multi-API controllers.
- Add `controller/scan/FaceCaptureController` (`POST/GET /api/v1/scan/face`) with role auth, size limit, disk storage, audit log; update `Ticket.face_image_path` at check-in.
- Slim `QRScanEvidenceController` to a single exit-photo contract (reuse `Ticket.entry_image_url`).
- **Remove** `LicensePlateOcrController`/`LicensePlateOcrService` from the gate flow.
- **Fix monthly-pass checkout** in `TicketJpaController.processQrScan` (`isMonthlyPass`: price 0, no overstay, skip payment gate).
- Add a check-in **relocate action with reason + audit logging** (reuse `findAlternativeSlot` / relocate-suggest); ensure all scan errors carry a friendly `message`.
- Add the face cleanup scheduler (`FACE_IMAGE_RETENTION_DAYS`); seed config keys; unit tests.

### Phase 2 — Frontend `QrScanner.tsx` remake
- Remove `cameraB` and all OCR UI/logic (plate capture not needed).
- Repurpose `cameraA` → face camera (normal webcam).
- Reduce `POST_SCAN_COOLDOWN_MS` to **3000 ms**.
- Rework check-in to capture one face photo (`POST /api/v1/scan/face`) then commit; check-out loads stored face + captures QR-camera exit photo.
- Update UI panels (single face section, 2-tile grid).
- Add the human-readable error map (no raw codes) — see §2.7.
- Add the **Relocate button + reason dropdown** flow (staff selects a reason → relocates → action logged) — see §2.8.
- Verify both `staff/QrScannerPage.tsx` and `admin/QrScannerPage.tsx` render the updated component — see §2.9.

### Phase 3 — Walk-in page (face capture + auto-select slot) (required)
- Add a face camera to `WalkInPage.tsx` using the same `POST /api/v1/scan/face` contract at walk-in creation/check-in.
- Add an **"Auto-select slot"** button (reuse the customer book page's auto-pick endpoint / `findAutoPickSlots`).

### Phase 4 — Policy page & cleanup
- Add `FACE_CAPTURE_ENABLED`, `FACE_CAPTURE_REQUIRED`, `FACE_IMAGE_RETENTION_DAYS` to `SystemConfigPage.tsx` `PARAMETERS`.
- Update `PrivacyPolicyPage.tsx` with the face-capture notice.
- Verify the cleanup scheduler deletes old images and nulls DB paths.

### Phase 5 — Testing
- Backend: unit tests (monthly-pass checkout, face controller auth/size/audit, cleanup job).
- Integration: QR check-in (account booking, monthly pass, walk-in card), check-out (cash `Paid`, VNPay settled, overstay penalty for non-pass), relocate flow (reason required → relocate → audit log written), face capture success/failure/override, walk-in face capture.
- Frontend: 2-camera behavior, only-1-camera fallback, localStorage key migration, 3 s cooldown.
- Regression: rotating QR expiry, no-show/too-early, blacklist, payment verification.

### Phase 6 — Rollout & docs
- Update `docs/API-to-Page-Mapping.md`, `docs/final-document-contents.md`; **retire `docs/license-plate-ocr.md`** (OCR removed).
- Update `docs/primary_diagrams/` check-in/check-out diagrams (face step).
- Deploy migration + seed config; communicate the camera hardware change (2 cameras: iriun for QR, normal webcam for face) to gate staff.

---

## 4. Recommendations

1. **OCR is fully removed** — plate capture is not needed. Keep the `License_plate_ocr_log` table only if you want historical records; otherwise drop it in the migration.
2. **Face storage:** add the dedicated `Ticket.face_image_path` column and store the **disk path** (not base64) there; **reuse `Ticket.entry_image_url`** for the check-out exit photo so no second new column is needed.
3. **Fix the monthly-pass checkout bug now** (it exists regardless of the remake): `processQrScan` has no `monthly_pass_id` branch, so monthly-pass tickets (which have no `Payment` row) will hit `PAYMENT_REQUIRED` at checkout. Treat `monthly_pass_id IS NOT NULL` as settled with **price = 0** and **no overstay policy**.
4. **Keep a visual record at exit** using the QR camera frame (the QR camera already points at the vehicle/customer). This preserves check-out evidence without a 3rd camera.
5. **Add a manual override for face capture**: if the face camera is unavailable and `FACE_CAPTURE_REQUIRED=true`, allow "Staff visual confirmation → confirm check-in" so the gate never deadlocks on hardware failure.
6. **Privacy/retention:** implement the cleanup scheduler for `FACE_IMAGE_RETENTION_DAYS` and expose the three keys on the System Config page (`SystemConfigPage.tsx`), plus a privacy-policy notice.
7. **Camera-fallback robustness:** with only 2 cameras, handle the case where only 1 device is present — QR scanning still works, face capture degrades to warning/override instead of blocking the whole page.
8. **Identity matching is future work.** The remake captures and stores the face as **evidence only**; if you later want face *matching/verification*, add it as a separate phase on top of the stored images (and define a matching provider + threshold config), rather than blocking check-in on it now.
