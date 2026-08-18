# Check-in / Check-out QR Scanner — Implementation Report

**Date:** 2026-08-18
**Plan:** `docs/Dui/Plans/Checkin-Checkout.md`
**Scope:** Everything implemented for the 2-camera gate remake: face capture at check-in, QR-camera exit photo, monthly-pass checkout fix, relocate-with-reason flow, walk-in face capture + auto-select slot, config keys, cleanup scheduler, and the scanner UI remake.

---

## 1. What was implemented

### 1.1 Newly created files

| File | Purpose |
|---|---|
| `database/outdated/2026-08-17_face_capture.sql` | Migration: adds `Ticket.face_image_path NVARCHAR(500) NULL` and seeds `FACE_CAPTURE_ENABLED`, `FACE_CAPTURE_REQUIRED`, `FACE_IMAGE_RETENTION_DAYS` (idempotent). |
| `src/java/controller/scan/FaceCaptureController.java` | `POST`/`GET /api/v1/scan/face` — saves/loads the check-in face photo and check-out exit photo, updates `Ticket.face_image_path` (check-in) / `Ticket.entry_image_url` (exit), writes `Parking_log` + `Audit_log`. |
| `src/java/controller/FaceImageCleanupScheduler.java` | `@WebListener` scheduled job (hourly) that deletes gate photos older than `FACE_IMAGE_RETENTION_DAYS` and nulls `Ticket.face_image_path` for missing files. |
| `src/java/controller/payment/PaymentSupport.java` | Stateless helper utility (DAO access + JSON/parsing/date/error helpers). No request state, no action dispatch. |
| `src/java/controller/payment/PaymentCreateController.java` | `POST /api/v1/payment/create` |
| `src/java/controller/payment/PaymentConfirmController.java` | `POST /api/v1/payment/confirm` |
| `src/java/controller/payment/PaymentCancelController.java` | `POST /api/v1/payment/cancel` |
| `src/java/controller/payment/PaymentTicketController.java` | `GET /api/v1/payment/ticket` |
| `src/java/controller/payment/PaymentHoldController.java` | `POST /api/v1/payment/hold` |
| `src/java/controller/payment/PaymentHoldReleaseController.java` | `POST /api/v1/payment/hold/release` |
| `src/java/controller/payment/PaymentHoldRenewController.java` | `POST /api/v1/payment/hold/renew` |
| `src/java/controller/payment/PaymentVnPayController.java` | `GET /api/v1/payment/return` |
| `src/java/controller/payment/PaymentSlotsController.java` | `GET /api/v1/payment/slots` |
| `src/java/controller/payment/PaymentAutoPickController.java` | `GET /api/v1/payment/slots/auto-pick` |
| `src/java/controller/payment/PaymentValidateSlotController.java` | `GET /api/v1/payment/validate-slot` |
| `src/java/controller/payment/PaymentQuoteController.java` | `GET /api/v1/payment/quote` |
| `src/java/controller/payment/PaymentMonthlyPassEligibilityController.java` | `GET /api/v1/payment/monthly-pass-eligibility` |
| `src/java/controller/payment/PaymentVehicleConflictController.java` | `GET /api/v1/payment/vehicle-conflict` |
| `src/java/controller/payment/PaymentCaptchaController.java` | `GET /api/v1/payment/captcha` |
| `src/java/controller/monthlypass/MonthlyPassSupport.java` | Stateless helper utility (DAO access + JSON/parsing/date/auth/error helpers). No request state, no action dispatch. |
| `src/java/controller/monthlypass/MonthlyPassPlansController.java` | `GET /api/v1/monthly-pass/plans` (and `/api/v1/monthly-pass`) |
| `src/java/controller/monthlypass/MonthlyPassAllPlansController.java` | `GET /api/v1/monthly-pass/all-plans` |
| `src/java/controller/monthlypass/MonthlyPassMyPassesController.java` | `GET /api/v1/monthly-pass/my-passes` |
| `src/java/controller/monthlypass/MonthlyPassCheckController.java` | `GET /api/v1/monthly-pass/check` |
| `src/java/controller/monthlypass/MonthlyPassAllController.java` | `GET /api/v1/monthly-pass/all` |
| `src/java/controller/monthlypass/MonthlyPassVnPayReturnController.java` | `GET /api/v1/monthly-pass/vnpay-return` |
| `src/java/controller/monthlypass/MonthlyPassPurchaseController.java` | `POST /api/v1/monthly-pass/purchase` |
| `src/java/controller/monthlypass/MonthlyPassPayPendingController.java` | `POST /api/v1/monthly-pass/pay-pending` |
| `src/java/controller/monthlypass/MonthlyPassDeactivateController.java` | `POST /api/v1/monthly-pass/deactivate` |
| `src/java/controller/monthlypass/MonthlyPassSuspendController.java` | `POST /api/v1/monthly-pass/suspend` |
| `src/java/controller/monthlypass/MonthlyPassResumeController.java` | `POST /api/v1/monthly-pass/resume` |
| `src/java/controller/monthlypass/MonthlyPassChangePlateController.java` | `POST /api/v1/monthly-pass/change-plate` |
| `src/java/controller/monthlypass/MonthlyPassRenewController.java` | `POST /api/v1/monthly-pass/renew` |
| `src/java/controller/monthlypass/MonthlyPassPlanCreateController.java` | `POST /api/v1/monthly-pass/plan/create` |
| `src/java/controller/monthlypass/MonthlyPassPlanUpdateController.java` | `POST /api/v1/monthly-pass/plan/update` |
| `src/java/controller/monthlypass/MonthlyPassStaffIssueController.java` | `POST /api/v1/monthly-pass/staff-issue` |

### 1.2 Edited files

| File | Change |
|---|---|
| `database/db/MainParkingDB_SeedData.sql` | Added idempotent seed rows for `FACE_CAPTURE_ENABLED` (`true`), `FACE_CAPTURE_REQUIRED` (`true`), `FACE_IMAGE_RETENTION_DAYS` (`30`). |
| `src/java/dao/TicketJpaController.java` | `processQrScan` now selects `t.monthly_pass_id`; monthly-pass tickets check out for **free** (no `PAYMENT_REQUIRED`, no overstay penalty). |
| `src/java/dao/BookingJpaController.java` | `relocate(...)` now accepts **both `occupied` and `active`** bookings, sets destination slot to `Occupied`/`Reserved` accordingly, stores the reason (`edit_reason`), and writes a `RELOCATE` row to `Parking_log`. Added a 4-arg overload that accepts `staffId`. |
| `src/java/controller/booking/BookingOpsController.java` | `handleRelocate` passes `staffId` + `reason` and audits as `SLOT_RELOCATE`; `handleRelocateSuggest` now accepts `occupied` **or** `active` bookings. |
| `src/java/controller/scan/QRScanPreviewController.java` | Replaced Vietnamese messages ("Mã QR không hợp lệ" …) with friendly English messages; moved to `controller.scan`. |
| `src/java/controller/WalkInController.java` | Added `GET /api/v1/walk-ins/slots/auto-pick?vehicleTypeId=` (reuses `ParkingslotJpaController.findAutoPickSlots`). |
| `SmartParking/src/components/QrScanner.tsx` | Full remake (see §1.3). |
| `SmartParking/src/pages/staff/WalkInPage.tsx` | Added **Capture face** button (stores check-in face via `/api/v1/scan/face`) and **Auto-select** slot button. |
| `SmartParking/src/pages/admin/SystemConfigPage.tsx` | Added 3 config parameters (`FACE_CAPTURE_ENABLED`, `FACE_CAPTURE_REQUIRED`, `FACE_IMAGE_RETENTION_DAYS`). |
| `SmartParking/src/pages/public/PrivacyPolicyPage.tsx` | Added face/exit-photo collection notice and the 30-day retention note. |

### 1.3 `QrScanner.tsx` remake — what was deleted / changed / added

**Deleted (no longer used):**

- Camera 2 (`cameraB`) — state, refs, storage key `sp_evidence_camera_b_id`, preview `<video>`, select, tile, and the dual-camera capture path.
- License-plate OCR entirely — `runLicensePlateOcr`, `ocrAllowsCheckIn`, `ocrBlockMessage`, `handleOcrFile`, `ocrFileInputRef`, the OCR panel, "Read plate / Upload" buttons, `observedPlate` sending, and the OCR-based `ManualCheckInOverride`.
- The old dual-camera `captureEvidencePhotos` / `saveEvidenceCapture` / `mergeStoredEvidence` evidence pipeline.
- The 4-tile evidence grid (replaced by a 2-tile grid).

**Changed:**

- Old `cameraA` → **Face camera** with storage key `sp_face_camera_id` and label "Face camera".
- `POST_SCAN_COOLDOWN_MS` `5000 → 3000`.
- Right-hand panel now shows: **Face capture** (live preview + thumbnail), a 2-tile grid (**Check-in face**, **Check-out exit**), and a **Relocate slot** section.
- Error display now uses a centralized friendly map (no raw codes).

**Added:**

- `SCAN_ERROR_MESSAGES` map (§3).
- `RELOCATE_REASONS` dropdown list (11 draft reasons, §2.3).
- Face capture flow: `POST /api/v1/scan/face` at check-in; `GET /api/v1/scan/face?ticketId=` to load the stored face at check-out; `POST /api/v1/scan/face` (CHECK_OUT) to save the QR-camera exit frame.
- Face manual override ("Staff visual confirmation → Confirm check-in") when the face camera is unavailable.
- Relocate flow: select reason → `GET /api/v1/bookings/relocate/suggest?bookingId=` → pick suggestion → `POST /api/v1/bookings/relocate?bookingId=&newSlotId=&reason=`.

### 1.4 Controller package reorganization (performed)

Per the plan, the gate/payment/monthly-pass controllers were moved into subpackages. Each servlet now serves **exactly one API endpoint** (no controller dispatches many APIs, and no base servlet performs any action). Cross-cutting helpers live in **stateless utility classes** (`PaymentSupport`, `MonthlyPassSupport`) that hold no request state and perform no dispatching. **No `@WebServlet` URL patterns changed**, so no frontend changes were required.

| Old | New |
|---|---|
| `controller/QRScanController.java` | `controller/scan/QRScanController.java` |
| `controller/QRScanPreviewController.java` | `controller/scan/QRScanPreviewController.java` |
| `controller/QRScanEvidenceController.java` | `controller/scan/QRScanEvidenceController.java` |
| `controller/FaceCaptureController.java` | `controller/scan/FaceCaptureController.java` |
| `controller/PaymentController.java` | `controller/payment/` — `PaymentSupport` + 15 single-endpoint servlets (see §1.1) |
| `controller/MonthlyPassAPIController.java` | `controller/monthlypass/` — `MonthlyPassSupport` + 16 single-endpoint servlets (see §1.1) |

### 1.5 What was intentionally NOT changed (deviations)

| Plan item | Decision / deviation |
|---|---|
| Delete/deprecate `LicensePlateOcrController` / `LicensePlateOcrService` | **Not deleted.** They remain in the codebase but are **no longer called by the gate scanner** (the frontend no longer invokes `/api/v1/ocr/license-plate`). |
| Slim `QRScanEvidenceController` to a single-image contract | **Left as-is.** It still works for backward compatibility, but the new scanner uses `/api/v1/scan/face` for both the check-in face and the check-out exit photo. |
| `SystemConfigController` public `PUBLIC_KEYS` | **Not changed** — the three face keys stay admin-only (per plan's default). |

---

## 2. How the implementation works

### 2.1 Camera layout (2 cameras)

| Camera | Storage key | Purpose |
|---|---|---|
| QR camera | `sp_selected_camera_id` | Decodes QR via `html5-qrcode`. Preferred device label hint: `iriun webcam`. |
| Face camera | `sp_face_camera_id` | Captures the customer's face **at check-in**. Defaults to a device different from the QR camera, falling back to the QR camera. |

If only one camera exists, QR scanning still works and the face capture reuses the QR camera frame; if it fails, the manual override appears.

### 2.2 Scan flow (frontend `QrScanner.tsx`)

1. **Decode** — `html5-qrcode` fires `onScanSuccess`; a 3000 ms cooldown ignores the same QR decoded too fast.
2. **Preview** — `POST /api/v1/scan/qr/preview` `{ qrText }` → returns `action` (`CHECK_IN` / `CHECK_OUT`) plus `ticketId`, `bookingId`, slot, customer, plate, times.
3. **Check-in** (`action === 'CHECK_IN'`):
   - Capture **one face photo** from the face camera.
   - `POST /api/v1/scan/face` `{ ticketId, action: "CHECK_IN", image }` → saves `check-in-face.jpg`, writes `Ticket.face_image_path`, `Parking_log FACE_CAPTURED`, `Audit_log`.
   - If face capture/save fails → show **"Staff visual confirmation → Confirm check-in"** (manual override that proceeds without the face photo).
4. **Commit** — `POST /api/v1/scan/qr` `{ qrText, observedVehicleType? }` (or `{ qrText, scanDecision: "paid" }`).
5. **Check-out** (`action === 'CHECK_OUT'`):
   - `GET /api/v1/scan/face?ticketId=` → load the stored check-in face for on-screen reference.
   - Commit the checkout.
   - Capture the **QR camera frame** and `POST /api/v1/scan/face` `{ ticketId, action: "CHECK_OUT", image }` → saves `check-out-exit.jpg` and writes `Ticket.entry_image_url`.
6. **Payment gate** — on HTTP 402 `PAYMENT_REQUIRED`, show **Paid** / **Unpaid**; `Paid` resubmits with `scanDecision=paid`.
7. **Resume** — scanner resumes automatically after the 3000 ms cooldown.

### 2.3 Relocate slot (reason + audit)

1. A **Relocate slot** section is available on the scanner whenever a `bookingId` is known (after a preview or an error).
2. Staff must pick a **reason** (the Relocate button stays disabled until one is selected):

   | # | Reason |
   |---|---|
   | 1 | Incorrect Vehicle Type |
   | 2 | Slot is in maintenance |
   | 3 | Slot is blocked |
   | 4 | Slot is unavailable |
   | 5 | Previous vehicle has not left |
   | 6 | Wrong slot |
   | 7 | Vehicle does not fit the slot |
   | 8 | Equipment / sensor issue |
   | 9 | Customer request |
   | 10 | Safety / obstruction |
   | 11 | Other |

3. **Relocate** → `GET /api/v1/bookings/relocate/suggest?bookingId=` returns compatible slots (`slotId`, `slotCode`, `areaCode`, `floorId`, `sameFloor`).
4. Staff picks a slot → `POST /api/v1/bookings/relocate?bookingId=&newSlotId=&reason=`:
   - `BookingJpaController.relocate` accepts `occupied` **and** `active` bookings.
   - Old slot → `Empty`; destination slot → `Occupied` (vehicle inside) or `Reserved` (not yet entered).
   - `Booking.edit_reason = reason`.
   - `Parking_log` gets a `RELOCATE` row (`ticket_id`, `staff_id`, `action`, `note = reason`).
   - `Audit_log` gets `SLOT_RELOCATE` with the reason.

### 2.4 Monthly-pass checkout (backend fix)

In `TicketJpaController.processQrScan`:

- The scan `SELECT` includes `t.monthly_pass_id`; `isMonthlyPass = monthly_pass_id IS NOT NULL`.
- At checkout, when `isMonthlyPass` is true:
  - fee is set to `0` (no `calculateCheckoutFee`, no `markManualPaymentReceived`, no `applyCheckoutPayment`);
  - the `PAYMENT_REQUIRED` gate is skipped;
  - `overstay_minutes` / `overstay_penalty` are `0`;
  - the ticket is still marked `CHECKED_OUT` with `check_out_time` and `check_out_by`, the slot is released, the booking is marked `completed`, and `Parking_log CHECK_OUT` is written.

### 2.5 Face storage & cleanup

- **Disk:** `<smartparking-data>/scan-evidence/<ticketId>/check-in-face.jpg` and `check-out-exit.jpg` (same root used by the existing evidence controller; overridable with `SCAN_EVIDENCE_DIR`).
- **DB:** only the disk path is stored — `Ticket.face_image_path` (check-in) and `Ticket.entry_image_url` (exit). Base64 is never stored in the DB.
- **Cleanup:** `FaceImageCleanupScheduler` runs hourly, deletes photos older than `FACE_IMAGE_RETENTION_DAYS` (default 30), and nulls `Ticket.face_image_path` when the file no longer exists. `entry_image_url` is left untouched (it may contain a URL).

### 2.6 Walk-in page

- **Face capture:** "Capture face" opens the user-facing camera, captures a frame to a thumbnail, and after the walk-in is created `POST /api/v1/scan/face` stores it as check-in evidence.
- **Auto-select slot:** "Auto-select" calls `GET /api/v1/walk-ins/slots/auto-pick?vehicleTypeId=` (backend reuses `ParkingslotJpaController.findAutoPickSlots` with `AUTO_PICK_SLOT_COUNT`, default 5), then preselects the first compatible slot.

---

## 3. Status codes implemented

### 3.1 QR scan (`POST /api/v1/scan/qr` → `processQrScan`)

| HTTP | Code | When | Shown on scanner as |
|---|---|---|---|
| 400 | `INVALID_QR` | QR text cannot be parsed and is not a walk-in card | "Invalid QR code — could not be read." |
| 403 | `TOKEN_MISMATCH` | Scanned token ≠ stored `qr_token` | "Invalid QR code — security token does not match." |
| 403 | `QR_EXPIRED` | `qr_token_expires_at` is in the past | "QR code expired — ask the customer to refresh their QR." |
| 404 | `TICKET_NOT_FOUND` | Ticket id does not exist | "Ticket not found in the system." |
| 409 | `BOOKING_EXPIRED` | Booking status = `expired` | "Booking has expired — create a walk-in ticket and assign another slot." |
| 409 | `BOOKING_CANCELLED` / `TICKET_CANCELLED` | Booking/ticket status = `cancelled` | "Booking / ticket has been cancelled." |
| 409 | `ALREADY_CHECKED_OUT` | `check_out_time` set or status `CHECKED_OUT` / booking `completed` | "This ticket has already been checked out." |
| 409 | `EARLY_ARRIVAL` | `now < target_time − EARLY_CHECK_IN_MINUTES (30)` | "Arrived too early — check-in is not open yet." |
| 409 | `LATE_NO_SHOW` | Arrival = `NO_SHOW` (booking expired + ticket cancelled + slot released) | "Customer arrived after the holding period — the booking/ticket was cancelled." |
| 409 | `BOOKING_WINDOW_ENDED` | Arrival = `NO_SHOW` and `now > departure_time` | "The booking window has ended." |
| 409 | `BOOKING_NOT_ACTIVE` | Booking status ≠ `active` at check-in | "Booking is not in an active state." |
| 409 | `VEHICLE_TYPE_CHANGE_APPROVAL_REQUIRED` | `observedVehicleType` ≠ booked type (plate variant is now dormant since the scanner no longer sends `observedPlate`) | "Actual vehicle type differs from the booking — manager approval required." |
| 409 | `WRONG_SLOT` | `observedSlot` ≠ booked slot code (manual input only) | "Vehicle is at a different slot than booked." |
| 409 | `WRONG_VEHICLE_SIZE` | Vehicle type does not fit the slot | "Vehicle type does not fit the slot." |
| 409 | `LATE_EXIT_SLOT_OVERLAP` | Slot not free and no alternative slot found | "Slot is occupied by a vehicle that has not left yet." |
| 409 | `SLOT_UNAVAILABLE` | Slot update affected 0 rows (locked/reserved race) | "Slot is unavailable." |
| 409 | `INVALID_TICKET_STATE` | Check-out attempted but ticket not `CHECKED_IN` | "Ticket has not been checked in yet." |
| 409 | `BOOKING_NOT_OCCUPIED` | Check-out attempted but booking not `occupied` | "Booking has no vehicle checked in." |
| 402 | `PAYMENT_REQUIRED` | Unpaid non-pass checkout without `scanDecision=paid` | "Customer has an outstanding balance — choose Paid / Unpaid." (Paid/Unpaid buttons) |
| 503 | `SYSTEM_UNAVAILABLE` | Database/service failure | "System is temporarily offline — do not open the barrier; use the manual outage procedure." |

> **Monthly pass:** no distinct error code — `monthly_pass_id IS NOT NULL` makes checkout succeed with price `0`, no payment gate, no overstay.

### 3.2 Face capture (`POST/GET /api/v1/scan/face`)

| HTTP | Code | When |
|---|---|---|
| 400 | `INVALID_TICKET` | `ticketId` missing/invalid (GET) |
| 400 | `INVALID_FACE` | `ticketId`/`action` missing (POST) |
| 400 | `INVALID_IMAGE` | Image missing, too large (>4 MB), or not valid base64 |
| 500 | `FACE_LOAD_FAILED` | Could not read the stored photo |
| 500 | `FACE_SAVE_FAILED` | Could not write the photo |
| 401/403 | (auth) | Staff role required: `manager`, `staff`, `parking_staff`, `attendant` |

### 3.3 Relocate (`POST /api/v1/bookings/relocate`, `GET .../relocate/suggest`)

| HTTP | Code | When |
|---|---|---|
| 400 | `BOOKING_NOT_RELOCATABLE` | Booking is neither `occupied` nor `active` |
| 409 | `SLOT_UNAVAILABLE` | Destination slot is not `empty` |
| 400 | `INVALID_BOOKING` (message) | `bookingId` invalid (suggest) |
| 400 | message | "Only an occupied or active booking can be relocated." (suggest) |

### 3.4 Walk-in auto-select (`GET /api/v1/walk-ins/slots/auto-pick`)

| HTTP | Code | When |
|---|---|---|
| 400 | `INVALID_VEHICLE_TYPE` | `vehicleTypeId` missing/invalid |
| 503 | `SYSTEM_UNAVAILABLE` | Slot lookup failed |

---

## 4. How to test

### 4.1 Prerequisites

1. Run the DB migration: `database/outdated/2026-08-17_face_capture.sql` (and re-run `MainParkingDB_SeedData.sql` if starting fresh).
2. Build/deploy the backend (the new servlets `FaceCaptureController`, `FaceImageCleanupScheduler`, and the walk-in auto-pick route).
3. Run the frontend: `npm install` + `npm run dev` in `SmartParking/`.
4. Have two cameras available (or one camera + the fallback). The QR camera is auto-preferred by label (`iriun webcam`), the face camera is any other device.
5. Sign in as a staff/attendant/manager and open `/staff/qr-scanner` (or `/admin/qr-scanner` as manager).

### 4.2 As staff (gate scanner)

**Check-in (account booking):**
1. On a customer phone, open a booking QR (`PARKING_TICKET:TICKET_ID=…;TOKEN=…`) and keep it fresh.
2. Scan it. The preview shows `CHECK_IN`; the scanner captures the face photo and commits.
3. Expect: `Check-in successful`, slot becomes `Occupied`, ticket `CHECKED_IN`, `Parking_log CHECK_IN` + `FACE_CAPTURED`, and the right panel shows the **Check-in face** thumbnail.

**Check-out (account booking):**
1. Scan the same ticket again (it is now `CHECKED_IN`).
2. The stored check-in face loads for reference; if the balance is unpaid, `PAYMENT_REQUIRED` shows **Paid / Unpaid**.
3. Click **Paid** for a cash booking → checkout completes with the QR-camera exit photo saved (`Check-out exit` thumbnail).
4. Expect: `Check-out successful`, slot released (`Empty`/`Reserved`), ticket `CHECKED_OUT`, booking `completed`.

**Monthly-pass checkout (regression):**
1. Check in a monthly-pass booking via QR.
2. Scan again to check out — **no Paid/Unpaid prompt** should appear; it must check out immediately with fee `0` and no overstay penalty.

**Face capture failure / manual override:**
1. Select a non-working face camera (or block it).
2. Scan a booking QR → the scanner shows **"Face capture required — Staff visual confirmation → Confirm check-in"**.
3. Click **Confirm check-in** → check-in proceeds without the face photo.

**Relocate slot (reason + audit):**
1. After a check-in preview (or an error that carries `bookingId`), open the **Relocate slot** section.
2. Verify the Relocate button is disabled until a reason is selected.
3. Select a reason (e.g. "Slot is in maintenance") → click **Relocate** → a list of compatible slots appears → click **Use**.
4. Expect `Vehicle relocated successfully.`, the booking's slot changes, and `Parking_log RELOCATE` + `Audit_log SLOT_RELOCATE` (with the reason) are recorded.

**Cooldown / errors:**
1. Scan the same QR twice quickly — the second decode within 3 s is ignored.
2. Use an expired/old QR → `QR_EXPIRED` friendly message.
3. Use a wrong token → `TOKEN_MISMATCH` friendly message.

**Walk-in page:**
1. Open `/staff/walk-in`, fill vehicle details, pick a vehicle type.
2. Click **Auto-select** → the slot dropdown preselects the first compatible slot.
3. Click **Capture face** → a thumbnail appears.
4. Submit → the walk-in is created and the face photo is saved as check-in evidence.

### 4.3 As admin (config + cleanup)

**Config keys:**
1. Open `/admin/system-config` as admin.
2. Find **Face Capture Enabled**, **Face Capture Required**, **Face Image Retention (Days)**.
3. Toggle/change and **Save** each — the value persists via `POST /api/v1/admin/config`.
4. Set `FACE_CAPTURE_REQUIRED=false` and repeat a check-in — the scanner should no longer block when the face camera fails (it degrades gracefully).

**Cleanup scheduler:**
1. Set `FACE_IMAGE_RETENTION_DAYS=1`, place an old photo (older than 1 day) in `<smartparking-data>/scan-evidence/<ticketId>/`, and either wait for the hourly job or restart the app.
2. Expect the old files to be deleted and `Ticket.face_image_path` to become `NULL` for missing files.

### 4.4 As a customer

- Customer-facing flows are unchanged: book online, pay (VNPay/cash), receive the rotating QR, and scan it at the gate.
- The only customer-visible change is the privacy policy note about gate face imagery (§2.5).

---

## 5. Files touched (summary)

**New:** `database/outdated/2026-08-17_face_capture.sql`, `src/java/controller/scan/FaceCaptureController.java`, `src/java/controller/FaceImageCleanupScheduler.java`, plus the `controller/payment/` and `controller/monthlypass/` packages (see §1.1: `PaymentSupport` + 15 payment servlets, `MonthlyPassSupport` + 16 monthly-pass servlets)

**Moved (package changed):** `src/java/controller/QRScanController.java` → `controller/scan/`, `QRScanPreviewController.java` → `controller/scan/`, `QRScanEvidenceController.java` → `controller/scan/`, `FaceCaptureController.java` → `controller/scan/`, `PaymentController.java` → `controller/payment/` (split into single-endpoint servlets), `MonthlyPassAPIController.java` → `controller/monthlypass/` (split into single-endpoint servlets)

**Edited:** `database/db/MainParkingDB_SeedData.sql`, `src/java/dao/TicketJpaController.java`, `src/java/dao/BookingJpaController.java`, `src/java/controller/booking/BookingOpsController.java`, `src/java/controller/scan/QRScanPreviewController.java`, `src/java/controller/WalkInController.java`, `SmartParking/src/components/QrScanner.tsx`, `SmartParking/src/pages/staff/WalkInPage.tsx`, `SmartParking/src/pages/admin/SystemConfigPage.tsx`, `SmartParking/src/pages/public/PrivacyPolicyPage.tsx`

**Not changed (documented deviations):** `LicensePlateOcrController.java`, `LicensePlateOcrService.java`, `QRScanEvidenceController.java` (still functional, unused by the new scanner), `SystemConfigController.java` (public keys).
