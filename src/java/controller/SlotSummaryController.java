package controller;

// Java standard library
import java.io.IOException;
import java.util.List;

// Jakarta / Servlet API
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

// Project DAO
import dao.ParkingslotJpaController;

// Project utilities
import utils.JpaFactory;
import utils.JsonResponse;

/**
 * Provides a public, unauthenticated summary of parking slot availability.
 *
 * <p>Returns overall occupied / available / reserved counts plus a per-zone
 * breakdown for the home page and customer portal status bars.  No
 * authentication is required — this is the same data anyone driving past
 * would see on a physical parking sign.</p>
 *
 * <p>Endpoint:
 * <ul>
 *   <li>{@code GET /api/v1/public/slots/summary} — JSON summary of all slots and zones</li>
 * </ul></p>
 *
 * @author Walter Otter
 */
@WebServlet(name = "SlotSummaryController", urlPatterns = {"/api/v1/public/slots/summary"})
public class SlotSummaryController extends HttpServlet {

    /* ── Dependencies ───────────────────────── */

    private final ParkingslotJpaController slotDao = JpaFactory.get(ParkingslotJpaController.class);

    /* ── HTTP Method Handlers ───────────────── */

    /**
     * Handles GET requests for the slot summary.
     *
     * <p>Queries the database for overall slot counts (total, occupied, reserved,
     * available) and a per-zone breakdown, then writes the result as a JSON
     * object.</p>
     *
     * @param request  the HTTP request (no parameters required)
     * @param response the HTTP response used to write the JSON payload
     * @throws ServletException if a servlet-specific error occurs
     * @throws IOException      if an I/O error occurs
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        try {
            // Delegates global slot count retrieval to the data access object.
            int[] totals = slotDao.getSlotSummaryTotals();

            // Extracts individual totals from the results array.
            int total    = totals[0];
            int occupied = totals[1];
            int reserved = totals[2];

            // Calculates available slots and prevents negative values.
            int available = Math.max(0, total - occupied - reserved);

            int[] horizonCounts = slotDao.getHorizonReservationCounts();
            int awaitingArrival = horizonCounts[0];
            int todayScheduled  = horizonCounts[1];
            int advancePipeline = horizonCounts[2];

            // Delegates localized slot availability retrieval to the data access object.
            List<Object[]> zoneRows = slotDao.getSlotZoneBreakdown();
            List<Object> zones = JsonResponse.mapList(zoneRows, row -> JsonResponse.obj(
                    "name", JsonResponse.str((String) row[0]),
                    "total", ((Number) row[1]).intValue(),
                    "occupied", ((Number) row[2]).intValue()));

            JsonResponse.send(response, JsonResponse.obj(
                    "total", total, "occupied", occupied, "reserved", reserved, "available", available,
                    "awaitingArrival", awaitingArrival, "todayScheduled", todayScheduled,
                    "advancePipeline", advancePipeline, "zones", zones));
        } catch (Exception e) {
            // Logs execution failures.
            e.printStackTrace();

            // Transmits internal server error and fallback JSON message to the client.
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Server error.");
        }
    }
}
