package filter;

import dao.StaffJpaController;
import constants.ParkingConstants;
import utils.AuthUtils;
import utils.CustomerSessionManager;
import utils.HelperUtils;
import utils.JpaFactory;
import utils.SessionManager;
import java.io.IOException;
import javax.servlet.*;
import javax.servlet.annotation.WebFilter;
import javax.servlet.http.*;

/**
 * Centralizes API authentication for all /api/v1/* endpoints across four security zones:
 * <ul>
 *   <li>Public auth, reference/guest, and callback routes: /api/v1/auth/*, /api/v1/public/*, /api/v1/callbacks/*</li>
 *   <li>Customer portal routes: /api/v1/customer/* (enforces SP_CUST_AUTH)</li>
 *   <li>Staff &amp; internal routes: all other /api/v1/* (enforces SP_AUTH; fail-closed)</li>
 * </ul>
 */
@WebFilter(urlPatterns = {"/api/v1/*"})
public class ApiAuthFilter implements Filter {

    private final SessionManager sessionManager = new SessionManager(JpaFactory.get(StaffJpaController.class));

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;

        // ── Allow CORS preflight requests ─────────────────────
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            chain.doFilter(req, res);
            return;
        }

        String path = normalizeApiPath(request);

        // ── Public endpoints: /api/v1/auth/*, /api/v1/public/*, /api/v1/callbacks/* ──
        if (isPublicPath(path)) {
            chain.doFilter(req, res);
            return;
        }

        // ── Customer portal endpoints: /api/v1/customer/* ─────
        if (isCustomerPath(path)) {
            String custToken = resolveCustomerToken(request);
            Integer customerId = custToken == null ? null
                    : CustomerSessionManager.getInstance().getCustomerIdByToken(custToken);
            if (custToken == null || customerId == null) {
                writeJsonError(response, 401, "Unauthorized");
                return;
            }
            CustomerSessionManager.getInstance().touchToken(custToken);
            request.setAttribute("authenticatedCustomerId", customerId);
            request.setAttribute("authenticatedCustomerToken", custToken);
            chain.doFilter(req, res);
            return;
        }

        // ── Staff / internal endpoints (fail-closed) ──────────
        String token = AuthUtils.resolveToken(request);
        if (token == null || !sessionManager.isValidToken(token)) {
            writeJsonError(response, 401, "Unauthorized");
            return;
        }

        // ── Extend session on activity (sliding expiration) ──
        sessionManager.touchToken(token);
        request.setAttribute("authenticatedStaffToken", token);

        chain.doFilter(req, res);
    }

    private String normalizeApiPath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        if (uri == null) {
            return "";
        }
        int semi = uri.indexOf(';');
        if (semi >= 0) {
            uri = uri.substring(0, semi);
        }
        String ctx = request.getContextPath();
        if (ctx != null && !ctx.isEmpty() && uri.startsWith(ctx)) {
            return uri.substring(ctx.length());
        }
        return uri;
    }

    private boolean isPublicPath(String path) {
        return path.equals("/api/v1/auth") || path.startsWith("/api/v1/auth/")
                || path.equals("/api/v1/public") || path.startsWith("/api/v1/public/")
                || path.equals("/api/v1/callbacks") || path.startsWith("/api/v1/callbacks/");
    }

    private boolean isCustomerPath(String path) {
        return path.equals("/api/v1/customer") || path.startsWith("/api/v1/customer/");
    }

    private String resolveCustomerToken(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7).trim();
            if (!token.isEmpty()) {
                return token;
            }
        }
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (ParkingConstants.CUST_AUTH_COOKIE.equals(cookie.getName())) {
                    String token = HelperUtils.trim(cookie.getValue());
                    if (!HelperUtils.blank(token)) {
                        return token;
                    }
                }
            }
        }
        String qToken = HelperUtils.trim(request.getParameter("token"));
        return HelperUtils.blank(qToken) ? null : qToken;
    }

    private void writeJsonError(HttpServletResponse response, int status, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"success\":false,\"message\":\"" + escapeJson(message) + "\"}");
    }

    private String escapeJson(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }

    @Override public void init(FilterConfig fConfig) {}
    @Override public void destroy() {}
}
