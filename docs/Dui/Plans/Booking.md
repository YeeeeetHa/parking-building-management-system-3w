# Remake Booking — Implementation Plan

**Date:** 2026-08-13
**Scope:** Remake the customer booking flow so it serves both **guest customers (no account)** and **account customers**, add a **batch auto slot-pick algorithm**, and replace the **static QR credential** with a **short ticket code + short-lived rotating QR token**.

> **Superseded (2026-08-23):** the rotating-token items in this plan
> (items 7 & 8 and §2.3 — `qr_token` rotation, `qr_token_expires_at`,
> `QR_TOKEN_TTL_SECONDS`, `QR_EXPIRED`, and the frontend countdown/auto-refresh)
> were **reversed** by `docs/Dui/Plans/Remove-QR-Generation.md`. The QR token is
> now static, derived deterministically from the ticket's short code.

> This document is the **plan** (not the implementation). It is ordered as requested:
> 1. Current state of project
> 2. Things to implement
> 3. Phases
> 4. Conclusion

---

## 1. Current State of Project

### 1.1 Architecture

| Layer | Stack | Notes |
|---|---|---|
| Backend | Java 8 servlets (`javax.servlet`), EclipseLink JPA, MS SQL Server 2019 | Controllers are plain `@WebServlet` classes; no Spring |
| Frontend | React + TypeScript + Vite (folder `SmartParking/`) | SPA with React Router; calls backend via `apiUrl(...)` |
| DB | MS SQL Server (`database/db/MainParkingDB.sql` + seed) | `Booking`, `Ticket`, `QR_card`, `SystemConfig`, etc. |
| Config | `SystemConfig` key/value table | Exposed publicly via `SystemConfigController` (`/api/v1/config/public`) |

Key packages:

- `src/java/controller/booking/` — booking servlets (`BookingBaseServlet`, `BookingOpsController`, `BookingTrackController`, …).
- `src/java/controller/PaymentController.java` — customer booking creation (`/api/v1/payment/*`), slot hold, quote, CAPTCHA.
- `src/java/dao/` — JPA controllers (`BookingJpaController`, `TicketJpaController`, `ParkingslotJpaController`, `SystemConfigJpaController`, …).
- `src/java/utils/` — `QRUtils`, `GmailNotifier`, `EmailService`, `VNPayService`, `TokenProvider`, `CustomerSessionManager`, `OtpStore`, …
- `SmartParking/src/pages/customer/` — `BookPage.tsx`, `BookingQrPage.tsx`, `CustomerDashboardPage.tsx`, `MyPassesPage.tsx`, …
- `SmartParking/src/hooks/useBookingFlow.ts` — the whole booking wizard state machine.
- `SmartParking/src/components/booking/` — step components (`SlotSelectionStep`, `CustomerDetailsStep`, `PaymentStep`, `ResultOverlay`, …).

### 1.2 Existing booking flow (one flow for both guest & account)

**Frontend** — `BookPage.tsx` + `useBookingFlow.ts` implement a 3-step wizard:

1. **Step 1 — SLOT**: pick arrival/departure time, then click a slot on a visual map.
2. **Step 2 — DETAILS**: full name, **phone**, email, license plate, vehicle type.
3. **Step 3 — PAYMENT**: price quote, monthly-pass eligibility, payment method (Cash / VNPay), CAPTCHA, confirm.

`useBookingFlow.ts` responsibilities: load slot map (`/api/v1/payment/slots`), acquire/renew/release slot holds, validate fields, quote price, check blacklist & vehicle conflict, and submit.

**Backend** — `PaymentController.handleCreate` (`POST /api/v1/payment/create`):

- Requires: `customerName`, `customerPhone`, `customerEmail`, `licensePlate`, `vehicleType`, `slotId`, `holdId`, `holdToken`, `targetTime`, `departureTime`, `paymentMethod`, CAPTCHA answer.
- Validates name, **10-digit phone**, email, Vietnamese plate, lead time, blacklist, vehicle conflict, no-show restriction.
- Creates `Booking` (status `active`, `source_type='CUSTOMER'`), then:
  - VNPay → returns `paymentUrl`.
  - Cash → `ticketDao.createTicketForBooking(...)` → returns `ticketId` + `qrText`.
  - Monthly pass → `ticketDao.createTicketForMonthlyPass(...)` → returns `ticketId` + `qrText`.
- Sends confirmation email asynchronously (`sendConfirmationEmailAsync` → `GmailNotifier.sendBookingConfirmation`).

### 1.3 Slot availability & hold

- `ParkingslotJpaController.getAllSlotsForMap(...)` returns `[slotId, slotCode, slotType, status, areaCode, mapLayout]` — **no floor/building info** is returned to the frontend.
- Slot hold: `/api/v1/payment/hold` (+ `/hold/release`, `/hold/renew`) backed by `Slot_hold`; hold is **10 minutes**, renewed every 60s from the frontend.
- The only **auto-suggest** algorithm in the codebase is `BookingOpsController.handleRelocateSuggest(...)` → `ParkingslotJpaController.findRelocatableSlots(...)` (staff relocation). It matches vehicle type, requires slot `empty/available`, `is_active`, no live booking overlapping the window, honors `BOOKING_TURNAROUND_BUFFER_MINUTES`, and orders by `area_code, slot_code`. **This is the reference algorithm for (1).**

### 1.4 Ticket & QR today

- `Ticket` table columns: `ticket_id`, `booking_id`, `vehicle_id`, `entry_time`, `qr_code` (unique), `qr_token`, `status`, `ticket_type`, `monthly_pass_id`, `expected_check_out_at`, `check_out_time`, `note`, …
- `TicketJpaController.createBookingTicket(...)` generates `token = QRUtils.generateToken()` (32 random bytes → URL-safe base64), stores it in `qr_token`, and writes `qr_code = PARKING_TICKET:TICKET_ID=<id>;TOKEN=<token>`.
- `QRUtils.buildQrText(ticketId, token)` / `QRUtils.parse(...)`.
- QR retrieval: `TicketQRController` (`GET /api/v1/ticket/qr?ticketId=`) → `TicketJpaController.getQrDetails(...)` returns `qr_code` as `qrText`. **No authentication** — anyone with a `ticketId` can fetch it.
- QR scan: `QRScanController` (`POST /api/v1/scan/qr`) → `TicketJpaController.processQrScan(...)` compares the presented token with `qr_token`.
- **Problem:** the token is **static for the ticket's whole lifetime** — a screenshot/captured QR works forever until check-in/checkout. There is no expiry, no rotation, no short human-readable code.

### 1.5 Email today

`GmailNotifier.sendBookingConfirmation(...)` embeds the **QR PNG inline** in the email (plus the raw `qrText` string). There is **no "Use booking" button/link**; the email is just a receipt with a static QR.

### 1.6 System config

Seeded in `MainParkingDB_SeedData.sql` (`SystemConfig` key/value):

`CAPACITY_THRESHOLD`, `CURRENCY_SYMBOL`, `GRACE_PERIOD_MINUTES=30`, `BILLING_ROUNDING_MINUTES`, `REFUND_FULL_REFUND_HOURS=24`, `REFUND_FULL_PERCENT=100`, `REFUND_PARTIAL_PERCENT=75`, `MAX_OVERDUE_DAYS`, `MAX_OVERNIGHT_CHARGE`, `MAINTENANCE_MODE`, `MAX_ACTIVE_BOOKINGS_PER_USER=5`, `NO_SHOW_LIMIT`, `NO_SHOW_WINDOW_DAYS`, `CAPTCHA_ENABLED`, `RATE_LIMIT_*`, `LOGIN_*`, `FEEDBACK_*`, `BOOKING_LEAD_MINUTES=15`, `BOOKING_UI_BUFFER_MINUTES=5`, `BOOKING_TURNAROUND_BUFFER_MINUTES=5`, `BOOKING_EARLY_ARRIVAL_MINUTES=15`, `EARLY_CHECK_IN_MINUTES`, `MIN_PARKING_FEE`, `OVERDUE_FEE_PER_HOUR`.

`SystemConfigJpaController.getValue(key)` + `getAllValues()`; `SystemConfigController` serves public config and admin CRUD.

### 1.7 Account vs guest today

- Account customer token: `CustomerSessionManager` (`SP_CUST_AUTH` cookie or `Authorization: Bearer`). Account bookings fetched from `/api/v1/customer/auth/bookings` and shown in `CustomerDashboardPage` → **"My Bookings"** tab. There is **no "Use" button** and no QR popup there.
- Guest tracking: `BookingTrackController` — email + OTP (no phone required for lookup itself).
- `Booking.customer_phone` is **`NOT NULL`** in the DB and is required by `handleCreate`. Phone is also used by `isAccountContact(...)` to link a booking to an account.

### 1.8 Gap analysis (what is missing for this task)

| # | Need | Current | Gap |
|---|---|---|---|
| 1 | Auto-pick N slots for a vehicle type | Only manual map click; relocate-suggest algorithm exists but staff-only | Build customer-facing auto-pick endpoint + frontend buttons |
| 2 | "Pick another" from a batch | n/a | Batch candidates + reject list + re-query |
| 3 | System config for batch size | n/a | New `SystemConfig` key |
| 4 | Vehicle type chosen in step 1 | Vehicle type lives in step 2 | Move/duplicate selector to step 1 |
| 5 | Details: remove phone, show slot/floor/zone/building | Phone required; no slot-location field | UI change + DB nullable phone + location data |
| 6 | Short ticket code | Only `ticket_id` + long QR text | New `Ticket.ticket_code` |
| 7 | Short-lived rotating QR token + config TTL | Static `qr_token` | New `qr_token_expires_at` + rotation + scan check |
| 8 | Auto-refresh expired QR | None | Refresh on page/modal + poll |
| 9 | Guest email "Use booking" link | Email embeds QR PNG | Change email to button linking to public use page |
| 10 | Account "Use booking" QR popup | No button | Add button + modal calling authenticated endpoint |
| 11 | Answer: does rotating QR stop captured-QR reuse | — | See §2.6 |

---

## 2. Things to Implement

### 2.1 Auto slot-pick algorithm (plan item (1))

**Reference:** `BookingOpsController.handleRelocateSuggest` + `ParkingslotJpaController.findRelocatableSlots`.

**New endpoint (recommended):**

```
GET /api/v1/payment/slots/auto-pick
  ?vehicleTypeId=2
  &arrivalTime=2026-08-14T10:00:00
  &departureTime=2026-08-14T12:00:00
  &exclude=12,45,88            // slotIds the customer already rejected (optional, csv)
  &limit=5                     // optional; server clamps to config
```

**Response:**

```json
{
  "success": true,
  "candidates": [
    { "slotId": 12, "slotCode": "B2-04", "areaCode": "B", "floorId": 2, "floorName": "Floor 2", "buildingName": "Building A", "slotType": "Sedan", "mapLayout": "STANDARD_CAR" },
    { "...": "..." }
  ],
  "exhausted": false
}
```

**Algorithm (extracted into `ParkingslotJpaController.findAutoPickSlots(...)`):**

1. Resolve `bufferMin = BOOKING_TURNAROUND_BUFFER_MINUTES` (default 5) and pad the window (start − buffer, end + buffer) exactly like `findRelocatableSlots`.
2. Select slots that are:
   - `LOWER(s.status) IN ('empty','available')` and `COALESCE(s.is_active,1)=1` and `COALESCE(a.is_active,1)=1`;
   - vehicle-type compatible (`s.vehicle_type_id = :vt OR (s.vehicle_type_id IS NULL AND s.slot_type = vt.type_name)`);
   - **no live booking** overlapping the padded window;
   - `slot_id NOT IN (exclude)`.
3. Order deterministically (e.g. prefer slots on the vehicle type's usual zone/floor, then `area_code, slot_code`), and return `TOP N` where `N = AUTO_PICK_SLOT_COUNT` (new system config, default 5).
4. **Batch logic (save algorithm calls):**
   - Frontend keeps `candidates[]` + `rejected[]` + `cursor`.
   - "Auto-pick" fetches a batch and displays `candidates[0]`.
   - "Pick another" advances the cursor to the next candidate **without a new network call**.
   - When the batch is exhausted and the customer still hasn't chosen, call the endpoint again with `exclude = rejected[]` so the algorithm skips previously rejected slots. If the server returns an empty batch, the UI shows "No available slots for this vehicle type in the selected window."

**Recommendation (better option):** return a slightly larger batch (e.g. 5–8) and have the frontend only *hold* the currently displayed slot when the customer proceeds (or immediately for the shown one), rather than holding the whole batch — avoids wasting `Slot_hold` rows.

**New system config:** `AUTO_PICK_SLOT_COUNT` (default `5`).

### 2.2 Book page remake (plan items "for guest"/"for account", and (2))

Same wizard for both audiences; the only differences are:

| Step | Guest (no account) | Account |
|---|---|---|
| 1 SLOT | choose time + vehicle type + auto-pick | choose time + vehicle type + auto-pick |
| 2 DETAILS | **enter** name/email/plate | **review** pre-filled name/email/plate; vehicle auto-selected from registered vehicles |
| 3 SUMMARY/PAYMENT | payment method + confirm | payment method + confirm |
| After confirm | short-delay success popup ("Booking created successfully") + full ticket view (`/customer/booking-qr`) + email link | short-delay success popup ("Booking created successfully") |

**Step 1 changes (`SlotSelectionStep.tsx`):**

- Add a **Vehicle Type** selector at the top (Motorbike / Sedan / Truck) — currently it lives in step 2. Keep it in sync with `useBookingFlow.vehicleType`.
- Add an **"Auto-pick Slot"** button → calls §2.1 endpoint → selects/holds `candidates[0]`.
- Add **"Pick another slot"** button (enabled after an auto-pick) → advances cursor / re-queries with `exclude`.
- **Replace the interactive slot map with a small read-only preview** of the auto-picked slot (the algorithm now picks the slot, so the customer no longer taps a slot). Keep the zone/floor pills only if still needed for context; make the preview compact.

**Step 2 changes (`CustomerDetailsStep.tsx`):**

- **Remove** the Phone input field.
- **Add** a read-only "Your selected slot" panel showing: **slot code, floor, zone (area), building** (from §2.1 candidates / slot location info).
- Guest: name + email + plate are editable.
- Account: name/email locked to the account; plate comes from their **registered vehicles** —
  - **exactly one** registered vehicle of the chosen type → auto-select it and do **not** let the customer pick another;
  - **more than one** registered vehicle of the chosen type → let the customer choose between them (dropdown);
  - **none** → allow manual plate entry (with the existing plate validation).

**Backend changes:**

- `PaymentController.handleCreate`: **stop requiring `customerPhone`**; keep accepting it for backward compatibility and use it only to enrich account linking. If the booking belongs to an authenticated customer, copy their phone if present; otherwise store empty/NULL.
- DB: make `Booking.customer_phone` **nullable** (migration), or keep `NOT NULL` with `''` default — **recommended: nullable**.
- Guest tracking (`BookingTrackController`) already keys off email + OTP; confirm no phone dependency remains.
- Slot location info: extend `getAllSlotsForMap` rows (and auto-pick candidates) with `floorId`, `floorName`, `buildingName` (join `Parking_area → Floor → Building`), or add `GET /api/v1/payment/slot-info?slotId=`. **Recommended:** enrich the existing slot map rows — one call, no extra endpoint.

### 2.3 Short ticket code + rotating QR token (plan item (3))

**Goal:** decouple "how a customer finds their ticket" (a short, shareable-but-non-secret code) from "the credential that opens the gate" (a short-lived token).

**DB migration (new columns):**

```sql
ALTER TABLE dbo.Ticket ADD ticket_code      varchar(20)  NULL;  -- short human code, unique
ALTER TABLE dbo.Ticket ADD qr_token_expires_at datetime    NULL;  -- token validity
CREATE UNIQUE INDEX UQ_Ticket_Code ON dbo.Ticket(ticket_code) WHERE ticket_code IS NOT NULL;
```

**Short ticket code:**

- Generate at ticket creation: e.g. 8-char Crockford-style base32 (no `0/O/1/I`) → `T4X9K2QP`. Stored in `Ticket.ticket_code` (unique). Format may keep a prefix, e.g. `SP-` + code, purely cosmetic.
- Used in the guest email link and as the visible identifier on the ticket page.

**Rotating token + QR text:**

- Keep the existing QR payload format for the scanner but rotate the token:
  - Option A (recommended, simplest & revocable): keep DB-backed `qr_token`; on issue set `qr_token_expires_at = now + QR_TOKEN_TTL_SECONDS seconds`. `processQrScan` rejects when `now > qr_token_expires_at` with new error `QR_EXPIRED`.
  - Option B (stateless): `PARKING_TICKET:CODE=<code>;EXP=<epoch>;SIG=<HMAC(secret, code|exp)>`. No DB write on refresh, but harder to revoke and changes the parse/verify path more. **Not recommended** for this codebase.
- New QR text (if keeping DB token): `PARKING_TICKET:TICKET_ID=<id>;TOKEN=<token>` unchanged for the scanner; the rotation lives in the DB. Optionally add `;EXP=<epoch>` for diagnostics.
- **Token issuance/refresh endpoint** (replaces/extends `TicketQRController`):
  - `GET /api/v1/ticket/use?code=<ticket_code>&key=<claimToken>` — public, for guests; validates the one-time **claim token** emailed to them.
  - `GET /api/v1/customer/auth/ticket-qr?bookingId=<id>` — authenticated (account) version.
  - Both: look up ticket by code/booking, and if `qr_token` is missing or expired, **generate a fresh token + expiry** (atomic `UPDATE`), then return the QR payload + `expiresInSeconds` so the frontend can auto-refresh.
- **Auto-refresh on the frontend:** `BookingQrPage` (guest) and the account QR modal render the token, count down `expiresInSeconds`, and re-fetch a new token shortly before expiry (e.g. ~10–15s before a 60s TTL) and immediately on `QR_EXPIRED`.

**Scan validation change (`TicketJpaController.processQrScan`):**

- After token equality passes, add: if `qr_token_expires_at < now` → return `ScanResult.error(403, "QR_EXPIRED", "QR code expired — ask the customer to refresh", ticketId)`.
- Optionally mark the token single-use after a successful check-in so the same token can't be reused for entry (see §2.6).

**New system config:**

| Key | Default | Meaning |
|---|---|---|
| `QR_TOKEN_TTL_SECONDS` | `60` | Lifetime of one QR token, in seconds |
| `AUTO_PICK_SLOT_COUNT` | `5` | Batch size returned by auto-pick |
| `GUEST_USE_LINK_TTL_MINUTES` | `1440` (24h) | Lifetime of the email "claim" link/token |

### 2.4 Guest email "Use booking" link + public use page

- `GmailNotifier.sendBookingConfirmation`:
  - Replace the inline static QR with a **"Use booking" button**:
    `https://<site>/customer/use?code=<ticket_code>&key=<claimToken>`.
  - Keep booking details (slot, times, plate) in the email body; show the **short code** as text.
- **Claim token:** on ticket creation, generate a per-email claim token (HMAC or random, stored on `Ticket` as `guest_claim_token` + expiry, or signed stateless). The link only reveals a valid QR if `code` + `key` match and the claim isn't expired. This stops anyone who knows the short code from minting a QR.
- **New public page** `UseBookingPage` (`/customer/use`) — no login:
  1. Reads `code` + `key` from the query string.
  2. Calls `GET /api/v1/ticket/use?code&key`.
  3. Renders the short code + QR and auto-refreshes it per §2.3.
  4. If `key` invalid/expired → "Link expired, use Track Booking to re-send your booking." (guest can re-trigger via `BookingTrackController`.)

### 2.5 Account "Use booking" QR popup

- `CustomerDashboardPage` → "My Bookings" table: add a **"Use"** button per active booking.
- Clicking it opens a modal that calls `GET /api/v1/customer/auth/ticket-qr?bookingId=<id>` (Bearer token) and renders the QR + short code, auto-refreshing per §2.3.
- On booking creation, show a **short-delay success popup** ("Booking created successfully") for **both** account and guest. After the popup: account stays on the dashboard (booking appears in "My Bookings"); guest continues to the full ticket view (`/customer/booking-qr`) as today.

### 2.6 Security answer + recommendations

**Question:** *Does this fix the issue that someone can use your old/captured QR code on screen to check out?*

**Answer: Yes, largely — with the caveats below.**

- A **captured/old QR** contains an expired token once `QR_TOKEN_TTL_SECONDS` elapses, and `processQrScan` will reject it (`QR_EXPIRED`). So *indefinite* reuse of a screenshot is stopped.
- The **short code alone must not be a credential** — the *token* is the secret, and the token is only handed out through protected channels (email claim link for guests, login for accounts).
- **Remaining risks & mitigations:**
  1. **Replay within the TTL window** — someone screenshots the QR and scans it before expiry. Mitigation: short TTL (60 s default) + mark a token single-use on successful check-in/out (regenerate for the next gate event).
  2. **Token endpoint must be protected** — otherwise anyone with a ticket code can mint a valid QR. Guest uses a claim token sent only to the customer's email; account requires auth.
  3. **Screen-sharing / shoulder surfing** of a *live* QR can still be exploited during its validity window — this is inherent to any displayed credential; short TTL shrinks the window, and the gate camera + plate/slot cross-check (`processQrScan` already checks plate & slot) further limits abuse.
- **Recommended combination:** rotating token (TTL) + single-use token + protected issuance + existing plate/slot cross-check = robust against captured-QR replay.

**Other recommendations surfaced during the scan:**

1. Move the vehicle-type selector to step 1 (required for auto-pick anyway) and treat step 2's vehicle-type field as read-only summary.
2. Enrich the slot map rows with floor/building in one query rather than adding a separate slot-info endpoint.
3. Keep `PaymentController.handleCreate` phone-optional (nullable DB column) instead of inventing a fake phone — cleaner data and no regression for account linking (`isAccountContact` falls back to email).
4. Reuse the existing `Slot_hold` flow unchanged: auto-pick returns candidates, but only the *currently shown/selected* candidate is held.
5. Add an index on `Ticket.ticket_code` and reuse `BOOKING_TURNAROUND_BUFFER_MINUTES` in auto-pick for consistency with the conflict checker.

### 2.7 VNPay cancel redirect bug fix

**Symptom:** when a payment is canceled (or fails) in VNPay, the return handler redirects to `/customer/book?result=failed` and the success path to `/customer/booking-qr?...` using a leading `/`. Because the app runs under the Tomcat context path `/Parking_Slot`, `sendRedirect("/customer/...")` resolves to the **host root** (`http://host/customer/...`) where no webapp exists → Tomcat 404 "page does not exist".

**Root cause:** `PaymentController.handleReturn(...)` (the `vnp_ReturnUrl` callback at `/api/v1/payment/return`) redirects without prefixing `request.getContextPath()`. `buildReturnUrl(...)` already uses the context path for the outbound URL, but the post-return redirects do not.

**Fix:** prefix every redirect with `request.getContextPath()`:

```java
response.sendRedirect(request.getContextPath() + "/customer/book?result=failed");
response.sendRedirect(request.getContextPath() + "/customer/booking-qr?ticketId=" + urlEncode(String.valueOf(ticket.getTicketId())));
```

The React app (served at `/Parking_Slot`) then handles `/customer/book?result=failed` and `/customer/booking-qr` normally.

### 2.8 File-by-file change list

**Database**

- New migration `database/db/2026-08-13_booking_remake.sql`:
  - `ALTER TABLE Booking ALTER COLUMN customer_phone varchar(15) NULL`
  - `ALTER TABLE Ticket ADD ticket_code varchar(20) NULL` + unique index
  - `ALTER TABLE Ticket ADD qr_token_expires_at datetime NULL`
  - `ALTER TABLE Ticket ADD guest_claim_token varchar(255) NULL` (+ expiry if DB-backed)
  - Seed `SystemConfig`: `AUTO_PICK_SLOT_COUNT`, `QR_TOKEN_TTL_SECONDS`, `GUEST_USE_LINK_TTL_MINUTES`

**Backend**

| File | Change |
|---|---|
| `ParkingslotJpaController.java` | Add `findAutoPickSlots(...)`; enrich `getAllSlotsForMap` with `floorId/floorName/buildingName` |
| `PaymentController.java` | New `GET /api/v1/payment/slots/auto-pick`; make `handleCreate` phone-optional; fix `handleReturn` redirects to include `request.getContextPath()` |
| `TicketJpaController.java` | Generate `ticket_code`; rotate `qr_token` + `qr_token_expires_at`; `QR_EXPIRED` check in `processQrScan`; claim-token methods; `getQrDetails` returns code/expiry |
| `TicketQRController.java` | Add guest `GET /api/v1/ticket/use?code&key`; account `GET /api/v1/customer/auth/ticket-qr` |
| `QRUtils.java` | Optional `;EXP=` payload; `generateTicketCode()` helper |
| `GmailNotifier.java` | "Use booking" button + short code instead of inline static QR |
| `constants/SQLCommands.java` | Auto-pick query, ticket-code/expiry update statements |
| `SystemConfigJpaController.java` | (no change; uses existing `getValue`) |

**Frontend**

| File | Change |
|---|---|
| `hooks/useBookingFlow.ts` | Vehicle type in step 1, auto-pick state (`candidates`, `cursor`, `rejected`), remove phone, slot-location state, account success popup |
| `components/booking/SlotSelectionStep.tsx` | Vehicle-type selector + "Auto-pick Slot" / "Pick another slot" buttons; replace interactive map with a small read-only slot preview |
| `components/booking/CustomerDetailsStep.tsx` | Remove phone; add selected-slot info panel |
| `pages/customer/BookingQrPage.tsx` | Render short code; auto-refresh QR |
| `pages/customer/UseBookingPage.tsx` (NEW) | Public `/customer/use` page |
| `pages/customer/CustomerDashboardPage.tsx` | "Use" button + QR modal (auto-refresh) |
| `types/booking.ts` | `AutoPickCandidate`, `SlotLocation`, `TicketUseResult` types |
| `App.tsx` | Route `/customer/use` |

---

## 3. Phases

### Phase 0 — Database & config

- Write & apply `2026-08-13_booking_remake.sql` (columns, index, seed config).
- Update `dto.Booking` (`customerPhone` nullable is a DB concern; entity already maps `String`), `dto.Ticket` (`ticketCode`, `qrTokenExpiresAt`, `guestClaimToken`).
- **Acceptance:** columns exist; new config keys readable via `/api/v1/config/public`.

### Phase 1 — Auto slot-pick + slot location data

- Add `findAutoPickSlots` + auto-pick endpoint.
- Enrich slot map rows with floor/zone/building.
- **Acceptance:** `GET .../slots/auto-pick?vehicleTypeId=2&...` returns ≤ `AUTO_PICK_SLOT_COUNT` candidates, respects `exclude`, matches vehicle type, no overlapping bookings.

### Phase 2 — Short code + rotating token (backend)

- Ticket code generation at creation; token rotation + expiry (`QR_TOKEN_TTL_SECONDS`, default 60); `QR_EXPIRED` on scan; claim token; `ticket/use` + `customer/auth/ticket-qr` endpoints.
- **Acceptance:** ticket creation returns `ticketCode`; scanning an expired token returns `QR_EXPIRED`; re-fetching issues a fresh token.

### Phase 3 — Email & guest use link

- Update `GmailNotifier` to send "Use booking" button + short code.
- **Acceptance:** guest receives email with working link to `/customer/use?code&key`.

### Phase 4 — Frontend book page remake

- Vehicle type in step 1; "Auto-pick Slot" / pick-another; small read-only slot preview (map no longer clickable); remove phone; slot-location panel; registered-vehicle auto-select rule (account); success popup for **both** account and guest.
- Fix VNPay cancel/return redirects to use `request.getContextPath()` (see §2.7).
- **Acceptance:** guest and account flows complete end-to-end with no phone field; auto-pick works; both get a short-delay success popup; VNPay cancel lands on `/Parking_Slot/customer/book?result=failed` (not a 404).

### Phase 5 — QR viewing (guest page + account modal)

- Build `UseBookingPage` and account "Use" modal with auto-refresh.
- **Acceptance:** QR auto-renews before expiry; expired QR can't be scanned; guest link & account modal both show the short code.

### Phase 6 — Test & hardening

- Regression: walk-in, monthly-pass, VNPay payment, cancellation, track-by-email, admin booking ledger, staff QR scan, no-show, overstay.
- Rate-limit the guest `ticket/use` endpoint; verify claim token single-use/expiry.
- **Acceptance:** full test plan passes (see `docs/DbUtils-to-JPA-Migration-Test-Plan.md` style checklist).

---

## 4. Conclusion

The current system already has all the heavy lifting — transactional booking creation, slot holds, a proven overlap/relocate algorithm (`findRelocatableSlots`), and a working QR scan path. The remake is therefore **incremental, not a rewrite**:

1. **Auto-pick (1)** is a customer-facing wrapper around the existing relocate-suggest algorithm, batch-sized by a new `AUTO_PICK_SLOT_COUNT` config, with a frontend cursor + reject list so we don't re-invoke the algorithm per click.
2. **Details step (2)** becomes "remove phone + show slot location", backed by making `Booking.customer_phone` nullable and enriching slot data with floor/zone/building.
3. **QR hardening (3)** replaces the static token with a **short ticket code + short-lived rotating token** (`QR_TOKEN_TTL_SECONDS`, default 60), auto-refreshed on the client, with a guest "Use booking" email link and an account "Use" popup.

The rotating token **does** fix captured-QR reuse in practice (old QR codes expire and are rejected), provided issuance stays protected (claim token for guests, login for accounts) and we optionally make tokens single-use. Recommended default TTL is 60 seconds.

**Net result:** one unified, guest-friendly booking wizard with a smarter auto-pick, clearer slot details, and a QR credential that is no longer a permanent key to the gate.
