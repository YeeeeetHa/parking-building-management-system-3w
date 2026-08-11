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
 * If both a Bearer header and a cookie are present they must match, otherwise
 * the request is treated as unauthenticated.
 */
public final class AuthUtils {
    // Moved to ParkingConstants — kept here as references for clarity
    private static final String AUTH_COOKIE = ParkingConstants.AUTH_COOKIE;
    private static final String UNAUTHORIZED_JSON = ParkingConstants.UNAUTHORIZED_JSON;
    private static final String FORBIDDEN_JSON = ParkingConstants.FORBIDDEN_JSON;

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
     * query parameter. If both a header token and a cookie token are present
     * but do not match, null is returned (security measure against token
     * confusion).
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

        String token = request.getParameter("token");
        return token == null ? null : token.trim();
    }

    /**
     * Extracts the Bearer token from the {@code Authorization} header.
     *
     * @param request the HTTP request to inspect
     * @return the token after the "Bearer " prefix, or null if the header is
     *         missing or empty
     */
    private static String authorizationHeaderToken(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return null;
        }
        String token = authHeader.substring(7).trim();
        return token.isEmpty() ? null : token;
    }

    /**
     * Extracts the token from the {@code SP_AUTH} cookie.
     *
     * @param request the HTTP request containing the cookies
     * @return the cookie value, or null if the cookie is not present or empty
     */
    private static String cookieToken(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (AUTH_COOKIE.equals(cookie.getName())) {
                    String token = cookie.getValue();
                    if (token == null) {
                        return null;
                    }
                    token = token.trim();
                    return token.isEmpty() ? null : token;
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
        String token = bearerToken(request);
        if (token == null || token.isEmpty()) {
            writeJson(response, HttpServletResponse.SC_UNAUTHORIZED, UNAUTHORIZED_JSON);
            return null;
        }
        if (!sessionManager.isValidToken(token)) {
            writeJson(response, HttpServletResponse.SC_UNAUTHORIZED, UNAUTHORIZED_JSON);
            return null;
        }
        String role = sessionManager.getRoleByToken(token);
        if (!matches(role, allowedRoles)) {
            writeJson(response, HttpServletResponse.SC_FORBIDDEN, FORBIDDEN_JSON);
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
        if (token == null || token.isEmpty()) {
            writeJson(response, HttpServletResponse.SC_UNAUTHORIZED, UNAUTHORIZED_JSON);
            return null;
        }
        if (!sessionManager.isValidToken(token)) {
            writeJson(response, HttpServletResponse.SC_UNAUTHORIZED, UNAUTHORIZED_JSON);
            return null;
        }
        return token;
    }

    /**
     * Checks whether a role string matches any of the allowed roles
     * (case-insensitive).
     *
     * @param role         the role to test, may be null
     * @param allowedRoles the list of acceptable role names
     * @return true if the role matches at least one allowed role
     */
    private static boolean matches(String role, String... allowedRoles) {
        if (role == null) return false;
        for (String allowed : allowedRoles) {
            if (allowed != null && allowed.equalsIgnoreCase(role.trim())) return true;
        }
        return false;
    }

    /**
     * Writes a JSON string as the HTTP response body with the given status
     * code and content type.
     *
     * @param response the HTTP response to write to
     * @param status   the HTTP status code (e.g. 401, 403)
     * @param json     the raw JSON string to write
     * @throws IOException if an I/O error occurs
     */
    private static void writeJson(HttpServletResponse response, int status, String json) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(json);
    }
}
