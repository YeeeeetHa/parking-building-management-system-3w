package com.parking_service.parking_service.feedback;

import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface SupportCaseRepository
        extends JpaRepository<SupportCase, Integer>, JpaSpecificationExecutor<SupportCase> {

    @EntityGraph(attributePaths = {"account", "handledByAccount"})
    Optional<SupportCase> findWithDetailsByCaseIdAndCaseCategoryIgnoreCase(Integer caseId, String caseCategory);

    @EntityGraph(attributePaths = {"account", "handledByAccount"})
    List<SupportCase> findByCaseCategoryIgnoreCaseAndAccountAccountIdOrderByCreatedAtDescCaseIdDesc(
            String caseCategory, Integer accountId);

    @Override
    @EntityGraph(attributePaths = {"account", "handledByAccount"})
    Page<SupportCase> findAll(@Nullable Specification<SupportCase> spec, Pageable pageable);
}
