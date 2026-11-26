package com.parking_service.parking_service.common.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.Validator;
import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Resolves {@link FlexiblePayload}-annotated parameters from JSON bodies, URL-encoded form bodies
 * (safe for {@code POST}, {@code PUT}, {@code DELETE}), and query parameters.
 */
@Component
@RequiredArgsConstructor
public class FlexiblePayloadArgumentResolver implements HandlerMethodArgumentResolver {

    private final ObjectMapper objectMapper;
    private final Validator validator;

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(FlexiblePayload.class);
    }

    @Override
    public Object resolveArgument(
            MethodParameter parameter,
            ModelAndViewContainer mavContainer,
            NativeWebRequest webRequest,
            WebDataBinderFactory binderFactory) throws Exception {
        HttpServletRequest request = webRequest.getNativeRequest(HttpServletRequest.class);
        if (request == null) {
            return null;
        }

        Class<?> targetType = parameter.getParameterType();
        String contentType = request.getContentType();
        String lowerCt = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);
        String rawBody = readRawBody(request, lowerCt);

        Object resolved;
        if (Map.class.isAssignableFrom(targetType)) {
            resolved = toStringMap(request, rawBody, lowerCt);
        } else if (isJsonBody(rawBody, lowerCt)) {
            try {
                resolved = objectMapper.readValue(rawBody, targetType);
            } catch (JacksonException ex) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Malformed JSON payload.");
            }
        } else {
            Map<String, String> merged = toStringMap(request, rawBody, lowerCt);
            try {
                resolved = objectMapper.convertValue(merged, targetType);
            } catch (IllegalArgumentException | JacksonException ex) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid request payload.");
            }
        }

        if (resolved != null && (parameter.hasParameterAnnotation(Valid.class)
                || parameter.hasParameterAnnotation(Validated.class))) {
            Set<ConstraintViolation<Object>> violations = validator.validate(resolved);
            if (!violations.isEmpty()) {
                throw new ConstraintViolationException(violations);
            }
        }

        return resolved;
    }

    private String readRawBody(HttpServletRequest request, String lowerCt) throws IOException {
        if (lowerCt.startsWith("multipart/")) {
            return "";
        }
        return StreamUtils.copyToString(request.getInputStream(), StandardCharsets.UTF_8);
    }

    private boolean isJsonBody(String rawBody, String lowerCt) {
        String trimmed = rawBody == null ? "" : rawBody.trim();
        return lowerCt.contains("application/json") || trimmed.startsWith("{");
    }

    private Map<String, String> toStringMap(HttpServletRequest request, String rawBody, String lowerCt) {
        Map<String, String> result = new LinkedHashMap<>();

        if (isJsonBody(rawBody, lowerCt)) {
            try {
                Map<?, ?> jsonMap = objectMapper.readValue(rawBody, Map.class);
                if (jsonMap != null) {
                    for (Map.Entry<?, ?> entry : jsonMap.entrySet()) {
                        if (entry.getKey() != null && entry.getValue() != null) {
                            result.put(String.valueOf(entry.getKey()), String.valueOf(entry.getValue()));
                        }
                    }
                }
            } catch (JacksonException ex) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Malformed JSON payload.");
            }
        } else {
            parseFormEncoded(rawBody, result);
        }

        Map<String, String[]> queryAndFormParams = request.getParameterMap();
        if (queryAndFormParams != null) {
            for (Map.Entry<String, String[]> entry : queryAndFormParams.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null && entry.getValue().length > 0) {
                    result.putIfAbsent(entry.getKey(), entry.getValue()[0]);
                }
            }
        }
        return result;
    }

    private void parseFormEncoded(String rawBody, Map<String, String> target) {
        if (rawBody == null || rawBody.isBlank()) {
            return;
        }
        String trimmed = rawBody.trim();
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            return;
        }
        for (String pair : trimmed.split("&")) {
            if (pair.isEmpty()) {
                continue;
            }
            int eq = pair.indexOf('=');
            try {
                if (eq >= 0) {
                    String k = URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8);
                    String v = URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
                    target.put(k, v);
                } else {
                    target.put(URLDecoder.decode(pair, StandardCharsets.UTF_8), "");
                }
            } catch (IllegalArgumentException ignored) {
                // Skip malformed URL-encoded token just like legacy BaseHttpServlet
            }
        }
    }
}
