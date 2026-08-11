package test;

import utils.PaymentStatus;

/**
 * Pure unit tests for PaymentStatus state machine and transitions.
 * No database required — runs anywhere.
 */
public class PaymentStatusTest {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        System.out.println("=== PaymentStatusTest ===");

        testFromDb();
        testValidTransitions();
        testInvalidTransitions();
        testAllowsCheckout();
        testParsingEdgeCases();

        System.out.println("\nResults: " + passed + " passed, " + failed + " failed");
        if (failed > 0) {
            System.err.println("FAILURES DETECTED");
            System.exit(1);
        }
        System.out.println("PaymentStatusTest: PASS");
    }

    private static void testFromDb() {
        System.out.println("  fromDb parsing...");
        expect(PaymentStatus.Pending, PaymentStatus.fromDb("Pending"));
        expect(PaymentStatus.Pending, PaymentStatus.fromDb("PENDING"));
        expect(PaymentStatus.Pending, PaymentStatus.fromDb(" pending "));
        expect(PaymentStatus.Collected, PaymentStatus.fromDb("Collected"));
        expect(PaymentStatus.Verified, PaymentStatus.fromDb("Verified"));

        // Backward compatibility: legacy "paid", "completed", "success" → Verified
        expect(PaymentStatus.Verified, PaymentStatus.fromDb("paid"));
        expect(PaymentStatus.Verified, PaymentStatus.fromDb("PAID"));
        expect(PaymentStatus.Verified, PaymentStatus.fromDb("completed"));
        expect(PaymentStatus.Verified, PaymentStatus.fromDb("success"));

        // Unknown values default to Pending
        expect(PaymentStatus.Pending, PaymentStatus.fromDb(null));
        expect(PaymentStatus.Pending, PaymentStatus.fromDb("unknown"));
        expect(PaymentStatus.Pending, PaymentStatus.fromDb(""));
    }

    private static void testValidTransitions() {
        System.out.println("  Valid transitions...");

        // Idempotent (same → same)
        expectTrue(PaymentStatus.isValidTransition(PaymentStatus.Pending, PaymentStatus.Pending));
        expectTrue(PaymentStatus.isValidTransition(PaymentStatus.Collected, PaymentStatus.Collected));
        expectTrue(PaymentStatus.isValidTransition(PaymentStatus.Verified, PaymentStatus.Verified));

        // Pending → Collected
        expectTrue(PaymentStatus.isValidTransition(PaymentStatus.Pending, PaymentStatus.Collected));

        // Pending → Verified (direct verification, e.g. VNPay callback)
        expectTrue(PaymentStatus.isValidTransition(PaymentStatus.Pending, PaymentStatus.Verified));

        // Collected → Verified (normal cash flow)
        expectTrue(PaymentStatus.isValidTransition(PaymentStatus.Collected, PaymentStatus.Verified));
    }

    private static void testInvalidTransitions() {
        System.out.println("  Invalid transitions...");

        // Collected → Pending (cannot go backwards to pending)
        expectFalse(PaymentStatus.isValidTransition(PaymentStatus.Collected, PaymentStatus.Pending));

        // Verified → anything (terminal state; only override can change)
        expectFalse(PaymentStatus.isValidTransition(PaymentStatus.Verified, PaymentStatus.Pending));
        expectFalse(PaymentStatus.isValidTransition(PaymentStatus.Verified, PaymentStatus.Collected));

        // Null safety
        expectFalse(PaymentStatus.isValidTransition(null, PaymentStatus.Pending));
        expectFalse(PaymentStatus.isValidTransition(PaymentStatus.Pending, null));
        expectFalse(PaymentStatus.isValidTransition(null, null));
    }

    private static void testAllowsCheckout() {
        System.out.println("  allowsCheckout...");
        expectFalse(PaymentStatus.Pending.allowsCheckout());
        expectFalse(PaymentStatus.Collected.allowsCheckout());
        expectTrue(PaymentStatus.Verified.allowsCheckout());
    }

    private static void testParsingEdgeCases() {
        System.out.println("  Edge cases...");
        // White space
        expect(PaymentStatus.Verified, PaymentStatus.fromDb(" Verified "));
        expect(PaymentStatus.Pending, PaymentStatus.fromDb(" Pending "));

        // getDbValue round-trip
        expect("Pending", PaymentStatus.Pending.getDbValue());
        expect("Collected", PaymentStatus.Collected.getDbValue());
        expect("Verified", PaymentStatus.Verified.getDbValue());
    }

    // ── Helpers ─────────────────────────────────────

    private static void expect(Object expected, Object actual) {
        if (expected == null ? actual == null : expected.equals(actual)) {
            passed++;
        } else {
            failed++;
            System.err.println("    FAIL: expected " + expected + " but got " + actual);
        }
    }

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
