package controller.booking;

import java.io.IOException;
import java.util.List;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dto.Booking;
import utils.JsonResponse;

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
            List<Object> payload = attendant
                    ? JsonResponse.mapList(bookings, this::attendantBookingMap)
                    : JsonResponse.mapList(bookings, this::fullBookingMap);
            JsonResponse.send(response, payload);
        } catch (Exception exception) {
            log("Unable to load the booking ledger", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load bookings.");
        }
    }
}
