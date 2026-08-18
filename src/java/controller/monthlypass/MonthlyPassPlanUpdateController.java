package controller.monthlypass;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.Scanner;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dto.MonthlyPassPlan;

/**
 * Updates an existing monthly-pass pricing plan (admin only).
 */
@WebServlet(name = "MonthlyPassPlanUpdateController", urlPatterns = { "/api/v1/monthly-pass/plan/update" })
public class MonthlyPassPlanUpdateController extends HttpServlet {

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
        String planIdStr = MonthlyPassSupport.extractParam(request, body, "planId");
        if (planIdStr == null) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Plan ID is required.");
            return;
        }
        try {
            MonthlyPassPlan plan = MonthlyPassSupport.planDao()
                    .findMonthlyPassPlan(Integer.parseInt(planIdStr.trim()));
            if (plan == null) {
                MonthlyPassSupport.writeError(response, HttpServletResponse.SC_NOT_FOUND, "Plan not found.");
                return;
            }
            BigDecimal previousPrice = plan.getMonthlyPrice();
            Boolean previousActive = plan.getIsActive();
            String name = MonthlyPassSupport.extractParam(request, body, "planName");
            if (name != null && !name.trim().isEmpty()) plan.setPlanName(name.trim());
            String priceStr = MonthlyPassSupport.extractParam(request, body, "price");
            if (priceStr != null && !priceStr.trim().isEmpty()) plan.setMonthlyPrice(new BigDecimal(priceStr.trim()));
            String description = MonthlyPassSupport.extractParam(request, body, "description");
            if (description != null) plan.setDescription(description.trim());
            String activeStr = MonthlyPassSupport.extractParam(request, body, "isActive");
            if (activeStr != null) plan.setIsActive("true".equalsIgnoreCase(activeStr.trim())
                    || "1".equals(activeStr.trim()));
            MonthlyPassSupport.planDao().edit(plan);
            MonthlyPassSupport.auditDao().record(MonthlyPassSupport.resolveStaffId(request),
                    "MONTHLY_PASS_PLAN_UPDATE", "MonthlyPassPlan", String.valueOf(plan.getPlanId()),
                    "price=" + previousPrice + "->" + plan.getMonthlyPrice()
                            + ", active=" + previousActive + "->" + plan.getIsActive());
            response.getWriter().write("{\"success\":true,\"message\":\"Plan updated successfully.\"}");
        } catch (Exception e) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to update plan: " + e.getMessage());
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        MonthlyPassSupport.cors(response);
    }
}
