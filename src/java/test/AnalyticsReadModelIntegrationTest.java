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
                    LocalDate.now().minusDays(29), LocalDate.now(), null);

            AnalyticsJpaController.FilterOptions options = analytics.getFilterOptions();
            AnalyticsJpaController.DashboardData dashboard = analytics.getDashboard(filter);
            AnalyticsJpaController.ReportData report = analytics.getReport(filter);

            require(dashboard.systemTotals.vehicleTypes >= options.vehicleTypes.size(),
                    "system vehicle type total");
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

            Integer vehicleTypeId = options.vehicleTypes.isEmpty() ? null
                    : Integer.valueOf(options.vehicleTypes.get(0).id);
            AnalyticsFilter scopedFilter = new AnalyticsFilter(
                    filter.getStartDate(), filter.getEndDate(), vehicleTypeId);
            analytics.getDashboard(scopedFilter);
            analytics.getReport(scopedFilter);

            System.out.println("AnalyticsReadModelIntegrationTest: PASS"
                    + " (vehicleTypes=" + options.vehicleTypes.size()
                    + ", sessions=" + report.totalSessions + ")");
        } finally {
            JpaFactory.closeAll();
        }
    }

    private static void require(boolean condition, String label) {
        if (!condition) throw new AssertionError("Invalid analytics result: " + label);
    }
}
