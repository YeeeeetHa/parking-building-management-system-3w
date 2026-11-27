package com.parking_service.parking_service.parkingplot.dto;

import java.math.BigDecimal;
import java.util.List;

public record CreateParkingPlotRequest(
        String name,
        String addressLine,
        String wardDistrict,
        String city,
        BigDecimal latitude,
        BigDecimal longitude,
        Integer totalCapacity,
        Boolean isOpen24h,
        String operatingHours,
        String contactPhone,
        String additionalInfo,
        List<String> amenities,
        Boolean saveAsDraft,
        List<VehicleFeeInput> vehicleFees) {
}
