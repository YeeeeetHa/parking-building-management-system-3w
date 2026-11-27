import { ENDPOINTS } from '../../api/endpoints'
import { clearAuth as clearUnifiedAuth, readAuthSnapshot } from '../../hooks/useAuth'

type Session = {
  accountId?: number
  accountType?: string
  profileCompleted?: boolean
  email?: string
  fullName?: string
  name?: string
  role?: string
  staffRole?: string
  token?: string
  username?: string
}

export function readSession(): Session {
  const snap = readAuthSnapshot()
  return {
    accountId: snap.account?.accountId,
    accountType: snap.accountType ?? undefined,
    profileCompleted: snap.profileCompleted,
    email: snap.account?.email,
    name: snap.account?.name,
    role: snap.accountType ?? undefined,
    token: snap.token ?? undefined,
  }
}

export function getAuthToken() {
  const snap = readAuthSnapshot()
  return snap.token || ''
}

export function clearAuth() {
  clearUnifiedAuth()
}

async function refreshAuthToken(): Promise<string | null> {
  try {
    const res = await fetch(apiUrl(ENDPOINTS.auth.refresh), {
      method: 'POST',
      credentials: 'same-origin',
    })
    if (!res.ok) return null
    const data = await res.json()
    const newToken = data?.token || data?.access_token
    if (data?.success && newToken) {
      const store = localStorage.getItem('access_token') ? localStorage : sessionStorage
      store.setItem('access_token', newToken)
      const raw = localStorage.getItem('sp_session') || sessionStorage.getItem('sp_session')
      if (raw) {
        try {
          const session = JSON.parse(raw)
          session.token = newToken
          const target = localStorage.getItem('sp_session') ? localStorage : sessionStorage
          target.setItem('sp_session', JSON.stringify(session))
        } catch { /* ignore parse errors */ }
      }
      return newToken
    }
    return null
  } catch {
    return null
  }
}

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

class ApiError extends Error {
  data: any
  constructor(message: string, data: any) {
    super(message)
    this.name = 'ApiError'
    this.data = data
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

  if (response.status === 401) {
    if (path === ENDPOINTS.auth.refresh) {
      clearAuth()
      window.location.replace(`${apiUrl('/login')}`)
      throw new Error('Your session expired. Redirecting to login...')
    }

    if (!refreshPromise) {
      refreshPromise = refreshAuthToken().finally(() => {
        refreshPromise = null
      })
    }

    try {
      const newToken = await refreshPromise
      if (newToken) {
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
          return (retryText ? JSON.parse(retryText) : {}) as T
        }
      }
    } catch { /* fall through to redirect */ }

    clearAuth()
    const currentPath = window.location.pathname + window.location.search
    if (!currentPath.startsWith('/login') && !currentPath.startsWith('/register')) {
      window.location.replace(`${apiUrl(`/login?next=${encodeURIComponent(currentPath)}`)}`)
    }
    throw new Error('Your session expired. Redirecting to login...')
  }

  if (!response.ok) {
    const payload = data as { message?: string; error?: string } | null
    const message = payload && typeof payload === 'object' && payload.message ? payload.message : `Request failed (${response.status})`
    throw new ApiError(message, payload)
  }

  return data as T
}

export function formatDate(value?: string | null) {
  if (!value) return '-'
  const parsed = new Date(value)
  if (Number.isNaN(parsed.getTime())) return String(value).replace('T', ' ').slice(0, 16)
  return parsed.toLocaleString('en-GB', {
    year: 'numeric',
    month: 'short',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
  })
}

export function statusBadgeClass(status?: string | null) {
  const s = (status || '').trim().toUpperCase()
  if (['ACTIVE', 'PUBLISHED', 'RESOLVED', 'CONFIRMED', 'APPROVED', 'COMPLETED'].includes(s)) return 'bg-success-subtle text-success border border-success-subtle'
  if (['PENDING', 'PENDING_REVIEW', 'IN_PROGRESS', 'PROCESSING', 'ACKNOWLEDGED', 'PAUSED', 'DRAFT'].includes(s)) return 'bg-warning-subtle text-warning-emphasis border border-warning-subtle'
  if (['LOCKED', 'SUSPENDED', 'REJECTED', 'FAILED', 'DELETED', 'ARCHIVED', 'INACTIVE'].includes(s)) return 'bg-danger-subtle text-danger border border-danger-subtle'
  return 'bg-secondary-subtle text-secondary border border-secondary-subtle'
}
