package utils;

import constants.ParkingConstants;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.spec.KeySpec;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * PasswordUtils — hashes and verifies passwords using PBKDF2-HMAC-SHA256 with
 * a per-password random salt.
 *
 * New passwords are stored in the format:
 * {@code PBKDF2$iterations$base64salt$base64derivedKey}. Legacy SHA-256 hashes
 * and plain-text values from seed data are accepted during verification for
 * backward compatibility.
 */
public class PasswordUtils {
    private static final String PREFIX = ParkingConstants.PBKDF2_PREFIX;
    private static final int ITERATIONS = ParkingConstants.PBKDF2_ITERATIONS;
    private static final int KEY_LENGTH = ParkingConstants.PBKDF2_KEY_LENGTH;
    private static final SecureRandom RANDOM = new SecureRandom();

    /**
     * Hashes a plain-text password using PBKDF2-HMAC-SHA256 with a randomly
     * generated 16-byte salt.
     *
     * @param plainPassword the raw password to hash (must not be null)
     * @return the encoded hash string in the format
     *         {@code PBKDF2$iterations$salt$derivedKey}
     * @throws IllegalArgumentException if the password is null
     * @throws RuntimeException         if hashing fails internally
     */
    public static String hash(String plainPassword) {
        if (plainPassword == null) throw new IllegalArgumentException("Password is required");
        try {
            byte[] salt = new byte[16];
            RANDOM.nextBytes(salt);
            byte[] derived = pbkdf2(plainPassword.toCharArray(), salt, ITERATIONS, KEY_LENGTH);
            return PREFIX + "$" + ITERATIONS + "$"
                    + Base64.getEncoder().encodeToString(salt) + "$"
                    + Base64.getEncoder().encodeToString(derived);
        } catch (Exception e) {
            throw new RuntimeException("Password hashing failed", e);
        }
    }

    /**
     * Verifies a plain-text password against a stored hash. Supports three
     * formats in order of preference:
     * <ol>
     *   <li>PBKDF2 format ({@code PBKDF2$...}) — the current standard</li>
     *   <li>Legacy SHA-256 hex hash</li>
     *   <li>Plain text (backward compatibility for seed data)</li>
     * </ol>
     *
     * @param plainPassword the raw password to verify
     * @param storedHash    the stored hash string
     * @return true if the password matches the stored hash
     */
    public static boolean verify(String plainPassword, String storedHash) {
        if (plainPassword == null || storedHash == null) return false;
        String stored = storedHash.trim();
        if (stored.startsWith(PREFIX + "$")) {
            return verifyPbkdf2(plainPassword, stored);
        }
        if (sha256(plainPassword).equalsIgnoreCase(stored)) {
            return true;
        }
        // Backward compatibility for legacy seed data that stores plain text values.
        return plainPassword.equals(stored);
    }

    /**
     * Verifies a password against a PBKDF2-encoded hash string.
     *
     * @param plainPassword the raw password to verify
     * @param stored        the stored hash in PBKDF2 format
     * @return true if the password matches
     */
    private static boolean verifyPbkdf2(String plainPassword, String stored) {
        try {
            String[] parts = stored.split("\\$");
            if (parts.length != 4) return false;
            int iterations = Integer.parseInt(parts[1]);
            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expected = Base64.getDecoder().decode(parts[3]);
            byte[] actual = pbkdf2(plainPassword.toCharArray(), salt, iterations, expected.length * 8);
            return MessageDigest.isEqual(expected, actual);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Derives a key from a password using PBKDF2-HMAC-SHA256. Clears the
     * password character array after use.
     *
     * @param password   the password characters (will be zeroed after the call)
     * @param salt       the cryptographic salt
     * @param iterations the number of PBKDF2 iterations
     * @param keyLength  the desired key length in bits
     * @return the derived key bytes
     * @throws Exception if the key derivation fails
     */
    private static byte[] pbkdf2(char[] password, byte[] salt, int iterations, int keyLength) throws Exception {
        KeySpec spec = new PBEKeySpec(password, salt, iterations, keyLength);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    /**
     * Computes a SHA-256 hex digest of a plain-text password. Used for
     * backward-compatible verification of legacy hashes.
     *
     * @param plainPassword the plain-text password
     * @return the uppercase hex-encoded SHA-256 digest
     * @throws RuntimeException if the digest algorithm is unavailable
     */
    private static String sha256(String plainPassword) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(plainPassword.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) sb.append(String.format("%02X", b));
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException("Password verification failed", e);
        }
    }
}
