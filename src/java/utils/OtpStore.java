package utils;

import java.util.concurrent.ConcurrentHashMap;

/**
 * OtpStore — in-memory store for OTP codes and reset tokens.
 * Thread-safe via ConcurrentHashMap.
 * OTPs expire after N minutes (set at store time).
 */
public class OtpStore {

    public enum VerifyResult { VALID, INVALID, EXPIRED }

    // ── OTP store: email → OtpEntry ──
    private static final ConcurrentHashMap<String, OtpEntry> otpMap = new ConcurrentHashMap<>();

    // ── Reset token store: email → ResetEntry ──
    private static final ConcurrentHashMap<String, ResetEntry> resetMap = new ConcurrentHashMap<>();

    /**
     * Stores an OTP code for the given email with a configurable expiry in seconds.
     *
     * @param email          the recipient's email address (used as the lookup
     *                       key, normalised to lower case)
     * @param otp            the one-time password string
     * @param expirySeconds  number of seconds before the OTP expires
     */
    public static void store(String email, String otp, int expirySeconds) {
        long expiresAt = System.currentTimeMillis() + (expirySeconds * 1000L);
        otpMap.put(email.toLowerCase(), new OtpEntry(otp, expiresAt));
    }

    /**
     * Verifies an OTP for the given email. On success the entry is removed
     * (one-time use). On expiry the entry is also removed.
     *
     * @param email the email address the OTP was issued to
     * @param otp   the OTP code to verify
     * @return {@link VerifyResult#VALID} if correct and not expired,
     *         {@link VerifyResult#EXPIRED} if the window has passed, or
     *         {@link VerifyResult#INVALID} if the code does not match
     */
    public static VerifyResult verify(String email, String otp) {
        OtpEntry entry = otpMap.get(email.toLowerCase());
        if (entry == null) return VerifyResult.INVALID;
        if (System.currentTimeMillis() > entry.expiresAt) {
            otpMap.remove(email.toLowerCase());
            return VerifyResult.EXPIRED;
        }
        if (!entry.otp.equals(otp)) return VerifyResult.INVALID;
        // Valid — remove so it can't be reused
        otpMap.remove(email.toLowerCase());
        return VerifyResult.VALID;
    }

    /**
     * Stores a password-reset token for the given email after the OTP has
     * been successfully verified.
     *
     * @param email          the email address to associate the token with
     * @param token          the reset token string
     * @param expiryMinutes  number of minutes before the token expires
     */
    public static void storeResetToken(String email, String token, int expiryMinutes) {
        long expiresAt = System.currentTimeMillis() + (expiryMinutes * 60 * 1000L);
        resetMap.put(email.toLowerCase(), new ResetEntry(token, expiresAt));
    }

    /**
     * Verifies a password-reset token without consuming it. Used by the
     * reset-password endpoint to confirm the token is still valid.
     *
     * @param email the email address the token was issued to
     * @param token the reset token to verify
     * @return true if the token exists and has not expired
     */
    public static boolean verifyResetToken(String email, String token) {
        ResetEntry entry = resetMap.get(email.toLowerCase());
        if (entry == null) return false;
        if (System.currentTimeMillis() > entry.expiresAt) {
            resetMap.remove(email.toLowerCase());
            return false;
        }
        return entry.token.equals(token);
    }

    /**
     * Invalidates (removes) any existing reset token for the given email.
     * Called after a password change has been completed.
     *
     * @param email the email address whose reset token should be removed
     */
    public static void invalidateResetToken(String email) {
        resetMap.remove(email.toLowerCase());
    }

    // ── Inner classes ──
    private static class OtpEntry {
        final String otp;
        final long   expiresAt;
        OtpEntry(String otp, long expiresAt) { this.otp = otp; this.expiresAt = expiresAt; }
    }

    private static class ResetEntry {
        final String token;
        final long   expiresAt;
        ResetEntry(String token, long expiresAt) { this.token = token; this.expiresAt = expiresAt; }
    }
}