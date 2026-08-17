# Booking Remake — Implementation Report

**Date:** 2026-08-13
**Plan:** `docs/Dui/Plans/Booking.md`

This report documents what was implemented for the Booking remake, how each piece works, and how to test it as a customer.

---

## 1. What Was Implemented

### 1.1 Database migration — `database/db/2026-08-13_booking_remake.sql`

| Change | Table / Config | Purpose |
|---|---|---|
| `customer_phone` made `NULL` | `Booking` | Guest (no-account) bookings no longer need a phone number |
| `ticket_code` (`varchar(20)`, nullable) | `Ticket` | Short human-readable code that identifies a ticket |
| `qr_token_expires_at` (`datetime`, nullable) | `Ticket` | Expiry timestamp of the rotating QR token |
| `guest_claim_token` (`varchar(255)`, nullable) | `Ticket` | One-time secret embedded in the guest email "Use booking" link |
| `UQ_Ticket_Code` filtered unique index | `Ticket` | Ensures `ticket_code` is unique where present |
| `AUTO_PICK_SLOT_COUNT = 5` | `SystemConfig` | Batch size returned by the auto-pick algorithm |
| `QR_TOKEN_TTL_SECONDS = 60` | `SystemConfig` | Lifetime of one QR token, in seconds |
| `GUEST_USE_LINK_TTL_MINUTES = 1440` | `SystemConfig` | Reserved for guest link lifetime (claim token) |
| `PUBLIC_SITE_BASE_URL = http://localhost:5173` | `SystemConfig` | Base URL of the React app (Vite dev server) used in confirmation emails |

### 1.2 Entities — `dto/Ticket.java`

Added JPA-mapped fields: `ticketCode`, `qrTokenExpiresAt`, `guestClaimToken` (with getters/setters).

### 1.3 Backend

| File | Change |
|---|---|
| `ParkingslotJpaController.java` | Added `findAutoPickSlots(...)`; enriched `getAllSlotsForMap(...)` rows with `floorId`, `floorName`, `buildingName` |
| `PaymentController.java` | New `GET /api/v1/payment/slots/auto-pick`; `handleCreate` made phone-optional; links bookings to the authenticated account via the customer token; `handleReturn` redirects now prefix `request.getContextPath()` |
| `TicketJpaController.java` | Generates `ticket_code` + `guest_claim_token` on ticket creation; rotates `qr_token` with `qr_token_expires_at`; `QR_EXPIRED` check in `processQrScan`; `getQrDetails` returns code + `expiresInSeconds` + slot location (area/floor/building); `findTicketIdByCodeAndClaim`; `getAccountTicketQr` |
| `TicketQRController.java` | Response now includes `ticketCode`, `expiresInSeconds`, and `areaCode`/`floorName`/`buildingName` (and rotates the token) |
| `TicketUseController.java` (new) | `GET /api/v1/ticket/use?code&key` (guest) and `GET /api/v1/customer/auth/ticket-qr?bookingId=` (account) — return QR + ticket code + slot location + TTL |
| `GmailNotifier.java` | Confirmation email now shows the short ticket code and a "Use booking" button linking to `/customer/use?code&key` |
| `QRUtils.java` | Added `generateTicketCode()` (8-char Crockford-style, no ambiguous glyphs) |

### 1.4 Frontend

| File | Change |
|---|---|
| `types/booking.ts` | `AutoPickCandidate`, `AutoPickResult`, `TicketUseResult`; `BookingSlot` gained `floorId/floorName/buildingName` |
| `hooks/useBookingFlow.ts` | Auto-pick state (`candidates`, cursor, rejected list), `autoPickSlot` / `pickAnotherSlot` / `changeVehicleType`, `selectedSlotLocation`, phone removed from required validation, short-delay success popup for both audiences, always sends the auth header when logged in |
| `components/booking/SlotSelectionStep.tsx` | Vehicle-type selector, **Auto-pick Slot** / **Pick another slot** buttons, and an always-visible interactive parking map with zone tabs, zoom controls, and direct slot selection |
| `components/booking/SlotMap.tsx` | Supports interactive and `readonly` rendering; used interactively for direct slot selection on the book page |
| `components/booking/CustomerDetailsStep.tsx` | Phone field removed; "Your selected slot" panel (code/floor/zone/building); registered-vehicle auto-select for accounts |
| `pages/customer/BookPage.tsx` | Wired the new step-1 and step-2 props |
| `pages/customer/BookingQrPage.tsx` | Shows the short ticket code, a live QR countdown timer, and auto-refreshes the QR |
| `pages/customer/UseBookingPage.tsx` (new) | Public `/customer/use` page reached from the guest email link; shows slot location (zone/floor/building), ticket code, and a QR countdown |
| `pages/customer/CustomerDashboardPage.tsx` | "Use" button per active booking + QR modal with countdown + auto-refresh; Quick Actions "My Bookings & Passes" card |
| `pages/customer/MyBookingsPassesPage.tsx` (new) | `/customer/my-bookings-passes` — combined bookings + passes view split into Group 1 (unused / in-use) and Group 2 (used / finished); booking cards show icon, booking info (slot/zone/floor/building), vehicle type, arrival, status, and stacked **Use Booking** + **Report Issue** buttons (hidden once used/finished) |
| `App.tsx` | Registered routes `/customer/use` and `/customer/my-bookings-passes` |

---

## 2. How the Implementations Work

### 2.1 Auto slot-pick (batch algorithm)

**Endpoint:** `GET /api/v1/payment/slots/auto-pick?vehicleTypeId&arrivalTime&departureTime&exclude=12,45&limit=5`

`ParkingslotJpaController.findAutoPickSlots(...)`:

1. Reads `BOOKING_TURNAROUND_BUFFER_MINUTES` and pads the window (start − buffer, end + buffer).
2. Selects slots that are `empty/available`, active, vehicle-type compatible, with **no live booking** overlapping the padded window, excluding rejected `slot_id`s.
3. Orders by `area_code, slot_code` and returns at most `AUTO_PICK_SLOT_COUNT` candidates.

The frontend keeps the batch in a ref and walks it with a cursor:

- **Auto-pick Slot** → fetches a batch and holds/shows `candidates[0]`.
- **Pick another slot** → advances the cursor (no new network call). When the batch is exhausted, it re-queries with `exclude` = all previously rejected slots so the algorithm never re-suggests a rejected slot.

Each displayed candidate is immediately reserved with the existing `Slot_hold` flow (`/api/v1/payment/hold` + 60s renewals).

### 2.2 Book page remake (guest vs account)

- **Step 1 — SLOT:** pick arrival/departure + vehicle type. The full parking map is always shown with zone tabs and zoom controls; customers can click any available slot to select it directly. **Auto-pick Slot** / **Pick another slot** remain as a shortcut. The selected slot is highlighted on the map and summarized with its code, zone, floor, and building.
- **Step 2 — DETAILS:** phone field removed; a read-only "Your selected slot" panel shows the chosen slot. For account customers, the license plate is auto-selected from their registered vehicles (locked when there is exactly one, dropdown when several); guests type their plate.
- **Step 3 — SUMMARY/PAYMENT:** unchanged (quote, payment method, CAPTCHA, confirm).
- **After confirm:** both audiences get a short-delay "Booking created successfully" popup. Account customers are then taken to the dashboard "My Bookings" tab; guests continue to the full ticket view.
- **Account linking:** `handleCreate` resolves the authenticated customer from the token (Bearer header / `SP_CUST_AUTH` cookie) and links the booking to that account — it no longer relies solely on the email+phone match. The frontend sends the `Authorization` header whenever the customer is logged in, so account bookings always appear in "My Bookings" and the "Use" popup can verify ownership.

### 2.3 Short ticket code + rotating QR token

- On ticket creation, `TicketJpaController.createBookingTicket(...)` generates an 8-char `ticket_code` and a random `guest_claim_token`, and sets `qr_token_expires_at = now + QR_TOKEN_TTL_SECONDS`.
- `TicketUseController` / `TicketQRController` call `TicketJpaController.getQrDetails(...)`, which calls `ensureFreshQrToken(...)`: if the stored token is missing, expired, or has **≤ 3 seconds** of life left, it atomically regenerates the token, updates `qr_token_expires_at`, and returns the fresh `qrText` + `expiresInSeconds`. This margin prevents the client from receiving a 0-second TTL at the countdown boundary.
- `processQrScan(...)` now returns `QR_EXPIRED` (HTTP 403) when `qr_token_expires_at < now`, so a captured/old QR is rejected at the gate.
- The frontend (guest QR page, guest use page, account modal) shows a **live countdown** (seconds until the token expires) and re-fetches a fresh token **exactly once** when the countdown reaches zero, then restarts the countdown for the new token.

### 2.4 Guest email "Use booking" link

`GmailNotifier.sendBookingConfirmation(...)` now:

- Shows the short `ticket_code` in the email body.
- Replaces the inline static QR with a **Use booking** button → `PUBLIC_SITE_BASE_URL/customer/use?code=<ticket_code>&key=<guest_claim_token>`.

`UseBookingPage` validates `code` + `key` against `Ticket.guest_claim_token`, then renders and auto-refreshes the QR. It shows the assigned slot's **zone, floor, and building** (above the ticket code) plus the short code. Knowing only the short code is not enough — the claim token is required.

### 2.5 Account "Use booking" popup

`CustomerDashboardPage` → "My Bookings" adds a **Use** button per `active` booking. It calls `GET /api/v1/customer/auth/ticket-qr?bookingId=` (Bearer token), verifies the booking belongs to the logged-in customer, and shows the QR + short code in a modal that auto-refreshes.

### 2.6 VNPay cancel/return redirect fix

`PaymentController.handleReturn(...)` previously redirected with a leading `/` (`/customer/book?result=failed`), which resolved to the Tomcat host root and 404'd under the `/Parking_Slot` context path. All return redirects now use `request.getContextPath()` so they land on the React app.

### 2.7 "My Bookings & Passes" page

`pages/customer/MyBookingsPassesPage.tsx` (route `/customer/my-bookings-passes`, reached from the dashboard Quick Actions) is the combined view of a customer's bookings **and** monthly passes, split into two groups:

- **Group 1 — Unused / currently in use:** bookings `confirmed / pending-approval / needs-review / active / occupied` and passes `pending_payment / active`.
- **Group 2 — Used / finished:** bookings `completed / cancelled / expired` and passes `expired / suspended / cancelled`.

Each **booking card** is laid out left-to-right: a booking icon, booking info (`Booking #id` + slot · zone · floor · building), vehicle type, arrival time, and a status badge — **Unused** (confirmed / pending-approval / needs-review / active), **Checked In** (occupied), or **Checked Out** (completed; plus Cancelled / Expired for finished rows). On the right, two stacked buttons:

- **Use Booking** — shown for `active` (check-in) and `occupied` (check-out) bookings; opens the rotating-QR modal (`GET /api/v1/customer/auth/ticket-qr?bookingId=`).
- **Report Issue** — submits to the customer issue flow (`POST /api/v1/customer/issues` with the row's `bookingId`).

Both buttons are hidden for used / finished bookings. Pass rows keep their own **Manage** / **Pay Now** / **Report Issue** actions.

The bookings endpoint `GET /api/v1/customer/auth/bookings` now also returns `areaCode`, `floorName`, and `buildingName` (resolved from the booking's slot → area → floor → building) so the card can show the full location.

---

## 3. How to Test as a Customer

### Prerequisites

1. Apply the DB migration: run `database/db/2026-08-13_booking_remake.sql` against the SQL Server database.
2. Start the backend (Tomcat, e.g. `ant dist`/deploy to `web/`), then start the frontend dev server (`npm run dev` in `SmartParking/`).
3. Verify the new config keys exist (`/api/v1/config/public`).

### A. Guest (no account) — full flow

1. Open `/customer/book` (not logged in).
2. Step 1: choose arrival/departure time and a vehicle type.
3. Press **Auto-pick Slot** → a slot preview appears (code, zone, floor, building).
4. Press **Pick another slot** a few times → the preview changes; after the batch is exhausted it keeps returning new slots without repeating rejected ones.
5. Press **Continue** → Step 2 shows **no phone field** and a "Your selected slot" panel; enter name, email, license plate.
6. **Continue** → Step 3: choose Cash, complete CAPTCHA, **Confirm**.
7. Expected: a "Booking created successfully" popup, then the full ticket page (`/customer/booking-qr`) shows the short **Ticket code** and a QR that refreshes automatically.
8. Check the confirmation email: it contains the ticket code and a **Use booking** button.
9. Open the **Use booking** button → the public `/customer/use` page shows the QR, the ticket code, and a countdown of seconds until it refreshes.
10. Optional: open the same link twice — it still works (claim token is reusable until the ticket is used/expired by design); a link with a wrong `key` shows "invalid or expired".

### B. Account customer — full flow

1. Log in as a customer with at least one registered vehicle.
2. Open `/customer/member-book` or `/customer/book`.
3. Step 1: choose time + vehicle type → **Auto-pick Slot**.
4. Step 2: the license plate is **auto-selected** from the registered vehicle(s) — locked when there is exactly one, dropdown when several; no phone field.
5. Step 3: choose a payment method, confirm.
6. Expected: a short-delay "Booking created successfully" popup, then the dashboard "My Bookings" tab shows the new booking.
7. In **My Bookings**, press **Use** on the active booking → a modal shows the QR + ticket code and a countdown, auto-refreshing once when it reaches zero.

### C. QR expiry / rotation

1. Load a QR page and note the ticket code, the countdown timer, and that the QR refreshes exactly once when the countdown reaches 0 (60s TTL).
2. Capture/screenshot the QR, wait until it expires, then try scanning the old QR at the gate — the staff scanner returns `QR_EXPIRED`.
3. On the refreshed page, scan the new QR — it is accepted (until it expires again).

### D. VNPay cancel redirect

1. Start a booking with **VNPay** (mock sandbox), reach the mock VNPay page, and press **Cancel payment**.
2. Expected: after the cancel, the browser lands on the React page (`/Parking_Slot/customer/book?result=failed`), not a Tomcat 404.

### E. Regression checks

- Walk-in, monthly-pass, cash booking, cancellation, track-by-email still work.
- Staff QR scan still performs plate/slot cross-checks and now also enforces token expiry.

### F. My Bookings & Passes

1. Log in as a customer and open the dashboard → Quick Actions → **My Bookings & Passes** (or open `/customer/my-bookings-passes` directly).
2. Verify Group 1 lists unused / in-use bookings and passes, and Group 2 lists used / finished ones.
3. Each booking card shows, left-to-right: a booking icon, booking info (slot · zone · floor · building), vehicle type, arrival time, and a status badge (**Unused / Checked In / Checked Out**).
4. On an `active` booking in Group 1, press **Use Booking** → the QR modal opens with the ticket code and a live countdown that auto-refreshes. On an `occupied` booking, **Use Booking** serves the exit/check-out QR.
5. Press **Report Issue** (below **Use Booking**) → the modal submits to the customer issue flow and confirms with the new issue number.
6. In Group 2, used / finished booking cards show **no** buttons.
