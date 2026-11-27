package com.parking_service.parking_service.parkingplot.dto;

import java.math.BigDecimal;
import java.util.List;

public record PlotDetail(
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
        String contactPhone,
        String additionalInfo,
        String ownerBusinessName,
        String ownerSupportEmail,
        String status,
        String publishedAt,
        List<String> amenities,
        List<VehicleFeeDto> vehicleFees,
        List<PhotoDto> photos) {
}
