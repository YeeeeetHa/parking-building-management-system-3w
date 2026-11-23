package constants;

/**
 * Centralized repository for all JPQL / native PostgreSQL query strings used across
 * the application.
 */
public final class SQLCommands {

    private SQLCommands() {
    }

    // =========================================================================
    // SlotSummaryController  (GET /api/v1/public/slots/summary)
    // =========================================================================

    public static final String SLOT_SUMMARY_TOTALS =
        "SELECT COUNT(DISTINCT s.slot_id), "
        + "COUNT(DISTINCT CASE WHEN UPPER(BTRIM(s.status)) = 'OCCUPIED' OR occ.ticket_id IS NOT NULL THEN s.slot_id END), "
        + "COUNT(DISTINCT CASE WHEN resv.booking_id IS NOT NULL AND occ.ticket_id IS NULL AND UPPER(BTRIM(s.status)) = 'EMPTY' THEN s.slot_id END) "
        + "FROM parking_slot s "
        + "LEFT JOIN ("
        + "  SELECT DISTINCT b.slot_id AS slot_id, t.ticket_id AS ticket_id "
        + "  FROM ticket t JOIN booking b ON t.booking_id = b.booking_id "
        + "  WHERE t.entry_time IS NOT NULL AND t.check_out_time IS NULL "
        + "    AND UPPER(BTRIM(COALESCE(t.status, ''))) NOT IN ('CANCELLED', 'LOST_CARD')"
        + ") occ ON occ.slot_id = s.slot_id "
        + "LEFT JOIN ("
        + "  SELECT DISTINCT b.slot_id AS slot_id, b.booking_id AS booking_id "
        + "  FROM booking b "
        + "  WHERE UPPER(BTRIM(b.status)) IN ('ACTIVE', 'PENDING_APPROVAL', 'NEEDS_REVIEW', 'CHECKED_IN') "
        + "    AND b.target_time >= LOCALTIMESTAMP(0) - INTERVAL '120 minutes' "
        + "    AND b.target_time <= LOCALTIMESTAMP(0) + INTERVAL '24 hours' "
        + "    AND NOT EXISTS (SELECT 1 FROM ticket tk "
        + "        WHERE tk.booking_id = b.booking_id AND tk.check_out_time IS NOT NULL)"
        + ") resv ON resv.slot_id = s.slot_id "
        + "WHERE UPPER(BTRIM(COALESCE(s.status, ''))) <> 'DISABLED'";

    public static final String SLOT_SUMMARY_ZONE_BREAKDOWN =
        "SELECT a.area_code, COUNT(DISTINCT s.slot_id), "
        + "COUNT(DISTINCT CASE WHEN UPPER(BTRIM(s.status)) = 'OCCUPIED' OR occ.ticket_id IS NOT NULL THEN s.slot_id END) "
        + "FROM parking_slot s "
        + "JOIN parking_area a ON s.area_id = a.area_id "
        + "LEFT JOIN ("
        + "  SELECT DISTINCT b.slot_id AS slot_id, t.ticket_id AS ticket_id "
        + "  FROM ticket t JOIN booking b ON t.booking_id = b.booking_id "
        + "  WHERE t.entry_time IS NOT NULL AND t.check_out_time IS NULL "
        + "    AND UPPER(BTRIM(COALESCE(t.status, ''))) NOT IN ('CANCELLED', 'LOST_CARD')"
        + ") occ ON occ.slot_id = s.slot_id "
        + "WHERE UPPER(BTRIM(COALESCE(s.status, ''))) <> 'DISABLED' "
        + "GROUP BY a.area_code "
        + "ORDER BY a.area_code";

    // =========================================================================
    // BookingController  (/api/v1/bookings, /api/v1/bookings/*)
    // =========================================================================

    public static final String BOOKING_LEDGER =
        "SELECT DISTINCT b FROM Booking b "
        + "JOIN FETCH b.slotId s JOIN FETCH s.areaId "
        + "JOIN FETCH b.customer JOIN FETCH b.vehicle v JOIN FETCH v.vehicleTypeId "
        + "ORDER BY b.targetTime DESC";

    public static final String BOOKING_TRACKING =
        "SELECT DISTINCT b FROM Booking b "
        + "JOIN FETCH b.slotId s JOIN FETCH s.areaId "
        + "JOIN FETCH b.customer c JOIN FETCH b.vehicle v JOIN FETCH v.vehicleTypeId "
        + "WHERE LOWER(c.email) = LOWER(:query) "
        + "OR LOWER(v.licensePlate) = LOWER(:query) "
        + "ORDER BY b.targetTime DESC";

    public static final String BOOKING_DETAILS =
        "SELECT b FROM Booking b JOIN FETCH b.slotId s JOIN FETCH s.areaId "
        + "JOIN FETCH b.customer JOIN FETCH b.vehicle v JOIN FETCH v.vehicleTypeId "
        + "WHERE b.bookingId = :bookingId";

    public static final String BOOKING_SLOT_CONFLICT =
        "SELECT COUNT(b) FROM Booking b WHERE b.slotId.slotId = :slotId "
        + "AND b.bookingId <> :bookingId "
        + "AND ( (UPPER(b.status) IN ('ACTIVE', 'CHECKED_IN', 'PENDING_APPROVAL', 'NEEDS_REVIEW') "
        + "AND b.targetTime < :departureTime "
        + "AND (b.departureTime IS NULL OR b.departureTime > :targetTime)) "
        + "OR EXISTS (SELECT t FROM Ticket t WHERE t.booking.bookingId = b.bookingId "
        + "AND t.entryTime IS NOT NULL AND t.checkOutTime IS NULL "
        + "AND UPPER(t.status) NOT IN ('CANCELLED', 'LOST_CARD')) )";

    public static final String VEHICLE_TYPE_BY_NAME =
        "SELECT v FROM Vehicletype v WHERE LOWER(v.typeName) = LOWER(:typeName)";

    public static final String INSERT_BOOKING_AUDIT =
        "INSERT INTO audit_log (staff_id, action, target_type, target_id, detail) "
        + "VALUES (?1, ?2, ?3, ?4, ?5)";

    // =========================================================================
    // BookingExpirationScheduler  (ServletContextListener)
    // =========================================================================

    public static final String BOOKING_NO_SHOW_CANDIDATES =
        "SELECT b FROM Booking b WHERE UPPER(b.status) = 'ACTIVE' "
        + "AND b.targetTime < :cutoff "
        + "AND NOT EXISTS (SELECT t FROM Ticket t WHERE t.booking.bookingId = b.bookingId "
        + "AND t.entryTime IS NOT NULL)";

    public static final String CANCEL_UNUSED_TICKETS_FOR_BOOKING =
        "UPDATE Ticket t SET t.status = 'CANCELLED' WHERE t.booking.bookingId = :bookingId "
        + "AND t.entryTime IS NULL AND UPPER(t.status) = 'ACTIVE'";

    // =========================================================================
    // ParkingslotJpaController
    // =========================================================================

    public static final String SLOT_STATUS_ALL =
        "SELECT s.slotCode, s.status FROM Parkingslot s ORDER BY s.slotCode";

    // =========================================================================
    // ForgotPasswordController  (POST /api/v1/auth/staff/forgot-password)
    // =========================================================================

    public static final String ACTIVE_STAFF_BY_EMAIL =
        "SELECT s FROM Staff s WHERE LOWER(s.email) = LOWER(:email) "
        + "AND UPPER(s.status) = 'ACTIVE'";

    public static final String ACTIVE_STAFF_BY_NAME_AND_EMAIL =
        "SELECT s FROM Staff s WHERE LOWER(s.name) = LOWER(:name) "
        + "AND LOWER(s.email) = LOWER(:email) "
        + "AND UPPER(s.status) = 'ACTIVE'";

    // =========================================================================
    // SlotOperationalStateController  (GET /api/v1/slots/operational)
    // =========================================================================

    public static final String SLOT_OPERATIONAL_LIST =
        "SELECT s.slotId, s.slotCode, COALESCE(vt.typeName, avt.typeName), "
        + "CASE WHEN UPPER(s.status) = 'EMPTY' THEN 'Empty' ELSE s.status END AS status, "
        + "a.areaCode, "
        + "CASE WHEN EXISTS ("
        + "    SELECT 1 FROM Booking b "
        + "    WHERE b.slotId.slotId = s.slotId "
        + "    AND UPPER(b.status) IN ('ACTIVE', 'CHECKED_IN')"
        + ") THEN 1 ELSE 0 END AS hasLiveBooking, "
        + "(SELECT c2.email FROM Booking b2 JOIN b2.customer c2 "
        + " WHERE b2.slotId.slotId = s.slotId "
        + " AND UPPER(b2.status) IN ('ACTIVE', 'CHECKED_IN') "
        + " AND b2.bookingId = (SELECT MAX(b3.bookingId) FROM Booking b3 "
        + "   WHERE b3.slotId.slotId = s.slotId "
        + "   AND UPPER(b3.status) IN ('ACTIVE', 'CHECKED_IN'))) AS customerEmail "
        + "FROM Parkingslot s "
        + "JOIN s.areaId a "
        + "LEFT JOIN s.vehicleTypeId vt "
        + "LEFT JOIN a.vehicleType avt "
        + "ORDER BY a.areaCode, s.slotCode";

    public static final String LIVE_BOOKING_BY_SLOT =
        "SELECT b FROM Booking b "
        + "JOIN FETCH b.slotId s "
        + "JOIN FETCH s.areaId "
        + "JOIN FETCH b.customer "
        + "JOIN FETCH b.vehicle v JOIN FETCH v.vehicleTypeId "
        + "WHERE b.slotId.slotId = :slotId "
        + "AND UPPER(b.status) IN ('ACTIVE', 'CHECKED_IN') "
        + "ORDER BY b.bookingId DESC";

    // =========================================================================
    // StaffManagementController  (/api/v1/staff, /api/v1/staff/*)
    // =========================================================================

    public static final String STAFF_LIST_ALL =
        "SELECT s FROM Staff s ORDER BY s.staffId";

    public static final String STAFF_COUNT_BY_NAME_OR_EMAIL =
        "SELECT COUNT(s) FROM Staff s "
        + "WHERE (LOWER(s.name) = LOWER(:name) OR LOWER(s.email) = LOWER(:email))";

    public static final String STAFF_COUNT_BY_NAME_OR_EMAIL_EXCLUDING =
        "SELECT COUNT(s) FROM Staff s "
        + "WHERE (LOWER(s.name) = LOWER(:name) OR LOWER(s.email) = LOWER(:email)) "
        + "AND s.staffId <> :excludeId";

    // =========================================================================
    // LoginAPIController  (POST /api/v1/auth/staff/login)
    // =========================================================================

    public static final String STAFF_LOGIN_CANDIDATES =
        "SELECT s FROM Staff s WHERE LOWER(s.name) = LOWER(:input) "
        + "OR LOWER(s.email) = LOWER(:input) "
        + "OR s.phone = :input";

    // =========================================================================
    // VehicleTrackingController  (GET /api/v1/vehicles/active)
    // =========================================================================

    public static final String VEHICLE_TRACKING_ACTIVE_LIST =
        "SELECT t.ticket_id, b.booking_id, c.name AS customer_name, "
        + "v.license_plate, vt.type_name AS vehicle_type, s.slot_code, "
        + "t.entry_time, t.check_out_time, t.status AS ticket_status, b.status AS booking_status, "
        + "staff_in.name AS check_in_staff, staff_out.name AS check_out_staff, "
        + "last_log.action AS latest_action, last_log.action_time AS latest_action_time, "
        + "last_staff.name AS latest_action_staff, c.email AS customer_email, "
        + "CASE WHEN UPPER(COALESCE(c.account_type, 'GUEST')) = 'REGISTERED' THEN 'ACCOUNT' ELSE 'GUEST' END AS customer_type, "
        + "mismatch_log.note AS mismatch_note "
        + "FROM ticket t "
        + "LEFT JOIN booking b ON t.booking_id = b.booking_id "
        + "LEFT JOIN vehicle v ON v.vehicle_id = COALESCE(t.vehicle_id, b.vehicle_id) "
        + "LEFT JOIN customer c ON c.customer_id = COALESCE(b.customer_id, v.customer_id) "
        + "LEFT JOIN vehicle_type vt ON vt.vehicle_type_id = v.vehicle_type_id "
        + "LEFT JOIN parking_slot s ON s.slot_id = b.slot_id "
        + "LEFT JOIN staff staff_in ON t.check_in_by_staff_id = staff_in.staff_id "
        + "LEFT JOIN staff staff_out ON t.check_out_by_staff_id = staff_out.staff_id "
        + "LEFT JOIN LATERAL ( "
        + "    SELECT pl.action, pl.action_time, pl.staff_id "
        + "    FROM parking_log pl "
        + "    WHERE pl.ticket_id = t.ticket_id "
        + "    ORDER BY pl.action_time DESC, pl.log_id DESC "
        + "    LIMIT 1 "
        + ") last_log ON TRUE "
        + "LEFT JOIN LATERAL ( "
        + "    SELECT pl.note "
        + "    FROM parking_log pl "
        + "    WHERE pl.ticket_id = t.ticket_id AND pl.action = 'SLOT_MISMATCH' "
        + "    ORDER BY pl.action_time DESC, pl.log_id DESC "
        + "    LIMIT 1 "
        + ") mismatch_log ON TRUE "
        + "LEFT JOIN staff last_staff ON last_log.staff_id = last_staff.staff_id "
        + "WHERE t.entry_time IS NOT NULL "
        + "   OR t.check_out_time IS NOT NULL "
        + "   OR EXISTS (SELECT 1 FROM parking_log pl WHERE pl.ticket_id = t.ticket_id) "
        + "ORDER BY COALESCE(last_log.action_time, t.check_out_time, t.entry_time) DESC, t.ticket_id DESC "
        + "LIMIT 100";

    // =========================================================================
    // Finance, Config & Report controllers
    // =========================================================================

    public static final String PRICING_RULE_LIST =
        "SELECT p FROM Pricingrules p JOIN FETCH p.vehicleTypeId "
        + "ORDER BY p.vehicleTypeId.vehicleTypeId, p.ruleId";

    public static final String PRICING_RULE_LIST_ACTIVE =
        "SELECT p FROM Pricingrules p JOIN FETCH p.vehicleTypeId "
        + "WHERE p.isActive = TRUE "
        + "ORDER BY p.vehicleTypeId.vehicleTypeId, p.ruleId";

    public static final String PRICING_RULE_APPLICABLE =
        "SELECT p FROM Pricingrules p WHERE p.vehicleTypeId.vehicleTypeId = :vehicleTypeId "
        + "AND p.isActive = TRUE AND :effectiveDate BETWEEN p.effectiveFrom AND p.effectiveTo "
        + "ORDER BY p.ruleId DESC";

    public static final String SYSTEM_CONFIG_LIST =
        "SELECT s FROM SystemConfig s ORDER BY s.configKey";

    public static final String AUDIT_FOR_TARGET =
        "SELECT a FROM Auditlog a WHERE a.targetType = :targetType AND a.targetId = :targetId "
        + "ORDER BY a.createdAt";

    public static final String PAYMENT_BOOKING_BY_TXN_REF =
        "SELECT b FROM Booking b JOIN FETCH b.slotId s JOIN FETCH s.areaId "
        + "JOIN FETCH b.customer JOIN FETCH b.vehicle v JOIN FETCH v.vehicleTypeId "
        + "WHERE EXISTS (SELECT p FROM Payment p WHERE (p.booking.bookingId = b.bookingId OR p.ticket.booking.bookingId = b.bookingId) AND p.vnpayTxnRef = :txnRef)";

    // =========================================================================
    // Payment controllers  (/api/v1/public/bookings/*, /api/v1/callbacks/vnpay/bookings)
    // =========================================================================

    public static final String PAYMENT_TICKET_BY_BOOKING_NATIVE =
        "SELECT t.ticket_id, t.booking_id, t.qr_code, t.status, s.slot_code "
        + "FROM ticket t JOIN booking b ON t.booking_id = b.booking_id "
        + "JOIN parking_slot s ON b.slot_id = s.slot_id "
        + "WHERE b.booking_id = ? ORDER BY t.ticket_id DESC LIMIT 1";

    public static final String PAYMENT_BOOKING_TICKET_SOURCE_NATIVE =
        "SELECT b.slot_id, s.slot_code, v.license_plate, b.vehicle_id "
        + "FROM booking b "
        + "JOIN parking_slot s ON s.slot_id = b.slot_id "
        + "JOIN vehicle v ON v.vehicle_id = b.vehicle_id "
        + "WHERE b.booking_id = ?";

    public static final String PAYMENT_INSERT_TICKET_NATIVE =
        "INSERT INTO ticket (booking_id, vehicle_id, qr_code, entry_time, check_out_time, status, ticket_type, note) "
        + "VALUES (?, ?, ?, NULL, NULL, 'ACTIVE', 'BOOKING', ?) RETURNING ticket_id";

    public static final String PAYMENT_INSERT_MONTHLY_PASS_TICKET_NATIVE =
        "INSERT INTO ticket (booking_id, vehicle_id, qr_code, entry_time, check_out_time, status, note, ticket_type, monthly_pass_id) "
        + "VALUES (?, ?, ?, NULL, NULL, 'ACTIVE', ?, 'MONTHLY_PASS', ?) RETURNING ticket_id";

    public static final String PAYMENT_ATTACH_MONTHLY_PASS_TICKET_NATIVE =
        "UPDATE ticket SET monthly_pass_id = ?, ticket_type = 'MONTHLY_PASS' WHERE ticket_id = ?";

    public static final String PAYMENT_TICKET_BY_TXN_REF_NATIVE =
        "SELECT t.ticket_id, b.booking_id, t.qr_code, t.status, s.slot_code "
        + "FROM ticket t JOIN booking b ON t.booking_id = b.booking_id "
        + "JOIN parking_slot s ON b.slot_id = s.slot_id "
        + "WHERE EXISTS (SELECT 1 FROM payment p WHERE (p.ticket_id = t.ticket_id OR p.booking_id = b.booking_id) AND p.vnpay_txn_ref = ?) "
        + "ORDER BY t.ticket_id DESC LIMIT 1";

    public static final String PAYMENT_MARK_STATUS_BY_BOOKING_NATIVE =
        "UPDATE payment SET status = ?, note = ? "
        + "WHERE booking_id = ? OR ticket_id IN (SELECT ticket_id FROM ticket WHERE booking_id = ?)";

    public static final String PAYMENT_METHOD_ID_BY_NAME_NATIVE =
        "SELECT payment_method_id FROM payment_method WHERE LOWER(method_name) = LOWER(?)";

    public static final String PAYMENT_INSERT_METHOD_NATIVE =
        "INSERT INTO payment_method (method_name, is_active) VALUES (?, TRUE) RETURNING payment_method_id";
}
