package controller;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.Map;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.AuditlogJpaController;
import dao.SystemConfigJpaController;

import utils.AuthUtils;
import utils.HelperUtils;
import utils.JpaFactory;
import utils.SessionManager;

/**
 * Handles administrator system configuration APIs.
 *
 * <p>Endpoints:
 * GET/POST /api/v1/admin/config
 * GET       /api/v1/config/public  (no auth, booking keys only).</p>
 */
@WebServlet(name = "SystemConfigController", urlPatterns = { "/api/v1/admin/config", "/api/v1/config/public" })
public class SystemConfigController extends BaseHttpServlet {

    /* ── Dependencies ───────────────────────── */

    private final SystemConfigJpaController configDao = JpaFactory.getSystemConfigController();
    private final AuditlogJpaController auditDao = JpaFactory.getAuditlogController();
    private final SessionManager staffDao = new SessionManager(JpaFactory.getStaffController());

    /* ── CORS configuration ────────────────── */

    @Override
    protected String getAllowedMethods() {
        return "GET, POST, OPTIONS";
    }

    /* ── Internal Utilities ─────────────────── */

    /**
     * Checks that the request belongs to an admin.
     *
     * @param request the HTTP request
     * @param response the HTTP response
     * @return the auth token, or null when unauthorized
     * @throws IOException if the error response cannot be written
     */
    private String requireAdmin(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return AuthUtils.requireRole(request, response, staffDao, "admin");
    }

    /**
     * Checks that the request belongs to an admin or manager (read-only access).
     *
     * @param request the HTTP request
     * @param response the HTTP response
     * @return the auth token, or null when unauthorized
     * @throws IOException if the error response cannot be written
     */
    private String requireAdminOrManager(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return AuthUtils.requireRole(request, response, staffDao, "admin", "manager");
    }

    /** Keys exposed on the public endpoint without authentication. */
    private static final String[] PUBLIC_KEYS = {
        "EARLY_CHECK_IN_MINUTES",
        "BOOKING_LEAD_MINUTES",
        "BOOKING_UI_BUFFER_MINUTES",
        "CURRENCY_SYMBOL",
        "FEEDBACK_ATTACHMENT_MAX_SIZE_MB",
        "FEEDBACK_ATTACHMENT_MAX_COUNT",
        "REFUND_FULL_REFUND_HOURS",
        "REFUND_FULL_PERCENT",
        "REFUND_PARTIAL_PERCENT",
    };

    /* ── HTTP Method Handlers ───────────────── */

    /**
     * Returns all non-sensitive system configuration rows.
     *
     * @param request the HTTP request
     * @param response the HTTP response
     * @throws IOException if the response cannot be written
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        prepareJson(response);

        boolean isPublic = request.getRequestURI() != null
                && request.getRequestURI().endsWith("/config/public");

        if (isPublic) {
            handlePublicGet(response);
            return;
        }

        if (requireAdminOrManager(request, response) == null) {
            return;
        }
        try {
            Map<String, String> config = configDao.getAllValues();
            StringBuilder json = new StringBuilder("{");
            boolean first = true;
            for (Map.Entry<String, String> entry : config.entrySet()) {
                if (isSensitiveKey(entry.getKey())) {
                    continue;
                }
                if (!first) {
                    json.append(',');
                }
                first = false;
                append(json, entry.getKey(), entry.getValue());
            }
            json.append('}');
            response.getWriter().print(json.toString());
        } catch (Exception exception) {
            log("Unable to load system configuration", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load configuration.");
        }
    }

    /**
     * Serves a public subset of configuration (no authentication required).
     *
     * @param response the HTTP response
     * @throws IOException if the response cannot be written
     */
    private void handlePublicGet(HttpServletResponse response) throws IOException {
        try {
            Map<String, String> allConfig = configDao.getAllValues();
            StringBuilder json = new StringBuilder("{");
            boolean first = true;
            for (String key : PUBLIC_KEYS) {
                String value = allConfig.get(key);
                if (value == null) {
                    continue;
                }
                if (!first) {
                    json.append(',');
                }
                first = false;
                append(json, key, value);
            }
            json.append('}');
            response.getWriter().print(json.toString());
        } catch (Exception exception) {
            log("Unable to load public configuration", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load configuration.");
        }
    }

    /**
     * Updates one allowed configuration value.
     *
     * @param request the HTTP request
     * @param response the HTTP response
     * @throws IOException if the response cannot be written
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        prepareJson(response);
        String token = requireAdmin(request, response);
        if (token == null) {
            return;
        }

        String key = HelperUtils.trim(request.getParameter("key"));
        String value = request.getParameter("value");
        String validationError = validate(key, value);
        if (validationError != null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, validationError);
            return;
        }

        String normalizedValue = "MAINTENANCE_MODE".equals(key) ? value.trim().toUpperCase() : value.trim();
        try {
            if (!configDao.updateValue(key, normalizedValue)) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Unknown configuration key.");
                return;
            }
            Integer staffId = HelperUtils.parseInteger(staffDao.getStaffIdByToken(token));
            auditDao.record(staffId, "CONFIG_UPDATE", "SystemConfig", key, key + "=" + normalizedValue);
            response.getWriter().print("{\"success\":true}");
        } catch (Exception exception) {
            log("Unable to save system configuration", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to save configuration.");
        }
    }

    /**
     * Validates a configuration key/value pair.
     *
     * @param key the config key
     * @param value the raw value
     * @return validation error or null
     */
    private String validate(String key, String value) {
        if (key == null || value == null) {
            return "A configuration key and value are required.";
        }
        if (isSensitiveKey(key)) {
            return "This configuration key cannot be edited through the API.";
        }
        String trimmed = value.trim();
        try {
            if ("CAPACITY_THRESHOLD".equals(key)) {
                int number = Integer.parseInt(trimmed);
                return number >= 1 && number <= 100 ? null : "Capacity threshold must be between 1 and 100.";
            }
            if ("EARLY_CHECK_IN_MINUTES".equals(key) || "GRACE_PERIOD_MINUTES".equals(key)
                    || "BOOKING_LEAD_MINUTES".equals(key)
                    || "BOOKING_UI_BUFFER_MINUTES".equals(key)
                    || "BOOKING_TURNAROUND_BUFFER_MINUTES".equals(key)
                    || "BILLING_ROUNDING_MINUTES".equals(key)) {
                int number = Integer.parseInt(trimmed);
                return number >= 0 && number <= 1440 ? null : "Time window must be between 0 and 1440 minutes.";
            }
            if ("REFUND_FULL_REFUND_HOURS".equals(key)) {
                int number = Integer.parseInt(trimmed);
                return number >= 0 && number <= 720
                        ? null : "Full refund threshold must be between 0 and 720 hours.";
            }
            if ("REFUND_FULL_PERCENT".equals(key) || "REFUND_PARTIAL_PERCENT".equals(key)) {
                int number = Integer.parseInt(trimmed);
                return number >= 0 && number <= 100
                        ? null : "Refund percent must be between 0 and 100.";
            }
            if ("MAX_OVERDUE_DAYS".equals(key)) {
                int number = Integer.parseInt(trimmed);
                return number >= 1 && number <= 3650 ? null : "Days must be between 1 and 3650 days.";
            }
            if ("OVERSTAY_PAYMENT_DEADLINE_DAYS".equals(key)) {
                int number = Integer.parseInt(trimmed);
                return number >= 0 && number <= 365 ? null
                        : "Overstay payment deadline must be between 0 and 365 days.";
            }
            if ("FACE_IMAGE_RETENTION_DAYS".equals(key)) {
                int number = Integer.parseInt(trimmed);
                return number >= 1 && number <= 365 ? null
                        : "Face image retention must be between 1 and 365 days.";
            }
            if ("MAX_OVERNIGHT_CHARGE".equals(key) || "MIN_PARKING_FEE".equals(key)) {
                BigDecimal amount = new BigDecimal(trimmed);
                return amount.signum() >= 0 && amount.compareTo(new BigDecimal("10000000")) <= 0
                        ? null : "Amount must be between 0 and 10,000,000.";
            }
            if ("OVERDUE_FEE_PER_HOUR".equals(key)) {
                BigDecimal amount = new BigDecimal(trimmed);
                return amount.signum() >= 0 && amount.compareTo(new BigDecimal("1000000")) <= 0
                        ? null : "Overdue fee per hour must be between 0 and 1,000,000.";
            }
            if ("CURRENCY_SYMBOL".equals(key)) {
                return !trimmed.isEmpty() && trimmed.length() <= 10 ? null
                        : "Currency symbol must contain 1 to 10 characters.";
            }
            if ("MAINTENANCE_MODE".equals(key) || "FACE_CAPTURE_ENABLED".equals(key)
                    || "FACE_CAPTURE_REQUIRED".equals(key) || "VNPAY_SANDBOX".equals(key)) {
                return "TRUE".equalsIgnoreCase(trimmed) || "FALSE".equalsIgnoreCase(trimmed)
                        ? null : "Value must be TRUE or FALSE.";
            }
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
        } catch (NumberFormatException exception) {
            return "Enter a valid number.";
        }
        return "Unknown configuration key.";
    }

    /**
     * Checks whether a key is sensitive.
     *
     * @param key the config key
     * @return true when the key must not be exposed or edited
     */
    private boolean isSensitiveKey(String key) {
        if (key == null) {
            return true;
        }
        String normalized = key.toLowerCase();
        return normalized.contains("password") || normalized.contains("secret")
                || normalized.contains("token") || normalized.contains("api_key")
                || normalized.contains("connection");
    }

    /**
     * Appends a string JSON field.
     *
     * @param json JSON builder
     * @param key field key
     * @param value field value
     * @return the builder
     */
    private StringBuilder append(StringBuilder json, String key, String value) {
        return json.append('"').append(HelperUtils.escapeJson(key)).append("\":\"").append(HelperUtils.escapeJson(value)).append('"');
    }
}
