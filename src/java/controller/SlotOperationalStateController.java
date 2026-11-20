package controller;

// Java standard library
import java.io.IOException;
import java.util.List;
import java.util.Map;

// Jakarta / Servlet API
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

// Project DAO / DTO
import dao.ParkingslotJpaController;
import utils.SessionManager;

// Project utilities
import utils.AuthUtils;
import utils.JpaFactory;
import utils.JsonResponse;

/**
 * Read-only parking-slot operational-state API used by vehicle tracking.
 *
 * <p>Endpoints:
 * <ul>
 *   <li>GET /api/v1/admin/slots/list — returns every slot with current state,
 *       live-booking status, and customer email</li>
 * </ul></p>
 *
 * <p>Role requirements:
 * <ul>
 *   <li>List: manager or staff</li>
 * </ul></p>
 *
 * @author SmartParking Team
 */
@WebServlet(name = "SlotOperationalStateController", urlPatterns = { "/api/v1/admin/slots/*" })
public class SlotOperationalStateController extends BaseHttpServlet {

    // DAO fields
    private final ParkingslotJpaController slotDao = JpaFactory.getParkingslotController();
    private final SessionManager staffDao = new SessionManager(JpaFactory.getStaffController());

    // ---------- CORS configuration ----------

    @Override
    protected String getAllowedMethods() {
        return "GET, OPTIONS";
    }

    // ---------- HTTP method handlers ----------

    /**
     * Handles GET requests for the slot operational list.
     * Authenticates the caller and returns all slots with live-booking status.
     *
     * @param request  the HTTP request containing the auth token
     * @param response the HTTP response used to write the JSON result
     * @throws ServletException if a servlet-specific error occurs
     * @throws IOException      if an I/O error occurs
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String token = authenticateList(request, response);
        if (token == null) {
            return;
        }

        String pathInfo = request.getPathInfo();
        if (pathInfo == null || "/".equals(pathInfo) || "/list".equals(pathInfo)) {
            handleList(response, token);
        } else {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    // ---------- Authentication helpers ----------

    /**
     * Authenticates the caller for read-only list access.
     * Manager and staff roles are permitted.
     *
     * @param request  the HTTP request containing the auth token
     * @param response the HTTP response used to send auth errors
     * @return the validated token string, or {@code null} if unauthorized
     * @throws IOException if an I/O error occurs writing the error response
     */
    private String authenticateList(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        return AuthUtils.requireRole(request, response, staffDao, "manager", "staff");
    }

    // ---------- Request handlers ----------

    /**
     * Returns all parking slots with their operational state, live-booking
     * status, and associated customer email as a JSON array.
     *
     * <p>Staff-role callers receive a reduced view without customer email.</p>
     *
     * @param response the HTTP response to write the JSON to
     * @param token    the authenticated staff token
     * @throws ServletException if a servlet-specific error occurs
     * @throws IOException      if an I/O error occurs
     */
    private void handleList(HttpServletResponse response, String token)
            throws ServletException, IOException {
        prepareJson(response);

        boolean staffView = "staff".equalsIgnoreCase(normalizeRole(staffDao.getRoleByToken(token)));

        try {
            List<Object[]> rows = slotDao.getSlotOperationalList();
            List<Object> items = JsonResponse.mapList(rows,
                    row -> staffView ? toStaffSlotMap(row) : toFullSlotMap(row));
            JsonResponse.send(response, items);
        } catch (Exception e) {
            e.printStackTrace();
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Server error.");
        }
    }

    // ---------- JSON builders ----------

    /**
     * Builds a full slot map (for manager view), including customer email.
     *
     * @param row a row from {@link ParkingslotJpaController#getSlotOperationalList()}
     * @return the projected slot fields
     */
    private Map<String, Object> toFullSlotMap(Object[] row) {
        return JsonResponse.obj(
                "slotId", row[0], "slotCode", JsonResponse.str((String) row[1]),
                "slotType", JsonResponse.str((String) row[2]), "status", JsonResponse.str((String) row[3]),
                "areaCode", JsonResponse.str((String) row[4]),
                "hasLiveBooking", Boolean.valueOf(((Number) row[5]).intValue() == 1),
                "customerEmail", JsonResponse.str((String) row[6]));
    }

    /**
     * Builds a staff-view slot map (reduced visibility).
     *
     * @param row a row from {@link ParkingslotJpaController#getSlotOperationalList()}
     * @return the projected slot fields
     */
    private Map<String, Object> toStaffSlotMap(Object[] row) {
        String status = (String) row[3];
        boolean hasLiveBooking = ((Number) row[5]).intValue() == 1;
        return JsonResponse.obj(
                "slotId", row[0], "slotCode", JsonResponse.str((String) row[1]),
                "areaCode", JsonResponse.str((String) row[4]), "slotType", JsonResponse.str((String) row[2]),
                "operationalState", JsonResponse.str(status),
                "bookingState", hasLiveBooking ? "live_booking" : "none",
                "occupied", Boolean.valueOf(isOccupiedOrReserved(status, hasLiveBooking)));
    }

    // ---------- Utility methods ----------

    /**
     * Normalizes a role string to lowercase for case-insensitive comparison.
     *
     * @param role the raw role string, may be null
     * @return the lowercase role, or an empty string if null
     */
    private String normalizeRole(String role) {
        return role == null ? "" : role.trim().toLowerCase();
    }

    /**
     * Determines whether a slot should be shown as occupied in the staff view.
     *
     * @param state          the current slot operational state
     * @param hasLiveBooking whether a live booking exists for the slot
     * @return {@code true} if the slot is occupied or reserved
     */
    private boolean isOccupiedOrReserved(String state, boolean hasLiveBooking) {
        if (hasLiveBooking) {
            return true;
        }
        if (state == null) {
            return false;
        }
        String normalized = state.trim().toLowerCase();
        return "occupied".equals(normalized) || "reserved".equals(normalized);
    }
}

