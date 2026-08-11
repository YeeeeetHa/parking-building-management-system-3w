package controller;

import java.io.IOException;
import java.security.SecureRandom;
import java.util.Locale;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.StaffJpaController;
import dto.Staff;

import utils.GmailNotifier;
import utils.JpaFactory;
import utils.OtpStore;

/**
 * Sends a password-reset OTP to an active staff email address.
 *
 * <p>Endpoints:
 * <ul><li>POST /api/v1/auth/forgot-password - validates an email and sends an OTP</li></ul></p>
 *
 * @author SmartParking Team
 */
@WebServlet(name = "ForgotPasswordController", urlPatterns = { "/api/v1/auth/forgot-password" })
public class ForgotPasswordController extends BaseHttpServlet {

    private final StaffJpaController staffDao = JpaFactory.getStaffController();

    private static final long serialVersionUID = 1L;
    private static final SecureRandom OTP_RANDOM = new SecureRandom();
    private static final int OTP_EXPIRY_SECONDS = 10;

    // CORS configuration

    @Override
    protected String getAllowedMethods() {
        return "POST, OPTIONS";
    }

    // HTTP handlers

    /**
     * Validates a staff email address, creates an OTP, and sends it by email.
     * What it does:
     * - Sanitizes/normalizes the incoming email parameter.
     * - Validates that the email is well-formed.
     * - Checks the database to find an active staff member associated with the email.
     * - Generates a secure, 6-digit numeric One-Time Password (OTP).
     * - Dispatches the OTP to the user's email via Gmail SMTP using JavaMail STARTTLS.
     * - Caches the OTP temporarily in OtpStore (in-memory, expiring in 10 seconds).
     * - Responds with HTTP 200 on success. If SMTP fails or the account is missing, returns appropriate error responses (e.g. 503 or 404).
     *
     * @param request the request containing the email
     * @param response the JSON response
     * @throws ServletException if servlet processing fails
     * @throws IOException if writing the response fails
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        try {
            // Normalize email to lowercase and trim surrounding whitespace
            String email = normalizeEmail(request.getParameter("email"));
            String name  = request.getParameter("name");
            
            // Validate name is not null or blank
            if (name == null || name.trim().isEmpty()) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Username is required.");
                return;
            }
            name = name.trim();

            // Validate email format matches standard regex pattern
            if (!isValidEmail(email)) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid email address.");
                return;
            }
            
            // Check if there is an active staff account tied to both name and email
            Staff staff = staffDao.findActiveStaffByNameAndEmail(name, email);

            if (staff == null) {
                // Return 404 if no active staff matches the specified name and email
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Account with specified username and email not found.");
                return;
            }
            
            // Generate a random cryptographically secure 6-digit OTP
            String otp = generateOtp();
            
            // Log the generated OTP for development and debugging purposes
            log("[DEVELOPMENT] Generated OTP for " + email + " is: " + otp);
            System.out.println("[DEVELOPMENT] Generated OTP for " + email + " is: " + otp);
            
            // Dispatch the OTP email using Gmail SMTP configurations
            if (!GmailNotifier.sendPasswordResetOtp(email, staff.getName(), otp)) {
                // If SMTP fails, notify the client. In local/demo mode, this requires SMTP credentials to be set up.
                writeError(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                        "OTP email could not be sent. Check SMTP configuration and try again.");
                return;
            }
            
            // Store the generated OTP inside OtpStore linked to the email with a 10-second expiration
            OtpStore.store(email, otp, OTP_EXPIRY_SECONDS);
            
            // Respond with success
            response.setStatus(HttpServletResponse.SC_OK);
            response.getWriter().print("{\"success\":true,\"message\":\"OTP sent.\"}");
        } catch (RuntimeException exception) {
            log("Unable to process password reset request.", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Server error.");
        }
    }

    // Response and validation helpers

    /**
     * Generates a six-digit numeric OTP.
     *
     * @return the generated OTP
     */
    private String generateOtp() {
        return String.valueOf(100000 + OTP_RANDOM.nextInt(900000));
    }

    /**
     * Normalizes an email address for database and OTP-store lookups.
     *
     * @param email the raw request email
     * @return the normalized email, or an empty string
     */
    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * Checks whether an email has a basic valid form.
     *
     * @param email the normalized email
     * @return {@code true} for a valid email form
     */
    private boolean isValidEmail(String email) {
        return email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    }
}
