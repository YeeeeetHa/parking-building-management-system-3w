package controller;

import java.io.IOException;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.TicketJpaController;
import utils.JsonResponse;

/**
 * Serves the static QR token for guests via confirmation email link:
 * {@code GET /api/v1/public/tickets/use?code=<ticketCode>&key=<claimToken>}.
 */
@WebServlet(name = "TicketUseController", urlPatterns = { "/api/v1/public/tickets/use" })
public class TicketUseController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;

    private final TicketJpaController ticketDao = JpaFactoryHolder.ticketDao();

    @Override
    protected String getAllowedMethods() {
        return "GET, OPTIONS";
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        try {
            String code = utils.HelperUtils.trim(request.getParameter("code"));
            String key = utils.HelperUtils.trim(request.getParameter("key"));
            if (code == null || code.isEmpty() || key == null || key.isEmpty()) {
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Missing ticket code or link key.");
                return;
            }
            Integer ticketId = ticketDao.findTicketIdByCodeAndClaim(code, key);
            if (ticketId == null) {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND,
                        "This booking link is invalid or has expired. Use Track Booking to re-send your booking.");
                return;
            }
            writeTicketDetails(response, ticketDao.getQrDetails(ticketId));
        } catch (Exception exception) {
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load the ticket QR code.");
        }
    }

    private void writeTicketDetails(HttpServletResponse response, TicketJpaController.TicketQrDetails details)
            throws IOException {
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
    }

    private static final class JpaFactoryHolder {
        private static TicketJpaController ticketDao() {
            return utils.JpaFactory.get(TicketJpaController.class);
        }
    }
}
