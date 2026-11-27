package com.parking_service.parking_service.systemconfig;

import com.parking_service.parking_service.audit.AuditLogService;
import com.parking_service.parking_service.common.security.AccountPrincipal;
import com.parking_service.parking_service.common.storage.ImageUploadSupport;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.common.web.ApiResponses;
import com.parking_service.parking_service.common.web.FlexiblePayload;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public and administrative system configuration endpoints.
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class SystemConfigController {

    private static final String[] PUBLIC_KEYS = {
        "FEEDBACK_ATTACHMENT_MAX_SIZE_MB",
        "FEEDBACK_ATTACHMENT_MAX_COUNT",
        "PARKING_IMAGE_MAX_SIZE_MB",
        "PROFILE_IMAGE_MAX_SIZE_MB",
        "PARKING_IMAGE_ALLOWED_TYPES",
        "PROFILE_IMAGE_ALLOWED_TYPES",
        "PARKING_IMAGE_MAX_COUNT"
    };

    private final SystemConfigService configService;
    private final AuditLogService auditLogService;

    @GetMapping("/public/config")
    public Map<String, String> getPublicConfig() {
        Map<String, String> all = configService.getAllValues();
        Map<String, String> pub = new LinkedHashMap<>();
        for (String key : PUBLIC_KEYS) {
            String value = all.get(key);
            if (value != null) {
                pub.put(key, value);
            }
        }
        return pub;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/system-config")
    public Map<String, String> getAdminConfig() {
        Map<String, String> all = configService.getAllValues();
        Map<String, String> filtered = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : all.entrySet()) {
            if (!SystemConfigService.isSensitiveKey(entry.getKey())) {
                filtered.put(entry.getKey(), ApiResponses.str(entry.getValue()));
            }
        }
        return filtered;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/system-config")
    public Map<String, Object> updateConfig(
            @AuthenticationPrincipal AccountPrincipal principal,
            @FlexiblePayload ConfigUpdateRequest payload) {
        String key = payload.key() == null ? null : payload.key().trim();
        String value = payload.value();
        String normalizedValue = validateAndNormalize(key, value);
        configService.updateValue(key, normalizedValue);
        auditLogService.record(
                principal.accountId(),
                "CONFIG_UPDATE",
                "SystemConfig",
                key,
                key + "=" + normalizedValue);
        return ApiResponses.ok();
    }

    private String validateAndNormalize(String key, String value) {
        if (key == null || value == null) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "A configuration key and value are required.");
        }
        if (SystemConfigService.isSensitiveKey(key)) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "This configuration key cannot be edited through the API.");
        }
        String trimmed = value.trim();
        if ("PARKING_IMAGE_ALLOWED_TYPES".equals(key) || "PROFILE_IMAGE_ALLOWED_TYPES".equals(key)) {
            String normalized = ImageUploadSupport.normalizeAndValidateConfigExtensions(trimmed);
            if (normalized == null) {
                throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                        "Allowed image types must be comma-separated safe raster extensions (e.g. .jpg,.jpeg,.png,.webp).");
            }
            return normalized;
        }
        try {
            int number = Integer.parseInt(trimmed);
            if ("FEEDBACK_ATTACHMENT_MAX_SIZE_MB".equals(key)) {
                if (number < 1 || number > 100) {
                    throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                            "Attachment max size must be between 1 and 100 MB.");
                }
                return String.valueOf(number);
            }
            if ("FEEDBACK_ATTACHMENT_MAX_COUNT".equals(key) || "PARKING_IMAGE_MAX_COUNT".equals(key)) {
                if (number < 1 || number > 20) {
                    throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                            "Max file count must be between 1 and 20.");
                }
                return String.valueOf(number);
            }
            if ("PARKING_IMAGE_MAX_SIZE_MB".equals(key) || "PROFILE_IMAGE_MAX_SIZE_MB".equals(key)) {
                if (number < 1 || number > 50) {
                    throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                            "Image max size must be between 1 and 50 MB.");
                }
                return String.valueOf(number);
            }
        } catch (NumberFormatException ex) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Enter a valid number.");
        }
        throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Unknown configuration key.");
    }

    public record ConfigUpdateRequest(String key, String value) {
    }
}
