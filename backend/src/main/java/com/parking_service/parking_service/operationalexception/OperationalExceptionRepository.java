package com.parking_service.parking_service.operationalexception;

import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface OperationalExceptionRepository
        extends JpaRepository<OperationalException, Integer>, JpaSpecificationExecutor<OperationalException> {

    @EntityGraph(attributePaths = {"createdByAccount", "handledByAccount"})
    Optional<OperationalException> findWithAccountByExceptionId(Integer exceptionId);

    @Override
    @EntityGraph(attributePaths = {"createdByAccount", "handledByAccount"})
    Page<OperationalException> findAll(@Nullable Specification<OperationalException> spec, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"createdByAccount", "handledByAccount"})
    java.util.List<OperationalException> findAll(@Nullable Specification<OperationalException> spec, Sort sort);
}
