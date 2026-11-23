package controller.overstay;

import dao.AuditlogJpaController;
import dao.BlacklistJpaController;
import dao.CustomerJpaController;
import dao.StaffJpaController;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.google.gson.JsonObject;

import controller.BaseHttpServlet;
import controller.payment.PaymentSupport;
import dao.OverstayDebtJpaController;
import dto.Customer;
import dto.OverstayDebt;
import service.OverstayDebtPolicy;
import service.OverstayDebtService;
import service.OverstayDebtService.SettlementResult;
import utils.AuthUtils;
import utils.DebtPaymentInstructions;
import utils.GmailNotifier;
import utils.JpaFactory;
import utils.JsonResponse;
import utils.SessionManager;
import utils.VNPayService;

/**
 * Unified overstay debt endpoints across customer portal, staff/manager ops, and VNPay callbacks:
 * <ul>
 *   <li>{@code GET  /api/v1/customer/overstay-debts} — customer's outstanding overstay debts</li>
 *   <li>{@code POST /api/v1/customer/overstay-debts/{id}/pay} — start VNPay settlement</li>
 *   <li>{@code GET  /api/v1/callbacks/vnpay/overstay-debts} — VNPay payment callback</li>
 *   <li>{@code GET  /api/v1/overstay-debts} — staff outstanding debt queue</li>
 *   <li>{@code POST /api/v1/overstay-debts/{id}/mark-paid} — staff cash settlement</li>
 *   <li>{@code POST /api/v1/overstay-debts/{id}/waive} — manager/admin debt waiver</li>
 *   <li>{@code POST /api/v1/overstay-debts/{id}/payment-request} — send bank/QR email notice</li>
 * </ul>
 */
@WebServlet(name = "OverstayPaymentController", urlPatterns = {
        "/api/v1/customer/overstay-debts",
        "/api/v1/customer/overstay-debts/*",
        "/api/v1/overstay-debts",
        "/api/v1/overstay-debts/*",
        "/api/v1/callbacks/vnpay/overstay-debts" })
public class OverstayPaymentController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;
    private static final String DATE_PATTERN = "yyyy-MM-dd'T'HH:mm:ss";

    private final OverstayDebtJpaController debtDao = JpaFactory.get(OverstayDebtJpaController.class);
    private final OverstayDebtService debtService = new OverstayDebtService(
            debtDao, JpaFactory.get(BlacklistJpaController.class));
    private final SessionManager staffSessions = new SessionManager(JpaFactory.get(StaffJpaController.class));

    @Override
    protected String getAllowedMethods() {
        return "GET, POST, OPTIONS";
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        String path = apiPath(request);
        try {
            if ("/api/v1/customer/overstay-debts".equals(path)) {
                listCustomerDebts(request, response);
            } else if ("/api/v1/overstay-debts".equals(path)) {
                listStaffDebts(request, response);
            } else if ("/api/v1/callbacks/vnpay/overstay-debts".equals(path)) {
                handleVnpayReturn(request, response);
            } else {
                JsonResponse.errorKey(response, HttpServletResponse.SC_NOT_FOUND, "NOT_FOUND", "Endpoint not found.");
            }
        } catch (Exception exception) {
            log("Unable to process overstay request", exception);
            if (!response.isCommitted()) {
                JsonResponse.errorKey(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "OVERSTAY_PAYMENT_ERROR", "Unable to process overstay payment.");
            }
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        request.setCharacterEncoding("UTF-8");

        String servletPath = request.getServletPath();
        String[] segs = pathSegments(request);

        try {
            if ("/api/v1/customer/overstay-debts".equals(servletPath)) {
                if (segs.length == 2 && "pay".equals(segs[1])) {
                    startPayment(request, response, parsePositiveInt(segs[0]));
                    return;
                }
                JsonResponse.errorKey(response, HttpServletResponse.SC_NOT_FOUND, "NOT_FOUND", "Endpoint not found.");
                return;
            }
            if ("/api/v1/overstay-debts".equals(servletPath) && segs.length == 2) {
                Integer debtId = parsePositiveInt(segs[0]);
                String action = segs[1];
                if ("mark-paid".equals(action)) {
                    markPaidByStaff(request, response, debtId);
                } else if ("waive".equals(action)) {
                    waiveDebtByManager(request, response, debtId);
                } else if ("payment-request".equals(action)) {
                    sendPaymentRequest(request, response, debtId);
                } else {
                    JsonResponse.errorKey(response, HttpServletResponse.SC_NOT_FOUND, "NOT_FOUND", "Endpoint not found.");
                }
                return;
            }
            JsonResponse.errorKey(response, HttpServletResponse.SC_NOT_FOUND, "NOT_FOUND", "Endpoint not found.");
        } catch (Exception exception) {
            log("Unable to process overstay POST request", exception);
            if (!response.isCommitted()) {
                JsonResponse.errorKey(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "OVERSTAY_PAYMENT_ERROR", "Unable to process overstay payment.");
            }
        }
    }

    private void listCustomerDebts(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Integer customerId = requireCustomer(request, response);
        if (customerId == null) return;
        List<OverstayDebt> debts = debtDao.findOutstandingByCustomer(customerId.intValue());
        JsonResponse.ok(response, "debts", JsonResponse.mapList(debts, this::debtSummary));
    }

    private void listStaffDebts(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (AuthUtils.requireRole(request, response, staffSessions,
                "admin", "manager", "staff", "attendant") == null) {
            return;
        }
        List<OverstayDebt> outstandingDebts = debtDao.findOutstanding();
        JsonResponse.ok(response, "debts", JsonResponse.mapList(outstandingDebts, this::staffDebtMap));
    }

    private void startPayment(HttpServletRequest request, HttpServletResponse response,
            Integer pathDebtId) throws Exception {
        Integer customerId = requireCustomer(request, response);
        if (customerId == null) return;

        Integer debtId = pathDebtId != null ? pathDebtId : readDebtIdFromBodyOrParam(request);
        if (debtId == null) {
            JsonResponse.errorKey(response, HttpServletResponse.SC_BAD_REQUEST,
                    "INVALID_DEBT_ID", "A valid debtId is required.");
            return;
        }

        OverstayDebt debt = debtDao.findById(debtId.intValue());
        if (debt == null || debt.getCustomerId() == null || !customerId.equals(debt.getCustomerId())) {
            JsonResponse.errorKey(response, HttpServletResponse.SC_NOT_FOUND,
                    "DEBT_NOT_FOUND", "Outstanding fee was not found.");
            return;
        }
        if (!isPayable(debt)) {
            JsonResponse.errorKey(response, HttpServletResponse.SC_CONFLICT,
                    "DEBT_NOT_PAYABLE", "This outstanding fee is no longer payable.");
            return;
        }

        String txnRef = trimToNull(debt.getVnpayTxnRef());
        if (txnRef == null) {
            txnRef = "OS" + debtId + System.currentTimeMillis();
            if (!debtDao.assignVnpayTxnRef(debtId.intValue(), txnRef)) {
                JsonResponse.errorKey(response, HttpServletResponse.SC_CONFLICT,
                        "DEBT_NOT_PAYABLE", "This outstanding fee is no longer payable.");
                return;
            }
        }

        long amount = getVnpayAmount(debt.getAmount());
        String paymentUrl = VNPayService.buildPaymentUrl(amount, txnRef,
                "Overstay fee debt #" + debtId, buildReturnUrl(request),
                PaymentSupport.getClientIp(request));
        JsonResponse.ok(response, "debtId", debtId, "txnRef", JsonResponse.str(txnRef),
                "amount", debt.getAmount(), "paymentUrl", JsonResponse.str(paymentUrl));
    }

    private void markPaidByStaff(HttpServletRequest request, HttpServletResponse response,
            Integer pathDebtId) throws Exception {
        String token = AuthUtils.requireRole(request, response, staffSessions,
                "admin", "manager", "staff");
        if (token == null) return;

        Integer debtId = pathDebtId != null ? pathDebtId : readDebtIdFromBodyOrParam(request);
        if (debtId == null) {
            JsonResponse.errorKey(response, HttpServletResponse.SC_BAD_REQUEST,
                    "INVALID_DEBT_ID", "A valid debtId is required.");
            return;
        }
        SettlementResult result = debtService.settlePaid(debtId.intValue());
        if (!result.isSettled()) {
            JsonResponse.errorKey(response, HttpServletResponse.SC_CONFLICT,
                    "DEBT_NOT_PAYABLE", "This outstanding fee cannot be marked paid.");
            return;
        }
        if (result.isStateChanged()) {
            Integer staffId = parsePositiveInt(staffSessions.getStaffIdByToken(token));
            recordStaffAudit(result.getDebt(), staffId, "OVERSTAY_DEBT_PAID_BY_STAFF",
                    "amount=" + result.getDebt().getAmount().toPlainString());
        }
        JsonResponse.ok(response, "debtId", debtId, "status", "PAID",
                "blacklistRemoved", Boolean.valueOf(result.isBlacklistRemoved()));
    }

    private void waiveDebtByManager(HttpServletRequest request, HttpServletResponse response,
            Integer pathDebtId) throws IOException {
        String token = AuthUtils.requireRole(request, response, staffSessions, "admin", "manager");
        if (token == null) return;

        Integer debtId = pathDebtId != null ? pathDebtId : readDebtIdFromBodyOrParam(request);
        if (debtId == null) {
            JsonResponse.errorKey(response, HttpServletResponse.SC_BAD_REQUEST,
                    "INVALID_DEBT_ID", "Invalid debt ID.");
            return;
        }
        try {
            SettlementResult result = debtService.cancel(debtId.intValue());
            if (!result.isSettled()) {
                JsonResponse.errorKey(response, HttpServletResponse.SC_CONFLICT, "DEBT_NOT_PAYABLE",
                        "This debt was not found or is no longer active.");
                return;
            }
            Integer staffId = parsePositiveInt(staffSessions.getStaffIdByToken(token));
            recordStaffAudit(result.getDebt(), staffId, "OVERSTAY_DEBT_CANCELLED_BY_STAFF",
                    "Financial blacklist removed=" + result.isBlacklistRemoved());
            JsonResponse.ok(response, "message", "Debt cancelled and financial blacklist removed.",
                    "debtId", debtId, "status", "CANCELLED",
                    "blacklistRemoved", Boolean.valueOf(result.isBlacklistRemoved()));
        } catch (RuntimeException exception) {
            log("Unable to waive financial debt", exception);
            JsonResponse.errorKey(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "SYSTEM_UNAVAILABLE", "Unable to cancel this debt and remove its blacklist restriction.");
        }
    }

    private void sendPaymentRequest(HttpServletRequest request, HttpServletResponse response,
            Integer pathDebtId) throws IOException {
        String token = AuthUtils.requireRole(request, response, staffSessions,
                "admin", "manager", "staff", "attendant");
        if (token == null) return;

        Integer debtId = pathDebtId != null ? pathDebtId : readDebtIdFromBodyOrParam(request);
        if (debtId == null) {
            JsonResponse.errorKey(response, HttpServletResponse.SC_BAD_REQUEST,
                    "INVALID_DEBT_ID", "Invalid debt ID.");
            return;
        }
        try {
            OverstayDebt debt = debtDao.findById(debtId.intValue());
            if (debt == null) {
                JsonResponse.errorKey(response, HttpServletResponse.SC_NOT_FOUND, "DEBT_NOT_FOUND",
                        "Debt was not found.");
                return;
            }
            if (!DebtPaymentInstructions.isEligible(debt)) {
                JsonResponse.errorKey(response, HttpServletResponse.SC_CONFLICT, "PAYMENT_REQUEST_NOT_ELIGIBLE",
                        "Payment requests are available only for active debts with a valid email address.");
                return;
            }
            if (!GmailNotifier.sendGuestDebtPaymentRequest(debt)) {
                JsonResponse.errorKey(response, HttpServletResponse.SC_BAD_GATEWAY, "EMAIL_DELIVERY_FAILED",
                        "Unable to deliver the payment request email. Check the SMTP configuration and try again.");
                return;
            }
            Integer staffId = parsePositiveInt(staffSessions.getStaffIdByToken(token));
            recordStaffAudit(debt, staffId, "GUEST_DEBT_PAYMENT_REQUEST_SENT",
                    "recipient=" + debt.getCustomerEmail() + "; reference="
                            + DebtPaymentInstructions.reference(debt));
            JsonResponse.ok(response, "message", "Payment request sent to " + debt.getCustomerEmail() + ".",
                    "debtId", debtId);
        } catch (RuntimeException exception) {
            log("Unable to send guest debt payment request", exception);
            JsonResponse.errorKey(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "SYSTEM_UNAVAILABLE", "Unable to send this payment request.");
        }
    }

    private void handleVnpayReturn(HttpServletRequest request, HttpServletResponse response) throws Exception {
        Map<String, String> params = new HashMap<>();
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
            SettlementResult result = debtService.settlePaid(debt.getOverstayDebtId().intValue());
            OverstayDebt settled = result.getDebt();
            if (result.isSettled()) {
                if (result.isStateChanged()) {
                    recordStaffAudit(settled, null, "OVERSTAY_DEBT_PAID",
                            "txn_ref=" + txnRef + "; amount=" + settled.getAmount().toPlainString());
                }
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
        return (amount < 10000L && amount > 0L) ? 10000L : amount;
    }

    private Integer requireCustomer(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Integer customerId = resolveCustomerId(request);
        if (customerId == null) {
            JsonResponse.errorKey(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "UNAUTHORIZED", "Unauthenticated customer session.");
            return null;
        }
        Customer customer = JpaFactory.get(CustomerJpaController.class).findCustomer(customerId);
        if (customer == null) {
            JsonResponse.errorKey(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "UNAUTHORIZED", "Customer account no longer exists.");
            return null;
        }
        return customerId;
    }

    private Integer readDebtIdFromBodyOrParam(HttpServletRequest request) throws IOException {
        String raw = readBody(request);
        JsonObject json = parseJsonObject(raw);
        Map<String, String> form = parseFormBody(raw);
        return parsePositiveInt(extractParam(request, json, form, "debtId"));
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
                .append("/api/v1/callbacks/vnpay/overstay-debts").toString();
    }

    private void recordStaffAudit(OverstayDebt debt, Integer staffId, String action, String detail) {
        try {
            JpaFactory.get(AuditlogJpaController.class).record(staffId, action,
                    "OverstayDebt", String.valueOf(debt.getOverstayDebtId()), detail);
        } catch (RuntimeException exception) {
            log("Unable to record overstay debt audit", exception);
        }
    }

    private Map<String, Object> debtSummary(OverstayDebt debt) {
        return JsonResponse.obj(
                "debtId", debt.getOverstayDebtId(), "bookingId", debt.getBookingId(),
                "ticketId", debt.getTicketId(), "amount", debt.getAmount(),
                "dueAt", JsonResponse.fmtDate(debt.getDueAt(), "yyyy-MM-dd'T'HH:mm:ssXXX"),
                "status", JsonResponse.str(debt.getStatus()),
                "createdAt", JsonResponse.fmtDate(debt.getCreatedAt(), "yyyy-MM-dd'T'HH:mm:ssXXX"),
                "payable", Boolean.valueOf(isPayable(debt)));
    }

    private Map<String, Object> staffDebtMap(OverstayDebt debt) {
        Object paymentRequest = !DebtPaymentInstructions.isEligible(debt) ? null : JsonResponse.obj(
                "bankName", DebtPaymentInstructions.BANK_NAME, "accountName", DebtPaymentInstructions.ACCOUNT_NAME,
                "accountNumber", DebtPaymentInstructions.ACCOUNT_NUMBER,
                "reference", DebtPaymentInstructions.reference(debt), "reason", DebtPaymentInstructions.reason(debt),
                "qrPayload", DebtPaymentInstructions.qrPayload(debt));
        return JsonResponse.obj("debtId", debt.getOverstayDebtId(), "bookingId", debt.getBookingId(),
                "ticketId", debt.getTicketId(), "customerId", debt.getCustomerId(),
                "customerName", debt.getCustomerName(), "email", debt.getCustomerEmail(),
                "licensePlate", debt.getLicensePlate(), "amount", debt.getAmount(),
                "dueAt", JsonResponse.fmtDateOrNull(debt.getDueAt(), DATE_PATTERN), "status", debt.getStatus(),
                "blacklistId", debt.getBlacklistId(),
                "createdAt", JsonResponse.fmtDateOrNull(debt.getCreatedAt(), DATE_PATTERN),
                "paymentRequest", paymentRequest);
    }

    private String trimToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }
}
