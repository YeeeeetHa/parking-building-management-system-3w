package com.parking_service.parking_service.parkingplot.fee.dto;

import java.math.BigDecimal;

public record FeeLineItem(
        String label,
        long quantity,
        BigDecimal unitFee,
        BigDecimal amount) {
}
