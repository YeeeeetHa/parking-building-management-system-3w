package controller;

import java.io.IOException;
import java.net.URLDecoder;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.AuditlogJpaController;
import dao.CustomerJpaController;
import dao.FeedbackJpaController;
import utils.CustomerSessionManager;
import utils.SessionManager;
import dto.Customer;
import dto.Feedback;

import utils.AuthUtils;
import utils.GmailNotifier;
import utils.InputValidator;
import utils.JpaFactory;

/**
 * Accepts customer feedback and lets managers update its workflow status.
 *
 * <p>Endpoints: POST /api/feedback submits feedback; GET /api/feedback lists
 * feedback for managers; PUT /api/feedback updates one feedback item.</p>
 *
 * @author SmartParking Team
 */
@WebServlet(name = "FeedbackAPIController", urlPatterns = { "/api/feedback" })
public class FeedbackAPIController extends HttpServlet {

    private final FeedbackJpaController feedbackDao = JpaFactory.getFeedbackController();
    private final AuditlogJpaController auditLogDao = JpaFactory.getAuditlogController();
    private final SessionManager sessionDao = new SessionManager(JpaFactory.getStaffController());
    private final CustomerSessionManager custSessionDao = CustomerSessionManager.getInstance();
    private final CustomerJpaController customerDao = JpaFactory.getCustomerController();

    private static final long serialVersionUID = 1L;

    /* ── HTTP Method Handlers ───────────────── */

    /**
     * Accepts a public customer feedback submission.
     *
     * @param request the request containing feedback fields
     * @param response the JSON response
     * @throws ServletException if servlet processing fails
     * @throws IOException if writing the response fails
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        request.setCharacterEncoding("UTF-8");
        try {
            // Instantiates a new feedback entity.
            Feedback feedback = new Feedback();
            feedback.setCustomerName(blankToNull(value(request, "customerName")));
            feedback.setPhone(blankToNull(value(request, "phone")));
            feedback.setEmail(blankToNull(value(request, "email")));
            feedback.setLicensePlate(blankToNull(value(request, "licensePlate")));
            feedback.setFeedbackType(blankToNull(value(request, "feedbackType")));
            feedback.setContent(blankToNull(value(request, "content")));
            String severity = value(request, "severity");
            feedback.setSeverity(!severity.isEmpty() ? severity : "Low");
            feedback.setStatus("pending");
            Date now = new Date();
            feedback.setCreatedAt(now);
            feedback.setUpdatedAt(now);

            // Link feedback to the authenticated customer account when available.
            resolveCustomerFromRequest(request, feedback);
            
            // Validates mandatory fields before persistence.
            if (feedback.getCustomerName() == null || feedback.getPhone() == null ||
                    feedback.getLicensePlate() == null || feedback.getFeedbackType() == null ||
                    feedback.getContent() == null) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Name, phone, license plate, type, and content are required.");
                return;
            }

            // Validates that customer name contains only letters and allowed punctuation.
            if (!InputValidator.isValidVietnameseName(feedback.getCustomerName())) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Customer name must contain only letters, spaces, apostrophes, dots, or hyphens.");
                return;
            }

            // Validates phone number format (Vietnamese: starts with 0, 9–11 digits).
            if (!InputValidator.isValidPhone(feedback.getPhone())) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Phone number must start with 0 and contain 9–11 digits.");
                return;
            }

            // Validates email format when provided (email is optional).
            if (!InputValidator.isValidEmail(feedback.getEmail())) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Invalid email address format.");
                return;
            }
            
            // Persists feedback record and captures generated ID.
            Integer id = feedbackDao.createFeedback(feedback);
            
            // Issues success response with created resource identifier.
            response.setStatus(HttpServletResponse.SC_CREATED);
            response.getWriter().write("{\"success\":true,\"feedbackId\":" + id + "}");
        } catch (RuntimeException exception) {
            handleError(response, "Unable to save feedback.", exception);
        }
    }

    /**
     * Returns feedback records to authorized managers with optional filtering.
     *
     * @param request the request containing optional filters (status, severity, type, phone, plate, dateFrom, dateTo)
     * @param response the JSON response
     * @throws ServletException if servlet processing fails
     * @throws IOException if writing the response fails
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        try {
            // Try customer auth first; fall back to staff auth.
            Integer customerId = resolveCustomerIdFromRequest(request);
            if (customerId != null) {
                // Customer fetching only their own feedback.
                List<Feedback> items = feedbackDao.findFeedbackByCustomerId(customerId);
                StringBuilder json = new StringBuilder("[");
                for (Feedback feedback : items) {
                    if (json.length() > 1) json.append(',');
                    appendFeedback(json, feedback);
                }
                response.getWriter().write(json.append(']').toString());
                return;
            }

            // Restricts data access to authorized roles when no customer token is present.
            if (requireFeedbackStaff(request, response) == null) return;
            
            // Extracts search criteria.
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

            Date fromDate = null;
            Date toDate = null;
            SimpleDateFormat dateOnlyParser = new SimpleDateFormat("yyyy-MM-dd");
            if (!dateFrom.isEmpty()) {
                try {
                    fromDate = dateOnlyParser.parse(dateFrom);
                } catch (Exception e) {}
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
            
            // Retrieves the complete feedback catalog.
            List<Feedback> items = feedbackDao.findFeedbackEntities();

            // Sort deterministically (ascending feedback ID first, then oldest created_at first)
            java.util.Collections.sort(items, new java.util.Comparator<Feedback>() {
                @Override
                public int compare(Feedback f1, Feedback f2) {
                    int id1 = f1.getFeedbackId() == null ? 0 : f1.getFeedbackId();
                    int id2 = f2.getFeedbackId() == null ? 0 : f2.getFeedbackId();
                    if (id1 != id2) {
                        return Integer.compare(id1, id2);
                    }
                    if (f1.getCreatedAt() != null && f2.getCreatedAt() != null) {
                        return f1.getCreatedAt().compareTo(f2.getCreatedAt());
                    }
                    return 0;
                }
            });
            
            StringBuilder json = new StringBuilder("[");
            for (Feedback feedback : items) {
                // Apply filters
                if (!statusFilter.isEmpty() && !"all".equals(statusFilter)) {
                    String s = (feedback.getStatus() == null ? "" : feedback.getStatus()).toLowerCase(Locale.ROOT).replace('-', '_');
                    String targetStatus = statusFilter.replace('-', '_');
                    if (!s.equals(targetStatus)) {
                        boolean match = (targetStatus.equals("pending") && (s.equals("new") || s.equals("open")))
                                || (targetStatus.equals("in_progress") && s.equals("processing"))
                                || (targetStatus.equals("resolved") && (s.equals("closed") || s.equals("completed")));
                        if (!match) continue;
                    }
                }
                String itemSeverity = (feedback.getSeverity() == null || feedback.getSeverity().trim().isEmpty()) ? "low" : feedback.getSeverity().trim().toLowerCase(Locale.ROOT);
                if (!severityFilter.isEmpty() && !"all".equals(severityFilter) && !severityFilter.equals(itemSeverity)) continue;
                if (!typeFilter.isEmpty() && (feedback.getFeedbackType() == null || !feedback.getFeedbackType().toLowerCase(Locale.ROOT).contains(typeFilter))) continue;
                if (!phoneFilter.isEmpty() && (feedback.getPhone() == null || !feedback.getPhone().toLowerCase(Locale.ROOT).contains(phoneFilter))) continue;
                if (!plateFilter.isEmpty() && (feedback.getLicensePlate() == null || !feedback.getLicensePlate().toLowerCase(Locale.ROOT).contains(plateFilter))) continue;
                
                Date fbDate = feedback.getCreatedAt();
                if (fromDate != null && (fbDate == null || fbDate.before(fromDate))) continue;
                if (toDate != null && (fbDate == null || fbDate.after(toDate))) continue;
                
                if (json.length() > 1) json.append(',');
                
                // Serializes feedback object properties.
                appendFeedback(json, feedback);
            }
            response.getWriter().write(json.append(']').toString());
        } catch (RuntimeException exception) {
            handleError(response, "Unable to load feedback.", exception);
        }
    }

    /**
     * Updates feedback status and a manager's response note.
     *
     * @param request the request containing feedbackId, status, staffNote, and optional severity
     * @param response the JSON response
     * @throws ServletException if servlet processing fails
     * @throws IOException if writing the response fails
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
            if (feedbackId == null || status.isEmpty()) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid feedback ID or status.");
                return;
            }

            // Lookup actor staff member from session
            dto.Staff handledByStaff = null;
            String staffIdStr = sessionDao.getStaffIdByToken(token);
            if (staffIdStr != null && !staffIdStr.isEmpty()) {
                try {
                    handledByStaff = JpaFactory.getStaffController().findStaff(Integer.parseInt(staffIdStr));
                } catch (Exception ignored) {}
            }

            Feedback updated = feedbackDao.updateFeedbackStatus(feedbackId, status, blankToNull(value(request, form, "staffNote")), blankToNull(severity), handledByStaff);
            if (updated == null) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Feedback not found.");
                return;
            }
            recordAudit(token, feedbackId, status);
            boolean emailAvailable = updated.getEmail() != null && !updated.getEmail().trim().isEmpty();
            boolean emailSent = emailAvailable && GmailNotifier.sendFeedbackResponse(updated, status, updated.getStaffNote());
            response.getWriter().write("{\"success\":true,\"emailAvailable\":"
                    + emailAvailable
                    + ",\"emailSent\":" + emailSent + "}");
        } catch (RuntimeException exception) {
            handleError(response, "Unable to update feedback.", exception);
        }
    }

    /**
     * Handles CORS preflight for feedback operations.
     *
     * @param request the incoming preflight request
     * @param response the CORS response
     */
    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    /* ── Internal Utilities ─────────────────── */

    /** @param request the authenticated request @param response the error response @return the token or null @throws IOException if writing fails */
    private String requireFeedbackStaff(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return AuthUtils.requireRole(request, response, sessionDao, "manager");
    }

    /** @param json output buffer @param feedback feedback to serialize */
    private void appendFeedback(StringBuilder json, Feedback feedback) {
        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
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
                .append("\",\"staffNote\":\"").append(escape(feedback.getStaffNote())).append("\"}");
    }


    /** @param request request containing the field @param name field name @return trimmed field value */
    private String value(HttpServletRequest request, String name) { return trim(request.getParameter(name)); }
    private String value(HttpServletRequest request, Map<String, String> form, String name) {
        String param = request.getParameter(name);
        return trim(param != null ? param : form.get(name));
    }
    private Map<String, String> readFormBody(HttpServletRequest request) throws IOException {
        Map<String, String> values = new HashMap<String, String>();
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
            String value = parts.length > 1 ? decode(parts[1]) : "";
            values.put(key, value);
        }
        return values;
    }
    private String decode(String value) throws IOException { return URLDecoder.decode(value, "UTF-8"); }
    /** @param value input text @return positive ID or null */
    private Integer positive(String value) { try { int id = Integer.parseInt(value); return id > 0 ? id : null; } catch (NumberFormatException e) { return null; } }
    /** @param value input text @return null for blank text */
    private String blankToNull(String value) { return blank(value) ? null : value; }
    /** @param value input text @return whether blank */
    private boolean blank(String value) { return trim(value).isEmpty(); }
    /** @param value input text @return trimmed non-null text */
    private String trim(String value) { return value == null ? "" : value.trim(); }
    /** @param value source text @return escaped JSON text */
    private String escape(String value) { return trim(value).replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r"); }
    /** @param response response to configure */
    private void prepareJson(HttpServletResponse response) { response.setContentType("application/json;charset=UTF-8"); response.setHeader("Access-Control-Allow-Origin", "*"); }
    /** @param response response @param status status code @param message error message @throws IOException if writing fails */
    private void writeError(HttpServletResponse response, int status, String message) throws IOException { prepareJson(response); response.setStatus(status); response.getWriter().write("{\"success\":false,\"message\":\"" + escape(message) + "\"}"); }
    /** @param response response @param message safe message @param exception logged exception @throws IOException if writing fails */
    private void handleError(HttpServletResponse response, String message, RuntimeException exception) throws IOException { log(message, exception); writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, message); }
    /** @param token authorized token @param feedbackId affected feedback ID @param status new status */
    private void recordAudit(String token, Integer feedbackId, String status) { try { auditLogDao.record(Integer.valueOf(sessionDao.getStaffIdByToken(token)), "FEEDBACK_UPDATE", "Feedback", String.valueOf(feedbackId), "status=" + status); } catch (RuntimeException exception) { log("Feedback updated but audit logging failed", exception); } }

    /**
     * Resolves the customer ID from the Authorization header or the {@code customerId}
     * request parameter and, when found, links the feedback to that customer account.
     */
    private void resolveCustomerFromRequest(HttpServletRequest request, Feedback feedback) {
        Integer customerId = resolveCustomerIdFromRequest(request);
        if (customerId != null) {
            try {
                Customer customer = customerDao.findCustomer(customerId);
                if (customer != null) {
                    feedback.setCustomer(customer);
                }
            } catch (Exception ignored) {
                // Customer linkage is best-effort; feedback is still saved.
            }
        }
    }

    /**
     * Extracts the customer ID from the Authorization Bearer token, or falls
     * back to the {@code customerId} request parameter.
     */
    private Integer resolveCustomerIdFromRequest(HttpServletRequest request) {
        // Try Authorization: Bearer <customer-token>
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7).trim();
            if (!token.isEmpty()) {
                Integer customerId = custSessionDao.getCustomerIdByToken(token);
                if (customerId != null) return customerId;
            }
        }
        // Fall back to explicit customerId parameter
        String customerIdParam = value(request, "customerId");
        if (!customerIdParam.isEmpty()) {
            try {
                return Integer.parseInt(customerIdParam);
            } catch (NumberFormatException ignored) { }
        }
        return null;
    }
}
