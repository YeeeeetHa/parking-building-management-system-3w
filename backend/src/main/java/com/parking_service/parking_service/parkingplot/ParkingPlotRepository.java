package com.parking_service.parking_service.parkingplot;

import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ParkingPlotRepository
        extends JpaRepository<ParkingPlot, Integer>, JpaSpecificationExecutor<ParkingPlot> {

    @EntityGraph(attributePaths = {"owner", "moderatedBy"})
    Optional<ParkingPlot> findWithOwnerByPlotId(Integer plotId);

    List<ParkingPlot> findByOwnerAccountIdAndStatusNotOrderByUpdatedAtDescPlotIdDesc(
            Integer ownerAccountId, String excludedStatus);

    List<ParkingPlot> findByOwnerAccountIdAndStatusOrderByUpdatedAtDescPlotIdDesc(
            Integer ownerAccountId, String status);

    long countByOwnerAccountIdAndStatusNot(Integer ownerAccountId, String excludedStatus);

    long countByOwnerAccountIdAndStatus(Integer ownerAccountId, String status);

    @Override
    @EntityGraph(attributePaths = {"owner"})
    Page<ParkingPlot> findAll(@Nullable Specification<ParkingPlot> spec, Pageable pageable);
}
