package com.parking_service.parking_service.parkingplot;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ParkingPlotPhotoRepository extends JpaRepository<ParkingPlotPhoto, Integer> {

    List<ParkingPlotPhoto> findByPlotPlotIdOrderBySortOrderAscPhotoIdAsc(Integer plotId);

    Optional<ParkingPlotPhoto> findByPhotoIdAndPlotPlotId(Integer photoId, Integer plotId);

    long countByPlotPlotId(Integer plotId);
}
