package com.parking_service.parking_service.audit;

import com.parking_service.parking_service.common.web.ApiResponses;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Audit log directory endpoint for administrators ({@code GET /api/v1/audit-logs}).
 */
@RestController
@RequestMapping("/api/v1/audit-logs")
public class AuditLogController {

    private final AuditLogService auditLogService;

    public AuditLogController(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping
    public ResponseEntity<Object> listAuditLogs(
            @RequestParam(name = "page", required = false) String pageParam,
            @RequestParam(name = "pageSize", required = false) String pageSizeParam,
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "actorQuery", required = false) String actorQuery,
            @RequestParam(name = "action", required = false) String action,
            @RequestParam(name = "targetQuery", required = false) String targetQuery,
            @RequestParam(name = "detailQuery", required = false) String detailQuery,
            @RequestParam(name = "startDate", required = false) String startDateRaw,
            @RequestParam(name = "endDate", required = false) String endDateRaw,
            @RequestParam(name = "sortKey", required = false) String sortKey,
            @RequestParam(name = "sortDir", required = false) String sortDir) {

        boolean paginate = pageParam != null || pageSizeParam != null || q != null;
        int pageSize = parsePositiveInt(pageSizeParam, 25, 100);
        int requestedPage = parsePositiveInt(pageParam, 1, Integer.MAX_VALUE);

        String resolvedActor = actorQuery != null ? actorQuery : q;
        LocalDate startDate = parseDate(startDateRaw);
        LocalDate endDate = parseDate(endDateRaw);

        Page<AuditLogMapper.AuditLogItemDto> result = auditLogService.search(
                resolvedActor, action, targetQuery, detailQuery,
                startDate, endDate, sortKey, sortDir, requestedPage, pageSize);

        int total = (int) result.getTotalElements();
        int totalPages = result.getTotalPages();
        int effectivePage = requestedPage;
        if (totalPages > 0 && requestedPage > totalPages) {
            effectivePage = totalPages;
            result = auditLogService.search(
                    resolvedActor, action, targetQuery, detailQuery,
                    startDate, endDate, sortKey, sortDir, effectivePage, pageSize);
        } else if (total == 0) {
            effectivePage = 1;
        }

        List<AuditLogMapper.AuditLogItemDto> items = result.getContent();
        if (paginate) {
            return ResponseEntity.ok(ApiResponses.ok(
                    "total", total,
                    "page", effectivePage,
                    "pageSize", pageSize,
                    "totalPages", totalPages,
                    "items", items));
        }
        return ResponseEntity.ok(items);
    }

    private LocalDate parseDate(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private int parsePositiveInt(String val, int fallback, int max) {
        if (val == null || val.trim().isEmpty()) {
            return fallback;
        }
        try {
            int parsed = Integer.parseInt(val.trim());
            if (parsed < 1) {
                return fallback;
            }
            return max > 0 ? Math.min(parsed, max) : parsed;
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }
}
