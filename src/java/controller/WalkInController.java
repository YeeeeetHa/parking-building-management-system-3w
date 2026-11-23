package controller;

import dao.BookingJpaController;
import dao.StaffJpaController;
import dao.SystemConfigJpaController;
import dao.WalkInJpaController;
import dao.WalkInJpaController.QrCardOption;
import dao.WalkInJpaController.SlotOption;
import dao.WalkInJpaController.WalkInException;
import dao.WalkInJpaController.WalkInResult;
import dao.ParkingslotJpaController;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import utils.AuthUtils;
import utils.JpaFactory;
import utils.JsonResponse;
import utils.SessionManager;
import utils.WalkInRequestValidator;
import utils.WalkInRequestValidator.ValidationResult;

/** Staff-only API for slot discovery and atomic walk-in check-in. */
@WebServlet(name = "WalkInController", urlPatterns = {
    "/api/v1/walk-ins", "/api/v1/walk-ins/available-slots", "/api/v1/walk-ins/qr-cards",
    "/api/v1/walk-ins/available-slots/auto-pick"
})
public class WalkInController extends HttpServlet {

    private final SessionManager sessions = new SessionManager(JpaFactory.get(StaffJpaController.class));
    private final WalkInJpaController walkIns = JpaFactory.get(WalkInJpaController.class);
    private final ParkingslotJpaController slotDao = JpaFactory.get(ParkingslotJpaController.class);

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setHeader("Cache-Control", "no-store");
        JsonResponse.prepare(response);
        AuthContext auth = authenticate(request, response);
        if (auth == null) {
            return;
        }
        if (request.getServletPath().endsWith("/qr-cards")) {
            writeAvailableQrCards(response);
            return;
        }
        if (request.getServletPath().endsWith("/available-slots/auto-pick")) {
            handleAutoPick(request, response);
            return;
        }
        if (!request.getServletPath().endsWith("/available-slots")) {
            JsonResponse.errorKey(response, HttpServletResponse.SC_METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED",
                    "Use GET /available-slots or POST /walk-ins.");
            return;
        }

        Integer vehicleTypeId = parsePositiveInteger(request.getParameter("vehicleTypeId"));
        if (vehicleTypeId == null) {
            JsonResponse.errorKey(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_VEHICLE_TYPE",
                    "Select a valid vehicle type.");
            return;
        }
        try {
            List<SlotOption> slots = walkIns.findAvailableSlots(vehicleTypeId.intValue());
            JsonResponse.ok(response, "slots", JsonResponse.mapList(slots, this::slotMap));
        } catch (RuntimeException exception) {
            log("Unable to load walk-in slots", exception);
            JsonResponse.errorKey(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE, "SYSTEM_UNAVAILABLE",
                    "Parking availability is temporarily unavailable.");
        }
    }

    private void writeAvailableQrCards(HttpServletResponse response) throws IOException {
        try {
            List<QrCardOption> cards = walkIns.findAvailableQrCards();
            JsonResponse.ok(response, "cards", JsonResponse.mapList(cards,
                    c -> JsonResponse.obj("cardCode", JsonResponse.str(c.getCardCode()),
                            "qrCardText", JsonResponse.str(c.getQrCardText()))));
        } catch (RuntimeException exception) {
            log("Unable to load walk-in QR cards", exception);
            JsonResponse.errorKey(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE, "SYSTEM_UNAVAILABLE",
                    "Fixed QR cards are temporarily unavailable.");
        }
    }

    private void handleAutoPick(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Integer vehicleTypeId = parsePositiveInteger(request.getParameter("vehicleTypeId"));
        if (vehicleTypeId == null) {
            JsonResponse.errorKey(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_VEHICLE_TYPE",
                    "Select a valid vehicle type.");
            return;
        }
        try {
            int limit = 5;
            try {
                String configured = JpaFactory.get(SystemConfigJpaController.class).getValue("AUTO_PICK_SLOT_COUNT");
                if (configured != null && !configured.trim().isEmpty()) {
                    limit = Math.max(1, Integer.parseInt(configured.trim()));
                }
            } catch (RuntimeException ignored) { /* default 5 */ }
            Date arrival = new Date();
            Date departure = new Date(arrival.getTime() + 2L * 60L * 60L * 1000L);
            List<Object[]> rows = slotDao.findAutoPickSlots(vehicleTypeId, arrival, departure, null, limit);
            List<Map<String, Object>> slots = new ArrayList<>(rows.size());
            for (Object[] row : rows) {
                slots.add(slotMap(new SlotOption(
                        toInt(row[0]), str(row[1]), str(row[7]), str(row[3]), str(row[12]),
                        toInt(row[2]), str(row[11]), toInt(row[4]), str(row[5]), str(row[10]),
                        toInt(row[8]), str(row[9]), str(row[6]))));
            }
            JsonResponse.ok(response, "slots", slots);
        } catch (RuntimeException exception) {
            log("Unable to auto-select walk-in slot", exception);
            JsonResponse.errorKey(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE, "SYSTEM_UNAVAILABLE",
                    "Parking availability is temporarily unavailable.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setHeader("Cache-Control", "no-store");
        JsonResponse.prepare(response);
        request.setCharacterEncoding("UTF-8");
        AuthContext auth = authenticate(request, response);
        if (auth == null) {
            return;
        }
        if (request.getServletPath().endsWith("/available-slots")
                || request.getServletPath().endsWith("/available-slots/auto-pick")
                || request.getServletPath().endsWith("/qr-cards")) {
            JsonResponse.errorKey(response, HttpServletResponse.SC_METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED",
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
            JsonResponse.errorKey(response, HttpServletResponse.SC_BAD_REQUEST,
                    validation.getCode(), validation.getMessage());
            return;
        }

        try {
            WalkInResult result = walkIns.createAndCheckIn(customerName, email, licensePlate,
                    vehicleTypeId.intValue(), slotId.intValue(), auth.staffId, idempotencyKey, qrCardText);

            // Asynchronously send confirmation email if customer email is provided
            if (email != null && !email.trim().isEmpty() && result.getBookingId() > 0 && result.getTicketId() > 0) {
                sendConfirmationEmailAsync(result.getBookingId(), result.getTicketId(), result.getSlotCode(), result.getQrText());
            }

            JsonResponse.status(response,
                    result.isReplayed() ? HttpServletResponse.SC_OK : HttpServletResponse.SC_CREATED, true,
                    "replayed", result.isReplayed(), "bookingId", result.getBookingId(),
                    "ticketId", result.getTicketId(), "qrText", JsonResponse.str(result.getQrText()),
                    "qrCardCode", JsonResponse.str(result.getQrCardCode()),
                    "qrCardText", JsonResponse.str(result.getQrCardText()),
                    "slotCode", JsonResponse.str(result.getSlotCode()),
                    "licensePlate", JsonResponse.str(result.getLicensePlate()),
                    "vehicleType", JsonResponse.str(result.getVehicleType()),
                    "customerName", JsonResponse.str(result.getCustomerName()),
                    "customerEmail", JsonResponse.str(result.getCustomerEmail()),
                    "entryTime", JsonResponse.str(result.getEntryTime()), "status", "CHECKED_IN");
        } catch (WalkInException exception) {
            JsonResponse.errorKey(response, exception.getHttpStatus(), exception.getCode(), exception.getMessage());
        } catch (RuntimeException exception) {
            log("Walk-in creation failed", exception);
            JsonResponse.errorKey(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE, "SYSTEM_UNAVAILABLE",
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
                "admin", "manager", "staff", "attendant");
        if (token == null) {
            return null;
        }
        try {
            return new AuthContext(Integer.parseInt(sessions.getStaffIdByToken(token)));
        } catch (RuntimeException exception) {
            JsonResponse.errorKey(response, HttpServletResponse.SC_UNAUTHORIZED, "UNAUTHORIZED",
                    "The staff session is invalid.");
            return null;
        }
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

    private Map<String, Object> slotMap(SlotOption slot) {
        return JsonResponse.obj("slotId", slot.getSlotId(), "slotCode", JsonResponse.str(slot.getSlotCode()),
                "slotType", JsonResponse.str(slot.getSlotType()), "status", JsonResponse.str(slot.getStatus()),
                "areaId", slot.getAreaId() > 0 ? String.valueOf(slot.getAreaId()) : "",
                "areaCode", JsonResponse.str(slot.getAreaCode()), "mapLayout", JsonResponse.str(slot.getMapLayout()),
                "floorId", slot.getFloorId() > 0 ? String.valueOf(slot.getFloorId()) : "",
                "floorName", JsonResponse.str(slot.getFloorName()), "floorCode", JsonResponse.str(slot.getFloorCode()),
                "buildingId", slot.getBuildingId() > 0 ? String.valueOf(slot.getBuildingId()) : "",
                "buildingCode", JsonResponse.str(slot.getBuildingCode()),
                "buildingName", JsonResponse.str(slot.getBuildingName()));
    }

    private void sendConfirmationEmailAsync(final int bookingId, final int ticketId, final String slotCode, final String qrText) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    dto.Booking booking = JpaFactory.get(BookingJpaController.class).findBookingDetails(bookingId);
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
