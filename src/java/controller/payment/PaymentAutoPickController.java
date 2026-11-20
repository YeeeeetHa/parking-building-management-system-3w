package controller.payment;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Objects;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import utils.JsonResponse;

/**
 * Auto-picks a batch of candidate slots for the selected vehicle type and window.
 */
@WebServlet(name = "PaymentAutoPickController", urlPatterns = { "/api/v1/payment/slots/auto-pick" })
public class PaymentAutoPickController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        Integer vehicleTypeId = PaymentSupport.parseInteger(request.getParameter("vehicleTypeId"));
        if (vehicleTypeId == null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid vehicle type.");
            return;
        }
        try {
            Date arrival = PaymentSupport.parseDate(request.getParameter("arrivalTime"));
            Date departure = PaymentSupport.parseDate(request.getParameter("departureTime"));
            if (!departure.after(arrival)) {
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Valid arrival and departure time are required.");
                return;
            }
            int limit = PaymentSupport.readAutoPickSlotCount();
            List<Integer> exclude = new ArrayList<Integer>();
            String excludeParam = PaymentSupport.trim(request.getParameter("exclude"));
            if (!PaymentSupport.blank(excludeParam)) {
                for (String token : excludeParam.split(",")) {
                    Integer id = PaymentSupport.parseInteger(token);
                    if (id != null) exclude.add(id);
                }
            }
            List<Object[]> candidates = PaymentSupport.slotDao().findAutoPickSlots(
                    vehicleTypeId, arrival, departure, exclude, limit);
            JsonResponse.ok(response,
                    "candidates", JsonResponse.mapList(candidates, row -> JsonResponse.obj(
                            "slotId", row[0], "slotCode", Objects.toString(row[1], ""),
                            "areaId", row[2], "areaCode", Objects.toString(row[3], ""),
                            "floorId", row[4], "floorName", Objects.toString(row[5], ""),
                            "buildingName", Objects.toString(row[6], ""),
                            "slotType", Objects.toString(row[7], ""))),
                    "exhausted", Boolean.valueOf(candidates.size() < limit));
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
