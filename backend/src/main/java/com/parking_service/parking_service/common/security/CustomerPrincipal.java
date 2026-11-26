package com.parking_service.parking_service.common.security;

public record CustomerPrincipal(Integer customerId, String token) {
}
