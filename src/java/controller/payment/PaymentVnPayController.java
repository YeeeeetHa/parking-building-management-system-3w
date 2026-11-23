package controller.payment;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.TicketJpaController.TicketView;
import dto.Booking;
import utils.VNPayService;

/**
 * VNPay return/callback.
 */
@WebServlet(name = "PaymentVnPayController", urlPatterns = { "/api/v1/callbacks/vnpay/bookings" })
public class PaymentVnPayController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        try {
            Map<String, String> params = new HashMap<String, String>();
            for (Map.Entry<String, String[]> entry : request.getParameterMap().entrySet()) {
                if (entry.getValue().length > 0) params.put(entry.getKey(), entry.getValue()[0]);
            }
            boolean hashValid = VNPayService.verifyReturnHash(params);
            String responseCode = params.get("vnp_ResponseCode");
            String txnRef = params.get("vnp_TxnRef");
            if (hashValid && "00".equals(responseCode) && "00".equals(params.get("vnp_TransactionStatus"))
                    && txnRef != null) {
                Booking booking = PaymentSupport.bookingDao().findByTxnRef(txnRef);
                if (booking != null && "active".equalsIgnoreCase(booking.getStatus())) {
                    long amount = PaymentSupport.calculateAmount(booking);
                    long returnedAmount = PaymentSupport.parseLong(params.get("vnp_Amount"), -1L);
                    if (returnedAmount != Math.multiplyExact(amount, 100L)) {
                        response.sendRedirect(PaymentSupport.getFrontendUrl() + "/customer/book?result=failed");
                        return;
                    }
                    TicketView ticket = PaymentSupport.ticketDao().createTicketForBooking(
                            booking.getBookingId(), booking.getPaymentMethod(), amount, true);
                    PaymentSupport.sendConfirmationEmailAsync(booking.getBookingId(), ticket, amount);
                    response.sendRedirect(PaymentSupport.getFrontendUrl() + "/customer/booking-qr?ticketId="
                            + PaymentSupport.urlEncode(String.valueOf(ticket.getTicketId())));
                    return;
                }
            }
            if (hashValid && txnRef != null) {
                Booking booking = PaymentSupport.bookingDao().findByTxnRef(txnRef);
                if (booking != null) {
                    PaymentSupport.bookingDao().cancelBooking(booking.getBookingId(),
                            "VNPay payment not completed.");
                    PaymentSupport.ticketDao().markPaymentStatusByBooking(booking.getBookingId(), "FAILED",
                            "VNPay return failed: responseCode=" + (responseCode != null ? responseCode : "null"));
                }
            }
            response.sendRedirect(PaymentSupport.getFrontendUrl() + "/customer/book?result=failed");
        } catch (Exception exception) {
            throw new ServletException(exception);
        }
    }
}
