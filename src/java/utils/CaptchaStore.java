package utils;

import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lightweight, in-memory, session-free math CAPTCHA generator and validator.
 */
public final class CaptchaStore {

    private static final CaptchaStore INSTANCE = new CaptchaStore();
    private final ConcurrentHashMap<String, CaptchaSession> store = new ConcurrentHashMap<>();
    private final Random random = new Random();
    private static final long CAPTCHA_TTL_MILLIS = 5L * 60L * 1000L; // 5 minutes

    private CaptchaStore() {}

    public static CaptchaStore getInstance() {
        return INSTANCE;
    }

    /**
     * Generates a new random math CAPTCHA and registers its token.
     *
     * @return the token and question package
     */
    public CaptchaInfo generateCaptcha() {
        int a = random.nextInt(15) + 1;
        int b = random.nextInt(10) + 1;
        boolean isAddition = random.nextBoolean();

        String question;
        int answer;
        if (isAddition) {
            question = a + " + " + b + " = ?";
            answer = a + b;
        } else {
            int max = Math.max(a, b);
            int min = Math.min(a, b);
            question = max + " - " + min + " = ?";
            answer = max - min;
        }

        String token = java.util.UUID.randomUUID().toString();
        store.put(token, new CaptchaSession(String.valueOf(answer), System.currentTimeMillis() + CAPTCHA_TTL_MILLIS));
        
        cleanExpiredCaptchas();

        return new CaptchaInfo(token, question);
    }

    /**
     * Verifies the answer matching a token and voids the token.
     *
     * @param token the captcha validation token
     * @param answer the user's input answer
     * @return true if valid and matching
     */
    public boolean verifyCaptcha(String token, String answer) {
        if (token == null || answer == null) {
            return false;
        }
        CaptchaSession session = store.remove(token.trim());
        if (session == null) {
            return false;
        }
        if (session.expiresAt < System.currentTimeMillis()) {
            return false;
        }
        return session.answer.equals(answer.trim());
    }

    private void cleanExpiredCaptchas() {
        long now = System.currentTimeMillis();
        store.entrySet().removeIf(entry -> entry.getValue().expiresAt < now);
    }

    public static final class CaptchaInfo {
        private final String token;
        private final String question;

        public CaptchaInfo(String token, String question) {
            this.token = token;
            this.question = question;
        }

        public String getToken() { return token; }
        public String getQuestion() { return question; }
    }

    private static final class CaptchaSession {
        final String answer;
        final long expiresAt;

        CaptchaSession(String answer, long expiresAt) {
            this.answer = answer;
            this.expiresAt = expiresAt;
        }
    }
}
