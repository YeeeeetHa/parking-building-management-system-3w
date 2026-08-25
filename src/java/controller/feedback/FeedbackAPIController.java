package controller.feedback;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import javax.servlet.ServletException;
import javax.servlet.annotation.MultipartConfig;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.Part;

import controller.payment.PaymentSupport;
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

    private static final String STATUS_OPEN       = "Open";
    private static final String STATUS_PROCESSING = "Processing";
    private static final String STATUS_CONFIRMED  = "Confirmed";
    private static final String STATUS_REJECTED   = "Rejected";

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
            String captchaToken = null;
            String captchaAnswer = null;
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
                        case "captchaToken":  captchaToken  = blankToNull(val); break;
                        case "captchaAnswer": captchaAnswer = blankToNull(val); break;
                    }
                }
            }

            // ── 3. Build feedback entity ──
            Feedback feedback = new Feedback();
            Date now = new Date();
            feedback.setCreatedAt(now);
            feedback.setUpdatedAt(now);
            feedback.setStatus(STATUS_OPEN);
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

                // Security verification (math CAPTCHA) for guests
                if (PaymentSupport.captchaEnabled()
                        && !utils.CaptchaStore.getInstance().verifyCaptcha(captchaToken, captchaAnswer)) {
                    writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                            "Security verification failed. Please solve the math question and try again.");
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
                final List<FeedbackAttachment> savedAttachments = attachmentDao.findByFeedbackId(id);
                final String webRoot = resolveWebRoot(request);
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            GmailNotifier.sendFeedbackConfirmation(submittedFeedback, savedAttachments, webRoot);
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
     * Updates a feedback item's workflow status (manager/staff only).
     *
     * <p>Actions:
     * "received" -> Open to Processing;
     * "resolve"  -> Processing to Confirmed or Rejected (reply required).</p>
     */
    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        request.setCharacterEncoding("UTF-8");

        try {
            String token = requireFeedbackStaff(request, response);
            if (token == null) return;

            String body = readRequestBody(request);
            String feedbackIdStr = parseJsonAttribute(body, "feedbackId");
            String action = parseJsonAttribute(body, "action");

            if (feedbackIdStr == null || feedbackIdStr.trim().isEmpty()) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "feedbackId is required.");
                return;
            }
            if (action == null || action.trim().isEmpty()) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "action is required (received | resolve).");
                return;
            }

            Integer feedbackId;
            try {
                feedbackId = Integer.parseInt(feedbackIdStr.trim());
            } catch (NumberFormatException ex) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid feedbackId.");
                return;
            }

            Feedback feedback = feedbackDao.findFeedback(feedbackId);
            if (feedback == null) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Feedback not found.");
                return;
            }

            dto.Staff staff = resolveStaff(token);
            String currentStatus = feedback.getStatus() == null ? "" : feedback.getStatus().trim();

            if ("received".equalsIgnoreCase(action.trim())) {
                if (!isOpenStatus(currentStatus)) {
                    writeError(response, HttpServletResponse.SC_CONFLICT,
                            "Only Open feedback can be marked as received.");
                    return;
                }
                feedbackDao.updateFeedbackStatus(feedbackId, STATUS_PROCESSING,
                        feedback.getStaffNote(), feedback.getSeverity(), staff);
                feedback = feedbackDao.findFeedback(feedbackId);
                sendProcessingEmail(feedbackId, feedback);
                writeSuccess(response, feedbackId, STATUS_PROCESSING);
                return;
            }

            if ("resolve".equalsIgnoreCase(action.trim())) {
                String decision = parseJsonAttribute(body, "decision");
                String reply = parseJsonAttribute(body, "reply");

                if (!isProcessingStatus(currentStatus)) {
                    writeError(response, HttpServletResponse.SC_CONFLICT,
                            "Only Processing feedback can be resolved.");
                    return;
                }
                if (decision == null || (!STATUS_CONFIRMED.equalsIgnoreCase(decision.trim())
                        && !STATUS_REJECTED.equalsIgnoreCase(decision.trim()))) {
                    writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                            "decision must be Confirmed or Rejected.");
                    return;
                }
                if (reply == null || reply.trim().isEmpty()) {
                    writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                            "Reply to customer is required.");
                    return;
                }

                String targetStatus = STATUS_CONFIRMED.equalsIgnoreCase(decision.trim())
                        ? STATUS_CONFIRMED : STATUS_REJECTED;
                feedbackDao.updateFeedbackStatus(feedbackId, targetStatus,
                        reply.trim(), feedback.getSeverity(), staff);
                feedback = feedbackDao.findFeedback(feedbackId);
                sendResolutionEmail(feedbackId, feedback, targetStatus, reply.trim());
                writeSuccess(response, feedbackId, targetStatus);
                return;
            }

            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Unknown action. Use received | resolve.");
        } catch (RuntimeException exception) {
            handleError(response, "Unable to update feedback.", exception);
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

            FeedbackJpaController.FeedbackFilter filter = new FeedbackJpaController.FeedbackFilter();
            String statusFilter = value(request, "status").toLowerCase(Locale.ROOT);
            if (!statusFilter.isEmpty() && !"all".equals(statusFilter)) {
                filter.status = statusFilter;
            }
            String typeFilter = value(request, "type");
            if (typeFilter.isEmpty()) typeFilter = value(request, "feedbackType");
            if (!typeFilter.isEmpty()) {
                filter.type = typeFilter;
            }
            String dateFrom = value(request, "dateFrom");
            if (dateFrom.isEmpty()) dateFrom = value(request, "from");
            String dateTo = value(request, "dateTo");
            if (dateTo.isEmpty()) dateTo = value(request, "to");
            filter.startDate = parseDateParam(dateFrom, false);
            filter.endExclusive = parseDateParam(dateTo, true);
            filter.sort = normalizeSort(value(request, "sort"));

            int pageSize = parsePositiveInt(value(request, "pageSize"), 10, 50);
            int page = parsePositiveInt(value(request, "page"), 1, Integer.MAX_VALUE);

            int total = feedbackDao.countDirectory(filter);
            int totalPages = total == 0 ? 0 : (int) Math.ceil(total / (double) pageSize);
            if (totalPages > 0 && page > totalPages) {
                page = totalPages;
            } else if (total == 0) {
                page = 1;
            }

            int firstResult = (page - 1) * pageSize;
            List<Feedback> items = total == 0
                    ? new ArrayList<Feedback>()
                    : feedbackDao.findDirectoryPage(filter, firstResult, pageSize);

            List<Integer> ids = new ArrayList<Integer>(items.size());
            for (Feedback feedback : items) {
                if (feedback.getFeedbackId() != null) {
                    ids.add(feedback.getFeedbackId());
                }
            }
            Map<Integer, List<FeedbackAttachment>> attachmentsByFeedback = groupAttachments(ids);

            StringBuilder json = new StringBuilder("{\"success\":true,\"feedbacks\":[");
            boolean first = true;
            for (Feedback feedback : items) {
                if (!first) json.append(',');
                first = false;
                List<FeedbackAttachment> atts = attachmentsByFeedback.get(feedback.getFeedbackId());
                if (atts == null) atts = Collections.emptyList();
                appendFeedback(json, feedback, contextPath, atts);
            }
            json.append("],")
                .append("\"page\":").append(page).append(",")
                .append("\"pageSize\":").append(pageSize).append(",")
                .append("\"total\":").append(total).append(",")
                .append("\"totalPages\":").append(totalPages)
                .append("}");
            response.getWriter().write(json.toString());
        } catch (RuntimeException exception) {
            handleError(response, "Unable to load feedback.", exception);
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, OPTIONS");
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
        List<FeedbackAttachment> atts;
        try {
            atts = attachmentDao.findByFeedbackId(feedback.getFeedbackId());
        } catch (Exception ignored) {
            atts = Collections.emptyList();
        }
        appendFeedback(json, feedback, contextPath, atts);
    }

    private void appendFeedback(StringBuilder json, Feedback feedback, String contextPath,
            List<FeedbackAttachment> attachments) {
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

        json.append(",\"attachments\":[");
        boolean firstAtt = true;
        if (attachments != null) {
            for (FeedbackAttachment att : attachments) {
                if (!firstAtt) json.append(',');
                firstAtt = false;
                json.append("{\"attachmentId\":").append(att.getAttachmentId())
                    .append(",\"fileName\":\"").append(escape(att.getFileName()))
                    .append("\",\"filePath\":\"").append(escape(contextPath + att.getFilePath()))
                    .append("\",\"fileType\":\"").append(escape(att.getFileType()))
                    .append("\",\"fileSize\":").append(att.getFileSize())
                    .append("}");
            }
        }
        json.append(']');
        json.append('}');
    }

    private Map<Integer, List<FeedbackAttachment>> groupAttachments(List<Integer> ids) {
        Map<Integer, List<FeedbackAttachment>> grouped = new HashMap<Integer, List<FeedbackAttachment>>();
        if (ids == null || ids.isEmpty()) {
            return grouped;
        }
        List<FeedbackAttachment> atts = attachmentDao.findByFeedbackIds(ids);
        for (FeedbackAttachment att : atts) {
            if (att.getFeedback() == null || att.getFeedback().getFeedbackId() == null) continue;
            Integer feedbackId = att.getFeedback().getFeedbackId();
            List<FeedbackAttachment> list = grouped.get(feedbackId);
            if (list == null) {
                list = new ArrayList<FeedbackAttachment>();
                grouped.put(feedbackId, list);
            }
            list.add(att);
        }
        return grouped;
    }

    private int parsePositiveInt(String raw, int defaultValue, int max) {
        if (raw == null || raw.trim().isEmpty()) return defaultValue;
        try {
            int value = Integer.parseInt(raw.trim());
            if (value < 1) return defaultValue;
            return Math.min(value, max);
        } catch (NumberFormatException ignored) {
            return defaultValue;
        }
    }

    private Date parseDateParam(String raw, boolean endExclusive) {
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd");
            fmt.setLenient(false);
            Date parsed = fmt.parse(raw.trim());
            if (!endExclusive) return parsed;
            Calendar cal = Calendar.getInstance();
            cal.setTime(parsed);
            cal.add(Calendar.DATE, 1);
            return cal.getTime();
        } catch (ParseException ignored) {
            return null;
        }
    }

    private String normalizeSort(String raw) {
        String sort = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        if ("newest".equals(sort) || "oldest".equals(sort) || "id".equals(sort)) {
            return sort;
        }
        return "id";
    }

    /* ── Internal Utilities ─────────────────── */

    private String requireFeedbackStaff(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return AuthUtils.requireRole(request, response, sessionDao, "manager", "staff");
    }

    /** Resolves the currently authenticated staff member, or null. */
    private dto.Staff resolveStaff(String token) {
        if (token == null) return null;
        try {
            String staffId = sessionDao.getStaffIdByToken(token);
            if (staffId == null || staffId.trim().isEmpty()) return null;
            return JpaFactory.getStaffController().findStaff(Integer.parseInt(staffId.trim()));
        } catch (Exception ignored) {
            return null;
        }
    }

    /** Resolves the absolute web root path used to locate uploaded files. */
    private String resolveWebRoot(HttpServletRequest request) {
        try {
            String root = request.getServletContext().getRealPath("/");
            if (root != null && !root.trim().isEmpty()) return root;
        } catch (Exception ignored) { /* fall back below */ }
        return new File("web").getAbsolutePath();
    }

    /** Returns true for Open-like statuses (including legacy pending/new). */
    private boolean isOpenStatus(String status) {
        String s = status == null ? "" : status.trim().toLowerCase();
        return "open".equals(s) || "pending".equals(s) || "new".equals(s);
    }

    /** Returns true for Processing-like statuses (including legacy in_progress). */
    private boolean isProcessingStatus(String status) {
        String s = status == null ? "" : status.trim().toLowerCase();
        return "processing".equals(s) || "in_progress".equals(s);
    }

    /** Sends the processing email to the customer in the background. */
    private void sendProcessingEmail(Integer feedbackId, Feedback feedback) {
        if (feedback == null || feedback.getEmail() == null || feedback.getEmail().trim().isEmpty()) return;
        final Feedback toNotify = feedback;
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    GmailNotifier.sendFeedbackProcessing(toNotify);
                } catch (Exception ignored) {
                    java.util.logging.Logger.getLogger(FeedbackAPIController.class.getName())
                            .log(java.util.logging.Level.SEVERE,
                                    "Failed to send feedback processing email for #" + feedbackId, ignored);
                }
            }
        }, "feedback-processing-email-" + feedbackId).start();
    }

    /** Sends the resolution email to the customer in the background. */
    private void sendResolutionEmail(Integer feedbackId, Feedback feedback, String decision, String reply) {
        if (feedback == null || feedback.getEmail() == null || feedback.getEmail().trim().isEmpty()) return;
        final Feedback toNotify = feedback;
        final String finalDecision = decision;
        final String finalReply = reply;
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    GmailNotifier.sendFeedbackResolution(toNotify, finalDecision, finalReply);
                } catch (Exception ignored) {
                    java.util.logging.Logger.getLogger(FeedbackAPIController.class.getName())
                            .log(java.util.logging.Level.SEVERE,
                                    "Failed to send feedback resolution email for #" + feedbackId, ignored);
                }
            }
        }, "feedback-resolution-email-" + feedbackId).start();
    }

    /** Writes a success JSON payload with the new status. */
    private void writeSuccess(HttpServletResponse response, Integer feedbackId, String status) throws IOException {
        response.setStatus(HttpServletResponse.SC_OK);
        char dq = 34;
        response.getWriter().write("{" + dq + "success" + dq + ":true," + dq + "feedbackId" + dq + ":" + feedbackId
                + "," + dq + "status" + dq + ":" + dq + escape(status) + dq + "}");
    }

    /** Reads the raw request body as a UTF-8 string. */
    private String readRequestBody(HttpServletRequest request) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (java.io.BufferedReader reader = request.getReader()) {
            char[] buffer = new char[1024];
            int n;
            while ((n = reader.read(buffer)) != -1) {
                sb.append(buffer, 0, n);
            }
        }
        return sb.toString();
    }

    /** Extracts a string or number JSON attribute value without a JSON library. */
    private String parseJsonAttribute(String jsonBody, String attributeName) {
        if (jsonBody == null || jsonBody.isEmpty()) return null;
        char dq = 34; // double quote
        String key = dq + attributeName + dq;
        int keyIdx = jsonBody.indexOf(key);
        if (keyIdx < 0) return null;
        int colonIdx = jsonBody.indexOf(58, keyIdx + key.length());
        if (colonIdx < 0) return null;
        int start = colonIdx + 1;
        while (start < jsonBody.length() && Character.isWhitespace(jsonBody.charAt(start))) start++;
        if (start >= jsonBody.length()) return null;
        if (jsonBody.charAt(start) == dq) {
            int end = jsonBody.indexOf(dq, start + 1);
            if (end < 0) return null;
            return jsonBody.substring(start + 1, end);
        }
        int end = start;
        while (end < jsonBody.length() && (Character.isLetterOrDigit(jsonBody.charAt(end))
                || jsonBody.charAt(end) == 46 || jsonBody.charAt(end) == 95 || jsonBody.charAt(end) == 45)) end++;
        return jsonBody.substring(start, end);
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
        try (java.io.InputStream is = part.getInputStream();
             java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream()) {
            byte[] buffer = new byte[1024];
            int len;
            while ((len = is.read(buffer)) != -1) {
                baos.write(buffer, 0, len);
            }
            return baos.toString("UTF-8").trim();
        }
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
        return null;
    }
}
