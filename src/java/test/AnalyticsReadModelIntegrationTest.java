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
                    LocalDate.now().minusDays(29), LocalDate.now(), null, null, null, null);

            AnalyticsJpaController.FilterOptions options = analytics.getFilterOptions();
            AnalyticsJpaController.DashboardData dashboard = analytics.getDashboard(filter);
            AnalyticsJpaController.ReportData report = analytics.getReport(filter);

            require(dashboard.slots.total >= 0, "slot total");
            require(dashboard.revenue.settledAmount.signum() >= 0, "verified revenue");
            require(dashboard.revenue.settledAmount.equals(
                    dashboard.revenue.bookingAmount.add(dashboard.revenue.monthlyPassAmount)),
                    "booking plus monthly-pass revenue total");
            require(dashboard.revenue.settledTransactions
                    == dashboard.revenue.bookingTransactions
                    + dashboard.revenue.monthlyPassTransactions,
                    "booking plus monthly-pass transaction total");
            require(report.slotUtilizationRate.signum() >= 0, "slot utilization");
            require(options.revenueSources.size() == 6, "revenue source options");
            require(!options.buildings.isEmpty(), "building options");

            for (String source : options.revenueSources) {
                AnalyticsFilter sourceFilter = new AnalyticsFilter(
                        filter.getStartDate(), filter.getEndDate(), null, null, null, source);
                analytics.getDashboard(sourceFilter);
                analytics.getReport(sourceFilter);
            }

            Integer buildingId = options.buildings.isEmpty() ? null
                    : Integer.valueOf(options.buildings.get(0).id);
            Integer floorId = options.floors.stream()
                    .filter(floor -> buildingId == null || buildingId.equals(floor.buildingId))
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
                    floorId, areaId, vehicleTypeId, null);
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
