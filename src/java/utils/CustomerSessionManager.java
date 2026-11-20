package utils;

import constants.ParkingConstants;

/**
 * Manages in-memory customer session tokens (create, validate, touch, revoke).
 * Keeps customer session management completely distinct from staff session management for enhanced security.
 *
 * @author SmartParking Team
 */
public class CustomerSessionManager {

    private static final TokenSessionStore<Integer> STORE =
            new TokenSessionStore<>(ParkingConstants.SESSION_TOKEN_TTL_MILLIS);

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
        STORE.save(token, customerId);
    }

    /**
     * Removes a token from the active session registry.
     *
     * @param token access token to invalidate
     */
    public void invalidateToken(String token) {
        STORE.invalidate(token);
    }

    /**
     * Resolves an access token to its corresponding Customer ID, verifying expiration.
     *
     * @param token access token string
     * @return Integer customer ID or null if token is missing, invalid, or expired
     */
    public Integer getCustomerIdByToken(String token) {
        return STORE.get(token);
    }

    /**
     * Extends the expiration timestamp of an active session token (sliding window).
     *
     * @param token active access token
     */
    public void touchToken(String token) {
        STORE.touch(token);
    }
}
