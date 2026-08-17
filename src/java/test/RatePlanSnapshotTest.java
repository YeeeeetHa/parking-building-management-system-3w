package test;

import java.math.BigDecimal;
import java.util.Date;
import dao.PricingrulesJpaController;
import utils.FeeCalculator;

/** Database-free regression tests for tariff rounding and immutable snapshots. */
public class RatePlanSnapshotTest {

    private static int passed;
    private static int failed;

    public static void main(String[] args) {
        keepsOldTicketPriceAfterRevision();
        roundsPartialBillingUnitsUp();
        storesCompleteBreakdown();
        doesNotDoubleApplyRateMetadata();
        System.out.println("RatePlanSnapshotTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static void keepsOldTicketPriceAfterRevision() {
        FeeCalculator.Snapshot oldSnapshot = snapshot(7, 1, "4000", "3000", "20000", 60);
        FeeCalculator.Result beforeRevision = calculate(oldSnapshot, 121);

        // A new revision is a different immutable snapshot; the old ticket keeps revision 1.
        FeeCalculator.Snapshot newSnapshot = snapshot(8, 2, "9000", "7000", "50000", 60);
        FeeCalculator.Result oldTicketAfterRevision = calculate(oldSnapshot, 121);
        FeeCalculator.Result newTicket = calculate(newSnapshot, 121);

        expectMoney("10000", beforeRevision.finalAmount);
        expectMoney("10000", oldTicketAfterRevision.finalAmount);
        expectMoney("23000", newTicket.finalAmount);
    }

    private static void roundsPartialBillingUnitsUp() {
        FeeCalculator.Snapshot rule = snapshot(1, 1, "5000", "2000", "30000", 30);
        FeeCalculator.Result result = calculate(rule, 61);
        expect(2, result.billedHours);
        expect(90L, result.roundedMinutes);
        expectMoney("7000", result.finalAmount);
    }

    private static void storesCompleteBreakdown() {
        FeeCalculator.Snapshot rule = snapshot(1, 1, "5000", "2000", "30000", 60);
        FeeCalculator.Result result = FeeCalculator.calculate(rule, 125,
                money("1000"), money("3000"), money("500"), BigDecimal.ZERO);
        expectMoney("5000", result.baseFee);
        expectMoney("4000", result.extraHoursFee);
        expectMoney("1000", result.peakSurcharge);
        expectMoney("3000", result.overdueFee);
        expectMoney("500", result.discount);
        expectMoney("12500", result.finalAmount);
    }

    private static void doesNotDoubleApplyRateMetadata() {
        FeeCalculator.Snapshot offPeakSnapshot = snapshot(9, 3, "3000", "2000", "15000", 60);
        Date entry = new Date(1_000_000L);
        Date exit = new Date(entry.getTime() + 61L * 60_000L);
        PricingrulesJpaController.FeeBreakdown result = new PricingrulesJpaController(null)
                .calculateFeeFromSnapshotWithRateMetadata(offPeakSnapshot, entry, exit,
                        BigDecimal.ZERO, money("2000"), BigDecimal.ZERO);

        expectMoney("5000", result.finalAmount);
        expectMoney("2000", result.discount);
        expectMoney("4000", result.extraHoursFee);
    }

    private static FeeCalculator.Snapshot snapshot(int id, int revision, String first,
            String next, String cap, int rounding) {
        return new FeeCalculator.Snapshot(id, revision, money(first), money(next), money(cap), rounding);
    }

    private static FeeCalculator.Result calculate(FeeCalculator.Snapshot snapshot, long minutes) {
        return FeeCalculator.calculate(snapshot, minutes, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO);
    }

    private static BigDecimal money(String value) { return new BigDecimal(value); }

    private static void expectMoney(String expected, BigDecimal actual) {
        if (money(expected).compareTo(actual) == 0) passed++;
        else { failed++; System.err.println("Expected " + expected + " but got " + actual); }
    }

    private static void expect(long expected, long actual) {
        if (expected == actual) passed++;
        else { failed++; System.err.println("Expected " + expected + " but got " + actual); }
    }
}
