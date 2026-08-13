package controller.booking;

import java.io.IOException;
import java.util.List;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dto.Booking;

/**
 * Staff booking ledger.
 *
 * <p>GET /api/v1/bookings/list — returns every booking for the operational
 * ledger, limiting attendant users to operational fields.</p>
 */
@WebServlet(name = "BookingListController", urlPatterns = { "/api/v1/bookings/list" })
public class BookingListController extends BookingBaseServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        try {
            String token = requireOps(request, response);
            if (token == null) return;
            handleList(response, token);
        } catch (RuntimeException exception) {
            handleServerError(response, "Unable to process booking request.", exception);
        }
    }

    private void handleList(HttpServletResponse response, String token) throws IOException {
        try {
            List<Booking> bookings = bookingDao.findBookingsForLedger();
            boolean attendant = "attendant".equalsIgnoreCase(sessionDao.getRoleByToken(token));
            StringBuilder json = new StringBuilder("[");
            for (int index = 0; index < bookings.size(); index++) {
                if (attendant) {
                    appendAttendantBookingJson(json, bookings.get(index));
                } else {
                    appendFullBookingJson(json, bookings.get(index));
                }
                if (index + 1 < bookings.size()) {
                    json.append(',');
                }
            }
            json.append(']');
            response.getWriter().write(json.toString());
        } catch (Exception exception) {
            log("Unable to load the booking ledger", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load bookings.");
        }
    }
}
