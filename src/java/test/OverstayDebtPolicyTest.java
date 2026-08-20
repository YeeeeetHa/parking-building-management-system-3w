package test;

import java.math.BigDecimal;
import service.OverstayDebtPolicy;

/** Fast, database-free checks for the overstay debt business rules. */
public class OverstayDebtPolicyTest {

    public static void main(String[] args) {
        expect(true, OverstayDebtPolicy.isPayableStatus("PENDING"));
        expect(true, OverstayDebtPolicy.isPayableStatus(" blacklisted "));
        expect(false, OverstayDebtPolicy.isPayableStatus("PAID"));
        expect(false, OverstayDebtPolicy.isPayableStatus("CANCELLED"));
        expect(false, OverstayDebtPolicy.isPayableStatus(null));

        expect(true, OverstayDebtPolicy.canDeferToVnpay(
                Integer.valueOf(12), new BigDecimal("50000")));
        expect(false, OverstayDebtPolicy.canDeferToVnpay(
                null, new BigDecimal("50000")));
        expect(false, OverstayDebtPolicy.canDeferToVnpay(
                Integer.valueOf(12), BigDecimal.ZERO));

        expect("Unpaid overstay fee of 50000 VND (booking #42)",
                OverstayDebtPolicy.blacklistReason(new BigDecimal("50000.00"), Integer.valueOf(42)));
        System.out.println("OverstayDebtPolicyTest: PASS");
    }

    private static void expect(Object expected, Object actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError("Expected " + expected + " but was " + actual);
        }
    }
}
