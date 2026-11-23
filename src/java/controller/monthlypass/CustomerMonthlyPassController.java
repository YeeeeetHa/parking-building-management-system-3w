package controller.monthlypass;

import dao.BlacklistJpaController;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import java.util.Map;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.google.gson.JsonObject;

import controller.BaseHttpServlet;
import dto.Customer;
import dto.MonthlyPass;
import dto.MonthlyPassPlan;
import dto.Paymentmethod;
import service.VehicleService;
import utils.JpaFactory;
import utils.JsonResponse;
import utils.VNPayService;

/**
 * Customer self-service monthly pass endpoints under {@code /api/v1/customer/monthly-passes}.
 *
 * <ul>
 *   <li>{@code GET  /api/v1/customer/monthly-passes} — list customer's passes</li>
 *   <li>{@code POST /api/v1/customer/monthly-passes} — purchase a monthly pass</li>
 *   <li>{@code POST /api/v1/customer/monthly-passes/{id}/renew} — renew an owned pass</li>
 *   <li>{@code POST /api/v1/customer/monthly-passes/{id}/pay} — pay a PENDING_PAYMENT pass</li>
 *   <li>{@code POST /api/v1/customer/monthly-passes/{id}/suspend} — pause an owned pass</li>
 *   <li>{@code POST /api/v1/customer/monthly-passes/{id}/resume} — resume an owned pass</li>
 *   <li>{@code POST /api/v1/customer/monthly-passes/{id}/deactivate} — cancel an owned pass</li>
 *   <li>{@code PUT  /api/v1/customer/monthly-passes/{id}/license-plate} — update license plate</li>
 * </ul>
 */
@WebServlet(name = "CustomerMonthlyPassController", urlPatterns = {
        "/api/v1/customer/monthly-passes",
        "/api/v1/customer/monthly-passes/*" })
public class CustomerMonthlyPassController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected String getAllowedMethods() {
        return "GET, POST, PUT, OPTIONS";
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        JsonResponse.prepare(response);
        MonthlyPassSupport.passDao().updateStatusForExpiredPasses();
        Integer customerId = resolveCustomerId(request);
        if (customerId == null) {
            JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Please log in to view your monthly passes.");
            return;
        }
        if (pathSegments(request).length != 0) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            return;
        }
        List<MonthlyPass> list = MonthlyPassSupport.passDao().findByCustomerId(customerId);
        JsonResponse.ok(response, "passes", MonthlyPassSupport.passesList(list));
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");
        JsonResponse.prepare(response);

        Integer customerId = resolveCustomerId(request);
        if (customerId == null) {
            JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Please log in to manage your monthly passes.");
            return;
        }

        String[] segs = pathSegments(request);
        if (segs.length == 0) {
            handlePurchase(request, response, customerId);
            return;
        }
        if (segs.length != 2) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            return;
        }

        Integer passId = parsePositiveInt(segs[0]);
        if (passId == null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid pass ID format.");
            return;
        }
        MonthlyPass pass = loadOwnedPass(response, passId, customerId);
        if (pass == null) return;

        String rawBody = readBody(request);
        JsonObject json = parseJsonObject(rawBody);
        Map<String, String> form = parseFormBody(rawBody);

        String action = segs[1];
        try {
            if ("renew".equals(action)) {
                String paymentMethod = extractParam(request, json, form, "paymentMethod");
                MonthlyPassSupport.executeRenew(request, response, pass, paymentMethod);
            } else if ("pay".equals(action)) {
                handlePayPending(request, response, pass, customerId);
            } else if ("suspend".equals(action)) {
                MonthlyPassSupport.executeSuspend(response, pass);
            } else if ("resume".equals(action)) {
                MonthlyPassSupport.executeResume(response, pass);
            } else if ("deactivate".equals(action)) {
                String reason = extractParam(request, json, form, "reason");
                MonthlyPassSupport.executeDeactivate(response, pass, reason);
            } else {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Unknown monthly pass action.");
            }
        } catch (Exception e) {
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Monthly pass operation failed: " + e.getMessage());
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");
        JsonResponse.prepare(response);

        Integer customerId = resolveCustomerId(request);
        if (customerId == null) {
            JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED, "Please log in to update your pass.");
            return;
        }

        String[] segs = pathSegments(request);
        if (segs.length != 2 || !"license-plate".equals(segs[1])) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            return;
        }
        Integer passId = parsePositiveInt(segs[0]);
        if (passId == null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid pass ID.");
            return;
        }
        MonthlyPass pass = loadOwnedPass(response, passId, customerId);
        if (pass == null) return;

        String rawBody = readBody(request);
        JsonObject json = parseJsonObject(rawBody);
        Map<String, String> form = parseFormBody(rawBody);
        String newPlate = extractParam(request, json, form, "licensePlate");
        if (newPlate == null || newPlate.trim().isEmpty()) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "New license plate is required.");
            return;
        }
        try {
            MonthlyPassSupport.executeChangePlate(response, pass, newPlate);
        } catch (Exception e) {
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to update license plate: " + e.getMessage());
        }
    }

    private MonthlyPass loadOwnedPass(HttpServletResponse response, Integer passId, Integer customerId)
            throws IOException {
        MonthlyPass pass = MonthlyPassSupport.passDao().findMonthlyPass(passId);
        if (pass == null) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Subscription record not found.");
            return null;
        }
        boolean isOwner = pass.getCustomer() != null && customerId.equals(pass.getCustomer().getCustomerId());
        if (!isOwner) {
            JsonResponse.error(response, HttpServletResponse.SC_FORBIDDEN, "Access denied for modifying this pass.");
            return null;
        }
        return pass;
    }

    private void handlePurchase(HttpServletRequest request, HttpServletResponse response, Integer customerId)
            throws IOException {
        String rawBody = readBody(request);
        JsonObject json = parseJsonObject(rawBody);
        Map<String, String> form = parseFormBody(rawBody);

        String planIdStr = extractParam(request, json, form, "planId");
        String licensePlate = extractParam(request, json, form, "licensePlate");
        String paymentMethod = extractParam(request, json, form, "paymentMethod");

        if (planIdStr == null || licensePlate == null || licensePlate.trim().isEmpty()) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Plan selection and license plate are required.");
            return;
        }
        Integer planId = parsePositiveInt(planIdStr);
        if (planId == null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid plan ID format.");
            return;
        }

        MonthlyPassPlan plan = MonthlyPassSupport.planDao().findMonthlyPassPlan(planId);
        if (plan == null || !Boolean.TRUE.equals(plan.getIsActive())) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Selected monthly pass plan is inactive or no longer available.");
            return;
        }

        String cleanPlate = licensePlate.trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
        MonthlyPass existing = MonthlyPassSupport.passDao().findActiveByLicensePlate(cleanPlate);
        if (existing != null) {
            JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                    "Vehicle (" + cleanPlate + ") already has an active monthly pass valid until "
                            + MonthlyPassSupport.formatDate(existing.getEndDate()) + ".");
            return;
        }

        if (!VehicleService.getInstance().isPlateApproved(licensePlate)) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "This temporary license plate is pending approval. You must wait for admin approval before you can register a monthly pass.");
            return;
        }

        Customer cust = MonthlyPassSupport.customerDao().findCustomer(customerId);
        if (cust == null) {
            JsonResponse.error(response, HttpServletResponse.SC_FORBIDDEN, "Customer account not found.");
            return;
        }

        boolean isPlateBl = JpaFactory.get(BlacklistJpaController.class).isLicensePlateBlacklisted(cleanPlate);
        boolean isEmailBl = cust.getEmail() != null && JpaFactory.get(BlacklistJpaController.class).isEmailBlacklisted(cust.getEmail());
        if (isPlateBl || isEmailBl) {
            JsonResponse.error(response, HttpServletResponse.SC_FORBIDDEN,
                    "This vehicle or customer account is currently blacklisted and cannot purchase a monthly pass.");
            return;
        }

        try {
            long nowMs = System.currentTimeMillis();
            Date startDate = new Date(nowMs);
            Date endDate = new Date(nowMs + 30L * 86400_000L);

            MonthlyPass pass = new MonthlyPass();
            pass.setCustomer(cust);
            pass.setPlan(plan);
            pass.setPassCode("MP-" + cleanPlate + "-" + (nowMs % 100000L));
            pass.setLicensePlate(cleanPlate);
            pass.setVehicleType(plan.getVehicleType());
            pass.setStartDate(startDate);
            pass.setEndDate(endDate);

            boolean isRealVnpay = "VNPay_Sandbox".equalsIgnoreCase(paymentMethod)
                    || "VNPay".equalsIgnoreCase(paymentMethod);
            pass.setStatus(isRealVnpay ? "PENDING_PAYMENT" : "ACTIVE");
            pass.setPricePaid(plan.getMonthlyPrice());
            pass.setTotalPaid(isRealVnpay ? BigDecimal.ZERO : plan.getMonthlyPrice());
            pass.setRenewalCount(0);

            int paymentMethodId = (paymentMethod != null && paymentMethod.equalsIgnoreCase("CASH")) ? 1 : 2;
            pass.setPaymentMethod(new Paymentmethod(paymentMethodId));
            pass.setCreatedAt(new Date());

            String txnRef = isRealVnpay ? "MP" + nowMs + "-" + Math.abs((cleanPlate + customerId).hashCode()) : null;
            pass.setVnpayTxnRef(txnRef);
            if (!MonthlyPassSupport.passDao().createIfNotActive(pass)) {
                JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                        "Vehicle (" + cleanPlate + ") already has an active monthly pass registered concurrently.");
                return;
            }

            if (isRealVnpay) {
                String returnUrl = MonthlyPassSupport.getFrontendUrl() + "/api/v1/callbacks/vnpay/monthly-passes";
                long amountToPay = plan.getMonthlyPrice().longValue();
                String paymentUrl = VNPayService.buildPaymentUrl(amountToPay, txnRef,
                        "Thanh toan ve thang " + cleanPlate, returnUrl, MonthlyPassSupport.getClientIp(request));
                JsonResponse.created(response, "requiresRedirect", true, "message", "Redirecting to VNPay",
                        "paymentUrl", JsonResponse.str(paymentUrl), "pass", MonthlyPassSupport.passMap(pass));
                return;
            }

            JsonResponse.created(response, "message", "Monthly pass activated successfully.",
                    "pass", MonthlyPassSupport.passMap(pass));
        } catch (Exception e) {
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to activate monthly pass: " + e.getMessage());
        }
    }

    private void handlePayPending(HttpServletRequest request, HttpServletResponse response,
            MonthlyPass pass, Integer customerId) throws Exception {
        if (!"PENDING_PAYMENT".equalsIgnoreCase(pass.getStatus())) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "This pass is not pending payment.");
            return;
        }
        if (!VehicleService.getInstance().isPlateApproved(pass.getLicensePlate())) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "This temporary license plate is pending approval. You must wait for admin approval before you can pay for this pass.");
            return;
        }

        long nowMs = System.currentTimeMillis();
        String txnRef = "MP" + nowMs + "-" + Math.abs((pass.getLicensePlate() + customerId).hashCode());
        pass.setVnpayTxnRef(txnRef);
        MonthlyPassSupport.passDao().edit(pass);

        String paymentUrl = VNPayService.buildPaymentUrl(
                pass.getPlan().getMonthlyPrice().longValue(),
                txnRef,
                "SmartParking Pass " + pass.getPlan().getPlanName(),
                MonthlyPassSupport.getFrontendUrl() + "/api/v1/callbacks/vnpay/monthly-passes",
                MonthlyPassSupport.getClientIp(request));

        JsonResponse.ok(response, "requiresRedirect", true, "paymentUrl", JsonResponse.str(paymentUrl));
    }
}
