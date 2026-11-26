package com.parking_service.parking_service.common.web;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Domain/API exception carrying an HTTP status and optional legacy {@code error} or {@code errorCode}.
 */
@Getter
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String error;
    private final String errorCode;
    private final Map<String, Object> extraFields;

    public ApiException(HttpStatus status, String message) {
        this(status, null, null, message, Collections.emptyMap());
    }

    public static ApiException withErrorCode(HttpStatus status, String errorCode, String message) {
        return new ApiException(status, null, errorCode, message, Collections.emptyMap());
    }

    public static ApiException withErrorKey(HttpStatus status, String error, String message) {
        return new ApiException(status, error, null, message, Collections.emptyMap());
    }

    public static ApiException withErrorKey(
            HttpStatus status, String error, String message, Map<String, Object> extraFields) {
        return new ApiException(status, error, null, message, extraFields);
    }

    private ApiException(
            HttpStatus status,
            String error,
            String errorCode,
            String message,
            Map<String, Object> extraFields) {
        super(message);
        this.status = status;
        this.error = error;
        this.errorCode = errorCode;
        this.extraFields = extraFields == null
                ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(extraFields));
    }
}
