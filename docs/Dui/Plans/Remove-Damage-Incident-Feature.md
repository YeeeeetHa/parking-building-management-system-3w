# Remove Damage Incident Feature — Plan

> Status: **Ready to implement**
> Date: 2026-08-19
> Goal: The "Damage Incident" feature is no longer needed. Remove it completely from the database, backend, frontend, and documentation.

---

## 1. What the feature is

The Damage Incident feature is a manager/staff workflow for recording, reviewing, and resolving parking damage reports (vehicle or infrastructure). It is a **separate domain** from the Customer Issue feature, with its own table, DTO, DAO, servlet, and React tab.

The feature spans:

| Layer | Artifacts |
|-------|-----------|
| Database | `dbo.Damage_incident` table + `Payment.damage_incident_id` FK |
| Backend | `dto.Damageincident`, `dao.DamageincidentJpaController`, `controller.issue.DamageIncidentController`, 2 escalation controllers, SQL constants, JPA factory wiring, audit helper |
| Frontend | `DamageIncidentsTab.tsx` + the "Damage Incidents" tab and two "Escalate to damage incident" buttons |
| Docs | API map, role guard, Postman, ERD, README, feature-specific plan/implementation docs |

### Important — what is NOT being removed

`vehicle_damage` is also a **Customer Issue** type (`CustomerIssueSupport.ISSUE_TYPES`). The Customer Issue feature is a different domain and stays untouched:

- Backend: `controller.issue.CustomerIssueSupport` (incl. `vehicle_damage` label/priority), `CustomerIssue*` controllers/DAO/DTO.
- Frontend: `ReportIssuePage.tsx`, `MyBookingsPassesPage.tsx`, `FeedbackPage.tsx` — the "Damage / incident on my vehicle" option.
- `RefundExceptionsPage.tsx` "Property damage" refund category, `CustomerManagementPage.tsx` "lockout incidents", `PrivacyPolicyPage.tsx` generic "investigate incidents" wording, `HomePage.tsx` "Incident Reports".

Only the **formal `Damage_incident` record workflow** is removed.

---

## 2. Database changes

### 2.1 Files to edit

| File | Change |
|------|--------|
| `database/db/MainParkingDB.sql` | Delete section **17c** `CREATE TABLE [dbo].[Damage_incident]` (table, `CK_DamageIncident_status` CHECK, `IX_DamageIncident_damageType` index). Delete the `Payment.damage_incident_id` column + `FK_Payment_DamageIncident` FK block after section 17e. |
| `database/db/MainParkingDB_SeedData.sql` | Delete line 34: `IF OBJECT_ID('dbo.Damage_incident', 'U') IS NOT NULL BEGIN DELETE FROM dbo.Damage_incident; DBCC CHECKIDENT ('dbo.Damage_incident', RESEED, 0); END` |
| `database/db/2026-08-19_remove_customer_phone.sql` | Delete the trailing `Damage_incident.customer_phone` drop block (lines ~38–41) — the table no longer exists. |

### 2.2 New migration file (add)

Create `database/db/2026-08-19_remove_damage_incident.sql` — idempotent, drop in dependency order (FK → column → constraints → table):

```sql
-- 2026-08-19: Remove Damage Incident feature
-- Drops the Payment FK/column first, then the Damage_incident table.

-- 1. Drop the Payment linkage
IF EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_Payment_DamageIncident'
           AND parent_object_id = OBJECT_ID('dbo.Payment'))
    ALTER TABLE dbo.Payment DROP CONSTRAINT FK_Payment_DamageIncident;
GO

IF COL_LENGTH('dbo.Payment', 'damage_incident_id') IS NOT NULL
    ALTER TABLE dbo.Payment DROP COLUMN damage_incident_id;
GO

-- 2. Drop the table (constraints + indexes are dropped with it)
IF OBJECT_ID('dbo.Damage_incident', 'U') IS NOT NULL
    DROP TABLE dbo.Damage_incident;
GO
```

### 2.3 Outdated migrations (leave as historical archive)

- `database/outdated/2026-07-15_damage_incident_workflow.sql` — keep (archive only, no longer run).
- `database/outdated/2026-08-18_damage_incident_3state_merge.sql` — keep (archive only).

---

## 3. Backend (Java) changes

### 3.1 Delete entire files

| File | Reason |
|------|--------|
| `src/java/dto/Damageincident.java` | JPA entity mapped to `Damage_incident` |
| `src/java/dao/DamageincidentJpaController.java` | DAO (`createIncident`, `findIncidents`, `findDamageincident`, `resolveIncident`) |
| `src/java/controller/issue/DamageIncidentController.java` | `GET/POST/PUT /api/v1/damage-incidents/*` |
| `src/java/controller/issue/StaffIssueEscalateController.java` | `POST /api/v1/staff/issues/escalate/{id}` → creates a `Damageincident` |
| `src/java/controller/feedback/FeedbackEscalateController.java` | `POST /api/feedback/{id}/escalate` → creates a `Damageincident` |

> Note: `FeedbackEscalateController` only implements the escalate action; the normal feedback list/update API is served by `FeedbackAPIController`, which is unaffected.

### 3.2 Edit files

| File | Change |
|------|--------|
| `src/java/constants/SQLCommands.java` | Delete the whole `// DamageIncidentController` block (~lines 195–250): `DAMAGE_INCIDENT_LIST`, `DAMAGE_INCIDENT_LIST_BY_STATUS`, `DAMAGE_INCIDENT_LIST_BY_STATUS_TYPE`, `DAMAGE_INCIDENT_LIST_BY_TYPE`, `INSERT_DAMAGE_INCIDENT_AUDIT`. |
| `src/java/dao/AuditlogJpaController.java` | Delete method `recordDamageIncident(Integer, String, String, String, String)` (~lines 209–223). Keep `record(...)` (booking audit) and `recordWithQuery(...)`. |
| `src/java/utils/JpaFactory.java` | Remove `import dao.DamageincidentJpaController;`, the `damageincidentController` field, its `damageincidentController = null;` reset in `closeAll()`, and the `getDamageincidentController()` accessor. |
| `src/conf/persistence.xml` | Remove `<class>dto.Damageincident</class>`. |
| `web/WEB-INF/classes/META-INF/persistence.xml` | Remove `<class>dto.Damageincident</class>`. |
| `build.xml` | In `-post-compile`, remove the four `DamageIncident*.class` → `Damageincident*.class` rename `<move>` blocks (the build workaround for the entity's casing is no longer needed). |

### 3.3 Files to verify but NOT change

- `src/java/controller/issue/CustomerIssueSupport.java` — `vehicle_damage` issue type stays (Customer Issue feature).
- `src/java/dto/Customerissue.java` — Javadoc mentions `vehicle_damage` as an example; stays.

---

## 4. Frontend (React) changes

### 4.1 Delete entire file

- `SmartParking/src/pages/staff/DamageIncidentsTab.tsx`

### 4.2 Edit `SmartParking/src/pages/staff/CustomerIssuesPage.tsx`

1. Remove `import DamageIncidentsTab from './DamageIncidentsTab'`.
2. Remove `canSeeIncidents` (and `canEscalate` if it becomes unused) and the `activeTab` state; the page becomes issues-only.
3. Remove the `<ul className="nav nav-tabs">` block (or keep only the single "Issues" view without tabs).
4. Remove the `{activeTab === 'incidents' && <DamageIncidentsTab />}` render.
5. Remove the "Escalate to damage incident" button (calls `/api/v1/staff/issues/escalate/{id}`).
6. Keep everything else: `vehicle_damage` label, issue statuses, checkout/relocate, reply/note — the Customer Issue workflow is unchanged.

### 4.3 Edit `SmartParking/src/pages/admin/CustomerFeedbackPage.tsx`

1. Remove `escalateToIncident` and its state: `showEscalateForm`, `escalating`, `escalateSeverity`, `escalateCost`, `escalateDescription`.
2. Remove the entire `isManager && (...)` "Damage escalation" block in the detail modal.
3. Remove the now-unused `isManager` variable if it was only used for that block.
4. Optionally reword the header subtitle "…system-generated incidents" to avoid confusion.

### 4.4 Files to verify but NOT change

- `ReportIssuePage.tsx`, `MyBookingsPassesPage.tsx` — `vehicle_damage` customer-issue option.
- `FeedbackPage.tsx` — copy pointing to Report an Issue.
- `RefundExceptionsPage.tsx` — "Property damage" refund category.
- `CustomerManagementPage.tsx`, `HomePage.tsx`, `PrivacyPolicyPage.tsx` — generic/incidental wording.

---

## 5. Documentation & reference artifacts

| File | Change |
|------|--------|
| `docs/API-to-Page-Mapping.md` | Delete **section 3 DamageIncidentController** (and renumber remaining sections if desired). |
| `docs/RoleGuardRemake.md` | Delete the two rows: `/api/v1/damage-incidents/*` (create) and (review) (~lines 457–458). |
| `docs/SmartParking.postman_collection.json` | Delete the whole "Damage Incidents" folder/request group (`GET list`, `GET by id`, `POST create`, `PUT resolve`). |
| `docs/primary_diagrams/ERD.drawio` | Delete the `Damage_incident` swimlane cells (and any edges that reference those cell ids, e.g. `w6DvQ4qyp_OxarlfB0p0-129`/`-130`). |
| `README.md` | Update/remove the note (~line 405) that says the main schema does not create `Damage_incident` and that the module is experimental. |
| `docs/Dui/Plans/Damage-Incident-Merge.md` | Delete (feature planning doc). |
| `docs/Dui/Implementation/Damage-Incident-Merge-Implementation.md` | Delete (feature implementation doc). |
| `docs/Dui/Plans/Feedback-And-Issue.md` | Optional: remove now-stale `Damage_incident` references (historical doc; may be left as-is). |
| `docs/Dui/Plans/Remove-Customer-Phone-Number.md` | Optional: remove the `Damage_incident.customer_phone` mention. |

---

## 6. Suggested execution order

```mermaid
flowchart TD
    A[1. DB migration + schema files] --> B[2. Delete backend Java files]
    B --> C[3. Edit backend wiring files]
    C --> D[4. Delete frontend DamageIncidentsTab]
    D --> E[5. Edit frontend pages]
    E --> F[6. Clean docs & reference files]
    F --> G[7. Verify: grep + build]
```

1. **Database** — add the drop migration, edit `MainParkingDB.sql`, `MainParkingDB_SeedData.sql`, `2026-08-19_remove_customer_phone.sql`.
2. **Backend** — delete the 5 Java files, then edit `SQLCommands`, `AuditlogJpaController`, `JpaFactory`, both `persistence.xml`, `build.xml`.
3. **Frontend** — delete `DamageIncidentsTab.tsx`, then edit `CustomerIssuesPage.tsx` and `CustomerFeedbackPage.tsx`.
4. **Docs** — clean the mapping, role guard, Postman, ERD, README, and feature docs.

---

## 7. Verification checklist

- [ ] `grep` (case-insensitive) for `Damageincident`, `DamageIncident`, `damage-incidents`, `Damage_incident` returns **0** results in `src/java`, `SmartParking/src`, `web`, and `database/db`.
- [ ] Backend compiles: `ant -f build.xml dist` succeeds (no missing `Damageincident` symbol errors).
- [ ] JPA boots without `dto.Damageincident` in the persistence unit.
- [ ] Frontend type-checks/builds: `npm run build` (or `tsc`) in `SmartParking/` succeeds.
- [ ] `Customer Issues` page renders the issues list with no tab, no escalate button.
- [ ] `Customer Feedback` page opens the detail modal with no "Damage escalation" block.
- [ ] `GET /api/v1/damage-incidents/list` returns 404 after redeploy (servlet removed).
- [ ] DB migration runs cleanly against a dev database (drop is idempotent).

---

## 8. Risks / notes

- **No rollback data migration** is included; dropping `dbo.Damage_incident` discards historical incident rows. If history must be preserved, export the table to a backup before running the migration.
- `StaffIssueEscalateController` and `FeedbackEscalateController` are removed **entirely** because their only function is creating damage incidents; the underlying issues/feedback features keep their normal status transitions.
- Watch for unused imports/state after frontend edits (e.g. `isManager`, `canEscalate`, `DamageIncidentsTab`) — remove them to keep `tsc` clean.
