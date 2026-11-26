package com.parking_service.parking_service.common.security;

import com.parking_service.parking_service.systemconfig.SystemConfigService;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

/**
 * Atomic Redis Lua sliding-window rate limiter reading dynamic thresholds from {@link SystemConfigService}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RedisRateLimiter {

    private static final String LUA_SLIDING_WINDOW = """
            local key = KEYS[1]
            local now = tonumber(ARGV[1])
            local windowMs = tonumber(ARGV[2])
            local maxReq = tonumber(ARGV[3])
            local member = ARGV[4]
            redis.call('ZREMRANGEBYSCORE', key, 0, now - windowMs)
            local current = redis.call('ZCARD', key)
            if current >= maxReq then
                return 1
            end
            redis.call('ZADD', key, now, member)
            redis.call('PEXPIRE', key, windowMs)
            return 0
            """;

    private static final DefaultRedisScript<Long> RATE_LIMIT_SCRIPT =
            new DefaultRedisScript<>(LUA_SLIDING_WINDOW, Long.class);

    private final StringRedisTemplate redis;
    private final SystemConfigService configService;

    public boolean isRateLimited(String ip, String email) {
        int ipMax = configService.getIntValue("RATE_LIMIT_IP_MAX", 60, 1);
        long ipWindowMs = configService.getLongValue("RATE_LIMIT_IP_WINDOW_SECONDS", 60L, 1L) * 1000L;
        int custMax = configService.getIntValue("RATE_LIMIT_CUSTOMER_MAX", 20, 1);
        long custWindowMs = configService.getLongValue("RATE_LIMIT_CUSTOMER_WINDOW_SECONDS", 60L, 1L) * 1000L;

        try {
            if (ip != null && !ip.trim().isEmpty()
                    && checkKey("sp:rl:ip:" + ip.trim(), ipMax, ipWindowMs)) {
                return true;
            }
            if (email != null && !email.trim().isEmpty()
                    && checkKey("sp:rl:email:" + email.trim().toLowerCase(Locale.ROOT), custMax, custWindowMs)) {
                return true;
            }
        } catch (Exception ex) {
            log.warn("Rate limiter check bypassed due to Redis error: {}", ex.getMessage());
        }
        return false;
    }

    private boolean checkKey(String key, int maxRequests, long windowMs) {
        long now = System.currentTimeMillis();
        String member = now + ":" + UUID.randomUUID();
        Long limited = redis.execute(
                RATE_LIMIT_SCRIPT,
                List.of(key),
                String.valueOf(now),
                String.valueOf(windowMs),
                String.valueOf(maxRequests),
                member);
        return Long.valueOf(1L).equals(limited);
    }
}
