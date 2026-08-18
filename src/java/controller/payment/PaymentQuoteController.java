package controller.payment;

import java.io.IOException;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.PricingrulesJpaController.FeeBreakdown;

/**
 * Returns a fee quote.
 */
@WebServlet(name = "PaymentQuoteController", urlPatterns = { "/api/v1/payment/quote" })
public class PaymentQuoteController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        PaymentSupport.prepareJson(response);
        Integer vehicleTypeId = PaymentSupport.parseInteger(request.getParameter("vehicleType"));
        if (vehicleTypeId == null) {
            PaymentSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid vehicle type.");
            return;
        }
        try {
            FeeBreakdown quote = PaymentSupport.calculateQuote(vehicleTypeId,
                    PaymentSupport.parseDate(request.getParameter("arrivalTime")),
                    PaymentSupport.parseDate(request.getParameter("departureTime")));
            response.getWriter().write("{\"success\":true,\"amount\":" + quote.finalAmount.longValue()
                    + ",\"baseAmount\":" + quote.baseAmount.longValue()
                    + ",\"baseFee\":" + quote.baseFee.longValue()
                    + ",\"extraHoursFee\":" + quote.extraHoursFee.longValue()
                    + ",\"peakSurcharge\":" + quote.peakSurcharge.longValue()
                    + ",\"overdueFee\":" + quote.overdueFee.longValue()
                    + ",\"discount\":" + quote.discount.longValue()
                    + ",\"pricingRuleId\":" + (quote.pricingRuleId != null ? quote.pricingRuleId : "null")
                    + ",\"rateRevision\":" + quote.rateRevision
                    + ",\"roundingMinutes\":" + quote.snapshotRoundingMinutes
                    + ",\"billedHours\":" + quote.billedHours
                    + ",\"billedDays\":" + quote.billedDays
                    + ",\"billedNights\":" + quote.billedNights
                    + ",\"currency\":\"VND\"}");
        } catch (Exception exception) {
            PaymentSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Invalid arrival or departure time.");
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
