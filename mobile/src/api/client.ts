import { Platform } from 'react-native';
import Constants from 'expo-constants';
import * as SecureStore from 'expo-secure-store';
import AsyncStorage from '@react-native-async-storage/async-storage';
import { ENDPOINTS } from './endpoints';

const TOKEN_STORAGE_KEY = 'sp_auth_token';

function resolveApiBaseUrl(): string {
  const envUrl = process.env.EXPO_PUBLIC_API_BASE_URL?.trim();
  if (envUrl) {
    return envUrl.replace(/\/+$/, '');
  }

  if (Platform.OS !== 'web') {
    const expoConfig = Constants.expoConfig as { hostUri?: string } | null;
    const manifestDebugger = (Constants as unknown as {
      manifest2?: { extra?: { expoClient?: { hostUri?: string } } };
      manifest?: { debuggerHost?: string };
    });
    const hostUri =
      expoConfig?.hostUri ??
      manifestDebugger.manifest2?.extra?.expoClient?.hostUri ??
      manifestDebugger.manifest?.debuggerHost;

    if (hostUri) {
      const host = hostUri.split(':')[0]?.trim();
      if (host && host !== 'localhost' && host !== '127.0.0.1') {
        return `http://${host}:8080`;
      }
    }
  }

  if (Platform.OS === 'android') {
    return 'http://10.0.2.2:8080';
  }
  return 'http://localhost:8080';
}

export const API_BASE_URL = resolveApiBaseUrl();

export function resolveAssetUrl(path?: string | null): string | null {
  if (!path) return null;
  const trimmed = path.trim();
  if (!trimmed) return null;
  if (/^https?:\/\//i.test(trimmed)) return trimmed;
  return `${API_BASE_URL}${trimmed.startsWith('/') ? '' : '/'}${trimmed}`;
}

export async function getStoredToken(): Promise<string | null> {
  try {
    if (Platform.OS === 'web') {
      return await AsyncStorage.getItem(TOKEN_STORAGE_KEY);
    }
    return await SecureStore.getItemAsync(TOKEN_STORAGE_KEY);
  } catch {
    return null;
  }
}

export async function setStoredToken(token: string): Promise<void> {
  if (Platform.OS === 'web') {
    await AsyncStorage.setItem(TOKEN_STORAGE_KEY, token);
    return;
  }
  await SecureStore.setItemAsync(TOKEN_STORAGE_KEY, token);
}

export async function clearStoredToken(): Promise<void> {
  try {
    if (Platform.OS === 'web') {
      await AsyncStorage.removeItem(TOKEN_STORAGE_KEY);
      return;
    }
    await SecureStore.deleteItemAsync(TOKEN_STORAGE_KEY);
  } catch {
    // Ignore delete errors
  }
}

export class ApiError extends Error {
  status: number;
  errorKey?: string;

  constructor(message: string, status: number, errorKey?: string) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.errorKey = errorKey;
  }
}

type UnauthorizedHandler = () => void;
let unauthorizedHandler: UnauthorizedHandler | null = null;

export function setUnauthorizedHandler(handler: UnauthorizedHandler | null): void {
  unauthorizedHandler = handler;
}

let refreshPromise: Promise<string | null> | null = null;

async function attemptTokenRefresh(currentToken: string): Promise<string | null> {
  if (refreshPromise) return refreshPromise;

  refreshPromise = (async () => {
    try {
      const res = await fetch(`${API_BASE_URL}${ENDPOINTS.auth.refresh}`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${currentToken}`,
        },
      });
      if (!res.ok) return null;
      const data = await res.json();
      const nextToken = data?.token || data?.access_token;
      if (typeof nextToken === 'string' && nextToken.trim()) {
        await setStoredToken(nextToken.trim());
        return nextToken.trim();
      }
      return null;
    } catch {
      return null;
    } finally {
      refreshPromise = null;
    }
  })();

  return refreshPromise;
}

export interface ApiRequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';
  body?: unknown;
  headers?: Record<string, string>;
  skipAuth?: boolean;
  _retried?: boolean;
}

export async function apiRequest<T = Record<string, unknown>>(
  path: string,
  options: ApiRequestOptions = {},
): Promise<T> {
  const { method = 'GET', body, headers = {}, skipAuth = false, _retried = false } = options;

  const token = skipAuth ? null : await getStoredToken();
  const requestHeaders: Record<string, string> = {
    Accept: 'application/json',
    ...headers,
  };

  if (body !== undefined && !requestHeaders['Content-Type']) {
    requestHeaders['Content-Type'] = 'application/json';
  }
  if (token) {
    requestHeaders.Authorization = `Bearer ${token}`;
  }

  let response: Response;
  try {
    response = await fetch(`${API_BASE_URL}${path}`, {
      method,
      headers: requestHeaders,
      body: body !== undefined ? JSON.stringify(body) : undefined,
    });
  } catch {
    throw new ApiError(
      `Unable to reach server at ${API_BASE_URL}. Ensure the backend is running.`,
      0,
      'NETWORK_ERROR',
    );
  }

  const contentType = response.headers.get('content-type') || '';
  const data = contentType.includes('application/json')
    ? await response.json().catch(() => ({}))
    : { message: await response.text().catch(() => '') };

  const isRefreshEligible =
    response.status === 401 &&
    !skipAuth &&
    !_retried &&
    Boolean(token) &&
    path !== ENDPOINTS.auth.refresh &&
    path !== ENDPOINTS.auth.login &&
    path !== ENDPOINTS.auth.register &&
    path !== ENDPOINTS.auth.logout;

  if (isRefreshEligible && token) {
    const newToken = await attemptTokenRefresh(token);
    if (newToken) {
      return apiRequest<T>(path, { ...options, _retried: true });
    }
    await clearStoredToken();
    unauthorizedHandler?.();
  } else if (response.status === 401 && !skipAuth && token && path !== ENDPOINTS.auth.logout) {
    await clearStoredToken();
    unauthorizedHandler?.();
  }

  if (!response.ok || data?.success === false) {
    const message =
      (typeof data?.message === 'string' && data.message.trim()) ||
      `Request failed (${response.status})`;
    throw new ApiError(message, response.status, data?.errorKey);
  }

  return data as T;
}
