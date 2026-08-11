export type StaffRole = 'admin' | 'manager' | 'staff' | 'attendant';

interface AuthState {
  token: string | null;
  role: StaffRole | null;
  isAuthenticated: boolean;
  isLoading: boolean;
}

/* ── Constants ───────────────────────── */

const ROLE_STORAGE_KEY = 'sp_user_role';
const TIMESTAMP_KEY = 'sp_user_login_time';
const MAX_SESSION_DURATION = 86400000; // 24 hours in milliseconds
const VALID_ROLES: StaffRole[] = ['admin', 'manager', 'staff', 'attendant'];

/* ── Utilities ───────────────────────── */

// Retrieves the value of a named browser cookie if present
function getCookie(name: string): string | null {
  const match = document.cookie.match(new RegExp(`(?:^|; )${name}=([^;]*)`));
  return match ? decodeURIComponent(match[1]) : null;
}

/* ── Hooks ───────────────────────── */

// Extracts authentication tokens and assigned user roles from browser storage layers
export function useAuth(): AuthState {
  // Check session timestamp to enforce automatic client-side timeout
  const loginTimestamp = localStorage.getItem(TIMESTAMP_KEY) || sessionStorage.getItem(TIMESTAMP_KEY);
  if (loginTimestamp) {
    const elapsed = Date.now() - parseInt(loginTimestamp, 10);
    if (!isNaN(elapsed) && elapsed > MAX_SESSION_DURATION) {
      clearAuth();
      return { token: null, role: null, isAuthenticated: false, isLoading: false };
    }
  }

  // Attempts to read JWT from standard cookie mechanism first
  let token = getCookie('SP_AUTH');
  
  // Falls back to direct local or session storage values if cookie is absent
  if (!token) {
    token = localStorage.getItem('access_token') || sessionStorage.getItem('access_token');
  }
  
  // Falls back to parsing aggregated session JSON payload
  if (!token) {
    try {
      const raw = localStorage.getItem('sp_session') || sessionStorage.getItem('sp_session');
      if (raw) {
        const parsed = JSON.parse(raw);
        if (parsed?.token) token = parsed.token;
      }
    } catch {
      // Ignore payload parsing errors
    }
  }

  // Attempts to read string role identifier from primary storage key
  let storedRole = localStorage.getItem(ROLE_STORAGE_KEY) as StaffRole | null;
  
  // Falls back to parsing aggregated session JSON payload for role
  if (!storedRole) {
    try {
      const raw = localStorage.getItem('sp_session') || sessionStorage.getItem('sp_session');
      if (raw) {
        const parsed = JSON.parse(raw);
        if (parsed?.role) storedRole = parsed.role.trim().toLowerCase() as StaffRole;
      }
    } catch {
      // Ignore payload parsing errors
    }
  }

  // Verifies extracted role string against acceptable backend definitions
  const role = storedRole && VALID_ROLES.includes(storedRole) ? storedRole : null;

  const rawSession = localStorage.getItem('sp_session') || sessionStorage.getItem('sp_session');
  let isSessionActive = false;
  if (rawSession) {
    try {
      const parsed = JSON.parse(rawSession);
      if (parsed?.authenticated) isSessionActive = true;
    } catch {
      // Ignore
    }
  }

  const isAuthenticated = !!role && (!!token || isSessionActive);

  return {
    token,
    role,
    isAuthenticated,
    isLoading: false,
  };
}

/* ── Global Store Modifiers ───────────────────────── */

/** 
 * Persists the validated user role to local browser storage upon successful login.
 */
export function setAuthRole(role: StaffRole): void {
  localStorage.setItem(ROLE_STORAGE_KEY, role);
  localStorage.setItem(TIMESTAMP_KEY, Date.now().toString());
}

/** 
 * Wipes out all local browser session data representing current user login.
 */
export function clearAuth(): void {
  localStorage.removeItem(ROLE_STORAGE_KEY);
  localStorage.removeItem(TIMESTAMP_KEY);
  localStorage.removeItem('access_token');
  localStorage.removeItem('sp_session');
  sessionStorage.removeItem(TIMESTAMP_KEY);
  sessionStorage.removeItem('access_token');
  sessionStorage.removeItem('sp_session');
}

/* ── Access Control ───────────────────────── */

/**
 * Validates whether the currently active user possesses adequate role-based
 * privileges to render or interact with a requested application component.
 *
 * @param userRole - the current user's role string
 * @param featureKey - identifier pointing to a matrix requirement map
 * @returns boolean indication granting or denying system access
 */
export function canAccess(userRole: StaffRole | null, featureKey: string): boolean {
  if (!userRole) return false;

  // Static permission mapping matrix linking feature flags to required user tier definitions
  // Matches internal documentation mapping logic overriding where backend enforcement presides
  const permissions: Record<string, StaffRole[]> = {
    admin_dashboard:       ['admin', 'manager'],
    staff_dashboard:       ['admin', 'manager', 'staff', 'attendant'],
    qr_scan:               ['manager', 'staff', 'attendant'],
    booking_list:          ['admin', 'manager', 'staff', 'attendant'],
    manual_checkin:        ['admin', 'manager', 'staff'],
    walk_in:               ['admin', 'manager', 'staff', 'attendant'],
    approve_booking:       ['admin', 'manager'],
    edit_booking:          ['admin', 'manager'],
    cancel_booking:        ['admin', 'manager'],
    parking_management:    ['admin'],
    slot_maintenance:      ['admin'],
    vehicle_tracking:      ['admin', 'manager', 'staff', 'attendant'],
    feedback_view:         ['admin', 'manager'],
    feedback_update:       ['admin', 'manager'],
    reports:               ['admin', 'manager'],
    system_config:         ['admin'],
    pricing_rules:         ['admin', 'manager'],
    staff_management:      ['admin'],
    refund_exceptions:     ['admin'],
    audit_log:             ['admin'],
    customer_management:   ['admin', 'manager', 'staff'],
    security_setting:      ['admin'],
  };

  const allowed = permissions[featureKey];
  return allowed ? allowed.includes(userRole) : false;
}
