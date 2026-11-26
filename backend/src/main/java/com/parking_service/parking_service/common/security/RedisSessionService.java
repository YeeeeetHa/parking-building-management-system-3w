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
 * Redis-backed opaque session token registry and live staff presence store.
 */
@Service
@RequiredArgsConstructor
public class RedisSessionService {

    private static final String STAFF_SESS_PREFIX = "sp:sess:staff:";
    private static final String STAFF_IDX_PREFIX = "sp:sess:staff:idx:";
    private static final String STAFF_ONLINE_ZSET = "sp:staff:online";
    private static final String CUST_SESS_PREFIX = "sp:sess:cust:";
    private static final String CUST_IDX_PREFIX = "sp:sess:cust:idx:";

    private final StringRedisTemplate redis;
    private final AppProperties appProperties;

    public record StaffSessionData(Integer staffId, String role) {
    }

    /* ── Staff Sessions ──────────────────────────────────────────── */

    public void saveStaffSession(Integer staffId, String role, String token) {
        if (staffId == null || token == null || token.isBlank()) {
            return;
        }
        Duration ttl = appProperties.getAuth().getSessionTtl();
        String normRole = role == null ? "STAFF" : role.trim().toUpperCase(Locale.ROOT);
        String key = STAFF_SESS_PREFIX + token;
        redis.opsForValue().set(key, staffId + ":" + normRole, ttl);
        String idxKey = STAFF_IDX_PREFIX + staffId;
        redis.opsForSet().add(idxKey, token);
        redis.expire(idxKey, ttl);
        double expiresAt = System.currentTimeMillis() + ttl.toMillis();
        redis.opsForZSet().add(STAFF_ONLINE_ZSET, String.valueOf(staffId), expiresAt);
    }

    public StaffSessionData getStaffSession(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        String value = redis.opsForValue().get(STAFF_SESS_PREFIX + token);
        if (value == null || value.isBlank()) {
            return null;
        }
        int sep = value.indexOf(':');
        if (sep <= 0) {
            return null;
        }
        try {
            Integer staffId = Integer.valueOf(value.substring(0, sep));
            String role = value.substring(sep + 1);
            return new StaffSessionData(staffId, role);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    public void touchStaffSession(String token, Integer staffId) {
        if (token == null || token.isBlank()) {
            return;
        }
        Duration ttl = appProperties.getAuth().getSessionTtl();
        redis.expire(STAFF_SESS_PREFIX + token, ttl);
        if (staffId != null) {
            redis.expire(STAFF_IDX_PREFIX + staffId, ttl);
            double expiresAt = System.currentTimeMillis() + ttl.toMillis();
            redis.opsForZSet().add(STAFF_ONLINE_ZSET, String.valueOf(staffId), expiresAt);
        }
    }

    public void invalidateStaffSession(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        StaffSessionData existing = getStaffSession(token);
        redis.delete(STAFF_SESS_PREFIX + token);
        if (existing != null) {
            String idxKey = STAFF_IDX_PREFIX + existing.staffId();
            redis.opsForSet().remove(idxKey, token);
            Long remaining = redis.opsForSet().size(idxKey);
            if (remaining == null || remaining <= 0) {
                redis.opsForZSet().remove(STAFF_ONLINE_ZSET, String.valueOf(existing.staffId()));
            }
        }
    }

    public void revokeAllStaffSessions(Integer staffId) {
        if (staffId == null) {
            return;
        }
        String idxKey = STAFF_IDX_PREFIX + staffId;
        Set<String> tokens = redis.opsForSet().members(idxKey);
        if (tokens != null && !tokens.isEmpty()) {
            for (String token : tokens) {
                redis.delete(STAFF_SESS_PREFIX + token);
            }
        }
        redis.delete(idxKey);
        redis.opsForZSet().remove(STAFF_ONLINE_ZSET, String.valueOf(staffId));
    }

    public boolean isStaffOnline(int staffId) {
        pruneExpiredOnlineStaff();
        Double score = redis.opsForZSet().score(STAFF_ONLINE_ZSET, String.valueOf(staffId));
        return score != null && score > System.currentTimeMillis();
    }

    public Set<Integer> getOnlineStaffIds() {
        pruneExpiredOnlineStaff();
        Set<String> members = redis.opsForZSet().rangeByScore(
                STAFF_ONLINE_ZSET, System.currentTimeMillis(), Double.POSITIVE_INFINITY);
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

    private void pruneExpiredOnlineStaff() {
        redis.opsForZSet().removeRangeByScore(STAFF_ONLINE_ZSET, 0, System.currentTimeMillis());
    }

    /* ── Customer Sessions ───────────────────────────────────────── */

    public void saveCustomerSession(Integer customerId, String token) {
        if (customerId == null || token == null || token.isBlank()) {
            return;
        }
        Duration ttl = appProperties.getAuth().getSessionTtl();
        redis.opsForValue().set(CUST_SESS_PREFIX + token, String.valueOf(customerId), ttl);
        String idxKey = CUST_IDX_PREFIX + customerId;
        redis.opsForSet().add(idxKey, token);
        redis.expire(idxKey, ttl);
    }

    public Integer getCustomerIdByToken(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        String val = redis.opsForValue().get(CUST_SESS_PREFIX + token);
        if (val == null || val.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(val.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    public void touchCustomerSession(String token, Integer customerId) {
        if (token == null || token.isBlank()) {
            return;
        }
        Duration ttl = appProperties.getAuth().getSessionTtl();
        redis.expire(CUST_SESS_PREFIX + token, ttl);
        if (customerId != null) {
            redis.expire(CUST_IDX_PREFIX + customerId, ttl);
        }
    }

    public void invalidateCustomerSession(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        Integer customerId = getCustomerIdByToken(token);
        redis.delete(CUST_SESS_PREFIX + token);
        if (customerId != null) {
            redis.opsForSet().remove(CUST_IDX_PREFIX + customerId, token);
        }
    }

    public void revokeAllCustomerSessions(Integer customerId) {
        if (customerId == null) {
            return;
        }
        String idxKey = CUST_IDX_PREFIX + customerId;
        Set<String> tokens = redis.opsForSet().members(idxKey);
        if (tokens != null && !tokens.isEmpty()) {
            for (String token : tokens) {
                redis.delete(CUST_SESS_PREFIX + token);
            }
        }
        redis.delete(idxKey);
    }
}
