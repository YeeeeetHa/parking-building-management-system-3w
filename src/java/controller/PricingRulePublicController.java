package controller;

import dao.PricingrulesJpaController;
import dto.Pricingrules;
import dto.Vehicletype;
import utils.JpaFactory;
import utils.JsonResponse;

import java.io.IOException;
import java.util.Collections;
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
 * - GET /api/v1/public/pricing-rules
 */
@WebServlet(name = "PricingRulePublicController", urlPatterns = {"/api/v1/public/pricing-rules"})
public class PricingRulePublicController extends HttpServlet {

    /* ── Dependencies ───────────────────────── */

    private final PricingrulesJpaController pricingRuleDao = JpaFactory.get(PricingrulesJpaController.class);

    /* ── HTTP Method Handlers ───────────────── */

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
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

            List<Object> groups = JsonResponse.mapList(latestRules.values(), rule -> {
                Vehicletype vt = rule.getVehicleTypeId();
                Map<String, Object> entry = JsonResponse.obj(
                        "ruleId", rule.getRuleId(), "firstHourPrice", rule.getFirstHourPrice(),
                        "nextHourPrice", rule.getNextHourPrice(), "maxDailyPrice", rule.getMaxDailyPrice());
                return JsonResponse.obj(
                        "typeId", vt.getVehicleTypeId(), "typeName", JsonResponse.str(vt.getTypeName()),
                        "description", JsonResponse.str(vt.getDescription()), "ruleCount", 1,
                        "rules", Collections.singletonList(entry));
            });

            JsonResponse.send(response, groups);
        } catch (Exception e) {
            // Logs server-side exceptions during retrieval process.
            log("Unable to load pricing rules for public page", e);

            // Signals an internal server error to the client.
            JsonResponse.send(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    JsonResponse.obj("error", "Unable to load pricing data."));
        }
    }
}
