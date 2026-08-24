package controller.monthlypass;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.Date;
import java.util.Scanner;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dto.MonthlyPass;
import utils.VNPayService;

/**
 * Renews a monthly pass for 30 additional days.
 */
@WebServlet(name = "MonthlyPassRenewController", urlPatterns = { "/api/v1/monthly-pass/renew" })
public class MonthlyPassRenewController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");
        MonthlyPassSupport.prepareJson(response);
        String body;
        try (Scanner scanner = new Scanner(request.getInputStream(), "UTF-8")) {
            body = scanner.useDelimiter("\\A").hasNext() ? scanner.next() : "";
        }

        String passIdStr = MonthlyPassSupport.extractParam(request, body, "passId");
        String paymentMethod = MonthlyPassSupport.extractParam(request, body, "paymentMethod");
        if (passIdStr == null) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Missing pass ID to renew.");
            return;
        }
        Integer passId;
        try {
            passId = Integer.parseInt(passIdStr);
        } catch (NumberFormatException exception) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Invalid pass ID format.");
            return;
        }
        MonthlyPass pass = MonthlyPassSupport.passDao().findMonthlyPass(passId);
        if (pass == null) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_NOT_FOUND,
                    "Subscription record not found.");
            return;
        }
        boolean isStaff = MonthlyPassSupport.isStaffAuthenticated(request);
        Integer custId = MonthlyPassSupport.resolveCustomerId(request);
        boolean isOwner = custId != null && pass.getCustomer() != null
                && pass.getCustomer().getCustomerId().equals(custId);
        if (!isStaff && !isOwner) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_FORBIDDEN,
                    "Access denied for renewing this pass.");
            return;
        }
        try {
            boolean isRealVnpay = "VNPay_Sandbox".equalsIgnoreCase(paymentMethod)
                    || "VNPay".equalsIgnoreCase(paymentMethod);

            long baseMs = pass.getEndDate() != null && pass.getEndDate().after(new Date())
                    ? pass.getEndDate().getTime() : System.currentTimeMillis();
            long extensionMs = 30L * 86400_000L;
            Date previousEnd = pass.getEndDate() != null ? pass.getEndDate() : new Date(baseMs);
            Date newEnd = new Date(baseMs + extensionMs);
            BigDecimal price = pass.getPlan().getMonthlyPrice();

            if (isRealVnpay) {
                String txnRef = "RN" + System.currentTimeMillis() + "-" + pass.getPassId();
                long amountToPay = price.longValue();

                MonthlyPassSupport.passDao().createPendingVnpayRenewal(
                        pass.getPassId(), 2, previousEnd, newEnd, price, txnRef);

                String returnUrl = MonthlyPassSupport.getFrontendUrl() + "/api/v1/monthly-pass/vnpay-return";
                String paymentUrl = VNPayService.buildPaymentUrl(amountToPay, txnRef,
                        "Gia han ve thang " + pass.getLicensePlate(), returnUrl,
                        MonthlyPassSupport.getClientIp(request));

                response.getWriter().write("{\"success\":true,\"requiresRedirect\":true,"
                        + "\"message\":\"Redirecting to VNPay Sandbox\",\"paymentUrl\":\"" + paymentUrl
                        + "\",\"pass\":" + MonthlyPassSupport.passToJson(pass) + "}");
                return;
            }

            boolean renewed = MonthlyPassSupport.passDao().renew(pass.getPassId(), 1);
            if (!renewed) {
                MonthlyPassSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Pass cannot be renewed.");
                return;
            }
            pass = MonthlyPassSupport.passDao().findMonthlyPass(pass.getPassId());
            response.getWriter().write("{\"success\":true,\"message\":\"Pass renewed successfully for 30 additional days.\","
                    + "\"pass\":" + MonthlyPassSupport.passToJson(pass) + "}");
        } catch (Exception e) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Renewal failed: " + e.getMessage());
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        MonthlyPassSupport.cors(response);
    }
}
