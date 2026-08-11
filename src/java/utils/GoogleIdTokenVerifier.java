package utils;

import constants.ParkingConstants;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.math.BigInteger;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.RSAPublicKeySpec;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * GoogleIdTokenVerifier — minimal RS256 verifier for Google Identity Services
 * ID tokens.
 *
 * Fetches Google's public JWK set from {@code oauth2/v3/certs} on first use
 * and caches each key for one hour. Validates the token's signature, audience
 * (client ID), issuer, expiry, and email verification status.
 */
public final class GoogleIdTokenVerifier {
    private static final String CERTS_URL = ParkingConstants.GOOGLE_CERTS_URL;
    private static final Map<String, CachedKey> KEYS = new ConcurrentHashMap<String, CachedKey>();

    private GoogleIdTokenVerifier() {}

    /**
     * Returns the configured Google OAuth client ID from the environment
     * variable {@code SMARTPARKING_GOOGLE_CLIENT_ID} or
     * {@code GOOGLE_CLIENT_ID}.
     *
     * @return the client ID string, or an empty string if not configured
     */
    public static String configuredClientId() {
        String value = System.getenv(ParkingConstants.GOOGLE_CLIENT_ID_VAR);
        if (value == null || value.trim().isEmpty()) value = System.getenv(ParkingConstants.GOOGLE_CLIENT_ID_FALLBACK_VAR);
        return value == null ? "" : value.trim();
    }

    /**
     * Verifies a Google ID token using the configured client ID.
     *
     * @param token the raw Google ID token (JWT)
     * @return the verified identity containing subject and email
     * @throws Exception if the token is invalid, expired, or verification fails
     */
    public static VerifiedIdentity verify(String token) throws Exception {
        return verify(token, configuredClientId());
    }

    /**
     * Verifies a Google ID token against the given client ID. Performs
     * signature verification using Google's public JWKs, then validates the
     * standard claims (audience, issuer, expiry, email_verified).
     *
     * @param token    the raw Google ID token (JWT)
     * @param clientId the expected audience (client ID)
     * @return the verified identity containing subject and email
     * @throws Exception if the token is invalid, expired, or verification fails
     */
    public static VerifiedIdentity verify(String token, String clientId) throws Exception {
        return verify(token, clientId, null);
    }

    /**
     * Verifies a Google ID token against the given client ID and expected nonce.
     * Performs signature verification using Google's public JWKs, then validates
     * standard claims (audience, issuer, expiry, email_verified, and nonce if provided).
     *
     * @param token         the raw Google ID token (JWT)
     * @param clientId      the expected audience (client ID)
     * @param expectedNonce the expected nonce string generated during sign-in initiation
     * @return the verified identity containing subject and email
     * @throws Exception if the token is invalid, expired, or verification fails
     */
    public static VerifiedIdentity verify(String token, String clientId, String expectedNonce) throws Exception {
        clientId = clientId == null ? "" : clientId.trim();
        if (clientId.isEmpty()) throw new IllegalStateException("Google sign-in is not configured");
        if (token == null || token.length() > 10000) throw new SecurityException("Invalid Google credential");

        String[] parts = token.split("\\.");
        if (parts.length != 3) throw new SecurityException("Invalid Google credential");
        Base64.Decoder decoder = Base64.getUrlDecoder();
        String header = new String(decoder.decode(parts[0]), StandardCharsets.UTF_8);
        String payload = new String(decoder.decode(parts[1]), StandardCharsets.UTF_8);
        String algorithm = jsonString(header, "alg");
        String keyId = jsonString(header, "kid");
        if (!"RS256".equals(algorithm) || keyId == null) throw new SecurityException("Unsupported Google credential");

        PublicKey key = resolveKey(keyId);
        Signature signature = Signature.getInstance("SHA256withRSA");
        signature.initVerify(key);
        signature.update((parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII));
        if (!signature.verify(decoder.decode(parts[2]))) throw new SecurityException("Invalid Google signature");

        String audience = jsonString(payload, "aud");
        String issuer = jsonString(payload, "iss");
        String email = jsonString(payload, "email");
        String subject = jsonString(payload, "sub");
        String nonce = jsonString(payload, "nonce");
        long expiresAt = jsonLong(payload, "exp");
        boolean emailVerified = jsonBoolean(payload, "email_verified");
        if (!clientId.equals(audience)
                || !("accounts.google.com".equals(issuer) || "https://accounts.google.com".equals(issuer))
                || expiresAt <= System.currentTimeMillis() / 1000L
                || !emailVerified || email == null || email.trim().isEmpty()) {
            throw new SecurityException("Google credential claims are invalid");
        }
        if (expectedNonce != null && !expectedNonce.trim().isEmpty() && !expectedNonce.equals(nonce)) {
            throw new SecurityException("Google credential nonce does not match anticipated state");
        }
        return new VerifiedIdentity(subject, email.trim());
    }

    /**
     * Resolves a Google signing key by its key ID. Uses a one-hour in-memory
     * cache; on a cache miss, fetches the full JWK set from Google's certs
     * endpoint.
     *
     * @param keyId the key identifier ({@code kid}) from the JWT header
     * @return the RSA public key
     * @throws Exception if the key cannot be fetched or parsed
     */
    private static PublicKey resolveKey(String keyId) throws Exception {
        CachedKey cached = KEYS.get(keyId);
        long now = System.currentTimeMillis();
        if (cached != null && cached.expiresAt > now) return cached.key;

        HttpURLConnection connection = (HttpURLConnection) new URL(CERTS_URL).openConnection();
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(5000);
        connection.setRequestMethod("GET");
        if (connection.getResponseCode() != 200) throw new SecurityException("Unable to load Google signing keys");
        StringBuilder body = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                connection.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) body.append(line);
        } finally {
            connection.disconnect();
        }

        String json = body.toString();
        String jwk = null;
        int cursor = 0;
        while (cursor < json.length()) {
            int objectStart = json.indexOf('{', cursor);
            if (objectStart < 0) break;
            int objectEnd = json.indexOf('}', objectStart);
            if (objectEnd < 0) break;
            String candidate = json.substring(objectStart, objectEnd + 1);
            if (keyId.equals(jsonString(candidate, "kid"))) {
                jwk = candidate;
                break;
            }
            cursor = objectEnd + 1;
        }
        if (jwk == null) throw new SecurityException("Unknown Google signing key");
        String modulus = jsonString(jwk, "n");
        String exponent = jsonString(jwk, "e");
        if (modulus == null || exponent == null) throw new SecurityException("Invalid Google signing key");

        RSAPublicKeySpec spec = new RSAPublicKeySpec(
                new BigInteger(1, Base64.getUrlDecoder().decode(modulus)),
                new BigInteger(1, Base64.getUrlDecoder().decode(exponent)));
        PublicKey key = KeyFactory.getInstance("RSA").generatePublic(spec);
        KEYS.put(keyId, new CachedKey(key, now + 60L * 60L * 1000L));
        return key;
    }

    /**
     * Extracts a string value by key from a compact JSON string using a simple
     * character-by-character parser (no JSON library dependency).
     *
     * @param json the JSON string to search
     * @param name the key name
     * @return the string value, or null if the key is not found
     */
    private static String jsonString(String json, String name) {
        String marker = "\"" + name + "\"";
        int key = json.indexOf(marker);
        if (key < 0) return null;
        int colon = json.indexOf(':', key + marker.length());
        int start = json.indexOf('"', colon + 1);
        if (colon < 0 || start < 0) return null;
        StringBuilder value = new StringBuilder();
        boolean escaped = false;
        for (int i = start + 1; i < json.length(); i++) {
            char ch = json.charAt(i);
            if (escaped) {
                value.append(ch);
                escaped = false;
            } else if (ch == '\\') {
                escaped = true;
            } else if (ch == '"') {
                return value.toString();
            } else {
                value.append(ch);
            }
        }
        return null;
    }

    /**
     * Extracts a long integer value by key from a compact JSON string.
     *
     * @param json the JSON string to search
     * @param name the key name
     * @return the parsed long value, or 0L if the key is missing or invalid
     */
    private static long jsonLong(String json, String name) {
        String raw = jsonPrimitive(json, name);
        try { return Long.parseLong(raw); } catch (Exception ignored) { return 0L; }
    }

    /**
     * Extracts a boolean value by key from a compact JSON string.
     *
     * @param json the JSON string to search
     * @param name the key name
     * @return true if the value is the string "true", false otherwise
     */
    private static boolean jsonBoolean(String json, String name) {
        return "true".equalsIgnoreCase(jsonPrimitive(json, name));
    }

    /**
     * Extracts a raw JSON primitive value by key as a string. Handles quoted
     * strings, numbers, and booleans without a JSON library.
     *
     * @param json the JSON string to search
     * @param name the key name
     * @return the raw value string with surrounding quotes stripped
     */
    private static String jsonPrimitive(String json, String name) {
        String marker = "\"" + name + "\"";
        int key = json.indexOf(marker);
        int colon = key < 0 ? -1 : json.indexOf(':', key + marker.length());
        if (colon < 0) return "";
        int end = colon + 1;
        while (end < json.length() && Character.isWhitespace(json.charAt(end))) end++;
        int start = end;
        while (end < json.length() && ",}".indexOf(json.charAt(end)) < 0) end++;
        return json.substring(start, end).trim().replace("\"", "");
    }

    /**
     * Holds a cached Google signing public key with its expiry timestamp.
     */
    private static final class CachedKey {
        private final PublicKey key;
        private final long expiresAt;
        private CachedKey(PublicKey key, long expiresAt) { this.key = key; this.expiresAt = expiresAt; }
    }

    /**
     * Represents a successfully verified Google identity, containing the
     * Google subject ID and the user's verified email address.
     */
    public static final class VerifiedIdentity {
        private final String subject;
        private final String email;
        private VerifiedIdentity(String subject, String email) { this.subject = subject; this.email = email; }

        /**
         * @return the Google subject identifier ({@code sub} claim)
         */
        public String getSubject() { return subject; }

        /**
         * @return the verified email address ({@code email} claim)
         */
        public String getEmail() { return email; }
    }
}
