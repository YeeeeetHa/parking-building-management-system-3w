package com.parking_service.parking_service.common.security;

public record StaffPrincipal(Integer staffId, String role, String token) {
}
