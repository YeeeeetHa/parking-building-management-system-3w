package utils;

/**
 * Stable finance categories shared by payment writes and analytics reads.
 * These values are persisted verbatim in {@code Payment.revenue_source}.
 */
public enum RevenueSource {
    STANDARD_BOOKING;

    /** Maps the booking-origin contract to the finance contract. */
    public static RevenueSource fromBookingSource(String bookingSource) {
        return STANDARD_BOOKING;
    }
}
