/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package utils;

import constants.ParkingConstants;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages in-memory customer session tokens (create, validate, touch, revoke).
 * Keeps customer session management completely distinct from staff session management for enhanced security.
 *
 * @author SmartParking Team
 */
public class CustomerSessionManager {

    private static final long TOKEN_TTL_MILLIS = ParkingConstants.SESSION_TOKEN_TTL_MILLIS;
    private static final ConcurrentHashMap<String, CustomerSessionInfo> activeTokens = new ConcurrentHashMap<>();

    private static final CustomerSessionManager instance = new CustomerSessionManager();

    public static CustomerSessionManager getInstance() {
        return instance;
    }

    private CustomerSessionManager() {
    }

    /**
     * Registers a new session token for the specified customer ID.
     *
     * @param customerId ID of the authenticated customer
     * @param token generated access token string
     */
    public void saveToken(Integer customerId, String token) {
        if (customerId != null && token != null) {
            activeTokens.put(token, new CustomerSessionInfo(customerId, System.currentTimeMillis() + TOKEN_TTL_MILLIS));
        }
    }

    /**
     * Removes a token from the active session registry.
     *
     * @param token access token to invalidate
     */
    public void invalidateToken(String token) {
        if (token != null) {
            activeTokens.remove(token);
        }
    }

    /**
     * Resolves an access token to its corresponding Customer ID, verifying expiration.
     *
     * @param token access token string
     * @return Integer customer ID or null if token is missing, invalid, or expired
     */
    public Integer getCustomerIdByToken(String token) {
        if (token == null) {
            return null;
        }
        CustomerSessionInfo session = activeTokens.get(token);
        if (session == null) {
            return null;
        }
        if (session.expiresAt < System.currentTimeMillis()) {
            activeTokens.remove(token);
            return null;
        }
        return session.customerId;
    }

    /**
     * Extends the expiration timestamp of an active session token (sliding window).
     *
     * @param token active access token
     */
    public void touchToken(String token) {
        if (token == null) return;
        CustomerSessionInfo session = activeTokens.get(token);
        if (session != null && session.expiresAt > System.currentTimeMillis()) {
            session.expiresAt = System.currentTimeMillis() + TOKEN_TTL_MILLIS;
        }
    }

    private static final class CustomerSessionInfo {
        final Integer customerId;
        long expiresAt;

        CustomerSessionInfo(Integer customerId, long expiresAt) {
            this.customerId = customerId;
            this.expiresAt = expiresAt;
        }
    }
}
