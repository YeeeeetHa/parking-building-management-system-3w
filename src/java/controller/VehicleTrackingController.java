package controller;

import dao.StaffJpaController;
import dao.TicketJpaController;
import utils.HelperUtils;
import utils.JpaFactory;
import utils.SessionManager;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import utils.AuthUtils;

/**
 * VehicleTrackingController
 * Retrieves the active vehicle tracking list for staff members.
 * 
 * Endpoints:
 * - GET /api/v1/vehicles/active
 */
@WebServlet(name = "VehicleTrackingController", urlPatterns = {"/api/v1/vehicles/active"})
public class VehicleTrackingController extends HttpServlet {

    /* ── Dependencies ───────────────────────── */

    private final SessionManager staffService = new SessionManager(JpaFactory.getStaffController());
    private final TicketJpaController ticketDao = JpaFactory.getTicketController();

    /* ── HTTP Method Handlers ───────────────── */

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        // Assigns Cross-Origin Resource Sharing parameters.
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "POST, GET, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");

        // Validates request authorization using configured security tiers.
        String token = AuthUtils.requireRole(request, response, staffService,
                "admin", "manager", "staff", "parking_staff", "attendant");
        
        // Terminates request processing if authentication requirements are unmet.
        if (token == null) {
            return;
        }
        
        // Establishes JSON content format.
        response.setContentType("application/json;charset=UTF-8");
        PrintWriter out = response.getWriter();

        try {
            // Retrieves real-time vehicle movement sequences from the primary data store.
            List<Object[]> rows = ticketDao.getActiveVehicleTrackingList();
            
            // Initiates array structures for data serialization.
            StringBuilder json = new StringBuilder("[");
            boolean first = true;
            for (Object[] row : rows) {
                // Appends a dividing comma between items.
                if (!first) {
                    json.append(",");
                }
                
                // Normalizes date fields for payload inclusion.
                String entryTime = row[6] != null ? row[6].toString() : null;
                String checkOutTime = row[7] != null ? row[7].toString() : null;
                String latestActionTime = row[13] != null ? row[13].toString() : null;
                String mismatchNote = row.length > 17 && row[17] != null ? row[17].toString() : null;
                
                // Compiles complex event models directly into JSON formatting.
                json.append("{")
                    .append("\"ticket_id\":").append(row[0]).append(",")
                    .append("\"booking_id\":").append(row[1]).append(",")
                    .append("\"customer_name\":\"").append(escapeJson((String)row[2])).append("\",")
                    .append("\"license_plate\":\"").append(escapeJson((String)row[3])).append("\",")
                    .append("\"vehicle_type\":\"").append(escapeJson((String)row[4])).append("\",")
                    .append("\"slot_code\":\"").append(escapeJson((String)row[5])).append("\",")
                    .append("\"entry_time\":\"").append(escapeJson(entryTime)).append("\",")
                    .append("\"check_out_time\":\"").append(escapeJson(checkOutTime)).append("\",")
                    .append("\"ticket_status\":\"").append(escapeJson((String)row[8])).append("\",")
                    .append("\"booking_status\":\"").append(escapeJson((String)row[9])).append("\",")
                    .append("\"check_in_staff\":\"").append(escapeJson((String)row[10])).append("\",")
                    .append("\"check_out_staff\":\"").append(escapeJson((String)row[11])).append("\",")
                    .append("\"latest_action\":\"").append(escapeJson((String)row[12])).append("\",")
                    .append("\"latest_action_time\":\"").append(escapeJson(latestActionTime)).append("\",")
                    .append("\"latest_action_staff\":\"").append(escapeJson((String)row[14])).append("\",")
                    .append("\"customer_email\":\"").append(escapeJson((String)row[15])).append("\",")
                    .append("\"customer_type\":\"").append(escapeJson((String)row[16])).append("\",")
                    .append("\"mismatch_note\":\"").append(escapeJson(mismatchNote)).append("\"")
                    .append("}");
                first = false;
            }
            // Closes the serialized vehicle list array.
            json.append("]");

            // Broadcasts generated vehicle tracking report to client.
            out.print(json.toString());

        } catch (Exception e) {
            // Logs unanticipated execution errors.
            e.printStackTrace();
            
            // Overrides response with failure HTTP state.
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            out.print("{\"success\":false,\"message\":\"Database error\"}");
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        // Accommodates browser preflight checks by enabling unrestricted CORS policies.
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "POST, GET, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        
        // Acknowledges preflight criteria with OK response.
        response.setStatus(HttpServletResponse.SC_OK);
    }

    /* ── Internal Utilities ─────────────────── */

    private String escapeJson(String value) {
        // Prevents processing failures by addressing null input references.
        if (value == null) return "";
        // Mitigates injection risks by neutralizing escape sequences inside strings.
        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }
}
