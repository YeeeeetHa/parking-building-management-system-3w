package controller.payment;

import java.io.IOException;
import java.util.Date;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dto.MonthlyPass;

/**
 * Returns whether the authenticated customer's vehicle is covered by a monthly pass.
 */
@WebServlet(name = "PaymentMonthlyPassEligibilityController",
        urlPatterns = { "/api/v1/payment/monthly-pass-eligibility" })
public class PaymentMonthlyPassEligibilityController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        PaymentSupport.prepareJson(response);
        Integer customerId = PaymentSupport.resolveCustomerId(request);
        if (customerId == null) {
            PaymentSupport.writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Please log in to check monthly-pass coverage.");
            return;
        }

        String licensePlate = PaymentSupport.trim(request.getParameter("licensePlate"));
        Integer vehicleType = PaymentSupport.parseInteger(request.getParameter("vehicleType"));
        if (PaymentSupport.blank(licensePlate) || vehicleType == null) {
            PaymentSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "License plate and vehicle type are required.");
            return;
        }

        try {
            Date arrival = PaymentSupport.parseDate(request.getParameter("arrivalTime"));
            Date departure = PaymentSupport.parseDate(request.getParameter("departureTime"));
            if (!departure.after(arrival)) {
                PaymentSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Departure time must be after arrival time.");
                return;
            }
            MonthlyPass pass = PaymentSupport.findEligibleMonthlyPass(
                    customerId, licensePlate, vehicleType, arrival, departure);
            if (pass == null) {
                response.getWriter().write("{\"success\":true,\"eligible\":false}");
                return;
            }

            Integer slotId = PaymentSupport.parseInteger(request.getParameter("slotId"));
            if (slotId != null && pass.getPlan() != null && pass.getPlan().getArea() != null) {
                dto.Parkingslot s = PaymentSupport.slotDao().findParkingslot(slotId);
                if (s != null && s.getAreaId() != null && !pass.getPlan().getArea().getAreaId().equals(s.getAreaId().getAreaId())) {
                    response.getWriter().write("{\"success\":true,\"eligible\":false,\"reason\":\"ZONE_MISMATCH\"}");
                    return;
                }
            }

            response.getWriter().write("{\"success\":true,\"eligible\":true,\"passId\":"
                    + pass.getPassId() + ",\"passCode\":\"" + PaymentSupport.escapeJson(pass.getPassCode())
                    + "\",\"endDate\":" + pass.getEndDate().getTime() + "}");
        } catch (Exception exception) {
            PaymentSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Unable to verify monthly-pass coverage for this booking period.");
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
