package controller.booking;

import java.io.IOException;
import java.util.Date;
import java.util.List;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.BookingJpaController.BookingOperationResult;
import dao.ParkingslotJpaController;
import dao.TicketJpaController.ScanResult;
import dto.Booking;
import dto.Parkingslot;
import dto.Ticket;
import utils.JpaFactory;

/**
 * Manual session operations performed by staff and attendants:
 * <ul>
 *   <li>POST /api/v1/bookings/checkin?bookingId=</li>
 *   <li>POST /api/v1/bookings/checkout?bookingId=</li>
 *   <li>POST /api/v1/bookings/relocate?bookingId=&amp;newSlotId=&amp;reason=</li>
 *   <li>GET  /api/v1/bookings/relocate/suggest?bookingId= — auto-suggest destination</li>
 * </ul>
 */
@WebServlet(name = "BookingOpsController", urlPatterns = {
        "/api/v1/bookings/checkin",
        "/api/v1/bookings/checkout",
        "/api/v1/bookings/relocate",
        "/api/v1/bookings/relocate/suggest" })
public class BookingOpsController extends BookingBaseServlet {

    private static final long serialVersionUID = 1L;

    private final ParkingslotJpaController slotDao = JpaFactory.getParkingslotController();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        try {
            if ("/api/v1/bookings/relocate/suggest".equals(request.getServletPath())) {
                String token = requireManualOps(request, response);
                if (token == null) return;
                handleRelocateSuggest(request, response);
            } else {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            }
        } catch (RuntimeException exception) {
            handleServerError(response, "Unable to process booking request.", exception);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        try {
            String servletPath = request.getServletPath();
            boolean known = "/api/v1/bookings/checkin".equals(servletPath)
                    || "/api/v1/bookings/checkout".equals(servletPath)
                    || "/api/v1/bookings/relocate".equals(servletPath);
            if (!known) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
                return;
            }
            String token = requireManualOps(request, response);
            if (token == null) return;

            if ("/api/v1/bookings/checkin".equals(servletPath)) {
                handleCheckIn(request, response, token);
            } else if ("/api/v1/bookings/checkout".equals(servletPath)) {
                handleCheckOut(request, response, token);
            } else {
                handleRelocate(request, response, token);
            }
        } catch (RuntimeException exception) {
            handleServerError(response, "Unable to process booking request.", exception);
        }
    }

    private void handleCheckIn(HttpServletRequest request, HttpServletResponse response, String token) throws IOException {
        Integer bookingId = parsePositiveId(request.getParameter("bookingId"));
        if (bookingId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid booking ID.");
            return;
        }
        try {
            BookingOperationResult result = bookingDao.checkIn(bookingId);
            if (!result.isSuccess()) {
                writeOperationError(response, result);
                return;
            }
            recordAudit(token, "BOOKING_CHECK_IN", bookingId, result.getMessage());
            response.getWriter().write("{\"success\":true,\"message\":\"" + escapeJson(result.getMessage()) + "\"}");
        } catch (Exception exception) {
            handleServerError(response, "Unable to check in booking.", exception);
        }
    }

    private void handleCheckOut(HttpServletRequest request, HttpServletResponse response, String token) throws IOException {
        Integer bookingId = parsePositiveId(request.getParameter("bookingId"));
        if (bookingId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid booking ID.");
            return;
        }
        String paymentDecision = trim(request.getParameter("paymentDecision")).toLowerCase();
        if (paymentDecision.isEmpty()
                && "true".equalsIgnoreCase(trim(request.getParameter("markPaid")))) {
            paymentDecision = "paid";
        }
        if (!paymentDecision.isEmpty()
                && !"paid".equals(paymentDecision) && !"unpaid".equals(paymentDecision)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "paymentDecision must be paid or unpaid.");
            return;
        }
        try {
            String staffIdStr = sessionDao.getStaffIdByToken(token);
            Integer staffId = null;
            if (staffIdStr != null && !staffIdStr.trim().isEmpty()) {
                try {
                    staffId = Integer.valueOf(staffIdStr.trim());
                } catch (NumberFormatException ignored) { }
            }
            if (staffId == null || staffId.intValue() <= 0) {
                writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                        "Authenticated staff ID is invalid.");
                return;
            }

            String decision = paymentDecision.isEmpty() ? null : paymentDecision;
            ScanResult result = ticketDao.processBookingCheckout(
                    bookingId.intValue(), staffId.intValue(), decision);
            if (!result.isSuccess()) {
                response.setStatus(result.getHttpStatus());
                response.getWriter().write("{\"success\":false,\"error\":\""
                        + escapeJson(result.getErrorCode()) + "\",\"message\":\""
                        + escapeJson(result.getMessage()) + "\",\"bookingId\":"
                        + bookingId + ",\"ticketId\":" + result.getTicketId()
                        + ",\"penaltyAmount\":" + jsonNumber(result.getOverdueFee())
                        + ",\"amountDue\":" + jsonNumber(result.getParkingFee()) + "}");
                return;
            }
            recordAudit(token, "BOOKING_CHECK_OUT", bookingId, result.getMessage());
            response.getWriter().write("{\"success\":true,\"nextBookingExists\":"
                    + result.isNextBookingExists() + ",\"overstayMinutes\":"
                    + result.getOverstayMinutes() + ",\"penaltyAmount\":"
                    + jsonNumber(result.getOverdueFee()) + ",\"earlyCheckout\":false"
                    + ",\"debtCreated\":" + result.isDebtCreated()
                    + ",\"debtId\":" + nullableNumber(result.getDebtId())
                    + ",\"dueAt\":\"" + escapeJson(result.getDueAt()) + "\""
                    + ",\"amount\":" + jsonNumber(result.getDebtAmount())
                    + ",\"message\":\"" + escapeJson(result.getMessage()) + "\"}");
        } catch (Exception exception) {
            handleServerError(response, "Unable to check out booking.", exception);
        }
    }

    private String jsonNumber(Object value) {
        return value == null ? "null" : value.toString();
    }

    private String nullableNumber(Integer value) {
        return value == null ? "null" : value.toString();
    }

    private void handleRelocate(HttpServletRequest request, HttpServletResponse response, String token) throws IOException {
        Integer bookingId = parsePositiveId(request.getParameter("bookingId"));
        Integer slotId = parsePositiveId(request.getParameter("newSlotId"));
        String reason = trim(request.getParameter("reason"));
        Integer vehicleTypeId = parsePositiveId(request.getParameter("vehicleTypeId"));
        if (bookingId == null || slotId == null || reason.isEmpty()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Booking ID, destination slot, and reason are required.");
            return;
        }
        try {
            Integer staffId = null;
            try {
                String staffIdStr = sessionDao.getStaffIdByToken(token);
                if (staffIdStr != null && !staffIdStr.trim().isEmpty()) {
                    staffId = Integer.valueOf(staffIdStr.trim());
                }
            } catch (NumberFormatException ignored) { }
            BookingOperationResult result = bookingDao.relocate(bookingId, slotId, reason, staffId, vehicleTypeId);
            if (!result.isSuccess()) {
                writeOperationError(response, result);
                return;
            }
            Booking booking = bookingDao.findBookingDetails(bookingId);
            String oldSlotCode = (String) result.getPreviousValue();
            recordAudit(token, "SLOT_RELOCATE", bookingId, reason);
            response.getWriter().write("{\"success\":true,\"oldSlotCode\":\"" + escapeJson(oldSlotCode)
                    + "\",\"newSlotCode\":\"" + escapeJson(slotCode(booking == null ? null : booking.getSlotId()))
                    + "\",\"message\":\"Vehicle relocated successfully.\"}");
        } catch (Exception exception) {
            handleServerError(response, "Unable to relocate vehicle.", exception);
        }
    }

    /**
     * Suggests an empty, same-vehicle-type destination slot for a relocation,
     * preferring the vehicle's current floor and falling back to other floors.
     */
    private void handleRelocateSuggest(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Integer bookingId = parsePositiveId(request.getParameter("bookingId"));
        Integer requestedVehicleTypeId = parsePositiveId(request.getParameter("vehicleTypeId"));
        if (bookingId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid booking ID.");
            return;
        }
        try {
            Booking booking = bookingDao.findBookingDetails(bookingId);
            if (booking == null || !("occupied".equalsIgnoreCase(trim(booking.getStatus()))
                    || "active".equalsIgnoreCase(trim(booking.getStatus())))) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Only an occupied or active booking can be relocated.");
                return;
            }
            Parkingslot currentSlot = booking.getSlotId();
            if (currentSlot == null) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "The booking has no assigned slot.");
                return;
            }
            Integer floorId = currentSlot.getAreaId() != null
                    && currentSlot.getAreaId().getFloorId() != null
                    ? currentSlot.getAreaId().getFloorId().getFloorId() : null;
            Integer vehicleTypeId = requestedVehicleTypeId != null
                    ? requestedVehicleTypeId
                    : (booking.getVehicleTypeId() != null
                            ? booking.getVehicleTypeId().getVehicleTypeId() : null);

            Ticket ticket = findLatestTicket(bookingId);
            Date windowStart = ticket != null && ticket.getEntryTime() != null
                    ? ticket.getEntryTime()
                    : (booking.getTargetTime() != null ? booking.getTargetTime() : new Date());
            Date windowEnd = ticket != null && ticket.getExpectedCheckOutAt() != null
                    ? ticket.getExpectedCheckOutAt()
                    : (booking.getDepartureTime() != null ? booking.getDepartureTime()
                    : new Date(windowStart.getTime() + 2L * 60L * 60L * 1000L));

            int bufferMin = readTurnaroundBufferMinutes();
            long bufferMs = bufferMin * 60L * 1000L;
            Date paddedStart = new Date(windowStart.getTime() - bufferMs);
            Date paddedEnd = new Date(windowEnd.getTime() + bufferMs);

            List<Object[]> sameFloor = slotDao.findRelocatableSlots(
                    vehicleTypeId, currentSlot.getSlotId(), floorId, paddedStart, paddedEnd, true);
            boolean fallback = sameFloor.isEmpty();
            List<Object[]> candidates = fallback
                    ? slotDao.findRelocatableSlots(vehicleTypeId, currentSlot.getSlotId(), floorId,
                            paddedStart, paddedEnd, false)
                    : sameFloor;

            String message = fallback
                    ? "No available slot on the current floor — suggested move to another floor."
                    : "Suggested same-floor relocation destination.";

            StringBuilder json = new StringBuilder("{\"success\":true,\"suggestions\":[");
            for (int i = 0; i < candidates.size(); i++) {
                if (i > 0) json.append(',');
                Object[] row = candidates.get(i);
                json.append("{\"slotId\":").append(row[0])
                    .append(",\"slotCode\":\"").append(escapeJson(row[1] == null ? "" : row[1].toString()))
                    .append("\",\"areaCode\":\"").append(escapeJson(row[2] == null ? "" : row[2].toString()))
                    .append("\",\"floorId\":").append(row[3] == null ? "null" : row[3].toString())
                    .append(",\"sameFloor\":").append(!fallback)
                    .append('}');
            }
            json.append("],\"message\":\"").append(escapeJson(message)).append("\"}");
            response.getWriter().write(json.toString());
        } catch (Exception exception) {
            handleServerError(response, "Unable to suggest a relocation destination.", exception);
        }
    }

    private int readTurnaroundBufferMinutes() {
        try {
            String value = JpaFactory.getSystemConfigController()
                    .getValue("BOOKING_TURNAROUND_BUFFER_MINUTES");
            if (value != null && !value.trim().isEmpty()) {
                return Math.max(0, Integer.parseInt(value.trim()));
            }
        } catch (Exception ignored) {
            // fall back to the default buffer below
        }
        return 5;
    }
}
