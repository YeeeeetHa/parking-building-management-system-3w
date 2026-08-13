package controller;

import dao.TicketJpaController;
import dao.TicketJpaController.TicketQrDetails;
import java.io.IOException;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import utils.JpaFactory;

/**
 * TicketQRController
 * Handles GET requests to retrieve the QR code details for a specific ticket.
 * 
 * Endpoints:
 * - GET /api/v1/ticket/qr
 */
@WebServlet(name = "TicketQRController", urlPatterns = { "/api/v1/ticket/qr" })
public class TicketQRController extends HttpServlet {
    
    private final TicketJpaController ticketDao = JpaFactory.getTicketController();

    /* ── HTTP Method Handlers ───────────────── */

    /**
     * Handles GET requests to retrieve the QR code details for a specific ticket.
     * 
     * @param request  the HTTP request containing the ticketId parameter
     * @param response the HTTP response used to write the JSON QR details
     * @throws ServletException if a servlet-specific error occurs
     * @throws IOException      if an I/O error occurs
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        // Sets response content type to JSON.
        response.setContentType("application/json;charset=UTF-8");

        // Extracts ticket ID from the request parameters.
        String ticketIdParam = request.getParameter("ticketId");
        int ticketId;
        try {
            // Parses the ticket ID string into an integer.
            ticketId = Integer.parseInt(ticketIdParam);
        } catch (Exception ex) {
            // Returns bad request status on invalid ticket ID format.
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write("{\"success\":false,\"message\":\"Invalid ticketId.\"}");
            return;
        }

        try {
            // Fetches QR code details from the database layer.
            TicketQrDetails details = ticketDao.getQrDetails(ticketId);
            
            // Validates the existence of the retrieved details.
            if (details == null) {
                // Returns not found status for nonexistent tickets.
                response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                response.getWriter().write("{\"success\":false,\"message\":\"Ticket not found.\"}");
                return;
            }

            // Constructs and sends the successful JSON response containing QR metadata.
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
        } catch (Exception ex) {
            // Escalates unexpected exceptions to the servlet container.
            throw new ServletException(ex);
        }
    }

    /* ── Internal Utilities ─────────────────── */

    /**
     * Escapes special characters in a string to be safely included in JSON.
     * 
     * @param value the string to escape
     * @return the escaped string, or an empty string if null
     */
    private String escapeJson(String value) {
        // Returns empty string for null inputs.
        if (value == null) {
            return "";
        }
        // Replaces potentially problematic characters with their escaped equivalents.
        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }
}
