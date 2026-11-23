package utils;

import dao.SystemConfigJpaController;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe sliding window rate limiter for booking and payment requests.
 * Evaluates request limits per IP address and customer email.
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
            SystemConfigJpaController configDao = JpaFactory.get(SystemConfigJpaController.class);
            ipMaxRequests = readPositiveInt(configDao, "RATE_LIMIT_IP_MAX", ipMaxRequests);
            customerMaxRequests = readPositiveInt(configDao, "RATE_LIMIT_CUSTOMER_MAX", customerMaxRequests);
            ipWindowMillis = readWindowMillis(configDao, "RATE_LIMIT_IP_WINDOW_SECONDS", 60_000L);
            customerWindowMillis = readWindowMillis(configDao, "RATE_LIMIT_CUSTOMER_WINDOW_SECONDS", 60_000L);
        } catch (Exception ignored) {
            // Retain previous configuration or defaults to avoid crashing APIs.
        }
        lastConfigFetchTime = now;
    }

    private int readPositiveInt(SystemConfigJpaController configDao, String key, int current) {
        String raw = configDao.getValue(key);
        return raw != null ? Math.max(1, Integer.parseInt(raw.trim())) : current;
    }

    private long readWindowMillis(SystemConfigJpaController configDao, String key, long defaultMillis) {
        String raw = configDao.getValue(key);
        return raw != null ? Math.max(1L, Long.parseLong(raw.trim())) * 1000L : defaultMillis;
    }

    /**
     * Checks if a request should be rate-limited.
     *
     * @param ip the client's IP address
     * @param email the customer's email address
     * @return true if the rate limit is exceeded
     */
    public boolean isRateLimited(String ip, String email) {
        refreshConfigIfNeeded();
        long now = System.currentTimeMillis();

        if (!HelperUtils.blank(ip)
                && isKeyLimited(ipRequestTimestamps, ip.trim(), ipMaxRequests, ipWindowMillis, now)) {
            return true;
        }
        if (!HelperUtils.blank(email)
                && isKeyLimited(customerRequestTimestamps, "email:" + email.trim().toLowerCase(),
                        customerMaxRequests, customerWindowMillis, now)) {
            return true;
        }
        return false;
    }

    private boolean isKeyLimited(ConcurrentHashMap<String, List<Long>> map, String key, int maxRequests, long windowMillis, long now) {
        List<Long> timestamps = map.computeIfAbsent(key, k -> Collections.synchronizedList(new ArrayList<Long>()));
        synchronized (timestamps) {
            long cutoff = now - windowMillis;
            timestamps.removeIf(t -> t < cutoff);
            if (timestamps.size() >= maxRequests) {
                return true;
            }
            timestamps.add(now);
            return false;
        }
    }
}
