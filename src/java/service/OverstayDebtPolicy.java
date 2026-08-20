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

    public static boolean canDeferToVnpay(Integer customerId, BigDecimal overstayAmount) {
        return customerId != null && customerId.intValue() > 0
                && overstayAmount != null && overstayAmount.signum() > 0;
    }

    public static String blacklistReason(BigDecimal amount, Integer bookingId) {
        String value = amount == null ? "0" : amount.stripTrailingZeros().toPlainString();
        return "Unpaid overstay fee of " + value + " VND (booking #"
                + (bookingId == null ? "" : bookingId) + ")";
    }
}
