package controller;

// Java standard library
import java.io.IOException;
import java.io.PrintWriter;
import java.util.UUID;

// Servlet API
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

// Project utilities
import utils.OtpStore;

/**
 * VerifyOtpController — verifies email OTP codes for password recovery.
 *
 * <p>Endpoints:
 * <ul>
 *   <li>POST /api/v1/auth/verify-otp — validates single-use OTP code and generates reset token</li>
 * </ul></p>
 *
 * @author SmartParking Team
 */
@WebServlet(name = "VerifyOtpController", urlPatterns = {"/api/v1/auth/verify-otp"})
public class VerifyOtpController extends HttpServlet {

    // ── HTTP Handlers ──────────────────────────────────────────────

    /**
     * Handles POST requests for verifying OTP codes.
     * What it does:
     * - Configures CORS and JSON response headers.
     * - Extracts `email` and `otp` parameter values.
     * - Validates that neither field is null or blank.
     * - Queries `OtpStore` to check the status of the OTP linked to the email address.
     * - Evaluates three possible verification states from OtpStore:
     *   1. `VALID`: The OTP is correct and active. Generates a unique secure UUID reset token, 
     *      stores it in OtpStore linked to the email for 10 minutes, and returns HTTP 200 with the `reset_token`.
     *   2. `EXPIRED`: The OTP was found but has expired. Returns HTTP 401.
     *   3. `INVALID`: The OTP is incorrect or doesn't match the record. Returns HTTP 401.
     *
     * @param request  the HTTP request containing email and otp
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
            String email = request.getParameter("email");
            String otp   = request.getParameter("otp");

            // Check if essential parameters are missing or blank
            if (email == null || otp == null || email.trim().isEmpty() || otp.trim().isEmpty()) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                out.print("{\"success\":false,\"message\":\"Email and OTP are required.\"}");
                return;
            }

            email = email.trim().toLowerCase();
            otp   = otp.trim();

            // Verify the OTP against OtpStore cached records
            OtpStore.VerifyResult result = OtpStore.verify(email, otp);

            // Handle the verification outcome
            switch (result) {
                case VALID:
                    // OTP matches: generate a single-use UUID token to authorize the password reset step
                    String resetToken = UUID.randomUUID().toString().replace("-", "");
                    // Store the reset token in memory with a 10-minute expiry window
                    OtpStore.storeResetToken(email, resetToken, 10);
                    
                    response.setStatus(HttpServletResponse.SC_OK);
                    out.print("{\"success\":true,\"reset_token\":\"" + resetToken + "\"}");
                    break;

                case EXPIRED:
                    // OTP is valid but timed out
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    out.print("{\"success\":false,\"message\":\"OTP has expired. Please request a new one.\"}");
                    break;

                case INVALID:
                default:
                    // OTP does not match
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    out.print("{\"success\":false,\"message\":\"Incorrect OTP. Please try again.\"}");
                    break;
            }
        } catch (Exception e) {
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            out.print("{\"success\":false,\"message\":\"Server error verifying OTP.\"}");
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