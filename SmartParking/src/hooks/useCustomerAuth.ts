import { useSyncExternalStore } from 'react';

export interface CustomerProfile {
  customerId: number;
  name: string;
  email: string;
  phone?: string;
  identityCard?: string;
  address?: string;
  status?: string;
}

interface CustomerAuthState {
  token: string | null;
  customer: CustomerProfile | null;
  isAuthenticated: boolean;
  isLoading: boolean;
}

/* ── Constants ───────────────────────── */

const TOKEN_KEY = 'sp_cust_token';
const PROFILE_KEY = 'sp_cust_profile';
const TIMESTAMP_KEY = 'sp_cust_login_time';
const MAX_CUST_SESSION_DURATION = 86400000; // 24 hours in milliseconds
const AUTH_CHANGE_EVENT = 'smartparking:customer-auth-change';

let cachedSignature = '';
let cachedState: CustomerAuthState = {
  token: null,
  customer: null,
  isAuthenticated: false,
  isLoading: false,
};

/* ── Utilities ───────────────────────── */

// Retrieves the value of a named browser cookie if present
function getCookie(name: string): string | null {
  const match = document.cookie.match(new RegExp(`(?:^|; )${name}=([^;]*)`));
  return match ? decodeURIComponent(match[1]) : null;
}

/* ── Hooks ───────────────────────── */

/**
 * Hook to inspect and access logged-in customer authentication state and profile details.
 * Retrieves tokens and customer attributes from browser local/session storage or auth cookies.
 */
function readCustomerAuthSnapshot(): CustomerAuthState {
  // Validate login expiration timestamp before processing credentials
  const loginTs = localStorage.getItem(TIMESTAMP_KEY) || sessionStorage.getItem(TIMESTAMP_KEY);
  if (loginTs) {
    const elapsed = Date.now() - parseInt(loginTs, 10);
    if (!isNaN(elapsed) && elapsed > MAX_CUST_SESSION_DURATION) {
      clearCustomerAuth();
      return cachedState;
    }
  }

  // Attempts to read JWT from standard customer auth cookie or storage layers
  let token = getCookie('SP_CUST_AUTH');

  if (!token) {
    token = localStorage.getItem(TOKEN_KEY) || sessionStorage.getItem(TOKEN_KEY);
  }

  const rawProfile = localStorage.getItem(PROFILE_KEY) || sessionStorage.getItem(PROFILE_KEY);
  const signature = `${token || ''}\n${rawProfile || ''}`;
  if (signature === cachedSignature) return cachedState;

  let customer: CustomerProfile | null = null;
  if (rawProfile) {
    try {
      customer = JSON.parse(rawProfile);
    } catch {
      // Ignore corrupted JSON profile in storage
    }
  }

  cachedSignature = signature;
  cachedState = {
    token,
    customer,
    isAuthenticated: !!token && !!customer,
    isLoading: false,
  };
  return cachedState;
}

function subscribeToCustomerAuth(onStoreChange: () => void): () => void {
  window.addEventListener(AUTH_CHANGE_EVENT, onStoreChange);
  window.addEventListener('storage', onStoreChange);
  return () => {
    window.removeEventListener(AUTH_CHANGE_EVENT, onStoreChange);
    window.removeEventListener('storage', onStoreChange);
  };
}

function notifyCustomerAuthChanged(): void {
  cachedSignature = '';
  window.dispatchEvent(new Event(AUTH_CHANGE_EVENT));
}

export function useCustomerAuth(): CustomerAuthState {
  return useSyncExternalStore(
    subscribeToCustomerAuth,
    readCustomerAuthSnapshot,
    readCustomerAuthSnapshot,
  );
}

/* ── Global Store Modifiers ───────────────────────── */

/**
 * Persists the authenticated customer profile and JWT session token across storage mechanisms.
 *
 * @param token - Secure session token issued by the auth endpoint
 * @param profile - Verified customer profile attributes
 * @param rememberMe - Whether to persist beyond immediate browser session closure
 */
export function setCustomerAuth(token: string, profile: CustomerProfile, rememberMe = false): void {
  const timestamp = Date.now().toString();
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(PROFILE_KEY);
  localStorage.removeItem(TIMESTAMP_KEY);
  sessionStorage.removeItem(TOKEN_KEY);
  sessionStorage.removeItem(PROFILE_KEY);
  sessionStorage.removeItem(TIMESTAMP_KEY);

  const storage = rememberMe ? localStorage : sessionStorage;
  storage.setItem(TOKEN_KEY, token);
  storage.setItem(PROFILE_KEY, JSON.stringify(profile));
  storage.setItem(TIMESTAMP_KEY, timestamp);

  // No max-age means a browser-session cookie when Remember me is off.
  const persistence = rememberMe ? `; max-age=${86400 * 30}` : '';
  document.cookie = `SP_CUST_AUTH=${encodeURIComponent(token)}; path=/${persistence}; SameSite=Lax`;
  notifyCustomerAuthChanged();
}

/**
 * Clears all customer login tokens, cookies, and profile data from local browser layers.
 */
export function clearCustomerAuth(): void {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(PROFILE_KEY);
  localStorage.removeItem(TIMESTAMP_KEY);
  sessionStorage.removeItem(TOKEN_KEY);
  sessionStorage.removeItem(PROFILE_KEY);
  sessionStorage.removeItem(TIMESTAMP_KEY);

  // Expire customer authentication cookie immediately
  document.cookie = 'SP_CUST_AUTH=; path=/; max-age=0; SameSite=Lax';
  notifyCustomerAuthChanged();
}

/**
 * Updates the stored customer profile details in storage without altering existing auth tokens.
 */
export function updateCustomerProfile(newProfile: CustomerProfile): void {
  if (localStorage.getItem(PROFILE_KEY)) {
    localStorage.setItem(PROFILE_KEY, JSON.stringify(newProfile));
  }
  if (sessionStorage.getItem(PROFILE_KEY)) {
    sessionStorage.setItem(PROFILE_KEY, JSON.stringify(newProfile));
  }
  if (!localStorage.getItem(PROFILE_KEY) && !sessionStorage.getItem(PROFILE_KEY)) {
    localStorage.setItem(PROFILE_KEY, JSON.stringify(newProfile));
  }
  notifyCustomerAuthChanged();
}
