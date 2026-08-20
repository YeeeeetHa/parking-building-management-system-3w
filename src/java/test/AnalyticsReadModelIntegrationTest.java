package test;

import dao.AnalyticsFilter;
import dao.AnalyticsJpaController;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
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
            require(dashboard.systemTotals.buildings >= options.buildings.size(),
                    "system building total");
            require(dashboard.systemTotals.customerAccounts >= dashboard.customers,
                    "total customer accounts include period registrations");
            require(dashboard.systemTotals.staffAccounts >= 0,
                    "staff accounts include staff, managers and admins");
            require(dashboard.operationalSignals.visitedVehicles >= 0,
                    "visited vehicle count");
            require(dashboard.operationalSignals.refundedCustomers >= 0,
                    "refunded customer count");
            require(dashboard.operationalSignals.blacklistedAccounts >= 0,
                    "blacklisted account count");
            require(dashboard.operationalSignals.customerDebts >= 0,
                    "outstanding customer debt count");
            require(dashboard.operationalSignals.issues >= 0,
                    "issue count");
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
            require(dashboard.revenue.settledAmount.signum() >= 0, "verified revenue");
            require(dashboard.revenue.settledAmount.equals(
                    dashboard.revenue.bookingAmount.add(dashboard.revenue.monthlyPassAmount)),
                    "booking plus monthly-pass revenue total");
            require(dashboard.revenue.settledTransactions
                    == dashboard.revenue.bookingTransactions
                    + dashboard.revenue.monthlyPassTransactions,
                    "booking plus monthly-pass transaction total");
            require(report.slotUtilizationRate.signum() >= 0, "slot utilization");
            require(sumRevenue(report.byDay).compareTo(report.revenue.settledAmount) == 0,
                    "daily trend matches total revenue");
            require(sumRevenue(report.byWeek).compareTo(report.revenue.settledAmount) == 0,
                    "weekly trend matches total revenue");
            require(sumRevenue(report.byMonth).compareTo(report.revenue.settledAmount) == 0,
                    "monthly trend matches total revenue");
            require(sumRevenue(report.nonMonthlyPassByDay)
                    .add(sumRevenue(report.monthlyPassByDay))
                    .compareTo(report.revenue.settledAmount) == 0,
                    "daily trend separates non-monthly and monthly-pass revenue");
            require(sumRevenue(report.nonMonthlyPassByDay)
                    .compareTo(report.revenue.bookingAmount) == 0,
                    "non-monthly trend matches parking revenue");
            require(sumRevenue(report.monthlyPassByDay)
                    .compareTo(report.revenue.monthlyPassAmount) == 0,
                    "monthly-pass trend matches monthly-pass revenue");
            require(report.comparisonByDay.size() == 2,
                    "daily comparison contains previous and current day");
            require(report.comparisonByMonth.size() == 2,
                    "monthly comparison contains previous and current month");
            require(report.comparisonByYear.size() == 2,
                    "yearly comparison contains previous and current year");
            require(report.selectedComparison.size() == 2,
                    "selected comparison contains two periods");
            require(report.transactionHistory != null,
                    "transaction history is available");
            AnalyticsJpaController.ReportData customComparison = analytics.getReport(
                    filter, "MONTH", "2026-01", "2026-07");
            require(customComparison.selectedComparison.size() == 2,
                    "custom month comparison contains two periods");
            require("2026-01".equals(customComparison.selectedComparison.get(0).label)
                    && "2026-07".equals(customComparison.selectedComparison.get(1).label),
                    "custom month comparison preserves selected periods");
            require(sumRevenue(report.byVehicleType).compareTo(report.revenue.settledAmount) == 0,
                    "vehicle breakdown matches total revenue");
            require(sumRevenue(report.byFloor).compareTo(report.revenue.settledAmount) == 0,
                    "floor breakdown matches total revenue");
            require(sumSettledSources(report.bySource).compareTo(report.revenue.settledAmount) == 0,
                    "source breakdown splits overdue without changing settled total");
            require(options.revenueSources.size() == 5, "revenue source options");
            require(!options.revenueSources.contains("ADJUSTMENT"),
                    "adjustment is hidden from revenue source options");
            require(!options.buildings.isEmpty(), "building options");

            BigDecimal zoneBookingRevenue = BigDecimal.ZERO;
            int zoneBookingTransactions = 0;
            int zoneActiveSessions = 0;
            for (AnalyticsJpaController.AreaOption area : options.areas) {
                AnalyticsFilter areaFilter = new AnalyticsFilter(
                        filter.getStartDate(), filter.getEndDate(), null, null,
                        Integer.valueOf(area.id), null, null);
                AnalyticsJpaController.DashboardData areaDashboard =
                        analytics.getDashboard(areaFilter);
                zoneBookingRevenue = zoneBookingRevenue.add(
                        areaDashboard.revenue.bookingAmount);
                zoneBookingTransactions += areaDashboard.revenue.bookingTransactions;
                zoneActiveSessions += areaDashboard.sessions.active;
            }
            require(zoneBookingRevenue.compareTo(dashboard.revenue.bookingAmount) == 0,
                    "zone filters partition all booking revenue");
            require(zoneBookingTransactions == dashboard.revenue.bookingTransactions,
                    "zone filters partition all booking transactions");
            require(zoneActiveSessions == dashboard.sessions.active,
                    "zone filters partition all active sessions");

            for (String source : options.revenueSources) {
                AnalyticsFilter sourceFilter = new AnalyticsFilter(
                        filter.getStartDate(), filter.getEndDate(), null, null, null, source);
                analytics.getDashboard(sourceFilter);
                AnalyticsJpaController.ReportData sourceReport = analytics.getReport(sourceFilter);
                if (!"REFUND".equals(source) && !"ADJUSTMENT".equals(source)) {
                    require(sumRevenue(sourceReport.byDay)
                            .compareTo(sourceReport.revenue.settledAmount) == 0,
                            source + " daily trend matches filtered revenue");
                    require(sumRevenue(sourceReport.byVehicleType)
                            .compareTo(sourceReport.revenue.settledAmount) == 0,
                            source + " vehicle breakdown matches filtered revenue");
                    require(sumRevenue(sourceReport.byFloor)
                            .compareTo(sourceReport.revenue.settledAmount) == 0,
                            source + " floor breakdown matches filtered revenue");
                }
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

    private static BigDecimal sumRevenue(
            List<? extends AnalyticsJpaController.NamedMetricRow> rows) {
        BigDecimal total = BigDecimal.ZERO;
        for (AnalyticsJpaController.NamedMetricRow row : rows) {
            total = total.add(row.revenue);
        }
        return total;
    }

    private static BigDecimal sumSettledSources(
            List<? extends AnalyticsJpaController.NamedMetricRow> rows) {
        BigDecimal total = BigDecimal.ZERO;
        for (AnalyticsJpaController.NamedMetricRow row : rows) {
            if (!"REFUND".equals(row.label) && !"ADJUSTMENT".equals(row.label)) {
                total = total.add(row.revenue);
            }
        }
        return total;
    }
}
