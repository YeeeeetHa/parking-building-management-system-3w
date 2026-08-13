package constants;

/**
 * ParkingConstants — centralised constants extracted from individual utility
 * classes so that magic values live in one place and are easy to review,
 * update, or externalise.
 *
 * <p>Each section is labelled with the source file it originated from.</p>
 */
public final class ParkingConstants {

    private ParkingConstants() {}

    // ============================================================
    //  AuthUtils.java
    // ============================================================
    /** Name of the cookie that carries the session token. */
    public static final String AUTH_COOKIE = "SP_AUTH";

    /** JSON body returned for 401 Unauthorized responses. */
    public static final String UNAUTHORIZED_JSON =
            "{\"success\":false,\"error\":\"UNAUTHORIZED\",\"message\":\"Authentication required\"}";

    /** JSON body returned for 403 Forbidden responses. */
    public static final String FORBIDDEN_JSON =
            "{\"success\":false,\"error\":\"FORBIDDEN\",\"message\":\"You do not have permission to access this resource\"}";

    /** Session token time-to-live in milliseconds (8 hours). */
    public static final long SESSION_TOKEN_TTL_MILLIS = 8L * 60L * 60L * 1000L;

    /** Default max age for authentication cookie in seconds (8 hours, matching SESSION_TOKEN_TTL_MILLIS). */
    public static final int AUTH_COOKIE_MAX_AGE_SECONDS = 8 * 60 * 60;

    // ============================================================
    //  LoginAPIController.java  — failed-login lockout defaults
    // ============================================================
    /** System_config key: max consecutive failed login attempts before lockout. */
    public static final String CFG_LOGIN_MAX_FAILED_ATTEMPTS = "LOGIN_MAX_FAILED_ATTEMPTS";

    /** System_config key: lockout duration in minutes. */
    public static final String CFG_LOGIN_LOCKOUT_MINUTES = "LOGIN_LOCKOUT_MINUTES";

    /** Default value when System_config entry is missing. */
    public static final int DEFAULT_LOGIN_MAX_FAILED_ATTEMPTS = 5;

    /** Default lockout duration in minutes when System_config entry is missing. */
    public static final int DEFAULT_LOGIN_LOCKOUT_MINUTES = 15;

    // ============================================================
    //  GeminiChatAssistant.java
    // ============================================================
    /** Gemini model identifier shared by the chat assistant and slot advisor. */
    public static final String GEMINI_MODEL = "gemini-3.1-flash-lite";

    /**
     * Name of the environment variable / system property that holds the
     * Gemini API key.  Do NOT put the actual key here — use
     * {@link #GEMINI_API_KEY} for that.
     */
    public static final String GEMINI_API_KEY_VAR = "GEMINI_API_KEY";

    /**
     * Gemini API key.  Put your actual key here for local development,
     * or leave empty to fall back to the {@code GEMINI_API_KEY}
     * environment variable / system property.
     * <p>If no key is configured anywhere, the chat assistant and slot
     * advisor will use deterministic local fallback logic instead of
     * calling Gemini.</p>
     */
    public static final String GEMINI_API_KEY = "AQ.Ab8RN6Ivz1QVbCyeUteNAQREsswmhKUhxQVWUB60Exqnlc8cvQ";

    /**
     * Resolves the Gemini API key by checking the {@link #GEMINI_API_KEY}
     * constant first, then the {@code GEMINI_API_KEY} environment variable,
     * and finally the {@code GEMINI_API_KEY} system property.
     *
     * @return the API key, or {@code null} if not configured anywhere
     */
    public static String resolveGeminiApiKey() {
        // 1) Constant in this file (easiest for local development)
        if (GEMINI_API_KEY != null && !GEMINI_API_KEY.trim().isEmpty()) {
            return GEMINI_API_KEY.trim();
        }
        // 2) Environment variable
        String fromEnv = System.getenv(GEMINI_API_KEY_VAR);
        if (fromEnv != null && !fromEnv.trim().isEmpty()) {
            return fromEnv.trim();
        }
        // 3) System property
        String fromProp = System.getProperty(GEMINI_API_KEY_VAR);
        if (fromProp != null && !fromProp.trim().isEmpty()) {
            return fromProp.trim();
        }
        return null;
    }

    // ============================================================
    //  GoogleIdTokenVerifier.java
    // ============================================================
    /** Google OAuth2 public JWK certificates endpoint. */
    public static final String GOOGLE_CERTS_URL = "https://www.googleapis.com/oauth2/v3/certs";

    /** Environment variable name for the Google OAuth client ID (primary). */
    public static final String GOOGLE_CLIENT_ID_VAR = "SMARTPARKING_GOOGLE_CLIENT_ID";

    /** Fallback environment variable name for the Google OAuth client ID. */
    public static final String GOOGLE_CLIENT_ID_FALLBACK_VAR = "GOOGLE_CLIENT_ID";

    // ============================================================
    //  InputValidator.java
    // ============================================================
    /** Regex pattern for Vietnamese motorbike license plates. */
    public static final String MOTORBIKE_PLATE_PATTERN = "^[0-9]{2}-?[A-Za-z][A-Za-z0-9][ -]?(?:[0-9]{4,5}|[0-9]{3}\\.[0-9]{2})$";

    /** Regex pattern for Vietnamese car license plates. */
    public static final String CAR_PLATE_PATTERN = "^[0-9]{2}-?[A-Z]{1,2}[ -]?(?:[0-9]{4,5}|[0-9]{3}\\.[0-9]{2})$";

    /** Regex pattern for Vietnamese temporary and special case license plates (e.g., T51-123.45, TEMP-MATBIEN). */
    public static final String TEMP_PLATE_PATTERN = "^(?:T[0-9]{2}|TEMP|T)[- ]?(?:[A-Za-z0-9.-]{4,12})$";

    /** Regex pattern for Vietnamese personal names. */
    public static final String VIETNAMESE_NAME_PATTERN = "^[\\p{L}]+(?:[\\s'.-]+[\\p{L}]+)*$";

    // ============================================================
    //  PasswordUtils.java
    // ============================================================
    /** Prefix used in the PBKDF2 hash format. */
    public static final String PBKDF2_PREFIX = "PBKDF2";

    /** Number of PBKDF2 iterations. */
    public static final int PBKDF2_ITERATIONS = 120000;

    /** Derived key length in bits. */
    public static final int PBKDF2_KEY_LENGTH = 256;

    // ============================================================
    //  QrCodePng.java
    // ============================================================
    /** QR code version (determines symbol size). */
    public static final int QR_VERSION = 5;

    /** QR code module matrix size (17 + VERSION * 4). */
    public static final int QR_SIZE = 17 + QR_VERSION * 4;

    /** Number of data codewords for the chosen QR version. */
    public static final int QR_DATA_CODEWORDS = 108;

    /** Number of error-correction codewords for the chosen QR version. */
    public static final int QR_EC_CODEWORDS = 26;

    // ============================================================
    //  QRUtils.java
    // ============================================================
    /** Prefix used in QR code text for parking tickets. */
    public static final String QR_TICKET_PREFIX = "PARKING_TICKET:";

    // ============================================================
    //  VNPayService.java
    // ============================================================
    /** VNPay merchant code (sandbox). */
    public static final String VNP_TMN_CODE = "L0DAW9MF";

    /** VNPay HMAC-SHA512 secret key (sandbox). */
    public static final String VNP_HASH_SECRET = "TG43VYY93A3L4S6M600FYMU84B9IW0MR";

    /** VNPay sandbox payment endpoint URL. */
    public static final String VNP_URL = "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html";

    /** VNPay API version. */
    public static final String VNP_VERSION = "2.1.0";

    /** VNPay command. */
    public static final String VNP_COMMAND = "pay";

    /** VNPay currency code. */
    public static final String VNP_CURR_CODE = "VND";

    /** VNPay locale. */
    public static final String VNP_LOCALE = "vn";

    /** VNPay order type. */
    public static final String VNP_ORDER_TYPE = "other";

    /** Payment window in minutes before the VNPay transaction expires. */
    public static final int VNP_PAYMENT_WINDOW_MINUTES = 15;
}
