package controller.payment;

import java.io.IOException;
import java.util.Date;
import java.util.List;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import utils.JsonResponse;

/**
 * Returns the slot map for the booking UI.
 */
@WebServlet(name = "PaymentSlotsController", urlPatterns = { "/api/v1/payment/slots" })
public class PaymentSlotsController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        try {
            Date arrival = PaymentSupport.optionalDate(request.getParameter("arrivalTime"));
            Date departure = PaymentSupport.optionalDate(request.getParameter("departureTime"));
            if ((arrival == null) != (departure == null)) {
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Provide both arrival and departure time.");
                return;
            }
            if (arrival != null && !departure.after(arrival)) {
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Departure time must be after arrival time.");
                return;
            }
            PaymentSupport.bookingDao().expireAbandonedPayments(15);
            PaymentSupport.holdDao().expireSlotHolds();
            Integer ownHoldId = PaymentSupport.parseInteger(request.getParameter("holdId"));
            String ownHoldToken = PaymentSupport.trim(request.getParameter("holdToken"));
            List<String[]> slots = PaymentSupport.slotDao()
                    .getAllSlotsForMap(arrival, departure, ownHoldId, ownHoldToken);
            JsonResponse.send(response, JsonResponse.mapList(slots, s -> JsonResponse.obj(
                    "slotId", PaymentSupport.parseInteger(s[0]),
                    "slotCode", JsonResponse.str(s[1]), "slotType", JsonResponse.str(s[2]),
                    "status", JsonResponse.str(s[3]), "areaId", JsonResponse.str(s[4]),
                    "areaCode", JsonResponse.str(s[5]),
                    "mapLayout", s.length > 6 && s[6] != null ? s[6] : "STANDARD_CAR",
                    "floorId", JsonResponse.str(s.length > 7 ? s[7] : ""),
                    "floorName", JsonResponse.str(s.length > 8 ? s[8] : ""),
                    "floorCode", JsonResponse.str(s.length > 9 ? s[9] : ""),
                    "buildingId", JsonResponse.str(s.length > 10 ? s[10] : ""),
                    "buildingCode", JsonResponse.str(s.length > 11 ? s[11] : ""),
                    "buildingName", JsonResponse.str(s.length > 12 ? s[12] : ""))));
        } catch (Exception exception) {
            throw new ServletException(exception);
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }
}
