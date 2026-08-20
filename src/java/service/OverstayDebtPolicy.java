package service;

import java.math.BigDecimal;
import java.util.Locale;

/** Pure business rules shared by overstay checkout, payment, and scheduling. */
public final class OverstayDebtPolicy {

    private OverstayDebtPolicy() { }

    public static boolean isPayableStatus(String status) {
        if (status == null) return false;
        String normalized = status.trim().toUpperCase(Locale.ROOT);
        return "PENDING".equals(normalized) || "BLACKLISTED".equals(normalized);
    }

    public static boolean canCreateCashDebt(BigDecimal outstandingAmount) {
        return outstandingAmount != null && outstandingAmount.signum() > 0;
    }

    public static String blacklistReason(BigDecimal amount, Integer bookingId) {
        String value = amount == null ? "0" : amount.stripTrailingZeros().toPlainString();
        return "Unpaid parking balance of " + value + " VND (booking #"
                + (bookingId == null ? "" : bookingId) + ")";
    }
}
