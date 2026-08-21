package controller.payment;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * Auto-picks a batch of candidate slots for the selected vehicle type and window.
 */
@WebServlet(name = "PaymentAutoPickController", urlPatterns = { "/api/v1/payment/slots/auto-pick" })
public class PaymentAutoPickController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        PaymentSupport.prepareJson(response);
        Integer vehicleTypeId = PaymentSupport.parseInteger(request.getParameter("vehicleTypeId"));
        if (vehicleTypeId == null) {
            PaymentSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid vehicle type.");
            return;
        }
        try {
            Date arrival = PaymentSupport.parseDate(request.getParameter("arrivalTime"));
            Date departure = PaymentSupport.parseDate(request.getParameter("departureTime"));
            if (arrival == null || departure == null || !departure.after(arrival)) {
                PaymentSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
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
            StringBuilder json = new StringBuilder("{\"success\":true,\"candidates\":[");
            for (int i = 0; i < candidates.size(); i++) {
                if (i > 0) json.append(',');
                Object[] row = candidates.get(i);
                json.append("{\"slotId\":").append(row[0])
                    .append(",\"slotCode\":\"").append(PaymentSupport.escapeJson(row[1] == null ? "" : row[1].toString()))
                    .append("\",\"areaId\":").append(row[2] == null ? "null" : row[2].toString())
                    .append(",\"areaCode\":\"").append(PaymentSupport.escapeJson(row[3] == null ? "" : row[3].toString()))
                    .append("\",\"floorId\":").append(row[4] == null ? "null" : row[4].toString())
                    .append(",\"floorName\":\"").append(PaymentSupport.escapeJson(row[5] == null ? "" : row[5].toString()))
                    .append("\",\"buildingName\":\"").append(PaymentSupport.escapeJson(row[6] == null ? "" : row[6].toString()))
                    .append("\",\"slotType\":\"").append(PaymentSupport.escapeJson(row[7] == null ? "" : row[7].toString()))
                    .append("\"}");
            }
            json.append("],\"exhausted\":").append(candidates.size() < limit).append('}');
            response.getWriter().write(json.toString());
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
