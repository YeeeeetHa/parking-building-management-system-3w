package com.parking_service.parking_service.common.web;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Helper builders preserving legacy {@code JsonResponse} envelope shapes.
 */
public final class ApiResponses {

    public static final DateTimeFormatter DIR_DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    public static final DateTimeFormatter UTC_ISO_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'");

    private ApiResponses() {
    }

    public static Map<String, Object> ok(Object... kv) {
        return envelope(true, kv);
    }

    public static Map<String, Object> envelope(boolean success, Object... kv) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", success);
        putPairs(body, kv);
        return body;
    }

    public static Map<String, Object> obj(Object... kv) {
        Map<String, Object> map = new LinkedHashMap<>();
        putPairs(map, kv);
        return map;
    }

    public static String str(String value) {
        return value == null ? "" : value;
    }

    public static String fmtDirDate(LocalDateTime dateTime) {
        return dateTime == null ? "" : DIR_DATE_FORMAT.format(dateTime);
    }

    public static String fmtUtcIso(LocalDateTime dateTime) {
        return dateTime == null ? "" : UTC_ISO_FORMAT.format(dateTime.atOffset(ZoneOffset.UTC));
    }

    private static void putPairs(Map<String, Object> map, Object... kv) {
        if (kv == null || kv.length == 0) {
            return;
        }
        if (kv.length % 2 != 0) {
            throw new IllegalArgumentException("Key-value pairs must have even length.");
        }
        for (int i = 0; i < kv.length; i += 2) {
            if (!(kv[i] instanceof String key)) {
                throw new IllegalArgumentException("JSON key at index " + i + " must be a String.");
            }
            map.put(key, kv[i + 1]);
        }
    }
}
