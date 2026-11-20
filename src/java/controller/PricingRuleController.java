package controller;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
import utils.JsonResponse;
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
            Map<Integer, Pricingrules> uniqueRules = new LinkedHashMap<>();
            for (Pricingrules rule : rules) {
                if (rule.getVehicleTypeId() != null) {
                    uniqueRules.put(rule.getVehicleTypeId().getVehicleTypeId(), rule);
                }
            }
            List<Object> items = JsonResponse.mapList(uniqueRules.values(), rule -> {
                Vehicletype type = rule.getVehicleTypeId();
                return JsonResponse.obj(
                        "ruleId", rule.getRuleId(),
                        "vehicleTypeId", type != null ? type.getVehicleTypeId() : null,
                        "vehicleTypeName", JsonResponse.str(type != null ? type.getTypeName() : null),
                        "firstHourPrice", rule.getFirstHourPrice() != null ? rule.getFirstHourPrice() : BigDecimal.ZERO,
                        "nextHourPrice", rule.getNextHourPrice() != null ? rule.getNextHourPrice() : BigDecimal.ZERO,
                        "maxDailyPrice", rule.getMaxDailyPrice() != null ? rule.getMaxDailyPrice() : BigDecimal.ZERO,
                        "isActive", Boolean.valueOf(rule.getIsActive()),
                        "effectiveFrom", JsonResponse.fmtDate(rule.getEffectiveFrom(), "yyyy-MM-dd"),
                        "effectiveTo", JsonResponse.fmtDate(rule.getEffectiveTo(), "yyyy-MM-dd"),
                        "revision", Integer.valueOf(rule.getRevisionNo()),
                        "replacesRuleId", rule.getReplacesRuleId(),
                        "description", JsonResponse.str(type != null ? type.getDescription() : null));
            });
            JsonResponse.send(response, items);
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
            RevisionResult updated = pricingRuleDao.reviseRuleAndVehicleInfo(ruleId, vehicleTypeId,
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
            JsonResponse.ok(response, "ruleId", updated.ruleId, "previousRuleId", updated.previousRuleId,
                    "revision", updated.revision, "revised", updated.revised);
        } catch (Exception exception) {
            log("Unable to save pricing rule", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to save pricing rule.");
        }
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
}
