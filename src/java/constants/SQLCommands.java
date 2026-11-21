package constants;

/**
 * Centralized repository for all JPQL / native SQL query strings used across
 * the application.
 *
 * <p>Every query constant MUST be documented with:
 * <ul>
 *   <li>The controller or service that uses it</li>
 *   <li>A description of what data the query returns</li>
 * </ul>
 *
 * <p>Do <strong>not</strong> embed JPQL/SQL strings directly in controllers,
 * servlets, or filters.  Always reference a constant from this class and
 * call the corresponding DAO method in the relevant {@code *JpaController}.
 * </p>
 *
 * @author Walter Otter
 */
public final class SQLCommands {

    private SQLCommands() {
        // Utility class — prevent instantiation
    }

    // =========================================================================
    // SlotSummaryController  (GET /api/v1/public/slots/summary)
    // =========================================================================

    /**
     * <b>Controller:</b> {@code SlotSummaryController}
     * <br><b>DAO method:</b> {@code ParkingslotJpaController.getSlotSummaryTotals()}
     *
     * <p>Returns a single row with three columns, derived live from the booking /
     * ticket tables (the same source of truth as the customer booking slot map)
     * instead of the stale {@code Parking_slot.status} column:
     * <ol>
     *   <li>{@code COUNT(s)} — total active parking slots</li>
     *   <li>{@code occupied} — slots with a live open ticket (vehicle currently inside)</li>
     *   <li>{@code reserved} — slots with a live pre-booking within the next 24h
     *       (or already {@code Reserved}) and no vehicle checked in yet</li>
     * </ol>
     * Available slots are calculated in Java as {@code total - occupied - reserved}.
     * </p>
     */
    public static final String SLOT_SUMMARY_TOTALS =
        "SELECT COUNT(DISTINCT s.slot_id), "
        + "COUNT(DISTINCT CASE WHEN occ.ticket_id IS NOT NULL THEN s.slot_id END), "
        + "COUNT(DISTINCT CASE WHEN (UPPER(LTRIM(RTRIM(COALESCE(s.status, '')))) = 'RESERVED' "
        + "    OR resv.booking_id IS NOT NULL) AND occ.ticket_id IS NULL THEN s.slot_id END) "
        + "FROM dbo.Parking_slot s "
        + "LEFT JOIN ("
        + "  SELECT DISTINCT b.slot_id AS slot_id, t.ticket_id AS ticket_id "
        + "  FROM dbo.Ticket t JOIN dbo.Booking b ON t.booking_id = b.booking_id "
        + "  WHERE t.entry_time IS NOT NULL AND t.check_out_time IS NULL "
        + "    AND UPPER(LTRIM(RTRIM(COALESCE(t.status, '')))) NOT IN ('CANCELLED', 'EXPIRED')"
        + ") occ ON occ.slot_id = s.slot_id "
        + "LEFT JOIN ("
        + "  SELECT DISTINCT b.slot_id AS slot_id, b.booking_id AS booking_id "
        + "  FROM dbo.Booking b "
        + "  WHERE LOWER(LTRIM(RTRIM(b.status))) IN ('active', 'confirmed', 'occupied', 'pending-approval', 'needs-review') "
        + "    AND b.target_time >= DATEADD(minute, -120, GETDATE()) "
        + "    AND b.target_time <= DATEADD(hour, 24, GETDATE()) "
        + "    AND NOT EXISTS (SELECT 1 FROM dbo.Ticket tk "
        + "        WHERE tk.booking_id = b.booking_id AND tk.check_out_time IS NOT NULL)"
        + ") resv ON resv.slot_id = s.slot_id "
        + "WHERE COALESCE(s.is_active, 1) = 1 "
        + "  AND UPPER(LTRIM(RTRIM(COALESCE(s.status, '')))) <> 'REMOVED'";

    /**
     * <b>Controller:</b> {@code SlotSummaryController}
     * <br><b>DAO method:</b> {@code ParkingslotJpaController.getSlotZoneBreakdown()}
     *
     * <p>Returns one row per parking area/zone with three columns:
     * <ol>
     *   <li>{@code a.area_code} — the zone identifier string</li>
     *   <li>{@code COUNT(s)} — total slots in that zone</li>
     *   <li>{@code occupied} — slots in that zone with a live open ticket</li>
     * </ol>
     * </p>
     */
    public static final String SLOT_SUMMARY_ZONE_BREAKDOWN =
        "SELECT a.area_code, COUNT(DISTINCT s.slot_id), "
        + "COUNT(DISTINCT CASE WHEN occ.ticket_id IS NOT NULL THEN s.slot_id END) "
        + "FROM dbo.Parking_slot s "
        + "JOIN dbo.Parking_area a ON s.area_id = a.area_id "
        + "LEFT JOIN ("
        + "  SELECT DISTINCT b.slot_id AS slot_id, t.ticket_id AS ticket_id "
        + "  FROM dbo.Ticket t JOIN dbo.Booking b ON t.booking_id = b.booking_id "
        + "  WHERE t.entry_time IS NOT NULL AND t.check_out_time IS NULL "
        + "    AND UPPER(LTRIM(RTRIM(COALESCE(t.status, '')))) NOT IN ('CANCELLED', 'EXPIRED')"
        + ") occ ON occ.slot_id = s.slot_id "
        + "WHERE COALESCE(s.is_active, 1) = 1 "
        + "  AND UPPER(LTRIM(RTRIM(COALESCE(s.status, '')))) <> 'REMOVED' "
        + "GROUP BY a.area_code "
        + "ORDER BY a.area_code";

    // =========================================================================
    // BookingController  (/api/v1/bookings, /api/v1/bookings/*)
    // =========================================================================

    /**
     * <b>Controller:</b> {@code BookingController}
     * <br><b>DAO method:</b> {@code BookingJpaController.findBookingsForLedger()}
     *
     * <p>Returns every booking with its slot, parking area, and vehicle type
     * initialized for the staff booking ledger.</p>
     */
    public static final String BOOKING_LEDGER =
        "SELECT DISTINCT b FROM Booking b "
        + "JOIN FETCH b.slotId s JOIN FETCH s.areaId JOIN FETCH b.vehicleTypeId "
        + "ORDER BY b.targetTime DESC";

    /**
     * <b>Controller:</b> {@code BookingController}
     * <br><b>DAO method:</b> {@code BookingJpaController.findBookingsForTracking(String)}
     *
     * <p>Returns customer bookings matching an email address or license
     * plate, with display relations initialized.</p>
     */
    public static final String BOOKING_TRACKING =
        "SELECT DISTINCT b FROM Booking b "
        + "JOIN FETCH b.slotId s JOIN FETCH s.areaId JOIN FETCH b.vehicleTypeId "
        + "WHERE LOWER(b.customerEmail) = LOWER(:query) "
        + "OR LOWER(b.licensePlate) = LOWER(:query) "
        + "ORDER BY b.targetTime DESC";

    /**
     * <b>Controller:</b> {@code BookingController}
     * <br><b>DAO method:</b> {@code BookingJpaController.findBookingDetails(Integer)}
     *
     * <p>Returns one booking with its slot, parking area, and vehicle type
     * initialized for a response after a booking operation.</p>
     */
    public static final String BOOKING_DETAILS =
        "SELECT b FROM Booking b JOIN FETCH b.slotId s JOIN FETCH s.areaId "
        + "JOIN FETCH b.vehicleTypeId WHERE b.bookingId = :bookingId";

    /**
     * <b>Controller:</b> {@code BookingController}
     * <br><b>DAO method:</b> {@code BookingJpaController.hasSlotConflict(Integer, Integer, Date, Date)}
     *
     * <p>Returns the count of live bookings that overlap a proposed booking
     * interval for one parking slot.</p>
     */
    public static final String BOOKING_SLOT_CONFLICT =
        "SELECT COUNT(b) FROM Booking b WHERE b.slotId.slotId = :slotId "
        + "AND b.bookingId <> :bookingId "
        + "AND ( (LOWER(b.status) IN ('active', 'occupied', 'pending-approval', 'needs-review') "
        + "AND b.targetTime < :departureTime "
        + "AND (b.departureTime IS NULL OR b.departureTime > :targetTime)) "
        + "OR EXISTS (SELECT t FROM Ticket t WHERE t.bookingId = b.bookingId "
        + "AND t.entryTime IS NOT NULL AND t.checkOutTime IS NULL "
        + "AND UPPER(t.status) NOT IN ('CANCELLED','EXPIRED')) )";

    /**
     * <b>Controller:</b> {@code BookingController}
     * <br><b>DAO method:</b> {@code BookingJpaController.findVehicleTypeByName(String)}
     *
     * <p>Returns the vehicle type whose name matches the supplied staff value,
     * ignoring case.</p>
     */
    public static final String VEHICLE_TYPE_BY_NAME =
        "SELECT v FROM Vehicletype v WHERE LOWER(v.typeName) = LOWER(:typeName)";

    /**
     * <b>Controller:</b> {@code BookingController}
     * <br><b>DAO method:</b> {@code AuditlogJpaController.record(Integer, String, String, String, String)}
     *
     * <p>Creates an audit row for a booking operation. The database assigns the
     * audit identifier and timestamp.</p>
     */
    public static final String INSERT_BOOKING_AUDIT =
        "INSERT INTO dbo.Audit_log (staff_id, action, target_type, target_id, detail) "
        + "VALUES (?1, ?2, ?3, ?4, ?5)";

    // =========================================================================
    // BookingExpirationScheduler  (ServletContextListener)
    // =========================================================================

    /**
     * <b>Controller:</b> {@code BookingExpirationScheduler}
     * <br><b>DAO method:</b> {@code BookingJpaController.expireNoShowBookings(Date, String)}
     *
     * <p>Returns active bookings whose target time is before the configured
     * no-show cutoff and which have no checked-in ticket.</p>
     */
    public static final String BOOKING_NO_SHOW_CANDIDATES =
        "SELECT b FROM Booking b WHERE LOWER(b.status) = 'active' "
        + "AND b.targetTime < :cutoff "
        + "AND NOT EXISTS (SELECT t FROM Ticket t WHERE t.bookingId = b.bookingId "
        + "AND t.entryTime IS NOT NULL)";

    /**
     * <b>Controller:</b> {@code BookingExpirationScheduler}
     * <br><b>DAO method:</b> {@code BookingJpaController.expireNoShowBookings(Date, String)}
     *
     * <p>Cancels active, unused tickets associated with an expired booking.</p>
     */
    public static final String CANCEL_UNUSED_TICKETS_FOR_BOOKING =
        "UPDATE Ticket t SET t.status = 'CANCELLED' WHERE t.bookingId = :bookingId "
        + "AND t.entryTime IS NULL AND LOWER(t.status) = 'active'";

    // =========================================================================
    // ParkingslotJpaController  (SlotStatusController removed in v1; see SlotSummaryController)
    // =========================================================================

    /**
     * <b>Controller:</b> {@code ParkingslotJpaController (legacy; SlotStatusController removed)}
     * <br><b>DAO method:</b> {@code ParkingslotJpaController.getSlotStatuses()}
     *
     * <p>Returns every parking slot's code and current status, ordered by
     * slot code. Each row is {@code [slotCode (String), status (String)]}.</p>
     */
    public static final String SLOT_STATUS_ALL =
        "SELECT s.slotCode, s.status FROM Parkingslot s ORDER BY s.slotCode";

    // =========================================================================
    // ForgotPasswordController  (POST /api/v1/auth/staff/forgot-password)
    // =========================================================================

    /**
     * <b>Controller:</b> {@code ForgotPasswordController}
     * <br><b>DAO method:</b> {@code StaffJpaController.findActiveStaffByEmail(String)}
     *
     * <p>Returns an active staff account whose email matches the normalized
     * password-reset email address.</p>
     */
    public static final String ACTIVE_STAFF_BY_EMAIL =
        "SELECT s FROM Staff s WHERE LOWER(s.email) = LOWER(:email) "
        + "AND LOWER(s.status) = 'active'";

    /**
     * <b>Controller:</b> {@code ForgotPasswordController}
     * <br><b>DAO method:</b> {@code StaffJpaController.findActiveStaffByNameAndEmail(String, String)}
     *
     * <p>Returns an active staff account whose name and email match the normalized
     * input parameters.</p>
     */
    public static final String ACTIVE_STAFF_BY_NAME_AND_EMAIL =
        "SELECT s FROM Staff s WHERE LOWER(s.name) = LOWER(:name) "
        + "AND LOWER(s.email) = LOWER(:email) "
        + "AND LOWER(s.status) = 'active'";

    // =========================================================================
    // SlotOperationalStateController  (GET /api/v1/slots/operational)
    // =========================================================================

    /**
     * <b>Controller:</b> {@code SlotOperationalStateController}
     * <br><b>DAO method:</b> {@code ParkingslotJpaController.getSlotOperationalList()}
     *
     * <p>Returns every parking slot joined with its area, plus whether a live
     * booking exists and the associated customer email. Columns:
     * <ol>
     *   <li>{@code s.slotId} — slot primary key</li>
     *   <li>{@code s.slotCode} — human-readable slot code</li>
     *   <li>{@code s.slotType} — vehicle type the slot accommodates</li>
     *   <li>{@code s.status} — current slot status</li>
     *   <li>{@code a.areaCode} — parent parking area code</li>
     *   <li>{@code hasLiveBooking} — 1 if an active/occupied booking exists, 0 otherwise</li>
     *   <li>{@code customerEmail} — email of the most recent live booking, or null</li>
     * </ol>
     * </p>
     */
    public static final String SLOT_OPERATIONAL_LIST =
        "SELECT s.slotId, s.slotCode, s.slotType, "
        + "CASE WHEN UPPER(s.status) IN ('EMPTY', 'AVAILABLE') THEN 'Empty' ELSE s.status END AS status, "
        + "a.areaCode, "
        + "CASE WHEN EXISTS ("
        + "    SELECT 1 FROM Booking b "
        + "    WHERE b.slotId.slotId = s.slotId "
        + "    AND LOWER(b.status) IN ('active', 'occupied')"
        + ") THEN 1 ELSE 0 END AS hasLiveBooking, "
        + "(SELECT b2.customerEmail FROM Booking b2 "
        + " WHERE b2.slotId.slotId = s.slotId "
        + " AND LOWER(b2.status) IN ('active', 'occupied') "
        + " AND b2.bookingId = (SELECT MAX(b3.bookingId) FROM Booking b3 "
        + "   WHERE b3.slotId.slotId = s.slotId "
        + "   AND LOWER(b3.status) IN ('active', 'occupied'))) AS customerEmail "
        + "FROM Parkingslot s "
        + "JOIN s.areaId a "
        + "ORDER BY a.areaCode, s.slotCode";

    /**
     * <b>Controller:</b> {@code SlotOperationalStateController}
     * <br><b>DAO method:</b> {@code ParkingslotJpaController.findLiveBookingBySlot(Integer)}
     *
     * <p>Returns the most recent active or occupied booking for a given slot,
     * with its slot and area eagerly loaded.</p>
     */
    public static final String LIVE_BOOKING_BY_SLOT =
        "SELECT b FROM Booking b "
        + "JOIN FETCH b.slotId s "
        + "JOIN FETCH s.areaId "
        + "WHERE b.slotId.slotId = :slotId "
        + "AND LOWER(b.status) IN ('active', 'occupied') "
        + "ORDER BY b.bookingId DESC";

    // =========================================================================
    // StaffManagementController  (/api/v1/staff, /api/v1/staff/*)
    // =========================================================================

    /**
     * <b>Controller:</b> {@code StaffManagementController}
     * <br><b>DAO method:</b> {@code StaffJpaController.getAllStaff()}
     *
     * <p>Returns every staff member ordered by staff identifier.</p>
     */
    public static final String STAFF_LIST_ALL =
        "SELECT s FROM Staff s ORDER BY s.staffId";

    /**
     * <b>Controller:</b> {@code StaffManagementController}
     * <br><b>DAO method:</b> {@code StaffJpaController.staffExistsByNameOrEmail(String, String)}
     * <br><b>DAO method:</b> {@code StaffJpaController.staffExistsByNameOrEmailExcluding(String, String, Integer)}
     *
     * <p>Returns the count of staff members matching the given name or email,
     * optionally excluding a specific staff identifier (for update validation).
     * Uses named parameters {@code :name}, {@code :email}, and optionally
     * {@code :excludeId}.</p>
     */
    public static final String STAFF_COUNT_BY_NAME_OR_EMAIL =
        "SELECT COUNT(s) FROM Staff s "
        + "WHERE (LOWER(s.name) = LOWER(:name) OR LOWER(s.email) = LOWER(:email))";

    /**
     * <b>Controller:</b> {@code StaffManagementController}
     * <br><b>DAO method:</b> {@code StaffJpaController.staffExistsByNameOrEmailExcluding(String, String, Integer)}
     *
     * <p>Returns the count of staff members matching name or email,
     * excluding a specific staff identifier.</p>
     */
    public static final String STAFF_COUNT_BY_NAME_OR_EMAIL_EXCLUDING =
        "SELECT COUNT(s) FROM Staff s "
        + "WHERE (LOWER(s.name) = LOWER(:name) OR LOWER(s.email) = LOWER(:email)) "
        + "AND s.staffId <> :excludeId";

    // =========================================================================
    // LoginAPIController  (POST /api/v1/auth/staff/login)
    // =========================================================================

    /**
     * <b>Controller:</b> {@code LoginAPIController}
     * <br><b>DAO method:</b> {@code StaffJpaController.verifyCredentials(String, String)}
     * <br><b>DAO method:</b> {@code StaffJpaController.getStatusForValidCredentials(String, String)}
     *
     * <p>Returns candidate staff records whose display name (exact or without spaces)
     * or email matches the input parameter.</p>
     */
    public static final String STAFF_LOGIN_CANDIDATES =
        "SELECT s FROM Staff s WHERE LOWER(s.name) = LOWER(:input) "
        + "OR LOWER(s.email) = LOWER(:input) "
        + "OR s.phone = :input";

    // =========================================================================
    // VehicleTrackingController  (GET /api/v1/vehicles/active)
    // =========================================================================

    /**
     * <b>Controller:</b> {@code VehicleTrackingController}
     * <br><b>DAO method:</b> {@code TicketJpaController.getActiveVehicleTrackingList()}
     *
     * <p>Returns active vehicle tracking list for staff.</p>
     * <p>Join slot via {@code Booking.slot_id} only. {@code Ticket} has no {@code slot_id}
     * column — do not use {@code COALESCE(b.slot_id, t.slot_id)} (SQL Server error 207).</p>
     */
    public static final String VEHICLE_TRACKING_ACTIVE_LIST =
        "SELECT TOP 100 t.ticket_id, b.booking_id, b.customer_name, "
        + "b.license_plate, vt.type_name AS vehicle_type, s.slot_code, "
        + "t.entry_time, t.check_out_time, t.status AS ticket_status, b.status AS booking_status, "
        + "staff_in.name AS check_in_staff, staff_out.name AS check_out_staff, "
        + "last_log.action AS latest_action, last_log.action_time AS latest_action_time, "
        + "last_staff.name AS latest_action_staff, b.customer_email, "
        + "CASE WHEN b.customer_id IS NOT NULL THEN 'ACCOUNT' ELSE 'GUEST' END AS customer_type, "
        + "mismatch_log.note AS mismatch_note "
        + "FROM dbo.Ticket t "
        + "LEFT JOIN dbo.Booking b ON t.booking_id = b.booking_id OR t.note = 'BOOKING_ID=' + CAST(b.booking_id AS varchar(20)) "
        + "LEFT JOIN dbo.Vehicle v ON v.vehicle_id = t.vehicle_id "
        + "LEFT JOIN dbo.Vehicle_type vt ON vt.vehicle_type_id = COALESCE(b.vehicle_type_id, v.vehicle_type_id) "
        + "LEFT JOIN dbo.Parking_slot s ON s.slot_id = b.slot_id "
        + "LEFT JOIN dbo.Staff staff_in ON t.check_in_by = staff_in.staff_id "
        + "LEFT JOIN dbo.Staff staff_out ON t.check_out_by = staff_out.staff_id "
        + "OUTER APPLY ( "
        + "    SELECT TOP 1 pl.action, pl.action_time, pl.staff_id "
        + "    FROM dbo.Parking_log pl "
        + "    WHERE pl.ticket_id = t.ticket_id "
        + "    ORDER BY pl.action_time DESC, pl.log_id DESC "
        + ") last_log "
        + "OUTER APPLY ( "
        + "    SELECT TOP 1 pl.note "
        + "    FROM dbo.Parking_log pl "
        + "    WHERE pl.ticket_id = t.ticket_id AND pl.action = 'SLOT_MISMATCH' "
        + "    ORDER BY pl.action_time DESC, pl.log_id DESC "
        + ") mismatch_log "
        + "LEFT JOIN dbo.Staff last_staff ON last_log.staff_id = last_staff.staff_id "
        + "WHERE t.entry_time IS NOT NULL "
        + "   OR t.check_out_time IS NOT NULL "
        + "   OR EXISTS (SELECT 1 FROM dbo.Parking_log pl WHERE pl.ticket_id = t.ticket_id) "
        + "ORDER BY COALESCE(last_log.action_time, t.check_out_time, t.entry_time) DESC, t.ticket_id DESC";

    // =========================================================================
    // Finance, Config & Report controllers
    // =========================================================================

    /**
     * <b>Controller:</b> {@code PricingRuleController}
     * <br><b>DAO method:</b> {@code PricingrulesJpaController.listForAdmin()}
     *
     * <p>Lists pricing rules with vehicle type relation initialized.</p>
     */
    public static final String PRICING_RULE_LIST =
        "SELECT p FROM Pricingrules p JOIN FETCH p.vehicleTypeId "
        + "ORDER BY p.vehicleTypeId.vehicleTypeId, p.ruleId";

    /**
     * <b>Controller:</b> {@code PricingRulePublicController}
     * <br><b>DAO method:</b> {@code PricingrulesJpaController.listActive()}
     *
     * <p>Lists only active pricing rules with vehicle type relation initialized,
     * ordered by vehicle type and rule ID.</p>
     */
    public static final String PRICING_RULE_LIST_ACTIVE =
        "SELECT p FROM Pricingrules p JOIN FETCH p.vehicleTypeId "
        + "WHERE p.isActive = TRUE "
        + "ORDER BY p.vehicleTypeId.vehicleTypeId, p.ruleId";

    /**
     * <b>Controller:</b> {@code controller.payment.*}
     * <br><b>DAO method:</b> {@code PricingrulesJpaController.calculateFee(...)}
     *
     * <p>Finds the active pricing rule applicable to a vehicle type on the
     * given entry date. One active rule per vehicle type applies uniformly at
     * any time of day, any day of the week (day-type and time-window tariffs
     * were retired 2026-08-23). The latest rule id wins.</p>
     */
    public static final String PRICING_RULE_APPLICABLE =
        "SELECT p FROM Pricingrules p WHERE p.vehicleTypeId.vehicleTypeId = :vehicleTypeId "
        + "AND p.isActive = TRUE AND :effectiveDate BETWEEN p.effectiveFrom AND p.effectiveTo "
        + "ORDER BY p.ruleId DESC";

    /**
     * <b>Controller:</b> {@code SystemConfigController}
     * <br><b>DAO method:</b> {@code SystemConfigJpaController.getAllValues()}
     *
     * <p>Returns all system configuration rows ordered by key.</p>
     */
    public static final String SYSTEM_CONFIG_LIST =
        "SELECT s FROM SystemConfig s ORDER BY s.configKey";

    /**
     * <b>Controller:</b> {@code RefundExceptionController}
     * <br><b>DAO method:</b> {@code AuditlogJpaController.listForTarget(String, String)}
     *
     * <p>Returns audit entries for one target timeline.</p>
     */
    public static final String AUDIT_FOR_TARGET =
        "SELECT a FROM Auditlog a WHERE a.targetType = :targetType AND a.targetId = :targetId "
        + "ORDER BY a.createdAt";

    /**
     * <b>Controller:</b> {@code controller.payment.*}
     * <br><b>DAO method:</b> {@code BookingJpaController.findByTxnRef(String)}
     *
     * <p>Finds a booking by VNPay transaction reference.</p>
     */
    public static final String PAYMENT_BOOKING_BY_TXN_REF =
        "SELECT b FROM Booking b JOIN FETCH b.slotId s JOIN FETCH s.areaId "
        + "JOIN FETCH b.vehicleTypeId WHERE b.vnpayTxnRef = :txnRef";

    // =========================================================================
    // Payment controllers  (/api/v1/public/bookings/*, /api/v1/callbacks/vnpay/bookings)
    // =========================================================================

    /**
     * <b>Controller:</b> {@code controller.payment.*}
     * <br><b>DAO method:</b> {@code TicketJpaController.findByBookingIdInTx(EntityManager, int)}
     *
     * <p>Returns the latest ticket row for a booking with slot display data.</p>
     */
    public static final String PAYMENT_TICKET_BY_BOOKING_NATIVE =
        "SELECT TOP 1 t.ticket_id, t.booking_id, t.qr_code, t.status, s.slot_code "
        + "FROM dbo.Ticket t JOIN dbo.Booking b ON t.booking_id = b.booking_id "
        + "JOIN dbo.Parking_slot s ON b.slot_id = s.slot_id "
        + "WHERE b.booking_id = ? ORDER BY t.ticket_id DESC";

    /**
     * <b>Controller:</b> {@code controller.payment.*}
     * <br><b>DAO method:</b> {@code TicketJpaController.createTicketForBooking(int, String, long, boolean)}
     *
     * <p>Returns booking slot and license data needed to create a ticket.</p>
     */
    public static final String PAYMENT_BOOKING_TICKET_SOURCE_NATIVE =
        "SELECT b.slot_id, s.slot_code, b.license_plate FROM dbo.Booking b "
        + "JOIN dbo.Parking_slot s ON s.slot_id = b.slot_id WHERE b.booking_id = ?";

    /**
     * <b>Controller:</b> {@code controller.payment.*}
     * <br><b>DAO method:</b> {@code TicketJpaController.createTicketForBooking(int, String, long, boolean)}
     *
     * <p>Creates a ticket for a booking and returns the generated ticket id.</p>
     */
    public static final String PAYMENT_INSERT_TICKET_NATIVE =
        "INSERT INTO dbo.Ticket (booking_id, license_plate_snapshot, qr_code, "
        + "entry_time, check_out_time, status, note) OUTPUT INSERTED.ticket_id "
        + "VALUES (?, ?, ?, NULL, NULL, 'ACTIVE', ?)";

    /**
     * <b>Controller:</b> {@code controller.payment.*}
     * <br><b>DAO method:</b> {@code TicketJpaController.createTicketForMonthlyPass(int, int)}
     *
     * <p>Creates a booking ticket covered by an active monthly pass. No
     * per-booking payment row is created for this ticket.</p>
     */
    public static final String PAYMENT_INSERT_MONTHLY_PASS_TICKET_NATIVE =
        "INSERT INTO dbo.Ticket (booking_id, license_plate_snapshot, qr_code, "
        + "entry_time, check_out_time, status, note, ticket_type, monthly_pass_id) "
        + "OUTPUT INSERTED.ticket_id VALUES (?, ?, ?, NULL, NULL, 'ACTIVE', ?, 'MONTHLY_PASS', ?)";

    /** Associates an existing booking ticket with its covering monthly pass. */
    public static final String PAYMENT_ATTACH_MONTHLY_PASS_TICKET_NATIVE =
        "UPDATE dbo.Ticket SET monthly_pass_id = ?, ticket_type = 'MONTHLY_PASS' WHERE ticket_id = ?";

    /**
     * <b>Controller:</b> {@code controller.payment.*}
     * <br><b>DAO method:</b> {@code TicketJpaController.findByTxnRef(String)}
     *
     * <p>Finds a ticket by the VNPay transaction reference stored on booking.</p>
     */
    public static final String PAYMENT_TICKET_BY_TXN_REF_NATIVE =
        "SELECT TOP 1 t.ticket_id, b.booking_id, t.qr_code, t.status, s.slot_code "
        + "FROM dbo.Ticket t JOIN dbo.Booking b ON t.booking_id = b.booking_id "
        + "JOIN dbo.Parking_slot s ON b.slot_id = s.slot_id WHERE b.vnpay_txn_ref = ?";

    /**
     * <b>Controller:</b> {@code controller.payment.*}
     * <br><b>DAO method:</b> {@code TicketJpaController.markPaymentStatusByBooking(int, String, String)}
     *
     * <p>Updates payment status for tickets that belong to a booking.</p>
     */
    public static final String PAYMENT_MARK_STATUS_BY_BOOKING_NATIVE =
        "UPDATE p SET p.status = ?, p.note = ? FROM dbo.Payment p "
        + "JOIN dbo.Ticket t ON p.ticket_id = t.ticket_id "
        + "WHERE t.booking_id = ? OR t.note = 'BOOKING_ID=' + CAST(? AS varchar(20))";

    /**
     * <b>Controller:</b> {@code controller.payment.*}
     * <br><b>DAO method:</b> {@code TicketJpaController.ensurePaymentMethod(EntityManager, String)}
     *
     * <p>Finds a payment method id by method name.</p>
     */
    public static final String PAYMENT_METHOD_ID_BY_NAME_NATIVE =
        "SELECT payment_method_id FROM dbo.Payment_method WHERE LOWER(method_name) = LOWER(?)";

    /**
     * <b>Controller:</b> {@code controller.payment.*}
     * <br><b>DAO method:</b> {@code TicketJpaController.ensurePaymentMethod(EntityManager, String)}
     *
     * <p>Creates a missing payment method and returns its id.</p>
     */
    public static final String PAYMENT_INSERT_METHOD_NATIVE =
        "INSERT INTO dbo.Payment_method (method_name, is_active) OUTPUT INSERTED.payment_method_id VALUES (?, 1)";
}
