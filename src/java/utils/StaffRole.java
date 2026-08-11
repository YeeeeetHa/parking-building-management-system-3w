package utils;

/**
 * StaffRole — the four permission levels in the system.
 *
 * Used when logging in: the role stored in the DB (as a plain VARCHAR) gets
 * parsed into this enum so the rest of the code can do type-safe comparisons.
 *
 * <p>Hierarchy (highest to lowest access):
 * <ul>
 *   <li>{@code admin}     — full system access, user management, configuration</li>
 *   <li>{@code manager}   — reports, pricing, slot management</li>
 *   <li>{@code staff}     — standard operational tasks</li>
 *   <li>{@code attendant} — check-in / check-out operations only</li>
 * </ul>
 *
 * <p>{@code login.html} maps each role to a different dashboard URL via
 * {@code getDashUrl()}.
 */
public enum StaffRole {
    admin,
    manager,
    staff,
    attendant
}