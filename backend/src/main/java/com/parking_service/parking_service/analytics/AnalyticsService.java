package com.parking_service.parking_service.analytics;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dashboard and historical analytics read-model service preserving legacy JSON shapes.
 */
@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final AnalyticsRepository analyticsRepository;

    public record AnalyticsFilter(LocalDate startDate, LocalDate endDate, boolean allTimes) {
        public AnalyticsFilter {
            if (startDate == null || endDate == null) {
                throw new IllegalArgumentException("Start date and end date are required.");
            }
            if (startDate.isAfter(endDate)) {
                throw new IllegalArgumentException("Start date cannot be after end date.");
            }
            if (!allTimes && ChronoUnit.DAYS.between(startDate, endDate) > 366) {
                throw new IllegalArgumentException("Date range cannot exceed 366 days.");
            }
        }

        public LocalDateTime startTime() {
            return startDate.atStartOfDay();
        }

        public LocalDateTime endExclusiveTime() {
            return endDate.plusDays(1).atStartOfDay();
        }
    }

    public record SystemTotals(int customerAccounts, int staffAccounts) {
    }

    public record OperationalSignals(int blacklistedAccounts, int feedbacks) {
    }

    public record ActivityRow(
            String id,
            String category,
            String action,
            String targetType,
            String targetId,
            String title,
            String detail,
            String actor,
            String createdAt) {
    }

    public record DashboardResponse(
            String startDate,
            String endDate,
            int customers,
            SystemTotals systemTotals,
            OperationalSignals operationalSignals,
            List<ActivityRow> activities) {
    }

    public record TimeMetricRow(String period, String date, String month, int count) {
        public static TimeMetricRow of(String label, int count) {
            String safeLabel = label == null ? "" : label;
            return new TimeMetricRow(safeLabel, safeLabel, safeLabel, count);
        }
    }

    public record ReportResponse(
            String startDate,
            String endDate,
            int totalSessions,
            int totalServed,
            int activeSessions,
            int completedSessions,
            BigDecimal averageDurationMinutes,
            List<TimeMetricRow> comparisonByDay,
            List<TimeMetricRow> comparisonByMonth,
            List<TimeMetricRow> comparisonByYear,
            List<TimeMetricRow> selectedComparison,
            List<TimeMetricRow> byDay,
            List<TimeMetricRow> byWeek,
            List<TimeMetricRow> byMonth) {
    }

    public AnalyticsFilter parseFilter(String startDateRaw, String endDateRaw, String allTimesRaw) {
        LocalDate today = LocalDate.now();
        boolean allTimes = "true".equalsIgnoreCase(allTimesRaw) || "1".equals(allTimesRaw);
        LocalDate start = allTimes ? LocalDate.of(1900, 1, 1)
                : parseDate(startDateRaw, today.minusDays(29), "startDate");
        LocalDate end = allTimes ? LocalDate.of(2099, 12, 31)
                : parseDate(endDateRaw, today, "endDate");
        return new AnalyticsFilter(start, end, allTimes);
    }

    public Map<String, Object> getFilterOptions() {
        return Map.of();
    }

    @Transactional(readOnly = true)
    public DashboardResponse getDashboard(AnalyticsFilter filter) {
        Object[] totalsRow = analyticsRepository.fetchSystemTotals();
        SystemTotals totals = new SystemTotals(
                AnalyticsRepository.toInt(totalsRow[0]),
                AnalyticsRepository.toInt(totalsRow[1]));

        LocalDateTime start = filter.startTime();
        LocalDateTime end = filter.endExclusiveTime();

        int customers = analyticsRepository.countCustomersCreatedBetween(start, end);
        OperationalSignals signals = new OperationalSignals(
                analyticsRepository.countBlacklistCreatedBetween(start, end),
                analyticsRepository.countFeedbackCreatedBetween(start, end));

        List<ActivityRow> activities = new ArrayList<>();
        appendActivities(activities, analyticsRepository.fetchAuditAndNoticeActivities(start, end));
        appendActivities(activities, analyticsRepository.fetchCustomerCreatedActivities(start, end));
        activities.sort(Comparator.comparing(ActivityRow::createdAt).reversed()
                .thenComparing(Comparator.comparing(ActivityRow::id).reversed()));
        if (activities.size() > 200) {
            activities = new ArrayList<>(activities.subList(0, 200));
        }

        return new DashboardResponse(
                filter.startDate().toString(),
                filter.endDate().toString(),
                customers,
                totals,
                signals,
                activities);
    }

    @Transactional(readOnly = true)
    public ReportResponse getReport(
            AnalyticsFilter filter,
            String compareMode,
            String firstPeriod,
            String secondPeriod) {
        LocalDate anchor = filter.endDate();
        LocalDate previousDay = anchor.minusDays(1);
        List<TimeMetricRow> comparisonByDay = List.of(
                TimeMetricRow.of(previousDay.toString(), 0),
                TimeMetricRow.of(anchor.toString(), 0));

        YearMonth currentMonth = YearMonth.from(anchor);
        YearMonth previousMonth = currentMonth.minusMonths(1);
        List<TimeMetricRow> comparisonByMonth = List.of(
                TimeMetricRow.of(previousMonth.toString(), 0),
                TimeMetricRow.of(currentMonth.toString(), 0));

        int currentYear = anchor.getYear();
        List<TimeMetricRow> comparisonByYear = List.of(
                TimeMetricRow.of(String.valueOf(currentYear - 1), 0),
                TimeMetricRow.of(String.valueOf(currentYear), 0));

        List<TimeMetricRow> selectedComparison = buildSelectedComparison(
                filter, compareMode, firstPeriod, secondPeriod);

        return new ReportResponse(
                filter.startDate().toString(),
                filter.endDate().toString(),
                0,
                0,
                0,
                0,
                BigDecimal.ZERO,
                comparisonByDay,
                comparisonByMonth,
                comparisonByYear,
                selectedComparison,
                List.of(),
                List.of(),
                List.of());
    }

    private List<TimeMetricRow> buildSelectedComparison(
            AnalyticsFilter filter,
            String mode,
            String firstPeriod,
            String secondPeriod) {
        if (mode == null || mode.trim().isEmpty()
                || firstPeriod == null || firstPeriod.trim().isEmpty()
                || secondPeriod == null || secondPeriod.trim().isEmpty()) {
            YearMonth current = YearMonth.from(filter.endDate());
            return List.of(
                    TimeMetricRow.of(current.minusMonths(1).toString(), 0),
                    TimeMetricRow.of(current.toString(), 0));
        }
        String grouping = mode.trim().toUpperCase(Locale.ROOT);
        if (!"DAY".equals(grouping) && !"MONTH".equals(grouping) && !"YEAR".equals(grouping)) {
            throw new IllegalArgumentException("compareMode must be day, month, or year.");
        }
        return List.of(
                parsePeriodRow(grouping, firstPeriod.trim()),
                parsePeriodRow(grouping, secondPeriod.trim()));
    }

    private TimeMetricRow parsePeriodRow(String grouping, String period) {
        try {
            String label;
            if ("DAY".equals(grouping)) {
                label = LocalDate.parse(period).toString();
            } else if ("MONTH".equals(grouping)) {
                label = YearMonth.parse(period).toString();
            } else {
                int year = Integer.parseInt(period);
                if (year < 1900 || year > 9999) {
                    throw new IllegalArgumentException();
                }
                label = String.valueOf(year);
            }
            return TimeMetricRow.of(label, 0);
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException(
                    "Invalid " + grouping.toLowerCase(Locale.ROOT) + " comparison period: " + period + ".");
        }
    }

    private LocalDate parseDate(String value, LocalDate fallback, String field) {
        if (value == null || value.trim().isEmpty()) {
            return fallback;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException(field + " must use YYYY-MM-DD format.");
        }
    }

    private void appendActivities(List<ActivityRow> target, List<Object[]> rows) {
        for (Object[] row : rows) {
            String source = toStr(row[1]);
            String action = toStr(row[2]);
            String targetType = toStr(row[3]);
            target.add(new ActivityRow(
                    toStr(row[0]),
                    activityCategory(source, action, targetType),
                    action,
                    targetType,
                    toStr(row[4]),
                    toStr(row[5]),
                    toStr(row[6]),
                    toStr(row[7]),
                    toStr(row[8])));
        }
    }

    private static String activityCategory(String source, String action, String targetType) {
        String value = (action + " " + targetType).toUpperCase(Locale.ROOT);
        if ("STAFF".equalsIgnoreCase(source) || value.contains("LOGIN") || value.contains("LOGOUT")
                || value.contains("STAFF") || value.contains("MANAGER") || value.contains("ADMIN")) {
            return "STAFF";
        }
        if ("USER".equalsIgnoreCase(source) || value.contains("CUSTOMER") || value.contains("USER")) {
            return "CUSTOMER";
        }
        if ("SYSTEM".equalsIgnoreCase(source) || value.contains("CONFIG")) {
            return "SYSTEM";
        }
        return "OPERATIONS";
    }

    private static String toStr(Object val) {
        return val == null ? "" : String.valueOf(val);
    }
}
