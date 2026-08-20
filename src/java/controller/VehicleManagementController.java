package controller;

import dao.VehicleJpaController;
import dao.VehicleOwnershipHistoryJpaController;
import dto.Vehicle;
import dto.VehicleOwnershipHistory;
import dto.Customer;
import utils.AuthUtils;
import utils.JpaFactory;
import utils.SessionManager;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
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
 *   <li>GET /api/v1/admin/vehicles — retrieves full directory of registered vehicles and their history</li>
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
            List<Vehicle> vehicles = vehicleDao.findVehicleEntities();
            StringBuilder json = new StringBuilder("{\"success\":true,\"vehicles\":[");
            boolean firstVeh = true;
            for (Vehicle v : vehicles) {
                if (!firstVeh) json.append(",");
                firstVeh = false;

                json.append("{")
                    .append("\"vehicleId\":").append(v.getVehicleId()).append(",")
                    .append("\"licensePlate\":\"").append(escapeJson(v.getLicensePlate())).append("\",")
                    .append("\"vehicleTypeId\":").append(v.getVehicleTypeId().getVehicleTypeId()).append(",")
                    .append("\"vehicleTypeName\":\"").append(escapeJson(v.getVehicleTypeId().getTypeName())).append("\",")
                    .append("\"model\":\"").append(v.getModel() != null ? escapeJson(v.getModel()) : "").append("\",")
                    .append("\"color\":\"").append(v.getColor() != null ? escapeJson(v.getColor()) : "").append("\",")
                    .append("\"registrationCard\":\"").append(v.getRegistrationCard() != null ? escapeJson(v.getRegistrationCard()) : "").append("\",")
                    .append("\"createdAt\":\"").append(formatTimestamp(v.getCreatedAt())).append("\",");

                // Owner details
                Customer owner = v.getCustomerId();
                if (owner != null) {
                    json.append("\"owner\":{")
                        .append("\"customerId\":").append(owner.getCustomerId()).append(",")
                        .append("\"name\":\"").append(escapeJson(owner.getName())).append("\",")
                        .append("\"email\":\"").append(escapeJson(owner.getEmail())).append("\",")
                        .append("\"phone\":\"").append(escapeJson(owner.getPhone())).append("\"")
                        .append("},");
                } else {
                    json.append("\"owner\":null,");
                }

                // Ownership History
                List<VehicleOwnershipHistory> history = historyDao.findHistoryByVehicle(v.getVehicleId());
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
                json.append("]");

                json.append("}");
            }
            json.append("]}");
            response.getWriter().write(json.toString());
        } catch (Exception ex) {
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Failed to fetch vehicle directory: " + ex.getMessage());
        }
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
