package controller;

import dao.AuditlogJpaController;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.Scanner;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import utils.AuthUtils;
import utils.JpaFactory;
import utils.PaymentValidationService;
import utils.PaymentValidationService.ValidationResult;
import utils.SessionManager;

/**
 * Staff-facing endpoints for cash payment collection, verification, and
 * manager/admin payment status overrides.
 *
 * <p>Endpoints under /api/v1/payments/*:</p>
 * <ul>
 *   <li>POST /api/v1/payments/collect — collect cash (any active staff)</li>
 *   <li>POST /api/v1/payments/verify  — verify collected payment (any active staff)</li>
 *   <li>POST /api/v1/payments/override — override payment status (Manager/Admin only)</li>
 * </ul>
 */
@WebServlet(name = "PaymentVerificationController", urlPatterns = { "/api/v1/payments/*" })
public class PaymentVerificationController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final PaymentValidationService paymentService =
            new PaymentValidationService(JpaFactory.getEntityManagerFactory());
    private final SessionManager sessions = new SessionManager(JpaFactory.getStaffController());
    private final AuditlogJpaController auditLogDao = JpaFactory.getAuditlogController();

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "POST, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        prepareJson(response);

        String pathInfo = request.getPathInfo();
        if ("/collect".equals(pathInfo)) {
            handleCollect(request, response);
        } else if ("/verify".equals(pathInfo)) {
            handleVerify(request, response);
        } else if ("/override".equals(pathInfo)) {
            handleOverride(request, response);
        } else {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "UNKNOWN_ENDPOINT",
                    "Unknown payment endpoint.");
        }
    }

    /**
     * POST /api/v1/payments/collect — staff collects cash for a payment.
     */
    private void handleCollect(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        AuthContext auth = authenticate(request, response);
        if (auth == null) return;

        Integer paymentId = parsePositiveInt(request.getParameter("paymentId"));
        BigDecimal amount = parseBigDecimal(request.getParameter("amount"));

        if (paymentId == null || amount == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "MISSING_FIELDS",
                    "paymentId and amount are required.");
            return;
        }

        ValidationResult result = paymentService.collectCash(paymentId, auth.staffId, amount);
        writeResult(response, result);
    }

    /**
     * POST /api/v1/payments/verify — staff confirms a collected payment.
     */
    private void handleVerify(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        AuthContext auth = authenticate(request, response);
        if (auth == null) return;

        Integer paymentId = parsePositiveInt(request.getParameter("paymentId"));

        if (paymentId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "MISSING_FIELDS",
                    "paymentId is required.");
            return;
        }

        ValidationResult result = paymentService.verifyPayment(paymentId, auth.staffId);
        writeResult(response, result);
    }

    /**
     * POST /api/v1/payments/override — Manager/Admin overrides payment status.
     * Requires a mandatory reason.
     */
    private void handleOverride(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        // Require Manager role specifically
        String token = AuthUtils.requireRole(request, response, sessions, "manager");
        if (token == null) return;

        Integer staffId = parseStaffId(token);
        if (staffId == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "UNAUTHORIZED",
                    "Could not resolve staff identity.");
            return;
        }

        Integer paymentId = parsePositiveInt(request.getParameter("paymentId"));
        String newStatus = trim(request.getParameter("newStatus"));
        String reason = trim(request.getParameter("reason"));

        if (paymentId == null || newStatus == null || reason == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "MISSING_FIELDS",
                    "paymentId, newStatus, and reason are required.");
            return;
        }

        ValidationResult result = paymentService.overridePaymentStatus(
                paymentId, staffId, newStatus, reason);
        writeResult(response, result);
    }

    // ═══════════════════════════════════════════════════════════
    //  Helpers
    // ═══════════════════════════════════════════════════════════

    private AuthContext authenticate(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        String token = AuthUtils.requireRole(request, response, sessions,
                "manager", "staff");
        if (token == null) return null;
        Integer staffId = parseStaffId(token);
        if (staffId == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "UNAUTHORIZED",
                    "Could not resolve staff identity.");
            return null;
        }
        return new AuthContext(staffId);
    }

    private Integer parseStaffId(String token) {
        try {
            String id = sessions.getStaffIdByToken(token);
            return id != null ? Integer.valueOf(id) : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private void writeResult(HttpServletResponse response, ValidationResult result)
            throws IOException {
        if (result.isSuccess()) {
            response.setStatus(HttpServletResponse.SC_OK);
            response.getWriter().write("{\"success\":true,\"message\":\""
                    + escapeJson(result.getMessage()) + "\",\"status\":\""
                    + (result.getPayment() != null ? escapeJson(result.getPayment().getStatus()) : "")
                    + "\"}");
        } else {
            int httpStatus;
            switch (result.getErrorCode()) {
                case "FORBIDDEN":
                    httpStatus = HttpServletResponse.SC_FORBIDDEN;
                    break;
                case "PAYMENT_NOT_FOUND":
                    httpStatus = HttpServletResponse.SC_NOT_FOUND;
                    break;
                case "INVALID_TRANSITION":
                case "INVALID_AMOUNT":
                case "INVALID_PARAMETERS":
                case "REASON_REQUIRED":
                case "STAFF_NOT_ACTIVE":
                    httpStatus = HttpServletResponse.SC_BAD_REQUEST;
                    break;
                default:
                    httpStatus = HttpServletResponse.SC_CONFLICT;
            }
            response.setStatus(httpStatus);
            response.getWriter().write("{\"success\":false,\"error\":\""
                    + escapeJson(result.getErrorCode()) + "\",\"message\":\""
                    + escapeJson(result.getMessage()) + "\"}");
        }
    }

    private void writeError(HttpServletResponse response, int status, String code, String message)
            throws IOException {
        response.setStatus(status);
        response.getWriter().write("{\"success\":false,\"error\":\""
                + escapeJson(code) + "\",\"message\":\"" + escapeJson(message) + "\"}");
    }

    private void prepareJson(HttpServletResponse response) {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Access-Control-Allow-Origin", "*");
    }

    private Integer parsePositiveInt(String value) {
        try {
            int parsed = Integer.parseInt(value != null ? value.trim() : "");
            return parsed > 0 ? parsed : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private BigDecimal parseBigDecimal(String value) {
        try {
            return value != null ? new BigDecimal(value.trim()) : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }

    private String escapeJson(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\r", "\\r").replace("\n", "\\n");
    }

    private static final class AuthContext {
        final int staffId;
        AuthContext(int staffId) { this.staffId = staffId; }
    }
}
