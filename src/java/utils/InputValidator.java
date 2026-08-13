package utils;

import constants.ParkingConstants;

/**
 * InputValidator — thin utility for basic input sanitation and license-plate
 * validation.
 *
 * Used by controllers (e.g. LoginApiController, BookingAPIController) before
 * touching the DB or processing booking data. The strategy for login input is
 * a blacklist (block known-bad chars) rather than a whitelist — simpler to
 * implement but less strict. The frontend mirrors these same checks in
 * JavaScript so users get instant feedback, but the server-side check here is
 * the authoritative gate.
 */
public class InputValidator {
    private static final String MOTORBIKE_PLATE_PATTERN = ParkingConstants.MOTORBIKE_PLATE_PATTERN;
    private static final String CAR_PLATE_PATTERN = ParkingConstants.CAR_PLATE_PATTERN;
    private static final String TEMP_PLATE_PATTERN = ParkingConstants.TEMP_PLATE_PATTERN;
    private static final String VIETNAMESE_NAME_PATTERN = ParkingConstants.VIETNAMESE_NAME_PATTERN;

    /**
     * Validates a login input string for basic safety. Checks for null, empty,
     * length limits, and blacklisted SQL-relevant characters.
     *
     * @param input     the string to validate
     * @param maxLength the maximum allowed length (e.g. 100 for username)
     * @return true if the input is safe to use, false if it looks sketchy
     */
    public static boolean isValidLoginInput(String input, int maxLength) {
        if (input == null) {
            return false;
        }
        input = input.trim();
        if (input.isEmpty() || input.length() > maxLength) {
            return false;
        }
        // Blacklist block: Blocks dangerous database manipulation symbols 
        // but perfectly allows spaces for "Nguyen Admin" and numbers like "123"
        if (input.contains("'") || input.contains("\"") || input.contains(";") || input.contains("--")) {
            return false;
        }
        return true;
    }

    /**
     * Checks whether a license plate matches either the motorbike or car
     * pattern. Use this when the vehicle type is not yet known.
     *
     * @param plate the license plate string to validate
     * @return true if the plate matches a known pattern
     */
    public static boolean isValidLicensePlate(String plate) {
        if (plate == null || plate.trim().isEmpty()) {
            return false;
        }
        String normalized = plate.trim().toUpperCase();
        return normalized.matches(MOTORBIKE_PLATE_PATTERN) 
                || normalized.matches(CAR_PLATE_PATTERN)
                || normalized.matches(TEMP_PLATE_PATTERN);
    }

    /**
     * Checks whether a license plate matches the pattern corresponding to the
     * given vehicle type.
     *
     * @param plate         the license plate string to validate
     * @param vehicleTypeId 1 for motorbike, any other value for car
     * @return true if the plate matches the expected pattern for the vehicle
     *         type
     */
    public static boolean isValidLicensePlate(String plate, int vehicleTypeId) {
        if (plate == null || plate.trim().isEmpty()) {
            return false;
        }
        String normalized = plate.trim().toUpperCase();
        if (normalized.matches(TEMP_PLATE_PATTERN)) {
            return true;
        }
        return vehicleTypeId == 1
                ? normalized.matches(MOTORBIKE_PLATE_PATTERN)
                : normalized.matches(CAR_PLATE_PATTERN);
    }

    /**
     * Validates a Vietnamese name — allows Unicode letters, spaces, apostrophes,
     * dots, and hyphens.
     *
     * @param name the name string to validate
     * @return true if the name matches the Vietnamese name pattern
     */
    public static boolean isValidVietnameseName(String name) {
        if (name == null) {
            return false;
        }
        return name.trim().matches(VIETNAMESE_NAME_PATTERN);
    }

    /**
     * Validates a Vietnamese phone number — must start with 0 and contain
     * 9–11 digits total. Covers mobile (10 digits) and landline (10-11 digits).
     *
     * @param phone the phone string to validate
     * @return true if the phone matches the expected format
     */
    public static boolean isValidPhone(String phone) {
        if (phone == null) {
            return false;
        }
        return phone.trim().matches("^0\\d{8,10}$");
    }

    /**
     * Validates an email address format. Accepts empty string (email is
     * optional); only checks format when a value is provided.
     *
     * @param email the email string to validate
     * @return true if the email is empty or matches a basic email pattern
     */
    public static boolean isValidEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            return true; // optional field
        }
        return email.trim().matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    }

    /**
     * Normalizes a license plate by trimming, converting to uppercase, and
     * removing all spaces, hyphens, dots, and other separators.
     *
     * @param plate the license plate string to normalize
     * @return the normalized plate containing only alphanumeric characters
     */
    public static String normalizePlate(String plate) {
        if (plate == null) {
            return "";
        }
        return plate.trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
    }
}
