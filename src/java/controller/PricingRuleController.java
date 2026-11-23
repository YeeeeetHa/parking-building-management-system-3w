package controller;

import dao.StaffJpaController;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.google.gson.JsonObject;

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
 * Handles pricing rule management APIs.
 *
 * <ul>
 *   <li>{@code GET /api/v1/pricing-rules} — list active pricing rules by vehicle type (admin, manager)</li>
 *   <li>{@code PUT /api/v1/pricing-rules/{id}} — revise an existing pricing rule or create initial rule (admin, manager)</li>
 * </ul>
 */
@WebServlet(name = "PricingRuleController", urlPatterns = {
        "/api/v1/pricing-rules",
        "/api/v1/pricing-rules/*" })
public class PricingRuleController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;

    private final PricingrulesJpaController pricingRuleDao = JpaFactory.get(PricingrulesJpaController.class);
    private final SessionManager staffDao = new SessionManager(JpaFactory.get(StaffJpaController.class));
    private final AuditlogJpaController auditDao = JpaFactory.get(AuditlogJpaController.class);

    @Override
    protected String getAllowedMethods() {
        return "GET, PUT, OPTIONS";
    }

    private String requireManager(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return AuthUtils.requireRole(request, response, staffDao, "admin", "manager");
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        prepareJson(response);
        HelperUtils.setCorsHeaders(response, getAllowedMethods());
        if (requireManager(request, response) == null) return;
        if (pathSegments(request).length != 0) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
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

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        prepareJson(response);
        HelperUtils.setCorsHeaders(response, getAllowedMethods());
        String token = requireManager(request, response);
        if (token == null) return;

        String rawBody = readBody(request);
        JsonObject json = parseJsonObject(rawBody);
        Map<String, String> form = parseFormBody(rawBody);

        String[] segs = pathSegments(request);
        Integer ruleId = segs.length == 1
                ? parseNonNegativeInt(segs[0])
                : parseNonNegativeInt(extractParam(request, json, form, "ruleId"));
        Integer vehicleTypeId = parsePositiveInt(extractParam(request, json, form, "vehicleTypeId"));
        BigDecimal firstHourPrice = parseMoney(extractParam(request, json, form, "firstHourPrice"));
        BigDecimal nextHourPrice = parseMoney(extractParam(request, json, form, "nextHourPrice"));
        BigDecimal maxDailyPrice = parseMoney(extractParam(request, json, form, "maxDailyPrice"));
        String isActiveStr = extractParam(request, json, form, "isActive");
        boolean active = isActiveStr == null || Boolean.parseBoolean(isActiveStr);
        String description = extractParam(request, json, form, "description");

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
