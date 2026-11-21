package controller.payment;

import java.io.IOException;
import java.util.Date;
import java.util.Map;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.google.gson.JsonObject;

import controller.BaseHttpServlet;
import dao.SlotholdJpaController.SlotHoldResult;
import utils.JsonResponse;

/**
 * Manages temporary slot holds while a customer completes the booking checkout form.
 *
 * <ul>
 *   <li>{@code POST /api/v1/public/bookings/holds} — acquire a slot hold</li>
 *   <li>{@code PUT /api/v1/public/bookings/holds/{holdToken}} — renew an active hold</li>
 *   <li>{@code DELETE /api/v1/public/bookings/holds/{holdToken}} — release a hold</li>
 *   <li>{@code POST /api/v1/public/bookings/holds/{holdToken}/release} — POST alias for {@code navigator.sendBeacon()}</li>
 * </ul>
 */
@WebServlet(name = "PaymentHoldController", urlPatterns = {
        "/api/v1/public/bookings/holds",
        "/api/v1/public/bookings/holds/*" })
public class PaymentHoldController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected String getAllowedMethods() {
        return "POST, PUT, DELETE, OPTIONS";
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        JsonResponse.prepare(response);

        String[] segs = pathSegments(request);
        if (segs.length == 2 && "release".equals(segs[1])) {
            handleRelease(request, response, segs[0]);
            return;
        }
        if (segs.length != 0) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            return;
        }

        String rawBody = readBody(request);
        JsonObject json = parseJsonObject(rawBody);
        Map<String, String> form = parseFormBody(rawBody);

        Integer slotId = PaymentSupport.parseInteger(extractParam(request, json, form, "slotId"));
        String holdToken = PaymentSupport.trim(extractParam(request, json, form, "holdToken"));
        if (slotId == null || PaymentSupport.blank(holdToken)) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Invalid slot or missing hold token.");
            return;
        }
        try {
            Date arrival = PaymentSupport.parseDate(extractParam(request, json, form, "targetTime", "arrivalTime"));
            Date departure = PaymentSupport.parseDate(extractParam(request, json, form, "departureTime"));
            int bookingLead = PaymentSupport.getBookingLeadMinutes();
            Date earliestArrival = new Date(System.currentTimeMillis() + bookingLead * 60_000L);
            if (arrival.before(earliestArrival) || !departure.after(arrival)) {
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Please book at least " + bookingLead
                                + " minutes before arrival and choose a later departure time.");
                return;
            }
            SlotHoldResult hold = PaymentSupport.holdDao().acquireSlotHold(
                    slotId, arrival, departure, holdToken, PaymentSupport.SLOT_HOLD_MINUTES);
            if (!hold.isSuccess()) {
                JsonResponse.error(response, HttpServletResponse.SC_CONFLICT, hold.getMessage());
                return;
            }
            JsonResponse.ok(response, "holdId", Integer.valueOf(hold.getHoldId()),
                    "holdUntil", JsonResponse.str(hold.getHoldUntil()),
                    "message", "Slot reserved while you complete the form.");
        } catch (Exception exception) {
            throw new ServletException(exception);
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");
        JsonResponse.prepare(response);

        String[] segs = pathSegments(request);
        if (segs.length != 1) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Hold token is required in path.");
            return;
        }

        String rawBody = readBody(request);
        JsonObject json = parseJsonObject(rawBody);
        Map<String, String> form = parseFormBody(rawBody);

        Integer holdId = PaymentSupport.parseInteger(extractParam(request, json, form, "holdId"));
        String holdToken = PaymentSupport.trim(segs[0]);
        if (PaymentSupport.blank(holdToken)) {
            holdToken = PaymentSupport.trim(extractParam(request, json, form, "holdToken"));
        }
        if (holdId == null || PaymentSupport.blank(holdToken)) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid hold id or token.");
            return;
        }
        boolean renewed = PaymentSupport.holdDao().renewSlotHold(
                holdId, holdToken, PaymentSupport.SLOT_HOLD_MINUTES);
        if (!renewed) {
            JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                    "Your slot hold has expired. Please select again.");
            return;
        }
        JsonResponse.ok(response);
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");
        JsonResponse.prepare(response);

        String[] segs = pathSegments(request);
        if (segs.length != 1) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Hold token is required in path.");
            return;
        }
        handleRelease(request, response, segs[0]);
    }

    private void handleRelease(HttpServletRequest request, HttpServletResponse response, String pathHoldToken)
            throws IOException {
        String rawBody = readBody(request);
        JsonObject json = parseJsonObject(rawBody);
        Map<String, String> form = parseFormBody(rawBody);

        Integer holdId = PaymentSupport.parseInteger(extractParam(request, json, form, "holdId"));
        String holdToken = PaymentSupport.trim(pathHoldToken);
        if (PaymentSupport.blank(holdToken)) {
            holdToken = PaymentSupport.trim(extractParam(request, json, form, "holdToken"));
        }
        if (holdId == null || PaymentSupport.blank(holdToken)) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid hold id.");
            return;
        }
        String reason = PaymentSupport.defaultValue(
                extractParam(request, json, form, "reason"), "released by customer");
        boolean released = PaymentSupport.holdDao().releaseSlotHold(holdId, holdToken, reason);
        JsonResponse.status(response, HttpServletResponse.SC_OK, released);
    }
}
