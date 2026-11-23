package dao;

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

/**
 * Read-only analytics repository for dashboard and report modules.
 */
public class AnalyticsJpaController extends BaseJpaDao<Object, Integer> {

    private static final String SETTLED_PAYMENT_PREDICATE =
            "UPPER(BTRIM(p.status)) IN ('PAID','COLLECTED','VERIFIED') AND p.transaction_type = 'CHARGE'";
    private static final String SETTLED_LEDGER_STATUS =
            "UPPER(BTRIM(p.status)) IN ('PAID','COLLECTED','VERIFIED','REFUNDED')";
    private static final String SOURCE_EXPRESSION =
            "CASE WHEN t.monthly_pass_id IS NOT NULL THEN 'MONTHLY_PASS' "
            + "WHEN UPPER(BTRIM(COALESCE(b.source_type,''))) = 'WALK_IN' THEN 'WALK_IN' "
            + "ELSE 'STANDARD_BOOKING' END";
    private static final String PAYMENT_SOURCE_EXPRESSION =
            "COALESCE(NULLIF(UPPER(BTRIM(p.revenue_source)),'')," + SOURCE_EXPRESSION + ")";
    private static final String CORE_PAYMENT_AMOUNT =
            "CASE WHEN COALESCE(p.net_amount,0) > COALESCE(p.overdue_fee,0) "
            + "THEN COALESCE(p.net_amount,0) - COALESCE(p.overdue_fee,0) ELSE 0 END";
    private static final String OVERDUE_PAYMENT_AMOUNT = "COALESCE(p.overdue_fee,0)";
    private static final String MONTHLY_PASS_PURCHASE_DATE = "CAST(mp.start_date AS timestamp)";
    private static final String MONTHLY_PASS_RENEWAL_DATE =
            "CAST((mpr.previous_end_date + INTERVAL '1 day') AS timestamp)";

    private static final String BOOKING_FACILITY_JOINS =
            " LEFT JOIN vehicle bv ON bv.vehicle_id = b.vehicle_id"
            + " LEFT JOIN parking_slot s ON s.slot_id = b.slot_id"
            + " LEFT JOIN parking_area a ON a.area_id = s.area_id"
            + " LEFT JOIN floor f ON f.floor_id = a.floor_id"
            + " LEFT JOIN vehicle_type vt ON vt.vehicle_type_id = COALESCE(bv.vehicle_type_id, s.vehicle_type_id, a.vehicle_type_id)";

    private static final String TICKET_RELATIONS =
            " LEFT JOIN booking b ON t.booking_id = b.booking_id"
            + " LEFT JOIN customer c ON c.customer_id = b.customer_id"
            + " LEFT JOIN vehicle v ON v.vehicle_id = COALESCE(t.vehicle_id, b.vehicle_id)"
            + " LEFT JOIN monthly_pass mp ON t.monthly_pass_id = mp.pass_id"
            + " LEFT JOIN monthly_pass_plan mpp ON mp.plan_id = mpp.plan_id"
            + " LEFT JOIN parking_slot s ON b.slot_id = s.slot_id"
            + " LEFT JOIN parking_area a ON a.area_id = COALESCE(s.area_id, mpp.area_id)"
            + " LEFT JOIN floor f ON f.floor_id = a.floor_id"
            + " LEFT JOIN vehicle_type vt ON vt.vehicle_type_id = "
            + "COALESCE(v.vehicle_type_id, s.vehicle_type_id, mpp.vehicle_type_id)";

    private static final String PAYMENT_RELATIONS =
            " LEFT JOIN payment parent_p ON parent_p.payment_id = p.parent_payment_id"
            + " LEFT JOIN overstay_debt od ON od.overstay_debt_id = COALESCE(p.overstay_debt_id, parent_p.overstay_debt_id)"
            + " LEFT JOIN monthly_pass_renewal mpr ON mpr.renewal_id = COALESCE(p.pass_renewal_id, parent_p.pass_renewal_id)"
            + " LEFT JOIN monthly_pass mp ON mp.pass_id = mpr.pass_id"
            + " LEFT JOIN monthly_pass_plan mpp ON mp.plan_id = mpp.plan_id"
            + " LEFT JOIN ticket t ON t.ticket_id = COALESCE(p.ticket_id, parent_p.ticket_id, od.ticket_id)"
            + " LEFT JOIN booking b ON b.booking_id = COALESCE(p.booking_id, parent_p.booking_id, t.booking_id, od.booking_id)"
            + " LEFT JOIN vehicle v ON v.vehicle_id = COALESCE(t.vehicle_id, b.vehicle_id, mp.vehicle_id)"
            + " LEFT JOIN customer c ON c.customer_id = COALESCE(b.customer_id, mp.customer_id, v.customer_id)"
            + " LEFT JOIN parking_slot s ON b.slot_id = s.slot_id"
            + " LEFT JOIN parking_area a ON a.area_id = COALESCE(s.area_id, mpp.area_id)"
            + " LEFT JOIN floor f ON f.floor_id = a.floor_id"
            + " LEFT JOIN vehicle_type vt ON vt.vehicle_type_id = "
            + "COALESCE(v.vehicle_type_id, s.vehicle_type_id, mpp.vehicle_type_id)";

    private static final String ADJUSTMENT_FROM =
            " FROM payment p"
            + " LEFT JOIN operational_exception oe ON oe.exception_id = p.exception_id"
            + PAYMENT_RELATIONS;

    private static final String PASS_PLAN_JOINS =
            " JOIN vehicle pv ON pv.vehicle_id = mp.vehicle_id"
            + " JOIN monthly_pass_plan mpp ON mpp.plan_id = mp.plan_id"
            + " LEFT JOIN parking_area a ON a.area_id = mpp.area_id"
            + " LEFT JOIN floor f ON f.floor_id = a.floor_id";

    public AnalyticsJpaController(EntityManagerFactory emf) {
        super(emf);
    }

    public FilterOptions getFilterOptions() {
        return withEm(em -> {
            FilterOptions result = new FilterOptions();
            addOptions(result.buildings, nativeRows(em,
                    "SELECT building_id, CONCAT(code, ' / ', name) FROM building "
                    + "WHERE UPPER(BTRIM(status)) = 'ACTIVE' ORDER BY code"));
            for (Object[] row : nativeRows(em,
                    "SELECT floor_id, COALESCE(NULLIF(name, ''), floor_code), building_id FROM floor "
                    + "WHERE UPPER(BTRIM(status)) = 'ACTIVE' ORDER BY floor_code")) {
                result.floors.add(new FloorOption(toInt(row[0]), toStr(row[1]), toNullableInt(row[2])));
            }
            for (Object[] row : nativeRows(em,
                    "SELECT a.area_id, CONCAT(COALESCE(f.floor_code, 'Unassigned'), ' / ', a.area_code), a.floor_id "
                    + "FROM parking_area a LEFT JOIN floor f ON f.floor_id = a.floor_id "
                    + "WHERE UPPER(BTRIM(a.status)) = 'ACTIVE' ORDER BY f.floor_code, a.area_code")) {
                result.areas.add(new AreaOption(toInt(row[0]), toStr(row[1]), toNullableInt(row[2])));
            }
            addOptions(result.vehicleTypes, nativeRows(em,
                    "SELECT vehicle_type_id, type_name FROM vehicle_type WHERE is_active = TRUE ORDER BY type_name"));
            Collections.addAll(result.revenueSources, "WALK_IN", "STANDARD_BOOKING", "MONTHLY_PASS", "OVERDUE_FEE", "REFUND");
            return result;
        });
    }

    public DashboardData getDashboard(AnalyticsFilter filter) {
        return withEm(em -> {
            DashboardData data = new DashboardData(filter);
            loadSystemTotals(em, data.systemTotals);
            loadSlotSnapshot(em, filter, data);
            loadReservationPipeline(em, filter, data);
            loadPeopleMetrics(em, filter, data);
            loadSessionMetrics(em, filter, data);
            loadActiveVehicles(em, filter, data.activeVehicles);
            loadOperationalSignals(em, filter, data.operationalSignals);
            loadRevenueMetrics(em, filter, data.revenue);
            loadMonthlyPassMetrics(em, filter, data);
            loadVehicleBreakdown(em, filter, data.vehicleTypes);
            loadRecentActivities(em, filter, data.activities);
            return data;
        });
    }

    public ReportData getReport(AnalyticsFilter filter) {
        return getReport(filter, null, null, null);
    }

    public ReportData getReport(AnalyticsFilter filter, String comparisonMode,
            String firstPeriod, String secondPeriod) {
        return withEm(em -> {
            ReportData report = new ReportData(filter);
            loadReportSummary(em, filter, report);
            loadRevenueMetrics(em, filter, report.revenue);
            loadTimeBreakdowns(em, filter, report);
            loadComparisonBreakdowns(em, filter, report);
            loadSelectedComparison(em, filter, comparisonMode, firstPeriod, secondPeriod, report.selectedComparison);
            loadNamedBreakdowns(em, filter, report);
            loadPaymentStatuses(em, filter, report.paymentStatuses);
            loadTransactionHistory(em, filter, report.transactionHistory);
            report.slotUtilizationRate = calculateUtilization(em, filter);
            return report;
        });
    }

    private void loadSystemTotals(EntityManager em, SystemTotals totals) {
        Object[] row = nativeSingleRow(em,
                "SELECT "
                + "(SELECT COUNT(*) FROM building WHERE UPPER(BTRIM(status)) IN ('ACTIVE','MAINTENANCE')), "
                + "(SELECT COUNT(*) FROM floor WHERE UPPER(BTRIM(status)) IN ('ACTIVE','MAINTENANCE')), "
                + "(SELECT COUNT(*) FROM parking_area WHERE UPPER(BTRIM(status)) IN ('ACTIVE','MAINTENANCE')), "
                + "(SELECT COUNT(*) FROM monthly_pass_plan WHERE is_active = TRUE), "
                + "(SELECT COUNT(*) FROM vehicle_type WHERE is_active = TRUE), "
                + "(SELECT COUNT(*) FROM customer), "
                + "(SELECT COUNT(*) FROM staff)");
        totals.buildings = toInt(row[0]);
        totals.floors = toInt(row[1]);
        totals.zones = toInt(row[2]);
        totals.passTypes = toInt(row[3]);
        totals.vehicleTypes = toInt(row[4]);
        totals.customerAccounts = toInt(row[5]);
        totals.staffAccounts = toInt(row[6]);
    }

    private void loadOperationalSignals(EntityManager em, AnalyticsFilter filter, OperationalSignals signals) {
        List<Object> visitParams = dateParams(filter);
        String visitFilters = ticketFilters(filter, visitParams);
        signals.visitedVehicles = toInt(nativeScalar(em,
                "SELECT COUNT(DISTINCT COALESCE(CAST(t.vehicle_id AS varchar(30)), NULLIF(v.license_plate, ''))) "
                + "FROM ticket t" + TICKET_RELATIONS
                + " WHERE t.entry_time >= ? AND t.entry_time < ?" + visitFilters, visitParams));

        List<Object> refundParams = dateParams(filter);
        String refundFilters = adjustmentFilters(filter, refundParams);
        signals.refundedCustomers = toInt(nativeScalar(em,
                "SELECT COUNT(DISTINCT COALESCE(CAST(c.customer_id AS varchar(30)), "
                + "NULLIF(LOWER(BTRIM(c.email)), '')))" + ADJUSTMENT_FROM
                + " WHERE p.payment_time >= ? AND p.payment_time < ? "
                + "AND UPPER(BTRIM(p.transaction_type)) = 'REFUND' AND " + SETTLED_LEDGER_STATUS
                + refundFilters, refundParams));

        signals.blacklistedAccounts = countFiltered(em, filter,
                "SELECT COUNT(DISTINCT bl.blacklist_id) FROM blacklist_entry bl "
                + "LEFT JOIN overstay_debt od ON od.overstay_debt_id = bl.source_debt_id "
                + "LEFT JOIN booking b ON b.booking_id = COALESCE(bl.booking_id, od.booking_id)" + BOOKING_FACILITY_JOINS
                + " WHERE bl.created_at >= ? AND bl.created_at < ?");
        signals.customerDebts = countFiltered(em, filter,
                "SELECT COUNT(DISTINCT od.overstay_debt_id) FROM overstay_debt od "
                + "LEFT JOIN ticket tk ON tk.ticket_id = od.ticket_id "
                + "LEFT JOIN booking b ON b.booking_id = COALESCE(od.booking_id, tk.booking_id)" + BOOKING_FACILITY_JOINS
                + " WHERE od.created_at >= ? AND od.created_at < ? "
                + "AND UPPER(BTRIM(od.status)) IN ('PENDING','BLACKLISTED')");
        signals.issues = countFiltered(em, filter,
                "SELECT COUNT(DISTINCT sc.case_id) FROM support_case sc "
                + "LEFT JOIN ticket t ON t.ticket_id = sc.ticket_id "
                + "LEFT JOIN booking b ON b.booking_id = COALESCE(sc.booking_id, t.booking_id) "
                + "LEFT JOIN monthly_pass mp ON mp.pass_id = sc.pass_id "
                + "LEFT JOIN monthly_pass_plan mpp ON mpp.plan_id = mp.plan_id "
                + "LEFT JOIN vehicle v ON v.vehicle_id = COALESCE(t.vehicle_id, b.vehicle_id, mp.vehicle_id) "
                + "LEFT JOIN parking_slot s ON s.slot_id = b.slot_id "
                + "LEFT JOIN parking_area a ON a.area_id = COALESCE(s.area_id, mpp.area_id) "
                + "LEFT JOIN floor f ON f.floor_id = a.floor_id "
                + "LEFT JOIN vehicle_type vt ON vt.vehicle_type_id = COALESCE(v.vehicle_type_id, mpp.vehicle_type_id) "
                + "WHERE UPPER(BTRIM(sc.case_category)) = 'ISSUE' AND sc.created_at >= ? AND sc.created_at < ?");
        signals.feedbacks = countFiltered(em, filter,
                "SELECT COUNT(DISTINCT sc.case_id) FROM support_case sc "
                + "LEFT JOIN customer cust ON cust.customer_id = sc.customer_id "
                + "LEFT JOIN booking b ON "
                + "(sc.customer_id IS NOT NULL AND b.customer_id = sc.customer_id) OR "
                + "(NULLIF(BTRIM(sc.guest_email), '') IS NOT NULL AND EXISTS ("
                + "  SELECT 1 FROM customer fc WHERE fc.customer_id = b.customer_id "
                + "  AND LOWER(BTRIM(fc.email)) = LOWER(BTRIM(sc.guest_email)))) OR "
                + "(NULLIF(BTRIM(sc.guest_plate), '') IS NOT NULL AND EXISTS ("
                + "  SELECT 1 FROM vehicle fv WHERE fv.vehicle_id = b.vehicle_id "
                + "  AND UPPER(BTRIM(fv.license_plate)) = UPPER(BTRIM(sc.guest_plate))))"
                + BOOKING_FACILITY_JOINS
                + " WHERE UPPER(BTRIM(sc.case_category)) = 'FEEDBACK' AND sc.created_at >= ? AND sc.created_at < ?");
    }

    private int countFiltered(EntityManager em, AnalyticsFilter filter, String baseSql) {
        List<Object> params = dateParams(filter);
        StringBuilder sql = new StringBuilder(baseSql);
        appendFacilityFilters(sql, params, filter, "f.building_id", "f.floor_id", "a.area_id", "vt.vehicle_type_id");
        return toInt(nativeScalar(em, sql.toString(), params));
    }

    private void loadSlotSnapshot(EntityManager em, AnalyticsFilter filter, DashboardData data) {
        String slotTicketJoin =
                "FROM parking_slot s JOIN parking_area a ON a.area_id = s.area_id "
                + "LEFT JOIN floor f ON f.floor_id = a.floor_id "
                + "LEFT JOIN booking filtered_booking ON filtered_booking.slot_id = s.slot_id "
                + "LEFT JOIN ticket filtered_ticket ON filtered_ticket.booking_id = filtered_booking.booking_id "
                + "AND filtered_ticket.entry_time >= ? AND filtered_ticket.entry_time < ? "
                + "AND filtered_ticket.check_out_time IS NULL ";
        String occupiedExpr =
                "COUNT(DISTINCT CASE WHEN UPPER(BTRIM(s.status)) <> 'DISABLED' "
                + "AND (UPPER(BTRIM(s.status)) = 'OCCUPIED' OR filtered_ticket.ticket_id IS NOT NULL) THEN s.slot_id END)";

        List<Object> params = dateParams(filter);
        String where = slotFilters(filter, params);
        Object[] summary = nativeSingleRow(em,
                "SELECT COUNT(DISTINCT s.slot_id), " + occupiedExpr + ", "
                + "COUNT(DISTINCT CASE WHEN UPPER(BTRIM(s.status)) = 'EMPTY' "
                + "  AND active_booking.booking_id IS NOT NULL AND filtered_ticket.ticket_id IS NULL THEN s.slot_id END), "
                + "COUNT(DISTINCT CASE WHEN UPPER(BTRIM(s.status)) = 'MAINTENANCE' THEN s.slot_id END), "
                + "COUNT(DISTINCT CASE WHEN UPPER(BTRIM(s.status)) = 'DISABLED' THEN s.slot_id END) "
                + slotTicketJoin
                + "LEFT JOIN booking active_booking ON active_booking.slot_id = s.slot_id "
                + "AND UPPER(BTRIM(active_booking.status)) IN ('ACTIVE', 'PENDING_APPROVAL', 'NEEDS_REVIEW', 'CHECKED_IN') "
                + "AND active_booking.target_time >= LOCALTIMESTAMP(0) - INTERVAL '120 minutes' "
                + "AND active_booking.target_time <= LOCALTIMESTAMP(0) + INTERVAL '24 hours' "
                + "AND NOT EXISTS (SELECT 1 FROM ticket tk WHERE tk.booking_id = active_booking.booking_id AND tk.check_out_time IS NOT NULL) "
                + "WHERE 1 = 1" + where, params);
        data.slots.total = toInt(summary[0]);
        data.slots.occupied = toInt(summary[1]);
        data.slots.reserved = toInt(summary[2]);
        data.slots.maintenance = toInt(summary[3]);
        data.slots.inactive = toInt(summary[4]);
        data.slots.available = Math.max(0,
                data.slots.total - data.slots.occupied - data.slots.reserved
                - data.slots.maintenance - data.slots.inactive);

        params = dateParams(filter);
        where = slotFilters(filter, params);
        for (Object[] row : nativeRows(em,
                "SELECT a.area_id, a.area_code, COALESCE(f.floor_code, 'Unassigned'), "
                + "COUNT(DISTINCT CASE WHEN UPPER(BTRIM(s.status)) <> 'DISABLED' THEN s.slot_id END), "
                + occupiedExpr + " " + slotTicketJoin
                + "WHERE 1 = 1" + where
                + " GROUP BY a.area_id, a.area_code, f.floor_code ORDER BY f.floor_code, a.area_code", params)) {
            data.zones.add(new ZoneRow(toInt(row[0]), toStr(row[1]), toStr(row[2]), toInt(row[3]), toInt(row[4])));
        }
    }

    private void loadReservationPipeline(EntityManager em, AnalyticsFilter filter, DashboardData data) {
        List<Object> params = new ArrayList<Object>();
        StringBuilder where = new StringBuilder();
        appendFacilityFilters(where, params, filter, "f.building_id", "f.floor_id", "a.area_id",
                "COALESCE(v.vehicle_type_id, s.vehicle_type_id, a.vehicle_type_id)");
        Object[] row = nativeSingleRow(em,
                "SELECT "
                + "COUNT(DISTINCT CASE WHEN b.target_time <= LOCALTIMESTAMP(0) + INTERVAL '30 minutes' "
                + "  AND b.target_time >= LOCALTIMESTAMP(0) - INTERVAL '15 minutes' THEN b.booking_id END), "
                + "COUNT(DISTINCT CASE WHEN b.target_time > LOCALTIMESTAMP(0) + INTERVAL '30 minutes' "
                + "  AND b.target_time <= LOCALTIMESTAMP(0) + INTERVAL '24 hours' THEN b.booking_id END), "
                + "COUNT(DISTINCT CASE WHEN b.target_time > LOCALTIMESTAMP(0) + INTERVAL '24 hours' THEN b.booking_id END), "
                + "COUNT(DISTINCT CASE WHEN b.target_time < LOCALTIMESTAMP(0) - INTERVAL '15 minutes' "
                + "  AND COALESCE(b.departure_time, b.target_time + INTERVAL '2 hours') >= LOCALTIMESTAMP(0) - INTERVAL '120 minutes' THEN b.booking_id END), "
                + "COUNT(DISTINCT b.booking_id) "
                + "FROM booking b LEFT JOIN vehicle v ON v.vehicle_id = b.vehicle_id "
                + "LEFT JOIN parking_slot s ON s.slot_id = b.slot_id "
                + "LEFT JOIN parking_area a ON a.area_id = s.area_id LEFT JOIN floor f ON f.floor_id = a.floor_id "
                + "WHERE UPPER(BTRIM(b.status)) IN ('ACTIVE', 'PENDING_APPROVAL', 'NEEDS_REVIEW') "
                + "AND NOT EXISTS (SELECT 1 FROM ticket t WHERE t.booking_id = b.booking_id AND t.check_out_time IS NOT NULL)"
                + where, params);
        data.reservations.awaitingArrival = toInt(row[0]);
        data.reservations.todayScheduled = toInt(row[1]);
        data.reservations.advancePipeline = toInt(row[2]);
        data.reservations.overdue = toInt(row[3]);
        data.reservations.total = toInt(row[4]);
    }

    private void loadPeopleMetrics(EntityManager em, AnalyticsFilter filter, DashboardData data) {
        List<Object> params = dateParams(filter);
        StringBuilder customerSql = new StringBuilder(
                "SELECT COUNT(*) FROM customer c WHERE c.created_at >= ? AND c.created_at < ?");
        if (hasFacilityFilter(filter)) {
            customerSql.append(" AND EXISTS (SELECT 1 FROM booking b").append(BOOKING_FACILITY_JOINS)
                    .append(" WHERE b.customer_id = c.customer_id");
            appendFacilityFilters(customerSql, params, filter, "f.building_id", "f.floor_id", "a.area_id", "vt.vehicle_type_id");
            customerSql.append(")");
        }
        data.customers = toInt(nativeScalar(em, customerSql.toString(), params));

        params = dateParams(filter);
        String sql = "SELECT COUNT(*) FROM vehicle WHERE created_at >= ? AND created_at < ?";
        if (filter.getVehicleTypeId() != null) {
            sql += " AND vehicle_type_id = ?";
            params.add(filter.getVehicleTypeId());
        }
        data.vehicles = toInt(nativeScalar(em, sql, params));

        params = dateParams(filter);
        StringBuilder vehicleTypeSql = new StringBuilder(
                "SELECT COALESCE(vt.type_name, 'Unknown'), COUNT(*) FROM vehicle v "
                + "LEFT JOIN vehicle_type vt ON vt.vehicle_type_id = v.vehicle_type_id "
                + "WHERE v.created_at >= ? AND v.created_at < ?");
        if (filter.getVehicleTypeId() != null) {
            vehicleTypeSql.append(" AND v.vehicle_type_id = ?");
            params.add(filter.getVehicleTypeId());
        }
        vehicleTypeSql.append(" GROUP BY COALESCE(vt.type_name, 'Unknown') ORDER BY COUNT(*) DESC");
        for (Object[] row : nativeRows(em, vehicleTypeSql.toString(), params)) {
            data.registeredVehicleTypes.add(new NamedMetricRow(toStr(row[0]), toInt(row[1]), BigDecimal.ZERO));
        }
    }

    private void loadSessionMetrics(EntityManager em, AnalyticsFilter filter, DashboardData data) {
        Object[] row = querySessionSummary(em, filter, true);
        data.sessions.total = toInt(row[0]);
        data.sessions.active = toInt(row[1]);
        data.sessions.completed = toInt(row[2]);
        data.sessions.averageDurationMinutes = toBigDecimal(row[3]);
    }

    private void loadReportSummary(EntityManager em, AnalyticsFilter filter, ReportData report) {
        Object[] row = querySessionSummary(em, filter, false);
        report.totalSessions = toInt(row[0]);
        report.activeSessions = toInt(row[1]);
        report.completedSessions = toInt(row[2]);
        report.averageDurationMinutes = toBigDecimal(row[3]);
    }

    private Object[] querySessionSummary(EntityManager em, AnalyticsFilter filter, boolean requireEntryForActive) {
        List<Object> params = dateParams(filter);
        String filters = ticketFilters(filter, params);
        String activeCond = requireEntryForActive ? "t.entry_time IS NOT NULL AND t.check_out_time IS NULL" : "t.check_out_time IS NULL";
        String avgCond = requireEntryForActive ? "t.entry_time IS NOT NULL AND t.check_out_time IS NOT NULL" : "t.check_out_time IS NOT NULL";
        return nativeSingleRow(em,
                "SELECT COUNT(*), "
                + "COALESCE(SUM(CASE WHEN " + activeCond + " THEN 1 ELSE 0 END), 0), "
                + "COALESCE(SUM(CASE WHEN t.check_out_time IS NOT NULL THEN 1 ELSE 0 END), 0), "
                + "COALESCE(AVG(CASE WHEN " + avgCond + " THEN CAST(EXTRACT(EPOCH FROM (t.check_out_time - t.entry_time)) / 60.0 AS numeric(18,2)) END), 0) "
                + "FROM ticket t" + TICKET_RELATIONS
                + " WHERE t.entry_time >= ? AND t.entry_time < ?" + filters, params);
    }

    private void loadActiveVehicles(EntityManager em, AnalyticsFilter filter, List<ActiveVehicleRow> target) {
        List<Object> params = dateParams(filter);
        StringBuilder sql = new StringBuilder(
                "SELECT t.ticket_id, COALESCE(NULLIF(v.license_plate,''),'-'), "
                + "COALESCE(NULLIF(s.slot_code,''),'-'), TO_CHAR(t.entry_time, 'YYYY-MM-DD HH24:MI:SS') "
                + "FROM ticket t" + TICKET_RELATIONS
                + " WHERE t.entry_time >= ? AND t.entry_time < ? AND t.check_out_time IS NULL");
        appendFacilityFilters(sql, params, filter, "f.building_id", "f.floor_id", "a.area_id", "vt.vehicle_type_id");
        sql.append(" ORDER BY t.entry_time DESC");
        for (Object[] row : nativeRows(em, sql.toString(), params)) {
            target.add(new ActiveVehicleRow(toInt(row[0]), toStr(row[1]), toStr(row[2]), toStr(row[3])));
        }
    }

    private void loadRevenueMetrics(EntityManager em, AnalyticsFilter filter, RevenueMetrics revenue) {
        String source = filter.getRevenueSource();
        if (source == null || "WALK_IN".equals(source) || "STANDARD_BOOKING".equals(source) || "OVERDUE_FEE".equals(source)) {
            Object[] paid = settledPaymentRevenue(em, filter);
            revenue.bookingTransactions = toInt(paid[0]);
            revenue.bookingAmount = toBigDecimal(paid[1]);
        }
        if (source == null || "MONTHLY_PASS".equals(source)) {
            Object[] monthlyPass = monthlyPassRevenue(em, filter);
            revenue.monthlyPassTransactions = toInt(monthlyPass[0]);
            revenue.monthlyPassAmount = toBigDecimal(monthlyPass[1]);
            revenue.monthlyPassPurchases = toInt(monthlyPass[2]);
            revenue.monthlyPassRenewals = toInt(monthlyPass[3]);
        }
        revenue.settledTransactions = revenue.bookingTransactions + revenue.monthlyPassTransactions;
        revenue.settledAmount = revenue.bookingAmount.add(revenue.monthlyPassAmount);

        List<Object> params = dateParams(filter);
        String filters = adjustmentFilters(filter, params);
        Object[] adjustments = nativeSingleRow(em,
                "SELECT "
                + "COALESCE(SUM(CASE WHEN UPPER(BTRIM(p.transaction_type)) = 'REFUND' THEN ABS(p.net_amount) ELSE 0 END), 0), "
                + "COALESCE(SUM(CASE WHEN UPPER(BTRIM(p.transaction_type)) = 'FINE_ADJUSTMENT' THEN p.net_amount ELSE 0 END), 0), "
                + "COALESCE(SUM(CASE WHEN UPPER(BTRIM(p.transaction_type)) = 'REFUND' THEN 1 ELSE 0 END), 0), "
                + "COALESCE(SUM(CASE WHEN UPPER(BTRIM(p.transaction_type)) = 'FINE_ADJUSTMENT' THEN 1 ELSE 0 END), 0)"
                + ADJUSTMENT_FROM
                + " WHERE p.payment_time >= ? AND p.payment_time < ? "
                + "AND UPPER(BTRIM(p.transaction_type)) IN ('REFUND', 'FINE_ADJUSTMENT') "
                + "AND " + SETTLED_LEDGER_STATUS + filters,
                params);
        revenue.refundAmount = toBigDecimal(adjustments[0]);
        revenue.adjustmentAmount = toBigDecimal(adjustments[1]);
        revenue.refundCount = toInt(adjustments[2]);
        revenue.adjustmentCount = toInt(adjustments[3]);
    }

    private Object[] settledPaymentRevenue(EntityManager em, AnalyticsFilter filter) {
        List<Object> params = dateParams(filter);
        String filters = revenuePaymentFilters(filter, params);
        return nativeSingleRow(em,
                "SELECT COUNT(*), COALESCE(SUM(" + paymentAmountExpression(filter) + "), 0) "
                + "FROM payment p" + PAYMENT_RELATIONS
                + " WHERE p.payment_time >= ? AND p.payment_time < ? AND " + SETTLED_PAYMENT_PREDICATE + filters, params);
    }

    private Object[] monthlyPassRevenue(EntityManager em, AnalyticsFilter filter) {
        List<Object> pParams = dateParams(filter);
        StringBuilder pSql = new StringBuilder(
                "SELECT COUNT(*), COALESCE(SUM(mpr.price_snapshot), 0) "
                + "FROM monthly_pass_renewal mpr "
                + "JOIN monthly_pass mp ON mp.pass_id = mpr.pass_id "
                + "LEFT JOIN payment p ON p.pass_renewal_id = mpr.renewal_id " + PASS_PLAN_JOINS
                + " WHERE mpr.previous_end_date IS NULL "
                + "AND " + MONTHLY_PASS_PURCHASE_DATE + " >= ? AND " + MONTHLY_PASS_PURCHASE_DATE + " < ? "
                + "AND UPPER(BTRIM(mp.status)) <> 'PENDING_PAYMENT' "
                + "AND (p.payment_id IS NULL OR UPPER(BTRIM(p.status)) IN ('PAID','COLLECTED','VERIFIED'))");
        appendFacilityFilters(pSql, pParams, filter, "f.building_id", "f.floor_id", "a.area_id", "pv.vehicle_type_id");
        Object[] purchases = nativeSingleRow(em, pSql.toString(), pParams);

        List<Object> rParams = dateParams(filter);
        StringBuilder rSql = new StringBuilder(
                "SELECT COUNT(*), COALESCE(SUM(mpr.price_snapshot), 0) "
                + "FROM monthly_pass_renewal mpr "
                + "JOIN monthly_pass mp ON mp.pass_id = mpr.pass_id "
                + "LEFT JOIN payment p ON p.pass_renewal_id = mpr.renewal_id " + PASS_PLAN_JOINS
                + " WHERE mpr.previous_end_date IS NOT NULL "
                + "AND " + MONTHLY_PASS_RENEWAL_DATE + " >= ? AND " + MONTHLY_PASS_RENEWAL_DATE + " < ? "
                + "AND (p.payment_id IS NULL OR UPPER(BTRIM(p.status)) IN ('PAID','COLLECTED','VERIFIED'))");
        appendFacilityFilters(rSql, rParams, filter, "f.building_id", "f.floor_id", "a.area_id", "pv.vehicle_type_id");
        Object[] renewals = nativeSingleRow(em, rSql.toString(), rParams);

        return new Object[]{
            Integer.valueOf(toInt(purchases[0]) + toInt(renewals[0])),
            toBigDecimal(purchases[1]).add(toBigDecimal(renewals[1])),
            Integer.valueOf(toInt(purchases[0])),
            Integer.valueOf(toInt(renewals[0]))
        };
    }

    private void loadMonthlyPassMetrics(EntityManager em, AnalyticsFilter filter, DashboardData data) {
        if (filter.getRevenueSource() != null && !"MONTHLY_PASS".equals(filter.getRevenueSource())) {
            return;
        }
        List<Object> params = dateParams(filter);
        StringBuilder sql = new StringBuilder(
                "SELECT COUNT(*), COALESCE(SUM(CASE WHEN UPPER(BTRIM(mp.status)) = 'ACTIVE' THEN 1 ELSE 0 END), 0) "
                + "FROM monthly_pass mp" + PASS_PLAN_JOINS
                + " WHERE mp.created_at >= ? AND mp.created_at < ?");
        appendFacilityFilters(sql, params, filter, "f.building_id", "f.floor_id", "a.area_id", "pv.vehicle_type_id");
        Object[] row = nativeSingleRow(em, sql.toString(), params);
        data.monthlyPasses.purchased = toInt(row[0]);
        data.monthlyPasses.active = toInt(row[1]);
    }

    private void loadVehicleBreakdown(EntityManager em, AnalyticsFilter filter, List<NamedMetricRow> target) {
        List<Object> params = dateParams(filter);
        String filters = ticketFilters(filter, params);
        for (Object[] row : nativeRows(em,
                "SELECT COALESCE(vt.type_name, 'Unknown'), COUNT(*) FROM ticket t" + TICKET_RELATIONS
                + " WHERE t.entry_time >= ? AND t.entry_time < ?" + filters
                + " GROUP BY COALESCE(vt.type_name, 'Unknown') ORDER BY COUNT(*) DESC", params)) {
            target.add(new NamedMetricRow(toStr(row[0]), toInt(row[1]), BigDecimal.ZERO));
        }
    }

    private void loadTimeBreakdowns(EntityManager em, AnalyticsFilter filter, ReportData report) {
        loadTimeBreakdown(em, filter, "DAY", report.nonMonthlyPassByDay, report.monthlyPassByDay, report.byDay);
        loadTimeBreakdown(em, filter, "WEEK", report.nonMonthlyPassByWeek, report.monthlyPassByWeek, report.byWeek);
        loadTimeBreakdown(em, filter, "MONTH", report.nonMonthlyPassByMonth, report.monthlyPassByMonth, report.byMonth);
    }

    private void loadComparisonBreakdowns(EntityManager em, AnalyticsFilter filter, ReportData report) {
        LocalDate anchor = filter.getEndDate();
        LocalDate previousDay = anchor.minusDays(1);
        loadComparisonPair(em, filter, "DAY", previousDay, anchor,
                new String[]{previousDay.toString(), anchor.toString()}, report.comparisonByDay);

        YearMonth currentMonth = YearMonth.from(anchor);
        YearMonth previousMonth = currentMonth.minusMonths(1);
        loadComparisonPair(em, filter, "MONTH", previousMonth.atDay(1), currentMonth.atEndOfMonth(),
                new String[]{previousMonth.toString(), currentMonth.toString()}, report.comparisonByMonth);

        int currentYear = anchor.getYear();
        loadComparisonPair(em, filter, "YEAR", LocalDate.of(currentYear - 1, 1, 1), LocalDate.of(currentYear, 12, 31),
                new String[]{String.valueOf(currentYear - 1), String.valueOf(currentYear)}, report.comparisonByYear);
    }

    private void loadComparisonPair(EntityManager em, AnalyticsFilter filter, String grouping,
            LocalDate start, LocalDate end, String[] labels, List<TimeMetricRow> target) {
        AnalyticsFilter comparisonFilter = new AnalyticsFilter(start, end,
                filter.getBuildingId(), filter.getFloorId(), filter.getAreaId(),
                filter.getVehicleTypeId(), filter.getRevenueSource(), true);
        List<TimeMetricRow> combined = new ArrayList<TimeMetricRow>();
        loadTimeBreakdown(em, comparisonFilter, grouping, new ArrayList<TimeMetricRow>(),
                new ArrayList<TimeMetricRow>(), combined);
        Map<String, TimeMetricRow> byLabel = new TreeMap<String, TimeMetricRow>();
        for (TimeMetricRow row : combined) byLabel.put(row.label, row);
        for (String label : labels) {
            TimeMetricRow row = byLabel.get(label);
            target.add(row == null ? new TimeMetricRow(label, 0, BigDecimal.ZERO) : row);
        }
    }

    private void loadSelectedComparison(EntityManager em, AnalyticsFilter filter, String mode,
            String firstPeriod, String secondPeriod, List<TimeMetricRow> target) {
        if (mode == null || mode.trim().isEmpty() || firstPeriod == null || firstPeriod.trim().isEmpty()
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

    private TimeMetricRow loadComparisonPeriod(EntityManager em, AnalyticsFilter filter, String grouping, String period) {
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
        List<TimeMetricRow> combined = new ArrayList<TimeMetricRow>();
        loadTimeBreakdown(em, periodFilter, grouping, new ArrayList<TimeMetricRow>(),
                new ArrayList<TimeMetricRow>(), combined);
        for (TimeMetricRow row : combined) {
            if (label.equals(row.label)) return row;
        }
        return new TimeMetricRow(label, 0, BigDecimal.ZERO);
    }

    private void loadTransactionHistory(EntityManager em, AnalyticsFilter filter, List<TransactionHistoryRow> target) {
        List<Object> paymentParams = dateParams(filter);
        String paymentFilters = revenuePaymentFilters(filter, paymentParams);
        addTransactionHistoryRows(target, nativeRows(em,
                "SELECT 'PAYMENT-' || CAST(p.payment_id AS varchar(20)), 'PAYMENT', "
                + "TO_CHAR(p.payment_time, 'YYYY-MM-DD HH24:MI:SS'), UPPER(BTRIM(p.status)), "
                + "COALESCE(p.net_amount, 0), COALESCE(NULLIF(c.name,''), 'Customer'), "
                + "COALESCE(NULLIF(v.license_plate,''), '-'), "
                + "CONCAT('Payment #', p.payment_id, ', ', p.revenue_source, "
                + "  CASE WHEN t.ticket_id IS NOT NULL THEN CONCAT(', ticket ', COALESCE(t.ticket_code, CAST(t.ticket_id AS varchar(20)))) "
                + "       WHEN b.booking_id IS NOT NULL THEN CONCAT(', booking #', b.booking_id) "
                + "       ELSE '' END) "
                + "FROM payment p" + PAYMENT_RELATIONS
                + " WHERE p.payment_time >= ? AND p.payment_time < ? AND " + SETTLED_PAYMENT_PREDICATE + paymentFilters,
                paymentParams));

        String source = filter.getRevenueSource();
        if (source == null || "MONTHLY_PASS".equals(source)) {
            List<Object> purchaseParams = dateParams(filter);
            StringBuilder purchaseSql = new StringBuilder(
                    "SELECT 'PASS-' || CAST(mp.pass_id AS varchar(20)), 'SUBSCRIPTION', "
                    + "TO_CHAR(" + MONTHLY_PASS_PURCHASE_DATE + ", 'YYYY-MM-DD HH24:MI:SS'), UPPER(BTRIM(mp.status)), "
                    + "COALESCE(mpr.price_snapshot, mpp.monthly_price, 0), COALESCE(NULLIF(c.name,''), 'Customer'), "
                    + "pv.license_plate, CONCAT(mp.pass_code, ', ', mpp.plan_name, ', valid ', "
                    + "TO_CHAR(mp.start_date, 'YYYY-MM-DD'), ' to ', TO_CHAR(mp.end_date, 'YYYY-MM-DD')) "
                    + "FROM monthly_pass_renewal mpr "
                    + "JOIN monthly_pass mp ON mp.pass_id = mpr.pass_id "
                    + "JOIN customer c ON c.customer_id = mp.customer_id "
                    + "LEFT JOIN payment p ON p.pass_renewal_id = mpr.renewal_id " + PASS_PLAN_JOINS
                    + " WHERE mpr.previous_end_date IS NULL "
                    + "AND " + MONTHLY_PASS_PURCHASE_DATE + " >= ? AND " + MONTHLY_PASS_PURCHASE_DATE + " < ? "
                    + "AND UPPER(BTRIM(mp.status)) <> 'PENDING_PAYMENT' "
                    + "AND (p.payment_id IS NULL OR UPPER(BTRIM(p.status)) IN ('PAID','COLLECTED','VERIFIED'))");
            appendFacilityFilters(purchaseSql, purchaseParams, filter, "f.building_id", "f.floor_id", "a.area_id", "pv.vehicle_type_id");
            addTransactionHistoryRows(target, nativeRows(em, purchaseSql.toString(), purchaseParams));

            List<Object> renewalParams = dateParams(filter);
            StringBuilder renewalSql = new StringBuilder(
                    "SELECT 'RENEWAL-' || CAST(mpr.renewal_id AS varchar(20)), 'RENEWAL', "
                    + "TO_CHAR(" + MONTHLY_PASS_RENEWAL_DATE + ", 'YYYY-MM-DD HH24:MI:SS'), "
                    + "UPPER(BTRIM(COALESCE(p.status, 'VERIFIED'))), "
                    + "COALESCE(mpr.price_snapshot, 0), COALESCE(NULLIF(c.name,''), 'Customer'), "
                    + "pv.license_plate, CONCAT(mp.pass_code, ', renewal valid ', "
                    + "TO_CHAR(" + MONTHLY_PASS_RENEWAL_DATE + ", 'YYYY-MM-DD'), ' to ', TO_CHAR(mpr.new_end_date, 'YYYY-MM-DD')) "
                    + "FROM monthly_pass_renewal mpr "
                    + "JOIN monthly_pass mp ON mp.pass_id = mpr.pass_id "
                    + "JOIN customer c ON c.customer_id = mp.customer_id "
                    + "LEFT JOIN payment p ON p.pass_renewal_id = mpr.renewal_id " + PASS_PLAN_JOINS
                    + " WHERE mpr.previous_end_date IS NOT NULL "
                    + "AND " + MONTHLY_PASS_RENEWAL_DATE + " >= ? AND " + MONTHLY_PASS_RENEWAL_DATE + " < ? "
                    + "AND (p.payment_id IS NULL OR UPPER(BTRIM(p.status)) IN ('PAID','COLLECTED','VERIFIED'))");
            appendFacilityFilters(renewalSql, renewalParams, filter, "f.building_id", "f.floor_id", "a.area_id", "pv.vehicle_type_id");
            addTransactionHistoryRows(target, nativeRows(em, renewalSql.toString(), renewalParams));
        }

        if (source == null || "REFUND".equals(source) || "ADJUSTMENT".equals(source)) {
            List<Object> adjParams = dateParams(filter);
            StringBuilder adjSql = new StringBuilder(
                    "SELECT 'ADJ-' || CAST(p.payment_id AS varchar(20)), "
                    + "CASE WHEN UPPER(BTRIM(p.transaction_type)) = 'REFUND' THEN 'REFUND' ELSE 'ADJUSTMENT' END, "
                    + "TO_CHAR(p.payment_time, 'YYYY-MM-DD HH24:MI:SS'), UPPER(BTRIM(p.status)), COALESCE(p.net_amount, 0), "
                    + "COALESCE(NULLIF(c.name,''), 'Customer'), "
                    + "COALESCE(NULLIF(v.license_plate,''), '-'), "
                    + "CONCAT(UPPER(BTRIM(p.transaction_type)), ' #', p.payment_id, ', note: ', COALESCE(p.note, 'N/A'), "
                    + "  ', reason: ', COALESCE(oe.refund_reason, 'Manual adjustment'))"
                    + ADJUSTMENT_FROM
                    + " WHERE p.payment_time >= ? AND p.payment_time < ? "
                    + "AND UPPER(BTRIM(p.transaction_type)) IN ('REFUND', 'FINE_ADJUSTMENT') "
                    + "AND " + SETTLED_LEDGER_STATUS);
            appendFacilityFilters(adjSql, adjParams, filter, "f.building_id", "f.floor_id", "a.area_id", "vt.vehicle_type_id");
            if ("REFUND".equals(source)) {
                adjSql.append(" AND UPPER(BTRIM(p.transaction_type)) = 'REFUND'");
            } else if ("ADJUSTMENT".equals(source)) {
                adjSql.append(" AND UPPER(BTRIM(p.transaction_type)) = 'FINE_ADJUSTMENT'");
            }
            addTransactionHistoryRows(target, nativeRows(em, adjSql.toString(), adjParams));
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

    private void addTransactionHistoryRows(List<TransactionHistoryRow> target, List<Object[]> rows) {
        for (Object[] row : rows) {
            target.add(new TransactionHistoryRow(toStr(row[0]), toStr(row[1]), toStr(row[2]),
                    toStr(row[3]), toBigDecimal(row[4]), toStr(row[5]), toStr(row[6]), toStr(row[7])));
        }
    }

    private void loadTimeBreakdown(EntityManager em, AnalyticsFilter filter, String grouping,
            List<TimeMetricRow> nonMonthlyPass, List<TimeMetricRow> monthlyPass, List<TimeMetricRow> combined) {
        String source = filter.getRevenueSource();
        if (!"MONTHLY_PASS".equals(source) && !"REFUND".equals(source) && !"ADJUSTMENT".equals(source)) {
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
            return "TO_CHAR(DATE_TRUNC('week', " + column + "), 'YYYY-MM-DD')";
        }
        if ("MONTH".equals(grouping)) return "TO_CHAR(" + column + ", 'YYYY-MM')";
        if ("YEAR".equals(grouping)) return "TO_CHAR(" + column + ", 'YYYY')";
        return "TO_CHAR(" + column + ", 'YYYY-MM-DD')";
    }

    private void loadRecentActivities(EntityManager em, AnalyticsFilter filter, List<ActivityRow> target) {
        List<Object> visitParams = new ArrayList<Object>(dateParams(filter));
        StringBuilder checkInFilters = new StringBuilder();
        appendFacilityFilters(checkInFilters, visitParams, filter, "f.building_id", "f.floor_id", "a.area_id", "vt.vehicle_type_id");
        visitParams.addAll(dateParams(filter));
        StringBuilder checkOutFilters = new StringBuilder();
        appendFacilityFilters(checkOutFilters, visitParams, filter, "f.building_id", "f.floor_id", "a.area_id", "vt.vehicle_type_id");

        addActivityRows(target, nativeRows(em,
                "SELECT event_id, source_type, action_name, target_type, target_id, title, detail, actor, created_at FROM ("
                + "SELECT 'AUDIT-' || CAST(al.audit_id AS varchar(20)) AS event_id, "
                + "CASE WHEN al.staff_id IS NULL THEN 'SYSTEM' ELSE 'STAFF' END AS source_type, al.action AS action_name, "
                + "COALESCE(al.target_type,'') AS target_type, COALESCE(al.target_id,'') AS target_id, "
                + "REPLACE(al.action, '_', ' ') AS title, COALESCE(al.detail,'') AS detail, "
                + "COALESCE(NULLIF(st.name,''),'System') AS actor, TO_CHAR(al.created_at, 'YYYY-MM-DD HH24:MI:SS') AS created_at "
                + "FROM audit_log al LEFT JOIN staff st ON st.staff_id = al.staff_id "
                + "WHERE al.created_at >= ? AND al.created_at < ? UNION ALL "
                + "SELECT 'NOTICE-' || CAST(sn.notification_id AS varchar(20)), 'SYSTEM', sn.event_type, "
                + "COALESCE(sn.entity_type,''), COALESCE(CAST(sn.entity_id AS varchar(80)),''), sn.title, COALESCE(sn.body,''), "
                + "'System', TO_CHAR(sn.created_at, 'YYYY-MM-DD HH24:MI:SS') FROM system_notification sn "
                + "WHERE UPPER(sn.target_role) IN ('ALL','STAFF','MANAGER','ADMIN','USER') "
                + "AND sn.created_at >= ? AND sn.created_at < ?) activity ORDER BY created_at DESC LIMIT 100",
                repeatedDateParams(filter, 2)));

        List<Object> bookingParams = dateParams(filter);
        StringBuilder bookingSql = new StringBuilder(
                "SELECT 'BOOKING-' || CAST(b.booking_id AS varchar(20)), 'USER', "
                + "CASE WHEN b.created_by_staff_id IS NULL THEN 'CUSTOMER_BOOKING_CREATED' ELSE 'STAFF_BOOKING_CREATED' END, "
                + "'Booking', CAST(b.booking_id AS varchar(20)), 'Booking #' || CAST(b.booking_id AS varchar(20)) || ' created', "
                + "CONCAT('Plate ', COALESCE(v.license_plate,'-'), ', slot ', COALESCE(s.slot_code,'-'), ', status ', b.status, ', source ', b.source_type), "
                + "COALESCE(NULLIF(st.name,''), NULLIF(c.name,''), 'Customer'), "
                + "TO_CHAR(b.created_at, 'YYYY-MM-DD HH24:MI:SS') FROM booking b "
                + "LEFT JOIN customer c ON c.customer_id = b.customer_id "
                + "LEFT JOIN vehicle v ON v.vehicle_id = b.vehicle_id "
                + "LEFT JOIN staff st ON st.staff_id = b.created_by_staff_id "
                + "LEFT JOIN parking_slot s ON s.slot_id = b.slot_id LEFT JOIN parking_area a ON a.area_id = s.area_id "
                + "LEFT JOIN floor f ON f.floor_id = a.floor_id WHERE b.created_at >= ? AND b.created_at < ? ");
        appendFacilityFilters(bookingSql, bookingParams, filter, "f.building_id", "f.floor_id", "a.area_id", "v.vehicle_type_id");
        bookingSql.append(" ORDER BY b.created_at DESC LIMIT 100");
        addActivityRows(target, nativeRows(em, bookingSql.toString(), bookingParams));

        addActivityRows(target, nativeRows(em,
                "SELECT 'CUSTOMER-' || CAST(c.customer_id AS varchar(20)), 'USER', "
                + "'CUSTOMER_ACCOUNT_CREATED', 'Customer', CAST(c.customer_id AS varchar(20)), "
                + "'Customer account created', CONCAT(c.name, ' (', COALESCE(c.email, 'guest'), ')'), c.name, "
                + "TO_CHAR(c.created_at, 'YYYY-MM-DD HH24:MI:SS') FROM customer c "
                + "WHERE c.created_at >= ? AND c.created_at < ? ORDER BY c.created_at DESC LIMIT 100",
                dateParams(filter)));

        addActivityRows(target, nativeRows(em,
                "SELECT event_id, source_type, action_name, target_type, target_id, title, detail, actor, created_at FROM ("
                + "SELECT 'CHECKIN-' || CAST(t.ticket_id AS varchar(20)) AS event_id, 'OPERATIONS' AS source_type, "
                + "'VEHICLE_CHECK_IN' AS action_name, 'Ticket' AS target_type, CAST(t.ticket_id AS varchar(20)) AS target_id, "
                + "'Vehicle checked in' AS title, CONCAT('Plate ', COALESCE(v.license_plate,'-'), ', ticket ', COALESCE(t.ticket_code, CAST(t.ticket_id AS varchar(20)))) AS detail, "
                + "COALESCE(NULLIF(st.name,''), NULLIF(c.name,''), 'Customer/System') AS actor, TO_CHAR(t.entry_time, 'YYYY-MM-DD HH24:MI:SS') AS created_at "
                + "FROM ticket t" + TICKET_RELATIONS + " LEFT JOIN staff st ON st.staff_id = t.check_in_by_staff_id "
                + "WHERE t.entry_time >= ? AND t.entry_time < ? " + checkInFilters + " UNION ALL "
                + "SELECT 'CHECKOUT-' || CAST(t.ticket_id AS varchar(20)), 'OPERATIONS', 'VEHICLE_CHECK_OUT', 'Ticket', "
                + "CAST(t.ticket_id AS varchar(20)), 'Vehicle checked out', CONCAT('Plate ', COALESCE(v.license_plate,'-'), ', ticket ', COALESCE(t.ticket_code, CAST(t.ticket_id AS varchar(20)))), "
                + "COALESCE(NULLIF(st.name,''), NULLIF(c.name,''), 'Customer/System'), TO_CHAR(t.check_out_time, 'YYYY-MM-DD HH24:MI:SS') "
                + "FROM ticket t" + TICKET_RELATIONS + " LEFT JOIN staff st ON st.staff_id = t.check_out_by_staff_id "
                + "WHERE t.check_out_time >= ? AND t.check_out_time < ? " + checkOutFilters
                + ") visits ORDER BY created_at DESC LIMIT 100", visitParams));

        List<Object> activityPaymentParams = dateParams(filter);
        StringBuilder activityPaymentSql = new StringBuilder(
                "SELECT 'PAYMENT-' || CAST(p.payment_id AS varchar(20)), 'OPERATIONS', "
                + "'PAYMENT_' || UPPER(BTRIM(p.status)), 'Payment', CAST(p.payment_id AS varchar(20)), "
                + "'Payment ' || LOWER(BTRIM(p.status)), CONCAT('Amount ', p.net_amount, ', source ', p.revenue_source), "
                + "COALESCE(NULLIF(st.name,''), NULLIF(c.name,''), 'Customer/System'), TO_CHAR(p.payment_time, 'YYYY-MM-DD HH24:MI:SS') "
                + "FROM payment p" + PAYMENT_RELATIONS
                + " LEFT JOIN staff st ON st.staff_id = COALESCE(p.verified_by_staff_id, p.collected_by_staff_id) "
                + "WHERE p.payment_time >= ? AND p.payment_time < ? ");
        appendFacilityFilters(activityPaymentSql, activityPaymentParams, filter, "f.building_id", "f.floor_id", "a.area_id", "vt.vehicle_type_id");
        activityPaymentSql.append(" ORDER BY p.payment_time DESC LIMIT 100");
        addActivityRows(target, nativeRows(em, activityPaymentSql.toString(), activityPaymentParams));

        List<Object> passActivityParams = new ArrayList<Object>(dateParams(filter));
        StringBuilder passPurchaseFilters = new StringBuilder();
        appendFacilityFilters(passPurchaseFilters, passActivityParams, filter, "f.building_id", "f.floor_id", "a.area_id", "pv.vehicle_type_id");
        passActivityParams.addAll(dateParams(filter));
        StringBuilder passRenewalFilters = new StringBuilder();
        appendFacilityFilters(passRenewalFilters, passActivityParams, filter, "f.building_id", "f.floor_id", "a.area_id", "pv.vehicle_type_id");
        addActivityRows(target, nativeRows(em,
                "SELECT event_id, source_type, action_name, target_type, target_id, title, detail, actor, created_at FROM ("
                + "SELECT 'PASS-' || CAST(mp.pass_id AS varchar(20)) AS event_id, 'USER' AS source_type, "
                + "'CUSTOMER_MONTHLY_PASS_PURCHASED' AS action_name, 'Monthly_pass' AS target_type, CAST(mp.pass_id AS varchar(20)) AS target_id, "
                + "'Monthly pass purchased' AS title, CONCAT(mp.pass_code, ', plate ', pv.license_plate, ', status ', mp.status) AS detail, "
                + "COALESCE(NULLIF(c.name,''), 'Customer') AS actor, TO_CHAR(mp.created_at, 'YYYY-MM-DD HH24:MI:SS') AS created_at "
                + "FROM monthly_pass mp JOIN customer c ON c.customer_id = mp.customer_id" + PASS_PLAN_JOINS
                + " WHERE mp.created_at >= ? AND mp.created_at < ? " + passPurchaseFilters + " UNION ALL "
                + "SELECT 'RENEWAL-' || CAST(mpr.renewal_id AS varchar(20)), 'USER', 'CUSTOMER_MONTHLY_PASS_RENEWED', "
                + "'Monthly_pass', CAST(mp.pass_id AS varchar(20)), 'Monthly pass renewed', "
                + "CONCAT(mp.pass_code, ', status ', COALESCE(p.status, 'VERIFIED')), COALESCE(NULLIF(c.name,''), 'Customer'), "
                + "TO_CHAR(mpr.created_at, 'YYYY-MM-DD HH24:MI:SS') FROM monthly_pass_renewal mpr "
                + "JOIN monthly_pass mp ON mp.pass_id = mpr.pass_id JOIN customer c ON c.customer_id = mp.customer_id "
                + "LEFT JOIN payment p ON p.pass_renewal_id = mpr.renewal_id " + PASS_PLAN_JOINS
                + " WHERE mpr.previous_end_date IS NOT NULL AND mpr.created_at >= ? AND mpr.created_at < ? " + passRenewalFilters
                + ") passes ORDER BY created_at DESC LIMIT 100", passActivityParams));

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
            String source = toStr(row[1]);
            String action = toStr(row[2]);
            String targetType = toStr(row[3]);
            target.add(new ActivityRow(toStr(row[0]), activityCategory(source, action, targetType),
                    action, targetType, toStr(row[4]), toStr(row[5]), toStr(row[6]), toStr(row[7]), toStr(row[8])));
        }
    }

    private static String activityCategory(String source, String action, String targetType) {
        String value = (action + " " + targetType).toUpperCase();
        if (value.contains("SLOT")) return "SLOT";
        if ("STAFF".equalsIgnoreCase(source) || value.contains("LOGIN") || value.contains("LOGOUT")
                || value.contains("STAFF") || value.contains("MANAGER") || value.contains("ADMIN")) return "STAFF";
        if ("USER".equalsIgnoreCase(source) || value.contains("CUSTOMER") || value.contains("USER")) return "CUSTOMER";
        if ("SYSTEM".equalsIgnoreCase(source) || value.contains("FACILITY") || value.contains("CONFIG")) return "SYSTEM";
        return "OPERATIONS";
    }

    private List<TimeMetricRow> paymentRows(EntityManager em, AnalyticsFilter filter, String labelExpr, String groupExpr) {
        List<Object> params = dateParams(filter);
        String filters = revenuePaymentFilters(filter, params);
        List<TimeMetricRow> result = new ArrayList<TimeMetricRow>();
        for (Object[] row : nativeRows(em,
                "SELECT " + labelExpr + ", COUNT(*), COALESCE(SUM(" + paymentAmountExpression(filter) + "), 0) "
                + "FROM payment p" + PAYMENT_RELATIONS
                + " WHERE p.payment_time >= ? AND p.payment_time < ? AND " + SETTLED_PAYMENT_PREDICATE
                + filters + " GROUP BY " + groupExpr + " ORDER BY " + groupExpr, params)) {
            result.add(new TimeMetricRow(toStr(row[0]), toInt(row[1]), toBigDecimal(row[2])));
        }
        return result;
    }

    private List<TimeMetricRow> monthlyPassTimeRows(EntityManager em, AnalyticsFilter filter, String grouping) {
        List<TimeMetricRow> result = new ArrayList<TimeMetricRow>();
        List<Object> pParams = dateParams(filter);
        String pExpr = timeExpression(MONTHLY_PASS_PURCHASE_DATE, grouping);
        StringBuilder pSql = new StringBuilder(
                "SELECT " + pExpr + ", COUNT(*), COALESCE(SUM(mpr.price_snapshot), 0) "
                + "FROM monthly_pass_renewal mpr "
                + "JOIN monthly_pass mp ON mp.pass_id = mpr.pass_id "
                + "LEFT JOIN payment p ON p.pass_renewal_id = mpr.renewal_id " + PASS_PLAN_JOINS
                + " WHERE mpr.previous_end_date IS NULL "
                + "AND " + MONTHLY_PASS_PURCHASE_DATE + " >= ? AND " + MONTHLY_PASS_PURCHASE_DATE + " < ? "
                + "AND UPPER(BTRIM(mp.status)) <> 'PENDING_PAYMENT' "
                + "AND (p.payment_id IS NULL OR UPPER(BTRIM(p.status)) IN ('PAID','COLLECTED','VERIFIED'))");
        appendFacilityFilters(pSql, pParams, filter, "f.building_id", "f.floor_id", "a.area_id", "pv.vehicle_type_id");
        pSql.append(" GROUP BY ").append(pExpr);
        for (Object[] row : nativeRows(em, pSql.toString(), pParams)) {
            result.add(new TimeMetricRow(toStr(row[0]), toInt(row[1]), toBigDecimal(row[2])));
        }

        List<Object> rParams = dateParams(filter);
        String rExpr = timeExpression(MONTHLY_PASS_RENEWAL_DATE, grouping);
        StringBuilder rSql = new StringBuilder(
                "SELECT " + rExpr + ", COUNT(*), COALESCE(SUM(mpr.price_snapshot), 0) "
                + "FROM monthly_pass_renewal mpr "
                + "JOIN monthly_pass mp ON mp.pass_id = mpr.pass_id "
                + "LEFT JOIN payment p ON p.pass_renewal_id = mpr.renewal_id " + PASS_PLAN_JOINS
                + " WHERE mpr.previous_end_date IS NOT NULL "
                + "AND " + MONTHLY_PASS_RENEWAL_DATE + " >= ? AND " + MONTHLY_PASS_RENEWAL_DATE + " < ? "
                + "AND (p.payment_id IS NULL OR UPPER(BTRIM(p.status)) IN ('PAID','COLLECTED','VERIFIED'))");
        appendFacilityFilters(rSql, rParams, filter, "f.building_id", "f.floor_id", "a.area_id", "pv.vehicle_type_id");
        rSql.append(" GROUP BY ").append(rExpr);
        for (Object[] row : nativeRows(em, rSql.toString(), rParams)) {
            result.add(new TimeMetricRow(toStr(row[0]), toInt(row[1]), toBigDecimal(row[2])));
        }
        return result;
    }

    private List<TimeMetricRow> mergeTimeRows(List<TimeMetricRow> rows) {
        List<TimeMetricRow> result = new ArrayList<TimeMetricRow>();
        for (NamedMetricRow row : mergeNamedRows(rows)) {
            result.add(new TimeMetricRow(row.label, row.count, row.revenue));
        }
        return result;
    }

    private void loadNamedBreakdowns(EntityManager em, AnalyticsFilter filter, ReportData report) {
        report.bySource.addAll(paymentSourceRows(em, filter));
        String source = filter.getRevenueSource();
        if (source == null || "MONTHLY_PASS".equals(source)) {
            Object[] monthlyPass = monthlyPassRevenue(em, filter);
            if (toInt(monthlyPass[0]) > 0) {
                report.bySource.add(new NamedMetricRow("MONTHLY_PASS", toInt(monthlyPass[0]), toBigDecimal(monthlyPass[1])));
            }
        }
        if ((source == null || "REFUND".equals(source)) && report.revenue.refundCount > 0) {
            report.bySource.add(new NamedMetricRow("REFUND", report.revenue.refundCount, report.revenue.refundAmount.negate()));
        }
        if ((source == null || "ADJUSTMENT".equals(source)) && report.revenue.adjustmentCount > 0) {
            report.bySource.add(new NamedMetricRow("ADJUSTMENT", report.revenue.adjustmentCount, report.revenue.adjustmentAmount));
        }
        List<NamedMetricRow> vehicleRows = namedPaymentRows(em, filter, "COALESCE(vt.type_name, 'Unknown')");
        List<NamedMetricRow> floorRows = namedPaymentRows(em, filter, "COALESCE(NULLIF(f.name, ''), f.floor_code, 'Booking floor unavailable')");
        if (source == null || "MONTHLY_PASS".equals(source)) {
            vehicleRows.addAll(monthlyPassNamedRows(em, filter, true));
            floorRows.addAll(monthlyPassNamedRows(em, filter, false));
        }
        report.byVehicleType.addAll(mergeNamedRows(vehicleRows));
        report.byFloor.addAll(mergeNamedRows(floorRows));
    }

    private List<NamedMetricRow> monthlyPassNamedRows(EntityManager em, AnalyticsFilter filter, boolean byVehicleType) {
        List<NamedMetricRow> result = new ArrayList<NamedMetricRow>();
        String label = byVehicleType
                ? "COALESCE(vt.type_name, 'Unknown')"
                : "COALESCE(NULLIF(f.name, ''), f.floor_code, 'All floors / no fixed area')";
        String vehicleJoin = byVehicleType ? " LEFT JOIN vehicle_type vt ON vt.vehicle_type_id = pv.vehicle_type_id " : " ";

        List<Object> pParams = dateParams(filter);
        StringBuilder pSql = new StringBuilder(
                "SELECT " + label + ", COUNT(*), COALESCE(SUM(mpr.price_snapshot), 0) "
                + "FROM monthly_pass_renewal mpr "
                + "JOIN monthly_pass mp ON mp.pass_id = mpr.pass_id "
                + "LEFT JOIN payment p ON p.pass_renewal_id = mpr.renewal_id"
                + PASS_PLAN_JOINS + vehicleJoin
                + "WHERE mpr.previous_end_date IS NULL "
                + "AND " + MONTHLY_PASS_PURCHASE_DATE + " >= ? AND " + MONTHLY_PASS_PURCHASE_DATE + " < ? "
                + "AND UPPER(BTRIM(mp.status)) <> 'PENDING_PAYMENT' "
                + "AND (p.payment_id IS NULL OR UPPER(BTRIM(p.status)) IN ('PAID','COLLECTED','VERIFIED'))");
        appendFacilityFilters(pSql, pParams, filter, "f.building_id", "f.floor_id", "a.area_id", "pv.vehicle_type_id");
        pSql.append(" GROUP BY ").append(label);
        addNamedRows(result, nativeRows(em, pSql.toString(), pParams));

        List<Object> rParams = dateParams(filter);
        StringBuilder rSql = new StringBuilder(
                "SELECT " + label + ", COUNT(*), COALESCE(SUM(mpr.price_snapshot), 0) "
                + "FROM monthly_pass_renewal mpr "
                + "JOIN monthly_pass mp ON mp.pass_id = mpr.pass_id "
                + "LEFT JOIN payment p ON p.pass_renewal_id = mpr.renewal_id"
                + PASS_PLAN_JOINS + vehicleJoin
                + "WHERE mpr.previous_end_date IS NOT NULL "
                + "AND " + MONTHLY_PASS_RENEWAL_DATE + " >= ? AND " + MONTHLY_PASS_RENEWAL_DATE + " < ? "
                + "AND (p.payment_id IS NULL OR UPPER(BTRIM(p.status)) IN ('PAID','COLLECTED','VERIFIED'))");
        appendFacilityFilters(rSql, rParams, filter, "f.building_id", "f.floor_id", "a.area_id", "pv.vehicle_type_id");
        rSql.append(" GROUP BY ").append(label);
        addNamedRows(result, nativeRows(em, rSql.toString(), rParams));
        return result;
    }

    private void addNamedRows(List<NamedMetricRow> target, List<Object[]> rows) {
        for (Object[] row : rows) {
            target.add(new NamedMetricRow(toStr(row[0]), toInt(row[1]), toBigDecimal(row[2])));
        }
    }

    private List<NamedMetricRow> mergeNamedRows(List<? extends NamedMetricRow> rows) {
        Map<String, Object[]> totals = new TreeMap<String, Object[]>();
        for (NamedMetricRow row : rows) {
            Object[] total = totals.get(row.label);
            if (total == null) {
                totals.put(row.label, new Object[]{Integer.valueOf(row.count), row.revenue});
            } else {
                total[0] = Integer.valueOf(((Integer) total[0]).intValue() + row.count);
                total[1] = ((BigDecimal) total[1]).add(row.revenue);
            }
        }
        List<NamedMetricRow> result = new ArrayList<NamedMetricRow>(totals.size());
        for (Map.Entry<String, Object[]> entry : totals.entrySet()) {
            Object[] total = entry.getValue();
            result.add(new NamedMetricRow(entry.getKey(), ((Integer) total[0]).intValue(), (BigDecimal) total[1]));
        }
        return result;
    }

    private List<NamedMetricRow> namedPaymentRows(EntityManager em, AnalyticsFilter filter, String expr) {
        List<Object> params = dateParams(filter);
        String filters = revenuePaymentFilters(filter, params);
        List<NamedMetricRow> result = new ArrayList<NamedMetricRow>();
        addNamedRows(result, nativeRows(em,
                "SELECT " + expr + ", COUNT(*), COALESCE(SUM(" + paymentAmountExpression(filter) + "), 0) "
                + "FROM payment p" + PAYMENT_RELATIONS
                + " WHERE p.payment_time >= ? AND p.payment_time < ? AND " + SETTLED_PAYMENT_PREDICATE
                + filters + " GROUP BY " + expr + " ORDER BY " + expr, params));
        return result;
    }

    private List<NamedMetricRow> paymentSourceRows(EntityManager em, AnalyticsFilter filter) {
        List<NamedMetricRow> result = new ArrayList<NamedMetricRow>();
        String source = filter.getRevenueSource();
        if (source == null || "WALK_IN".equals(source) || "STANDARD_BOOKING".equals(source)) {
            List<Object> params = dateParams(filter);
            StringBuilder filters = new StringBuilder();
            appendFacilityFilters(filters, params, filter, "f.building_id", "f.floor_id", "a.area_id", "vt.vehicle_type_id");
            filters.append(" AND ").append(PAYMENT_SOURCE_EXPRESSION).append(" NOT IN ('MONTHLY_PASS', 'REFUND', 'ADJUSTMENT')");
            if (source != null) {
                filters.append(" AND ").append(PAYMENT_SOURCE_EXPRESSION).append(" = ?");
                params.add(source);
            }
            addNamedRows(result, nativeRows(em,
                    "SELECT " + PAYMENT_SOURCE_EXPRESSION + ", COUNT(*), COALESCE(SUM(" + CORE_PAYMENT_AMOUNT + "), 0) "
                    + "FROM payment p" + PAYMENT_RELATIONS
                    + " WHERE p.payment_time >= ? AND p.payment_time < ? AND " + SETTLED_PAYMENT_PREDICATE + filters
                    + " GROUP BY " + PAYMENT_SOURCE_EXPRESSION + " ORDER BY " + PAYMENT_SOURCE_EXPRESSION, params));
        }
        if (source == null || "OVERDUE_FEE".equals(source)) {
            List<Object> params = dateParams(filter);
            StringBuilder filters = new StringBuilder();
            appendFacilityFilters(filters, params, filter, "f.building_id", "f.floor_id", "a.area_id", "vt.vehicle_type_id");
            Object[] overdue = nativeSingleRow(em,
                    "SELECT COUNT(*), COALESCE(SUM(" + OVERDUE_PAYMENT_AMOUNT + "), 0) "
                    + "FROM payment p" + PAYMENT_RELATIONS
                    + " WHERE p.payment_time >= ? AND p.payment_time < ? AND " + SETTLED_PAYMENT_PREDICATE
                    + " AND " + OVERDUE_PAYMENT_AMOUNT + " > 0" + filters, params);
            if (toInt(overdue[0]) > 0) {
                result.add(new NamedMetricRow("OVERDUE_FEE", toInt(overdue[0]), toBigDecimal(overdue[1])));
            }
        }
        return result;
    }

    private void loadPaymentStatuses(EntityManager em, AnalyticsFilter filter, List<NamedMetricRow> target) {
        List<Object> params = dateParams(filter);
        String filters = revenuePaymentFilters(filter, params);
        for (Object[] row : nativeRows(em,
                "SELECT COALESCE(NULLIF(UPPER(BTRIM(p.status)), ''), 'UNKNOWN'), COUNT(*), 0 "
                + "FROM payment p" + PAYMENT_RELATIONS
                + " WHERE p.payment_time >= ? AND p.payment_time < ?" + filters
                + " GROUP BY COALESCE(NULLIF(UPPER(BTRIM(p.status)), ''), 'UNKNOWN') ORDER BY COUNT(*) DESC", params)) {
            target.add(new NamedMetricRow(toStr(row[0]), toInt(row[1]), BigDecimal.ZERO));
        }
    }

    private BigDecimal calculateUtilization(EntityManager em, AnalyticsFilter filter) {
        List<Object> slotParams = new ArrayList<Object>();
        int slotCount = toInt(nativeScalar(em,
                "SELECT COUNT(*) FROM parking_slot s JOIN parking_area a ON a.area_id = s.area_id "
                + "LEFT JOIN floor f ON f.floor_id = a.floor_id WHERE UPPER(BTRIM(s.status)) <> 'DISABLED'"
                + slotFilters(filter, slotParams), slotParams));
        if (slotCount == 0) {
            return BigDecimal.ZERO;
        }
        Date start = filter.getStartTime();
        Date end = filter.getEndExclusiveTime();
        String filters = ticketFilters(filter, new ArrayList<Object>());
        BigDecimal occupiedMinutes = toBigDecimal(nativeScalar(em,
                "SELECT COALESCE(SUM(CASE WHEN t.entry_time IS NULL THEN 0 ELSE "
                + "GREATEST(0, EXTRACT(EPOCH FROM ("
                + "  LEAST(COALESCE(t.check_out_time, CAST(? AS timestamp)), CAST(? AS timestamp))"
                + "  - GREATEST(t.entry_time, CAST(? AS timestamp))"
                + ")) / 60.0) END), 0) "
                + "FROM ticket t" + TICKET_RELATIONS
                + " WHERE t.entry_time < ? AND COALESCE(t.check_out_time, CAST(? AS timestamp)) >= ?" + filters,
                utilizationParams(start, end, filter)));
        long rangeMinutes = Math.max(1L, Duration.between(
                filter.getStartDate().atStartOfDay(), filter.getEndDate().plusDays(1).atStartOfDay()).toMinutes());
        BigDecimal capacity = BigDecimal.valueOf(slotCount).multiply(BigDecimal.valueOf(rangeMinutes));
        return occupiedMinutes.multiply(new BigDecimal("100")).divide(capacity, 2, RoundingMode.HALF_UP);
    }

    private List<Object> utilizationParams(Date start, Date end, AnalyticsFilter filter) {
        List<Object> params = new ArrayList<Object>();
        Collections.addAll(params, end, end, start, end, end, start);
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
            sql.append(" AND ").append(PAYMENT_SOURCE_EXPRESSION).append(" NOT IN ('MONTHLY_PASS', 'REFUND', 'ADJUSTMENT')");
        } else if ("WALK_IN".equals(source) || "STANDARD_BOOKING".equals(source)) {
            sql.append(" AND ").append(PAYMENT_SOURCE_EXPRESSION).append(" = ?");
            params.add(source);
        } else if ("OVERDUE_FEE".equals(source)) {
            sql.append(" AND ").append(PAYMENT_SOURCE_EXPRESSION).append(" NOT IN ('MONTHLY_PASS', 'REFUND', 'ADJUSTMENT')")
                    .append(" AND ").append(OVERDUE_PAYMENT_AMOUNT).append(" > 0");
        } else {
            sql.append(" AND 1=0");
        }
        return sql.toString();
    }

    private static String paymentAmountExpression(AnalyticsFilter filter) {
        String source = filter.getRevenueSource();
        if ("OVERDUE_FEE".equals(source)) return OVERDUE_PAYMENT_AMOUNT;
        if ("WALK_IN".equals(source) || "STANDARD_BOOKING".equals(source)) return CORE_PAYMENT_AMOUNT;
        return "COALESCE(p.net_amount, 0)";
    }

    private String adjustmentFilters(AnalyticsFilter filter, List<Object> params) {
        StringBuilder sql = new StringBuilder();
        appendFacilityFilters(sql, params, filter, "f.building_id", "f.floor_id", "a.area_id", "vt.vehicle_type_id");
        String source = filter.getRevenueSource();
        if ("REFUND".equals(source)) sql.append(" AND UPPER(BTRIM(p.transaction_type)) = 'REFUND'");
        else if ("ADJUSTMENT".equals(source)) sql.append(" AND UPPER(BTRIM(p.transaction_type)) = 'FINE_ADJUSTMENT'");
        else if (source != null) sql.append(" AND 1=0");
        return sql.toString();
    }

    private String slotFilters(AnalyticsFilter filter, List<Object> params) {
        StringBuilder sql = new StringBuilder();
        appendFacilityFilters(sql, params, filter, "f.building_id", "f.floor_id", "a.area_id",
                "COALESCE(s.vehicle_type_id, a.vehicle_type_id)");
        return sql.toString();
    }

    private static boolean hasFacilityFilter(AnalyticsFilter filter) {
        return filter.getBuildingId() != null || filter.getFloorId() != null
                || filter.getAreaId() != null || filter.getVehicleTypeId() != null;
    }

    private static void appendFacilityFilters(StringBuilder sql, List<Object> params, AnalyticsFilter filter,
            String buildingCol, String floorCol, String areaCol, String vehicleTypeCol) {
        if (filter.getBuildingId() != null) { sql.append(" AND ").append(buildingCol).append(" = ?"); params.add(filter.getBuildingId()); }
        if (filter.getFloorId() != null) { sql.append(" AND ").append(floorCol).append(" = ?"); params.add(filter.getFloorId()); }
        if (filter.getAreaId() != null) { sql.append(" AND ").append(areaCol).append(" = ?"); params.add(filter.getAreaId()); }
        if (filter.getVehicleTypeId() != null) { sql.append(" AND ").append(vehicleTypeCol).append(" = ?"); params.add(filter.getVehicleTypeId()); }
    }

    private static List<Object> dateParams(AnalyticsFilter filter) {
        List<Object> params = new ArrayList<Object>(2);
        params.add(filter.getStartTime());
        params.add(filter.getEndExclusiveTime());
        return params;
    }

    private static List<Object> repeatedDateParams(AnalyticsFilter filter, int repeats) {
        List<Object> params = new ArrayList<Object>(repeats * 2);
        for (int i = 0; i < repeats; i++) {
            params.add(filter.getStartTime());
            params.add(filter.getEndExclusiveTime());
        }
        return params;
    }

    private static void addOptions(List<Option> target, List<Object[]> rows) {
        for (Object[] row : rows) {
            target.add(new Option(toInt(row[0]), toStr(row[1])));
        }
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
        public int total, available, occupied, reserved, maintenance, inactive;
    }

    public static final class SystemTotals {
        public int buildings, floors, zones, passTypes, vehicleTypes, customerAccounts, staffAccounts;
    }

    public static final class OperationalSignals {
        public int visitedVehicles, refundedCustomers, blacklistedAccounts, customerDebts, issues, feedbacks;
    }

    public static final class SessionMetrics {
        public int total, active, completed;
        public BigDecimal averageDurationMinutes = BigDecimal.ZERO;
    }

    public static final class MonthlyPassMetrics {
        public int purchased, active;
    }

    public static final class RevenueMetrics {
        public int bookingTransactions, monthlyPassTransactions, monthlyPassPurchases, monthlyPassRenewals,
                settledTransactions, refundCount, adjustmentCount;
        public BigDecimal bookingAmount = BigDecimal.ZERO;
        public BigDecimal monthlyPassAmount = BigDecimal.ZERO;
        public BigDecimal settledAmount = BigDecimal.ZERO;
        public BigDecimal refundAmount = BigDecimal.ZERO;
        public BigDecimal adjustmentAmount = BigDecimal.ZERO;
    }

    public static final class ReservationMetrics {
        public int total, awaitingArrival, todayScheduled, advancePipeline, overdue;
    }

    public static final class DashboardData {
        public final String startDate, endDate;
        public int customers, vehicles;
        public final SystemTotals systemTotals = new SystemTotals();
        public final OperationalSignals operationalSignals = new OperationalSignals();
        public final SlotMetrics slots = new SlotMetrics();
        public final ReservationMetrics reservations = new ReservationMetrics();
        public final SessionMetrics sessions = new SessionMetrics();
        public final RevenueMetrics revenue = new RevenueMetrics();
        public final MonthlyPassMetrics monthlyPasses = new MonthlyPassMetrics();
        public final List<ZoneRow> zones = new ArrayList<ZoneRow>();
        public final List<NamedMetricRow> vehicleTypes = new ArrayList<NamedMetricRow>();
        public final List<NamedMetricRow> registeredVehicleTypes = new ArrayList<NamedMetricRow>();
        public final List<ActiveVehicleRow> activeVehicles = new ArrayList<ActiveVehicleRow>();
        public final List<ActivityRow> activities = new ArrayList<ActivityRow>();
        public DashboardData(AnalyticsFilter filter) {
            startDate = filter.getStartDate().toString();
            endDate = filter.getEndDate().toString();
        }
    }

    public static final class ReportData {
        public final String startDate, endDate;
        public int totalSessions, activeSessions, completedSessions;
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
        public final List<TransactionHistoryRow> transactionHistory = new ArrayList<TransactionHistoryRow>();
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
        public final int areaId, total, occupied;
        public final String areaCode, floorCode;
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
        public final String id, category, action, targetType, targetId, title, detail, actor, createdAt;
        public ActivityRow(String id, String category, String action, String targetType,
                String targetId, String title, String detail, String actor, String createdAt) {
            this.id = id; this.category = category; this.action = action; this.targetType = targetType;
            this.targetId = targetId; this.title = title; this.detail = detail;
            this.actor = actor; this.createdAt = createdAt;
        }
    }

    public static final class ActiveVehicleRow {
        public final int ticketId;
        public final String licensePlate, slotCode, checkInTime;
        public ActiveVehicleRow(int ticketId, String licensePlate, String slotCode, String checkInTime) {
            this.ticketId = ticketId; this.licensePlate = licensePlate;
            this.slotCode = slotCode; this.checkInTime = checkInTime;
        }
    }

    public static final class TransactionHistoryRow {
        public final String id, type, createdAt, status, customer, licensePlate, detail;
        public final BigDecimal amount;
        public TransactionHistoryRow(String id, String type, String createdAt, String status,
                BigDecimal amount, String customer, String licensePlate, String detail) {
            this.id = id; this.type = type; this.createdAt = createdAt; this.status = status;
            this.amount = amount; this.customer = customer; this.licensePlate = licensePlate; this.detail = detail;
        }
    }
}
