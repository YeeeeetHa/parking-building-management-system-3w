package com.parking_service.parking_service.account;

/**
 * Unified account classification stored in {@code account.account_type}.
 */
public enum AccountType {
    CUSTOMER,
    PARKING_OWNER,
    ADMIN;

    public static AccountType fromRaw(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        try {
            return AccountType.valueOf(raw.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
