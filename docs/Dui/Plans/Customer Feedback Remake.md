# Customer Feedback Remake — Implementation Plan

> **Date:** 2026-08-12  
> **Scope:** `/customer/feedback` page, `FeedbackAPIController`, `Feedback` entity, DB schema

---

## 1. Requirements Summary

| # | Requirement | Detail |
|---|---|---|
| R1 | Two customer flows | Authenticated (account) vs Guest (no account) |
| R2 | Remove Severity dropdown | Backend auto-computes severity; customer never sees it |
| R3 | Guest form | Full Name (required), Phone (optional), Email (required), License Plate (required), Issue Type, Description |
| R4 | Account form | Only Issue Type + Description; identity pulled from session |
| R5 | File uploads | Images & videos as evidence; limits configurable by admin via SystemConfig (defaults: 5 files, 10 MB each) |

---

## 2. Current State

| Aspect | Current |
|---|---|
| **Form fields** | Full Name, Phone, Email, License Plate, Issue Type, **Severity**, Description |
| **Auth handling** | Pre-fills name/phone/email for logged-in users, but still forces all fields and allows editing |
| **Severity** | Customer picks Low / Medium / High / Critical — not appropriate |
| **Files** | No upload support |
| **Submission format** | `application/x-www-form-urlencoded` (`URLSearchParams`) |
| **Backend** | `FeedbackAPIController.java` (POST/GET/PUT), `Feedback.java` DTO, `FeedbackJpaController` DAO |
| **DB** | `Feedback` table — `customer_name`, `phone`, `license_plate` all `NOT NULL` |

---

## 3. Database Changes

### 3a. Make personal-info columns nullable

Authenticated customers will not send these fields — the backend fills them from the account.

```sql
ALTER TABLE [dbo].[Feedback] ALTER COLUMN [customer_name] [nvarchar](100) NULL;
ALTER TABLE [dbo].[Feedback] ALTER COLUMN [phone] [varchar](15) NULL;
ALTER TABLE [dbo].[Feedback] ALTER COLUMN [license_plate] [varchar](20) NULL;
```

### 3b. New `FeedbackAttachment` table

```sql
CREATE TABLE [dbo].[FeedbackAttachment](
    [attachment_id] [int] IDENTITY(1,1) NOT NULL,
    [feedback_id] [int] NOT NULL,
    [file_name] [nvarchar](255) NOT NULL,
    [file_path] [nvarchar](500) NOT NULL,
    [file_type] [varchar](50) NOT NULL,
    [file_size] [bigint] NOT NULL,
    [uploaded_at] [datetime] NOT NULL CONSTRAINT [DF_FeedbackAttachment_uploaded_at] DEFAULT (GETDATE()),
    CONSTRAINT [PK_FeedbackAttachment] PRIMARY KEY ([attachment_id]),
    CONSTRAINT [FK_FeedbackAttachment_Feedback] FOREIGN KEY ([feedback_id])
        REFERENCES [dbo].[Feedback] ([feedback_id]) ON DELETE CASCADE
);
```

- `file_path` stores the relative path from the web root, e.g. `web/uploads/feedback/42/img1.jpg`
- `file_type` stores the MIME type, e.g. `image/png`, `video/mp4`

### 3c. Upload directory & `.gitignore`

- **Physical path:** `web/uploads/feedback/` — created at the project root under `web/`
- **Runtime path:** resolved relative to the servlet context, e.g. `getServletContext().getRealPath("/uploads/feedback")`
- **`.gitignore` entry:** `/web/uploads/` is excluded from version control so uploaded user files are never committed

---

## 4. Backend Changes

### 4a. New JPA Entity: `FeedbackAttachment.java`

- **Path:** `src/java/dto/FeedbackAttachment.java`
- Maps to the new `FeedbackAttachment` table
- `@ManyToOne` relationship to `Feedback`
- Standard fields: `attachmentId`, `feedback`, `fileName`, `filePath`, `fileType`, `fileSize`, `uploadedAt`

### 4b. New DAO: `FeedbackAttachmentJpaController.java`

- **Path:** `src/java/dao/FeedbackAttachmentJpaController.java`
- Methods: `create(FeedbackAttachment)`, `findByFeedbackId(Integer)`, `delete(Integer)`
- Follows the same pattern as existing JPA controllers

### 4c. Modify `Feedback.java` DTO

Add a transient convenience field:

```java
@Transient
private List<FeedbackAttachment> attachments;
```

### 4d. Rewrite `FeedbackAPIController.doPost`

#### Endpoint flow

```
POST /api/feedback  (multipart/form-data)
│
├─ 1. Parse multipart request (javax.servlet.http.Part)
│
├─ 2. Detect auth state
│   ├─ Check Authorization: Bearer <customer-token>
│   └─ Fallback: customerId request parameter
│
├─ 3a. AUTHENTICATED path
│   ├─ Read from request: feedbackType, content, attachment Parts
│   ├─ Read from DB (Customer entity): customerName, phone, email
│   ├─ License plate: pulled from customer's most recent booking, or left null
│   ├─ Validate: feedbackType and content are required
│   └─ Auto-compute severity (see §5)
│
├─ 3b. GUEST path
│   ├─ Read from request: customerName, phone, email, licensePlate,
│   │   feedbackType, content, attachment Parts
│   ├─ Validate: customerName, licensePlate, feedbackType, content are required
│   ├─ Validate: name format (Vietnamese), phone format (if provided),
│   │   email format (if provided)
│   └─ Auto-compute severity (see §5)
│
├─ 4. Persist Feedback entity → get feedbackId
│
├─ 5. Save uploaded files
│   ├─ Target directory: web/uploads/feedback/{feedbackId}/
│   ├─ Generate unique file names to prevent collisions
│   ├─ Persist FeedbackAttachment records
│   └─ Reject files > 10 MB or non-image/video MIME types
│
└─ 6. Return JSON: { "success": true, "feedbackId": N }
```

#### Multipart configuration

Add `@MultipartConfig` annotation to the servlet class:

```java
@WebServlet(name = "FeedbackAPIController", urlPatterns = { "/api/feedback" })
@MultipartConfig(
    maxFileSize = 10 * 1024 * 1024,       // 10 MB per file
    maxRequestSize = 50 * 1024 * 1024,     // 50 MB total request
    fileSizeThreshold = 1024 * 1024        // 1 MB memory buffer before disk
)
```

#### Field validation rules (revised)

| Field | Guest | Authenticated |
|---|---|---|
| `customerName` | **Required**, letters/spaces/apostrophes/dots/hyphens (international + Vietnamese) | Auto-filled from Customer entity |
| `phone` | Optional; if provided, must match `^0\d{8,10}$` | Auto-filled from Customer entity |
| `email` | **Required**, must match email pattern | Auto-filled from Customer entity |
| `licensePlate` | **Required** | Pulled from most recent Booking; nullable |
| `feedbackType` | **Required** | **Required** |
| `content` | **Required** | **Required** |
| `severity` | ❌ Removed from request | ❌ Removed from request |
| `attachments` | Optional, max 5 | Optional, max 5 |

### 4e. Modify `doGet` — include attachments in response

- When returning feedback records, also query and include associated `FeedbackAttachment` records
- Add `attachments` array to the JSON output with `attachmentId`, `fileName`, `filePath`, `fileType`

### 4f. New static file serving

Add a servlet or configure Tomcat to serve files from `web/uploads/feedback/` so the admin page can display/download attached images/videos.

---

## 5. Severity Auto-Determination Logic

Backend-only, never exposed to the customer. Severity is determined by mapping each
`feedbackType` to a severity tier, then optionally escalating based on content keywords.

### Expanded feedback types (12 total)

The current `FEEDBACK_TYPES` constant has 8 entries. Four additional types are added to
reflect real-world parking scenarios that appear in the seed data but are missing from the
UI dropdown:

| # | feedbackType value | Label (customer sees) | Added? |
|---|---|---|---|
| 1 | `Lost Card` | Lost Parking Card / Ticket | existing |
| 2 | `Wrong Fee` | Wrong Fee Charged | existing |
| 3 | `Difficulty Finding Car` | Difficulty Finding My Car | existing |
| 4 | `Occupied Slot` | My Booked Slot Was Already Occupied | existing |
| 5 | `Wrong License Plate` | Wrong License Plate on My Booking | existing |
| 6 | `Wrong Parking Area` | Vehicle Parked in Wrong Zone | existing |
| 7 | `Expired Parking Time` | Parking Time Expired | existing |
| 8 | `Damage to Vehicle` | Damage Found on My Vehicle | **new** |
| 9 | `Facility Condition` | Poor Lighting / Cleanliness / Maintenance | **new** |
| 10 | `Staff Conduct` | Staff Behavior (Positive or Negative) | **new** |
| 11 | `Security Issue` | Suspicious Activity / Safety Concern | **new** |
| 12 | `Other` | Other | existing |

> **Action:** Update `FEEDBACK_TYPES` in `FeedbackPage.tsx` to include the 4 new entries.

### Base mapping (type → severity)

Severities are calibrated against real-world impact: how severely this affects the customer's
experience and how urgently staff must respond.

| feedbackType value | Default Severity | Rationale |
|---|---|---|
| `Lost Card` | **High** | Customer **cannot exit** — vehicle is effectively trapped. Requires immediate staff intervention. |
| `Wrong Fee` | **Medium** | Billing dispute. Escalates to **Critical** if content claims a calculation error or demands a refund. |
| `Difficulty Finding Car` | **Medium** | Customer is stressed and delayed, but usually resolvable with a staff escort. |
| `Occupied Slot` | **High** | Paid booking with **no usable spot** — breach of service. Customer has nowhere to park. |
| `Wrong License Plate` | **Medium** | Data integrity error. May block entry/exit if the plate is checked against booking records. |
| `Wrong Parking Area` | **Medium** | Vehicle in wrong zone can be a safety/compliance issue (e.g. truck in sedan zone). |
| `Expired Parking Time` | **Medium** | May involve overstay penalties, fines, or vehicle at risk of enforcement action. |
| `Damage to Vehicle` | **High** | Vehicle damage on premises — potential insurance claim, liability, CCTV review needed. |
| `Facility Condition` | **Low** | Maintenance feedback. Escalates to **Medium** if content implies a safety hazard. |
| `Staff Conduct` | **Low** | Service complaint or compliment. Escalates to **Medium** if harassment/abuse is alleged. |
| `Security Issue` | **High** | Suspicious activity or safety concern — may require security staff or authorities. |
| `Other` | **Low** | Catch-all for suggestions, compliments, misc feedback. |

### Content-based escalation

After the base severity is assigned, keyword analysis of the `content` text can **escalate**
the tier upward (never downward):

| Content keywords | Escalation |
|---|---|
| `fire`, `explosion`, `accident`, `injured`, `bleeding`, `emergency`, `collision`, `death`, `trapped` | → **Critical** (any type) |
| `stolen`, `theft`, `broken`, `damaged`, `vandalism`, `smashed`, `hit and run`, `scratch`, `dent`, `tow`, `police`, `authorities` | → **High** (if currently Low or Medium) |
| `wrong`, `error`, `mistake`, `incorrect`, `re-check`, `refund`, `overcharge` | → **Critical** (only for `Wrong Fee`) |
| `harass`, `abuse`, `threat`, `rude`, `aggressive` | → **Medium** (only for `Staff Conduct`) |
| `trip`, `fall`, `slippery`, `dark`, `broken glass`, `leak`, `flood` | → **Medium** (only for `Facility Condition`) |

### Implementation

```java
private String computeSeverity(String feedbackType, String content) {
    String typeLower = (feedbackType != null) ? feedbackType.toLowerCase(Locale.ROOT).trim() : "";
    String contentLower = (content != null) ? content.toLowerCase(Locale.ROOT).trim() : "";
    String combined = typeLower + " " + contentLower;

    // ── CRITICAL safety keywords — override everything ──
    if (matchesAny(combined, "fire", "explosion", "accident", "injured", "bleeding",
                   "emergency", "collision", "death", "trapped"))
        return "Critical";

    // ── Base severity by feedback type ──
    String base;
    switch (typeLower) {
        case "lost card":
        case "occupied slot":
        case "damage to vehicle":
        case "security issue":
            base = "High";
            break;
        case "wrong fee":
        case "difficulty finding car":
        case "wrong license plate":
        case "wrong parking area":
        case "expired parking time":
            base = "Medium";
            break;
        case "facility condition":
        case "staff conduct":
        case "other":
        default:
            base = "Low";
            break;
    }

    // ── Escalation: Wrong Fee with dispute language → Critical ──
    if ("wrong fee".equals(typeLower) && matchesAny(contentLower,
            "wrong", "error", "mistake", "incorrect", "re-check", "refund", "overcharge"))
        return "Critical";

    // ── Escalation: damage/theft keywords → High (from Low/Medium) ──
    if (("Low".equals(base) || "Medium".equals(base)) && matchesAny(contentLower,
            "stolen", "theft", "broken", "damaged", "vandalism",
            "smashed", "hit and run", "scratch", "dent", "tow", "police"))
        return "High";

    // ── Escalation: Staff Conduct with abuse allegations → Medium ──
    if ("staff conduct".equals(typeLower) && matchesAny(contentLower,
            "harass", "abuse", "threat", "rude", "aggressive"))
        return "Medium";

    // ── Escalation: Facility Condition with safety hazard keywords → Medium ──
    if ("facility condition".equals(typeLower) && matchesAny(contentLower,
            "trip", "fall", "slippery", "dark", "broken glass", "leak", "flood"))
        return "Medium";

    return base;
}

private boolean matchesAny(String text, String... keywords) {
    for (String kw : keywords) {
        if (text.contains(kw)) return true;
    }
    return false;
}
```

> **⚠️ Seed data note:** The current `MainParkingDB_SeedData.sql` feedback rows #3–#6 use
> types (`Service Quality`, `Payment Issue`, `Slot Condition`, `QR Code`) that do **not**
> exist in the `FEEDBACK_TYPES` dropdown. During this refactor, those seed rows should be
> remapped to the new valid types:
>
> | Seed # | Old Type | → New Type |
> |---|---|---|
> | 3 | `Service Quality` | `Staff Conduct` |
> | 4 | `Payment Issue` | `Wrong Fee` (or escalate via content keywords to `Other`) |
> | 5 | `Slot Condition` | `Facility Condition` |
> | 6 | `QR Code` | `Other` |
>
> **Design notes:**
> - `Lost Card`, `Occupied Slot`, `Damage to Vehicle`, and `Security Issue` are **High** by
>   default because they directly affect the customer's ability to use the service or involve
>   potential liability/safety.
> - `Wrong Fee` is the only type with two-tier behavior — Medium by default, Critical when
>   the customer explicitly claims a calculation error or demands a refund.
> - `Facility Condition` and `Staff Conduct` start Low but escalate with hazard/abuse keywords.

---

### 4g. Read file size limit from SystemConfig (not hardcoded)

The maximum attachment file size MUST be read from the `SystemConfig` table at runtime
rather than hardcoded. This lets admins adjust the limit via the existing System Config page.

#### New SystemConfig keys

```sql
INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('FEEDBACK_ATTACHMENT_MAX_SIZE_MB', '10');
INSERT INTO dbo.SystemConfig (config_key, config_value) VALUES ('FEEDBACK_ATTACHMENT_MAX_COUNT', '5');
```

Add both rows to `MainParkingDB.sql` (the schema) and `MainParkingDB_SeedData.sql` (seed).

| Key | Default | Description |
|---|---|---|
| `FEEDBACK_ATTACHMENT_MAX_SIZE_MB` | `10` | Max megabytes per uploaded file |
| `FEEDBACK_ATTACHMENT_MAX_COUNT` | `5` | Max number of files per feedback submission |

#### Backend — read both configs at runtime

In `FeedbackAPIController`, read values via the existing `SystemConfigJpaController`:

```java
private long getMaxAttachmentSize() {
    String mb = JpaFactory.getSystemConfigController().getValue("FEEDBACK_ATTACHMENT_MAX_SIZE_MB");
    long value = 10; // default fallback
    try { value = Long.parseLong(mb); } catch (Exception ignored) { }
    return Math.max(1, Math.min(value, 100)) * 1024 * 1024; // clamp 1–100 MB
}

private int getMaxAttachmentCount() {
    String count = JpaFactory.getSystemConfigController().getValue("FEEDBACK_ATTACHMENT_MAX_COUNT");
    int value = 5; // default fallback
    try { value = Integer.parseInt(count); } catch (Exception ignored) { }
    return Math.max(1, Math.min(value, 20)); // clamp 1–20 files
}
```

Use these in `doPost` when validating uploaded `Part` sizes and counts.

#### Frontend — expose limits in admin SystemConfigPage

Add two new entries to the `PARAMETERS` array in `SystemConfigPage.tsx`:

```typescript
{ key: 'FEEDBACK_ATTACHMENT_MAX_SIZE_MB', label: 'Feedback Attachment Max Size (MB)',
  description: 'Maximum file size for each image/video uploaded with customer feedback.',
  type: 'number', min: 1, max: 100 },
{ key: 'FEEDBACK_ATTACHMENT_MAX_COUNT', label: 'Feedback Attachment Max Count',
  description: 'Maximum number of files a customer can attach to a single feedback submission.',
  type: 'number', min: 1, max: 20 },
```

#### Backend — validation in SystemConfigController

Add validation cases for both new keys in the `validate()` method:

```java
if ("FEEDBACK_ATTACHMENT_MAX_SIZE_MB".equals(key)) {
    int number = Integer.parseInt(trimmed);
    return number >= 1 && number <= 100 ? null
            : "Attachment max size must be between 1 and 100 MB.";
}
if ("FEEDBACK_ATTACHMENT_MAX_COUNT".equals(key)) {
    int number = Integer.parseInt(trimmed);
    return number >= 1 && number <= 20 ? null
            : "Attachment max count must be between 1 and 20.";
}
```

> **Note:** The frontend `FeedbackPage.tsx` should also read these limits from the
> `/api/v1/config/public` endpoint (add both keys to `PUBLIC_KEYS` in
> `SystemConfigController`) so the upload component can enforce them client-side.

---

## 6. Frontend Changes

### 6a. `FeedbackPage.tsx` — Conditional layout

```
┌─────────────────────────────────────────────────────────────┐
│                    Submit Feedback                           │
├─────────────────────────────────────────────────────────────┤
│                                                             │
│  if (isAuthenticated):                                      │
│  ┌───────────────────────────────────────────────────────┐  │
│  │  👤 Submitting as: Nguyễn Văn A | 0901000001          │  │
│  │     your@email.com                                     │  │
│  │  ──────────────────────────────────────────────────── │  │
│  │  Issue Type *     [dropdown: Lost Card / Wrong Fee / Damage…] │  │
│  │  Description *    [textarea]                           │  │
│  │  Attachments      [📎 drag & drop / click to upload]   │  │
│  │  ──────────────────────────────────────────────────── │  │
│  │  [Submit Feedback]                                     │  │
│  └───────────────────────────────────────────────────────┘  │
│                                                             │
│  else (guest):                                              │
│  ┌───────────────────────────────────────────────────────┐  │
│  │  Full Name *       [input]                             │  │
│  │  Phone (optional)  [input]                             │  │
│  │  Email (optional)  [input]                             │  │
│  │  License Plate *   [input]                             │  │
│  │  Issue Type *      [dropdown: Lost Card / Wrong Fee / Damage…] │  │
│  │  Description *     [textarea]                          │  │
│  │  Attachments       [📎 drag & drop / click to upload]   │  │
│  │  ──────────────────────────────────────────────────── │  │
│  │  [Submit Feedback]                                     │  │
│  └───────────────────────────────────────────────────────┘  │
└─────────────────────────────────────────────────────────────┘
```

### 6b. File upload component

- Drag-and-drop zone with dashed border + "📎 Click or drag files here"
- Accept: `image/*, video/*`
- Max files and size read from SystemConfig (defaults: 5 files, 10 MB each) — client-side validation before upload
- Preview: image thumbnails for images, video icon placeholder for videos
- Remove button (×) on each preview
- Hidden `<input type="file" multiple accept="image/*,video/*">`

### 6c. Submission changes

- Use `FormData` instead of `URLSearchParams`
- **Authenticated**: append only `feedbackType`, `content`, and `attachment` blobs; rely on `Authorization: Bearer <token>` header
- **Guest**: append all personal fields + `feedbackType`, `content`, `attachment` blobs
- Do NOT append `severity` — it's gone
- Browser auto-sets `Content-Type: multipart/form-data` when body is `FormData`

```typescript
const formData = new FormData()

if (isAuthenticated) {
  formData.append('feedbackType', feedbackType)
  formData.append('content', content)
} else {
  formData.append('customerName', customerName)
  formData.append('phone', phone)
  formData.append('email', email)
  formData.append('licensePlate', licensePlate)
  formData.append('feedbackType', feedbackType)
  formData.append('content', content)
}

files.forEach((file) => formData.append('attachments', file))

const res = await fetch('/api/feedback', {
  method: 'POST',
  headers: isAuthenticated
    ? { 'Authorization': `Bearer ${token}` }
    : {},
  body: formData,
})
```

### 6d. `FeedbackPage.module.css` — new styles

- `.uploadZone` — dashed border, centered content, hover highlight
- `.uploadZoneDragging` — active drag-over state (blue border, light background)
- `.previewGrid` — flex-wrap grid of thumbnails
- `.previewItem` — thumbnail card with remove button overlay
- `.previewImage` — 120×120px object-fit cover
- `.previewVideo` — video icon placeholder, 120×120px
- `.authInfoCard` — subtle info banner showing "Submitting as: name | phone | email"
- `.removeBtn` — absolute top-right × button on each preview

---

## 7. Files Inventory

| File | Action | Description |
|---|---|---|
| `database/db/2026-08-12_feedback_attachments.sql` | **Create** | Migration: nullable columns + new table + 2× SystemConfig keys (size & count) |
| `database/db/MainParkingDB.sql` | **Modify** | Add `FEEDBACK_ATTACHMENT_MAX_SIZE_MB` & `MAX_COUNT` rows to SystemConfig defaults |
| `database/db/MainParkingDB_SeedData.sql` | **Modify** | Add config seed values; remap feedback rows #3–#6 to valid types (`Staff Conduct`, `Wrong Fee`, `Facility Condition`, `Other`) |
| `web/uploads/feedback/` | **Create** | Directory for uploaded evidence files |
| `.gitignore` | **Modify** | Add `/web/uploads/` to prevent committing user files |
| `src/java/dto/FeedbackAttachment.java` | **Create** | New JPA entity |
| `src/java/dao/FeedbackAttachmentJpaController.java` | **Create** | New DAO for attachments |
| `src/java/controller/FeedbackAPIController.java` | **Modify** | Multipart support, auth-aware, severity auto-compute, file saving, read max size from SystemConfig |
| `src/java/controller/SystemConfigController.java` | **Modify** | Add validation for `FEEDBACK_ATTACHMENT_MAX_SIZE_MB` key |
| `src/java/dto/Feedback.java` | **Modify** | Add transient `attachments` field |
| `SmartParking/src/pages/customer/FeedbackPage.tsx` | **Rewrite** | Conditional layout, file upload, remove severity, expand FEEDBACK_TYPES to 12 entries |
| `SmartParking/src/pages/customer/FeedbackPage.module.css` | **Modify** | Upload zone, previews, auth card styles |
| `SmartParking/src/pages/admin/SystemConfigPage.tsx` | **Modify** | Add FEEDBACK_ATTACHMENT_MAX_SIZE_MB parameter entry |
| `web/WEB-INF/web.xml` | **Modify** | Multipart config (if not using `@MultipartConfig` annotation) |

---

## 8. Summary of User-Visible Changes

| Current | → | New |
|---|---|---|
| All users see all fields | → | **Guest**: Name, Phone(opt), Email, Plate, Type, Desc, Files |
| | | **Account**: Type, Desc, Files (+ identity info card) |
| Severity dropdown (Low → Critical) | → | **Removed entirely** — backend auto-computes |
| No file upload | → | **Drag-and-drop images/videos** (max 5 files, 10 MB each) |
| `URLSearchParams` form submit | → | **`FormData` multipart** submit |
| `customer_name`, `phone`, `license_plate` NOT NULL | → | **NULLable** — backend fills from account when authenticated |
