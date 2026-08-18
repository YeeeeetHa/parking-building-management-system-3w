package dao;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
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
            loadSlotSnapshot(em, filter, data);
            loadPeopleMetrics(em, filter, data);
            loadSessionMetrics(em, filter, data);
            loadRevenueMetrics(em, filter, data);
            loadMonthlyPassMetrics(em, filter, data);
            loadVehicleBreakdown(em, filter, data.vehicleTypes);
            return data;
        } finally {
            em.close();
        }
    }

    public ReportData getReport(AnalyticsFilter filter) {
        EntityManager em = emf.createEntityManager();
        try {
            ReportData report = new ReportData(filter);
            loadReportSummary(em, filter, report);
            loadRevenueMetrics(em, filter, report.revenue);
            loadTimeBreakdowns(em, filter, report);
            loadNamedBreakdowns(em, filter, report);
            loadPaymentStatuses(em, filter, report.paymentStatuses);
            report.slotUtilizationRate = calculateUtilization(em, filter);
            return report;
        } finally {
            em.close();
        }
    }

    private void loadSlotSnapshot(EntityManager em, AnalyticsFilter filter, DashboardData data) {
        List<Object> params = new ArrayList<Object>();
        String where = slotFilters(filter, params);
        Object[] summary = singleRow(em,
                "SELECT "
                + "COALESCE(SUM(CASE WHEN s.is_active = 1 AND UPPER(LTRIM(RTRIM(COALESCE(s.status,'')))) <> 'REMOVED' THEN 1 ELSE 0 END), 0), "
                + "COALESCE(SUM(CASE WHEN UPPER(LTRIM(RTRIM(s.status))) = 'OCCUPIED' THEN 1 ELSE 0 END), 0), "
                + "COALESCE(SUM(CASE WHEN UPPER(LTRIM(RTRIM(s.status))) = 'RESERVED' THEN 1 ELSE 0 END), 0) "
                + "FROM dbo.Parking_slot s JOIN dbo.Parking_area a ON a.area_id = s.area_id "
                + "LEFT JOIN dbo.Floor f ON f.floor_id = a.floor_id "
                + "WHERE UPPER(LTRIM(RTRIM(COALESCE(s.status,'')))) <> 'REMOVED'" + where, params);
        data.slots.total = intValue(summary[0]);
        data.slots.occupied = intValue(summary[1]);
        data.slots.reserved = intValue(summary[2]);
        data.slots.available = Math.max(0,
                data.slots.total - data.slots.occupied - data.slots.reserved);

        params = new ArrayList<Object>();
        where = slotFilters(filter, params);
        List<Object[]> zones = listRows(em,
                "SELECT a.area_id, a.area_code, COALESCE(f.floor_code, 'Unassigned'), "
                + "COALESCE(SUM(CASE WHEN s.is_active = 1 AND UPPER(LTRIM(RTRIM(COALESCE(s.status,'')))) <> 'REMOVED' THEN 1 ELSE 0 END), 0), "
                + "COALESCE(SUM(CASE WHEN UPPER(LTRIM(RTRIM(s.status))) = 'OCCUPIED' THEN 1 ELSE 0 END), 0) "
                + "FROM dbo.Parking_slot s JOIN dbo.Parking_area a ON a.area_id = s.area_id "
                + "LEFT JOIN dbo.Floor f ON f.floor_id = a.floor_id "
                + "WHERE UPPER(LTRIM(RTRIM(COALESCE(s.status,'')))) <> 'REMOVED'" + where
                + " GROUP BY a.area_id, a.area_code, f.floor_code ORDER BY f.floor_code, a.area_code", params);
        for (Object[] row : zones) {
            data.zones.add(new ZoneRow(intValue(row[0]), text(row[1]), text(row[2]),
                    intValue(row[3]), intValue(row[4])));
        }
    }

    private void loadPeopleMetrics(EntityManager em, AnalyticsFilter filter, DashboardData data) {
        List<Object> params = dateParams(filter);
        data.customers = intValue(scalar(em,
                "SELECT COUNT(*) FROM dbo.Customer WHERE created_at >= ? AND created_at < ?", params));

        params = dateParams(filter);
        String sql = "SELECT COUNT(*) FROM dbo.Vehicle WHERE created_at >= ? AND created_at < ?";
        if (filter.getVehicleTypeId() != null) {
            sql += " AND vehicle_type_id = ?";
            params.add(filter.getVehicleTypeId());
        }
        data.vehicles = intValue(scalar(em, sql, params));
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

    /** Returns settled purchases plus immutable, verified renewal snapshots. */
    private Object[] monthlyPassRevenue(EntityManager em, AnalyticsFilter filter) {
        List<Object> purchaseParams = dateParams(filter);
        StringBuilder purchaseSql = new StringBuilder(
                "SELECT COUNT(*), COALESCE(SUM(mp.price_paid), 0) "
                + "FROM dbo.Monthly_pass mp JOIN dbo.Monthly_pass_plan mpp ON mpp.plan_id=mp.plan_id "
                + "LEFT JOIN dbo.Parking_area a ON a.area_id=mpp.area_id "
                + "LEFT JOIN dbo.Floor f ON f.floor_id=a.floor_id "
                + "WHERE mp.created_at>=? AND mp.created_at<? AND COALESCE(mp.total_paid,0)>0");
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
                + "WHERE mpr.created_at>=? AND mpr.created_at<? AND UPPER(mpr.status)='VERIFIED'");
        appendFacilityFilters(renewalSql, renewalParams, filter,
                "f.building_id", "f.floor_id", "a.area_id", "mp.vehicle_type_id");
        Object[] renewals = singleRow(em, renewalSql.toString(), renewalParams);
        return new Object[] {
            Integer.valueOf(intValue(purchases[0]) + intValue(renewals[0])),
            decimal(purchases[1]).add(decimal(renewals[1]))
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
        return "CONVERT(char(10), " + column + ", 23)";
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
        String purchaseExpression = timeExpression("mp.created_at", grouping);
        StringBuilder purchaseSql = new StringBuilder(
                "SELECT " + purchaseExpression + ", COUNT(*), COALESCE(SUM(mp.price_paid), 0) "
                + "FROM dbo.Monthly_pass mp JOIN dbo.Monthly_pass_plan mpp ON mpp.plan_id=mp.plan_id "
                + "LEFT JOIN dbo.Parking_area a ON a.area_id=mpp.area_id "
                + "LEFT JOIN dbo.Floor f ON f.floor_id=a.floor_id "
                + "WHERE mp.created_at>=? AND mp.created_at<? AND COALESCE(mp.total_paid,0)>0");
        appendFacilityFilters(purchaseSql, purchaseParams, filter,
                "f.building_id", "f.floor_id", "a.area_id", "mp.vehicle_type_id");
        purchaseSql.append(" GROUP BY ").append(purchaseExpression);
        addTimeRows(result, listRows(em, purchaseSql.toString(), purchaseParams));

        List<Object> renewalParams = dateParams(filter);
        String renewalExpression = timeExpression("mpr.created_at", grouping);
        StringBuilder renewalSql = new StringBuilder(
                "SELECT " + renewalExpression + ", COUNT(*), COALESCE(SUM(mpr.price_snapshot), 0) "
                + "FROM dbo.Monthly_pass_renewal mpr "
                + "JOIN dbo.Monthly_pass mp ON mp.pass_id=mpr.pass_id "
                + "JOIN dbo.Monthly_pass_plan mpp ON mpp.plan_id=mp.plan_id "
                + "LEFT JOIN dbo.Parking_area a ON a.area_id=mpp.area_id "
                + "LEFT JOIN dbo.Floor f ON f.floor_id=a.floor_id "
                + "WHERE mpr.created_at>=? AND mpr.created_at<? AND UPPER(mpr.status)='VERIFIED'");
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
                + "WHERE mp.created_at>=? AND mp.created_at<? AND COALESCE(mp.total_paid,0)>0");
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
                + "WHERE mpr.created_at>=? AND mpr.created_at<? AND UPPER(mpr.status)='VERIFIED'");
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
        public BigDecimal monthlyPassAmount = BigDecimal.ZERO;
        public int settledTransactions;
        public BigDecimal settledAmount = BigDecimal.ZERO;
        public int refundCount;
        public BigDecimal refundAmount = BigDecimal.ZERO;
        public int adjustmentCount;
        public BigDecimal adjustmentAmount = BigDecimal.ZERO;
    }

    public static final class DashboardData {
        public final String startDate;
        public final String endDate;
        public int customers;
        public int vehicles;
        public final SlotMetrics slots = new SlotMetrics();
        public final SessionMetrics sessions = new SessionMetrics();
        public final RevenueMetrics revenue = new RevenueMetrics();
        public final MonthlyPassMetrics monthlyPasses = new MonthlyPassMetrics();
        public final List<ZoneRow> zones = new ArrayList<ZoneRow>();
        public final List<NamedMetricRow> vehicleTypes = new ArrayList<NamedMetricRow>();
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
}
