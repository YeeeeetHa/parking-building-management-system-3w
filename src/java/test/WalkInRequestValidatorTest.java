package test;

import utils.WalkInRequestValidator;
import utils.WalkInRequestValidator.ValidationResult;

/** Standalone validation tests; run with assertions enabled (-ea). */
public final class WalkInRequestValidatorTest {

    public static void main(String[] args) {
        acceptsValidMotorbikeRequest();
        acceptsAutoFormattedMotorbikeRequest();
        acceptsValidCarRequest();
        acceptsAutoFormattedCarRequest();
        acceptsAutoFormattedSuvRequest();
        rejectsPlateVehicleMismatch();
        rejectsInvalidPhone();
        rejectsInvalidEmail();
        rejectsMissingIdempotencyKey();
        normalizesPlateForConflictChecks();
        System.out.println("WalkInRequestValidatorTest passed");
    }

    private static void acceptsValidMotorbikeRequest() {
        ValidationResult result = WalkInRequestValidator.validate("Nguyen Van A", "0912345678", "nguyen@example.com",
                "59-A1 12345", Integer.valueOf(1), Integer.valueOf(10), "walkin-test-0001");
        assert result.isValid() : result.getMessage();
    }

    private static void acceptsAutoFormattedMotorbikeRequest() {
        ValidationResult result = WalkInRequestValidator.validate(null, "", "",
                "51-AA 12345", Integer.valueOf(1), Integer.valueOf(10), "walkin-test-format-0001");
        assert result.isValid() : result.getMessage();
    }

    private static void acceptsValidCarRequest() {
        ValidationResult result = WalkInRequestValidator.validate(null, "0987654321", "customer@example.com",
                "30A-12345", Integer.valueOf(2), Integer.valueOf(193), "walkin-test-0002");
        assert result.isValid() : result.getMessage();
    }

    private static void acceptsAutoFormattedCarRequest() {
        ValidationResult result = WalkInRequestValidator.validate(null, "", "",
                "23-A 14315", Integer.valueOf(2), Integer.valueOf(193), "walkin-test-car-format-0001");
        assert result.isValid() : result.getMessage();
    }

    private static void acceptsAutoFormattedSuvRequest() {
        ValidationResult result = WalkInRequestValidator.validate(null, "", "",
                "60-A 12544", Integer.valueOf(3), Integer.valueOf(313), "walkin-test-suv-format-0001");
        assert result.isValid() : result.getMessage();
    }

    private static void rejectsPlateVehicleMismatch() {
        ValidationResult result = WalkInRequestValidator.validate(null, "0987654321", "customer@example.com",
                "30A-12345", Integer.valueOf(1), Integer.valueOf(1), "walkin-test-0003");
        assert !result.isValid();
        assert "INVALID_LICENSE_PLATE".equals(result.getCode());
    }

    private static void rejectsInvalidPhone() {
        ValidationResult result = WalkInRequestValidator.validate(null, "123", "customer@example.com", "30A-12345",
                Integer.valueOf(2), Integer.valueOf(193), "walkin-test-0004");
        assert !result.isValid();
        assert "INVALID_PHONE".equals(result.getCode());
    }

    private static void rejectsMissingIdempotencyKey() {
        ValidationResult result = WalkInRequestValidator.validate(null, "0987654321", "customer@example.com", "30A-12345",
                Integer.valueOf(2), Integer.valueOf(193), null);
        assert !result.isValid();
        assert "INVALID_IDEMPOTENCY_KEY".equals(result.getCode());
    }

    private static void rejectsInvalidEmail() {
        ValidationResult result = WalkInRequestValidator.validate(null, "0987654321", "invalid-email", "30A-12345",
                Integer.valueOf(2), Integer.valueOf(193), "walkin-test-0005");
        assert !result.isValid();
        assert "INVALID_EMAIL".equals(result.getCode());
    }

    private static void normalizesPlateForConflictChecks() {
        assert "30A12345".equals(WalkInRequestValidator.plateKey("30a-123.45"));
    }
}
