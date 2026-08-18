package controller.payment;

import java.io.IOException;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.TicketJpaController.TicketView;
import dto.Booking;

/**
 * Confirms a mock VNPay payment.
 */
@WebServlet(name = "PaymentConfirmController", urlPatterns = { "/api/v1/payment/confirm" })
public class PaymentConfirmController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        PaymentSupport.prepareJson(response);

        if (PaymentSupport.isRateLimitedPaymentAction("/confirm", request)) {
            response.setStatus(429);
            response.getWriter().write("{\"success\":false,\"error\":\"RATE_LIMIT_EXCEEDED\","
                    + "\"message\":\"Too many payment attempts. Please wait a moment and try again.\"}");
            return;
        }

        if (!PaymentSupport.USE_MOCK_VNPAY) {
            PaymentSupport.writeError(response, HttpServletResponse.SC_NOT_FOUND, "Mock payment is disabled.");
            return;
        }
        String txnRef = PaymentSupport.trim(request.getParameter("txnRef"));
        if (PaymentSupport.blank(txnRef)) {
            PaymentSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Missing transaction reference.");
            return;
        }
        try {
            Booking booking = PaymentSupport.bookingDao().findByTxnRef(txnRef);
            if (booking == null) {
                PaymentSupport.writeError(response, HttpServletResponse.SC_NOT_FOUND, "Booking not found.");
                return;
            }
            TicketView ticket = PaymentSupport.ticketDao().createTicketForPaidBooking(
                    booking.getBookingId(), booking.getPaymentMethod(), PaymentSupport.calculateAmount(booking));
            if (ticket == null) {
                PaymentSupport.writeError(response, HttpServletResponse.SC_CONFLICT, "Unable to create ticket.");
                return;
            }
            PaymentSupport.sendConfirmationEmailAsync(booking.getBookingId(), ticket,
                    PaymentSupport.calculateAmount(booking));
            response.getWriter().write(PaymentSupport.ticketJson(ticket));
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
