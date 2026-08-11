package test;

import utils.ParkingExceptionPolicy;
import utils.PaymentStatus;

/**
 * Tests that ParkingExceptionPolicy correctly enforces payment verification
 * using the PaymentStatus state machine via isCheckoutPaymentSettled.
 */
public class PaymentCheckoutGuardTest {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        System.out.println("=== PaymentCheckoutGuardTest ===");

        testVerifiedAllowsCheckout();
        testCollectedBlocksCheckout();
        testPendingBlocksCheckout();
        testNullBlocksCheckout();
        testLegacyStatusesRecognized();

        System.out.println("\nResults: " + passed + " passed, " + failed + " failed");
        if (failed > 0) {
            System.err.println("FAILURES DETECTED");
            System.exit(1);
        }
        System.out.println("PaymentCheckoutGuardTest: PASS");
    }

    private static void testVerifiedAllowsCheckout() {
        System.out.println("  Verified allows checkout...");
        expectTrue(ParkingExceptionPolicy.isCheckoutPaymentSettled("Verified"));
        expectTrue(ParkingExceptionPolicy.isCheckoutPaymentSettled("VERIFIED"));
        expectTrue(ParkingExceptionPolicy.isCheckoutPaymentSettled(" verified "));
    }

    private static void testCollectedBlocksCheckout() {
        System.out.println("  Collected blocks checkout...");
        expectFalse(ParkingExceptionPolicy.isCheckoutPaymentSettled("Collected"));
        expectFalse(ParkingExceptionPolicy.isCheckoutPaymentSettled("COLLECTED"));
    }

    private static void testPendingBlocksCheckout() {
        System.out.println("  Pending blocks checkout...");
        expectFalse(ParkingExceptionPolicy.isCheckoutPaymentSettled("Pending"));
        expectFalse(ParkingExceptionPolicy.isCheckoutPaymentSettled("PENDING"));
        expectFalse(ParkingExceptionPolicy.isCheckoutPaymentSettled("pending"));
    }

    private static void testNullBlocksCheckout() {
        System.out.println("  Null/empty blocks checkout...");
        expectFalse(ParkingExceptionPolicy.isCheckoutPaymentSettled(null));
        expectFalse(ParkingExceptionPolicy.isCheckoutPaymentSettled(""));
        expectFalse(ParkingExceptionPolicy.isCheckoutPaymentSettled("unknown"));
    }

    private static void testLegacyStatusesRecognized() {
        System.out.println("  Legacy statuses mapped correctly...");
        // Legacy "paid", "completed", "success" should map to Verified and allow checkout
        expectTrue(ParkingExceptionPolicy.isCheckoutPaymentSettled("paid"));
        expectTrue(ParkingExceptionPolicy.isCheckoutPaymentSettled("PAID"));
        expectTrue(ParkingExceptionPolicy.isCheckoutPaymentSettled("completed"));
        expectTrue(ParkingExceptionPolicy.isCheckoutPaymentSettled("success"));
    }

    // ── Helpers ─────────────────────────────────────

    private static void expectTrue(boolean condition) {
        if (condition) {
            passed++;
        } else {
            failed++;
            System.err.println("    FAIL: expected true but got false");
        }
    }

    private static void expectFalse(boolean condition) {
        if (!condition) {
            passed++;
        } else {
            failed++;
            System.err.println("    FAIL: expected false but got true");
        }
    }
}
