package com.parking_service.parking_service.parkingplot;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VehicleTypeRepository extends JpaRepository<VehicleType, Short> {

    List<VehicleType> findByActiveTrueOrderBySortOrderAscVehicleTypeIdAsc();
}
