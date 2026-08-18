# Damage Incident Merge — Implementation Report

> **Scope:** Merge the Damage Incident feature with the Customer "Report Issue" track and the Customer Feedback track, and collapse the Damage Incident lifecycle to 2 states (**open → resolved**) usable by **Staff** and **Manager**.
>
> **Source plan:** `docs/Dui/Plans/Damage-Incident-Merge.md`
> **Implemented on:** 2026-08-18

---

## 1. What was implemented

All changes are grouped by the phases in the plan.

### 1.1 Phase 0 — Database migration

**Created:** `database/2026-08-18_damage_incident_3state_merge.sql` (idempotent, safe to run repeatedly).

The script:

1. Adds three classification columns to `dbo.Damage_incident`:
   - `damage_type VARCHAR(20) NOT NULL DEFAULT 'vehicle'` — `vehicle` | `infrastructure`
   - `source_type VARCHAR(20) NULL` — `manual` | `customer_issue` | `feedback`
   - `source_id INT NULL` — FK id of the originating issue/feedback row
2. Makes `booking_id` nullable (guarded by `sys.columns.is_nullable`) so infrastructure/feedback incidents can exist without a booking.
3. Migrates legacy status values:
   - `submitted`, `approved` → `open`
   - `charged`, `rejected` → `resolved`
4. Backfills `damage_type = 'vehicle'` and `source_type = 'manual'` for pre-existing rows.
5. Drops the old `DF_DamageIncident_status` default (`'submitted'`) and replaces it with `'open'`.
6. Adds `CK_DamageIncident_status` CHECK (`status IN ('open','resolved')`) — applied **after** the data migration so existing rows pass the constraint.
7. Adds index `IX_DamageIncident_damageType` on `(damage_type, status, created_at DESC)` for queue filtering.

### 1.2 Phase 1 — Backend 2-state refactor

**Updated `src/java/dto/Damageincident.java`**
- Removed `@Basic(optional = false)` from `bookingId` (now nullable).
- Added fields `damageType`, `sourceType`, `sourceId` with JPA `@Column` mappings.
- Added getters/setters for the three new fields.

**Updated `src/java/dao/DamageincidentJpaController.java`**
- `createIncident(...)` now sets `status = "open"` (was `"submitted"`) and defaults `damageType = "vehicle"` when null.
- Deleted `approveIncident(...)`, `rejectIncident(...)`, `chargeIncident(...)` and the private `transitionSubmittedIncident(...)`.
- Added a single `resolveIncident(incidentId, reviewedBy, reviewNote, finalChargeAmount, chargeMethod)` transition (`open → resolved`) that sets `reviewedBy`, `reviewNote`, optional `finalChargeAmount`/`chargeMethod`, `updatedAt`, and `resolvedAt`. Returns `false` when the incident is not `open`.
- Added `findIncidents(String status, String damageType)` overload that selects the correct query based on which filters are supplied.

**Updated `src/java/constants/SQLCommands.java`**
- Added `DAMAGE_INCIDENT_LIST_BY_STATUS_TYPE` (filter by status + damage type).
- Added `DAMAGE_INCIDENT_LIST_BY_TYPE` (filter by damage type only).

**Updated `src/java/controller/issue/DamageIncidentController.java`**
- Role restriction: `GET`/`POST`/`PUT` now require **manager or staff** (removed `attendant`).
- `doGet` now accepts `?type=` in addition to `?status=` and calls `findIncidents(status, type)`.
- `handleCreate` accepts `damageType`, `sourceType`, `sourceId`; `bookingId` is now optional and **required only for `vehicle` incidents**; defaults `sourceType` to `manual` when omitted.
- `handleReviewAction` replaced the `approve`/`reject`/`charge` actions with a single **`resolve`** action (`PUT .../resolve`). Non-open incidents return HTTP 409.
- Audit action renamed to `DAMAGE_INCIDENT_RESOLVED`.
- `itemJson` now emits `damageType`, `sourceType`, `sourceId`.
- Removed the now-unused `decimalOrZero` helper.

### 1.3 Phase 2 — Backend escalation endpoints

**Updated `src/java/controller/issue/StaffIssueEscalateController.java` (`handleEscalate`)**
- Now sets `damageType = "vehicle"`, `sourceType = "customer_issue"`, `sourceId = issueId`, `status = "open"` (was `"submitted"`).
- Relaxed the anchor rule: **booking- or pass-anchored** issues can now be escalated (previously booking-only). For pass-anchored issues the incident is created with `bookingId = null` and the license plate is pulled from the pass.

**Updated `src/java/controller/feedback/FeedbackAPIController.java` (new escalation endpoint)**
- Servlet now maps `/api/feedback/*` in addition to `/api/feedback`.
- `doPost` branches early on `/{id}/escalate` before the multipart feedback-submission flow.
- Added `handleFeedbackEscalate(...)`:
  - `POST /api/feedback/{id}/escalate`, **manager only**.
  - Body: `{ severity?, estimatedCost?, description? }`.
  - Builds a `Damageincident` with `damageType = "infrastructure"`, `sourceType = "feedback"`, `sourceId = feedbackId`, `bookingId/ticketId = null`, customer fields copied from the feedback, `status = "open"`.
  - Updates the feedback to `status = "escalated"` with `staffNote = "Escalated to damage incident #N"` and assigns `handledBy`.
  - Audits `FEEDBACK_ESCALATED`.
  - Returns `{ success, damageIncidentId }`.
- Added helpers `readBody`, `decimal`, `value(request, body, name)`, `extractJsonValue`, `resolveStaff`, `recordEscalationAudit`.
- Removed pre-existing dead code (unused `java.nio.file.Paths` import and unused `resolveCustomerFromRequest(...)` method) flagged by the compiler.

### 1.4 Phase 3 — Frontend Damage Incidents tab

**Created `SmartParking/src/pages/staff/DamageIncidentsTab.tsx`**
- Mirrors the backend `itemJson` in a `DamageIncident` type.
- **List:** `GET /api/v1/damage-incidents/list?status=&type=` with status (`open/resolved`) and type (`vehicle/infrastructure`) filter selects.
- **Status badges:** `open` → amber (`bi-hourglass-split`), `resolved` → green (`bi-check-circle`).
- **Type badges:** `vehicle` (`bi-car-front`), `infrastructure` (`bi-building`).
- **Source label:** "From issue #N" / "From feedback #N" / "Manual".
- **Detail modal:** description, type/severity/status badges, source, customer, booking, estimated cost, final charge, charge method, timestamps, photo URLs. When `open`, shows a **Resolve** form (internal note + optional final charge + charge method).
- **New incident** modal: damage type selector (vehicle/infrastructure), booking # (vehicle only), optional plate/customer name/phone, severity, estimated cost, description.

**Updated `SmartParking/src/pages/staff/CustomerIssuesPage.tsx`**
- Added a tab switcher: **Issues** (existing table + detail modal) and **Damage Incidents** (new tab).
- The **Damage Incidents** tab is rendered only for `manager`/`staff` (attendants never see it), using the same `readSession().role` pattern as the existing `canEscalate` flag.

### 1.5 Phase 4 — Frontend feedback escalation UI

**Updated `SmartParking/src/pages/admin/CustomerFeedbackPage.tsx`**
- Extended `FeedbackRecord` with the fields the backend already returns (`phone`, `licensePlate`, `status`, `severity`, `staffNote`, `handledBy`, `resolvedAt`).
- Added a **manager-only** "Escalate to damage incident" section in the feedback detail modal with an inline form (severity select + estimated cost + optional description).
- On success the modal closes, a toast is shown (`Feedback #N escalated to damage incident #M.`), and the list reloads.

### 1.6 No changes needed

- `Feedback` status has no DB CHECK constraint, so the `escalated` status required no migration (as planned).
- `FeedbackJpaController.updateFeedbackStatus(...)` was reused as-is for the escalation status update.

---

## 2. How the implementation works

### 2.1 Data model & lifecycle

```mermaid
stateDiagram-v2
    [*] --> open : create (manual / issue escalation / feedback escalation)
    open --> resolved : resolve (staff or manager)
    resolved --> [*]
```

Every `Damage_incident` row now carries a `damage_type` (`vehicle` | `infrastructure`) and an optional `source_type` + `source_id` that link back to where it came from:

| source_type | damage_type | created by |
|---|---|---|
| `manual` | `vehicle` / `infrastructure` | staff/manager via "New incident" |
| `customer_issue` | `vehicle` | staff/manager escalate a Report Issue |
| `feedback` | `infrastructure` | manager escalates a feedback |

The DB CHECK constraint `CK_DamageIncident_status` guarantees only `open`/`resolved` exist, and the JPA entity + DAO enforce the single transition in code (the DAO returns `false` → the controller answers `409 Conflict` if someone tries to resolve an already-resolved incident).

### 2.2 Request flows

**Manual create / list / resolve (staff or manager)**

1. Frontend tab calls `GET /api/v1/damage-incidents/list?status=&type=`.
2. `DamageIncidentController.doGet` → `DamageincidentJpaController.findIncidents(status, type)` → one of the `SQLCommands.DAMAGE_INCIDENT_*` JPQL queries → JSON array.
3. "New incident" calls `POST /api/v1/damage-incidents/create`; `handleCreate` validates (description/severity/estimatedCost always required; `bookingId` required for `vehicle` only) and persists with `status=open`.
4. "Resolve" calls `PUT /api/v1/damage-incidents/{id}/resolve` with `{ note, finalCost?, chargeMethod? }`; `resolveIncident(...)` flips `open → resolved`, stamps `resolvedAt`, records `reviewedBy`, and writes an audit row.

**Escalation path A — Customer Report Issue (staff or manager)**

1. Customer creates an issue (`POST /api/v1/customer/issues`), e.g. `issueType = vehicle_damage` or `facility_problem`.
2. Staff/manager opens `/staff/issues`, opens the issue, and clicks **Escalate to damage incident** (visible for manager/staff when a booking/pass session exists).
3. `POST /api/v1/staff/issues/escalate/{id}` → `handleEscalate` builds a `vehicle` incident with `source_type=customer_issue`, `source_id=issueId`, `status=open`, then sets the issue to `escalated` with a staff note referencing the new incident number.

**Escalation path B — Customer Feedback (manager)**

1. Customer submits feedback (`POST /api/feedback`), e.g. `feedbackType = Facility Condition`.
2. Manager opens `/admin/customer-feedback`, opens the feedback, and clicks **Escalate to damage incident**.
3. `POST /api/feedback/{id}/escalate` → `handleFeedbackEscalate` builds an `infrastructure` incident with `source_type=feedback`, `source_id=feedbackId`, `bookingId=null`, `status=open`, then sets the feedback to `escalated` with a staff note referencing the new incident number.

### 2.3 Role enforcement

- `DamageIncidentController` now calls `AuthUtils.requireRole(..., "manager", "staff")` for both read/write — attendants get HTTP 403.
- `FeedbackAPIController.handleFeedbackEscalate` calls `AuthUtils.requireRole(..., "manager")` — staff get HTTP 403.
- Frontend hides the Damage Incidents tab from attendants and hides the feedback escalation control from non-managers, matching the backend.

---

## 3. How to test

### 3.0 Prerequisites

1. Run the migration against the dev DB:
   ```sql
   -- in SQL Server Management Studio / sqlcmd
   :r database\2026-08-18_damage_incident_3state_merge.sql
   ```
   Verify: `SELECT DISTINCT status FROM dbo.Damage_incident;` returns only `open`/`resolved`.
2. Start the backend (Java servlets / Tomcat) and the frontend (`npm run dev` in `SmartParking/`).

### 3.1 As a customer

**Report an issue that can be escalated later**

1. Log in as a customer and go to **Report Issue** (`/customer/issues`).
2. Pick a booking (or monthly pass) and submit an issue with type **"Damage / incident on vehicle"** (or "Facility / safety problem") and a description, e.g. "My car door was scratched."
3. You should see the issue appear in your issue list with a confirmation email (best effort).

**Submit feedback that can be escalated later**

1. Go to **Feedback** (`/customer/feedback`).
2. Fill the form with type **"Facility Condition"**, e.g. "Broken glass near the stairwell on level B1."
3. Submit. You should see a success confirmation.

> Expected customer-side result: no customer UI references damage incidents — customers only create the source reports. Escalation happens on the staff/manager side.

### 3.2 As staff (manager or staff account)

**View and filter the Damage Incidents tab**

1. Log in as a **staff** or **manager** account.
2. Open **Customer Issues** (`/staff/issues`). You should see two tabs: **Issues** and **Damage Incidents**.
3. Switch to **Damage Incidents**, and use the **Status** (`open/resolved`) and **Type** (`vehicle/infrastructure`) filters.
   - As an **attendant**, the **Damage Incidents** tab must **not** appear.

**Escalate a customer report issue → vehicle incident**

1. In the **Issues** tab, open a booking/pass-anchored issue.
2. Click **Escalate to damage incident**.
3. The issue status should become **Escalated**, and a new **vehicle** incident should appear in the **Damage Incidents** tab with source **"From issue #N"**.

**Resolve an incident (open → resolved)**

1. Open any `open` incident.
2. Fill the internal note (e.g. "Repaired, invoiced customer"), optional final charge and charge method, and click **Resolve**.
3. The incident should flip to **Resolved** (green badge) with `resolvedAt` set. Trying to resolve it again returns a conflict error.

**Create an incident manually**

1. In the **Damage Incidents** tab click **New incident**.
2. Choose **Vehicle** (enter a booking #) or **Infrastructure** (no booking).
3. Fill severity, estimated cost, and description; submit. The new `open` incident should appear in the list.

### 3.3 As manager (feedback escalation)

1. Log in as a **manager** account.
2. Open **Customer Feedback** (`/admin/customer-feedback`).
3. Open a feedback with type **"Facility Condition"**.
4. In the modal, the **"Escalate to damage incident"** section should be visible (it is hidden for staff).
5. Click it, set severity/estimated cost/description, and confirm.
6. The feedback should become **Escalated**, and a new **infrastructure** incident should appear in **Customer Issues → Damage Incidents** with source **"From feedback #N"**.

### 3.4 Regression checks

- Ordinary issue **reply / resolve / close** and **check-out / relocate** still work in the Issues tab.
- Feedback list filters and read-only detail still work.
- Role checks: attendant cannot see the Damage Incidents tab or call its API (403); staff cannot escalate feedback (403); customer cannot call staff endpoints (401/403).
- Audit log contains `DAMAGE_INCIDENT_CREATED`, `DAMAGE_INCIDENT_RESOLVED`, `CUSTOMER_ISSUE_ESCALATED`, and `FEEDBACK_ESCALATED` entries.

---

## 4. Build verification notes

- **Backend:** all changed `.java` files were checked through the Java language server compiler — no errors reported (the two pre-existing warnings in `FeedbackAPIController` were removed as part of this work).
- **Frontend:** the changed `.tsx` files report no TypeScript errors.
- ⚠️ `npm run build` currently fails in the workspace due to **pre-existing, unrelated** type errors in `SmartParking/src/pages/customer/MyPassesPage.tsx` (`getPlateRule(...)` expects `string` but receives `number`). This file was not modified by this change and its failure predates this implementation.
