package com.parking_service.parking_service.systemconfig;

import com.parking_service.parking_service.audit.AuditLogService;
import com.parking_service.parking_service.common.security.StaffPrincipal;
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
        "FEEDBACK_ATTACHMENT_MAX_COUNT"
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

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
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
            @AuthenticationPrincipal StaffPrincipal principal,
            @FlexiblePayload ConfigUpdateRequest payload) {
        String key = payload.key() == null ? null : payload.key().trim();
        String value = payload.value();
        String validationError = validate(key, value);
        if (validationError != null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, validationError);
        }
        String normalizedValue = value.trim();
        configService.updateValue(key, normalizedValue);
        auditLogService.record(
                principal.staffId(),
                "CONFIG_UPDATE",
                "SystemConfig",
                key,
                key + "=" + normalizedValue);
        return ApiResponses.ok();
    }

    private String validate(String key, String value) {
        if (key == null || value == null) {
            return "A configuration key and value are required.";
        }
        if (SystemConfigService.isSensitiveKey(key)) {
            return "This configuration key cannot be edited through the API.";
        }
        String trimmed = value.trim();
        try {
            if ("FEEDBACK_ATTACHMENT_MAX_SIZE_MB".equals(key)) {
                int number = Integer.parseInt(trimmed);
                return number >= 1 && number <= 100
                        ? null
                        : "Attachment max size must be between 1 and 100 MB.";
            }
            if ("FEEDBACK_ATTACHMENT_MAX_COUNT".equals(key)) {
                int number = Integer.parseInt(trimmed);
                return number >= 1 && number <= 20
                        ? null
                        : "Attachment max count must be between 1 and 20.";
            }
        } catch (NumberFormatException ex) {
            return "Enter a valid number.";
        }
        return "Unknown configuration key.";
    }

    public record ConfigUpdateRequest(String key, String value) {
    }
}
