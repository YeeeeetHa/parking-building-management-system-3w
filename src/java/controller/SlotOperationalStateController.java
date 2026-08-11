package controller;

// Java standard library
import java.io.IOException;
import java.io.PrintWriter;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// Jakarta / Servlet API
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

// Project DAO / DTO
import dao.ParkingslotJpaController;
import dao.ParkingslotJpaController.SlotStateChangeResult;
import dao.RefundexceptionJpaController;
import utils.SessionManager;

// Project utilities
import utils.AuthUtils;
import utils.GmailNotifier;
import utils.HelperUtils;
import utils.JpaFactory;

/**
 * Protected parking-slot operational-state API for the staff dashboard.
 *
 * <p>Endpoints:
 * <ul>
 *   <li>GET  /api/v1/admin/slots/list  — returns every slot with current state,
 *       live-booking status, and customer email</li>
 *   <li>POST /api/v1/admin/slots/state — updates a slot's operational state;
 *       when placing a slot into Maintenance, active bookings are relocated
 *       or cancelled automatically</li>
 * </ul></p>
 *
 * <p>Role requirements:
 * <ul>
 *   <li>List:  admin, manager, or staff</li>
 *   <li>State: admin or manager only</li>
 * </ul></p>
 *
 * @author SmartParking Team
 */
@WebServlet(name = "SlotOperationalStateController", urlPatterns = { "/api/v1/admin/slots/*" })
public class SlotOperationalStateController extends BaseHttpServlet {

    // DAO fields
    private final ParkingslotJpaController slotDao = JpaFactory.getParkingslotController();
    private final RefundexceptionJpaController refundDao = JpaFactory.getRefundexceptionController();
    private final SessionManager staffDao = new SessionManager(JpaFactory.getStaffController());

    // Constants
    private static final Set<String> ALLOWED_STATES = new HashSet<>(
            Arrays.asList("Empty", "Reserved", "Occupied", "Maintenance", "Blocked"));

    // ---------- CORS configuration ----------

    @Override
    protected String getAllowedMethods() {
        return "GET, POST, PUT, OPTIONS";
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

    /**
     * Handles POST requests for slot state updates.
     * Authenticates the caller as admin or manager, validates parameters,
     * delegates to the DAO layer for the transactional update, and sends
     * email notifications for affected bookings.
     *
     * @param request  the HTTP request containing slotId, state, and reason
     * @param response the HTTP response used to write the JSON result
     * @throws ServletException if a servlet-specific error occurs
     * @throws IOException      if an I/O error occurs
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String token = authenticateMutation(request, response);
        if (token == null) {
            return;
        }

        String pathInfo = request.getPathInfo();
        if ("/state".equals(pathInfo)) {
            handleStateUpdate(request, response, token);
        } else {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    /**
     * Forwards PUT requests to {@link #doPost} for compatibility with
     * clients that use PUT for state changes.
     *
     * @param request  the HTTP request
     * @param response the HTTP response
     * @throws ServletException if a servlet-specific error occurs
     * @throws IOException      if an I/O error occurs
     */
    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        doPost(request, response);
    }

    // ---------- Authentication helpers ----------

    /**
     * Authenticates the caller for read-only list access.
     * Admin, manager, and staff roles are permitted.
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

    /**
     * Authenticates the caller for mutation operations.
     * Only manager role is permitted.
     *
     * @param request  the HTTP request containing the auth token
     * @param response the HTTP response used to send auth errors
     * @return the validated token string, or {@code null} if unauthorized
     * @throws IOException if an I/O error occurs writing the error response
     */
    private String authenticateMutation(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        return AuthUtils.requireRole(request, response, staffDao, "manager");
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
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");

        boolean staffView = "staff".equalsIgnoreCase(normalizeRole(staffDao.getRoleByToken(token)));

        try {
            List<Object[]> rows = slotDao.getSlotOperationalList();
            PrintWriter out = response.getWriter();

            StringBuilder json = new StringBuilder("[");
            boolean first = true;
            for (Object[] row : rows) {
                if (!first) {
                    json.append(',');
                }
                first = false;
                if (staffView) {
                    appendStaffSlotJson(json, row);
                } else {
                    appendFullSlotJson(json, row);
                }
            }
            json.append(']');

            response.setStatus(HttpServletResponse.SC_OK);
            out.write(json.toString());
        } catch (Exception e) {
            e.printStackTrace();
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().write("{\"success\":false,\"message\":\"Server error.\"}");
        }
    }

    /**
     * Processes a slot operational-state change request.
     * Validates input, delegates to the DAO layer, creates refund exceptions
     * when a booking is cancelled, and sends email notifications.
     *
     * @param request  the HTTP request containing slotId, state, and reason
     * @param response the HTTP response to write the JSON result to
     * @param token    the authenticated staff token
     * @throws ServletException if a servlet-specific error occurs
     * @throws IOException      if an I/O error occurs
     */
    private void handleStateUpdate(HttpServletRequest request, HttpServletResponse response,
            String token) throws ServletException, IOException {
        String slotIdRaw = request.getParameter("slotId");
        String state = normalizeState(request.getParameter("state"));
        String reason = request.getParameter("reason");

        // Validate input
        if (slotIdRaw == null || state == null || !ALLOWED_STATES.contains(state)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Invalid slot or state.");
            return;
        }
        if (reason == null || reason.trim().isEmpty() || reason.trim().length() > 500) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "A reason (up to 500 characters) is required for a slot state change.");
            return;
        }

        int slotId;
        try {
            slotId = Integer.parseInt(slotIdRaw);
        } catch (NumberFormatException e) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid slot id.");
            return;
        }

        try {
            String staffIdStr = staffDao.getStaffIdByToken(token);
            Integer staffId = staffIdStr != null ? Integer.valueOf(staffIdStr) : null;

            // Delegate the transactional update to the DAO layer
            SlotStateChangeResult result = slotDao.updateSlotOperationalState(
                    slotId, state, reason.trim(), staffId);

            if (!result.isSuccess()) {
                int httpStatus = "SLOT_OCCUPIED".equals(result.getCode())
                        ? HttpServletResponse.SC_CONFLICT
                        : "SLOT_NOT_FOUND".equals(result.getCode())
                                ? HttpServletResponse.SC_NOT_FOUND
                                : HttpServletResponse.SC_BAD_REQUEST;
                writeError(response, httpStatus, result.getMessage());
                return;
            }

            // Side-effects: refund exception + email notifications
            String bookingAction = result.getBookingAction();

            if ("cancelled".equals(bookingAction) && result.getAffectedBookingId() != null) {
                // Create refund exception for system-maintenance cancellation
                refundDao.createFromBooking(result.getAffectedBookingId(),
                        "system_maintenance_cancellation",
                        result.getCancellationReason(),
                        "pending_review", staffId);

                // Send cancellation email
                sendCancellationEmail(result);
            } else if ("relocated".equals(bookingAction) && result.getAffectedBookingId() != null) {
                // Send relocation notification
                sendRelocationEmail(result);
            }

            // Write success response
            response.setContentType("application/json;charset=UTF-8");
            response.setHeader("Access-Control-Allow-Origin", "*");
            response.setStatus(HttpServletResponse.SC_OK);
            response.getWriter().write("{\"success\":true,\"state\":\""
                    + HelperUtils.escapeJson(state) + "\",\"bookingAction\":\""
                    + HelperUtils.escapeJson(bookingAction) + "\"}");
        } catch (Exception e) {
            e.printStackTrace();
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.setContentType("application/json;charset=UTF-8");
            response.setHeader("Access-Control-Allow-Origin", "*");
            response.getWriter().write("{\"success\":false,\"message\":\"Server error.\"}");
        }
    }

    // ---------- JSON builders ----------

    /**
     * Appends a full slot JSON object (for admin/manager view) to the
     * string builder, including customer email.
     *
     * @param json the accumulating JSON string builder
     * @param row  a row from {@link ParkingslotJpaController#getSlotOperationalList()}
     */
    private void appendFullSlotJson(StringBuilder json, Object[] row) {
        json.append("{\"slotId\":").append(row[0])
                .append(",\"slotCode\":\"").append(HelperUtils.escapeJson((String) row[1])).append('"')
                .append(",\"slotType\":\"").append(HelperUtils.escapeJson((String) row[2])).append('"')
                .append(",\"status\":\"").append(HelperUtils.escapeJson((String) row[3])).append('"')
                .append(",\"areaCode\":\"").append(HelperUtils.escapeJson((String) row[4])).append('"')
                .append(",\"hasLiveBooking\":").append(((Number) row[5]).intValue() == 1)
                .append(",\"customerEmail\":\"").append(HelperUtils.escapeJson((String) row[6])).append('"')
                .append('}');
    }

    /**
     * Appends a staff-view slot JSON object (reduced visibility) to the
     * string builder.
     *
     * @param json the accumulating JSON string builder
     * @param row  a row from {@link ParkingslotJpaController#getSlotOperationalList()}
     */
    private void appendStaffSlotJson(StringBuilder json, Object[] row) {
        String status = (String) row[3];
        boolean hasLiveBooking = ((Number) row[5]).intValue() == 1;

        json.append("{\"slotId\":").append(row[0])
                .append(",\"slotCode\":\"").append(HelperUtils.escapeJson((String) row[1])).append('"')
                .append(",\"areaCode\":\"").append(HelperUtils.escapeJson((String) row[4])).append('"')
                .append(",\"slotType\":\"").append(HelperUtils.escapeJson((String) row[2])).append('"')
                .append(",\"operationalState\":\"").append(HelperUtils.escapeJson(status)).append('"')
                .append(",\"bookingState\":\"").append(hasLiveBooking ? "live_booking" : "none").append('"')
                .append(",\"occupied\":").append(isOccupiedOrReserved(status, hasLiveBooking))
                .append('}');
    }

    // ---------- Email notification helpers ----------

    /**
     * Sends a cancellation notification email to the affected customer.
     *
     * @param result the state-change result with cancellation details
     */
    private void sendCancellationEmail(SlotStateChangeResult result) {
        if (result.getCustomerEmail() == null) {
            return;
        }
        GmailNotifier.sendCancellation(result.getAffectedBookingId(), result.getCustomerName(),
                result.getCustomerEmail(), result.getCancellationReason());
    }

    /**
     * Sends a relocation notification email to the affected customer.
     *
     * @param result the state-change result with relocation details
     */
    private void sendRelocationEmail(SlotStateChangeResult result) {
        if (result.getCustomerEmail() == null) {
            return;
        }
        GmailNotifier.sendBookingEdited(result.getAffectedBookingId(), result.getCustomerName(),
                result.getCustomerEmail(), result.getReplacementSlotCode(), "", "", "", "",
                result.getEditReason());
    }

    // ---------- Utility methods ----------

    /**
     * Writes a JSON error response with the given HTTP status code and message.
     *
     * @param response the HTTP response to write to
     * @param status   the HTTP status code
     * @param message  the human-readable error message
     * @throws IOException if an I/O error occurs
     */
    @Override
    protected void writeError(HttpServletResponse response, int status, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.getWriter().write("{\"success\":false,\"message\":\""
                + HelperUtils.escapeJson(message) + "\"}");
    }

    /**
     * Normalizes a raw state string to a canonical display value.
     *
     * @param raw the raw input string, may be null
     * @return the canonical state ("Empty", "Reserved", "Occupied",
     *         "Maintenance", or "Blocked"), or {@code null} if unrecognized
     */
    private String normalizeState(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim().toLowerCase();
        if ("empty".equals(value) || "available".equals(value)) {
            return "Empty";
        }
        if ("reserved".equals(value)) {
            return "Reserved";
        }
        if ("occupied".equals(value)) {
            return "Occupied";
        }
        if ("maintenance".equals(value)) {
            return "Maintenance";
        }
        if ("blocked".equals(value) || "locked".equals(value)) {
            return "Blocked";
        }
        return null;
    }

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

