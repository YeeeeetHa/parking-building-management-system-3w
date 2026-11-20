package controller;

import java.io.IOException;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import utils.AuthUtils;
import utils.JpaFactory;
import utils.JsonResponse;
import constants.ParkingConstants;
import utils.SessionManager;
import utils.TokenProvider;

/**
 * TokenRefreshController — silently extends an active session without
 * requiring the user to re-enter credentials.
 *
 * <p>Endpoints:
 * <ul>
 *   <li>POST /api/v1/auth/refresh — validates the current token and issues a
 *       fresh token with a new expiry and cookie</li>
 * </ul></p>
 *
 * <p>The existing token is invalidated and replaced to prevent concurrent
 * session conflicts.  The response includes the new {@code access_token} and
 * sets an updated {@code SP_AUTH} cookie with a fresh Max-Age.</p>
 *
 * @author SmartParking Team
 */
@WebServlet(name = "TokenRefreshController", urlPatterns = {"/api/v1/auth/refresh"})
public class TokenRefreshController extends HttpServlet {

    private final SessionManager sessionManager = new SessionManager(JpaFactory.getStaffController());

    private static final String AUTH_COOKIE = ParkingConstants.AUTH_COOKIE;
    private static final int AUTH_COOKIE_MAX_AGE_SECONDS = ParkingConstants.AUTH_COOKIE_MAX_AGE_SECONDS;

    /**
     * Refreshes an active session token.
     *
     * <p>Reads the current token from the Bearer header, SP_AUTH cookie, or
     * {@code token} query parameter.  If the token is valid, a new token is
     * generated, the old one is invalidated, and the response carries the
     * fresh token and an updated cookie.</p>
     *
     * @param request  the HTTP request containing the current token
     * @param response the HTTP response receiving the new token and cookie
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        response.setHeader("Access-Control-Allow-Methods", "POST, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");

        try {
            String currentToken = AuthUtils.resolveToken(request);
            if (currentToken == null) {
                JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED, "No session token provided.");
                return;
            }

            String staffId = sessionManager.getStaffIdByToken(currentToken);
            if (staffId == null) {
                JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED, "Session expired or invalid.");
                return;
            }

            // Generate a fresh token and swap it in the session store
            String newToken = TokenProvider.generateNewToken();
            sessionManager.invalidateToken(currentToken);
            sessionManager.saveUserToken(staffId, newToken);

            // Set updated cookie
            setAuthCookie(response, request, newToken);

            JsonResponse.ok(response, "access_token", JsonResponse.str(newToken),
                    "staff_id", JsonResponse.str(staffId));
        } catch (Exception e) {
            getServletContext().log("Token refresh failed: " + e.getMessage(), e);
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to refresh session.");
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "POST, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    private void setAuthCookie(HttpServletResponse response, HttpServletRequest request, String token) {
        String path = request.getContextPath();
        if (path == null || path.isEmpty()) {
            path = "/";
        }
        String cookie = AUTH_COOKIE + "=" + token
                + "; Path=" + path
                + "; Max-Age=" + AUTH_COOKIE_MAX_AGE_SECONDS
                + "; HttpOnly; SameSite=Lax";
        if (request.isSecure()) {
            cookie += "; Secure";
        }
        response.addHeader("Set-Cookie", cookie);
    }
}
