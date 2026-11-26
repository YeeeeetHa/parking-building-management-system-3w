package com.parking_service.parking_service.systemconfig;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cached system configuration service backed by {@code system_config}.
 */
@Service
@RequiredArgsConstructor
public class SystemConfigService {

    private static final long CACHE_TTL_MS = 60_000L;

    private final SystemConfigRepository repository;

    private volatile Map<String, String> cachedValues;
    private volatile long cacheTimestamp;

    public Map<String, String> getAllValues() {
        long now = System.currentTimeMillis();
        Map<String, String> cached = cachedValues;
        if (cached != null && (now - cacheTimestamp) < CACHE_TTL_MS) {
            return new LinkedHashMap<>(cached);
        }
        List<SystemConfig> rows = repository.findAllByOrderByConfigKeyAsc();
        Map<String, String> values = new LinkedHashMap<>();
        for (SystemConfig row : rows) {
            values.put(row.getConfigKey(), row.getConfigValue());
        }
        cachedValues = values;
        cacheTimestamp = now;
        return new LinkedHashMap<>(values);
    }

    public String getValue(String key) {
        if (key == null) {
            return null;
        }
        return getAllValues().get(key);
    }

    public int getIntValue(String key, int defaultValue, int minValue) {
        try {
            String raw = getValue(key);
            if (raw != null && !raw.trim().isEmpty()) {
                return Math.max(minValue, Integer.parseInt(raw.trim()));
            }
        } catch (NumberFormatException ignored) {
        }
        return defaultValue;
    }

    public long getLongValue(String key, long defaultValue, long minValue) {
        try {
            String raw = getValue(key);
            if (raw != null && !raw.trim().isEmpty()) {
                return Math.max(minValue, Long.parseLong(raw.trim()));
            }
        } catch (NumberFormatException ignored) {
        }
        return defaultValue;
    }

    @Transactional
    public void updateValue(String key, String value) {
        SystemConfig config = repository.findById(key)
                .orElseGet(() -> SystemConfig.builder().configKey(key).build());
        config.setConfigValue(value);
        config.setUpdatedAt(LocalDateTime.now());
        repository.save(config);
        invalidateCache();
    }

    public void invalidateCache() {
        cachedValues = null;
        cacheTimestamp = 0L;
    }

    public static boolean isSensitiveKey(String key) {
        if (key == null) {
            return true;
        }
        String normalized = key.toLowerCase(Locale.ROOT);
        return normalized.contains("password")
                || normalized.contains("secret")
                || normalized.contains("token")
                || normalized.contains("api_key")
                || normalized.contains("connection");
    }
}
