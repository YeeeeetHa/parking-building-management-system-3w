package controller.payment;

import java.io.IOException;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.PricingrulesJpaController.FeeBreakdown;
import utils.JsonResponse;

/**
 * Returns a fee quote.
 */
@WebServlet(name = "PaymentQuoteController", urlPatterns = { "/api/v1/payment/quote" })
public class PaymentQuoteController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        JsonResponse.prepare(response);
        Integer vehicleTypeId = PaymentSupport.parseInteger(request.getParameter("vehicleType"));
        if (vehicleTypeId == null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid vehicle type.");
            return;
        }
        try {
            FeeBreakdown quote = PaymentSupport.calculateQuote(vehicleTypeId,
                    PaymentSupport.parseDate(request.getParameter("arrivalTime")),
                    PaymentSupport.parseDate(request.getParameter("departureTime")));
            JsonResponse.ok(response,
                    "amount", Long.valueOf(quote.finalAmount.longValue()),
                    "baseAmount", Long.valueOf(quote.baseAmount.longValue()),
                    "baseFee", Long.valueOf(quote.baseFee.longValue()),
                    "extraHoursFee", Long.valueOf(quote.extraHoursFee.longValue()),
                    "peakSurcharge", Long.valueOf(quote.peakSurcharge.longValue()),
                    "overdueFee", Long.valueOf(quote.overdueFee.longValue()),
                    "discount", Long.valueOf(quote.discount.longValue()),
                    "pricingRuleId", quote.pricingRuleId,
                    "rateRevision", Integer.valueOf(quote.rateRevision),
                    "roundingMinutes", Integer.valueOf(quote.snapshotRoundingMinutes),
                    "billedHours", Integer.valueOf(quote.billedHours),
                    "billedDays", Integer.valueOf(quote.billedDays),
                    "billedNights", Integer.valueOf(quote.billedNights),
                    "currency", "VND");
        } catch (Exception exception) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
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
