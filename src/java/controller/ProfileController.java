package controller;

import java.io.IOException;
import java.util.Map;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.google.gson.JsonObject;

import dao.StaffJpaController;
import dto.Staff;
import utils.AuthUtils;
import utils.HelperUtils;
import utils.JpaFactory;
import utils.JsonResponse;
import utils.PasswordUtils;
import utils.SessionManager;

/**
 * ProfileController — handles reading and updating the signed-in staff member's own profile &amp; password.
 *
 * <p>Endpoints:
 * <ul>
 *   <li>{@code GET /api/v1/me/profile} — retrieves the authenticated staff member's profile</li>
 *   <li>{@code PUT /api/v1/me/profile} — updates contact details (email and phone)</li>
 *   <li>{@code PUT /api/v1/me/password} — changes account password</li>
 * </ul></p>
 */
@WebServlet(name = "ProfileController", urlPatterns = { "/api/v1/me/profile", "/api/v1/me/password" })
public class ProfileController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;

    private final StaffJpaController staffDao = JpaFactory.get(StaffJpaController.class);
    private final SessionManager sessionManager = new SessionManager(JpaFactory.get(StaffJpaController.class));

    @Override
    protected String getAllowedMethods() {
        return "GET, PUT, OPTIONS";
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        HelperUtils.setCorsHeaders(response, getAllowedMethods());

        if (!"/api/v1/me/profile".equals(apiPath(request))) {
            JsonResponse.error(response, HttpServletResponse.SC_METHOD_NOT_ALLOWED, "Method not allowed.");
            return;
        }

        try {
            String staffIdStr = requireAuthenticatedStaffId(request, response);
            if (staffIdStr == null) return;

            Integer numericStaffId;
            try {
                numericStaffId = Integer.valueOf(staffIdStr);
            } catch (NumberFormatException e) {
                JsonResponse.send(response, HttpServletResponse.SC_UNAUTHORIZED, JsonResponse.obj("error", "Unauthorized"));
                return;
            }

            Staff staff = staffDao.findStaff(numericStaffId);
            if (staff == null) {
                JsonResponse.send(response, HttpServletResponse.SC_UNAUTHORIZED, JsonResponse.obj("error", "Unauthorized"));
                return;
            }

            String roleStr = staff.getRole() == null ? "" : staff.getRole().toLowerCase();
            JsonResponse.ok(response, "staff_id", String.valueOf(staff.getStaffId()),
                    "name", JsonResponse.str(staff.getName()), "role", roleStr,
                    "phone", JsonResponse.str(staff.getPhone()), "email", JsonResponse.str(staff.getEmail()));
        } catch (Exception e) {
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Server error loading profile.");
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        HelperUtils.setCorsHeaders(response, getAllowedMethods());

        String path = apiPath(request);
        if ("/api/v1/me/profile".equals(path)) {
            handleUpdateProfile(request, response);
        } else if ("/api/v1/me/password".equals(path)) {
            handleChangePassword(request, response);
        } else {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
        }
    }

    private void handleUpdateProfile(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            String staffIdStr = requireAuthenticatedStaffId(request, response);
            if (staffIdStr == null) return;

            Integer numericStaffId;
            try {
                numericStaffId = Integer.valueOf(staffIdStr);
            } catch (NumberFormatException e) {
                JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized");
                return;
            }

            String rawBody = readBody(request);
            JsonObject json = parseJsonObject(rawBody);
            Map<String, String> form = parseFormBody(rawBody);

            String email = extractParam(request, json, form, "email");
            String phone = extractParam(request, json, form, "phone");

            if (email == null || email.trim().isEmpty()) {
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Email is required.");
                return;
            }

            email = email.trim().toLowerCase();
            phone = phone == null ? "" : phone.trim();

            if (!email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid email format.");
                return;
            }

            if (staffDao.isEmailUsedByAnotherStaff(email, numericStaffId)) {
                JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                        "This email is already used by another account.");
                return;
            }

            boolean updated = staffDao.updateOwnContact(numericStaffId, phone, email);
            if (updated) {
                JsonResponse.ok(response, "message", "Account information updated successfully.");
            } else {
                JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Failed to update account information.");
            }
        } catch (Exception e) {
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Server error updating account information.");
        }
    }

    private void handleChangePassword(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            String staffIdStr = requireAuthenticatedStaffId(request, response);
            if (staffIdStr == null) return;

            Integer numericStaffId;
            try {
                numericStaffId = Integer.valueOf(staffIdStr);
            } catch (NumberFormatException e) {
                JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized");
                return;
            }

            String rawBody = readBody(request);
            JsonObject json = parseJsonObject(rawBody);
            Map<String, String> form = parseFormBody(rawBody);

            String oldPassword = extractParam(request, json, form, "oldPassword");
            String newPassword = extractParam(request, json, form, "newPassword");
            String confirmPassword = extractParam(request, json, form, "confirmPassword");

            if (oldPassword == null || oldPassword.trim().isEmpty()
                    || newPassword == null || newPassword.trim().isEmpty()
                    || confirmPassword == null || confirmPassword.trim().isEmpty()) {
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "All password fields are required.");
                return;
            }

            if (!newPassword.equals(confirmPassword)) {
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                        "New password and confirmation do not match.");
                return;
            }

            if (newPassword.trim().length() < 6) {
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                        "New password must be at least 6 characters.");
                return;
            }

            if (!staffDao.verifyPasswordByStaffId(numericStaffId, oldPassword.trim())) {
                JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED, "Current password is incorrect.");
                return;
            }

            String newHashedPassword = PasswordUtils.hash(newPassword.trim());
            boolean changed = staffDao.updatePasswordByStaffId(numericStaffId, newHashedPassword);
            if (changed) {
                JsonResponse.ok(response, "message", "Password changed successfully.");
            } else {
                JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Failed to change password.");
            }
        } catch (Exception e) {
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Server error changing password.");
        }
    }

    private String requireAuthenticatedStaffId(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        String token = AuthUtils.requireAuthenticated(request, response, sessionManager);
        if (token == null) return null;
        return sessionManager.getStaffIdByToken(token);
    }
}
