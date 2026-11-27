package com.parking_service.parking_service.parkingplot.dto;

public record PhotoDto(
        Integer photoId,
        String fileName,
        String filePath,
        String fileType,
        Integer fileSizeBytes,
        boolean isCover,
        Short sortOrder) {
}
