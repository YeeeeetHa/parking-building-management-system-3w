package com.parking_service.parking_service.parkingplot.dto;

import java.math.BigDecimal;

public record GeocodeResult(
        String displayName,
        String addressLine,
        String wardDistrict,
        String city,
        BigDecimal latitude,
        BigDecimal longitude) {
}
