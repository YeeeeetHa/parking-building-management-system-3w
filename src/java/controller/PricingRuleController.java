package controller;

import java.io.IOException;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.List;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.AuditlogJpaController;
import dao.PricingrulesJpaController;
import dao.PricingrulesJpaController.RevisionResult;
import dto.Pricingrules;
import dto.Vehicletype;

import utils.AuthUtils;
import utils.HelperUtils;
import utils.JpaFactory;
import utils.SessionManager;

/**
 * Handles administrator pricing rule APIs.
 *
 * <p>Endpoints: GET/POST /api/v1/admin/pricing-rules.</p>
 */
@WebServlet(name = "PricingRuleController", urlPatterns = { "/api/v1/admin/pricing-rules" })
public class PricingRuleController extends BaseHttpServlet {

    private final PricingrulesJpaController pricingRuleDao = JpaFactory.getPricingrulesController();
    private final SessionManager staffDao = new SessionManager(JpaFactory.getStaffController());
    private final AuditlogJpaController auditDao = JpaFactory.getAuditlogController();
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm:ss");
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd");

    /* ── CORS configuration ────────────────── */

    @Override
    protected String getAllowedMethods() {
        return "GET, POST, OPTIONS";
    }

    /* ── HTTP Method Handlers ───────────────── */

    /**
     * Requires admin or manager role.
     *
     * @param request the HTTP request
     * @param response the HTTP response
     * @return auth token or null
     * @throws IOException if the error response cannot be written
     */
    private String requireManager(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return AuthUtils.requireRole(request, response, staffDao, "admin", "manager");
    }

    /* ── Internal Utilities ─────────────────── */

    /**
     * Returns pricing rules in the JSON shape used by the admin config page.
     *
     * @param request the HTTP request
     * @param response the HTTP response
     * @throws IOException if the response cannot be written
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        prepareJson(response);
        if (requireManager(request, response) == null) {
            return;
        }
        try {
            List<Pricingrules> rules = pricingRuleDao.listForAdmin();
            StringBuilder json = new StringBuilder("[");
            for (int i = 0; i < rules.size(); i++) {
                if (i > 0) {
                    json.append(',');
                }
                appendRule(json, rules.get(i));
            }
            json.append(']');
            response.getWriter().write(json.toString());
        } catch (Exception exception) {
            log("Unable to load pricing rules", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load pricing rules.");
        }
    }

    /**
     * Updates an existing pricing rule.
     *
     * @param request the HTTP request
     * @param response the HTTP response
     * @throws IOException if the response cannot be written
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        prepareJson(response);
        String token = requireManager(request, response);
        if (token == null) {
            return;
        }

        Integer ruleId = HelperUtils.parseInteger(request.getParameter("ruleId"));
        Integer vehicleTypeId = HelperUtils.parseInteger(request.getParameter("vehicleTypeId"));
        String dayType = normalizeDayType(request.getParameter("dayType"));
        BigDecimal firstHourPrice = parseMoney(request.getParameter("firstHourPrice"));
        BigDecimal nextHourPrice = parseMoney(request.getParameter("nextHourPrice"));
        BigDecimal maxDailyPrice = parseMoney(request.getParameter("maxDailyPrice"));
        boolean active = Boolean.parseBoolean(request.getParameter("isActive"));
        String description = request.getParameter("description");

        if (ruleId == null || ruleId < 0 || vehicleTypeId == null || vehicleTypeId <= 0) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "ruleId and vehicleTypeId are required.");
            return;
        }
        if (firstHourPrice == null || nextHourPrice == null || maxDailyPrice == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Prices must be valid non-negative numbers.");
            return;
        }

        try {
            RevisionResult updated = pricingRuleDao.reviseRuleAndVehicleInfo(ruleId, vehicleTypeId, dayType,
                    firstHourPrice, nextHourPrice, maxDailyPrice, active,
                    description != null ? description.trim() : null);
            if (updated == null) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Pricing rule not found.");
                return;
            }
            String detail = "vehicleTypeId=" + vehicleTypeId + ", firstHour=" + firstHourPrice
                    + ", nextHour=" + nextHourPrice + ", maxDaily=" + maxDailyPrice + ", active=" + active;
            auditDao.record(HelperUtils.parseInteger(staffDao.getStaffIdByToken(token)), "PRICING_RULE_UPDATE",
                    "Pricing_rules", String.valueOf(ruleId), detail);
            response.getWriter().write("{\"success\":true,\"ruleId\":" + updated.ruleId
                    + ",\"previousRuleId\":" + updated.previousRuleId
                    + ",\"revision\":" + updated.revision
                    + ",\"revised\":" + updated.revised + "}");
        } catch (Exception exception) {
            log("Unable to save pricing rule", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to save pricing rule.");
        }
    }

    /**
     * Appends one pricing rule JSON object.
     *
     * @param json JSON builder
     * @param rule pricing rule entity
     */
    private void appendRule(StringBuilder json, Pricingrules rule) {
        Vehicletype type = rule.getVehicleTypeId();
        json.append('{')
                .append("\"ruleId\":").append(number(rule.getRuleId())).append(',')
                .append("\"vehicleTypeId\":").append(type != null ? number(type.getVehicleTypeId()) : "null").append(',')
                .append("\"vehicleTypeName\":\"").append(HelperUtils.escapeJson(type != null ? type.getTypeName() : "")).append("\",")
                .append("\"dayType\":\"").append(HelperUtils.escapeJson(rule.getDayType())).append("\",")
                .append("\"startTime\":\"").append(rule.getStartTime() != null ? timeFormat.format(rule.getStartTime()) : "").append("\",")
                .append("\"endTime\":\"").append(rule.getEndTime() != null ? timeFormat.format(rule.getEndTime()) : "").append("\",")
                .append("\"firstHourPrice\":").append(money(rule.getFirstHourPrice())).append(',')
                .append("\"nextHourPrice\":").append(money(rule.getNextHourPrice())).append(',')
                .append("\"maxDailyPrice\":").append(money(rule.getMaxDailyPrice())).append(',')
                .append("\"isActive\":").append(rule.getIsActive()).append(',')
                .append("\"effectiveFrom\":\"").append(rule.getEffectiveFrom() != null ? dateFormat.format(rule.getEffectiveFrom()) : "").append("\",")
                .append("\"effectiveTo\":\"").append(rule.getEffectiveTo() != null ? dateFormat.format(rule.getEffectiveTo()) : "").append("\",")
                .append("\"revision\":").append(rule.getRevisionNo()).append(',')
                .append("\"replacesRuleId\":").append(rule.getReplacesRuleId() != null ? rule.getReplacesRuleId() : "null").append(',')
                .append("\"description\":\"").append(HelperUtils.escapeJson(type != null ? type.getDescription() : "")).append("\"")
                .append('}');
    }

    /**
     * Parses a non-negative money value.
     *
     * @param value raw value
     * @return parsed money or null
     */
    private BigDecimal parseMoney(String value) {
        try {
            BigDecimal amount = value == null || value.trim().isEmpty()
                    ? BigDecimal.ZERO : new BigDecimal(value.trim());
            return amount.compareTo(BigDecimal.ZERO) < 0 ? null : amount;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    /**
     * Normalizes day type.
     *
     * @param value raw day type
     * @return supported day type
     */
    private String normalizeDayType(String value) {
        if ("Weekday".equalsIgnoreCase(value)) {
            return "Weekday";
        }
        if ("Weekend".equalsIgnoreCase(value)) {
            return "Weekend";
        }
        return "All";
    }

    /**
     * Formats a nullable number.
     *
     * @param value number value
     * @return JSON number text
     */
    private String number(Integer value) {
        return value == null ? "null" : value.toString();
    }

    /**
     * Formats a money value.
     *
     * @param value money value
     * @return JSON number text
     */
    private String money(BigDecimal value) {
        return value == null ? "0" : value.toPlainString();
    }
}
