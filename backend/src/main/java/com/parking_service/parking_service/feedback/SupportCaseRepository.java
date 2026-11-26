package com.parking_service.parking_service.feedback;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.jspecify.annotations.Nullable;

public interface SupportCaseRepository
        extends JpaRepository<SupportCase, Integer>, JpaSpecificationExecutor<SupportCase> {

    @EntityGraph(attributePaths = {"customer", "handledByStaff"})
    Optional<SupportCase> findWithDetailsByCaseIdAndCaseCategoryIgnoreCase(Integer caseId, String caseCategory);

    @EntityGraph(attributePaths = {"customer", "handledByStaff"})
    List<SupportCase> findByCaseCategoryIgnoreCaseAndCustomerCustomerIdOrderByCreatedAtDescCaseIdDesc(
            String caseCategory, Integer customerId);

    @Override
    @EntityGraph(attributePaths = {"customer", "handledByStaff"})
    Page<SupportCase> findAll(@Nullable Specification<SupportCase> spec, Pageable pageable);
}
