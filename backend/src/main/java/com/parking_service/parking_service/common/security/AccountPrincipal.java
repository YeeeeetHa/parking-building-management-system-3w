package com.parking_service.parking_service.common.security;

/**
 * Authenticated principal stored in Spring Security context for unified {@code account} sessions.
 */
public record AccountPrincipal(Integer accountId, String accountType) {
}
