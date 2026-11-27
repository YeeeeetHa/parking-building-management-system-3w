package com.parking_service.parking_service.common.security;

import com.parking_service.parking_service.common.config.AppProperties;
import java.time.Duration;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

/**
 * Unified Redis-backed opaque session token registry and live presence store for {@code account}.
 */
@Service
@RequiredArgsConstructor
public class RedisSessionService {

    private static final String ACC_SESS_PREFIX = "sp:sess:acc:";
    private static final String ACC_IDX_PREFIX = "sp:sess:acc:idx:";
    private static final String ACC_ONLINE_ZSET = "sp:acc:online";

    private final StringRedisTemplate redis;
    private final AppProperties appProperties;

    public record AccountSessionData(Integer accountId, String accountType) {
    }

    public void saveSession(Integer accountId, String accountType, String token) {
        if (accountId == null || token == null || token.isBlank()) {
            return;
        }
        Duration ttl = appProperties.getAuth().getSessionTtl();
        String normType = accountType == null ? "CUSTOMER" : accountType.trim().toUpperCase(Locale.ROOT);
        redis.opsForValue().set(ACC_SESS_PREFIX + token, accountId + ":" + normType, ttl);
        String idxKey = ACC_IDX_PREFIX + accountId;
        redis.opsForSet().add(idxKey, token);
        redis.expire(idxKey, ttl);
        double expiresAt = System.currentTimeMillis() + ttl.toMillis();
        redis.opsForZSet().add(ACC_ONLINE_ZSET, String.valueOf(accountId), expiresAt);
    }

    public AccountSessionData getSession(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        String value = redis.opsForValue().get(ACC_SESS_PREFIX + token);
        if (value == null || value.isBlank()) {
            return null;
        }
        int sep = value.indexOf(':');
        if (sep <= 0) {
            return null;
        }
        try {
            Integer accountId = Integer.valueOf(value.substring(0, sep));
            String accountType = value.substring(sep + 1).trim().toUpperCase(Locale.ROOT);
            return new AccountSessionData(accountId, accountType);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    public void touchSession(String token, Integer accountId) {
        if (token == null || token.isBlank()) {
            return;
        }
        Duration ttl = appProperties.getAuth().getSessionTtl();
        redis.expire(ACC_SESS_PREFIX + token, ttl);
        if (accountId != null) {
            redis.expire(ACC_IDX_PREFIX + accountId, ttl);
            double expiresAt = System.currentTimeMillis() + ttl.toMillis();
            redis.opsForZSet().add(ACC_ONLINE_ZSET, String.valueOf(accountId), expiresAt);
        }
    }

    public void invalidateSession(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        AccountSessionData existing = getSession(token);
        redis.delete(ACC_SESS_PREFIX + token);
        if (existing != null) {
            String idxKey = ACC_IDX_PREFIX + existing.accountId();
            redis.opsForSet().remove(idxKey, token);
            Long remaining = redis.opsForSet().size(idxKey);
            if (remaining == null || remaining <= 0) {
                redis.opsForZSet().remove(ACC_ONLINE_ZSET, String.valueOf(existing.accountId()));
            }
        }
    }

    public void revokeAllSessions(Integer accountId) {
        if (accountId == null) {
            return;
        }
        String idxKey = ACC_IDX_PREFIX + accountId;
        Set<String> tokens = redis.opsForSet().members(idxKey);
        if (tokens != null && !tokens.isEmpty()) {
            for (String token : tokens) {
                redis.delete(ACC_SESS_PREFIX + token);
            }
        }
        redis.delete(idxKey);
        redis.opsForZSet().remove(ACC_ONLINE_ZSET, String.valueOf(accountId));
    }

    public boolean isOnline(int accountId) {
        pruneExpiredOnline();
        Double score = redis.opsForZSet().score(ACC_ONLINE_ZSET, String.valueOf(accountId));
        return score != null && score > System.currentTimeMillis();
    }

    public Set<Integer> getOnlineAccountIds() {
        pruneExpiredOnline();
        Set<String> members = redis.opsForZSet().rangeByScore(
                ACC_ONLINE_ZSET, System.currentTimeMillis(), Double.POSITIVE_INFINITY);
        Set<Integer> ids = new HashSet<>();
        if (members != null) {
            for (String member : members) {
                try {
                    ids.add(Integer.valueOf(member.trim()));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return ids;
    }

    private void pruneExpiredOnline() {
        redis.opsForZSet().removeRangeByScore(ACC_ONLINE_ZSET, 0, System.currentTimeMillis());
    }
}
