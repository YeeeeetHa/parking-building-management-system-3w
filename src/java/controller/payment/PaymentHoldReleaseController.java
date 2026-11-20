package controller.payment;

import java.io.IOException;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import utils.JsonResponse;

/**
 * Releases a slot hold.
 */
@WebServlet(name = "PaymentHoldReleaseController", urlPatterns = { "/api/v1/payment/hold/release" })
public class PaymentHoldReleaseController extends HttpServlet {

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
        boolean released = PaymentSupport.holdDao().releaseSlotHold(holdId,
                request.getParameter("holdToken"),
                PaymentSupport.defaultValue(request.getParameter("reason"), "released by customer"));
        JsonResponse.status(response, HttpServletResponse.SC_OK, released);
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }
}
