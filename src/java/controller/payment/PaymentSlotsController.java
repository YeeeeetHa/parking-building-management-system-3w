package controller.payment;

import java.io.IOException;
import java.util.Date;
import java.util.List;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * Returns the slot map for the booking UI.
 */
@WebServlet(name = "PaymentSlotsController", urlPatterns = { "/api/v1/payment/slots" })
public class PaymentSlotsController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        PaymentSupport.prepareJson(response);
        try {
            Date arrival = PaymentSupport.optionalDate(request.getParameter("arrivalTime"));
            Date departure = PaymentSupport.optionalDate(request.getParameter("departureTime"));
            if ((arrival == null) != (departure == null)) {
                PaymentSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Provide both arrival and departure time.");
                return;
            }
            if (arrival != null && !departure.after(arrival)) {
                PaymentSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Departure time must be after arrival time.");
                return;
            }
            PaymentSupport.bookingDao().expireAbandonedPayments(15);
            PaymentSupport.holdDao().expireSlotHolds();
            Integer ownHoldId = PaymentSupport.parseInteger(request.getParameter("holdId"));
            String ownHoldToken = PaymentSupport.trim(request.getParameter("holdToken"));
            List<String[]> slots = PaymentSupport.slotDao()
                    .getAllSlotsForMap(arrival, departure, ownHoldId, ownHoldToken);
            StringBuilder json = new StringBuilder("[");
            for (int i = 0; i < slots.size(); i++) {
                if (i > 0) json.append(',');
                String[] s = slots.get(i);
                json.append("{\"slotId\":").append(s[0])
                        .append(",\"slotCode\":\"").append(PaymentSupport.escapeJson(s[1]))
                        .append("\",\"slotType\":\"").append(PaymentSupport.escapeJson(s[2]))
                        .append("\",\"status\":\"").append(PaymentSupport.escapeJson(s[3]))
                        .append("\",\"areaId\":\"").append(PaymentSupport.escapeJson(s[4]))
                        .append("\",\"areaCode\":\"").append(PaymentSupport.escapeJson(s[5]))
                        .append("\",\"mapLayout\":\"")
                        .append(PaymentSupport.escapeJson(s.length > 6 && s[6] != null ? s[6] : "STANDARD_CAR"))
                        .append("\",\"floorId\":\"").append(PaymentSupport.escapeJson(s.length > 7 ? s[7] : ""))
                        .append("\",\"floorName\":\"").append(PaymentSupport.escapeJson(s.length > 8 ? s[8] : ""))
                        .append("\",\"floorCode\":\"").append(PaymentSupport.escapeJson(s.length > 9 ? s[9] : ""))
                        .append("\",\"buildingId\":\"").append(PaymentSupport.escapeJson(s.length > 10 ? s[10] : ""))
                        .append("\",\"buildingCode\":\"").append(PaymentSupport.escapeJson(s.length > 11 ? s[11] : ""))
                        .append("\",\"buildingName\":\"")
                        .append(PaymentSupport.escapeJson(s.length > 12 ? s[12] : "")).append("\"}");
            }
            response.getWriter().write(json.append(']').toString());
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
