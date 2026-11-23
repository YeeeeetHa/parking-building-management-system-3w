package controller.feedback;

import dao.StaffJpaController;
import dao.SystemConfigJpaController;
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
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.Part;

import controller.BaseHttpServlet;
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
import utils.JsonResponse;

/**
 * Accepts public/customer feedback and lets staff (admin/manager/staff) triage it.
 *
 * <p>Endpoints:
 * <ul>
 *   <li>{@code POST /api/v1/public/feedback} — guest feedback submission (multipart/form-data + CAPTCHA)</li>
 *   <li>{@code POST /api/v1/customer/feedback} — authenticated customer feedback submission</li>
 *   <li>{@code GET  /api/v1/customer/feedback} — list signed-in customer's own feedback</li>
 *   <li>{@code GET  /api/v1/feedback} — staff paginated directory</li>
 *   <li>{@code POST /api/v1/feedback/{id}/acknowledge} — mark Open feedback as Processing</li>
 *   <li>{@code POST /api/v1/feedback/{id}/resolve} — resolve Processing feedback (Confirmed / Rejected)</li>
 * </ul></p>
 *
 * @author SmartParking Team
 */
@WebServlet(name = "FeedbackAPIController", urlPatterns = {
        "/api/v1/public/feedback",
        "/api/v1/customer/feedback",
        "/api/v1/feedback",
        "/api/v1/feedback/*" })
@MultipartConfig(
    maxFileSize = 10 * 1024 * 1024,       // 10 MB per file
    maxRequestSize = 50 * 1024 * 1024,     // 50 MB total request
    fileSizeThreshold = 1024 * 1024        // 1 MB memory buffer before disk
)
public class FeedbackAPIController extends BaseHttpServlet {

    private final FeedbackJpaController feedbackDao = JpaFactory.get(FeedbackJpaController.class);
    private final FeedbackAttachmentJpaController attachmentDao = JpaFactory.get(FeedbackAttachmentJpaController.class);
    private final SessionManager sessionDao = new SessionManager(JpaFactory.get(StaffJpaController.class));
    private final CustomerSessionManager custSessionDao = CustomerSessionManager.getInstance();
    private final CustomerJpaController customerDao = JpaFactory.get(CustomerJpaController.class);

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
        JsonResponse.prepare(response);
        request.setCharacterEncoding("UTF-8");

        String servletPath = request.getServletPath();
        if ("/api/v1/feedback".equals(servletPath)) {
            handleStaffWorkflowAction(request, response);
            return;
        }
        if (!"/api/v1/public/feedback".equals(servletPath) && !"/api/v1/customer/feedback".equals(servletPath)) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            return;
        }

        try {
            // ── 1. Detect auth state ──
            boolean isCustomerEndpoint = "/api/v1/customer/feedback".equals(servletPath);
            Integer customerId = isCustomerEndpoint ? resolveCustomerId(request) : resolveCustomerIdFromRequest(request);
            Customer customer = null;
            if (customerId != null) {
                customer = customerDao.findCustomer(customerId);
            }
            if (isCustomerEndpoint && (customerId == null || customer == null)) {
                JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED, "Customer sign-in is required.");
                return;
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
                    JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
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
                    JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                            "Full name, issue type, and description are required.");
                    return;
                }

                // Name format validation
                if (!InputValidator.isValidVietnameseName(customerName)) {
                    JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                            "Customer name must contain only letters, spaces, apostrophes, dots, or hyphens.");
                    return;
                }

                // Email format (required for guest)
                if (email == null) {
                    JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                            "Email is required for guest feedback submissions.");
                    return;
                }
                if (!InputValidator.isValidEmail(email)) {
                    JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                            "Invalid email address format.");
                    return;
                }

                // Security verification (math CAPTCHA) for guests
                if (PaymentSupport.captchaEnabled()
                        && !utils.CaptchaStore.getInstance().verifyCaptcha(captchaToken, captchaAnswer)) {
                    JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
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
            JsonResponse.created(response, "feedbackId", id);
        } catch (RuntimeException exception) {
            handleError(response, "Unable to save feedback.", exception);
        }
    }

    private void handleStaffWorkflowAction(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        try {
            String token = requireFeedbackStaff(request, response);
            if (token == null) return;

            String[] segs = pathSegments(request);
            if (segs.length != 2) {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
                return;
            }
            Integer feedbackId = parsePositiveInt(segs[0]);
            String actionSegment = segs[1];
            if (feedbackId == null) {
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid feedbackId.");
                return;
            }

            Feedback feedback = feedbackDao.findFeedback(feedbackId);
            if (feedback == null) {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Feedback not found.");
                return;
            }

            dto.Staff staff = resolveStaff(token);
            String currentStatus = feedback.getStatus() == null ? "" : feedback.getStatus().trim();

            if ("acknowledge".equalsIgnoreCase(actionSegment)) {
                if (!isOpenStatus(currentStatus)) {
                    JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                            "Only Open feedback can be marked as received.");
                    return;
                }
                feedbackDao.updateFeedbackStatus(feedbackId, STATUS_PROCESSING,
                        feedback.getStaffNote(), feedback.getSeverity(), staff);
                feedback = feedbackDao.findFeedback(feedbackId);
                sendProcessingEmail(feedbackId, feedback);
                JsonResponse.ok(response, "feedbackId", feedbackId, "status", STATUS_PROCESSING);
                return;
            }

            if ("resolve".equalsIgnoreCase(actionSegment)) {
                String rawBody = readBody(request);
                com.google.gson.JsonObject json = parseJsonObject(rawBody);
                Map<String, String> form = parseFormBody(rawBody);
                String decision = extractParam(request, json, form, "decision");
                String reply = extractParam(request, json, form, "reply");

                if (!isProcessingStatus(currentStatus)) {
                    JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                            "Only Processing feedback can be resolved.");
                    return;
                }
                if (decision == null || (!STATUS_CONFIRMED.equalsIgnoreCase(decision.trim())
                        && !STATUS_REJECTED.equalsIgnoreCase(decision.trim()))) {
                    JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                            "decision must be Confirmed or Rejected.");
                    return;
                }
                if (reply == null || reply.trim().isEmpty()) {
                    JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                            "Reply to customer is required.");
                    return;
                }

                String targetStatus = STATUS_CONFIRMED.equalsIgnoreCase(decision.trim())
                        ? STATUS_CONFIRMED : STATUS_REJECTED;
                feedbackDao.updateFeedbackStatus(feedbackId, targetStatus,
                        reply.trim(), feedback.getSeverity(), staff);
                feedback = feedbackDao.findFeedback(feedbackId);
                sendResolutionEmail(feedbackId, feedback, targetStatus, reply.trim());
                JsonResponse.ok(response, "feedbackId", feedbackId, "status", targetStatus);
                return;
            }

            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND,
                    "Unknown feedback action. Use acknowledge | resolve.");
        } catch (RuntimeException exception) {
            handleError(response, "Unable to update feedback.", exception);
        }
    }

    /**
     * Returns feedback records.
     * {@code /api/v1/customer/feedback} returns the customer's own feedback.
     * {@code /api/v1/feedback} returns all with optional filters for staff/manager/admin.
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        String contextPath = request.getContextPath();
        String servletPath = request.getServletPath();
        try {
            if ("/api/v1/customer/feedback".equals(servletPath)) {
                Integer customerId = resolveCustomerId(request);
                if (customerId == null) {
                    JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED, "Customer sign-in is required.");
                    return;
                }
                List<Feedback> items = feedbackDao.findFeedbackByCustomerId(customerId);
                JsonResponse.send(response, JsonResponse.mapList(items, fb -> feedbackMap(fb, contextPath)));
                return;
            }

            if (!"/api/v1/feedback".equals(servletPath) || pathSegments(request).length != 0) {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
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

            List<Object> feedbacks = JsonResponse.mapList(items, fb ->
                    feedbackMap(fb, contextPath, attachmentsByFeedback.get(fb.getFeedbackId())));
            JsonResponse.ok(response, "feedbacks", feedbacks,
                    "page", page, "pageSize", pageSize, "total", total, "totalPages", totalPages);
        } catch (RuntimeException exception) {
            handleError(response, "Unable to load feedback.", exception);
        }
    }

    @Override protected String getAllowedMethods() { return "GET, POST, OPTIONS"; }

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
        String mb = JpaFactory.get(SystemConfigJpaController.class).getValue("FEEDBACK_ATTACHMENT_MAX_SIZE_MB");
        long value = 10;
        try { value = Long.parseLong(mb); } catch (Exception ignored) {}
        return Math.max(1, Math.min(value, 100)) * 1024 * 1024;
    }

    private int getMaxAttachmentCount() {
        String count = JpaFactory.get(SystemConfigJpaController.class).getValue("FEEDBACK_ATTACHMENT_MAX_COUNT");
        int value = 5;
        try { value = Integer.parseInt(count); } catch (Exception ignored) {}
        return Math.max(1, Math.min(value, 20));
    }

    /* ── Serialization ──────────────────────── */

    private Map<String, Object> feedbackMap(Feedback feedback, String contextPath) {
        List<FeedbackAttachment> atts;
        try {
            atts = attachmentDao.findByFeedbackId(feedback.getFeedbackId());
        } catch (Exception ignored) {
            atts = Collections.emptyList();
        }
        return feedbackMap(feedback, contextPath, atts);
    }

    private Map<String, Object> feedbackMap(Feedback feedback, String contextPath,
            List<FeedbackAttachment> attachments) {
        Date createdDate = feedback.getCreatedAt() != null ? feedback.getCreatedAt() : feedback.getUpdatedAt();
        String createdAtStr = JsonResponse.fmtDate(createdDate, "yyyy-MM-dd HH:mm:ss");
        return JsonResponse.obj(
                "feedbackId", feedback.getFeedbackId(), "customerName", JsonResponse.str(feedback.getCustomerName()),
                "email", JsonResponse.str(feedback.getEmail()), "feedbackType", JsonResponse.str(feedback.getFeedbackType()),
                "content", JsonResponse.str(feedback.getContent()), "status", JsonResponse.str(feedback.getStatus()),
                "handledBy", feedback.getHandledBy() == null ? "" : JsonResponse.str(feedback.getHandledBy().getName()),
                "createdAt", createdAtStr, "submittedAt", createdAtStr,
                "resolvedAt", JsonResponse.fmtDate(feedback.getResolvedAt(), "yyyy-MM-dd HH:mm:ss"),
                "updatedAt", JsonResponse.fmtDate(feedback.getUpdatedAt(), "yyyy-MM-dd HH:mm:ss"),
                "staffNote", JsonResponse.str(feedback.getStaffNote()),
                "attachments", JsonResponse.mapList(attachments, att -> JsonResponse.obj(
                        "attachmentId", att.getAttachmentId(), "fileName", JsonResponse.str(att.getFileName()),
                        "filePath", JsonResponse.str(contextPath) + JsonResponse.str(att.getFilePath()),
                        "fileType", JsonResponse.str(att.getFileType()), "fileSize", att.getFileSize())));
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
        if ("newest".equals(sort) || "oldest".equals(sort)) {
            return sort;
        }
        return "id";
    }

    /* ── Internal Utilities ─────────────────── */

    private String requireFeedbackStaff(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return AuthUtils.requireRole(request, response, sessionDao, "admin", "manager", "staff");
    }

    /** Resolves the currently authenticated staff member, or null. */
    private dto.Staff resolveStaff(String token) {
        if (token == null) return null;
        try {
            String staffId = sessionDao.getStaffIdByToken(token);
            if (staffId == null || staffId.trim().isEmpty()) return null;
            return JpaFactory.get(StaffJpaController.class).findStaff(Integer.parseInt(staffId.trim()));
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

    private String value(HttpServletRequest request, String name) { return trim(request.getParameter(name)); }
    private String blankToNull(String value) { return blank(value) ? null : value; }
    private boolean blank(String value) { return trim(value).isEmpty(); }
    private String trim(String value) { return value == null ? "" : value.trim(); }
    private void handleError(HttpServletResponse response, String message, RuntimeException exception) throws IOException {
        log(message, exception);
        JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, message);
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
