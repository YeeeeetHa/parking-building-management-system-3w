package controller;

// Java standard library
import java.io.IOException;
import java.io.PrintWriter;

// Servlet API
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

// Project DAO / DTO
import dao.StaffJpaController;

// Project utilities
import utils.JpaFactory;
import utils.OtpStore;
import utils.PasswordUtils;

/**
 * ResetPasswordController — handles password reset after OTP verification.
 *
 * <p>Endpoints:
 * <ul>
 *   <li>POST /api/v1/auth/reset-password — updates password for staff using valid reset token</li>
 * </ul></p>
 *
 * @author SmartParking Team
 */
@WebServlet(name = "ResetPasswordController", urlPatterns = {"/api/v1/auth/reset-password"})
public class ResetPasswordController extends HttpServlet {

    // DAO / Service fields
    private final StaffJpaController staffDao = JpaFactory.getStaffController();

    // ── HTTP Handlers ──────────────────────────────────────────────

    /**
     * Handles POST requests for resetting a user's password.
     * What it does:
     * - Configures CORS and JSON response headers.
     * - Extracts `email`, `token` (the temporary reset token from OTP verification), and `newPassword` parameters.
     * - Validates that all fields are supplied and that the new password is at least 6 characters.
     * - Calls `OtpStore.verifyResetToken(email, token)` to verify that this reset action has been authorized 
     *   by a valid OTP verification step within the last 10 minutes.
     * - Hashes the new password using `PasswordUtils.hash` (PBKDF2-HMAC-SHA256).
     * - Updates the password for the staff record in the database using StaffJpaController.
     * - If successful:
     *   1. Invalidates the temporary reset token to prevent reuse.
     *   2. Returns HTTP 200 with a success JSON message.
     * - If staff account is not found or token is invalid, returns appropriate HTTP error statuses (e.g. 401 or 404).
     *
     * @param request  the HTTP request containing email, token, and newPassword
     * @param response the HTTP response used to write the JSON result
     * @throws ServletException if a servlet-specific error occurs
     * @throws IOException      if an I/O error occurs
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "POST, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        PrintWriter out = response.getWriter();

        try {
            // Extract HTTP parameters
            String email       = request.getParameter("email");
            String token       = request.getParameter("token");
            String newPassword = request.getParameter("newPassword");

            // Ensure all input parameters are present and not blank
            if (email == null || token == null || newPassword == null ||
                email.trim().isEmpty() || token.trim().isEmpty() || newPassword.trim().isEmpty()) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                out.print("{\"success\":false,\"message\":\"All fields are required.\"}");
                return;
            }

            // Enforce minimum password length rules
            if (newPassword.trim().length() < 6) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                out.print("{\"success\":false,\"message\":\"Password must be at least 6 characters.\"}");
                return;
            }

            email = email.trim().toLowerCase();
            token = token.trim();

            // Verify that the reset token matches the memory record generated during VerifyOtpController step
            if (!OtpStore.verifyResetToken(email, token)) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                out.print("{\"success\":false,\"message\":\"Invalid or expired reset token. Please start over.\"}");
                return;
            }

            // Hash the password with the cryptographically secure PBKDF2 algorithm
            String hashedPassword = PasswordUtils.hash(newPassword.trim());
            // Commit the new hashed password to the database
            boolean updated = staffDao.updatePasswordByEmail(email, hashedPassword);

            if (updated) {
                // Success: clean up the reset token in memory to prevent reuse
                OtpStore.invalidateResetToken(email);
                response.setStatus(HttpServletResponse.SC_OK);
                out.print("{\"success\":true,\"message\":\"Password updated successfully.\"}");
            } else {
                // If update returned false (e.g. account deleted in the interim)
                response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                out.print("{\"success\":false,\"message\":\"Staff account not found.\"}");
            }
        } catch (Exception e) {
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            out.print("{\"success\":false,\"message\":\"Server error updating password.\"}");
        }
    }

    /**
     * Handles CORS preflight OPTIONS requests.
     *
     * @param request  the HTTP request
     * @param response the HTTP response with CORS headers set
     */
    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "POST, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }
}
