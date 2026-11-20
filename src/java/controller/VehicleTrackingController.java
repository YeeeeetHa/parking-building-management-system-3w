package controller;

import dao.TicketJpaController;
import utils.JpaFactory;
import utils.JsonResponse;
import utils.SessionManager;
import java.io.IOException;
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
        JsonResponse.prepare(response);

        try {
            // Retrieves real-time vehicle movement sequences from the primary data store.
            List<Object[]> rows = ticketDao.getActiveVehicleTrackingList();
            List<Object> items = JsonResponse.mapList(rows, row -> {
                String entryTime = row[6] != null ? row[6].toString() : null;
                String checkOutTime = row[7] != null ? row[7].toString() : null;
                String latestActionTime = row[13] != null ? row[13].toString() : null;
                String mismatchNote = row.length > 17 && row[17] != null ? row[17].toString() : null;
                return JsonResponse.obj(
                        "ticket_id", row[0], "booking_id", row[1],
                        "customer_name", JsonResponse.str((String) row[2]),
                        "license_plate", JsonResponse.str((String) row[3]),
                        "vehicle_type", JsonResponse.str((String) row[4]),
                        "slot_code", JsonResponse.str((String) row[5]),
                        "entry_time", JsonResponse.str(entryTime),
                        "check_out_time", JsonResponse.str(checkOutTime),
                        "ticket_status", JsonResponse.str((String) row[8]),
                        "booking_status", JsonResponse.str((String) row[9]),
                        "check_in_staff", JsonResponse.str((String) row[10]),
                        "check_out_staff", JsonResponse.str((String) row[11]),
                        "latest_action", JsonResponse.str((String) row[12]),
                        "latest_action_time", JsonResponse.str(latestActionTime),
                        "latest_action_staff", JsonResponse.str((String) row[14]),
                        "customer_email", JsonResponse.str((String) row[15]),
                        "customer_type", JsonResponse.str((String) row[16]),
                        "mismatch_note", JsonResponse.str(mismatchNote));
            });

            // Broadcasts generated vehicle tracking report to client.
            JsonResponse.send(response, items);
        } catch (Exception e) {
            // Logs unanticipated execution errors.
            e.printStackTrace();

            // Overrides response with failure HTTP state.
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error");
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
}
