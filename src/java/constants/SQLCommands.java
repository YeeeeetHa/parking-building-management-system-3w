package constants;

/**
 * Centralized repository for all JPQL / native PostgreSQL query strings used across
 * the application.
 */
public final class SQLCommands {

    private SQLCommands() {
    }

    // =========================================================================
    // ForgotPasswordController  (POST /api/v1/auth/staff/forgot-password)
    // =========================================================================

    public static final String ACTIVE_STAFF_BY_EMAIL =
        "SELECT s FROM Staff s WHERE LOWER(s.email) = LOWER(:email) "
        + "AND UPPER(s.status) = 'ACTIVE'";

    public static final String ACTIVE_STAFF_BY_NAME_AND_EMAIL =
        "SELECT s FROM Staff s WHERE LOWER(s.name) = LOWER(:name) "
        + "AND LOWER(s.email) = LOWER(:email) "
        + "AND UPPER(s.status) = 'ACTIVE'";

    // =========================================================================
    // StaffManagementController  (/api/v1/staff, /api/v1/staff/*)
    // =========================================================================

    public static final String STAFF_LIST_ALL =
        "SELECT s FROM Staff s ORDER BY s.staffId";

    public static final String STAFF_COUNT_BY_NAME_OR_EMAIL =
        "SELECT COUNT(s) FROM Staff s "
        + "WHERE (LOWER(s.name) = LOWER(:name) OR LOWER(s.email) = LOWER(:email))";

    public static final String STAFF_COUNT_BY_NAME_OR_EMAIL_EXCLUDING =
        "SELECT COUNT(s) FROM Staff s "
        + "WHERE (LOWER(s.name) = LOWER(:name) OR LOWER(s.email) = LOWER(:email)) "
        + "AND s.staffId <> :excludeId";

    // =========================================================================
    // LoginAPIController  (POST /api/v1/auth/staff/login)
    // =========================================================================

    public static final String STAFF_LOGIN_CANDIDATES =
        "SELECT s FROM Staff s WHERE LOWER(s.name) = LOWER(:input) "
        + "OR LOWER(s.email) = LOWER(:input) "
        + "OR s.phone = :input";

    // =========================================================================
    // Config & Audit controllers
    // =========================================================================

    public static final String SYSTEM_CONFIG_LIST =
        "SELECT s FROM SystemConfig s ORDER BY s.configKey";

    public static final String AUDIT_FOR_TARGET =
        "SELECT a FROM Auditlog a WHERE a.targetType = :targetType AND a.targetId = :targetId "
        + "ORDER BY a.createdAt";

    public static final String INSERT_AUDIT_LOG =
        "INSERT INTO audit_log (staff_id, action, target_type, target_id, detail) "
        + "VALUES (?1, ?2, ?3, ?4, ?5)";
}
