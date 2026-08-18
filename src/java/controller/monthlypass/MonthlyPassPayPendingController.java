package controller.monthlypass;

import java.io.IOException;
import java.util.Scanner;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dto.MonthlyPass;
import utils.VNPayService;

/**
 * Initiates payment for a monthly pass currently in PENDING_PAYMENT state.
 */
@WebServlet(name = "MonthlyPassPayPendingController", urlPatterns = { "/api/v1/monthly-pass/pay-pending" })
public class MonthlyPassPayPendingController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");
        MonthlyPassSupport.prepareJson(response);
        String body;
        try (Scanner scanner = new Scanner(request.getInputStream(), "UTF-8")) {
            body = scanner.useDelimiter("\\A").hasNext() ? scanner.next() : "";
        }

        Integer customerId = MonthlyPassSupport.resolveCustomerId(request);
        if (customerId == null) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Please log in to make a payment.");
            return;
        }

        String passIdStr = MonthlyPassSupport.extractParam(request, body, "passId");
        if (passIdStr == null) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Missing pass ID.");
            return;
        }

        Integer passId;
        try {
            passId = Integer.parseInt(passIdStr);
        } catch (NumberFormatException e) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid pass ID format.");
            return;
        }

        MonthlyPass pass = MonthlyPassSupport.passDao().findMonthlyPass(passId);
        if (pass == null) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_NOT_FOUND, "Monthly pass not found.");
            return;
        }

        boolean isOwner = pass.getCustomer() != null && pass.getCustomer().getCustomerId().equals(customerId);
        if (!isOwner) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_FORBIDDEN,
                    "Access denied for modifying this pass.");
            return;
        }

        if (!"PENDING_PAYMENT".equalsIgnoreCase(pass.getStatus())) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "This pass is not pending payment.");
            return;
        }

        boolean approved = service.VehicleService.getInstance().isPlateApproved(pass.getLicensePlate());
        if (!approved) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "This temporary license plate is pending approval. You must wait for admin approval before you can pay for this pass.");
            return;
        }

        try {
            long nowMs = System.currentTimeMillis();
            String txnRef = "MP" + nowMs + "-" + Math.abs((pass.getLicensePlate() + customerId).hashCode());
            pass.setVnpayTxnRef(txnRef);
            MonthlyPassSupport.passDao().edit(pass);

            String paymentUrl = VNPayService.buildPaymentUrl(
                    pass.getPlan().getMonthlyPrice().longValue(),
                    txnRef,
                    "SmartParking Pass " + pass.getPlan().getPlanName(),
                    MonthlyPassSupport.getFrontendUrl() + "/api/v1/monthly-pass/vnpay-return",
                    MonthlyPassSupport.getClientIp(request));

            response.getWriter().write("{\"success\":true,\"requiresRedirect\":true,\"paymentUrl\":\""
                    + MonthlyPassSupport.escape(paymentUrl) + "\"}");
        } catch (Exception e) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to initiate payment: " + e.getMessage());
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        MonthlyPassSupport.cors(response);
    }
}
