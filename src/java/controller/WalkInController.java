package controller;

import dao.WalkInJpaController;
import dao.WalkInJpaController.QrCardOption;
import dao.WalkInJpaController.SlotOption;
import dao.WalkInJpaController.WalkInException;
import dao.WalkInJpaController.WalkInResult;
import dao.ParkingslotJpaController;
import java.io.IOException;
import java.util.Date;
import java.util.List;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import utils.AuthUtils;
import utils.JpaFactory;
import utils.SessionManager;
import utils.WalkInRequestValidator;
import utils.WalkInRequestValidator.ValidationResult;

/** Staff-only API for slot discovery and atomic walk-in check-in. */
@WebServlet(name = "WalkInController", urlPatterns = {
    "/api/v1/walk-ins", "/api/v1/walk-ins/slots", "/api/v1/walk-ins/qr-cards",
    "/api/v1/walk-ins/slots/auto-pick"
})
public class WalkInController extends HttpServlet {

    private final SessionManager sessions = new SessionManager(JpaFactory.getStaffController());
    private final WalkInJpaController walkIns = JpaFactory.getWalkInController();
    private final ParkingslotJpaController slotDao = JpaFactory.getParkingslotController();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        AuthContext auth = authenticate(request, response);
        if (auth == null) {
            return;
        }
        if (request.getServletPath().endsWith("/qr-cards")) {
            writeAvailableQrCards(response);
            return;
        }
        if (request.getServletPath().endsWith("/slots/auto-pick")) {
            handleAutoPick(request, response);
            return;
        }
        if (!request.getServletPath().endsWith("/slots")) {
            writeError(response, HttpServletResponse.SC_METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED",
                    "Use GET /slots or POST /walk-ins.");
            return;
        }

        Integer vehicleTypeId = parsePositiveInteger(request.getParameter("vehicleTypeId"));
        if (vehicleTypeId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_VEHICLE_TYPE",
                    "Select a valid vehicle type.");
            return;
        }
        try {
            List<SlotOption> slots = walkIns.findAvailableSlots(vehicleTypeId.intValue());
            StringBuilder json = new StringBuilder("{\"success\":true,\"slots\":[");
            for (int i = 0; i < slots.size(); i++) {
                if (i > 0) json.append(',');
                json.append(slotJson(slots.get(i)));
            }
            response.getWriter().write(json.append("]}").toString());
        } catch (RuntimeException exception) {
            log("Unable to load walk-in slots", exception);
            writeError(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE, "SYSTEM_UNAVAILABLE",
                    "Parking availability is temporarily unavailable.");
        }
    }

    private void writeAvailableQrCards(HttpServletResponse response) throws IOException {
        try {
            List<QrCardOption> cards = walkIns.findAvailableQrCards();
            StringBuilder json = new StringBuilder("{\"success\":true,\"cards\":[");
            for (int i = 0; i < cards.size(); i++) {
                if (i > 0) json.append(',');
                QrCardOption card = cards.get(i);
                json.append("{\"cardCode\":\"").append(escapeJson(card.getCardCode()))
                        .append("\",\"qrCardText\":\"").append(escapeJson(card.getQrCardText())).append("\"}");
            }
            response.getWriter().write(json.append("]}").toString());
        } catch (RuntimeException exception) {
            log("Unable to load walk-in QR cards", exception);
            writeError(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE, "SYSTEM_UNAVAILABLE",
                    "Fixed QR cards are temporarily unavailable.");
        }
    }

    private void handleAutoPick(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Integer vehicleTypeId = parsePositiveInteger(request.getParameter("vehicleTypeId"));
        if (vehicleTypeId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_VEHICLE_TYPE",
                    "Select a valid vehicle type.");
            return;
        }
        try {
            int limit = 5;
            try {
                String configured = JpaFactory.getSystemConfigController().getValue("AUTO_PICK_SLOT_COUNT");
                if (configured != null && !configured.trim().isEmpty()) {
                    limit = Math.max(1, Integer.parseInt(configured.trim()));
                }
            } catch (RuntimeException ignored) { /* default 5 */ }
            Date arrival = new Date();
            Date departure = new Date(arrival.getTime() + 2L * 60L * 60L * 1000L);
            List<Object[]> rows = slotDao.findAutoPickSlots(vehicleTypeId, arrival, departure, null, limit);
            StringBuilder json = new StringBuilder("{\"success\":true,\"slots\":[");
            for (int i = 0; i < rows.size(); i++) {
                if (i > 0) json.append(',');
                Object[] row = rows.get(i);
                // Row: [slotId, slotCode, areaId, areaCode, floorId, floorName,
                //       buildingName, slotType, buildingId, buildingCode,
                //       floorCode, mapLayout, status]
                json.append(slotJson(new SlotOption(
                        toInt(row[0]), str(row[1]), str(row[7]), str(row[3]), str(row[12]),
                        toInt(row[2]), str(row[11]), toInt(row[4]), str(row[5]), str(row[10]),
                        toInt(row[8]), str(row[9]), str(row[6]))));
            }
            response.getWriter().write(json.append("]}").toString());
        } catch (RuntimeException exception) {
            log("Unable to auto-select walk-in slot", exception);
            writeError(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE, "SYSTEM_UNAVAILABLE",
                    "Parking availability is temporarily unavailable.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        request.setCharacterEncoding("UTF-8");
        AuthContext auth = authenticate(request, response);
        if (auth == null) {
            return;
        }
        if (request.getServletPath().endsWith("/slots") || request.getServletPath().endsWith("/qr-cards")) {
            writeError(response, HttpServletResponse.SC_METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED",
                    "Slot discovery only supports GET.");
            return;
        }

        String customerName = trim(request.getParameter("customerName"));
        String email = trim(request.getParameter("email"));
        String licensePlate = trim(request.getParameter("licensePlate"));
        Integer vehicleTypeId = parsePositiveInteger(request.getParameter("vehicleTypeId"));
        Integer slotId = parsePositiveInteger(request.getParameter("slotId"));
        String qrCardText = trim(request.getParameter("qrCardText"));
        String idempotencyKey = trim(request.getHeader("Idempotency-Key"));

        ValidationResult validation = WalkInRequestValidator.validate(customerName, email, licensePlate,
                vehicleTypeId, slotId, idempotencyKey);
        if (!validation.isValid()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, validation.getCode(), validation.getMessage());
            return;
        }

        try {
            WalkInResult result = walkIns.createAndCheckIn(customerName, email, licensePlate,
                    vehicleTypeId.intValue(), slotId.intValue(), auth.staffId, idempotencyKey, qrCardText);

            // Asynchronously send confirmation email if customer email is provided
            if (email != null && !email.trim().isEmpty() && result.getBookingId() > 0 && result.getTicketId() > 0) {
                sendConfirmationEmailAsync(result.getBookingId(), result.getTicketId(), result.getSlotCode(), result.getQrText());
            }

            response.setStatus(result.isReplayed() ? HttpServletResponse.SC_OK : HttpServletResponse.SC_CREATED);
            response.getWriter().write(resultJson(result));
        } catch (WalkInException exception) {
            writeError(response, exception.getHttpStatus(), exception.getCode(), exception.getMessage());
        } catch (RuntimeException exception) {
            log("Walk-in creation failed", exception);
            writeError(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE, "SYSTEM_UNAVAILABLE",
                    "The walk-in could not be completed. No partial check-in was saved; retry with the same request.");
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization, Idempotency-Key");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    private AuthContext authenticate(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = AuthUtils.requireRole(request, response, sessions,
                "manager", "staff", "parking_staff", "attendant");
        if (token == null) {
            return null;
        }
        try {
            return new AuthContext(Integer.parseInt(sessions.getStaffIdByToken(token)));
        } catch (RuntimeException exception) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "UNAUTHORIZED",
                    "The staff session is invalid.");
            return null;
        }
    }

    private String resultJson(WalkInResult result) {
        return "{\"success\":true,\"replayed\":" + result.isReplayed()
                + ",\"bookingId\":" + result.getBookingId()
                + ",\"ticketId\":" + result.getTicketId()
                + ",\"qrText\":\"" + escapeJson(result.getQrText())
                + "\",\"qrCardCode\":\"" + escapeJson(result.getQrCardCode())
                + "\",\"qrCardText\":\"" + escapeJson(result.getQrCardText())
                + "\",\"slotCode\":\"" + escapeJson(result.getSlotCode())
                + "\",\"licensePlate\":\"" + escapeJson(result.getLicensePlate())
                + "\",\"vehicleType\":\"" + escapeJson(result.getVehicleType())
                + "\",\"customerName\":\"" + escapeJson(result.getCustomerName())
                + "\",\"customerEmail\":\"" + escapeJson(result.getCustomerEmail())
                + "\",\"entryTime\":\"" + escapeJson(result.getEntryTime())
                + "\",\"status\":\"CHECKED_IN\"}";
    }

    private void prepareJson(HttpServletResponse response) {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Access-Control-Allow-Origin", "*");
    }

    private void writeError(HttpServletResponse response, int status, String code, String message)
            throws IOException {
        response.setStatus(status);
        response.getWriter().write("{\"success\":false,\"error\":\"" + escapeJson(code)
                + "\",\"message\":\"" + escapeJson(message) + "\"}");
    }

    private Integer parsePositiveInteger(String value) {
        try {
            int parsed = Integer.parseInt(value == null ? "" : value.trim());
            return parsed > 0 ? Integer.valueOf(parsed) : null;
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }

    private String str(Object value) {
        return value == null ? "" : value.toString();
    }

    private int toInt(Object value) {
        if (value == null) {
            return 0;
        }
        try {
            return Integer.parseInt(value.toString().trim());
        } catch (RuntimeException exception) {
            return 0;
        }
    }

    private String slotJson(SlotOption slot) {
        return "{\"slotId\":" + slot.getSlotId()
                + ",\"slotCode\":\"" + escapeJson(slot.getSlotCode())
                + "\",\"slotType\":\"" + escapeJson(slot.getSlotType())
                + "\",\"status\":\"" + escapeJson(slot.getStatus())
                + "\",\"areaId\":\"" + (slot.getAreaId() > 0 ? String.valueOf(slot.getAreaId()) : "")
                + "\",\"areaCode\":\"" + escapeJson(slot.getAreaCode())
                + "\",\"mapLayout\":\"" + escapeJson(slot.getMapLayout())
                + "\",\"floorId\":\"" + (slot.getFloorId() > 0 ? String.valueOf(slot.getFloorId()) : "")
                + "\",\"floorName\":\"" + escapeJson(slot.getFloorName())
                + "\",\"floorCode\":\"" + escapeJson(slot.getFloorCode())
                + "\",\"buildingId\":\"" + (slot.getBuildingId() > 0 ? String.valueOf(slot.getBuildingId()) : "")
                + "\",\"buildingCode\":\"" + escapeJson(slot.getBuildingCode())
                + "\",\"buildingName\":\"" + escapeJson(slot.getBuildingName())
                + "\"}";
    }

    private String escapeJson(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\r", "\\r").replace("\n", "\\n");
    }

    private void sendConfirmationEmailAsync(final int bookingId, final int ticketId, final String slotCode, final String qrText) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    dto.Booking booking = JpaFactory.getBookingController().findBookingDetails(bookingId);
                    if (booking != null) {
                        javax.persistence.EntityManager em = JpaFactory.getEntityManagerFactory().createEntityManager();
                        String ticketCode = "";
                        String claimToken = "";
                        try {
                            Object[] row = (Object[]) em.createNativeQuery(
                                    "SELECT ticket_code, guest_claim_token FROM dbo.Ticket WHERE ticket_id = ?")
                                    .setParameter(1, ticketId)
                                    .getSingleResult();
                            ticketCode = row[0] != null ? row[0].toString() : "";
                            claimToken = row[1] != null ? row[1].toString() : "";
                        } finally {
                            em.close();
                        }

                        dao.TicketJpaController.TicketView ticket = new dao.TicketJpaController.TicketView(
                                ticketId, bookingId, qrText, "ACTIVE", slotCode);
                        ticket.setTicketCode(ticketCode);
                        ticket.setClaimToken(claimToken);

                        utils.GmailNotifier.sendBookingConfirmation(booking, ticket, 0L);
                    }
                } catch (Exception exception) {
                    log("Failed to send walk-in confirmation email", exception);
                }
            }
        }).start();
    }

    private static final class AuthContext {
        private final int staffId;

        private AuthContext(int staffId) {
            this.staffId = staffId;
        }
    }
}
