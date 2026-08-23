# Remove Rotating QR Token — Static QR from Ticket Code — Plan

> Status: **Implemented** (2026-08-23)
> Date: 2026-08-23
> Goal: Remove the dynamic/rotating QR-token feature (token rotation, expiry, countdown auto-refresh) and make every ticket's QR **static** — its embedded token is derived deterministically from the ticket's `ticket_code`, so the same QR stays valid for the whole stay and never needs refreshing.

---

## 1. What the feature is (current behavior)

The QR payload is `PARKING_TICKET:TICKET_ID=<id>;TOKEN=<token>` (`QRUtils.buildQrText`).
Today `TOKEN` is **32 random bytes** (`QRUtils.generateToken`), stored in `Ticket.qr_token`, and **rotated**:

- Ticket creation writes `qr_code`, `qr_token`, `qr_token_expires_at` (plus `ticket_code`, `guest_claim_token`).
- `TicketJpaController.getQrDetails(...)` → `ensureFreshQrToken(...)`: if the stored token is missing, expired, or has **≤ 3 s** of life left, it atomically regenerates it and rewrites the row; the API response includes `expiresInSeconds`.
- `SystemConfig.QR_TOKEN_TTL_SECONDS` (seeded `60`) drives the TTL.
- Frontend QR pages (booking-qr, use-booking, dashboard modal, my-bookings modal) count down `expiresInSeconds` and auto-refetch just before it reaches 0.
- At the gate, scan validation compares the presented token to `Ticket.qr_token` (`TOKEN_MISMATCH`). A commented-out block used to also reject expired tokens (`QR_EXPIRED`) — it is **disabled**, so today's QR already stays valid for the entire stay.

### 1.1 Design decision — the static QR

- New deterministic token derivation (stateless, no DB write):
  `token = base64url( HMAC-SHA256( QR_TOKEN_SECRET, ticket_code ) )` — 43 chars, satisfies `QRUtils.parse`'s minimum token length of 24.
  If no secret is configured, fall back to `base64url( SHA-256( ticket_code ) )`.
- `qr_code = buildQrText(ticketId, deriveToken(ticketCode))` — computed once at creation and on the fly by readers; never rotated, never expired.
- Scan validation recomputes `expectedToken = deriveToken(ticket_code)` from the ticket's stored `ticket_code` and compares it to the presented token; `TOKEN_MISMATCH` stays.
- The QR remains valid from creation until the ticket is checked out / its status changes — identical to current gate behavior.

### 1.2 What is NOT removed

- `Ticket.qr_code` (stored static QR text + `UQ_Ticket_QR`).
- `Ticket.ticket_code` (short code — email, display, "Use booking" link).
- `Ticket.guest_claim_token` (email "Use booking" link security).
- QR endpoints: `GET /api/v1/ticket/qr`, `GET /api/v1/ticket/use`, `GET /api/v1/customer/auth/ticket-qr` — still serve the static QR, minus the TTL field.
- QR scanning check-in/check-out flow: `POST /api/v1/scan/qr`, `POST /api/v1/scan/qr/preview`, evidence/face endpoints, `QrScanner.tsx`, staff pages.
- Fixed walk-in QR cards (`QR_card`, `QR_card_session`, `QrCardService`, `QrcardJpaController`, `dto.Qrcard`) — separate physical-card feature; only `QrCardService.fetchTicketToken` must read the derived token instead of `qr_token`.

---

## 2. Database changes

### 2.1 Schema — `database/db/MainParkingDB.sql`

| Object | Change |
|--------|--------|
| `dbo.Ticket` create block (lines ~401–415) | Remove `[qr_token] [varchar](255) NULL` and `[qr_token_expires_at] [datetime] NULL`. Keep `qr_code`, `ticket_code`, `guest_claim_token`. |

### 2.2 Seed data — `database/db/MainParkingDB_SeedData.sql`

| Line | Change |
|------|--------|
| ~157 | Remove `INSERT INTO dbo.SystemConfig ... ('QR_TOKEN_TTL_SECONDS', '60');` |
| QR_card seed (~119) | **Keep** (fixed-card feature, out of scope). |

### 2.3 New migration — `database/outdated/2026-08-23_remove_rotating_qr.sql`

Idempotent drop, mirroring the existing `2026-08-19_remove_*` pattern:

```sql
-- 2026-08-23: Remove rotating QR token (static QR derived from ticket_code)

-- 1. Drop the config that drove token rotation
IF EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key = 'QR_TOKEN_TTL_SECONDS')
    DELETE FROM dbo.SystemConfig WHERE config_key = 'QR_TOKEN_TTL_SECONDS';
GO

-- 2. Drop the rotating-token columns (validation is now derived from ticket_code)
IF COL_LENGTH('dbo.Ticket', 'qr_token') IS NOT NULL
    ALTER TABLE dbo.Ticket DROP COLUMN qr_token;
GO
IF COL_LENGTH('dbo.Ticket', 'qr_token_expires_at') IS NOT NULL
    ALTER TABLE dbo.Ticket DROP COLUMN qr_token_expires_at;
GO
```

### 2.4 Outdated migrations (leave as archive)

- `database/outdated/2026-08-13_booking_remake.sql` — added `qr_token_expires_at` + `QR_TOKEN_TTL_SECONDS`; archive only.
- `database/outdated/2026-08-07_fixed_walkin_qr_cards.sql` — archive only (fixed cards kept).

### 2.5 Data backfill (existing tickets)

Scan validation is computed from `ticket_code`, so **no SQL backfill is required for correctness**. For consistency of what staff/customers see, optionally run a **one-time Java backfill** that rewrites `qr_code = buildQrText(ticket_id, deriveToken(ticket_code))` for rows with a non-null `ticket_code` (a small admin action/startup routine, or rely on `getQrDetails` returning the computed QR). Old printed QRs (random token) stop validating after deploy — acceptable, they are pre-change artifacts.

---

## 3. Backend (Java) changes

### 3.1 `src/java/utils/QRUtils.java`

- Add `public static String deriveToken(String ticketCode)`:
  - `HMAC-SHA256(secret, ticketCode)` → `Base64.getUrlEncoder().withoutPadding()` (43 chars). Secret from `SystemConfig.QR_TOKEN_SECRET`; if unset/blank, fall back to `SHA-256(ticketCode)`.
  - Return `""` for null/blank input (callers treat as invalid).
- Keep `buildQrText`, `parse`, `parseWalkInCard`, `generateTicketCode`, `buildWalkInCardText`.
- Keep `generateToken()` — still used for `guest_claim_token` and fixed QR cards.

### 3.2 `src/java/dto/Ticket.java`

- Remove `qrToken` field, `@Column(name="qr_token")`, getter/setter.
- Remove `qrTokenExpiresAt` field, `@Column(name="qr_token_expires_at")`, getter/setter.
- Remove `@NamedQuery Ticket.findByQrToken`.
- Keep `qrCode`, `ticketCode`, `guestClaimToken`.

### 3.3 `src/java/dao/TicketJpaController.java`

- Delete `ensureFreshQrToken(EntityManager, int)` and `readQrTokenTtlSeconds()`.
- `getQrDetails(int)`:
  - Replace the `ensureFreshQrToken` call with reading the row (incl. `ticket_code`); set `qrText = buildQrText(ticketId, QRUtils.deriveToken(ticketCode))` (or stored `qr_code`).
  - Remove the `qrTokenExpiresAt` / `expiresInSeconds` assignments.
- `TicketQrDetails`: remove `qrTokenExpiresAt` + `expiresInSeconds` fields and getters.
- `processQrScanInternal(...)`:
  - Remove `t.qr_token` and `t.qr_token_expires_at` from the big SELECT (~lines 725, 738).
  - Token check (~line 818): replace `storedToken.equals(token)` with `QRUtils.deriveToken(ticket_code).equals(token)`; keep `TOKEN_MISMATCH`.
  - Delete the commented-out `QR_EXPIRED` block entirely.
- `createBookingTicket(...)`:
  - Generate `ticketCode` + `claimToken` first; `token = QRUtils.deriveToken(ticketCode)`.
  - UPDATE: drop `qr_token` / `qr_token_expires_at` → `SET qr_code = ?, ticket_code = ?, guest_claim_token = ?`.
- Keep `tokenFromQrText(...)` (used by preview-style fallbacks).

### 3.4 `src/java/constants/SQLCommands.java`

- `PAYMENT_INSERT_TICKET_NATIVE` (~777): `INSERT ... (booking_id, license_plate_snapshot, qr_code, qr_token, ...)` → drop `qr_token`; single QR param.
- `PAYMENT_INSERT_MONTHLY_PASS_TICKET_NATIVE` (~789): same.
- `PAYMENT_UPDATE_TICKET_QR_NATIVE` (~804): `SET qr_code = ?, qr_token = ?` → `SET qr_code = ?`.
- Renumber the affected `setParameter` calls in `TicketJpaController` (params 3/4 were `token, token` → one param).

### 3.5 `src/java/controller/TicketQRController.java` and `TicketUseController.java`

- Remove `"expiresInSeconds": ...` from both JSON responses (`TicketUseController.writeTicketDetails` is shared by the guest + account paths).

### 3.6 `src/java/dao/WalkInJpaController.java`

- `createAndCheckIn(...)`: generate `ticketCode` + `claimToken` **before** the INSERT; `token = QRUtils.deriveToken(ticketCode)`; remove the `qr_token` column + param from the Ticket INSERT (~240, 246); write `qr_code` with the derived text (~255).
- `loadResult(...)` (~436): `t.qr_code` stays; `qc.qr_token` (fixed-card token) stays — no change to this SELECT.

### 3.7 `src/java/service/QrCardService.java`

- `fetchTicketToken(int ticketId)` (~117): read `ticket_code` instead of `qr_token` and return `QRUtils.deriveToken(ticket_code)` — keeps fixed walk-in cards scannable under the static scheme.

### 3.8 `src/java/service/QrPreviewService.java`

- `loadPreview(...)` (~51): drop `qr_token` from the SELECT; add `ticket_code`; compute `expectedToken = QRUtils.deriveToken(ticket_code)`; set `validToken = expectedToken.equals(presentedToken)`. Keep the `tokenFromQrText(qr_code)` fallback optional for transition.

### 3.9 `src/java/utils/GmailNotifier.java`

- `sendBookingConfirmation(...)`: update copy —
  - Remove "or use the link if you need a dynamic code", "This link opens a QR code that refreshes automatically... short-lived and cannot be reused from an old screenshot".
  - Replace with static wording: "This QR is valid for your entire stay — do not share this email."
  - Keep the QR PNG embed, the "Use booking" link, and the ticket code row.

### 3.10 Tests

| File | Change |
|------|--------|
| `src/java/test/QrPreviewServiceTest.java` (~112) | Stop reading `qr_token`; assert derived-token preview (`validToken`). |
| `src/java/test/QrCardServiceTest.java` (~139) | Keep fixed-card `qr_token` assertions OR adapt if `fetchTicketToken` behavior is asserted. |

---

## 4. Frontend (React) changes

### 4.1 Remove countdown + auto-refresh

| File | Change |
|------|--------|
| `pages/customer/BookingQrPage.tsx` | Remove `secondsLeft` state (~64), the countdown effect (~126–146), the `QR refreshes in {secondsLeft}s` badge (~260–265), and the "short-lived and refreshes automatically" alert (~285) → static message ("Show this QR for check-in and check-out. It is valid for your whole stay."). |
| `pages/customer/UseBookingPage.tsx` | Same: `secondsLeft` state, countdown effect (~96–116), badge (~168–174), alert copy (~198). |
| `pages/customer/CustomerDashboardPage.tsx` | Remove `useQrSecondsLeft` state (~341), countdown effect (~389–405), and modal countdown text (~2231–2234). Keep a single `loadUseQr` fetch. |
| `pages/customer/MyBookingsPassesPage.tsx` | Same: `useQrSecondsLeft` (~134), countdown effect (~347–362), modal text (~599–602). |

### 4.2 Types

- `types/booking.ts` (~72): remove `expiresInSeconds?: number`.

### 4.3 Scanner error copy

- `components/QrScanner.tsx` (~90): remove `QR_EXPIRED` from `SCAN_ERROR_MESSAGES` (and any `friendlyError` branch for it). Keep `TOKEN_MISMATCH`.

### 4.4 Verify (no change expected)

- `hooks/useBookingFlow.ts` — `qrTicket` is already `{ ticketId, qrText, slot }`; no `expiresInSeconds`; the redirect to `/customer/booking-qr` still works.
- `pages/staff/WalkInPage.tsx`, `pages/staff/StaffBookingPage.tsx` — already render the static QR once; no countdown to remove.
- `components/booking/ResultOverlay.tsx` — currently draws a placeholder canvas, not a real QR (optional follow-up to render the actual `qrText`).

---

## 5. Documentation & reference artifacts

| File | Change |
|------|--------|
| `docs/Dui/Implementation/Booking-Implementation.md` | Rewrite QR sections: drop `qr_token_expires_at` / `QR_TOKEN_TTL_SECONDS` rows (~18, 22), `ensureFreshQrToken` / rotation wording (~36–38, 87–91), frontend countdown wording (~52–54, 101–120), test steps (~145–176). |
| `docs/Dui/Implementation/Checkin-Checkout-Implementation.md` | Remove the `QR_EXPIRED` row (~195); `TOKEN_MISMATCH` now derived-from-ticket-code (~194); update the "rotating QR" note (~313). |
| `docs/Dui/Plans/Booking.md` | Historical plan that introduced the rotating token — add a "Superseded" banner noting the rotation/expiry items (7, 8, §2.3) are reversed by this plan. |
| `docs/Dui/Plans/Checkin-Checkout.md` | Update the QR token TTL / rotation rows (~117, 267, 289–290), `QR_EXPIRED` (~373), and the regression list (~491). |
| `docs/Dui/Plans/booking-availability-sessions-implementation.md` | Note `qr_token` is removed (~105). |
| `docs/SmartParking.postman_collection.json` | `ticket/qr` (~1050) and `scan/qr` (~1077) request notes: response no longer has `expiresInSeconds`; QR is static. |
| `docs/SmartParking-Frontend-Reference.html` | `BookingQrPage` rows (~542, 892): no countdown. |
| `docs/API-to-Page-Mapping.md`, `docs/RoleGuardRemake.md` | Verify no `expiresInSeconds` / TTL mention; endpoints otherwise unchanged. |

---

## 6. Suggested execution order

```mermaid
flowchart TD
    A[1. Backend: QRUtils.deriveToken + DAO/DTO/SQL] --> B[2. Controllers + services + email]
    B --> C[3. Frontend: remove countdowns + type]
    C --> D[4. Database: schema + seed + migration]
    D --> E[5. Tests]
    E --> F[6. Docs & reference files]
    F --> G[7. Verify: grep + build + manual scan]
```

1. **Backend** — add `QRUtils.deriveToken`; then `TicketJpaController`, `dto/Ticket`, `SQLCommands`, `WalkInJpaController`, `QrCardService`, `QrPreviewService`, `TicketQRController` / `TicketUseController`, `GmailNotifier`.
2. **Frontend** — remove countdowns / auto-refresh in the 4 customer pages; remove `expiresInSeconds` from the type; drop `QR_EXPIRED` copy.
3. **Database** — edit schema + seed; add `2026-08-23_remove_rotating_qr.sql`.
4. **Tests + docs** — update tests and all doc / reference files.

---

## 7. Verification checklist

- [x] `grep` for ticket-related `qr_token`, `qr_token_expires_at`, `QR_TOKEN_TTL_SECONDS`, `expiresInSeconds`, `ensureFreshQrToken`, `QR_EXPIRED` returns **0** in `src/java`, `SmartParking/src`, and `database/db` (the fixed `QR_card` feature and the new `QR_TOKEN_SECRET` config key remain by design).
- [x] Backend compiles: `ant -f build.xml dist` succeeds.
- [ ] JPA boots with `dto.Ticket` no longer mapping `qr_token` / `qr_token_expires_at`.
- [ ] Migration runs idempotently; `Ticket` has no `qr_token` / `qr_token_expires_at` columns.
- [x] Frontend type-checks/builds: `npm run build` in `SmartParking/`.
- [ ] Create a booking → QR renders once, no countdown badge, alert says "valid for your whole stay".
- [ ] `GET /api/v1/ticket/qr` returns `qrText` with **no** `expiresInSeconds`.
- [ ] Scan a fresh QR at the gate: check-in then check-out succeed (`TOKEN_MISMATCH` still blocks a wrong token).
- [ ] Guest email: QR PNG + "Use booking" link open the static-QR page with no countdown.
- [ ] Staff walk-in: QR created and emailed; gate scan works.
- [ ] Fixed QR card scan still resolves (if kept).

---

## 8. Risks / notes

- **Security trade-off (accepted):** a static QR derived from `ticket_code` is reusable for the whole stay if screenshotted. This is **not a regression** — the `QR_EXPIRED` gate check is already disabled, so today's QR is already valid for the whole stay. The static scheme removes the rotation machinery while keeping `TOKEN_MISMATCH` and the existing plate / slot / face cross-checks.
- **Token derivation secret:** HMAC with a `SystemConfig.QR_TOKEN_SECRET` is recommended; the SHA-256 fallback (no secret) is acceptable if secret management is not desired. Changing the secret later would invalidate all existing QRs (rotate + re-email).
- **Existing tickets:** tokens are recomputed from `ticket_code`, so no SQL data migration is required for scan correctness. Old printed QRs (random token) stop validating after deploy; re-pull from the app/email. Optional Java backfill refreshes stored `qr_code`.
- **`guest_claim_token` and `ticket_code` are intentionally kept** — they secure the email "Use booking" link and are not the rotating QR token.
- **Fixed walk-in QR cards (`QR_card`) are out of scope** but must not break: `QrCardService.fetchTicketToken` is adapted to return the derived token.
- Watch for unused imports/state after frontend edits (`secondsLeft`, `useQrSecondsLeft`) — remove them to keep `tsc` clean.

---

## 9. Implementation phase

Trackable, task-level breakdown. **Nothing is applied yet** — every task below is to be implemented. Phases are ordered so each is independently buildable/verifiable.

### Phase A — Database

- [x] `database/db/MainParkingDB.sql` — remove `[qr_token]` and `[qr_token_expires_at]` from `dbo.Ticket`; keep `qr_code`, `ticket_code`, `guest_claim_token`, `UQ_Ticket_QR`, `UQ_Ticket_Code`.
- [x] `database/db/MainParkingDB_SeedData.sql` — remove the `QR_TOKEN_TTL_SECONDS` SystemConfig seed.
- [x] `database/outdated/2026-08-23_remove_rotating_qr.sql` — create a new idempotent migration (drops both columns + config row), in addition to the two schema/seed file edits above.

### Phase B — Backend (Java)

1. [x] `src/java/utils/QRUtils.java` — add `deriveToken(String ticketCode)`: HMAC-SHA256 with `SystemConfig.QR_TOKEN_SECRET`, base64url (43 chars); `SHA-256(ticketCode)` fallback when no secret; return `""` for blank input. Keep `buildQrText`/`parse`/`generateTicketCode`/`generateToken` (still used for claim tokens).
2. [x] `src/java/dto/Ticket.java` — remove `qrToken` + `qrTokenExpiresAt` fields, `@Column` mappings, getters/setters, and the `Ticket.findByQrToken` `@NamedQuery`.
3. [x] `src/java/dao/TicketJpaController.java`:
   - Delete `ensureFreshQrToken(...)` and `readQrTokenTtlSeconds()`.
   - `getQrDetails(int)`: read the row (incl. `ticket_code`), set `qrText = buildQrText(ticketId, QRUtils.deriveToken(ticketCode))`; drop `qrTokenExpiresAt` / `expiresInSeconds` from `TicketQrDetails` (fields + getters).
   - `processQrScanInternal(...)`: remove `t.qr_token` + `t.qr_token_expires_at` from the SELECT; token check → `QRUtils.deriveToken(ticket_code).equals(token)`; delete the commented-out `QR_EXPIRED` block.
   - `createBookingTicket(...)`: generate `ticketCode` + `claimToken` first; `UPDATE dbo.Ticket SET qr_code = ?, ticket_code = ?, guest_claim_token = ?` (no `qr_token`/`qr_token_expires_at`); renumber params.
4. [x] `src/java/constants/SQLCommands.java` — `PAYMENT_INSERT_TICKET_NATIVE`, `PAYMENT_INSERT_MONTHLY_PASS_TICKET_NATIVE`: drop `qr_token` column + param; `PAYMENT_UPDATE_TICKET_QR_NATIVE`: `SET qr_code = ?` only.
5. [x] `src/java/controller/TicketQRController.java` + `src/java/controller/TicketUseController.java` — remove `"expiresInSeconds"` from JSON responses.
6. [x] `src/java/dao/WalkInJpaController.java` — `createAndCheckIn(...)`: generate `ticket_code` + `claim_token` before the INSERT; `qr_code = buildQrText(ticket_id, deriveToken(ticket_code))`; remove the `qr_token` column + param from the Ticket INSERT.
7. [x] `src/java/service/QrCardService.java` — `fetchTicketToken(int)`: `SELECT ticket_code` → return `QRUtils.deriveToken(ticket_code)` (keeps fixed walk-in cards scannable).
8. [x] `src/java/service/QrPreviewService.java` — `loadPreview(...)`: drop `qr_token` from SELECT, add `ticket_code`; `validToken = deriveToken(ticket_code).equals(presented)`.
9. [x] `src/java/utils/GmailNotifier.java` — `sendBookingConfirmation(...)`: remove "dynamic code" / "refreshes automatically" / "short-lived ... screenshot" copy; use static wording ("valid for your entire stay — do not share this email").

### Phase C — Frontend (React)

1. [x] `SmartParking/src/pages/customer/BookingQrPage.tsx` — remove `secondsLeft` state, countdown effect, `QR refreshes in {secondsLeft}s` badge, and the "short-lived and refreshes automatically" alert (→ static message).
2. [x] `SmartParking/src/pages/customer/UseBookingPage.tsx` — same removals.
3. [x] `SmartParking/src/pages/customer/CustomerDashboardPage.tsx` — remove `useQrSecondsLeft`, countdown effect, modal countdown text; keep a single `loadUseQr` fetch.
4. [x] `SmartParking/src/pages/customer/MyBookingsPassesPage.tsx` — same removals.
5. [x] `SmartParking/src/types/booking.ts` — remove `expiresInSeconds?: number`.
6. [x] `SmartParking/src/components/QrScanner.tsx` — remove `QR_EXPIRED` from `SCAN_ERROR_MESSAGES` (and any `friendlyError` branch).

### Phase D — Tests & docs

1. [x] `src/java/test/QrPreviewServiceTest.java` — stop reading `qr_token`; assert derived-token preview (`validToken`).
2. [x] `src/java/test/QrCardServiceTest.java` — kept fixed-card `QR_card.qr_token` assertions (fixed-card feature is out of scope).
3. [x] Apply all documentation edits listed in **§5**.

### Phase E — Verify

1. [x] Run the **§7** verification checklist — grep zero-results and both builds pass; JPA boot, migration run, and manual gate scan require a running database and remain for manual QA.
