package com.parking_service.parking_service.operationalexception;

import com.parking_service.parking_service.account.Account;
import com.parking_service.parking_service.account.AccountRepository;
import com.parking_service.parking_service.audit.AuditLog;
import com.parking_service.parking_service.audit.AuditLogService;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.common.web.ApiResponses;
import com.parking_service.parking_service.operationalexception.OperationalExceptionMapper.ExceptionItemDto;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Operational exception lifecycle and workflow state machine service.
 */
@Service
@RequiredArgsConstructor
public class OperationalExceptionService {

    private static final Sort DEFAULT_SORT =
            Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "exceptionId"));

    private final OperationalExceptionRepository exceptionRepository;
    private final OperationalExceptionMapper mapper;
    private final AccountRepository accountRepository;
    private final AuditLogService auditLogService;

    @Transactional(readOnly = true)
    public Map<String, Object> list(
            String status,
            String type,
            String category,
            String priority,
            String q,
            Integer page,
            Integer pageSize) {
        Specification<OperationalException> spec = OperationalExceptionSpecifications.withFilter(
                status, type, category, priority, q);

        if (page == null && pageSize == null) {
            List<ExceptionItemDto> items = exceptionRepository.findAll(spec, DEFAULT_SORT).stream()
                    .map(mapper::toItemDto)
                    .toList();
            return ApiResponses.ok("items", items);
        }

        int resolvedPageSize = pageSize != null ? Math.min(50, Math.max(1, pageSize)) : 10;
        int resolvedPage = page != null ? Math.max(1, page) : 1;

        Page<OperationalException> result = exceptionRepository.findAll(
                spec, PageRequest.of(resolvedPage - 1, resolvedPageSize, DEFAULT_SORT));
        int total = (int) result.getTotalElements();
        int totalPages = result.getTotalPages();
        if (totalPages > 0 && resolvedPage > totalPages) {
            resolvedPage = totalPages;
            result = exceptionRepository.findAll(
                    spec, PageRequest.of(resolvedPage - 1, resolvedPageSize, DEFAULT_SORT));
        } else if (total == 0) {
            resolvedPage = 1;
        }

        List<ExceptionItemDto> items = result.getContent().stream().map(mapper::toItemDto).toList();
        return ApiResponses.ok(
                "items", items,
                "page", resolvedPage,
                "pageSize", resolvedPageSize,
                "total", total,
                "totalPages", totalPages);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getDetail(Integer id) {
        OperationalException item = exceptionRepository.findWithAccountByExceptionId(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Exception not found."));
        List<AuditLog> auditEntries = auditLogService.listForTarget("RefundException", String.valueOf(id));
        List<Map<String, Object>> timeline = auditEntries.stream()
                .map(entry -> ApiResponses.obj(
                        "audit_id", entry.getAuditId(),
                        "account_id", entry.getAccount() != null ? entry.getAccount().getAccountId() : null,
                        "action", entry.getAction(),
                        "detail", entry.getDetail(),
                        "created_at", entry.getCreatedAt() != null
                                ? ApiResponses.fmtDirDate(entry.getCreatedAt())
                                : null))
                .toList();
        return ApiResponses.ok("item", mapper.toItemDto(item), "timeline", timeline);
    }

    @Transactional
    public int createManual(
            Integer accountId,
            String categoryRaw,
            String priorityRaw,
            String titleRaw,
            String description,
            String exceptionTypeRaw,
            String statusRaw) {
        String category = safeLower(categoryRaw, "other");
        String priority = safeLower(priorityRaw, "medium");
        String title = titleRaw == null ? "" : titleRaw.trim();

        if (!oneOf(category, "general", "parking", "parking_edge", "damage", "customer", "system", "other")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported exception category.");
        }
        if (!oneOf(priority, "low", "medium", "high", "critical")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported priority.");
        }
        if (title.isEmpty() || title.length() > 150) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "title is required and must not exceed 150 characters.");
        }
        if (description != null && description.length() > 1000) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "description must not exceed 1000 characters.");
        }

        String mappedCategory = oneOf(category, "parking", "parking_edge")
                ? "PARKING_EDGE"
                : ("damage".equals(category) ? "DAMAGE" : "OTHER");
        String mappedType = (exceptionTypeRaw == null || exceptionTypeRaw.trim().isEmpty())
                ? "MANUAL_STAFF_REQUEST"
                : exceptionTypeRaw.trim();
        String mappedStatus = mapStatus(statusRaw);

        Account createdBy = accountId == null ? null : accountRepository.findById(accountId).orElse(null);
        LocalDateTime now = LocalDateTime.now();
        OperationalException entity = OperationalException.builder()
                .exceptionCategory(mappedCategory)
                .exceptionType(mappedType)
                .title(title)
                .description(description == null || description.trim().isEmpty() ? null : description.trim())
                .priority(priority.toUpperCase(Locale.ROOT))
                .status(mappedStatus)
                .retryCount(0)
                .createdByAccount(createdBy)
                .createdAt(now)
                .updatedAt(now)
                .build();
        entity = exceptionRepository.save(entity);
        auditLogService.record(accountId, "EXCEPTION_CREATE", "RefundException",
                String.valueOf(entity.getExceptionId()), "category=" + category);
        return entity.getExceptionId();
    }

    @Transactional
    public Map<String, Object> applyAction(Integer id, String actionRaw, String note, Integer handledByAccountId) {
        String action = actionRaw == null ? "" : actionRaw.trim().toLowerCase(Locale.ROOT);
        if (!oneOf(action, "acknowledge", "approve", "start", "hold",
                "escalate", "retry", "resolve", "fail", "reject", "cancel", "reopen")) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Expected /{id}/{acknowledge|approve|start|hold|escalate|retry|resolve|fail|reject|cancel|reopen}.");
        }
        if (requiresNote(action) && (note == null || note.trim().isEmpty())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "note is required for this action.");
        }

        OperationalException current = exceptionRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Exception not found."));

        String currentStatus = current.getStatus() == null ? "" : current.getStatus().trim().toLowerCase(Locale.ROOT);
        int retryCount = current.getRetryCount() != null ? current.getRetryCount() : 0;
        String nextStatus = transition(currentStatus, action, retryCount);
        if ("retry".equals(action)) {
            retryCount++;
        }

        Account handler = handledByAccountId == null ? null : accountRepository.findById(handledByAccountId).orElse(null);
        current.setStatus(nextStatus);
        current.setRetryCount(retryCount);
        if (note != null && !note.trim().isEmpty()) {
            current.setStaffNote(note.trim());
        }
        current.setHandledByAccount(handler);
        current.setUpdatedAt(LocalDateTime.now());
        current.setResolvedAt("RESOLVED".equals(nextStatus) ? LocalDateTime.now() : null);
        exceptionRepository.save(current);

        String auditDetail = "action=" + action + ", status=" + nextStatus;
        if (note != null && !note.trim().isEmpty()) {
            auditDetail += ", note=" + note.trim();
        }
        auditLogService.record(handledByAccountId, "EXCEPTION_" + action.toUpperCase(Locale.ROOT),
                "RefundException", String.valueOf(id), auditDetail);

        return ApiResponses.ok(
                "message", "Exception updated.",
                "status", nextStatus,
                "retryCount", retryCount,
                "emailRequested", false,
                "emailSent", false);
    }

    public String transition(String currentStatusLower, String action, int retryCount) {
        return switch (action) {
            case "approve" -> {
                requireAllowed(currentStatusLower, "pending_review", "acknowledged", "manual_required", "escalated", "failed");
                yield "APPROVED";
            }
            case "reject" -> {
                requireAllowed(currentStatusLower, "pending_review", "acknowledged", "manual_required", "escalated", "failed", "on_hold");
                yield "REJECTED";
            }
            case "acknowledge" -> {
                requireAllowed(currentStatusLower, "pending_review", "escalated");
                yield "ACKNOWLEDGED";
            }
            case "start" -> {
                requireAllowed(currentStatusLower, "pending_review", "acknowledged", "approved", "manual_required", "on_hold", "escalated", "failed");
                yield "PROCESSING";
            }
            case "hold" -> {
                requireAllowed(currentStatusLower, "acknowledged", "processing", "approved", "escalated");
                yield "ON_HOLD";
            }
            case "escalate" -> {
                requireAllowed(currentStatusLower, "pending_review", "acknowledged", "manual_required", "processing", "on_hold", "failed");
                yield "ESCALATED";
            }
            case "retry" -> {
                if (!"failed".equals(currentStatusLower)) {
                    throw new ApiException(HttpStatus.CONFLICT,
                            "Action is not allowed while status is " + currentStatusLower + ".");
                }
                if (retryCount >= 3) {
                    throw new ApiException(HttpStatus.CONFLICT, "Retry limit of 3 has been reached.");
                }
                yield "PROCESSING";
            }
            case "resolve" -> {
                requireAllowed(currentStatusLower, "pending_review", "acknowledged", "approved", "processing", "on_hold", "escalated", "failed", "manual_required");
                yield "RESOLVED";
            }
            case "fail" -> {
                requireAllowed(currentStatusLower, "processing", "approved", "escalated", "on_hold");
                yield "FAILED";
            }
            case "cancel" -> {
                requireAllowed(currentStatusLower, "pending_review", "acknowledged", "approved", "processing", "on_hold", "escalated", "failed", "manual_required");
                yield "CANCELLED";
            }
            case "reopen" -> {
                requireAllowed(currentStatusLower, "resolved", "rejected", "cancelled");
                yield "PENDING_REVIEW";
            }
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported exception action.");
        };
    }

    private void requireAllowed(String currentStatusLower, String... allowed) {
        if (!oneOf(currentStatusLower, allowed)) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Action is not allowed while status is " + currentStatusLower + ".");
        }
    }

    public static boolean requiresNote(String action) {
        return oneOf(action, "reject", "fail", "resolve", "cancel", "escalate", "hold", "reopen");
    }

    private static String mapStatus(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return "PENDING_REVIEW";
        }
        String norm = raw.trim().toUpperCase(Locale.ROOT);
        if (oneOf(norm, "PENDING_REVIEW", "ACKNOWLEDGED", "APPROVED", "PROCESSING", "ON_HOLD",
                "ESCALATED", "FAILED", "MANUAL_REQUIRED", "RESOLVED", "REJECTED", "CANCELLED")) {
            return norm;
        }
        return "PENDING_REVIEW";
    }

    private static String safeLower(String val, String fallback) {
        return val == null || val.trim().isEmpty() ? fallback : val.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean oneOf(String value, String... allowed) {
        for (String item : allowed) {
            if (item.equals(value)) {
                return true;
            }
        }
        return false;
    }
}
