package controller;

import dao.StaffJpaController;
import java.io.IOException;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.TicketJpaController;
import dao.TicketJpaController.TicketQrDetails;
import utils.AuthUtils;
import utils.JpaFactory;
import utils.JsonResponse;
import utils.SessionManager;

/**
 * TicketQRController — retrieves QR code details for a specific ticket.
 *
 * <p>Endpoints:
 * <ul>
 *   <li>{@code GET /api/v1/tickets/{id}/qr} — staff-authenticated (admin, manager, staff, attendant)</li>
 *   <li>{@code GET /api/v1/public/tickets/{id}/qr} — public guest post-booking QR screen</li>
 * </ul></p>
 */
@WebServlet(name = "TicketQRController", urlPatterns = { "/api/v1/tickets/*", "/api/v1/public/tickets/*" })
public class TicketQRController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;

    private final TicketJpaController ticketDao = JpaFactory.get(TicketJpaController.class);
    private final SessionManager sessionManager = new SessionManager(JpaFactory.get(StaffJpaController.class));

    @Override
    protected String getAllowedMethods() {
        return "GET, OPTIONS";
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        String servletPath = request.getServletPath();
        if ("/api/v1/tickets".equals(servletPath)) {
            if (AuthUtils.requireRole(request, response, sessionManager, "admin", "manager", "staff", "attendant") == null) {
                return;
            }
        } else if (!"/api/v1/public/tickets".equals(servletPath)) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            return;
        }

        String[] segs = pathSegments(request);
        if (segs.length != 2 || !"qr".equals(segs[1])) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            return;
        }

        Integer ticketId = parsePositiveInt(segs[0]);
        if (ticketId == null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid ticketId.");
            return;
        }

        try {
            TicketQrDetails details = ticketDao.getQrDetails(ticketId.intValue());
            if (details == null) {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Ticket not found.");
                return;
            }

            JsonResponse.ok(response,
                    "ticketId", details.getTicketId(), "bookingId", details.getBookingId(),
                    "qrText", JsonResponse.str(details.getQrText()), "ticketCode", JsonResponse.str(details.getTicketCode()),
                    "slot", JsonResponse.str(details.getSlot()), "areaCode", JsonResponse.str(details.getAreaCode()),
                    "floorName", JsonResponse.str(details.getFloorName()), "buildingName", JsonResponse.str(details.getBuildingName()),
                    "customerName", JsonResponse.str(details.getCustomerName()), "licensePlate", JsonResponse.str(details.getLicensePlate()),
                    "targetTime", JsonResponse.str(details.getTargetTime()), "departureTime", JsonResponse.str(details.getDepartureTime()),
                    "status", JsonResponse.str(details.getStatus()));
        } catch (Exception ex) {
            throw new ServletException(ex);
        }
    }
}
