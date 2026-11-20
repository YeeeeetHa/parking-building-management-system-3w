package utils;

import constants.ParkingConstants;
import java.io.IOException;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * AuthUtils — handles authentication and role-based authorization for all
 * protected API endpoints.
 *
 * Every protected controller calls one of the {@code require*} methods at the
 * top of its handler. The token can come from three places (in order of
 * precedence):
 * <ol>
 *   <li>The {@code Authorization: Bearer ...} header</li>
 *   <li>The {@code SP_AUTH} cookie</li>
 *   <li>A {@code token} query parameter</li>
 * </ol>
 */
public final class AuthUtils {

    private AuthUtils() {}

    /**
     * Convenience alias for {@link #resolveToken(HttpServletRequest)}.
     *
     * @param request the HTTP request containing the token
     * @return the resolved token string, or null if none is present
     */
    public static String bearerToken(HttpServletRequest request) {
        return resolveToken(request);
    }

    /**
     * Resolves the authentication token from the request by checking the
     * Authorization header, the {@code SP_AUTH} cookie, and the {@code token}
     * query parameter.
     *
     * @param request the HTTP request to extract the token from
     * @return the token string, or null if no valid token was found
     */
    public static String resolveToken(HttpServletRequest request) {
        String bearerToken = authorizationHeaderToken(request);
        if (bearerToken != null) {
            return bearerToken;
        }

        String cookieToken = cookieToken(request);
        if (cookieToken != null) {
            return cookieToken;
        }

        return HelperUtils.trim(request.getParameter("token"));
    }

    private static String authorizationHeaderToken(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return null;
        }
        String token = authHeader.substring(7).trim();
        return token.isEmpty() ? null : token;
    }

    private static String cookieToken(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (ParkingConstants.AUTH_COOKIE.equals(cookie.getName())) {
                    String token = HelperUtils.trim(cookie.getValue());
                    return HelperUtils.blank(token) ? null : token;
                }
            }
        }
        return null;
    }

    /**
     * Requires the requester to hold one of the given roles, using a
     * {@link SessionManager} (JPA-backed) for token validation and role
     * resolution.
     *
     * @param request        the HTTP request containing the Authorization header
     * @param response       the HTTP response used to send a 401/403 error
     * @param sessionManager the session manager used to validate the token and
     *                       resolve the role
     * @param allowedRoles   one or more role names that are permitted
     * @return the valid token string if authorized, or null if unauthorized
     * @throws IOException if an I/O error occurs writing the response
     */
    public static String requireRole(HttpServletRequest request, HttpServletResponse response,
            SessionManager sessionManager, String... allowedRoles) throws IOException {
        String token = requireAuthenticated(request, response, sessionManager);
        if (token == null) {
            return null;
        }
        String role = sessionManager.getRoleByToken(token);
        if (!matches(role, allowedRoles)) {
            writeJson(response, HttpServletResponse.SC_FORBIDDEN, ParkingConstants.FORBIDDEN_JSON);
            return null;
        }
        return token;
    }

    /**
     * Requires any authenticated user regardless of role, using a
     * {@link SessionManager} (JPA-backed) for token validation.
     *
     * @param request        the HTTP request containing the Authorization header
     * @param response       the HTTP response used to send a 401 error
     * @param sessionManager the session manager used to validate the token
     * @return the valid token string if authenticated, or null if not
     * @throws IOException if an I/O error occurs writing the response
     */
    public static String requireAuthenticated(HttpServletRequest request, HttpServletResponse response,
            SessionManager sessionManager) throws IOException {
        String token = bearerToken(request);
        if (HelperUtils.blank(token) || !sessionManager.isValidToken(token)) {
            writeJson(response, HttpServletResponse.SC_UNAUTHORIZED, ParkingConstants.UNAUTHORIZED_JSON);
            return null;
        }
        return token;
    }

    private static boolean matches(String role, String... allowedRoles) {
        if (role == null) return false;
        for (String allowed : allowedRoles) {
            if (allowed != null && allowed.equalsIgnoreCase(role.trim())) return true;
        }
        return false;
    }

    private static void writeJson(HttpServletResponse response, int status, String json) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(json);
    }
}
