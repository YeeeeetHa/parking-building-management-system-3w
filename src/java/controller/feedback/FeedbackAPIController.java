package controller.feedback;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import javax.servlet.ServletException;
import javax.servlet.annotation.MultipartConfig;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.Part;

import dao.CustomerJpaController;
import dao.FeedbackAttachmentJpaController;
import dao.FeedbackJpaController;
import utils.CustomerSessionManager;
import utils.SessionManager;
import dto.Customer;
import dto.Feedback;
import dto.FeedbackAttachment;

import utils.AuthUtils;
import utils.GmailNotifier;
import utils.InputValidator;
import utils.JpaFactory;

/**
 * Accepts customer feedback and lets managers update its workflow status.
 *
 * <p>Endpoints:
 * POST /api/feedback — submits feedback (multipart/form-data, auth-aware);
 * GET  /api/feedback — lists feedback for managers or a customer's own.</p>
 *
 * @author SmartParking Team
 */
@WebServlet(name = "FeedbackAPIController", urlPatterns = { "/api/feedback" })
@MultipartConfig(
    maxFileSize = 10 * 1024 * 1024,       // 10 MB per file
    maxRequestSize = 50 * 1024 * 1024,     // 50 MB total request
    fileSizeThreshold = 1024 * 1024        // 1 MB memory buffer before disk
)
public class FeedbackAPIController extends HttpServlet {

    private final FeedbackJpaController feedbackDao = JpaFactory.getFeedbackController();
    private final FeedbackAttachmentJpaController attachmentDao = JpaFactory.getFeedbackAttachmentController();
    private final SessionManager sessionDao = new SessionManager(JpaFactory.getStaffController());
    private final CustomerSessionManager custSessionDao = CustomerSessionManager.getInstance();
    private final CustomerJpaController customerDao = JpaFactory.getCustomerController();

    private static final long serialVersionUID = 2L;

    private static final String UPLOAD_DIR_RELATIVE = "/uploads/feedback";

    /* ── HTTP Method Handlers ───────────────── */

    /**
     * Accepts a public customer feedback submission.
     * Supports multipart/form-data for file uploads.
     * Detects auth state and applies the appropriate flow.
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        request.setCharacterEncoding("UTF-8");

        try {
            // ── 1. Detect auth state ──
            Integer customerId = resolveCustomerIdFromRequest(request);
            Customer customer = null;
            if (customerId != null) {
                customer = customerDao.findCustomer(customerId);
            }
            boolean isAuthenticated = customer != null;

            // ── 2. Read form fields ──
            String customerName = null;
            String email = null;
            String feedbackType = null;
            String content = null;
            List<Part> attachmentParts = new ArrayList<>();

            Collection<Part> parts = request.getParts();
            for (Part part : parts) {
                String partName = part.getName();
                if ("attachments".equals(partName) && part.getSize() > 0) {
                    attachmentParts.add(part);
                } else if (!"attachments".equals(partName)) {
                    String val = readPartValue(part);
                    switch (partName) {
                        case "customerName":  customerName  = blankToNull(val); break;
                        case "email":         email         = blankToNull(val); break;
                        case "feedbackType":  feedbackType  = blankToNull(val); break;
                        case "content":       content       = blankToNull(val); break;
                    }
                }
            }

            // ── 3. Build feedback entity ──
            Feedback feedback = new Feedback();
            Date now = new Date();
            feedback.setCreatedAt(now);
            feedback.setUpdatedAt(now);
            feedback.setStatus("pending");
            feedback.setFeedbackType(feedbackType);
            feedback.setContent(content);

            // ── 3a. Authenticated path ──
            if (isAuthenticated) {
                feedback.setCustomer(customer);
                feedback.setCustomerName(customer.getName());
                feedback.setEmail(customer.getEmail());

                if (feedbackType == null || content == null) {
                    writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                            "Issue type and description are required.");
                    return;
                }
            }
            // ── 3b. Guest path ──
            else {
                feedback.setCustomerName(customerName);
                feedback.setEmail(email);

                // Validate required guest fields
                if (customerName == null
                        || feedbackType == null || content == null) {
                    writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                            "Full name, issue type, and description are required.");
                    return;
                }

                // Name format validation
                if (!InputValidator.isValidVietnameseName(customerName)) {
                    writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                            "Customer name must contain only letters, spaces, apostrophes, dots, or hyphens.");
                    return;
                }

                // Email format (required for guest)
                if (email == null || email.isEmpty()) {
                    writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                            "Email is required for guest feedback submissions.");
                    return;
                }
                if (!InputValidator.isValidEmail(email)) {
                    writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                            "Invalid email address format.");
                    return;
                }
            }

            // ── 4. Persist feedback ──
            Integer id = feedbackDao.createFeedback(feedback);

            // ── 5. Save uploaded files ──
            if (!attachmentParts.isEmpty()) {
                saveAttachments(request, id, attachmentParts);
            }

            // ── 6. Send confirmation email (best-effort, async so the submit isn't blocked) ──
            if (feedback.getEmail() != null && !feedback.getEmail().trim().isEmpty()) {
                final Feedback submittedFeedback = feedback;
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            GmailNotifier.sendFeedbackConfirmation(submittedFeedback);
                        } catch (Exception ignored) {
                            java.util.logging.Logger.getLogger(FeedbackAPIController.class.getName())
                                    .log(java.util.logging.Level.SEVERE,
                                            "Failed to send feedback confirmation email for #" + id, ignored);
                        }
                    }
                }, "feedback-email-" + id).start();
            }

            // ── 7. Return success ──
            response.setStatus(HttpServletResponse.SC_CREATED);
            response.getWriter().write("{\"success\":true,\"feedbackId\":" + id + "}");
        } catch (RuntimeException exception) {
            handleError(response, "Unable to save feedback.", exception);
        }
    }

    /**
     * Returns feedback records.
     * Customer-auth returns only that customer's feedback.
     * Staff-auth returns all with optional filters.
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        String contextPath = request.getContextPath(); // e.g. "/Parking_Slot" or ""
        try {
            Integer customerId = resolveCustomerIdFromRequest(request);
            if (customerId != null) {
                List<Feedback> items = feedbackDao.findFeedbackByCustomerId(customerId);
                StringBuilder json = new StringBuilder("[");
                for (Feedback feedback : items) {
                    if (json.length() > 1) json.append(',');
                    appendFeedback(json, feedback, contextPath);
                }
                response.getWriter().write(json.append(']').toString());
                return;
            }

            if (requireFeedbackStaff(request, response) == null) return;

            String statusFilter = value(request, "status").toLowerCase(Locale.ROOT);
            String typeFilter = value(request, "type");
            if (typeFilter.isEmpty()) typeFilter = value(request, "feedbackType");
            typeFilter = typeFilter.toLowerCase(Locale.ROOT);
            String dateFrom = value(request, "dateFrom");
            if (dateFrom.isEmpty()) dateFrom = value(request, "from");
            String dateTo = value(request, "dateTo");
            if (dateTo.isEmpty()) dateTo = value(request, "to");

            Date fromDate = null, toDate = null;
            SimpleDateFormat dateOnlyParser = new SimpleDateFormat("yyyy-MM-dd");
            if (!dateFrom.isEmpty()) {
                try { fromDate = dateOnlyParser.parse(dateFrom); } catch (Exception e) {}
            }
            if (!dateTo.isEmpty()) {
                try {
                    Date parsedTo = dateOnlyParser.parse(dateTo);
                    java.util.Calendar cal = java.util.Calendar.getInstance();
                    cal.setTime(parsedTo);
                    cal.set(java.util.Calendar.HOUR_OF_DAY, 23);
                    cal.set(java.util.Calendar.MINUTE, 59);
                    cal.set(java.util.Calendar.SECOND, 59);
                    cal.set(java.util.Calendar.MILLISECOND, 999);
                    toDate = cal.getTime();
                } catch (Exception e) {}
            }

            List<Feedback> items = feedbackDao.findFeedbackEntities();

            java.util.Collections.sort(items, new java.util.Comparator<Feedback>() {
                @Override
                public int compare(Feedback f1, Feedback f2) {
                    int id1 = f1.getFeedbackId() == null ? 0 : f1.getFeedbackId();
                    int id2 = f2.getFeedbackId() == null ? 0 : f2.getFeedbackId();
                    if (id1 != id2) return Integer.compare(id1, id2);
                    if (f1.getCreatedAt() != null && f2.getCreatedAt() != null)
                        return f1.getCreatedAt().compareTo(f2.getCreatedAt());
                    return 0;
                }
            });

            StringBuilder json = new StringBuilder("[");
            for (Feedback feedback : items) {
                if (!statusFilter.isEmpty() && !"all".equals(statusFilter)) {
                    String s = (feedback.getStatus() == null ? "" : feedback.getStatus())
                            .toLowerCase(Locale.ROOT).replace('-', '_');
                    String targetStatus = statusFilter.replace('-', '_');
                    if (!s.equals(targetStatus)) {
                        boolean match = (targetStatus.equals("pending") && (s.equals("new") || s.equals("open")))
                                || (targetStatus.equals("in_progress") && s.equals("processing"))
                                || (targetStatus.equals("resolved") && (s.equals("closed") || s.equals("completed")));
                        if (!match) continue;
                    }
                }
                if (!typeFilter.isEmpty() && (feedback.getFeedbackType() == null
                        || !feedback.getFeedbackType().toLowerCase(Locale.ROOT).contains(typeFilter))) continue;

                Date fbDate = feedback.getCreatedAt();
                if (fromDate != null && (fbDate == null || fbDate.before(fromDate))) continue;
                if (toDate != null && (fbDate == null || fbDate.after(toDate))) continue;

                if (json.length() > 1) json.append(',');
                appendFeedback(json, feedback, contextPath);
            }
            response.getWriter().write(json.append(']').toString());
        } catch (RuntimeException exception) {
            handleError(response, "Unable to load feedback.", exception);
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    /* ── Attachment Handling ────────────────── */

    /**
     * Saves uploaded file parts to the filesystem and persists FeedbackAttachment records.
     */
    private void saveAttachments(HttpServletRequest request, Integer feedbackId,
                                  List<Part> parts) throws IOException {
        int maxCount = getMaxAttachmentCount();
        long maxSizeBytes = getMaxAttachmentSize();

        String uploadRoot = request.getServletContext().getRealPath(UPLOAD_DIR_RELATIVE);
        if (uploadRoot == null || uploadRoot.trim().isEmpty()) {
            uploadRoot = new File("web", UPLOAD_DIR_RELATIVE).getAbsolutePath();
        }
        File feedbackDir = new File(uploadRoot, String.valueOf(feedbackId));
        if (!feedbackDir.exists()) {
            feedbackDir.mkdirs();
        }

        int count = 0;
        for (Part part : parts) {
            if (count >= maxCount) break;

            String submittedFileName = extractFileName(part);
            if (submittedFileName == null || submittedFileName.isEmpty()) continue;

            // Validate MIME type
            String mimeType = part.getContentType();
            if (mimeType == null || (!mimeType.startsWith("image/") && !mimeType.startsWith("video/"))) {
                continue; // skip non-image/video files
            }

            // Validate file size (runtime limit from SystemConfig)
            if (part.getSize() > maxSizeBytes) {
                continue; // skip oversized files
            }

            // Generate unique filename
            String ext = "";
            int dotIdx = submittedFileName.lastIndexOf('.');
            if (dotIdx >= 0) ext = submittedFileName.substring(dotIdx);
            String uniqueName = UUID.randomUUID().toString() + ext;

            // Save to disk
            File destFile = new File(feedbackDir, uniqueName);
            Path destPath = destFile.toPath();
            Files.copy(part.getInputStream(), destPath, StandardCopyOption.REPLACE_EXISTING);

            // Persist metadata
            FeedbackAttachment att = new FeedbackAttachment();
            Feedback fbRef = new Feedback();
            fbRef.setFeedbackId(feedbackId);
            att.setFeedback(fbRef);
            att.setFileName(submittedFileName);
            att.setFilePath(UPLOAD_DIR_RELATIVE + "/" + feedbackId + "/" + uniqueName);
            att.setFileType(mimeType);
            att.setFileSize(part.getSize());
            att.setUploadedAt(new Date());

            attachmentDao.create(att);
            count++;
        }
    }

    private String extractFileName(Part part) {
        String disposition = part.getHeader("content-disposition");
        if (disposition == null) return null;
        for (String token : disposition.split(";")) {
            token = token.trim();
            if (token.startsWith("filename")) {
                String name = token.substring(token.indexOf('=') + 1).trim();
                return name.replaceAll("^\"|\"$", ""); // strip surrounding quotes
            }
        }
        return null;
    }

    /* ── SystemConfig Helpers ───────────────── */

    private long getMaxAttachmentSize() {
        String mb = JpaFactory.getSystemConfigController().getValue("FEEDBACK_ATTACHMENT_MAX_SIZE_MB");
        long value = 10;
        try { value = Long.parseLong(mb); } catch (Exception ignored) {}
        return Math.max(1, Math.min(value, 100)) * 1024 * 1024;
    }

    private int getMaxAttachmentCount() {
        String count = JpaFactory.getSystemConfigController().getValue("FEEDBACK_ATTACHMENT_MAX_COUNT");
        int value = 5;
        try { value = Integer.parseInt(count); } catch (Exception ignored) {}
        return Math.max(1, Math.min(value, 20));
    }

    /* ── Serialization ──────────────────────── */

    private void appendFeedback(StringBuilder json, Feedback feedback, String contextPath) {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        String createdAtStr = feedback.getCreatedAt() != null ? sdf.format(feedback.getCreatedAt())
                : (feedback.getUpdatedAt() != null ? sdf.format(feedback.getUpdatedAt()) : "");
        String resolvedAtStr = feedback.getResolvedAt() != null ? sdf.format(feedback.getResolvedAt()) : "";
        String updatedAtStr = feedback.getUpdatedAt() != null ? sdf.format(feedback.getUpdatedAt()) : "";

        json.append("{\"feedbackId\":").append(feedback.getFeedbackId())
                .append(",\"customerName\":\"").append(escape(feedback.getCustomerName()))
                .append("\",\"email\":\"").append(escape(feedback.getEmail()))
                .append("\",\"feedbackType\":\"").append(escape(feedback.getFeedbackType()))
                .append("\",\"content\":\"").append(escape(feedback.getContent()))
                .append("\",\"status\":\"").append(escape(feedback.getStatus()))
                .append("\",\"handledBy\":\"").append(escape(feedback.getHandledBy() == null ? "" : feedback.getHandledBy().getName()))
                .append("\",\"createdAt\":\"").append(createdAtStr)
                .append("\",\"submittedAt\":\"").append(createdAtStr)
                .append("\",\"resolvedAt\":\"").append(resolvedAtStr)
                .append("\",\"updatedAt\":\"").append(updatedAtStr)
                .append("\",\"staffNote\":\"").append(escape(feedback.getStaffNote()))
                .append("\"");

        // Include attachments array
        try {
            List<FeedbackAttachment> atts = attachmentDao.findByFeedbackId(feedback.getFeedbackId());
            json.append(",\"attachments\":[");
            boolean firstAtt = true;
            for (FeedbackAttachment att : atts) {
                if (!firstAtt) json.append(',');
                firstAtt = false;
                json.append("{\"attachmentId\":").append(att.getAttachmentId())
                    .append(",\"fileName\":\"").append(escape(att.getFileName()))
                    .append("\",\"filePath\":\"").append(escape(contextPath + att.getFilePath()))
                    .append("\",\"fileType\":\"").append(escape(att.getFileType()))
                    .append("\",\"fileSize\":").append(att.getFileSize())
                    .append("}");
            }
            json.append(']');
        } catch (Exception ignored) {
            json.append(",\"attachments\":[]");
        }

        json.append('}');
    }

    /* ── Internal Utilities ─────────────────── */

    private String requireFeedbackStaff(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return AuthUtils.requireRole(request, response, sessionDao, "manager", "staff");
    }

    private String value(HttpServletRequest request, String name) { return trim(request.getParameter(name)); }
    private String blankToNull(String value) { return blank(value) ? null : value; }
    private boolean blank(String value) { return trim(value).isEmpty(); }
    private String trim(String value) { return value == null ? "" : value.trim(); }
    private String escape(String value) {
        return trim(value).replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
    }
    private void prepareJson(HttpServletResponse response) {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
    }
    private void writeError(HttpServletResponse response, int status, String message) throws IOException {
        prepareJson(response);
        response.setStatus(status);
        response.getWriter().write("{\"success\":false,\"message\":\"" + escape(message) + "\"}");
    }
    private void handleError(HttpServletResponse response, String message, RuntimeException exception) throws IOException {
        log(message, exception);
        writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, message);
    }
    /** Reads the value of a non-file Part as a UTF-8 string. */
    private String readPartValue(Part part) throws IOException {
        if (part == null) return "";
        java.io.InputStream is = part.getInputStream();
        byte[] bytes = new byte[is.available()];
        is.read(bytes);
        return new String(bytes, "UTF-8").trim();
    }

    private Integer resolveCustomerIdFromRequest(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7).trim();
            if (!token.isEmpty()) {
                Integer customerId = custSessionDao.getCustomerIdByToken(token);
                if (customerId != null) return customerId;
            }
        }
        String customerIdParam = value(request, "customerId");
        if (!customerIdParam.isEmpty()) {
            try { return Integer.parseInt(customerIdParam); }
            catch (NumberFormatException ignored) {}
        }
        return null;
    }
}
