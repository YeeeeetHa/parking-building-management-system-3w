package com.parking_service.parking_service.audit;

import com.parking_service.parking_service.account.Account;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Audit trail persistence and directory query service.
 */
@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final AuditLogMapper auditLogMapper;

    @PersistenceContext
    private EntityManager em;

    @Transactional
    public void record(Integer accountId, String action, String targetType, String targetId, String detail) {
        Account accountRef = accountId != null ? em.getReference(Account.class, accountId) : null;
        AuditLog entry = AuditLog.builder()
                .account(accountRef)
                .action(action)
                .targetType(targetType)
                .targetId(targetId)
                .detail(detail)
                .createdAt(LocalDateTime.now())
                .build();
        auditLogRepository.save(entry);
    }

    @Transactional(readOnly = true)
    public List<AuditLog> listForTarget(String targetType, String targetId) {
        return auditLogRepository.findByTargetTypeAndTargetIdOrderByCreatedAtAsc(targetType, targetId);
    }

    @Transactional(readOnly = true)
    public int countLoginsToday() {
        return auditLogRepository.countLoginsToday();
    }

    @Transactional(readOnly = true)
    public Page<AuditLogMapper.AuditLogItemDto> search(
            String actorQuery,
            String action,
            String targetQuery,
            String detailQuery,
            LocalDate startDate,
            LocalDate endDate,
            String sortKey,
            String sortDir,
            int page,
            int pageSize) {
        LocalDateTime start = startDate != null ? startDate.atStartOfDay() : null;
        LocalDateTime endExclusive = endDate != null ? endDate.plusDays(1).atStartOfDay() : null;
        Specification<AuditLog> spec = AuditLogSpecifications.withFilter(
                actorQuery, action, targetQuery, detailQuery, start, endExclusive);
        Sort sort = resolveSort(sortKey, sortDir);
        PageRequest pageable = PageRequest.of(Math.max(0, page - 1), pageSize, sort);
        return auditLogRepository.findAll(spec, pageable).map(auditLogMapper::toDirectoryItem);
    }

    private Sort resolveSort(String sortKey, String sortDir) {
        Sort.Direction dir = "asc".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        String key = sortKey == null ? "createdAt" : sortKey.trim();
        if ("auditId".equalsIgnoreCase(key)) {
            return Sort.by(dir, "auditId");
        }
        if ("action".equalsIgnoreCase(key)) {
            return Sort.by(dir, "action").and(Sort.by(Sort.Direction.DESC, "createdAt"));
        }
        if ("targetType".equalsIgnoreCase(key) || "target".equalsIgnoreCase(key)) {
            return Sort.by(dir, "targetType").and(Sort.by(Sort.Direction.DESC, "createdAt"));
        }
        if ("detail".equalsIgnoreCase(key)) {
            return Sort.by(dir, "detail").and(Sort.by(Sort.Direction.DESC, "createdAt"));
        }
        if ("staffName".equalsIgnoreCase(key) || "staff".equalsIgnoreCase(key)) {
            return Sort.by(dir, "account.name").and(Sort.by(Sort.Direction.DESC, "createdAt"));
        }
        return Sort.by(dir, "createdAt").and(Sort.by(dir, "auditId"));
    }
}
