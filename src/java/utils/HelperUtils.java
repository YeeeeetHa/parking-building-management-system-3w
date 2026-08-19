package utils;

import java.io.IOException;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.Date;

import javax.servlet.http.HttpServletResponse;

/**
 * Shared static utility methods used across all controllers.
 *
 * <p>Centralises duplicated helpers such as JSON escaping, string trimming,
 * parameter parsing, CORS header configuration, and standardised JSON error
 * responses so that every controller no longer needs its own copy.</p>
 *
 * @author SmartParking Team
 */
public final class HelperUtils {

    private HelperUtils() {
        // utility class — prevent instantiation
    }

    // ---------- JSON helpers ----------

    /**
     * Escapes a string for safe inclusion in a JSON string value.
     *
     * @param s the raw string, may be null
     * @return the JSON-escaped string, or an empty string if null
     */
    public static String escapeJson(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "\\r")
                .replace("\n", "\\n");
    }

    // ---------- String helpers ----------

    /**
     * Returns a null-safe trimmed version of the input.
     *
     * @param value the raw string, may be null
     * @return the trimmed string, or null if the input was null
     */
    public static String trim(String value) {
        return value == null ? null : value.trim();
    }

    /**
     * Returns a trimmed string, or null if the input is blank.
     * Used by controllers that treat blank as absent (e.g. BlacklistController).
     *
     * @param value the raw string, may be null
     * @return the trimmed string, or null if blank
     */
    public static String trimToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    /**
     * Checks whether a string is null or contains only whitespace.
     *
     * @param value the string to test, may be null
     * @return true if the string is null or blank
     */
    public static boolean blank(String value) {
        return value == null || value.trim().isEmpty();
    }

    /**
     * Returns the trimmed value, or {@code fallback} if it is blank.
     *
     * @param value    the raw string, may be null
     * @param fallback the fallback value
     * @return the trimmed value or the fallback
     */
    public static String defaultValue(String value, String fallback) {
        return blank(value) ? fallback : value.trim();
    }

    /**
     * Returns the value itself, or an empty string if null.
     *
     * @param value the raw string, may be null
     * @return the value or ""
     */
    public static String safe(String value) {
        return value == null ? "" : value;
    }

    // ---------- Numeric parsing helpers ----------

    /**
     * Parses an integer from a string, returning null if the value is blank
     * or unparseable.
     *
     * @param value the raw string, may be null
     * @return the parsed Integer, or null
     */
    public static Integer parseInteger(String value) {
        try {
            return blank(value) ? null : Integer.valueOf(value.trim());
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Parses a positive integer from a string.
     *
     * @param value the raw string, may be null
     * @return the parsed positive Integer, or null if not positive
     */
    public static Integer parsePositiveInt(String value) {
        try {
            int parsed = Integer.parseInt(value != null ? value.trim() : "");
            return parsed > 0 ? Integer.valueOf(parsed) : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * Parses a BigDecimal from a string.
     *
     * @param value the raw string, may be null
     * @return the parsed BigDecimal, or null
     */
    public static BigDecimal parseBigDecimal(String value) {
        try {
            return value != null ? new BigDecimal(value.trim()) : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * Formats a {@link Date} to an ISO-8601 string representation (e.g. "2026-08-19T11:40:00").
     *
     * @param date the date to format, may be null
     * @return the ISO-formatted date string, or null if input is null
     */
    public static String formatIso(Date date) {
        if (date == null) {
            return null;
        }
        return new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss").format(date);
    }

    /**
     * Parses a date-time string into a {@link Date} using the system default
     * time zone.
     *
     * @param value the ISO-like date-time string (e.g. "2026-08-08T14:30")
     * @return the parsed Date
     */
    public static Date parseDate(String value) {
        LocalDateTime local = parseDateTimeSafely(value);
        return Date.from(local.atZone(ZoneId.systemDefault()).toInstant());
    }

    /**
     * Returns null if the value is blank, otherwise parses it as a date.
     *
     * @param value the raw date-time string, may be null
     * @return the parsed Date, or null
     */
    public static Date optionalDate(String value) {
        return blank(value) ? null : parseDate(value);
    }

    /**
     * Parses a flexible date-time string using multiple common formats.
     *
     * @param value the raw date-time string, may be null
     * @return the parsed Date, or null if unparseable
     */
    public static Date parseDateFlexible(String value) {
        if (blank(value)) {
            return null;
        }
        try {
            return new SimpleDateFormat("yyyy-MM-dd'T'HH:mm").parse(value.trim());
        } catch (Exception e) {
            try {
                return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").parse(value.trim());
            } catch (Exception e2) {
                return null;
            }
        }
    }

    private static LocalDateTime parseDateTimeSafely(String value) {
        if (blank(value)) {
            throw new DateTimeParseException("Missing date", "", 0);
        }
        return LocalDateTime.parse(value.trim().replace(" ", "T").replaceAll("\\.\\d+$", ""));
    }

    // ---------- HTTP / CORS helpers ----------

    /**
     * Sets common CORS headers on the response.
     *
     * @param response       the HTTP response to configure
     * @param allowedMethods the allowed HTTP methods (e.g. "GET, POST, OPTIONS")
     */
    public static void setCorsHeaders(HttpServletResponse response, String allowedMethods) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", allowedMethods);
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
    }

    /**
     * Sets common CORS headers with extra allowed headers.
     *
     * @param response          the HTTP response to configure
     * @param allowedMethods    the allowed HTTP methods
     * @param extraAllowHeaders additional comma-separated headers beyond
     *                          "Content-Type, Authorization"
     */
    public static void setCorsHeaders(HttpServletResponse response, String allowedMethods,
            String extraAllowHeaders) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", allowedMethods);
        response.setHeader("Access-Control-Allow-Headers",
                "Content-Type, Authorization" + extraAllowHeaders);
    }

    /**
     * Configures a response for JSON output with standard CORS headers.
     *
     * @param response the HTTP response to configure
     */
    public static void prepareJsonResponse(HttpServletResponse response) {
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
    }

    /**
     * Configures a response for JSON output with CORS and cache-control headers.
     * Used by payment-sensitive and walk-in endpoints.
     *
     * @param response the HTTP response to configure
     */
    public static void prepareJsonResponseNoCache(HttpServletResponse response) {
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Access-Control-Allow-Origin", "*");
    }

    // ---------- JSON error response helpers ----------

    /**
     * Writes a standard JSON error response.
     *
     * @param response the HTTP response to write to
     * @param status   the HTTP status code
     * @param message  the human-readable error message
     * @throws IOException if writing the response fails
     */
    public static void writeJsonError(HttpServletResponse response, int status, String message)
            throws IOException {
        response.setStatus(status);
        response.getWriter().write(
                "{\"success\":false,\"message\":\"" + escapeJson(message) + "\"}");
    }

    /**
     * Writes a JSON error response with an error code.
     *
     * @param response the HTTP response to write to
     * @param status   the HTTP status code
     * @param code     the machine-readable error code
     * @param message  the human-readable error message
     * @throws IOException if writing the response fails
     */
    public static void writeJsonError(HttpServletResponse response, int status,
            String code, String message) throws IOException {
        response.setStatus(status);
        response.getWriter().write(
                "{\"success\":false,\"error\":\"" + escapeJson(code)
                        + "\",\"message\":\"" + escapeJson(message) + "\"}");
    }

    /**
     * Writes a JSON error response with an error code (using {@code errorCode} key).
     *
     * @param response the HTTP response to write to
     * @param status   the HTTP status code
     * @param code     the machine-readable error code
     * @param message  the human-readable error message
     * @throws IOException if writing the response fails
     */
    public static void writeJsonErrorCode(HttpServletResponse response, int status,
            String code, String message) throws IOException {
        response.setStatus(status);
        response.getWriter().write(
                "{\"success\":false,\"errorCode\":\"" + escapeJson(code)
                        + "\",\"message\":\"" + escapeJson(message) + "\"}");
    }
}

