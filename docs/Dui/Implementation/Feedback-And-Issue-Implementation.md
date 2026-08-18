# Feedback & Report Issue — Implementation Record

> **Date:** 2026-08-13
> **Status:** Implemented
> **Source plan:** `docs/Dui/Plans/Feedback-And-Issue.md`

This document records exactly what was implemented for the "Feedback vs Report Issue" split, what was changed, how each piece works, and how to test the feature end-to-end as a customer and as staff/attendant/manager.

---

## 1. Summary of what was implemented

The plan split the old single "feedback + issue" flow into two domains:

| Domain | Table | Entry point (customer) | Back office (staff) |
|---|---|---|---|
| **Feedback** (compliments / suggestions / facility / staff conduct) | existing `Feedback` | `/customer/feedback` | `/admin/customer-feedback` (now also staff) |
| **Report Issue** (operational incidents anchored to a booking/pass) | **new** `Customer_issue` | `/customer/issues` | `/staff/issues` |

Implemented deliverables:

1. **Database** — new `Customer_issue` table (migration + folded into `MainParkingDB.sql`).
2. **Backend** — `Customerissue` entity, `CustomerIssueJpaController` DAO, and the customer + staff endpoints split into eight focused `controller.issue` servlets (plus a `CustomerIssueSupport` helper), registered in `JpaFactory` + both `persistence.xml` files.
3. **Backend refactor** — `FeedbackAPIController` moved to `controller.feedback`, `DamageIncidentController` moved to `controller.issue`, and the ~1,300-line `BookingAPIController` split into `controller.booking.*` (5 focused servlets + shared base).
4. **Role changes** — feedback staff gate opened to `manager`+`staff`; manual ops (check-in/check-out/relocate) opened to `attendant`; relocation auto-suggest endpoint added.
5. **Frontend** — feedback-only type list on `/customer/feedback`; new customer page `/customer/issues` (`ReportIssuePage.tsx`); new staff queue `/staff/issues` (`CustomerIssuesPage.tsx`); dashboard "Report an Issue" quick action; Feedback footer links; routes + nav + page titles.

---

## 2. Database changes

### 2.1 New file — `database/db/2026-08-13_customer_issue.sql`

Idempotent migration that creates `dbo.Customer_issue` only if it does not exist. Columns:

| Column | Type | Notes |
|---|---|---|
| `customer_issue_id` | int IDENTITY PK | |
| `customer_id` | int NOT NULL | FK `Customer` |
| `booking_id` | int NULL | FK `Booking` |
| `pass_id` | int NULL | FK `Monthly_pass` |
| `ticket_id` | int NULL | FK `Ticket` (filled when a session is active) |
| `issue_type` | varchar(50) NOT NULL | `forgot_slot`, `lost_ticket`, `vehicle_damage`, `wrong_fee`, `occupied_slot`, `facility_problem`, `other` |
| `description` | nvarchar(1000) NULL | |
| `status` | varchar(30) default `open` | CHECK: `open/in_progress/resolved/rejected/closed/escalated` |
| `priority` | varchar(20) default `medium` | CHECK: `low/medium/high/critical` |
| `staff_response` | nvarchar(1000) NULL | customer-visible reply |
| `staff_note` | nvarchar(1000) NULL | internal note |
| `handled_by_staff_id` | int NULL | FK `Staff` |
| `created_at` / `updated_at` | datetime2 NOT NULL | defaults `SYSDATETIME()` |
| `resolved_at` | datetime2 NULL | |

Indexes: `IX_CustomerIssue_status_created`, `IX_CustomerIssue_customer`, `IX_CustomerIssue_booking` (filtered).
Constraints: status/priority CHECKs, and `CK_CustomerIssue_anchor` — **at least one** of `booking_id`/`pass_id` must be present.

### 2.2 Modified — `database/db/MainParkingDB.sql`

Appended section `20b. Customer Issue` before the stored-procedures section with the same DDL, so a fresh database build includes the table.

---

## 3. Backend — new domain files

### 3.1 `src/java/dto/Customerissue.java`

JPA entity mapping `Customer_issue`. Uses `@ManyToOne` relations mirroring the existing `Feedback` entity:

- `customer` (Customer, required), `booking` (Booking, optional), `pass` (MonthlyPass, optional), `ticket` (Ticket, optional), `handledBy` (Staff, optional).

### 3.2 `src/java/dao/CustomerIssueJpaController.java`

Methods:

| Method | Purpose |
|---|---|
| `createIssue(Customerissue)` | sets `created_at`/`updated_at`, defaults status `open` and priority `medium`, persists, returns generated ID |
| `findIssue(Integer)` | load one issue |
| `findAllIssues()` | all issues, newest first (staff queue base list) |
| `findIssuesByCustomerId(Integer)` | one customer's issues, newest first |
| `findLatestTicketByBookingId(Integer)` | latest `Ticket` for a booking (session enrichment) |
| `updateIssue(id, status, staffResponse, staffNote, handledBy)` | applies a workflow transition, sets `resolved_at` when resolved |

### 3.3 Customer-issue controllers — `controller.issue`

The former single `CustomerIssueAPIController` was split for readability into
one self-contained servlet per API action, plus a small stateless helper
(`CustomerIssueSupport`) holding only shared formatting/parsing code. Each
servlet extends the standard `BaseHttpServlet` and declares its own DAO
fields.

| Controller | Method & path | Purpose |
|---|---|---|
| `CustomerIssueListController` | GET `/api/v1/customer/issues` | own issues, newest first, includes `staffResponse` |
| `CustomerIssueCreateController` | POST `/api/v1/customer/issues/create` | body `{ bookingId?, passId?, issueType, description }` → creates issue |
| `CustomerIssueDetailController` | GET `/api/v1/customer/issues/{id}` | one issue (ownership-checked) |
| `StaffIssueQueueController` | GET `/api/v1/staff/issues` | filterable queue `?status=&type=&priority=&q=`; each item embeds a `session` block |
| `StaffIssueUpdateController` | PUT `/api/v1/staff/issues/update/{id}` | `{ status, staffResponse?, staffNote? }` — accepts `open/in_progress/resolved/rejected/closed/escalated` |
| `StaffIssueResolveController` | POST `/api/v1/staff/issues/resolve/{id}` | mark resolved |
| `StaffIssueCloseController` | POST `/api/v1/staff/issues/close/{id}` | close |
| `StaffIssueEscalateController` | POST `/api/v1/staff/issues/escalate/{id}` | creates a `Damage_incident`, sets issue status `escalated` |

Customer controllers (list/create/detail) resolve the customer token from
`Authorization: Bearer` or the `SP_CUST_AUTH` cookie. Staff controllers are
token-validated by `ApiAuthFilter` and enforce roles inside each servlet:
queue/update/resolve/close allow manager, staff, attendant; escalate allows
manager, staff only.

> URL note: the create and staff action paths were made action-first
> (`/create`, `/update/{id}`, `/resolve/{id}`, `/close/{id}`, `/escalate/{id}`)
> so every action maps to exactly one servlet (a container maps one controller
> per URL pattern).

POST create validation:
- Authenticated ACTIVE customer required.
- `issueType` must be one of the 7 allowed values.
- `description` 1–1000 chars.
- At least one of `bookingId`/`passId`.
- Ownership check: booking/pass must belong to the signed-in account.
- Priority auto-computed (keyword escalation, e.g. `fire/emergency/collision` → `critical`; `vehicle_damage` → `critical`; `forgot_slot/lost_ticket/occupied_slot` → `high`; `wrong_fee/facility_problem` → `medium`; else `low`).
- Confirmation email best-effort via `GmailNotifier.sendIssueConfirmation`.
- Audit log `CUSTOMER_ISSUE_CREATED`.

Embedded `session` block (reusing existing lookups):

```json
{
  "bookingId": 88, "ticketId": 45, "licensePlate": "51A-123.45",
  "slotCode": "A-12", "areaCode": "A", "status": "occupied",
  "paymentMethod": "cash", "entryTime": "...", "expectedCheckOutAt": "..."
}
```

Escalation creates a `Damage_incident` with the issue's booking/ticket/plate/customer and the supplied `severity` + `estimatedCost`, then records `CUSTOMER_ISSUE_ESCALATED`. Review of the damage incident stays with the existing manager-only `DamageIncidentController`.

### 3.4 `src/java/utils/GmailNotifier.java` (added methods)

- `sendIssueConfirmation(Customer, issueId, issueType)`
- `sendIssueResponse(Customerissue, status)`

Both are best-effort plain-text emails through the existing `EmailService`.

### 3.5 `src/java/utils/JpaFactory.java`

Added `CustomerIssueJpaController` lazy singleton (`getCustomerIssueController()`) and cleared it in `closeAll()`.

### 3.6 `src/conf/persistence.xml` and `web/WEB-INF/classes/META-INF/persistence.xml`

Added `<class>dto.Customerissue</class>`.

### 3.7 `src/java/filter/ApiAuthFilter.java`

Added `/api/v1/customer/issues` to `isPublicPath(...)` so the customer-side controller performs its own customer-token auth (same pattern as `/api/v1/customer/auth`). Staff `/api/v1/staff/issues/*` remains token-validated by the filter, with role enforcement inside the controller.

### 3.8 Feedback emails & no-respond-back flow

- Guest feedback no longer collects **phone** or **license plate**; the guest POST and PUT paths no longer require a license plate.
- `GmailNotifier.sendFeedbackConfirmation` no longer includes the license-plate or severity lines. The confirmation email now thanks the customer and states that their feedback will help improve services for customers — it no longer promises a response back.
- `GmailNotifier.sendFeedbackResponse` was **removed**; the feedback workflow no longer responds back to the customer by email.
- The staff feedback-update endpoint (`PUT /api/feedback`) was removed entirely — the admin feedback page is read-only, so there is no status update or response email.

---

## 4. Backend — package moves & BookingAPIController split

### 4.1 Package moves

| Old | New |
|---|---|
| `controller/FeedbackAPIController.java` | `controller/feedback/FeedbackAPIController.java` |
| `controller/DamageIncidentController.java` | `controller/issue/DamageIncidentController.java` |

Only the `package` declaration changed. `@WebServlet` URL patterns are unchanged, so no `web.xml` change and no frontend change.

### 4.2 `FeedbackAPIController` gate change (§4.3 of plan)

`requireFeedbackStaff` changed from `requireRole(..., "manager")` to `requireRole(..., "manager", "staff")`. Attendants remain excluded. The frontend route `/admin/customer-feedback` was also widened to `['manager','staff']`.

### 4.3 `BookingAPIController` split (`controller.booking.*`)

The old `/api/v1/bookings/*` servlet was deleted and replaced by:

| Servlet | urlPatterns (exact) | Purpose |
|---|---|---|
| `BookingBaseServlet` | (abstract) | shared DAOs, auth helpers, JSON serializers, parsing |
| `BookingTrackController` | `/track`, `/track/account`, `/track/request-otp`, `/track/verify`, `/customer-cancel` | public/customer tracking + OTP + self-cancel |
| `BookingListController` | `/list` | staff ledger |
| `BookingOpsController` | `/checkin`, `/checkout`, `/relocate`, `/relocate/suggest` | manual ops + new auto-suggest |
| `BookingApprovalController` | `/approve`, `/approve-vehicle-change`, `/approve-vehicle-type-change` | manager approvals |
| `BookingEditController` | `/edit`, `/reschedule`, `/cancel`, `/remove` | edit / reschedule / cancel / remove |

URL contract is identical — the React frontend is untouched. Auth gates:

- `requireManualOps` now allows `manager`, `staff`, **`attendant`** (covers check-in/check-out).
- Relocate moved from manager-only to `requireManualOps` (manager/staff/attendant), per §5.4.
- Approve/edit/reschedule/cancel remain manager-only; `remove` remains `requireAdmin` (manager).

### 4.4 Relocation auto-suggest (`GET /api/v1/bookings/relocate/suggest?bookingId=`)

New endpoint in `BookingOpsController` + `ParkingslotJpaController.findRelocatableSlots(...)`:

1. Loads the booking (must be `occupied`) → current slot → area → floor → vehicle type.
2. Builds the session window from `Ticket.entry_time` → `Ticket.expected_check_out_at` (or `Booking.departure_time`), padded with `BOOKING_TURNAROUND_BUFFER_MINUTES` (default 5).
3. Candidate filter: slot is `empty/available`, active, **same vehicle type** (or matching `slot_type` when `vehicle_type_id` is null), not the vehicle's own slot, and has no overlapping live booking (`active/occupied/pending-approval/needs-review`).
4. **Pass 1** — same floor, ordered by area code then slot code (`sameFloor: true`).
5. **Pass 2** — if empty, fall back to other floors with message *"No available slot on the current floor — suggested move to another floor."*
6. Returns `{ success, suggestions: [{ slotId, slotCode, areaCode, floorId, sameFloor }], message }`.

The existing `BookingJpaController.relocate()` remains the final guard (destination must be `empty`).

### 4.5 `CustomerIssueAPIController` split (`controller.issue`)

For readability, the single issue servlet was split into one controller per
API action (see §3.3). There is no shared servlet base — each controller
extends `BaseHttpServlet`, is self-contained, and only reuses a stateless
`CustomerIssueSupport` helper for repeated formatting/parsing.

Because a servlet container maps one controller per URL pattern, the
previously overlapping paths were made action-first:

| Old | New |
|---|---|
| `POST /api/v1/customer/issues` | `POST /api/v1/customer/issues/create` |
| `PUT  /api/v1/staff/issues/{id}` | `PUT  /api/v1/staff/issues/update/{id}` |
| `POST /api/v1/staff/issues/{id}/resolve` | `POST /api/v1/staff/issues/resolve/{id}` |
| `POST /api/v1/staff/issues/{id}/close` | `POST /api/v1/staff/issues/close/{id}` |
| `POST /api/v1/staff/issues/{id}/escalate` | `POST /api/v1/staff/issues/escalate/{id}` |

The list (`GET /api/v1/customer/issues`), detail (`GET /api/v1/customer/issues/{id}`)
and queue (`GET /api/v1/staff/issues`) URLs are unchanged. The React frontend
(`ReportIssuePage`, `MyBookingsPassesPage`, `CustomerIssuesPage`) now calls the
new URLs.

### 4.6 `FeedbackAPIController` split (`controller.feedback`)

The feedback servlet was split into two focused controllers:

| Servlet | urlPatterns | Purpose |
|---|---|---|
| `FeedbackAPIController` | `/api/feedback` | POST submit (guest/authenticated), GET list |
| `FeedbackEscalateController` | `/api/feedback/*` | POST `/api/feedback/{id}/escalate` → infrastructure `Damage_incident` (manager only) |

URLs are unchanged, so the React frontend is untouched. The escalation
controller now owns the damage-incident creation, the `FEEDBACK_ESCALATED`
audit entry, and the feedback `escalated` status transition that previously
lived inside `FeedbackAPIController`.

---

## 5. Frontend changes

### 5.1 `SmartParking/src/pages/customer/FeedbackPage.tsx` (modified)

- `FEEDBACK_TYPES` narrowed to feedback-only: `Suggestion`, `Staff Conduct`, `Facility Condition`, `Other`.
- Header copy now says the page is for suggestions/feedback, and points operational problems to Report an Issue.
- Labels changed from "Issue Type / Describe Your Issue" to "Feedback Type / Describe Your Feedback".
- Guest form no longer asks for **phone** or **license plate** — only full name, email, feedback type, and message (plus optional attachments).

### 5.2 `SmartParking/src/pages/customer/ReportIssuePage.tsx` (new — `/customer/issues`)

Lists all of the customer's bookings and monthly passes, grouped into:

- **Active** — bookings `confirmed/pending-approval/needs-review/active/occupied`; passes `PENDING_PAYMENT/ACTIVE`.
- **Used / finished** — bookings `completed/cancelled/expired`; passes `EXPIRED/SUSPENDED/CANCELLED`.

Each row has a **Report Issue** button → modal (7 issue types + description) → `POST /api/v1/customer/issues` with `bookingId` or `passId`. A **My Issues** section lists the customer's own issues (status, priority, staff response).

Data sources: `GET /api/v1/customer/auth/bookings`, `GET /api/v1/monthly-pass/my-passes`, `GET /api/v1/customer/issues`.

### 5.3 `SmartParking/src/pages/customer/CustomerDashboardPage.tsx` (modified)

Added a **Report an Issue** quick-action card linking to `/customer/issues`.

### 5.4 Footer "Feedback" links (modified)

- `pages/public/HomePage.tsx` — `.footerLegal` now `Privacy Policy • Terms of Service • Feedback`; homepage hero CTA button renamed from `Report an Issue` to `Submit Feedback` (still links to `/customer/feedback`).
- `pages/public/PrivacyPolicyPage.tsx` and `pages/public/TermsOfServicePage.tsx` — `.legal-footer-links` now include `Feedback` → `/customer/feedback`.

### 5.5 `SmartParking/src/pages/staff/CustomerIssuesPage.tsx` (new — `/staff/issues`)

Modeled on `CustomerFeedbackPage`:

- Filter bar (status / type / priority / free-text `q`) + table (Issue #, Customer, Plate, Type, Priority, Status, Linked session, Submitted).
- Detail modal with issue text, linked-session card, reply box (`staffResponse`), internal note (`staffNote`).
- Action controls:
  - **Report Issue Status** box (above the reply box) — a `Keep current status / Resolved / Rejected` select whose value is saved by **Save reply / note**. The separate **Resolve**, **Close**, and **Set status** buttons were removed.
  - **Save reply / note** → `PUT /api/v1/staff/issues/update/{id}` — saves the reply, note, and the selected status (sets `in_progress` when a reply is added and no status was chosen).
  - **Check-out** → `POST /api/v1/bookings/checkout?bookingId=`; for cash-payment bookings it first opens a **Confirm Cash Payment** popup (Paid / Unpaid), and **Paid** sends `markPaid=true` so the cash is verified before checkout. The result is shown in a **Checkout Successful / Failed** popup rendered in front of the Issue popup.
  - **Relocate** → calls `relocate/suggest`, shows the suggested slot + message, then `POST /api/v1/bookings/relocate` on confirm.
  - **Escalate to damage incident** → `POST /api/v1/staff/issues/escalate/{id}` — **hidden for attendants** (`canEscalate = manager|staff`).
- Once an issue status is `resolved` (or `rejected`), the status select, reply, internal note, save, and escalate controls are disabled and cannot be edited.

### 5.6 Routing, nav, page titles

- `App.tsx`:
  - Route `/customer/issues` → `CustomerReportIssuePage` (public; page handles customer auth).
  - Route `/staff/issues` → `ProtectedRoute ['manager','staff','attendant']` → `CustomerIssuesPage`.
  - `/admin/customer-feedback` route widened to `['manager','staff']`.
  - `PAGE_TITLES`: `/customer/issues` = "Report an Issue", `/staff/issues` = "Customer Issues".
- `adminShared.tsx`:
  - `navItems` (admin/manager view): added `['/staff/issues', 'bi-exclamation-triangle-fill', 'Customer Issues', ['manager']]`; feedback nav now `['manager','staff']`.
  - `staffNavItems` (staff/attendant view): added Customer Issues `['manager','staff','attendant']` and Customer Feedback `['manager','staff']`.
- `CustomerFeedbackPage.tsx` admin type filter narrowed to the 4 feedback-only types; phone/plate/severity filters removed; status tabs and status column removed; filter box gains a **Sort by** (newest first / oldest first) option; table now lists `# / Customer / Email / Type / Submitted`; detail modal is read-only (no staff note/response or Update Feedback button).

---

## 6. How to test

### 6.1 Prerequisites

1. Apply the database change: run `database/db/2026-08-13_customer_issue.sql` (or rebuild from `MainParkingDB.sql`).
2. Build & deploy the backend (e.g. `ant -f build.xml dist` then deploy the WAR to Tomcat, or run via the IDE).
3. Start the frontend: `npm install` then `npm run dev` in `SmartParking/`.

### 6.2 Test as a **customer**

1. **Feedback (split narrowed):**
   - Open `/customer/feedback`. The type dropdown should now show only `Suggestion for Improvement`, `Staff Behavior`, `Cleanliness / Lighting / Maintenance`, `Other Feedback`.
   - Submit as guest (name/email + type + content) and as a signed-in customer (type + content only) → success message with a feedback ID.

2. **Report an Issue:**
   - Sign in (customer account), open `/customer/issues`.
   - Verify bookings appear under "Active" or "Used / finished" and passes appear under the pass sections.
   - Click **Report Issue** on a booking row → modal → pick "I forgot where I parked" → describe → submit → success with `customerIssueId`.
   - The new issue appears in the **My Issues** table (status `open`).
   - Try submitting with **no description** → blocked with a validation message.
   - Confirm you **cannot** submit an issue for a booking/pass you don't own (the backend returns 403; the UI only shows your own rows).
   - A customer with **no booking and no pass** cannot create an anchorless issue (backend returns 400).

3. **Dashboard / footer:**
   - On `/customer/dashboard`, the **Report an Issue** quick action links to `/customer/issues`.
   - The footer of the public home / privacy / terms pages includes a **Feedback** link to `/customer/feedback`.

### 6.3 Test as **attendant**

1. Log in as an attendant and open `/staff/issues` (visible in the staff sidebar).
2. See the issue queue with the linked session (slot code, entry time, expected check-out).
3. Open an issue → **Save reply / note** with a slot-location message → the customer should see it under My Issues (`staffResponse`, status `in_progress`).
4. In the **Report Issue Status** box, choose **Resolved** → **Set status** → the issue becomes `resolved`. Reopening it shows the controls disabled ("can no longer be edited"). Choosing **Rejected** sets status `rejected`.
5. **Check-out** on a cash booking opens the **Confirm Cash Payment** popup — press **Paid** to verify the cash and check the vehicle out; **Unpaid** cancels. Non-cash bookings check out directly.
6. **Relocate** → the page calls `relocate/suggest`, shows the suggested slot (same floor preferred), and relocates on confirm.
7. **Escalate to damage incident is hidden** for attendants.

### 6.4 Test as **staff**

1. Same as attendant, **plus** the **Escalate to damage incident** button is visible.
2. Escalate a booking-anchored issue → a `Damage_incident` is created (visible in the existing damage-incident workflow) and the issue status becomes `escalated`.
3. Staff can also now open `/admin/customer-feedback` and view feedback. The detail pop-up shows the customer's message and attachments only — there is no status, staff note, or response email.

### 6.5 Test as **manager**

1. Full access to `/staff/issues` (view, reply, set status Resolved/Rejected, escalate) and `/admin/customer-feedback`.
2. After a staff/attendant escalates an issue, open the damage-incident workflow and approve/reject/charge it (manager-only review, unchanged).

### 6.6 Relocation auto-suggest edge cases

- If no same-vehicle-type slot is free on the current floor, the suggest endpoint returns other-floor candidates and the message *"No available slot on the current floor — suggested move to another floor."*
- If no slot of the matching vehicle type exists anywhere, the endpoint returns an empty suggestion list with a "no available slot" message.
- Relocating to an occupied/reserved slot is rejected by the existing `relocate()` guard.

### 6.7 Audit trail

Every issue state change writes an audit row (`CUSTOMER_ISSUE_CREATED / UPDATED / RESOLVED / CLOSED / ESCALATED`) visible in the existing audit-log page (admin).

---

## 7. File-by-file change list

### Database
| File | Action |
|---|---|
| `database/db/2026-08-13_customer_issue.sql` | **Create** |
| `database/db/MainParkingDB.sql` | **Modify** (section 20b; status CHECK includes `rejected`) |
| `database/outdated/2026-08-17_customer_issue_rejected_status.sql` | **Create** — adds `rejected` to the status CHECK |

### Backend (Java)
| File | Action |
|---|---|
| `src/java/dto/Customerissue.java` | **Create** |
| `src/java/dao/CustomerIssueJpaController.java` | **Create** |
| `src/java/controller/issue/CustomerIssueSupport.java` | **Create** — shared stateless helpers (JSON, parsing, validation, priority) |
| `src/java/controller/issue/CustomerIssueListController.java` | **Create** — GET `/api/v1/customer/issues` |
| `src/java/controller/issue/CustomerIssueCreateController.java` | **Create** — POST `/api/v1/customer/issues/create` |
| `src/java/controller/issue/CustomerIssueDetailController.java` | **Create** — GET `/api/v1/customer/issues/{id}` |
| `src/java/controller/issue/StaffIssueQueueController.java` | **Create** — GET `/api/v1/staff/issues` |
| `src/java/controller/issue/StaffIssueUpdateController.java` | **Create** — PUT `/api/v1/staff/issues/update/{id}` |
| `src/java/controller/issue/StaffIssueResolveController.java` | **Create** — POST `/api/v1/staff/issues/resolve/{id}` |
| `src/java/controller/issue/StaffIssueCloseController.java` | **Create** — POST `/api/v1/staff/issues/close/{id}` |
| `src/java/controller/issue/StaffIssueEscalateController.java` | **Create** — POST `/api/v1/staff/issues/escalate/{id}` |
| `src/java/controller/issue/CustomerIssueAPIController.java` | **Delete** — split into the controllers above |
| `src/java/controller/feedback/FeedbackAPIController.java` | **Move** from `controller` + `requireFeedbackStaff` → `manager, staff` + **Modify** — removed the unused `PUT /api/feedback` update endpoint; escalation extracted to `FeedbackEscalateController` |
| `src/java/controller/feedback/FeedbackEscalateController.java` | **Create** — POST `/api/feedback/{id}/escalate` (manager only) |
| `src/java/controller/issue/DamageIncidentController.java` | **Move** from `controller` |
| `src/java/controller/booking/BookingBaseServlet.java` | **Create** |
| `src/java/controller/booking/BookingTrackController.java` | **Create** |
| `src/java/controller/booking/BookingListController.java` | **Create** |
| `src/java/controller/booking/BookingOpsController.java` | **Create** (incl. `/relocate/suggest`) |
| `src/java/controller/booking/BookingApprovalController.java` | **Create** |
| `src/java/controller/booking/BookingEditController.java` | **Create** |
| `src/java/controller/BookingAPIController.java` | **Delete** |
| `src/java/dao/ParkingslotJpaController.java` | **Modify** — `findRelocatableSlots(...)` |
| `src/java/utils/JpaFactory.java` | **Modify** — `CustomerIssueJpaController` singleton + closeAll |
| `src/java/utils/GmailNotifier.java` | **Modify** — `sendIssueConfirmation`, `sendIssueResponse`; `sendFeedbackResponse` removed; feedback confirmation email revised |
| `src/java/filter/ApiAuthFilter.java` | **Modify** — public path for `/api/v1/customer/issues` |
| `src/conf/persistence.xml` | **Modify** — register entity |
| `web/WEB-INF/classes/META-INF/persistence.xml` | **Modify** — register entity |

### Frontend (React/TS)
| File | Action |
|---|---|
| `SmartParking/src/pages/staff/CustomerIssuesPage.tsx` | **Create** + **Modify** — "Report Issue Status" box (Resolved/Rejected), removed Resolve/Close buttons, lock when resolved/rejected; update + escalate URLs changed to action-first |
| `SmartParking/src/pages/customer/ReportIssuePage.tsx` | **Create** + **Modify** — create URL → `/api/v1/customer/issues/create` |
| `SmartParking/src/pages/customer/MyBookingsPassesPage.tsx` | **Modify** — create URL → `/api/v1/customer/issues/create` |
| `SmartParking/src/pages/customer/FeedbackPage.tsx` | **Modify** — feedback-only types + copy; guest phone/plate removed |
| `SmartParking/src/pages/customer/CustomerDashboardPage.tsx` | **Modify** — "Report an Issue" quick action |
| `SmartParking/src/pages/public/HomePage.tsx` | **Modify** — footer Feedback link; hero CTA renamed to Submit Feedback |
| `SmartParking/src/pages/public/PrivacyPolicyPage.tsx` | **Modify** — footer Feedback link |
| `SmartParking/src/pages/public/TermsOfServicePage.tsx` | **Modify** — footer Feedback link |
| `SmartParking/src/App.tsx` | **Modify** — routes + page titles + feedback route roles |
| `SmartParking/src/pages/admin/adminShared.tsx` | **Modify** — nav items |
| `SmartParking/src/pages/admin/CustomerFeedbackPage.tsx` | **Modify** — feedback-only type filter; phone/plate/severity filters removed; status tabs + status column removed; "Sort by newest/oldest" added; table now shows `# / Customer / Email / Type / Submitted`; detail modal is read-only |

---

## 8. Verification performed

- Backend compiled cleanly with JDK 8 (`javac`) against all `lib/*.jar` dependencies (only the existing "unchecked operations" note).
- Frontend type-checked cleanly with `tsc -b`.

---

## 9. Notes / follow-ups

- `Damage_incident` remains the vehicle-damage escalation target and is still staff-created/reviewed exactly as before; the issue workflow links to it rather than duplicating it.
- Attachments on issues were intentionally left out of v1 (escalation to `Damage_incident` already captures `photo_urls`).
- "Send slot location" uses in-app `staff_response` + best-effort email; no session mutation occurs.
- Pass-anchored issues currently support view/reply and Resolved/Rejected status; check-out/relocate apply to booking-anchored (occupied) sessions only.
- Feedback is treated as non-operational: it does not collect phone/license plate on the guest form and does not drive severity or refund workflows. Staff no longer respond back to feedback — the admin page is read-only and no response email is sent.
