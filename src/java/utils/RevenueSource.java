package utils;

/**
 * Stable finance categories shared by payment writes and analytics reads.
 * These values are persisted verbatim in {@code Payment.revenue_source}.
 */
public enum RevenueSource {
    WALK_IN,
    STANDARD_BOOKING,
    MONTHLY_PASS,
    OVERDUE_FEE,
    REFUND,
    ADJUSTMENT;

    /** Maps the booking-origin contract to the finance contract. */
    public static RevenueSource fromBookingSource(String bookingSource) {
        return bookingSource != null && "WALK_IN".equalsIgnoreCase(bookingSource.trim())
                ? WALK_IN : STANDARD_BOOKING;
    }

    /** Parses persisted values without throwing on legacy/null rows. */
    public static RevenueSource fromDb(String value) {
        if (value == null || value.trim().isEmpty()) {
            return STANDARD_BOOKING;
        }
        try {
            return valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException exception) {
            return STANDARD_BOOKING;
        }
    }
}
