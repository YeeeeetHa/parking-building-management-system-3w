# Feedback & Report Issue — Detailed Plan

> **Date:** 2026-08-13
> **Status:** Plan / Design proposal (not yet implemented)
> **Goal:** Split the current combined "feedback + issue report" flow into two distinct tracks:
> 1. **Feedback** — general comments/compliments/suggestions (guest + authenticated customer).
> 2. **Report Issue** — operational incidents tied to a customer's booking/pass/session, actionable by staff/attendant.

---

## 1. Executive Summary

Today the project has a single **`Feedback`** domain that is used for two very different jobs:

- Genuine **feedback** (compliment, suggestion, staff conduct, facility condition).
- Operational **issues** (lost card, wrong fee, occupied slot, vehicle damage, "I forgot my slot", security).

These have different lifecycles:

| | Feedback | Issue |
|---|---|---|
| Author | Guest or customer | Authenticated customer (account) |
| Anchor | Nothing (free-form) | A booking / pass / active session |
| Viewer | Manager (status + note) | Staff / attendant (must act on session) |
| Action | Mark resolved, reply | Check-out, relocate, send slot info, escalate to damage incident |
| Time-sensitivity | Low | High |

**Recommendation:** keep them as two separate domains (two tables, two controllers, two frontends). Do **not** overload `Feedback` with a `type` flag — it mixes the workflows and the role model. Also do **not** reuse `Damage_incident` as the generic issue table: it is staff-created, `booking_id NOT NULL`, `staff_id NOT NULL`, and vehicle-damage-specific. Instead add a new `Customer_issue` table, and let a staff member escalate a customer issue into a formal `Damage_incident` when needed.

---

## 2. Current State (As-Built)

### 2.1 Database

**`dbo.Feedback`** (`database/db/MainParkingDB.sql`)

| Column | Type | Notes |
|---|---|---|
| `feedback_id` | int IDENTITY PK | |
| `customer_name` | nvarchar(100) NULL | nullable after 2026-08-12 migration |
| `phone` | varchar(15) NULL | nullable |
| `email` | varchar(100) NULL | |
| `license_plate` | varchar(20) NULL | nullable |
| `feedback_type` | varchar(50) NOT NULL | free text — currently holds issue types too |
| `content` | nvarchar(max) NOT NULL | |
| `created_at` | datetime NOT NULL default getdate() | |
| `status` | varchar(20) NOT NULL default 'pending' | |
| `staff_note` | nvarchar(max) NULL | |
| `severity` | nvarchar(20) NULL | Low/Medium/High/Critical |
| `handled_by_staff_id` | int NULL | FK Staff |
| `customer_id` | int NULL | FK Customer |
| `resolved_at` | datetime2 NULL | |
| `updated_at` | datetime2 NULL | |

**`dbo.FeedbackAttachment`** — `attachment_id`, `feedback_id` FK (CASCADE), `file_name`, `file_path`, `file_type`, `file_size`, `uploaded_at`.

**`dbo.Damage_incident`** (`MainParkingDB.sql`, section 17c)

| Column | Type | Notes |
|---|---|---|
| `damage_incident_id` | int PK | |
| `booking_id` | int **NOT NULL** | |
| `ticket_id` | int NULL | |
| `staff_id` | int **NOT NULL** | staff-created |
| `customer_name` / `customer_phone` / `license_plate` | nullable | denormalized |
| `incident_description` | nvarchar(1000) | |
| `estimated_cost` | decimal(12,2) | |
| `damage_severity` | varchar(50) | |
| `photo_urls` | nvarchar(2000) | |
| `status` | varchar(50) default 'submitted' | |
| `reviewed_by` / `review_note` / `final_charge_amount` / `charge_method` | | |
| `created_at` / `updated_at` / `resolved_at` | datetime2 | |

> ⚠️ README §"Damage incident" says the main schema does **not** create `Damage_incident`, but `MainParkingDB.sql` now does (section 17c). Keep this in mind: any new `Customer_issue` table must be added to `MainParkingDB.sql` + a migration script, matching the existing pattern.

### 2.2 Backend

**`FeedbackAPIController`** (`/api/feedback`, `@MultipartConfig`)

- `POST /api/feedback` — submit (guest or authenticated). Auth detected via `Authorization: Bearer <customer-token>`. Severity auto-computed. Attachments saved to `web/uploads/feedback/{id}/`.
- `GET /api/feedback` — authenticated customer → own items; staff → all with filters (`status`, `severity`, `type`, `phone`, `plate`, `dateFrom`, `dateTo`).
- `PUT /api/feedback` — update `status` + `staffNote` + `severity`. **Gate: `"manager"` only** (`requireFeedbackStaff`).

**`DamageIncidentController`** (`/api/v1/damage-incidents/*`)

- `GET .../list`, `GET .../{id}` — creator roles: `manager`, `staff`, `attendant`.
- `POST .../create` — staff-created damage incident.
- `PUT .../{id}/{approve|reject|charge}` — reviewer role: `manager`.

**`BookingAPIController`** (`/api/v1/bookings/*`) — session ops we will **reuse**:

- `GET /api/v1/bookings/list` — staff ledger (manager, staff, attendant).
- `POST /api/v1/bookings/checkin?bookingId=` — manager, staff.
- `POST /api/v1/bookings/checkout?bookingId=` — manager, staff. **Payment-guarded** (`BookingJpaController.checkOut` validates payment "Verified" before checkout).
- `POST /api/v1/bookings/relocate?bookingId=&newSlotId=&reason=` — manager, staff.

**Customer-facing session data:**

- `GET /api/v1/customer/auth/bookings` → `{ success, bookings: [{ bookingId, slotCode, vehicleTypeName, licensePlate, targetTime, departureTime, createdAt, status, paymentMethod }] }`.
- `GET /api/v1/monthly-pass/my-passes` → `{ success, passes: [...] }`.

### 2.3 Frontend

| Route | Page | Auth |
|---|---|---|
| `/customer/feedback` | `pages/customer/FeedbackPage.tsx` | Public (guest + auth) |
| `/admin/customer-feedback` | `pages/admin/CustomerFeedbackPage.tsx` | Manager only (`ProtectedRoute allowedRoles=['manager']`) |
| `/customer/dashboard` | `pages/customer/CustomerDashboardPage.tsx` | Customer — already loads bookings, passes, feedback, vehicles, notifications |
| `/customer/my-passes` | `pages/customer/MyPassesPage.tsx` | Customer |
| `/admin/bookings` | `pages/admin/BookingPage.tsx` | manager/staff/attendant (staff ledger) |

**Feedback type list** currently in `FeedbackPage.tsx` mixes feedback and issues:

`Lost Card`, `Wrong Fee`, `Difficulty Finding Car`, `Occupied Slot`, `Wrong License Plate`, `Wrong Parking Area`, `Expired Parking Time`, `Damage to Vehicle`, `Facility Condition`, `Staff Conduct`, `Security Issue`, `Other`.

### 2.4 Known inconsistencies to fix while here

1. `FeedbackAPIController.requireFeedbackStaff` allows **only `manager`**, but `docs/RoleGuardRemake.md` says staff should also view/update feedback. **Decision: allow `manager` + `staff`** — update the gate and the frontend route (see §4.3).
2. `BookingAPIController.requireAdmin` is implemented as `requireRole(..., "manager")` — naming bug, note only.
3. `Feedback` entity marks `customer_name`/`phone`/`license_plate` `optional=false` but DB columns are now nullable — harmless with JPA but worth aligning.

### 2.5 Package organization (code readability)

The `src/java/controller` package currently holds **46** servlet classes, which makes the codebase hard to navigate. For this split we introduce **feature sub-packages**. Note: Java package names **cannot contain hyphens**, so `feedback-issue` is not a valid package name. Use sub-packages that mirror the domains instead:

| Package | Classes |
|---|---|
| `controller.feedback` | `FeedbackAPIController` (moved from `controller`) |
| `controller.issue` | `CustomerIssueAPIController` (new), `DamageIncidentController` (moved from `controller`) |
| `controller.booking` | Split of `BookingAPIController` (§2.5.1) |

Rules & impact:
- `@WebServlet` URL patterns are unaffected by the package move (no `web.xml` change).
- Only `import` statements that reference the moved classes need updating (e.g. unit tests — servlets are otherwise auto-discovered by the container).
- Keep `dao`, `dto`, `service`, `utils` single-level for now — the controller package is the overcrowded one. (Optional future refactor: `dao.feedback`/`dao.issue` and `dto.feedback`/`dto.issue`, but that touches many imports and the `build.xml` `DamageIncident.class` rename hack — defer it.)

#### 2.5.1 Split `BookingAPIController` into `controller.booking`

`BookingAPIController` is ~1,300 lines and routes ~17 distinct endpoints through one `getPathInfo()` switch — too much for a single class. Split it into focused servlets under `controller.booking`, keeping the exact same URL contract (React frontend untouched):

| New servlet (`controller.booking`) | urlPatterns (exact) | Purpose |
|---|---|---|
| `BookingTrackController` | `/api/v1/bookings/track`, `/track/account`, `/track/request-otp`, `/track/verify`, `/customer-cancel` | Public/customer tracking + OTP |
| `BookingListController` | `/api/v1/bookings/list` | Staff ledger |
| `BookingOpsController` | `/api/v1/bookings/checkin`, `/checkout`, `/relocate`, `/relocate/suggest` (new, §6.4) | Session ops (manual check-in/out, relocate + auto-suggest) |
| `BookingApprovalController` | `/api/v1/bookings/approve`, `/approve-vehicle-change`, `/approve-vehicle-type-change` | Manager approvals |
| `BookingEditController` | `/api/v1/bookings/edit`, `/reschedule`, `/cancel`, `/remove` | Edit / reschedule / cancel / remove |

Implementation notes:
- Each servlet extends `BaseHttpServlet` (shared JSON/CORS/error helpers) and declares **exact** `urlPatterns`, so the `getPathInfo()` switch disappears — each method maps 1:1 to its URL.
- Move shared helpers into `controller.booking.BookingBaseServlet` (or reuse existing shared utils): `requireOps`, `requireManualOps`, `requireManager`, `recordAudit`, `parsePositiveId`, date formatting, `writeOperationError`.
- Keep the `requireManualOps` + relocate gate changes from §5.3/§5.4 in `BookingOpsController`.
- No `web.xml` change; the split is transparent to the frontend.

---

## 3. Target Design

```
Customer (account) ──────────────► Customer_issue (new)
     │   anchors to booking / pass / session
     │
Staff / Attendant ◄──────────────  Customer_issue queue (new staff page)
     │   view issue + linked session
     ├──► Check-out  (reuse POST /api/v1/bookings/checkout)
     ├──► Relocate   (reuse POST /api/v1/bookings/relocate)
     ├──► Send slot info back (new: staff_response / notification)
     └──► Escalate → Damage_incident (reuse POST /api/v1/damage-incidents/create)

Guest / Customer ────────────────► Feedback (existing, unchanged domain)
Manager / Staff ◄─────────────── /admin/customer-feedback (existing page)
```

---

## 4. Feedback Track (minimal change)

Feedback stays on the existing `Feedback` domain. No DB change required.

### 4.1 Changes

| Layer | Change |
|---|---|
| Frontend `/customer/feedback` | Replace the 12-type dropdown with a **feedback-only** list (see §4.2). Keep guest + auth flows, attachments, severity auto-compute exactly as-is. |
| Backend | **None required.** `feedback_type` is a free varchar, severity logic already maps types. |
| Admin page | Keep `/admin/customer-feedback` as the **manager + staff** Feedback tab (route `allowedRoles` → `['manager','staff']`, §4.3). |
| DB | None. |

### 4.2 Feedback-only type list (proposed)

Move operational items to Report Issue (§5). Feedback keeps:

| Value | Label |
|---|---|
| `Suggestion` | Suggestion for Improvement |
| `Staff Conduct` | Staff Behavior (Positive or Negative) |
| `Facility Condition` | Cleanliness / Lighting / Maintenance |
| `Other` | Other Feedback |

> Severity mapping already covers `Staff Conduct` (Low→Medium escalation) and `Facility Condition` (Low→Medium). `Suggestion`/`Other` default Low. No backend change.

### 4.3 Decision

- Staff **can** manage feedback, following `docs/RoleGuardRemake.md` ("Customer feedback view/update: staff = Yes"). Change `FeedbackAPIController.requireFeedbackStaff` from `requireRole(..., "manager")` to `requireRole(..., "manager", "staff")`, and the route `/admin/customer-feedback` `allowedRoles` from `['manager']` to `['manager', 'staff']`. Attendant remains excluded.

---

## 5. Report Issue Track (new domain)

### 5.1 Database — new table `Customer_issue`

```sql
-- database/db/2026-08-13_customer_issue.sql  (migration)
-- and folded into database/db/MainParkingDB.sql as section 13c (or 17h)

CREATE TABLE [dbo].[Customer_issue](
    [customer_issue_id] [int] IDENTITY(1,1) NOT NULL PRIMARY KEY,
    [customer_id]      [int] NOT NULL,
    [booking_id]       [int] NULL,
    [pass_id]          [int] NULL,
    [ticket_id]        [int] NULL,          -- filled when a session is active
    [issue_type]       [varchar](50) NOT NULL,
    [description]      [nvarchar](1000) NULL,
    [status]           [varchar](30) NOT NULL
                       CONSTRAINT [DF_CustomerIssue_status] DEFAULT ('open'),
    [priority]         [varchar](20) NOT NULL
                       CONSTRAINT [DF_CustomerIssue_priority] DEFAULT ('medium'),
    [staff_response]   [nvarchar](1000) NULL,  -- "your car is at A-12" etc.
    [staff_note]       [nvarchar](1000) NULL,  -- internal note
    [handled_by_staff_id] [int] NULL,
    [created_at]       [datetime2] NOT NULL
                       CONSTRAINT [DF_CustomerIssue_created_at] DEFAULT SYSDATETIME(),
    [updated_at]       [datetime2] NOT NULL
                       CONSTRAINT [DF_CustomerIssue_updated_at] DEFAULT SYSDATETIME(),
    [resolved_at]      [datetime2] NULL,
    CONSTRAINT [FK_CustomerIssue_Customer] FOREIGN KEY([customer_id])
        REFERENCES [dbo].[Customer]([customer_id]),
    CONSTRAINT [FK_CustomerIssue_Booking] FOREIGN KEY([booking_id])
        REFERENCES [dbo].[Booking]([booking_id]),
    CONSTRAINT [FK_CustomerIssue_Pass] FOREIGN KEY([pass_id])
        REFERENCES [dbo].[Monthly_pass]([pass_id]),
    CONSTRAINT [FK_CustomerIssue_Ticket] FOREIGN KEY([ticket_id])
        REFERENCES [dbo].[Ticket]([ticket_id]),
    CONSTRAINT [FK_CustomerIssue_Staff] FOREIGN KEY([handled_by_staff_id])
        REFERENCES [dbo].[Staff]([staff_id])
) ON [PRIMARY];

CREATE INDEX [IX_CustomerIssue_status_created] ON [dbo].[Customer_issue]([status], [created_at] DESC);
CREATE INDEX [IX_CustomerIssue_customer]     ON [dbo].[Customer_issue]([customer_id]);
CREATE INDEX [IX_CustomerIssue_booking]      ON [dbo].[Customer_issue]([booking_id]) WHERE [booking_id] IS NOT NULL;

ALTER TABLE [dbo].[Customer_issue] WITH CHECK ADD CONSTRAINT [CK_CustomerIssue_status]
    CHECK ([status] IN ('open','in_progress','resolved','closed','escalated'));

ALTER TABLE [dbo].[Customer_issue] WITH CHECK ADD CONSTRAINT [CK_CustomerIssue_priority]
    CHECK ([priority] IN ('low','medium','high','critical'));

ALTER TABLE [dbo].[Customer_issue] WITH CHECK ADD CONSTRAINT [CK_CustomerIssue_anchor]
    CHECK ([booking_id] IS NOT NULL OR [pass_id] IS NOT NULL);  -- at least one anchor
```

**Issue type values (operational):**

| Value | Label | Default priority |
|---|---|---|
| `forgot_slot` | I forgot where I parked (need slot location) | high |
| `lost_ticket` | Lost parking card / ticket | high |
| `vehicle_damage` | Damage / incident on my vehicle | critical |
| `wrong_fee` | Wrong fee / billing dispute | medium |
| `occupied_slot` | My booked slot was occupied | high |
| `facility_problem` | Facility / safety problem | medium |
| `other` | Other issue | low |

> Priority can be auto-computed server-side using the same keyword-escalation pattern as `FeedbackAPIController.computeSeverity` (e.g. `fire/emergency/collision` → critical).

### 5.2 Backend — new entity + DAO + controller

**New files (mirror existing JPA patterns):**

| File | Purpose |
|---|---|
| `src/java/dto/Customerissue.java` | `@Entity @Table(name="Customer_issue")` with fields above; `@ManyToOne` to Customer/Booking/MonthlyPass/Ticket/Staff. |
| `src/java/dao/CustomerIssueJpaController.java` | CRUD + `findByCustomerId`, `findIssues(status, type, priority)`, `updateStatus(...)`. |
| `src/java/controller/issue/CustomerIssueAPIController.java` | Customer + staff endpoints (below). Lives in the new `controller.issue` package (§2.5). |

**JpaFactory** — add `CustomerIssueJpaController` lazy singleton + `closeAll()` clear (same pattern as `FeedbackAttachmentJpaController`).

**Persistence** — add `<class>dto.Customerissue</class>` to `src/conf/persistence.xml` and `web/WEB-INF/classes/META-INF/persistence.xml`.

### 5.3 API contract

#### Customer endpoints (auth: customer token)

| Method | Path | Body/Query | Response |
|---|---|---|---|
| `GET` | `/api/v1/customer/issues` | — | `{ success, issues: [...] }` (own issues, newest first, incl. `staff_response`) |
| `POST` | `/api/v1/customer/issues` | JSON `{ bookingId?, passId?, issueType, description }` | `{ success, customerIssueId }` |
| `GET` | `/api/v1/customer/issues/{id}` | — | `{ success, issue: {...} }` |

Validation on `POST`: authenticated active customer; at least one of `bookingId`/`passId`; `issueType` from the allowed list; `description` ≤ 1000 chars; if `bookingId` provided it must belong to the customer.

#### Staff endpoints (auth: staff token)

| Method | Path | Roles | Body/Query | Response |
|---|---|---|---|---|
| `GET` | `/api/v1/staff/issues` | manager, staff, attendant | `?status=&type=&priority=&q=` | `{ success, items: [ { issue..., session: {...} } ] }` |
| `PUT` | `/api/v1/staff/issues/{id}` | manager, staff | JSON `{ status, staffResponse?, staffNote? }` | `{ success }` |
| `POST` | `/api/v1/staff/issues/{id}/resolve` | manager, staff | JSON `{ staffResponse?, staffNote? }` | `{ success }` |
| `POST` | `/api/v1/staff/issues/{id}/close` | manager, staff | JSON `{ staffNote? }` | `{ success }` |
| `POST` | `/api/v1/staff/issues/{id}/escalate` | manager, staff | JSON `{ ... }` → creates `Damage_incident` | `{ success, damageIncidentId }` |

Each staff `GET` item **embeds the linked session** (reuse existing lookups):

```json
{
  "customerIssueId": 12,
  "customerName": "Nguyen Van A",
  "issueType": "forgot_slot",
  "status": "open",
  "priority": "high",
  "staffResponse": null,
  "createdAt": "...",
  "session": {
    "bookingId": 88,
    "ticketId": 45,
    "licensePlate": "51A-123.45",
    "slotCode": "A-12",
    "areaCode": "A",
    "status": "occupied",          // booking/ticket status
    "entryTime": "...",
    "expectedCheckOutAt": "..."
  }
}
```

> The `session` block comes from `Ticket` (entry time, check-out time, status) + `Parking_slot`/`Parking_area` (slot code/area). `VehicleTrackingController` already has a similar native query — reuse/extract it.

#### Session actions

| Action | Endpoint | Roles | Notes |
|---|---|---|---|
| Check-out | `POST /api/v1/bookings/checkout?bookingId=` | manager, staff, attendant | Payment-guarded — safe to reuse |
| Check-in | `POST /api/v1/bookings/checkin?bookingId=` | manager, staff, attendant | |
| Relocate (auto-suggest) | `GET /api/v1/bookings/relocate/suggest?bookingId=` | manager, staff, attendant | **New** — returns a free same-floor slot (§6.4) |
| Relocate (execute) | `POST /api/v1/bookings/relocate?bookingId=&newSlotId=&reason=` | manager, staff, attendant | Currently manager-only — change gate |
| "Send slot info back" | **new** — store into `customer_issue.staff_response` + `status='in_progress'/'resolved'` via `PUT /api/v1/staff/issues/{id}`; customer sees it on their issue. Optionally email via `GmailNotifier`. | manager, staff, attendant | Non-mutating to the session |

### 5.4 Role / authorization matrix (proposed)

| Capability | manager | staff | attendant |
|---|---|---|---|
| View Customer Issues queue | ✅ | ✅ | ✅ |
| Update issue status / reply | ✅ | ✅ | ✅ |
| Check-out / relocate session | ✅ | ✅ | ✅ |
| Send slot info back (write `staff_response`) | ✅ | ✅ | ✅ |
| Escalate to Damage_incident | ✅ | ✅ | ❌ |
| Approve/reject damage incident | ✅ | ❌ | ❌ (existing) |

> **Decision:** attendants act on issues and sessions alongside staff — they are the on-the-ground check-in/check-out operators. Required backend change:
> - `BookingAPIController.requireManualOps` — add `"attendant"` (covers check-in/check-out).
> - Relocate currently goes through `requireManager` (manager only) — move it to a gate that includes `manager`, `staff`, `attendant`.
> ⚠️ Checkout triggers payment settlement — this is intended for attendants per this decision. Escalation to `Damage_incident` and its review stay manager/staff (review manager-only).

### 5.5 Audit logging

Reuse `AuditlogJpaController.record(staffId, action, "CustomerIssue", id, detail)` for every state change:
- `CUSTOMER_ISSUE_CREATED`, `CUSTOMER_ISSUE_UPDATED`, `CUSTOMER_ISSUE_RESOLVED`, `CUSTOMER_ISSUE_CLOSED`, `CUSTOMER_ISSUE_ESCALATED`.

### 5.6 Notifications

- On customer issue creation: best-effort confirmation email (pattern already exists: `GmailNotifier.sendFeedbackConfirmation`).
- On staff response: notify customer (email if present; the customer also sees `staff_response` + `status` in the "My Issues" section of `/customer/issues` — same pattern as the existing plate-approval notifications in `CustomerAuthAPIController.handleCustomerNotifications`).

---

## 6. Frontend Changes

### 6.1 Customer side

**A. `/customer/feedback` — feedback only**

- Update `FEEDBACK_TYPES` to the 5 feedback-only values (§4.2).
- Keep guest/authenticated flows, file upload, severity untouched.
- Update page subtitle to reflect "feedback / suggestions", not "report an incident".
- **Footer link:** add a **Feedback** link next to the existing Privacy Policy / Terms of Service links in every legal footer:
  - `pages/public/HomePage.tsx` — `.footerLegal` nav (currently `Privacy Policy • Terms of Service`).
  - `pages/public/PrivacyPolicyPage.tsx` and `pages/public/TermsOfServicePage.tsx` — `.legal-footer-links` nav.
  - Link target: `/customer/feedback`.

**B. New dedicated page `/customer/issues` — "My Bookings & Passes — Report Issue"**

> Note: the project currently has **no** "My Bookings" / "My Passes" page for account-holding customers — the dashboard only summarizes. So this page is also the first complete view of a customer's bookings **and** monthly passes.

Create a single customer page `pages/customer/ReportIssuePage.tsx` (route `/customer/issues`) that lists **all** of the customer's bookings and monthly passes, each row with a **Report Issue** button.

Group the items into **two** sections:

| Group | Bookings (existing statuses) | Monthly passes (existing statuses) |
|---|---|---|
| **1. Active — unused/upcoming + currently using** | `confirmed`, `pending-approval`, `needs-review`, `active`, `occupied` | `PENDING_PAYMENT`, `ACTIVE` |
| **2. Used / finished** | `completed` (checked out), `cancelled`, `expired` | `EXPIRED`, `SUSPENDED`, `CANCELLED` |

- Each booking/pass row has a **Report Issue** button → modal (issue-type dropdown from §5.1 + description textarea) → `POST /api/v1/customer/issues` with the row's `bookingId` or `passId`.
- Below the lists, a **"My Issues"** section shows the customer's own issues (`status`, `priority`, `staffResponse`).
- Data sources (all already exist): `GET /api/v1/customer/auth/bookings`, `GET /api/v1/monthly-pass/my-passes`, and the new `GET /api/v1/customer/issues`.

**C. Dashboard integration**

- Do **not** add per-row "Report Issue" buttons to `CustomerDashboardPage` — keep the dashboard as the overview; the dedicated page is the entry point.
- Add a **"Report an Issue"** link/card on the dashboard (and customer entry menu) that navigates to `/customer/issues`.

### 6.2 Staff / attendant side

**New page: `/staff/issues` — `pages/staff/CustomerIssuesPage.tsx`**

Model it on `pages/admin/CustomerFeedbackPage.tsx` (filter bar, table, detail modal) but:

- Table columns: Issue #, Customer, License plate, Issue type, Priority, Status, Linked session (slot / booking), Submitted.
- Detail drawer/modal shows:
  - Issue text + `staff_response`.
  - **Linked session card** (slot code, area, entry time, status).
  - Action buttons gated by role:
    - **Send slot location** → opens a reply box → `PUT /api/v1/staff/issues/{id}` with `staffResponse`.
    - **Check-out** → calls `POST /api/v1/bookings/checkout?bookingId=` (manager/staff/attendant).
    - **Relocate** → auto-suggest flow (§6.4) then `POST /api/v1/bookings/relocate` (manager/staff/attendant).
    - **Resolve / Close** (manager/staff/attendant).
    - **Escalate to damage incident** (manager/staff only).
- Attendant can view, reply, check-out, and relocate, but cannot escalate to a `Damage_incident`.

### 6.3 Routing & navigation

`App.tsx`:

```tsx
{/* Customer: report an issue against their bookings/passes */}
<Route path="/customer/issues" element={<CustomerReportIssuePage />} />

{/* Staff/attendant: issue queue */}
<Route path="/staff/issues" element={
  <ProtectedRoute allowedRoles={['manager', 'staff', 'attendant']}>
    <CustomerIssuesPage />
  </ProtectedRoute>
} />
```

`adminShared.tsx` — add to **both** nav arrays:

```tsx
// navItems (admin/manager view)
['/staff/issues', 'bi-exclamation-triangle-fill', 'Customer Issues', ['manager']],
// staffNavItems (staff/attendant view)
['/staff/issues', 'bi-exclamation-triangle-fill', 'Customer Issues', ['manager', 'staff', 'attendant']],
```

`PAGE_TITLES` — add `'/customer/issues': 'Report an Issue'` and `'/staff/issues': 'Customer Issues'`.

### 6.4 Auto-relocate slot finder (new algorithm)

When staff/attendant relocates a vehicle from an issue, the system **suggests** a destination slot instead of requiring them to know a free slot code. New endpoint:

`GET /api/v1/bookings/relocate/suggest?bookingId=` — roles: manager, staff, attendant → `{ success, suggestions: [ { slotId, slotCode, areaCode, floor, sameFloor } ], message }`.

Algorithm (implement in `ParkingslotJpaController` / `BookingJpaController`, reusing existing queries):

1. Load the booking (must be `status = 'occupied'`) → current slot → its `area_id` → its `floor_id` (`Parking_area.floor_id`), and the booking's `vehicle_type_id`.
2. Build the session time window: `Ticket.entry_time` → `Ticket.expected_check_out_at` (or `Booking.departure_time`), padded with `BOOKING_TURNAROUND_BUFFER_MINUTES`.
3. Candidate filter — a slot qualifies only if it is:
   - **same vehicle type** — slot's `vehicle_type_id` equals the booking's `vehicle_type_id` (fallback: `slot_type` matches the vehicle type); and
   - physically empty — `status = 'empty'` (exclude `maintenance`, `out of service`, `Occupied`, `Reserved`); and
   - not taken/reserved during the session window — reuse the overlap predicate from `ParkingslotJpaController.getAllSlotsForMap`: `EXISTS (SELECT 1 FROM Booking b WHERE b.slot_id = s.slot_id AND LOWER(status) IN ('active','occupied','pending-approval','needs-review') AND window overlaps)`; and
   - not the vehicle's **own** current slot.
4. **Pass 1 — same floor:** rank qualifying slots whose `area_id.floor_id` equals the current floor (same `area_id` first, then ascending `slot_code`). Mark them `sameFloor: true`.
5. **Pass 2 — fallback to another floor:** if Pass 1 is empty, run the same filter across **all other floors**, ranked by `area_code` then `slot_code`. Mark them `sameFloor: false` and set `message: "No available slot on the current floor — suggested move to another floor."`
6. Return the top candidate(s) with the `sameFloor` flag per suggestion and the explanatory `message`.

Then the UI's **Relocate** button: call `suggest` → show the suggested slot + the message → staff confirms → `POST /api/v1/bookings/relocate?bookingId=&newSlotId=<suggested>&reason=...`.

Notes:
- The existing `BookingJpaController.relocate()` already validates the destination is `empty` — keep that as the final guard (add a vehicle-type consistency check there too if not already present).
- If no slot of the matching vehicle type exists anywhere, return `success:false` / empty list with `"No available slot of this vehicle type."`

---

## 7. File-By-File Change List

### Database

| File | Action |
|---|---|
| `database/db/2026-08-13_customer_issue.sql` | **Create** — migration for `Customer_issue` table + indexes + constraints |
| `database/db/MainParkingDB.sql` | **Modify** — add `Customer_issue` table (section after Feedback/Damage_incident) |
| `database/db/MainParkingDB_SeedData.sql` | **Modify (optional)** — sample issues for demo |
| `database/outdated/` | **No change** (note README Damage_incident discrepancy separately if needed) |

### Backend (Java)

| File | Action |
|---|---|
| `src/java/dto/Customerissue.java` | **Create** |
| `src/java/dao/CustomerIssueJpaController.java` | **Create** |
| `src/java/controller/issue/CustomerIssueAPIController.java` | **Create** (`/api/v1/customer/issues/*` + `/api/v1/staff/issues/*`) — new `controller.issue` package |
| `src/java/controller/feedback/FeedbackAPIController.java` | **Move** from `controller` → `controller.feedback` (§2.5) |
| `src/java/controller/issue/DamageIncidentController.java` | **Move** from `controller` → `controller.issue` (§2.5) |
| `src/java/controller/booking/*` | **Create** — split `BookingAPIController` into `BookingTrackController`, `BookingListController`, `BookingOpsController`, `BookingApprovalController`, `BookingEditController` + shared base (§2.5.1). `BookingOpsController` carries `/relocate/suggest` and the `attendant`/`staff` gate changes (§5.3/§5.4) |
| `src/java/controller/BookingAPIController.java` | **Delete** (replaced by `controller.booking.*`) |
| `src/java/dao/ParkingslotJpaController.java` | **Modify** — add `findRelocatableSlots(floorId, window)` (same-floor, overlap-aware) |
| `src/java/utils/JpaFactory.java` | **Modify** — singleton + closeAll |
| `src/conf/persistence.xml` | **Modify** — register entity |
| `web/WEB-INF/classes/META-INF/persistence.xml` | **Modify** — register entity |
| `src/java/constants/SQLCommands.java` | **Modify (optional)** — named queries for issue list/session lookup |
| `src/java/utils/GmailNotifier.java` | **Modify (optional)** — issue confirmation/response emails |
| `src/java/controller/feedback/FeedbackAPIController.java` | **Modify** — `requireFeedbackStaff` → `requireRole(..., "manager", "staff")` (§4.3) |

### Frontend (React/TS)

| File | Action |
|---|---|
| `SmartParking/src/pages/staff/CustomerIssuesPage.tsx` | **Create** |
| `SmartParking/src/pages/customer/ReportIssuePage.tsx` | **Create** — `/customer/issues` (bookings + passes across all states + "My Issues") |
| `SmartParking/src/pages/customer/FeedbackPage.tsx` | **Modify** — feedback-only type list + copy |
| `SmartParking/src/pages/customer/CustomerDashboardPage.tsx` | **Modify** — add "Report an Issue" link/card → `/customer/issues` |
| `SmartParking/src/pages/public/HomePage.tsx` | **Modify** — add Feedback link to footer |
| `SmartParking/src/pages/public/PrivacyPolicyPage.tsx` | **Modify** — add Feedback link to footer |
| `SmartParking/src/pages/public/TermsOfServicePage.tsx` | **Modify** — add Feedback link to footer |
| `SmartParking/src/App.tsx` | **Modify** — routes (`/customer/issues`, `/staff/issues`) + `PAGE_TITLES` |
| `SmartParking/src/pages/admin/adminShared.tsx` | **Modify** — nav items |
| `SmartParking/src/pages/admin/adminPages.css` | **Modify** — styles if needed |

---

## 8. Implementation Phases

### Phase 1 — DB + backend skeleton
1. Add `Customer_issue` table to `MainParkingDB.sql` + standalone migration script.
2. Create `Customerissue` entity + `CustomerIssueJpaController` + register in persistence/JpaFactory.
3. Create `CustomerIssueAPIController` with customer `GET/POST` and staff `GET/PUT` endpoints + role gates + audit logging.
4. Build & verify with Postman (endpoints in §5.3).

### Phase 2 — Staff queue page
1. `CustomerIssuesPage.tsx` modeled on `CustomerFeedbackPage`.
2. Wire nav + route.
3. Session actions: check-out/relocate reuse + `staff_response` reply + resolve/close.
4. Escalate → `Damage_incident` (reuse `POST /api/v1/damage-incidents/create` with `bookingId`, `description`, `severity`, `estimatedCost`; manager/staff only).

### Phase 3 — Customer side
1. Narrow `FeedbackPage` to feedback-only types + add the Feedback link to the legal footers (HomePage, PrivacyPolicyPage, TermsOfServicePage).
2. Create `/customer/issues` (`ReportIssuePage.tsx`) — bookings + passes across all states, per-row "Report Issue", and "My Issues" history.
3. Add a "Report an Issue" link/card on the customer dashboard.

### Phase 4 — Polish
1. Emails/notifications.
2. Priority auto-compute + keyword escalation.
3. Seed data + tests (`src/java/test/` pattern for DAO tests).

---

## 9. Testing Checklist

**Feedback (unchanged behavior):**
- Guest submits feedback (all feedback-only types) → success + ID.
- Authenticated customer submits → identity auto-filled, only type + content + attachments.
- Manager and staff see feedback in `/admin/customer-feedback`, can update status/note/severity; attendant cannot.
- Attachments upload/view; severity auto-compute per type/keywords.

**Report Issue:**
- Customer opens `/customer/issues` → sees all bookings (unused / currently using / used) and passes (unused / currently using / ended) → "Report Issue" on any row → modal → submit → issue appears in "My Issues" on the same page.
- Customer with no booking/pass cannot create an anchorless issue (validation 400).
- Customer cannot create an issue for someone else's booking (ownership check).
- Staff/attendant see the issue in `/staff/issues` with the linked session (slot, entry time).
- Attendant can view, reply, check-out, and relocate (but cannot escalate to a damage incident).
- Staff replies "slot location" → customer sees `staff_response`.
- Staff check-out from the issue → booking checkout succeeds only if payment verified (guard works).
- Relocate auto-suggest returns only **same vehicle type** slots that are empty and not reserved/booked during the session window, preferring the **same floor**.
- If no same-floor slot exists, the suggest endpoint falls back to **another floor** and returns a "no slot on this floor — move to another floor" message.
- Relocate to an occupied/reserved slot is rejected (existing `relocate()` guard).
- Staff escalate vehicle-damage issue → `Damage_incident` created; manager can approve/reject/charge.
- Audit log entries recorded for every state change.

---

## 10. Open Questions / Decisions

1. **Staff feedback access:** keep feedback manager-only (recommended) or open to staff per `RoleGuardRemake`?
2. ~~**Attendant checkout:** allow attendants to check-out sessions, or keep view-only?~~ **Decided:** attendants may reply, check-out, and relocate; they cannot escalate to a `Damage_incident` (§5.4).
3. **Attachments on issues:** does Report Issue need photo/video uploads like feedback? If yes, add `Customer_issue_attachment` (recommend v1 without attachments; vehicle-damage escalation already captures `photo_urls` on `Damage_incident`).
4. **"Send slot location" channel:** in-app `staff_response` only, or also email? (Recommend in-app + best-effort email.)
5. **Pass-anchored issues:** which actions apply to monthly-pass sessions (checkout isn't pass-scoped; slot lookup only when a `Ticket` exists)? Clarify pass-issue action set.
6. **Damage_incident README discrepancy:** update README to reflect that `MainParkingDB.sql` now includes `Damage_incident`.

---

## 11. Recommendation Summary

- **Two domains, two tables, two controllers** — do not merge via a type flag.
- **Reuse existing session endpoints** (`/api/v1/bookings/checkout|checkin|relocate`) — checkout already has payment guards; do not duplicate session logic.
- **Reuse `CustomerFeedbackPage` as the template** for the staff issue queue (filters, table, modal).
- **Keep `Damage_incident` for vehicle-damage escalation** and link it from a customer issue rather than rebuilding it.
- **Attendant can act on issues and sessions** (reply, check-out, relocate) but cannot escalate to a damage incident — lift `requireManualOps` (and relocate's manager-only gate) accordingly.
- **Use feature sub-packages** (`controller.feedback`, `controller.issue`) instead of a hyphenated `feedback-issue` — hyphens are illegal in Java package names, and two packages mirror the two-domain split.
- **Ship Feedback split first** (it's low-risk), then the Customer Issue domain in the phases above.
