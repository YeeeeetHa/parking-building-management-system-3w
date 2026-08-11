package controller;

// Java standard library
import java.io.IOException;
import java.util.Scanner;

// Servlet API
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

// Project DAO / DTO
import dao.AuditlogJpaController;
import dao.StaffJpaController;
import dto.Staff;

// Project utilities
import utils.InputValidator;
import utils.JpaFactory;
import constants.ParkingConstants;
import utils.RateLimiter;
import utils.SessionManager;
import utils.TokenProvider;

/**
 * LoginAPIController — handles user authentication and session token generation.
 *
 * <p>Endpoints:
 * <ul>
 *   <li>POST /api/v1/auth/login — authenticates staff member credentials and sets auth cookie</li>
 * </ul></p>
 *
 * @author SmartParking Team
 */
@WebServlet(name = "LoginAPIController", urlPatterns = {"/api/v1/auth/login"})
public class LoginAPIController extends HttpServlet {

    // DAO / Service fields
    private final StaffJpaController staffDao = JpaFactory.getStaffController();
    private final AuditlogJpaController auditlogDao = JpaFactory.getAuditlogController();
    private final SessionManager sessionManager = new SessionManager(JpaFactory.getStaffController());

    // Constants
    private static final String AUTH_COOKIE = ParkingConstants.AUTH_COOKIE;
    private static final int AUTH_COOKIE_MAX_AGE_SECONDS = ParkingConstants.AUTH_COOKIE_MAX_AGE_SECONDS;

    // ── HTTP Handlers ──────────────────────────────────────────────

    /**
     * Handles POST requests for staff authentication.
     * What it does:
     * - Configures CORS headers to allow cross-origin requests.
     * - Enforces IP-based rate limiting to throttle brute-force attempts (HTTP 429).
     * - Extracts the identifier (phone number, email, or name) and password from either request form parameters or raw JSON request body.
     * - Validates the input format using InputValidator.
     * - Verifies the credentials against the database using StaffJpaController.
     * - If authentication succeeds:
     *   1. Generates a cryptographically secure 256-bit access token.
     *   2. Saves the token in the session manager linked to the staff ID.
     *   3. Sets an HttpOnly, SameSite=Lax authentication cookie (SP_AUTH).
     *   4. Records a successful "LOGIN" event in the audit log.
     *   5. Resets the failed-attempt counter and clears any lockout timer.
     *   6. Returns HTTP 200 with access token, staff ID, name, and role.
     * - If authentication fails:
     *   1. Checks if the account is temporarily locked due to repeated failures — returns HTTP 403 and logs "LOGIN_LOCKED".
     *   2. Checks if the account is "inactive" — returns HTTP 403 and logs "LOGIN_BLOCKED".
     *   3. Otherwise, increments failed-attempt counter (triggers lockout at threshold), logs "LOGIN_FAILED", and returns HTTP 401.
     *
     * @param request  the HTTP request containing credentials (form parameters or JSON)
     * @param response the HTTP response used to write the JSON result and set cookie
     * @throws ServletException if a servlet-specific error occurs
     * @throws IOException      if an I/O error occurs
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        // Set content type and CORS headers to allow requests from the Vite frontend port
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "POST, GET, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        request.setCharacterEncoding("UTF-8");

        // IP-based rate limit to throttle brute-force login attempts
        if (RateLimiter.getInstance().isRateLimited(getClientIp(request), null, null)) {
            response.setStatus(429); // HTTP 429 Too Many Requests
            response.getWriter().print("{\"success\":false,\"error\":\"RATE_LIMIT_EXCEEDED\",\"message\":\"Too many login attempts. Please wait a moment and try again.\"}");
            return;
        }

        try {
            // Attempt to retrieve credentials from URL-encoded form parameters
            String name = request.getParameter("name");
            String password = request.getParameter("password");

            // Fallback: If parameters are null, attempt to parse credentials from raw JSON request payload
            if (name == null || password == null) {
                String body;
                try (Scanner scanner = new Scanner(request.getInputStream(), "UTF-8")) {
                    body = scanner.useDelimiter("\\A").hasNext() ? scanner.next() : "";
                }
                name = extractJsonValue(body, "name");
                password = extractJsonValue(body, "password");
            }

            // Validate that parameters are not null and fall within length and character constraints
            if (name == null || password == null ||
                !InputValidator.isValidLoginInput(name, 100) ||
                !InputValidator.isValidLoginInput(password, 30)) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                response.getWriter().print("{\"success\":false,\"message\":\"Input contains invalid characters.\"}");
                return;
            }

            // Verify credentials against stored hashes/passwords in the database
            Staff authenticatedStaff = staffDao.verifyCredentials(name, password);
            if (authenticatedStaff != null) {
                // Success: generate a secure session token and associate it with the authenticated staff member
                String accessToken = TokenProvider.generateNewToken();
                String staffIdStr = String.valueOf(authenticatedStaff.getStaffId());

                // Persist the token to SessionManager/Cache
                sessionManager.saveUserToken(staffIdStr, accessToken);
                // Set HttpOnly cookie for session tracking
                setAuthCookie(response, request, accessToken);

                // Log audit trail for successful login
                String roleStr = authenticatedStaff.getRole() == null ? "" : authenticatedStaff.getRole().toLowerCase();
                try {
                    auditlogDao.record(authenticatedStaff.getStaffId(), "LOGIN", "Staff", staffIdStr, "role=" + roleStr);
                } catch (Exception auditEx) {
                    getServletContext().log("Audit logging failed during login: " + auditEx.getMessage(), auditEx);
                }

                // Reset failed-attempt counter and clear any lockout timer
                try {
                    staffDao.resetFailedAttempts(authenticatedStaff);
                } catch (Exception resetEx) {
                    getServletContext().log("Failed to reset login attempts: " + resetEx.getMessage(), resetEx);
                }

                // Respond with success state and account info
                response.setStatus(HttpServletResponse.SC_OK);
                String jsonResponse = String.format(
                    "{\"success\":true,\"access_token\":\"%s\",\"staff_id\":\"%s\",\"name\":\"%s\",\"role\":\"%s\"}",
                    accessToken,
                    staffIdStr,
                    authenticatedStaff.getName().replace("\"", "\\\""),
                    roleStr
                );
                response.getWriter().print(jsonResponse);
            } else {
                // Failure: Determine if the account is locked, inactive, or credentials are simply incorrect
                String credentialStatus = staffDao.getStatusForValidCredentials(name, password);
                if (credentialStatus != null && "locked".equalsIgnoreCase(credentialStatus)) {
                    // Log audit trail for locked account login attempt
                    try {
                        auditlogDao.record(null, "LOGIN_LOCKED", "Staff", null,
                                "name=" + safeAuditValue(name) + ", status=locked");
                    } catch (Exception auditEx) {
                        getServletContext().log("Audit logging failed for locked login", auditEx);
                    }
                    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    response.getWriter().print("{\"success\":false,\"message\":\"Account temporarily locked due to too many failed attempts. Please try again later.\"}");
                    return;
                }
                if (credentialStatus != null && "inactive".equalsIgnoreCase(credentialStatus)) {
                    // Log audit trail for blocked inactive account login attempt
                    try {
                        auditlogDao.record(null, "LOGIN_BLOCKED", "Staff", null,
                                "name=" + safeAuditValue(name) + ", status=inactive");
                    } catch (Exception auditEx) {
                        getServletContext().log("Audit logging failed for blocked login", auditEx);
                    }
                    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    response.getWriter().print("{\"success\":false,\"message\":\"Account is Inactive\"}");
                    return;
                }
                
                // Record failed attempt for lockout tracking (only when a unique account is matched)
                try {
                    staffDao.recordFailedLoginAttempt(name);
                } catch (Exception failEx) {
                    getServletContext().log("Failed to record login attempt: " + failEx.getMessage(), failEx);
                }

                // Log failed login audit trail for invalid username/password
                try {
                    auditlogDao.record(null, "LOGIN_FAILED", "Staff", null, "name=" + safeAuditValue(name));
                } catch (Exception auditEx) {
                    getServletContext().log("Audit logging failed for failed login", auditEx);
                }
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.getWriter().print("{\"success\":false,\"message\":\"Invalid credentials.\"}");
            }
        } catch (Exception e) {
            getServletContext().log("Authentication handler exception: " + e.getMessage(), e);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().print("{\"success\":false,\"message\":\"Server error during authentication.\"}");
        }
    }

    /**
     * Handles CORS preflight OPTIONS requests.
     * What it does:
     * - Returns a 200 OK status with response headers that authorize cross-origin POST, GET, and OPTIONS requests.
     *
     * @param request  the HTTP request
     * @param response the HTTP response with CORS headers set
     */
    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "POST, GET, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    // ── Private Helper Methods ─────────────────────────────────────

    /**
     * Sets the authentication cookie on the HTTP response header.
     *
     * @param response the HTTP response
     * @param request  the HTTP request used to resolve context path and security
     * @param token    the session token string
     */
    private void setAuthCookie(HttpServletResponse response, HttpServletRequest request, String token) {
        String path = request.getContextPath();
        if (path == null || path.isEmpty()) {
            path = "/";
        }
        String cookie = AUTH_COOKIE + "=" + token
                + "; Path=" + path
                + "; Max-Age=" + AUTH_COOKIE_MAX_AGE_SECONDS
                + "; HttpOnly; SameSite=Strict";
        if (request.isSecure()) {
            cookie += "; Secure";
        }
        response.addHeader("Set-Cookie", cookie);
    }

    /**
     * Sanitizes strings for audit logging details.
     *
     * @param value the raw string value
     * @return the sanitized string truncated to 100 characters max
     */
    private String safeAuditValue(String value) {
        if (value == null) return "";
        String clean = value.replace("\r", " ").replace("\n", " ").trim();
        return clean.length() > 100 ? clean.substring(0, 100) : clean;
    }

    /**
     * Extracts a string field value from a simple JSON string representation.
     *
     * @param json the raw JSON string
     * @param key  the JSON property key to search for
     * @return the extracted string value, or {@code null} if not found
     */
    private String extractJsonValue(String json, String key) {
        try {
            int keyIdx = json.indexOf("\"" + key + "\"");
            if (keyIdx == -1) return null;
            int colonIdx = json.indexOf(":", keyIdx);
            int startQuote = json.indexOf("\"", colonIdx);
            int endQuote = json.indexOf("\"", startQuote + 1);
            return json.substring(startQuote + 1, endQuote).trim();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Resolves the client IP address from the request, respecting common
     * reverse-proxy headers (X-Forwarded-For, X-Real-IP).
     *
     * @param request the HTTP request
     * @return the client IP address, defaulting to 127.0.0.1 for localhost
     */
    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.trim().isEmpty()) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.trim().isEmpty()) {
            ip = request.getRemoteAddr();
        }
        if (ip == null || ip.trim().isEmpty() || "0:0:0:0:0:0:0:1".equals(ip) || "::1".equals(ip)) {
            return "127.0.0.1";
        }
        int comma = ip.indexOf(',');
        return (comma >= 0 ? ip.substring(0, comma) : ip).trim();
    }
}
