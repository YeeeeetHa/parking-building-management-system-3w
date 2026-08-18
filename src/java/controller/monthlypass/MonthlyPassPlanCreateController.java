package controller.monthlypass;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.Date;
import java.util.Scanner;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dto.MonthlyPassPlan;
import dto.Vehicletype;

/**
 * Creates a new monthly-pass pricing plan (admin only).
 */
@WebServlet(name = "MonthlyPassPlanCreateController", urlPatterns = { "/api/v1/monthly-pass/plan/create" })
public class MonthlyPassPlanCreateController extends HttpServlet {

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
        if (!"admin".equals(role)) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_FORBIDDEN,
                    "Plan tier creation and modification is restricted to System Administrators.");
            return;
        }
        String name = MonthlyPassSupport.extractParam(request, body, "planName");
        String priceStr = MonthlyPassSupport.extractParam(request, body, "price");
        String vehicleTypeIdStr = MonthlyPassSupport.extractParam(request, body, "vehicleTypeId");
        String description = MonthlyPassSupport.extractParam(request, body, "description");
        if (name == null || name.trim().isEmpty() || priceStr == null || priceStr.trim().isEmpty()
                || vehicleTypeIdStr == null || vehicleTypeIdStr.trim().isEmpty()) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Plan name, vehicle type, and monthly price are required.");
            return;
        }
        try {
            MonthlyPassPlan plan = new MonthlyPassPlan();
            plan.setPlanName(name.trim());
            plan.setMonthlyPrice(new BigDecimal(priceStr.trim()));
            plan.setVehicleType(new Vehicletype(Integer.parseInt(vehicleTypeIdStr.trim())));
            plan.setDescription(description == null ? "" : description.trim());
            plan.setIsActive(true);
            plan.setCreatedAt(new Date());
            MonthlyPassSupport.planDao().create(plan);
            MonthlyPassSupport.auditDao().record(MonthlyPassSupport.resolveStaffId(request),
                    "MONTHLY_PASS_PLAN_CREATE", "MonthlyPassPlan", String.valueOf(plan.getPlanId()),
                    "vehicleTypeId=" + vehicleTypeIdStr.trim() + ", price=" + plan.getMonthlyPrice());
            response.setStatus(HttpServletResponse.SC_CREATED);
            response.getWriter().write("{\"success\":true,\"message\":\"Plan created successfully.\"}");
        } catch (Exception e) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to create plan: " + e.getMessage());
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        MonthlyPassSupport.cors(response);
    }
}
