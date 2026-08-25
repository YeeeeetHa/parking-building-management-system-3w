package utils;

import java.time.LocalDateTime;

/**
 * ParkingExceptionPolicy — pure business rules for parking edge cases such as
 * early / late arrival, license-plate matching, vehicle-type compatibility, and
 * orphan refund detection.
 *
 * Kept DB-free so every method is easy to unit-test without mocking a database.
 */
public final class ParkingExceptionPolicy {
    private ParkingExceptionPolicy() {}

    public enum ArrivalDecision { ALLOWED, TOO_EARLY, NO_SHOW }

    public enum CancellationDecision { FULL_REFUND, FEE_RETAINED, NOT_CANCELLABLE }

    /**
     * Evaluates a customer cancellation without touching the database.
     * Active pre-arrival bookings receive a full refund when the configured
     * notice window is met; late cancellations release the slot but retain an
     * already collected fee. Vehicles inside the car park and terminal booking
     * states must use checkout or a manager exception instead.
     */
    public static CancellationDecision evaluateCancellation(String status, LocalDateTime now,
            LocalDateTime target, int freeCancellationMinutes) {
        String normalized = status == null ? "" : status.trim().toLowerCase().replace('_', '-');
        if (!("active".equals(normalized) || "confirmed".equals(normalized)
                || "pending-approval".equals(normalized) || "needs-review".equals(normalized))) {
            return CancellationDecision.NOT_CANCELLABLE;
        }
        if (now == null || target == null) return CancellationDecision.NOT_CANCELLABLE;
        LocalDateTime deadline = target.minusMinutes(Math.max(0, freeCancellationMinutes));
        return now.isAfter(deadline)
                ? CancellationDecision.FEE_RETAINED
                : CancellationDecision.FULL_REFUND;
    }

    /** Half-open interval overlap: [start, end). Back-to-back bookings are allowed. */
    public static boolean windowsOverlap(LocalDateTime firstStart, LocalDateTime firstEnd,
            LocalDateTime secondStart, LocalDateTime secondEnd) {
        if (firstStart == null || firstEnd == null || secondStart == null || secondEnd == null) return false;
        if (!firstEnd.isAfter(firstStart) || !secondEnd.isAfter(secondStart)) return false;
        return firstStart.isBefore(secondEnd) && firstEnd.isAfter(secondStart);
    }

    public static boolean duplicateVehicleWindow(String firstPlate, LocalDateTime firstStart,
            LocalDateTime firstEnd, String secondPlate, LocalDateTime secondStart, LocalDateTime secondEnd) {
        return plateMatches(firstPlate, secondPlate)
                && windowsOverlap(firstStart, firstEnd, secondStart, secondEnd);
    }

    /**
     * Checks whether a payment status allows checkout to proceed.
     * Delegates to {@link PaymentStatus#allowsCheckout()} for the
     * authoritative state-machine check.
     *
     * @param status the raw payment status string from the database
     * @return true if checkout is permitted
     */
    public static boolean isCheckoutPaymentSettled(String status) {
        if (status == null) return false;
        PaymentStatus ps = PaymentStatus.fromDb(status);
        return ps.allowsCheckout();
    }

    /**
     * Checks whether a payment method is one of the VNPay variants.
     *
     * @param paymentMethod the raw payment method string
     * @return true when the method is VNPay or VNPay_Sandbox
     */
    public static boolean isVnpayMethod(String paymentMethod) {
        return "VNPay".equalsIgnoreCase(paymentMethod) || "VNPay_Sandbox".equalsIgnoreCase(paymentMethod);
    }

    /**
     * Evaluates whether a vehicle's actual arrival time is within the
     * acceptable window around the booked target time.
     *
     * @param now           the actual arrival time
     * @param target        the booked target arrival time
     * @param graceMinutes  the number of minutes before/after target that are
     *                      still considered on time
     * @return {@link ArrivalDecision#ALLOWED} if within the window,
     *         {@link ArrivalDecision#TOO_EARLY} if before the window, or
     *         {@link ArrivalDecision#NO_SHOW} if after the window
     */
    public static ArrivalDecision evaluateArrival(LocalDateTime now, LocalDateTime target, int graceMinutes) {
        return evaluateArrival(now, target, graceMinutes, graceMinutes);
    }

    public static ArrivalDecision evaluateArrival(LocalDateTime now, LocalDateTime target,
            int earlyMinutes, int lateMinutes) {
        if (now == null || target == null) return ArrivalDecision.NO_SHOW;
        int early = Math.max(0, earlyMinutes);
        int late = Math.max(0, lateMinutes);
        if (now.isBefore(target.minusMinutes(early))) return ArrivalDecision.TOO_EARLY;
        if (now.isAfter(target.plusMinutes(late))) return ArrivalDecision.NO_SHOW;
        return ArrivalDecision.ALLOWED;
    }

    /**
     * Normalises a license plate string by uppercasing and removing all
     * non-alphanumeric characters.
     *
     * @param plate the raw license plate
     * @return the normalised plate, or empty string if null
     */
    public static String normalizePlate(String plate) {
        return plate == null ? "" : plate.toUpperCase().replaceAll("[^A-Z0-9]", "");
    }

    /**
     * Compares two license plates after normalisation.
     *
     * @param expected the expected plate
     * @param observed the observed plate (e.g. scanned from QR or camera)
     * @return true if both plates are non-empty and match after normalisation
     */
    public static boolean plateMatches(String expected, String observed) {
        return !normalizePlate(expected).isEmpty() && normalizePlate(expected).equals(normalizePlate(observed));
    }

    /**
     * Compares two slot codes case-insensitively.
     *
     * @param expected the expected / booked slot code
     * @param observed the observed slot code
     * @return true if both are non-null and equal (ignoring case)
     */
    public static boolean slotMatches(String expected, String observed) {
        return expected != null && observed != null && expected.trim().equalsIgnoreCase(observed.trim());
    }

    /**
     * Normalises a vehicle-type string: trims, lowercases, and maps "car" to
     * "sedan" and "van"/"large" to "truck".
     *
     * @param type the raw vehicle type
     * @return the normalised type, or empty string if null
     */
    public static String normalizeVehicleType(String type) {
        if (type == null) return "";
        String value = type.trim().toLowerCase();
        if ("car".equals(value)) return "sedan";
        if ("van".equals(value) || "large".equals(value)) return "truck";
        return value;
    }

    /**
     * Checks whether two vehicle-type strings are compatible after
     * normalisation. Treats "suv" and "truck" as compatible with each other.
     *
     * @param expected the expected vehicle type
     * @param observed the observed vehicle type
     * @return true if the types are compatible
     */
    public static boolean vehicleTypeMatches(String expected, String observed) {
        String left = normalizeVehicleType(expected);
        String right = normalizeVehicleType(observed);
        if (left.isEmpty() || right.isEmpty()) return false;
        if (left.equals(right)) return true;
        return ("truck".equals(left) && "suv".equals(right))
                || ("suv".equals(left) && "truck".equals(right));
    }

    /**
     * Checks whether a slot type is compatible with a vehicle type.
     * Delegates to {@link #vehicleTypeMatches}.
     *
     * @param slotType    the slot's designated type
     * @param vehicleType the vehicle's type
     * @return true if the vehicle fits the slot
     */
    public static boolean slotFitsVehicle(String slotType, String vehicleType) {
        return vehicleTypeMatches(slotType, vehicleType);
    }

    /**
     * Detects whether a refund exception record is orphaned — i.e. has no
     * associated payment or has a non-positive captured amount.
     *
     * @param paymentId      the payment ID, may be null
     * @param capturedAmount the captured amount, may be null
     * @return true if the refund is orphaned
     */
    public static boolean isOrphanRefund(Integer paymentId, java.math.BigDecimal capturedAmount) {
        return paymentId == null || capturedAmount == null || capturedAmount.signum() <= 0;
    }

    /**
     * Checks whether the received cash amount is sufficient to cover the
     * required amount.
     *
     * @param required the amount that must be paid
     * @param received the amount the customer handed over
     * @return true if received >= required and both are non-null
     */
    public static boolean hasSufficientCash(java.math.BigDecimal required, java.math.BigDecimal received) {
        return required != null && received != null && received.signum() >= 0 && received.compareTo(required) >= 0;
    }
}
