package controller.booking;

import java.io.IOException;
import java.util.Locale;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.BookingJpaController.BookingOperationResult;
import dto.Booking;
import utils.InputValidator;

/**
 * Manager-only booking approvals:
 * <ul>
 *   <li>POST /api/v1/bookings/approve</li>
 *   <li>POST /api/v1/bookings/approve-vehicle-change</li>
 *   <li>POST /api/v1/bookings/approve-vehicle-type-change</li>
 * </ul>
 */
@WebServlet(name = "BookingApprovalController", urlPatterns = {
        "/api/v1/bookings/approve",
        "/api/v1/bookings/approve-vehicle-change",
        "/api/v1/bookings/approve-vehicle-type-change" })
public class BookingApprovalController extends BookingBaseServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        try {
            String token = requireManager(request, response);
            if (token == null) return;

            String servletPath = request.getServletPath();
            if ("/api/v1/bookings/approve".equals(servletPath)) {
                handleApprove(request, response, token);
            } else if ("/api/v1/bookings/approve-vehicle-change".equals(servletPath)) {
                handleApproveVehicleChange(request, response, token);
            } else if ("/api/v1/bookings/approve-vehicle-type-change".equals(servletPath)) {
                handleApproveVehicleTypeChange(request, response, token);
            } else {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            }
        } catch (RuntimeException exception) {
            handleServerError(response, "Unable to process booking request.", exception);
        }
    }

    private void handleApprove(HttpServletRequest request, HttpServletResponse response, String token) throws IOException {
        Integer bookingId = parsePositiveId(request.getParameter("bookingId"));
        if (bookingId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid booking ID.");
            return;
        }
        try {
            BookingOperationResult result = bookingDao.approve(bookingId);
            if (!result.isSuccess()) {
                writeOperationError(response, result);
                return;
            }
            recordAudit(token, "BOOKING_APPROVE", bookingId, result.getMessage());
            response.getWriter().write("{\"success\":true,\"message\":\"" + escapeJson(result.getMessage()) + "\"}");
        } catch (Exception exception) {
            handleServerError(response, "Unable to approve booking.", exception);
        }
    }

    private void handleApproveVehicleChange(HttpServletRequest request, HttpServletResponse response, String token)
            throws IOException {
        Integer bookingId = parsePositiveId(request.getParameter("bookingId"));
        String licensePlate = trim(request.getParameter("newLicensePlate")).toUpperCase(Locale.ROOT);
        String reason = trim(request.getParameter("reason"));
        if (bookingId == null || reason.isEmpty() || !InputValidator.isValidLicensePlate(licensePlate)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "A valid booking ID, license plate, and approval reason are required.");
            return;
        }
        try {
            Booking before = bookingDao.findBookingDetails(bookingId);
            BookingOperationResult result = bookingDao.changeLicensePlate(bookingId, licensePlate, reason);
            if (!result.isSuccess()) {
                writeOperationError(response, result);
                return;
            }
            recordAudit(token, "BOOKING_VEHICLE_CHANGE_APPROVED", bookingId, reason);
            response.getWriter().write("{\"success\":true,\"bookingId\":" + bookingId
                    + ",\"oldLicensePlate\":\"" + escapeJson(before == null ? "" : before.getLicensePlate())
                    + "\",\"newLicensePlate\":\"" + escapeJson(licensePlate) + "\"}");
        } catch (Exception exception) {
            handleServerError(response, "Unable to approve vehicle change.", exception);
        }
    }

    private void handleApproveVehicleTypeChange(HttpServletRequest request, HttpServletResponse response,
            String token) throws IOException {
        Integer bookingId = parsePositiveId(request.getParameter("bookingId"));
        String vehicleType = trim(request.getParameter("newVehicleType"));
        String reason = trim(request.getParameter("reason"));
        if (bookingId == null || vehicleType.isEmpty() || reason.isEmpty()
                || !InputValidator.isValidLoginInput(vehicleType, 50)
                || !InputValidator.isValidLoginInput(reason, 500)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "A valid booking ID, vehicle type, and approval reason are required.");
            return;
        }
        try {
            Booking before = bookingDao.findBookingDetails(bookingId);
            BookingOperationResult result = bookingDao.changeVehicleType(bookingId, vehicleType, reason);
            if (!result.isSuccess()) {
                writeOperationError(response, result);
                return;
            }
            Booking updated = bookingDao.findBookingDetails(bookingId);
            recordAudit(token, "BOOKING_VEHICLE_TYPE_CHANGE_APPROVED", bookingId, reason);
            response.getWriter().write("{\"success\":true,\"bookingId\":" + bookingId
                    + ",\"oldVehicleType\":\"" + escapeJson(vehicleTypeName(before))
                    + "\",\"newVehicleType\":\"" + escapeJson(vehicleTypeName(updated)) + "\"}");
        } catch (Exception exception) {
            handleServerError(response, "Unable to approve vehicle type change.", exception);
        }
    }
}
