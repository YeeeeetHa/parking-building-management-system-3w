package test;

import dao.PricingrulesJpaController;
import dao.PricingrulesJpaController.FeeBreakdown;
import dao.SystemConfigJpaController;
import dto.Pricingrules;
import utils.JpaFactory;
import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

/**
 * Post-migration test for PricingrulesJpaController (JPA via EclipseLink).
 * Validates listForAdmin(), calculateFee() after migrating from PricingRuleDAO.
 *
 * <p>Prerequisites: MainParkingDB must be running on localhost:1433
 * with seeded Pricing_rules and Vehicle_type tables.</p>
 */
public class PricingRuleDaoTest {

    public static void main(String[] args) throws Exception {
        System.out.println("=== PricingrulesJpaController Post-Migration Test ===\n");

        PricingrulesJpaController dao = JpaFactory.getPricingrulesController();
        SystemConfigJpaController configDao = JpaFactory.getSystemConfigController();

        // ── Test 1: listForAdmin() ────────────────────────────────────────
        System.out.println("Test 1: listForAdmin()");
        System.out.println("  Input:  (none)");
        List<Pricingrules> rules = dao.listForAdmin();
        System.out.println("  Return: " + rules.size() + " pricing rules");

        if (rules.isEmpty()) {
            System.out.println("  FAIL — no pricing rules found (database may not be seeded)");
            System.exit(1);
        }

        for (Pricingrules r : rules) {
            System.out.println("    ruleId=" + r.getRuleId() 
                    + ", vehicleTypeId=" + (r.getVehicleTypeId() != null ? r.getVehicleTypeId().getVehicleTypeId() : "null")
                    + " (" + (r.getVehicleTypeId() != null ? r.getVehicleTypeId().getTypeName() : "null") + ")"
                    + ", dayType=" + r.getDayType()
                    + ", firstHour=" + r.getFirstHourPrice()
                    + ", nextHour=" + r.getNextHourPrice()
                    + ", maxDaily=" + r.getMaxDailyPrice()
                    + ", active=" + r.getIsActive());
        }

        // Validate structure
        Pricingrules first = rules.get(0);
        if (first.getRuleId() <= 0) {
            System.out.println("  FAIL — invalid rule_id");
            System.exit(1);
        }
        System.out.println("  PASS\n");

        // ── Test 2: calculateFee() — basic 2-hour stay ────────────────────
        System.out.println("Test 2: calculateFee() — 2-hour stay");
        int testVehicleTypeId = first.getVehicleTypeId() != null 
                ? first.getVehicleTypeId().getVehicleTypeId() : 1;
        long now = System.currentTimeMillis();
        Date entry = new Date(now - 2 * 3600 * 1000L); // 2 hours ago
        Date exit = new Date(now);
        Date target = new Date(now - 1 * 3600 * 1000L); // 1 hour ago (target)
        System.out.println("  Input:  vehicleTypeId=" + testVehicleTypeId
                + ", entry=" + entry + ", exit=" + exit + ", target=" + target);
        FeeBreakdown fee = dao.calculateFee(testVehicleTypeId, entry, exit, target, configDao);
        System.out.println("  Return: baseAmount=" + fee.baseAmount
                + ", dailyAmount=" + fee.dailyAmount
                + ", overdueFee=" + fee.overdueFee
                + ", finalAmount=" + fee.finalAmount
                + ", billedHours=" + fee.billedHours
                + ", billedDays=" + fee.billedDays
                + ", billedNights=" + fee.billedNights
                + ", ruleDayType=" + fee.ruleDayType
                + ", minimumFee=" + fee.minimumFee);

        if (fee.finalAmount == null || fee.finalAmount.compareTo(BigDecimal.ZERO) < 0) {
            System.out.println("  FAIL — invalid finalAmount");
            System.exit(1);
        }
        if (fee.billedHours < 1) {
            System.out.println("  FAIL — billed hours should be at least 1");
            System.exit(1);
        }
        System.out.println("  PASS\n");

        // ── Test 3: calculateFee() — null target (no overdue) ─────────────
        System.out.println("Test 3: calculateFee() — null target time (no overdue)");
        System.out.println("  Input:  vehicleTypeId=" + testVehicleTypeId
                + ", entry=" + entry + ", exit=" + exit + ", target=null");
        FeeBreakdown feeNoTarget = dao.calculateFee(testVehicleTypeId, entry, exit, null, configDao);
        System.out.println("  Return: finalAmount=" + feeNoTarget.finalAmount
                + ", overdueFee=" + feeNoTarget.overdueFee);
        if (feeNoTarget.overdueFee == null || feeNoTarget.overdueFee.compareTo(BigDecimal.ZERO) != 0) {
            System.out.println("  FAIL — overdueFee should be zero when target is null");
            System.exit(1);
        }
        System.out.println("  PASS\n");

        System.out.println("=== PricingrulesJpaController Post-Migration Test: ALL PASSED ===");
    }
}
