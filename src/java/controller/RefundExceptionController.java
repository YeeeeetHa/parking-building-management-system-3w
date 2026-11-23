package controller;

import dao.StaffJpaController;
import com.google.gson.JsonObject;
import java.io.BufferedReader;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.AuditlogJpaController;
import dao.RefundexceptionJpaController;
import dao.RefundexceptionJpaController.ActionResult;
import dto.Auditlog;
import dto.Booking;
import dto.OperationalException;
import dto.Payment;
import dto.Staff;
import dto.Ticket;

import utils.AuthUtils;
import utils.JpaFactory;
import utils.JsonResponse;
import utils.SessionManager;

/**
 * Handles refund and operational exception center APIs.
 *
 * <p>Endpoints:
 * GET/POST /api/v1/refund-exceptions,
 * GET/POST /api/v1/refund-exceptions/{id}[/{action}].</p>
 */
@WebServlet(name = "RefundExceptionController", urlPatterns = {
    "/api/v1/refund-exceptions",
    "/api/v1/refund-exceptions/*"
})
public class RefundExceptionController extends BaseHttpServlet {

    private final RefundexceptionJpaController refundDao = JpaFactory.get(RefundexceptionJpaController.class);
    private final AuditlogJpaController auditDao = JpaFactory.get(AuditlogJpaController.class);
    private final SessionManager staffDao = new SessionManager(JpaFactory.get(StaffJpaController.class));

    /**
     * Requires the admin or manager role.
     *
     * @param request the HTTP request
     * @param response the HTTP response
     * @return auth token or null
     * @throws IOException if the error response cannot be written
     */
    private String requireManager(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return AuthUtils.requireRole(request, response, staffDao, "admin", "manager");
    }

    @Override protected String getAllowedMethods() { return "GET, POST, OPTIONS"; }

    /**
     * Lists exceptions or returns a detail record.
     *
     * @param request the HTTP request
     * @param response the HTTP response
     * @throws IOException if the response cannot be written
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        JsonResponse.prepare(response);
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
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid exception id.");
                return;
            }
            OperationalException item = refundDao.findById(id);
            if (item == null) {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Exception not found.");
                return;
            }
            JsonResponse.ok(response, "item", itemPayload(item), "timeline",
                    JsonResponse.mapList(auditDao.listForTarget("RefundException", String.valueOf(id)),
                            this::timelinePayload));
        } catch (Exception exception) {
            log("Unable to load exceptions", exception);
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load exceptions.");
        }
    }

    /**
     * Creates a manual exception or executes a workflow transition when called on {@code /{id}/{action}}.
     *
     * @param request the HTTP request
     * @param response the HTTP response
     * @throws IOException if the response cannot be written
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        JsonResponse.prepare(response);
        String token = requireManager(request, response);
        if (token == null) {
            return;
        }

        if (parseActionPath(request.getPathInfo()) != null) {
            handleWorkflowAction(request, response, token);
            return;
        }

        String body = readBody(request);
        JsonObject jsonBody = JsonResponse.parseObject(body);
        Integer bookingId = parseInteger(value(request, jsonBody, body, "booking_id"));
        String category = safe(value(request, jsonBody, body, "exception_category")).toLowerCase();
        if (category.isEmpty()) {
            category = bookingId == null ? "general" : "refund";
        }
        String priority = safe(value(request, jsonBody, body, "priority")).toLowerCase();
        if (priority.isEmpty()) {
            priority = "medium";
        }
        String title = safe(value(request, jsonBody, body, "title"));
        String description = value(request, jsonBody, body, "description");
        if (description == null) {
            description = value(request, jsonBody, body, "refund_reason");
        }

        if (!oneOf(category, "general", "booking", "payment", "check_in", "check_out", "parking", "customer", "system", "refund")) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Unsupported exception category.");
            return;
        }
        if (!oneOf(priority, "low", "medium", "high", "critical")) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Unsupported priority.");
            return;
        }
        if (title.isEmpty() || title.length() > 150) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "title is required and must not exceed 150 characters.");
            return;
        }
        if (description != null && description.length() > 1000) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "description must not exceed 1000 characters.");
            return;
        }
        if ("refund".equals(category) && bookingId == null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "A booking ID is required for refund exceptions.");
            return;
        }

        try {
            Integer staffId = parseInteger(staffDao.getStaffIdByToken(token));
            OperationalException item = new OperationalException();
            if (bookingId != null) item.setBooking(new Booking(bookingId));
            String mappedCategory = "refund".equals(category) ? "REFUND"
                    : (oneOf(category, "booking", "check_in", "check_out", "parking", "parking_edge")
                            ? "PARKING_EDGE"
                            : ("damage".equals(category) ? "DAMAGE" : "OTHER"));
            item.setExceptionCategory(mappedCategory);
            item.setExceptionType(defaultValue(value(request, jsonBody, body, "exception_type"), "MANUAL_STAFF_REQUEST"));
            item.setTitle(title);
            item.setDescription(description);
            item.setRefundReason(description);
            item.setPriority(priority.toUpperCase());
            item.setStatus(defaultValue(value(request, jsonBody, body, "status"), "PENDING_REVIEW").toUpperCase());
            if (staffId != null) item.setCreatedByStaff(new Staff(staffId));
            int id = refundDao.createOperationalException(item);
            if (id == -1) {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Booking not found.");
                return;
            }
            if (id == -2) {
                JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                        "An open refund exception already exists for this booking/payment.");
                return;
            }
            auditDao.record(staffId, "EXCEPTION_CREATE", "RefundException", String.valueOf(id),
                    "category=" + category + ", booking_id=" + bookingId);
            JsonResponse.created(response, "exceptionId", id, "refundExceptionId", id);
        } catch (Exception exception) {
            log("Unable to create exception", exception);
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to create exception.");
        }
    }

    /**
     * Applies an action to an exception via {@code POST /api/v1/refund-exceptions/{id}/{action}}.
     */
    private void handleWorkflowAction(HttpServletRequest request, HttpServletResponse response, String token)
            throws IOException {
        ActionPath path = parseActionPath(request.getPathInfo());
        if (path == null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Expected /{id}/{acknowledge|approve|start|hold|escalate|retry|resolve|fine|fail|reject|cancel|reopen}.");
            return;
        }
        String body = readBody(request);
        JsonObject jsonBody = JsonResponse.parseObject(body);
        String note = value(request, jsonBody, body, "note");
        BigDecimal fineAmount = parseDecimal(value(request, jsonBody, body, "fineAmount"));
        String financialReference = value(request, jsonBody, body, "financialReference");
        if (requiresNote(path.action) && (note == null || note.trim().isEmpty())) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "note is required for this action.");
            return;
        }

        try {
            Integer staffId = parseInteger(staffDao.getStaffIdByToken(token));
            ActionResult result = refundDao.applyAction(path.id, path.action, note,
                    staffId, fineAmount, financialReference);
            if (!result.success) {
                JsonResponse.error(response, result.httpStatus, result.message);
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

            JsonResponse.ok(response,
                    "message", JsonResponse.str(result.message),
                    "status", JsonResponse.str(result.status),
                    "paymentStatus", result.paymentStatus,
                    "retryCount", result.retryCount,
                    "emailRequested", false, "emailSent", false);
        } catch (Exception exception) {
            log("Unable to apply exception action", exception);
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to update exception.");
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
            List<OperationalException> items = refundDao.findDirectoryPage(filter, 0, -1);
            JsonResponse.ok(response, "items", JsonResponse.mapList(items, this::itemPayload));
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
        List<OperationalException> items = total == 0
                ? new ArrayList<OperationalException>()
                : refundDao.findDirectoryPage(filter, firstResult, pageSize);
        JsonResponse.ok(response, "items", JsonResponse.mapList(items, this::itemPayload),
                "page", page, "pageSize", pageSize, "total", total, "totalPages", totalPages);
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
     * Creates one item projection map.
     *
     * @param item operational exception
     * @return map payload
     */
    private Map<String, Object> itemPayload(OperationalException item) {
        return JsonResponse.obj(
                "refund_exception_id", item.getExceptionId(),
                "booking_id", id(item.getBooking()),
                "ticket_id", id(item.getTicket()),
                "payment_id", id(item.getPayment()),
                "customer_name", item.getCustomerName(),
                "customer_email", item.getCustomerEmail(),
                "license_plate", item.getLicensePlate(),
                "payment_method", item.getPaymentMethod(),
                "original_amount", item.getOriginalAmount(),
                "refund_amount", item.getRefundAmount(),
                "refund_percent", refundPercent(item),
                "refund_status", refundStatus(item),
                "refund_reason", item.getRefundReason(),
                "exception_type", item.getExceptionType(),
                "exception_category", item.getExceptionCategory(),
                "title", item.getTitle(),
                "description", item.getDescription(),
                "reference_type", item.getBooking() != null ? "booking" : null,
                "reference_id", item.getBooking() != null ? String.valueOf(item.getBooking().getBookingId()) : null,
                "priority", item.getPriority(),
                "status", item.getStatus(),
                "retry_count", item.getRetryCount(),
                "staff_note", item.getStaffNote(),
                "created_by", id(item.getCreatedByStaff()),
                "handled_by", id(item.getHandledByStaff()),
                "created_at", dateText(item.getCreatedAt()),
                "updated_at", dateText(item.getUpdatedAt()),
                "resolved_at", dateText(item.getResolvedAt()));
    }

    /**
     * Computes the whole-number refund percentage (0-100) for one log entry.
     *
     * @param item operational exception
     * @return rounded percentage of the original amount refunded
     */
    private int refundPercent(OperationalException item) {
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
     * @param item operational exception
     * @return display status string
     */
    private String refundStatus(OperationalException item) {
        String category = item.getExceptionCategory() == null ? "" : item.getExceptionCategory().trim();
        if ("refund".equalsIgnoreCase(category)) {
            String type = item.getExceptionType() == null ? "" : item.getExceptionType().trim();
            return "customer_cancellation".equalsIgnoreCase(type) ? "refunded" : "auto_canceled";
        }
        return item.getStatus();
    }

    /**
     * Creates one audit timeline projection map.
     *
     * @param entry audit entry
     * @return map payload
     */
    private Map<String, Object> timelinePayload(Auditlog entry) {
        return JsonResponse.obj(
                "audit_id", entry.getAuditId(),
                "staff_id", entry.getStaffId() != null ? entry.getStaffId().getStaffId() : null,
                "action", entry.getAction(),
                "detail", entry.getDetail(),
                "created_at", dateText(entry.getCreatedAt()));
    }

    private String dateText(Date value) {
        return value == null ? null : value.toString();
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
     * Resolves a value from query params, JSON, or form body.
     *
     * @param request HTTP request
     * @param jsonBody parsed JSON body
     * @param body request body
     * @param key field key
     * @return value or null
     * @throws IOException if form decoding fails
     */
    private String value(HttpServletRequest request, JsonObject jsonBody, String body, String key) throws IOException {
        String param = request.getParameter(key);
        if (param != null) return param;
        String jsonValue = JsonResponse.jsonString(jsonBody, key);
        return jsonValue != null ? jsonValue : formValue(body, key);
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
