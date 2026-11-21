package controller.monthlypass;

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
import dto.MonthlyPassPlan;
import dto.Vehicletype;
import utils.AuthUtils;
import utils.JsonResponse;
import utils.SessionManager;

/**
 * Administrative management of monthly-pass pricing tiers ({@code /api/v1/monthly-pass-plans}).
 *
 * <ul>
 *   <li>{@code GET  /api/v1/monthly-pass-plans} — list all plans (including inactive tiers)</li>
 *   <li>{@code POST /api/v1/monthly-pass-plans} — create a new plan tier</li>
 *   <li>{@code PUT  /api/v1/monthly-pass-plans/{id}} — update an existing plan tier</li>
 * </ul>
 */
@WebServlet(name = "MonthlyPassPlanController", urlPatterns = {
        "/api/v1/monthly-pass-plans",
        "/api/v1/monthly-pass-plans/*" })
public class MonthlyPassPlanController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;
    private final SessionManager sessionDao = MonthlyPassSupport.staffSessionStore();

    @Override
    protected String getAllowedMethods() {
        return "GET, POST, PUT, OPTIONS";
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        JsonResponse.prepare(response);
        if (AuthUtils.requireRole(request, response, sessionDao, "admin", "manager") == null) {
            return;
        }
        if (pathSegments(request).length != 0) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            return;
        }
        MonthlyPassSupport.passDao().updateStatusForExpiredPasses();
        List<MonthlyPassPlan> allPlans = MonthlyPassSupport.planDao().findMonthlyPassPlanEntities();
        JsonResponse.ok(response, "plans", MonthlyPassSupport.plansList(allPlans));
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");
        JsonResponse.prepare(response);

        String token = AuthUtils.requireRole(request, response, sessionDao, "admin", "manager");
        if (token == null) return;
        if (pathSegments(request).length != 0) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            return;
        }

        String rawBody = readBody(request);
        JsonObject json = parseJsonObject(rawBody);
        Map<String, String> form = parseFormBody(rawBody);

        String name = extractParam(request, json, form, "planName");
        String priceStr = extractParam(request, json, form, "price");
        String vehicleTypeIdStr = extractParam(request, json, form, "vehicleTypeId");
        String description = extractParam(request, json, form, "description");
        if (name == null || name.trim().isEmpty() || priceStr == null || priceStr.trim().isEmpty()
                || vehicleTypeIdStr == null || vehicleTypeIdStr.trim().isEmpty()) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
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
            JsonResponse.created(response, "message", "Plan created successfully.");
        } catch (Exception e) {
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to create plan: " + e.getMessage());
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");
        JsonResponse.prepare(response);

        String token = AuthUtils.requireRole(request, response, sessionDao, "admin", "manager");
        if (token == null) return;

        String rawBody = readBody(request);
        JsonObject json = parseJsonObject(rawBody);
        Map<String, String> form = parseFormBody(rawBody);

        String[] segs = pathSegments(request);
        Integer planId = segs.length == 1
                ? parsePositiveInt(segs[0])
                : parsePositiveInt(extractParam(request, json, form, "planId"));
        if (planId == null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Valid Plan ID is required.");
            return;
        }

        try {
            MonthlyPassPlan plan = MonthlyPassSupport.planDao().findMonthlyPassPlan(planId.intValue());
            if (plan == null) {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Plan not found.");
                return;
            }
            BigDecimal previousPrice = plan.getMonthlyPrice();
            Boolean previousActive = plan.getIsActive();
            String name = extractParam(request, json, form, "planName");
            if (name != null && !name.trim().isEmpty()) plan.setPlanName(name.trim());
            String priceStr = extractParam(request, json, form, "price");
            if (priceStr != null && !priceStr.trim().isEmpty()) plan.setMonthlyPrice(new BigDecimal(priceStr.trim()));
            String description = extractParam(request, json, form, "description");
            if (description != null) plan.setDescription(description.trim());
            String activeStr = extractParam(request, json, form, "isActive");
            if (activeStr != null) {
                plan.setIsActive("true".equalsIgnoreCase(activeStr.trim()) || "1".equals(activeStr.trim()));
            }
            MonthlyPassSupport.planDao().edit(plan);
            MonthlyPassSupport.auditDao().record(MonthlyPassSupport.resolveStaffId(request),
                    "MONTHLY_PASS_PLAN_UPDATE", "MonthlyPassPlan", String.valueOf(plan.getPlanId()),
                    "price=" + previousPrice + "->" + plan.getMonthlyPrice()
                            + ", active=" + previousActive + "->" + plan.getIsActive());
            JsonResponse.ok(response, "message", "Plan updated successfully.");
        } catch (Exception e) {
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to update plan: " + e.getMessage());
        }
    }
}
