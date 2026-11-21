package controller;

import java.io.BufferedReader;
import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import utils.CustomerSessionManager;
import utils.HelperUtils;
import utils.JsonResponse;

/**
 * Abstract base class for all SmartParking controllers.
 *
 * <p>Provides shared CORS preflight handling, JSON response configuration,
 * and standardised error-writing so that individual controllers do not need
 * to duplicate these methods.</p>
 *
 * <p>Usage:
 * <pre>{@code
 * &#64;WebServlet(name = "MyController", urlPatterns = { "/api/v1/my-endpoint" })
 * public class MyController extends BaseHttpServlet {
 *     &#64;Override
 *     protected String getAllowedMethods() { return "GET, POST, OPTIONS"; }
 *     ...
 * }
 * }</pre></p>
 *
 * @author SmartParking Team
 */
public abstract class BaseHttpServlet extends HttpServlet {

    /**
     * Returns the HTTP methods this controller supports for CORS preflight.
     * Example: {@code "GET, POST, OPTIONS"} or {@code "GET, POST, PUT, DELETE, OPTIONS"}.
     *
     * @return the comma-separated list of allowed HTTP methods
     */
    protected abstract String getAllowedMethods();

    /**
     * Handles CORS preflight requests so that browser-based clients can
     * call the endpoint from any origin.
     *
     * @param request  the HTTP request
     * @param response the HTTP response
     */
    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        HelperUtils.setCorsHeaders(response, getAllowedMethods());
        response.setStatus(HttpServletResponse.SC_OK);
    }

    /**
     * Configures the response for standard JSON output with CORS headers.
     *
     * @param response the HTTP response to configure
     */
    protected void prepareJson(HttpServletResponse response) {
        JsonResponse.prepare(response);
    }

    /**
     * Writes a standard JSON error response.
     *
     * @param response the HTTP response to write to
     * @param status   the HTTP status code
     * @param message  the human-readable error message
     * @throws IOException if writing the response fails
     */
    protected void writeError(HttpServletResponse response, int status, String message)
            throws IOException {
        JsonResponse.error(response, status, message);
    }

    /**
     * Returns the servlet + pathInfo portion inside the context path (e.g. {@code /api/v1/bookings/12/approve}).
     */
    protected String apiPath(HttpServletRequest request) {
        if (request == null) {
            return "";
        }
        String sp = request.getServletPath();
        String pi = request.getPathInfo();
        String full = (sp != null ? sp : "") + (pi != null ? pi : "");
        while (full.length() > 1 && full.endsWith("/")) {
            full = full.substring(0, full.length() - 1);
        }
        return full;
    }

    /**
     * Splits {@code request.getPathInfo()} into clean, non-empty URL path segments.
     */
    protected String[] pathSegments(HttpServletRequest request) {
        String pi = request == null ? null : request.getPathInfo();
        if (pi == null) {
            return new String[0];
        }
        String trimmed = pi.trim();
        while (trimmed.startsWith("/")) {
            trimmed = trimmed.substring(1);
        }
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        if (trimmed.isEmpty()) {
            return new String[0];
        }
        return trimmed.split("/");
    }

    /**
     * Parses a strictly positive integer (> 0), or returns {@code null} if invalid.
     */
    protected Integer parsePositiveInt(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        try {
            int parsed = Integer.parseInt(trimmed);
            return parsed > 0 ? Integer.valueOf(parsed) : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Parses any signed integer (including 0 and negative integers), or returns {@code null}.
     */
    protected Integer parseSignedInt(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        try {
            return Integer.valueOf(Integer.parseInt(trimmed));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Parses a non-negative integer (>= 0), or returns {@code null}.
     */
    protected Integer parseNonNegativeInt(String value) {
        Integer parsed = parseSignedInt(value);
        return (parsed != null && parsed >= 0) ? parsed : null;
    }

    /**
     * Reads and caches the request body once (skipped for multipart requests).
     */
    protected String readBody(HttpServletRequest request) throws IOException {
        if (request == null) {
            return "";
        }
        Object cached = request.getAttribute("_cachedRawBody");
        if (cached instanceof String) {
            return (String) cached;
        }
        String ct = request.getContentType();
        if (ct != null && ct.toLowerCase(Locale.ROOT).startsWith("multipart/")) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        BufferedReader reader = request.getReader();
        if (reader != null) {
            char[] buf = new char[4096];
            int n;
            while ((n = reader.read(buf)) != -1) {
                sb.append(buf, 0, n);
            }
        }
        String raw = sb.toString();
        request.setAttribute("_cachedRawBody", raw);
        return raw;
    }

    /**
     * Parses a JSON object body if {@code rawBody} starts with {@code '{'}.
     */
    protected JsonObject parseJsonObject(String rawBody) {
        if (rawBody == null) {
            return null;
        }
        String trimmed = rawBody.trim();
        if (!trimmed.startsWith("{")) {
            return null;
        }
        return JsonResponse.parseObject(trimmed);
    }

    /**
     * Parses an {@code application/x-www-form-urlencoded} raw body (safe for PUT/DELETE in Tomcat).
     */
    protected Map<String, String> parseFormBody(String rawBody) {
        Map<String, String> map = new LinkedHashMap<>();
        if (rawBody == null || rawBody.isEmpty()) {
            return map;
        }
        String trimmed = rawBody.trim();
        if (trimmed.isEmpty() || trimmed.startsWith("{") || trimmed.startsWith("[")) {
            return map;
        }
        for (String pair : trimmed.split("&")) {
            if (pair.isEmpty()) {
                continue;
            }
            int eq = pair.indexOf('=');
            try {
                if (eq >= 0) {
                    String k = URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8.name());
                    String v = URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8.name());
                    map.put(k, v);
                } else {
                    map.put(URLDecoder.decode(pair, StandardCharsets.UTF_8.name()), "");
                }
            } catch (Exception ignored) {
                // Skip malformed form pair
            }
        }
        return map;
    }

    /**
     * Extracts the first matching parameter across JSON body, form body, and query/form parameters.
     */
    protected String extractParam(HttpServletRequest request, JsonObject json,
            Map<String, String> form, String... keys) {
        if (keys == null) {
            return null;
        }
        for (String key : keys) {
            if (key == null) {
                continue;
            }
            if (json != null && json.has(key) && !json.get(key).isJsonNull()) {
                JsonElement el = json.get(key);
                return el.isJsonPrimitive() ? el.getAsString() : el.toString();
            }
            if (form != null && form.containsKey(key)) {
                return form.get(key);
            }
            if (request != null) {
                String param = request.getParameter(key);
                if (param != null) {
                    return param;
                }
            }
        }
        return null;
    }

    /**
     * Resolves the {@code SP_CUST_AUTH} customer session token from Bearer header,
     * {@code SP_CUST_AUTH} cookie, or {@code token} query parameter.
     */
    protected String resolveCustomerToken(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        Object attr = request.getAttribute("authenticatedCustomerToken");
        if (attr instanceof String && !((String) attr).trim().isEmpty()) {
            return ((String) attr).trim();
        }
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String t = authHeader.substring(7).trim();
            if (!t.isEmpty()) {
                return t;
            }
        }
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie c : cookies) {
                if ("SP_CUST_AUTH".equals(c.getName())) {
                    String val = HelperUtils.trim(c.getValue());
                    if (!HelperUtils.blank(val)) {
                        return val;
                    }
                }
            }
        }
        String qToken = HelperUtils.trim(request.getParameter("token"));
        return HelperUtils.blank(qToken) ? null : qToken;
    }

    /**
     * Resolves the authenticated customer ID from filter-populated attribute or {@code SP_CUST_AUTH} token.
     */
    protected Integer resolveCustomerId(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        Object attr = request.getAttribute("authenticatedCustomerId");
        if (attr instanceof Integer) {
            return (Integer) attr;
        }
        String token = resolveCustomerToken(request);
        if (token == null) {
            return null;
        }
        Integer cid = CustomerSessionManager.getInstance().getCustomerIdByToken(token);
        if (cid != null) {
            CustomerSessionManager.getInstance().touchToken(token);
        }
        return cid;
    }
}
