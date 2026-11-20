package controller;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializer;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;
import dao.AnalyticsFilter;
import dao.AnalyticsJpaController.DashboardData;
import dao.AnalyticsJpaController.FilterOptions;
import dao.AnalyticsJpaController.ReportData;
import dao.AnalyticsJpaController.TimeMetricRow;
import dao.AnalyticsJpaController.ZoneRow;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import javax.servlet.http.HttpServletRequest;
import utils.JsonResponse;

/** Shared request parsing and Gson serialization for analytics endpoints. */
final class AnalyticsSupport {

    private static final TypeAdapter<String> NULL_TO_EMPTY = new TypeAdapter<String>() {
        @Override
        public void write(JsonWriter out, String value) throws IOException {
            out.value(value == null ? "" : value);
        }

        @Override
        public String read(JsonReader in) throws IOException {
            return in.peek() == JsonToken.NULL ? "" : in.nextString();
        }
    };

    private static final TypeAdapter<BigDecimal> ZERO_IF_NULL_DECIMAL = new TypeAdapter<BigDecimal>() {
        @Override
        public void write(JsonWriter out, BigDecimal value) throws IOException {
            out.value(value == null ? BigDecimal.ZERO : value);
        }

        @Override
        public BigDecimal read(JsonReader in) throws IOException {
            return in.peek() == JsonToken.NULL ? BigDecimal.ZERO : new BigDecimal(in.nextString());
        }
    };

    private static final Gson ANALYTICS_GSON = new GsonBuilder()
            .serializeNulls()
            .disableHtmlEscaping()
            .registerTypeAdapter(String.class, NULL_TO_EMPTY)
            .registerTypeAdapter(BigDecimal.class, ZERO_IF_NULL_DECIMAL)
            .registerTypeAdapter(ZoneRow.class, (JsonSerializer<ZoneRow>) (row, t, ctx) -> {
                JsonObject o = new JsonObject();
                o.addProperty("areaId", row.areaId);
                o.addProperty("areaCode", JsonResponse.str(row.areaCode));
                o.addProperty("area_code", JsonResponse.str(row.areaCode));
                o.addProperty("floorCode", JsonResponse.str(row.floorCode));
                o.addProperty("total", row.total);
                o.addProperty("occupied", row.occupied);
                return o;
            })
            .registerTypeAdapter(TimeMetricRow.class, (JsonSerializer<TimeMetricRow>) (row, t, ctx) -> {
                JsonObject o = new JsonObject();
                String label = JsonResponse.str(row.label);
                o.addProperty("period", label);
                o.addProperty("date", label);
                o.addProperty("month", label);
                o.addProperty("count", row.count);
                o.addProperty("tickets", row.count);
                o.addProperty("revenue", row.revenue == null ? BigDecimal.ZERO : row.revenue);
                return o;
            })
            .create();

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
        return ANALYTICS_GSON.toJson(options);
    }

    static String dashboardJson(DashboardData data) {
        int vehicleTotal = data.vehicleTypes.stream().mapToInt(r -> r.count).sum();
        JsonObject root = ANALYTICS_GSON.toJsonTree(data).getAsJsonObject();
        JsonObject vehicleTypes = new JsonObject();
        vehicleTypes.addProperty("total", vehicleTotal);
        vehicleTypes.add("items", root.get("vehicleTypes"));
        root.add("vehicleTypes", vehicleTypes);
        return ANALYTICS_GSON.toJson(root);
    }

    static String reportJson(ReportData report) {
        BigDecimal settled = report.revenue.settledAmount == null ? BigDecimal.ZERO : report.revenue.settledAmount;
        BigDecimal average = report.revenue.settledTransactions == 0 ? BigDecimal.ZERO
                : settled.divide(BigDecimal.valueOf(report.revenue.settledTransactions), 2, RoundingMode.HALF_UP);
        JsonObject root = ANALYTICS_GSON.toJsonTree(report).getAsJsonObject();
        // Backward-compatible summary aliases for existing report clients.
        root.addProperty("totalServed", report.totalSessions);
        root.addProperty("paid", report.revenue.settledTransactions);
        root.addProperty("unpaid", Math.max(0, report.totalSessions - report.revenue.settledTransactions));
        root.addProperty("grossEarnings", settled);
        root.addProperty("avgPerTicket", average);
        root.addProperty("vehicleTurns", report.completedSessions);
        return ANALYTICS_GSON.toJson(root);
    }
}
