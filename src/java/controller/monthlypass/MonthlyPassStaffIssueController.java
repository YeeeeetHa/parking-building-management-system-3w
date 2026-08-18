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

/**
 * Issues a monthly pass on behalf of a customer (admin/manager).
 */
@WebServlet(name = "MonthlyPassStaffIssueController", urlPatterns = { "/api/v1/monthly-pass/staff-issue" })
public class MonthlyPassStaffIssueController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");
        MonthlyPassSupport.prepareJson(response);
        String body;
        try (Scanner scanner = new Scanner(request.getInputStream(), "UTF-8")) {
            body = scanner.useDelimiter("\\A").hasNext() ? scanner.next() : "";
        }

        String role = MonthlyPassSupport.getStaffRole(request);
        if (!"admin".equals(role) && !"manager".equals(role)) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_FORBIDDEN,
                    "Direct pass issuance is restricted to Administrators and Managers.");
            return;
        }
        String customerIdStr = MonthlyPassSupport.extractParam(request, body, "customerId");
        String identifier = MonthlyPassSupport.extractParam(request, body, "identifier");
        String planIdStr = MonthlyPassSupport.extractParam(request, body, "planId");
        String licensePlate = MonthlyPassSupport.extractParam(request, body, "licensePlate");
        String paymentMethod = MonthlyPassSupport.extractParam(request, body, "paymentMethod");
        if (planIdStr == null || licensePlate == null) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Plan ID and license plate are required.");
            return;
        }
        Customer cust = null;
        if (customerIdStr != null && !customerIdStr.trim().isEmpty()) {
            cust = MonthlyPassSupport.customerDao().findCustomer(Integer.parseInt(customerIdStr.trim()));
        } else if (identifier != null && !identifier.trim().isEmpty()) {
            cust = MonthlyPassSupport.customerDao().findByEmail(identifier.trim().toLowerCase());
            if (cust == null) cust = MonthlyPassSupport.customerDao().findByPhone(identifier.trim());
        }
        if (cust == null) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_NOT_FOUND,
                    "Target customer account could not be found.");
            return;
        }
        MonthlyPassPlan plan = MonthlyPassSupport.planDao()
                .findMonthlyPassPlan(Integer.parseInt(planIdStr.trim()));
        if (plan == null) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_NOT_FOUND,
                    "Selected monthly pass plan is invalid.");
            return;
        }
        String cleanPlate = licensePlate.trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
        MonthlyPass existing = MonthlyPassSupport.passDao().findActiveByLicensePlate(cleanPlate);
        if (existing != null) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_CONFLICT,
                    "Vehicle plate (" + cleanPlate + ") already possesses an active subscription.");
            return;
        }
        try {
            long nowMs = System.currentTimeMillis();
            Date startDate = new Date(nowMs);
            Date endDate = new Date(nowMs + (30L * 86400_000L));
            MonthlyPass pass = new MonthlyPass();
            pass.setCustomer(cust);
            pass.setPlan(plan);
            pass.setPassCode("MP-" + cleanPlate + "-" + (nowMs % 100000L));
            pass.setLicensePlate(cleanPlate);
            pass.setVehicleType(plan.getVehicleType());
            pass.setStartDate(startDate);
            pass.setEndDate(endDate);

            boolean approved = service.VehicleService.getInstance().isPlateApproved(licensePlate);
            String targetStatus = approved ? "ACTIVE" : "PENDING_APPROVAL";

            pass.setStatus(targetStatus);
            pass.setPricePaid(plan.getMonthlyPrice());
            pass.setTotalPaid(plan.getMonthlyPrice());
            pass.setRenewalCount(0);
            int paymentMethodId = (paymentMethod != null && paymentMethod.equalsIgnoreCase("CASH")) ? 1 : 2;
            pass.setPaymentMethod(new Paymentmethod(paymentMethodId));
            pass.setCreatedAt(new Date());

            if (!MonthlyPassSupport.passDao().createIfNotActive(pass)) {
                MonthlyPassSupport.writeError(response, HttpServletResponse.SC_CONFLICT,
                        "Concurrent subscription creation detected for vehicle plate.");
                return;
            }
            MonthlyPassSupport.auditDao().record(MonthlyPassSupport.resolveStaffId(request),
                    "MONTHLY_PASS_STAFF_ISSUE", "MonthlyPass", String.valueOf(pass.getPassId()),
                    "customerId=" + cust.getCustomerId() + ", planId=" + plan.getPlanId()
                            + ", plate=" + cleanPlate + ", status=" + targetStatus);
            response.setStatus(HttpServletResponse.SC_CREATED);
            response.getWriter().write("{\"success\":true,\"message\":\"Pass issued successfully to customer.\","
                    + "\"pass\":" + MonthlyPassSupport.passToJson(pass) + "}");
        } catch (Exception e) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Staff issuance failed: " + e.getMessage());
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        MonthlyPassSupport.cors(response);
    }
}
