package controller;

import java.io.IOException;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.AuditlogJpaController;
import dao.StaffJpaController;
import utils.SessionManager;
import dto.Staff;

import utils.GoogleIdTokenVerifier;
import utils.HelperUtils;
import utils.JpaFactory;
import constants.ParkingConstants;
import utils.TokenProvider;

/**
 * Authenticates active staff accounts using verified Google ID tokens.
 *
 * <p>Endpoints: GET /api/v1/auth/google returns public Google-sign-in
 * configuration; POST /api/v1/auth/google verifies a credential and creates
 * the application's normal staff session.</p>
 *
 * @author SmartParking Team
 */
@WebServlet(name = "GoogleLoginAPIController", urlPatterns = { "/api/v1/auth/google" })
public class GoogleLoginAPIController extends BaseHttpServlet {

    private final StaffJpaController staffDao = JpaFactory.getStaffController();
    private final AuditlogJpaController auditlogDao = JpaFactory.getAuditlogController();
    private final SessionManager sessionStore = new SessionManager(JpaFactory.getStaffController());

    private static final long serialVersionUID = 1L;

    @Override
    protected String getAllowedMethods() {
        return "GET, POST, OPTIONS";
    }

    /**
     * Returns whether Google sign-in is configured and its public client ID.
     * What it does:
     * - Configures content type and CORS options.
     * - Retrieves the Google Client ID configured on the server.
     * - Responds with a JSON object stating whether Google Login is `enabled` (boolean) and the `clientId` value.
     * - If the Client ID is missing or misconfigured, it catches the runtime error and returns a 500 error response.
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
            // Check if client ID is configured in system environment variables or web.xml parameters
            String clientId = configuredClientId();
            response.getWriter().write("{\"enabled\":" + !clientId.isEmpty()
                    + ",\"clientId\":\"" + HelperUtils.escapeJson(clientId) + "\"}");
        } catch (RuntimeException exception) {
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load Google sign-in configuration.");
        }
    }

    /**
     * Verifies a Google credential and creates an application session for its linked staff account.
     * What it does:
     * - Performs CORS pre-configuration.
     * - Extracts the ID Token ("credential" parameter) sent by the frontend after a successful Google sign-in.
     * - Passes this credential to `GoogleIdTokenVerifier` to perform cryptographic RS256 signature verification, 
     *   checking expiration, issuer (accounts.google.com), audience (client ID), and email verification status.
     * - Extracts the verified email from the token and looks up an active staff member in the database.
     * - If the staff account doesn't exist or is not active, it aborts and returns HTTP 403 Forbidden.
     * - If successful:
     *   1. Generates an application-level access token.
     *   2. Saves the token in SessionManager.
     *   3. Sets the HttpOnly authentication cookie (SP_AUTH) in the response.
     *   4. Responds with HTTP 200 and the staff session details.
     *
     * @param request the request containing the Google credential
     * @param response the JSON response
     * @throws ServletException if servlet processing fails
     * @throws IOException if writing the response fails
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        try {
            // 1. Verify the authenticity of the Google ID Token (JWT) sent by the client
            GoogleIdTokenVerifier.VerifiedIdentity identity = GoogleIdTokenVerifier.verify(
                    request.getParameter("credential"), configuredClientId());
            
            // 2. Fetch the corresponding active Staff account using the email verified by Google
            Staff staff = staffDao.findActiveStaffByEmail(identity.getEmail());
            if (staff == null) {
                // Deny login if the email is not registered, or if the staff status is set to 'inactive'
                writeError(response, HttpServletResponse.SC_FORBIDDEN,
                        "This Google email is not linked to an active staff account.");
                return;
            }
            
            // 3. Generate a secure custom application token for the staff session
            String accessToken = TokenProvider.generateNewToken();
            sessionStore.saveUserToken(String.valueOf(staff.getStaffId()), accessToken);
            
            // 4. Attach session cookie to the response
            setAuthCookie(request, response, accessToken);
            
            // Log audit trail for successful Google login
            String roleStr = staff.getRole() == null ? "" : staff.getRole().toLowerCase();
            try {
                auditlogDao.record(staff.getStaffId(), "LOGIN", "Staff", String.valueOf(staff.getStaffId()), "google_login=true;role=" + roleStr);
            } catch (Exception auditEx) {
                log("Audit logging failed during Google login: " + auditEx.getMessage(), auditEx);
            }
            
            // 5. Respond with success state and account roles
            response.getWriter().write("{\"success\":true,\"access_token\":\"" + HelperUtils.escapeJson(accessToken)
                    + "\",\"staff_id\":\"" + staff.getStaffId() + "\",\"name\":\""
                    + HelperUtils.escapeJson(staff.getName()) + "\",\"role\":\"" + HelperUtils.escapeJson(staff.getRole()) + "\"}");
        } catch (IllegalStateException exception) {
            writeError(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE, "Google sign-in is not configured.");
        } catch (SecurityException exception) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Google sign-in could not be verified.");
        } catch (Exception exception) {
            log("Unable to complete Google sign-in.", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to complete Google sign-in.");
        }
    }

    /**
     * Resolves the configured Google OAuth client ID.
     *
     * @return the configured client ID, or an empty string
     */
    private String configuredClientId() {
        String clientId = getServletContext().getInitParameter(ParkingConstants.GOOGLE_CLIENT_ID_VAR);
        return clientId == null || clientId.trim().isEmpty()
                ? GoogleIdTokenVerifier.configuredClientId() : clientId.trim();
    }

    /**
     * Adds the application authentication cookie to a successful login response.
     *
     * @param request the request used to resolve path and transport security
     * @param response the response receiving the cookie
     * @param token the generated access token
     */
    private void setAuthCookie(HttpServletRequest request, HttpServletResponse response, String token) {
        String path = request.getContextPath();
        path = path == null || path.isEmpty() ? "/" : path;
        String cookie = ParkingConstants.AUTH_COOKIE + "=" + token + "; Path=" + path
                + "; Max-Age=" + ParkingConstants.AUTH_COOKIE_MAX_AGE_SECONDS + "; HttpOnly; SameSite=Lax";
        response.addHeader("Set-Cookie", request.isSecure() ? cookie + "; Secure" : cookie);
    }
}
