package dao;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Date;

/**
 * Immutable, validated filter shared by the dashboard and report read models.
 */
public final class AnalyticsFilter {

    private final LocalDate startDate;
    private final LocalDate endDate;
    private final boolean allTimes;

    public AnalyticsFilter(LocalDate startDate, LocalDate endDate) {
        this(startDate, endDate, false);
    }

    public AnalyticsFilter(LocalDate startDate, LocalDate endDate, boolean allTimes) {
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Start date and end date are required.");
        }
        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("Start date cannot be after end date.");
        }
        if (!allTimes && ChronoUnit.DAYS.between(startDate, endDate) > 366) {
            throw new IllegalArgumentException("Date range cannot exceed 366 days.");
        }
        this.startDate = startDate;
        this.endDate = endDate;
        this.allTimes = allTimes;
    }

    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    public boolean isAllTimes() { return allTimes; }

    public Date getStartTime() {
        return Date.from(startDate.atStartOfDay(ZoneId.systemDefault()).toInstant());
    }

    public Date getEndExclusiveTime() {
        return Date.from(endDate.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant());
    }
}
