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
import utils.JsonResponse;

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
        // Extracts ticket ID from the request parameters.
        String ticketIdParam = request.getParameter("ticketId");
        int ticketId;
        try {
            // Parses the ticket ID string into an integer.
            ticketId = Integer.parseInt(ticketIdParam);
        } catch (Exception ex) {
            // Returns bad request status on invalid ticket ID format.
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid ticketId.");
            return;
        }

        try {
            // Fetches QR code details from the database layer.
            TicketQrDetails details = ticketDao.getQrDetails(ticketId);

            // Validates the existence of the retrieved details.
            if (details == null) {
                // Returns not found status for nonexistent tickets.
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Ticket not found.");
                return;
            }

            // Constructs and sends the successful JSON response containing QR metadata.
            JsonResponse.ok(response,
                    "ticketId", details.getTicketId(), "bookingId", details.getBookingId(),
                    "qrText", JsonResponse.str(details.getQrText()), "ticketCode", JsonResponse.str(details.getTicketCode()),
                    "slot", JsonResponse.str(details.getSlot()), "areaCode", JsonResponse.str(details.getAreaCode()),
                    "floorName", JsonResponse.str(details.getFloorName()), "buildingName", JsonResponse.str(details.getBuildingName()),
                    "customerName", JsonResponse.str(details.getCustomerName()), "licensePlate", JsonResponse.str(details.getLicensePlate()),
                    "targetTime", JsonResponse.str(details.getTargetTime()), "departureTime", JsonResponse.str(details.getDepartureTime()),
                    "status", JsonResponse.str(details.getStatus()));
        } catch (Exception ex) {
            // Escalates unexpected exceptions to the servlet container.
            throw new ServletException(ex);
        }
    }
}
