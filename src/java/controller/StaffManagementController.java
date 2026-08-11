package controller;

// Java standard library
import java.io.IOException;
import java.net.URLDecoder;
import java.util.List;

// Jakarta / Servlet API
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

// Project DAO / DTO
import dao.AuditlogJpaController;
import dao.StaffJpaController;
import utils.SessionManager;
import dto.Staff;

// Project utilities
import utils.AuthUtils;
import utils.JpaFactory;
import utils.PasswordUtils;

/**
 * Staff management API for the admin dashboard.
 *
 * <p>Endpoints:
 * <ul>
 *   <li>GET  /api/v1/staff       — lists all staff members (admin only)</li>
 *   <li>POST /api/v1/staff       — adds a new staff member (admin only)</li>
 *   <li>PUT  /api/v1/staff       — updates a staff member's profile (admin only)</li>
 *   <li>POST /api/v1/staff/lock  — locks or unlocks a staff account (admin only)</li>
 *   <li>POST /api/v1/staff/role  — changes a staff member's role (admin only)</li>
 * </ul></p>
 *
 * @author SmartParking Team
 */
@WebServlet(name = "StaffManagementController", urlPatterns = {
    "/api/v1/staff",
    "/api/v1/staff/lock",
    "/api/v1/staff/role"
})
public class StaffManagementController extends HttpServlet {

    // DAO fields
    private final StaffJpaController staffDao = JpaFactory.getStaffController();
    private final AuditlogJpaController auditDao = JpaFactory.getAuditlogController();
    private final SessionManager staffAuthDao = new SessionManager(JpaFactory.getStaffController());

    // ---------- HTTP method handlers ----------

    /**
     * Handles GET requests to list all staff members.
     * Requires the admin role.
     *
     * @param request  the HTTP request containing the auth token
     * @param response the HTTP response used to write the JSON result
     * @throws ServletException if a servlet-specific error occurs
     * @throws IOException      if an I/O error occurs
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");

        String token = authorize(request, response, "admin");
        if (token == null) {
            return;
        }

        try {
            List<Staff> staffList = staffDao.getAllStaff();

            StringBuilder json = new StringBuilder("[");
            boolean first = true;
            for (Staff s : staffList) {
                if (!first) {
                    json.append(',');
                }
                first = false;
                json.append("{\"staff_id\":").append(s.getStaffId())
                    .append(",\"name\":\"").append(esc(s.getName())).append('"')
                    .append(",\"phone\":\"").append(esc(s.getPhone())).append('"')
                    .append(",\"email\":\"").append(esc(s.getEmail())).append('"')
                    .append(",\"role\":\"").append(esc(s.getRole())).append('"')
                    .append(",\"status\":\"").append(esc(s.getStatus())).append('"')
                    .append(",\"create_at\":\"").append(s.getCreateAt()).append('"')
                    .append('}');
            }
            json.append(']');

            response.setStatus(HttpServletResponse.SC_OK);
            response.getWriter().print(json.toString());
        } catch (Exception e) {
            e.printStackTrace();
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().print("{\"success\":false,\"message\":\"Server error.\"}");
        }
    }

    /**
     * Handles POST requests for adding staff, locking/unlocking accounts,
     * and changing roles. All operations require the admin role.
     *
     * @param request  the HTTP request containing the operation parameters
     * @param response the HTTP response used to write the JSON result
     * @throws ServletException if a servlet-specific error occurs
     * @throws IOException      if an I/O error occurs
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");

        String token = authorize(request, response, "admin");
        if (token == null) {
            return;
        }

        String path = request.getServletPath();
        String body = readBody(request);

        if (path.endsWith("/lock")) {
            handleLock(response, body, token);
        } else if (path.endsWith("/role")) {
            handleRoleChange(response, body, token);
        } else {
            handleAdd(response, body, token);
        }
    }

    /**
     * Handles PUT requests for updating a staff member's profile.
     * Requires the admin role.
     *
     * @param request  the HTTP request containing the updated fields
     * @param response the HTTP response used to write the JSON result
     * @throws ServletException if a servlet-specific error occurs
     * @throws IOException      if an I/O error occurs
     */
    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");

        String token = authorize(request, response, "admin");
        if (token == null) {
            return;
        }

        String body = readBody(request);
        handleUpdate(response, body, token);
    }

    /**
     * Handles CORS preflight requests.
     *
     * @param request  the HTTP request
     * @param response the HTTP response
     */
    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    // ---------- Operation handlers ----------

    /**
     * Adds a new staff member after validating input and checking for
     * duplicate names or emails.
     *
     * @param response the HTTP response to write the result to
     * @param body     the raw request body
     * @param token    the authenticated admin token
     * @throws IOException if an I/O error occurs
     */
    private void handleAdd(HttpServletResponse response, String body, String token)
            throws IOException {
        String name     = paramFromBody(body, "name");
        String phone    = paramFromBody(body, "phone");
        String email    = paramFromBody(body, "email");
        String role     = paramFromBody(body, "role");
        String password = paramFromBody(body, "password");

        if (isBlank(name) || isBlank(email) || isBlank(role) || isBlank(password)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "name, email, role, password are required.");
            return;
        }

        role = role.trim().toLowerCase();
        if (!isValidRole(role)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Invalid role. Must be admin/manager/staff/attendant.");
            return;
        }

        try {
            if (staffDao.staffExistsByNameOrEmail(name.trim(), email.trim().toLowerCase())) {
                writeError(response, HttpServletResponse.SC_CONFLICT,
                        "A staff member with this name or email already exists.");
                return;
            }
            if (phone != null && !phone.trim().isEmpty() && staffDao.staffExistsByPhone(phone.trim())) {
                writeError(response, HttpServletResponse.SC_CONFLICT,
                        "A staff member with this phone number already exists.");
                return;
            }

            staffDao.addStaff(name.trim(),
                    phone != null ? phone.trim() : null,
                    email.trim().toLowerCase(),
                    role,
                    PasswordUtils.hash(password.trim()));

            recordAudit(token, "STAFF_CREATE", email.trim().toLowerCase(),
                    "role=" + role);

            response.setStatus(HttpServletResponse.SC_CREATED);
            response.getWriter().print("{\"success\":true,\"message\":\"Staff added successfully.\"}");
        } catch (Exception e) {
            e.printStackTrace();
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().print("{\"success\":false,\"message\":\""
                    + esc(e.getMessage()) + "\"}");
        }
    }

    /**
     * Updates a staff member's profile (name, phone, email) after validating
     * input and checking for duplicates.
     *
     * @param response the HTTP response to write the result to
     * @param body     the raw request body
     * @param token    the authenticated admin token
     * @throws IOException if an I/O error occurs
     */
    private void handleUpdate(HttpServletResponse response, String body, String token)
            throws IOException {
        String staffIdStr = paramFromBody(body, "staff_id");
        String name  = paramFromBody(body, "name");
        String phone = paramFromBody(body, "phone");
        String email = paramFromBody(body, "email");

        if (isBlank(staffIdStr) || isBlank(name) || isBlank(email)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "staff_id, name and email are required.");
            return;
        }

        int staffId;
        try {
            staffId = Integer.parseInt(staffIdStr);
        } catch (NumberFormatException e) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Invalid staff_id.");
            return;
        }

        try {
            if (staffDao.staffExistsByNameOrEmailExcluding(
                    name.trim(), email.trim().toLowerCase(), staffId)) {
                writeError(response, HttpServletResponse.SC_CONFLICT,
                        "A staff member with this name or email already exists.");
                return;
            }
            if (phone != null && !phone.trim().isEmpty() && staffDao.staffExistsByPhoneExcluding(phone.trim(), staffId)) {
                writeError(response, HttpServletResponse.SC_CONFLICT,
                        "A staff member with this phone number already exists.");
                return;
            }

            int updated = staffDao.updateStaffProfile(staffId, name.trim(),
                    phone != null ? phone.trim() : null,
                    email.trim().toLowerCase());

            if (updated == 0) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND,
                        "Staff member was not found.");
                return;
            }

            recordAudit(token, "STAFF_UPDATE", staffIdStr, "profile updated");

            response.setStatus(HttpServletResponse.SC_OK);
            response.getWriter().print("{\"success\":true}");
        } catch (Exception e) {
            e.printStackTrace();
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().print("{\"success\":false,\"message\":\""
                    + esc(e.getMessage()) + "\"}");
        }
    }

    /**
     * Locks or unlocks a staff account.
     *
     * @param response the HTTP response to write the result to
     * @param body     the raw request body
     * @param token    the authenticated admin token
     * @throws IOException if an I/O error occurs
     */
    private void handleLock(HttpServletResponse response, String body, String token)
            throws IOException {
        String staffIdStr = paramFromBody(body, "staff_id");
        String action     = paramFromBody(body, "action");

        if (isBlank(staffIdStr) || isBlank(action)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "staff_id and action required.");
            return;
        }

        if (!"lock".equalsIgnoreCase(action) && !"unlock".equalsIgnoreCase(action)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "action must be lock or unlock.");
            return;
        }

        int staffId;
        try {
            staffId = Integer.parseInt(staffIdStr);
        } catch (NumberFormatException e) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Invalid staff_id.");
            return;
        }

        String newStatus = "unlock".equalsIgnoreCase(action) ? "active" : "inactive";

        try {
            int updated = staffDao.setStaffStatus(staffId, newStatus);

            if (updated == 0) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND,
                        "Staff member was not found.");
                return;
            }

            recordAudit(token, "STAFF_STATUS", staffIdStr, newStatus);

            response.setStatus(HttpServletResponse.SC_OK);
            response.getWriter().print("{\"success\":true,\"status\":\""
                    + newStatus + "\"}");
        } catch (Exception e) {
            e.printStackTrace();
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().print("{\"success\":false,\"message\":\""
                    + esc(e.getMessage()) + "\"}");
        }
    }

    /**
     * Changes a staff member's role.
     *
     * @param response the HTTP response to write the result to
     * @param body     the raw request body
     * @param token    the authenticated admin token
     * @throws IOException if an I/O error occurs
     */
    private void handleRoleChange(HttpServletResponse response, String body, String token)
            throws IOException {
        String staffIdStr = paramFromBody(body, "staff_id");
        String newRole    = paramFromBody(body, "role");

        if (isBlank(staffIdStr) || isBlank(newRole)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "staff_id and role required.");
            return;
        }

        String role = newRole.trim().toLowerCase();
        if (!isValidRole(role)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Invalid role. Must be admin/manager/staff/attendant.");
            return;
        }

        int staffId;
        try {
            staffId = Integer.parseInt(staffIdStr);
        } catch (NumberFormatException e) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Invalid staff_id.");
            return;
        }

        try {
            int updated = staffDao.setStaffRole(staffId, role);

            if (updated == 0) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND,
                        "Staff member was not found.");
                return;
            }

            recordAudit(token, "STAFF_ROLE", staffIdStr, role);

            response.setStatus(HttpServletResponse.SC_OK);
            response.getWriter().print("{\"success\":true,\"role\":\""
                    + role + "\"}");
        } catch (Exception e) {
            e.printStackTrace();
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().print("{\"success\":false,\"message\":\""
                    + esc(e.getMessage()) + "\"}");
        }
    }

    // ---------- Authentication ----------

    /**
     * Authorizes the caller by requiring one of the specified roles.
     *
     * @param request  the HTTP request containing the auth token
     * @param response the HTTP response used to send auth errors
     * @param roles    the allowed role names
     * @return the validated token string, or {@code null} if unauthorized
     * @throws IOException if an I/O error occurs writing the error response
     */
    private String authorize(HttpServletRequest request, HttpServletResponse response,
            String... roles) throws IOException {
        return AuthUtils.requireRole(request, response, staffAuthDao, roles);
    }

    // ---------- Audit logging ----------

    /**
     * Records a staff-related audit entry.
     *
     * @param token      the authenticated staff token
     * @param action     the audit action code
     * @param targetId   the affected entity identifier
     * @param detail     human-readable context
     */
    private void recordAudit(String token, String action, String targetId, String detail) {
        try {
            String staffIdStr = staffAuthDao.getStaffIdByToken(token);
            Integer staffId = staffIdStr != null ? Integer.valueOf(staffIdStr) : null;
            auditDao.record(staffId, action, "Staff", targetId, detail);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ---------- Body parsing ----------

    /**
     * Reads the full request body as a UTF-8 string.
     *
     * @param request the HTTP request
     * @return the body content, or an empty string
     * @throws IOException if an I/O error occurs
     */
    private String readBody(HttpServletRequest request) throws IOException {
        try (java.util.Scanner sc = new java.util.Scanner(request.getInputStream(), "UTF-8")) {
            return sc.useDelimiter("\\A").hasNext() ? sc.next() : "";
        } catch (IllegalStateException ex) {
            return "";
        }
    }

    /**
     * Extracts a parameter value from the request body, trying JSON, form
     * encoding, and query-string formats in that order.
     *
     * @param body the raw request body
     * @param key  the parameter name
     * @return the trimmed value, or {@code null} if not found
     */
    private String paramFromBody(String body, String key) {
        if (body == null || body.isEmpty()) {
            return null;
        }
        String value = extractJsonValue(body, key);
        if (value != null) {
            return value.trim();
        }
        value = extractFormValue(body, key);
        return value != null ? value.trim() : null;
    }

    /**
     * Extracts a string value from a simple JSON object by key.
     *
     * @param json the raw JSON string
     * @param key  the JSON key to look up
     * @return the string value, or {@code null} if not found
     */
    private String extractJsonValue(String json, String key) {
        try {
            int i = json.indexOf('"' + key + '"');
            if (i < 0) {
                return null;
            }
            int colon = json.indexOf(':', i);
            int start = json.indexOf('"', colon);
            int end = json.indexOf('"', start + 1);
            return json.substring(start + 1, end).trim();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Extracts a value from a URL-form-encoded body by key.
     *
     * @param body the form-encoded body string
     * @param key  the form field name
     * @return the decoded value, or {@code null} if not found
     */
    private String extractFormValue(String body, String key) {
        try {
            String[] parts = body.split("&");
            for (String part : parts) {
                int eq = part.indexOf('=');
                if (eq <= 0) {
                    continue;
                }
                String k = URLDecoder.decode(part.substring(0, eq), "UTF-8");
                if (key.equals(k)) {
                    return URLDecoder.decode(part.substring(eq + 1), "UTF-8");
                }
            }
        } catch (Exception e) {
            return null;
        }
        return null;
    }

    // ---------- Utility methods ----------

    /**
     * Writes a JSON error response.
     *
     * @param response the HTTP response to write to
     * @param status   the HTTP status code
     * @param message  the human-readable error message
     * @throws IOException if an I/O error occurs
     */
    private void writeError(HttpServletResponse response, int status, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.getWriter().print("{\"success\":false,\"message\":\""
                + esc(message) + "\"}");
    }

    /**
     * Escapes a string for safe inclusion in a JSON string value.
     *
     * @param s the raw string, may be null
     * @return the JSON-escaped string, or an empty string if null
     */
    private String esc(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n");
    }

    /**
     * Checks whether a string is null or consists only of whitespace.
     *
     * @param s the string to test
     * @return {@code true} if the string is blank
     */
    private boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    /**
     * Validates that a role string matches one of the accepted values.
     *
     * @param role the role to validate
     * @return {@code true} if the role is valid
     */
    private boolean isValidRole(String role) {
        return "admin".equals(role) || "manager".equals(role)
                || "staff".equals(role) || "attendant".equals(role);
    }
}


