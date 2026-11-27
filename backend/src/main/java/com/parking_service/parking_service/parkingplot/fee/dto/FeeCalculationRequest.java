package com.parking_service.parking_service.parkingplot.fee.dto;

import java.time.LocalDateTime;

public record FeeCalculationRequest(
        Short vehicleTypeId,
        LocalDateTime checkInTime,
        LocalDateTime checkOutTime,
        Long durationMinutes) {
}
