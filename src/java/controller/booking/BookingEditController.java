package controller.booking;

import java.io.IOException;
import java.util.Date;
import java.util.Locale;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.BookingJpaController.BookingOperationResult;
import dto.Booking;
import utils.InputValidator;

/**
 * Manager-only booking edits:
 * <ul>
 *   <li>PUT    /api/v1/bookings/edit?bookingId=</li>
 *   <li>PUT    /api/v1/bookings/reschedule?bookingId=</li>
 *   <li>DELETE /api/v1/bookings/cancel?bookingId=</li>
 *   <li>DELETE /api/v1/bookings/remove?bookingId=</li>
 * </ul>
 */
@WebServlet(name = "BookingEditController", urlPatterns = {
        "/api/v1/bookings/edit",
        "/api/v1/bookings/reschedule",
        "/api/v1/bookings/cancel",
        "/api/v1/bookings/remove" })
public class BookingEditController extends BookingBaseServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        try {
            String token = requireManager(request, response);
            if (token == null) return;
            String servletPath = request.getServletPath();
            if ("/api/v1/bookings/edit".equals(servletPath)) {
                handleEdit(request, response, token);
            } else if ("/api/v1/bookings/reschedule".equals(servletPath)) {
                handleReschedule(request, response, token);
            } else {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            }
        } catch (RuntimeException exception) {
            handleServerError(response, "Unable to process booking request.", exception);
        }
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        try {
            String servletPath = request.getServletPath();
            if ("/api/v1/bookings/cancel".equals(servletPath)) {
                String token = requireManager(request, response);
                if (token == null) return;
                handleCancel(request, response, token);
            } else if ("/api/v1/bookings/remove".equals(servletPath)) {
                String token = requireAdmin(request, response);
                if (token == null) return;
                handleRemove(request, response, token);
            } else {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            }
        } catch (RuntimeException exception) {
            handleServerError(response, "Unable to process booking request.", exception);
        }
    }

    private void handleReschedule(HttpServletRequest request, HttpServletResponse response, String token) throws IOException {
        Integer bookingId = parsePositiveId(request.getParameter("bookingId"));
        Integer slotId = parsePositiveId(request.getParameter("newSlotId"));
        if (bookingId == null || slotId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Booking ID, new slot, target time, departure time, and reason are required.");
            return;
        }
        String reason = trim(request.getParameter("reason"));
        Date newTargetTime = parseDate(request.getParameter("newTargetTime"));
        Date newDepartureTime = parseDate(request.getParameter("newDepartureTime"));
        if (newTargetTime == null || newDepartureTime == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Valid target time and departure time (yyyy-MM-dd'T'HH:mm:ss) are required.");
            return;
        }
        if (!newDepartureTime.after(newTargetTime)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Departure time must be after target time.");
            return;
        }
        try {
            BookingOperationResult result = bookingDao.rescheduleBooking(
                    bookingId, slotId, newTargetTime, newDepartureTime, reason);
            if (!result.isSuccess()) {
                writeOperationError(response, result);
                return;
            }
            Booking neu = (Booking) result.getBooking();
            recordAudit(token, "BOOKING_RESCHEDULE", bookingId,
                    "Rescheduled to booking " + (neu != null ? neu.getBookingId() : "?"));
            response.getWriter().write("{\"success\":true,"
                    + "\"oldBookingId\":" + bookingId + ","
                    + "\"newBookingId\":" + (neu != null ? neu.getBookingId() : -1) + ","
                    + "\"message\":\"" + escapeJson(result.getMessage()) + "\"}");
        } catch (Exception exception) {
            handleServerError(response, "Unable to reschedule booking.", exception);
        }
    }

    private void handleCancel(HttpServletRequest request, HttpServletResponse response, String token) throws IOException {
        Integer bookingId = parsePositiveId(request.getParameter("bookingId"));
        String reason = trim(request.getParameter("reason"));
        if (bookingId == null || reason.isEmpty()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Booking ID and cancellation reason are required.");
            return;
        }
        try {
            BookingOperationResult result = bookingDao.cancel(bookingId, reason);
            if (!result.isSuccess()) {
                writeOperationError(response, result);
                return;
            }
            recordAudit(token, "BOOKING_CANCEL", bookingId, reason);
            response.getWriter().write("{\"success\":true,\"refundRequired\":false,\"message\":\""
                    + escapeJson(result.getMessage()) + "\"}");
        } catch (Exception exception) {
            handleServerError(response, "Unable to cancel booking.", exception);
        }
    }

    private void handleRemove(HttpServletRequest request, HttpServletResponse response, String token) throws IOException {
        Integer bookingId = parsePositiveId(request.getParameter("bookingId"));
        if (bookingId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid booking ID.");
            return;
        }
        try {
            BookingOperationResult result = bookingDao.removeCompletedBooking(bookingId);
            if (!result.isSuccess()) {
                writeOperationError(response, result);
                return;
            }
            recordAudit(token, "BOOKING_REMOVE", bookingId, result.getMessage());
            response.getWriter().write("{\"success\":true,\"message\":\"" + escapeJson(result.getMessage()) + "\"}");
        } catch (Exception exception) {
            handleServerError(response, "This booking cannot be removed safely.", exception);
        }
    }

    private void handleEdit(HttpServletRequest request, HttpServletResponse response, String token) throws IOException {
        Integer bookingId = parsePositiveId(request.getParameter("bookingId"));
        Integer vehicleTypeId = parsePositiveId(request.getParameter("vehicleType"));
        Integer slotId = parsePositiveId(request.getParameter("slotId"));
        String customerName = trim(request.getParameter("customerName"));
        String customerPhone = trim(request.getParameter("customerPhone"));
        String customerEmail = normalizeEmail(request.getParameter("customerEmail"));
        String licensePlate = trim(request.getParameter("licensePlate")).toUpperCase(Locale.ROOT);
        String reason = trim(request.getParameter("reason"));
        Date targetTime = parseDate(request.getParameter("targetTime"));
        Date departureTime = parseDate(request.getParameter("departureTime"));
        Booking current = bookingId == null ? null : bookingDao.findBookingDetails(bookingId);
        if (current == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Booking was not found.");
            return;
        }
        if (customerName.isEmpty()) {
            customerName = trim(current.getCustomerName());
        }
        if (customerPhone.isEmpty()) {
            customerPhone = trim(current.getCustomerPhone());
        }
        if (customerEmail.isEmpty()) {
            customerEmail = normalizeEmail(current.getCustomerEmail());
        }
        if (bookingId == null || vehicleTypeId == null || slotId == null || reason.isEmpty()
                || targetTime == null || departureTime == null || !departureTime.after(targetTime)
                || !InputValidator.isValidLicensePlate(licensePlate, vehicleTypeId)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid or missing booking edit parameters.");
            return;
        }
        if (!InputValidator.isValidVietnameseName(customerName)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Customer name contains invalid characters.");
            return;
        }
        if (!customerPhone.matches("^[0-9]{10}$")) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Customer phone must be exactly 10 digits.");
            return;
        }
        if (!isValidEmail(customerEmail)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Customer email is invalid.");
            return;
        }
        try {
            BookingOperationResult result = bookingDao.updateBooking(bookingId, customerName, customerPhone,
                    customerEmail, licensePlate, vehicleTypeId, slotId, targetTime, departureTime, reason);
            if (!result.isSuccess()) {
                writeOperationError(response, result);
                return;
            }
            Booking updated = bookingDao.findBookingDetails(bookingId);
            recordAudit(token, "BOOKING_EDIT", bookingId, reason);
            StringBuilder json = new StringBuilder("{\"success\":true,\"message\":\"Booking updated successfully.\",\"booking\":");
            appendFullBookingJson(json, updated);
            json.append('}');
            response.getWriter().write(json.toString());
        } catch (Exception exception) {
            handleServerError(response, "Unable to update booking.", exception);
        }
    }
}
