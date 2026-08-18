package controller.payment;

import java.io.IOException;
import java.util.Date;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import utils.InputValidator;

/**
 * Returns whether a vehicle already has an overlapping active booking.
 */
@WebServlet(name = "PaymentVehicleConflictController", urlPatterns = { "/api/v1/payment/vehicle-conflict" })
public class PaymentVehicleConflictController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        PaymentSupport.prepareJson(response);
        String licensePlate = PaymentSupport.trim(request.getParameter("licensePlate"));
        Integer vehicleType = PaymentSupport.parseInteger(request.getParameter("vehicleType"));
        if (PaymentSupport.blank(licensePlate) || vehicleType == null
                || !InputValidator.isValidLicensePlate(licensePlate, vehicleType)) {
            PaymentSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Enter a valid license plate.");
            return;
        }
        try {
            Date arrival = PaymentSupport.parseDate(request.getParameter("arrivalTime"));
            Date departure = PaymentSupport.parseDate(request.getParameter("departureTime"));
            if (!departure.after(arrival)) {
                PaymentSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Invalid parking time window.");
                return;
            }
            boolean conflict = PaymentSupport.bookingDao().hasVehicleConflict(licensePlate, arrival, departure);
            response.getWriter().write("{\"success\":true,\"conflict\":" + conflict + "}");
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
