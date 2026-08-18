package controller.payment;

import java.io.IOException;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.TicketJpaController.TicketView;

/**
 * Returns a ticket by transaction reference.
 */
@WebServlet(name = "PaymentTicketController", urlPatterns = { "/api/v1/payment/ticket" })
public class PaymentTicketController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        PaymentSupport.prepareJson(response);
        String txnRef = PaymentSupport.trim(request.getParameter("ref"));
        if (PaymentSupport.blank(txnRef)) {
            PaymentSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Missing transaction reference.");
            return;
        }
        try {
            TicketView ticket = PaymentSupport.ticketDao().findByTxnRef(txnRef);
            if (ticket == null) {
                PaymentSupport.writeError(response, HttpServletResponse.SC_NOT_FOUND, "Ticket not found.");
                return;
            }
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
