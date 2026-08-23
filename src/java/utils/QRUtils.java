package utils;

import constants.ParkingConstants;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * QRUtils — generates and parses QR code tokens for parking tickets.
 *
 * Each QR code embeds a ticket ID and a token in the format
 * {@code PARKING_TICKET:TICKET_ID=<id>;TOKEN=<token>}. The token is derived
 * deterministically from the ticket's short code (HMAC-SHA256, or a plain
 * SHA-256 fallback), so the QR is static and valid for the whole stay.
 */
public class QRUtils {
    private static final String PREFIX = ParkingConstants.QR_TICKET_PREFIX;
    private static final String WALK_IN_CARD_PREFIX = "WALKIN_CARD:";
    private static final String QR_TOKEN_SECRET_KEY = "QR_TOKEN_SECRET";
    private static final SecureRandom RANDOM = new SecureRandom();

    /**
     * Generates a cryptographically random token string (32 bytes, URL-safe
     * base64).
     *
     * @return a 43-character URL-safe token
     */
    public static String generateToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * Derives the static QR token for a ticket from its short ticket code.
     *
     * <p>The token is {@code base64url(HMAC-SHA256(QR_TOKEN_SECRET,
     * ticketCode))} (43 chars). When no {@code QR_TOKEN_SECRET} is configured,
     * {@code base64url(SHA-256(ticketCode))} is used instead. The result is
     * deterministic, so the same QR stays valid for the ticket's entire stay.</p>
     *
     * @param ticketCode the short human-readable ticket code
     * @return the derived URL-safe token, or an empty string for blank input
     */
    public static String deriveToken(String ticketCode) {
        if (ticketCode == null || ticketCode.trim().isEmpty()) {
            return "";
        }
        try {
            byte[] digest;
            String secret = readQrTokenSecret();
            if (secret == null || secret.isEmpty()) {
                MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
                digest = sha256.digest(ticketCode.getBytes(StandardCharsets.UTF_8));
            } else {
                Mac mac = Mac.getInstance("HmacSHA256");
                mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
                digest = mac.doFinal(ticketCode.getBytes(StandardCharsets.UTF_8));
            }
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (Exception ex) {
            return "";
        }
    }

    private static String readQrTokenSecret() {
        try {
            String value = JpaFactory.getSystemConfigController().getValue(QR_TOKEN_SECRET_KEY);
            if (value != null && !value.trim().isEmpty()) {
                return value.trim();
            }
        } catch (Exception ignored) {
            // Configuration unavailable — fall back to plain SHA-256.
        }
        return null;
    }

    /**
     * Builds the full QR code text embedding a ticket ID and its token.
     *
     * @param ticketId the database ID of the ticket
     * @param token    the cryptographically random token
     * @return a formatted string: {@code PARKING_TICKET:TICKET_ID=<id>;TOKEN=<token>}
     */
    public static String buildQrText(int ticketId, String token) {
        return PREFIX + "TICKET_ID=" + ticketId + ";TOKEN=" + token;
    }

    /** Crockford-style alphabet: no 0/O/1/I/L to keep codes human-friendly. */
    private static final char[] CODE_ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ".toCharArray();
    private static final int TICKET_CODE_LENGTH = 8;

    /**
     * Generates a short, human-readable ticket code (8 characters, Crockford
     * base-32 without ambiguous glyphs). The code identifies a ticket but is
     * not a credential — access is gated by the static token derived from it.
     *
     * @return an 8-character uppercase ticket code
     */
    public static String generateTicketCode() {
        StringBuilder code = new StringBuilder(TICKET_CODE_LENGTH);
        for (int i = 0; i < TICKET_CODE_LENGTH; i++) {
            code.append(CODE_ALPHABET[RANDOM.nextInt(CODE_ALPHABET.length)]);
        }
        return code.toString();
    }

    public static String buildWalkInCardText(String cardCode, String token) {
        return WALK_IN_CARD_PREFIX + "CARD_CODE=" + clean(cardCode) + ";TOKEN=" + clean(token);
    }

    /**
     * Parses a QR code text string and extracts the ticket ID and token.
     * Returns null if the format is invalid, the prefix is missing, or the
     * token is too short.
     *
     * @param qrText the raw QR code text to parse
     * @return a {@link ParsedQRCode} containing the ticket ID and token, or
     *         null if parsing fails
     */
    public static ParsedQRCode parse(String qrText) {
        if (qrText == null) {
            return null;
        }

        String text = qrText.trim();
        if (!text.startsWith(PREFIX)) {
            return null;
        }

        String payload = text.substring(PREFIX.length());
        String[] parts = payload.split(";");
        Integer ticketId = null;
        String token = null;

        for (String part : parts) {
            String[] kv = part.split("=", 2);
            if (kv.length != 2) {
                continue;
            }
            String key = kv[0].trim();
            String value = kv[1].trim();
            if ("TICKET_ID".equals(key)) {
                try {
                    ticketId = Integer.valueOf(value);
                } catch (NumberFormatException ex) {
                    return null;
                }
            } else if ("TOKEN".equals(key)) {
                token = value;
            }
        }

        if (ticketId == null || ticketId.intValue() <= 0 || token == null || token.length() < 24) {
            return null;
        }

        return new ParsedQRCode(ticketId.intValue(), token);
    }

    public static ParsedWalkInCard parseWalkInCard(String qrText) {
        if (qrText == null) {
            return null;
        }

        String text = qrText.trim();
        if (!text.startsWith(WALK_IN_CARD_PREFIX)) {
            return null;
        }

        String payload = text.substring(WALK_IN_CARD_PREFIX.length());
        String[] parts = payload.split(";");
        String cardCode = null;
        String token = null;

        for (String part : parts) {
            String[] kv = part.split("=", 2);
            if (kv.length != 2) {
                continue;
            }
            String key = kv[0].trim();
            String value = kv[1].trim();
            if ("CARD_CODE".equals(key)) {
                cardCode = value;
            } else if ("TOKEN".equals(key)) {
                token = value;
            }
        }

        if (cardCode == null || cardCode.trim().isEmpty() || token == null || token.length() < 16) {
            return null;
        }

        return new ParsedWalkInCard(cardCode.trim().toUpperCase(), token);
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }

    /**
     * Holds the result of parsing a QR code text: a ticket ID and its
     * associated security token.
     */
    public static class ParsedQRCode {
        private final int ticketId;
        private final String token;

        /**
         * @param ticketId the database ID of the ticket
         * @param token    the cryptographically random token from the QR code
         */
        public ParsedQRCode(int ticketId, String token) {
            this.ticketId = ticketId;
            this.token = token;
        }

        public int getTicketId() {
            return ticketId;
        }

        public String getToken() {
            return token;
        }
    }

    public static class ParsedWalkInCard {
        private final String cardCode;
        private final String token;

        public ParsedWalkInCard(String cardCode, String token) {
            this.cardCode = cardCode;
            this.token = token;
        }

        public String getCardCode() {
            return cardCode;
        }

        public String getToken() {
            return token;
        }
    }
}
