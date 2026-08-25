package controller;

import dao.AnalyticsFilter;
import dao.AnalyticsJpaController.AreaOption;
import dao.AnalyticsJpaController.ActivityRow;
import dao.AnalyticsJpaController.ActiveVehicleRow;
import dao.AnalyticsJpaController.DashboardData;
import dao.AnalyticsJpaController.FilterOptions;
import dao.AnalyticsJpaController.NamedMetricRow;
import dao.AnalyticsJpaController.Option;
import dao.AnalyticsJpaController.ReportData;
import dao.AnalyticsJpaController.TimeMetricRow;
import dao.AnalyticsJpaController.TransactionHistoryRow;
import dao.AnalyticsJpaController.ZoneRow;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import javax.servlet.http.HttpServletRequest;

/** Shared request parsing and JSON serialization for analytics endpoints. */
final class AnalyticsSupport {

    private AnalyticsSupport() {}

    static AnalyticsFilter parseFilter(HttpServletRequest request) {
        LocalDate today = LocalDate.now();
        boolean allTimes = parseBoolean(request.getParameter("allTimes"));
        LocalDate start = allTimes ? LocalDate.of(1900, 1, 1)
                : parseDate(request.getParameter("startDate"), today.minusDays(29), "startDate");
        LocalDate end = allTimes ? LocalDate.of(2099, 12, 31)
                : parseDate(request.getParameter("endDate"), today, "endDate");
        return new AnalyticsFilter(start, end,
                optionalInt(request.getParameter("buildingId"), "buildingId"),
                optionalInt(request.getParameter("floorId"), "floorId"),
                optionalInt(firstNonBlank(request.getParameter("areaId"), request.getParameter("zoneId")), "areaId"),
                optionalInt(request.getParameter("vehicleTypeId"), "vehicleTypeId"),
                request.getParameter("revenueSource"), allTimes);
    }

    private static boolean parseBoolean(String value) {
        return "true".equalsIgnoreCase(value) || "1".equals(value);
    }

    private static LocalDate parseDate(String value, LocalDate fallback, String field) {
        if (value == null || value.trim().isEmpty()) return fallback;
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException(field + " must use YYYY-MM-DD format.");
        }
    }

    private static Integer optionalInt(String value, String field) {
        if (value == null || value.trim().isEmpty()) return null;
        try {
            return Integer.valueOf(value.trim());
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(field + " must be an integer.");
        }
    }

    private static String firstNonBlank(String first, String second) {
        return first != null && !first.trim().isEmpty() ? first : second;
    }

    static String filtersJson(FilterOptions options) {
        StringBuilder json = new StringBuilder("{");
        json.append("\"buildingSupported\":").append(options.buildingSupported).append(',');
        field(json, "buildingNote", options.buildingNote).append(',');
        json.append("\"buildings\":"); appendOptions(json, options.buildings); json.append(',');
        json.append("\"floors\":[");
        for (int i = 0; i < options.floors.size(); i++) {
            if (i > 0) json.append(',');
            dao.AnalyticsJpaController.FloorOption option = options.floors.get(i);
            json.append('{').append("\"id\":").append(option.id).append(',');
            field(json, "name", option.name).append(',');
            json.append("\"buildingId\":")
                    .append(option.buildingId == null ? "null" : option.buildingId).append('}');
        }
        json.append("],");
        json.append("\"areas\":[");
        for (int i = 0; i < options.areas.size(); i++) {
            if (i > 0) json.append(',');
            AreaOption option = options.areas.get(i);
            json.append('{').append("\"id\":").append(option.id).append(',');
            field(json, "name", option.name).append(',');
            json.append("\"floorId\":").append(option.floorId == null ? "null" : option.floorId).append('}');
        }
        json.append("],\"vehicleTypes\":"); appendOptions(json, options.vehicleTypes); json.append(',');
        json.append("\"revenueSources\":[");
        for (int i = 0; i < options.revenueSources.size(); i++) {
            if (i > 0) json.append(',');
            quoted(json, options.revenueSources.get(i));
        }
        return json.append("]}").toString();
    }

    static String dashboardJson(DashboardData data) {
        int vehicleTotal = 0;
        for (NamedMetricRow row : data.vehicleTypes) vehicleTotal += row.count;
        StringBuilder json = new StringBuilder("{");
        field(json, "startDate", data.startDate).append(',');
        field(json, "endDate", data.endDate).append(',');
        json.append("\"customers\":").append(data.customers).append(',');
        json.append("\"vehicles\":").append(data.vehicles).append(',');
        json.append("\"systemTotals\":{")
                .append("\"buildings\":").append(data.systemTotals.buildings).append(',')
                .append("\"floors\":").append(data.systemTotals.floors).append(',')
                .append("\"zones\":").append(data.systemTotals.zones).append(',')
                .append("\"passTypes\":").append(data.systemTotals.passTypes).append(',')
                .append("\"vehicleTypes\":").append(data.systemTotals.vehicleTypes).append(',')
                .append("\"customerAccounts\":").append(data.systemTotals.customerAccounts).append(',')
                .append("\"staffAccounts\":").append(data.systemTotals.staffAccounts).append("},");
        json.append("\"operationalSignals\":{")
                .append("\"visitedVehicles\":").append(data.operationalSignals.visitedVehicles).append(',')
                .append("\"refundedCustomers\":").append(data.operationalSignals.refundedCustomers).append(',')
                .append("\"blacklistedAccounts\":").append(data.operationalSignals.blacklistedAccounts).append(',')
                .append("\"customerDebts\":").append(data.operationalSignals.customerDebts).append(',')
                .append("\"issues\":").append(data.operationalSignals.issues).append(',')
                .append("\"feedbacks\":").append(data.operationalSignals.feedbacks).append("},");
        json.append("\"slots\":{")
                .append("\"total\":").append(data.slots.total).append(',')
                .append("\"available\":").append(data.slots.available).append(',')
                .append("\"occupied\":").append(data.slots.occupied).append(',')
                .append("\"reserved\":").append(data.slots.reserved).append(',')
                .append("\"maintenance\":").append(data.slots.maintenance).append(',')
                .append("\"inactive\":").append(data.slots.inactive).append("},");
        json.append("\"reservations\":{")
                .append("\"total\":").append(data.reservations.total).append(',')
                .append("\"awaitingArrival\":").append(data.reservations.awaitingArrival).append(',')
                .append("\"todayScheduled\":").append(data.reservations.todayScheduled).append(',')
                .append("\"advancePipeline\":").append(data.reservations.advancePipeline).append(',')
                .append("\"overdue\":").append(data.reservations.overdue).append("},");
        json.append("\"sessions\":{")
                .append("\"total\":").append(data.sessions.total).append(',')
                .append("\"active\":").append(data.sessions.active).append(',')
                .append("\"completed\":").append(data.sessions.completed).append(',')
                .append("\"averageDurationMinutes\":").append(money(data.sessions.averageDurationMinutes)).append("},");
        appendRevenue(json, data.revenue).append(',');
        json.append("\"monthlyPasses\":{")
                .append("\"purchased\":").append(data.monthlyPasses.purchased).append(',')
                .append("\"active\":").append(data.monthlyPasses.active).append("},");
        json.append("\"vehicleTypes\":{\"total\":").append(vehicleTotal).append(",\"items\":");
        appendNamedRows(json, data.vehicleTypes).append("},");
        json.append("\"registeredVehicleTypes\":");
        appendNamedRows(json, data.registeredVehicleTypes).append(',');
        json.append("\"zones\":[");
        for (int i = 0; i < data.zones.size(); i++) {
            if (i > 0) json.append(',');
            ZoneRow row = data.zones.get(i);
            json.append('{').append("\"areaId\":").append(row.areaId).append(',');
            field(json, "areaCode", row.areaCode).append(',');
            field(json, "area_code", row.areaCode).append(',');
            field(json, "floorCode", row.floorCode).append(',');
            json.append("\"total\":").append(row.total).append(',')
                    .append("\"occupied\":").append(row.occupied).append('}');
        }
        json.append("],\"activeVehicles\":[");
        for (int i = 0; i < data.activeVehicles.size(); i++) {
            if (i > 0) json.append(',');
            ActiveVehicleRow row = data.activeVehicles.get(i);
            json.append('{').append("\"ticketId\":").append(row.ticketId).append(',');
            field(json, "licensePlate", row.licensePlate).append(',');
            field(json, "slotCode", row.slotCode).append(',');
            field(json, "checkInTime", row.checkInTime).append('}');
        }
        json.append("],\"activities\":[");
        for (int i = 0; i < data.activities.size(); i++) {
            if (i > 0) json.append(',');
            ActivityRow row = data.activities.get(i);
            json.append('{');
            field(json, "id", row.id).append(',');
            field(json, "category", row.category).append(',');
            field(json, "action", row.action).append(',');
            field(json, "targetType", row.targetType).append(',');
            field(json, "targetId", row.targetId).append(',');
            field(json, "title", row.title).append(',');
            field(json, "detail", row.detail).append(',');
            field(json, "actor", row.actor).append(',');
            field(json, "createdAt", row.createdAt).append('}');
        }
        return json.append("]}").toString();
    }

    static String reportJson(ReportData report) {
        BigDecimal average = report.revenue.settledTransactions == 0 ? BigDecimal.ZERO
                : report.revenue.settledAmount.divide(
                        BigDecimal.valueOf(report.revenue.settledTransactions), 2, RoundingMode.HALF_UP);
        StringBuilder json = new StringBuilder("{");
        field(json, "startDate", report.startDate).append(',');
        field(json, "endDate", report.endDate).append(',');
        json.append("\"totalSessions\":").append(report.totalSessions).append(',')
                .append("\"activeSessions\":").append(report.activeSessions).append(',')
                .append("\"completedSessions\":").append(report.completedSessions).append(',')
                .append("\"averageDurationMinutes\":").append(money(report.averageDurationMinutes)).append(',')
                .append("\"slotUtilizationRate\":").append(money(report.slotUtilizationRate)).append(',');
        appendRevenue(json, report.revenue).append(',');
        json.append("\"nonMonthlyPassByDay\":"); appendTimeRows(json, report.nonMonthlyPassByDay); json.append(',');
        json.append("\"nonMonthlyPassByWeek\":"); appendTimeRows(json, report.nonMonthlyPassByWeek); json.append(',');
        json.append("\"nonMonthlyPassByMonth\":"); appendTimeRows(json, report.nonMonthlyPassByMonth); json.append(',');
        json.append("\"monthlyPassByDay\":"); appendTimeRows(json, report.monthlyPassByDay); json.append(',');
        json.append("\"monthlyPassByWeek\":"); appendTimeRows(json, report.monthlyPassByWeek); json.append(',');
        json.append("\"monthlyPassByMonth\":"); appendTimeRows(json, report.monthlyPassByMonth); json.append(',');
        json.append("\"comparisonByDay\":"); appendTimeRows(json, report.comparisonByDay); json.append(',');
        json.append("\"comparisonByMonth\":"); appendTimeRows(json, report.comparisonByMonth); json.append(',');
        json.append("\"comparisonByYear\":"); appendTimeRows(json, report.comparisonByYear); json.append(',');
        json.append("\"selectedComparison\":"); appendTimeRows(json, report.selectedComparison); json.append(',');
        json.append("\"transactionHistory\":[");
        for (int i = 0; i < report.transactionHistory.size(); i++) {
            if (i > 0) json.append(',');
            TransactionHistoryRow row = report.transactionHistory.get(i);
            json.append('{');
            field(json, "id", row.id).append(',');
            field(json, "type", row.type).append(',');
            field(json, "createdAt", row.createdAt).append(',');
            field(json, "status", row.status).append(',');
            json.append("\"amount\":").append(money(row.amount)).append(',');
            field(json, "customer", row.customer).append(',');
            field(json, "licensePlate", row.licensePlate).append(',');
            field(json, "detail", row.detail).append('}');
        }
        json.append("],");
        json.append("\"byDay\":"); appendTimeRows(json, report.byDay); json.append(',');
        json.append("\"byWeek\":"); appendTimeRows(json, report.byWeek); json.append(',');
        json.append("\"byMonth\":"); appendTimeRows(json, report.byMonth); json.append(',');
        json.append("\"bySource\":"); appendNamedRows(json, report.bySource); json.append(',');
        json.append("\"byVehicleType\":"); appendNamedRows(json, report.byVehicleType); json.append(',');
        json.append("\"byFloor\":"); appendNamedRows(json, report.byFloor); json.append(',');
        json.append("\"paymentStatuses\":"); appendNamedRows(json, report.paymentStatuses); json.append(',');

        // Backward-compatible summary aliases for existing report clients.
        json.append("\"totalServed\":").append(report.totalSessions).append(',')
                .append("\"paid\":").append(report.revenue.settledTransactions).append(',')
                .append("\"unpaid\":").append(Math.max(0,
                        report.totalSessions - report.revenue.settledTransactions)).append(',')
                .append("\"grossEarnings\":").append(money(report.revenue.settledAmount)).append(',')
                .append("\"avgPerTicket\":").append(money(average)).append(',')
                .append("\"vehicleTurns\":").append(report.completedSessions);
        return json.append('}').toString();
    }

    private static StringBuilder appendRevenue(StringBuilder json,
            dao.AnalyticsJpaController.RevenueMetrics revenue) {
        return json.append("\"revenue\":{")
                .append("\"bookingTransactions\":").append(revenue.bookingTransactions).append(',')
                .append("\"bookingAmount\":").append(money(revenue.bookingAmount)).append(',')
                .append("\"monthlyPassTransactions\":").append(revenue.monthlyPassTransactions).append(',')
                .append("\"monthlyPassPurchases\":").append(revenue.monthlyPassPurchases).append(',')
                .append("\"monthlyPassRenewals\":").append(revenue.monthlyPassRenewals).append(',')
                .append("\"monthlyPassAmount\":").append(money(revenue.monthlyPassAmount)).append(',')
                .append("\"settledTransactions\":").append(revenue.settledTransactions).append(',')
                .append("\"settledAmount\":").append(money(revenue.settledAmount)).append(',')
                .append("\"refundCount\":").append(revenue.refundCount).append(',')
                .append("\"refundAmount\":").append(money(revenue.refundAmount)).append(',')
                .append("\"adjustmentCount\":").append(revenue.adjustmentCount).append(',')
                .append("\"adjustmentAmount\":").append(money(revenue.adjustmentAmount)).append('}');
    }

    private static void appendOptions(StringBuilder json, List<Option> options) {
        json.append('[');
        for (int i = 0; i < options.size(); i++) {
            if (i > 0) json.append(',');
            Option option = options.get(i);
            json.append('{').append("\"id\":").append(option.id).append(',');
            field(json, "name", option.name).append('}');
        }
        json.append(']');
    }

    private static StringBuilder appendTimeRows(StringBuilder json, List<TimeMetricRow> rows) {
        json.append('[');
        for (int i = 0; i < rows.size(); i++) {
            if (i > 0) json.append(',');
            TimeMetricRow row = rows.get(i);
            json.append('{'); field(json, "period", row.label).append(',');
            field(json, "date", row.label).append(',');
            field(json, "month", row.label).append(',');
            json.append("\"count\":").append(row.count).append(',')
                    .append("\"tickets\":").append(row.count).append(',')
                    .append("\"revenue\":").append(money(row.revenue)).append('}');
        }
        return json.append(']');
    }

    private static StringBuilder appendNamedRows(StringBuilder json, List<NamedMetricRow> rows) {
        json.append('[');
        for (int i = 0; i < rows.size(); i++) {
            if (i > 0) json.append(',');
            NamedMetricRow row = rows.get(i);
            json.append('{'); field(json, "label", row.label).append(',');
            json.append("\"count\":").append(row.count).append(',')
                    .append("\"revenue\":").append(money(row.revenue)).append('}');
        }
        return json.append(']');
    }

    private static String money(BigDecimal value) {
        return value == null ? "0" : value.toPlainString();
    }

    private static StringBuilder field(StringBuilder json, String name, String value) {
        quoted(json, name).append(':');
        return quoted(json, value);
    }

    private static StringBuilder quoted(StringBuilder json, String value) {
        return json.append('"').append(escape(value)).append('"');
    }

    private static String escape(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\r", "\\r").replace("\n", "\\n");
    }
}
