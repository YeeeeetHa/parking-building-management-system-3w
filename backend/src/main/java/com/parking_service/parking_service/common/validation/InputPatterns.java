package com.parking_service.parking_service.common.validation;

/**
 * Validation patterns and normalization helpers matching legacy {@code ParkingConstants} and {@code InputValidator}.
 */
public final class InputPatterns {

    private InputPatterns() {
    }

    public static final String EMAIL_REGEX = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$";
    public static final String MOTORBIKE_PLATE_REGEX = "^[0-9]{2}-?[A-Za-z][A-Za-z0-9][ -]?(?:[0-9]{4,5}|[0-9]{3}\\.[0-9]{2})$";
    public static final String CAR_PLATE_REGEX = "^[0-9]{2}-?[A-Z]{1,2}[ -]?(?:[0-9]{4,5}|[0-9]{3}\\.[0-9]{2})$";
    public static final String TEMP_PLATE_REGEX = "^(?:T[0-9]{2}|TEMP|T)[- ]?(?:[A-Za-z0-9.-]{4,12})$";
    public static final String VIETNAMESE_NAME_REGEX = "^[\\p{L}]+(?:[\\s'.-]+[\\p{L}]+)*$";

    public static boolean isValidLoginInput(String input, int maxLength) {
        if (input == null) {
            return false;
        }
        String trimmed = input.trim();
        if (trimmed.isEmpty() || trimmed.length() > maxLength) {
            return false;
        }
        return !trimmed.contains("'")
                && !trimmed.contains("\"")
                && !trimmed.contains(";")
                && !trimmed.contains("--");
    }

    public static boolean isValidLicensePlate(String plate) {
        if (plate == null || plate.trim().isEmpty()) {
            return false;
        }
        String normalized = plate.trim().toUpperCase();
        return normalized.matches(MOTORBIKE_PLATE_REGEX)
                || normalized.matches(CAR_PLATE_REGEX)
                || normalized.matches(TEMP_PLATE_REGEX);
    }

    public static boolean isValidVietnameseName(String name) {
        return name != null && name.trim().matches(VIETNAMESE_NAME_REGEX);
    }

    public static boolean isValidEmail(String email) {
        return email != null && !email.trim().isEmpty() && email.trim().matches(EMAIL_REGEX);
    }

    public static String normalizePlateKey(String plate) {
        if (plate == null) {
            return "";
        }
        return plate.trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
    }
}
