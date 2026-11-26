package com.parking_service.parking_service.audit;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.jspecify.annotations.Nullable;

public interface AuditLogRepository
        extends JpaRepository<AuditLog, Integer>, JpaSpecificationExecutor<AuditLog> {

    @EntityGraph(attributePaths = {"staff"})
    List<AuditLog> findByTargetTypeAndTargetIdOrderByCreatedAtAsc(String targetType, String targetId);

    @Query(value = "SELECT COUNT(*) FROM audit_log WHERE action = 'LOGIN' AND created_at >= CURRENT_DATE",
            nativeQuery = true)
    int countLoginsToday();

    @Override
    @EntityGraph(attributePaths = {"staff"})
    Page<AuditLog> findAll(@Nullable Specification<AuditLog> spec, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"staff"})
    List<AuditLog> findAll(@Nullable Specification<AuditLog> spec, Sort sort);
}
