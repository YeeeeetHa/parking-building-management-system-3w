# Damage Incident Merge with Report Issue & Customer Feedback

> **Status:** Draft plan
> **Date:** 2026-08-18
> **Scope:** Merge the existing Damage Incident feature with the Customer "Report Issue" track and the Customer Feedback track, and simplify the Damage Incident lifecycle to 2 states (**Open → Resolved**) usable by **Staff** and **Manager**.

---

## 1. Current State of Project

### 1.1 Stack

| Layer | Technology |
|---|---|
| Backend | Java servlets (`@WebServlet`), EclipseLink JPA, MS SQL Server. No Spring. |
| Frontend | React + TypeScript + Vite in `SmartParking/` (Bootstrap UI). |
| Routing | React Router; role-guarded with `ProtectedRoute`. |
| DB migration | Idempotent `.sql` scripts under `database/`. |

### 1.2 Existing Damage Incident flow

**Table:** `dbo.Damage_incident` (created by `database/outdated/2026-07-15_damage_incident_workflow.sql`, folded into `MainParkingDB.sql`).

| Column | Notes |
|---|---|
| `damage_incident_id` | PK identity |
| `booking_id` | **NOT NULL** FK → `Booking` |
| `ticket_id` | nullable FK → `Ticket` |
| `staff_id` | NOT NULL FK → `Staff` (reporter) |
| `customer_name`, `customer_phone`, `license_plate` | vehicle-oriented |
| `incident_description` | NOT NULL |
| `estimated_cost` | NOT NULL decimal |
| `damage_severity` | NOT NULL varchar |
| `photo_urls` | nullable |
| `status` | default `'submitted'` |
| `reviewed_by`, `review_note` | manager review |
| `final_charge_amount`, `charge_method` | charge settlement |
| `created_at`, `updated_at`, `resolved_at` | timestamps |

**Entity:** `src/java/dto/Damageincident.java`

**DAO:** `src/java/dao/DamageincidentJpaController.java`

| Method | Behavior |
|---|---|
| `createIncident()` | sets `status = "submitted"`, persists |
| `findIncidents(status)` | list all / by status, newest first (`SQLCommands.DAMAGE_INCIDENT_LIST*`) |
| `findDamageincident(id)` | load one |
| `approveIncident()` | `submitted → approved` (sets `finalChargeAmount`) |
| `rejectIncident()` | `submitted → rejected` (sets `resolvedAt`) |
| `chargeIncident()` | `approved → charged` (sets `resolvedAt`, `chargeMethod`) |

**Current status machine:** `submitted → approved → charged`, plus `submitted → rejected`.

**Controller:** `src/java/controller/issue/DamageIncidentController.java`

| Endpoint | Auth | Action |
|---|---|---|
| `GET  /api/v1/damage-incidents/list` (or `/`) | manager, staff, **attendant** | list, optional `?status=` |
| `GET  /api/v1/damage-incidents/{id}` | manager, staff, attendant | one incident |
| `POST /api/v1/damage-incidents/create` | manager, staff, attendant | create |
| `PUT  /api/v1/damage-incidents/{id}/approve` | **manager only** | approve |
| `PUT  /api/v1/damage-incidents/{id}/reject` | manager only | reject |
| `PUT  /api/v1/damage-incidents/{id}/charge` | manager only | charge |

**Frontend:** none. No React page/component consumes `/api/v1/damage-incidents/*` today (verified by search — zero frontend references).

### 1.3 Existing Customer "Report Issue" flow

**Table:** `dbo.Customer_issue` (created by `database/outdated/2026-08-13_customer_issue.sql`).

- Issue types: `forgot_slot`, `lost_ticket`, `vehicle_damage`, `wrong_fee`, `occupied_slot`, `facility_problem`, `other`.
- Statuses: `open`, `in_progress`, `resolved`, `closed`, `escalated` (DB CHECK constraint).
- Priorities: `low`, `medium`, `high`, `critical`.
- Anchor rule (DB CHECK): must link to `booking_id` **or** `pass_id`.

**Entity:** `src/java/dto/Customerissue.java`
**DAO:** `src/java/dao/CustomerIssueJpaController.java` (`createIssue`, `findAllIssues`, `findIssuesByCustomerId`, `findIssue`, `findLatestTicketByBookingId`, `updateIssue`).

**Controller:** `src/java/controller/issue/CustomerIssueAPIController.java`

| Endpoint | Auth | Purpose |
|---|---|---|
| `GET  /api/v1/customer/issues` | customer | own issues |
| `POST /api/v1/customer/issues` | customer | create issue (booking or pass) |
| `GET  /api/v1/customer/issues/{id}` | customer | one issue |
| `GET  /api/v1/staff/issues` | manager/staff/attendant | staff queue + filters |
| `PUT  /api/v1/staff/issues/{id}` | manager/staff/attendant | update status/reply/note |
| `POST /api/v1/staff/issues/{id}/resolve` | manager/staff/attendant | resolve |
| `POST /api/v1/staff/issues/{id}/close` | manager/staff/attendant | close |
| `POST /api/v1/staff/issues/{id}/escalate` | **manager/staff** | escalate → Damage_incident |

**Important — escalation already exists.** `handleEscalate(...)` in `CustomerIssueAPIController`:
- requires a booking anchor (`bookingId != null`),
- builds a `Damageincident` with `status = "submitted"` and persists it,
- sets the issue `status = "escalated"` + `staffNote = "Escalated to damage incident #N"`,
- writes an audit record.

**Frontend:** `SmartParking/src/pages/staff/CustomerIssuesPage.tsx` (route `/staff/issues`, roles manager/staff/attendant).
- Single "Customer Issues" table + detail modal.
- Detail modal already has an **"Escalate to damage incident"** button (visible when `role ∈ {manager, staff}` and a booking session exists). It posts `{ description, severity: 'medium', estimatedCost: 0 }`.
- Customer side: `SmartParking/src/pages/customer/ReportIssuePage.tsx` (route `/customer/issues`) renders a "Report Issue" button per booking/pass.

### 1.4 Existing Customer Feedback flow

**Table:** `dbo.Feedback`

- Feedback types (frontend constants): `Suggestion`, `Staff Conduct`, `Facility Condition`, `Other`.
- Severity auto-computed server-side: `Low / Medium / High / Critical` (keyword-driven).
- Initial status: `pending`. No DB CHECK constraint on status.

**Entity:** `src/java/dto/Feedback.java`
**DAO:** `src/java/dao/FeedbackJpaController.java` (`createFeedback`, `findFeedbackEntities`, `findFeedbackByCustomerId`, `updateFeedbackStatus`).
**Controller:** `src/java/controller/feedback/FeedbackAPIController.java`

| Endpoint | Auth | Purpose |
|---|---|---|
| `POST /api/feedback` | public or customer | submit feedback (multipart, attachments) |
| `GET  /api/feedback` | customer (own) or manager/staff | list + filters |
| `PUT  /api/feedback` | manager/staff | update status/note |

**Frontend:**
- Customer: `SmartParking/src/pages/customer/FeedbackPage.tsx` (`/customer/feedback`) — submits feedback.
- Manager: `SmartParking/src/pages/admin/CustomerFeedbackPage.tsx` (`/admin/customer-feedback`, roles manager/staff) — list + read-only detail modal.
  - **No escalation button** and no status-update UI wired in the modal today (the backend `PUT /api/feedback` exists but is unused by this page).

### 1.5 Navigation & routing

- `SmartParking/src/pages/admin/adminShared.tsx` defines `navItems` / `staffNavItems`.
  - "Customer Issues" → `/staff/issues` (nav entry shown to manager for admin nav; manager/staff/attendant for staff nav).
  - "Customer Feedback" → `/admin/customer-feedback` (manager/staff).
- `SmartParking/src/App.tsx`: `/staff/issues` guarded by `['manager','staff','attendant']`; `/admin/customer-feedback` guarded by `['manager','staff']`.

### 1.6 Gap analysis (current vs. goal)

| # | Gap | Impact |
|---|---|---|
| 1 | Damage Incident status machine is `submitted/approved/charged/rejected`, **not** the simplified 2 states `Open → Resolved`. | Cannot match the requested lifecycle. |
| 2 | Damage incident has **no frontend UI** and no tab inside the Customer Issues page. | Staff/manager cannot see or act on incidents. |
| 3 | State transitions (`approve/charge`) are **manager-only**; the goal requires **staff or manager** to resolve incidents. | Role gap. |
| 4 | Damage incident is purely vehicle/booking-oriented (`booking_id NOT NULL`, license plate, ticket). | Cannot represent **infrastructure** damage escalated from feedback. |
| 5 | No back-reference from `Damage_incident` to the originating `Customer_issue` or `Feedback`. | Cannot trace "which report/feedback created this incident". |
| 6 | Feedback flow has **no escalation** to Damage Incident. | Second escalation path in the goal is missing. |
| 7 | Customer Issues page is a single table, no "Damage Incidents" tab. | Requested tab UI is missing. |
| 8 | Issue escalation still writes legacy status `"submitted"`. | Will break after the status refactor. |

---

## 2. Implementation Plan

### 2.1 Target workflows

#### 2.1.1 Damage Incident — simplified 2-state lifecycle

```mermaid
stateDiagram-v2
    [*] --> Open : create (manual / issue escalation / feedback escalation)
    Open --> Resolved : resolve (staff or manager)
    Resolved --> [*]
```

Canonical states (lowercase, matching existing convention):

| State | Meaning | Entered by |
|---|---|---|
| `open` | Incident reported and being handled by staff/manager (verification and handling are folded into one state) | create |
| `resolved` | Incident is fully resolved (optionally with final charge + note) | `resolve` |

> **Why only 2 states?** Both escalation paths (report issue and feedback) end in the same place: staff/manager verify the report and work on it until done. A separate "Confirming" then "Processing" stage adds an extra transition with little operational value here, so folding them into a single `open` state removes one state and two transitions while staying realistic.
>
> False reports are closed by resolving them with a `review_note` such as "unfounded / duplicate". If rejections ever need to be tracked separately, an optional terminal `rejected` state reachable from `open` can be added later without changing the rest of the design.

#### 2.1.2 Escalation path A — Customer Report Issue

```mermaid
flowchart LR
    A[Customer clicks Report Issue on a ticket/booking] --> B[Customer submits issue, issueType may be vehicle_damage/facility_problem]
    B --> C[Staff/Manager open Customer Issues queue]
    C --> D{Is it a real damage case?}
    D -- No --> E[Reply / resolve / close issue as usual]
    D -- Yes --> F[Staff/Manager click Escalate to damage incident]
    F --> G[Damage_incident created: damageType=vehicle, source=issue, status=open]
    G --> H[Issue status -> escalated, staffNote records incident #]
```

- Already 90% implemented in `CustomerIssueAPIController.handleEscalate` — only the created status and new `source`/`damageType` fields need updating (see §2.3).

#### 2.1.3 Escalation path B — Customer Feedback (infrastructure)

```mermaid
flowchart LR
    A[Customer submits feedback, type = Facility Condition] --> B[Feedback stored: status=pending, severity auto-computed]
    B --> C[Manager opens Customer Feedback page]
    C --> D{Is it infrastructure damage?}
    D -- No --> E[Manager updates status/note, closes feedback]
    D -- Yes --> F[Manager clicks Escalate to damage incident]
    F --> G[Damage_incident created: damageType=infrastructure, source=feedback, status=open]
    G --> H[Feedback status -> escalated, staffNote records incident #]
```

- This is **new** — requires a backend escalation endpoint and a frontend button (see §2.3 / §2.4).

### 2.2 Database changes

New idempotent migration file: **`database/2026-08-18_damage_incident_3state_merge.sql`**

1. **Add classification columns to `dbo.Damage_incident`:**

| Column | Type | Notes |
|---|---|---|
| `damage_type` | `VARCHAR(20) NOT NULL` | `'vehicle'` (default) or `'infrastructure'` |
| `source_type` | `VARCHAR(20) NULL` | `'manual'`, `'customer_issue'`, `'feedback'` |
| `source_id` | `INT NULL` | FK id of the source row (issue or feedback id) |

2. **Make `booking_id` nullable** (infrastructure/feedback incidents have no booking):

```sql
ALTER TABLE dbo.Damage_incident ALTER COLUMN booking_id INT NULL;
```

3. **Update default & add status CHECK:**

```sql
ALTER TABLE dbo.Damage_incident DROP CONSTRAINT DF_DamageIncident_status; -- if present
ALTER TABLE dbo.Damage_incident ADD CONSTRAINT DF_DamageIncident_status DEFAULT ('open') FOR status;
ALTER TABLE dbo.Damage_incident WITH CHECK ADD CONSTRAINT CK_DamageIncident_status
    CHECK (status IN ('open','resolved'));
```

4. **Migrate legacy status values:**

```sql
UPDATE dbo.Damage_incident SET status = 'open'     WHERE status IN ('submitted','approved');
UPDATE dbo.Damage_incident SET status = 'resolved' WHERE status IN ('charged','rejected');
UPDATE dbo.Damage_incident SET damage_type = 'vehicle', source_type = 'manual' WHERE damage_type IS NULL;
```

5. **Optional indexes** for queue filtering:
   - `IX_DamageIncident_damageType` on `(damage_type, status, created_at DESC)`.

> Backfill `source_type = 'manual'` for legacy rows keeps them filterable without inventing fake source ids.

### 2.3 Backend changes

#### 2.3.1 `src/java/dto/Damageincident.java`

Add fields + getters/setters:

```java
@Column(name = "damage_type")    private String damageType;    // vehicle | infrastructure
@Column(name = "source_type")    private String sourceType;    // manual | customer_issue | feedback
@Column(name = "source_id")      private Integer sourceId;
```

#### 2.3.2 `src/java/dao/DamageincidentJpaController.java`

- `createIncident(...)`: default `status = "open"`; default `damageType = "vehicle"` when null.
- Replace the 3 review methods with a single transition:

| New DAO method | Transition | Side effects |
|---|---|---|
| `resolveIncident(id, staffId, note, finalChargeAmount, chargeMethod)` | `open → resolved` | sets `reviewedBy`, `reviewNote`, `finalChargeAmount`, `chargeMethod`, `resolvedAt`, `updatedAt` |

- Returns `false` (→ HTTP 409) when the incident is not in the `open` state.
- `findIncidents(status)`: keep, and add `findIncidents(status, damageType)` using a new query in `SQLCommands`.

#### 2.3.3 `src/java/constants/SQLCommands.java`

- Add `DAMAGE_INCIDENT_LIST_BY_STATUS_TYPE`:

```java
"SELECT d FROM Damageincident d WHERE LOWER(d.status) = LOWER(:status) AND LOWER(d.damageType) = LOWER(:damageType) ORDER BY d.createdAt DESC"
```

- Optionally add `DAMAGE_INCIDENT_LIST_BY_TYPE` for "all statuses, one type".

#### 2.3.4 `src/java/controller/issue/DamageIncidentController.java`

- **Role change:** restrict `GET`/`POST`/`PUT` to `manager` and `staff` (remove `attendant`) to match the requested tab visibility.
- **Action rename** (`doPut`):

| New endpoint | Old endpoint | Body |
|---|---|---|
| `PUT /api/v1/damage-incidents/{id}/resolve` | (was `approve` + `charge`) | `{ note, finalCost?, chargeMethod? }` |

- **`handleCreate`:** accept `damageType`, `sourceType`, `sourceId`; make `bookingId` optional (required only when `damageType = 'vehicle'`). Keep validation: description + severity + estimatedCost required.
- **`itemJson`:** add `damageType`, `sourceType`, `sourceId` fields (`reviewNote` already exists).
- **`doGet`:** accept `?type=` in addition to `?status=`.
- Keep audit logging with the new action name (`DAMAGE_INCIDENT_RESOLVED`).

#### 2.3.5 `src/java/controller/issue/CustomerIssueAPIController.java`

In `handleEscalate(...)`:
- set `damageType = "vehicle"`, `sourceType = "customer_issue"`, `sourceId = issueId`;
- set `status = "open"` (not `"submitted"`);
- keep the rule that booking-anchored issues are escalated; for pass-anchored issues, create the incident with `bookingId = null` and pull `licensePlate` from the pass (small enhancement so pass reports can escalate too).

#### 2.3.6 Feedback escalation (new)

Add to `src/java/controller/feedback/FeedbackAPIController.java`:

- `POST /api/feedback/{id}/escalate` (auth: **manager only**).
- Body: `{ severity?, estimatedCost?, description? }`.
- Logic:
  1. Load feedback; 404 if missing.
  2. Build `Damageincident` with:
     - `damageType = "infrastructure"`, `sourceType = "feedback"`, `sourceId = feedbackId`,
     - `bookingId = null`, `ticketId = null`, `staffId = manager`,
     - `customerName/phone = feedback.customerName/phone`, `licensePlate = feedback.licensePlate`,
     - `incidentDescription` from body or feedback content,
     - `damageSeverity` from body or feedback severity (lowercased),
     - `estimatedCost` from body or zero,
     - `status = "open"`.
  3. Persist via `DamageincidentJpaController.createIncident`.
  4. Update feedback: `status = "escalated"`, `staffNote = "Escalated to damage incident #N"`, `handledBy = manager`.
  5. Audit: `FEEDBACK_ESCALATED`.
  6. Return `{ success, damageIncidentId }`.

#### 2.3.7 `src/java/dao/FeedbackJpaController.java`

- Reuse `updateFeedbackStatus(...)` with status `"escalated"` (no DB CHECK on Feedback status, so no migration needed). No new method required unless a dedicated `markEscalated` is preferred for clarity.

### 2.4 Frontend changes

#### 2.4.1 Tabbed "Customer Issues" page (`SmartParking/src/pages/staff/CustomerIssuesPage.tsx`)

- Wrap the page content in a tab switcher:

| Tab | Visible to | Content |
|---|---|---|
| **Issues** | manager, staff, attendant | existing table + detail modal (unchanged) |
| **Damage Incidents** | **manager, staff only** | new `DamageIncidentsTab` |

- Implement with local state `activeTab`; render the Damage Incidents tab only when `role ∈ {manager, staff}` (using `readSession().role`, same pattern as the existing `canEscalate` flag).

#### 2.4.2 New `SmartParking/src/pages/staff/DamageIncidentsTab.tsx`

- **Types:** mirror the backend `itemJson` (add `damageType`, `sourceType`, `sourceId`).
- **List:** `GET /api/v1/damage-incidents/list?status=&type=` with filter selects for status (`open/resolved`) and type (`vehicle/infrastructure`).
- **Status badge mapping:**
  - `open` → amber (`bi-hourglass-split`)
  - `resolved` → green (`bi-check-circle`)
- **Detail modal:**
  - Show description, type badge, severity, estimated cost, final charge, customer/plate, source ("From issue #X" / "From feedback #Y" / "Manual"), timestamps, photo URLs.
  - Action buttons driven by state:
    - `open` → **Resolve** (POST `.../{id}/resolve` with note + final cost + charge method).
- **"New incident" button** (manual create) → modal → `POST /api/v1/damage-incidents/create` with `damageType` selector (vehicle/infrastructure), bookingId (vehicle only), description, severity, estimatedCost.

#### 2.4.3 Feedback page escalation (`SmartParking/src/pages/admin/CustomerFeedbackPage.tsx`)

- In the detail modal footer, add **"Escalate to damage incident"** button:
  - visible only for `role === 'manager'`;
  - opens a small inline form (severity select + estimated cost + optional description);
  - calls `POST /api/feedback/{feedbackId}/escalate`;
  - on success, closes modal, shows a toast, and reloads the list.
- (Optional but realistic) add a minimal status update control (`Resolve` / `Note`) reusing the existing `PUT /api/feedback`, since the backend endpoint is already implemented but unused.

#### 2.4.4 Shared helpers (optional)

- Add `statusBadge` / `priorityBadge` helpers for damage statuses in `SmartParking/src/components/StatusBadge.tsx` or inline in the new tab (prefer inline to keep the change local, matching current style).

### 2.5 API contract summary

| Method | Path | Auth | Purpose |
|---|---|---|---|
| GET | `/api/v1/damage-incidents/list?status=&type=` | manager, staff | list/filter incidents |
| GET | `/api/v1/damage-incidents/{id}` | manager, staff | one incident |
| POST | `/api/v1/damage-incidents/create` | manager, staff | create (manual) |
| PUT | `/api/v1/damage-incidents/{id}/resolve` | manager, staff | `open → resolved` |
| POST | `/api/v1/staff/issues/{id}/escalate` | manager, staff | issue → incident (already exists, update status) |
| POST | `/api/feedback/{id}/escalate` | manager | feedback → infrastructure incident (new) |

### 2.6 Role matrix

| Action | Customer | Attendant | Staff | Manager |
|---|---|---|---|---|
| Report issue / feedback | ✅ | — | — | — |
| View Customer Issues tab | — | ✅ | ✅ | ✅ |
| View Damage Incidents tab | — | ❌ | ✅ | ✅ |
| Create / resolve damage incident | — | ❌ | ✅ | ✅ |
| Escalate issue → incident | — | ❌ | ✅ | ✅ |
| Escalate feedback → incident | — | ❌ | ❌ | ✅ |

---

## 3. Implementation Phase

### Phase 0 — Database migration
- [ ] Create `database/2026-08-18_damage_incident_3state_merge.sql` (columns, nullable `booking_id`, CHECK + default, legacy status backfill, index).
- [ ] Run against dev DB; verify existing rows survive and map correctly.
- **Acceptance:** `SELECT DISTINCT status FROM Damage_incident` returns only `open/resolved`.

### Phase 1 — Backend: 2-state refactor
- [ ] `dto/Damageincident.java` — add 4 fields + accessors.
- [ ] `dao/DamageincidentJpaController.java` — single `resolve` transition, `open` default.
- [ ] `constants/SQLCommands.java` — add type-filtered queries.
- [ ] `controller/issue/DamageIncidentController.java` — role restriction (manager/staff), single `resolve` action, new fields in create + JSON, `?type=` filter.
- **Acceptance:** Postman/curl confirms the state machine (`open → resolve`, resolving a non-open incident → 409) and role rejection for attendant.

### Phase 2 — Backend: escalation endpoints
- [ ] `CustomerIssueAPIController.handleEscalate` — set `damageType/sourceType/sourceId/status=open`; support pass-anchored escalation.
- [ ] `FeedbackAPIController` — add `POST /api/feedback/{id}/escalate` (manager only) + audit.
- [ ] Audit-log actions updated for new names.
- **Acceptance:** escalating an issue creates an `open` vehicle incident and flips the issue to `escalated`; escalating feedback creates an `open` infrastructure incident and flips feedback to `escalated`.

### Phase 3 — Frontend: Damage Incidents tab
- [ ] New `SmartParking/src/pages/staff/DamageIncidentsTab.tsx` (list, filters, detail modal, create modal, state buttons).
- [ ] `CustomerIssuesPage.tsx` — add tab switcher; show Damage Incidents tab only for manager/staff.
- **Acceptance:** staff/manager can list, filter, create, and resolve incidents from the tab; attendant never sees the tab.

### Phase 4 — Frontend: Feedback escalation UI
- [ ] `CustomerFeedbackPage.tsx` — add manager-only "Escalate to damage incident" button + inline severity/cost form; reload list after success.
- [ ] (Optional) wire the existing `PUT /api/feedback` into a status/note control.
- **Acceptance:** manager escalates a "Facility Condition" feedback → new infrastructure incident appears in the Damage Incidents tab with "From feedback #N".

### Phase 5 — QA & regression
- [ ] Full end-to-end: customer report issue → staff escalate → incident resolve.
- [ ] Full end-to-end: customer feedback → manager escalate → incident resolve.
- [ ] Regression: ordinary issue resolve/close, feedback list filters, roles (attendant, staff, manager) permissions.
- [ ] Build check: `npm run build` in `SmartParking/`; backend compile; audit-log sanity.
- **Acceptance:** both escalation paths and the 2-state lifecycle work; no permission leaks; existing issue/feedback flows unchanged.
