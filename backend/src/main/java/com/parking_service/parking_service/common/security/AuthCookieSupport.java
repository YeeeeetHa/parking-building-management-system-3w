package com.parking_service.parking_service.common.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;

/**
 * Unified {@code SP_AUTH} cookie, Bearer header, query-parameter token resolution, and token generation.
 */
public final class AuthCookieSupport {

    public static final String AUTH_COOKIE = "SP_AUTH";

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder();

    private AuthCookieSupport() {
    }

    public static String generateToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return URL_ENCODER.encodeToString(bytes);
    }

    public static String resolveToken(HttpServletRequest request) {
        return resolveToken(request, AUTH_COOKIE);
    }

    public static String resolveToken(HttpServletRequest request, String cookieName) {
        if (request == null) {
            return null;
        }
        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7).trim();
            if (!token.isEmpty()) {
                return token;
            }
        }
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (cookieName.equals(cookie.getName())) {
                    String val = cookie.getValue();
                    if (val != null && !val.trim().isEmpty()) {
                        return val.trim();
                    }
                }
            }
        }
        String qToken = request.getParameter("token");
        return qToken == null || qToken.trim().isEmpty() ? null : qToken.trim();
    }

    public static void addAuthCookie(
            HttpServletRequest request,
            HttpServletResponse response,
            String cookieName,
            String token,
            Duration maxAge,
            String sameSite,
            boolean forceSecure) {
        String path = request.getContextPath();
        if (path == null || path.isEmpty()) {
            path = "/";
        }
        boolean secure = forceSecure || request.isSecure();
        ResponseCookie cookie = ResponseCookie.from(cookieName, token)
                .path(path)
                .maxAge(maxAge)
                .httpOnly(true)
                .secure(secure)
                .sameSite(sameSite)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    public static void clearAuthCookie(
            HttpServletRequest request,
            HttpServletResponse response,
            String cookieName,
            String sameSite,
            boolean forceSecure) {
        addAuthCookie(request, response, cookieName, "", Duration.ZERO, sameSite, forceSecure);
    }

    public static String resolveClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.trim().isEmpty()) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.trim().isEmpty()) {
            ip = request.getRemoteAddr();
        }
        if (ip == null || ip.trim().isEmpty()
                || "0:0:0:0:0:0:0:1".equals(ip)
                || "::1".equals(ip)) {
            return "127.0.0.1";
        }
        int comma = ip.indexOf(',');
        return (comma >= 0 ? ip.substring(0, comma) : ip).trim();
    }
}
