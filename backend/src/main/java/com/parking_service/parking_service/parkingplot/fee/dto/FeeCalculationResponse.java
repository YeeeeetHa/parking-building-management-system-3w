package com.parking_service.parking_service.parkingplot.fee.dto;

import java.math.BigDecimal;
import java.util.List;

public record FeeCalculationResponse(
        Integer plotId,
        Short vehicleTypeId,
        String vehicleTypeName,
        String pricingModel,
        String currency,
        long durationMinutes,
        long billableHours,
        long billableDays,
        long overnightNights,
        BigDecimal dailyCapSavings,
        BigDecimal totalFee,
        BigDecimal monthlyFee,
        boolean monthlyPassRecommended,
        List<FeeLineItem> breakdown) {
}
