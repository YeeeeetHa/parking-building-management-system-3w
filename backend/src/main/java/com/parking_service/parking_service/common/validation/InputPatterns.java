package com.parking_service.parking_service.common.validation;

/**
 * Validation patterns and normalization helpers for SmartParking.
 */
public final class InputPatterns {

    private InputPatterns() {
    }

    public static final String EMAIL_REGEX = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$";
    public static final String MOTORBIKE_PLATE_REGEX = "^[0-9]{2}-?[A-Za-z][A-Za-z0-9][ -]?(?:[0-9]{4,5}|[0-9]{3}\\.[0-9]{2})$";
    public static final String CAR_PLATE_REGEX = "^[0-9]{2}-?[A-Z]{1,2}[ -]?(?:[0-9]{4,5}|[0-9]{3}\\.[0-9]{2})$";
    public static final String TEMP_PLATE_REGEX = "^(?:T[0-9]{2}|TEMP|T)[- ]?(?:[A-Za-z0-9.-]{4,12})$";

    /**
     * Explicit English + Vietnamese letter pattern (ASCII A-Za-z plus full Vietnamese diacritics).
     * Rejects digits, emojis, and non-English/non-Vietnamese scripts.
     */
    private static final String EN_VI_LETTER =
            "A-Za-z"
            + "\u00C0-\u00C3\u00C8-\u00CA\u00CC-\u00CD\u00D2-\u00D5\u00D9-\u00DA\u00DD"
            + "\u00E0-\u00E3\u00E8-\u00EA\u00EC-\u00ED\u00F2-\u00F5\u00F9-\u00FA\u00FD"
            + "\u0102\u0103\u0110\u0111\u0128\u0129\u0168\u0169\u01A0\u01A1\u01AF\u01B0"
            + "\u1EA0-\u1EF9";

    public static final String ENGLISH_VIETNAMESE_NAME_REGEX =
            "^[" + EN_VI_LETTER + "]+(?:(?:\\s|['.\\-]+)[" + EN_VI_LETTER + "]+)*$";

    public static final String PHONE_REGEX = "^(?:(?:0|\\+84)[0-9]{8,14}|\\+?[0-9]{8,15})$";
    public static final String IDENTITY_CARD_REGEX = "^[A-Za-z0-9]{9,30}$";
    public static final String OTP_6_DIGITS_REGEX = "^[0-9]{6}$";
    public static final String HEX_32_REGEX = "^[a-fA-F0-9]{32}$";
    public static final String PLOT_NAME_REGEX =
            "^[" + EN_VI_LETTER + "0-9\\s'.,/\\-&()]{3,150}$";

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

    public static boolean isValidEnglishVietnameseName(String name) {
        if (name == null) {
            return false;
        }
        String normalized = normalizeSpaces(name);
        return normalized.length() >= 2
                && normalized.length() <= 100
                && normalized.matches(ENGLISH_VIETNAMESE_NAME_REGEX);
    }

    public static boolean isValidVietnameseName(String name) {
        return isValidEnglishVietnameseName(name);
    }

    public static String normalizeSpaces(String raw) {
        return raw == null ? "" : raw.trim().replaceAll("\\s+", " ");
    }

    public static String normalizePhone(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.trim().replaceAll("[\\s.\\-()]", "");
    }

    public static boolean isValidPhone(String phone) {
        String normalized = normalizePhone(phone);
        return normalized.length() >= 8
                && normalized.length() <= 20
                && normalized.matches(PHONE_REGEX);
    }

    public static boolean isValidIdentityCard(String identityCard) {
        if (identityCard == null) {
            return false;
        }
        String trimmed = identityCard.trim();
        return trimmed.matches(IDENTITY_CARD_REGEX);
    }

    public static boolean isValidEmail(String email) {
        if (email == null) {
            return false;
        }
        String trimmed = email.trim();
        return trimmed.length() >= 5
                && trimmed.length() <= 100
                && trimmed.matches(EMAIL_REGEX)
                && isValidLoginInput(trimmed, 100);
    }

    public static String normalizePlateKey(String plate) {
        if (plate == null) {
            return "";
        }
        return plate.trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
    }
}
