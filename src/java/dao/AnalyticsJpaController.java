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

    public AnalyticsJpaController(EntityManagerFactory emf) {
        super(emf);
    }

    public FilterOptions getFilterOptions() {
        return new FilterOptions();
    }

    public DashboardData getDashboard(AnalyticsFilter filter) {
        return withEm(em -> {
            DashboardData data = new DashboardData(filter);
            loadSystemTotals(em, data.systemTotals);
            loadPeopleMetrics(em, filter, data);
            loadOperationalSignals(em, filter, data.operationalSignals);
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
            loadTimeBreakdowns(em, filter, report);
            loadComparisonBreakdowns(em, filter, report);
            loadSelectedComparison(em, filter, comparisonMode, firstPeriod, secondPeriod, report.selectedComparison);
            loadNamedBreakdowns(em, filter, report);
            return report;
        });
    }

    private void loadSystemTotals(EntityManager em, SystemTotals totals) {
        Object[] row = nativeSingleRow(em,
                "SELECT "
                + "(SELECT COUNT(*) FROM customer), "
                + "(SELECT COUNT(*) FROM staff)");
        totals.customerAccounts = toInt(row[0]);
        totals.staffAccounts = toInt(row[1]);
    }

    private void loadOperationalSignals(EntityManager em, AnalyticsFilter filter, OperationalSignals signals) {
        List<Object> params = dateParams(filter);
        signals.blacklistedAccounts = toInt(nativeScalar(em,
                "SELECT COUNT(DISTINCT bl.blacklist_id) FROM blacklist_entry bl "
                + "WHERE bl.created_at >= ? AND bl.created_at < ?",
                params));
        signals.feedbacks = toInt(nativeScalar(em,
                "SELECT COUNT(DISTINCT sc.case_id) FROM support_case sc "
                + "WHERE UPPER(BTRIM(sc.case_category)) = 'FEEDBACK' AND sc.created_at >= ? AND sc.created_at < ?",
                params));
    }

    private void loadPeopleMetrics(EntityManager em, AnalyticsFilter filter, DashboardData data) {
        data.customers = toInt(nativeScalar(em,
                "SELECT COUNT(*) FROM customer c WHERE c.created_at >= ? AND c.created_at < ?",
                dateParams(filter)));
    }

    private void loadReportSummary(EntityManager em, AnalyticsFilter filter, ReportData report) {
        report.totalSessions = 0;
        report.activeSessions = 0;
        report.completedSessions = 0;
        report.averageDurationMinutes = BigDecimal.ZERO;
    }

    private void loadTimeBreakdowns(EntityManager em, AnalyticsFilter filter, ReportData report) {
        loadTimeBreakdown(em, filter, "DAY", report.byDay);
        loadTimeBreakdown(em, filter, "WEEK", report.byWeek);
        loadTimeBreakdown(em, filter, "MONTH", report.byMonth);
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
        AnalyticsFilter comparisonFilter = new AnalyticsFilter(start, end, true);
        List<TimeMetricRow> combined = new ArrayList<TimeMetricRow>();
        loadTimeBreakdown(em, comparisonFilter, grouping, combined);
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
        AnalyticsFilter periodFilter = new AnalyticsFilter(start, end, true);
        List<TimeMetricRow> combined = new ArrayList<TimeMetricRow>();
        loadTimeBreakdown(em, periodFilter, grouping, combined);
        for (TimeMetricRow row : combined) {
            if (label.equals(row.label)) return row;
        }
        return new TimeMetricRow(label, 0, BigDecimal.ZERO);
    }

    private void loadTimeBreakdown(EntityManager em, AnalyticsFilter filter, String grouping,
            List<TimeMetricRow> combined) {
        // Booking session timelines removed with booking feature.
    }

    private void loadRecentActivities(EntityManager em, AnalyticsFilter filter, List<ActivityRow> target) {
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

        addActivityRows(target, nativeRows(em,
                "SELECT 'CUSTOMER-' || CAST(c.customer_id AS varchar(20)), 'USER', "
                + "'CUSTOMER_ACCOUNT_CREATED', 'Customer', CAST(c.customer_id AS varchar(20)), "
                + "'Customer account created', CONCAT(c.name, ' (', COALESCE(c.email, 'guest'), ')'), c.name, "
                + "TO_CHAR(c.created_at, 'YYYY-MM-DD HH24:MI:SS') FROM customer c "
                + "WHERE c.created_at >= ? AND c.created_at < ? ORDER BY c.created_at DESC LIMIT 100",
                dateParams(filter)));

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
        if ("STAFF".equalsIgnoreCase(source) || value.contains("LOGIN") || value.contains("LOGOUT")
                || value.contains("STAFF") || value.contains("MANAGER") || value.contains("ADMIN")) return "STAFF";
        if ("USER".equalsIgnoreCase(source) || value.contains("CUSTOMER") || value.contains("USER")) return "CUSTOMER";
        if ("SYSTEM".equalsIgnoreCase(source) || value.contains("CONFIG")) return "SYSTEM";
        return "OPERATIONS";
    }

    private void loadNamedBreakdowns(EntityManager em, AnalyticsFilter filter, ReportData report) {
        // Booking breakdowns removed with booking feature.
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

    public static final class FilterOptions {
    }

    public static final class SystemTotals {
        public int customerAccounts, staffAccounts;
    }

    public static final class OperationalSignals {
        public int blacklistedAccounts, feedbacks;
    }

    public static final class DashboardData {
        public final String startDate, endDate;
        public int customers;
        public final SystemTotals systemTotals = new SystemTotals();
        public final OperationalSignals operationalSignals = new OperationalSignals();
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
        public final List<TimeMetricRow> comparisonByDay = new ArrayList<TimeMetricRow>();
        public final List<TimeMetricRow> comparisonByMonth = new ArrayList<TimeMetricRow>();
        public final List<TimeMetricRow> comparisonByYear = new ArrayList<TimeMetricRow>();
        public final List<TimeMetricRow> selectedComparison = new ArrayList<TimeMetricRow>();
        public final List<TimeMetricRow> byDay = new ArrayList<TimeMetricRow>();
        public final List<TimeMetricRow> byWeek = new ArrayList<TimeMetricRow>();
        public final List<TimeMetricRow> byMonth = new ArrayList<TimeMetricRow>();
        public ReportData(AnalyticsFilter filter) {
            startDate = filter.getStartDate().toString();
            endDate = filter.getEndDate().toString();
        }
    }

    public static class NamedMetricRow {
        public final String label;
        public final int count;
        public NamedMetricRow(String label, int count, BigDecimal unused) {
            this.label = label; this.count = count;
        }
    }

    public static final class TimeMetricRow extends NamedMetricRow {
        public TimeMetricRow(String label, int count, BigDecimal unused) {
            super(label, count, unused);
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
}
