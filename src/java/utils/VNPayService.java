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
 * Credentials are from the VNPay Sandbox issued to this project.
 * Do not use these in production — request production keys from VNPay directly.
 */
public class VNPayService {

    /**
     * Generates a unique order reference to use as {@code vnp_TxnRef}.
     * This ties the VNPay callback back to a specific booking row in the DB.
     *
     * @param bookingId the booking ID to embed in the reference
     * @return a string in the format {@code SP<bookingId><timestamp>},
     *         e.g. "SP4220260815100512"
     */
    public static String generateTxnRef(int bookingId) {
        return "SP" + bookingId + new SimpleDateFormat("yyyyMMddHHmmss").format(new Date());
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
        now.add(Calendar.MINUTE, ParkingConstants.VNP_PAYMENT_WINDOW_MINUTES);
        String expireDate = dateFormat.format(now.getTime());

        Map<String, String> params = new TreeMap<>();
        params.put("vnp_Version", ParkingConstants.VNP_VERSION);
        params.put("vnp_Command", ParkingConstants.VNP_COMMAND);
        params.put("vnp_TmnCode", ParkingConstants.VNP_TMN_CODE);
        params.put("vnp_Amount", String.valueOf(amount * 100));
        params.put("vnp_CurrCode", ParkingConstants.VNP_CURR_CODE);
        params.put("vnp_TxnRef", txnRef);
        params.put("vnp_OrderInfo", orderInfo);
        params.put("vnp_OrderType", ParkingConstants.VNP_ORDER_TYPE);
        params.put("vnp_Locale", ParkingConstants.VNP_LOCALE);
        params.put("vnp_ReturnUrl", returnUrl);
        params.put("vnp_IpAddr", clientIp);
        params.put("vnp_CreateDate", createDate);
        params.put("vnp_ExpireDate", expireDate);
        params.put("vnp_BankCode", "NCB");

        String rawDataStr = buildQueryString(params, false);
        String queryStr = buildQueryString(params, true);
        String secureHash = hmacSHA512(ParkingConstants.VNP_HASH_SECRET, rawDataStr);
        return ParkingConstants.VNP_URL + "?" + queryStr + "&vnp_SecureHash=" + secureHash;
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

        String rawDataStr = buildQueryString(signParams, false);
        String expectedHash = hmacSHA512(ParkingConstants.VNP_HASH_SECRET, rawDataStr);
        return expectedHash.equalsIgnoreCase(receivedHash);
    }

    private static String buildQueryString(Map<String, String> params, boolean encodeKeys) throws Exception {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : params.entrySet()) {
            if (sb.length() > 0) sb.append('&');
            String key = encodeKeys ? urlEncode(entry.getKey()) : entry.getKey();
            sb.append(key).append('=').append(urlEncode(entry.getValue()));
        }
        return sb.toString();
    }

    private static String urlEncode(String value) throws Exception {
        return URLEncoder.encode(value, StandardCharsets.US_ASCII.toString());
    }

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
