package controller.issue;

import java.io.IOException;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.AuditlogJpaController;
import dao.DamageincidentJpaController;
import utils.SessionManager;
import dto.Damageincident;

import utils.AuthUtils;
import utils.JpaFactory;

/**
 * Manages staff-reported parking damage incidents and manager review actions.
 *
 * <p>Endpoints:
 * <ul>
 *   <li>GET /api/v1/damage-incidents/list and GET /api/v1/damage-incidents/{id}</li>
 *   <li>POST /api/v1/damage-incidents/create</li>
 *   <li>PUT /api/v1/damage-incidents/{id}/resolve</li>
 * </ul></p>
 *
 * @author SmartParking Team
 */
@WebServlet(name = "DamageIncidentController", urlPatterns = { "/api/v1/damage-incidents/*" })
public class DamageIncidentController extends HttpServlet {

    private final DamageincidentJpaController damageIncidentDao = JpaFactory.getDamageincidentController();
    private final AuditlogJpaController auditLogDao = JpaFactory.getAuditlogController();

    /* SessionManager uses the JPA-backed StaffJpaController for role lookups
       while maintaining the same in-memory token registry. */
    private final SessionManager sessionDao = new SessionManager(JpaFactory.getStaffController());

    private static final long serialVersionUID = 1L;
    private static final String PATH_LIST = "/list";
    private static final String PATH_CREATE = "/create";
    private static final String DEFAULT_CHARGE_METHOD = "manual_invoice";
    private static final String DATE_PATTERN = "yyyy-MM-dd'T'HH:mm:ss";

    // HTTP handlers

    /**
     * Returns all permitted incidents or one incident identified by its path.
     *
     * @param request the incoming request
     * @param response the JSON response
     * @throws ServletException if servlet processing fails
     * @throws IOException if writing the response fails
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        try {
            if (requireIncidentCreator(request, response) == null) {
                return;
            }
            String pathInfo = request.getPathInfo();
            if (pathInfo == null || "/".equals(pathInfo) || PATH_LIST.equals(pathInfo)) {
                List<Damageincident> incidents = damageIncidentDao.findIncidents(
                        request.getParameter("status"), request.getParameter("type"));
                response.getWriter().write(listJson(incidents));
                return;
            }
            Integer incidentId = parseIncidentId(pathInfo);
            if (incidentId == null) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid incident ID.");
                return;
            }
            Damageincident incident = damageIncidentDao.findDamageincident(incidentId);
            if (incident == null) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Incident not found.");
                return;
            }
            response.getWriter().write(itemJson(incident));
        } catch (RuntimeException exception) {
            handleServerError(response, "Unable to load damage incidents.", exception);
        }
    }

    /**
     * Creates a submitted damage incident from form or JSON request fields.
     *
     * @param request the incoming request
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
            String token = requireIncidentCreator(request, response);
            if (token == null) {
                return;
            }
            String pathInfo = request.getPathInfo();
            if (pathInfo != null && !"/".equals(pathInfo) && !PATH_CREATE.equals(pathInfo)) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
                return;
            }
            handleCreate(request, response, token);
        } catch (RuntimeException exception) {
            handleServerError(response, "Unable to create damage incident.", exception);
        }
    }

    /**
     * Applies a manager review action to an existing damage incident.
     *
     * @param request the incoming request
     * @param response the JSON response
     * @throws ServletException if servlet processing fails
     * @throws IOException if writing the response fails
     */
    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        request.setCharacterEncoding("UTF-8");
        try {
            String token = requireIncidentReviewer(request, response);
            if (token == null) {
                return;
            }
            handleReviewAction(request, response, token);
        } catch (RuntimeException exception) {
            handleServerError(response, "Unable to update damage incident.", exception);
        }
    }

    /**
     * Responds to CORS preflight requests for damage-incident endpoints.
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

    // Authorization helpers

    /**
     * Authorizes personnel who may create and view damage reports.
     * Restricted to manager and staff — attendants no longer access this tab.
     *
     * @param request the request carrying the access token
     * @param response the response used for authorization failures
     * @return the validated token, or {@code null} when unauthorized
     * @throws IOException if writing an authorization response fails
     */
    private String requireIncidentCreator(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return AuthUtils.requireRole(request, response, sessionDao, "manager", "staff");
    }

    /**
     * Authorizes staff who may resolve damage reports.
     * Both manager and staff may resolve incidents.
     *
     * @param request the request carrying the access token
     * @param response the response used for authorization failures
     * @return the validated token, or {@code null} when unauthorized
     * @throws IOException if writing an authorization response fails
     */
    private String requireIncidentReviewer(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return AuthUtils.requireRole(request, response, sessionDao, "manager", "staff");
    }

    // Endpoint helpers

    /**
     * Validates and persists a submitted damage incident.
     *
     * @param request the request containing incident fields
     * @param response the JSON response
     * @param token the authorized reporter token
     * @throws IOException if writing the response fails
     */
    private void handleCreate(HttpServletRequest request, HttpServletResponse response, String token) throws IOException {
        String body = readBody(request);
        Integer bookingId = optionalInteger(value(request, body, "bookingId"));
        String ticketIdText = value(request, body, "ticketId");
        Integer ticketId = optionalInteger(ticketIdText);
        BigDecimal estimatedCost = decimal(value(request, body, "estimatedCost"));
        String description = trim(value(request, body, "description"));
        String severity = trim(value(request, body, "severity")).toLowerCase(Locale.ROOT);
        String damageType = trim(value(request, body, "damageType")).toLowerCase(Locale.ROOT);
        if (damageType.isEmpty()) {
            damageType = "vehicle";
        }
        if (!"vehicle".equals(damageType) && !"infrastructure".equals(damageType)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "damageType must be 'vehicle' or 'infrastructure'.");
            return;
        }
        Integer staffId = staffIdForToken(token);
        if (staffId == null || estimatedCost == null || description.isEmpty() || severity.isEmpty()
                || (!trim(ticketIdText).isEmpty() && ticketId == null)
                || ("vehicle".equals(damageType) && bookingId == null)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "description, severity, and estimatedCost are required and must be valid; "
                    + "bookingId is required for vehicle incidents.");
            return;
        }
        Damageincident incident = new Damageincident();
        incident.setBookingId(bookingId);
        incident.setTicketId(ticketId);
        incident.setStaffId(staffId);
        incident.setDamageType(damageType);
        String sourceType = trim(value(request, body, "sourceType"));
        incident.setSourceType(sourceType.isEmpty() ? "manual" : sourceType);
        incident.setSourceId(optionalInteger(value(request, body, "sourceId")));
        incident.setCustomerName(value(request, body, "customerName"));
        incident.setCustomerPhone(value(request, body, "customerPhone"));
        incident.setLicensePlate(value(request, body, "licensePlate"));
        incident.setIncidentDescription(description);
        incident.setDamageSeverity(severity);
        incident.setEstimatedCost(estimatedCost);
        incident.setPhotoUrls(value(request, body, "photoUrls"));
        Integer incidentId = damageIncidentDao.createIncident(incident);
        recordAudit(staffId, "DAMAGE_INCIDENT_CREATED", incidentId,
                "bookingId=" + bookingId + ", damageType=" + damageType + ", severity=" + severity);
        response.setStatus(HttpServletResponse.SC_CREATED);
        response.getWriter().write("{\"success\":true,\"damageIncidentId\":" + incidentId + "}");
    }

    /**
     * Validates a path-based review action and performs its permitted status transition.
     *
     * @param request the request containing action fields
     * @param response the JSON response
     * @param token the authorized reviewer token
     * @throws IOException if writing the response fails
     */
    private void handleReviewAction(HttpServletRequest request, HttpServletResponse response, String token)
            throws IOException {
        String[] pathParts = actionPath(request.getPathInfo());
        Integer staffId = staffIdForToken(token);
        if (pathParts == null || staffId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid action path.");
            return;
        }
        Integer incidentId = positiveInteger(pathParts[0]);
        if (incidentId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid incident ID.");
            return;
        }
        String body = readBody(request);
        String action = pathParts[1].toLowerCase(Locale.ROOT);
        String note = value(request, body, "note");
        boolean changed;
        if ("resolve".equals(action)) {
            BigDecimal finalCost = decimal(value(request, body, "finalCost"));
            String chargeMethod = trim(value(request, body, "chargeMethod"));
            changed = damageIncidentDao.resolveIncident(incidentId, staffId, note, finalCost,
                    chargeMethod.isEmpty() ? DEFAULT_CHARGE_METHOD : chargeMethod);
        } else {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Unsupported action.");
            return;
        }
        if (!changed) {
            writeError(response, HttpServletResponse.SC_CONFLICT, "Incident state does not allow this action.");
            return;
        }
        recordAudit(staffId, "DAMAGE_INCIDENT_RESOLVED", incidentId,
                "note=" + trim(note));
        response.getWriter().write("{\"success\":true}");
    }

    // JSON helpers

    /**
     * Serializes a list of damage incidents as a JSON array.
     *
     * @param incidents the incidents to serialize
     * @return the JSON array
     */
    private String listJson(List<Damageincident> incidents) {
        StringBuilder json = new StringBuilder("[");
        for (int index = 0; index < incidents.size(); index++) {
            json.append(itemJson(incidents.get(index)));
            if (index + 1 < incidents.size()) {
                json.append(',');
            }
        }
        return json.append(']').toString();
    }

    /**
     * Serializes one damage incident as a JSON object.
     *
     * @param incident the incident to serialize
     * @return the JSON object
     */
    private String itemJson(Damageincident incident) {
        StringBuilder json = new StringBuilder("{");
        number(json, "damageIncidentId", incident.getDamageIncidentId()).append(',');
        number(json, "bookingId", incident.getBookingId()).append(',');
        number(json, "ticketId", incident.getTicketId()).append(',');
        number(json, "staffId", incident.getStaffId()).append(',');
        string(json, "customerName", incident.getCustomerName()).append(',');
        string(json, "customerPhone", incident.getCustomerPhone()).append(',');
        string(json, "licensePlate", incident.getLicensePlate()).append(',');
        string(json, "description", incident.getIncidentDescription()).append(',');
        number(json, "estimatedCost", incident.getEstimatedCost()).append(',');
        string(json, "severity", incident.getDamageSeverity()).append(',');
        string(json, "photoUrls", incident.getPhotoUrls()).append(',');
        string(json, "status", incident.getStatus()).append(',');
        string(json, "damageType", incident.getDamageType()).append(',');
        string(json, "sourceType", incident.getSourceType()).append(',');
        number(json, "sourceId", incident.getSourceId()).append(',');
        number(json, "reviewedBy", incident.getReviewedBy()).append(',');
        string(json, "reviewNote", incident.getReviewNote()).append(',');
        number(json, "finalChargeAmount", incident.getFinalChargeAmount()).append(',');
        string(json, "chargeMethod", incident.getChargeMethod()).append(',');
        string(json, "createdAt", formatDate(incident.getCreatedAt())).append(',');
        string(json, "updatedAt", formatDate(incident.getUpdatedAt())).append(',');
        string(json, "resolvedAt", formatDate(incident.getResolvedAt()));
        return json.append('}').toString();
    }

    /**
     * Appends a string JSON property.
     *
     * @param json the JSON buffer
     * @param name the property name
     * @param value the property value
     * @return the supplied buffer
     */
    private StringBuilder string(StringBuilder json, String name, String value) {
        return json.append('"').append(name).append("\":\"").append(escapeJson(value)).append('"');
    }

    /**
     * Appends a numeric JSON property or {@code null}.
     *
     * @param json the JSON buffer
     * @param name the property name
     * @param value the numeric value
     * @return the supplied buffer
     */
    private StringBuilder number(StringBuilder json, String name, Number value) {
        return json.append('"').append(name).append("\":").append(value == null ? "null" : value);
    }

    // Request and response helpers

    /**
     * Reads a form field first, then falls back to a simple JSON body value.
     *
     * @param request the request containing form parameters
     * @param body the raw JSON request body
     * @param name the expected field name
     * @return the first non-blank value, or {@code null}
     */
    private String value(HttpServletRequest request, String body, String name) {
        String formValue = request.getParameter(name);
        return trim(formValue).isEmpty() ? extractJsonValue(body, name) : formValue.trim();
    }

    /**
     * Reads the complete request body without closing the servlet request.
     *
     * @param request the request to read
     * @return the body text, or an empty string when unavailable
     */
    private String readBody(HttpServletRequest request) {
        try {
            Scanner scanner = new Scanner(request.getInputStream(), "UTF-8");
            try {
                return scanner.useDelimiter("\\A").hasNext() ? scanner.next() : "";
            } finally {
                scanner.close();
            }
        } catch (Exception exception) {
            return "";
        }
    }

    /**
     * Extracts a scalar JSON value for the supplied key.
     *
     * @param json the raw JSON body
     * @param key the field name to find
     * @return the decoded scalar text, or {@code null}
     */
    private String extractJsonValue(String json, String key) {
        if (json == null || json.isEmpty()) {
            return null;
        }
        int keyIndex = json.indexOf('"' + key + '"');
        int colonIndex = keyIndex < 0 ? -1 : json.indexOf(':', keyIndex);
        if (colonIndex < 0) {
            return null;
        }
        int start = colonIndex + 1;
        while (start < json.length() && Character.isWhitespace(json.charAt(start))) {
            start++;
        }
        if (start >= json.length()) {
            return null;
        }
        if (json.charAt(start) == '"') {
            int end = json.indexOf('"', start + 1);
            return end < 0 ? null : json.substring(start + 1, end);
        }
        int end = start;
        while (end < json.length() && ",}".indexOf(json.charAt(end)) < 0) {
            end++;
        }
        return json.substring(start, end).trim();
    }

    /**
     * Parses an ID-only request path such as {@code /15}.
     *
     * @param pathInfo the servlet path info
     * @return the positive incident ID, or {@code null}
     */
    private Integer parseIncidentId(String pathInfo) {
        String cleaned = trim(pathInfo);
        if (cleaned.startsWith("/")) {
            cleaned = cleaned.substring(1);
        }
        return cleaned.contains("/") ? null : positiveInteger(cleaned);
    }

    /**
     * Parses an action path such as {@code /15/approve}.
     *
     * @param pathInfo the servlet path info
     * @return a two-element ID/action array, or {@code null}
     */
    private String[] actionPath(String pathInfo) {
        String cleaned = trim(pathInfo);
        if (cleaned.startsWith("/")) {
            cleaned = cleaned.substring(1);
        }
        String[] parts = cleaned.split("/");
        return parts.length == 2 ? parts : null;
    }

    /**
     * Parses a positive integer.
     *
     * @param value the raw value
     * @return the parsed integer, or {@code null}
     */
    private Integer positiveInteger(String value) {
        try {
            int number = Integer.parseInt(trim(value));
            return number > 0 ? Integer.valueOf(number) : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    /**
     * Parses an optional positive integer.
     *
     * @param value the raw value
     * @return {@code null} for blank input or the parsed positive integer
     */
    private Integer optionalInteger(String value) {
        return trim(value).isEmpty() ? null : positiveInteger(value);
    }

    /**
     * Parses a decimal amount.
     *
     * @param value the raw amount
     * @return the parsed amount, or {@code null}
     */
    private BigDecimal decimal(String value) {
        try {
            return trim(value).isEmpty() ? null : new BigDecimal(trim(value));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    /**
     * Resolves a numeric staff ID from an authenticated session token.
     *
     * @param token the validated session token
     * @return the staff ID, or {@code null} if it cannot be resolved
     */
    private Integer staffIdForToken(String token) {
        return positiveInteger(sessionDao.getStaffIdByToken(token));
    }

    /**
     * Records an audit action without invalidating a completed incident transition.
     *
     * @param staffId the staff member performing the action
     * @param action the audit action code
     * @param incidentId the affected incident ID
     * @param detail additional context
     */
    private void recordAudit(Integer staffId, String action, Integer incidentId, String detail) {
        try {
            auditLogDao.recordDamageIncident(staffId, action, "DamageIncident", String.valueOf(incidentId), detail);
        } catch (RuntimeException exception) {
            log("Damage incident action succeeded but audit logging failed", exception);
        }
    }

    /**
     * Configures a response for a UTF-8 JSON API result.
     *
     * @param response the response to configure
     */
    private void prepareJson(HttpServletResponse response) {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
    }

    /**
     * Writes a standard JSON error response.
     *
     * @param response the response to write
     * @param status the HTTP status code
     * @param message a user-safe error message
     * @throws IOException if writing the response fails
     */
    private void writeError(HttpServletResponse response, int status, String message) throws IOException {
        prepareJson(response);
        response.setStatus(status);
        response.getWriter().write("{\"success\":false,\"message\":\"" + escapeJson(message) + "\"}");
    }

    /**
     * Logs an unexpected error and sends a safe JSON response.
     *
     * @param response the response to write
     * @param message the user-safe error message
     * @param exception the exception to log
     * @throws IOException if writing the response fails
     */
    private void handleServerError(HttpServletResponse response, String message, RuntimeException exception)
            throws IOException {
        log(message, exception);
        writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, message);
    }

    /**
     * Formats a date for JSON output.
     *
     * @param value the date to format
     * @return formatted date text, or an empty string
     */
    private String formatDate(Date value) {
        return value == null ? "" : new SimpleDateFormat(DATE_PATTERN).format(value);
    }

    /**
     * Trims a nullable string.
     *
     * @param value the source value
     * @return a non-null trimmed value
     */
    private String trim(String value) {
        return value == null ? "" : value.trim();
    }

    /**
     * Escapes a string for inclusion in manually constructed JSON.
     *
     * @param value the unescaped value
     * @return the escaped JSON string content
     */
    private String escapeJson(String value) {
        return trim(value).replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r");
    }
}
