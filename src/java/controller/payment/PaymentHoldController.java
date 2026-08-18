package controller.payment;

import java.io.IOException;
import java.util.Date;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.SlotholdJpaController.SlotHoldResult;

/**
 * Acquires a slot hold while the customer completes the booking form.
 */
@WebServlet(name = "PaymentHoldController", urlPatterns = { "/api/v1/payment/hold" })
public class PaymentHoldController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        PaymentSupport.prepareJson(response);

        Integer slotId = PaymentSupport.parseInteger(request.getParameter("slotId"));
        String holdToken = PaymentSupport.trim(request.getParameter("holdToken"));
        if (slotId == null || PaymentSupport.blank(holdToken)) {
            PaymentSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Invalid slot or missing hold token.");
            return;
        }
        try {
            Date arrival = PaymentSupport.parseDate(request.getParameter("targetTime"));
            Date departure = PaymentSupport.parseDate(request.getParameter("departureTime"));
            int bookingLead = PaymentSupport.getBookingLeadMinutes();
            Date earliestArrival = new Date(System.currentTimeMillis() + bookingLead * 60_000L);
            if (arrival.before(earliestArrival) || !departure.after(arrival)) {
                PaymentSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Please book at least " + bookingLead
                                + " minutes before arrival and choose a later departure time.");
                return;
            }
            SlotHoldResult hold = PaymentSupport.holdDao().acquireSlotHold(
                    slotId, arrival, departure, holdToken, PaymentSupport.SLOT_HOLD_MINUTES);
            if (!hold.isSuccess()) {
                PaymentSupport.writeError(response, HttpServletResponse.SC_CONFLICT, hold.getMessage());
                return;
            }
            response.getWriter().write("{\"success\":true,\"holdId\":" + hold.getHoldId()
                    + ",\"holdUntil\":\"" + PaymentSupport.escapeJson(hold.getHoldUntil())
                    + "\",\"message\":\"Slot reserved while you complete the form.\"}");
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
