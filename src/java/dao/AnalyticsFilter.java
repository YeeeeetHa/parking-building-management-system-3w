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
    private final Integer buildingId;
    private final Integer floorId;
    private final Integer areaId;
    private final Integer vehicleTypeId;
    private final boolean allTimes;

    public AnalyticsFilter(LocalDate startDate, LocalDate endDate, Integer floorId,
            Integer areaId, Integer vehicleTypeId) {
        this(startDate, endDate, null, floorId, areaId, vehicleTypeId);
    }

    public AnalyticsFilter(LocalDate startDate, LocalDate endDate, Integer buildingId,
            Integer floorId, Integer areaId, Integer vehicleTypeId) {
        this(startDate, endDate, buildingId, floorId, areaId, vehicleTypeId, false);
    }

    public AnalyticsFilter(LocalDate startDate, LocalDate endDate, Integer buildingId,
            Integer floorId, Integer areaId, Integer vehicleTypeId, boolean allTimes) {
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
        this.allTimes = allTimes;
    }

    private static Integer positiveOrNull(Integer value, String name) {
        if (value != null && value.intValue() <= 0) {
            throw new IllegalArgumentException(name + " must be a positive integer.");
        }
        return value;
    }

    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    public Integer getBuildingId() { return buildingId; }
    public Integer getFloorId() { return floorId; }
    public Integer getAreaId() { return areaId; }
    public Integer getVehicleTypeId() { return vehicleTypeId; }
    public boolean isAllTimes() { return allTimes; }

    public Date getStartTime() {
        return Date.from(startDate.atStartOfDay(ZoneId.systemDefault()).toInstant());
    }

    public Date getEndExclusiveTime() {
        return Date.from(endDate.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant());
    }
}
