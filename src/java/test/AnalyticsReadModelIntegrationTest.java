package test;

import dao.AnalyticsFilter;
import dao.AnalyticsJpaController;
import java.time.LocalDate;
import utils.JpaFactory;

/**
 * Read-only database smoke test for every analytics query family.
 * The test does not insert, update, or delete shared module data.
 */
public class AnalyticsReadModelIntegrationTest {

    public static void main(String[] args) {
        try {
            AnalyticsJpaController analytics =
                    new AnalyticsJpaController(JpaFactory.getEntityManagerFactory());
            AnalyticsFilter filter = new AnalyticsFilter(
                    LocalDate.now().minusDays(29), LocalDate.now(), null, null, null);

            AnalyticsJpaController.FilterOptions options = analytics.getFilterOptions();
            AnalyticsJpaController.DashboardData dashboard = analytics.getDashboard(filter);
            AnalyticsJpaController.ReportData report = analytics.getReport(filter);

            require(dashboard.slots.total >= 0, "slot total");
            require(dashboard.systemTotals.buildings >= options.buildings.size(),
                    "system building total");
            require(dashboard.systemTotals.customerAccounts >= dashboard.customers,
                    "total customer accounts include period registrations");
            require(dashboard.systemTotals.staffAccounts >= 0,
                    "staff accounts include staff, managers and admins");
            require(dashboard.operationalSignals.visitedVehicles >= 0,
                    "visited vehicle count");
            require(dashboard.operationalSignals.blacklistedAccounts >= 0,
                    "blacklisted account count");
            require(dashboard.operationalSignals.feedbacks >= 0,
                    "feedback count");
            boolean hasBookingActivity = false;
            for (AnalyticsJpaController.ActivityRow activity : dashboard.activities) {
                if ("Booking".equals(activity.targetType)) hasBookingActivity = true;
            }
            require(hasBookingActivity, "customer bookings are included in system activity");
            require(dashboard.slots.available + dashboard.slots.occupied
                    + dashboard.slots.reserved + dashboard.slots.maintenance
                    + dashboard.slots.inactive == dashboard.slots.total,
                    "five slot statuses partition the filtered capacity");
            require(report.slotUtilizationRate.signum() >= 0, "slot utilization");
            require(report.comparisonByDay.size() == 2,
                    "daily comparison contains previous and current day");
            require(report.comparisonByMonth.size() == 2,
                    "monthly comparison contains previous and current month");
            require(report.comparisonByYear.size() == 2,
                    "yearly comparison contains previous and current year");
            require(report.selectedComparison.size() == 2,
                    "selected comparison contains two periods");
            AnalyticsJpaController.ReportData customComparison = analytics.getReport(
                    filter, "MONTH", "2026-01", "2026-07");
            require(customComparison.selectedComparison.size() == 2,
                    "custom month comparison contains two periods");
            require("2026-01".equals(customComparison.selectedComparison.get(0).label)
                    && "2026-07".equals(customComparison.selectedComparison.get(1).label),
                    "custom month comparison preserves selected periods");
            require(!options.buildings.isEmpty(), "building options");

            int zoneActiveSessions = 0;
            for (AnalyticsJpaController.AreaOption area : options.areas) {
                AnalyticsFilter areaFilter = new AnalyticsFilter(
                        filter.getStartDate(), filter.getEndDate(), null, null,
                        Integer.valueOf(area.id), null);
                AnalyticsJpaController.DashboardData areaDashboard =
                        analytics.getDashboard(areaFilter);
                zoneActiveSessions += areaDashboard.sessions.active;
            }
            require(zoneActiveSessions == dashboard.sessions.active,
                    "zone filters partition all active sessions");

            Integer buildingId = Integer.valueOf(options.buildings.get(0).id);
            Integer floorId = options.floors.stream()
                    .filter(floor -> buildingId.equals(floor.buildingId))
                    .findFirst()
                    .map(floor -> Integer.valueOf(floor.id))
                    .orElse(null);
            Integer areaId = options.areas.stream()
                    .filter(area -> floorId == null || floorId.equals(area.floorId))
                    .findFirst()
                    .map(area -> Integer.valueOf(area.id))
                    .orElse(null);
            Integer vehicleTypeId = options.vehicleTypes.isEmpty() ? null
                    : Integer.valueOf(options.vehicleTypes.get(0).id);
            AnalyticsFilter scopedFilter = new AnalyticsFilter(
                    filter.getStartDate(), filter.getEndDate(), buildingId,
                    floorId, areaId, vehicleTypeId);
            analytics.getDashboard(scopedFilter);
            analytics.getReport(scopedFilter);

            System.out.println("AnalyticsReadModelIntegrationTest: PASS"
                    + " (buildings=" + options.buildings.size()
                    + ", floors=" + options.floors.size()
                    + ", zones=" + options.areas.size()
                    + ", sessions=" + report.totalSessions + ")");
        } finally {
            JpaFactory.closeAll();
        }
    }

    private static void require(boolean condition, String label) {
        if (!condition) throw new AssertionError("Invalid analytics result: " + label);
    }
}
