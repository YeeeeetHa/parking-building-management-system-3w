package com.parking_service.parking_service.parkingplot.dto;

public record VehicleTypeDto(
        Short vehicleTypeId,
        String code,
        String displayName,
        String iconName,
        Short sortOrder) {
}
