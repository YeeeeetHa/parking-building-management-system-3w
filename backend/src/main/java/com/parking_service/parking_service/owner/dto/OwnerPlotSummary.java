package com.parking_service.parking_service.owner.dto;

public record OwnerPlotSummary(
        long total,
        long published,
        long paused,
        long draft,
        long suspended) {
}
