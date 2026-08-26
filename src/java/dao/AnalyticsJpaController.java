package dao;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.Query;

/**
 * Read-only analytics repository for Duong's dashboard and report module.
 *
 * <p>The repository queries the existing module contracts without mutating
 * their entities, status values, schema, or write APIs.</p>
 */
public class AnalyticsJpaController implements Serializable {

    private static final long serialVersionUID = 1L;
    private static final String SETTLED_PAYMENT_PREDICATE =
            "LOWER(LTRIM(RTRIM(p.status))) IN ('paid','verified','completed','success')";
    private static final String SOURCE_EXPRESSION =
            "CASE WHEN t.monthly_pass_id IS NOT NULL THEN 'MONTHLY_PASS' "
            + "WHEN UPPER(LTRIM(RTRIM(COALESCE(b.source_type,'')))) = 'WALK_IN' THEN 'WALK_IN' "
            + "ELSE 'STANDARD_BOOKING' END";
    private static final String PAYMENT_SOURCE_EXPRESSION =
            "COALESCE(NULLIF(UPPER(LTRIM(RTRIM(p.revenue_source))),'')," + SOURCE_EXPRESSION + ")";
    private static final String CORE_PAYMENT_AMOUNT =
            "CASE WHEN COALESCE(p.final_amount,0) > COALESCE(p.overdue_fee,0) "
            + "THEN COALESCE(p.final_amount,0) - COALESCE(p.overdue_fee,0) ELSE 0 END";
    private static final String OVERDUE_PAYMENT_AMOUNT = "COALESCE(p.overdue_fee,0)";
    private static final String MONTHLY_PASS_PURCHASE_DATE = "mp.start_date";
    private static final String MONTHLY_PASS_RENEWAL_DATE =
            "DATEADD(day,1,CONVERT(date,mpr.previous_end_date))";
    private static final String TICKET_RELATIONS =
            " LEFT JOIN dbo.Booking b ON t.booking_id = b.booking_id"
            + " OR (t.booking_id IS NULL AND t.note = 'BOOKING_ID=' + CAST(b.booking_id AS varchar(20)))"
            + " LEFT JOIN dbo.Vehicle v ON t.vehicle_id = v.vehicle_id"
            + " LEFT JOIN dbo.Monthly_pass mp ON t.monthly_pass_id = mp.pass_id"
            + " LEFT JOIN dbo.Monthly_pass_plan mpp ON mp.plan_id = mpp.plan_id"
            + " LEFT JOIN dbo.Parking_slot s ON b.slot_id = s.slot_id"
            + " LEFT JOIN dbo.Parking_area a ON a.area_id = COALESCE(s.area_id, mpp.area_id)"
            + " LEFT JOIN dbo.Floor f ON f.floor_id = a.floor_id"
            + " LEFT JOIN dbo.Vehicle_type vt ON vt.vehicle_type_id = "
            + "COALESCE(b.vehicle_type_id, v.vehicle_type_id, mp.vehicle_type_id)";

    private final EntityManagerFactory emf;

    public AnalyticsJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }

    public FilterOptions getFilterOptions() {
        EntityManager em = emf.createEntityManager();
        try {
            FilterOptions result = new FilterOptions();
            addOptions(result.buildings, listRows(em,
                    "SELECT building_id, CONCAT(code, ' / ', name) FROM dbo.Building "
                    + "WHERE UPPER(LTRIM(RTRIM(status))) = 'ACTIVE' ORDER BY code",
                    new ArrayList<Object>()));
            List<Object[]> floors = listRows(em,
                    "SELECT floor_id, COALESCE(NULLIF(name, ''), floor_code), building_id FROM dbo.Floor "
                    + "WHERE is_active = 1 ORDER BY floor_code", new ArrayList<Object>());
            for (Object[] row : floors) {
                result.floors.add(new FloorOption(
                        intValue(row[0]), text(row[1]), nullableInt(row[2])));
            }
            List<Object[]> areas = listRows(em,
                    "SELECT a.area_id, CONCAT(COALESCE(f.floor_code, 'Unassigned'), ' / ', a.area_code), a.floor_id "
                    + "FROM dbo.Parking_area a LEFT JOIN dbo.Floor f ON f.floor_id = a.floor_id "
                    + "WHERE a.is_active = 1 ORDER BY f.floor_code, a.area_code", new ArrayList<Object>());
            for (Object[] row : areas) {
                result.areas.add(new AreaOption(intValue(row[0]), text(row[1]), nullableInt(row[2])));
            }
            addOptions(result.vehicleTypes, listRows(em,
                    "SELECT vehicle_type_id, type_name FROM dbo.Vehicle_type "
                    + "WHERE is_active = 1 ORDER BY type_name", new ArrayList<Object>()));
            result.revenueSources.add("WALK_IN");
            result.revenueSources.add("STANDARD_BOOKING");
            result.revenueSources.add("MONTHLY_PASS");
            result.revenueSources.add("OVERDUE_FEE");
            result.revenueSources.add("REFUND");
            return result;
        } finally {
            em.close();
        }
    }

    public DashboardData getDashboard(AnalyticsFilter filter) {
        EntityManager em = emf.createEntityManager();
        try {
            DashboardData data = new DashboardData(filter);
            loadSystemTotals(em, data.systemTotals);
            loadSlotSnapshot(em, filter, data);
            loadReservationPipeline(em, filter, data);
            loadPeopleMetrics(em, filter, data);
            loadSessionMetrics(em, filter, data);
            loadActiveVehicles(em, filter, data.activeVehicles);
            loadOperationalSignals(em, filter, data.operationalSignals);
            loadRevenueMetrics(em, filter, data);
            loadMonthlyPassMetrics(em, filter, data);
            loadVehicleBreakdown(em, filter, data.vehicleTypes);
            loadRecentActivities(em, filter, data.activities);
            return data;
        } finally {
            em.close();
        }
    }

    public ReportData getReport(AnalyticsFilter filter) {
        return getReport(filter, null, null, null);
    }

    public ReportData getReport(AnalyticsFilter filter, String comparisonMode,
            String firstPeriod, String secondPeriod) {
        EntityManager em = emf.createEntityManager();
        try {
            ReportData report = new ReportData(filter);
            loadReportSummary(em, filter, report);
            loadRevenueMetrics(em, filter, report.revenue);
            loadTimeBreakdowns(em, filter, report);
            loadComparisonBreakdowns(em, filter, report);
            loadSelectedComparison(em, filter, comparisonMode, firstPeriod, secondPeriod,
                    report.selectedComparison);
            loadNamedBreakdowns(em, filter, report);
            loadPaymentStatuses(em, filter, report.paymentStatuses);
            loadTransactionHistory(em, filter, report.transactionHistory);
            report.slotUtilizationRate = calculateUtilization(em, filter);
            return report;
        } finally {
            em.close();
        }
    }

    private void loadSystemTotals(EntityManager em, SystemTotals totals) {
        Object[] row = singleRow(em,
                "SELECT "
                + "(SELECT COUNT(*) FROM dbo.Building WHERE UPPER(LTRIM(RTRIM(status))) <> 'REMOVED'), "
                + "(SELECT COUNT(*) FROM dbo.Floor WHERE UPPER(LTRIM(RTRIM(status))) <> 'REMOVED'), "
                + "(SELECT COUNT(*) FROM dbo.Parking_area WHERE UPPER(LTRIM(RTRIM(status))) <> 'REMOVED'), "
                + "(SELECT COUNT(*) FROM dbo.Monthly_pass_plan WHERE is_active = 1), "
                + "(SELECT COUNT(*) FROM dbo.Vehicle_type WHERE is_active = 1), "
                + "(SELECT COUNT(*) FROM dbo.Customer), "
                + "(SELECT COUNT(*) FROM dbo.Staff)", new ArrayList<Object>());
        totals.buildings = intValue(row[0]);
        totals.floors = intValue(row[1]);
        totals.zones = intValue(row[2]);
        totals.passTypes = intValue(row[3]);
        totals.vehicleTypes = intValue(row[4]);
        totals.customerAccounts = intValue(row[5]);
        totals.staffAccounts = intValue(row[6]);
    }

    private void loadOperationalSignals(EntityManager em, AnalyticsFilter filter,
            OperationalSignals signals) {
        List<Object> visitParams = dateParams(filter);
        String visitFilters = ticketFilters(filter, visitParams);
        signals.visitedVehicles = intValue(scalar(em,
                "SELECT COUNT(DISTINCT COALESCE(CAST(t.vehicle_id AS varchar(30)), "
                + "NULLIF(COALESCE(t.license_plate_snapshot,b.license_plate),''))) "
                + "FROM dbo.Ticket t" + TICKET_RELATIONS
                + " WHERE t.entry_time >= ? AND t.entry_time < ?" + visitFilters, visitParams));

        List<Object> refundParams = dateParams(filter);
        String refundFilters = adjustmentFilters(filter, refundParams);
        signals.refundedCustomers = intValue(scalar(em,
                "SELECT COUNT(DISTINCT COALESCE(CAST(b.customer_id AS varchar(30)), "
                + "NULLIF(LOWER(LTRIM(RTRIM(b.customer_email))),''), "
                + "NULLIF(LOWER(LTRIM(RTRIM(re.customer_email))),''))) "
                + "FROM dbo.Revenue_adjustment ra "
                + "LEFT JOIN dbo.Refund_exception re ON re.refund_exception_id = ra.exception_id "
                + "LEFT JOIN dbo.Payment p ON p.payment_id = ra.payment_id "
                + "LEFT JOIN dbo.Ticket t ON t.ticket_id = p.ticket_id "
                + "LEFT JOIN dbo.Booking b ON b.booking_id = COALESCE(t.booking_id, ra.booking_id) "
                + "LEFT JOIN dbo.Vehicle v ON t.vehicle_id = v.vehicle_id "
                + "LEFT JOIN dbo.Monthly_pass mp ON t.monthly_pass_id = mp.pass_id "
                + "LEFT JOIN dbo.Monthly_pass_plan mpp ON mp.plan_id = mpp.plan_id "
                + "LEFT JOIN dbo.Parking_slot s ON b.slot_id = s.slot_id "
                + "LEFT JOIN dbo.Parking_area a ON a.area_id = COALESCE(s.area_id, mpp.area_id) "
                + "LEFT JOIN dbo.Floor f ON f.floor_id = a.floor_id "
                + "LEFT JOIN dbo.Vehicle_type vt ON vt.vehicle_type_id = "
                + "COALESCE(b.vehicle_type_id, v.vehicle_type_id, mp.vehicle_type_id) "
                + "WHERE ra.created_at >= ? AND ra.created_at < ? "
                + "AND LOWER(ra.adjustment_type) = 'refund' AND LOWER(ra.status) = 'posted'"
                + refundFilters, refundParams));

        List<Object> blacklistParams = dateParams(filter);
        StringBuilder blacklistSql = new StringBuilder(
                "SELECT COUNT(DISTINCT bl.blacklist_id) FROM dbo.Blacklist bl "
                + "LEFT JOIN dbo.Overstay_debt od ON od.overstay_debt_id = bl.source_debt_id "
                + "LEFT JOIN dbo.Booking b ON b.booking_id = od.booking_id "
                + "LEFT JOIN dbo.Parking_slot s ON s.slot_id = b.slot_id "
                + "LEFT JOIN dbo.Parking_area a ON a.area_id = s.area_id "
                + "LEFT JOIN dbo.Floor f ON f.floor_id = a.floor_id "
                + "LEFT JOIN dbo.Vehicle_type vt ON vt.vehicle_type_id = b.vehicle_type_id "
                + "WHERE bl.created_at >= ? AND bl.created_at < ?");
        appendFacilityFilters(blacklistSql, blacklistParams, filter,
                "f.building_id", "f.floor_id", "a.area_id", "vt.vehicle_type_id");
        signals.blacklistedAccounts = intValue(scalar(em,
                blacklistSql.toString(), blacklistParams));

        List<Object> debtParams = dateParams(filter);
        StringBuilder debtSql = new StringBuilder(
                "SELECT COUNT(DISTINCT od.overstay_debt_id) FROM dbo.Overstay_debt od "
                + "JOIN dbo.Booking b ON b.booking_id = od.booking_id "
                + "LEFT JOIN dbo.Parking_slot s ON s.slot_id = b.slot_id "
                + "LEFT JOIN dbo.Parking_area a ON a.area_id = s.area_id "
                + "LEFT JOIN dbo.Floor f ON f.floor_id = a.floor_id "
                + "LEFT JOIN dbo.Vehicle_type vt ON vt.vehicle_type_id = b.vehicle_type_id "
                + "WHERE od.created_at >= ? AND od.created_at < ? "
                + "AND UPPER(LTRIM(RTRIM(od.status))) IN ('PENDING','BLACKLISTED')");
        appendFacilityFilters(debtSql, debtParams, filter,
                "f.building_id", "f.floor_id", "a.area_id", "vt.vehicle_type_id");
        signals.customerDebts = intValue(scalar(em, debtSql.toString(), debtParams));

        List<Object> issueParams = dateParams(filter);
        StringBuilder issueSql = new StringBuilder(
                "SELECT COUNT(DISTINCT ci.customer_issue_id) FROM dbo.Customer_issue ci "
                + "LEFT JOIN dbo.Ticket t ON t.ticket_id = ci.ticket_id "
                + "LEFT JOIN dbo.Booking b ON b.booking_id = COALESCE(ci.booking_id,t.booking_id) "
                + "LEFT JOIN dbo.Monthly_pass mp ON mp.pass_id = ci.pass_id "
                + "LEFT JOIN dbo.Monthly_pass_plan mpp ON mpp.plan_id = mp.plan_id "
                + "LEFT JOIN dbo.Parking_slot s ON s.slot_id = b.slot_id "
                + "LEFT JOIN dbo.Parking_area a ON a.area_id = COALESCE(s.area_id,mpp.area_id) "
                + "LEFT JOIN dbo.Floor f ON f.floor_id = a.floor_id "
                + "LEFT JOIN dbo.Vehicle_type vt ON vt.vehicle_type_id = "
                + "COALESCE(b.vehicle_type_id,mp.vehicle_type_id) "
                + "WHERE ci.created_at >= ? AND ci.created_at < ?");
        appendFacilityFilters(issueSql, issueParams, filter,
                "f.building_id", "f.floor_id", "a.area_id", "vt.vehicle_type_id");
        signals.issues = intValue(scalar(em, issueSql.toString(), issueParams));

        List<Object> feedbackParams = dateParams(filter);
        StringBuilder feedbackSql = new StringBuilder(
                "SELECT COUNT(DISTINCT fb.feedback_id) FROM dbo.Feedback fb "
                + "LEFT JOIN dbo.Booking b ON "
                + "(fb.customer_id IS NOT NULL AND b.customer_id = fb.customer_id) OR "
                + "(NULLIF(LTRIM(RTRIM(fb.email)),'') IS NOT NULL AND "
                + "LOWER(LTRIM(RTRIM(b.customer_email))) = LOWER(LTRIM(RTRIM(fb.email)))) OR "
                + "(NULLIF(LTRIM(RTRIM(fb.license_plate)),'') IS NOT NULL AND "
                + "UPPER(LTRIM(RTRIM(b.license_plate))) = UPPER(LTRIM(RTRIM(fb.license_plate)))) "
                + "LEFT JOIN dbo.Parking_slot s ON s.slot_id = b.slot_id "
                + "LEFT JOIN dbo.Parking_area a ON a.area_id = s.area_id "
                + "LEFT JOIN dbo.Floor f ON f.floor_id = a.floor_id "
                + "LEFT JOIN dbo.Vehicle_type vt ON vt.vehicle_type_id = b.vehicle_type_id "
                + "WHERE fb.created_at >= ? AND fb.created_at < ?");
        appendFacilityFilters(feedbackSql, feedbackParams, filter,
                "f.building_id", "f.floor_id", "a.area_id", "vt.vehicle_type_id");
        signals.feedbacks = intValue(scalar(em, feedbackSql.toString(), feedbackParams));
    }

    private void loadSlotSnapshot(EntityManager em, AnalyticsFilter filter, DashboardData data) {
        List<Object> params = dateParams(filter);
        String where = slotFilters(filter, params);
        Object[] summary = singleRow(em,
                "SELECT "
                + "COUNT(DISTINCT s.slot_id), "
                + "COUNT(DISTINCT CASE WHEN COALESCE(s.is_active,1) = 1 "
                + "AND (UPPER(LTRIM(RTRIM(s.status))) = 'OCCUPIED' OR filtered_ticket.ticket_id IS NOT NULL) THEN s.slot_id END), "
                + "COUNT(DISTINCT CASE WHEN COALESCE(s.is_active,1) = 1 "
                + "AND (UPPER(LTRIM(RTRIM(s.status))) = 'RESERVED' OR (active_booking.booking_id IS NOT NULL AND filtered_ticket.ticket_id IS NULL)) THEN s.slot_id END), "
                + "COUNT(DISTINCT CASE WHEN COALESCE(s.is_active,1) = 1 "
                + "AND UPPER(LTRIM(RTRIM(s.status))) = 'MAINTENANCE' THEN s.slot_id END), "
                + "COUNT(DISTINCT CASE WHEN COALESCE(s.is_active,1) = 0 "
                + "OR UPPER(LTRIM(RTRIM(s.status))) IN ('DISABLED','BLOCKED') THEN s.slot_id END) "
                + "FROM dbo.Parking_slot s JOIN dbo.Parking_area a ON a.area_id = s.area_id "
                + "LEFT JOIN dbo.Floor f ON f.floor_id = a.floor_id "
                + "LEFT JOIN dbo.Booking filtered_booking ON filtered_booking.slot_id = s.slot_id "
                + "LEFT JOIN dbo.Ticket filtered_ticket ON ("
                + "filtered_ticket.booking_id = filtered_booking.booking_id OR "
                + "(filtered_ticket.booking_id IS NULL AND filtered_ticket.note = "
                + "'BOOKING_ID=' + CAST(filtered_booking.booking_id AS varchar(20)))) "
                + "AND filtered_ticket.entry_time >= ? AND filtered_ticket.entry_time < ? "
                + "AND filtered_ticket.check_out_time IS NULL "
                + "LEFT JOIN dbo.Booking active_booking ON active_booking.slot_id = s.slot_id "
                + "AND UPPER(LTRIM(RTRIM(active_booking.status))) IN ('ACTIVE', 'CONFIRMED', 'PENDING-APPROVAL', 'NEEDS-REVIEW') "
                + "AND active_booking.target_time >= DATEADD(minute, -120, GETDATE()) "
                + "AND active_booking.target_time <= DATEADD(hour, 24, GETDATE()) "
                + "AND NOT EXISTS (SELECT 1 FROM dbo.Ticket tk WHERE tk.booking_id = active_booking.booking_id AND tk.check_out_time IS NOT NULL) "
                + "WHERE UPPER(LTRIM(RTRIM(COALESCE(s.status,'')))) <> 'REMOVED'" + where, params);
        data.slots.total = intValue(summary[0]);
        data.slots.occupied = intValue(summary[1]);
        data.slots.reserved = intValue(summary[2]);
        data.slots.maintenance = intValue(summary[3]);
        data.slots.inactive = intValue(summary[4]);
        data.slots.available = Math.max(0,
                data.slots.total - data.slots.occupied - data.slots.reserved
                - data.slots.maintenance - data.slots.inactive);

        params = dateParams(filter);
        where = slotFilters(filter, params);
        List<Object[]> zones = listRows(em,
                "SELECT a.area_id, a.area_code, COALESCE(f.floor_code, 'Unassigned'), "
                + "COUNT(DISTINCT CASE WHEN s.is_active = 1 "
                + "AND UPPER(LTRIM(RTRIM(COALESCE(s.status,'')))) <> 'REMOVED' THEN s.slot_id END), "
                + "COUNT(DISTINCT CASE WHEN COALESCE(s.is_active,1) = 1 "
                + "AND (UPPER(LTRIM(RTRIM(s.status))) = 'OCCUPIED' OR filtered_ticket.ticket_id IS NOT NULL) THEN s.slot_id END) "
                + "FROM dbo.Parking_slot s JOIN dbo.Parking_area a ON a.area_id = s.area_id "
                + "LEFT JOIN dbo.Floor f ON f.floor_id = a.floor_id "
                + "LEFT JOIN dbo.Booking filtered_booking ON filtered_booking.slot_id = s.slot_id "
                + "LEFT JOIN dbo.Ticket filtered_ticket ON ("
                + "filtered_ticket.booking_id = filtered_booking.booking_id OR "
                + "(filtered_ticket.booking_id IS NULL AND filtered_ticket.note = "
                + "'BOOKING_ID=' + CAST(filtered_booking.booking_id AS varchar(20)))) "
                + "AND filtered_ticket.entry_time >= ? AND filtered_ticket.entry_time < ? "
                + "AND filtered_ticket.check_out_time IS NULL "
                + "WHERE UPPER(LTRIM(RTRIM(COALESCE(s.status,'')))) <> 'REMOVED'" + where
                + " GROUP BY a.area_id, a.area_code, f.floor_code ORDER BY f.floor_code, a.area_code", params);
        for (Object[] row : zones) {
            data.zones.add(new ZoneRow(intValue(row[0]), text(row[1]), text(row[2]),
                    intValue(row[3]), intValue(row[4])));
        }
    }

    private void loadReservationPipeline(EntityManager em, AnalyticsFilter filter, DashboardData data) {
        List<Object> params = new ArrayList<Object>();
        StringBuilder where = new StringBuilder();
        appendFacilityFilters(where, params, filter, "f.building_id", "f.floor_id", "a.area_id", "COALESCE(b.vehicle_type_id, s.vehicle_type_id)");
        String sql = "SELECT "
                + "COUNT(DISTINCT CASE WHEN b.target_time <= DATEADD(minute, 30, GETDATE()) "
                + "  AND b.target_time >= DATEADD(minute, -15, GETDATE()) THEN b.booking_id END) AS awaiting_arrival, "
                + "COUNT(DISTINCT CASE WHEN b.target_time > DATEADD(minute, 30, GETDATE()) "
                + "  AND b.target_time <= DATEADD(hour, 24, GETDATE()) THEN b.booking_id END) AS scheduled_today, "
                + "COUNT(DISTINCT CASE WHEN b.target_time > DATEADD(hour, 24, GETDATE()) THEN b.booking_id END) AS advance_pipeline, "
                + "COUNT(DISTINCT CASE WHEN b.target_time < DATEADD(minute, -15, GETDATE()) "
                + "  AND COALESCE(b.departure_time, DATEADD(hour, 2, b.target_time)) >= DATEADD(minute, -120, GETDATE()) THEN b.booking_id END) AS overdue, "
                + "COUNT(DISTINCT b.booking_id) AS total_pipeline "
                + "FROM dbo.Booking b "
                + "LEFT JOIN dbo.Parking_slot s ON s.slot_id = b.slot_id "
                + "LEFT JOIN dbo.Parking_area a ON a.area_id = s.area_id "
                + "LEFT JOIN dbo.Floor f ON f.floor_id = a.floor_id "
                + "WHERE UPPER(LTRIM(RTRIM(b.status))) IN ('ACTIVE', 'CONFIRMED', 'PENDING-APPROVAL', 'NEEDS-REVIEW') "
                + "AND NOT EXISTS (SELECT 1 FROM dbo.Ticket t WHERE t.booking_id = b.booking_id AND t.check_out_time IS NOT NULL)"
                + where.toString();
        Object[] row = singleRow(em, sql, params);
        data.reservations.awaitingArrival = intValue(row[0]);
        data.reservations.todayScheduled = intValue(row[1]);
        data.reservations.advancePipeline = intValue(row[2]);
        data.reservations.overdue = intValue(row[3]);
        data.reservations.total = intValue(row[4]);
    }

    private void loadPeopleMetrics(EntityManager em, AnalyticsFilter filter, DashboardData data) {
        List<Object> params = dateParams(filter);
        StringBuilder customerSql = new StringBuilder(
                "SELECT COUNT(*) FROM dbo.Customer c WHERE c.created_at >= ? AND c.created_at < ?");
        if (hasFacilityFilter(filter)) {
            customerSql.append(" AND EXISTS (SELECT 1 FROM dbo.Booking b "
                    + "LEFT JOIN dbo.Parking_slot s ON s.slot_id = b.slot_id "
                    + "LEFT JOIN dbo.Parking_area a ON a.area_id = s.area_id "
                    + "LEFT JOIN dbo.Floor f ON f.floor_id = a.floor_id "
                    + "LEFT JOIN dbo.Vehicle_type vt ON vt.vehicle_type_id = b.vehicle_type_id "
                    + "WHERE b.customer_id = c.customer_id");
            appendFacilityFilters(customerSql, params, filter,
                    "f.building_id", "f.floor_id", "a.area_id", "vt.vehicle_type_id");
            customerSql.append(")");
        }
        data.customers = intValue(scalar(em, customerSql.toString(), params));

        params = dateParams(filter);
        String sql = "SELECT COUNT(*) FROM dbo.Vehicle WHERE created_at >= ? AND created_at < ?";
        if (filter.getVehicleTypeId() != null) {
            sql += " AND vehicle_type_id = ?";
            params.add(filter.getVehicleTypeId());
        }
        data.vehicles = intValue(scalar(em, sql, params));

        params = dateParams(filter);
        StringBuilder vehicleTypeSql = new StringBuilder(
                "SELECT COALESCE(vt.type_name, 'Unknown'), COUNT(*) "
                + "FROM dbo.Vehicle v LEFT JOIN dbo.Vehicle_type vt "
                + "ON vt.vehicle_type_id = v.vehicle_type_id "
                + "WHERE v.created_at >= ? AND v.created_at < ?");
        if (filter.getVehicleTypeId() != null) {
            vehicleTypeSql.append(" AND v.vehicle_type_id = ?");
            params.add(filter.getVehicleTypeId());
        }
        vehicleTypeSql.append(" GROUP BY COALESCE(vt.type_name, 'Unknown') ORDER BY COUNT(*) DESC");
        for (Object[] row : listRows(em, vehicleTypeSql.toString(), params)) {
            data.registeredVehicleTypes.add(
                    new NamedMetricRow(text(row[0]), intValue(row[1]), BigDecimal.ZERO));
        }
    }

    private void loadSessionMetrics(EntityManager em, AnalyticsFilter filter, DashboardData data) {
        List<Object> params = dateParams(filter);
        String filters = ticketFilters(filter, params);
        Object[] row = singleRow(em,
                "SELECT COUNT(*), "
                + "COALESCE(SUM(CASE WHEN t.entry_time IS NOT NULL AND t.check_out_time IS NULL THEN 1 ELSE 0 END), 0), "
                + "COALESCE(SUM(CASE WHEN t.check_out_time IS NOT NULL THEN 1 ELSE 0 END), 0), "
                + "COALESCE(AVG(CASE WHEN t.entry_time IS NOT NULL AND t.check_out_time IS NOT NULL "
                + "THEN CAST(DATEDIFF(minute, t.entry_time, t.check_out_time) AS decimal(18,2)) END), 0) "
                + "FROM dbo.Ticket t" + TICKET_RELATIONS
                + " WHERE t.entry_time >= ? AND t.entry_time < ?" + filters, params);
        data.sessions.total = intValue(row[0]);
        data.sessions.active = intValue(row[1]);
        data.sessions.completed = intValue(row[2]);
        data.sessions.averageDurationMinutes = decimal(row[3]);
    }

    private void loadActiveVehicles(EntityManager em, AnalyticsFilter filter,
            List<ActiveVehicleRow> target) {
        List<Object> params = dateParams(filter);
        StringBuilder sql = new StringBuilder(
                "SELECT t.ticket_id, "
                + "COALESCE(NULLIF(t.license_plate_snapshot,''),NULLIF(b.license_plate,''),'-'), "
                + "COALESCE(NULLIF(s.slot_code,''),'-'), "
                + "CONVERT(varchar(19),t.entry_time,120) "
                + "FROM dbo.Ticket t" + TICKET_RELATIONS
                + " WHERE t.entry_time >= ? AND t.entry_time < ? AND t.check_out_time IS NULL");
        appendFacilityFilters(sql, params, filter,
                "f.building_id", "f.floor_id", "a.area_id", "vt.vehicle_type_id");
        sql.append(" ORDER BY t.entry_time DESC");
        for (Object[] row : listRows(em, sql.toString(), params)) {
            target.add(new ActiveVehicleRow(intValue(row[0]), text(row[1]),
                    text(row[2]), text(row[3])));
        }
    }

    private void loadRevenueMetrics(EntityManager em, AnalyticsFilter filter, DashboardData data) {
        loadRevenueMetrics(em, filter, data.revenue);
    }

    private void loadRevenueMetrics(EntityManager em, AnalyticsFilter filter, RevenueMetrics revenue) {
        String source = filter.getRevenueSource();
        if (source == null || "WALK_IN".equals(source) || "STANDARD_BOOKING".equals(source)
                || "OVERDUE_FEE".equals(source)) {
            Object[] paid = settledPaymentRevenue(em, filter);
            revenue.bookingTransactions = intValue(paid[0]);
            revenue.bookingAmount = decimal(paid[1]);
        }

        if (source == null || "MONTHLY_PASS".equals(source)) {
            Object[] monthlyPass = monthlyPassRevenue(em, filter);
            revenue.monthlyPassTransactions = intValue(monthlyPass[0]);
            revenue.monthlyPassAmount = decimal(monthlyPass[1]);
            revenue.monthlyPassPurchases = intValue(monthlyPass[2]);
            revenue.monthlyPassRenewals = intValue(monthlyPass[3]);
        }

        revenue.settledTransactions = revenue.bookingTransactions + revenue.monthlyPassTransactions;
        revenue.settledAmount = revenue.bookingAmount.add(revenue.monthlyPassAmount);

        List<Object> params = dateParams(filter);
        String filters = adjustmentFilters(filter, params);
        Object[] adjustments = singleRow(em,
                "SELECT "
                + "COALESCE(SUM(CASE WHEN LOWER(ra.adjustment_type) = 'refund' THEN ABS(ra.amount) ELSE 0 END), 0), "
                + "COALESCE(SUM(CASE WHEN LOWER(ra.adjustment_type) <> 'refund' THEN ra.amount ELSE 0 END), 0), "
                + "COALESCE(SUM(CASE WHEN LOWER(ra.adjustment_type) = 'refund' THEN 1 ELSE 0 END), 0), "
                + "COALESCE(SUM(CASE WHEN LOWER(ra.adjustment_type) <> 'refund' THEN 1 ELSE 0 END), 0) "
                + "FROM dbo.Revenue_adjustment ra LEFT JOIN dbo.Payment p ON p.payment_id = ra.payment_id "
                + "LEFT JOIN dbo.Ticket t ON t.ticket_id = p.ticket_id "
                + "LEFT JOIN dbo.Booking b ON b.booking_id = COALESCE(t.booking_id, ra.booking_id) "
                + "LEFT JOIN dbo.Vehicle v ON t.vehicle_id = v.vehicle_id "
                + "LEFT JOIN dbo.Monthly_pass mp ON t.monthly_pass_id = mp.pass_id "
                + "LEFT JOIN dbo.Monthly_pass_plan mpp ON mp.plan_id = mpp.plan_id "
                + "LEFT JOIN dbo.Parking_slot s ON b.slot_id = s.slot_id "
                + "LEFT JOIN dbo.Parking_area a ON a.area_id = COALESCE(s.area_id, mpp.area_id) "
                + "LEFT JOIN dbo.Floor f ON f.floor_id = a.floor_id "
                + "LEFT JOIN dbo.Vehicle_type vt ON vt.vehicle_type_id = "
                + "COALESCE(b.vehicle_type_id, v.vehicle_type_id, mp.vehicle_type_id) "
                + "WHERE ra.created_at >= ? AND ra.created_at < ? AND LOWER(ra.status) = 'posted'" + filters,
                params);
        revenue.refundAmount = decimal(adjustments[0]);
        revenue.adjustmentAmount = decimal(adjustments[1]);
        revenue.refundCount = intValue(adjustments[2]);
        revenue.adjustmentCount = intValue(adjustments[3]);
    }

    private Object[] settledPaymentRevenue(EntityManager em, AnalyticsFilter filter) {
        List<Object> params = dateParams(filter);
        String filters = revenuePaymentFilters(filter, params);
        String amount = paymentAmountExpression(filter);
        return singleRow(em,
                "SELECT COUNT(*), COALESCE(SUM(" + amount + "), 0) FROM dbo.Payment p "
                + "JOIN dbo.Ticket t ON t.ticket_id = p.ticket_id" + TICKET_RELATIONS
                + " WHERE p.payment_time >= ? AND p.payment_time < ? AND "
                + SETTLED_PAYMENT_PREDICATE + filters, params);
    }

    /**
     * Returns purchases on their pass start date and verified renewals on the
     * first day of the renewed period. This is the report recognition date,
     * while created_at remains the operational audit timestamp.
     */
    private Object[] monthlyPassRevenue(EntityManager em, AnalyticsFilter filter) {
        List<Object> purchaseParams = dateParams(filter);
        StringBuilder purchaseSql = new StringBuilder(
                "SELECT COUNT(*), COALESCE(SUM(mp.price_paid), 0) "
                + "FROM dbo.Monthly_pass mp JOIN dbo.Monthly_pass_plan mpp ON mpp.plan_id=mp.plan_id "
                + "LEFT JOIN dbo.Parking_area a ON a.area_id=mpp.area_id "
                + "LEFT JOIN dbo.Floor f ON f.floor_id=a.floor_id "
                + "WHERE " + MONTHLY_PASS_PURCHASE_DATE
                + ">=? AND " + MONTHLY_PASS_PURCHASE_DATE
                + "<? AND COALESCE(mp.total_paid,0)>0");
        appendFacilityFilters(purchaseSql, purchaseParams, filter,
                "f.building_id", "f.floor_id", "a.area_id", "mp.vehicle_type_id");
        Object[] purchases = singleRow(em, purchaseSql.toString(), purchaseParams);

        List<Object> renewalParams = dateParams(filter);
        StringBuilder renewalSql = new StringBuilder(
                "SELECT COUNT(*), COALESCE(SUM(mpr.price_snapshot), 0) "
                + "FROM dbo.Monthly_pass_renewal mpr "
                + "JOIN dbo.Monthly_pass mp ON mp.pass_id=mpr.pass_id "
                + "JOIN dbo.Monthly_pass_plan mpp ON mpp.plan_id=mp.plan_id "
                + "LEFT JOIN dbo.Parking_area a ON a.area_id=mpp.area_id "
                + "LEFT JOIN dbo.Floor f ON f.floor_id=a.floor_id "
                + "WHERE " + MONTHLY_PASS_RENEWAL_DATE
                + ">=? AND " + MONTHLY_PASS_RENEWAL_DATE
                + "<? AND UPPER(mpr.status)='VERIFIED'");
        appendFacilityFilters(renewalSql, renewalParams, filter,
                "f.building_id", "f.floor_id", "a.area_id", "mp.vehicle_type_id");
        Object[] renewals = singleRow(em, renewalSql.toString(), renewalParams);
        return new Object[] {
            Integer.valueOf(intValue(purchases[0]) + intValue(renewals[0])),
            decimal(purchases[1]).add(decimal(renewals[1])),
            Integer.valueOf(intValue(purchases[0])),
            Integer.valueOf(intValue(renewals[0]))
        };
    }

    private void loadMonthlyPassMetrics(EntityManager em, AnalyticsFilter filter, DashboardData data) {
        if (filter.getRevenueSource() != null && !"MONTHLY_PASS".equals(filter.getRevenueSource())) {
            return;
        }
        List<Object> params = dateParams(filter);
        StringBuilder sql = new StringBuilder(
                "SELECT COUNT(*), COALESCE(SUM(CASE WHEN UPPER(mp.status) = 'ACTIVE' THEN 1 ELSE 0 END), 0) "
                + "FROM dbo.Monthly_pass mp JOIN dbo.Monthly_pass_plan mpp ON mpp.plan_id = mp.plan_id "
                + "LEFT JOIN dbo.Parking_area a ON a.area_id = mpp.area_id "
                + "LEFT JOIN dbo.Floor f ON f.floor_id = a.floor_id "
                + "WHERE mp.created_at >= ? AND mp.created_at < ?");
        appendFacilityFilters(sql, params, filter, "f.building_id", "f.floor_id", "a.area_id", "mp.vehicle_type_id");
        Object[] row = singleRow(em, sql.toString(), params);
        data.monthlyPasses.purchased = intValue(row[0]);
        data.monthlyPasses.active = intValue(row[1]);
    }

    private void loadVehicleBreakdown(EntityManager em, AnalyticsFilter filter, List<NamedMetricRow> target) {
        List<Object> params = dateParams(filter);
        String filters = ticketFilters(filter, params);
        List<Object[]> rows = listRows(em,
                "SELECT COALESCE(vt.type_name, 'Unknown'), COUNT(*) FROM dbo.Ticket t" + TICKET_RELATIONS
                + " WHERE t.entry_time >= ? AND t.entry_time < ?" + filters
                + " GROUP BY COALESCE(vt.type_name, 'Unknown') ORDER BY COUNT(*) DESC", params);
        for (Object[] row : rows) {
            target.add(new NamedMetricRow(text(row[0]), intValue(row[1]), BigDecimal.ZERO));
        }
    }

    private void loadReportSummary(EntityManager em, AnalyticsFilter filter, ReportData report) {
        List<Object> params = dateParams(filter);
        String filters = ticketFilters(filter, params);
        Object[] row = singleRow(em,
                "SELECT COUNT(*), "
                + "COALESCE(SUM(CASE WHEN t.check_out_time IS NULL THEN 1 ELSE 0 END), 0), "
                + "COALESCE(SUM(CASE WHEN t.check_out_time IS NOT NULL THEN 1 ELSE 0 END), 0), "
                + "COALESCE(AVG(CASE WHEN t.check_out_time IS NOT NULL "
                + "THEN CAST(DATEDIFF(minute, t.entry_time, t.check_out_time) AS decimal(18,2)) END), 0) "
                + "FROM dbo.Ticket t" + TICKET_RELATIONS
                + " WHERE t.entry_time >= ? AND t.entry_time < ?" + filters, params);
        report.totalSessions = intValue(row[0]);
        report.activeSessions = intValue(row[1]);
        report.completedSessions = intValue(row[2]);
        report.averageDurationMinutes = decimal(row[3]);
    }

    private void loadTimeBreakdowns(EntityManager em, AnalyticsFilter filter, ReportData report) {
        loadTimeBreakdown(em, filter, "DAY", report.nonMonthlyPassByDay,
                report.monthlyPassByDay, report.byDay);
        loadTimeBreakdown(em, filter, "WEEK", report.nonMonthlyPassByWeek,
                report.monthlyPassByWeek, report.byWeek);
        loadTimeBreakdown(em, filter, "MONTH", report.nonMonthlyPassByMonth,
                report.monthlyPassByMonth, report.byMonth);
    }

    private void loadComparisonBreakdowns(EntityManager em, AnalyticsFilter filter,
            ReportData report) {
        LocalDate anchor = filter.getEndDate();

        LocalDate previousDay = anchor.minusDays(1);
        loadComparisonPair(em, filter, "DAY", previousDay, anchor,
                new String[] { previousDay.toString(), anchor.toString() }, report.comparisonByDay);

        YearMonth currentMonth = YearMonth.from(anchor);
        YearMonth previousMonth = currentMonth.minusMonths(1);
        loadComparisonPair(em, filter, "MONTH", previousMonth.atDay(1), currentMonth.atEndOfMonth(),
                new String[] { previousMonth.toString(), currentMonth.toString() },
                report.comparisonByMonth);

        int currentYear = anchor.getYear();
        loadComparisonPair(em, filter, "YEAR", LocalDate.of(currentYear - 1, 1, 1),
                LocalDate.of(currentYear, 12, 31),
                new String[] { String.valueOf(currentYear - 1), String.valueOf(currentYear) },
                report.comparisonByYear);
    }

    private void loadComparisonPair(EntityManager em, AnalyticsFilter filter, String grouping,
            LocalDate start, LocalDate end, String[] labels, List<TimeMetricRow> target) {
        AnalyticsFilter comparisonFilter = new AnalyticsFilter(start, end,
                filter.getBuildingId(), filter.getFloorId(), filter.getAreaId(),
                filter.getVehicleTypeId(), filter.getRevenueSource(), true);
        List<TimeMetricRow> nonMonthly = new ArrayList<TimeMetricRow>();
        List<TimeMetricRow> monthly = new ArrayList<TimeMetricRow>();
        List<TimeMetricRow> combined = new ArrayList<TimeMetricRow>();
        loadTimeBreakdown(em, comparisonFilter, grouping, nonMonthly, monthly, combined);

        Map<String, TimeMetricRow> byLabel = new TreeMap<String, TimeMetricRow>();
        for (TimeMetricRow row : combined) byLabel.put(row.label, row);
        for (String label : labels) {
            TimeMetricRow row = byLabel.get(label);
            target.add(row == null
                    ? new TimeMetricRow(label, 0, BigDecimal.ZERO)
                    : row);
        }
    }

    private void loadSelectedComparison(EntityManager em, AnalyticsFilter filter, String mode,
            String firstPeriod, String secondPeriod, List<TimeMetricRow> target) {
        if (mode == null || mode.trim().isEmpty()
                || firstPeriod == null || firstPeriod.trim().isEmpty()
                || secondPeriod == null || secondPeriod.trim().isEmpty()) {
            YearMonth current = YearMonth.from(filter.getEndDate());
            target.add(loadComparisonPeriod(em, filter, "MONTH", current.minusMonths(1).toString()));
            target.add(loadComparisonPeriod(em, filter, "MONTH", current.toString()));
            return;
        }
        String grouping = mode.trim().toUpperCase(Locale.ROOT);
        if (!"DAY".equals(grouping) && !"MONTH".equals(grouping) && !"YEAR".equals(grouping)) {
            throw new IllegalArgumentException("compareMode must be day, month, or year.");
        }
        target.add(loadComparisonPeriod(em, filter, grouping, firstPeriod.trim()));
        target.add(loadComparisonPeriod(em, filter, grouping, secondPeriod.trim()));
    }

    private TimeMetricRow loadComparisonPeriod(EntityManager em, AnalyticsFilter filter,
            String grouping, String period) {
        LocalDate start;
        LocalDate end;
        String label;
        try {
            if ("DAY".equals(grouping)) {
                start = LocalDate.parse(period);
                end = start;
                label = start.toString();
            } else if ("MONTH".equals(grouping)) {
                YearMonth month = YearMonth.parse(period);
                start = month.atDay(1);
                end = month.atEndOfMonth();
                label = month.toString();
            } else {
                int year = Integer.parseInt(period);
                if (year < 1900 || year > 9999) throw new IllegalArgumentException();
                start = LocalDate.of(year, 1, 1);
                end = LocalDate.of(year, 12, 31);
                label = String.valueOf(year);
            }
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("Invalid " + grouping.toLowerCase(Locale.ROOT)
                    + " comparison period: " + period + ".");
        }

        AnalyticsFilter periodFilter = new AnalyticsFilter(start, end,
                filter.getBuildingId(), filter.getFloorId(), filter.getAreaId(),
                filter.getVehicleTypeId(), filter.getRevenueSource(), true);
        List<TimeMetricRow> nonMonthly = new ArrayList<TimeMetricRow>();
        List<TimeMetricRow> monthly = new ArrayList<TimeMetricRow>();
        List<TimeMetricRow> combined = new ArrayList<TimeMetricRow>();
        loadTimeBreakdown(em, periodFilter, grouping, nonMonthly, monthly, combined);
        for (TimeMetricRow row : combined) {
            if (label.equals(row.label)) return row;
        }
        return new TimeMetricRow(label, 0, BigDecimal.ZERO);
    }

    private void loadTransactionHistory(EntityManager em, AnalyticsFilter filter,
            List<TransactionHistoryRow> target) {
        List<Object> paymentParams = dateParams(filter);
        String paymentFilters = revenuePaymentFilters(filter, paymentParams);
        List<Object[]> paymentRows = listRows(em,
                "SELECT 'PAYMENT-' + CAST(p.payment_id AS varchar(20)), 'PAYMENT', "
                + "CONVERT(varchar(19), p.payment_time, 120), UPPER(LTRIM(RTRIM(p.status))), "
                + "COALESCE(p.final_amount,0), COALESCE(NULLIF(b.customer_name,''),'Customer'), "
                + "COALESCE(NULLIF(b.license_plate,''),NULLIF(t.license_plate_snapshot,''),'-'), "
                + "CONCAT('Payment #',p.payment_id,', ',p.revenue_source,', ticket ',"
                + "COALESCE(t.ticket_code,CAST(t.ticket_id AS varchar(20)))) "
                + "FROM dbo.Payment p JOIN dbo.Ticket t ON t.ticket_id=p.ticket_id" + TICKET_RELATIONS
                + " WHERE p.payment_time>=? AND p.payment_time<? AND "
                + SETTLED_PAYMENT_PREDICATE + paymentFilters,
                paymentParams);
        addTransactionHistoryRows(target, paymentRows);

        String source = filter.getRevenueSource();
        if (source == null || "MONTHLY_PASS".equals(source)) {
            List<Object> purchaseParams = dateParams(filter);
            StringBuilder purchaseSql = new StringBuilder(
                    "SELECT 'PASS-' + CAST(mp.pass_id AS varchar(20)), 'SUBSCRIPTION', "
                    + "CONVERT(varchar(19)," + MONTHLY_PASS_PURCHASE_DATE + ",120), UPPER(mp.status), "
                    + "COALESCE(mp.price_paid,0), COALESCE(NULLIF(c.name,''),'Customer'), "
                    + "mp.license_plate, CONCAT(mp.pass_code,', ',mpp.plan_name,', valid ',"
                    + "CONVERT(varchar(10),mp.start_date,120),' to ',"
                    + "CONVERT(varchar(10),mp.end_date,120)) "
                    + "FROM dbo.Monthly_pass mp JOIN dbo.Customer c ON c.customer_id=mp.customer_id "
                    + "JOIN dbo.Monthly_pass_plan mpp ON mpp.plan_id=mp.plan_id "
                    + "LEFT JOIN dbo.Parking_area a ON a.area_id=mpp.area_id "
                    + "LEFT JOIN dbo.Floor f ON f.floor_id=a.floor_id "
                    + "WHERE " + MONTHLY_PASS_PURCHASE_DATE
                    + ">=? AND " + MONTHLY_PASS_PURCHASE_DATE
                    + "<? AND COALESCE(mp.total_paid,0)>0");
            appendFacilityFilters(purchaseSql, purchaseParams, filter,
                    "f.building_id", "f.floor_id", "a.area_id", "mp.vehicle_type_id");
            addTransactionHistoryRows(target, listRows(em, purchaseSql.toString(), purchaseParams));

            List<Object> renewalParams = dateParams(filter);
            StringBuilder renewalSql = new StringBuilder(
                    "SELECT 'RENEWAL-' + CAST(mpr.renewal_id AS varchar(20)), 'RENEWAL', "
                    + "CONVERT(varchar(19)," + MONTHLY_PASS_RENEWAL_DATE + ",120), UPPER(mpr.status), "
                    + "COALESCE(mpr.price_snapshot,0), COALESCE(NULLIF(c.name,''),'Customer'), "
                    + "mp.license_plate, CONCAT(mp.pass_code,', renewal valid ',"
                    + "CONVERT(varchar(10)," + MONTHLY_PASS_RENEWAL_DATE + ",120),' to ',"
                    + "CONVERT(varchar(10),mpr.new_end_date,120)) "
                    + "FROM dbo.Monthly_pass_renewal mpr "
                    + "JOIN dbo.Monthly_pass mp ON mp.pass_id=mpr.pass_id "
                    + "JOIN dbo.Customer c ON c.customer_id=mp.customer_id "
                    + "JOIN dbo.Monthly_pass_plan mpp ON mpp.plan_id=mp.plan_id "
                    + "LEFT JOIN dbo.Parking_area a ON a.area_id=mpp.area_id "
                    + "LEFT JOIN dbo.Floor f ON f.floor_id=a.floor_id "
                    + "WHERE " + MONTHLY_PASS_RENEWAL_DATE
                    + ">=? AND " + MONTHLY_PASS_RENEWAL_DATE
                    + "<? AND UPPER(mpr.status)='VERIFIED'");
            appendFacilityFilters(renewalSql, renewalParams, filter,
                    "f.building_id", "f.floor_id", "a.area_id", "mp.vehicle_type_id");
            addTransactionHistoryRows(target, listRows(em, renewalSql.toString(), renewalParams));
        }

        if (source == null || "REFUND".equals(source) || "ADJUSTMENT".equals(source)) {
            List<Object> adjParams = dateParams(filter);
            StringBuilder adjSql = new StringBuilder(
                    "SELECT 'ADJ-' + CAST(ra.adjustment_id AS varchar(20)), "
                    + "CASE WHEN LOWER(ra.adjustment_type) = 'refund' THEN 'REFUND' ELSE 'ADJUSTMENT' END, "
                    + "CONVERT(varchar(19), ra.created_at, 120), UPPER(LTRIM(RTRIM(ra.status))), "
                    + "ra.amount, "
                    + "COALESCE(NULLIF(re.customer_name,''), NULLIF(b.customer_name,''), 'Customer'), "
                    + "COALESCE(NULLIF(re.license_plate,''), NULLIF(b.license_plate,''), '-'), "
                    + "CONCAT(UPPER(ra.adjustment_type), ' #', ra.adjustment_id, ', ref: ', COALESCE(ra.reference, 'N/A'), ', reason: ', COALESCE(re.refund_reason, 'Manual adjustment')) "
                    + "FROM dbo.Revenue_adjustment ra "
                    + "LEFT JOIN dbo.Refund_exception re ON re.refund_exception_id = ra.exception_id "
                    + "LEFT JOIN dbo.Payment p ON p.payment_id = ra.payment_id "
                    + "LEFT JOIN dbo.Ticket t ON t.ticket_id = p.ticket_id "
                    + "LEFT JOIN dbo.Booking b ON b.booking_id = COALESCE(t.booking_id, ra.booking_id) "
                    + "LEFT JOIN dbo.Vehicle v ON t.vehicle_id = v.vehicle_id "
                    + "LEFT JOIN dbo.Monthly_pass mp ON t.monthly_pass_id = mp.pass_id "
                    + "LEFT JOIN dbo.Monthly_pass_plan mpp ON mp.plan_id = mpp.plan_id "
                    + "LEFT JOIN dbo.Parking_slot s ON b.slot_id = s.slot_id "
                    + "LEFT JOIN dbo.Parking_area a ON a.area_id = COALESCE(s.area_id, mpp.area_id) "
                    + "LEFT JOIN dbo.Floor f ON f.floor_id = a.floor_id "
                    + "LEFT JOIN dbo.Vehicle_type vt ON vt.vehicle_type_id = "
                    + "COALESCE(b.vehicle_type_id, v.vehicle_type_id, mp.vehicle_type_id) "
                    + "WHERE ra.created_at >= ? AND ra.created_at < ? "
                    + "AND LOWER(ra.status) = 'posted'");
            appendFacilityFilters(adjSql, adjParams, filter,
                    "f.building_id", "f.floor_id", "a.area_id", "vt.vehicle_type_id");
            if ("REFUND".equals(source)) {
                adjSql.append(" AND LOWER(ra.adjustment_type) = 'refund'");
            } else if ("ADJUSTMENT".equals(source)) {
                adjSql.append(" AND LOWER(ra.adjustment_type) <> 'refund'");
            }
            addTransactionHistoryRows(target, listRows(em, adjSql.toString(), adjParams));
        }

        Collections.sort(target, new Comparator<TransactionHistoryRow>() {
            @Override
            public int compare(TransactionHistoryRow first, TransactionHistoryRow second) {
                int time = second.createdAt.compareTo(first.createdAt);
                return time != 0 ? time : second.id.compareTo(first.id);
            }
        });
        if (target.size() > 100) target.subList(100, target.size()).clear();
    }

    private void addTransactionHistoryRows(List<TransactionHistoryRow> target,
            List<Object[]> rows) {
        for (Object[] row : rows) {
            target.add(new TransactionHistoryRow(text(row[0]), text(row[1]), text(row[2]),
                    text(row[3]), decimal(row[4]), text(row[5]), text(row[6]), text(row[7])));
        }
    }

    private void loadTimeBreakdown(EntityManager em, AnalyticsFilter filter, String grouping,
            List<TimeMetricRow> nonMonthlyPass, List<TimeMetricRow> monthlyPass,
            List<TimeMetricRow> combined) {
        String source = filter.getRevenueSource();
        if (!"MONTHLY_PASS".equals(source) && !"REFUND".equals(source)
                && !"ADJUSTMENT".equals(source)) {
            String expression = timeExpression("p.payment_time", grouping);
            nonMonthlyPass.addAll(paymentRows(em, filter, expression, expression));
        }
        if (source == null || "MONTHLY_PASS".equals(source)) {
            monthlyPass.addAll(mergeTimeRows(monthlyPassTimeRows(em, filter, grouping)));
        }
        List<TimeMetricRow> rows = new ArrayList<TimeMetricRow>();
        rows.addAll(nonMonthlyPass);
        rows.addAll(monthlyPass);
        combined.addAll(mergeTimeRows(rows));
    }

    private String timeExpression(String column, String grouping) {
        if ("WEEK".equals(grouping)) {
            return "CONVERT(char(10), DATEADD(day, -(DATEDIFF(day, 0, CONVERT(date, " + column
                    + ")) % 7), CONVERT(date, " + column + ")), 23)";
        }
        if ("MONTH".equals(grouping)) {
            return "CONVERT(char(7), " + column + ", 126)";
        }
        if ("YEAR".equals(grouping)) {
            return "CONVERT(char(4), " + column + ", 126)";
        }
        return "CONVERT(char(10), " + column + ", 23)";
    }

    private void loadRecentActivities(EntityManager em, AnalyticsFilter filter,
            List<ActivityRow> target) {
        List<Object> visitParams = new ArrayList<Object>();
        visitParams.addAll(dateParams(filter));
        StringBuilder checkInFilters = new StringBuilder();
        appendFacilityFilters(checkInFilters, visitParams, filter,
                "f.building_id", "f.floor_id", "a.area_id", "vt.vehicle_type_id");
        visitParams.addAll(dateParams(filter));
        StringBuilder checkOutFilters = new StringBuilder();
        appendFacilityFilters(checkOutFilters, visitParams, filter,
                "f.building_id", "f.floor_id", "a.area_id", "vt.vehicle_type_id");
        addActivityRows(target, listRows(em,
                "SELECT TOP 100 event_id, source_type, action_name, target_type, target_id, "
                + "title, detail, actor, created_at FROM ("
                + "SELECT 'AUDIT-' + CAST(al.audit_id AS varchar(20)) AS event_id, "
                + "CASE WHEN al.staff_id IS NULL THEN 'SYSTEM' ELSE 'STAFF' END AS source_type, "
                + "al.action AS action_name, "
                + "COALESCE(al.target_type,'') AS target_type, COALESCE(al.target_id,'') AS target_id, "
                + "REPLACE(al.action, '_', ' ') AS title, COALESCE(al.detail,'') AS detail, "
                + "COALESCE(NULLIF(st.name,''),'System') AS actor, "
                + "CONVERT(varchar(19), al.created_at, 120) AS created_at "
                + "FROM dbo.Audit_log al LEFT JOIN dbo.Staff st ON st.staff_id = al.staff_id "
                + "WHERE al.created_at >= ? AND al.created_at < ? "
                + "UNION ALL "
                + "SELECT 'NOTICE-' + CAST(sn.notification_id AS varchar(20)), 'SYSTEM', "
                + "sn.event_type, COALESCE(sn.entity_type,''), "
                + "COALESCE(CAST(sn.entity_id AS varchar(80)),''), sn.title, COALESCE(sn.body,''), "
                + "'System', CONVERT(varchar(19), sn.created_at, 120) "
                + "FROM dbo.System_notification sn "
                + "WHERE UPPER(sn.target_role) IN ('ALL','STAFF_ALL','STAFF','MANAGER','ADMIN','CUSTOMER') "
                + "AND sn.created_at >= ? AND sn.created_at < ?"
                + ") activity ORDER BY created_at DESC", repeatedDateParams(filter, 2)));

        List<Object> bookingParams = dateParams(filter);
        StringBuilder bookingSql = new StringBuilder(
                "SELECT TOP 100 'BOOKING-' + CAST(b.booking_id AS varchar(20)), 'USER', "
                + "CASE WHEN b.created_by_staff_id IS NULL THEN 'CUSTOMER_BOOKING_CREATED' "
                + "ELSE 'STAFF_BOOKING_CREATED' END, 'Booking', CAST(b.booking_id AS varchar(20)), "
                + "'Booking #' + CAST(b.booking_id AS varchar(20)) + ' created', "
                + "CONCAT('Plate ', b.license_plate, ', slot ', COALESCE(s.slot_code,'-'), "
                + "', status ', b.status, ', source ', b.source_type), "
                + "COALESCE(NULLIF(st.name,''), NULLIF(c.name,''), NULLIF(b.customer_name,''), 'Customer'), "
                + "CONVERT(varchar(19), b.created_at, 120) "
                + "FROM dbo.Booking b LEFT JOIN dbo.Customer c ON c.customer_id = b.customer_id "
                + "LEFT JOIN dbo.Staff st ON st.staff_id = b.created_by_staff_id "
                + "LEFT JOIN dbo.Parking_slot s ON s.slot_id = b.slot_id "
                + "LEFT JOIN dbo.Parking_area a ON a.area_id = s.area_id "
                + "LEFT JOIN dbo.Floor f ON f.floor_id = a.floor_id "
                + "WHERE b.created_at >= ? AND b.created_at < ? ");
        appendFacilityFilters(bookingSql, bookingParams, filter,
                "f.building_id", "f.floor_id", "a.area_id", "b.vehicle_type_id");
        bookingSql.append(" ORDER BY b.created_at DESC");
        addActivityRows(target, listRows(em, bookingSql.toString(), bookingParams));

        addActivityRows(target, listRows(em,
                "SELECT TOP 100 'CUSTOMER-' + CAST(c.customer_id AS varchar(20)), 'USER', "
                + "'CUSTOMER_ACCOUNT_CREATED', 'Customer', CAST(c.customer_id AS varchar(20)), "
                + "'Customer account created', CONCAT(c.name, ' (', c.email, ')'), c.name, "
                + "CONVERT(varchar(19), c.created_at, 120) FROM dbo.Customer c "
                + "WHERE c.created_at >= ? AND c.created_at < ? "
                + "ORDER BY c.created_at DESC", dateParams(filter)));

        addActivityRows(target, listRows(em,
                "SELECT TOP 100 event_id, source_type, action_name, target_type, target_id, "
                + "title, detail, actor, created_at FROM ("
                + "SELECT 'CHECKIN-' + CAST(t.ticket_id AS varchar(20)) event_id, 'OPERATIONS' source_type, "
                + "'VEHICLE_CHECK_IN' action_name, 'Ticket' target_type, "
                + "CAST(t.ticket_id AS varchar(20)) target_id, 'Vehicle checked in' title, "
                + "CONCAT('Plate ', COALESCE(t.license_plate_snapshot,b.license_plate,'-'), "
                + "', ticket ', COALESCE(t.ticket_code,CAST(t.ticket_id AS varchar(20)))) detail, "
                + "COALESCE(NULLIF(st.name,''),NULLIF(b.customer_name,''),'Customer/System') actor, "
                + "CONVERT(varchar(19),t.entry_time,120) created_at "
                + "FROM dbo.Ticket t" + TICKET_RELATIONS
                + " LEFT JOIN dbo.Staff st ON st.staff_id=t.check_in_by "
                + "WHERE t.entry_time >= ? AND t.entry_time < ? " + checkInFilters
                + " UNION ALL "
                + "SELECT 'CHECKOUT-' + CAST(t.ticket_id AS varchar(20)), 'OPERATIONS', "
                + "'VEHICLE_CHECK_OUT', 'Ticket', CAST(t.ticket_id AS varchar(20)), "
                + "'Vehicle checked out', CONCAT('Plate ', "
                + "COALESCE(t.license_plate_snapshot,b.license_plate,'-'), ', ticket ', "
                + "COALESCE(t.ticket_code,CAST(t.ticket_id AS varchar(20)))), "
                + "COALESCE(NULLIF(st.name,''),NULLIF(b.customer_name,''),'Customer/System'), "
                + "CONVERT(varchar(19),t.check_out_time,120) "
                + "FROM dbo.Ticket t" + TICKET_RELATIONS
                + " LEFT JOIN dbo.Staff st ON st.staff_id=t.check_out_by "
                + "WHERE t.check_out_time >= ? AND t.check_out_time < ? " + checkOutFilters
                + ") visits ORDER BY created_at DESC", visitParams));

        List<Object> activityPaymentParams = dateParams(filter);
        StringBuilder activityPaymentSql = new StringBuilder(
                "SELECT TOP 100 'PAYMENT-' + CAST(p.payment_id AS varchar(20)), 'OPERATIONS', "
                + "'PAYMENT_' + UPPER(LTRIM(RTRIM(p.status))), 'Payment', "
                + "CAST(p.payment_id AS varchar(20)), 'Payment ' + LOWER(LTRIM(RTRIM(p.status))), "
                + "CONCAT('Amount ', p.final_amount, ', source ', p.revenue_source), "
                + "COALESCE(NULLIF(st.name,''),NULLIF(b.customer_name,''),'Customer/System'), "
                + "CONVERT(varchar(19),p.payment_time,120) "
                + "FROM dbo.Payment p JOIN dbo.Ticket t ON t.ticket_id=p.ticket_id" + TICKET_RELATIONS
                + " LEFT JOIN dbo.Staff st ON st.staff_id=COALESCE(p.verified_by_staff_id,p.collected_by_staff_id) "
                + "WHERE p.payment_time >= ? AND p.payment_time < ? ");
        appendFacilityFilters(activityPaymentSql, activityPaymentParams, filter,
                "f.building_id", "f.floor_id", "a.area_id", "vt.vehicle_type_id");
        activityPaymentSql.append(" ORDER BY p.payment_time DESC");
        addActivityRows(target, listRows(em, activityPaymentSql.toString(), activityPaymentParams));

        List<Object> passActivityParams = new ArrayList<Object>();
        passActivityParams.addAll(dateParams(filter));
        StringBuilder passPurchaseFilters = new StringBuilder();
        appendFacilityFilters(passPurchaseFilters, passActivityParams, filter,
                "f.building_id", "f.floor_id", "a.area_id", "mp.vehicle_type_id");
        passActivityParams.addAll(dateParams(filter));
        StringBuilder passRenewalFilters = new StringBuilder();
        appendFacilityFilters(passRenewalFilters, passActivityParams, filter,
                "f.building_id", "f.floor_id", "a.area_id", "mp.vehicle_type_id");
        addActivityRows(target, listRows(em,
                "SELECT TOP 100 event_id, source_type, action_name, target_type, target_id, "
                + "title, detail, actor, created_at FROM ("
                + "SELECT 'PASS-' + CAST(mp.pass_id AS varchar(20)) event_id, 'USER' source_type, "
                + "'CUSTOMER_MONTHLY_PASS_PURCHASED' action_name, 'Monthly_pass' target_type, "
                + "CAST(mp.pass_id AS varchar(20)) target_id, 'Monthly pass purchased' title, "
                + "CONCAT(mp.pass_code, ', plate ', mp.license_plate, ', status ', mp.status) detail, "
                + "COALESCE(NULLIF(c.name,''),'Customer') actor, "
                + "CONVERT(varchar(19),mp.created_at,120) created_at "
                + "FROM dbo.Monthly_pass mp JOIN dbo.Customer c ON c.customer_id=mp.customer_id "
                + "JOIN dbo.Monthly_pass_plan mpp ON mpp.plan_id=mp.plan_id "
                + "LEFT JOIN dbo.Parking_area a ON a.area_id=mpp.area_id "
                + "LEFT JOIN dbo.Floor f ON f.floor_id=a.floor_id "
                + "WHERE mp.created_at >= ? AND mp.created_at < ? " + passPurchaseFilters
                + " UNION ALL "
                + "SELECT 'RENEWAL-' + CAST(mpr.renewal_id AS varchar(20)), 'USER', "
                + "'CUSTOMER_MONTHLY_PASS_RENEWED', 'Monthly_pass', CAST(mp.pass_id AS varchar(20)), "
                + "'Monthly pass renewed', CONCAT(mp.pass_code, ', status ', mpr.status), "
                + "COALESCE(NULLIF(c.name,''),'Customer'), CONVERT(varchar(19),mpr.created_at,120) "
                + "FROM dbo.Monthly_pass_renewal mpr JOIN dbo.Monthly_pass mp ON mp.pass_id=mpr.pass_id "
                + "JOIN dbo.Customer c ON c.customer_id=mp.customer_id "
                + "JOIN dbo.Monthly_pass_plan mpp ON mpp.plan_id=mp.plan_id "
                + "LEFT JOIN dbo.Parking_area a ON a.area_id=mpp.area_id "
                + "LEFT JOIN dbo.Floor f ON f.floor_id=a.floor_id "
                + "WHERE mpr.created_at >= ? AND mpr.created_at < ? " + passRenewalFilters
                + ") passes ORDER BY created_at DESC", passActivityParams));

        Collections.sort(target, new Comparator<ActivityRow>() {
            @Override
            public int compare(ActivityRow first, ActivityRow second) {
                int time = second.createdAt.compareTo(first.createdAt);
                return time != 0 ? time : second.id.compareTo(first.id);
            }
        });
        if (target.size() > 200) target.subList(200, target.size()).clear();
    }

    private void addActivityRows(List<ActivityRow> target, List<Object[]> rows) {
        for (Object[] row : rows) {
            String source = text(row[1]);
            String action = text(row[2]);
            String targetType = text(row[3]);
            target.add(new ActivityRow(text(row[0]), activityCategory(source, action, targetType),
                    action, targetType, text(row[4]), text(row[5]), text(row[6]),
                    text(row[7]), text(row[8])));
        }
    }

    private String activityCategory(String source, String action, String targetType) {
        String value = (action + " " + targetType).toUpperCase();
        if (value.contains("SLOT") || value.contains("PARKING_SLOT")) return "SLOT";
        if ("STAFF".equalsIgnoreCase(source) || value.contains("LOGIN")
                || value.contains("LOGOUT") || value.contains("STAFF")
                || value.contains("MANAGER") || value.contains("ADMIN")) return "STAFF";
        if ("USER".equalsIgnoreCase(source) || value.contains("CUSTOMER")
                || value.contains("USER")) return "CUSTOMER";
        if ("SYSTEM".equalsIgnoreCase(source) || value.contains("FACILITY")
                || value.contains("CONFIG")) return "SYSTEM";
        return "OPERATIONS";
    }

    private List<TimeMetricRow> paymentRows(EntityManager em, AnalyticsFilter filter,
            String labelExpression, String groupExpression) {
        List<Object> params = dateParams(filter);
        String filters = revenuePaymentFilters(filter, params);
        String amount = paymentAmountExpression(filter);
        List<Object[]> rows = listRows(em,
                "SELECT " + labelExpression + ", COUNT(*), COALESCE(SUM(" + amount + "), 0) "
                + "FROM dbo.Payment p JOIN dbo.Ticket t ON t.ticket_id = p.ticket_id" + TICKET_RELATIONS
                + " WHERE p.payment_time >= ? AND p.payment_time < ? AND " + SETTLED_PAYMENT_PREDICATE
                + filters + " GROUP BY " + groupExpression + " ORDER BY " + groupExpression, params);
        List<TimeMetricRow> result = new ArrayList<TimeMetricRow>();
        for (Object[] row : rows) {
            result.add(new TimeMetricRow(text(row[0]), intValue(row[1]), decimal(row[2])));
        }
        return result;
    }

    private List<TimeMetricRow> monthlyPassTimeRows(EntityManager em,
            AnalyticsFilter filter, String grouping) {
        List<TimeMetricRow> result = new ArrayList<TimeMetricRow>();

        List<Object> purchaseParams = dateParams(filter);
        String purchaseExpression = timeExpression(MONTHLY_PASS_PURCHASE_DATE, grouping);
        StringBuilder purchaseSql = new StringBuilder(
                "SELECT " + purchaseExpression + ", COUNT(*), COALESCE(SUM(mp.price_paid), 0) "
                + "FROM dbo.Monthly_pass mp JOIN dbo.Monthly_pass_plan mpp ON mpp.plan_id=mp.plan_id "
                + "LEFT JOIN dbo.Parking_area a ON a.area_id=mpp.area_id "
                + "LEFT JOIN dbo.Floor f ON f.floor_id=a.floor_id "
                + "WHERE " + MONTHLY_PASS_PURCHASE_DATE
                + ">=? AND " + MONTHLY_PASS_PURCHASE_DATE
                + "<? AND COALESCE(mp.total_paid,0)>0");
        appendFacilityFilters(purchaseSql, purchaseParams, filter,
                "f.building_id", "f.floor_id", "a.area_id", "mp.vehicle_type_id");
        purchaseSql.append(" GROUP BY ").append(purchaseExpression);
        addTimeRows(result, listRows(em, purchaseSql.toString(), purchaseParams));

        List<Object> renewalParams = dateParams(filter);
        String renewalExpression = timeExpression(MONTHLY_PASS_RENEWAL_DATE, grouping);
        StringBuilder renewalSql = new StringBuilder(
                "SELECT " + renewalExpression + ", COUNT(*), COALESCE(SUM(mpr.price_snapshot), 0) "
                + "FROM dbo.Monthly_pass_renewal mpr "
                + "JOIN dbo.Monthly_pass mp ON mp.pass_id=mpr.pass_id "
                + "JOIN dbo.Monthly_pass_plan mpp ON mpp.plan_id=mp.plan_id "
                + "LEFT JOIN dbo.Parking_area a ON a.area_id=mpp.area_id "
                + "LEFT JOIN dbo.Floor f ON f.floor_id=a.floor_id "
                + "WHERE " + MONTHLY_PASS_RENEWAL_DATE
                + ">=? AND " + MONTHLY_PASS_RENEWAL_DATE
                + "<? AND UPPER(mpr.status)='VERIFIED'");
        appendFacilityFilters(renewalSql, renewalParams, filter,
                "f.building_id", "f.floor_id", "a.area_id", "mp.vehicle_type_id");
        renewalSql.append(" GROUP BY ").append(renewalExpression);
        addTimeRows(result, listRows(em, renewalSql.toString(), renewalParams));
        return result;
    }

    private void addTimeRows(List<TimeMetricRow> target, List<Object[]> rows) {
        for (Object[] row : rows) {
            target.add(new TimeMetricRow(text(row[0]), intValue(row[1]), decimal(row[2])));
        }
    }

    private List<TimeMetricRow> mergeTimeRows(List<TimeMetricRow> rows) {
        Map<String, Object[]> totals = new TreeMap<String, Object[]>();
        for (TimeMetricRow row : rows) {
            Object[] total = totals.get(row.label);
            if (total == null) {
                totals.put(row.label, new Object[] { Integer.valueOf(row.count), row.revenue });
            } else {
                total[0] = Integer.valueOf(((Integer) total[0]).intValue() + row.count);
                total[1] = ((BigDecimal) total[1]).add(row.revenue);
            }
        }
        List<TimeMetricRow> result = new ArrayList<TimeMetricRow>();
        for (Map.Entry<String, Object[]> entry : totals.entrySet()) {
            Object[] total = entry.getValue();
            result.add(new TimeMetricRow(entry.getKey(), ((Integer) total[0]).intValue(),
                    (BigDecimal) total[1]));
        }
        return result;
    }

    private void loadNamedBreakdowns(EntityManager em, AnalyticsFilter filter, ReportData report) {
        report.bySource.addAll(paymentSourceRows(em, filter));
        String source = filter.getRevenueSource();
        if (source == null || "MONTHLY_PASS".equals(source)) {
            Object[] monthlyPass = monthlyPassRevenue(em, filter);
            if (intValue(monthlyPass[0]) > 0) {
                report.bySource.add(new NamedMetricRow(
                        "MONTHLY_PASS", intValue(monthlyPass[0]), decimal(monthlyPass[1])));
            }
        }
        if ((source == null || "REFUND".equals(source)) && report.revenue.refundCount > 0) {
            report.bySource.add(new NamedMetricRow(
                    "REFUND", report.revenue.refundCount, report.revenue.refundAmount.negate()));
        }
        if ((source == null || "ADJUSTMENT".equals(source)) && report.revenue.adjustmentCount > 0) {
            report.bySource.add(new NamedMetricRow(
                    "ADJUSTMENT", report.revenue.adjustmentCount, report.revenue.adjustmentAmount));
        }
        List<NamedMetricRow> vehicleRows = namedPaymentRows(em, filter,
                "COALESCE(vt.type_name, 'Unknown')", "COALESCE(vt.type_name, 'Unknown')");
        List<NamedMetricRow> floorRows = namedPaymentRows(em, filter,
                "COALESCE(NULLIF(f.name, ''), f.floor_code, 'Booking floor unavailable')",
                "COALESCE(NULLIF(f.name, ''), f.floor_code, 'Booking floor unavailable')");
        if (source == null || "MONTHLY_PASS".equals(source)) {
            vehicleRows.addAll(monthlyPassNamedRows(em, filter, true));
            floorRows.addAll(monthlyPassNamedRows(em, filter, false));
        }
        report.byVehicleType.addAll(mergeNamedRows(vehicleRows));
        report.byFloor.addAll(mergeNamedRows(floorRows));
    }

    private List<NamedMetricRow> monthlyPassNamedRows(EntityManager em,
            AnalyticsFilter filter, boolean byVehicleType) {
        List<NamedMetricRow> result = new ArrayList<NamedMetricRow>();
        String label = byVehicleType
                ? "COALESCE(vt.type_name, 'Unknown')"
                : "COALESCE(NULLIF(f.name, ''), f.floor_code, 'All floors / no fixed area')";
        String vehicleJoin = byVehicleType
                ? " LEFT JOIN dbo.Vehicle_type vt ON vt.vehicle_type_id=mp.vehicle_type_id " : " ";

        List<Object> purchaseParams = dateParams(filter);
        StringBuilder purchaseSql = new StringBuilder(
                "SELECT " + label + ", COUNT(*), COALESCE(SUM(mp.price_paid), 0) "
                + "FROM dbo.Monthly_pass mp JOIN dbo.Monthly_pass_plan mpp ON mpp.plan_id=mp.plan_id "
                + "LEFT JOIN dbo.Parking_area a ON a.area_id=mpp.area_id "
                + "LEFT JOIN dbo.Floor f ON f.floor_id=a.floor_id " + vehicleJoin
                + "WHERE " + MONTHLY_PASS_PURCHASE_DATE
                + ">=? AND " + MONTHLY_PASS_PURCHASE_DATE
                + "<? AND COALESCE(mp.total_paid,0)>0");
        appendFacilityFilters(purchaseSql, purchaseParams, filter,
                "f.building_id", "f.floor_id", "a.area_id", "mp.vehicle_type_id");
        purchaseSql.append(" GROUP BY ").append(label);
        addNamedRows(result, listRows(em, purchaseSql.toString(), purchaseParams));

        List<Object> renewalParams = dateParams(filter);
        StringBuilder renewalSql = new StringBuilder(
                "SELECT " + label + ", COUNT(*), COALESCE(SUM(mpr.price_snapshot), 0) "
                + "FROM dbo.Monthly_pass_renewal mpr "
                + "JOIN dbo.Monthly_pass mp ON mp.pass_id=mpr.pass_id "
                + "JOIN dbo.Monthly_pass_plan mpp ON mpp.plan_id=mp.plan_id "
                + "LEFT JOIN dbo.Parking_area a ON a.area_id=mpp.area_id "
                + "LEFT JOIN dbo.Floor f ON f.floor_id=a.floor_id " + vehicleJoin
                + "WHERE " + MONTHLY_PASS_RENEWAL_DATE
                + ">=? AND " + MONTHLY_PASS_RENEWAL_DATE
                + "<? AND UPPER(mpr.status)='VERIFIED'");
        appendFacilityFilters(renewalSql, renewalParams, filter,
                "f.building_id", "f.floor_id", "a.area_id", "mp.vehicle_type_id");
        renewalSql.append(" GROUP BY ").append(label);
        addNamedRows(result, listRows(em, renewalSql.toString(), renewalParams));
        return result;
    }

    private void addNamedRows(List<NamedMetricRow> target, List<Object[]> rows) {
        for (Object[] row : rows) {
            target.add(new NamedMetricRow(text(row[0]), intValue(row[1]), decimal(row[2])));
        }
    }

    private List<NamedMetricRow> mergeNamedRows(List<NamedMetricRow> rows) {
        Map<String, Object[]> totals = new TreeMap<String, Object[]>();
        for (NamedMetricRow row : rows) {
            Object[] total = totals.get(row.label);
            if (total == null) {
                totals.put(row.label, new Object[] { Integer.valueOf(row.count), row.revenue });
            } else {
                total[0] = Integer.valueOf(((Integer) total[0]).intValue() + row.count);
                total[1] = ((BigDecimal) total[1]).add(row.revenue);
            }
        }
        List<NamedMetricRow> result = new ArrayList<NamedMetricRow>();
        for (Map.Entry<String, Object[]> entry : totals.entrySet()) {
            Object[] total = entry.getValue();
            result.add(new NamedMetricRow(entry.getKey(), ((Integer) total[0]).intValue(),
                    (BigDecimal) total[1]));
        }
        return result;
    }

    private List<NamedMetricRow> namedPaymentRows(EntityManager em, AnalyticsFilter filter,
            String labelExpression, String groupExpression) {
        List<Object> params = dateParams(filter);
        String filters = revenuePaymentFilters(filter, params);
        String amount = paymentAmountExpression(filter);
        List<Object[]> rows = listRows(em,
                "SELECT " + labelExpression + ", COUNT(*), COALESCE(SUM(" + amount + "), 0) "
                + "FROM dbo.Payment p JOIN dbo.Ticket t ON t.ticket_id = p.ticket_id" + TICKET_RELATIONS
                + " WHERE p.payment_time >= ? AND p.payment_time < ? AND " + SETTLED_PAYMENT_PREDICATE
                + filters + " GROUP BY " + groupExpression + " ORDER BY " + groupExpression, params);
        List<NamedMetricRow> result = new ArrayList<NamedMetricRow>();
        for (Object[] row : rows) {
            result.add(new NamedMetricRow(text(row[0]), intValue(row[1]), decimal(row[2])));
        }
        return result;
    }

    /** Splits booking revenue and overdue fees into distinct finance sources. */
    private List<NamedMetricRow> paymentSourceRows(EntityManager em, AnalyticsFilter filter) {
        List<NamedMetricRow> result = new ArrayList<NamedMetricRow>();
        String source = filter.getRevenueSource();
        if (source == null || "WALK_IN".equals(source) || "STANDARD_BOOKING".equals(source)) {
            List<Object> params = dateParams(filter);
            StringBuilder filters = new StringBuilder();
            appendFacilityFilters(filters, params, filter,
                    "f.building_id", "f.floor_id", "a.area_id", "vt.vehicle_type_id");
            if (source != null) {
                filters.append(" AND ").append(PAYMENT_SOURCE_EXPRESSION).append(" = ?");
                params.add(source);
            }
            addNamedRows(result, listRows(em,
                    "SELECT " + PAYMENT_SOURCE_EXPRESSION + ", COUNT(*), COALESCE(SUM("
                    + CORE_PAYMENT_AMOUNT + "),0) FROM dbo.Payment p "
                    + "JOIN dbo.Ticket t ON t.ticket_id=p.ticket_id" + TICKET_RELATIONS
                    + " WHERE p.payment_time>=? AND p.payment_time<? AND "
                    + SETTLED_PAYMENT_PREDICATE + filters
                    + " GROUP BY " + PAYMENT_SOURCE_EXPRESSION
                    + " ORDER BY " + PAYMENT_SOURCE_EXPRESSION, params));
        }
        if (source == null || "OVERDUE_FEE".equals(source)) {
            List<Object> params = dateParams(filter);
            StringBuilder filters = new StringBuilder();
            appendFacilityFilters(filters, params, filter,
                    "f.building_id", "f.floor_id", "a.area_id", "vt.vehicle_type_id");
            Object[] overdue = singleRow(em,
                    "SELECT COUNT(*), COALESCE(SUM(" + OVERDUE_PAYMENT_AMOUNT + "),0) "
                    + "FROM dbo.Payment p JOIN dbo.Ticket t ON t.ticket_id=p.ticket_id"
                    + TICKET_RELATIONS + " WHERE p.payment_time>=? AND p.payment_time<? AND "
                    + SETTLED_PAYMENT_PREDICATE + " AND " + OVERDUE_PAYMENT_AMOUNT + ">0"
                    + filters, params);
            if (intValue(overdue[0]) > 0) {
                result.add(new NamedMetricRow("OVERDUE_FEE",
                        intValue(overdue[0]), decimal(overdue[1])));
            }
        }
        return result;
    }

    private void loadPaymentStatuses(EntityManager em, AnalyticsFilter filter, List<NamedMetricRow> target) {
        List<Object> params = dateParams(filter);
        String filters = revenuePaymentFilters(filter, params);
        List<Object[]> rows = listRows(em,
                "SELECT COALESCE(NULLIF(UPPER(LTRIM(RTRIM(p.status))), ''), 'UNKNOWN'), COUNT(*), 0 "
                + "FROM dbo.Payment p JOIN dbo.Ticket t ON t.ticket_id = p.ticket_id" + TICKET_RELATIONS
                + " WHERE p.payment_time >= ? AND p.payment_time < ?" + filters
                + " GROUP BY COALESCE(NULLIF(UPPER(LTRIM(RTRIM(p.status))), ''), 'UNKNOWN') ORDER BY COUNT(*) DESC",
                params);
        for (Object[] row : rows) {
            target.add(new NamedMetricRow(text(row[0]), intValue(row[1]), BigDecimal.ZERO));
        }
    }

    private BigDecimal calculateUtilization(EntityManager em, AnalyticsFilter filter) {
        List<Object> slotParams = new ArrayList<Object>();
        int slotCount = intValue(scalar(em,
                "SELECT COUNT(*) FROM dbo.Parking_slot s JOIN dbo.Parking_area a ON a.area_id = s.area_id "
                + "LEFT JOIN dbo.Floor f ON f.floor_id = a.floor_id WHERE s.is_active = 1"
                + slotFilters(filter, slotParams), slotParams));
        if (slotCount == 0) {
            return BigDecimal.ZERO;
        }

        Date start = filter.getStartTime();
        Date end = filter.getEndExclusiveTime();
        List<Object> params = new ArrayList<Object>();
        params.add(start); params.add(start); params.add(end); params.add(end);
        params.add(end); params.add(start); params.add(end);
        String filters = ticketFilters(filter, params);
        Number occupiedMinutes = number(scalar(em,
                "SELECT COALESCE(SUM(CASE WHEN t.entry_time IS NULL THEN 0 ELSE "
                + "CASE WHEN DATEDIFF(minute, CASE WHEN t.entry_time < ? THEN ? ELSE t.entry_time END, "
                + "CASE WHEN COALESCE(t.check_out_time, ?) > ? THEN ? ELSE COALESCE(t.check_out_time, ?) END) < 0 "
                + "THEN 0 ELSE DATEDIFF(minute, CASE WHEN t.entry_time < ? THEN ? ELSE t.entry_time END, "
                + "CASE WHEN COALESCE(t.check_out_time, ?) > ? THEN ? ELSE COALESCE(t.check_out_time, ?) END) END END), 0) "
                + "FROM dbo.Ticket t" + TICKET_RELATIONS
                + " WHERE t.entry_time < ? AND COALESCE(t.check_out_time, ?) >= ?" + filters,
                utilizationParams(start, end, filter)));

        long rangeMinutes = Math.max(1L, Duration.between(
                filter.getStartDate().atStartOfDay(), filter.getEndDate().plusDays(1).atStartOfDay()).toMinutes());
        BigDecimal capacity = BigDecimal.valueOf(slotCount).multiply(BigDecimal.valueOf(rangeMinutes));
        return new BigDecimal(occupiedMinutes.toString()).multiply(new BigDecimal("100"))
                .divide(capacity, 2, RoundingMode.HALF_UP);
    }

    private List<Object> utilizationParams(Date start, Date end, AnalyticsFilter filter) {
        List<Object> params = new ArrayList<Object>();
        params.add(start); params.add(start);
        params.add(end); params.add(end); params.add(end); params.add(end);
        params.add(start); params.add(start);
        params.add(end); params.add(end); params.add(end); params.add(end);
        params.add(end); params.add(end); params.add(start);
        ticketFilters(filter, params);
        return params;
    }

    private String ticketFilters(AnalyticsFilter filter, List<Object> params) {
        StringBuilder sql = new StringBuilder();
        appendFacilityFilters(sql, params, filter, "f.building_id", "f.floor_id", "a.area_id", "vt.vehicle_type_id");
        if (filter.getRevenueSource() != null) {
            sql.append(" AND ").append(SOURCE_EXPRESSION).append(" = ?");
            params.add(filter.getRevenueSource());
        }
        return sql.toString();
    }

    private String revenuePaymentFilters(AnalyticsFilter filter, List<Object> params) {
        StringBuilder sql = new StringBuilder();
        appendFacilityFilters(sql, params, filter, "f.building_id", "f.floor_id", "a.area_id", "vt.vehicle_type_id");
        String source = filter.getRevenueSource();
        if (source == null) {
            sql.append(" AND ").append(PAYMENT_SOURCE_EXPRESSION).append(" <> 'MONTHLY_PASS'");
        } else if ("WALK_IN".equals(source) || "STANDARD_BOOKING".equals(source)) {
            sql.append(" AND ").append(PAYMENT_SOURCE_EXPRESSION).append(" = ?");
            params.add(source);
        } else if ("OVERDUE_FEE".equals(source)) {
            sql.append(" AND ").append(PAYMENT_SOURCE_EXPRESSION).append(" <> 'MONTHLY_PASS'")
                    .append(" AND ").append(OVERDUE_PAYMENT_AMOUNT).append(" > 0");
        } else if (source != null) {
            sql.append(" AND 1=0");
        }
        return sql.toString();
    }

    private String paymentAmountExpression(AnalyticsFilter filter) {
        String source = filter.getRevenueSource();
        if ("OVERDUE_FEE".equals(source)) {
            return OVERDUE_PAYMENT_AMOUNT;
        }
        if ("WALK_IN".equals(source) || "STANDARD_BOOKING".equals(source)) {
            return CORE_PAYMENT_AMOUNT;
        }
        return "COALESCE(p.final_amount,0)";
    }

    private String adjustmentFilters(AnalyticsFilter filter, List<Object> params) {
        StringBuilder sql = new StringBuilder();
        appendFacilityFilters(sql, params, filter,
                "f.building_id", "f.floor_id", "a.area_id", "vt.vehicle_type_id");
        String source = filter.getRevenueSource();
        if ("REFUND".equals(source)) {
            sql.append(" AND LOWER(ra.adjustment_type)='refund'");
        } else if ("ADJUSTMENT".equals(source)) {
            sql.append(" AND LOWER(ra.adjustment_type)<>'refund'");
        } else if (source != null) {
            sql.append(" AND 1=0");
        }
        return sql.toString();
    }

    private String slotFilters(AnalyticsFilter filter, List<Object> params) {
        StringBuilder sql = new StringBuilder();
        appendFacilityFilters(sql, params, filter, "f.building_id", "f.floor_id", "a.area_id", "s.vehicle_type_id");
        return sql.toString();
    }

    private boolean hasFacilityFilter(AnalyticsFilter filter) {
        return filter.getBuildingId() != null
                || filter.getFloorId() != null
                || filter.getAreaId() != null
                || filter.getVehicleTypeId() != null;
    }

    private void appendFacilityFilters(StringBuilder sql, List<Object> params, AnalyticsFilter filter,
            String buildingColumn, String floorColumn, String areaColumn, String vehicleTypeColumn) {
        if (filter.getBuildingId() != null) {
            sql.append(" AND ").append(buildingColumn).append(" = ?");
            params.add(filter.getBuildingId());
        }
        if (filter.getFloorId() != null) {
            sql.append(" AND ").append(floorColumn).append(" = ?");
            params.add(filter.getFloorId());
        }
        if (filter.getAreaId() != null) {
            sql.append(" AND ").append(areaColumn).append(" = ?");
            params.add(filter.getAreaId());
        }
        if (filter.getVehicleTypeId() != null) {
            sql.append(" AND ").append(vehicleTypeColumn).append(" = ?");
            params.add(filter.getVehicleTypeId());
        }
    }

    private List<Object> dateParams(AnalyticsFilter filter) {
        List<Object> params = new ArrayList<Object>();
        params.add(filter.getStartTime());
        params.add(filter.getEndExclusiveTime());
        return params;
    }

    private List<Object> repeatedDateParams(AnalyticsFilter filter, int repeats) {
        List<Object> params = new ArrayList<Object>();
        for (int i = 0; i < repeats; i++) {
            params.add(filter.getStartTime());
            params.add(filter.getEndExclusiveTime());
        }
        return params;
    }

    @SuppressWarnings("unchecked")
    private List<Object[]> listRows(EntityManager em, String sql, List<Object> params) {
        return bind(em.createNativeQuery(sql), params).getResultList();
    }

    private Object[] singleRow(EntityManager em, String sql, List<Object> params) {
        return (Object[]) bind(em.createNativeQuery(sql), params).getSingleResult();
    }

    private Object scalar(EntityManager em, String sql, List<Object> params) {
        return bind(em.createNativeQuery(sql), params).getSingleResult();
    }

    private Query bind(Query query, List<Object> params) {
        for (int index = 0; index < params.size(); index++) {
            query.setParameter(index + 1, params.get(index));
        }
        return query;
    }

    private void addOptions(List<Option> target, List<Object[]> rows) {
        for (Object[] row : rows) {
            target.add(new Option(intValue(row[0]), text(row[1])));
        }
    }

    private static Number number(Object value) {
        return value instanceof Number ? (Number) value : Integer.valueOf(0);
    }

    private static int intValue(Object value) { return number(value).intValue(); }
    private static Integer nullableInt(Object value) { return value == null ? null : Integer.valueOf(intValue(value)); }
    private static String text(Object value) { return value == null ? "" : String.valueOf(value); }

    private static BigDecimal decimal(Object value) {
        if (value instanceof BigDecimal) return (BigDecimal) value;
        if (value instanceof Number) return new BigDecimal(value.toString());
        return BigDecimal.ZERO;
    }

    public static final class FilterOptions {
        public final List<Option> buildings = new ArrayList<Option>();
        public final List<FloorOption> floors = new ArrayList<FloorOption>();
        public final List<AreaOption> areas = new ArrayList<AreaOption>();
        public final List<Option> vehicleTypes = new ArrayList<Option>();
        public final List<String> revenueSources = new ArrayList<String>();
        public final boolean buildingSupported = true;
        public final String buildingNote = "";
    }

    public static class Option {
        public final int id;
        public final String name;
        public Option(int id, String name) { this.id = id; this.name = name; }
    }

    public static final class FloorOption extends Option {
        public final Integer buildingId;
        public FloorOption(int id, String name, Integer buildingId) {
            super(id, name);
            this.buildingId = buildingId;
        }
    }

    public static final class AreaOption extends Option {
        public final Integer floorId;
        public AreaOption(int id, String name, Integer floorId) {
            super(id, name);
            this.floorId = floorId;
        }
    }

    public static final class SlotMetrics {
        public int total;
        public int available;
        public int occupied;
        public int reserved;
        public int maintenance;
        public int inactive;
    }

    public static final class SystemTotals {
        public int buildings;
        public int floors;
        public int zones;
        public int passTypes;
        public int vehicleTypes;
        public int customerAccounts;
        public int staffAccounts;
    }

    public static final class OperationalSignals {
        public int visitedVehicles;
        public int refundedCustomers;
        public int blacklistedAccounts;
        public int customerDebts;
        public int issues;
        public int feedbacks;
    }

    public static final class SessionMetrics {
        public int total;
        public int active;
        public int completed;
        public BigDecimal averageDurationMinutes = BigDecimal.ZERO;
    }

    public static final class MonthlyPassMetrics {
        public int purchased;
        public int active;
    }

    public static final class RevenueMetrics {
        public int bookingTransactions;
        public BigDecimal bookingAmount = BigDecimal.ZERO;
        public int monthlyPassTransactions;
        public int monthlyPassPurchases;
        public int monthlyPassRenewals;
        public BigDecimal monthlyPassAmount = BigDecimal.ZERO;
        public int settledTransactions;
        public BigDecimal settledAmount = BigDecimal.ZERO;
        public int refundCount;
        public BigDecimal refundAmount = BigDecimal.ZERO;
        public int adjustmentCount;
        public BigDecimal adjustmentAmount = BigDecimal.ZERO;
    }

    public static final class ReservationMetrics {
        public int total;
        public int awaitingArrival;
        public int todayScheduled;
        public int advancePipeline;
        public int overdue;
    }

    public static final class DashboardData {
        public final String startDate;
        public final String endDate;
        public int customers;
        public int vehicles;
        public final SystemTotals systemTotals = new SystemTotals();
        public final OperationalSignals operationalSignals = new OperationalSignals();
        public final SlotMetrics slots = new SlotMetrics();
        public final ReservationMetrics reservations = new ReservationMetrics();
        public final SessionMetrics sessions = new SessionMetrics();
        public final RevenueMetrics revenue = new RevenueMetrics();
        public final MonthlyPassMetrics monthlyPasses = new MonthlyPassMetrics();
        public final List<ZoneRow> zones = new ArrayList<ZoneRow>();
        public final List<NamedMetricRow> vehicleTypes = new ArrayList<NamedMetricRow>();
        public final List<NamedMetricRow> registeredVehicleTypes =
                new ArrayList<NamedMetricRow>();
        public final List<ActiveVehicleRow> activeVehicles = new ArrayList<ActiveVehicleRow>();
        public final List<ActivityRow> activities = new ArrayList<ActivityRow>();
        public DashboardData(AnalyticsFilter filter) {
            startDate = filter.getStartDate().toString();
            endDate = filter.getEndDate().toString();
        }
    }

    public static final class ReportData {
        public final String startDate;
        public final String endDate;
        public int totalSessions;
        public int activeSessions;
        public int completedSessions;
        public BigDecimal averageDurationMinutes = BigDecimal.ZERO;
        public BigDecimal slotUtilizationRate = BigDecimal.ZERO;
        public final RevenueMetrics revenue = new RevenueMetrics();
        public final List<TimeMetricRow> nonMonthlyPassByDay = new ArrayList<TimeMetricRow>();
        public final List<TimeMetricRow> nonMonthlyPassByWeek = new ArrayList<TimeMetricRow>();
        public final List<TimeMetricRow> nonMonthlyPassByMonth = new ArrayList<TimeMetricRow>();
        public final List<TimeMetricRow> monthlyPassByDay = new ArrayList<TimeMetricRow>();
        public final List<TimeMetricRow> monthlyPassByWeek = new ArrayList<TimeMetricRow>();
        public final List<TimeMetricRow> monthlyPassByMonth = new ArrayList<TimeMetricRow>();
        public final List<TimeMetricRow> comparisonByDay = new ArrayList<TimeMetricRow>();
        public final List<TimeMetricRow> comparisonByMonth = new ArrayList<TimeMetricRow>();
        public final List<TimeMetricRow> comparisonByYear = new ArrayList<TimeMetricRow>();
        public final List<TimeMetricRow> selectedComparison = new ArrayList<TimeMetricRow>();
        public final List<TransactionHistoryRow> transactionHistory =
                new ArrayList<TransactionHistoryRow>();
        public final List<TimeMetricRow> byDay = new ArrayList<TimeMetricRow>();
        public final List<TimeMetricRow> byWeek = new ArrayList<TimeMetricRow>();
        public final List<TimeMetricRow> byMonth = new ArrayList<TimeMetricRow>();
        public final List<NamedMetricRow> bySource = new ArrayList<NamedMetricRow>();
        public final List<NamedMetricRow> byVehicleType = new ArrayList<NamedMetricRow>();
        public final List<NamedMetricRow> byFloor = new ArrayList<NamedMetricRow>();
        public final List<NamedMetricRow> paymentStatuses = new ArrayList<NamedMetricRow>();
        public ReportData(AnalyticsFilter filter) {
            startDate = filter.getStartDate().toString();
            endDate = filter.getEndDate().toString();
        }
    }

    public static final class ZoneRow {
        public final int areaId;
        public final String areaCode;
        public final String floorCode;
        public final int total;
        public final int occupied;
        public ZoneRow(int areaId, String areaCode, String floorCode, int total, int occupied) {
            this.areaId = areaId; this.areaCode = areaCode; this.floorCode = floorCode;
            this.total = total; this.occupied = occupied;
        }
    }

    public static class NamedMetricRow {
        public final String label;
        public final int count;
        public final BigDecimal revenue;
        public NamedMetricRow(String label, int count, BigDecimal revenue) {
            this.label = label; this.count = count; this.revenue = revenue;
        }
    }

    public static final class TimeMetricRow extends NamedMetricRow {
        public TimeMetricRow(String label, int count, BigDecimal revenue) {
            super(label, count, revenue);
        }
    }

    public static final class ActivityRow {
        public final String id;
        public final String category;
        public final String action;
        public final String targetType;
        public final String targetId;
        public final String title;
        public final String detail;
        public final String actor;
        public final String createdAt;

        public ActivityRow(String id, String category, String action, String targetType,
                String targetId, String title, String detail, String actor, String createdAt) {
            this.id = id;
            this.category = category;
            this.action = action;
            this.targetType = targetType;
            this.targetId = targetId;
            this.title = title;
            this.detail = detail;
            this.actor = actor;
            this.createdAt = createdAt;
        }
    }

    public static final class ActiveVehicleRow {
        public final int ticketId;
        public final String licensePlate;
        public final String slotCode;
        public final String checkInTime;

        public ActiveVehicleRow(int ticketId, String licensePlate, String slotCode,
                String checkInTime) {
            this.ticketId = ticketId;
            this.licensePlate = licensePlate;
            this.slotCode = slotCode;
            this.checkInTime = checkInTime;
        }
    }

    public static final class TransactionHistoryRow {
        public final String id;
        public final String type;
        public final String createdAt;
        public final String status;
        public final BigDecimal amount;
        public final String customer;
        public final String licensePlate;
        public final String detail;

        public TransactionHistoryRow(String id, String type, String createdAt, String status,
                BigDecimal amount, String customer, String licensePlate, String detail) {
            this.id = id;
            this.type = type;
            this.createdAt = createdAt;
            this.status = status;
            this.amount = amount;
            this.customer = customer;
            this.licensePlate = licensePlate;
            this.detail = detail;
        }
    }
}
