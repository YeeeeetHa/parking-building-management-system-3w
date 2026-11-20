package utils;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import javax.servlet.http.HttpServletResponse;

/**
 * Shared Gson-backed JSON serialization, response-writing, and request-parsing utilities.
 */
public final class JsonResponse {

    /** Standard Gson instance preserving nulls, literal characters, and ISO timestamps. */
    public static final Gson GSON = new GsonBuilder()
            .serializeNulls()
            .disableHtmlEscaping()
            .setDateFormat("yyyy-MM-dd'T'HH:mm:ss")
            .create();

    private JsonResponse() {}

    /** Configures JSON content type, UTF-8 encoding, and default CORS origin if unset. */
    public static void prepare(HttpServletResponse resp) {
        resp.setCharacterEncoding("UTF-8");
        resp.setContentType("application/json;charset=UTF-8");
        if (resp.getHeader("Access-Control-Allow-Origin") == null) {
            resp.setHeader("Access-Control-Allow-Origin", "*");
        }
    }

    /** Serializes {@code body} as HTTP 200 JSON. Never pass raw JPA {@code @Entity} objects. */
    public static void send(HttpServletResponse resp, Object body) throws IOException {
        send(resp, HttpServletResponse.SC_OK, body);
    }

    /** Serializes {@code body} with {@code status}. Never pass raw JPA {@code @Entity} objects. */
    public static void send(HttpServletResponse resp, int status, Object body) throws IOException {
        sendRaw(resp, status, GSON.toJson(body));
    }

    /** Writes pre-serialized JSON with HTTP 200. */
    public static void sendRaw(HttpServletResponse resp, String rawJson) throws IOException {
        sendRaw(resp, HttpServletResponse.SC_OK, rawJson);
    }

    /** Writes pre-serialized JSON with {@code status}. */
    public static void sendRaw(HttpServletResponse resp, int status, String rawJson) throws IOException {
        prepare(resp);
        resp.setStatus(status);
        resp.getWriter().write(rawJson);
    }

    /** Writes HTTP 200 {@code {"success":true, ...kv}}. */
    public static void ok(HttpServletResponse resp, Object... kv) throws IOException {
        status(resp, HttpServletResponse.SC_OK, true, kv);
    }

    /** Writes HTTP 201 {@code {"success":true, ...kv}}. */
    public static void created(HttpServletResponse resp, Object... kv) throws IOException {
        status(resp, HttpServletResponse.SC_CREATED, true, kv);
    }

    /** Writes {@code httpStatus} with {@code {"success":success, ...kv}}. */
    public static void status(HttpServletResponse resp, int httpStatus, boolean success, Object... kv)
            throws IOException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", Boolean.valueOf(success));
        putPairs(body, kv);
        send(resp, httpStatus, body);
    }

    /** Writes {@code {"success":false,"message":message}} with {@code httpStatus}. */
    public static void error(HttpServletResponse resp, int httpStatus, String message) throws IOException {
        status(resp, httpStatus, false, "message", str(message));
    }

    /** Writes {@code {"success":false,"errorCode":errorCode,"message":message}}. */
    public static void errorCode(HttpServletResponse resp, int httpStatus, String errorCode, String message)
            throws IOException {
        status(resp, httpStatus, false, "errorCode", str(errorCode), "message", str(message));
    }

    /** Writes {@code {"success":false,"error":error,"message":message, ...extraKv}}. */
    public static void errorKey(HttpServletResponse resp, int httpStatus, String error, String message,
            Object... extraKv) throws IOException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", Boolean.FALSE);
        body.put("error", str(error));
        body.put("message", str(message));
        putPairs(body, extraKv);
        send(resp, httpStatus, body);
    }

    /** Builds an insertion-ordered map from alternating key/value pairs (values may be null). */
    public static Map<String, Object> obj(Object... kv) {
        Map<String, Object> map = new LinkedHashMap<>();
        putPairs(map, kv);
        return map;
    }

    /** Maps a collection to a list via {@code mapper}, returning an empty list if null. */
    public static <T> List<Object> mapList(Collection<T> items, Function<T, ?> mapper) {
        if (items == null || items.isEmpty()) {
            return Collections.emptyList();
        }
        List<Object> out = new ArrayList<>(items.size());
        for (T item : items) {
            out.add(mapper.apply(item));
        }
        return out;
    }

    /** Converts {@code value} to its JSON string representation via {@link #GSON}. */
    public static String toJson(Object value) {
        return GSON.toJson(value);
    }

    /** Converts {@code value} to a Gson {@link JsonElement} tree via {@link #GSON}. */
    public static JsonElement toTree(Object value) {
        return GSON.toJsonTree(value);
    }

    /** Returns an empty string when {@code s} is null. */
    public static String str(String s) {
        return s == null ? "" : s;
    }

    /** Formats {@code d} using {@code pattern}, or returns {@code ""} when null. */
    public static String fmtDate(Date d, String pattern) {
        return d == null ? "" : new SimpleDateFormat(pattern, Locale.ROOT).format(d);
    }

    /** Formats {@code d} using {@code pattern}, or returns {@code null} when null. */
    public static String fmtDateOrNull(Date d, String pattern) {
        return d == null ? null : new SimpleDateFormat(pattern, Locale.ROOT).format(d);
    }

    /** Safely parses a JSON object string, returning {@code null} on blank or invalid input. */
    public static JsonObject parseObject(String json) {
        if (json == null || json.trim().isEmpty()) {
            return null;
        }
        try {
            JsonElement el = JsonParser.parseString(json);
            return el != null && el.isJsonObject() ? el.getAsJsonObject() : null;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /** Extracts a primitive JSON property as a string, or {@code null} if absent or non-primitive. */
    public static String jsonString(String json, String key) {
        return jsonString(parseObject(json), key);
    }

    /** Extracts a primitive property from {@code obj} as a string, or {@code null}. */
    public static String jsonString(JsonObject obj, String key) {
        if (obj == null || key == null) {
            return null;
        }
        JsonElement el = obj.get(key);
        return el != null && el.isJsonPrimitive() ? el.getAsString() : null;
    }

    /** Extracts positive integer items from a JSON array property at {@code key}. */
    public static List<Integer> jsonIntList(String json, String key) {
        List<Integer> list = new ArrayList<>();
        JsonObject obj = parseObject(json);
        if (obj == null || key == null) {
            return list;
        }
        JsonElement el = obj.get(key);
        if (el == null || !el.isJsonArray()) {
            return list;
        }
        for (JsonElement item : el.getAsJsonArray()) {
            if (item != null && item.isJsonPrimitive()) {
                try {
                    int val = Integer.parseInt(item.getAsString().trim());
                    if (val > 0) {
                        list.add(Integer.valueOf(val));
                    }
                } catch (NumberFormatException ignored) {
                    // skip non-integer element
                }
            }
        }
        return list;
    }

    /** Extracts trimmed non-blank string items from a JSON array property at {@code key}. */
    public static List<String> jsonStringList(String json, String key) {
        List<String> list = new ArrayList<>();
        JsonObject obj = parseObject(json);
        if (obj == null || key == null) {
            return list;
        }
        JsonElement el = obj.get(key);
        if (el == null || !el.isJsonArray()) {
            return list;
        }
        for (JsonElement item : el.getAsJsonArray()) {
            if (item != null && item.isJsonPrimitive()) {
                String val = item.getAsString().trim();
                if (!val.isEmpty()) {
                    list.add(val);
                }
            }
        }
        return list;
    }

    private static void putPairs(Map<String, Object> map, Object... kv) {
        if (kv == null || kv.length == 0) {
            return;
        }
        if (kv.length % 2 != 0) {
            throw new IllegalArgumentException("Key-value pairs must have even length.");
        }
        for (int i = 0; i < kv.length; i += 2) {
            if (!(kv[i] instanceof String)) {
                throw new IllegalArgumentException("JSON key at index " + i + " must be a String.");
            }
            map.put((String) kv[i], kv[i + 1]);
        }
    }
}
