package controller.monthlypass;

import dao.BlacklistJpaController;
import dao.StaffJpaController;
import dao.SystemConfigJpaController;
import dao.VehicleJpaController;
import java.math.BigDecimal;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;

import com.google.gson.JsonObject;
import constants.ParkingConstants;
import dao.AuditlogJpaController;
import dao.CustomerJpaController;
import dao.MonthlyPassJpaController;
import dao.MonthlyPassPlanJpaController;
import dto.MonthlyPass;
import dto.MonthlyPassPlan;
import utils.CustomerSessionManager;
import utils.HelperUtils;
import utils.JpaFactory;
import utils.JsonResponse;
import utils.SessionManager;

/**
 * Stateless shared helpers for the single-purpose monthly-pass servlets.
 * Holds no request state and performs no action dispatching.
 */
public final class MonthlyPassSupport {

    private MonthlyPassSupport() {
    }

    public static MonthlyPassJpaController passDao() { return JpaFactory.get(MonthlyPassJpaController.class); }
    public static MonthlyPassPlanJpaController planDao() { return JpaFactory.get(MonthlyPassPlanJpaController.class); }
    public static CustomerJpaController customerDao() { return JpaFactory.get(CustomerJpaController.class); }
    public static AuditlogJpaController auditDao() { return JpaFactory.get(AuditlogJpaController.class); }
    public static SessionManager staffSessionStore() { return new SessionManager(JpaFactory.get(StaffJpaController.class)); }
    public static CustomerSessionManager custSessionStore() { return CustomerSessionManager.getInstance(); }

    public static String formatDate(Date d) {
        return JsonResponse.fmtDate(d, "yyyy-MM-dd HH:mm:ss");
    }

    public static String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return (ip == null || ip.isEmpty()) ? "127.0.0.1" : ip;
    }

    public static String getFrontendUrl() {
        try {
            String url = JpaFactory.get(SystemConfigJpaController.class).getValue("FRONTEND_URL");
            if (url != null && !url.trim().isEmpty()) {
                return url.trim();
            }
        } catch (Exception e) {
            // fallback to default
        }
        return "http://localhost:5173";
    }

    public static Integer resolveCustomerId(HttpServletRequest request) {
        if (request != null) {
            Object attr = request.getAttribute("authenticatedCustomerId");
            if (attr instanceof Integer) {
                return (Integer) attr;
            }
        }
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7).trim();
            Integer id = custSessionStore().getCustomerIdByToken(token);
            if (id != null) {
                custSessionStore().touchToken(token);
                return id;
            }
        }
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie c : cookies) {
                if ("SP_CUST_AUTH".equals(c.getName())) {
                    Integer id = custSessionStore().getCustomerIdByToken(c.getValue());
                    if (id != null) {
                        custSessionStore().touchToken(c.getValue());
                        return id;
                    }
                }
            }
        }
        return null;
    }

    public static String getStaffRole(HttpServletRequest request) {
        String token = resolveStaffToken(request);
        String role = token == null ? null : staffSessionStore().getRoleByToken(token);
        return role == null ? "" : role.toLowerCase();
    }

    public static Integer resolveStaffId(HttpServletRequest request) {
        String token = resolveStaffToken(request);
        return token == null ? null : HelperUtils.parseInteger(staffSessionStore().getStaffIdByToken(token));
    }

    public static String resolveStaffToken(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7).trim();
            if (staffSessionStore().isValidToken(token)) {
                staffSessionStore().touchToken(token);
                return token;
            }
        }
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (ParkingConstants.AUTH_COOKIE.equals(cookie.getName())
                        && staffSessionStore().isValidToken(cookie.getValue())) {
                    staffSessionStore().touchToken(cookie.getValue());
                    return cookie.getValue();
                }
            }
        }
        return null;
    }

    public static boolean isStaffAuthenticated(HttpServletRequest request) {
        return !getStaffRole(request).isEmpty();
    }

    public static String extractParam(HttpServletRequest request, String jsonBody, String key) {
        String val = request.getParameter(key);
        if (val != null && !val.isEmpty()) return val;
        if (jsonBody == null || jsonBody.isEmpty()) return null;

        JsonObject jsonObj = JsonResponse.parseObject(jsonBody);
        if (jsonObj != null) {
            return JsonResponse.jsonString(jsonObj, key);
        }

        for (String pair : jsonBody.split("&")) {
            int separator = pair.indexOf('=');
            String encodedKey = separator >= 0 ? pair.substring(0, separator) : pair;
            String encodedValue = separator >= 0 ? pair.substring(separator + 1) : "";
            try {
                String decodedKey = URLDecoder.decode(encodedKey, StandardCharsets.UTF_8.name());
                if (key.equals(decodedKey)) {
                    return URLDecoder.decode(encodedValue, StandardCharsets.UTF_8.name());
                }
            } catch (Exception ignored) {
                // ignore malformed form pair
            }
        }
        return null;
    }

    public static List<Map<String, Object>> plansList(List<MonthlyPassPlan> list) {
        if (list == null || list.isEmpty()) {
            return Collections.emptyList();
        }
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>(list.size());
        for (MonthlyPassPlan p : list) {
            String vehicleTypeName = p.getVehicleType() != null ? JsonResponse.str(p.getVehicleType().getTypeName()) : "";
            int vehicleTypeId = p.getVehicleType() != null && p.getVehicleType().getVehicleTypeId() != null
                    ? p.getVehicleType().getVehicleTypeId() : 0;
            out.add(JsonResponse.obj(
                    "planId", p.getPlanId(),
                    "planName", JsonResponse.str(p.getPlanName()),
                    "vehicleType", vehicleTypeName,
                    "vehicleTypeId", vehicleTypeId,
                    "price", p.getMonthlyPrice() != null ? p.getMonthlyPrice() : BigDecimal.ZERO,
                    "durationDays", 30,
                    "description", JsonResponse.str(p.getDescription()),
                    "isActive", p.getIsActive() != null && p.getIsActive()));
        }
        return out;
    }

    public static List<Map<String, Object>> passesList(List<MonthlyPass> list) {
        if (list == null || list.isEmpty()) {
            return Collections.emptyList();
        }
        Map<String, dto.Vehicle> vehiclesByPlate = lookupVehiclesByPlate(list);
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>(list.size());
        for (MonthlyPass m : list) {
            dto.Vehicle vehicle = m != null && m.getLicensePlate() != null
                    ? vehiclesByPlate.get(m.getLicensePlate()) : null;
            out.add(passMap(m, vehicle));
        }
        return out;
    }

    public static Map<String, Object> passMap(MonthlyPass m) {
        dto.Vehicle vehicle = null;
        if (m != null && m.getLicensePlate() != null && !m.getLicensePlate().trim().isEmpty()) {
            try {
                List<String> plates = new ArrayList<String>(1);
                plates.add(m.getLicensePlate());
                List<dto.Vehicle> found = JpaFactory.get(VehicleJpaController.class).findByLicensePlates(plates);
                if (!found.isEmpty()) {
                    vehicle = found.get(0);
                }
            } catch (Exception ex) {
                // ignore lookup failures; serialize without model/color
            }
        }
        return passMap(m, vehicle);
    }

    private static Map<String, Object> passMap(MonthlyPass m, dto.Vehicle vehicle) {
        if (m == null) {
            return null;
        }
        String vehicleTypeName = m.getVehicleType() != null ? JsonResponse.str(m.getVehicleType().getTypeName()) : "";
        String methodName = m.getPaymentMethod() != null && m.getPaymentMethod().getMethodName() != null
                ? m.getPaymentMethod().getMethodName() : "VNPay";
        String model = vehicle != null ? JsonResponse.str(vehicle.getModel()) : "";
        String color = vehicle != null ? JsonResponse.str(vehicle.getColor()) : "";

        Map<String, Object> map = JsonResponse.obj(
                "passId", m.getPassId(),
                "passCode", JsonResponse.str(m.getPassCode()),
                "licensePlate", JsonResponse.str(m.getLicensePlate()),
                "model", model,
                "color", color,
                "vehicleType", vehicleTypeName,
                "status", JsonResponse.str(m.getStatus()),
                "amountPaid", m.getPricePaid() != null ? m.getPricePaid() : BigDecimal.ZERO,
                "totalPaid", m.getTotalPaid() != null ? m.getTotalPaid() : BigDecimal.ZERO,
                "lastRenewalPrice", m.getLastRenewalPrice() != null ? m.getLastRenewalPrice() : BigDecimal.ZERO,
                "renewalCount", m.getRenewalCount(),
                "paymentMethod", methodName,
                "startDate", formatDate(m.getStartDate()),
                "endDate", formatDate(m.getEndDate()),
                "createdAt", formatDate(m.getCreatedAt()));
        if (m.getCustomer() != null) {
            map.put("customerId", m.getCustomer().getCustomerId());
            map.put("customerName", JsonResponse.str(m.getCustomer().getName()));
            map.put("customerEmail", JsonResponse.str(m.getCustomer().getEmail()));
        }
        if (m.getPlan() != null) {
            map.put("planName", JsonResponse.str(m.getPlan().getPlanName()));
        }
        return map;
    }

    private static Map<String, dto.Vehicle> lookupVehiclesByPlate(List<MonthlyPass> list) {
        Map<String, dto.Vehicle> byPlate = new HashMap<String, dto.Vehicle>();
        List<String> plates = new ArrayList<String>();
        for (MonthlyPass m : list) {
            if (m == null || m.getLicensePlate() == null) continue;
            String plate = m.getLicensePlate();
            if (plate.trim().isEmpty() || plates.contains(plate)) continue;
            plates.add(plate);
        }
        if (plates.isEmpty()) {
            return byPlate;
        }
        try {
            List<dto.Vehicle> vehicles = JpaFactory.get(VehicleJpaController.class).findByLicensePlates(plates);
            for (dto.Vehicle vehicle : vehicles) {
                if (vehicle == null || vehicle.getLicensePlate() == null) continue;
                if (!byPlate.containsKey(vehicle.getLicensePlate())) {
                    byPlate.put(vehicle.getLicensePlate(), vehicle);
                }
            }
        } catch (Exception ex) {
            // serialize without model/color when lookup fails
        }
        return byPlate;
    }

    public static void executeRenew(HttpServletRequest request, javax.servlet.http.HttpServletResponse response,
            MonthlyPass pass, String paymentMethod) throws Exception {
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
            passDao().createPendingVnpayRenewal(pass.getPassId(), 2, previousEnd, newEnd, price, txnRef);
            String returnUrl = getFrontendUrl() + "/api/v1/callbacks/vnpay/monthly-passes";
            String paymentUrl = utils.VNPayService.buildPaymentUrl(amountToPay, txnRef,
                    "Gia han ve thang " + pass.getLicensePlate(), returnUrl, getClientIp(request));
            JsonResponse.ok(response, "requiresRedirect", true, "message", "Redirecting to VNPay",
                    "paymentUrl", JsonResponse.str(paymentUrl), "pass", passMap(pass));
            return;
        }

        boolean renewed = passDao().renew(pass.getPassId(), 1);
        if (!renewed) {
            JsonResponse.error(response, javax.servlet.http.HttpServletResponse.SC_BAD_REQUEST,
                    "Pass cannot be renewed.");
            return;
        }
        MonthlyPass updated = passDao().findMonthlyPass(pass.getPassId());
        JsonResponse.ok(response, "message", "Pass renewed successfully for 30 additional days.",
                "pass", passMap(updated));
    }

    public static void executeSuspend(javax.servlet.http.HttpServletResponse response, MonthlyPass pass)
            throws Exception {
        pass.setStatus("SUSPENDED");
        passDao().edit(pass);
        JsonResponse.ok(response, "message", "Monthly pass paused successfully.", "pass", passMap(pass));
    }

    public static void executeResume(javax.servlet.http.HttpServletResponse response, MonthlyPass pass)
            throws Exception {
        if (!"SUSPENDED".equalsIgnoreCase(pass.getStatus())) {
            JsonResponse.error(response, javax.servlet.http.HttpServletResponse.SC_BAD_REQUEST,
                    "Subscription is not currently suspended.");
            return;
        }
        if (pass.getEndDate() != null && pass.getEndDate().before(new Date())) {
            JsonResponse.error(response, javax.servlet.http.HttpServletResponse.SC_BAD_REQUEST,
                    "Cannot resume pass because the validity duration has expired.");
            return;
        }
        pass.setStatus("ACTIVE");
        passDao().edit(pass);
        JsonResponse.ok(response, "message", "Monthly pass resumed successfully.", "pass", passMap(pass));
    }

    public static void executeDeactivate(javax.servlet.http.HttpServletResponse response, MonthlyPass pass,
            String reason) throws Exception {
        pass.setStatus("CANCELLED");
        if (reason != null && !reason.trim().isEmpty()) {
            pass.setDeactivationReason(reason.trim());
        }
        passDao().edit(pass);
        JsonResponse.ok(response, "message", "Monthly pass deactivated successfully.", "pass", passMap(pass));
    }

    public static void executeChangePlate(javax.servlet.http.HttpServletResponse response, MonthlyPass pass,
            String newPlate) throws Exception {
        String cleanPlate = newPlate.trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
        MonthlyPass existing = passDao().findActiveByLicensePlate(cleanPlate);
        if (existing != null && !existing.getPassId().equals(pass.getPassId())) {
            JsonResponse.error(response, javax.servlet.http.HttpServletResponse.SC_CONFLICT,
                    "Vehicle plate (" + cleanPlate + ") is already registered to another active pass.");
            return;
        }
        if (JpaFactory.get(BlacklistJpaController.class).isLicensePlateBlacklisted(cleanPlate)) {
            JsonResponse.error(response, javax.servlet.http.HttpServletResponse.SC_FORBIDDEN,
                    "The target license plate (" + cleanPlate + ") is blacklisted and cannot be registered to a pass.");
            return;
        }

        String currentPlate = pass.getLicensePlate();
        if (currentPlate != null && !currentPlate.trim().isEmpty()) {
            String normCurrent = currentPlate.trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
            javax.persistence.EntityManager em = passDao().getEntityManager();
            try {
                Number insideCount = (Number) em.createNativeQuery(
                        "SELECT COUNT(*) FROM ticket t LEFT JOIN booking b ON t.booking_id = b.booking_id "
                                + "JOIN vehicle v ON v.vehicle_id = COALESCE(t.vehicle_id, b.vehicle_id) "
                                + "WHERE UPPER(BTRIM(t.status)) = 'CHECKED_IN' "
                                + "AND UPPER(REPLACE(REPLACE(REPLACE(BTRIM(v.license_plate),'-',''),' ',''),'.','')) = ?")
                        .setParameter(1, normCurrent)
                        .getSingleResult();
                if (insideCount != null && insideCount.longValue() > 0L) {
                    JsonResponse.error(response, javax.servlet.http.HttpServletResponse.SC_CONFLICT,
                            "Cannot change license plate while vehicle (" + currentPlate + ") is currently parked inside the facility.");
                    return;
                }
            } finally {
                em.close();
            }
        }

        MonthlyPass updated = passDao().updateLicensePlate(pass.getPassId(), cleanPlate);
        if (updated != null) {
            pass = updated;
        }
        JsonResponse.ok(response, "message", "License plate updated successfully.", "pass", passMap(pass));
    }
}
