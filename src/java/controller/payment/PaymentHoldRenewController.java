package controller.payment;

import controller.BaseHttpServlet;
import java.io.IOException;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import utils.JsonResponse;

/**
 * Renews a slot hold.
 */
@WebServlet(name = "PaymentHoldRenewController", urlPatterns = { "/api/v1/payment/hold/renew" })
public class PaymentHoldRenewController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");
        JsonResponse.prepare(response);

        Integer holdId = PaymentSupport.parseInteger(request.getParameter("holdId"));
        if (holdId == null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid hold id.");
            return;
        }
        boolean renewed = PaymentSupport.holdDao().renewSlotHold(holdId,
                request.getParameter("holdToken"), PaymentSupport.SLOT_HOLD_MINUTES);
        if (!renewed) {
            JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                    "Your slot hold has expired. Please select again.");
            return;
        }
        JsonResponse.ok(response);
    }

    @Override protected String getAllowedMethods() { return "GET, POST, OPTIONS"; }
}
