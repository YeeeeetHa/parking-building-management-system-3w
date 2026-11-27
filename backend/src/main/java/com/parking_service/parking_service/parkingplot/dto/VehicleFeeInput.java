package com.parking_service.parking_service.parkingplot.dto;

import java.math.BigDecimal;

public record VehicleFeeInput(
        Short vehicleTypeId,
        Integer capacity,
        String pricingModel,
        BigDecimal baseFee,
        BigDecimal extraHourFee,
        BigDecimal dailyMaxFee,
        BigDecimal overnightFee,
        BigDecimal monthlyFee,
        String currency,
        String feeNote,
        Boolean isActive) {
}
