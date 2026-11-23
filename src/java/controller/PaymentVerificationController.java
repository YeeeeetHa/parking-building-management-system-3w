package controller;

import dao.StaffJpaController;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.Map;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.google.gson.JsonObject;

import utils.PaymentValidationService;
import utils.PaymentValidationService.ValidationResult;
import utils.AuthUtils;
import utils.JpaFactory;
import utils.JsonResponse;
import utils.SessionManager;

/**
 * Staff-facing endpoints for cash payment collection, verification, and
 * manager/admin payment status overrides.
 *
 * <ul>
 *   <li>{@code POST /api/v1/payments/{id}/collect} — collect cash (admin, manager, staff)</li>
 *   <li>{@code POST /api/v1/payments/{id}/verify} — verify collected payment (admin, manager, staff)</li>
 *   <li>{@code POST /api/v1/payments/{id}/override} — override payment status (admin, manager)</li>
 * </ul>
 */
@WebServlet(name = "PaymentVerificationController", urlPatterns = { "/api/v1/payments/*" })
public class PaymentVerificationController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;

    private final PaymentValidationService paymentService =
            new PaymentValidationService(JpaFactory.getEntityManagerFactory());
    private final SessionManager sessions = new SessionManager(JpaFactory.get(StaffJpaController.class));

    @Override
    protected String getAllowedMethods() {
        return "POST, OPTIONS";
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");
        JsonResponse.prepare(response);

        String[] segs = pathSegments(request);
        if (segs.length != 2) {
            JsonResponse.errorKey(response, HttpServletResponse.SC_NOT_FOUND, "UNKNOWN_ENDPOINT",
                    "Unknown payment endpoint.");
            return;
        }
        Integer paymentId = parsePositiveInt(segs[0]);
        String action = segs[1];

        String rawBody = readBody(request);
        JsonObject json = parseJsonObject(rawBody);
        Map<String, String> form = parseFormBody(rawBody);

        if (paymentId == null) {
            paymentId = parsePositiveInt(extractParam(request, json, form, "paymentId"));
        }

        if ("collect".equals(action)) {
            handleCollect(request, response, paymentId, json, form);
        } else if ("verify".equals(action)) {
            handleVerify(request, response, paymentId);
        } else if ("override".equals(action)) {
            handleOverride(request, response, paymentId, json, form);
        } else {
            JsonResponse.errorKey(response, HttpServletResponse.SC_NOT_FOUND, "UNKNOWN_ENDPOINT",
                    "Unknown payment endpoint.");
        }
    }

    private void handleCollect(HttpServletRequest request, HttpServletResponse response,
            Integer paymentId, JsonObject json, Map<String, String> form) throws IOException {
        AuthContext auth = authenticate(request, response);
        if (auth == null) return;

        BigDecimal amount = parseBigDecimal(extractParam(request, json, form, "amount"));
        if (paymentId == null || amount == null) {
            JsonResponse.errorKey(response, HttpServletResponse.SC_BAD_REQUEST, "MISSING_FIELDS",
                    "paymentId and amount are required.");
            return;
        }
        ValidationResult result = paymentService.collectCash(paymentId, auth.staffId, amount);
        writeResult(response, result);
    }

    private void handleVerify(HttpServletRequest request, HttpServletResponse response,
            Integer paymentId) throws IOException {
        AuthContext auth = authenticate(request, response);
        if (auth == null) return;

        if (paymentId == null) {
            JsonResponse.errorKey(response, HttpServletResponse.SC_BAD_REQUEST, "MISSING_FIELDS",
                    "paymentId is required.");
            return;
        }
        ValidationResult result = paymentService.verifyPayment(paymentId, auth.staffId);
        writeResult(response, result);
    }

    private void handleOverride(HttpServletRequest request, HttpServletResponse response,
            Integer paymentId, JsonObject json, Map<String, String> form) throws IOException {
        String token = AuthUtils.requireRole(request, response, sessions, "admin", "manager");
        if (token == null) return;

        Integer staffId = parseStaffId(token);
        if (staffId == null) {
            JsonResponse.errorKey(response, HttpServletResponse.SC_UNAUTHORIZED, "UNAUTHORIZED",
                    "Could not resolve staff identity.");
            return;
        }

        String newStatus = trim(extractParam(request, json, form, "newStatus"));
        String reason = trim(extractParam(request, json, form, "reason"));

        if (paymentId == null || newStatus == null || newStatus.isEmpty() || reason == null || reason.isEmpty()) {
            JsonResponse.errorKey(response, HttpServletResponse.SC_BAD_REQUEST, "MISSING_FIELDS",
                    "paymentId, newStatus, and reason are required.");
            return;
        }

        ValidationResult result = paymentService.overridePaymentStatus(paymentId, staffId, newStatus, reason);
        writeResult(response, result);
    }

    private AuthContext authenticate(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = AuthUtils.requireRole(request, response, sessions, "admin", "manager", "staff");
        if (token == null) return null;
        Integer staffId = parseStaffId(token);
        if (staffId == null) {
            JsonResponse.errorKey(response, HttpServletResponse.SC_UNAUTHORIZED, "UNAUTHORIZED",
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

    private void writeResult(HttpServletResponse response, ValidationResult result) throws IOException {
        if (result.isSuccess()) {
            String paymentStatus = result.getPayment() != null ? JsonResponse.str(result.getPayment().getStatus()) : "";
            JsonResponse.ok(response, "message", JsonResponse.str(result.getMessage()), "status", paymentStatus);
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
            JsonResponse.errorKey(response, httpStatus, result.getErrorCode(), result.getMessage());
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

    private static final class AuthContext {
        final int staffId;
        AuthContext(int staffId) { this.staffId = staffId; }
    }
}
