# Feedback Attachments — Storage & Seeding

## Where attachments are stored

Feedback attachments are handled by `FeedbackAPIController`:

- **Upload directory (relative):** `/uploads/feedback`
- **Physical location:** `<webapp root>/uploads/feedback/<feedbackId>/`

In this project the webapp root is the `web/` folder, so attachments are physically
stored under:

```
web/uploads/feedback/<feedbackId>/<fileName>
```

The controller resolves the absolute path via:

```java
String uploadRoot = request.getServletContext().getRealPath("/uploads/feedback");
if (uploadRoot == null || uploadRoot.trim().isEmpty()) {
    uploadRoot = new File("web", "/uploads/feedback").getAbsolutePath();
}
File feedbackDir = new File(uploadRoot, String.valueOf(feedbackId));
```

Each feedback gets its own subfolder named after its `feedback_id`.

## Database metadata

The `FeedbackAttachment` table stores metadata only (the file lives on disk):

| Column       | Meaning                                             |
|--------------|-----------------------------------------------------|
| `feedback_id`| The owning feedback (`Feedback.feedback_id`)        |
| `file_name`  | Original uploaded file name                         |
| `file_path`  | Relative path `/uploads/feedback/{feedbackId}/{name}` |
| `file_type`  | MIME type (e.g. `image/jpeg`, `video/mp4`)          |
| `file_size`  | Size in bytes                                       |

`file_path` is what the app serves/links to, so it must match the physical file location.

## Where to put the seed attachment files

The seed script `MainParkingDB_SeedData.sql` (section 11b) creates **15** attachment
records (~20% of the 74 feedbacks). To make those attachments resolvable, create the
matching folders under `web/` and place files with the exact `file_name`:

| feedback_id | Folder (create)                          | File name         |
|-------------|------------------------------------------|-------------------|
| 5           | `web/uploads/feedback/5/`                | `evidence-1.jpg`  |
| 10          | `web/uploads/feedback/10/`               | `photo-1.png`     |
| 15          | `web/uploads/feedback/15/`               | `receipt-1.jpg`   |
| 20          | `web/uploads/feedback/20/`               | `video-1.mp4`     |
| 25          | `web/uploads/feedback/25/`               | `spot-photo.jpg`  |
| 30          | `web/uploads/feedback/30/`               | `screenshot.png`  |
| 35          | `web/uploads/feedback/35/`               | `invoice.jpg`     |
| 40          | `web/uploads/feedback/40/`               | `sign-photo.jpg`  |
| 45          | `web/uploads/feedback/45/`               | `gate-video.mp4`  |
| 50          | `web/uploads/feedback/50/`               | `email-ss.png`    |
| 55          | `web/uploads/feedback/55/`               | `receipt-2.jpg`   |
| 60          | `web/uploads/feedback/60/`               | `kiosk.jpg`       |
| 65          | `web/uploads/feedback/65/`               | `app-ss.png`      |
| 70          | `web/uploads/feedback/70/`               | `suv-zone.jpg`    |
| 74          | `web/uploads/feedback/74/`               | `ramp-video.mp4`  |

Example for feedback `5`:

```
web/uploads/feedback/5/evidence-1.jpg
```

## Notes

- The DB stores `file_path = /uploads/feedback/{feedbackId}/{fileName}` (relative).
  Keep the physical file and the DB `file_name`/`file_path` in sync.
- Attachments are only metadata in the DB; dropping the files on disk is enough for
  the seed rows to be usable in dev (the app reads them back by `file_path`).
- Upload limits are configurable via `SystemConfig`:
  - `FEEDBACK_ATTACHMENT_MAX_SIZE_MB`
  - `FEEDBACK_ATTACHMENT_MAX_COUNT`
