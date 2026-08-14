package utils;

import constants.ParkingConstants;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * VNPayService — builds the payment URL that sends customers to the VNPay
 * sandbox and verifies the callback (IPN / return) hashes.
 *
 * <p>
 * The flow works like this:
 * <ol>
 * <li>Gather the booking details and create a sorted map of request
 * parameters.</li>
 * <li>Sign that map with the HMAC-SHA512 secret key to create the
 * {@code vnp_SecureHash}.</li>
 * <li>Build the full URL and redirect the customer's browser to VNPay.</li>
 * <li>After the customer pays, VNPay sends them back to the return URL,
 * where the hash is verified to confirm VNPay actually sent the response.</li>
 * </ol>
 *
 * <p>
 * Credentials are from the VNPay Sandbox issued to this project.
 * Do not use these in production — request production keys from VNPay directly.
 */
public class VNPayService {

    private static final String VNP_TMN_CODE = ParkingConstants.VNP_TMN_CODE;
    private static final String VNP_HASH_SECRET = ParkingConstants.VNP_HASH_SECRET;
    private static final String VNP_URL = ParkingConstants.VNP_URL;
    private static final String VNP_VERSION = ParkingConstants.VNP_VERSION;
    private static final String VNP_COMMAND = ParkingConstants.VNP_COMMAND;
    private static final String VNP_CURR_CODE = ParkingConstants.VNP_CURR_CODE;
    private static final String VNP_LOCALE = ParkingConstants.VNP_LOCALE;
    private static final String VNP_ORDER_TYPE = ParkingConstants.VNP_ORDER_TYPE;
    private static final int PAYMENT_WINDOW_MINUTES = ParkingConstants.VNP_PAYMENT_WINDOW_MINUTES;

    /**
     * Generates a unique order reference to use as {@code vnp_TxnRef}.
     * This ties the VNPay callback back to a specific booking row in the DB.
     *
     * @param bookingId the booking ID to embed in the reference
     * @return a string in the format {@code SP<bookingId><timestamp>},
     *         e.g. "SP4220260815100512"
     */
    public static String generateTxnRef(int bookingId) {
        String timestamp = new SimpleDateFormat("yyyyMMddHHmmss").format(new Date());
        return "SP" + bookingId + timestamp;
    }

    /**
     * Builds the full VNPay payment URL for a given booking.
     *
     * @param amount    booking amount in VND (e.g. 50000 for 50,000 VND)
     * @param txnRef    the unique reference linking this payment to the booking
     *                  record
     * @param orderInfo a short description shown to the customer on the payment
     *                  page
     * @param returnUrl where VNPay sends the customer after they finish paying
     * @param clientIp  the customer's IP address (required by VNPay for fraud
     *                  detection)
     * @return the full VNPay payment URL with HMAC-SHA512 signature
     * @throws Exception if URL encoding or HMAC signing fails
     */
    public static String buildPaymentUrl(long amount, String txnRef, String orderInfo, String returnUrl,
            String clientIp) throws Exception {
        TimeZone vnTimeZone = TimeZone.getTimeZone("Etc/GMT-7");
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyyMMddHHmmss");
        dateFormat.setTimeZone(vnTimeZone);

        Calendar now = Calendar.getInstance(vnTimeZone);
        String createDate = dateFormat.format(now.getTime());
        now.add(Calendar.MINUTE, PAYMENT_WINDOW_MINUTES);
        String expireDate = dateFormat.format(now.getTime());

        Map<String, String> params = new TreeMap<>(); // TreeMap sorts keys alphabetically for signing
        params.put("vnp_Version", VNP_VERSION);
        params.put("vnp_Command", VNP_COMMAND);
        params.put("vnp_TmnCode", VNP_TMN_CODE);
        params.put("vnp_Amount", String.valueOf(amount * 100)); // VNPay expects amount * 100
        params.put("vnp_CurrCode", VNP_CURR_CODE);
        params.put("vnp_TxnRef", txnRef);
        params.put("vnp_OrderInfo", orderInfo);
        params.put("vnp_OrderType", VNP_ORDER_TYPE);
        params.put("vnp_Locale", VNP_LOCALE);
        params.put("vnp_ReturnUrl", returnUrl);
        params.put("vnp_IpAddr", clientIp);
        params.put("vnp_CreateDate", createDate);
        params.put("vnp_ExpireDate", expireDate);
        params.put("vnp_BankCode", "NCB"); // Automatically select NCB test bank

        // Build the raw data string by joining all params as "key=value" with "&"
        StringBuilder rawData = new StringBuilder();
        StringBuilder query = new StringBuilder();
        for (Map.Entry<String, String> entry : params.entrySet()) {
            rawData.append(entry.getKey()).append("=").append(urlEncode(entry.getValue()));
            query.append(urlEncode(entry.getKey()))
                    .append("=")
                    .append(urlEncode(entry.getValue()));
            rawData.append("&");
            query.append("&");
        }
        // Remove trailing "&"
        String rawDataStr = rawData.toString();
        if (rawDataStr.endsWith("&"))
            rawDataStr = rawDataStr.substring(0, rawDataStr.length() - 1);
        String queryStr = query.toString();
        if (queryStr.endsWith("&"))
            queryStr = queryStr.substring(0, queryStr.length() - 1);
        String secureHash = hmacSHA512(VNP_HASH_SECRET, rawDataStr);
        return VNP_URL + "?" + queryStr + "&vnp_SecureHash=" + secureHash;
    }

    /**
     * Verifies that a VNPay callback is genuine by recomputing the HMAC and
     * comparing it against the hash VNPay included in the redirect URL.
     *
     * @param params the full parameter map from the VNPay callback (must
     *               include {@code vnp_SecureHash})
     * @return true only if the hash matches, meaning the data was not tampered
     *         with
     * @throws Exception if HMAC computation fails
     */
    public static boolean verifyReturnHash(Map<String, String> params) throws Exception {
        String receivedHash = params.get("vnp_SecureHash");
        if (receivedHash == null)
            return false;

        // Rebuild the signed params WITHOUT the hash fields themselves
        // Only include fields that start with "vnp_" and are not empty
        Map<String, String> signParams = new TreeMap<>();
        for (Map.Entry<String, String> entry : params.entrySet()) {
            if (entry.getKey().startsWith("vnp_")
                    && !entry.getKey().equals("vnp_SecureHash")
                    && !entry.getKey().equals("vnp_SecureHashType")
                    && entry.getValue() != null
                    && entry.getValue().length() > 0) {
                signParams.put(entry.getKey(), entry.getValue());
            }
        }

        StringBuilder rawData = new StringBuilder();
        for (Map.Entry<String, String> entry : signParams.entrySet()) {
            rawData.append(entry.getKey()).append("=").append(urlEncode(entry.getValue())).append("&");
        }
        String rawDataStr = rawData.toString();
        if (rawDataStr.endsWith("&"))
            rawDataStr = rawDataStr.substring(0, rawDataStr.length() - 1);
        String expectedHash = hmacSHA512(VNP_HASH_SECRET, rawDataStr);
        return expectedHash.equalsIgnoreCase(receivedHash);
    }

    /**
     * URL-encodes a value using US-ASCII encoding.
     *
     * @param value the string to encode
     * @return the URL-encoded string
     * @throws Exception if the encoding is unsupported
     */
    private static String urlEncode(String value) throws Exception {
        return URLEncoder.encode(value, StandardCharsets.US_ASCII.toString());
    }

    /**
     * Computes the HMAC-SHA512 signature used by VNPay to secure all
     * communications.
     *
     * @param key  the secret key
     * @param data the data to sign
     * @return the hex-encoded HMAC-SHA512 string
     * @throws Exception if the algorithm is unavailable
     */
    private static String hmacSHA512(String key, String data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA512");
        SecretKeySpec secretKey = new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA512");
        mac.init(secretKey);
        byte[] hash = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder();
        for (byte b : hash)
            hex.append(String.format("%02x", b & 0xff));
        return hex.toString();
    }
}
