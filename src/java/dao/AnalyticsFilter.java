package dao;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.Set;

/**
 * Immutable, validated filter shared by the dashboard and report read models.
 *
 * <p>This class deliberately uses only fields that already exist in the shared
 * schema. Fee-breakdown filters are not represented because that contract has
 * not yet been handed off by its owning module.</p>
 */
public final class AnalyticsFilter {

    public static final Set<String> REVENUE_SOURCES = Collections.unmodifiableSet(
            new HashSet<String>(Arrays.asList("WALK_IN", "STANDARD_BOOKING", "MONTHLY_PASS",
                    "OVERDUE_FEE", "REFUND", "ADJUSTMENT")));

    private final LocalDate startDate;
    private final LocalDate endDate;
    private final Integer buildingId;
    private final Integer floorId;
    private final Integer areaId;
    private final Integer vehicleTypeId;
    private final String revenueSource;
    private final boolean allTimes;

    public AnalyticsFilter(LocalDate startDate, LocalDate endDate, Integer floorId,
            Integer areaId, Integer vehicleTypeId, String revenueSource) {
        this(startDate, endDate, null, floorId, areaId, vehicleTypeId, revenueSource);
    }

    public AnalyticsFilter(LocalDate startDate, LocalDate endDate, Integer buildingId,
            Integer floorId, Integer areaId, Integer vehicleTypeId, String revenueSource) {
        this(startDate, endDate, buildingId, floorId, areaId, vehicleTypeId, revenueSource, false);
    }

    public AnalyticsFilter(LocalDate startDate, LocalDate endDate, Integer buildingId,
            Integer floorId, Integer areaId, Integer vehicleTypeId, String revenueSource,
            boolean allTimes) {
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
        this.buildingId = positiveOrNull(buildingId, "buildingId");
        this.floorId = positiveOrNull(floorId, "floorId");
        this.areaId = positiveOrNull(areaId, "areaId");
        this.vehicleTypeId = positiveOrNull(vehicleTypeId, "vehicleTypeId");
        this.revenueSource = normalizeSource(revenueSource);
        this.allTimes = allTimes;
    }

    private static Integer positiveOrNull(Integer value, String name) {
        if (value != null && value.intValue() <= 0) {
            throw new IllegalArgumentException(name + " must be a positive integer.");
        }
        return value;
    }

    private static String normalizeSource(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String normalized = value.trim().toUpperCase();
        if (!REVENUE_SOURCES.contains(normalized)) {
            throw new IllegalArgumentException("Unsupported revenueSource.");
        }
        return normalized;
    }

    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    public Integer getBuildingId() { return buildingId; }
    public Integer getFloorId() { return floorId; }
    public Integer getAreaId() { return areaId; }
    public Integer getVehicleTypeId() { return vehicleTypeId; }
    public String getRevenueSource() { return revenueSource; }
    public boolean isAllTimes() { return allTimes; }

    public Date getStartTime() {
        return Date.from(startDate.atStartOfDay(ZoneId.systemDefault()).toInstant());
    }

    public Date getEndExclusiveTime() {
        return Date.from(endDate.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant());
    }
}
