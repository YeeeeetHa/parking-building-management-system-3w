package com.parking_service.parking_service.operationalexception;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.parking_service.parking_service.common.security.StaffPrincipal;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.common.web.ApiResponses;
import com.parking_service.parking_service.common.web.FlexiblePayload;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Operational exception center endpoints ({@code /api/v1/refund-exceptions}).
 */
@RestController
@RequestMapping("/api/v1/refund-exceptions")
@RequiredArgsConstructor
public class OperationalExceptionController {

    private final OperationalExceptionService exceptionService;

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @GetMapping
    public Map<String, Object> list(
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "type", required = false) String type,
            @RequestParam(name = "category", required = false) String category,
            @RequestParam(name = "priority", required = false) String priority,
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "page", required = false) String pageRaw,
            @RequestParam(name = "pageSize", required = false) String pageSizeRaw) {
        Integer page = pageRaw != null ? parsePositiveInt(pageRaw, 1, Integer.MAX_VALUE) : null;
        Integer pageSize = pageSizeRaw != null ? parsePositiveInt(pageSizeRaw, 10, 50) : null;
        return exceptionService.list(status, type, category, priority, q, page, pageSize);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @GetMapping("/{id}")
    public Map<String, Object> getDetail(@PathVariable("id") String idRaw) {
        int id = parseId(idRaw);
        return exceptionService.getDetail(id);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @PostMapping
    public ResponseEntity<Map<String, Object>> create(
            @AuthenticationPrincipal StaffPrincipal principal,
            @FlexiblePayload CreateExceptionRequest payload) {
        int id = exceptionService.createManual(
                principal.staffId(),
                payload.exceptionCategory(),
                payload.priority(),
                payload.title(),
                payload.description(),
                payload.exceptionType(),
                payload.status());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponses.ok("exceptionId", id, "refundExceptionId", id));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @PostMapping("/{id}/{action}")
    public Map<String, Object> applyAction(
            @AuthenticationPrincipal StaffPrincipal principal,
            @PathVariable("id") String idRaw,
            @PathVariable("action") String action,
            @FlexiblePayload ActionNoteRequest payload) {
        int id = parseId(idRaw);
        return exceptionService.applyAction(id, action, payload.note(), principal.staffId());
    }

    private int parseId(String raw) {
        try {
            int val = Integer.parseInt(raw.trim());
            if (val <= 0) {
                throw new NumberFormatException();
            }
            return val;
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid exception id.");
        }
    }

    private int parsePositiveInt(String raw, int defaultValue, int max) {
        if (raw == null || raw.trim().isEmpty()) {
            return defaultValue;
        }
        try {
            int value = Integer.parseInt(raw.trim());
            if (value < 1) {
                return defaultValue;
            }
            return Math.min(value, max);
        } catch (NumberFormatException ex) {
            return defaultValue;
        }
    }

    public record CreateExceptionRequest(
            @JsonProperty("exception_category") String exceptionCategory,
            String priority,
            String title,
            String description,
            @JsonProperty("exception_type") String exceptionType,
            String status) {
    }

    public record ActionNoteRequest(String note) {
    }
}
