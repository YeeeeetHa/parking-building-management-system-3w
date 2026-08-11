package controller;

// Java standard library
import java.io.IOException;

// Servlet API
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

// Project DAO / DTO
import dao.StaffJpaController;
import dto.Staff;

// Project utilities
import utils.AuthUtils;
import utils.JpaFactory;
import utils.PasswordUtils;
import utils.SessionManager;

/**
 * ProfileController — handles reading and updating staff member profile and credentials.
 *
 * <p>Endpoints:
 * <ul>
 *   <li>GET /api/v1/admin/profile — retrieves the profile details of the authenticated staff member</li>
 *   <li>POST /api/v1/admin/profile — updates contact details (email and phone)</li>
 *   <li>PUT /api/v1/admin/profile — changes account password</li>
 * </ul></p>
 *
 * @author SmartParking Team
 */
@WebServlet(name = "ProfileController", urlPatterns = {"/api/v1/admin/profile"})
public class ProfileController extends HttpServlet {

    // DAO / Service fields
    private final StaffJpaController staffDao = JpaFactory.getStaffController();
    private final SessionManager sessionManager = new SessionManager(JpaFactory.getStaffController());

    // ── HTTP Handlers ──────────────────────────────────────────────

    /**
     * Handles GET requests to retrieve the profile of the currently logged-in staff.
     * What it does:
     * - Checks user authorization by resolving the token from the request cookie/header.
     * - Extracts the numeric staff ID from the valid token session.
     * - Queries the database via StaffJpaController to load the staff's profile details.
     * - Returns HTTP 200 with a JSON representation of the staff ID, name, role, phone, and email.
     * - If authentication fails or the session is invalid, returns HTTP 401 Unauthorized.
     *
     * @param request  the HTTP request
     * @param response the HTTP response used to write the JSON profile
     * @throws ServletException if a servlet-specific error occurs
     * @throws IOException      if an I/O error occurs
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");

        try {
            // Require valid authentication and get the logged-in staff ID
            String staffIdStr = requireAuthenticatedStaffId(request, response);
            if (staffIdStr == null) {
                // If not authenticated, requireAuthenticatedStaffId already responded with HTTP 401
                return;
            }

            Integer numericStaffId;
            try {
                numericStaffId = Integer.valueOf(staffIdStr);
            } catch (NumberFormatException e) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.getWriter().write("{\"error\":\"Unauthorized\"}");
                return;
            }

            // Find the staff details in the database
            Staff staff = staffDao.findStaff(numericStaffId);
            if (staff == null) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.getWriter().write("{\"error\":\"Unauthorized\"}");
                return;
            }

            String roleStr = staff.getRole() == null ? "" : esc(staff.getRole().toLowerCase());

            // Build and return the JSON profile payload
            StringBuilder json = new StringBuilder();
            json.append("{");
            json.append("\"success\":true,");
            json.append("\"staff_id\":\"").append(esc(String.valueOf(staff.getStaffId()))).append("\",");
            json.append("\"name\":\"").append(esc(staff.getName())).append("\",");
            json.append("\"role\":\"").append(roleStr).append("\",");
            json.append("\"phone\":\"").append(esc(staff.getPhone())).append("\",");
            json.append("\"email\":\"").append(esc(staff.getEmail())).append("\"");
            json.append("}");
            response.setStatus(HttpServletResponse.SC_OK);
            response.getWriter().write(json.toString());
        } catch (Exception e) {
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().write("{\"success\":false,\"message\":\"Server error loading profile.\"}");
        }
    }

    /**
     * Handles POST requests to update the staff's contact information (email and phone).
     * What it does:
     * - Verifies session authentication.
     * - Extracts the new `email` and `phone` parameters.
     * - Validates the email parameter is present and matches general email regex constraints.
     * - Verifies that the new email address is not already claimed by a different staff member in the DB.
     * - Updates the contact details in the database using StaffJpaController.
     * - Returns HTTP 200 on success. If conflict occurs (duplicate email), returns HTTP 409.
     *
     * @param request  the HTTP request containing the new email and phone
     * @param response the HTTP response used to write the JSON result
     * @throws ServletException if a servlet-specific error occurs
     * @throws IOException      if an I/O error occurs
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");

        try {
            // Require valid authentication
            String staffIdStr = requireAuthenticatedStaffId(request, response);
            if (staffIdStr == null) {
                return;
            }

            Integer numericStaffId;
            try {
                numericStaffId = Integer.valueOf(staffIdStr);
            } catch (NumberFormatException e) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.getWriter().write("{\"success\":false,\"message\":\"Unauthorized\"}");
                return;
            }

            String email = request.getParameter("email");
            String phone = request.getParameter("phone");

            // Ensure email parameter is specified
            if (email == null || email.trim().isEmpty()) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                response.getWriter().write("{\"success\":false,\"message\":\"Email is required.\"}");
                return;
            }

            email = email.trim().toLowerCase();
            phone = phone == null ? "" : phone.trim();

            // Validate format constraints
            if (!email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                response.getWriter().write("{\"success\":false,\"message\":\"Invalid email format.\"}");
                return;
            }

            // Conflict check: Make sure no other user is already using this email
            if (staffDao.isEmailUsedByAnotherStaff(email, numericStaffId)) {
                response.setStatus(HttpServletResponse.SC_CONFLICT);
                response.getWriter().write("{\"success\":false,\"message\":\"This email is already used by another account.\"}");
                return;
            }

            // Commit the updated contact details to database
            boolean updated = staffDao.updateOwnContact(numericStaffId, phone, email);
            if (updated) {
                response.setStatus(HttpServletResponse.SC_OK);
                response.getWriter().write("{\"success\":true,\"message\":\"Account information updated successfully.\"}");
            } else {
                response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                response.getWriter().write("{\"success\":false,\"message\":\"Failed to update account information.\"}");
            }
        } catch (Exception e) {
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().write("{\"success\":false,\"message\":\"Server error updating account information.\"}");
        }
    }

    /**
     * Handles PUT requests to change the staff's password.
     * What it does:
     * - Verifies session authentication.
     * - Extracts `oldPassword`, `newPassword`, and `confirmPassword` from the HTTP PUT payload parameters.
     * - Validates that all fields are supplied, match, and that the new password meets the 6-character length minimum.
     * - Calls StaffJpaController to verify that the `oldPassword` matches the current stored credential.
     * - Hashes the new password via PasswordUtils and commits the updated hash to the database.
     * - Returns HTTP 200 on success. If the current password check fails, returns HTTP 401.
     *
     * @param request  the HTTP request containing the old and new passwords
     * @param response the HTTP response used to write the JSON result
     * @throws ServletException if a servlet-specific error occurs
     * @throws IOException      if an I/O error occurs
     */
    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");

        try {
            // Require valid authentication
            String staffIdStr = requireAuthenticatedStaffId(request, response);
            if (staffIdStr == null) {
                return;
            }

            Integer numericStaffId;
            try {
                numericStaffId = Integer.valueOf(staffIdStr);
            } catch (NumberFormatException e) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.getWriter().write("{\"success\":false,\"message\":\"Unauthorized\"}");
                return;
            }

            // Extract password modification parameters
            String oldPassword = request.getParameter("oldPassword");
            String newPassword = request.getParameter("newPassword");
            String confirmPassword = request.getParameter("confirmPassword");

            // Validate that all fields are supplied
            if (oldPassword == null || oldPassword.trim().isEmpty()
                    || newPassword == null || newPassword.trim().isEmpty()
                    || confirmPassword == null || confirmPassword.trim().isEmpty()) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                response.getWriter().write("{\"success\":false,\"message\":\"All password fields are required.\"}");
                return;
            }

            // Ensure new password and confirm password fields match
            if (!newPassword.equals(confirmPassword)) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                response.getWriter().write("{\"success\":false,\"message\":\"New password and confirmation do not match.\"}");
                return;
            }

            // Validate password length constraints
            if (newPassword.trim().length() < 6) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                response.getWriter().write("{\"success\":false,\"message\":\"New password must be at least 6 characters.\"}");
                return;
            }

            // Verify current password is correct before allowing change
            if (!staffDao.verifyPasswordByStaffId(numericStaffId, oldPassword.trim())) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.getWriter().write("{\"success\":false,\"message\":\"Current password is incorrect.\"}");
                return;
            }

            // Hash the new password and update in database
            String newHashedPassword = PasswordUtils.hash(newPassword.trim());
            boolean changed = staffDao.updatePasswordByStaffId(numericStaffId, newHashedPassword);
            if (changed) {
                response.setStatus(HttpServletResponse.SC_OK);
                response.getWriter().write("{\"success\":true,\"message\":\"Password changed successfully.\"}");
            } else {
                response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                response.getWriter().write("{\"success\":false,\"message\":\"Failed to change password.\"}");
            }
        } catch (Exception e) {
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().write("{\"success\":false,\"message\":\"Server error changing password.\"}");
        }
    }

    /**
     * Handles OPTIONS requests for CORS preflight checks.
     *
     * @param request  the HTTP request
     * @param response the HTTP response to set CORS headers on
     */
    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    // ── Private Helper Methods ─────────────────────────────────────

    /**
     * Escapes special characters in a string to be safely included in JSON.
     *
     * @param value the string to escape
     * @return the escaped string, or an empty string if null
     */
    private String esc(String value) {
        return value == null ? "" : value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "");
    }

    /**
     * Checks if the user is authenticated, and returns their staff ID.
     *
     * @param request  the HTTP request
     * @param response the HTTP response
     * @return the staff ID if authenticated, or null if unauthorized
     * @throws IOException if an I/O error occurs
     */
    private String requireAuthenticatedStaffId(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = AuthUtils.requireAuthenticated(request, response, sessionManager);
        if (token == null) return null;
        return sessionManager.getStaffIdByToken(token);
    }
}
