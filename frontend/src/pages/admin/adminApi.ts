import { ENDPOINTS } from '../../api/endpoints'

type Session = {
  email?: string
  fullName?: string
  name?: string
  role?: string
  staffRole?: string
  token?: string
  username?: string
}

const AUTH_KEYS = ['access_token', 'accessToken', 'role', 'sp_session']

export function readSession(): Session {
  try {
    const raw = sessionStorage.getItem('sp_session') || localStorage.getItem('sp_session')
    return raw ? (JSON.parse(raw) as Session) : {}
  } catch {
    return {}
  }
}

export function getAuthToken() {
  const session = readSession()
  return sessionStorage.getItem('access_token')
    || localStorage.getItem('access_token')
    || sessionStorage.getItem('accessToken')
    || localStorage.getItem('accessToken')
    || session.token
    || ''
}

export function clearAuth() {
  AUTH_KEYS.forEach((key) => {
    sessionStorage.removeItem(key)
    localStorage.removeItem(key)
  })
}

/**
 * Silently refreshes the session token via the backend refresh endpoint.
 * Returns the new token on success, or null if refresh failed.
 */
export async function refreshAuthToken(): Promise<string | null> {
  try {
    const res = await fetch(apiUrl(ENDPOINTS.auth.staff.refresh), {
      method: 'POST',
      credentials: 'same-origin',
    })
    if (!res.ok) return null
    const data = await res.json()
    if (data?.success && data?.access_token) {
      // Persist the new token in the same storage the original came from
      const store = localStorage.getItem('access_token') ? localStorage : sessionStorage
      store.setItem('access_token', data.access_token)
      // Also update sp_session if present
      const raw = localStorage.getItem('sp_session') || sessionStorage.getItem('sp_session')
      if (raw) {
        try {
          const session = JSON.parse(raw)
          session.token = data.access_token
          const target = localStorage.getItem('sp_session') ? localStorage : sessionStorage
          target.setItem('sp_session', JSON.stringify(session))
        } catch { /* ignore parse errors */ }
      }
      return data.access_token
    }
    return null
  } catch {
    return null
  }
}

// Module-level promise tracking an active refresh operation to prevent concurrent refresh races
let refreshPromise: Promise<string | null> | null = null

export function apiUrl(path: string) {
  if (path.startsWith('http://') || path.startsWith('https://')) return path

  const envBase = (import.meta.env.VITE_API_BASE_URL as string | undefined)?.trim().replace(/\/$/, '')
  if (envBase) {
    const cleanPath = path.startsWith('/') ? path : `/${path}`
    return `${envBase}${cleanPath}`
  }

  if (path === '/Parking_Slot' || path.startsWith('/Parking_Slot/')) return path
  const context = window.location.pathname === '/Parking_Slot'
    || window.location.pathname.startsWith('/Parking_Slot/')
    ? '/Parking_Slot'
    : ''
  return `${context}${path.startsWith('/') ? path : `/${path}`}`
}

export class ApiError extends Error {
  data: any;
  constructor(message: string, data: any) {
    super(message);
    this.name = 'ApiError';
    this.data = data;
  }
}

export async function requestJson<T>(path: string, options: RequestInit = {}): Promise<T> {
  const headers = new Headers(options.headers)
  const token = getAuthToken()
  if (token) headers.set('Authorization', 'Bearer ' + token)

  const response = await fetch(apiUrl(path), {
    credentials: 'same-origin',
    cache: 'no-store',
    ...options,
    headers,
  })
  const text = await response.text()
  let data: unknown = {}
  if (text) {
    try { data = JSON.parse(text) } catch { data = { message: text } }
  }

  // Handle unauthorized responses — attempt silent token refresh first
  if (response.status === 401) {
    // Avoid refresh loops: if this was already the refresh endpoint, don't retry
    if (path === ENDPOINTS.auth.staff.refresh) {
      clearAuth()
      window.location.replace(`${apiUrl('/login')}`)
      throw new Error('Your session expired. Redirecting to login...')
    }

    // Share a single refresh request among all concurrent 401 callers
    if (!refreshPromise) {
      refreshPromise = refreshAuthToken().finally(() => {
        refreshPromise = null
      })
    }

    try {
      const newToken = await refreshPromise
      if (newToken) {
        // Retry the original request with the refreshed token
        const retryHeaders = new Headers(options.headers)
        retryHeaders.set('Authorization', `Bearer ${newToken}`)
        const retryResponse = await fetch(apiUrl(path), {
          credentials: 'same-origin',
          cache: 'no-store',
          ...options,
          headers: retryHeaders,
        })
        if (retryResponse.ok) {
          const retryText = await retryResponse.text()
          let retryData: unknown = {}
          if (retryText) {
            try { retryData = JSON.parse(retryText) } catch { retryData = { message: retryText } }
          }
          return retryData as T
        }
      }
    } catch {
      // Refresh failed — proceed to clear credentials and redirect below
    }

    clearAuth()
    const redirect = encodeURIComponent(window.location.pathname + window.location.search)
    window.location.replace(`${apiUrl('/login')}?redirect=${redirect}`)
    throw new Error('Your session expired. Redirecting to login...')
  }
  
  // Handle forbidden responses gracefully
  if (response.status === 403) {
    const error = data as { error?: string; errorCode?: string; message?: string }
    throw new ApiError(
      error.message || error.error || 'You do not have permission to perform this action.',
      data,
    )
  }
  
  // Handle functional API errors by throwing ApiError with full JSON payload
  if (!response.ok || (typeof data === 'object' && data !== null && 'success' in data && data.success === false)) {
    const error = data as { error?: string; message?: string }
    throw new ApiError(error.message || error.error || `Request failed (HTTP ${response.status}).`, data)
  }
  
  // Return the properly typed JSON response
  return data as T
}

export function titleCase(value: unknown) {
  return String(value ?? '-').replace(/_/g, ' ').replace(/\b\w/g, (letter) => letter.toUpperCase())
}

export function formatDate(value: unknown) {
  if (!value || value === 'null') return '-'
  const date = new Date(String(value).replace(' ', 'T'))
  return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleString('vi-VN')
}

