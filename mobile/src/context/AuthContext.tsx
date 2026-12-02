import React, {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';
import {
  apiRequest,
  clearStoredToken,
  getStoredToken,
  setStoredToken,
  setUnauthorizedHandler,
} from '../api/client';
import { ENDPOINTS } from '../api/endpoints';
import type {
  AccountSummary,
  AuthSessionResponse,
  BackendAccountType,
  RegisterPayload,
} from '../types/auth';

interface AuthContextValue {
  isHydrating: boolean;
  isAuthenticated: boolean;
  token: string | null;
  accountType: BackendAccountType | null;
  profileCompleted: boolean;
  account: AccountSummary | null;
  login: (email: string, password: string) => Promise<void>;
  register: (payload: RegisterPayload) => Promise<void>;
  logout: () => Promise<void>;
  refreshMe: () => Promise<void>;
  refreshProfile: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [isHydrating, setIsHydrating] = useState(true);
  const [token, setToken] = useState<string | null>(null);
  const [accountType, setAccountType] = useState<BackendAccountType | null>(null);
  const [profileCompleted, setProfileCompleted] = useState(true);
  const [account, setAccount] = useState<AccountSummary | null>(null);

  const clearSession = useCallback(async () => {
    await clearStoredToken();
    setToken(null);
    setAccountType(null);
    setProfileCompleted(true);
    setAccount(null);
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(() => {
      void clearSession();
    });
    return () => {
      setUnauthorizedHandler(null);
    };
  }, [clearSession]);

  const applySession = useCallback(
    async (sessionToken: string, data: AuthSessionResponse) => {
      await setStoredToken(sessionToken);
      const resolvedType = (data.accountType || data.account?.accountType || 'CUSTOMER') as BackendAccountType;
      const resolvedCompleted = Boolean(
        data.profileCompleted ?? data.account?.profileCompleted ?? resolvedType !== 'PARKING_OWNER',
      );
      setToken(sessionToken);
      setAccountType(resolvedType);
      setProfileCompleted(resolvedCompleted);
      setAccount(data.account ?? null);
    },
    [],
  );

  const refreshMe = useCallback(async () => {
    const stored = await getStoredToken();
    if (!stored) {
      await clearSession();
      return;
    }
    const me = await apiRequest<AuthSessionResponse>(ENDPOINTS.auth.me);
    const currentToken = (await getStoredToken()) || stored;
    await applySession(currentToken, me);
  }, [applySession, clearSession]);

  const refreshProfile = useCallback(async () => {
    const data = await apiRequest<AuthSessionResponse>(ENDPOINTS.me.profile);
    if (data.account) {
      setAccount(data.account);
      setAccountType((data.accountType || data.account.accountType) as BackendAccountType);
      setProfileCompleted(Boolean(data.profileCompleted ?? data.account.profileCompleted));
    }
  }, []);

  useEffect(() => {
    let active = true;
    async function hydrate() {
      try {
        const stored = await getStoredToken();
        if (!stored) {
          return;
        }
        const me = await apiRequest<AuthSessionResponse>(ENDPOINTS.auth.me);
        const latestToken = (await getStoredToken()) || stored;
        if (active) {
          await applySession(latestToken, me);
        }
      } catch {
        if (active) {
          await clearSession();
        }
      } finally {
        if (active) {
          setIsHydrating(false);
        }
      }
    }
    void hydrate();
    return () => {
      active = false;
    };
  }, [applySession, clearSession]);

  const login = useCallback(
    async (email: string, password: string) => {
      const data = await apiRequest<AuthSessionResponse>(ENDPOINTS.auth.login, {
        method: 'POST',
        skipAuth: true,
        body: { email: email.trim().toLowerCase(), password },
      });
      const sessionToken = data.token || data.access_token;
      if (!sessionToken) {
        throw new Error('Authentication succeeded without a session token.');
      }
      await applySession(sessionToken, data);
    },
    [applySession],
  );

  const register = useCallback(
    async (payload: RegisterPayload) => {
      const data = await apiRequest<AuthSessionResponse>(ENDPOINTS.auth.register, {
        method: 'POST',
        skipAuth: true,
        body: {
          ...payload,
          name: payload.name.trim(),
          email: payload.email.trim().toLowerCase(),
          otp: payload.otp.trim(),
        },
      });
      const sessionToken = data.token || data.access_token;
      if (!sessionToken) {
        throw new Error('Registration succeeded without a session token.');
      }
      await applySession(sessionToken, data);
    },
    [applySession],
  );

  const logout = useCallback(async () => {
    try {
      await apiRequest(ENDPOINTS.auth.logout, { method: 'POST' });
    } catch {
      // Clear local session even if server logout fails
    } finally {
      await clearSession();
    }
  }, [clearSession]);

  const value = useMemo<AuthContextValue>(
    () => ({
      isHydrating,
      isAuthenticated: Boolean(token && accountType),
      token,
      accountType,
      profileCompleted,
      account,
      login,
      register,
      logout,
      refreshMe,
      refreshProfile,
    }),
    [
      isHydrating,
      token,
      accountType,
      profileCompleted,
      account,
      login,
      register,
      logout,
      refreshMe,
      refreshProfile,
    ],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return ctx;
}
