# Plan: Remove Customer Phone Number

> Status: Plan (not yet implemented)
> Date: 2026-08-19
> Scope: Remove the customer phone number everywhere in the system, while keeping the **staff** phone number and the hard-coded support hotline.

---

## 1. Goal and Scope

Customers no longer need a phone number. Only **staff** keep a phone number.

### Remove (customer phone)

- `Customer.phone` (account contact)
- `Booking.customer_phone` (per-booking contact)
- `Feedback.phone` (feedback submitter)
- `Refund_exception.customer_phone`
- `Damage_incident.customer_phone`
- All frontend/backend inputs, JSON payloads, search/filter logic, and UI that expose customer phone.

### Keep (NOT part of this change)

- `Staff.phone` (staff account + staff login by phone/email/name).
- `SUPPORT_PHONE` / support hotline `0813583888` (`BlacklistCheckController`, `utils/contactInfo.ts`, `utils/blacklistCheck.ts`, `BlacklistDetailsModal.tsx`, `HomePage.tsx`, support-phone sections of `CustomerDashboardPage.tsx`).
- Staff profile/staff-management phone UI (`ProfileController`, `StaffManagementController`, `StaffJpaController`, `ProfilePage.tsx`, `StaffManagementPage.tsx`, `LoginPage.tsx`).

---

## 2. Database

### 2.1 Schema — `database/db/MainParkingDB.sql`

| Table | Column / object to drop | Location (approx.) |
|---|---|---|
| `Customer` | `[phone] [varchar](15) NULL` | table create block |
| `Customer` | filtered unique index `UQ_Customer_Phone_NotNull` | right after table create |
| `Customer` | index `IX_Customer_phone` | index section (~line 920) |
| `Booking` | `[customer_phone] [varchar](15) NULL` | booking create block |
| `Feedback` | `[phone] [varchar](15) NULL` | feedback create block |
| `Refund_exception` | `[customer_phone] [varchar](15) NULL` | refund create block |
| `Damage_incident` | `[customer_phone] [varchar](20) NULL` | damage create block |

`Staff.phone` stays.

### 2.2 Seed data — `database/db/MainParkingDB_SeedData.sql`

- Booking inserts (block ~line 644): remove `customer_phone` from the column list and every row value.
- Customer inserts (block ~line 748): remove `phone` from the column list and every row value.
- Feedback inserts (block ~line 843): remove `phone` from the column list and row values.
- Refund exception insert (block ~line 896): remove `customer_phone` from the column list and row values.
- Customer-account alignment (block ~line 1100):
  - `UPDATE b ... JOIN dbo.Customer c ON b.customer_phone = c.phone OR b.customer_email = c.email` → match by **email only** (`b.customer_email = c.email`).
  - `UPDATE f ... JOIN dbo.Customer c ON f.phone = c.phone OR f.email = c.email` → match by **email only** (`f.email = c.email`).
- Analytics monthly seed (block ~line 1380): remove `customer_phone` from the column list and `'0900000000'` value.

### 2.3 Migration script

Create a new dated migration under `database/`, e.g.
`database/2026-08-19_remove_customer_phone.sql`, following the existing naming convention:

```sql
-- Guarded drops using IF EXISTS, e.g.
IF EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Customer') AND name = 'phone')
    ALTER TABLE dbo.Customer DROP COLUMN phone;
IF EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'UQ_Customer_Phone_NotNull' AND object_id = OBJECT_ID('dbo.Customer'))
    DROP INDEX UQ_Customer_Phone_NotNull ON dbo.Customer;
-- repeat for IX_Customer_phone, Booking.customer_phone, Feedback.phone,
-- Refund_exception.customer_phone, Damage_incident.customer_phone
```

**Order matters:** drop indexes before dropping columns; drop referencing native-SQL code (backend) in the same release so no query still selects the dropped columns. Because `Booking.customer_phone` / `Feedback.phone` are NULLable and bookings/feedback are already linked via `customer_id`/`customer_email`, no data backfill is required — but verify the alignment UPDATE (email matching) runs cleanly first.

---

## 3. Backend (`src/java`)

### 3.1 DTO entities

- `dto/Customer.java` — remove `phone` field, `@Column(name="phone")`, getter/setter, and the `Customer.findByPhone` `@NamedQuery`.
- `dto/Booking.java` — remove `customerPhone` field, `@Column(name="customer_phone")`, getter/setter.
- `dto/Feedback.java` — remove `phone` field + getter/setter.
- `dto/Damageincident.java` — remove `customerPhone` field + getter/setter.
- `dto/Refundexception.java` — remove `customerPhone` field + getter/setter and `Refundexception.findByCustomerPhone` `@NamedQuery`.
- `dto/Staff.java` — **keep** `phone`.

### 3.2 DAOs

- `dao/CustomerJpaController.java`
  - Delete `findByPhone(...)`.
  - `findLoginCandidates(...)`: change to `LOWER(c.email) = LOWER(:input)` only (drop `OR c.phone = :input`).
  - Update method/param doc comments that mention phone.
- `dao/BookingJpaController.java`
  - No-show count SQL (~436): remove `OR customer_phone = ?` and param 2.
  - Active-booking count SQL (~464): remove `OR customer_phone = ?` and param 2.
  - Native booking INSERT (~537): remove `customer_phone` column and its parameter; renumber params.
  - `findBookingsForCustomerAccount(Integer, String, String)` (~728): remove `phone` param and the `b.customer_phone = ?3` condition.
  - Refund-exception creation (~1295): remove `exception.setCustomerPhone(booking.getCustomerPhone())`.
  - Reschedule copy (~1643): remove `neu.setCustomerPhone(old.getCustomerPhone())`.
- `dao/WalkInJpaController.java`
  - `createAndCheckIn(...)`: remove `phone` param and `normalizedPhone`.
  - Idempotency SELECT and replay comparison: drop `customer_phone` column / phone equality check.
  - Booking INSERT: remove `customer_phone` column and param.
  - `findOrCreateCustomer(...)`: remove phone; match customer by **email**; INSERT without `phone` column.
  - `loadResult(...)`: remove `b.customer_phone` from SELECT and from `WalkInResult`.
- `dao/RefundexceptionJpaController.java`
  - Owner-match logic (~482): match Customer by **email** instead of `c.phone = :phone` (or drop that fallback if `customer_id` is already resolved).
  - Search filter (~587): remove `contains(item.getCustomerPhone(), q)`.
  - Populate-from-booking (~643): remove `setCustomerPhone`.
  - Native query param (~693): remove `item.getCustomerPhone()` param.
  - Exception creation (~877): remove `setCustomerPhone`.
- `dao/ParkingslotJpaController.java`
  - `findLiveSlotSession` (~230): remove `COALESCE(b.customer_phone, c.phone_number, '') AS customer_phone` from SELECT and remove `customerPhone` from the returned map.
- `dao/TicketJpaController.java`
  - Remove `b.customer_phone` from ledger/detail native SELECTs (~691, ~998) and the inner row `customerPhone` field/getter (~1239, ~733, ~947).
- `dao/StaffJpaController.java` — **keep** (staff phone).

### 3.3 Controllers

- `controller/CustomerAuthAPIController.java`
  - Login (~337): remove `phone` fallback; identifier is **email only**.
  - Register (~377): remove `phone` extraction, `findByPhone` duplicate check, and `cust.setPhone(...)`.
  - Password reset (~498): remove `findByPhone` fallback (email only).
  - Google JIT (~455): remove `cust.setPhone(null)`.
  - Update profile (~620): remove phone extraction/validation and `setPhone` branches.
  - `customerToJson(...)` (~783): remove the `"phone"` field.
  - Booking lookup (~154): update `findBookingsForCustomerAccount` call (drop phone arg).
- `controller/CustomerManagementController.java` — remove `"phone"` from customer JSON (2 spots, ~134 and ~168).
- `controller/VehicleManagementController.java` — remove owner `"phone"` from JSON (~85).
- `controller/VehicleTrackingController.java` — remove `"customer_phone"` from JSON (~80).
- `controller/booking/BookingBaseServlet.java`
  - Remove `"customerPhone"` from booking JSON (~125, ~152).
  - Remove `normalizePhone(...)` and the phone match in account-contact check (~305–317).
- `controller/booking/BookingTrackController.java`
  - Update `findBookingsForCustomerAccount(...)` call (~92).
  - Cancellation verification (~219): remove `bookingPhoneDigits` / `phoneMatch`.
- `controller/StaffBookingController.java` — remove `customerPhone` param, required-field check, and `booking.setCustomerPhone(...)` (~98–176).
- `controller/WalkInController.java` — remove `phone` param (~150) and `"customerPhone"` from response JSON (~213).
- `controller/issue/DamageIncidentController.java` — remove `setCustomerPhone(...)` (~234) and `"customerPhone"` from JSON (~322).
- `controller/issue/StaffIssueEscalateController.java` — remove `incident.setCustomerPhone(customer.getPhone())` (~110).
- `controller/monthlypass/MonthlyPassSupport.java` — remove `"customerPhone"` from JSON (~269).
- `controller/monthlypass/MonthlyPassStaffIssueController.java` — remove `findByPhone` fallback (~55); identifier is email only.
- `controller/payment/PaymentCreateController.java`
  - Remove `customerPhone` param/validation (~45, ~77).
  - Monthly-pass account match (~139): drop `samePhone` comparison.
  - Remove `booking.setCustomerPhone(...)` (~181).
  - Account linking (~192): drop `samePhone(account.getPhone(), customerPhone)` condition.
- `controller/payment/PaymentSupport.java`
  - Remove `customerPhone` read (~93) from rate-limit keying (key by IP + email).
  - Remove `samePhone(...)` helper.
- `controller/RefundExceptionController.java` — remove `"customer_phone"` from JSON (~315).
- `controller/scan/QRScanController.java` — remove `"customerPhone"` from JSON (~111, ~133).
- `controller/scan/QRScanPreviewController.java` — remove `"customerPhone"` from JSON (~120).
- **Keep:** `controller/ProfileController.java`, `controller/StaffManagementController.java`, `controller/LoginAPIController.java` (all staff phone).

### 3.4 Services & utilities

- `service/QrPreviewService.java` — remove `customerPhone` field and assignment (~34, ~81).
- `service/VehicleService.java` — remove `ex.setCustomerPhone(owner.getPhone())` (~219, ~274).
- `utils/WalkInRequestValidator.java` — remove `PHONE_PATTERN`, phone validation, and `normalizePhone`.
- `utils/InputValidator.java` — remove unused `isValidPhone` (~100–112).
- `utils/RateLimiter.java` — remove the `phone` parameter from `isRateLimited` (and its docs); callers currently pass `null` for phone anyway.
- `utils/AIChatboxContent.java` — update search hint to "email address or license plate" (~40).
- `constants/SQLCommands.java` — `BOOKING_TRACKING`: remove `OR b.customerPhone = :query`; update doc comment (~89–99).

### 3.5 Tests

- `test/WalkInRequestValidatorTest.java` — remove `rejectsInvalidPhone()` and related assertions.
- `test/BookingIntegrityTest.java` — remove phone input / phone-match assertions (~122, ~193).
- `test/VehicleOwnershipTest.java` — remove `setPhone(...)` calls (~80, ~91).
- `test/QrPreviewServiceTest.java` — remove `customerPhone` output assertion (~50).

---

## 4. Frontend (`SmartParking/src`)

### 4.1 Types & hooks

- `types/booking.ts` — remove `"customerPhone"`.
- `types/bookingAdmin.ts` — remove `customerPhone?: string`.
- `types/monthlyPass.ts` — remove `customerPhone?: string`.
- `hooks/useCustomerAuth.ts` — remove `phone?: string`.
- `hooks/useBookingFlow.ts` — remove `customerPhone` state, validation, payload field, and `customer.phone` default/fill (~74–840, ~1152, ~1294, ~1380).
- `hooks/useBookingAdmin.ts` — remove `customerPhone` search filter (~125).
- `hooks/useMonthlyPassAdmin.ts` — remove `customerPhone` filter (~315) and change "customer email/phone" message to "customer email" (~153).

### 4.2 Admin pages

- `pages/admin/CustomerManagementPage.tsx` — remove `phone` type, phone search/placeholder, `tel:` link, selected-customer "Phone Number" row, and booking item `customer_phone` display.
- `pages/admin/AdminVehiclesPage.tsx` — remove owner phone search + display.
- `pages/admin/bookings/BookingRow.tsx` — remove `customerPhone` display.
- `pages/admin/CustomerFeedbackPage.tsx` — remove `phone` type/display.
- `pages/admin/facility/SlotManagementTab.tsx` — remove all `customerPhone` displays (4 spots).
- `pages/admin/monthly-passes/IssuePassModal.tsx` — "Customer Email or Phone Number" → email only; remove phone from search placeholder.
- `pages/admin/monthly-passes/PassesTable.tsx` — remove `customerPhone` display.
- `pages/admin/RefundExceptionsPage.tsx` — remove the `['Phone', detail.customer_phone]` detail row.
- `pages/admin/VehicleTrackingPage.tsx` — remove `customer_phone` type, filter, and display.

### 4.3 Customer pages

- `pages/customer/CustomerRegisterPage.tsx` — remove phone state, validation, input field, and `phone` payload.
- `pages/customer/CustomerLoginPage.tsx` — change to email-only login (labels, placeholders, validation messages).
- `pages/customer/CustomerDashboardPage.tsx`
  - Remove profile phone: `phone` type field, `validatePhone`, profile form field/errors, and the phone display in the header (~1013).
  - **Keep** all `supportPhone` / `SUPPORT_PHONE` usage.
- `pages/customer/TrackPage.tsx` — remove phone from query default/placeholder/help text; email + license plate only.
- `pages/customer/CancelBookingPage.tsx` — remove phone from verification ("email or license plate").
- `pages/customer/FeedbackPage.tsx` — remove `customer.phone` display.

### 4.4 Staff pages

- `pages/staff/StaffBookingPage.tsx` — remove required phone field, 10-digit validation, payload, and "Phone / Email" summary.
- `pages/staff/WalkInPage.tsx` — remove optional phone field, payload, and result `customerPhone` display.
- `pages/staff/DamageIncidentsTab.tsx` — remove "Customer phone" create field and `customerPhone` display.

### 4.5 Keep / minor copy updates

- **Keep:** `pages/admin/ProfilePage.tsx`, `pages/admin/StaffManagementPage.tsx`, `pages/auth/LoginPage.tsx` (staff), `utils/contactInfo.ts`, `utils/blacklistCheck.ts`, `components/BlacklistDetailsModal.tsx`, `pages/public/HomePage.tsx` (support hotline).
- `pages/public/PrivacyPolicyPage.tsx` (~62): remove "phone number" from the list of collected contact/account details.

---

## 5. Implementation Order

1. **DB first** — add `database/2026-08-19_remove_customer_phone.sql`; update `MainParkingDB.sql` and `MainParkingDB_SeedData.sql` to match (fresh installs stay consistent with migrations).
2. **Backend** — DTOs → DAOs → Services → Controllers → Utils → Tests.
3. **Frontend** — types → hooks → pages (admin → customer → staff).
4. **Copy/docs** — privacy policy, AI chatbot search hint, any README/API docs referencing customer phone.
5. **Final sweep** — grep the whole repo for the patterns below and confirm the only remaining hits are staff/support related.

### Final verification grep

```text
customerPhone
customer_phone
findByPhone
samePhone
c.phone
setPhone
getPhone
```

Expected allowed leftovers: `Staff.phone` / `StaffJpaController` / `StaffManagementController` / `ProfileController` / `StaffManagementPage` / `ProfilePage` / `LoginPage` (staff) and `SUPPORT_PHONE` / `supportPhone` / `BlacklistDetailsModal`.

---

## 6. Risks & Notes

- **Booking tracking / cancellation** currently accepts phone as an identifier; after removal it must rely on email + license plate (email-verified OTP path already exists).
- **Walk-in customer matching** currently uses phone as the primary key to find/create a `Customer`; switch to **email** (falls back to `customer_id` / no-account when email is empty).
- **Monthly-pass / payment account matching** currently verifies email **and** phone; switch to email (+ authenticated `customer_id`) only.
- **Legacy data** with only a phone (no email) may lose a linkage path — verify seed alignment updates run before dropping columns.
- `ParkingslotJpaController.findLiveSlotSession` already references a non-existent `c.phone_number`; while editing, remove the `customer_phone` projection entirely rather than fixing that stale reference.
