package controller;

import dao.VehicleJpaController;
import dao.VehicleOwnershipHistoryJpaController;
import dao.VehicletypeJpaController;
import dto.Customer;
import dto.Vehicle;
import dto.VehicleOwnershipHistory;
import dto.Vehicletype;
import utils.AuthUtils;
import utils.JpaFactory;
import utils.SessionManager;

import java.io.IOException;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * Administrative controller for staff-led supervision and management of registered vehicles.
 * Provides endpoint functionalities for auditing vehicle directories and their ownership history.
 *
 * <p>Endpoints available:
 * <ul>
 *   <li>GET /api/v1/admin/vehicles — retrieves a paginated directory of registered vehicles and their history</li>
 * </ul>
 * </p>
 */
@WebServlet(name = "VehicleManagementController", urlPatterns = {
    "/api/v1/admin/vehicles"
})
public class VehicleManagementController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final VehicleJpaController vehicleDao = JpaFactory.getVehicleController();
    private final VehicleOwnershipHistoryJpaController historyDao = JpaFactory.getVehicleOwnershipHistoryController();
    private final VehicletypeJpaController vehicleTypeDao = JpaFactory.getVehicletypeController();
    private final SessionManager staffSessionStore = new SessionManager(JpaFactory.getStaffController());

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJsonResponse(response);

        String token = AuthUtils.requireRole(request, response, staffSessionStore, "manager");
        if (token == null) {
            return; // AuthUtils has already written the 401/403 response
        }

        try {
            int pageSize = parsePositiveInt(request.getParameter("pageSize"), 10, 50);
            int page = parsePositiveInt(request.getParameter("page"), 1, Integer.MAX_VALUE);

            VehicleJpaController.DirectoryFilter filter = new VehicleJpaController.DirectoryFilter();
            String q = trim(request.getParameter("q"));
            if (!q.isEmpty()) {
                filter.queryText = q;
            }
            String vehicleType = trim(request.getParameter("vehicleType"));
            if (!vehicleType.isEmpty() && !"all".equalsIgnoreCase(vehicleType)) {
                filter.vehicleTypeName = vehicleType;
            }
            String ownership = trim(request.getParameter("ownership")).toLowerCase(Locale.ROOT);
            if (!ownership.isEmpty() && !"all".equals(ownership)) {
                filter.ownership = ownership;
            }
            filter.startDate = parseDateParam(request.getParameter("startDate"), false);
            filter.endExclusive = parseDateParam(request.getParameter("endDate"), true);

            int total = vehicleDao.countDirectory(filter);
            int totalPages = total == 0 ? 0 : (int) Math.ceil(total / (double) pageSize);
            if (totalPages > 0 && page > totalPages) {
                page = totalPages;
            } else if (total == 0) {
                page = 1;
            }

            int firstResult = (page - 1) * pageSize;
            List<Vehicle> vehicles = total == 0
                    ? new ArrayList<Vehicle>()
                    : vehicleDao.findDirectoryPage(filter, firstResult, pageSize);

            List<Integer> ids = new ArrayList<Integer>(vehicles.size());
            for (Vehicle v : vehicles) {
                if (v.getVehicleId() != null) {
                    ids.add(v.getVehicleId());
                }
            }
            Map<Integer, List<VehicleOwnershipHistory>> historyByVehicle = groupHistory(ids);
            VehicleJpaController.DirectoryStats stats = vehicleDao.loadDirectoryStats();

            StringBuilder json = new StringBuilder("{\"success\":true,\"vehicles\":[");
            boolean firstVeh = true;
            for (Vehicle v : vehicles) {
                if (!firstVeh) json.append(",");
                firstVeh = false;
                appendVehicle(json, v, historyByVehicle.get(v.getVehicleId()));
            }
            json.append("],")
                .append("\"page\":").append(page).append(",")
                .append("\"pageSize\":").append(pageSize).append(",")
                .append("\"total\":").append(total).append(",")
                .append("\"totalPages\":").append(totalPages).append(",")
                .append("\"stats\":{")
                .append("\"total\":").append(stats.total).append(",")
                .append("\"cars\":").append(stats.cars).append(",")
                .append("\"motorbikes\":").append(stats.motorbikes).append(",")
                .append("\"disputed\":").append(stats.disputed)
                .append("},")
                .append("\"vehicleTypes\":[");
            boolean firstType = true;
            List<Vehicletype> types = vehicleTypeDao.findVehicletypeEntities();
            for (Vehicletype type : types) {
                if (type == null || type.getTypeName() == null || type.getTypeName().trim().isEmpty()) continue;
                if (!type.getIsActive()) continue;
                if (!firstType) json.append(",");
                firstType = false;
                json.append("\"").append(escapeJson(type.getTypeName())).append("\"");
            }
            json.append("]}");
            response.getWriter().write(json.toString());
        } catch (Exception ex) {
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Failed to fetch vehicle directory: " + ex.getMessage());
        }
    }

    private void appendVehicle(StringBuilder json, Vehicle v, List<VehicleOwnershipHistory> history) {
        Integer typeId = 0;
        String typeName = "";
        if (v.getVehicleTypeId() != null) {
            if (v.getVehicleTypeId().getVehicleTypeId() != null) {
                typeId = v.getVehicleTypeId().getVehicleTypeId();
            }
            if (v.getVehicleTypeId().getTypeName() != null) {
                typeName = v.getVehicleTypeId().getTypeName();
            }
        }

        json.append("{")
            .append("\"vehicleId\":").append(v.getVehicleId()).append(",")
            .append("\"licensePlate\":\"").append(escapeJson(v.getLicensePlate())).append("\",")
            .append("\"vehicleTypeId\":").append(typeId).append(",")
            .append("\"vehicleTypeName\":\"").append(escapeJson(typeName)).append("\",")
            .append("\"model\":\"").append(v.getModel() != null ? escapeJson(v.getModel()) : "").append("\",")
            .append("\"color\":\"").append(v.getColor() != null ? escapeJson(v.getColor()) : "").append("\",")
            .append("\"registrationCard\":\"").append(v.getRegistrationCard() != null ? escapeJson(v.getRegistrationCard()) : "").append("\",")
            .append("\"createdAt\":\"").append(formatTimestamp(v.getCreatedAt())).append("\",");

        Customer owner = v.getCustomerId();
        if (owner != null) {
            json.append("\"owner\":{")
                .append("\"customerId\":").append(owner.getCustomerId()).append(",")
                .append("\"name\":\"").append(escapeJson(owner.getName())).append("\",")
                .append("\"email\":\"").append(escapeJson(owner.getEmail())).append("\"")
                .append("},");
        } else {
            json.append("\"owner\":null,");
        }

        json.append("\"history\":[");
        boolean firstHist = true;
        if (history != null) {
            for (VehicleOwnershipHistory h : history) {
                if (!firstHist) json.append(",");
                firstHist = false;
                json.append("{")
                    .append("\"historyId\":").append(h.getHistoryId()).append(",")
                    .append("\"oldOwnerName\":\"").append(h.getOldCustomer() != null ? escapeJson(h.getOldCustomer().getName()) : "None").append("\",")
                    .append("\"newOwnerName\":\"").append(h.getNewCustomer() != null ? escapeJson(h.getNewCustomer().getName()) : "None").append("\",")
                    .append("\"changedAt\":\"").append(formatTimestamp(h.getChangedAt())).append("\",")
                    .append("\"notes\":\"").append(h.getNotes() != null ? escapeJson(h.getNotes()) : "").append("\"")
                    .append("}");
            }
        }
        json.append("]}");
    }

    private Map<Integer, List<VehicleOwnershipHistory>> groupHistory(List<Integer> ids) {
        Map<Integer, List<VehicleOwnershipHistory>> grouped = new HashMap<Integer, List<VehicleOwnershipHistory>>();
        if (ids == null || ids.isEmpty()) {
            return grouped;
        }
        List<VehicleOwnershipHistory> rows = historyDao.findHistoryByVehicleIds(ids);
        for (VehicleOwnershipHistory h : rows) {
            if (h.getVehicle() == null || h.getVehicle().getVehicleId() == null) continue;
            Integer vehicleId = h.getVehicle().getVehicleId();
            List<VehicleOwnershipHistory> list = grouped.get(vehicleId);
            if (list == null) {
                list = new ArrayList<VehicleOwnershipHistory>();
                grouped.put(vehicleId, list);
            }
            list.add(h);
        }
        return grouped;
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

    private int parsePositiveInt(String raw, int defaultValue, int max) {
        if (raw == null || raw.trim().isEmpty()) return defaultValue;
        try {
            int value = Integer.parseInt(raw.trim());
            if (value < 1) return defaultValue;
            return Math.min(value, max);
        } catch (NumberFormatException ignored) {
            return defaultValue;
        }
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private void prepareJsonResponse(HttpServletResponse response) {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
    }

    private void writeError(HttpServletResponse response, int statusCode, String errMessage) throws IOException {
        prepareJsonResponse(response);
        response.setStatus(statusCode);
        response.getWriter().write("{\"success\":false,\"message\":\"" + escapeJson(errMessage) + "\"}");
    }

    private String escapeJson(String rawText) {
        if (rawText == null) return "";
        return rawText.replace("\\", "\\\\").replace("\"", "\\\"")
                      .replace("\n", "\\n").replace("\r", "\\r");
    }

    private String formatTimestamp(Date time) {
        if (time == null) return "";
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(time);
    }
}
