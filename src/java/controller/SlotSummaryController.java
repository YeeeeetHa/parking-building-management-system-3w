package controller;

// Java standard library
import java.io.IOException;
import java.io.PrintWriter;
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
 *   <li>{@code GET /api/v1/slots/summary} — JSON summary of all slots and zones</li>
 * </ul></p>
 *
 * @author Walter Otter
 */
@WebServlet(name = "SlotSummaryController", urlPatterns = {"/api/v1/slots/summary"})
public class SlotSummaryController extends HttpServlet {

    /* ── Dependencies ───────────────────────── */

    private final ParkingslotJpaController slotDao = JpaFactory.getParkingslotController();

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
        // Prepares response headers for JSON and broad Cross-Origin Resource Sharing.
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");

        try (PrintWriter out = response.getWriter()) {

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

            // Initializes the JSON array representation for zone breakdowns.
            StringBuilder zonesJson = new StringBuilder("[");
            boolean first = true;
            for (Object[] row : zoneRows) {
                // Appends separator before subsequent elements.
                if (!first) zonesJson.append(",");
                first = false;
                
                // Extracts zone specific counters.
                String  areaCode = (String) row[0];
                int     zoneTotal    = ((Number) row[1]).intValue();
                int     zoneOccupied = ((Number) row[2]).intValue();

                // Formats the individual zone payload as a JSON object.
                zonesJson.append("{")
                    .append("\"name\":\"").append(areaCode).append("\",")
                    .append("\"total\":").append(zoneTotal).append(",")
                    .append("\"occupied\":").append(zoneOccupied)
                    .append("}");
            }
            // Closes the JSON array representation.
            zonesJson.append("]");

            // Writes the aggregated JSON response structure to the client output stream.
            out.print("{"
                + "\"total\":" + total + ","
                + "\"occupied\":" + occupied + ","
                + "\"reserved\":" + reserved + ","
                + "\"available\":" + available + ","
                + "\"awaitingArrival\":" + awaitingArrival + ","
                + "\"todayScheduled\":" + todayScheduled + ","
                + "\"advancePipeline\":" + advancePipeline + ","
                + "\"zones\":" + zonesJson.toString()
                + "}");

        } catch (Exception e) {
            // Logs execution failures.
            e.printStackTrace();
            
            // Transmits internal server error and fallback JSON message to the client.
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().print("{\"success\":false,\"message\":\"Server error.\"}");
        }
    }
}
