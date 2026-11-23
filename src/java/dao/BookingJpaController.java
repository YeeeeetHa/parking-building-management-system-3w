package dao;

import constants.SQLCommands;
import dto.Booking;
import dto.Parkingslot;
import dto.Payment;
import dto.Refundexception;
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

/**
 * Controller class for managing {@link Booking} entities via JPA.
 */
public class BookingJpaController extends BaseJpaDao<Booking, Integer> {

    private static final String LIVE_STATUSES = "('active','occupied','pending-approval','needs-review')";
    private static final String NORM_PLATE = "UPPER(REPLACE(REPLACE(REPLACE(LTRIM(RTRIM(%s)),'-',''),' ',''),'.',''))";

    public BookingJpaController(EntityManagerFactory emf) {
        super(emf, Booking.class);
    }

    public int expireAbandonedPayments(int timeoutMinutes) {
        return inTx(em -> {
            int expired = nativeUpdate(em,
                    "UPDATE dbo.Booking SET status = 'expired', cancellation_reason = 'VNPay payment abandoned' "
                    + "WHERE LOWER(LTRIM(RTRIM(status))) = 'active' AND vnpay_txn_ref IS NOT NULL "
                    + "AND created_at < DATEADD(minute, -?, GETDATE()) "
                    + "AND NOT EXISTS (SELECT 1 FROM dbo.Ticket t WHERE t.booking_id = dbo.Booking.booking_id)",
                    Math.max(1, timeoutMinutes));
            nativeUpdate(em,
                    "UPDATE dbo.Parking_slot SET status = 'Empty' WHERE LOWER(LTRIM(RTRIM(status))) = 'reserved' "
                    + "AND NOT EXISTS (SELECT 1 FROM dbo.Booking b WHERE b.slot_id = dbo.Parking_slot.slot_id "
                    + "AND LOWER(LTRIM(RTRIM(b.status))) IN " + LIVE_STATUSES + ")");
            return expired;
        });
    }

    public int syncImminentSlotReservations(int windowMinutes) {
        return nativeUpdate(
                "UPDATE s SET s.status = 'Reserved' "
                + "FROM dbo.Parking_slot s JOIN dbo.Booking b ON b.slot_id = s.slot_id "
                + "WHERE LOWER(LTRIM(RTRIM(s.status))) IN ('empty', 'available') "
                + "AND COALESCE(s.is_active, 1) = 1 "
                + "AND LOWER(LTRIM(RTRIM(b.status))) IN ('active', 'confirmed') "
                + "AND b.target_time <= DATEADD(minute, ?, GETDATE()) "
                + "AND COALESCE(b.departure_time, DATEADD(hour, 2, b.target_time)) > GETDATE() "
                + "AND NOT EXISTS (SELECT 1 FROM dbo.Ticket t WHERE t.booking_id = b.booking_id AND t.check_out_time IS NULL)",
                Math.max(1, windowMinutes));
    }

    public int createAdvanceBooking(Booking booking, Integer holdId, String holdToken) {
        return inTx(em -> {
            String sourceType = normalizeSourceType(booking.getSourceType());
            booking.setSourceType(sourceType);
            boolean isStaffCreated = "STAFF".equals(sourceType) || "WALK_IN".equals(sourceType);
            Integer accountCustomerId = booking.getCustomer() == null ? null : booking.getCustomer().getCustomerId();

            long blacklistMatches = toLong(nativeScalar(em,
                    "SELECT COUNT(1) FROM dbo.Blacklist WITH (UPDLOCK, HOLDLOCK) WHERE "
                    + "(email_normalized IS NOT NULL AND email_normalized = LOWER(NULLIF(LTRIM(RTRIM(CAST(? AS varchar(255)))), ''))) OR "
                    + "(license_plate_normalized IS NOT NULL AND license_plate_normalized = "
                    + String.format(NORM_PLATE, "CAST(? AS varchar(20))") + ") OR "
                    + "EXISTS (SELECT 1 FROM dbo.Customer c WHERE ((? IS NOT NULL AND c.customer_id = ?) OR "
                    + "LOWER(LTRIM(RTRIM(c.email))) = LOWER(LTRIM(RTRIM(CAST(? AS varchar(255)))))) AND ("
                    + "(email_normalized IS NOT NULL AND email_normalized = LOWER(NULLIF(LTRIM(RTRIM(c.email)), ''))) "
                    + "OR (license_plate_normalized IS NOT NULL AND EXISTS (SELECT 1 FROM dbo.Vehicle v "
                    + "WHERE v.customer_id = c.customer_id AND license_plate_normalized = " + String.format(NORM_PLATE, "v.license_plate") + ")) "
                    + "OR (license_plate_normalized IS NOT NULL AND EXISTS (SELECT 1 FROM dbo.Monthly_pass mp "
                    + "WHERE mp.customer_id = c.customer_id AND license_plate_normalized = " + String.format(NORM_PLATE, "mp.license_plate") + "))))",
                    booking.getCustomerEmail(), booking.getLicensePlate(), accountCustomerId, accountCustomerId, booking.getCustomerEmail()));
            if (blacklistMatches > 0L) {
                em.getTransaction().rollback();
                return -6;
            }

            if (!isStaffCreated) {
                int noShowLimit = Math.max(0, configInt("NO_SHOW_LIMIT", 3));
                int windowDays = Math.max(1, configInt("NO_SHOW_WINDOW_DAYS", 30));
                Date sinceDate = new Date(System.currentTimeMillis() - windowDays * 24L * 60L * 60L * 1000L);
                if (toInt(nativeScalar(em,
                        "SELECT COUNT(1) FROM dbo.Booking WITH (UPDLOCK, HOLDLOCK) WHERE LOWER(customer_email) = LOWER(?) "
                        + "AND LOWER(status) = 'expired' AND cancellation_reason LIKE 'No-show:%' AND target_time >= ?",
                        booking.getCustomerEmail(), sinceDate)) >= noShowLimit) {
                    em.getTransaction().rollback();
                    return -5;
                }

                int maxActive = Math.max(1, configInt("MAX_ACTIVE_BOOKINGS_PER_USER", 5));
                if (toInt(nativeScalar(em,
                        "SELECT COUNT(1) FROM dbo.Booking WITH (UPDLOCK, HOLDLOCK) WHERE LOWER(customer_email) = LOWER(?) "
                        + "AND LOWER(status) IN " + LIVE_STATUSES,
                        booking.getCustomerEmail())) >= maxActive) {
                    em.getTransaction().rollback();
                    return -3;
                }
            }

            if (toLong(nativeScalar(em,
                    "SELECT COUNT(1) FROM dbo.Booking WITH (UPDLOCK, HOLDLOCK) WHERE "
                    + String.format(NORM_PLATE, "license_plate") + " = " + String.format(NORM_PLATE, "?")
                    + " AND LOWER(LTRIM(RTRIM(status))) IN " + LIVE_STATUSES
                    + " AND target_time < ? AND COALESCE(departure_time, DATEADD(hour, 2, target_time)) > ?",
                    booking.getLicensePlate(), booking.getDepartureTime(), booking.getTargetTime())) > 0L) {
                em.getTransaction().rollback();
                return -2;
            }

            if (holdId != null && holdId.intValue() > 0 && holdToken != null && !holdToken.trim().isEmpty()) {
                int consumed = nativeUpdate(em,
                        "UPDATE dbo.Slot_hold SET status = 'consumed', release_reason = 'booking created' "
                        + "WHERE slot_hold_id = ? AND hold_token = ? AND slot_id = ? "
                        + "AND LOWER(LTRIM(RTRIM(status))) = 'active' AND hold_until > GETDATE()",
                        holdId, holdToken.trim(), booking.getSlotId().getSlotId());
                if (consumed == 0) {
                    em.getTransaction().rollback();
                    return -1;
                }
            }

            int bufferMinutes = Math.max(0, configInt("BOOKING_TURNAROUND_BUFFER_MINUTES", 5));
            if (toLong(nativeScalar(em,
                    "SELECT COUNT(1) FROM dbo.Booking WITH (UPDLOCK, HOLDLOCK) WHERE slot_id = ? "
                    + "AND ((LOWER(LTRIM(RTRIM(status))) IN " + LIVE_STATUSES
                    + " AND target_time < DATEADD(minute, ?, ?) "
                    + " AND DATEADD(minute, -?, ?) < COALESCE(departure_time, DATEADD(hour, 2, target_time))) "
                    + "OR EXISTS (SELECT 1 FROM dbo.Ticket t WHERE t.booking_id = dbo.Booking.booking_id "
                    + "AND t.entry_time IS NOT NULL AND t.check_out_time IS NULL "
                    + "AND UPPER(LTRIM(RTRIM(COALESCE(t.status, '')))) NOT IN ('CANCELLED','EXPIRED')))",
                    booking.getSlotId().getSlotId(), bufferMinutes, booking.getDepartureTime(),
                    bufferMinutes, booking.getTargetTime())) > 0L) {
                em.getTransaction().rollback();
                return -1;
            }

            if (toLong(nativeScalar(em,
                    "SELECT COUNT(1) FROM dbo.Parking_slot ps JOIN dbo.Parking_area pa ON ps.area_id = pa.area_id "
                    + "LEFT JOIN dbo.Floor fl ON pa.floor_id = fl.floor_id "
                    + "LEFT JOIN dbo.Building bd ON fl.building_id = bd.building_id "
                    + "WHERE ps.slot_id = ? AND COALESCE(ps.is_active, 1) = 1 "
                    + "AND LOWER(LTRIM(RTRIM(COALESCE(ps.status, '')))) <> 'removed' "
                    + "AND COALESCE(pa.is_active, 1) = 1 "
                    + "AND UPPER(LTRIM(RTRIM(COALESCE(pa.status, 'ACTIVE')))) = 'ACTIVE' "
                    + "AND UPPER(LTRIM(RTRIM(COALESCE(fl.status, 'ACTIVE')))) = 'ACTIVE' "
                    + "AND UPPER(LTRIM(RTRIM(COALESCE(bd.status, 'ACTIVE')))) = 'ACTIVE'",
                    booking.getSlotId().getSlotId())) == 0L) {
                em.getTransaction().rollback();
                return -1;
            }

            int bookingId = toInt(nativeScalar(em,
                    "INSERT INTO dbo.Booking (customer_name, customer_email, license_plate, "
                    + "vehicle_type_id, slot_id, target_time, departure_time, payment_method, vnpay_txn_ref, "
                    + "source_type, created_by_staff_id, idempotency_key, customer_id, status, created_at) "
                    + "OUTPUT INSERTED.booking_id VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'active', GETDATE())",
                    booking.getCustomerName(), booking.getCustomerEmail(), booking.getLicensePlate(),
                    booking.getVehicleTypeId().getVehicleTypeId(), booking.getSlotId().getSlotId(),
                    booking.getTargetTime(), booking.getDepartureTime(), booking.getPaymentMethod(),
                    booking.getVnpayTxnRef(), sourceType, booking.getCreatedByStaffId(),
                    booking.getIdempotencyKey(), accountCustomerId));

            if (booking.getTargetTime().getTime() <= System.currentTimeMillis() + 30L * 60L * 1000L) {
                nativeUpdate(em, "UPDATE dbo.Parking_slot SET status = 'Reserved' WHERE slot_id = ?",
                        booking.getSlotId().getSlotId());
            }
            return bookingId;
        });
    }

    static String normalizeSourceType(String sourceType) {
        if (sourceType == null) return "CUSTOMER";
        String normalized = sourceType.trim().toUpperCase(Locale.ROOT);
        return ("STAFF".equals(normalized) || "WALK_IN".equals(normalized)) ? normalized : "CUSTOMER";
    }

    public boolean hasVehicleConflict(String licensePlate, Date targetTime, Date departureTime) {
        return toLong(nativeScalar(
                "SELECT COUNT(1) FROM dbo.Booking WHERE "
                + String.format(NORM_PLATE, "license_plate") + " = " + String.format(NORM_PLATE, "?")
                + " AND LOWER(LTRIM(RTRIM(status))) IN " + LIVE_STATUSES
                + " AND target_time < ? AND COALESCE(departure_time, DATEADD(hour, 2, target_time)) > ?",
                licensePlate, departureTime, targetTime)) > 0L;
    }

    public void updateTxnRef(int bookingId, String txnRef) {
        inTxVoid(em -> {
            Booking booking = em.find(Booking.class, bookingId);
            if (booking != null) {
                booking.setVnpayTxnRef(txnRef);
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
            booking.setStatus("canceled");
            booking.setCancellationReason(reason);
            if (booking.getSlotId() != null) {
                booking.getSlotId().setStatus("Empty");
            }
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
                    "SELECT DISTINCT b.booking_id FROM Booking b WHERE b.customer_id = ?1 "
                    + "OR (b.customer_id IS NULL AND LOWER(b.customer_email) = LOWER(?2)) "
                    + "OR (b.customer_id IS NULL AND EXISTS (SELECT 1 FROM Vehicle v WHERE v.customer_id = ?1 AND "
                    + String.format(NORM_PLATE, "v.license_plate") + " = " + String.format(NORM_PLATE, "b.license_plate") + "))",
                    customerId, email == null ? "" : email.trim());
            if (raw.isEmpty()) {
                return new ArrayList<Booking>();
            }
            List<Integer> ids = new ArrayList<Integer>(raw.size());
            for (Object[] r : raw) {
                ids.add(toNullableInt(r[0]));
            }
            return em.createQuery(
                    "SELECT DISTINCT b FROM Booking b JOIN FETCH b.slotId s JOIN FETCH s.areaId JOIN FETCH b.vehicleTypeId "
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
            if (booking == null || !"active".equalsIgnoreCase(booking.getStatus())) {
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
            if (slot == null || !("reserved".equalsIgnoreCase(slot.getStatus()) || "empty".equalsIgnoreCase(slot.getStatus()))) {
                return rollback(em, "SLOT_UNAVAILABLE", "The assigned slot is unavailable.");
            }
            booking.setStatus("occupied");
            slot.setStatus("Occupied");
            if (booking.getDepartureTime() != null) {
                nativeUpdate(em, "UPDATE dbo.Ticket SET expected_check_out_at = ? WHERE booking_id = ?",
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
            if (booking == null || !("occupied".equalsIgnoreCase(booking.getStatus())
                    || "active".equalsIgnoreCase(booking.getStatus()))) {
                return rollback(em, "BOOKING_NOT_RELOCATABLE", "Booking is not in a relocatable state.");
            }
            if (destination == null || !"empty".equalsIgnoreCase(destination.getStatus())
                    || Boolean.FALSE.equals(destination.getIsActive())) {
                return rollback(em, "SLOT_UNAVAILABLE", "The destination slot is unavailable.");
            }
            Date winStart = booking.getTargetTime() != null ? booking.getTargetTime() : new Date();
            Date winEnd = booking.getDepartureTime() != null ? booking.getDepartureTime() : new Date(System.currentTimeMillis() + 2 * 3600_000L);
            if (toInt(nativeScalar(em,
                    "SELECT COUNT(1) FROM dbo.Booking b WHERE b.slot_id = ?1 AND b.booking_id <> ?2 "
                    + "AND LOWER(LTRIM(RTRIM(b.status))) IN " + LIVE_STATUSES
                    + " AND b.target_time < ?3 AND COALESCE(b.departure_time, DATEADD(hour, 2, b.target_time)) > ?4",
                    newSlotId, bookingId, winEnd, winStart)) > 0) {
                return rollback(em, "SLOT_CONFLICT", "The destination slot has an overlapping reservation during this session.");
            }
            if (vehicleTypeId != null) {
                Vehicletype vehicleType = em.find(Vehicletype.class, vehicleTypeId);
                if (vehicleType == null) {
                    return rollback(em, "INVALID_VEHICLE_TYPE", "The selected vehicle type is invalid.");
                }
                booking.setVehicleTypeId(vehicleType);
            }
            boolean wasOccupied = "occupied".equalsIgnoreCase(booking.getStatus());
            Parkingslot oldSlot = booking.getSlotId();
            String oldSlotCode = oldSlot == null ? "" : oldSlot.getSlotCode();
            if (oldSlot != null) {
                String oldStatus = oldSlot.getStatus();
                if ((wasOccupied && "occupied".equalsIgnoreCase(oldStatus))
                        || (!wasOccupied && "reserved".equalsIgnoreCase(oldStatus))) {
                    oldSlot.setStatus("Empty");
                }
            }
            destination.setStatus(wasOccupied ? "Occupied" : "Reserved");
            booking.setSlotId(destination);
            booking.setEditReason(reason);
            insertRelocateParkingLog(em, bookingId, staffId, reason);
            return BookingOperationResult.success("Vehicle relocated successfully.", booking, oldSlotCode);
        });
    }

    private static void insertRelocateParkingLog(EntityManager em, int bookingId, Integer staffId, String reason) {
        if (staffId == null) return;
        try {
            nativeUpdate(em,
                    "INSERT INTO dbo.Parking_log (ticket_id, staff_id, action, action_time, note) "
                    + "SELECT TOP 1 t.ticket_id, ?1, 'RELOCATE', SYSDATETIME(), ?2 "
                    + "FROM dbo.Ticket t WHERE t.booking_id = ?3 ORDER BY t.ticket_id DESC",
                    staffId, reason == null ? "" : reason, bookingId);
        } catch (RuntimeException ignored) {
        }
    }

    public BookingOperationResult approve(Integer bookingId) {
        return inTx(em -> {
            Booking booking = em.find(Booking.class, bookingId);
            if (booking == null || !"pending-approval".equalsIgnoreCase(booking.getStatus())) {
                return rollback(em, "BOOKING_NOT_PENDING", "Booking is not awaiting approval.");
            }
            Parkingslot slot = booking.getSlotId();
            if (slot == null || !"empty".equalsIgnoreCase(slot.getStatus())) {
                return rollback(em, "SLOT_UNAVAILABLE", "The assigned slot is unavailable.");
            }
            booking.setStatus("active");
            slot.setStatus("Reserved");
            return BookingOperationResult.success("Booking approved and reserved.", booking, null);
        });
    }

    public BookingOperationResult changeLicensePlate(Integer bookingId, String licensePlate, String reason) {
        return inTx(em -> {
            Booking booking = em.find(Booking.class, bookingId);
            if (booking == null || !"active".equalsIgnoreCase(booking.getStatus())) {
                return rollback(em, "BOOKING_NOT_ACTIVE", "Booking is not active and cannot change vehicle.");
            }
            if (licensePlate.equalsIgnoreCase(booking.getLicensePlate())) {
                return rollback(em, "UNCHANGED", "New license plate must differ from the registered plate.");
            }
            booking.setLicensePlate(licensePlate);
            booking.setEditReason(reason);
            return BookingOperationResult.success("License plate updated.", booking, null);
        });
    }

    public BookingOperationResult changeVehicleType(Integer bookingId, String vehicleTypeName, String reason) {
        return inTx(em -> {
            Booking booking = em.find(Booking.class, bookingId);
            List<Vehicletype> types = em.createQuery(SQLCommands.VEHICLE_TYPE_BY_NAME, Vehicletype.class)
                    .setParameter("typeName", vehicleTypeName).getResultList();
            if (booking == null || !"active".equalsIgnoreCase(booking.getStatus())) {
                return rollback(em, "BOOKING_NOT_ACTIVE", "Booking is not active and cannot change vehicle type.");
            }
            if (types.isEmpty()) {
                return rollback(em, "VEHICLE_TYPE_NOT_FOUND", "The requested vehicle type does not exist.");
            }
            Vehicletype oldType = booking.getVehicleTypeId();
            booking.setVehicleTypeId(types.get(0));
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
            booking.setStatus("cancelled");
            booking.setCancellationReason(reason);
            if (booking.getSlotId() != null && "reserved".equalsIgnoreCase(booking.getSlotId().getStatus())) {
                booking.getSlotId().setStatus("Empty");
            }
            return BookingOperationResult.success("Booking cancelled successfully.", booking, null);
        });
    }

    public BookingOperationResult customerCancel(Integer bookingId, double refundPercentage) {
        return inTx(em -> {
            Booking booking = em.find(Booking.class, bookingId);
            if (booking == null || !isCancellable(booking.getStatus())) {
                return rollback(em, "BOOKING_NOT_CANCELLABLE", "Booking is not cancellable.");
            }
            booking.setStatus("cancelled");
            booking.setCancellationReason("Customer self-cancellation");
            em.createQuery(SQLCommands.CANCEL_UNUSED_TICKETS_FOR_BOOKING)
                    .setParameter("bookingId", bookingId).executeUpdate();
            releaseExpiredBookingSlot(em, booking);

            BigDecimal originalAmount = BigDecimal.ZERO;
            BigDecimal refundAmount = BigDecimal.ZERO;
            BigDecimal retainedAmount = BigDecimal.ZERO;
            String refundStatus = "not_applicable";
            int effectiveRefundPercentage = 0;

            Ticket ticket = queryFirst(em, "SELECT t FROM Ticket t WHERE t.bookingId = ?1 ORDER BY t.ticketId DESC",
                    Ticket.class, bookingId);
            if (ticket != null && ticket.getPayment() != null) {
                Payment payment = ticket.getPayment();
                originalAmount = payment.getFinalAmount() == null ? BigDecimal.ZERO : payment.getFinalAmount();
                if (ParkingExceptionPolicy.isVnpayMethod(booking.getPaymentMethod())
                        && ParkingExceptionPolicy.isCheckoutPaymentSettled(payment.getStatus())
                        && originalAmount.compareTo(BigDecimal.ZERO) > 0) {
                    refundAmount = originalAmount.multiply(BigDecimal.valueOf(refundPercentage))
                            .setScale(2, RoundingMode.HALF_UP);
                    if (refundAmount.compareTo(BigDecimal.ZERO) > 0) {
                        retainedAmount = originalAmount.subtract(refundAmount).setScale(2, RoundingMode.HALF_UP);
                        refundStatus = "pending_review";
                        effectiveRefundPercentage = (int) Math.round(refundPercentage * 100);
                        int pctDisplay = (int) (refundPercentage * 100);

                        payment.setFinalAmount(retainedAmount);
                        payment.setNote((payment.getNote() == null ? "" : payment.getNote() + " | ")
                                + "Customer cancelled with " + pctDisplay + "% refund. Refunded: "
                                + refundAmount + " VND. Retained: " + retainedAmount + " VND.");

                        Refundexception ex = new Refundexception();
                        ex.setBookingId(booking);
                        ex.setTicketId(ticket);
                        ex.setPaymentId(payment);
                        ex.setCustomerName(booking.getCustomerName());
                        ex.setCustomerEmail(booking.getCustomerEmail());
                        ex.setLicensePlate(booking.getLicensePlate());
                        ex.setPaymentMethod(booking.getPaymentMethod());
                        ex.setOriginalAmount(originalAmount);
                        ex.setRefundAmount(refundAmount);
                        ex.setRefundReason("Customer refunded before arrival time (" + pctDisplay + "% refund)");
                        ex.setExceptionType("customer_cancellation");
                        ex.setStatus("pending_review");
                        ex.setRetryCount(0);
                        ex.setCreatedAt(new Date());
                        ex.setUpdatedAt(new Date());
                        ex.setExceptionCategory("refund");
                        ex.setTitle("Refund of booking #" + bookingId);
                        ex.setDescription("Customer cancelled booking #" + bookingId + " before arrival with " + pctDisplay + "% refund.");
                        ex.setPriority("medium");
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
        Refundexception row = queryFirst(
                "SELECT r FROM Refundexception r WHERE r.bookingId.bookingId = ?1 "
                + "AND r.exceptionType = 'customer_cancellation' ORDER BY r.createdAt DESC",
                Refundexception.class, bookingId);
        if (row == null) return null;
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
            Parkingslot oldSlot = booking.getSlotId();
            booking.setCustomerName(customerName);
            booking.setCustomerEmail(customerEmail);
            booking.setLicensePlate(licensePlate);
            booking.setVehicleTypeId(type);
            booking.setSlotId(slot);
            booking.setTargetTime(targetTime);
            booking.setDepartureTime(departureTime);
            booking.setEditReason(reason);
            if ("active".equalsIgnoreCase(booking.getStatus())) {
                if (oldSlot != null && !oldSlot.equals(slot) && "reserved".equalsIgnoreCase(oldSlot.getStatus())) {
                    oldSlot.setStatus("Empty");
                }
                slot.setStatus("Reserved");
            }
            return BookingOperationResult.success("Booking updated successfully.", booking, null);
        });
    }

    public BookingOperationResult removeCompletedBooking(Integer bookingId) {
        return inTx(em -> {
            Booking booking = em.find(Booking.class, bookingId);
            if (booking == null || !("completed".equalsIgnoreCase(booking.getStatus())
                    || "cancelled".equalsIgnoreCase(booking.getStatus())
                    || "canceled".equalsIgnoreCase(booking.getStatus())
                    || "expired".equalsIgnoreCase(booking.getStatus()))) {
                return rollback(em, "BOOKING_NOT_REMOVABLE", "Only completed, cancelled, or expired bookings can be removed.");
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
                booking.setStatus("expired");
                booking.setCancellationReason(reason);
                em.createQuery(SQLCommands.CANCEL_UNUSED_TICKETS_FOR_BOOKING)
                        .setParameter("bookingId", booking.getBookingId()).executeUpdate();
                releaseExpiredBookingSlot(em, booking);
            }
            return candidates.size();
        });
    }

    public int markOverstayBookings() {
        return nativeUpdate(
                "UPDATE b SET overstay_minutes = DATEDIFF(minute, COALESCE(t.expected_check_out_at, b.departure_time), GETDATE()), "
                + "overstay_penalty = 0 "
                + "FROM dbo.Booking b JOIN dbo.Ticket t ON t.booking_id = b.booking_id "
                + "WHERE LOWER(LTRIM(RTRIM(b.status))) = 'occupied' "
                + "AND LOWER(LTRIM(RTRIM(t.status))) IN ('active', 'checked_in') "
                + "AND COALESCE(t.expected_check_out_at, b.departure_time) < GETDATE() "
                + "AND (b.overstay_minutes = 0 OR DATEDIFF(minute, COALESCE(t.expected_check_out_at, b.departure_time), GETDATE()) > b.overstay_minutes)");
    }

    private void releaseExpiredBookingSlot(EntityManager em, Booking booking) {
        Parkingslot slot = booking.getSlotId();
        if (slot == null || !"reserved".equalsIgnoreCase(slot.getStatus())) {
            return;
        }
        if (toInt(nativeScalar(em,
                "SELECT COUNT(1) FROM dbo.Booking WHERE slot_id = ?1 AND booking_id <> ?2 "
                + "AND LOWER(LTRIM(RTRIM(status))) IN " + LIVE_STATUSES
                + " AND target_time <= DATEADD(minute, 30, GETDATE())",
                slot.getSlotId(), booking.getBookingId())) == 0) {
            slot.setStatus("Empty");
        }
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
        return "active".equalsIgnoreCase(status) || "confirmed".equalsIgnoreCase(status)
                || "pending-approval".equalsIgnoreCase(status) || "needs-review".equalsIgnoreCase(status);
    }

    private static boolean isReschedulable(String status) {
        return "active".equalsIgnoreCase(status) || "pending-approval".equalsIgnoreCase(status);
    }

    public BookingOperationResult rescheduleBooking(int oldBookingId, int newSlotId,
            Date newTargetTime, Date newDepartureTime, String reason) {
        return inTx(em -> {
            Booking old = em.find(Booking.class, oldBookingId);
            if (old == null || !isReschedulable(old.getStatus())) {
                return rollback(em, "BOOKING_NOT_RESCHEDULABLE", "Booking is not eligible for reschedule.");
            }
            int bufferMinutes = Math.max(0, configInt("BOOKING_TURNAROUND_BUFFER_MINUTES", 5));
            if (toLong(nativeScalar(em,
                    "SELECT COUNT(1) FROM dbo.Booking WITH (UPDLOCK, HOLDLOCK) WHERE slot_id = ? AND booking_id <> ? "
                    + "AND LOWER(LTRIM(RTRIM(status))) IN " + LIVE_STATUSES
                    + " AND target_time < DATEADD(minute, ?, ?) "
                    + "AND DATEADD(minute, -?, ?) < COALESCE(departure_time, DATEADD(hour, 2, target_time))",
                    newSlotId, oldBookingId, bufferMinutes, newDepartureTime, bufferMinutes, newTargetTime)) > 0L) {
                return rollback(em, "SLOT_CONFLICT", "The new time conflicts with an existing booking on this slot.");
            }

            old.setStatus("canceled");
            old.setCancellationReason("Rescheduled: " + (reason != null ? reason : ""));
            if (old.getSlotId() != null && "Reserved".equalsIgnoreCase(old.getSlotId().getStatus())) {
                old.getSlotId().setStatus("Empty");
            }

            Booking neu = new Booking();
            neu.setCustomerName(old.getCustomerName());
            neu.setCustomerEmail(old.getCustomerEmail());
            neu.setLicensePlate(old.getLicensePlate());
            neu.setVehicleTypeId(old.getVehicleTypeId());
            neu.setSlotId(newSlotId == old.getSlotId().getSlotId() ? old.getSlotId() : em.find(Parkingslot.class, newSlotId));
            neu.setTargetTime(newTargetTime);
            neu.setDepartureTime(newDepartureTime);
            neu.setCreatedAt(new Date());
            neu.setStatus("active");
            neu.setPaymentMethod(old.getPaymentMethod());
            neu.setSourceType(old.getSourceType() != null ? old.getSourceType() : "CUSTOMER");
            neu.setRescheduledFromId(oldBookingId);
            if (old.getCustomer() != null) {
                neu.setCustomer(old.getCustomer());
            }
            neu.setRefundexceptionList(new ArrayList<Refundexception>());
            em.persist(neu);
            return BookingOperationResult.success(
                    "Booking rescheduled successfully. New booking: " + neu.getBookingId(), neu, null);
        });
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
