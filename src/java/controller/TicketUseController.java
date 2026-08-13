package controller;

import dao.BookingJpaController;
import dao.TicketJpaController;
import dto.Booking;
import java.io.IOException;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import utils.CustomerSessionManager;
import utils.JpaFactory;

/**
 * Serves the short-lived, rotating QR token to the two customer audiences:
 *
 * <ul>
 *   <li>Guest — {@code GET /api/v1/ticket/use?code=<ticketCode>&key=<claimToken>}
 *       (the "Use booking" link from the confirmation email).</li>
 *   <li>Account — {@code GET /api/v1/customer/auth/ticket-qr?bookingId=<id>}
 *       (the "Use" button popup in My Bookings).</li>
 * </ul>
 */
@WebServlet(name = "TicketUseController", urlPatterns = {
        "/api/v1/ticket/use",
        "/api/v1/customer/auth/ticket-qr" })
public class TicketUseController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final TicketJpaController ticketDao = JpaFactory.getTicketController();
    private final BookingJpaController bookingDao = JpaFactory.getBookingController();
    private final CustomerSessionManager customerSessions = CustomerSessionManager.getInstance();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        String servletPath = request.getServletPath();
        try {
            if ("/api/v1/ticket/use".equals(servletPath)) {
                handleGuestUse(request, response);
            } else if ("/api/v1/customer/auth/ticket-qr".equals(servletPath)) {
                handleAccountUse(request, response);
            } else {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            }
        } catch (Exception exception) {
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load the ticket QR code.");
        }
    }

    private void handleGuestUse(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        String code = trim(request.getParameter("code"));
        String key = trim(request.getParameter("key"));
        if (code.isEmpty() || key.isEmpty()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Missing ticket code or link key.");
            return;
        }
        Integer ticketId = ticketDao.findTicketIdByCodeAndClaim(code, key);
        if (ticketId == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND,
                    "This booking link is invalid or has expired. Use Track Booking to re-send your booking.");
            return;
        }
        writeTicketDetails(response, ticketDao.getQrDetails(ticketId));
    }

    private void handleAccountUse(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        Integer customerId = resolveCustomerId(request);
        if (customerId == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Please log in to view your booking QR.");
            return;
        }
        Integer bookingId = parsePositiveId(request.getParameter("bookingId"));
        if (bookingId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid booking ID.");
            return;
        }
        Booking booking = bookingDao.findBookingDetails(bookingId);
        if (booking == null
                || booking.getCustomer() == null
                || !customerId.equals(booking.getCustomer().getCustomerId())) {
            writeError(response, HttpServletResponse.SC_FORBIDDEN,
                    "This booking does not belong to your account.");
            return;
        }
        writeTicketDetails(response, ticketDao.getAccountTicketQr(bookingId));
    }

    private void writeTicketDetails(HttpServletResponse response, TicketJpaController.TicketQrDetails details)
            throws IOException {
        if (details == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Ticket not found.");
            return;
        }
        response.getWriter().write("{\"success\":true,"
                + "\"ticketId\":" + details.getTicketId() + ","
                + "\"bookingId\":" + details.getBookingId() + ","
                + "\"qrText\":\"" + escapeJson(details.getQrText()) + "\","
                + "\"ticketCode\":\"" + escapeJson(details.getTicketCode()) + "\","
                + "\"expiresInSeconds\":" + details.getExpiresInSeconds() + ","
                + "\"slot\":\"" + escapeJson(details.getSlot()) + "\","
                + "\"areaCode\":\"" + escapeJson(details.getAreaCode()) + "\","
                + "\"floorName\":\"" + escapeJson(details.getFloorName()) + "\","
                + "\"buildingName\":\"" + escapeJson(details.getBuildingName()) + "\","
                + "\"customerName\":\"" + escapeJson(details.getCustomerName()) + "\","
                + "\"licensePlate\":\"" + escapeJson(details.getLicensePlate()) + "\","
                + "\"targetTime\":\"" + escapeJson(details.getTargetTime()) + "\","
                + "\"departureTime\":\"" + escapeJson(details.getDepartureTime()) + "\","
                + "\"status\":\"" + escapeJson(details.getStatus()) + "\"}");
    }

    /* ── Helpers ─────────────────────────────────────────── */

    private Integer resolveCustomerId(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        if (authorization != null && authorization.startsWith("Bearer ")) {
            Integer customerId = customerSessions.getCustomerIdByToken(authorization.substring(7).trim());
            if (customerId != null) return customerId;
        }
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if ("SP_CUST_AUTH".equals(cookie.getName())) {
                    Integer customerId = customerSessions.getCustomerIdByToken(cookie.getValue());
                    if (customerId != null) return customerId;
                }
            }
        }
        return null;
    }

    private Integer parsePositiveId(String value) {
        try {
            int parsed = Integer.parseInt(trim(value));
            return parsed > 0 ? Integer.valueOf(parsed) : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private void prepareJson(HttpServletResponse response) {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
    }

    private void writeError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.getWriter().write("{\"success\":false,\"message\":\"" + escapeJson(message) + "\"}");
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private String escapeJson(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r");
    }
}
