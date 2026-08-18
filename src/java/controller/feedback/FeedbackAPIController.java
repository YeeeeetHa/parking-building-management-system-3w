package controller.feedback;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URLDecoder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collection;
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

import dao.AuditlogJpaController;
import dao.CustomerJpaController;
import dao.DamageincidentJpaController;
import dao.FeedbackAttachmentJpaController;
import dao.FeedbackJpaController;
import utils.CustomerSessionManager;
import utils.SessionManager;
import dto.Booking;
import dto.Customer;
import dto.Damageincident;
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
 * GET  /api/feedback — lists feedback for managers or a customer's own;
 * PUT  /api/feedback — updates one feedback item.</p>
 *
 * @author SmartParking Team
 */
@WebServlet(name = "FeedbackAPIController", urlPatterns = { "/api/feedback", "/api/feedback/*" })
@MultipartConfig(
    maxFileSize = 10 * 1024 * 1024,       // 10 MB per file
    maxRequestSize = 50 * 1024 * 1024,     // 50 MB total request
    fileSizeThreshold = 1024 * 1024        // 1 MB memory buffer before disk
)
public class FeedbackAPIController extends HttpServlet {

    private final FeedbackJpaController feedbackDao = JpaFactory.getFeedbackController();
    private final FeedbackAttachmentJpaController attachmentDao = JpaFactory.getFeedbackAttachmentController();
    private final DamageincidentJpaController damageIncidentDao = JpaFactory.getDamageincidentController();
    private final AuditlogJpaController auditLogDao = JpaFactory.getAuditlogController();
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

        // Escalation endpoint: POST /api/feedback/{id}/escalate (manager only)
        String pathInfo = request.getPathInfo();
        if (pathInfo != null && !pathInfo.isEmpty() && !"/".equals(pathInfo)) {
            try {
                handleFeedbackEscalate(request, response, pathInfo);
            } catch (RuntimeException exception) {
                handleError(response, "Unable to escalate feedback.", exception);
            }
            return;
        }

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
            String phone = null;
            String email = null;
            String licensePlate = null;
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
                        case "phone":         phone         = blankToNull(val); break;
                        case "email":         email         = blankToNull(val); break;
                        case "licensePlate":  licensePlate  = blankToNull(val); break;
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
                feedback.setPhone(customer.getPhone());
                feedback.setEmail(customer.getEmail());
                // License plate: pull from most recent booking
                String plateFromBooking = resolveRecentLicensePlate(customerId);
                feedback.setLicensePlate(plateFromBooking);

                if (feedbackType == null || content == null) {
                    writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                            "Issue type and description are required.");
                    return;
                }
            }
            // ── 3b. Guest path ──
            else {
                feedback.setCustomerName(customerName);
                feedback.setPhone(phone);
                feedback.setEmail(email);
                feedback.setLicensePlate(licensePlate);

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

                // Phone format (if provided)
                if (phone != null && !InputValidator.isValidPhone(phone)) {
                    writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                            "Phone number must start with 0 and contain 9–11 digits.");
                    return;
                }

                // Email format (if provided; required for guest)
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

            // ── 4. Auto-compute severity ──
            feedback.setSeverity(computeSeverity(feedbackType, content));

            // ── 5. Persist feedback ──
            Integer id = feedbackDao.createFeedback(feedback);

            // ── 6. Save uploaded files ──
            if (!attachmentParts.isEmpty()) {
                saveAttachments(request, id, attachmentParts);
            }

            // ── 7. Send confirmation email (best-effort) ──
            if (feedback.getEmail() != null && !feedback.getEmail().trim().isEmpty()) {
                try {
                    GmailNotifier.sendFeedbackConfirmation(feedback);
                } catch (Exception ignored) {
                    log("Failed to send feedback confirmation email for #" + id);
                }
            }

            // ── 8. Return success ──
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
            String severityFilter = value(request, "severity").toLowerCase(Locale.ROOT);
            String typeFilter = value(request, "type");
            if (typeFilter.isEmpty()) typeFilter = value(request, "feedbackType");
            typeFilter = typeFilter.toLowerCase(Locale.ROOT);
            String phoneFilter = value(request, "phone").toLowerCase(Locale.ROOT);
            String plateFilter = value(request, "plate");
            if (plateFilter.isEmpty()) plateFilter = value(request, "licensePlate");
            plateFilter = plateFilter.toLowerCase(Locale.ROOT);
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
                String itemSeverity = (feedback.getSeverity() == null || feedback.getSeverity().trim().isEmpty())
                        ? "low" : feedback.getSeverity().trim().toLowerCase(Locale.ROOT);
                if (!severityFilter.isEmpty() && !"all".equals(severityFilter) && !severityFilter.equals(itemSeverity)) continue;
                if (!typeFilter.isEmpty() && (feedback.getFeedbackType() == null
                        || !feedback.getFeedbackType().toLowerCase(Locale.ROOT).contains(typeFilter))) continue;
                if (!phoneFilter.isEmpty() && (feedback.getPhone() == null
                        || !feedback.getPhone().toLowerCase(Locale.ROOT).contains(phoneFilter))) continue;
                if (!plateFilter.isEmpty() && (feedback.getLicensePlate() == null
                        || !feedback.getLicensePlate().toLowerCase(Locale.ROOT).contains(plateFilter))) continue;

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

    /**
     * Updates feedback status and a manager's response note.
     */
    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        try {
            String token = requireFeedbackStaff(request, response);
            if (token == null) return;
            Map<String, String> form = readFormBody(request);
            Integer feedbackId = positive(value(request, form, "feedbackId"));
            String status = value(request, form, "status").toLowerCase(Locale.ROOT);
            String severity = value(request, form, "severity");
            String staffNote = value(request, form, "staffNote");
            if (feedbackId == null || status.isEmpty()) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid feedback ID or status.");
                return;
            }
            if (blank(staffNote)) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "A staff note is required.");
                return;
            }

            dto.Staff handledByStaff = null;
            String staffIdStr = sessionDao.getStaffIdByToken(token);
            if (staffIdStr != null && !staffIdStr.isEmpty()) {
                try {
                    handledByStaff = JpaFactory.getStaffController().findStaff(Integer.parseInt(staffIdStr));
                } catch (Exception ignored) {}
            }

            Feedback updated = feedbackDao.updateFeedbackStatus(
                    feedbackId, status, blankToNull(staffNote),
                    blankToNull(severity), handledByStaff);
            if (updated == null) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Feedback not found.");
                return;
            }
            recordAudit(token, feedbackId, status);
            response.getWriter().write("{\"success\":true}");
        } catch (RuntimeException exception) {
            handleError(response, "Unable to update feedback.", exception);
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    /* ── Feedback Escalation ─────────────────── */

    /**
     * Escalates a feedback item into an infrastructure damage incident.
     * Manager only. Path: {@code /{feedbackId}/escalate}.
     *
     * @param request the request carrying optional severity/cost/description
     * @param response the JSON response
     * @param pathInfo the raw servlet path info
     * @throws IOException if writing the response fails
     */
    private void handleFeedbackEscalate(HttpServletRequest request, HttpServletResponse response,
            String pathInfo) throws IOException {
        String token = AuthUtils.requireRole(request, response, sessionDao, "manager");
        if (token == null) return;

        String cleaned = pathInfo.startsWith("/") ? pathInfo.substring(1) : pathInfo;
        String[] parts = cleaned.split("/");
        Integer feedbackId = parts.length >= 1 ? positive(parts[0]) : null;
        if (feedbackId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid feedback ID.");
            return;
        }

        Feedback feedback = feedbackDao.findFeedback(feedbackId);
        if (feedback == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Feedback not found.");
            return;
        }

        dto.Staff staff = resolveStaff(token);
        Integer staffId = staff != null ? staff.getStaffId() : null;
        if (staffId == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Unable to resolve the staff account for escalation.");
            return;
        }

        String body = readBody(request);
        String severity = trim(value(request, body, "severity")).toLowerCase(Locale.ROOT);
        if (severity.isEmpty()) {
            severity = feedback.getSeverity() != null
                    ? feedback.getSeverity().trim().toLowerCase(Locale.ROOT) : "low";
        }
        BigDecimal estimatedCost = decimal(value(request, body, "estimatedCost"));
        String description = trim(value(request, body, "description"));
        if (description.isEmpty()) description = feedback.getContent();

        Damageincident incident = new Damageincident();
        incident.setBookingId(null);
        incident.setTicketId(null);
        incident.setStaffId(staffId);
        incident.setDamageType("infrastructure");
        incident.setSourceType("feedback");
        incident.setSourceId(feedbackId);
        incident.setCustomerName(feedback.getCustomerName());
        incident.setCustomerPhone(feedback.getPhone());
        incident.setLicensePlate(feedback.getLicensePlate());
        incident.setIncidentDescription(description);
        incident.setDamageSeverity(severity);
        incident.setEstimatedCost(estimatedCost != null ? estimatedCost : BigDecimal.ZERO);
        incident.setStatus("open");

        Integer incidentId = damageIncidentDao.createIncident(incident);
        feedbackDao.updateFeedbackStatus(feedbackId, "escalated",
                "Escalated to damage incident #" + incidentId, feedback.getSeverity(), staff);
        recordEscalationAudit(token, feedbackId, incidentId);

        response.setStatus(HttpServletResponse.SC_CREATED);
        response.getWriter().write("{\"success\":true,\"damageIncidentId\":" + incidentId + "}");
    }

    /**
     * Resolves the staff account behind an authenticated token.
     *
     * @param token the validated staff token
     * @return the staff entity, or {@code null} when unresolvable
     */
    private dto.Staff resolveStaff(String token) {
        String staffIdStr = sessionDao.getStaffIdByToken(token);
        if (staffIdStr == null || staffIdStr.isEmpty()) return null;
        try {
            return JpaFactory.getStaffController().findStaff(Integer.parseInt(staffIdStr));
        } catch (Exception ignored) {
            return null;
        }
    }

    /**
     * Records a feedback-escalation audit entry.
     *
     * @param token the staff token performing the escalation
     * @param feedbackId the escalated feedback identifier
     * @param incidentId the created damage incident identifier
     */
    private void recordEscalationAudit(String token, Integer feedbackId, Integer incidentId) {
        try {
            Integer staffId = null;
            String staffIdStr = sessionDao.getStaffIdByToken(token);
            if (staffIdStr != null && !staffIdStr.isEmpty()) {
                staffId = Integer.valueOf(staffIdStr);
            }
            auditLogDao.record(staffId, "FEEDBACK_ESCALATED", "Feedback",
                    String.valueOf(feedbackId), "damageIncidentId=" + incidentId);
        } catch (RuntimeException exception) {
            log("Feedback escalated but audit logging failed", exception);
        }
    }

    /* ── Severity Auto-Computation ──────────── */

    /**
     * Determines severity based on feedback type and optional content keywords.
     * Never exposed to the customer — backend-only logic.
     */
    private String computeSeverity(String feedbackType, String content) {
        String typeLower = (feedbackType != null) ? feedbackType.toLowerCase(Locale.ROOT).trim() : "";
        String contentLower = (content != null) ? content.toLowerCase(Locale.ROOT).trim() : "";
        String combined = typeLower + " " + contentLower;

        // Critical safety keywords override everything
        if (matchesAny(combined, "fire", "explosion", "accident", "injured", "bleeding",
                "emergency", "collision", "death", "trapped"))
            return "Critical";

        // Base severity by feedback type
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

        // Wrong Fee with dispute language → Critical
        if ("wrong fee".equals(typeLower) && matchesAny(contentLower,
                "wrong", "error", "mistake", "incorrect", "re-check", "refund", "overcharge"))
            return "Critical";

        // Damage/theft keywords → High (from Low/Medium)
        if (("Low".equals(base) || "Medium".equals(base)) && matchesAny(contentLower,
                "stolen", "theft", "broken", "damaged", "vandalism",
                "smashed", "hit and run", "scratch", "dent", "tow", "police"))
            return "High";

        // Staff Conduct with abuse allegations → Medium
        if ("staff conduct".equals(typeLower) && matchesAny(contentLower,
                "harass", "abuse", "threat", "rude", "aggressive"))
            return "Medium";

        // Facility Condition with safety hazard keywords → Medium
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

    /* ── License Plate Resolution ───────────── */

    /**
     * Pulls the license plate from the customer's most recent booking.
     */
    private String resolveRecentLicensePlate(Integer customerId) {
        try {
            List<Booking> bookings = JpaFactory.getBookingController()
                    .findBookingsForCustomerAccount(customerId, null, null);
            if (bookings != null && !bookings.isEmpty()) {
                // Bookings are typically sorted by booking time desc
                for (Booking b : bookings) {
                    if (b.getLicensePlate() != null && !b.getLicensePlate().trim().isEmpty()) {
                        return b.getLicensePlate().trim();
                    }
                }
            }
        } catch (Exception ignored) {}
        return null;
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
                .append("\",\"phone\":\"").append(escape(feedback.getPhone()))
                .append("\",\"email\":\"").append(escape(feedback.getEmail()))
                .append("\",\"licensePlate\":\"").append(escape(feedback.getLicensePlate()))
                .append("\",\"feedbackType\":\"").append(escape(feedback.getFeedbackType()))
                .append("\",\"content\":\"").append(escape(feedback.getContent()))
                .append("\",\"status\":\"").append(escape(feedback.getStatus()))
                .append("\",\"severity\":\"").append(escape(feedback.getSeverity() == null ? "Low" : feedback.getSeverity()))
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
    private String value(HttpServletRequest request, Map<String, String> form, String name) {
        String param = request.getParameter(name);
        return trim(param != null ? param : form.get(name));
    }
    private String value(HttpServletRequest request, String body, String name) {
        String formValue = request.getParameter(name);
        return trim(formValue).isEmpty() ? trim(extractJsonValue(body, name)) : formValue.trim();
    }
    private String readBody(HttpServletRequest request) {
        try {
            StringBuilder body = new StringBuilder();
            char[] buffer = new char[1024];
            int read;
            while ((read = request.getReader().read(buffer)) != -1) {
                body.append(buffer, 0, read);
            }
            return body.toString();
        } catch (Exception exception) {
            return "";
        }
    }
    private BigDecimal decimal(String value) {
        try {
            return trim(value).isEmpty() ? null : new BigDecimal(trim(value));
        } catch (NumberFormatException exception) {
            return null;
        }
    }
    private String extractJsonValue(String json, String key) {
        if (json == null || json.isEmpty()) return null;
        int keyIndex = json.indexOf('"' + key + '"');
        int colonIndex = keyIndex < 0 ? -1 : json.indexOf(':', keyIndex);
        if (colonIndex < 0) return null;
        int start = colonIndex + 1;
        while (start < json.length() && Character.isWhitespace(json.charAt(start))) start++;
        if (start >= json.length()) return null;
        if (json.charAt(start) == '"') {
            int end = json.indexOf('"', start + 1);
            return end < 0 ? null : json.substring(start + 1, end);
        }
        int end = start;
        while (end < json.length() && ",}".indexOf(json.charAt(end)) < 0) end++;
        return json.substring(start, end).trim();
    }
    private Map<String, String> readFormBody(HttpServletRequest request) throws IOException {
        Map<String, String> values = new HashMap<>();
        String contentType = request.getContentType();
        if (contentType == null || !contentType.toLowerCase(Locale.ROOT).startsWith("application/x-www-form-urlencoded")) {
            return values;
        }
        StringBuilder body = new StringBuilder();
        char[] buffer = new char[1024];
        int read;
        while ((read = request.getReader().read(buffer)) != -1) {
            body.append(buffer, 0, read);
        }
        for (String pair : body.toString().split("&")) {
            if (pair.isEmpty()) continue;
            String[] parts = pair.split("=", 2);
            String key = decode(parts[0]);
            String val = parts.length > 1 ? decode(parts[1]) : "";
            values.put(key, val);
        }
        return values;
    }
    private String decode(String value) throws IOException { return URLDecoder.decode(value, "UTF-8"); }
    private Integer positive(String value) {
        try { int id = Integer.parseInt(value); return id > 0 ? id : null; }
        catch (NumberFormatException e) { return null; }
    }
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
    private void recordAudit(String token, Integer feedbackId, String status) {
        try {
            auditLogDao.record(Integer.valueOf(sessionDao.getStaffIdByToken(token)),
                    "FEEDBACK_UPDATE", "Feedback", String.valueOf(feedbackId), "status=" + status);
        } catch (RuntimeException exception) {
            log("Feedback updated but audit logging failed", exception);
        }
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
