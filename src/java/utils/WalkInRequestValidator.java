package utils;

/**
 * Server-side validation and normalization for staff-created walk-in requests.
 */
public final class WalkInRequestValidator {

    private static final String PHONE_PATTERN = "0\\d{9}";
    private static final String EMAIL_PATTERN = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$";
    private static final String IDEMPOTENCY_KEY_PATTERN = "[A-Za-z0-9._:-]{8,100}";

    private WalkInRequestValidator() {
    }

    public static ValidationResult validate(String customerName, String phone, String email, String licensePlate,
            Integer vehicleTypeId, Integer slotId, String idempotencyKey) {
        if (vehicleTypeId == null || vehicleTypeId.intValue() <= 0) {
            return ValidationResult.invalid("INVALID_VEHICLE_TYPE", "Select a valid vehicle type.");
        }
        if (slotId == null || slotId.intValue() <= 0) {
            return ValidationResult.invalid("INVALID_SLOT", "Select an available parking slot.");
        }
        if (hasText(phone) && !isValidPhone(phone)) {
            return ValidationResult.invalid("INVALID_PHONE", "Enter a valid 10-digit Vietnamese phone number.");
        }
        if (hasText(email) && !isValidEmail(email)) {
            return ValidationResult.invalid("INVALID_EMAIL", "Enter a valid customer email address.");
        }
        if (!InputValidator.isValidLicensePlate(licensePlate, vehicleTypeId.intValue())) {
            return ValidationResult.invalid("INVALID_LICENSE_PLATE",
                    "The license plate does not match the selected vehicle type.");
        }
        if (customerName != null && !customerName.trim().isEmpty()
                && (customerName.trim().length() > 100 || !InputValidator.isValidVietnameseName(customerName))) {
            return ValidationResult.invalid("INVALID_CUSTOMER_NAME", "Enter a valid customer name.");
        }
        if (idempotencyKey == null || !idempotencyKey.trim().matches(IDEMPOTENCY_KEY_PATTERN)) {
            return ValidationResult.invalid("INVALID_IDEMPOTENCY_KEY",
                    "A valid Idempotency-Key header is required.");
        }
        return ValidationResult.valid();
    }

    public static boolean isValidPhone(String phone) {
        return phone != null && phone.trim().matches(PHONE_PATTERN);
    }

    public static String normalizePhone(String phone) {
        return phone == null ? "" : phone.trim();
    }

    public static boolean isValidEmail(String email) {
        return email != null && email.trim().length() <= 255 && email.trim().matches(EMAIL_PATTERN);
    }

    public static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(java.util.Locale.ROOT);
    }

    public static String normalizeLicensePlate(String licensePlate) {
        return licensePlate == null ? "" : licensePlate.trim().toUpperCase();
    }

    public static String plateKey(String licensePlate) {
        return normalizeLicensePlate(licensePlate).replaceAll("[^A-Z0-9]", "");
    }

    public static String normalizeCustomerName(String customerName) {
        return customerName == null || customerName.trim().isEmpty()
                ? "Walk-in Customer" : customerName.trim();
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    public static final class ValidationResult {
        private final boolean valid;
        private final String code;
        private final String message;

        private ValidationResult(boolean valid, String code, String message) {
            this.valid = valid;
            this.code = code;
            this.message = message;
        }

        public static ValidationResult valid() {
            return new ValidationResult(true, null, null);
        }

        public static ValidationResult invalid(String code, String message) {
            return new ValidationResult(false, code, message);
        }

        public boolean isValid() { return valid; }
        public String getCode() { return code; }
        public String getMessage() { return message; }
    }
}
