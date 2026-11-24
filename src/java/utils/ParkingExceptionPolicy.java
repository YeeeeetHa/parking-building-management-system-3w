package utils;

import java.time.LocalDateTime;

/**
 * ParkingExceptionPolicy — pure business rules for parking edge cases such as
 * early / late arrival, license-plate matching, and vehicle-type compatibility.
 *
 * Kept DB-free so every method is easy to unit-test without mocking a database.
 */
public final class ParkingExceptionPolicy {
    private ParkingExceptionPolicy() {}

    public enum ArrivalDecision { ALLOWED, TOO_EARLY, NO_SHOW }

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
        return InputValidator.normalizePlate(plate);
    }

    /**
     * Compares two license plates after normalisation.
     *
     * @param expected the expected plate
     * @param observed the observed plate (e.g. scanned from QR or camera)
     * @return true if both plates are non-empty and match after normalisation
     */
    public static boolean plateMatches(String expected, String observed) {
        String normalized = normalizePlate(expected);
        return !normalized.isEmpty() && normalized.equals(normalizePlate(observed));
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
}
