package utils;

import constants.ParkingConstants;
import dao.StaffJpaController;
import java.util.HashSet;
import java.util.Set;

/**
 * Manages in-memory staff session tokens (create, validate, revoke) and
 * resolves the staff role from the database via {@link StaffJpaController}.
 *
 * <p>The underlying token store is {@code static} so that all servlet instances
 * share the same session registry.</p>
 *
 * @author SmartParking Team
 */
public class SessionManager {

    private static final TokenSessionStore<String> STORE =
            new TokenSessionStore<>(ParkingConstants.SESSION_TOKEN_TTL_MILLIS);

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
        STORE.save(token, staffId);
    }

    /**
     * Removes a token from the registry so it can no longer be used.
     *
     * @param token the token to invalidate
     */
    public void invalidateToken(String token) {
        STORE.invalidate(token);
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
        STORE.touch(token);
    }

    // ── Token inspection ─────────────────────────────────────────

    /**
     * Resolves a token to its owning staff identifier.
     *
     * @param token the session token
     * @return the staff ID, or {@code null} if the token is invalid/expired
     */
    public String getStaffIdByToken(String token) {
        return STORE.get(token);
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
            dto.Staff staff = staffDao.findStaff(Integer.valueOf(staffId));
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
        String targetIdStr = String.valueOf(staffId);
        for (String activeStaffId : STORE.activePrincipals()) {
            if (targetIdStr.equals(activeStaffId)) {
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
    public static Set<Integer> getOnlineStaffIds() {
        Set<Integer> online = new HashSet<>();
        for (String activeStaffId : STORE.activePrincipals()) {
            try {
                online.add(Integer.parseInt(activeStaffId.trim()));
            } catch (NumberFormatException ignored) {
            }
        }
        return online;
    }
}
