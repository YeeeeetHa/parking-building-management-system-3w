package com.parking_service.parking_service.parkingplot.dto;

import java.math.BigDecimal;
import java.util.List;

public record MapPlotSummary(
        Integer plotId,
        String name,
        String addressLine,
        String wardDistrict,
        String city,
        BigDecimal latitude,
        BigDecimal longitude,
        Integer totalCapacity,
        boolean isOpen24h,
        String operatingHours,
        BigDecimal startingFee,
        String startingPricingModel,
        String coverPhotoUrl,
        List<String> amenities,
        List<VehicleFeeDto> vehicleFees) {
}
