# Feedback Flow — Status Workflow & Email Reply

> **Status:** Plan (ready for implementation)
> **Date:** 2026-08-19
> **Scope:** Customer feedback status workflow + customer email replies
> **Related record:** `docs/Dui/Implementation/Customer Feedback Remake Implementation.md`, `docs/Dui/Implementation/Feedback-And-Issue-Implementation.md`

---

## 1. Goal

Restore a full status workflow on customer feedback and make the system reply to the
customer by email at each milestone:

1. **Status** is added back to the feedback domain with four values.
2. The customer receives an **email** when:
   - their feedback is submitted (receipt with the submitted info + attachments),
   - a manager starts working on it (status → Processing),
   - the feedback is resolved (Confirmed or Rejected, with the manager's reply).
3. Once a feedback reaches **Confirmed** or **Rejected**, it can no longer be edited.

---

## 2. Scan findings — current state

### 2.1 What already exists

| Layer | File | Current state |
|---|---|---|
| DB schema | `database/db/MainParkingDB.sql` (table `Feedback`) | `status varchar(20) NOT NULL DEFAULT 'pending'`; `staff_note`, `severity`, `handled_by_staff_id`, `resolved_at`, `updated_at` already present |
| DB schema | `database/db/MainParkingDB.sql` (table `FeedbackAttachment`) | Attachment metadata table exists (FK cascade) |
| Seed data | `database/db/MainParkingDB_SeedData.sql` | 8 samples using legacy statuses `pending`, `in_progress`, `resolved` |
| Entity | `src/java/dto/Feedback.java` | Has `status`, `staffNote`, `severity`, `handledBy`, `resolvedAt`, `updatedAt`, transient `attachments` |
| Entity | `src/java/dto/FeedbackAttachment.java` | Complete |
| DAO | `src/java/dao/FeedbackJpaController.java` | `createFeedback()` (sets `"pending"`), `updateFeedbackStatus(...)` exists but is currently unused; sets `resolvedAt` only for `"resolved"` |
| DAO | `src/java/dao/FeedbackAttachmentJpaController.java` | `create()`, `findByFeedbackId()` |
| Controller | `src/java/controller/feedback/FeedbackAPIController.java` | `POST` (submit, sets `"pending"`), `GET` (customer-own / staff-all with filters). **No `PUT`** — staff page is read-only. `doOptions` allows `GET, POST, OPTIONS` only |
| Email | `src/java/utils/GmailNotifier.java` | `sendFeedbackConfirmation(Feedback)` exists (plain text, **no attachment list**, no license plate). `sendFeedbackResponse` was **removed** earlier |
| Email core | `src/java/utils/EmailService.java` | `sendPlainText(...)`, `sendHtml(...)` |
| Admin UI | `SmartParking/src/pages/admin/CustomerFeedbackPage.tsx` | Read-only list + detail modal. Table has **no Status column**; modal has **no action buttons** (only Close) |
| Customer UI | `SmartParking/src/pages/customer/FeedbackPage.tsx` | Submit form (guest + auth) with attachments |
| Customer UI | `SmartParking/src/pages/customer/CustomerDashboardPage.tsx` | Feedback tab shows `status` badge + `staffNote` response column (legacy badge mapping) |
| Shared UI | `SmartParking/src/components/StatusBadge.tsx` | Reusable badge component (currently unused by feedback pages) |
| Auth | `src/java/filter/ApiAuthFilter.java` | Only guards `/api/v1/*`; `/api/feedback` is **not** affected — controller does its own auth |

### 2.2 Gaps to close

- `POST` hard-codes `"pending"` — must become `Open`.
- No `PUT /api/feedback` — must be added to drive the workflow.
- No status column/badges or action controls in the admin page.
- Confirmation email does not mention attachments.
- No "processing" and no "resolution" emails.
- `doGet` status filter maps legacy statuses; must map the new set.
- Seed data + default constraint still use legacy statuses.

---

## 3. Target status model

| Status | Meaning | Set by | Allowed transition from |
|---|---|---|---|
| `Open` | Feedback received from customer | System (on submit) | — (initial) |
| `Processing` | Read by manager, working on it | Manager presses **Received** | `Open` |
| `Confirmed` | Feedback is true, working on it | Manager **Save** (radio = Confirmed) | `Processing` |
| `Rejected` | Feedback incorrect, but thanked + encouraged | Manager **Save** (radio = Rejected) | `Processing` |

State machine:

```mermaid
stateDiagram-v2
    [*] --> Open: customer submits
    Open --> Processing: manager presses "Received"
    Processing --> Confirmed: manager Save + reply (Confirmed)
    Processing --> Rejected: manager Save + reply (Rejected)
    Confirmed --> [*]
    Rejected --> [*]
```

Rules:

- `Confirmed` and `Rejected` are **terminal** — no further edits.
- Reply (`staff_note`) is **required** for the Processing → Confirmed/Rejected step.
- `resolved_at` is set when entering a terminal state (`Confirmed` or `Rejected`).
- `handled_by_staff_id` is set when the manager first acts (Received or Save).

---

## 4. Database changes

### 4.1 New migration file

`database/db/2026-08-19_feedback_status_workflow.sql`

```sql
-- 1. New default
ALTER TABLE [dbo].[Feedback] DROP CONSTRAINT [DF_Feedback_status];
ALTER TABLE [dbo].[Feedback] ADD CONSTRAINT [DF_Feedback_status] DEFAULT ('Open') FOR [status];

-- 2. Normalize legacy values to the new model
UPDATE [dbo].[Feedback] SET [status] = 'Open'
    WHERE LOWER([status]) IN ('pending', 'new', 'open');
UPDATE [dbo].[Feedback] SET [status] = 'Processing'
    WHERE LOWER([status]) IN ('in_progress', 'processing', 'in-progress');
UPDATE [dbo].[Feedback] SET [status] = 'Confirmed'
    WHERE LOWER([status]) IN ('resolved', 'closed', 'completed');
-- Rejected is new; nothing maps into it.
```

> `status varchar(20)` already fits all four values (`Processing` = 10 chars).

### 4.2 Update `MainParkingDB.sql` + seed data (required — not optional)

> The migration file (§4.1) only patches **existing** databases.
> `MainParkingDB.sql` is the **canonical schema** used for fresh installs, so it
> **must also be edited** — otherwise a new database will still be created with
> the old `'pending'` default and the workflow will be inconsistent between
> fresh and migrated environments.

`database/db/MainParkingDB.sql` — in the `Feedback` table, change the default
constraint (keep `varchar(20)`):

```sql
-- BEFORE
	[status] [varchar](20) NOT NULL CONSTRAINT [DF_Feedback_status] DEFAULT ('pending'),
-- AFTER
	[status] [varchar](20) NOT NULL CONSTRAINT [DF_Feedback_status] DEFAULT ('Open'),
```

`database/db/MainParkingDB_SeedData.sql` — update the 8 sample rows:

- `pending` → `Open` (rows #5, #8)
- `in_progress` → `Processing` (rows #2, #6)
- `resolved` → `Confirmed` (rows #1, #3, #4, #7)
- Replace the two normalizing `UPDATE ... SET status = 'pending' / 'in_progress'`
  lines with the same normalization as §4.1 (or remove them, since the values
  are already written directly).

No new column is required: `staff_note` is reused as the **reply to customer**,
and `resolved_at` records the terminal timestamp.

---

## 5. Backend changes

### 5.1 `src/java/utils/GmailNotifier.java`

Keep `sendFeedbackConfirmation` and extend it; add two new methods.

```java
// Receipt email — now includes the submitted info + attachment file list
public static boolean sendFeedbackConfirmation(dto.Feedback feedback,
                                               java.util.List<dto.FeedbackAttachment> attachments)

// "We received it and are working on it"
public static boolean sendFeedbackProcessing(dto.Feedback feedback)

// Resolution email: confirmed or rejected + manager reply + encouragement
public static boolean sendFeedbackResolution(dto.Feedback feedback,
                                             String decision, String reply)
```

Email content sketches:

- **Confirmation (submission):** thanks customer, echoes feedback type + content,
  lists attachment file names/sizes, states "we will review and respond".
- **Processing:** "We received feedback #N and are now working on it."
- **Resolution — Confirmed:** "Your feedback was reviewed and confirmed. We are
  acting on it." + manager reply + "keep sending feedback to improve our service".
- **Resolution — Rejected:** "Thank you for your feedback. After review, the
  reported issue could not be confirmed this time." + manager reply +
  "thank you for helping improve our service — please keep giving feedback".

Implementation notes:

- Attachments are listed in the body (names + sizes). Actual binary attachment
  requires extending `EmailService` with `sendPlainTextWithAttachments(...)`
  (MimeBodyPart) — optional enhancement, not required for acceptance.
- Use the existing private helpers `send(...)`, `safe(...)`, `blank(...)`.
- HTML variant (like `sendBookingConfirmation`) is optional; plain text is
  consistent with the current feedback emails.

### 5.2 `src/java/dao/FeedbackJpaController.java`

Reuse `updateFeedbackStatus(Integer feedbackId, String status, String staffNote,
String severity, Staff handledBy)` but fix the terminal timestamp logic:

- Currently sets `resolvedAt` only for `"resolved"`. Change to:

```java
if (("Confirmed".equalsIgnoreCase(status) || "Rejected".equalsIgnoreCase(status))
        && feedback.getResolvedAt() == null) {
    feedback.setResolvedAt(new Date());
}
```

Optionally add a narrow helper for the two workflow actions to keep the
controller clean:

```java
public Feedback markProcessing(Integer id, Staff handledBy)          // Open → Processing
public Feedback resolveFeedback(Integer id, String status, String reply, Staff handledBy) // Processing → Confirmed/Rejected
```

### 5.3 `src/java/controller/feedback/FeedbackAPIController.java`

Add status constants (or a small enum):

```java
private static final String STATUS_OPEN       = "Open";
private static final String STATUS_PROCESSING = "Processing";
private static final String STATUS_CONFIRMED  = "Confirmed";
private static final String STATUS_REJECTED   = "Rejected";
```

**`doPost` changes**

- `feedback.setStatus("pending")` → `feedback.setStatus(STATUS_OPEN)`.
- After `saveAttachments(...)`, load the saved attachments
  (`attachmentDao.findByFeedbackId(id)`) and pass them to
  `GmailNotifier.sendFeedbackConfirmation(feedback, attachments)` inside the
  existing background thread.

**New `doPut` handler**

- Gate with `requireFeedbackStaff(request, response)` (manager/staff), same as `doGet`.
- Read JSON body using the existing pattern from `CustomerManagementController`:
  `readRequestBody(request)` + `parseJsonAttribute(body, name)`.
- Support two actions:

| Body | Behaviour |
|---|---|
| `{ "feedbackId": 1, "action": "received" }` | `Open` → `Processing`; set `handledBy` + `updatedAt`; send processing email |
| `{ "feedbackId": 1, "action": "resolve", "decision": "Confirmed", "reply": "..." }` | `Processing` → `Confirmed`/`Rejected`; reply **required** → `staffNote`; set `handledBy`, `resolvedAt`, `updatedAt`; send resolution email |

Server-side validation:

- `feedbackId` required, must exist (404 otherwise).
- `action` required, one of `received` | `resolve`.
- `received`: current status must be `Open` (409 otherwise).
- `resolve`: current status must be `Processing`; `decision` must be
  `Confirmed` or `Rejected`; `reply` must be non-empty (400 otherwise).
- `Confirmed`/`Rejected` are rejected for any further update (409).

Return the updated feedback JSON (reuse `appendFeedback`) or
`{"success":true}` plus the new status.

**`doOptions` changes**

- Add `PUT` to `Access-Control-Allow-Methods`: `"GET, POST, PUT, OPTIONS"`.

**`doGet` status filter changes**

- Extend the mapping block so the new statuses match while keeping legacy
  aliases for any un-migrated rows:

```java
// targetStatus: open / processing / confirmed / rejected (and legacy aliases)
boolean match =
       (targetStatus.equals("open")       && (s.equals("open") || s.equals("new") || s.equals("pending")))
    || (targetStatus.equals("processing") && (s.equals("processing") || s.equals("in_progress")))
    || (targetStatus.equals("confirmed")  && (s.equals("confirmed") || s.equals("resolved") || s.equals("closed") || s.equals("completed")))
    || (targetStatus.equals("rejected")   && s.equals("rejected"));
```

---

## 6. Frontend changes

### 6.1 `SmartParking/src/pages/admin/CustomerFeedbackPage.tsx`

**Data model**

- `FeedbackRecord` already has `status`, `staffNote`, `handledBy` — reuse.
- Add local UI state:

```ts
const [decision, setDecision] = useState<'Confirmed' | 'Rejected' | ''>('')
const [reply, setReply] = useState('')
const [saving, setSaving] = useState(false)
```

**Table**

- Add a **Status** column using a badge mapping (reuse `StatusBadge` or inline):

| Status | Class | Label |
|---|---|---|
| `open` | `bg-warning` / warning | Open |
| `processing` | `bg-info` | Processing |
| `confirmed` | `bg-success` | Confirmed |
| `rejected` | `bg-danger` | Rejected |

**Detail modal**

- Show a status badge in the header (e.g. next to "Feedback #N").
- Render per status:
  - **Open:** customer info + message + attachments (read-only) + footer
    **Received** button.
  - **Processing:** customer info + message + attachments + 2 radio buttons
    (Confirmed / Rejected) + a **Reply** `<textarea>` (required, labeled
    "Reply to customer") + footer **Save** button.
  - **Confirmed / Rejected:** customer info + message + attachments + the
    manager's reply (`staffNote`) shown in a highlighted read-only block.
    No action buttons (only Close).

**Handlers**

```ts
const markReceived = async (fb) => {
  await requestJson('/api/feedback', {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ feedbackId: fb.feedbackId, action: 'received' }),
  })
  // reload list + refresh selected record
}

const saveResolution = async (fb) => {
  if (!decision) return alert('Choose Confirmed or Rejected')
  if (!reply.trim()) return alert('Reply to customer is required')
  await requestJson('/api/feedback', {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ feedbackId: fb.feedbackId, action: 'resolve', decision, reply: reply.trim() }),
  })
  // reload list + refresh selected record; clear decision/reply
}
```

`requestJson` in `adminApi.ts` already supports `RequestInit` (method/headers/body),
so no change is required there.

### 6.2 `SmartParking/src/pages/customer/CustomerDashboardPage.tsx`

- Update the `statusClass` mapping in the Feedback tab to the new values:

| Status | Badge |
|---|---|
| `open` | warning |
| `processing` | info |
| `confirmed` | success |
| `rejected` | danger/secondary |

- The **Response** column already renders `staffNote` — no change, but the label
  can be kept as "Response".

### 6.3 `SmartParking/src/pages/customer/FeedbackPage.tsx`

- No functional change. Optionally update the success message wording so it
  promises a follow-up email ("You will receive a confirmation email…").

### 6.4 Optional — `SmartParking/src/components/StatusBadge.tsx`

- Use `StatusBadge` + `buildStatusMapping` in `CustomerFeedbackPage` to avoid
  duplicating badge code (currently unused there).

---

## 7. Auth & permissions

- Staff gate: `manager` and `staff` (unchanged from `requireFeedbackStaff`).
- `attendant` remains excluded.
- `ApiAuthFilter` is not affected — `/api/feedback` is outside `/api/v1/*` and
  the controller continues to perform its own role check for `PUT`/`GET` staff paths.

---

## 8. Testing plan

Backend (Postman — see `docs/SmartParking.postman_collection.json` §18):

1. `POST /api/feedback` → assert response + DB row has `status = Open`.
2. Verify confirmation email lists feedback type, content, and attachment names.
3. `PUT` `{action:"received"}` on an `Open` row → `Processing` + processing email.
4. `PUT` `{action:"resolve", decision:"Confirmed", reply:"..."}` → `Confirmed`,
   `resolved_at` set, resolution email with reply.
5. `PUT` `{action:"resolve", decision:"Rejected", reply:"..."}` on another row →
   `Rejected` + resolution email with reply + encouragement.
6. Negative cases: resolve without reply (400), received on non-Open (409),
   any action on Confirmed/Rejected (409), non-staff token (403/401).

Frontend (manual):

1. Customer submits feedback → success message + receipt email.
2. Admin table shows a Status column with correct badges.
3. Open modal on an `Open` row → only **Received** button; click → row becomes
   `Processing`; customer receives processing email.
4. Open a `Processing` row → radios + reply + Save; save without reply is blocked;
   save → status updates + customer receives resolution email.
5. Open a `Confirmed`/`Rejected` row → read-only, no edit controls.

---

## 9. File change checklist

**Database**

- [ ] `database/db/2026-08-19_feedback_status_workflow.sql` (new)
- [ ] `database/db/MainParkingDB.sql` (status default → `Open`)
- [ ] `database/db/MainParkingDB_SeedData.sql` (statuses + normalization)

**Backend (Java)**

- [ ] `src/java/utils/GmailNotifier.java` (extend confirmation, add processing + resolution)
- [ ] `src/java/dao/FeedbackJpaController.java` (terminal `resolvedAt`; optional helpers)
- [ ] `src/java/controller/feedback/FeedbackAPIController.java` (status constants, POST=Open, new PUT, doOptions, GET filter)

**Frontend (React/TS)**

- [ ] `SmartParking/src/pages/admin/CustomerFeedbackPage.tsx` (status column, badges, Received/Save UI, read-only terminal view)
- [ ] `SmartParking/src/pages/customer/CustomerDashboardPage.tsx` (status badge mapping)
- [ ] `SmartParking/src/pages/customer/FeedbackPage.tsx` (optional success message)

**Docs**

- [ ] Update `docs/SmartParking.postman_collection.json` §18 with new PUT calls (optional)
