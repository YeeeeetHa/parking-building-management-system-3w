package controller;

import java.io.IOException;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.PaymentJpaController;
import dao.PaymentJpaController.NamedReportRow;
import dao.PaymentJpaController.ReportData;
import dao.PaymentJpaController.ReportRow;

import utils.AuthUtils;
import utils.JpaFactory;
import utils.SessionManager;

/**
 * Supplies the admin analytics page with payment and ticket statistics.
 *
 * <p>Endpoint: GET /ReportController?startDate=&endDate=.</p>
 */
@WebServlet(name = "ReportController", urlPatterns = { "/ReportController" })
public class ReportController extends HttpServlet {

    /* ── Dependencies ───────────────────────── */

    private final PaymentJpaController paymentDao = JpaFactory.getPaymentController();
    private final SessionManager staffDao = new SessionManager(JpaFactory.getStaffController());

    /* ── Internal Utilities ─────────────────── */

    /**
     * Authenticates admin or manager access.
     *
     * @param request the HTTP request
     * @param response the HTTP response
     * @return true when authorized
     * @throws IOException if the error response cannot be written
     */
    private boolean authenticate(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return AuthUtils.requireRole(request, response, staffDao, "manager") != null;
    }

    /* ── HTTP Method Handlers ───────────────── */

    /**
     * Handles CORS preflight.
     *
     * @param request the HTTP request
     * @param response the HTTP response
     */
    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        // Sets broad Cross-Origin Resource Sharing headers for preflight requests.
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        
        // Confirms successful preflight evaluation.
        response.setStatus(HttpServletResponse.SC_OK);
    }

    /**
     * Generates the report for an inclusive date range.
     *
     * @param request the HTTP request
     * @param response the HTTP response
     * @throws IOException if the response cannot be written
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        // Configures HTTP response content type and permissions.
        prepareJson(response);
        
        // Restricts data access to authorized roles.
        if (!authenticate(request, response)) {
            return;
        }

        LocalDate startDate;
        LocalDate endDate;
        try {
            // Parses requested date boundaries.
            startDate = LocalDate.parse(request.getParameter("startDate"));
            endDate = LocalDate.parse(request.getParameter("endDate"));
            if (startDate.isAfter(endDate)) {
                throw new IllegalArgumentException("Start date cannot be after end date.");
            }
        } catch (DateTimeParseException | NullPointerException exception) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Dates must use the YYYY-MM-DD format.");
            return;
        } catch (IllegalArgumentException exception) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, exception.getMessage());
            return;
        }

        try {
            // Generates comprehensive report data for the given time frame.
            ReportData report = paymentDao.generateReport(startDate, endDate);
            
            // Transmits serialized report data directly to the client.
            response.getWriter().print(reportJson(report));
        } catch (Exception exception) {
            // Logs data aggregation failures.
            log("Unable to generate parking report", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to generate the report. Please try again.");
        }
    }

    /**
     * Serializes report data.
     *
     * @param report report data
     * @return JSON body
     */
    private String reportJson(ReportData report) {
        StringBuilder json = new StringBuilder();
        json.append('{')
                .append("\"startDate\":\"").append(report.startDate).append("\",")
                .append("\"endDate\":\"").append(report.endDate).append("\",")
                .append("\"totalServed\":").append(report.totalServed).append(',')
                .append("\"paid\":").append(report.paid).append(',')
                .append("\"unpaid\":").append(report.unpaid).append(',')
                .append("\"pending\":").append(report.pending).append(',')
                .append("\"failed\":").append(report.failed).append(',')
                .append("\"canceled\":").append(report.canceled).append(',')
                .append("\"refunded\":").append(report.refunded).append(',')
                .append("\"unknownStatus\":").append(report.unknownStatus).append(',')
                .append("\"grossEarnings\":").append(money(report.grossEarnings)).append(',')
                .append("\"avgPerTicket\":").append(money(report.avgPerTicket)).append(',')
                .append("\"vehicleTurns\":").append(report.vehicleTurns).append(',')
                .append("\"slotUtilizationRate\":").append(money(report.slotUtilizationRate)).append(',')
                .append("\"byDay\":[");
        appendRows(json, report.byDay, "date");
        json.append("],\"byMonth\":[");
        appendRows(json, report.byMonth, "month");
        json.append("],\"revenueByVehicleType\":[");
        appendNamedRows(json, report.revenueByVehicleType, "typeName", "turns");
        json.append("],\"revenueByVenue\":[");
        appendNamedRows(json, report.revenueByVenue, "venue", "tickets");
        return json.append("]}").toString();
    }

    /**
     * Appends date/month rows.
     *
     * @param json JSON builder
     * @param rows report rows
     * @param labelKey JSON label key
     */
    private void appendRows(StringBuilder json, Iterable<ReportRow> rows, String labelKey) {
        boolean first = true;
        for (ReportRow row : rows) {
            if (!first) json.append(',');
            first = false;
            json.append('{')
                    .append("\"").append(labelKey).append("\":\"").append(escapeJson(row.label)).append("\",")
                    .append("\"tickets\":").append(row.tickets).append(',')
                    .append("\"revenue\":").append(money(row.revenue))
                    .append('}');
        }
    }

    /**
     * Appends named aggregate rows.
     *
     * @param json JSON builder
     * @param rows named rows
     * @param nameKey JSON name key
     * @param countKey JSON count key
     */
    private void appendNamedRows(StringBuilder json, Iterable<NamedReportRow> rows, String nameKey, String countKey) {
        boolean first = true;
        for (NamedReportRow row : rows) {
            if (!first) json.append(',');
            first = false;
            json.append('{')
                    .append("\"").append(nameKey).append("\":\"").append(escapeJson(row.name)).append("\",")
                    .append("\"").append(countKey).append("\":").append(row.turns).append(',')
                    .append("\"revenue\":").append(money(row.revenue))
                    .append('}');
        }
    }

    /**
     * Prepares JSON response headers.
     *
     * @param response the HTTP response
     */
    private void prepareJson(HttpServletResponse response) {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
    }

    /**
     * Writes a JSON error response.
     *
     * @param response HTTP response
     * @param status HTTP status
     * @param message message
     * @throws IOException if response cannot be written
     */
    private void writeError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        try (PrintWriter writer = response.getWriter()) {
            writer.print("{\"error\":\"" + escapeJson(message) + "\"}");
        }
    }

    /**
     * Formats a decimal.
     *
     * @param value decimal value
     * @return JSON number string
     */
    private String money(BigDecimal value) {
        return value == null ? "0" : value.toPlainString();
    }

    /**
     * Escapes JSON text.
     *
     * @param value raw value
     * @return escaped value
     */
    private String escapeJson(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\r", "\\r").replace("\n", "\\n");
    }
}
