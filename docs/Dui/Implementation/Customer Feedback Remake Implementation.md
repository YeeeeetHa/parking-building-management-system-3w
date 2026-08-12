# Customer Feedback Remake — Implementation Report

> **Date:** 2026-08-12  
> **Scope:** `/customer/feedback` page, `FeedbackAPIController`, `Feedback` entity, DB schema

---

## 1. What Was Implemented

### 1.1 Database Layer

| Change | File | Description |
|--------|------|-------------|
| Migration script | `database/db/2026-08-12_feedback_attachments.sql` | Makes `customer_name`, `phone`, `license_plate` nullable; creates `FeedbackAttachment` table; inserts 2× SystemConfig keys |
| Schema update | `database/db/MainParkingDB.sql` | Updated `Feedback` table definition (nullable columns); added `FeedbackAttachment` table with FK + CASCADE delete |
| Seed data update | `database/db/MainParkingDB_SeedData.sql` | Added `FEEDBACK_ATTACHMENT_MAX_SIZE_MB` (10) and `FEEDBACK_ATTACHMENT_MAX_COUNT` (5) config rows; remapped feedback rows #3–#6 to valid types (`Staff Conduct`, `Wrong Fee`, `Facility Condition`, `Other`) |

### 1.2 Backend — New Files

| File | Description |
|------|-------------|
| `src/java/dto/FeedbackAttachment.java` | JPA entity mapping to `FeedbackAttachment` table (attachment_id, feedback_id FK, file_name, file_path, file_type, file_size, uploaded_at) |
| `src/java/dao/FeedbackAttachmentJpaController.java` | DAO with `create()`, `findByFeedbackId(Integer)`, `destroy(Integer)` following the existing JPA controller pattern |

### 1.3 Backend — Modified Files

| File | Changes |
|------|---------|
| `src/java/dto/Feedback.java` | Added `@Transient List<FeedbackAttachment> attachments` field with getter/setter |
| `src/java/controller/FeedbackAPIController.java` | **Full rewrite** — see §2 below |
| `src/java/controller/SystemConfigController.java` | Added `FEEDBACK_ATTACHMENT_MAX_SIZE_MB` and `FEEDBACK_ATTACHMENT_MAX_COUNT` to `PUBLIC_KEYS`; added validation cases (1–100 MB, 1–20 files) |
| `src/java/utils/JpaFactory.java` | Added `FeedbackAttachmentJpaController` as a lazy singleton with double-checked locking; added null-clear in `closeAll()` |
| `src/java/utils/GmailNotifier.java` | Added `sendFeedbackConfirmation(Feedback)` — sends immediate confirmation email after feedback submission |

### 1.4 Frontend

| File | Changes |
|------|---------|
| `SmartParking/src/pages/customer/FeedbackPage.tsx` | **Full rewrite** — conditional layout, file upload, removed severity, 12 feedback types |
| `SmartParking/src/pages/customer/FeedbackPage.module.css` | Added `.authInfoCard`, `.uploadZone`, `.uploadZoneDragging`, `.previewGrid`, `.previewItem`, `.previewImage`, `.previewVideo`, `.removeBtn`, `.uploadZoneContent` |
| `SmartParking/src/pages/admin/SystemConfigPage.tsx` | Added `FEEDBACK_ATTACHMENT_MAX_SIZE_MB` and `FEEDBACK_ATTACHMENT_MAX_COUNT` to `PARAMETERS` array |
| `SmartParking/src/pages/admin/CustomerFeedbackPage.tsx` | Added `FeedbackAttachment` type + `attachments` field to `FeedbackRecord`; added attachment preview section in feedback detail modal (images, videos, file metadata) |

### 1.5 Infrastructure

| Item | Details |
|------|---------|
| `web/uploads/feedback/` | Directory created for uploaded evidence files |
| `.gitignore` | Already contains `/web/uploads/` — no change needed |
| `web/WEB-INF/web.xml` | No change needed — `@MultipartConfig` annotation on servlet handles multipart config |

---

## 2. How Each Component Works

### 2.1 FeedbackAPIController.doPost — Multipart + Auth-Aware Flow

The `@MultipartConfig` annotation on the servlet enables `request.getParts()` for reading multipart form data (text fields + file uploads).

**Flow:**

```
POST /api/feedback  (multipart/form-data)
│
├─ 1. Detect auth state
│   └─ Checks Authorization: Bearer <customer-token> header
│       Falls back to customerId request parameter
│
├─ 2a. AUTHENTICATED path
│   ├─ Reads: feedbackType, content, attachment Parts from request
│   ├─ Pulls identity from Customer entity: customerName, phone, email
│   ├─ Pulls license plate from customer's most recent booking (via
│   │   BookingJpaController.findBookingsForCustomerAccount)
│   └─ Validates: feedbackType + content are required
│
├─ 2b. GUEST path
│   ├─ Reads: customerName, phone, email, licensePlate,
│   │   feedbackType, content, attachment Parts from request
│   ├─ Validates: customerName, email, licensePlate, feedbackType,
│   │   content are required
│   ├─ Validates: Vietnamese name format, phone format (if provided),
│   │   email format
│   └─ Phone is optional for guest
│
├─ 3. Auto-compute severity via computeSeverity(feedbackType, content)
│   └─ See §2.2 below
│
├─ 4. Persist Feedback entity → get feedbackId
│
├─ 5. Save uploaded files (if any)
│   ├─ Target: web/uploads/feedback/{feedbackId}/
│   ├─ UUID-based filenames to prevent collisions
│   ├─ Validates MIME type (image/* or video/* only)
│   ├─ Validates file size against SystemConfig limit
│   ├─ Validates file count against SystemConfig limit
│   └─ Persists FeedbackAttachment record per file
│
└─ 6. Return { "success": true, "feedbackId": N }
```

### 2.2 Severity Auto-Determination (`computeSeverity`)

Backend-only logic that maps each `feedbackType` to a severity tier, then optionally escalates based on content keywords.

**Base mapping:**

| feedbackType | Default Severity |
|---|---|
| Lost Card, Occupied Slot, Damage to Vehicle, Security Issue | **High** |
| Wrong Fee, Difficulty Finding Car, Wrong License Plate, Wrong Parking Area, Expired Parking Time | **Medium** |
| Facility Condition, Staff Conduct, Other | **Low** |

**Escalation rules (never downgrades):**

- Any type + safety keywords (`fire`, `explosion`, `accident`, `injured`, `bleeding`, `emergency`, `collision`, `death`, `trapped`) → **Critical**
- Wrong Fee + dispute keywords (`wrong`, `error`, `refund`, `overcharge`, etc.) → **Critical**
- Low/Medium + damage/theft keywords (`stolen`, `theft`, `vandalism`, `smashed`, `tow`, `police`, etc.) → **High**
- Staff Conduct + abuse keywords (`harass`, `abuse`, `threat`, `rude`, `aggressive`) → **Medium**
- Facility Condition + hazard keywords (`trip`, `fall`, `slippery`, `dark`, `broken glass`, `leak`, `flood`) → **Medium**

### 2.3 FeedbackAPIController.doGet — Attachments in Response

The `appendFeedback` method now queries `FeedbackAttachmentJpaController.findByFeedbackId()` for each feedback record and includes an `attachments` array in the JSON output:

```json
{
  "feedbackId": 1,
  "customerName": "...",
  "...": "...",
  "attachments": [
    {
      "attachmentId": 1,
      "fileName": "photo.jpg",
      "filePath": "/uploads/feedback/1/uuid.jpg",
      "fileType": "image/jpeg",
      "fileSize": 204800
    }
  ]
}
```

### 2.4 SystemConfigController — Public Config Exposure

Two new keys (`FEEDBACK_ATTACHMENT_MAX_SIZE_MB`, `FEEDBACK_ATTACHMENT_MAX_COUNT`) are added to the `PUBLIC_KEYS` array, making them available without authentication via `GET /api/v1/config/public`. The frontend reads these to enforce limits client-side before upload.

Both keys have validation in the `validate()` method:
- `FEEDBACK_ATTACHMENT_MAX_SIZE_MB`: 1–100 (integer)
- `FEEDBACK_ATTACHMENT_MAX_COUNT`: 1–20 (integer)

### 2.5 Frontend — Conditional Layout

The `FeedbackPage.tsx` renders differently based on `isAuthenticated`:

**Guest view:**
- Full Name (required), Phone (optional), Email (required), License Plate (required)
- Issue Type dropdown (12 choices), Description textarea
- File upload zone (drag & drop or click)

**Authenticated view:**
- Teal identity card: "👤 Submitting as: Nguyễn Văn A | 0901000001"
- Only Issue Type dropdown + Description textarea
- File upload zone
- No personal fields — identity pulled from session

### 2.6 Frontend — File Upload Component

- Drag-and-drop zone with dashed border, hover highlight, and active drag state (`.uploadZoneDragging`)
- Accepts `image/*` and `video/*` only (filtered client-side)
- Max files and size read from `/api/v1/config/public` (defaults: 5 files, 10 MB each)
- Image previews (120×120px thumbnails via `URL.createObjectURL`)
- Video placeholders (dark background with 🎬 icon)
- Remove button (×) overlay on each preview
- Hidden `<input type="file" multiple accept="image/*,video/*">`

### 2.7 Frontend — Submission

- Uses `FormData` instead of `URLSearchParams`
- Authenticated: appends only `feedbackType`, `content`, and file blobs; sends `Authorization: Bearer <token>` header
- Guest: appends all personal fields + `feedbackType`, `content`, file blobs
- Severity is NOT sent — it's removed entirely from the frontend
- Browser auto-sets `Content-Type: multipart/form-data`

### 2.8 Admin SystemConfigPage

Two new configurable parameters appear in the admin System Config page:
- **Feedback Attachment Max Size (MB)**: number input, 1–100, default 10
- **Feedback Attachment Max Count**: number input, 1–20, default 5

Admins can adjust these limits in real-time without code changes.

### 2.9 Admin CustomerFeedbackPage — Attachment Display

The admin feedback detail modal now displays uploaded attachments inline:

- **Images** are rendered as 140px‑tall clickable thumbnails (opens full‑size in new tab)
- **Videos** show a dark placeholder with 🎬 icon (clickable to open in new tab)
- **Other files** show a gray placeholder with 📄 icon
- Each attachment card displays filename, MIME type, and size in KB
- The `FeedbackRecord` TypeScript type was extended with a `FeedbackAttachment` interface and optional `attachments[]` field

### 2.10 Context Path Fix for File Serving

The `filePath` stored in the database is a context‑relative path (e.g. `/uploads/feedback/10/uuid.jpg`). Since the app is deployed under `/Parking_Slot`, the frontend needs the full URL `/Parking_Slot/uploads/feedback/10/uuid.jpg` to load attachments.

**Fix in `FeedbackAPIController.appendFeedback`:**

- The method now accepts a `String contextPath` parameter from `request.getContextPath()`
- Each attachment's `filePath` is serialized as `contextPath + filePath`
- Both call sites in `doGet` (customer‑auth and staff‑auth) pass the context path

### 2.11 Confirmation Email on Submission

After a customer submits feedback, an immediate confirmation email is sent (best‑effort, never blocks the success response):

**New method in `GmailNotifier`:**
```java
sendFeedbackConfirmation(Feedback feedback)
```

**Email content:**
```
Subject: SmartParking - Feedback #42 received

Hello Nguyen Van A,

We have received your feedback #42 and our staff are looking into it.

Issue type: Lost Card
License plate: 51A-123.45
Your message: I lost my parking card at zone A1
Severity: High

Our staff will review your report and send you the result as soon as possible.

Thank you for helping us improve SmartParking.

SmartParking
```

**Call site in `FeedbackAPIController.doPost`:** After saving attachments and before returning success, the email is sent only if `feedback.getEmail()` is present. Failures are caught and logged without affecting the API response.

---

## 3. How to Test as a User

### 3.1 Guest Feedback Submission

1. Open the application and navigate to **Submit Feedback** (`/customer/feedback`)
2. Verify you see the **guest form** with: Full Name, Phone (optional), Email, License Plate, Issue Type, Description
3. **Validation test:** Try submitting with empty fields → should see red validation warnings
4. **Name test:** Enter "John123" → should see "Name must contain only letters..." error
5. **Phone test:** Enter "12345" → should see "Phone must start with 0..." error
6. **Email test:** Enter "notanemail" → should see "Please enter a valid email address" error
7. Fill all required fields:
   - Full Name: `Nguyễn Văn Test`
   - Email: `test@example.com`
   - License Plate: `51A-123.45`
   - Issue Type: `Lost Parking Card / Ticket`
   - Description: `I lost my parking card at zone A1`
8. **Upload test:** Click the upload zone → select 2–3 image files → verify previews appear
9. Click **Submit Feedback**
10. Verify success message: "✓ Your feedback has been submitted (ID #N)"
11. Verify form resets after success

### 3.2 Authenticated Feedback Submission

1. Log in as a customer (use existing customer account or register)
2. Navigate to **Submit Feedback**
3. Verify the form shows:
   - Teal identity card: "👤 Submitting as: [Your Name] | [Your Phone]"
   - No Full Name, Phone, Email, or License Plate fields
   - Only Issue Type, Description, and Attachments
4. Select an issue type and write a description
5. Upload an image file
6. Click **Submit Feedback**
7. Verify success message

### 3.3 Severity Auto-Computation (Backend Verification)

1. Log in as admin/manager
2. Navigate to the admin feedback management page
3. Submit feedback as guest with these types and verify severity:
   - Type `Lost Card` → should be **High**
   - Type `Wrong Fee` + description with "refund" → should be **Critical**
   - Type `Facility Condition` + description "the floor is slippery when wet" → should be **Medium**
   - Type `Other` → should be **Low**
   - Any type + description with "fire" or "emergency" → should be **Critical**

### 3.4 File Upload Limits

1. As admin, go to **System Config** page
2. Find "Feedback Attachment Max Size (MB)" → change to `2`
3. Find "Feedback Attachment Max Count" → change to `3`
4. Go to Submit Feedback page as guest
5. Verify the upload zone label shows "(optional, max 3 files, 2 MB each)"
6. Try uploading a file > 2 MB → should see error message
7. Try adding more than 3 files → should be capped at 3

### 3.5 Attachment Viewing (Admin)

1. Submit a feedback with an image attachment (as guest or authenticated)
2. Log in as admin/manager and navigate to Feedback management
3. Click on the feedback row to open the detail modal
4. Verify the "📎 Attachments" section appears below "Customer Message" with thumbnails
5. Click on an image thumbnail → should open full-size in a new tab
6. Verify the attachment card shows filename, MIME type, and file size

### 3.6 Confirmation Email

1. Submit feedback with a valid email address (e.g. a test Gmail account)
2. Check the inbox of that email address
3. Verify a confirmation email was received with subject "SmartParking - Feedback #N received"
4. Verify the email body includes: issue type, license plate, your message, severity
5. Submit feedback with no email provided → should NOT crash or show errors (email is best-effort)

### 3.7 Database Migration

If running against an existing database, execute:
```sql
-- Run the migration script
:r database/db/2026-08-12_feedback_attachments.sql
```
This makes existing columns nullable and creates the new `FeedbackAttachment` table.

---

## 4. Files Changed Summary

| File | Action |
|------|--------|
| `database/db/2026-08-12_feedback_attachments.sql` | **Created** |
| `database/db/MainParkingDB.sql` | **Modified** — nullable Feedback columns + FeedbackAttachment table |
| `database/db/MainParkingDB_SeedData.sql` | **Modified** — added config rows + remapped feedback types |
| `web/uploads/feedback/` | **Created** — upload directory |
| `src/java/dto/FeedbackAttachment.java` | **Created** — new JPA entity |
| `src/java/dao/FeedbackAttachmentJpaController.java` | **Created** — new DAO |
| `src/java/dto/Feedback.java` | **Modified** — added transient `attachments` field |
| `src/java/controller/FeedbackAPIController.java` | **Rewritten** — multipart, auth-aware, severity auto-compute, file saving |
| `src/java/controller/SystemConfigController.java` | **Modified** — added public keys + validation |
| `src/java/utils/JpaFactory.java` | **Modified** — added FeedbackAttachmentJpaController singleton |
| `SmartParking/src/pages/customer/FeedbackPage.tsx` | **Rewritten** — conditional layout, file upload, 12 types |
| `SmartParking/src/pages/customer/FeedbackPage.module.css` | **Modified** — new styles for upload, auth card, previews |
| `SmartParking/src/pages/admin/SystemConfigPage.tsx` | **Modified** — added 2 config params |
| `SmartParking/src/pages/admin/CustomerFeedbackPage.tsx` | **Modified** — attachment type, rendering in modal |
| `src/java/utils/GmailNotifier.java` | **Modified** — added `sendFeedbackConfirmation()` |
