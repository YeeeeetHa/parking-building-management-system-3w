package filter;

import utils.AuthUtils;
import utils.JpaFactory;
import utils.SessionManager;
import java.io.IOException;
import javax.servlet.*;
import javax.servlet.annotation.WebFilter;
import javax.servlet.http.*;

/**
 * Centralizes API authentication for all /api/v1/* endpoints.
 *
 * What this filter does:
 *   1. Skips public endpoints (e.g. /api/v1/bookings/track, auth endpoints)
 *   2. Validates the SP_AUTH token (from Bearer header, cookie, or query param) via SessionManager
 *   3. Injects auth attributes (token, role, staffId) into the request
 *
 * What this filter does NOT do:
 *   - Role-based authorization (controllers still check roles where needed)
 *   - This keeps the filter simple and avoids duplicating per-endpoint role logic.
 */
@WebFilter(urlPatterns = {"/api/v1/*"})
public class ApiAuthFilter implements Filter {

    private final SessionManager sessionManager = new SessionManager(JpaFactory.getStaffController());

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

        String path = request.getRequestURI();

        // ── Public endpoints (no auth required) ────────────────
        if (isPublicPath(path)) {
            chain.doFilter(req, res);
            return;
        }

        // ── Validate token ────────────────────────────────────
        String token = AuthUtils.resolveToken(request);
        if (token == null || !sessionManager.isValidToken(token)) {
            writeJsonError(response, 401, "Unauthorized");
            return;
        }

        // ── Extend session on activity (sliding expiration) ──
        sessionManager.touchToken(token);

        String role = sessionManager.getRoleByToken(token);
        String staffId = sessionManager.getStaffIdByToken(token);

        // ── Inject auth context into request ──────────────────
        // Controllers read these attributes
        request.setAttribute("auth_token", token);
        request.setAttribute("auth_role", role != null ? role.trim().toLowerCase() : "");
        request.setAttribute("auth_staff_id", staffId);

        chain.doFilter(req, res);
    }

    /**
     * Paths that do not require authentication.
     */
    private boolean isPublicPath(String path) {
        return path.endsWith("/api/v1/bookings/track")
                // The controller performs customer-session and ownership checks.
                || path.endsWith("/api/v1/bookings/track/account")
                || path.endsWith("/api/v1/bookings/track/request-otp")
                || path.endsWith("/api/v1/bookings/track/verify")
                || path.endsWith("/api/v1/bookings/track/captcha")
                || path.endsWith("/api/v1/bookings/customer-cancel")
                || path.endsWith("/api/v1/slots/summary")
                || path.endsWith("/api/v1/vehicle-types")
                || path.endsWith("/api/v1/pricing-rules/public")
                || path.contains("/api/v1/auth/")
                // Customer "Report Issue" endpoints are customer-token auth'd
                // inside the controller (like the customer auth endpoints).
                || path.contains("/api/v1/customer/issues")
                || path.contains("/api/v1/customer/auth/")
                || path.contains("/api/v1/customer/auth")
                // This controller mixes public, customer-auth, and staff-auth actions
                // and performs the appropriate authorization for each sub-path itself.
                || path.contains("/api/v1/monthly-pass/")
                || path.contains("/api/v1/public/")
                || path.contains("/api/v1/config/public")
                || (path.contains("/api/v1/payment/") && !path.contains("/api/v1/payments/"))
                // Guest feedback CAPTCHA challenge is public (like the booking one).
                || path.endsWith("/api/v1/feedback/captcha")
                // Customer debt endpoints self-authenticate; VNPay return is public.
                || path.contains("/api/v1/overstay/")
                || path.contains("/api/v1/ticket/")
                || path.contains("/api/v1/assistant/");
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
