package com.parking_service.parking_service.parkingplot.dto;

import java.math.BigDecimal;
import java.util.List;

public record AdminPlotSummary(
        Integer plotId,
        Integer ownerAccountId,
        String ownerName,
        String ownerEmail,
        String ownerBusinessName,
        String ownerStatus,
        String name,
        String addressLine,
        String wardDistrict,
        String city,
        BigDecimal latitude,
        BigDecimal longitude,
        Integer totalCapacity,
        boolean isOpen24h,
        String operatingHours,
        String status,
        String moderationNote,
        String moderatedByName,
        String publishedAt,
        String updatedAt,
        List<String> amenities,
        List<VehicleFeeDto> vehicleFees,
        List<PhotoDto> photos) {
}
