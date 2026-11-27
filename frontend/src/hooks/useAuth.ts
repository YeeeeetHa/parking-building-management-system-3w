import { useCallback, useEffect, useState } from 'react';
import type { AccountSummary, AccountType } from '../types/parkingPlot';

export type { AccountType };

export interface StoredSession {
  authenticated: boolean;
  accountId?: number;
  accountType: AccountType;
  profileCompleted: boolean;
  name?: string;
  email?: string;
  token?: string;
  account?: AccountSummary;
  loginTime?: string;
}

interface AuthState {
  token: string | null;
  accountType: AccountType | null;
  role: AccountType | null;
  profileCompleted: boolean;
  account: AccountSummary | null;
  isAuthenticated: boolean;
  isLoading: boolean;
}

const SESSION_KEY = 'sp_session';
const ROLE_STORAGE_KEY = 'sp_user_role';
const TIMESTAMP_KEY = 'sp_user_login_time';
const AUTH_EVENT = 'sp:auth-changed';
const MAX_SESSION_DURATION = 86_400_000;
const VALID_TYPES: AccountType[] = ['customer', 'parking_owner', 'admin'];

function normalizeAccountType(raw?: string | null): AccountType | null {
  if (!raw) return null;
  const lower = raw.trim().toLowerCase();
  return VALID_TYPES.includes(lower as AccountType) ? (lower as AccountType) : null;
}

function getCookie(name: string): string | null {
  const match = document.cookie.match(new RegExp(`(?:^|; )${name}=([^;]*)`));
  return match ? decodeURIComponent(match[1]) : null;
}

export function readAuthSnapshot(): AuthState {
  const loginTimestamp = localStorage.getItem(TIMESTAMP_KEY) || sessionStorage.getItem(TIMESTAMP_KEY);
  if (loginTimestamp) {
    const elapsed = Date.now() - parseInt(loginTimestamp, 10);
    if (!Number.isNaN(elapsed) && elapsed > MAX_SESSION_DURATION) {
      clearAuth();
      return {
        token: null,
        accountType: null,
        role: null,
        profileCompleted: false,
        account: null,
        isAuthenticated: false,
        isLoading: false,
      };
    }
  }

  let parsedSession: Partial<StoredSession> | null = null;
  try {
    const raw = sessionStorage.getItem(SESSION_KEY) || localStorage.getItem(SESSION_KEY);
    if (raw) parsedSession = JSON.parse(raw) as Partial<StoredSession>;
  } catch {
    parsedSession = null;
  }

  const token =
    getCookie('SP_AUTH') ||
    sessionStorage.getItem('access_token') ||
    localStorage.getItem('access_token') ||
    parsedSession?.token ||
    null;

  const accountType =
    normalizeAccountType(parsedSession?.accountType) ||
    normalizeAccountType(parsedSession?.account?.accountType) ||
    normalizeAccountType(localStorage.getItem(ROLE_STORAGE_KEY));

  const profileCompleted = Boolean(
    parsedSession?.profileCompleted ?? parsedSession?.account?.profileCompleted ?? (accountType !== 'parking_owner'),
  );

  const account = parsedSession?.account ?? null;
  const isAuthenticated = Boolean(accountType && (token || parsedSession?.authenticated));

  return {
    token,
    accountType,
    role: accountType,
    profileCompleted,
    account,
    isAuthenticated,
    isLoading: false,
  };
}

export function useAuth(): AuthState & { refreshAuth: () => void } {
  const [state, setState] = useState<AuthState>(() => readAuthSnapshot());

  const refreshAuth = useCallback(() => {
    setState(readAuthSnapshot());
  }, []);

  useEffect(() => {
    const handler = () => setState(readAuthSnapshot());
    window.addEventListener(AUTH_EVENT, handler);
    window.addEventListener('storage', handler);
    return () => {
      window.removeEventListener(AUTH_EVENT, handler);
      window.removeEventListener('storage', handler);
    };
  }, []);

  return { ...state, refreshAuth };
}

export function setAuthSession(payload: {
  token?: string;
  accountType: string;
  profileCompleted: boolean;
  account?: AccountSummary | null;
}): void {
  const normalizedType = normalizeAccountType(payload.accountType) ?? 'customer';
  const session: StoredSession = {
    authenticated: true,
    accountId: payload.account?.accountId,
    accountType: normalizedType,
    profileCompleted: Boolean(payload.profileCompleted),
    name: payload.account?.name,
    email: payload.account?.email,
    token: payload.token,
    account: payload.account ?? undefined,
    loginTime: new Date().toISOString(),
  };

  const json = JSON.stringify(session);
  localStorage.setItem(SESSION_KEY, json);
  sessionStorage.setItem(SESSION_KEY, json);
  localStorage.setItem(ROLE_STORAGE_KEY, normalizedType);
  localStorage.setItem(TIMESTAMP_KEY, Date.now().toString());
  sessionStorage.setItem(TIMESTAMP_KEY, Date.now().toString());
  if (payload.token) {
    localStorage.setItem('access_token', payload.token);
    sessionStorage.setItem('access_token', payload.token);
  }
  window.dispatchEvent(new Event(AUTH_EVENT));
}

export function setOwnerProfileCompleted(completed: boolean, updatedAccount?: AccountSummary | null): void {
  const current = readAuthSnapshot();
  if (!current.accountType) return;
  setAuthSession({
    token: current.token ?? undefined,
    accountType: current.accountType,
    profileCompleted: completed,
    account: updatedAccount ?? (current.account ? { ...current.account, profileCompleted: completed } : null),
  });
}

export function clearAuth(): void {
  localStorage.removeItem(ROLE_STORAGE_KEY);
  localStorage.removeItem(TIMESTAMP_KEY);
  localStorage.removeItem('access_token');
  localStorage.removeItem('accessToken');
  localStorage.removeItem('role');
  localStorage.removeItem(SESSION_KEY);
  localStorage.removeItem('sp_customer_session');
  localStorage.removeItem('sp_customer_token');
  sessionStorage.removeItem(TIMESTAMP_KEY);
  sessionStorage.removeItem('access_token');
  sessionStorage.removeItem('accessToken');
  sessionStorage.removeItem('role');
  sessionStorage.removeItem(SESSION_KEY);
  sessionStorage.removeItem('sp_customer_session');
  sessionStorage.removeItem('sp_customer_token');
  window.dispatchEvent(new Event(AUTH_EVENT));
}
