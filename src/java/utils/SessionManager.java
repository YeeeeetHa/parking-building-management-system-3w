package utils;

import constants.ParkingConstants;
import dao.StaffJpaController;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages in-memory staff session tokens (create, validate, revoke) and
 * resolves the staff role from the database via {@link StaffJpaController}.
 *
 * <p>The underlying token map is {@code static} so that all servlet instances
 * share the same session registry — matching the behaviour of the legacy
 * {@code dao_old.StaffDAO}.</p>
 *
 * @author SmartParking Team
 */
public class SessionManager {

    private static final long TOKEN_TTL_MILLIS = ParkingConstants.SESSION_TOKEN_TTL_MILLIS;
    private static final ConcurrentHashMap<String, SessionInfo> activeTokens = new ConcurrentHashMap<>();

    private final StaffJpaController staffDao;

    /**
     * Creates a session manager backed by the supplied JPA controller.
     *
     * @param staffDao the staff JPA controller used for role lookups
     */
    public SessionManager(StaffJpaController staffDao) {
        this.staffDao = staffDao;
    }

    // ── Token lifecycle ──────────────────────────────────────────

    /**
     * Registers a new session token for the given staff member.
     *
     * @param staffId the staff identifier
     * @param token   the generated token string
     */
    public void saveUserToken(String staffId, String token) {
        if (staffId != null && token != null) {
            activeTokens.put(token, new SessionInfo(staffId, System.currentTimeMillis() + TOKEN_TTL_MILLIS));
        }
    }

    /**
     * Removes a token from the registry so it can no longer be used.
     *
     * @param token the token to invalidate
     */
    public void invalidateToken(String token) {
        if (token != null) {
            activeTokens.remove(token);
        }
    }

    /**
     * Checks whether a token exists and has not expired.
     *
     * @param token the token to validate
     * @return {@code true} if the token is known and still valid
     */
    public boolean isValidToken(String token) {
        return getStaffIdByToken(token) != null;
    }

    /**
     * Extends the expiration of an active token (sliding expiration).
     * Should be called on each authenticated request to keep the session alive.
     *
     * @param token the active session token to extend
     */
    public void touchToken(String token) {
        if (token == null) return;
        SessionInfo session = activeTokens.get(token);
        if (session != null && session.expiresAt > System.currentTimeMillis()) {
            session.expiresAt = System.currentTimeMillis() + TOKEN_TTL_MILLIS;
        }
    }

    // ── Token inspection ─────────────────────────────────────────

    /**
     * Resolves a token to its owning staff identifier.
     *
     * @param token the session token
     * @return the staff ID, or {@code null} if the token is invalid/expired
     */
    public String getStaffIdByToken(String token) {
        if (token == null) {
            return null;
        }
        SessionInfo session = activeTokens.get(token);
        if (session == null) {
            return null;
        }
        if (session.expiresAt < System.currentTimeMillis()) {
            activeTokens.remove(token);
            return null;
        }
        return session.staffId;
    }

    /**
     * Resolves a token to the associated staff role by querying the database.
     *
     * @param token the session token
     * @return the role name, or {@code null} if the token is invalid or the
     *         staff member is no longer active
     */
    public String getRoleByToken(String token) {
        String staffId = getStaffIdByToken(token);
        if (staffId == null) {
            return null;
        }
        try {
            Integer id = Integer.valueOf(staffId);
            dto.Staff staff = staffDao.findStaff(id);
            return staff != null ? staff.getRole() : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Checks whether a specific staff member currently has an active, non-expired session.
     *
     * @param staffId the staff ID
     * @return true if the staff member is currently online
     */
    public static boolean isStaffOnline(int staffId) {
        long now = System.currentTimeMillis();
        String targetIdStr = String.valueOf(staffId);
        for (SessionInfo s : activeTokens.values()) {
            if (s != null && targetIdStr.equals(s.staffId) && s.expiresAt > now) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns a set of all staff IDs currently online with active sessions.
     *
     * @return Set of online staff IDs
     */
    public static java.util.Set<Integer> getOnlineStaffIds() {
        long now = System.currentTimeMillis();
        java.util.Set<Integer> online = new java.util.HashSet<>();
        for (SessionInfo s : activeTokens.values()) {
            if (s != null && s.expiresAt > now && s.staffId != null) {
                try {
                    online.add(Integer.parseInt(s.staffId.trim()));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return online;
    }

    // ── Inner types ──────────────────────────────────────────────

    private static final class SessionInfo {
        final String staffId;
        long expiresAt;

        SessionInfo(String staffId, long expiresAt) {
            this.staffId = staffId;
            this.expiresAt = expiresAt;
        }
    }
}
