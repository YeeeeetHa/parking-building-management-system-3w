package com.parking_service.parking_service.parkingplot;

import com.parking_service.parking_service.common.security.RedisRateLimiter;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.parkingplot.dto.GeocodeResult;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Nominatim geocoding proxy with Redis 24-hour caching and rate limiting.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GeocodingService {

    private static final Duration CACHE_TTL = Duration.ofHours(24);
    private static final String CACHE_FWD_PREFIX = "sp:geo:fwd:";
    private static final String CACHE_REV_PREFIX = "sp:geo:rev:";

    private final StringRedisTemplate redis;
    private final RedisRateLimiter rateLimiter;
    private final ObjectMapper objectMapper;
    private volatile HttpClient httpClient;

    public List<GeocodeResult> forwardGeocode(String queryRaw, String clientIp) {
        if (rateLimiter.isRateLimited(clientIp, null)) {
            throw ApiException.withErrorKey(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMIT_EXCEEDED",
                    "Too many geocoding requests. Please wait a moment.");
        }
        String q = queryRaw == null ? "" : queryRaw.trim();
        if (q.length() < 3 || q.length() > 200) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Address query q must be between 3 and 200 characters.");
        }

        String cacheKey = CACHE_FWD_PREFIX + sha256(q.toLowerCase(Locale.ROOT));
        String cached = safeRedisGet(cacheKey);
        if (cached != null) {
            try {
                GeocodeResult[] arr = objectMapper.readValue(cached, GeocodeResult[].class);
                return List.of(arr);
            } catch (Exception ignored) {
            }
        }

        String url = "https://nominatim.openstreetmap.org/search?format=jsonv2&addressdetails=1&limit=5&q="
                + URLEncoder.encode(q, StandardCharsets.UTF_8);
        String body = fetchJson(url);

        try {
            JsonNode root = objectMapper.readTree(body);
            List<GeocodeResult> results = new ArrayList<>();
            if (root != null && root.isArray()) {
                for (JsonNode node : root) {
                    GeocodeResult parsed = toResult(node);
                    if (parsed != null) {
                        results.add(parsed);
                    }
                }
            }
            safeRedisSet(cacheKey, objectMapper.writeValueAsString(results));
            return results;
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Failed to parse Nominatim search response", ex);
            throw ApiException.withErrorKey(HttpStatus.SERVICE_UNAVAILABLE, "GEOCODER_UNAVAILABLE",
                    "Geocoding service is temporarily unavailable.");
        }
    }

    public GeocodeResult reverseGeocode(BigDecimal lat, BigDecimal lng, String clientIp) {
        if (rateLimiter.isRateLimited(clientIp, null)) {
            throw ApiException.withErrorKey(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMIT_EXCEEDED",
                    "Too many geocoding requests. Please wait a moment.");
        }
        if (lat == null || lng == null
                || lat.compareTo(new BigDecimal("-90")) < 0 || lat.compareTo(new BigDecimal("90")) > 0
                || lng.compareTo(new BigDecimal("-180")) < 0 || lng.compareTo(new BigDecimal("180")) > 0) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Valid latitude [-90..90] and longitude [-180..180] are required.");
        }

        BigDecimal sLat = lat.setScale(6, RoundingMode.HALF_UP);
        BigDecimal sLng = lng.setScale(6, RoundingMode.HALF_UP);
        String cacheKey = CACHE_REV_PREFIX + sLat.toPlainString() + ":" + sLng.toPlainString();
        String cached = safeRedisGet(cacheKey);
        if (cached != null) {
            try {
                return objectMapper.readValue(cached, GeocodeResult.class);
            } catch (Exception ignored) {
            }
        }

        String url = "https://nominatim.openstreetmap.org/reverse?format=jsonv2&addressdetails=1&lat="
                + sLat.toPlainString() + "&lon=" + sLng.toPlainString();
        String body = fetchJson(url);

        try {
            JsonNode node = objectMapper.readTree(body);
            GeocodeResult result = toResult(node);
            if (result == null) {
                result = new GeocodeResult(
                        sLat.toPlainString() + ", " + sLng.toPlainString(),
                        "", "", "", sLat, sLng);
            }
            safeRedisSet(cacheKey, objectMapper.writeValueAsString(result));
            return result;
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Failed to parse Nominatim reverse response", ex);
            throw ApiException.withErrorKey(HttpStatus.SERVICE_UNAVAILABLE, "GEOCODER_UNAVAILABLE",
                    "Geocoding service is temporarily unavailable.");
        }
    }

    private String fetchJson(String url) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(6))
                    .header("User-Agent", "SmartParking/1.0 (https://localhost)")
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpClient client = httpClient;
            if (client == null) {
                client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
                httpClient = client;
            }
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw ApiException.withErrorKey(HttpStatus.SERVICE_UNAVAILABLE, "GEOCODER_UNAVAILABLE",
                        "Geocoding service returned HTTP " + response.statusCode() + ".");
            }
            return response.body();
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Nominatim request failed: {}", ex.getMessage());
            throw ApiException.withErrorKey(HttpStatus.SERVICE_UNAVAILABLE, "GEOCODER_UNAVAILABLE",
                    "Geocoding service is temporarily unavailable.");
        }
    }

    private GeocodeResult toResult(JsonNode node) {
        if (node == null || !node.has("lat") || !node.has("lon")) {
            return null;
        }
        BigDecimal lat = new BigDecimal(node.path("lat").asString()).setScale(6, RoundingMode.HALF_UP);
        BigDecimal lng = new BigDecimal(node.path("lon").asString()).setScale(6, RoundingMode.HALF_UP);
        String displayName = node.path("display_name").asString("");
        JsonNode addr = node.path("address");
        String road = firstNonBlank(
                joinParts(addr.path("house_number").asString(""), addr.path("road").asString("")),
                addr.path("road").asString(""),
                displayName);
        String wardDistrict = firstNonBlank(
                joinParts(addr.path("suburb").asString(""), addr.path("city_district").asString("")),
                addr.path("quarter").asString(""),
                addr.path("county").asString(""));
        String city = firstNonBlank(
                addr.path("city").asString(""),
                addr.path("town").asString(""),
                addr.path("state").asString(""));
        return new GeocodeResult(displayName, road, wardDistrict, city, lat, lng);
    }

    private String safeRedisGet(String key) {
        try {
            return redis.opsForValue().get(key);
        } catch (Exception ignored) {
            return null;
        }
    }

    private void safeRedisSet(String key, String value) {
        try {
            redis.opsForValue().set(key, value, CACHE_TTL);
        } catch (Exception ignored) {
        }
    }

    private static String sha256(String input) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            return String.valueOf(input.hashCode());
        }
    }

    private static String joinParts(String a, String b) {
        String sa = a == null ? "" : a.trim();
        String sb = b == null ? "" : b.trim();
        if (sa.isEmpty()) {
            return sb;
        }
        if (sb.isEmpty()) {
            return sa;
        }
        return sa + " " + sb;
    }

    private static String firstNonBlank(String... values) {
        for (String val : values) {
            if (val != null && !val.trim().isEmpty()) {
                return val.trim();
            }
        }
        return "";
    }
}
