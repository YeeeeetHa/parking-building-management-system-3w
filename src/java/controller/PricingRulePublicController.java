package controller;

import dao.PricingrulesJpaController;
import dto.Pricingrules;
import dto.Vehicletype;
import utils.JpaFactory;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * PricingRulePublicController
 * Provides a public read-only endpoint for the homepage pricing tiers section.
 * Returns active pricing rules grouped by vehicle type.
 *
 * The simplified rule model (2026-08-23) has one active rule per vehicle type:
 * first-hour / next-hour / max-daily, applied uniformly at any time of day,
 * any day of the week.
 *
 * Endpoints:
 * - GET /api/v1/pricing-rules/public
 */
@WebServlet(name = "PricingRulePublicController", urlPatterns = {"/api/v1/pricing-rules/public"})
public class PricingRulePublicController extends HttpServlet {

    /* ── Dependencies ───────────────────────── */

    private final PricingrulesJpaController pricingRuleDao = JpaFactory.getPricingrulesController();

    /* ── HTTP Method Handlers ───────────────── */

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        // Sets response content type to JSON.
        response.setContentType("application/json;charset=UTF-8");

        // Disables client-side caching to ensure fresh data delivery.
        response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);

        try {
            // Retrieves only active pricing rules with vehicle type relations.
            List<Pricingrules> rules = pricingRuleDao.listActive();

            // Groups rules by vehicle type, preserving insertion order.
            Map<Integer, Pricingrules> latestRules = new LinkedHashMap<>();
            for (Pricingrules rule : rules) {
                Vehicletype vt = rule.getVehicleTypeId();
                if (vt == null || Boolean.FALSE.equals(vt.getIsActive())) continue;
                latestRules.put(vt.getVehicleTypeId(), rule);
            }

            Map<Integer, VehicleTypeGroup> groups = new LinkedHashMap<>();
            for (Pricingrules rule : latestRules.values()) {
                Vehicletype vt = rule.getVehicleTypeId();
                if (vt == null || Boolean.FALSE.equals(vt.getIsActive())) continue;

                VehicleTypeGroup group = groups.computeIfAbsent(vt.getVehicleTypeId(), k -> {
                    VehicleTypeGroup g = new VehicleTypeGroup();
                    g.typeId = vt.getVehicleTypeId();
                    g.typeName = vt.getTypeName();
                    g.description = vt.getDescription();
                    return g;
                });

                RuleEntry entry = new RuleEntry();
                entry.ruleId = rule.getRuleId();
                entry.firstHourPrice = rule.getFirstHourPrice();
                entry.nextHourPrice = rule.getNextHourPrice();
                entry.maxDailyPrice = rule.getMaxDailyPrice();

                group.rules.append(group.ruleCount > 0 ? "," : "");
                group.rules.append("{")
                    .append("\"ruleId\":").append(entry.ruleId).append(",")
                    .append("\"firstHourPrice\":").append(entry.firstHourPrice).append(",")
                    .append("\"nextHourPrice\":").append(entry.nextHourPrice).append(",")
                    .append("\"maxDailyPrice\":").append(entry.maxDailyPrice)
                    .append("}");
                group.ruleCount++;
            }

            // Builds the top-level JSON array.
            StringBuilder json = new StringBuilder("[");
            boolean firstGroup = true;
            for (VehicleTypeGroup group : groups.values()) {
                if (!firstGroup) {
                    json.append(",");
                }
                firstGroup = false;

                json.append("{")
                    .append("\"typeId\":").append(group.typeId).append(",")
                    .append("\"typeName\":\"").append(escapeJson(group.typeName)).append("\",")
                    .append("\"description\":\"").append(escapeJson(group.description != null ? group.description : "")).append("\",")
                    .append("\"ruleCount\":").append(group.ruleCount).append(",")
                    .append("\"rules\":[").append(group.rules).append("]")
                    .append("}");
            }
            json.append("]");

            // Writes the generated JSON payload to the HTTP response stream.
            try (PrintWriter out = response.getWriter()) {
                out.print(json.toString());
            }
        } catch (Exception e) {
            // Logs server-side exceptions during retrieval process.
            log("Unable to load pricing rules for public page", e);

            // Signals an internal server error to the client.
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            try (PrintWriter out = response.getWriter()) {
                out.print("{\"error\":\"Unable to load pricing data.\"}");
            }
        }
    }

    /* ── Internal Utilities ─────────────────── */

    private String escapeJson(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private java.math.BigDecimal securePrice(java.math.BigDecimal price) {
        if (price == null || price.compareTo(new java.math.BigDecimal("10000")) < 0) {
            return new java.math.BigDecimal("10000");
        }
        return price;
    }

    /* ── Inner helper types ─────────────────── */

    /** Holds one vehicle type with its accumulated rules JSON. */
    private static class VehicleTypeGroup {
        int typeId;
        String typeName;
        String description;
        int ruleCount;
        StringBuilder rules = new StringBuilder();
    }

    /** Temporary holder for a single rule's fields before JSON serialization. */
    private static class RuleEntry {
        int ruleId;
        java.math.BigDecimal firstHourPrice;
        java.math.BigDecimal nextHourPrice;
        java.math.BigDecimal maxDailyPrice;
    }
}
