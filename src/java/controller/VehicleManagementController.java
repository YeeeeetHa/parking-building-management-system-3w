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
import utils.JsonResponse;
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
        JsonResponse.prepare(response);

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

            List<String> vehicleTypes = new ArrayList<String>();
            for (Vehicletype type : vehicleTypeDao.findVehicletypeEntities()) {
                if (type == null || type.getTypeName() == null || type.getTypeName().trim().isEmpty()) continue;
                if (!type.getIsActive()) continue;
                vehicleTypes.add(type.getTypeName());
            }

            JsonResponse.ok(response,
                    "vehicles", JsonResponse.mapList(vehicles, v -> vehiclePayload(v, historyByVehicle.get(v.getVehicleId()))),
                    "page", page, "pageSize", pageSize,
                    "total", total, "totalPages", totalPages,
                    "stats", stats, "vehicleTypes", vehicleTypes);
        } catch (Exception ex) {
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to fetch vehicle directory: " + ex.getMessage());
        }
    }

    private Map<String, Object> vehiclePayload(Vehicle v, List<VehicleOwnershipHistory> history) {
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

        Customer owner = v.getCustomerId();
        Map<String, Object> ownerMap = owner == null ? null : JsonResponse.obj(
                "customerId", owner.getCustomerId(),
                "name", JsonResponse.str(owner.getName()),
                "email", JsonResponse.str(owner.getEmail()));

        List<Object> historyList = JsonResponse.mapList(history, h -> JsonResponse.obj(
                "historyId", h.getHistoryId(),
                "oldOwnerName", h.getOldCustomer() != null ? JsonResponse.str(h.getOldCustomer().getName()) : "None",
                "newOwnerName", h.getNewCustomer() != null ? JsonResponse.str(h.getNewCustomer().getName()) : "None",
                "changedAt", JsonResponse.fmtDate(h.getChangedAt(), "yyyy-MM-dd HH:mm:ss"),
                "notes", JsonResponse.str(h.getNotes())));

        return JsonResponse.obj(
                "vehicleId", v.getVehicleId(), "licensePlate", JsonResponse.str(v.getLicensePlate()),
                "vehicleTypeId", typeId, "vehicleTypeName", JsonResponse.str(typeName),
                "model", JsonResponse.str(v.getModel()), "color", JsonResponse.str(v.getColor()),
                "registrationCard", JsonResponse.str(v.getRegistrationCard()),
                "createdAt", JsonResponse.fmtDate(v.getCreatedAt(), "yyyy-MM-dd HH:mm:ss"),
                "owner", ownerMap, "history", historyList);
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
}
