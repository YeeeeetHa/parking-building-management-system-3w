package constants;

/**
 * Centralized repository for all JPQL / native PostgreSQL query strings used across
 * the application.
 */
public final class SQLCommands {

    private SQLCommands() {
    }

    // =========================================================================
    // BookingController  (/api/v1/bookings, /api/v1/bookings/*)
    // =========================================================================

    public static final String BOOKING_LEDGER =
        "SELECT DISTINCT b FROM Booking b "
        + "JOIN FETCH b.customer JOIN FETCH b.vehicle v JOIN FETCH v.vehicleTypeId "
        + "ORDER BY b.targetTime DESC";

    public static final String BOOKING_TRACKING =
        "SELECT DISTINCT b FROM Booking b "
        + "JOIN FETCH b.customer c JOIN FETCH b.vehicle v JOIN FETCH v.vehicleTypeId "
        + "WHERE LOWER(c.email) = LOWER(:query) "
        + "OR LOWER(v.licensePlate) = LOWER(:query) "
        + "ORDER BY b.targetTime DESC";

    public static final String BOOKING_DETAILS =
        "SELECT b FROM Booking b "
        + "JOIN FETCH b.customer JOIN FETCH b.vehicle v JOIN FETCH v.vehicleTypeId "
        + "WHERE b.bookingId = :bookingId";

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
        + "v.license_plate, vt.type_name AS vehicle_type, "
        + "t.entry_time, t.check_out_time, t.status AS ticket_status, b.status AS booking_status, "
        + "staff_in.name AS check_in_staff, staff_out.name AS check_out_staff, "
        + "last_log.action AS latest_action, last_log.action_time AS latest_action_time, "
        + "last_staff.name AS latest_action_staff, c.email AS customer_email, "
        + "CASE WHEN UPPER(COALESCE(c.account_type, 'GUEST')) = 'REGISTERED' THEN 'ACCOUNT' ELSE 'GUEST' END AS customer_type "
        + "FROM ticket t "
        + "LEFT JOIN booking b ON t.booking_id = b.booking_id "
        + "LEFT JOIN vehicle v ON v.vehicle_id = COALESCE(t.vehicle_id, b.vehicle_id) "
        + "LEFT JOIN customer c ON c.customer_id = COALESCE(b.customer_id, v.customer_id) "
        + "LEFT JOIN vehicle_type vt ON vt.vehicle_type_id = v.vehicle_type_id "
        + "LEFT JOIN staff staff_in ON t.check_in_by_staff_id = staff_in.staff_id "
        + "LEFT JOIN staff staff_out ON t.check_out_by_staff_id = staff_out.staff_id "
        + "LEFT JOIN LATERAL ( "
        + "    SELECT pl.action, pl.action_time, pl.staff_id "
        + "    FROM parking_log pl "
        + "    WHERE pl.ticket_id = t.ticket_id "
        + "    ORDER BY pl.action_time DESC, pl.log_id DESC "
        + "    LIMIT 1 "
        + ") last_log ON TRUE "
        + "LEFT JOIN staff last_staff ON last_log.staff_id = last_staff.staff_id "
        + "WHERE t.entry_time IS NOT NULL "
        + "   OR t.check_out_time IS NOT NULL "
        + "   OR EXISTS (SELECT 1 FROM parking_log pl WHERE pl.ticket_id = t.ticket_id) "
        + "ORDER BY COALESCE(last_log.action_time, t.check_out_time, t.entry_time) DESC, t.ticket_id DESC "
        + "LIMIT 100";

    // =========================================================================
    // Config & Audit controllers
    // =========================================================================

    public static final String SYSTEM_CONFIG_LIST =
        "SELECT s FROM SystemConfig s ORDER BY s.configKey";

    public static final String AUDIT_FOR_TARGET =
        "SELECT a FROM Auditlog a WHERE a.targetType = :targetType AND a.targetId = :targetId "
        + "ORDER BY a.createdAt";

    // =========================================================================
    // Booking Ticket helpers
    // =========================================================================

    public static final String PAYMENT_TICKET_BY_BOOKING_NATIVE =
        "SELECT t.ticket_id, t.booking_id, t.qr_code, t.status "
        + "FROM ticket t JOIN booking b ON t.booking_id = b.booking_id "
        + "WHERE b.booking_id = ? ORDER BY t.ticket_id DESC LIMIT 1";

    public static final String PAYMENT_BOOKING_TICKET_SOURCE_NATIVE =
        "SELECT v.license_plate, b.vehicle_id "
        + "FROM booking b "
        + "JOIN vehicle v ON v.vehicle_id = b.vehicle_id "
        + "WHERE b.booking_id = ?";

    public static final String PAYMENT_INSERT_TICKET_NATIVE =
        "INSERT INTO ticket (booking_id, vehicle_id, qr_code, entry_time, check_out_time, status, ticket_type, note) "
        + "VALUES (?, ?, ?, NULL, NULL, 'ACTIVE', 'BOOKING', ?) RETURNING ticket_id";
}
