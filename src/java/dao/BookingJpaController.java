package dao;

import constants.SQLCommands;
import dto.Booking;
import dto.OperationalException;
import dto.Parkingslot;
import dto.Payment;
import dto.Ticket;
import dto.Vehicletype;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import lombok.Getter;
import utils.JpaFactory;
import utils.ParkingExceptionPolicy;
import utils.RevenueSource;

/**
 * Controller class for managing {@link Booking} entities via JPA.
 */
public class BookingJpaController extends BaseJpaDao<Booking, Integer> {

    private static final String LIVE_STATUSES =
            "('ACTIVE','CHECKED_IN','PENDING_APPROVAL','NEEDS_REVIEW','PENDING_PAYMENT')";
    private static final String NORM_PLATE =
            "UPPER(REPLACE(REPLACE(REPLACE(BTRIM(%s),'-',''),' ',''),'.',''))";

    public BookingJpaController(EntityManagerFactory emf) {
        super(emf, Booking.class);
    }

    public int expireAbandonedPayments(int timeoutMinutes) {
        Date cutoff = new Date(System.currentTimeMillis() - Math.max(1, timeoutMinutes) * 60_000L);
        return inTx(em -> {
            int expired = nativeUpdate(em,
                    "UPDATE booking b SET status = 'CANCELLED', cancellation_reason = 'VNPay payment abandoned' "
                    + "WHERE UPPER(BTRIM(b.status)) IN ('ACTIVE', 'PENDING_PAYMENT') "
                    + "AND b.created_at < ? "
                    + "AND EXISTS (SELECT 1 FROM payment p WHERE (p.booking_id = b.booking_id "
                    + "  OR p.ticket_id IN (SELECT t.ticket_id FROM ticket t WHERE t.booking_id = b.booking_id)) "
                    + "  AND p.vnpay_txn_ref IS NOT NULL AND UPPER(BTRIM(p.status)) = 'PENDING') "
                    + "AND NOT EXISTS (SELECT 1 FROM ticket t WHERE t.booking_id = b.booking_id AND t.entry_time IS NOT NULL)",
                    cutoff);
            if (expired > 0) {
                nativeUpdate(em,
                        "UPDATE payment p SET status = 'CANCELLED', note = 'VNPay payment abandoned' "
                        + "WHERE UPPER(BTRIM(p.status)) = 'PENDING' AND p.vnpay_txn_ref IS NOT NULL "
                        + "AND p.booking_id IN (SELECT b.booking_id FROM booking b "
                        + "  WHERE UPPER(BTRIM(b.status)) = 'CANCELLED' AND b.cancellation_reason = 'VNPay payment abandoned')");
            }
            return expired;
        });
    }

    public int syncImminentSlotReservations(int windowMinutes) {
        // In the normalized PostgreSQL schema, parking_slot.status stores physical states
        // ('EMPTY', 'OCCUPIED', 'MAINTENANCE', 'DISABLED') while active/imminent reservations
        // are computed dynamically from booking and slot_hold windows.
        return 0;
    }

    public int createAdvanceBooking(Booking booking, Integer holdId, String holdToken) {
        return inTx(em -> {
            String sourceType = normalizeSourceType(booking.getSourceType());
            booking.setSourceType(sourceType);
            boolean isStaffCreated = "STAFF".equals(sourceType) || "WALK_IN".equals(sourceType);
            Integer accountCustomerId = booking.getCustomer() == null ? null : booking.getCustomer().getCustomerId();
            String email = booking.getCustomerEmail();
            String cleanEmail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
            String plate = booking.getLicensePlate() == null ? "" : booking.getLicensePlate().trim();

            long blacklistMatches = toLong(nativeScalar(em,
                    "SELECT COUNT(*) FROM blacklist_entry be WHERE UPPER(BTRIM(be.status)) = 'ACTIVE' AND ("
                    + "(NULLIF(LOWER(BTRIM(CAST(? AS varchar))), '') IS NOT NULL "
                    + "  AND LOWER(BTRIM(COALESCE(be.subject_email, ''))) = LOWER(BTRIM(CAST(? AS varchar)))) OR "
                    + "(NULLIF(BTRIM(CAST(? AS varchar)), '') IS NOT NULL "
                    + "  AND " + String.format(NORM_PLATE, "COALESCE(be.subject_plate, '')")
                    + "  = " + String.format(NORM_PLATE, "CAST(? AS varchar)") + ") OR "
                    + "(CAST(? AS integer) IS NOT NULL AND be.customer_id = CAST(? AS integer)) OR "
                    + "EXISTS (SELECT 1 FROM customer c WHERE ("
                    + "  (CAST(? AS integer) IS NOT NULL AND c.customer_id = CAST(? AS integer)) OR "
                    + "  (NULLIF(LOWER(BTRIM(CAST(? AS varchar))), '') IS NOT NULL AND LOWER(BTRIM(c.email)) = LOWER(BTRIM(CAST(? AS varchar))))"
                    + ") AND ("
                    + "  be.customer_id = c.customer_id OR "
                    + "  (be.subject_email IS NOT NULL AND LOWER(BTRIM(be.subject_email)) = LOWER(NULLIF(BTRIM(c.email), ''))) OR "
                    + "  EXISTS (SELECT 1 FROM vehicle v WHERE v.customer_id = c.customer_id "
                    + "    AND (be.vehicle_id = v.vehicle_id OR "
                    + "    (be.subject_plate IS NOT NULL AND " + String.format(NORM_PLATE, "be.subject_plate")
                    + "      = " + String.format(NORM_PLATE, "v.license_plate") + "))) OR "
                    + "  EXISTS (SELECT 1 FROM monthly_pass mp JOIN vehicle mv ON mv.vehicle_id = mp.vehicle_id "
                    + "    WHERE mp.customer_id = c.customer_id AND (be.vehicle_id = mv.vehicle_id OR "
                    + "    (be.subject_plate IS NOT NULL AND " + String.format(NORM_PLATE, "be.subject_plate")
                    + "      = " + String.format(NORM_PLATE, "mv.license_plate") + ")))"
                    + ")))",
                    cleanEmail, cleanEmail, plate, plate, accountCustomerId, accountCustomerId,
                    accountCustomerId, accountCustomerId, cleanEmail, cleanEmail));
            if (blacklistMatches > 0L) {
                em.getTransaction().rollback();
                return -6;
            }

            if (!isStaffCreated && !cleanEmail.isEmpty()) {
                int noShowLimit = Math.max(0, configInt("NO_SHOW_LIMIT", 3));
                int windowDays = Math.max(1, configInt("NO_SHOW_WINDOW_DAYS", 30));
                Date sinceDate = new Date(System.currentTimeMillis() - windowDays * 24L * 60L * 60L * 1000L);
                if (toInt(nativeScalar(em,
                        "SELECT COUNT(*) FROM booking b JOIN customer c ON c.customer_id = b.customer_id "
                        + "WHERE LOWER(BTRIM(c.email)) = LOWER(BTRIM(CAST(? AS varchar))) "
                        + "AND UPPER(BTRIM(b.status)) = 'NO_SHOW' AND b.target_time >= ?",
                        cleanEmail, sinceDate)) >= noShowLimit) {
                    em.getTransaction().rollback();
                    return -5;
                }

                int maxActive = Math.max(1, configInt("MAX_ACTIVE_BOOKINGS_PER_USER", 5));
                if (toInt(nativeScalar(em,
                        "SELECT COUNT(*) FROM booking b JOIN customer c ON c.customer_id = b.customer_id "
                        + "WHERE LOWER(BTRIM(c.email)) = LOWER(BTRIM(CAST(? AS varchar))) "
                        + "AND UPPER(BTRIM(b.status)) IN " + LIVE_STATUSES,
                        cleanEmail)) >= maxActive) {
                    em.getTransaction().rollback();
                    return -3;
                }
            }

            Date targetTime = booking.getTargetTime();
            Date departureTime = booking.getDepartureTime() != null
                    ? booking.getDepartureTime()
                    : new Date(targetTime.getTime() + 2L * 3600_000L);

            if (toLong(nativeScalar(em,
                    "SELECT COUNT(*) FROM booking b JOIN vehicle v ON v.vehicle_id = b.vehicle_id WHERE "
                    + String.format(NORM_PLATE, "v.license_plate") + " = " + String.format(NORM_PLATE, "CAST(? AS varchar)")
                    + " AND UPPER(BTRIM(b.status)) IN " + LIVE_STATUSES
                    + " AND b.target_time < ? AND COALESCE(b.departure_time, b.target_time + INTERVAL '2 hours') > ?",
                    plate, departureTime, targetTime)) > 0L) {
                em.getTransaction().rollback();
                return -2;
            }

            if (holdId != null && holdId.intValue() > 0 && holdToken != null && !holdToken.trim().isEmpty()) {
                int consumed = nativeUpdate(em,
                        "UPDATE slot_hold SET status = 'CONVERTED', release_reason = 'booking created' "
                        + "WHERE slot_hold_id = ? AND hold_token = ? AND slot_id = ? "
                        + "AND UPPER(BTRIM(status)) = 'ACTIVE' AND hold_until > LOCALTIMESTAMP(0)",
                        holdId, holdToken.trim(), booking.getSlotId().getSlotId());
                if (consumed == 0) {
                    em.getTransaction().rollback();
                    return -1;
                }
            }

            Integer validSlot = toNullableInt(nativeScalar(em,
                    "SELECT ps.slot_id FROM parking_slot ps "
                    + "JOIN parking_area pa ON ps.area_id = pa.area_id "
                    + "LEFT JOIN floor fl ON pa.floor_id = fl.floor_id "
                    + "LEFT JOIN building bd ON fl.building_id = bd.building_id "
                    + "WHERE ps.slot_id = ? "
                    + "AND UPPER(BTRIM(COALESCE(ps.status, ''))) <> 'DISABLED' "
                    + "AND UPPER(BTRIM(COALESCE(pa.status, 'ACTIVE'))) = 'ACTIVE' "
                    + "AND UPPER(BTRIM(COALESCE(fl.status, 'ACTIVE'))) = 'ACTIVE' "
                    + "AND UPPER(BTRIM(COALESCE(bd.status, 'ACTIVE'))) = 'ACTIVE' "
                    + "FOR UPDATE OF ps",
                    booking.getSlotId().getSlotId()));
            if (validSlot == null) {
                em.getTransaction().rollback();
                return -1;
            }

            int bufferMinutes = Math.max(0, configInt("BOOKING_TURNAROUND_BUFFER_MINUTES", 5));
            Date paddedStart = new Date(targetTime.getTime() - bufferMinutes * 60_000L);
            Date paddedEnd = new Date(departureTime.getTime() + bufferMinutes * 60_000L);
            if (toLong(nativeScalar(em,
                    "SELECT COUNT(*) FROM booking b WHERE b.slot_id = ? "
                    + "AND ((UPPER(BTRIM(b.status)) IN " + LIVE_STATUSES
                    + " AND b.target_time < ? "
                    + " AND ? < COALESCE(b.departure_time, b.target_time + INTERVAL '2 hours')) "
                    + "OR EXISTS (SELECT 1 FROM ticket t WHERE t.booking_id = b.booking_id "
                    + "AND t.entry_time IS NOT NULL AND t.check_out_time IS NULL "
                    + "AND UPPER(BTRIM(COALESCE(t.status, ''))) NOT IN ('CANCELLED','CHECKED_OUT','LOST_CARD')))",
                    booking.getSlotId().getSlotId(), paddedEnd, paddedStart)) > 0L) {
                em.getTransaction().rollback();
                return -1;
            }

            int resolvedCustomerId = resolveOrCreateCustomer(em, accountCustomerId, booking.getCustomerName(), email);
            int vehicleTypeId = booking.getVehicleTypeId() != null ? booking.getVehicleTypeId().getVehicleTypeId() : 1;
            int resolvedVehicleId = resolveOrCreateVehicle(em, resolvedCustomerId, vehicleTypeId, plate);

            int bookingId = toInt(nativeScalar(em,
                    "INSERT INTO booking (customer_id, vehicle_id, slot_id, source_type, created_by_staff_id, "
                    + "idempotency_key, target_time, departure_time, status, created_at) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'ACTIVE', LOCALTIMESTAMP(0)) RETURNING booking_id",
                    resolvedCustomerId, resolvedVehicleId, booking.getSlotId().getSlotId(),
                    sourceType, booking.getCreatedByStaffId(), booking.getIdempotencyKey(),
                    targetTime, booking.getDepartureTime()));

            if (booking.getPaymentMethod() != null || booking.getVnpayTxnRef() != null) {
                upsertBookingPayment(em, bookingId, booking.getPaymentMethod(), booking.getVnpayTxnRef(), sourceType);
            }
            return bookingId;
        });
    }

    static String normalizeSourceType(String sourceType) {
        if (sourceType == null) {
            return "CUSTOMER";
        }
        String normalized = sourceType.trim().toUpperCase(Locale.ROOT);
        return ("STAFF".equals(normalized) || "WALK_IN".equals(normalized)) ? normalized : "CUSTOMER";
    }

    public boolean hasVehicleConflict(String licensePlate, Date targetTime, Date departureTime) {
        return toLong(nativeScalar(
                "SELECT COUNT(*) FROM booking b JOIN vehicle v ON v.vehicle_id = b.vehicle_id WHERE "
                + String.format(NORM_PLATE, "v.license_plate") + " = " + String.format(NORM_PLATE, "CAST(? AS varchar)")
                + " AND UPPER(BTRIM(b.status)) IN " + LIVE_STATUSES
                + " AND b.target_time < ? AND COALESCE(b.departure_time, b.target_time + INTERVAL '2 hours') > ?",
                licensePlate, departureTime, targetTime)) > 0L;
    }

    public void updateTxnRef(int bookingId, String txnRef) {
        inTxVoid(em -> {
            Booking booking = em.find(Booking.class, bookingId);
            if (booking != null) {
                upsertBookingPayment(em, bookingId, booking.getPaymentMethod(), txnRef, booking.getSourceType());
            }
        });
    }

    public Booking findByTxnRef(String txnRef) {
        return withEm(em -> {
            List<Booking> rows = em.createQuery(SQLCommands.PAYMENT_BOOKING_BY_TXN_REF, Booking.class)
                    .setParameter("txnRef", txnRef).setMaxResults(1).getResultList();
            return rows.isEmpty() ? null : rows.get(0);
        });
    }

    public boolean cancelBooking(int bookingId, String reason) {
        return inTx(em -> {
            Booking booking = em.find(Booking.class, bookingId);
            if (booking == null) {
                em.getTransaction().rollback();
                return Boolean.FALSE;
            }
            booking.setStatus("CANCELLED");
            booking.setCancellationReason(reason);
            em.createQuery(SQLCommands.CANCEL_UNUSED_TICKETS_FOR_BOOKING)
                    .setParameter("bookingId", bookingId).executeUpdate();
            return Boolean.TRUE;
        });
    }

    public List<Booking> findBookingsForLedger() {
        return queryList(SQLCommands.BOOKING_LEDGER, Booking.class);
    }

    public List<Booking> findBookingsForTracking(String query) {
        return withEm(em -> em.createQuery(SQLCommands.BOOKING_TRACKING, Booking.class)
                .setParameter("query", query).getResultList());
    }

    public List<Booking> findBookingsForCustomerAccount(Integer customerId, String email) {
        return withEm(em -> {
            List<Object[]> raw = nativeRows(em,
                    "SELECT DISTINCT b.booking_id FROM booking b "
                    + "JOIN customer c ON c.customer_id = b.customer_id "
                    + "JOIN vehicle v ON v.vehicle_id = b.vehicle_id "
                    + "WHERE (CAST(? AS integer) IS NOT NULL AND b.customer_id = CAST(? AS integer)) "
                    + "OR (NULLIF(LOWER(BTRIM(CAST(? AS varchar))), '') IS NOT NULL AND LOWER(BTRIM(c.email)) = LOWER(BTRIM(CAST(? AS varchar)))) "
                    + "OR (CAST(? AS integer) IS NOT NULL AND EXISTS (SELECT 1 FROM vehicle uv WHERE uv.customer_id = CAST(? AS integer) AND "
                    + String.format(NORM_PLATE, "uv.license_plate") + " = " + String.format(NORM_PLATE, "v.license_plate") + "))",
                    customerId, customerId,
                    email == null ? "" : email.trim(), email == null ? "" : email.trim(),
                    customerId, customerId);
            if (raw.isEmpty()) {
                return new ArrayList<Booking>();
            }
            List<Integer> ids = new ArrayList<Integer>(raw.size());
            for (Object[] r : raw) {
                ids.add(toNullableInt(r[0]));
            }
            return em.createQuery(
                    "SELECT DISTINCT b FROM Booking b JOIN FETCH b.slotId s JOIN FETCH s.areaId "
                    + "JOIN FETCH b.customer JOIN FETCH b.vehicle v JOIN FETCH v.vehicleTypeId "
                    + "WHERE b.bookingId IN :ids ORDER BY b.targetTime DESC", Booking.class)
                    .setParameter("ids", ids)
                    .getResultList();
        });
    }

    public Booking findBookingDetails(Integer bookingId) {
        return withEm(em -> {
            List<Booking> results = em.createQuery(SQLCommands.BOOKING_DETAILS, Booking.class)
                    .setParameter("bookingId", bookingId).getResultList();
            return results.isEmpty() ? null : results.get(0);
        });
    }

    public BookingOperationResult checkIn(Integer bookingId) {
        return inTx(em -> {
            Booking booking = em.find(Booking.class, bookingId);
            if (booking == null || !"ACTIVE".equalsIgnoreCase(booking.getStatus())) {
                return rollback(em, "BOOKING_NOT_ACTIVE", "Booking is not active.");
            }
            int earlyMinutes = Math.max(0, configInt("EARLY_CHECK_IN_MINUTES", 30));
            if (booking.getTargetTime() != null) {
                long diffMs = booking.getTargetTime().getTime() - System.currentTimeMillis();
                if (diffMs > earlyMinutes * 60_000L) {
                    return rollback(em, "TOO_EARLY",
                            "Check-in opens " + earlyMinutes + " minutes before the booked arrival time.");
                }
            }
            Parkingslot slot = booking.getSlotId();
            if (slot == null || !("EMPTY".equalsIgnoreCase(slot.getStatus()))) {
                return rollback(em, "SLOT_UNAVAILABLE", "The assigned slot is unavailable.");
            }
            booking.setStatus("CHECKED_IN");
            slot.setStatus("OCCUPIED");
            if (booking.getDepartureTime() != null) {
                nativeUpdate(em, "UPDATE ticket SET expected_check_out_at = ? WHERE booking_id = ?",
                        booking.getDepartureTime(), bookingId);
            }
            return BookingOperationResult.success("Checked in successfully.", booking, null);
        });
    }

    public BookingOperationResult relocate(Integer bookingId, Integer newSlotId, String reason,
            Integer staffId, Integer vehicleTypeId) {
        return inTx(em -> {
            Booking booking = em.find(Booking.class, bookingId);
            Parkingslot destination = em.find(Parkingslot.class, newSlotId);
            if (booking == null || !("CHECKED_IN".equalsIgnoreCase(booking.getStatus())
                    || "OCCUPIED".equalsIgnoreCase(booking.getStatus())
                    || "ACTIVE".equalsIgnoreCase(booking.getStatus()))) {
                return rollback(em, "BOOKING_NOT_RELOCATABLE", "Booking is not in a relocatable state.");
            }
            if (destination == null || !"EMPTY".equalsIgnoreCase(destination.getStatus())
                    || Boolean.FALSE.equals(destination.getIsActive())) {
                return rollback(em, "SLOT_UNAVAILABLE", "The destination slot is unavailable.");
            }
            Date winStart = booking.getTargetTime() != null ? booking.getTargetTime() : new Date();
            Date winEnd = booking.getDepartureTime() != null
                    ? booking.getDepartureTime() : new Date(System.currentTimeMillis() + 2 * 3600_000L);
            if (toInt(nativeScalar(em,
                    "SELECT COUNT(*) FROM booking b WHERE b.slot_id = ?1 AND b.booking_id <> ?2 "
                    + "AND UPPER(BTRIM(b.status)) IN " + LIVE_STATUSES
                    + " AND b.target_time < ?3 AND COALESCE(b.departure_time, b.target_time + INTERVAL '2 hours') > ?4",
                    newSlotId, bookingId, winEnd, winStart)) > 0) {
                return rollback(em, "SLOT_CONFLICT", "The destination slot has an overlapping reservation during this session.");
            }
            if (vehicleTypeId != null && booking.getVehicle() != null) {
                Vehicletype vehicleType = em.find(Vehicletype.class, vehicleTypeId);
                if (vehicleType == null) {
                    return rollback(em, "INVALID_VEHICLE_TYPE", "The selected vehicle type is invalid.");
                }
                booking.getVehicle().setVehicleTypeId(vehicleType);
            }
            boolean wasCheckedIn = "CHECKED_IN".equalsIgnoreCase(booking.getStatus())
                    || "OCCUPIED".equalsIgnoreCase(booking.getStatus());
            Parkingslot oldSlot = booking.getSlotId();
            String oldSlotCode = oldSlot == null ? "" : oldSlot.getSlotCode();
            if (oldSlot != null && wasCheckedIn && "OCCUPIED".equalsIgnoreCase(oldSlot.getStatus())) {
                oldSlot.setStatus("EMPTY");
            }
            if (wasCheckedIn) {
                destination.setStatus("OCCUPIED");
            }
            booking.setSlotId(destination);
            booking.setEditReason(reason);
            insertRelocateParkingLog(em, bookingId, staffId, reason);
            return BookingOperationResult.success("Vehicle relocated successfully.", booking, oldSlotCode);
        });
    }

    private static void insertRelocateParkingLog(EntityManager em, int bookingId, Integer staffId, String reason) {
        if (staffId == null) {
            return;
        }
        try {
            nativeUpdate(em,
                    "INSERT INTO parking_log (ticket_id, staff_id, action, action_time, note) "
                    + "SELECT t.ticket_id, ?1, 'RELOCATE', LOCALTIMESTAMP(0), ?2 "
                    + "FROM ticket t WHERE t.booking_id = ?3 ORDER BY t.ticket_id DESC LIMIT 1",
                    staffId, reason == null ? "" : reason, bookingId);
        } catch (RuntimeException ignored) {
        }
    }

    public BookingOperationResult approve(Integer bookingId) {
        return inTx(em -> {
            Booking booking = em.find(Booking.class, bookingId);
            if (booking == null || !("PENDING_APPROVAL".equalsIgnoreCase(booking.getStatus())
                    || "pending-approval".equalsIgnoreCase(booking.getStatus()))) {
                return rollback(em, "BOOKING_NOT_PENDING", "Booking is not awaiting approval.");
            }
            Parkingslot slot = booking.getSlotId();
            if (slot == null || !"EMPTY".equalsIgnoreCase(slot.getStatus())) {
                return rollback(em, "SLOT_UNAVAILABLE", "The assigned slot is unavailable.");
            }
            booking.setStatus("ACTIVE");
            return BookingOperationResult.success("Booking approved and reserved.", booking, null);
        });
    }

    public BookingOperationResult changeLicensePlate(Integer bookingId, String licensePlate, String reason) {
        return inTx(em -> {
            Booking booking = em.find(Booking.class, bookingId);
            if (booking == null || !"ACTIVE".equalsIgnoreCase(booking.getStatus())) {
                return rollback(em, "BOOKING_NOT_ACTIVE", "Booking is not active and cannot change vehicle.");
            }
            String norm = licensePlate == null ? "" : licensePlate.trim().toUpperCase(Locale.ROOT);
            if (norm.equalsIgnoreCase(booking.getLicensePlate())) {
                return rollback(em, "UNCHANGED", "New license plate must differ from the registered plate.");
            }
            int typeId = booking.getVehicleTypeId() != null ? booking.getVehicleTypeId().getVehicleTypeId() : 1;
            int custId = booking.getCustomer() != null ? booking.getCustomer().getCustomerId() : 0;
            int newVehId = resolveOrCreateVehicle(em, custId, typeId, norm);
            booking.setVehicle(em.getReference(dto.Vehicle.class, newVehId));
            booking.setEditReason(reason);
            return BookingOperationResult.success("License plate updated.", booking, null);
        });
    }

    public BookingOperationResult changeVehicleType(Integer bookingId, String vehicleTypeName, String reason) {
        return inTx(em -> {
            Booking booking = em.find(Booking.class, bookingId);
            List<Vehicletype> types = em.createQuery(SQLCommands.VEHICLE_TYPE_BY_NAME, Vehicletype.class)
                    .setParameter("typeName", vehicleTypeName).getResultList();
            if (booking == null || !"ACTIVE".equalsIgnoreCase(booking.getStatus())) {
                return rollback(em, "BOOKING_NOT_ACTIVE", "Booking is not active and cannot change vehicle type.");
            }
            if (types.isEmpty()) {
                return rollback(em, "VEHICLE_TYPE_NOT_FOUND", "The requested vehicle type does not exist.");
            }
            Vehicletype oldType = booking.getVehicleTypeId();
            if (booking.getVehicle() != null) {
                booking.getVehicle().setVehicleTypeId(types.get(0));
            }
            booking.setEditReason(reason);
            return BookingOperationResult.success("Vehicle type updated.", booking, oldType);
        });
    }

    public BookingOperationResult cancel(Integer bookingId, String reason) {
        return inTx(em -> {
            Booking booking = em.find(Booking.class, bookingId);
            if (booking == null || !isCancellable(booking.getStatus())) {
                return rollback(em, "BOOKING_NOT_CANCELLABLE", "Booking is not cancellable.");
            }
            booking.setStatus("CANCELLED");
            booking.setCancellationReason(reason);
            em.createQuery(SQLCommands.CANCEL_UNUSED_TICKETS_FOR_BOOKING)
                    .setParameter("bookingId", bookingId).executeUpdate();
            return BookingOperationResult.success("Booking cancelled successfully.", booking, null);
        });
    }

    public BookingOperationResult customerCancel(Integer bookingId, double refundPercentage) {
        return inTx(em -> {
            Booking booking = em.find(Booking.class, bookingId);
            if (booking == null || !isCancellable(booking.getStatus())) {
                return rollback(em, "BOOKING_NOT_CANCELLABLE", "Booking is not cancellable.");
            }
            booking.setStatus("CANCELLED");
            booking.setCancellationReason("Customer self-cancellation");
            em.createQuery(SQLCommands.CANCEL_UNUSED_TICKETS_FOR_BOOKING)
                    .setParameter("bookingId", bookingId).executeUpdate();

            BigDecimal originalAmount = BigDecimal.ZERO;
            BigDecimal refundAmount = BigDecimal.ZERO;
            BigDecimal retainedAmount = BigDecimal.ZERO;
            String refundStatus = "not_applicable";
            int effectiveRefundPercentage = 0;

            Ticket ticket = queryFirst(em, "SELECT t FROM Ticket t WHERE t.booking.bookingId = ?1 ORDER BY t.ticketId DESC",
                    Ticket.class, bookingId);
            Payment payment = ticket != null ? ticket.getPayment() : null;
            if (payment == null) {
                payment = queryFirst(em,
                        "SELECT p FROM Payment p WHERE p.booking.bookingId = ?1 AND p.transactionType = 'CHARGE' ORDER BY p.paymentId DESC",
                        Payment.class, bookingId);
            }
            if (payment != null) {
                originalAmount = payment.getNetAmount() == null ? BigDecimal.ZERO : payment.getNetAmount();
                String methodName = booking.getPaymentMethod();
                if (methodName == null && payment.getPaymentMethodId() != null) {
                    methodName = payment.getPaymentMethodId().getMethodName();
                }
                if (ParkingExceptionPolicy.isVnpayMethod(methodName)
                        && ParkingExceptionPolicy.isCheckoutPaymentSettled(payment.getStatus())
                        && originalAmount.compareTo(BigDecimal.ZERO) > 0) {
                    refundAmount = originalAmount.multiply(BigDecimal.valueOf(refundPercentage))
                            .setScale(0, RoundingMode.HALF_UP);
                    if (refundAmount.compareTo(BigDecimal.ZERO) > 0) {
                        retainedAmount = originalAmount.subtract(refundAmount).setScale(0, RoundingMode.HALF_UP);
                        refundStatus = "PENDING_REVIEW";
                        effectiveRefundPercentage = (int) Math.round(refundPercentage * 100);
                        int pctDisplay = (int) (refundPercentage * 100);

                        payment.setNote((payment.getNote() == null ? "" : payment.getNote() + " | ")
                                + "Customer cancelled with " + pctDisplay + "% refund. Refunded: "
                                + refundAmount + " VND. Retained: " + retainedAmount + " VND.");

                        OperationalException ex = new OperationalException();
                        ex.setBooking(booking);
                        ex.setTicket(ticket);
                        ex.setPayment(payment);
                        ex.setOriginalAmount(originalAmount);
                        ex.setRefundAmount(refundAmount);
                        ex.setRefundReason("Customer refunded before arrival time (" + pctDisplay + "% refund)");
                        ex.setExceptionType("CUSTOMER_CANCELLATION");
                        ex.setStatus("PENDING_REVIEW");
                        ex.setRetryCount(0);
                        ex.setCreatedAt(new Date());
                        ex.setUpdatedAt(new Date());
                        ex.setExceptionCategory("REFUND");
                        ex.setTitle("Refund of booking #" + bookingId);
                        ex.setDescription("Customer cancelled booking #" + bookingId + " before arrival with " + pctDisplay + "% refund.");
                        ex.setPriority("MEDIUM");
                        em.persist(ex);
                    }
                }
            }
            return BookingOperationResult.success("Booking cancelled successfully.", booking,
                    new CustomerCancellationSummary(originalAmount, refundAmount, retainedAmount,
                            effectiveRefundPercentage, refundStatus));
        });
    }

    public CustomerCancellationSummary findCustomerCancellationSummary(Integer bookingId) {
        OperationalException row = queryFirst(
                "SELECT r FROM OperationalException r WHERE r.booking.bookingId = ?1 "
                + "AND UPPER(r.exceptionType) = 'CUSTOMER_CANCELLATION' ORDER BY r.createdAt DESC",
                OperationalException.class, bookingId);
        if (row == null) {
            return null;
        }
        BigDecimal original = row.getOriginalAmount() == null ? BigDecimal.ZERO : row.getOriginalAmount();
        BigDecimal refund = row.getRefundAmount() == null ? BigDecimal.ZERO : row.getRefundAmount();
        int percentage = original.compareTo(BigDecimal.ZERO) == 0 ? 0
                : refund.multiply(BigDecimal.valueOf(100)).divide(original, 0, RoundingMode.HALF_UP).intValue();
        return new CustomerCancellationSummary(original, refund, original.subtract(refund), percentage, row.getStatus());
    }

    public BookingOperationResult updateBooking(Integer bookingId, String customerName,
            String customerEmail, String licensePlate, Integer vehicleTypeId, Integer slotId, Date targetTime,
            Date departureTime, String reason) {
        return inTx(em -> {
            Booking booking = em.find(Booking.class, bookingId);
            Parkingslot slot = em.find(Parkingslot.class, slotId);
            Vehicletype type = em.find(Vehicletype.class, vehicleTypeId);
            if (booking == null || slot == null || type == null) {
                return rollback(em, "NOT_FOUND", "Booking, slot, or vehicle type was not found.");
            }
            if (hasSlotConflict(em, bookingId, slotId, targetTime, departureTime)) {
                return rollback(em, "SLOT_CONFLICT", "The selected slot has a conflicting booking.");
            }
            if (booking.getCustomer() != null) {
                if (customerName != null && !customerName.trim().isEmpty()) {
                    booking.getCustomer().setName(customerName.trim());
                }
                if ("GUEST".equalsIgnoreCase(booking.getCustomer().getAccountType())
                        && customerEmail != null && !customerEmail.trim().isEmpty()) {
                    booking.getCustomer().setEmail(customerEmail.trim().toLowerCase(Locale.ROOT));
                }
            }
            String normPlate = licensePlate == null ? "" : licensePlate.trim().toUpperCase(Locale.ROOT);
            if (!normPlate.isEmpty()) {
                int custId = booking.getCustomer() != null ? booking.getCustomer().getCustomerId() : 0;
                int vehId = resolveOrCreateVehicle(em, custId, vehicleTypeId, normPlate);
                booking.setVehicle(em.getReference(dto.Vehicle.class, vehId));
            } else if (booking.getVehicle() != null) {
                booking.getVehicle().setVehicleTypeId(type);
            }
            booking.setSlotId(slot);
            booking.setTargetTime(targetTime);
            booking.setDepartureTime(departureTime);
            booking.setEditReason(reason);
            return BookingOperationResult.success("Booking updated successfully.", booking, null);
        });
    }

    public BookingOperationResult removeCompletedBooking(Integer bookingId) {
        return inTx(em -> {
            Booking booking = em.find(Booking.class, bookingId);
            if (booking == null || !("COMPLETED".equalsIgnoreCase(booking.getStatus())
                    || "CANCELLED".equalsIgnoreCase(booking.getStatus())
                    || "NO_SHOW".equalsIgnoreCase(booking.getStatus())
                    || "RESCHEDULED".equalsIgnoreCase(booking.getStatus())
                    || "expired".equalsIgnoreCase(booking.getStatus()))) {
                return rollback(em, "BOOKING_NOT_REMOVABLE", "Only completed, cancelled, or no-show bookings can be removed.");
            }
            em.remove(booking);
            return BookingOperationResult.success("Booking removed from history.", null, null);
        });
    }

    public int expireNoShowBookings(Date cutoff, String reason) {
        return inTx(em -> {
            List<Booking> candidates = em.createQuery(SQLCommands.BOOKING_NO_SHOW_CANDIDATES, Booking.class)
                    .setParameter("cutoff", cutoff).getResultList();
            for (Booking booking : candidates) {
                booking.setStatus("NO_SHOW");
                booking.setCancellationReason(reason);
                em.createQuery(SQLCommands.CANCEL_UNUSED_TICKETS_FOR_BOOKING)
                        .setParameter("bookingId", booking.getBookingId()).executeUpdate();
            }
            return candidates.size();
        });
    }

    public int markOverstayBookings() {
        return toInt(nativeScalar(
                "SELECT COUNT(*) FROM booking b JOIN ticket t ON t.booking_id = b.booking_id "
                + "WHERE UPPER(BTRIM(b.status)) = 'CHECKED_IN' "
                + "AND UPPER(BTRIM(t.status)) IN ('ACTIVE', 'CHECKED_IN') "
                + "AND COALESCE(t.expected_check_out_at, b.departure_time) < LOCALTIMESTAMP(0)"));
    }

    private boolean hasSlotConflict(EntityManager em, Integer bookingId, Integer slotId,
            Date targetTime, Date departureTime) {
        Long count = em.createQuery(SQLCommands.BOOKING_SLOT_CONFLICT, Long.class)
                .setParameter("bookingId", bookingId)
                .setParameter("slotId", slotId)
                .setParameter("targetTime", targetTime)
                .setParameter("departureTime", departureTime)
                .getSingleResult();
        return count != null && count.longValue() > 0L;
    }

    private static boolean isCancellable(String status) {
        return "ACTIVE".equalsIgnoreCase(status) || "confirmed".equalsIgnoreCase(status)
                || "PENDING_PAYMENT".equalsIgnoreCase(status)
                || "PENDING_APPROVAL".equalsIgnoreCase(status) || "pending-approval".equalsIgnoreCase(status)
                || "NEEDS_REVIEW".equalsIgnoreCase(status) || "needs-review".equalsIgnoreCase(status);
    }

    private static boolean isReschedulable(String status) {
        return "ACTIVE".equalsIgnoreCase(status)
                || "PENDING_APPROVAL".equalsIgnoreCase(status)
                || "pending-approval".equalsIgnoreCase(status);
    }

    public BookingOperationResult rescheduleBooking(int oldBookingId, int newSlotId,
            Date newTargetTime, Date newDepartureTime, String reason) {
        return inTx(em -> {
            Booking old = em.find(Booking.class, oldBookingId);
            if (old == null || !isReschedulable(old.getStatus())) {
                return rollback(em, "BOOKING_NOT_RESCHEDULABLE", "Booking is not eligible for reschedule.");
            }
            int bufferMinutes = Math.max(0, configInt("BOOKING_TURNAROUND_BUFFER_MINUTES", 5));
            Date paddedStart = new Date(newTargetTime.getTime() - bufferMinutes * 60_000L);
            Date paddedEnd = new Date(newDepartureTime.getTime() + bufferMinutes * 60_000L);
            if (toLong(nativeScalar(em,
                    "SELECT COUNT(*) FROM booking b WHERE b.slot_id = ? AND b.booking_id <> ? "
                    + "AND UPPER(BTRIM(b.status)) IN " + LIVE_STATUSES
                    + " AND b.target_time < ? "
                    + "AND ? < COALESCE(b.departure_time, b.target_time + INTERVAL '2 hours')",
                    newSlotId, oldBookingId, paddedEnd, paddedStart)) > 0L) {
                return rollback(em, "SLOT_CONFLICT", "The new time conflicts with an existing booking on this slot.");
            }

            old.setStatus("RESCHEDULED");
            old.setCancellationReason("Rescheduled: " + (reason != null ? reason : ""));

            Booking neu = new Booking();
            neu.setCustomer(old.getCustomer());
            neu.setVehicle(old.getVehicle());
            neu.setSlotId(newSlotId == old.getSlotId().getSlotId() ? old.getSlotId() : em.find(Parkingslot.class, newSlotId));
            neu.setTargetTime(newTargetTime);
            neu.setDepartureTime(newDepartureTime);
            neu.setCreatedAt(new Date());
            neu.setStatus("ACTIVE");
            neu.setSourceType(old.getSourceType() != null ? old.getSourceType() : "CUSTOMER");
            neu.setRescheduledFromId(oldBookingId);
            em.persist(neu);
            return BookingOperationResult.success(
                    "Booking rescheduled successfully. New booking: " + neu.getBookingId(), neu, null);
        });
    }

    private int resolveOrCreateCustomer(EntityManager em, Integer accountCustomerId, String name, String email) {
        if (accountCustomerId != null) {
            Integer found = toNullableInt(nativeScalar(em,
                    "SELECT customer_id FROM customer WHERE customer_id = ?", accountCustomerId));
            if (found != null) {
                return found.intValue();
            }
        }
        String cleanEmail = email == null ? null : email.trim().toLowerCase(Locale.ROOT);
        if (cleanEmail != null && cleanEmail.isEmpty()) {
            cleanEmail = null;
        }
        if (cleanEmail != null) {
            Integer byEmail = toNullableInt(nativeScalar(em,
                    "SELECT customer_id FROM customer WHERE email = ? ORDER BY customer_id LIMIT 1 FOR UPDATE",
                    cleanEmail));
            if (byEmail != null) {
                return byEmail.intValue();
            }
        }
        String cleanName = (name == null || name.trim().isEmpty()) ? "Guest Customer" : name.trim();
        return toInt(nativeScalar(em,
                "INSERT INTO customer (account_type, name, email, password_hash, status, created_at) "
                + "VALUES ('GUEST', ?, ?, NULL, 'ACTIVE', LOCALTIMESTAMP(0)) RETURNING customer_id",
                cleanName, cleanEmail));
    }

    private int resolveOrCreateVehicle(EntityManager em, int customerId, int vehicleTypeId, String rawPlate) {
        String cleanPlate = rawPlate == null ? "" : rawPlate.trim().toUpperCase(Locale.ROOT);
        Object[] existing = nativeSingleRow(em,
                "SELECT vehicle_id, customer_id FROM vehicle WHERE "
                + String.format(NORM_PLATE, "license_plate") + " = " + String.format(NORM_PLATE, "CAST(? AS varchar)")
                + " LIMIT 1 FOR UPDATE",
                cleanPlate);
        if (existing != null) {
            int vehicleId = toInt(existing[0]);
            if (existing[1] == null && customerId > 0) {
                nativeUpdate(em, "UPDATE vehicle SET customer_id = ?, vehicle_type_id = ? WHERE vehicle_id = ?",
                        customerId, vehicleTypeId, vehicleId);
            }
            return vehicleId;
        }
        return toInt(nativeScalar(em,
                "INSERT INTO vehicle (customer_id, vehicle_type_id, license_plate, created_at) "
                + "VALUES (?, ?, ?, LOCALTIMESTAMP(0)) RETURNING vehicle_id",
                customerId > 0 ? Integer.valueOf(customerId) : null, vehicleTypeId, cleanPlate));
    }

    private void upsertBookingPayment(EntityManager em, int bookingId, String methodName,
            String vnpayTxnRef, String sourceType) {
        String normalizedMethod = "VNPay".equalsIgnoreCase(methodName) ? "VNPay"
                : ("MonthlyPass".equalsIgnoreCase(methodName) || "Monthly Pass".equalsIgnoreCase(methodName)
                ? "Monthly Pass" : "Cash");
        Integer methodId = toNullableInt(nativeScalar(em, SQLCommands.PAYMENT_METHOD_ID_BY_NAME_NATIVE, normalizedMethod));
        if (methodId == null) {
            methodId = toInt(nativeScalar(em, SQLCommands.PAYMENT_INSERT_METHOD_NATIVE, normalizedMethod));
        }
        Integer paymentId = toNullableInt(nativeScalar(em,
                "SELECT payment_id FROM payment WHERE booking_id = ? "
                + "OR ticket_id IN (SELECT ticket_id FROM ticket WHERE booking_id = ?) "
                + "ORDER BY payment_id DESC LIMIT 1 FOR UPDATE",
                bookingId, bookingId));
        if (paymentId != null) {
            if (vnpayTxnRef != null) {
                nativeUpdate(em,
                        "UPDATE payment SET payment_method_id = ?, vnpay_txn_ref = ? WHERE payment_id = ?",
                        methodId, vnpayTxnRef, paymentId);
            } else {
                nativeUpdate(em,
                        "UPDATE payment SET payment_method_id = ? WHERE payment_id = ?",
                        methodId, paymentId);
            }
            return;
        }
        RevenueSource source = RevenueSource.fromBookingSource(sourceType);
        nativeUpdate(em,
                "INSERT INTO payment (booking_id, payment_method_id, revenue_source, transaction_type, "
                + "vnpay_txn_ref, base_fee, status, note) "
                + "VALUES (?, ?, ?, 'CHARGE', ?, 0, 'PENDING', 'Booking payment record')",
                bookingId, methodId, source.name(), vnpayTxnRef);
    }

    private static int configInt(String key, int fallback) {
        try {
            String val = JpaFactory.get(SystemConfigJpaController.class).getValue(key);
            if (val != null && !val.trim().isEmpty()) {
                return Integer.parseInt(val.trim());
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    private static BookingOperationResult rollback(EntityManager em, String code, String message) {
        rollbackIfActive(em);
        return BookingOperationResult.failure(code, message);
    }

    @Getter
    public static final class BookingOperationResult {
        private final boolean success;
        private final String code;
        private final String message;
        private final Booking booking;
        private final Object previousValue;

        private BookingOperationResult(boolean success, String code, String message,
                Booking booking, Object previousValue) {
            this.success = success;
            this.code = code;
            this.message = message;
            this.booking = booking;
            this.previousValue = previousValue;
        }

        public static BookingOperationResult success(String message, Booking booking, Object previousValue) {
            return new BookingOperationResult(true, null, message, booking, previousValue);
        }

        public static BookingOperationResult failure(String code, String message) {
            return new BookingOperationResult(false, code, message, null, null);
        }
    }

    @Getter
    public static final class CustomerCancellationSummary {
        private final BigDecimal originalAmount;
        private final BigDecimal refundAmount;
        private final BigDecimal retainedAmount;
        private final int refundPercentage;
        private final String refundStatus;

        public CustomerCancellationSummary(BigDecimal originalAmount, BigDecimal refundAmount,
                BigDecimal retainedAmount, int refundPercentage, String refundStatus) {
            this.originalAmount = originalAmount == null ? BigDecimal.ZERO : originalAmount;
            this.refundAmount = refundAmount == null ? BigDecimal.ZERO : refundAmount;
            this.retainedAmount = retainedAmount == null ? BigDecimal.ZERO : retainedAmount;
            this.refundPercentage = refundPercentage;
            this.refundStatus = refundStatus == null ? "" : refundStatus;
        }
    }
}
