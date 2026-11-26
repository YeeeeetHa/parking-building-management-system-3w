package com.parking_service.parking_service.operationalexception;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.jspecify.annotations.Nullable;

public interface OperationalExceptionRepository
        extends JpaRepository<OperationalException, Integer>, JpaSpecificationExecutor<OperationalException> {

    @EntityGraph(attributePaths = {"createdByStaff", "handledByStaff"})
    Optional<OperationalException> findWithStaffByExceptionId(Integer exceptionId);

    @Override
    @EntityGraph(attributePaths = {"createdByStaff", "handledByStaff"})
    Page<OperationalException> findAll(@Nullable Specification<OperationalException> spec, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"createdByStaff", "handledByStaff"})
    java.util.List<OperationalException> findAll(@Nullable Specification<OperationalException> spec, Sort sort);
}
