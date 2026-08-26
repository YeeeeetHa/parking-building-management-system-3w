package controller.monthlypass;

import java.io.IOException;
import java.util.Date;
import java.util.Scanner;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dto.Customer;
import dto.MonthlyPass;
import dto.MonthlyPassPlan;
import dto.Paymentmethod;
import utils.VNPayService;

/**
 * Purchases and activates a monthly pass.
 */
@WebServlet(name = "MonthlyPassPurchaseController", urlPatterns = { "/api/v1/monthly-pass/purchase" })
public class MonthlyPassPurchaseController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");
        MonthlyPassSupport.prepareJson(response);
        String body = readBody(request);

        Integer customerId = MonthlyPassSupport.resolveCustomerId(request);
        if (customerId == null) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Please log in to purchase a monthly pass.");
            return;
        }

        String planIdStr = MonthlyPassSupport.extractParam(request, body, "planId");
        String licensePlate = MonthlyPassSupport.extractParam(request, body, "licensePlate");
        String paymentMethod = MonthlyPassSupport.extractParam(request, body, "paymentMethod");

        if (planIdStr == null || licensePlate == null || licensePlate.trim().isEmpty()) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Plan selection and license plate are required.");
            return;
        }

        Integer planId;
        try {
            planId = Integer.parseInt(planIdStr);
        } catch (NumberFormatException e) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid plan ID format.");
            return;
        }

        MonthlyPassPlan plan = MonthlyPassSupport.planDao().findMonthlyPassPlan(planId);
        if (plan == null || !Boolean.TRUE.equals(plan.getIsActive())) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Selected monthly pass plan is inactive or no longer available.");
            return;
        }

        String cleanPlate = licensePlate.trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
        MonthlyPass existing = MonthlyPassSupport.passDao().findActiveByLicensePlate(cleanPlate);
        if (existing != null) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_CONFLICT,
                    "Vehicle (" + cleanPlate + ") already has an active monthly pass valid until "
                            + MonthlyPassSupport.formatDate(existing.getEndDate()) + ".");
            return;
        }

        boolean approved = service.VehicleService.getInstance().isPlateApproved(licensePlate);
        if (!approved) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "This temporary license plate is pending approval. You must wait for admin approval before you can register a monthly pass.");
            return;
        }

        Customer cust = MonthlyPassSupport.customerDao().findCustomer(customerId);
        if (cust == null) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_FORBIDDEN, "Customer account not found.");
            return;
        }

        boolean isPlateBl = utils.JpaFactory.getBlacklistController().isLicensePlateBlacklisted(cleanPlate);
        boolean isEmailBl = cust.getEmail() != null && utils.JpaFactory.getBlacklistController().isEmailBlacklisted(cust.getEmail());
        if (isPlateBl || isEmailBl) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_FORBIDDEN,
                    "This vehicle or customer account is currently blacklisted and cannot purchase a monthly pass.");
            return;
        }

        try {
            long nowMs = System.currentTimeMillis();
            long durationMs = 30L * 86400_000L;
            Date startDate = new Date(nowMs);
            Date endDate = new Date(nowMs + durationMs);

            MonthlyPass pass = new MonthlyPass();
            pass.setCustomer(cust);
            pass.setPlan(plan);
            pass.setPassCode("MP-" + cleanPlate + "-" + (nowMs % 100000L));
            pass.setLicensePlate(cleanPlate);
            pass.setVehicleType(plan.getVehicleType());
            pass.setStartDate(startDate);
            pass.setEndDate(endDate);

            approved = service.VehicleService.getInstance().isPlateApproved(licensePlate);
            String targetStatus = approved ? "ACTIVE" : "PENDING_APPROVAL";

            boolean isRealVnpay = "VNPay_Sandbox".equalsIgnoreCase(paymentMethod)
                    || "VNPay".equalsIgnoreCase(paymentMethod);
            pass.setStatus(isRealVnpay ? "PENDING_PAYMENT" : targetStatus);
            pass.setPricePaid(plan.getMonthlyPrice());
            pass.setTotalPaid(isRealVnpay ? java.math.BigDecimal.ZERO : plan.getMonthlyPrice());
            pass.setRenewalCount(0);

            int paymentMethodId = (paymentMethod != null && paymentMethod.equalsIgnoreCase("CASH")) ? 1 : 2;
            pass.setPaymentMethod(new Paymentmethod(paymentMethodId));
            pass.setCreatedAt(new Date());

            String txnRef = isRealVnpay ? "MP" + nowMs + "-" + Math.abs((cleanPlate + customerId).hashCode()) : null;
            pass.setVnpayTxnRef(txnRef);
            if (!MonthlyPassSupport.passDao().createIfNotActive(pass)) {
                MonthlyPassSupport.writeError(response, HttpServletResponse.SC_CONFLICT,
                        "Vehicle (" + cleanPlate + ") already has an active monthly pass registered concurrently.");
                return;
            }

            if (isRealVnpay) {
                String returnUrl = MonthlyPassSupport.getFrontendUrl() + "/api/v1/monthly-pass/vnpay-return";
                long amountToPay = plan.getMonthlyPrice().longValue();
                String paymentUrl = VNPayService.buildPaymentUrl(amountToPay, txnRef,
                        "Thanh toan ve thang " + cleanPlate, returnUrl, MonthlyPassSupport.getClientIp(request));
                response.setStatus(HttpServletResponse.SC_CREATED);
                response.getWriter().write("{\"success\":true,\"requiresRedirect\":true,"
                        + "\"message\":\"Redirecting to VNPay\",\"paymentUrl\":\"" + paymentUrl
                        + "\",\"pass\":" + MonthlyPassSupport.passToJson(pass) + "}");
                return;
            }

            response.setStatus(HttpServletResponse.SC_CREATED);
            response.getWriter().write("{\"success\":true,\"message\":\"Monthly pass activated successfully.\",\"pass\":"
                    + MonthlyPassSupport.passToJson(pass) + "}");
        } catch (Exception e) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to activate monthly pass: " + e.getMessage());
        }
    }

    private String readBody(HttpServletRequest request) throws IOException {
        try (Scanner scanner = new Scanner(request.getInputStream(), "UTF-8")) {
            return scanner.useDelimiter("\\A").hasNext() ? scanner.next() : "";
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        MonthlyPassSupport.cors(response);
    }
}
