package utils;

import dto.OverstayDebt;

/**
 * Demo bank-transfer instructions used by the staff debt-reminder workflow.
 * These values are intentionally marked as mock data until real settlement
 * account details are configured for production.
 */
public final class DebtPaymentInstructions {
    public static final String BANK_NAME = "NCB";
    public static final String ACCOUNT_NAME = "SMARTPARKING";
    public static final String ACCOUNT_NUMBER = "0123456789";

    private DebtPaymentInstructions() { }

    public static boolean isEligible(OverstayDebt debt) {
        if (debt == null || debt.getOverstayDebtId() == null) {
            return false;
        }
        String email = debt.getCustomerEmail();
        String status = debt.getStatus();
        return email != null && email.trim().matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
                && ("PENDING".equalsIgnoreCase(status) || "BLACKLISTED".equalsIgnoreCase(status));
    }

    public static String reference(OverstayDebt debt) {
        return debt == null || debt.getOverstayDebtId() == null
                ? "SP-DEBT" : "SP-DEBT-" + debt.getOverstayDebtId();
    }

    public static String reason(OverstayDebt debt) {
        if (debt == null) return "Outstanding parking debt.";
        StringBuilder reason = new StringBuilder("Unpaid parking overstay charge for Booking #")
                .append(debt.getBookingId());
        if (debt.getTicketId() != null) {
            reason.append(" and Ticket #").append(debt.getTicketId());
        }
        return reason.append('.').toString();
    }

    public static String qrPayload(OverstayDebt debt) {
        String amount = debt == null || debt.getAmount() == null
                ? "0" : debt.getAmount().toPlainString();
        return "BANK=" + BANK_NAME
                + "|ACC=" + ACCOUNT_NUMBER
                + "|NAME=" + ACCOUNT_NAME
                + "|AMT=" + amount
                + "|REF=" + reference(debt);
    }
}
