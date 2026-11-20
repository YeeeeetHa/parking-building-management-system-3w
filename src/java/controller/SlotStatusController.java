package controller;

import java.io.IOException;
import java.util.List;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.ParkingslotJpaController;

import utils.JpaFactory;
import utils.JsonResponse;

/**
 * Returns the current status of every parking slot.
 *
 * <p>Endpoints:
 * <ul>
 *   <li>GET  /api/v1/slots/status — returns all slot codes and their statuses as JSON</li>
 *   <li>POST /api/v1/slots/status — same as GET (legacy compatibility)</li>
 * </ul></p>
 *
 * <p><b>Deprecation note:</b> this endpoint is superseded by
 * {@code GET /api/v1/slots/summary} and {@code GET /api/v1/admin/slots/list}.
 * It is retained for backward compatibility only.</p>
 *
 * @author SmartParking Team
 */
@WebServlet(name = "SlotStatusController", urlPatterns = { "/api/v1/slots/status" })
public class SlotStatusController extends HttpServlet {

    private final ParkingslotJpaController slotDao = JpaFactory.getParkingslotController();

    /* ── HTTP Method Handlers ───────────────── */

    /**
     * Handles GET requests by returning all parking slot codes and their
     * current statuses as a JSON array.
     *
     * @param request  the HTTP request
     * @param response the HTTP response used to write the JSON result
     * @throws ServletException if a servlet-specific error occurs
     * @throws IOException      if an I/O error occurs
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        // Delegates GET request handling to the shared processing routine.
        processRequest(response);
    }

    /**
     * Handles POST requests by returning all parking slot codes and their
     * current statuses as a JSON array. Provided for legacy compatibility;
     * clients should prefer GET.
     *
     * @param request  the HTTP request
     * @param response the HTTP response used to write the JSON result
     * @throws ServletException if a servlet-specific error occurs
     * @throws IOException      if an I/O error occurs
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        // Delegates POST request handling to the shared processing routine.
        processRequest(response);
    }

    /**
     * Handles CORS preflight requests so that browser-based clients can
     * call this endpoint from any origin.
     *
     * @param request  the HTTP request
     * @param response the HTTP response
     */
    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        // Sets broad Cross-Origin Resource Sharing headers for preflight requests.
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        
        // Confirms successful preflight evaluation.
        response.setStatus(HttpServletResponse.SC_OK);
    }

    /* ── Internal Utilities ─────────────────── */

    /**
     * Queries all parking slot statuses via the JPA DAO layer and writes
     * the result as a JSON array to the response.
     *
     * @param response the HTTP response to write to
     * @throws IOException if an I/O error occurs while writing the response
     */
    private void processRequest(HttpServletResponse response) throws IOException {
        try {
            // Retrieves current slot assignments from the database layer.
            List<Object[]> rows = slotDao.getSlotStatuses();
            List<Object> items = JsonResponse.mapList(rows, row -> JsonResponse.obj(
                    "slot_code", JsonResponse.str((String) row[0]),
                    "status", JsonResponse.str((String) row[1])));
            JsonResponse.send(response, items);
        } catch (Exception e) {
            // Logs data retrieval failures.
            e.printStackTrace();

            // Reverts to an internal server error response on failure.
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to retrieve slot statuses.");
        }
    }
}
