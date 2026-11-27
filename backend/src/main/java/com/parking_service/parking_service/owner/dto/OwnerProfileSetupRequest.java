package com.parking_service.parking_service.owner.dto;

public record OwnerProfileSetupRequest(
        String name,
        String phone,
        String businessName,
        String identityCard,
        String address,
        String supportEmail,
        String description) {
}
