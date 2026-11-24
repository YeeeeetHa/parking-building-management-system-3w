package dao;

import constants.SQLCommands;
import dto.Booking;
import dto.Ticket;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import lombok.Getter;
import lombok.Setter;
import utils.JpaFactory;
import utils.ParkingExceptionPolicy;
import utils.QRUtils;

/**
 * Controller class for managing {@link Ticket} entities via JPA.
 */
public class TicketJpaController extends BaseJpaDao<Ticket, Integer> {

    private static final Object TICKET_LOCK = new Object();

    public TicketJpaController(EntityManagerFactory emf) {
        super(emf, Ticket.class);
    }

    public List<Object[]> getActiveVehicleTrackingList() {
        return nativeRows(SQLCommands.VEHICLE_TRACKING_ACTIVE_LIST);
    }

    @Getter
    public static class TicketQrDetails {
        private int ticketId;
        private int bookingId;
        private String qrText;
        private String status;
        private String slot;
        private String customerName;
        private String licensePlate;
        private String targetTime;
        private String departureTime;
        private String ticketCode;
        private String areaCode;
        private String floorName;
        private String buildingName;
    }

    public TicketQrDetails getQrDetails(int ticketId) {
        Object[] rs = nativeSingleRow(
                "SELECT t.ticket_id, b.booking_id, t.status, COALESCE(c.name, 'Guest Customer'), v.license_plate, "
                + "b.target_time, b.departure_time, s.slot_code, t.ticket_code, t.qr_code, "
                + "a.area_code, COALESCE(f.name, f.floor_code, ''), COALESCE(bld.name, '') "
                + "FROM ticket t "
                + "JOIN booking b ON t.booking_id = b.booking_id "
                + "JOIN customer c ON c.customer_id = b.customer_id "
                + "JOIN vehicle v ON v.vehicle_id = COALESCE(t.vehicle_id, b.vehicle_id) "
                + "JOIN parking_slot s ON b.slot_id = s.slot_id "
                + "JOIN parking_area a ON s.area_id = a.area_id "
                + "LEFT JOIN floor f ON a.floor_id = f.floor_id "
                + "LEFT JOIN building bld ON f.building_id = bld.building_id "
                + "WHERE t.ticket_id = ?",
                ticketId);
        if (rs == null) {
            return null;
        }
        TicketQrDetails details = new TicketQrDetails();
        details.ticketId = toInt(rs[0]);
        details.bookingId = toInt(rs[1]);
        details.status = toStr(rs[2]);
        details.customerName = toStr(rs[3]);
        details.licensePlate = toStr(rs[4]);
        details.targetTime = toNullableStr(rs[5]);
        details.departureTime = toNullableStr(rs[6]);
        details.slot = toStr(rs[7]);
        details.ticketCode = toStr(rs[8]);
        details.areaCode = toStr(rs[10]);
        details.floorName = toStr(rs[11]);
        details.buildingName = toStr(rs[12]);
        String derivedToken = QRUtils.deriveToken(details.ticketCode);
        details.qrText = derivedToken.isEmpty() ? toStr(rs[9]) : QRUtils.buildQrText(ticketId, derivedToken);
        return details;
    }

    public Integer findTicketIdByCodeAndClaim(String ticketCode, String claimToken) {
        if (ticketCode == null || claimToken == null) {
            return null;
        }
        return toNullableInt(nativeScalar(
                "SELECT t.ticket_id FROM ticket t WHERE t.ticket_code = ? AND t.guest_claim_token = ? LIMIT 1",
                ticketCode.trim().toUpperCase(), claimToken.trim()));
    }

    public TicketQrDetails getAccountTicketQr(int bookingId) {
        Integer ticketId = toNullableInt(nativeScalar(
                "SELECT t.ticket_id FROM ticket t WHERE t.booking_id = ? ORDER BY t.ticket_id DESC LIMIT 1",
                bookingId));
        return ticketId == null ? null : getQrDetails(ticketId.intValue());
    }

    public ScanResult processQrScan(int ticketId, String token, int staffId,
            String observedSlot, String observedVehicleType, String scanDecision) {
        return processQrScanInternal(ticketId, token, staffId, observedSlot, observedVehicleType, scanDecision, false);
    }

    public ScanResult processBookingCheckout(int bookingId, int staffId, String scanDecision) {
        Integer ticketId = queryFirst(
                "SELECT t.ticketId FROM Ticket t WHERE t.booking.bookingId = ?1 ORDER BY t.ticketId DESC",
                Integer.class, Integer.valueOf(bookingId));
        if (ticketId == null) {
            ScanResult result = ScanResult.error(404, "TICKET_NOT_FOUND", "No ticket exists for this booking", 0);
            result.bookingId = bookingId;
            return result;
        }
        return processQrScanInternal(ticketId.intValue(), null, staffId, null, null, scanDecision, true);
    }

    private ScanResult processQrScanInternal(int ticketId, String token, int staffId,
            String observedSlot, String observedVehicleType,
            String scanDecision, boolean trustedStaffCheckout) {
        ScanResult result = inTx(em -> {
            Object[] row = nativeSingleRow(em,
                    "SELECT t.ticket_id, b.booking_id, t.qr_code, t.ticket_code, t.entry_time, t.check_out_time AS exit_time, "
                    + "t.status AS ticket_status, b.slot_id, b.status AS booking_status, "
                    + "v.vehicle_type_id, b.target_time, b.departure_time, "
                    + "v.license_plate, COALESCE(c.name, 'Guest Customer') AS customer_name, "
                    + "s.slot_code, COALESCE(svt.type_name, 'Standard') AS slot_type, s.status AS slot_status, "
                    + "vt.type_name AS booked_vehicle_type, LOCALTIMESTAMP(0) AS database_now, "
                    + "b.customer_id "
                    + "FROM ticket t "
                    + "JOIN booking b ON t.booking_id = b.booking_id "
                    + "JOIN customer c ON c.customer_id = b.customer_id "
                    + "JOIN vehicle v ON v.vehicle_id = COALESCE(t.vehicle_id, b.vehicle_id) "
                    + "JOIN parking_slot s ON b.slot_id = s.slot_id "
                    + "JOIN parking_area pa ON pa.area_id = s.area_id "
                    + "JOIN vehicle_type vt ON v.vehicle_type_id = vt.vehicle_type_id "
                    + "LEFT JOIN vehicle_type svt ON svt.vehicle_type_id = COALESCE(s.vehicle_type_id, pa.vehicle_type_id) "
                    + "WHERE t.ticket_id = ? FOR UPDATE OF t",
                    ticketId);
            if (row == null) {
                em.getTransaction().rollback();
                return ScanResult.error(404, "TICKET_NOT_FOUND", "Ticket does not exist", ticketId);
            }

            int bookingId = toInt(row[1]);
            int slotId = toInt(row[7]);
            String ticketCode = toStr(row[3]);
            String ticketStatus = toStr(row[6]);
            String bookingStatus = toStr(row[8]);
            String slotStatus = toStr(row[16]);
            String slotCode = toStr(row[14]);
            String slotType = toStr(row[15]);
            String expectedPlate = toStr(row[12]);
            String bookedVehicleType = toStr(row[17]);
            String customerName = toStr(row[13]);
            Timestamp entryTimestamp = (Timestamp) row[4];
            Timestamp exitTimestamp = (Timestamp) row[5];
            boolean hasEntry = entryTimestamp != null;
            boolean hasExit = exitTimestamp != null;
            Timestamp targetTimestamp = (Timestamp) row[10];
            Timestamp departureTimestamp = (Timestamp) row[11];
            Timestamp databaseNow = (Timestamp) row[18];
            Integer customerId = toNullableInt(row[19]);

            boolean firstScan = "ACTIVE".equalsIgnoreCase(ticketStatus);
            int graceMinutes = 30;
            int earlyCheckInMinutes = 30;
            ParkingExceptionPolicy.ArrivalDecision arrival = null;
            if (firstScan) {
                graceMinutes = configInt("GRACE_PERIOD_MINUTES", 30, 0);
                earlyCheckInMinutes = configInt("EARLY_CHECK_IN_MINUTES", 30, 0);
                arrival = ParkingExceptionPolicy.evaluateArrival(
                        databaseNow != null ? databaseNow.toLocalDateTime() : LocalDateTime.now(),
                        targetTimestamp != null ? targetTimestamp.toLocalDateTime() : null,
                        earlyCheckInMinutes, graceMinutes);
                if (arrival == ParkingExceptionPolicy.ArrivalDecision.TOO_EARLY) {
                    em.getTransaction().rollback();
                    return ScanResult.error(409, "EARLY_ARRIVAL",
                            "Check-in opens " + earlyCheckInMinutes + " minutes before the booked arrival time.", ticketId);
                }
            }

            if (!trustedStaffCheckout && (token == null || !QRUtils.deriveToken(ticketCode).equals(token))) {
                em.getTransaction().rollback();
                return ScanResult.error(403, "TOKEN_MISMATCH", "Invalid QR token", ticketId);
            }
            String normalizedDecision = scanDecision != null ? scanDecision.trim().toLowerCase() : "";
            boolean decisionConfirmed = "confirm".equals(normalizedDecision)
                    || "proceed".equals(normalizedDecision)
                    || "paid".equals(normalizedDecision);
            if ("refuse".equals(normalizedDecision) || "refused".equals(normalizedDecision)) {
                em.getTransaction().rollback();
                logFaceMismatchRefused(ticketId, staffId);
                return ScanResult.error(400, "CHECKOUT_REFUSED", "ATTENTION: Checkout refused due to face mismatch.", ticketId);
            }
            if (isExpired(bookingStatus)) {
                em.getTransaction().rollback();
                return ScanResult.error(409, "BOOKING_EXPIRED",
                        "Booking has expired; please create a new booking for an available slot", ticketId);
            }
            if (isCancelled(bookingStatus) || isCancelled(ticketStatus)) {
                em.getTransaction().rollback();
                return ScanResult.error(409, isCancelled(bookingStatus) ? "BOOKING_CANCELLED" : "TICKET_CANCELLED",
                        isCancelled(bookingStatus) ? "Booking is cancelled" : "Ticket is cancelled", ticketId);
            }
            if (isFinished(bookingStatus) || hasExit || "CHECKED_OUT".equalsIgnoreCase(ticketStatus)) {
                em.getTransaction().rollback();
                return ScanResult.error(409, "ALREADY_CHECKED_OUT", "Booking/ticket has been checked out", ticketId);
            }
            if (trustedStaffCheckout && firstScan) {
                em.getTransaction().rollback();
                return ScanResult.error(409, "INVALID_TICKET_STATE", "Ticket has not been checked in", ticketId);
            }

            if (firstScan) {
                return handleFirstScanCheckIn(em, ticketId, bookingId, slotId, slotCode, slotStatus, slotType,
                        expectedPlate, bookedVehicleType, targetTimestamp, departureTimestamp, databaseNow,
                        arrival, graceMinutes, staffId, observedSlot, observedVehicleType);
            }
            return handleCheckout(em, ticketId, bookingId, slotId, slotCode, ticketStatus, bookingStatus,
                    expectedPlate, bookedVehicleType, customerName, customerId,
                    entryTimestamp, targetTimestamp, departureTimestamp, hasEntry,
                    decisionConfirmed, trustedStaffCheckout, staffId);
        });
        if (result != null && result.isSuccess()) {
            evictTicketAndBookingCaches(ticketId, result.bookingId);
        }
        return result;
    }

    private ScanResult handleFirstScanCheckIn(EntityManager em, int ticketId, int bookingId, int slotId,
            String slotCode, String slotStatus, String slotType, String expectedPlate, String bookedVehicleType,
            Timestamp targetTimestamp, Timestamp departureTimestamp, Timestamp databaseNow,
            ParkingExceptionPolicy.ArrivalDecision arrival, int graceMinutes, int staffId,
            String observedSlot, String observedVehicleType) {
        if (toLong(nativeScalar(em,
                "SELECT COUNT(*) FROM blacklist_entry be WHERE UPPER(BTRIM(be.status)) = 'ACTIVE' AND ("
                + "(be.subject_plate IS NOT NULL AND UPPER(REPLACE(REPLACE(REPLACE(BTRIM(be.subject_plate),'-',''),' ',''),'.','')) = "
                + "  UPPER(REPLACE(REPLACE(REPLACE(BTRIM(CAST(? AS varchar)),'-',''),' ',''),'.',''))) OR "
                + "EXISTS (SELECT 1 FROM vehicle v WHERE v.vehicle_id = be.vehicle_id AND "
                + "  UPPER(REPLACE(REPLACE(REPLACE(BTRIM(v.license_plate),'-',''),' ',''),'.','')) = "
                + "  UPPER(REPLACE(REPLACE(REPLACE(BTRIM(CAST(? AS varchar)),'-',''),' ',''),'.',''))))",
                expectedPlate, expectedPlate)) > 0L) {
            em.getTransaction().rollback();
            return ScanResult.error(403, "BLACKLISTED_VEHICLE",
                    "Vehicle plate " + expectedPlate + " is blacklisted; entry denied", ticketId);
        }

        if (arrival == ParkingExceptionPolicy.ArrivalDecision.NO_SHOW) {
            boolean bookingWindowEnded = departureTimestamp != null && databaseNow != null && databaseNow.after(departureTimestamp);
            nativeUpdate(em, "UPDATE booking SET status = 'NO_SHOW', cancellation_reason = ? "
                    + "WHERE booking_id = ? AND UPPER(BTRIM(status)) = 'ACTIVE'",
                    bookingWindowEnded ? "Booking window ended" : "No-show: " + graceMinutes + "min holding period", bookingId);
            nativeUpdate(em, "UPDATE ticket SET status = 'CANCELLED' WHERE ticket_id = ? AND UPPER(BTRIM(status)) = 'ACTIVE'", ticketId);
            ScanResult err = ScanResult.error(409, bookingWindowEnded ? "BOOKING_WINDOW_ENDED" : "LATE_NO_SHOW",
                    bookingWindowEnded ? "Booking has ended" : "Booking expired after " + graceMinutes + "min", ticketId);
            err.bookingId = bookingId;
            return err;
        }
        if (!"ACTIVE".equalsIgnoreCase(toStr(nativeScalar(em, "SELECT status FROM booking WHERE booking_id = ?", bookingId)))) {
            em.getTransaction().rollback();
            return ScanResult.error(409, "BOOKING_NOT_ACTIVE", "Booking is not active", ticketId);
        }
        String actualVehicleType = observedVehicleType != null ? observedVehicleType.trim() : "";
        if (!ParkingExceptionPolicy.slotFitsVehicle(slotType,
                actualVehicleType.isEmpty() ? bookedVehicleType : actualVehicleType)) {
            em.getTransaction().rollback();
            return ScanResult.error(409, "WRONG_VEHICLE_SIZE", "Vehicle type incompatible with slot", ticketId);
        }

        String checkInMessage = "Check-in successful";
        if (!isAvailableForCheckIn(slotStatus)) {
            Object[] alt = findAlternativeSlot(em, bookingId, targetTimestamp, departureTimestamp);
            if (alt == null) {
                em.getTransaction().rollback();
                return ScanResult.error(409, "LATE_EXIT_SLOT_OVERLAP", "Previous vehicle hasn't left; no alternative slot", ticketId);
            }
            slotId = toInt(alt[0]);
            nativeUpdate(em, "UPDATE booking SET slot_id = ? WHERE booking_id = ?", slotId, bookingId);
            checkInMessage = "Check-in successful; slot " + slotCode + " replaced by " + toStr(alt[1]);
            slotCode = toStr(alt[1]);
        }

        String actualSlot = observedSlot != null ? observedSlot.trim() : "";
        boolean slotMismatch = !actualSlot.isEmpty() && !actualSlot.equalsIgnoreCase(slotCode);
        if (slotMismatch) {
            checkInMessage = "WARNING: Vehicle directed to " + actualSlot + " but booking is assigned "
                    + slotCode + ". Recorded in tracking log.";
        }
        if (nativeUpdate(em,
                "UPDATE parking_slot SET status = 'OCCUPIED' WHERE slot_id = ? AND UPPER(BTRIM(status)) = 'EMPTY'",
                slotId) == 0) {
            em.getTransaction().rollback();
            return ScanResult.error(409, "SLOT_UNAVAILABLE", "Slot unavailable for check-in", ticketId);
        }
        if (nativeUpdate(em,
                "UPDATE ticket SET entry_time = LOCALTIMESTAMP(0), status = 'CHECKED_IN', check_in_by_staff_id = ? "
                + "WHERE ticket_id = ? AND UPPER(BTRIM(status)) = 'ACTIVE'",
                staffId, ticketId) == 0) {
            em.getTransaction().rollback();
            return ScanResult.error(409, "INVALID_TICKET_STATE", "Ticket cannot be checked in", ticketId);
        }
        if (nativeUpdate(em,
                "UPDATE booking SET status = 'CHECKED_IN' WHERE booking_id = ? AND UPPER(BTRIM(status)) = 'ACTIVE'",
                bookingId) == 0) {
            em.getTransaction().rollback();
            return ScanResult.error(409, "BOOKING_NOT_ACTIVE", "Booking is not active", ticketId);
        }
        if (slotMismatch) {
            insertParkingLog(em, ticketId, staffId, "SLOT_MISMATCH", "Directed to: " + actualSlot + " | Booked: " + slotCode);
        }
        insertParkingLog(em, ticketId, staffId, "CHECK_IN", null);
        ScanResult result = loadScanResult(em, ticketId, "CHECK_IN", checkInMessage);
        if (result == null) {
            result = ScanResult.success("CHECK_IN", checkInMessage, ticketId, slotCode);
            result.bookingId = bookingId;
        }
        if (slotMismatch) {
            result.slotMismatch = true;
            result.actualSlot = actualSlot;
        }
        return result;
    }

    private ScanResult handleCheckout(EntityManager em, int ticketId, int bookingId, int slotId,
            String slotCode, String ticketStatus, String bookingStatus,
            String expectedPlate, String bookedVehicleType, String customerName, Integer customerId,
            Timestamp entryTimestamp, Timestamp targetTimestamp,
            Timestamp departureTimestamp, boolean hasEntry,
            boolean decisionConfirmed, boolean trustedStaffCheckout, int staffId) {
        if (!hasEntry && !"CHECKED_IN".equalsIgnoreCase(ticketStatus)) {
            em.getTransaction().rollback();
            return ScanResult.error(409, "INVALID_TICKET_STATE", "Ticket has not been checked in", ticketId);
        }
        if (!("CHECKED_IN".equalsIgnoreCase(bookingStatus) || "occupied".equalsIgnoreCase(bookingStatus))) {
            em.getTransaction().rollback();
            return ScanResult.error(409, "BOOKING_NOT_OCCUPIED", "Booking is not occupied", ticketId);
        }

        Timestamp checkoutAt = new Timestamp(System.currentTimeMillis());
        boolean nextBookingExists = hasNextBooking(em, bookingId, slotId, targetTimestamp);

        if (!trustedStaffCheckout && !decisionConfirmed) {
            em.getTransaction().rollback();
            return buildFaceVerifyRequiredResult(ticketId, bookingId, slotCode, targetTimestamp,
                    entryTimestamp, checkoutAt, customerName, expectedPlate, bookedVehicleType,
                    ticketStatus, customerId);
        }

        if (nativeUpdate(em,
                "UPDATE ticket SET check_out_time = ?, status = 'CHECKED_OUT', check_out_by_staff_id = ? "
                + "WHERE ticket_id = ? AND check_out_time IS NULL",
                checkoutAt, staffId, ticketId) == 0) {
            em.getTransaction().rollback();
            return ScanResult.error(409, "ALREADY_CHECKED_OUT", "Ticket has been checked out", ticketId);
        }

        int overstayMinutes = departureTimestamp != null && checkoutAt.after(departureTimestamp)
                ? (int) Math.max(0L, (checkoutAt.getTime() - departureTimestamp.getTime()) / 60000L) : 0;
        nativeUpdate(em, "UPDATE parking_slot SET status = 'EMPTY' WHERE slot_id = ?", slotId);
        nativeUpdate(em, "UPDATE booking SET status = 'COMPLETED' WHERE booking_id = ?", bookingId);

        insertParkingLog(em, ticketId, staffId, "CHECK_OUT", null);
        ScanResult result = loadScanResult(em, ticketId, "CHECK_OUT", "Check-out successful");
        if (result == null) {
            result = ScanResult.success("CHECK_OUT", "Check-out successful", ticketId, slotCode);
            result.bookingId = bookingId;
        }
        result.accountCustomer = customerId != null;
        result.overstayMinutes = overstayMinutes;
        result.nextBookingExists = nextBookingExists;
        return result;
    }

    private void logFaceMismatchRefused(int ticketId, int staffId) {
        try {
            inTxVoid(em -> insertParkingLog(em, ticketId, staffId, "FACE_MISMATCH_REFUSED",
                    "Attendant refused checkout: Driver face does not match check-in photo."));
        } catch (Exception ignored) {
        }
    }

    private ScanResult loadScanResult(EntityManager em, int ticketId, String action, String message) {
        Object[] row = nativeSingleRow(em,
                "SELECT t.ticket_id, b.booking_id, t.entry_time, t.check_out_time AS exit_time, t.status, "
                + "COALESCE(c.name, 'Guest Customer'), v.license_plate, b.target_time, vt.type_name, s.slot_code "
                + "FROM ticket t "
                + "JOIN booking b ON t.booking_id = b.booking_id "
                + "JOIN customer c ON c.customer_id = b.customer_id "
                + "JOIN vehicle v ON v.vehicle_id = COALESCE(t.vehicle_id, b.vehicle_id) "
                + "JOIN parking_slot s ON b.slot_id = s.slot_id "
                + "JOIN vehicle_type vt ON v.vehicle_type_id = vt.vehicle_type_id "
                + "WHERE t.ticket_id = ?",
                ticketId);
        if (row == null) {
            return null;
        }
        ScanResult result = ScanResult.success(action, message, toInt(row[0]), toStr(row[9]));
        result.bookingId = toInt(row[1]);
        result.customerName = toStr(row[5]);
        result.licensePlate = toStr(row[6]);
        result.vehicleType = toStr(row[8]);
        result.targetTime = toStr(row[7]);
        result.entryTime = toStr(row[2]);
        result.exitTime = toStr(row[3]);
        result.status = toStr(row[4]);
        return result;
    }

    private ScanResult buildFaceVerifyRequiredResult(int ticketId, int bookingId, String slotCode,
            Timestamp targetTimestamp, Timestamp entryTimestamp, Timestamp checkoutAt,
            String customerName, String licensePlate, String vehicleType, String ticketStatus,
            Integer customerId) {
        ScanResult result = ScanResult.error(409, "FACE_VERIFY_REQUIRED",
                "Verify the customer face before opening the barrier, then Continue checkout or Refuse Mismatch.",
                ticketId);
        result.action = "FACE_VERIFY_REQUIRED";
        result.bookingId = bookingId;
        result.slot = slotCode;
        result.customerName = customerName;
        result.licensePlate = licensePlate;
        result.vehicleType = vehicleType;
        result.targetTime = targetTimestamp != null ? targetTimestamp.toString() : "";
        result.entryTime = entryTimestamp != null ? entryTimestamp.toString() : "";
        result.exitTime = checkoutAt != null ? checkoutAt.toString() : "";
        result.status = ticketStatus;
        result.accountCustomer = customerId != null;
        return result;
    }

    private boolean hasNextBooking(EntityManager em, int bookingId, int slotId, Timestamp targetTimestamp) {
        if (targetTimestamp == null) {
            return false;
        }
        return nativeScalar(em,
                "SELECT 1 FROM booking WHERE booking_id <> ? AND slot_id = ? "
                + "AND UPPER(BTRIM(status)) = 'ACTIVE' "
                + "AND target_time >= LOCALTIMESTAMP(0) AND target_time <= LOCALTIMESTAMP(0) + INTERVAL '30 minutes' LIMIT 1",
                bookingId, slotId) != null;
    }

    private static void insertParkingLog(EntityManager em, int ticketId, int staffId, String event, String note) {
        if (note == null) {
            nativeUpdate(em, "INSERT INTO parking_log (ticket_id, staff_id, action, action_time) VALUES (?, ?, ?, LOCALTIMESTAMP(0))",
                    ticketId, staffId, event);
        } else {
            nativeUpdate(em, "INSERT INTO parking_log (ticket_id, staff_id, action, action_time, note) VALUES (?, ?, ?, LOCALTIMESTAMP(0), ?)",
                    ticketId, staffId, event, note);
        }
    }

    private void evictTicketAndBookingCaches(int ticketId, int bookingId) {
        try {
            emf.getCache().evict(Ticket.class, ticketId);
            if (bookingId > 0) {
                emf.getCache().evict(Booking.class, bookingId);
            }
        } catch (RuntimeException ignored) {
        }
    }

    private Object[] findAlternativeSlot(EntityManager em, int bookingId,
            Timestamp targetTimestamp, Timestamp departureTimestamp) {
        Timestamp endBound = departureTimestamp != null ? departureTimestamp : targetTimestamp;
        return nativeSingleRow(em,
                "SELECT s.slot_id, s.slot_code FROM parking_slot s "
                + "JOIN parking_area pa ON pa.area_id = s.area_id "
                + "LEFT JOIN floor f ON f.floor_id = pa.floor_id "
                + "LEFT JOIN building bd ON bd.building_id = f.building_id "
                + "WHERE UPPER(BTRIM(s.status)) = 'EMPTY' "
                + "AND UPPER(BTRIM(COALESCE(pa.status, 'ACTIVE'))) = 'ACTIVE' "
                + "AND UPPER(BTRIM(COALESCE(f.status, 'ACTIVE'))) = 'ACTIVE' "
                + "AND UPPER(BTRIM(COALESCE(bd.status, 'ACTIVE'))) = 'ACTIVE' "
                + "AND NOT EXISTS (SELECT 1 FROM booking b WHERE b.slot_id = s.slot_id "
                + "AND b.booking_id <> ? AND UPPER(BTRIM(b.status)) IN ('ACTIVE','CHECKED_IN','PENDING_APPROVAL','NEEDS_REVIEW') "
                + "AND ((b.target_time <= ? AND COALESCE(b.departure_time, b.target_time + INTERVAL '2 hours') >= ?) "
                + "  OR (b.target_time <= ? AND COALESCE(b.departure_time, b.target_time + INTERVAL '2 hours') >= ?))) "
                + "ORDER BY pa.area_code, s.slot_code LIMIT 1",
                bookingId, endBound, targetTimestamp, targetTimestamp, endBound);
    }

    private static int configInt(String key, int fallback, int min) {
        try {
            String val = JpaFactory.get(SystemConfigJpaController.class).getValue(key);
            if (val != null && !val.trim().isEmpty()) {
                return Math.max(min, Integer.parseInt(val.trim()));
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    private static boolean isExpired(String status) {
        return status != null && ("NO_SHOW".equalsIgnoreCase(status.trim()) || "EXPIRED".equalsIgnoreCase(status.trim()));
    }

    private static boolean isCancelled(String status) {
        return status != null && ("CANCELLED".equalsIgnoreCase(status.trim()) || "CANCELED".equalsIgnoreCase(status.trim()));
    }

    private static boolean isFinished(String status) {
        return status != null && "COMPLETED".equalsIgnoreCase(status.trim());
    }

    private static boolean isAvailableForCheckIn(String status) {
        return "EMPTY".equalsIgnoreCase(status) || "RESERVED".equalsIgnoreCase(status);
    }

    @Getter
    public static final class ScanResult {
        private int httpStatus;
        private boolean success;
        private String action;
        private String message;
        private int ticketId;
        private int bookingId;
        private String slot;
        private String customerName;
        private String licensePlate;
        private String vehicleType;
        private String targetTime;
        private String entryTime;
        private String exitTime;
        private String status;
        private String errorCode;
        private int overstayMinutes;
        private boolean nextBookingExists;
        private boolean accountCustomer;
        private boolean slotMismatch;
        private String actualSlot;

        private ScanResult() {
        }

        static ScanResult success(String action, String message, int ticketId, String slot) {
            ScanResult r = new ScanResult();
            r.httpStatus = 200;
            r.success = true;
            r.action = action;
            r.message = message;
            r.ticketId = ticketId;
            r.slot = slot;
            return r;
        }

        static ScanResult error(int httpStatus, String errorCode, String message, int ticketId) {
            ScanResult r = new ScanResult();
            r.httpStatus = httpStatus;
            r.success = false;
            r.errorCode = errorCode;
            r.message = message;
            r.ticketId = ticketId;
            return r;
        }
    }

    public TicketView createTicketForBooking(int bookingId) {
        synchronized (TICKET_LOCK) {
            return inTx(em -> {
                TicketView existing = findByBookingIdInTx(em, bookingId);
                if (existing != null) {
                    if (toStr(existing.getTicketCode()).isEmpty() || toStr(existing.getClaimToken()).isEmpty()) {
                        String code = QRUtils.generateTicketCode();
                        String claim = QRUtils.generateToken();
                        nativeUpdate(em, "UPDATE ticket SET ticket_code = ?, guest_claim_token = ? WHERE ticket_id = ?",
                                code, claim, existing.ticketId);
                        existing.setTicketCode(code);
                        existing.setClaimToken(claim);
                    }
                    return existing;
                }

                Object[] bookingRow = nativeSingleRow(em, SQLCommands.PAYMENT_BOOKING_TICKET_SOURCE_NATIVE, bookingId);
                if (bookingRow == null) {
                    em.getTransaction().rollback();
                    return null;
                }

                String ticketCode = QRUtils.generateTicketCode();
                String claimToken = QRUtils.generateToken();
                String token = QRUtils.deriveToken(ticketCode);
                int vehicleId = toInt(bookingRow[3]);
                int ticketId = toInt(nativeScalar(em, SQLCommands.PAYMENT_INSERT_TICKET_NATIVE,
                        bookingId, vehicleId, token, "BOOKING_ID=" + bookingId));

                String qrText = QRUtils.buildQrText(ticketId, token);
                nativeUpdate(em, "UPDATE ticket SET qr_code = ?, ticket_code = ?, guest_claim_token = ? WHERE ticket_id = ?",
                        qrText, ticketCode, claimToken, ticketId);

                TicketView view = new TicketView(ticketId, bookingId, qrText, "ACTIVE", toStr(bookingRow[1]));
                view.setTicketCode(ticketCode);
                view.setClaimToken(claimToken);
                return view;
            });
        }
    }

    private TicketView findByBookingIdInTx(EntityManager em, int bookingId) {
        Object[] row = nativeSingleRow(em, SQLCommands.PAYMENT_TICKET_BY_BOOKING_NATIVE, bookingId);
        return row == null ? null : toTicketView(row);
    }

    private static TicketView toTicketView(Object[] row) {
        return new TicketView(toInt(row[0]), toInt(row[1]), toStr(row[2]), toStr(row[3]), toStr(row[4]));
    }

    @Getter
    public static final class TicketView {
        private final int ticketId;
        private final int bookingId;
        private final String qrText;
        private final String status;
        private final String slotCode;
        @Setter private String ticketCode;
        @Setter private String claimToken;

        public TicketView(int ticketId, int bookingId, String qrText, String status, String slotCode) {
            this.ticketId = ticketId;
            this.bookingId = bookingId;
            this.qrText = qrText;
            this.status = status;
            this.slotCode = slotCode;
        }
    }
}
