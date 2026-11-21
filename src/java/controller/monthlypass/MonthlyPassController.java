package controller.monthlypass;

import java.io.IOException;
import java.math.BigDecimal;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Map;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.google.gson.JsonObject;

import controller.BaseHttpServlet;
import dao.MonthlyPassJpaController;
import dto.Customer;
import dto.MonthlyPass;
import dto.MonthlyPassPlan;
import dto.Paymentmethod;
import service.VehicleService;
import utils.AuthUtils;
import utils.JsonResponse;
import utils.SessionManager;

/**
 * Staff/manager/admin monthly pass management API under {@code /api/v1/monthly-passes}.
 *
 * <ul>
 *   <li>{@code GET  /api/v1/monthly-passes} — directory &amp; stats (admin, manager)</li>
 *   <li>{@code POST /api/v1/monthly-passes} — staff-issued pass (admin, manager)</li>
 *   <li>{@code POST /api/v1/monthly-passes/{id}/deactivate} — deactivate pass (admin, manager)</li>
 *   <li>{@code POST /api/v1/monthly-passes/{id}/renew} — renew pass (admin, manager, staff)</li>
 *   <li>{@code POST /api/v1/monthly-passes/{id}/suspend} — pause pass (admin, manager, staff)</li>
 *   <li>{@code POST /api/v1/monthly-passes/{id}/resume} — resume pass (admin, manager, staff)</li>
 *   <li>{@code PUT  /api/v1/monthly-passes/{id}/license-plate} — change license plate (admin, manager, staff)</li>
 * </ul>
 */
@WebServlet(name = "MonthlyPassController", urlPatterns = {
        "/api/v1/monthly-passes",
        "/api/v1/monthly-passes/*" })
public class MonthlyPassController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;
    private final SessionManager sessionDao = MonthlyPassSupport.staffSessionStore();

    @Override
    protected String getAllowedMethods() {
        return "GET, POST, PUT, OPTIONS";
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        JsonResponse.prepare(response);
        if (AuthUtils.requireRole(request, response, sessionDao, "admin", "manager") == null) return;
        if (pathSegments(request).length != 0) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            return;
        }

        MonthlyPassSupport.passDao().updateStatusForExpiredPasses();
        try {
            int pageSize = parsePagedInt(request.getParameter("pageSize"), 10, 50);
            int page = parsePagedInt(request.getParameter("page"), 1, Integer.MAX_VALUE);

            MonthlyPassJpaController.DirectoryFilter filter = new MonthlyPassJpaController.DirectoryFilter();
            String q = safeTrim(request.getParameter("q"));
            if (!q.isEmpty()) filter.queryText = q;
            String status = safeTrim(request.getParameter("status"));
            if (!status.isEmpty() && !"all".equalsIgnoreCase(status)) filter.status = status;
            String vehicleType = safeTrim(request.getParameter("vehicleType"));
            if (!vehicleType.isEmpty() && !"all".equalsIgnoreCase(vehicleType)) filter.vehicleTypeName = vehicleType;
            String paymentMethod = safeTrim(request.getParameter("paymentMethod"));
            if (!paymentMethod.isEmpty() && !"all".equalsIgnoreCase(paymentMethod)) filter.paymentMethodName = paymentMethod;
            filter.startDate = parseDateParam(request.getParameter("startDate"), false);
            filter.endExclusive = parseDateParam(request.getParameter("endDate"), true);
            filter.minPrice = parseDecimal(request.getParameter("minPrice"));
            filter.maxPrice = parseDecimal(request.getParameter("maxPrice"));

            MonthlyPassJpaController passDao = MonthlyPassSupport.passDao();
            int total = passDao.countDirectory(filter);
            int totalPages = total == 0 ? 0 : (int) Math.ceil(total / (double) pageSize);
            if (totalPages > 0 && page > totalPages) page = totalPages;
            else if (total == 0) page = 1;

            int firstResult = (page - 1) * pageSize;
            List<MonthlyPass> list = total == 0
                    ? new ArrayList<MonthlyPass>()
                    : passDao.findDirectoryPage(filter, firstResult, pageSize);

            MonthlyPassJpaController.DirectoryStats stats = passDao.loadDirectoryStats();
            BigDecimal revenue = stats.revenue == null ? BigDecimal.ZERO : stats.revenue;

            JsonResponse.ok(response,
                    "passes", MonthlyPassSupport.passesList(list),
                    "page", page, "pageSize", pageSize, "total", total, "totalPages", totalPages,
                    "stats", JsonResponse.obj("active", stats.active, "revenue", revenue, "total", stats.total));
        } catch (Exception ex) {
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to fetch monthly pass directory: " + ex.getMessage());
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");
        JsonResponse.prepare(response);

        String[] segs = pathSegments(request);
        if (segs.length == 0) {
            if (AuthUtils.requireRole(request, response, sessionDao, "admin", "manager") == null) return;
            handleStaffIssue(request, response);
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

        String action = segs[1];
        if ("deactivate".equals(action)) {
            if (AuthUtils.requireRole(request, response, sessionDao, "admin", "manager") == null) return;
        } else if ("renew".equals(action) || "suspend".equals(action) || "resume".equals(action)) {
            if (AuthUtils.requireRole(request, response, sessionDao, "admin", "manager", "staff") == null) return;
        } else {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Unknown monthly pass action.");
            return;
        }

        MonthlyPass pass = MonthlyPassSupport.passDao().findMonthlyPass(passId);
        if (pass == null) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Subscription record not found.");
            return;
        }

        String rawBody = readBody(request);
        JsonObject json = parseJsonObject(rawBody);
        Map<String, String> form = parseFormBody(rawBody);

        try {
            if ("deactivate".equals(action)) {
                String reason = extractParam(request, json, form, "reason");
                MonthlyPassSupport.executeDeactivate(response, pass, reason);
            } else if ("renew".equals(action)) {
                String paymentMethod = extractParam(request, json, form, "paymentMethod");
                MonthlyPassSupport.executeRenew(request, response, pass, paymentMethod);
            } else if ("suspend".equals(action)) {
                MonthlyPassSupport.executeSuspend(response, pass);
            } else {
                MonthlyPassSupport.executeResume(response, pass);
            }
        } catch (Exception e) {
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to update pass: " + e.getMessage());
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");
        JsonResponse.prepare(response);
        if (AuthUtils.requireRole(request, response, sessionDao, "admin", "manager", "staff") == null) return;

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
        MonthlyPass pass = MonthlyPassSupport.passDao().findMonthlyPass(passId);
        if (pass == null) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Subscription record not found.");
            return;
        }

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

    private void handleStaffIssue(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String rawBody = readBody(request);
        JsonObject json = parseJsonObject(rawBody);
        Map<String, String> form = parseFormBody(rawBody);

        String customerIdStr = extractParam(request, json, form, "customerId");
        String identifier = extractParam(request, json, form, "identifier");
        String planIdStr = extractParam(request, json, form, "planId");
        String licensePlate = extractParam(request, json, form, "licensePlate");
        String paymentMethod = extractParam(request, json, form, "paymentMethod");

        if (planIdStr == null || licensePlate == null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Plan ID and license plate are required.");
            return;
        }
        Customer cust = null;
        if (customerIdStr != null && !customerIdStr.trim().isEmpty()) {
            cust = MonthlyPassSupport.customerDao().findCustomer(Integer.parseInt(customerIdStr.trim()));
        } else if (identifier != null && !identifier.trim().isEmpty()) {
            cust = MonthlyPassSupport.customerDao().findByEmail(identifier.trim().toLowerCase());
        }
        if (cust == null) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND,
                    "Target customer account could not be found.");
            return;
        }
        MonthlyPassPlan plan = MonthlyPassSupport.planDao()
                .findMonthlyPassPlan(Integer.parseInt(planIdStr.trim()));
        if (plan == null || !Boolean.TRUE.equals(plan.getIsActive())) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Selected monthly pass plan is inactive or no longer available.");
            return;
        }
        String cleanPlate = licensePlate.trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
        MonthlyPass existing = MonthlyPassSupport.passDao().findActiveByLicensePlate(cleanPlate);
        if (existing != null) {
            JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                    "Vehicle plate (" + cleanPlate + ") already possesses an active subscription.");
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

            boolean approved = VehicleService.getInstance().isPlateApproved(licensePlate);
            String targetStatus = approved ? "ACTIVE" : "PENDING_APPROVAL";
            pass.setStatus(targetStatus);
            pass.setPricePaid(plan.getMonthlyPrice());
            pass.setTotalPaid(plan.getMonthlyPrice());
            pass.setRenewalCount(0);
            int paymentMethodId = (paymentMethod != null && paymentMethod.equalsIgnoreCase("CASH")) ? 1 : 2;
            pass.setPaymentMethod(new Paymentmethod(paymentMethodId));
            pass.setCreatedAt(new Date());

            if (!MonthlyPassSupport.passDao().createIfNotActive(pass)) {
                JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                        "Concurrent subscription creation detected for vehicle plate.");
                return;
            }
            MonthlyPassSupport.auditDao().record(MonthlyPassSupport.resolveStaffId(request),
                    "MONTHLY_PASS_STAFF_ISSUE", "MonthlyPass", String.valueOf(pass.getPassId()),
                    "customerId=" + cust.getCustomerId() + ", planId=" + plan.getPlanId()
                            + ", plate=" + cleanPlate + ", status=" + targetStatus);
            JsonResponse.created(response, "message", "Pass issued successfully to customer.",
                    "pass", MonthlyPassSupport.passMap(pass));
        } catch (Exception e) {
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to issue pass: " + e.getMessage());
        }
    }

    private int parsePagedInt(String raw, int defaultValue, int max) {
        if (raw == null || raw.trim().isEmpty()) return defaultValue;
        try {
            int value = Integer.parseInt(raw.trim());
            if (value < 1) return defaultValue;
            return Math.min(value, max);
        } catch (NumberFormatException ignored) {
            return defaultValue;
        }
    }

    private Date parseDateParam(String raw, boolean endExclusive) {
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd");
            fmt.setLenient(false);
            Date parsed = fmt.parse(raw.trim());
            if (!endExclusive) return parsed;
            Calendar cal = Calendar.getInstance();
            cal.setTime(parsed);
            cal.add(Calendar.DATE, 1);
            return cal.getTime();
        } catch (ParseException ignored) {
            return null;
        }
    }

    private BigDecimal parseDecimal(String raw) {
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            return new BigDecimal(raw.trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private String safeTrim(String value) {
        return value == null ? "" : value.trim();
    }
}
