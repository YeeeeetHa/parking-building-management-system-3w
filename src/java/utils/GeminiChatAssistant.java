package utils;

import constants.ParkingConstants;
import dao.FloorJpaController;
import dao.MonthlyPassPlanJpaController;
import dao.ParkingareaJpaController;
import dao.PaymentmethodJpaController;
import dao.PricingrulesJpaController;
import dao.SystemConfigJpaController;
import dao.VehicletypeJpaController;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * GeminiChatAssistant — powers the Parking Assistant chatbox on the customer
 * facing pages.
 *
 * It is intentionally constrained to SmartParking customer-facing content only.
 * If the Gemini API key is not configured, or if the API call fails, it falls
 * back to deterministic local rules (see {@link #answerLocally}) so the
 * assistant always responds.
 */
public class GeminiChatAssistant {

    private static final String GEMINI_MODEL = ParkingConstants.GEMINI_MODEL;

    private final VehicletypeJpaController vehicleTypeDao;
    private final PricingrulesJpaController pricingRuleDao;
    private final FloorJpaController floorDao;
    private final ParkingareaJpaController areaDao;
    private final MonthlyPassPlanJpaController passPlanDao;
    private final PaymentmethodJpaController paymentMethodDao;
    private final SystemConfigJpaController configDao;

    public GeminiChatAssistant() {
        this.vehicleTypeDao = JpaFactory.getVehicletypeController();
        this.pricingRuleDao = JpaFactory.getPricingrulesController();
        this.floorDao = JpaFactory.getFloorController();
        this.areaDao = JpaFactory.getParkingareaController();
        this.passPlanDao = JpaFactory.getMonthlyPassPlanController();
        this.paymentMethodDao = JpaFactory.getPaymentmethodController();
        this.configDao = JpaFactory.getSystemConfigController();
    }

    /**
     * Answers a customer's question through the Parking Assistant chatbox.
     * If a Gemini API key is available, the question is sent to the Gemini
     * model; otherwise, or if the API call fails, the answer is produced
     * locally from a set of keyword-based rules.
     *
     * @param customerQuestion the question typed by the customer
     * @param pageKey          an identifier for the page the customer is on
     *                         (e.g. "track", "feedback"), used to tailor the
     *                         local response
     * @return a plain-text answer suitable for displaying in the chatbox
     * @throws Exception if an unrecoverable error occurs
     */
    public String answerQuestion(String customerQuestion, String pageKey) throws Exception {
        String question = customerQuestion == null ? "" : customerQuestion.trim();
        if (question.isEmpty()) {
            return AIChatboxContent.EMPTY_QUESTION;
        }

        String apiKey = readGeminiApiKey();
        if (apiKey == null || apiKey.trim().isEmpty()) {
            return answerLocally(question, pageKey);
        }

        try {
            String knowledgeBase = AIChatboxContent.buildDynamicKnowledgeBase(
                    vehicleTypeDao, pricingRuleDao, floorDao, areaDao,
                    passPlanDao, paymentMethodDao, configDao);
            String prompt = buildPrompt(question, pageKey, knowledgeBase);
            String responseJson = callGemini(apiKey, prompt);
            String answer = extractGeminiText(responseJson);
            if (answer != null && !answer.trim().isEmpty()) {
                return answer.trim();
            }
        } catch (Throwable ignored) {
            System.err.println("[GeminiChat] Gemini call failed — falling back to local answer. "
                    + ignored.getClass().getSimpleName() + ": " + ignored.getMessage());
        }

        return answerLocally(question, pageKey);
    }

    /**
     * Produces an answer using local keyword-matching rules without calling the
     * Gemini API. This is both a fallback when the API key is missing and a
     * fast path for common questions.
     *
     * @param question the normalized customer question
     * @param pageKey  the page the customer is currently on
     * @return a plain-text answer
     */
    private String answerLocally(String question, String pageKey) {
        String normalized = question.toLowerCase(Locale.ENGLISH);

        if (containsAny(normalized,
                "track", "view my booking", "view booking", "my bookings",
                "booking status", "my slot", "find booking", "xem booking",
                "xem dat", "xem đặt", "trang thai", "trạng thái", "theo doi", "theo dõi")) {
            return AIChatboxContent.ANSWER_TRACKING;
        }

        if (containsAny(normalized, "cancel", "refund", "huy", "hủy", "hoan tien", "hoàn tiền")) {
            return AIChatboxContent.ANSWER_CANCEL_REFUND;
        }

        if (containsAny(normalized,
                "price", "pricing", "rate", "cost", "fee", "how much",
                "gia", "giá", "phi", "phí")) {
            return AIChatboxContent.ANSWER_PRICING;
        }

        if (containsAny(normalized,
                "monthly", "monthly pass", "month pass", "subscription", "subscribe",
                "long term", "my passes", "my pass",
                "hang thang", "hàng tháng", "the thang", "thẻ tháng", "dai han", "dài hạn")) {
            return AIChatboxContent.ANSWER_MONTHLY_PASS;
        }

        if (containsAny(normalized,
                "payment", "pay", "cash", "vnpay", "charged", "receipt",
                "thanh toan", "thanh toán", "hoa don", "hóa đơn")) {
            return AIChatboxContent.ANSWER_PAYMENT;
        }

        if (containsAny(normalized,
                "issue", "problem", "feedback", "complaint", "report",
                "su co", "sự cố", "phan hoi", "phản hồi", "khieu nai", "khiếu nại")) {
            return AIChatboxContent.ANSWER_ISSUE;
        }

        if (containsAny(normalized,
                "account", "register", "sign up", "login", "sign in", "password", "profile",
                "tai khoan", "tài khoản", "dang ky", "đăng ký", "dang nhap", "đăng nhập", "mat khau", "mật khẩu")) {
            return AIChatboxContent.ANSWER_ACCOUNT;
        }

        if (containsAny(normalized,
                "slot", "space", "zone", "available", "availability", "parking place",
                "floor", "tang", "tầng", "lau", "lầu",
                "cho trong", "chỗ trống", "vi tri", "vị trí", "khu do", "khu đỗ")) {
            return AIChatboxContent.ANSWER_SLOTS_ZONES;
        }

        if (containsAny(normalized,
                "book", "reserve", "reservation", "booking", "dat cho", "đặt chỗ", "dat xe", "đặt xe")) {
            return AIChatboxContent.ANSWER_BOOKING;
        }

        if (containsAny(normalized,
                "motorbike", "sedan", "suv", "vehicle", "car", "xe may", "xe máy", "o to", "ô tô")) {
            return AIChatboxContent.ANSWER_VEHICLE_TYPES;
        }

        if (containsAny(normalized,
                "grace", "overstay", "overtime", "late", "penalty", "overdue", "extend",
                "gia han", "gia hạn", "tre", "trễ", "phat", "phạt", "qua gio", "quá giờ")) {
            return AIChatboxContent.ANSWER_GRACE_OVERSTAY;
        }

        if (containsAny(normalized,
                "qr", "scan", "check in", "check out", "check-in", "check-out",
                "walk in", "walk-in", "entry", "exit", "gate",
                "quet", "quét", "vao", "vào", "ra")) {
            return AIChatboxContent.ANSWER_QR_CHECKIN;
        }

        if (containsAny(normalized,
                "privacy", "private", "personal information", "personal data",
                "data protection", "what data", "information we collect",
                "bao mat", "bảo mật", "rieng tu", "riêng tư",
                "thong tin ca nhan", "thông tin cá nhân")) {
            return AIChatboxContent.buildPrivacyPolicyAnswer(configDao);
        }

        if (containsAny(normalized,
                "terms of service", "term of service", "service terms",
                "terms and conditions", "terms & conditions", "terms &amp; conditions",
                "acceptable use", "eligibility", "acceptance", "rules", "rule",
                "dieu khoan", "điều khoản", "quy dinh", "quy định")) {
            return AIChatboxContent.ANSWER_TERMS_OF_SERVICE;
        }

        if (containsAny(normalized, "hello", "hi", "hey", "help", "xin chao", "xin chào", "tro giup", "trợ giúp")) {
            return AIChatboxContent.ANSWER_GREETING;
        }

        if (isParkingRelated(normalized) || "track".equalsIgnoreCase(pageKey)
                || "feedback".equalsIgnoreCase(pageKey)) {
            return AIChatboxContent.ANSWER_PARKING_RELATED_FALLBACK;
        }

        return AIChatboxContent.ANSWER_NON_PARKING_FALLBACK;
    }

    /**
     * Checks whether the input text contains any parking-related keywords,
     * used to determine if a local fallback answer should be given.
     *
     * @param value the text to check
     * @return true if the text mentions parking concepts
     */
    private boolean isParkingRelated(String value) {
        return containsAny(value, "parking", "smartparking", "driver", "arrival", "departure",
                "license plate", "qr", "check in", "check out", "check-in", "check-out",
                "walk in", "walk-in", "monthly", "pass", "floor", "grace", "overstay");
    }

    /**
     * Checks whether the input string contains at least one of the given
     * keywords.
     *
     * @param value    the string to search in
     * @param keywords the keywords to look for
     * @return true if at least one keyword is found
     */
    private boolean containsAny(String value, String... keywords) {
        if (value == null || keywords == null) {
            return false;
        }
        for (String keyword : keywords) {
            if (keyword != null && value.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Reads the Gemini API key. Checks the {@link ParkingConstants#GEMINI_API_KEY}
     * constant first, then the {@code GEMINI_API_KEY} environment variable, and
     * finally the system property of the same name.
     *
     * @return the API key, or null if not configured
     */
    private String readGeminiApiKey() {
        return ParkingConstants.resolveGeminiApiKey();
    }

    /**
     * Builds the system prompt sent to the Gemini model. It includes a
     * knowledge base of SmartParking features and strict instructions to stay
     * on topic.
     *
     * @param question the customer's question
     * @param pageKey  the current page identifier
     * @return the full prompt string
     */
    private String buildPrompt(String question, String pageKey, String knowledgeBase) {
        return AIChatboxContent.buildGeminiPrompt(question, pageKey, knowledgeBase);
    }

    /**
     * Calls the Gemini generateContent REST API with the given prompt.
     *
     * @param apiKey the Gemini API key
     * @param prompt the text prompt to send
     * @return the raw JSON response body from the API
     * @throws Exception if the HTTP call fails or returns an error status
     */
    private String callGemini(String apiKey, String prompt) throws Exception {
        String endpoint = "https://generativelanguage.googleapis.com/v1beta/models/"
                + GEMINI_MODEL + ":generateContent?key=" + apiKey;

        HttpURLConnection connection = null;
        OutputStream output = null;
        InputStream input = null;
        BufferedReader reader = null;

        try {
            connection = (HttpURLConnection) new URL(endpoint).openConnection();
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            connection.setDoOutput(true);
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(10000);

            String payload = "{\"contents\":[{\"parts\":[{\"text\":\""
                    + escapeJson(prompt)
                    + "\"}]}]}";

            output = connection.getOutputStream();
            output.write(payload.getBytes(StandardCharsets.UTF_8));
            output.flush();

            int status = connection.getResponseCode();
            input = status >= 200 && status < 300
                    ? connection.getInputStream()
                    : connection.getErrorStream();

            if (input == null) {
                return null;
            }

            reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
            StringBuilder response = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                response.append(line);
            }

            if (status < 200 || status >= 300) {
                return null;
            }

            return response.toString();
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (Exception ignored) {
                }
            }
            if (input != null) {
                try {
                    input.close();
                } catch (Exception ignored) {
                }
            }
            if (output != null) {
                try {
                    output.close();
                } catch (Exception ignored) {
                }
            }
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    /**
     * Extracts the {@code text} field from a Gemini API JSON response using a
     * regex pattern that handles all standard JSON escape sequences.
     *
     * @param responseJson the raw JSON response from Gemini
     * @return the extracted text, or null if no text field was found
     */
    private String extractGeminiText(String responseJson) {
        if (responseJson == null || responseJson.isEmpty()) {
            return null;
        }

        // \\. matches any JSON escape: \n \t \r \" \\ \/ \b \f \XXXX
        Pattern p = Pattern.compile("\"text\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");
        Matcher m = p.matcher(responseJson);
        if (m.find()) {
            return unescapeJson(m.group(1));
        }
        return null;
    }

    /**
     * Unescapes common JSON escape sequences in a string.
     *
     * @param value the escaped JSON string
     * @return the unescaped string
     */
    private String unescapeJson(String value) {
        if (value == null) {
            return null;
        }

        StringBuilder decoded = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char current = value.charAt(i);
            if (current != '\\' || i + 1 >= value.length()) {
                decoded.append(current);
                continue;
            }

            char escaped = value.charAt(++i);
            switch (escaped) {
                case 'n': decoded.append('\n'); break;
                case 'r': decoded.append('\r'); break;
                case 't': decoded.append('\t'); break;
                case 'b': decoded.append('\b'); break;
                case 'f': decoded.append('\f'); break;
                case '"': decoded.append('"'); break;
                case '/': decoded.append('/'); break;
                case '\\': decoded.append('\\'); break;
                case 'u':
                    if (i + 4 < value.length()) {
                        String hex = value.substring(i + 1, i + 5);
                        try {
                            decoded.append((char) Integer.parseInt(hex, 16));
                            i += 4;
                            break;
                        } catch (NumberFormatException ignored) {
                        }
                    }
                    decoded.append('u');
                    break;
                default: decoded.append(escaped);
            }
        }
        return decoded.toString();
    }

    /**
     * Escapes a string for safe inclusion inside a JSON string value.
     *
     * @param value the raw string to escape
     * @return the escaped string, or an empty string if the input is null
     */
    private String escapeJson(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }
}
