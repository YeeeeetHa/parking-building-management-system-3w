package utils;

import constants.ParkingConstants;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * QRUtils — generates and parses QR code tokens for parking tickets.
 *
 * Each QR code embeds a ticket ID and a cryptographically random token in the
 * format {@code PARKING_TICKET:TICKET_ID=<id>;TOKEN=<token>}. The token is
 * 32 random bytes (256 bits), URL-safe-base64-encoded without padding.
 */
public class QRUtils {
    private static final String PREFIX = ParkingConstants.QR_TICKET_PREFIX;
    private static final String WALK_IN_CARD_PREFIX = "WALKIN_CARD:";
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
     * not a credential — access is always gated by the rotating QR token.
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
