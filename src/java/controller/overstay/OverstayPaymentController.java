package controller.overstay;

import controller.payment.PaymentSupport;
import dao.OverstayDebtJpaController;
import dto.Customer;
import dto.OverstayDebt;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.SimpleDateFormat;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import utils.CustomerSessionManager;
import utils.AuthUtils;
import utils.JpaFactory;
import utils.SessionManager;
import utils.VNPayService;
import service.OverstayDebtService;
import service.OverstayDebtService.SettlementResult;
import service.OverstayDebtPolicy;

/** Customer overstay debt listing and VNPay settlement endpoints. */
@WebServlet(name = "OverstayPaymentController", urlPatterns = {
        "/api/v1/overstay/debts",
        "/api/v1/overstay/pay",
        "/api/v1/overstay/return",
        "/api/v1/overstay/mark-paid" })
public class OverstayPaymentController extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Pattern DEBT_ID_JSON = Pattern.compile(
            "\"debtId\"\\s*:\\s*\"?(\\d+)\"?", Pattern.CASE_INSENSITIVE);

    private final OverstayDebtJpaController debtDao = JpaFactory.getOverstayDebtController();
    private final OverstayDebtService debtService = new OverstayDebtService(
            debtDao, JpaFactory.getBlacklistController());
    private final CustomerSessionManager customerSessions = CustomerSessionManager.getInstance();
    private final SessionManager staffSessions = new SessionManager(JpaFactory.getStaffController());

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        String path = request.getServletPath();
        try {
            if ("/api/v1/overstay/debts".equals(path)) {
                listDebts(request, response);
            } else if ("/api/v1/overstay/return".equals(path)) {
                handleVnpayReturn(request, response);
            } else {
                writeError(response, HttpServletResponse.SC_NOT_FOUND,
                        "NOT_FOUND", "Endpoint not found.");
            }
        } catch (Exception exception) {
            log("Unable to process overstay request", exception);
            if (!response.isCommitted()) {
                writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "OVERSTAY_PAYMENT_ERROR", "Unable to process overstay payment.");
            }
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        if ("/api/v1/overstay/mark-paid".equals(request.getServletPath())) {
            try {
                markPaidByStaff(request, response);
            } catch (Exception exception) {
                log("Unable to settle overstay debt by staff", exception);
                if (!response.isCommitted()) {
                    writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                            "OVERSTAY_PAYMENT_ERROR", "Unable to settle overstay payment.");
                }
            }
            return;
        }
        if (!"/api/v1/overstay/pay".equals(request.getServletPath())) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND,
                    "NOT_FOUND", "Endpoint not found.");
            return;
        }
        try {
            startPayment(request, response);
        } catch (Exception exception) {
            log("Unable to start overstay VNPay payment", exception);
            if (!response.isCommitted()) {
                writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "OVERSTAY_PAYMENT_ERROR", "Unable to start VNPay payment.");
            }
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    private void listDebts(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Integer customerId = requireCustomer(request, response);
        if (customerId == null) return;

        List<OverstayDebt> debts = debtDao.findOutstandingByCustomer(customerId.intValue());
        StringBuilder json = new StringBuilder("{\"success\":true,\"debts\":[");
        for (int index = 0; index < debts.size(); index++) {
            if (index > 0) json.append(',');
            appendDebt(json, debts.get(index));
        }
        json.append("]}");
        response.getWriter().write(json.toString());
    }

    private void startPayment(HttpServletRequest request, HttpServletResponse response) throws Exception {
        Integer customerId = requireCustomer(request, response);
        if (customerId == null) return;

        Integer debtId = readDebtId(request);
        if (debtId == null || debtId.intValue() <= 0) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "INVALID_DEBT_ID", "A valid debtId is required.");
            return;
        }

        OverstayDebt debt = debtDao.findById(debtId.intValue());
        if (debt == null || debt.getCustomerId() == null
                || !customerId.equals(debt.getCustomerId())) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND,
                    "DEBT_NOT_FOUND", "Outstanding fee was not found.");
            return;
        }
        if (!isPayable(debt)) {
            writeError(response, HttpServletResponse.SC_CONFLICT,
                    "DEBT_NOT_PAYABLE", "This outstanding fee is no longer payable.");
            return;
        }

        String txnRef = trimToNull(debt.getVnpayTxnRef());
        if (txnRef == null) {
            txnRef = "OS" + debtId + System.currentTimeMillis();
            if (!debtDao.assignVnpayTxnRef(debtId.intValue(), txnRef)) {
                writeError(response, HttpServletResponse.SC_CONFLICT,
                        "DEBT_NOT_PAYABLE", "This outstanding fee is no longer payable.");
                return;
            }
        }

        long amount = getVnpayAmount(debt.getAmount());
        String paymentUrl = VNPayService.buildPaymentUrl(amount, txnRef,
                "Overstay fee debt #" + debtId, buildReturnUrl(request),
                PaymentSupport.getClientIp(request));
        response.getWriter().write("{\"success\":true,\"debtId\":" + debtId
                + ",\"txnRef\":\"" + escapeJson(txnRef) + "\",\"amount\":"
                + debt.getAmount().toPlainString() + ",\"paymentUrl\":\""
                + escapeJson(paymentUrl) + "\"}");
    }

    private void markPaidByStaff(HttpServletRequest request, HttpServletResponse response)
            throws Exception {
        String token = AuthUtils.requireRole(request, response, staffSessions,
                "manager", "staff", "attendant");
        if (token == null) return;

        Integer debtId = readDebtId(request);
        if (debtId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "INVALID_DEBT_ID", "A valid debtId is required.");
            return;
        }
        SettlementResult result = debtService.settlePaid(debtId.intValue());
        if (!result.isSettled()) {
            writeError(response, HttpServletResponse.SC_CONFLICT,
                    "DEBT_NOT_PAYABLE", "This outstanding fee cannot be marked paid.");
            return;
        }
        if (result.isStateChanged()) {
            Integer staffId = parsePositiveInteger(staffSessions.getStaffIdByToken(token));
            recordStaffPaymentAudit(result.getDebt(), staffId);
        }
        response.getWriter().write("{\"success\":true,\"debtId\":" + debtId
                + ",\"status\":\"PAID\",\"blacklistRemoved\":"
                + result.isBlacklistRemoved() + "}");
    }

    private void handleVnpayReturn(HttpServletRequest request, HttpServletResponse response)
            throws Exception {
        Map<String, String> params = new HashMap<String, String>();
        for (Map.Entry<String, String[]> entry : request.getParameterMap().entrySet()) {
            if (entry.getValue() != null && entry.getValue().length > 0) {
                params.put(entry.getKey(), entry.getValue()[0]);
            }
        }

        String txnRef = params.get("vnp_TxnRef");
        boolean successful = VNPayService.verifyReturnHash(params)
                && "00".equals(params.get("vnp_ResponseCode"))
                && "00".equals(params.get("vnp_TransactionStatus"))
                && trimToNull(txnRef) != null;
        OverstayDebt debt = successful ? debtDao.findByTxnRef(txnRef) : null;
        if (debt != null) {
            long returnedAmount = PaymentSupport.parseLong(params.get("vnp_Amount"), -1L);
            long expectedAmount = Math.multiplyExact(getVnpayAmount(debt.getAmount()), 100L);
            successful = returnedAmount == expectedAmount;
        } else {
            successful = false;
        }

        if (successful) {
            SettlementResult result = debtService.settlePaid(
                    debt.getOverstayDebtId().intValue());
            OverstayDebt settled = result.getDebt();
            if (result.isSettled()) {
                if (result.isStateChanged()) recordPaymentAudit(settled, txnRef);
                response.sendRedirect(PaymentSupport.getFrontendUrl()
                        + "/customer/dashboard?overstayPayment=success&debtId="
                        + settled.getOverstayDebtId());
                return;
            }
        }

        response.sendRedirect(PaymentSupport.getFrontendUrl()
                + "/customer/dashboard?overstayPayment=failed");
    }

    private long getVnpayAmount(BigDecimal debtAmount) {
        long amount = amountVnd(debtAmount);
        if (amount < 10000L && amount > 0L) {
            return 10000L;
        }
        return amount;
    }

    private Integer requireCustomer(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        String token = customerToken(request);
        Integer customerId = customerSessions.getCustomerIdByToken(token);
        if (customerId == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "UNAUTHORIZED", "Unauthenticated customer session.");
            return null;
        }
        Customer customer = JpaFactory.getCustomerController().findCustomer(customerId);
        if (customer == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "UNAUTHORIZED", "Customer account no longer exists.");
            return null;
        }
        customerSessions.touchToken(token);
        return customerId;
    }

    private String customerToken(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        if (authorization != null && authorization.startsWith("Bearer ")) {
            String token = trimToNull(authorization.substring(7));
            if (token != null) return token;
        }
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if ("SP_CUST_AUTH".equals(cookie.getName())) {
                    return trimToNull(cookie.getValue());
                }
            }
        }
        return null;
    }

    private Integer readDebtId(HttpServletRequest request) throws IOException {
        String parameter = trimToNull(request.getParameter("debtId"));
        if (parameter != null) return parsePositiveInteger(parameter);
        String body;
        try (Scanner scanner = new Scanner(request.getInputStream(), "UTF-8")) {
            body = scanner.useDelimiter("\\A").hasNext() ? scanner.next() : "";
        }
        Matcher matcher = DEBT_ID_JSON.matcher(body);
        return matcher.find() ? parsePositiveInteger(matcher.group(1)) : null;
    }

    private Integer parsePositiveInteger(String value) {
        try {
            int parsed = Integer.parseInt(value);
            return parsed > 0 ? Integer.valueOf(parsed) : null;
        } catch (Exception exception) {
            return null;
        }
    }

    private boolean isPayable(OverstayDebt debt) {
        return debt != null && OverstayDebtPolicy.isPayableStatus(debt.getStatus());
    }

    private long amountVnd(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Debt amount must be positive.");
        }
        return amount.setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    private String buildReturnUrl(HttpServletRequest request) {
        StringBuilder url = new StringBuilder();
        url.append(request.getScheme()).append("://").append(request.getServerName());
        int port = request.getServerPort();
        if (port > 0 && port != 80 && port != 443) url.append(':').append(port);
        return url.append(request.getContextPath())
                .append("/api/v1/overstay/return").toString();
    }

    private void recordPaymentAudit(OverstayDebt debt, String txnRef) {
        try {
            JpaFactory.getAuditlogController().record(null, "OVERSTAY_DEBT_PAID",
                    "OverstayDebt", String.valueOf(debt.getOverstayDebtId()),
                    "txn_ref=" + txnRef + "; amount=" + debt.getAmount().toPlainString());
        } catch (RuntimeException exception) {
            log("Unable to record overstay payment audit", exception);
        }
    }

    private void recordStaffPaymentAudit(OverstayDebt debt, Integer staffId) {
        try {
            JpaFactory.getAuditlogController().record(staffId, "OVERSTAY_DEBT_PAID_BY_STAFF",
                    "OverstayDebt", String.valueOf(debt.getOverstayDebtId()),
                    "amount=" + debt.getAmount().toPlainString());
        } catch (RuntimeException exception) {
            log("Unable to record staff overstay payment audit", exception);
        }
    }

    private void appendDebt(StringBuilder json, OverstayDebt debt) {
        json.append('{')
                .append("\"debtId\":").append(debt.getOverstayDebtId()).append(',')
                .append("\"bookingId\":").append(debt.getBookingId()).append(',')
                .append("\"ticketId\":").append(nullableNumber(debt.getTicketId())).append(',')
                .append("\"amount\":").append(debt.getAmount().toPlainString()).append(',')
                .append("\"dueAt\":\"").append(escapeJson(formatDate(debt.getDueAt()))).append("\",")
                .append("\"status\":\"").append(escapeJson(debt.getStatus())).append("\",")
                .append("\"createdAt\":\"").append(escapeJson(formatDate(debt.getCreatedAt()))).append("\",")
                .append("\"payable\":").append(isPayable(debt))
                .append('}');
    }

    private String formatDate(java.util.Date value) {
        return value == null ? "" : new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX").format(value);
    }

    private String nullableNumber(Integer value) {
        return value == null ? "null" : value.toString();
    }

    private String trimToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private void prepareJson(HttpServletResponse response) {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
    }

    private void writeError(HttpServletResponse response, int status, String code, String message)
            throws IOException {
        response.setStatus(status);
        response.getWriter().write("{\"success\":false,\"error\":\""
                + escapeJson(code) + "\",\"message\":\"" + escapeJson(message) + "\"}");
    }

    private String escapeJson(String value) {
        return value == null ? "" : value.replace("\\", "\\\\")
                .replace("\"", "\\\"").replace("\r", "\\r").replace("\n", "\\n");
    }
}
