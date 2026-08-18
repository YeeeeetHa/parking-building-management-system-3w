package controller.monthlypass;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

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
import utils.SessionManager;

/**
 * Stateless shared helpers for the single-purpose monthly-pass servlets.
 * Holds no request state and performs no action dispatching.
 */
public final class MonthlyPassSupport {

    private MonthlyPassSupport() {
    }

    public static MonthlyPassJpaController passDao() { return JpaFactory.getMonthlyPassController(); }
    public static MonthlyPassPlanJpaController planDao() { return JpaFactory.getMonthlyPassPlanController(); }
    public static CustomerJpaController customerDao() { return JpaFactory.getCustomerController(); }
    public static AuditlogJpaController auditDao() { return JpaFactory.getAuditlogController(); }
    public static SessionManager staffSessionStore() { return new SessionManager(JpaFactory.getStaffController()); }
    public static CustomerSessionManager custSessionStore() { return CustomerSessionManager.getInstance(); }

    public static boolean isRealVnpayEnabled() {
        return true;
    }

    public static void cors(HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    public static void prepareJson(HttpServletResponse response) {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
    }

    public static void writeError(HttpServletResponse response, int status, String message) throws IOException {
        prepareJson(response);
        response.setStatus(status);
        response.getWriter().write("{\"success\":false,\"message\":\"" + escape(message) + "\"}");
    }

    public static String escape(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r");
    }

    public static String formatDate(Date d) {
        if (d == null) return "";
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(d);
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
            String url = JpaFactory.getSystemConfigController().getValue("FRONTEND_URL");
            if (url != null && !url.trim().isEmpty()) {
                return url.trim();
            }
        } catch (Exception e) {
            // fallback to default
        }
        return "http://localhost:5173";
    }

    public static Integer resolveCustomerId(HttpServletRequest request) {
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
                // Fall through to JSON parsing for malformed/non-form bodies.
            }
        }

        String pattern = "\"" + key + "\"\\s*:\\s*\"([^\"]+)\"";
        java.util.regex.Pattern r = java.util.regex.Pattern.compile(pattern);
        java.util.regex.Matcher m = r.matcher(jsonBody);
        if (m.find()) return m.group(1);
        pattern = "\"" + key + "\"\\s*:\\s*([0-9a-zA-Z._-]+)";
        r = java.util.regex.Pattern.compile(pattern);
        m = r.matcher(jsonBody);
        if (m.find()) return m.group(1);
        return null;
    }

    public static String plansToJson(List<MonthlyPassPlan> list) {
        if (list == null) return "[]";
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (MonthlyPassPlan p : list) {
            if (!first) sb.append(",");
            first = false;
            String vehicleTypeName = p.getVehicleType() != null ? p.getVehicleType().getTypeName() : "";
            int vehicleTypeId = p.getVehicleType() != null && p.getVehicleType().getVehicleTypeId() != null
                    ? p.getVehicleType().getVehicleTypeId() : 0;
            sb.append("{")
                    .append("\"planId\":").append(p.getPlanId())
                    .append(",\"planName\":\"").append(escape(p.getPlanName())).append("\"")
                    .append(",\"vehicleType\":\"").append(escape(vehicleTypeName)).append("\"")
                    .append(",\"vehicleTypeId\":").append(vehicleTypeId)
                    .append(",\"price\":").append(p.getMonthlyPrice() != null ? p.getMonthlyPrice() : 0)
                    .append(",\"durationDays\":").append(30)
                    .append(",\"description\":\"").append(escape(p.getDescription())).append("\"")
                    .append(",\"isActive\":").append(p.getIsActive() != null && p.getIsActive())
                    .append("}");
        }
        sb.append("]");
        return sb.toString();
    }

    public static String passesToJson(List<MonthlyPass> list) {
        if (list == null) return "[]";
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (MonthlyPass m : list) {
            if (!first) sb.append(",");
            first = false;
            sb.append(passToJson(m));
        }
        sb.append("]");
        return sb.toString();
    }

    public static String passToJson(MonthlyPass m) {
        if (m == null) return "null";
        StringBuilder sb = new StringBuilder("{");
        String vehicleTypeName = m.getVehicleType() != null ? m.getVehicleType().getTypeName() : "";
        String methodName = m.getPaymentMethod() != null && m.getPaymentMethod().getMethodName() != null
                ? m.getPaymentMethod().getMethodName() : "VNPay";

        String model = "";
        String color = "";
        if (m.getLicensePlate() != null) {
            javax.persistence.EntityManager em = JpaFactory.getVehicleController().getEntityManager();
            try {
                List<dto.Vehicle> vList = em.createNamedQuery("Vehicle.findByLicensePlate", dto.Vehicle.class)
                        .setParameter("licensePlate", m.getLicensePlate())
                        .getResultList();
                if (!vList.isEmpty()) {
                    dto.Vehicle v = vList.get(0);
                    if (v.getModel() != null) model = v.getModel();
                    if (v.getColor() != null) color = v.getColor();
                }
            } catch (Exception ex) {
                // ignore
            } finally {
                em.close();
            }
        }

        sb.append("\"passId\":").append(m.getPassId())
          .append(",\"passCode\":\"").append(escape(m.getPassCode())).append("\"")
          .append(",\"licensePlate\":\"").append(escape(m.getLicensePlate())).append("\"")
          .append(",\"model\":\"").append(escape(model)).append("\"")
          .append(",\"color\":\"").append(escape(color)).append("\"")
          .append(",\"vehicleType\":\"").append(escape(vehicleTypeName)).append("\"")
          .append(",\"status\":\"").append(escape(m.getStatus())).append("\"")
          .append(",\"amountPaid\":").append(m.getPricePaid() != null ? m.getPricePaid() : 0)
          .append(",\"totalPaid\":").append(m.getTotalPaid() != null ? m.getTotalPaid() : 0)
          .append(",\"lastRenewalPrice\":").append(m.getLastRenewalPrice() != null ? m.getLastRenewalPrice() : 0)
          .append(",\"renewalCount\":").append(m.getRenewalCount())
          .append(",\"paymentMethod\":\"").append(escape(methodName)).append("\"")
          .append(",\"startDate\":\"").append(formatDate(m.getStartDate())).append("\"")
          .append(",\"endDate\":\"").append(formatDate(m.getEndDate())).append("\"")
          .append(",\"createdAt\":\"").append(formatDate(m.getCreatedAt())).append("\"");
        if (m.getCustomer() != null) {
            sb.append(",\"customerId\":").append(m.getCustomer().getCustomerId());
            sb.append(",\"customerName\":\"").append(escape(m.getCustomer().getName())).append("\"");
            sb.append(",\"customerEmail\":\"").append(escape(m.getCustomer().getEmail())).append("\"");
            sb.append(",\"customerPhone\":\"").append(escape(m.getCustomer().getPhone())).append("\"");
        }
        if (m.getPlan() != null) {
            sb.append(",\"planName\":\"").append(escape(m.getPlan().getPlanName())).append("\"");
        }
        sb.append("}");
        return sb.toString();
    }
}
