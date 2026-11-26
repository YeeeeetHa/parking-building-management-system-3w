package com.parking_service.parking_service.common.security;

import com.parking_service.parking_service.common.config.AppProperties;
import java.time.Duration;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

/**
 * Redis-backed single-use OTP, OAuth nonce, and password reset token store.
 */
@Service
@RequiredArgsConstructor
public class RedisOtpService {

    public enum VerifyResult {
        VALID,
        INVALID
    }

    private static final String OTP_PREFIX = "sp:otp:";
    private static final String NONCE_PREFIX = "sp:oauth:nonce:";
    private static final String RESET_PREFIX = "sp:reset:";

    private final StringRedisTemplate redis;
    private final AppProperties appProperties;

    public void storeOtp(String scope, String key, String otp) {
        storeOtp(scope, key, otp, appProperties.getAuth().getOtpTtl());
    }

    public void storeOtp(String scope, String key, String otp, Duration ttl) {
        redis.opsForValue().set(otpKey(scope, key), otp, ttl);
    }

    public VerifyResult verifyAndConsumeOtp(String scope, String key, String otp) {
        if (key == null || otp == null) {
            return VerifyResult.INVALID;
        }
        String redisKey = otpKey(scope, key);
        String stored = redis.opsForValue().get(redisKey);
        if (stored == null || !stored.equals(otp.trim())) {
            return VerifyResult.INVALID;
        }
        redis.delete(redisKey);
        return VerifyResult.VALID;
    }

    public void storeNonce(String nonce) {
        redis.opsForValue().set(NONCE_PREFIX + nonce.trim(), "valid", appProperties.getAuth().getNonceTtl());
    }

    public boolean consumeNonce(String nonce) {
        if (nonce == null || nonce.trim().isEmpty()) {
            return false;
        }
        String value = redis.opsForValue().getAndDelete(NONCE_PREFIX + nonce.trim());
        return "valid".equals(value);
    }

    public void storeResetToken(String scope, String email, String resetToken) {
        redis.opsForValue().set(
                resetKey(scope, email),
                resetToken,
                appProperties.getAuth().getResetTokenTtl());
    }

    public boolean verifyResetToken(String scope, String email, String token) {
        if (email == null || token == null) {
            return false;
        }
        String stored = redis.opsForValue().get(resetKey(scope, email));
        return stored != null && stored.equals(token.trim());
    }

    public void invalidateResetToken(String scope, String email) {
        if (email != null) {
            redis.delete(resetKey(scope, email));
        }
    }

    private String otpKey(String scope, String key) {
        return OTP_PREFIX + scope + ":" + key.trim().toLowerCase(Locale.ROOT);
    }

    private String resetKey(String scope, String email) {
        return RESET_PREFIX + scope + ":" + email.trim().toLowerCase(Locale.ROOT);
    }
}
