package controller;

// Java standard library
import java.io.IOException;

// Servlet API
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

// Project DAO / DTO
import dao.AuditlogJpaController;
import dao.StaffJpaController;
import dto.Staff;

// Project utilities
import utils.JpaFactory;
import constants.ParkingConstants;
import utils.SessionManager;

/**
 * LogoutAPIController — handles user logout requests and token invalidation.
 *
 * <p>Endpoints:
 * <ul>
 *   <li>POST /api/v1/auth/logout — invalidates active session token and clears auth cookie</li>
 *   <li>GET /api/v1/auth/logout — convenience GET alias delegating to POST handler</li>
 * </ul></p>
 *
 * @author SmartParking Team
 */
@WebServlet(name = "LogoutAPIController", urlPatterns = { "/api/v1/auth/logout" })
public class LogoutAPIController extends HttpServlet {

    // DAO / Service fields
    private final SessionManager sessionManager = new SessionManager(JpaFactory.getStaffController());
    private final AuditlogJpaController auditlogDao = JpaFactory.getAuditlogController();

    // Constants
    private static final String AUTH_COOKIE = ParkingConstants.AUTH_COOKIE;

    // ── HTTP Handlers ──────────────────────────────────────────────

    /**
     * Handles POST requests for logging out a user.
     * Invalidates the active token and clears the authentication cookie.
     *
     * @param request  the HTTP request
     * @param response the HTTP response used to write the JSON result
     * @throws ServletException if a servlet-specific error occurs
     * @throws IOException      if an I/O error occurs
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "POST, GET, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");

        try {
            invalidateActiveToken(request);
            clearAuthCookie(response, request);
            response.setStatus(HttpServletResponse.SC_OK);
            response.getWriter().write("{\"success\":true}");
        } catch (Exception e) {
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().write("{\"success\":false,\"message\":\"Server error during logout.\"}");
        }
    }

    /**
     * Handles GET requests for logging out by delegating to the POST handler.
     *
     * @param request  the HTTP request
     * @param response the HTTP response
     * @throws ServletException if a servlet-specific error occurs
     * @throws IOException      if an I/O error occurs
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        doPost(request, response);
    }

    /**
     * Handles CORS preflight OPTIONS requests.
     *
     * @param request  the HTTP request
     * @param response the HTTP response to set CORS headers on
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
     * Invalidates the active token retrieved from either the Authorization header
     * or the cookie. Records the logout action in the audit log.
     *
     * @param request the HTTP request containing the token
     */
    private void invalidateActiveToken(HttpServletRequest request) {
        String token = getBearerToken(request);
        if (token == null) {
            token = getCookieToken(request);
        }

        if (token != null) {
            String staffIdStr = sessionManager.getStaffIdByToken(token);
            if (staffIdStr != null) {
                try {
                    Integer numericStaffId = Integer.valueOf(staffIdStr);
                    StaffJpaController staffDao = JpaFactory.getStaffController();
                    Staff staff = staffDao.findStaff(numericStaffId);
                    String details = (staff != null) ? "role=" + staff.getRole() : null;
                    auditlogDao.record(numericStaffId, "LOGOUT", "Staff", staffIdStr, details);
                } catch (NumberFormatException e) {
                    auditlogDao.record(null, "LOGOUT", "Staff", staffIdStr, null);
                }
            }
            sessionManager.invalidateToken(token);
        }
    }

    /**
     * Extracts the bearer token from the Authorization header, if present.
     *
     * @param request the HTTP request
     * @return the bearer token string, or null if not found
     */
    private String getBearerToken(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7).trim();
        }
        return null;
    }

    /**
     * Extracts the authentication token from the request cookies, if present.
     *
     * @param request the HTTP request
     * @return the token string from the cookie, or null if not found
     */
    private String getCookieToken(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }

        for (Cookie cookie : cookies) {
            if (AUTH_COOKIE.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    /**
     * Clears the authentication cookie from the HTTP response by setting its Max-Age to 0.
     *
     * @param response the HTTP response
     * @param request  the HTTP request used to determine the context path and secure flag
     */
    private void clearAuthCookie(HttpServletResponse response, HttpServletRequest request) {
        String path = request.getContextPath();
        if (path == null || path.isEmpty()) {
            path = "/";
        }
        String cookie = AUTH_COOKIE + "=; Path=" + path
                + "; Max-Age=0; HttpOnly; SameSite=Lax";
        if (request.isSecure()) {
            cookie += "; Secure";
        }
        response.addHeader("Set-Cookie", cookie);
    }
}
