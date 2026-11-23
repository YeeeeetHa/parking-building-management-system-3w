package controller.booking;

import dao.PricingrulesJpaController;
import dao.SystemConfigJpaController;
import java.io.IOException;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.persistence.EntityManager;
import javax.persistence.NoResultException;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import controller.BaseHttpServlet;
import dao.BlacklistJpaController;
import dao.BookingJpaController.BookingOperationResult;
import dao.ParkingslotJpaController;
import dao.PricingrulesJpaController.FeeBreakdown;
import dao.TicketJpaController.ScanResult;
import dao.TicketJpaController.TicketView;
import dto.Booking;
import dto.Parkingslot;
import dto.Ticket;
import dto.Vehicletype;
import utils.AuthUtils;
import utils.InputValidator;
import utils.JpaFactory;
import utils.JsonResponse;

/**
 * Consolidated operational booking ledger, advance booking creation, edits, approvals,
 * and check-in/check-out/relocation endpoints under {@code /api/v1/bookings}.
 *
 * <ul>
 *   <li>{@code GET    /api/v1/bookings} — booking ledger list</li>
 *   <li>{@code GET    /api/v1/bookings/available-slots} — available slots for staff advance booking</li>
 *   <li>{@code POST   /api/v1/bookings} — staff advance booking creation</li>
 *   <li>{@code GET    /api/v1/bookings/{id}/relocation-suggestions} — suggest destination slots</li>
 *   <li>{@code PUT    /api/v1/bookings/{id}} — manager edit booking details</li>
 *   <li>{@code PUT    /api/v1/bookings/{id}/schedule} — manager reschedule booking</li>
 *   <li>{@code DELETE /api/v1/bookings/{id}} — remove completed/cancelled booking</li>
 *   <li>{@code POST   /api/v1/bookings/{id}/cancel} — manager/admin cancel booking</li>
 *   <li>{@code POST   /api/v1/bookings/{id}/approve} — manager/admin approve booking</li>
 *   <li>{@code POST   /api/v1/bookings/{id}/vehicle-change} — approve license plate change</li>
 *   <li>{@code POST   /api/v1/bookings/{id}/vehicle-type-change} — approve vehicle type change</li>
 *   <li>{@code POST   /api/v1/bookings/{id}/check-in} — manual check-in</li>
 *   <li>{@code POST   /api/v1/bookings/{id}/check-out} — manual check-out</li>
 *   <li>{@code POST   /api/v1/bookings/{id}/relocate} — relocate booking to another slot</li>
 * </ul>
 */
@WebServlet(name = "BookingController", urlPatterns = { "/api/v1/bookings", "/api/v1/bookings/*" })
public class BookingController extends BookingBaseServlet {

    private static final long serialVersionUID = 1L;

    private final ParkingslotJpaController slotDao = JpaFactory.get(ParkingslotJpaController.class);
    private final BlacklistJpaController blacklistDao = JpaFactory.get(BlacklistJpaController.class);

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        try {
            String[] segs = pathSegments(request);
            if (segs.length == 0) {
                String token = requireOps(request, response);
                if (token == null) return;
                handleList(response, token);
                return;
            }
            if (segs.length == 1 && "available-slots".equals(segs[0])) {
                if (AuthUtils.requireRole(request, response, sessionDao, "admin", "manager", "staff") == null) return;
                handleGetAvailableSlots(request, response);
                return;
            }
            if (segs.length == 2 && "relocation-suggestions".equals(segs[1])) {
                if (requireManualOps(request, response) == null) return;
                handleRelocateSuggest(request, response, parsePositiveId(segs[0]));
                return;
            }
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
        } catch (RuntimeException exception) {
            handleServerError(response, "Unable to process booking request.", exception);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        request.setCharacterEncoding("UTF-8");
        try {
            String[] segs = pathSegments(request);
            if (segs.length == 0) {
                String token = AuthUtils.requireRole(request, response, sessionDao, "admin", "manager", "staff");
                if (token == null) return;
                handleStaffCreateBooking(request, response, token);
                return;
            }
            if (segs.length != 2) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
                return;
            }
            Integer bookingId = parsePositiveId(segs[0]);
            String action = segs[1];

            if ("cancel".equals(action)) {
                String token = requireManager(request, response);
                if (token == null) return;
                handleCancel(request, response, token, bookingId);
            } else if ("approve".equals(action)) {
                String token = requireManager(request, response);
                if (token == null) return;
                handleApprove(response, token, bookingId);
            } else if ("vehicle-change".equals(action)) {
                String token = requireManager(request, response);
                if (token == null) return;
                handleApproveVehicleChange(request, response, token, bookingId);
            } else if ("vehicle-type-change".equals(action)) {
                String token = requireManager(request, response);
                if (token == null) return;
                handleApproveVehicleTypeChange(request, response, token, bookingId);
            } else if ("check-in".equals(action)) {
                String token = requireManualOps(request, response);
                if (token == null) return;
                handleCheckIn(response, token, bookingId);
            } else if ("check-out".equals(action)) {
                String token = requireManualOps(request, response);
                if (token == null) return;
                handleCheckOut(request, response, token, bookingId);
            } else if ("relocate".equals(action)) {
                String token = requireManualOps(request, response);
                if (token == null) return;
                handleRelocate(request, response, token, bookingId);
            } else {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            }
        } catch (RuntimeException exception) {
            handleServerError(response, "Unable to process booking request.", exception);
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        request.setCharacterEncoding("UTF-8");
        try {
            String token = requireManager(request, response);
            if (token == null) return;
            String[] segs = pathSegments(request);
            if (segs.length == 1) {
                handleEdit(request, response, token, parsePositiveId(segs[0]));
            } else if (segs.length == 2 && "schedule".equals(segs[1])) {
                handleReschedule(request, response, token, parsePositiveId(segs[0]));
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
            String token = requireAdmin(request, response);
            if (token == null) return;
            String[] segs = pathSegments(request);
            if (segs.length == 1) {
                handleRemove(response, token, parsePositiveId(segs[0]));
            } else {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            }
        } catch (RuntimeException exception) {
            handleServerError(response, "Unable to process booking request.", exception);
        }
    }

    // ── List & Available Slots ───────────────────────────────────────────────

    private void handleList(HttpServletResponse response, String token) throws IOException {
        try {
            List<Booking> bookings = bookingDao.findBookingsForLedger();
            boolean attendant = "attendant".equalsIgnoreCase(sessionDao.getRoleByToken(token));
            List<Object> payload = attendant
                    ? JsonResponse.mapList(bookings, this::attendantBookingMap)
                    : JsonResponse.mapList(bookings, this::fullBookingMap);
            JsonResponse.send(response, payload);
        } catch (Exception exception) {
            log("Unable to load the booking ledger", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load bookings.");
        }
    }

    private void handleGetAvailableSlots(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        Integer vehicleType = parsePositiveId(request.getParameter("vehicleType"));
        Date arrivalTime = parseStaffDate(request.getParameter("arrivalTime"));
        Date departureTime = parseStaffDate(request.getParameter("departureTime"));

        if (vehicleType == null || arrivalTime == null || departureTime == null || !departureTime.after(arrivalTime)) {
            JsonResponse.errorCode(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_PARAMS",
                    "Provide valid vehicleType, arrivalTime, and departureTime.");
            return;
        }

        EntityManager em = JpaFactory.getEntityManagerFactory().createEntityManager();
        try {
            String sql = "SELECT ps.slot_id, ps.slot_code, vt.type_name, pa.area_code "
                    + "FROM parking_slot ps "
                    + "JOIN parking_area pa ON pa.area_id = ps.area_id "
                    + "LEFT JOIN floor fl ON fl.floor_id = pa.floor_id "
                    + "LEFT JOIN building bd ON bd.building_id = fl.building_id "
                    + "JOIN vehicle_type vt ON vt.vehicle_type_id = ? "
                    + "WHERE UPPER(BTRIM(ps.status)) NOT IN ('MAINTENANCE', 'DISABLED') "
                    + "AND UPPER(BTRIM(COALESCE(pa.status, 'ACTIVE'))) = 'ACTIVE' "
                    + "AND UPPER(BTRIM(COALESCE(fl.status, 'ACTIVE'))) = 'ACTIVE' "
                    + "AND UPPER(BTRIM(COALESCE(bd.status, 'ACTIVE'))) = 'ACTIVE' "
                    + "AND COALESCE(ps.vehicle_type_id, pa.vehicle_type_id) = vt.vehicle_type_id "
                    + "AND NOT EXISTS (SELECT 1 FROM booking b WHERE b.slot_id = ps.slot_id "
                    + "AND UPPER(BTRIM(b.status)) IN ('ACTIVE','CHECKED_IN','PENDING_APPROVAL','NEEDS_REVIEW','PENDING_PAYMENT') "
                    + "AND b.target_time < ? "
                    + "AND COALESCE(b.departure_time, b.target_time + INTERVAL '2 hours') > ?) "
                    + "ORDER BY pa.area_code, ps.slot_code";
            List<?> rows = em.createNativeQuery(sql)
                    .setParameter(1, vehicleType)
                    .setParameter(2, departureTime)
                    .setParameter(3, arrivalTime)
                    .getResultList();

            List<Object> slots = JsonResponse.mapList(rows, item -> {
                Object[] row = (Object[]) item;
                return JsonResponse.obj(
                        "slotId", row[0],
                        "slotCode", row[1] != null ? row[1].toString() : "",
                        "slotType", row[2] != null ? row[2].toString() : "",
                        "areaCode", row[3] != null ? row[3].toString() : "");
            });
            JsonResponse.ok(response, "slots", slots);
        } finally {
            em.close();
        }
    }

    // ── Staff Advance Booking Creation ───────────────────────────────────────

    private void handleStaffCreateBooking(HttpServletRequest request, HttpServletResponse response, String token)
            throws ServletException, IOException {
        int staffId;
        try {
            staffId = Integer.parseInt(sessionDao.getStaffIdByToken(token));
        } catch (RuntimeException exception) {
            JsonResponse.errorCode(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "UNAUTHORIZED", "Invalid staff session.");
            return;
        }

        ParamReader p = ParamReader.from(request);
        String customerName = trim(p.get("customerName"));
        String customerEmail = trim(p.get("customerEmail"));
        String licensePlate = trim(p.get("licensePlate"));
        Integer vehicleType = parsePositiveId(p.get("vehicleType"));
        Integer slotId = parsePositiveId(p.get("slotId"));
        String pmRaw = trim(p.get("paymentMethod"));
        String paymentMethod = pmRaw.isEmpty() ? "Cash" : pmRaw;
        Date arrivalTime = parseStaffDate(p.get("arrivalTime"));
        Date departureTime = parseStaffDate(p.get("departureTime"));

        String idempotencyKey = trim(request.getHeader("Idempotency-Key"));
        if (idempotencyKey.isEmpty()) {
            idempotencyKey = trim(p.get("idempotencyKey"));
        }

        if (customerName.isEmpty() || customerEmail.isEmpty() || licensePlate.isEmpty()
                || vehicleType == null || slotId == null || arrivalTime == null || departureTime == null) {
            JsonResponse.errorCode(response, HttpServletResponse.SC_BAD_REQUEST,
                    "MISSING_FIELDS", "All fields are required.");
            return;
        }
        if (!InputValidator.isValidVietnameseName(customerName)) {
            JsonResponse.errorCode(response, HttpServletResponse.SC_BAD_REQUEST,
                    "INVALID_NAME", "Customer Name contains invalid characters.");
            return;
        }
        if (!customerEmail.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            JsonResponse.errorCode(response, HttpServletResponse.SC_BAD_REQUEST,
                    "INVALID_EMAIL", "Enter a valid email address.");
            return;
        }
        if (!InputValidator.isValidLicensePlate(licensePlate, vehicleType)) {
            JsonResponse.errorCode(response, HttpServletResponse.SC_BAD_REQUEST,
                    "INVALID_PLATE", "Invalid license plate format for this vehicle type.");
            return;
        }

        boolean emailBlacklisted = blacklistDao.isEmailBlacklisted(customerEmail);
        boolean licensePlateBlacklisted = blacklistDao.isLicensePlateBlacklisted(licensePlate);
        boolean accountBlacklisted = blacklistDao.isCustomerAccountBlacklisted(null, customerEmail);
        if (emailBlacklisted || licensePlateBlacklisted || accountBlacklisted) {
            String message = accountBlacklisted && !emailBlacklisted && !licensePlateBlacklisted
                    ? "This customer account contains a blacklisted email address or license plate"
                    : emailBlacklisted && licensePlateBlacklisted
                    ? "Mail and license plate are blacklisted"
                    : emailBlacklisted ? "Mail is blacklisted" : "License plate is blacklisted";
            JsonResponse.errorCode(response, HttpServletResponse.SC_FORBIDDEN, "BLACKLISTED_CUSTOMER", message);
            return;
        }

        if (!departureTime.after(arrivalTime)) {
            JsonResponse.errorCode(response, HttpServletResponse.SC_BAD_REQUEST,
                    "INVALID_TIME", "Departure time must be after arrival time.");
            return;
        }

        EntityManager em = JpaFactory.getEntityManagerFactory().createEntityManager();
        try {
            if (!idempotencyKey.isEmpty()) {
                Booking existing = findByIdempotencyKey(em, idempotencyKey);
                if (existing != null) {
                    TicketView ticket = ticketDao.createTicketForPaidBooking(
                            existing.getBookingId(), existing.getPaymentMethod(), 0L);
                    if (ticket != null) {
                        JsonResponse.ok(response, "replayed", Boolean.TRUE, "bookingId", existing.getBookingId(),
                                "ticketId", ticket.getTicketId(), "qrText", JsonResponse.str(ticket.getQrText()),
                                "message", "Booking replayed successfully.");
                        return;
                    }
                }
            }

            Vehicletype vt = em.find(Vehicletype.class, vehicleType);
            if (vt == null) {
                JsonResponse.errorCode(response, HttpServletResponse.SC_BAD_REQUEST,
                        "INVALID_VEHICLE_TYPE", "Vehicle type not found.");
                return;
            }
            Parkingslot ps = em.find(Parkingslot.class, slotId);
            if (ps == null) {
                JsonResponse.errorCode(response, HttpServletResponse.SC_BAD_REQUEST,
                        "INVALID_SLOT", "Parking slot not found.");
                return;
            }

            Booking booking = new Booking();
            booking.setCustomerName(customerName);
            booking.setCustomerEmail(customerEmail);
            booking.setLicensePlate(licensePlate);
            booking.setVehicleTypeId(vt);
            booking.setSlotId(ps);
            booking.setTargetTime(arrivalTime);
            booking.setDepartureTime(departureTime);
            booking.setPaymentMethod(paymentMethod);
            booking.setSourceType("WALK_IN");
            booking.setCreatedByStaffId(staffId);
            booking.setIdempotencyKey(idempotencyKey.isEmpty() ? null : idempotencyKey);
            booking.setOverstayPenalty(BigDecimal.ZERO);
            booking.setCreatedAt(new Date());

            int bookingId = bookingDao.createAdvanceBooking(booking, null, null);
            if (bookingId == -6) {
                JsonResponse.errorCode(response, HttpServletResponse.SC_FORBIDDEN, "BLACKLISTED_CUSTOMER",
                        "This email address or license plate is on the blacklist and cannot be booked.");
                return;
            }
            if (bookingId == -2) {
                JsonResponse.errorCode(response, HttpServletResponse.SC_CONFLICT, "VEHICLE_TIME_CONFLICT",
                        "This vehicle already has an active booking during that time.");
                return;
            }
            if (bookingId <= 0) {
                JsonResponse.errorCode(response, HttpServletResponse.SC_CONFLICT, "SLOT_CONFLICT",
                        "That slot was just taken. Please select another slot.");
                return;
            }

            FeeBreakdown fee = JpaFactory.get(PricingrulesJpaController.class)
                    .calculateFee(vehicleType, arrivalTime, departureTime, null,
                            JpaFactory.get(SystemConfigJpaController.class));
            long amount = fee.finalAmount.longValue();

            TicketView ticket = ticketDao.createTicketForBooking(bookingId, paymentMethod, amount, false);
            if (ticket == null) {
                JsonResponse.errorCode(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "TICKET_ERROR", "Unable to issue ticket.");
                return;
            }

            em.getTransaction().begin();
            em.createNativeQuery("INSERT INTO audit_log (staff_id, action, target_type, target_id, detail, created_at) "
                    + "VALUES (?, 'STAFF_BOOKING_CREATED', 'Booking', ?, ?, LOCALTIMESTAMP(0))")
                    .setParameter(1, staffId)
                    .setParameter(2, String.valueOf(bookingId))
                    .setParameter(3, "created_by_staff_id=" + staffId + "; slot_id=" + slotId + "; license_plate=" + licensePlate)
                    .executeUpdate();
            em.getTransaction().commit();

            JsonResponse.ok(response, "bookingId", bookingId, "ticketId", ticket.getTicketId(),
                    "qrText", JsonResponse.str(ticket.getQrText()),
                    "message", "Booking created successfully by staff");
        } catch (Exception exception) {
            throw new ServletException(exception);
        } finally {
            em.close();
        }
    }

    // ── Edits, Reschedules, Cancellations & Removal ──────────────────────────

    private void handleEdit(HttpServletRequest request, HttpServletResponse response, String token,
            Integer pathBookingId) throws IOException {
        ParamReader p = ParamReader.from(request);
        Integer bookingId = pathBookingId != null ? pathBookingId : parsePositiveId(p.get("bookingId"));
        Integer vehicleTypeId = parsePositiveId(p.get("vehicleType"));
        Integer slotId = parsePositiveId(p.get("slotId"));
        String customerName = trim(p.get("customerName"));
        String customerEmail = normalizeEmail(p.get("customerEmail"));
        String licensePlate = trim(p.get("licensePlate")).toUpperCase(Locale.ROOT);
        String reason = trim(p.get("reason"));
        Date targetTime = parseDate(p.get("targetTime"));
        Date departureTime = parseDate(p.get("departureTime"));

        Booking current = bookingId == null ? null : bookingDao.findBookingDetails(bookingId);
        if (current == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Booking was not found.");
            return;
        }
        if (customerName.isEmpty()) {
            customerName = trim(current.getCustomerName());
        }
        if (customerEmail.isEmpty()) {
            customerEmail = normalizeEmail(current.getCustomerEmail());
        }
        if (vehicleTypeId == null || slotId == null || reason.isEmpty()
                || targetTime == null || departureTime == null || !departureTime.after(targetTime)
                || !InputValidator.isValidLicensePlate(licensePlate, vehicleTypeId)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid or missing booking edit parameters.");
            return;
        }
        if (!InputValidator.isValidVietnameseName(customerName)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Customer name contains invalid characters.");
            return;
        }
        if (!isValidEmail(customerEmail)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Customer email is invalid.");
            return;
        }
        try {
            BookingOperationResult result = bookingDao.updateBooking(bookingId, customerName,
                    customerEmail, licensePlate, vehicleTypeId, slotId, targetTime, departureTime, reason);
            if (!result.isSuccess()) {
                writeOperationError(response, result);
                return;
            }
            Booking updated = bookingDao.findBookingDetails(bookingId);
            recordAudit(token, "BOOKING_EDIT", bookingId, reason);
            JsonResponse.ok(response, "message", "Booking updated successfully.",
                    "booking", fullBookingMap(updated));
        } catch (Exception exception) {
            handleServerError(response, "Unable to update booking.", exception);
        }
    }

    private void handleReschedule(HttpServletRequest request, HttpServletResponse response, String token,
            Integer pathBookingId) throws IOException {
        ParamReader p = ParamReader.from(request);
        Integer bookingId = pathBookingId != null ? pathBookingId : parsePositiveId(p.get("bookingId"));
        Integer slotId = parsePositiveId(p.get("newSlotId"));
        if (bookingId == null || slotId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Booking ID, new slot, target time, departure time, and reason are required.");
            return;
        }
        String reason = trim(p.get("reason"));
        Date newTargetTime = parseDate(p.get("newTargetTime"));
        Date newDepartureTime = parseDate(p.get("newDepartureTime"));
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
            Booking neu = result.getBooking();
            recordAudit(token, "BOOKING_RESCHEDULE", bookingId,
                    "Rescheduled to booking " + (neu != null ? neu.getBookingId() : "?"));
            JsonResponse.ok(response, "oldBookingId", bookingId,
                    "newBookingId", neu != null ? neu.getBookingId() : Integer.valueOf(-1),
                    "message", JsonResponse.str(result.getMessage()));
        } catch (Exception exception) {
            handleServerError(response, "Unable to reschedule booking.", exception);
        }
    }

    private void handleCancel(HttpServletRequest request, HttpServletResponse response, String token,
            Integer pathBookingId) throws IOException {
        ParamReader p = ParamReader.from(request);
        Integer bookingId = pathBookingId != null ? pathBookingId : parsePositiveId(p.get("bookingId"));
        String reason = trim(p.get("reason"));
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
            JsonResponse.ok(response, "refundRequired", Boolean.FALSE,
                    "message", JsonResponse.str(result.getMessage()));
        } catch (Exception exception) {
            handleServerError(response, "Unable to cancel booking.", exception);
        }
    }

    private void handleRemove(HttpServletResponse response, String token, Integer bookingId) throws IOException {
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
            JsonResponse.ok(response, "message", JsonResponse.str(result.getMessage()));
        } catch (Exception exception) {
            handleServerError(response, "This booking cannot be removed safely.", exception);
        }
    }

    // ── Approvals ────────────────────────────────────────────────────────────

    private void handleApprove(HttpServletResponse response, String token, Integer bookingId) throws IOException {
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
            JsonResponse.ok(response, "message", JsonResponse.str(result.getMessage()));
        } catch (Exception exception) {
            handleServerError(response, "Unable to approve booking.", exception);
        }
    }

    private void handleApproveVehicleChange(HttpServletRequest request, HttpServletResponse response, String token,
            Integer pathBookingId) throws IOException {
        ParamReader p = ParamReader.from(request);
        Integer bookingId = pathBookingId != null ? pathBookingId : parsePositiveId(p.get("bookingId"));
        String licensePlate = trim(p.get("newLicensePlate")).toUpperCase(Locale.ROOT);
        String reason = trim(p.get("reason"));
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
            JsonResponse.ok(response, "bookingId", bookingId,
                    "oldLicensePlate", before == null ? "" : JsonResponse.str(before.getLicensePlate()),
                    "newLicensePlate", JsonResponse.str(licensePlate));
        } catch (Exception exception) {
            handleServerError(response, "Unable to approve vehicle change.", exception);
        }
    }

    private void handleApproveVehicleTypeChange(HttpServletRequest request, HttpServletResponse response, String token,
            Integer pathBookingId) throws IOException {
        ParamReader p = ParamReader.from(request);
        Integer bookingId = pathBookingId != null ? pathBookingId : parsePositiveId(p.get("bookingId"));
        String vehicleType = trim(p.get("newVehicleType"));
        String reason = trim(p.get("reason"));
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
            JsonResponse.ok(response, "bookingId", bookingId,
                    "oldVehicleType", JsonResponse.str(vehicleTypeName(before)),
                    "newVehicleType", JsonResponse.str(vehicleTypeName(updated)));
        } catch (Exception exception) {
            handleServerError(response, "Unable to approve vehicle type change.", exception);
        }
    }

    // ── Manual Operations (Check-in / Check-out / Relocate) ──────────────────

    private void handleCheckIn(HttpServletResponse response, String token, Integer bookingId) throws IOException {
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
            JsonResponse.ok(response, "message", JsonResponse.str(result.getMessage()));
        } catch (Exception exception) {
            handleServerError(response, "Unable to check in booking.", exception);
        }
    }

    private void handleCheckOut(HttpServletRequest request, HttpServletResponse response, String token,
            Integer pathBookingId) throws IOException {
        ParamReader p = ParamReader.from(request);
        Integer bookingId = pathBookingId != null ? pathBookingId : parsePositiveId(p.get("bookingId"));
        if (bookingId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid booking ID.");
            return;
        }
        String paymentDecision = trim(p.get("paymentDecision")).toLowerCase(Locale.ROOT);
        if (paymentDecision.isEmpty() && "true".equalsIgnoreCase(trim(p.get("markPaid")))) {
            paymentDecision = "paid";
        }
        if (!paymentDecision.isEmpty() && !"paid".equals(paymentDecision) && !"unpaid".equals(paymentDecision)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "paymentDecision must be paid or unpaid.");
            return;
        }
        try {
            String staffIdStr = sessionDao.getStaffIdByToken(token);
            Integer staffId = null;
            if (staffIdStr != null && !staffIdStr.trim().isEmpty()) {
                try {
                    staffId = Integer.valueOf(staffIdStr.trim());
                } catch (NumberFormatException ignored) {}
            }
            if (staffId == null || staffId.intValue() <= 0) {
                writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Authenticated staff ID is invalid.");
                return;
            }

            String decision = paymentDecision.isEmpty() ? null : paymentDecision;
            ScanResult result = ticketDao.processBookingCheckout(bookingId.intValue(), staffId.intValue(), decision);
            if (!result.isSuccess()) {
                JsonResponse.errorKey(response, result.getHttpStatus(),
                        result.getErrorCode(), result.getMessage(),
                        "bookingId", bookingId, "ticketId", Integer.valueOf(result.getTicketId()),
                        "penaltyAmount", result.getOverdueFee(), "amountDue", result.getParkingFee());
                return;
            }
            recordAudit(token, "BOOKING_CHECK_OUT", bookingId, result.getMessage());
            JsonResponse.ok(response,
                    "nextBookingExists", Boolean.valueOf(result.isNextBookingExists()),
                    "overstayMinutes", Integer.valueOf(result.getOverstayMinutes()),
                    "penaltyAmount", result.getOverdueFee(),
                    "earlyCheckout", Boolean.FALSE,
                    "debtCreated", Boolean.valueOf(result.isDebtCreated()),
                    "debtId", result.getDebtId(),
                    "dueAt", JsonResponse.str(result.getDueAt()),
                    "amount", result.getDebtAmount(),
                    "message", JsonResponse.str(result.getMessage()));
        } catch (Exception exception) {
            handleServerError(response, "Unable to check out booking.", exception);
        }
    }

    private void handleRelocate(HttpServletRequest request, HttpServletResponse response, String token,
            Integer pathBookingId) throws IOException {
        ParamReader p = ParamReader.from(request);
        Integer bookingId = pathBookingId != null ? pathBookingId : parsePositiveId(p.get("bookingId"));
        Integer slotId = parsePositiveId(p.get("newSlotId"));
        String reason = trim(p.get("reason"));
        Integer vehicleTypeId = parsePositiveId(p.get("vehicleTypeId"));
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
            } catch (NumberFormatException ignored) {}
            BookingOperationResult result = bookingDao.relocate(bookingId, slotId, reason, staffId, vehicleTypeId);
            if (!result.isSuccess()) {
                writeOperationError(response, result);
                return;
            }
            Booking booking = bookingDao.findBookingDetails(bookingId);
            String oldSlotCode = (String) result.getPreviousValue();
            recordAudit(token, "SLOT_RELOCATE", bookingId, reason);
            JsonResponse.ok(response, "oldSlotCode", JsonResponse.str(oldSlotCode),
                    "newSlotCode", slotCode(booking == null ? null : booking.getSlotId()),
                    "message", "Vehicle relocated successfully.");
        } catch (Exception exception) {
            handleServerError(response, "Unable to relocate vehicle.", exception);
        }
    }

    private void handleRelocateSuggest(HttpServletRequest request, HttpServletResponse response,
            Integer bookingId) throws IOException {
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
            Integer floorId = currentSlot.getAreaId() != null && currentSlot.getAreaId().getFloorId() != null
                    ? currentSlot.getAreaId().getFloorId().getFloorId() : null;
            Integer vehicleTypeId = requestedVehicleTypeId != null
                    ? requestedVehicleTypeId
                    : (booking.getVehicleTypeId() != null ? booking.getVehicleTypeId().getVehicleTypeId() : null);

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

            final boolean isSameFloor = !fallback;
            JsonResponse.ok(response,
                    "suggestions", JsonResponse.mapList(candidates, row -> JsonResponse.obj(
                            "slotId", row[0],
                            "slotCode", row[1] == null ? "" : row[1].toString(),
                            "areaCode", row[2] == null ? "" : row[2].toString(),
                            "floorId", row[3],
                            "sameFloor", Boolean.valueOf(isSameFloor))),
                    "message", JsonResponse.str(message));
        } catch (Exception exception) {
            handleServerError(response, "Unable to suggest a relocation destination.", exception);
        }
    }

    // ── Utilities ────────────────────────────────────────────────────────────

    private String[] pathSegments(HttpServletRequest request) {
        return new ServletHelper().segments(request);
    }

    private Booking findByIdempotencyKey(EntityManager em, String key) {
        try {
            return em.createQuery("SELECT b FROM Booking b WHERE b.idempotencyKey = :key", Booking.class)
                    .setParameter("key", key)
                    .getSingleResult();
        } catch (NoResultException e) {
            return null;
        }
    }

    private Date parseStaffDate(String value) {
        String clean = trim(value);
        if (clean.isEmpty()) return null;
        for (String fmt : new String[] { "yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd'T'HH:mm", "yyyy-MM-dd HH:mm:ss" }) {
            try {
                return new SimpleDateFormat(fmt).parse(clean);
            } catch (Exception ignored) {}
        }
        return null;
    }

    private int readTurnaroundBufferMinutes() {
        try {
            String value = JpaFactory.get(SystemConfigJpaController.class).getValue("BOOKING_TURNAROUND_BUFFER_MINUTES");
            if (value != null && !value.trim().isEmpty()) {
                return Math.max(0, Integer.parseInt(value.trim()));
            }
        } catch (Exception ignored) {}
        return 5;
    }

    private static final class ParamReader {
        private final HttpServletRequest request;
        private final JsonObject json;
        private final Map<String, String> form;

        private ParamReader(HttpServletRequest request, JsonObject json, Map<String, String> form) {
            this.request = request;
            this.json = json;
            this.form = form;
        }

        private static ParamReader from(HttpServletRequest req) throws IOException {
            ServletHelper helper = new ServletHelper();
            String raw = helper.readRaw(req);
            JsonObject json = raw.trim().startsWith("{") ? JsonResponse.parseObject(raw.trim()) : null;
            Map<String, String> form = helper.parseForm(raw);
            return new ParamReader(req, json, form);
        }

        private String get(String key) {
            if (json != null && json.has(key) && !json.get(key).isJsonNull()) {
                JsonElement el = json.get(key);
                return el.isJsonPrimitive() ? el.getAsString() : el.toString();
            }
            if (form != null && form.containsKey(key)) {
                return form.get(key);
            }
            return request.getParameter(key);
        }
    }

    private static final class ServletHelper extends BaseHttpServlet {
        @Override protected String getAllowedMethods() { return "GET, POST, PUT, DELETE, OPTIONS"; }
        private String[] segments(HttpServletRequest req) { return pathSegments(req); }
        private String readRaw(HttpServletRequest req) throws IOException { return readBody(req); }
        private Map<String, String> parseForm(String raw) { return parseFormBody(raw); }
    }
}
