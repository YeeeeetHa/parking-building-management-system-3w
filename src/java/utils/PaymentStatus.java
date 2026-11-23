package utils;

/**
 * PaymentStatus — strict state machine for cash payment verification.
 *
 * <p>Allowed transitions:</p>
 * <pre>
 *   Pending  →  Collected   (staff collects cash)
 *   Collected → Verified    (staff confirms payment settled)
 * </pre>
 *
 * <p>Any transition not listed above is invalid and must be rejected.</p>
 *
 * <p>VNPay (online) payments bypass this state machine entirely —
 * they are set directly to {@code Verified} when the payment gateway
 * confirms success.</p>
 */
public enum PaymentStatus {

    /** Payment record created but cash not yet collected. */
    Pending("PENDING"),

    /** Cash has been collected by a staff member but not yet verified. */
    Collected("COLLECTED"),

    /** Payment has been verified/confirmed as settled. Only in this state can checkout proceed. */
    Verified("VERIFIED");

    private final String dbValue;

    PaymentStatus(String dbValue) {
        this.dbValue = dbValue;
    }

    /** Returns the value stored in the database. */
    public String getDbValue() {
        return dbValue;
    }

    /**
     * Parses a database string value (case-insensitive) into a PaymentStatus.
     *
     * @param value the raw status string from the database
     * @return the matching PaymentStatus, or {@code Pending} if unrecognized
     */
    public static PaymentStatus fromDb(String value) {
        if (value == null) return Pending;
        String trimmed = value.trim();
        for (PaymentStatus ps : values()) {
            if (ps.dbValue.equalsIgnoreCase(trimmed)) return ps;
        }
        // For VNPay: treat "paid", "completed", "success" as Verified
        if ("paid".equalsIgnoreCase(trimmed)
                || "completed".equalsIgnoreCase(trimmed)
                || "success".equalsIgnoreCase(trimmed)) {
            return Verified;
        }
        return Pending;
    }

    /**
     * Checks whether transitioning from {@code current} to {@code target}
     * is a valid state change.
     *
     * @param current the current payment status
     * @param target  the desired payment status
     * @return true if the transition is allowed
     */
    public static boolean isValidTransition(PaymentStatus current, PaymentStatus target) {
        if (current == null || target == null) return false;
        if (current == target) return true; // idempotent

        switch (current) {
            case Pending:
                return target == Collected || target == Verified;
            case Collected:
                return target == Verified;
            case Verified:
                return false; // terminal state — only override can change
            default:
                return false;
        }
    }

    /**
     * Checks whether this status allows checkout to proceed.
     * Only {@code Verified} (or equivalent settled states) permit checkout.
     */
    public boolean allowsCheckout() {
        return this == Verified;
    }
}
