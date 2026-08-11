package utils;

import dao.SystemConfigJpaController;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe sliding window rate limiter for booking and payment requests.
 * Evaluates request limits per IP address and customer identifiers (email/phone).
 */
public final class RateLimiter {

    private static final RateLimiter INSTANCE = new RateLimiter();

    private final ConcurrentHashMap<String, List<Long>> ipRequestTimestamps = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, List<Long>> customerRequestTimestamps = new ConcurrentHashMap<>();

    // Cached configurations with default fallbacks
    private int ipMaxRequests = 60;
    private int customerMaxRequests = 20;
    private long ipWindowMillis = 60_000L;
    private long customerWindowMillis = 60_000L;
    private long lastConfigFetchTime = 0L;
    private static final long CONFIG_CACHE_DURATION_MILLIS = 10_000L; // 10 seconds

    private RateLimiter() {}

    public static RateLimiter getInstance() {
        return INSTANCE;
    }

    private synchronized void refreshConfigIfNeeded() {
        long now = System.currentTimeMillis();
        if (now - lastConfigFetchTime < CONFIG_CACHE_DURATION_MILLIS) {
            return;
        }
        try {
            SystemConfigJpaController configDao = JpaFactory.getSystemConfigController();
            
            String ipMaxStr = configDao.getValue("RATE_LIMIT_IP_MAX");
            if (ipMaxStr != null) {
                ipMaxRequests = Math.max(1, Integer.parseInt(ipMaxStr.trim()));
            }
            
            String customerMaxStr = configDao.getValue("RATE_LIMIT_CUSTOMER_MAX");
            if (customerMaxStr != null) {
                customerMaxRequests = Math.max(1, Integer.parseInt(customerMaxStr.trim()));
            }
            
            String ipWindowStr = configDao.getValue("RATE_LIMIT_IP_WINDOW_SECONDS");
            if (ipWindowStr != null) {
                ipWindowMillis = Math.max(1, Long.parseLong(ipWindowStr.trim())) * 1000L;
            } else {
                ipWindowMillis = 60_000L;
            }

            String customerWindowStr = configDao.getValue("RATE_LIMIT_CUSTOMER_WINDOW_SECONDS");
            if (customerWindowStr != null) {
                customerWindowMillis = Math.max(1, Long.parseLong(customerWindowStr.trim())) * 1000L;
            } else {
                customerWindowMillis = 60_000L;
            }

            lastConfigFetchTime = now;
        } catch (Exception e) {
            // Silently swallow and enforce previous configuration or defaults to avoid crashing APIs
            lastConfigFetchTime = now;
        }
    }

    /**
     * Checks if a request should be rate-limited.
     *
     * @param ip the client's IP address
     * @param email the customer's email address
     * @param phone the customer's phone number
     * @return true if the rate limit is exceeded
     */
    public boolean isRateLimited(String ip, String email, String phone) {
        refreshConfigIfNeeded();
        long now = System.currentTimeMillis();

        // 1. Validate IP rate limit
        if (ip != null && !ip.trim().isEmpty()) {
            if (isKeyLimited(ipRequestTimestamps, ip.trim(), ipMaxRequests, ipWindowMillis, now)) {
                return true;
            }
        }

        // 2. Validate customer identifiers (email and phone)
        if (email != null && !email.trim().isEmpty()) {
            if (isKeyLimited(customerRequestTimestamps, "email:" + email.trim().toLowerCase(), customerMaxRequests, customerWindowMillis, now)) {
                return true;
            }
        }
        if (phone != null && !phone.trim().isEmpty()) {
            if (isKeyLimited(customerRequestTimestamps, "phone:" + phone.trim(), customerMaxRequests, customerWindowMillis, now)) {
                return true;
            }
        }

        return false;
    }

    private boolean isKeyLimited(ConcurrentHashMap<String, List<Long>> map, String key, int maxRequests, long windowMillis, long now) {
        List<Long> timestamps = map.computeIfAbsent(key, k -> Collections.synchronizedList(new ArrayList<Long>()));
        synchronized (timestamps) {
            long cutoff = now - windowMillis;
            // Clean up old entries
            timestamps.removeIf(t -> t < cutoff);

            if (timestamps.size() >= maxRequests) {
                return true;
            }
            timestamps.add(now);
            return false;
        }
    }
}
