package controller;

// Java standard library
import java.io.IOException;
import java.util.List;
import java.util.Map;

// Jakarta / Servlet API
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

// Project DAO / DTO
import com.google.gson.JsonObject;
import dao.AuditlogJpaController;
import dao.StaffJpaController;
import utils.SessionManager;
import dto.Staff;

// Project utilities
import utils.AuthUtils;
import utils.JpaFactory;
import utils.JsonResponse;
import utils.PasswordUtils;

/**
 * Staff management API for the admin dashboard ({@code /api/v1/staff}).
 *
 * <p>Endpoints:
 * <ul>
 *   <li>GET    /api/v1/staff           — lists all staff members (admin only)</li>
 *   <li>POST   /api/v1/staff           — adds a new staff member (admin only)</li>
 *   <li>PUT    /api/v1/staff/{id}      — updates a staff member's profile (admin only)</li>
 *   <li>DELETE /api/v1/staff/{id}      — soft-removes a staff account (admin only)</li>
 *   <li>POST   /api/v1/staff/{id}/lock — locks or unlocks a staff account (admin only)</li>
 *   <li>POST   /api/v1/staff/{id}/role — changes a staff member's role (admin only)</li>
 * </ul></p>
 *
 * @author SmartParking Team
 */
@WebServlet(name = "StaffManagementController", urlPatterns = {
    "/api/v1/staff",
    "/api/v1/staff/*"
})
public class StaffManagementController extends BaseHttpServlet {

    // DAO fields
    private final StaffJpaController staffDao = JpaFactory.get(StaffJpaController.class);
    private final AuditlogJpaController auditDao = JpaFactory.get(AuditlogJpaController.class);
    private final SessionManager staffAuthDao = new SessionManager(JpaFactory.get(StaffJpaController.class));

    // ---------- HTTP method handlers ----------

    /**
     * Handles GET requests to list all staff members and summary metrics.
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
        JsonResponse.prepare(response);

        String token = authorize(request, response, "admin");
        if (token == null) {
            return;
        }
        if (pathSegments(request).length != 0) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            return;
        }

        try {
            List<Staff> staffList = staffDao.getAllStaff();

            int loginsToday = 0;
            javax.persistence.EntityManager em = staffDao.getEntityManager();
            try {
                javax.persistence.Query query = em.createNativeQuery(
                        "SELECT COUNT(1) FROM dbo.Audit_log WHERE action = 'LOGIN' AND created_at >= CAST(GETDATE() AS DATE)");
                Object result = query.getSingleResult();
                if (result instanceof Number) {
                    loginsToday = ((Number) result).intValue();
                }
            } catch (Exception ex) {
                loginsToday = 0;
            } finally {
                em.close();
            }

            int activeCount = 0;
            int lockedCount = 0;
            int deletedCount = 0;
            int adminsCount = 0;
            int managersCount = 0;
            int staffCount = 0;

            for (Staff s : staffList) {
                String st = s.getStatus() != null ? s.getStatus().trim().toLowerCase() : "active";
                if ("active".equals(st)) activeCount++;
                else if ("deleted".equals(st) || "removed".equals(st)) deletedCount++;
                else lockedCount++;

                String r = s.getRole() != null ? s.getRole().trim().toLowerCase() : "staff";
                if ("admin".equals(r)) adminsCount++;
                else if ("manager".equals(r)) managersCount++;
                else staffCount++;
            }

            Map<String, Object> metrics = JsonResponse.obj(
                    "totalStaff", staffList.size(), "activeStaff", activeCount,
                    "lockedStaff", lockedCount, "deletedStaff", deletedCount,
                    "loginsToday", loginsToday, "adminsCount", adminsCount,
                    "managersCount", managersCount, "staffCount", staffCount);

            java.util.Set<Integer> onlineStaffIds = SessionManager.getOnlineStaffIds();
            List<Object> staffItems = JsonResponse.mapList(staffList, s -> JsonResponse.obj(
                    "staff_id", s.getStaffId(), "name", JsonResponse.str(s.getName()),
                    "phone", JsonResponse.str(s.getPhone()), "email", JsonResponse.str(s.getEmail()),
                    "role", JsonResponse.str(s.getRole()), "status", JsonResponse.str(s.getStatus()),
                    "is_online", onlineStaffIds.contains(s.getStaffId()),
                    "create_at", JsonResponse.fmtDate(s.getCreateAt(), "yyyy-MM-dd HH:mm:ss")));

            JsonResponse.ok(response, "metrics", metrics, "staff", staffItems);
        } catch (Exception e) {
            e.printStackTrace();
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Server error.");
        }
    }

    /**
     * Handles POST requests for adding staff, locking/unlocking accounts,
     * removing accounts, and changing roles. All operations require the admin role.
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
        JsonResponse.prepare(response);

        String token = authorize(request, response, "admin");
        if (token == null) {
            return;
        }

        String[] segs = pathSegments(request);
        String body = readBody(request);

        if (segs.length == 0) {
            handleAdd(request, response, body, token);
        } else if (segs.length == 2 && "lock".equalsIgnoreCase(segs[1])) {
            handleLock(request, response, body, token, segs[0]);
        } else if (segs.length == 2 && "role".equalsIgnoreCase(segs[1])) {
            handleRoleChange(request, response, body, token, segs[0]);
        } else {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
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
        JsonResponse.prepare(response);

        String token = authorize(request, response, "admin");
        if (token == null) {
            return;
        }

        String[] segs = pathSegments(request);
        if (segs.length != 1) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            return;
        }

        String body = readBody(request);
        handleUpdate(request, response, body, token, segs[0]);
    }

    /**
     * Handles DELETE requests for removing staff members.
     * Requires the admin role.
     *
     * @param request  the HTTP request
     * @param response the HTTP response
     * @throws ServletException if a servlet-specific error occurs
     * @throws IOException      if an I/O error occurs
     */
    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        JsonResponse.prepare(response);

        String token = authorize(request, response, "admin");
        if (token == null) {
            return;
        }

        String[] segs = pathSegments(request);
        if (segs.length != 1) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            return;
        }

        String body = readBody(request);
        handleRemove(request, response, body, token, segs[0]);
    }

    @Override protected String getAllowedMethods() { return "GET, POST, PUT, DELETE, OPTIONS"; }

    /**
     * Adds a new staff member after validating input and checking for
     * duplicate names or emails.
     *
     * @param request  the HTTP request
     * @param response the HTTP response to write the result to
     * @param body     the raw request body
     * @param token    the authenticated admin token
     * @throws IOException if an I/O error occurs
     */
    private void handleAdd(HttpServletRequest request, HttpServletResponse response, String body, String token)
            throws IOException {
        JsonObject json = parseJsonObject(body);
        Map<String, String> form = parseFormBody(body);
        String name     = paramFromBody(request, json, form, "name");
        String phone    = paramFromBody(request, json, form, "phone");
        String email    = paramFromBody(request, json, form, "email");
        String role     = paramFromBody(request, json, form, "role");
        String password = paramFromBody(request, json, form, "password");

        if (isBlank(name) || isBlank(email) || isBlank(role) || isBlank(password)) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "name, email, role, password are required.");
            return;
        }

        role = role.trim().toLowerCase();
        if (!isValidRole(role)) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Invalid role. Must be admin/manager/staff.");
            return;
        }

        try {
            if (staffDao.staffExistsByNameOrEmail(name.trim(), email.trim().toLowerCase())) {
                JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                        "A staff member with this name or email already exists.");
                return;
            }
            if (phone != null && !phone.trim().isEmpty() && staffDao.staffExistsByPhone(phone.trim())) {
                JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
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

            JsonResponse.created(response, "message", "Staff added successfully.");
        } catch (Exception e) {
            e.printStackTrace();
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, e.getMessage());
        }
    }

    /**
     * Updates a staff member's profile (name, phone, email, and role) after validating
     * input and checking for duplicates and admin constraints.
     *
     * @param response the HTTP response to write the result to
     * @param body     the raw request body
     * @param token    the authenticated admin token
     * @throws IOException if an I/O error occurs
     */
    private void handleUpdate(HttpServletRequest request, HttpServletResponse response,
            String body, String token, String staffIdStr) throws IOException {
        JsonObject json = parseJsonObject(body);
        Map<String, String> form = parseFormBody(body);
        String name  = paramFromBody(request, json, form, "name");
        String phone = paramFromBody(request, json, form, "phone");
        String email = paramFromBody(request, json, form, "email");
        String role  = paramFromBody(request, json, form, "role");

        if (isBlank(staffIdStr) || isBlank(name) || isBlank(email)) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "staff_id, name and email are required.");
            return;
        }

        int staffId;
        try {
            staffId = Integer.parseInt(staffIdStr);
        } catch (NumberFormatException e) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid staff_id.");
            return;
        }

        Staff target = staffDao.findStaff(staffId);
        if (target == null) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Staff member was not found.");
            return;
        }

        if ("deleted".equalsIgnoreCase(target.getStatus())) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Cannot modify a deleted staff account.");
            return;
        }

        String callerStaffIdStr = staffAuthDao.getStaffIdByToken(token);
        Integer callerStaffId = callerStaffIdStr != null ? Integer.parseInt(callerStaffIdStr) : null;

        // Admin peer protection: Admins cannot modify peer admin accounts
        if ("admin".equalsIgnoreCase(target.getRole()) && (callerStaffId == null || callerStaffId.intValue() != staffId)) {
            JsonResponse.error(response, HttpServletResponse.SC_FORBIDDEN,
                    "Administrators cannot modify peer admin accounts.");
            return;
        }

        // Online concurrency guard: Cannot edit profile while staff member has an active online session
        if (SessionManager.isStaffOnline(staffId)) {
            JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                    "Cannot edit profile while staff member has an active online session.");
            return;
        }

        try {
            if (staffDao.staffExistsByNameOrEmailExcluding(
                    name.trim(), email.trim().toLowerCase(), staffId)) {
                JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                        "A staff member with this name or email already exists.");
                return;
            }
            if (phone != null && !phone.trim().isEmpty() && staffDao.staffExistsByPhoneExcluding(phone.trim(), staffId)) {
                JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                        "A staff member with this phone number already exists.");
                return;
            }

            int updated = staffDao.updateStaffProfile(staffId, name.trim(),
                    phone != null ? phone.trim() : null,
                    email.trim().toLowerCase());

            if (updated == 0) {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Staff member was not found.");
                return;
            }

            // Handle optional role update in profile edit
            if (role != null && !role.trim().isEmpty()) {
                String newRole = role.trim().toLowerCase();
                if (!isValidRole(newRole)) {
                    JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                            "Invalid role. Must be admin/manager/staff.");
                    return;
                }
                if (!newRole.equalsIgnoreCase(target.getRole())) {
                    if (callerStaffId != null && callerStaffId.intValue() == staffId) {
                        JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                                "You cannot change your own administrator role.");
                        return;
                    }
                    staffDao.setStaffRole(staffId, newRole);
                    recordAudit(token, "STAFF_ROLE", staffIdStr, newRole);
                }
            }

            recordAudit(token, "STAFF_UPDATE", staffIdStr, "profile updated");

            JsonResponse.ok(response, "message", "Staff profile updated successfully.");
        } catch (Exception e) {
            e.printStackTrace();
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, e.getMessage());
        }
    }

    /**
     * Locks or unlocks a staff account with self-lockout and last-admin safeguards.
     *
     * @param response the HTTP response to write the result to
     * @param body     the raw request body
     * @param token    the authenticated admin token
     * @throws IOException if an I/O error occurs
     */
    private void handleLock(HttpServletRequest request, HttpServletResponse response,
            String body, String token, String staffIdStr) throws IOException {
        JsonObject json = parseJsonObject(body);
        Map<String, String> form = parseFormBody(body);
        String action     = paramFromBody(request, json, form, "action");
        String reason     = paramFromBody(request, json, form, "reason");

        if (isBlank(staffIdStr)) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "staff_id is required.");
            return;
        }

        if (isBlank(action)) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "action is required (lock/unlock).");
            return;
        }

        if ("lock".equalsIgnoreCase(action) && isBlank(reason)) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Reason for account suspension is required.");
            return;
        }

        int staffId;
        try {
            staffId = Integer.parseInt(staffIdStr);
        } catch (NumberFormatException e) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid staff_id.");
            return;
        }

        String callerStaffIdStr = staffAuthDao.getStaffIdByToken(token);
        Integer callerStaffId = callerStaffIdStr != null ? Integer.parseInt(callerStaffIdStr) : null;
        if (callerStaffId != null && callerStaffId.intValue() == staffId) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "You cannot lock your own administrator account.");
            return;
        }

        Staff target = staffDao.findStaff(staffId);
        if (target == null) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Staff member was not found.");
            return;
        }

        if ("admin".equalsIgnoreCase(target.getRole())) {
            JsonResponse.error(response, HttpServletResponse.SC_FORBIDDEN,
                    "Administrators cannot lock peer admin accounts.");
            return;
        }

        if ("deleted".equalsIgnoreCase(target.getStatus())) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Cannot modify a deleted staff account.");
            return;
        }

        String newStatus = "unlock".equalsIgnoreCase(action) ? "active" : "inactive";

        try {
            int updated = staffDao.setStaffStatus(staffId, newStatus);

            if (updated == 0) {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Staff member was not found.");
                return;
            }

            if ("lock".equalsIgnoreCase(action)) {
                try {
                    utils.GmailNotifier.sendStaffAccountLockHtml(target.getEmail(), target.getName(), reason.trim());
                } catch (Exception mailEx) {
                    log("Failed to send staff account lock email", mailEx);
                }
                recordAudit(token, "STAFF_LOCK", staffIdStr, "reason=" + reason.trim());
            } else {
                recordAudit(token, "STAFF_UNLOCK", staffIdStr, "status=active");
            }

            JsonResponse.ok(response, "status", newStatus, "message", "Staff account "
                    + ("lock".equalsIgnoreCase(action) ? "suspended and notice email delivered." : "unlocked successfully."));
        } catch (Exception e) {
            e.printStackTrace();
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, e.getMessage());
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
    private void handleRoleChange(HttpServletRequest request, HttpServletResponse response,
            String body, String token, String staffIdStr) throws IOException {
        JsonObject json = parseJsonObject(body);
        Map<String, String> form = parseFormBody(body);
        String newRole    = paramFromBody(request, json, form, "role");

        if (isBlank(staffIdStr) || isBlank(newRole)) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "staff_id and role required.");
            return;
        }

        String role = newRole.trim().toLowerCase();
        if (!isValidRole(role)) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Invalid role. Must be admin/manager/staff.");
            return;
        }

        int staffId;
        try {
            staffId = Integer.parseInt(staffIdStr);
        } catch (NumberFormatException e) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid staff_id.");
            return;
        }

        String callerStaffIdStr = staffAuthDao.getStaffIdByToken(token);
        Integer callerStaffId = callerStaffIdStr != null ? Integer.parseInt(callerStaffIdStr) : null;
        if (callerStaffId != null && callerStaffId.intValue() == staffId) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "You cannot change your own administrator role.");
            return;
        }

        Staff target = staffDao.findStaff(staffId);
        if (target == null) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Staff member was not found.");
            return;
        }

        if ("admin".equalsIgnoreCase(target.getRole())) {
            JsonResponse.error(response, HttpServletResponse.SC_FORBIDDEN,
                    "Administrators cannot change roles of peer admin accounts.");
            return;
        }

        if ("deleted".equalsIgnoreCase(target.getStatus())) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Cannot modify a deleted staff account.");
            return;
        }

        try {
            int updated = staffDao.setStaffRole(staffId, role);

            if (updated == 0) {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Staff member was not found.");
                return;
            }

            recordAudit(token, "STAFF_ROLE", staffIdStr, role);

            JsonResponse.ok(response, "role", role);
        } catch (Exception e) {
            e.printStackTrace();
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, e.getMessage());
        }
    }

    /**
     * Soft-removes a staff member account and delivers an official deactivation reason email.
     *
     * @param response the HTTP response
     * @param body     the request payload
     * @param token    the authenticated admin token
     * @throws IOException if an I/O error occurs
     */
    private void handleRemove(HttpServletRequest request, HttpServletResponse response,
            String body, String token, String staffIdStr) throws IOException {
        JsonObject json = parseJsonObject(body);
        Map<String, String> form = parseFormBody(body);
        String reason     = paramFromBody(request, json, form, "reason");

        if (isBlank(staffIdStr)) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "staff_id is required.");
            return;
        }

        if (isBlank(reason)) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Reason for account removal is required.");
            return;
        }

        int staffId;
        try {
            staffId = Integer.parseInt(staffIdStr);
        } catch (NumberFormatException e) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid staff_id.");
            return;
        }

        String callerStaffIdStr = staffAuthDao.getStaffIdByToken(token);
        Integer callerStaffId = callerStaffIdStr != null ? Integer.parseInt(callerStaffIdStr) : null;
        if (callerStaffId != null && callerStaffId.intValue() == staffId) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "You cannot remove your own administrator account.");
            return;
        }

        Staff target = staffDao.findStaff(staffId);
        if (target == null) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Staff member was not found.");
            return;
        }

        if ("admin".equalsIgnoreCase(target.getRole())) {
            JsonResponse.error(response, HttpServletResponse.SC_FORBIDDEN,
                    "Administrators cannot remove peer admin accounts.");
            return;
        }

        if ("deleted".equalsIgnoreCase(target.getStatus())) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "This account is already removed.");
            return;
        }

        try {
            int updated = staffDao.setStaffStatus(staffId, "deleted");
            if (updated == 0) {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Staff member was not found.");
                return;
            }

            try {
                utils.GmailNotifier.sendStaffAccountRemovalHtml(target.getEmail(), target.getName(), reason.trim());
            } catch (Exception mailEx) {
                log("Failed to send staff account removal email", mailEx);
            }

            recordAudit(token, "STAFF_REMOVE", staffIdStr, "reason=" + reason.trim());

            JsonResponse.ok(response, "message", "Staff account removed and deactivation email sent.");
        } catch (Exception e) {
            e.printStackTrace();
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, e.getMessage());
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
     * Extracts a trimmed parameter value across JSON body, form body, and query parameters.
     */
    private String paramFromBody(HttpServletRequest request, JsonObject json,
            Map<String, String> form, String key) {
        String value = extractParam(request, json, form, key);
        return value != null ? value.trim() : null;
    }

    // ---------- Utility methods ----------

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
        return "admin".equalsIgnoreCase(role) || "manager".equalsIgnoreCase(role)
                || "staff".equalsIgnoreCase(role);
    }
}


