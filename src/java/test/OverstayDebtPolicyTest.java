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

        expect(true, OverstayDebtPolicy.canCreateCashDebt(new BigDecimal("50000")));
        expect(false, OverstayDebtPolicy.canCreateCashDebt(BigDecimal.ZERO));
        expect(false, OverstayDebtPolicy.canCreateCashDebt(null));

        expect("Unpaid parking balance of 50000 VND (booking #42)",
                OverstayDebtPolicy.blacklistReason(new BigDecimal("50000.00"), Integer.valueOf(42)));
        System.out.println("OverstayDebtPolicyTest: PASS");
    }

    private static void expect(Object expected, Object actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError("Expected " + expected + " but was " + actual);
        }
    }
}
