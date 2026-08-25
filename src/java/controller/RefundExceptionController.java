package controller;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.net.URLDecoder;
import java.util.List;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.AuditlogJpaController;
import dao.RefundexceptionJpaController;
import dao.RefundexceptionJpaController.ActionResult;
import dto.Auditlog;
import dto.Booking;
import dto.Payment;
import dto.Refundexception;
import dto.Staff;
import dto.Ticket;

import utils.AuthUtils;
import utils.JpaFactory;
import utils.SessionManager;

/**
 * Handles refund and operational exception center APIs.
 *
 * <p>Endpoints:
 * GET/POST /api/v1/admin/refund-exceptions,
 * GET/PUT /api/v1/admin/refund-exceptions/{id}[/{action}].</p>
 */
@WebServlet(name = "RefundExceptionController", urlPatterns = { "/api/v1/admin/refund-exceptions/*" })
public class RefundExceptionController extends HttpServlet {

    private final RefundexceptionJpaController refundDao = JpaFactory.getRefundexceptionController();
    private final AuditlogJpaController auditDao = JpaFactory.getAuditlogController();
    private final SessionManager staffDao = new SessionManager(JpaFactory.getStaffController());

    /**
     * Requires the admin role.
     *
     * @param request the HTTP request
     * @param response the HTTP response
     * @return auth token or null
     * @throws IOException if the error response cannot be written
     */
    private String requireManager(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return AuthUtils.requireRole(request, response, staffDao, "manager");
    }

    /**
     * Handles CORS preflight.
     *
     * @param request the HTTP request
     * @param response the HTTP response
     */
    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    /**
     * Lists exceptions or returns a detail record.
     *
     * @param request the HTTP request
     * @param response the HTTP response
     * @throws IOException if the response cannot be written
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        prepareJson(response);
        if (requireManager(request, response) == null) {
            return;
        }
        String pathInfo = request.getPathInfo();
        try {
            if (pathInfo == null || "/".equals(pathInfo)) {
                handleList(request, response);
                return;
            }

            Integer id = parseId(pathInfo);
            if (id == null) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid exception id.");
                return;
            }
            Refundexception item = refundDao.findById(id);
            if (item == null) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Exception not found.");
                return;
            }
            writeJson(response, HttpServletResponse.SC_OK, "{\"success\":true,\"item\":" + itemJson(item)
                    + ",\"timeline\":" + timelineJson(auditDao.listForTarget("RefundException", String.valueOf(id))) + "}");
        } catch (Exception exception) {
            log("Unable to load exceptions", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load exceptions.");
        }
    }

    /**
     * Creates a manual exception.
     *
     * @param request the HTTP request
     * @param response the HTTP response
     * @throws IOException if the response cannot be written
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        prepareJson(response);
        String token = requireManager(request, response);
        if (token == null) {
            return;
        }

        String body = readBody(request);
        Integer bookingId = parseInteger(value(request, body, "booking_id"));
        String category = safe(value(request, body, "exception_category")).toLowerCase();
        if (category.isEmpty()) {
            category = bookingId == null ? "general" : "refund";
        }
        String priority = safe(value(request, body, "priority")).toLowerCase();
        if (priority.isEmpty()) {
            priority = "medium";
        }
        String title = safe(value(request, body, "title"));
        String description = value(request, body, "description");
        if (description == null) {
            description = value(request, body, "refund_reason");
        }

        if (!oneOf(category, "general", "booking", "payment", "check_in", "check_out", "parking", "customer", "system", "refund")) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Unsupported exception category.");
            return;
        }
        if (!oneOf(priority, "low", "medium", "high", "critical")) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Unsupported priority.");
            return;
        }
        if (title.isEmpty() || title.length() > 150) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "title is required and must not exceed 150 characters.");
            return;
        }
        if (description != null && description.length() > 1000) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "description must not exceed 1000 characters.");
            return;
        }
        if ("refund".equals(category) && bookingId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "A booking ID is required for refund exceptions.");
            return;
        }

        try {
            Integer staffId = parseInteger(staffDao.getStaffIdByToken(token));
            Refundexception item = new Refundexception();
            if (bookingId != null) item.setBookingId(new Booking(bookingId));
            item.setExceptionCategory(category);
            item.setExceptionType(defaultValue(value(request, body, "exception_type"), "manual_staff_request"));
            item.setTitle(title);
            item.setDescription(description);
            item.setRefundReason(description);
            item.setReferenceType(value(request, body, "reference_type"));
            item.setReferenceId(value(request, body, "reference_id"));
            item.setPriority(priority);
            item.setStatus(defaultValue(value(request, body, "status"), "pending_review"));
            if (staffId != null) item.setCreatedBy(new Staff(staffId));
            int id = refundDao.createOperationalException(item);
            if (id == -1) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Booking not found.");
                return;
            }
            if (id == -2) {
                writeError(response, HttpServletResponse.SC_CONFLICT, "An open refund exception already exists for this booking/payment.");
                return;
            }
            auditDao.record(staffId, "EXCEPTION_CREATE", "RefundException", String.valueOf(id),
                    "category=" + category + ", booking_id=" + bookingId);
            writeJson(response, HttpServletResponse.SC_CREATED,
                    "{\"success\":true,\"exceptionId\":" + id + ",\"refundExceptionId\":" + id + "}");
        } catch (Exception exception) {
            log("Unable to create exception", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to create exception.");
        }
    }

    /**
     * Applies an action to an exception.
     *
     * @param request the HTTP request
     * @param response the HTTP response
     * @throws IOException if the response cannot be written
     */
    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        prepareJson(response);
        String token = requireManager(request, response);
        if (token == null) {
            return;
        }

        ActionPath path = parseActionPath(request.getPathInfo());
        if (path == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Expected /{id}/{acknowledge|approve|start|hold|escalate|retry|resolve|fine|fail|reject|cancel|reopen}.");
            return;
        }
        String body = readBody(request);
        String note = value(request, body, "note");
        BigDecimal fineAmount = parseDecimal(value(request, body, "fineAmount"));
        String financialReference = value(request, body, "financialReference");
        if (requiresNote(path.action) && (note == null || note.trim().isEmpty())) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "note is required for this action.");
            return;
        }

        try {
            Integer staffId = parseInteger(staffDao.getStaffIdByToken(token));
            ActionResult result = refundDao.applyAction(path.id, path.action, note,
                    staffId, fineAmount, financialReference);
            if (!result.success) {
                writeError(response, result.httpStatus, result.message);
                return;
            }
            
            // Log action to Audit log
            String auditDetail = "action=" + path.action + ", status=" + result.status;
            if (note != null && !note.trim().isEmpty()) {
                auditDetail += ", note=" + note.trim();
            }
            if (fineAmount != null) {
                auditDetail += ", fineAmount=" + fineAmount;
            }
            auditDao.record(staffId, "EXCEPTION_" + path.action.toUpperCase(), "RefundException", String.valueOf(path.id), auditDetail);

            writeJson(response, HttpServletResponse.SC_OK, "{\"success\":true,\"message\":\""
                    + escapeJson(result.message) + "\",\"status\":\"" + escapeJson(result.status)
                    + "\",\"paymentStatus\":" + (result.paymentStatus == null ? "null" : "\"" + escapeJson(result.paymentStatus) + "\"")
                    + ",\"retryCount\":" + result.retryCount
                    + ",\"emailRequested\":false,\"emailSent\":false}");
        } catch (Exception exception) {
            log("Unable to apply exception action", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to update exception.");
        }
    }

    /**
     * Parses an action path.
     *
     * @param pathInfo servlet path info
     * @return parsed path or null
     */
    private ActionPath parseActionPath(String pathInfo) {
        if (pathInfo == null) return null;
        String[] parts = pathInfo.split("/");
        if (parts.length != 3) return null;
        Integer id = parseInteger(parts[1]);
        String action = parts[2].toLowerCase();
        if (id == null || id <= 0 || !oneOf(action, "acknowledge", "approve", "start", "hold",
                "escalate", "retry", "resolve", "fine", "fail", "reject", "cancel", "reopen")) {
            return null;
        }
        return new ActionPath(id, action);
    }

    /**
     * Checks whether action requires a note.
     *
     * @param action action name
     * @return true when note required
     */
    private boolean requiresNote(String action) {
        return oneOf(action, "reject", "fail", "resolve", "fine", "cancel", "escalate", "hold", "reopen");
    }

    /**
     * Lists exceptions. Paginated envelope when {@code page} or {@code pageSize} is present;
     * otherwise returns all matching rows for Customer Management plate approvals.
     */
    private void handleList(HttpServletRequest request, HttpServletResponse response) throws IOException {
        RefundexceptionJpaController.DirectoryFilter filter = RefundexceptionJpaController.toFilter(
                request.getParameter("status"),
                request.getParameter("type"),
                request.getParameter("payment"),
                request.getParameter("category"),
                request.getParameter("priority"),
                request.getParameter("q"));

        boolean paginate = request.getParameter("page") != null || request.getParameter("pageSize") != null;
        if (!paginate) {
            List<Refundexception> items = refundDao.findDirectoryPage(filter, 0, -1);
            writeJson(response, HttpServletResponse.SC_OK, listJson(items));
            return;
        }

        int pageSize = parsePositiveInt(request.getParameter("pageSize"), 10, 50);
        int page = parsePositiveInt(request.getParameter("page"), 1, Integer.MAX_VALUE);
        int total = refundDao.countDirectory(filter);
        int totalPages = total == 0 ? 0 : (int) Math.ceil(total / (double) pageSize);
        if (totalPages > 0 && page > totalPages) {
            page = totalPages;
        } else if (total == 0) {
            page = 1;
        }
        int firstResult = (page - 1) * pageSize;
        List<Refundexception> items = total == 0
                ? new java.util.ArrayList<Refundexception>()
                : refundDao.findDirectoryPage(filter, firstResult, pageSize);
        writeJson(response, HttpServletResponse.SC_OK, listJson(items, page, pageSize, total, totalPages));
    }

    /**
     * Creates list JSON.
     *
     * @param items refund exceptions
     * @return JSON body
     */
    private String listJson(List<Refundexception> items) {
        return listJson(items, -1, -1, -1, -1);
    }

    private String listJson(List<Refundexception> items, int page, int pageSize, int total, int totalPages) {
        StringBuilder json = new StringBuilder("{\"success\":true,\"items\":[");
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) json.append(',');
            json.append(itemJson(items.get(i)));
        }
        json.append(']');
        if (page >= 0) {
            json.append(",\"page\":").append(page)
                .append(",\"pageSize\":").append(pageSize)
                .append(",\"total\":").append(total)
                .append(",\"totalPages\":").append(totalPages);
        }
        return json.append('}').toString();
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

    /**
     * Creates one item JSON object.
     *
     * @param item refund exception
     * @return JSON object
     */
    private String itemJson(Refundexception item) {
        StringBuilder json = new StringBuilder("{");
        append(json, "refund_exception_id", item.getRefundExceptionId()).append(',');
        append(json, "booking_id", id(item.getBookingId())).append(',');
        append(json, "ticket_id", id(item.getTicketId())).append(',');
        append(json, "payment_id", id(item.getPaymentId())).append(',');
        append(json, "customer_name", item.getCustomerName()).append(',');
        append(json, "customer_email", item.getCustomerEmail()).append(',');
        append(json, "license_plate", item.getLicensePlate()).append(',');
        append(json, "payment_method", item.getPaymentMethod()).append(',');
        append(json, "original_amount", item.getOriginalAmount()).append(',');
        append(json, "refund_amount", item.getRefundAmount()).append(',');
        append(json, "refund_percent", refundPercent(item)).append(',');
        append(json, "refund_status", refundStatus(item)).append(',');
        append(json, "refund_reason", item.getRefundReason()).append(',');
        append(json, "exception_type", item.getExceptionType()).append(',');
        append(json, "exception_category", item.getExceptionCategory()).append(',');
        append(json, "title", item.getTitle()).append(',');
        append(json, "description", item.getDescription()).append(',');
        append(json, "reference_type", item.getReferenceType()).append(',');
        append(json, "reference_id", item.getReferenceId()).append(',');
        append(json, "priority", item.getPriority()).append(',');
        append(json, "status", item.getStatus()).append(',');
        append(json, "retry_count", item.getRetryCount()).append(',');
        append(json, "staff_note", item.getStaffNote()).append(',');
        append(json, "created_by", id(item.getCreatedBy())).append(',');
        append(json, "handled_by", id(item.getHandledBy())).append(',');
        append(json, "created_at", item.getCreatedAt()).append(',');
        append(json, "updated_at", item.getUpdatedAt()).append(',');
        append(json, "resolved_at", item.getResolvedAt());
        return json.append('}').toString();
    }

    /**
     * Computes the whole-number refund percentage (0-100) for one log entry.
     *
     * @param item refund exception
     * @return rounded percentage of the original amount refunded
     */
    private int refundPercent(Refundexception item) {
        BigDecimal original = item.getOriginalAmount();
        BigDecimal refund = item.getRefundAmount();
        if (original == null || original.signum() <= 0 || refund == null) {
            return 0;
        }
        int percent = refund.multiply(BigDecimal.valueOf(100))
                .divide(original, 0, java.math.RoundingMode.HALF_UP).intValue();
        return Math.max(0, Math.min(100, percent));
    }

    /**
     * Maps a refund log entry to its display status.
     * Refund logs have exactly two statuses: a customer who cancelled before
     * arrival is "refunded"; one who did not cancel before arrival or check-in
     * was auto-canceled by the system.
     *
     * @param item refund exception
     * @return display status string
     */
    private String refundStatus(Refundexception item) {
        String category = item.getExceptionCategory() == null ? "" : item.getExceptionCategory().trim();
        if ("refund".equalsIgnoreCase(category)) {
            String type = item.getExceptionType() == null ? "" : item.getExceptionType().trim();
            return "customer_cancellation".equalsIgnoreCase(type) ? "refunded" : "auto_canceled";
        }
        return item.getStatus();
    }

    /**
     * Creates audit timeline JSON.
     *
     * @param entries audit entries
     * @return JSON array
     */
    private String timelineJson(List<Auditlog> entries) {
        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < entries.size(); i++) {
            if (i > 0) json.append(',');
            Auditlog entry = entries.get(i);
            json.append('{');
            append(json, "audit_id", entry.getAuditId()).append(',');
            append(json, "staff_id", entry.getStaffId() != null ? entry.getStaffId().getStaffId() : null).append(',');
            append(json, "action", entry.getAction()).append(',');
            append(json, "detail", entry.getDetail()).append(',');
            append(json, "created_at", entry.getCreatedAt()).append('}');
        }
        return json.append(']').toString();
    }

    /**
     * Appends a JSON field.
     *
     * @param json JSON builder
     * @param key field key
     * @param value field value
     * @return builder
     */
    private StringBuilder append(StringBuilder json, String key, Object value) {
        json.append('\"').append(key).append("\":");
        if (value == null) json.append("null");
        else if (value instanceof Number || value instanceof BigDecimal) json.append(value.toString());
        else json.append('\"').append(escapeJson(value.toString())).append('\"');
        return json;
    }

    /**
     * Extracts an entity id.
     *
     * @param booking booking entity
     * @return id or null
     */
    private Integer id(Booking booking) { return booking != null ? booking.getBookingId() : null; }

    /**
     * Extracts an entity id.
     *
     * @param ticket ticket entity
     * @return id or null
     */
    private Integer id(Ticket ticket) { return ticket != null ? ticket.getTicketId() : null; }

    /**
     * Extracts an entity id.
     *
     * @param payment payment entity
     * @return id or null
     */
    private Integer id(Payment payment) { return payment != null ? payment.getPaymentId() : null; }

    /**
     * Extracts an entity id.
     *
     * @param staff staff entity
     * @return id or null
     */
    private Integer id(Staff staff) { return staff != null ? staff.getStaffId() : null; }

    /**
     * Parses id-only path.
     *
     * @param pathInfo servlet path info
     * @return id or null
     */
    private Integer parseId(String pathInfo) {
        if (pathInfo == null || pathInfo.length() <= 1) return null;
        String raw = pathInfo.substring(1);
        return raw.contains("/") ? null : parseInteger(raw);
    }

    /**
     * Reads the request body.
     *
     * @param request HTTP request
     * @return body text
     * @throws IOException if the body cannot be read
     */
    private String readBody(HttpServletRequest request) throws IOException {
        StringBuilder builder = new StringBuilder();
        try (BufferedReader reader = request.getReader()) {
            String line;
            while ((line = reader.readLine()) != null) builder.append(line);
        }
        return builder.toString();
    }

    /**
     * Resolves a value from query params, JSON, or form body.
     *
     * @param request HTTP request
     * @param body request body
     * @param key field key
     * @return value or null
     * @throws IOException if form decoding fails
     */
    private String value(HttpServletRequest request, String body, String key) throws IOException {
        String param = request.getParameter(key);
        if (param != null) return param;
        String jsonValue = jsonValue(body, key);
        return jsonValue != null ? jsonValue : formValue(body, key);
    }

    /**
     * Extracts a simple JSON scalar.
     *
     * @param body JSON body
     * @param key field key
     * @return value or null
     */
    private String jsonValue(String body, String key) {
        if (body == null || body.trim().isEmpty()) return null;
        String needle = "\"" + key + "\"";
        int keyIndex = body.indexOf(needle);
        if (keyIndex < 0) return null;
        int colon = body.indexOf(':', keyIndex + needle.length());
        if (colon < 0) return null;
        int start = colon + 1;
        while (start < body.length() && Character.isWhitespace(body.charAt(start))) start++;
        if (start >= body.length()) return null;
        if (body.charAt(start) == '"') {
            StringBuilder result = new StringBuilder();
            boolean escaped = false;
            for (int i = start + 1; i < body.length(); i++) {
                char ch = body.charAt(i);
                if (escaped) {
                    result.append(ch);
                    escaped = false;
                } else if (ch == '\\') {
                    escaped = true;
                } else if (ch == '"') {
                    return result.toString();
                } else {
                    result.append(ch);
                }
            }
            return null;
        }
        int end = start;
        while (end < body.length() && body.charAt(end) != ',' && body.charAt(end) != '}') end++;
        return body.substring(start, end).trim();
    }

    /**
     * Extracts form value from urlencoded body.
     *
     * @param body form body
     * @param key field key
     * @return value or null
     * @throws IOException if decoding fails
     */
    private String formValue(String body, String key) throws IOException {
        if (body == null || body.trim().isEmpty() || !body.contains("=")) return null;
        String[] parts = body.split("&");
        for (String part : parts) {
            int eq = part.indexOf('=');
            if (eq < 0) continue;
            String formKey = URLDecoder.decode(part.substring(0, eq), "UTF-8");
            if (key.equals(formKey)) return URLDecoder.decode(part.substring(eq + 1), "UTF-8");
        }
        return null;
    }

    /**
     * Writes JSON body.
     *
     * @param response HTTP response
     * @param status HTTP status
     * @param json response body
     * @throws IOException if response cannot be written
     */
    private void writeJson(HttpServletResponse response, int status, String json) throws IOException {
        response.setStatus(status);
        try (PrintWriter writer = response.getWriter()) {
            writer.print(json);
        }
    }

    /**
     * Writes JSON error.
     *
     * @param response HTTP response
     * @param status HTTP status
     * @param message message
     * @throws IOException if response cannot be written
     */
    private void writeError(HttpServletResponse response, int status, String message) throws IOException {
        writeJson(response, status, "{\"success\":false,\"message\":\"" + escapeJson(message) + "\"}");
    }

    /**
     * Prepares JSON headers.
     *
     * @param response HTTP response
     */
    private void prepareJson(HttpServletResponse response) {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
    }

    /**
     * Parses integer.
     *
     * @param value raw value
     * @return parsed integer or null
     */
    private Integer parseInteger(String value) {
        try {
            return value == null || value.trim().isEmpty() ? null : Integer.valueOf(value.trim());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    /**
     * Parses decimal.
     *
     * @param value raw value
     * @return parsed decimal or null
     */
    private BigDecimal parseDecimal(String value) {
        try {
            return value == null || value.trim().isEmpty() ? null : new BigDecimal(value.trim());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    /**
     * Checks value is in allowed set.
     *
     * @param value value
     * @param allowed allowed values
     * @return true when allowed
     */
    private boolean oneOf(String value, String... allowed) {
        for (String item : allowed) if (item.equals(value)) return true;
        return false;
    }

    /**
     * Returns safe trimmed text.
     *
     * @param value raw value
     * @return trimmed or empty string
     */
    private String safe(String value) { return value == null ? "" : value.trim(); }

    /**
     * Defaults blank values.
     *
     * @param value raw value
     * @param fallback fallback value
     * @return value or fallback
     */
    private String defaultValue(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value.trim();
    }

    /**
     * Escapes JSON text.
     *
     * @param value raw value
     * @return escaped value
     */
    private String escapeJson(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\r", "\\r").replace("\n", "\\n");
    }

    /** Parsed exception action path. */
    private static final class ActionPath {
        final int id;
        final String action;

        ActionPath(int id, String action) {
            this.id = id;
            this.action = action;
        }
    }
}
