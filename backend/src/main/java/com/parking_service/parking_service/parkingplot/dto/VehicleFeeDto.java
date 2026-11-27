package com.parking_service.parking_service.parkingplot.dto;

import java.math.BigDecimal;

public record VehicleFeeDto(
        Integer plotFeeId,
        Short vehicleTypeId,
        String vehicleTypeCode,
        String vehicleTypeName,
        String iconName,
        Integer capacity,
        String pricingModel,
        BigDecimal baseFee,
        BigDecimal extraHourFee,
        BigDecimal dailyMaxFee,
        BigDecimal overnightFee,
        BigDecimal monthlyFee,
        String currency,
        String feeNote,
        boolean isActive) {
}
