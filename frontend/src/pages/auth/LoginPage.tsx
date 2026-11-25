import { useState, useEffect, useRef } from 'react'
import { useNavigate, Link } from 'react-router-dom'
import { setAuthRole, type StaffRole } from '../../hooks/useAuth'
import { apiUrl } from '../admin/adminApi'
import { ENDPOINTS } from '../../api/endpoints'
import SuccessOverlay from '../../components/SuccessOverlay'

interface SessionData {
  authenticated: boolean
  staff_id?: string
  staffId?: string
  name: string
  role: string
  token?: string
  loginTime?: string
}

const SESSION_KEY = 'sp_session'
const GOOGLE_GSI_URL = 'https://accounts.google.com/gsi/client?hl=en'

type GoogleCredentialResponse = { credential: string }

declare global {
  interface Window {
    google?: {
      accounts?: {
        id?: {
          initialize: (options: { client_id: string; callback: (response: GoogleCredentialResponse) => void }) => void
          renderButton: (parent: HTMLElement, options: Record<string, unknown>) => void
        }
      }
    }
  }
}

// Checks if the Google Identity Services library is successfully loaded and available in the global window object.
function googleIdentityReady() {
  return Boolean(window.google?.accounts?.id)
}

// Dynamically injects the Google Identity Services script into the document head and returns a promise that resolves upon successful load.
function loadGoogleIdentity(): Promise<void> {
  if (googleIdentityReady()) return Promise.resolve()

  return new Promise((resolve, reject) => {
    const finish = () => googleIdentityReady()
      ? resolve()
      : reject(new Error('Google Identity Services was unavailable after loading.'))
    const fail = () => reject(new Error('Google Identity Services could not be loaded.'))
    const existing = document.querySelector<HTMLScriptElement>('script[data-google-identity-services]')

    if (existing) {
      existing.addEventListener('load', finish, { once: true })
      existing.addEventListener('error', fail, { once: true })
      return
    }

    const script = document.createElement('script')
    script.src = GOOGLE_GSI_URL
    script.async = true
    script.defer = true
    script.dataset.googleIdentityServices = 'true'
    script.addEventListener('load', finish, { once: true })
    script.addEventListener('error', fail, { once: true })
    document.head.appendChild(script)
  })
}

export default function LoginPage() {
  const navigate = useNavigate()

  /* ── State Initialization ───────────────────────── */
  // Holds the username input string provided by the user.
  const [username, setUsername] = useState('')
  // Holds the password input string provided by the user.
  const [password, setPassword] = useState('')
  // Stores the preference for persisting the login session across browser restarts.
  const [rememberMe, setRememberMe] = useState(false)
  // Toggles the visibility state of the password input field.
  const [showPassword, setShowPassword] = useState(false)

  // Tracks the execution state of asynchronous login requests to toggle loading indicators.
  const [loading, setLoading] = useState(false)
  // Stores generalized error messages related to the authentication process.
  const [errorMsg, setErrorMsg] = useState('')
  // Stores validation error messages specifically for the username field.
  const [nameErr, setNameErr] = useState('')
  // Stores validation error messages specifically for the password field.
  const [passErr, setPassErr] = useState('')

  // Controls the rendering of the success overlay modal upon successful authentication.
  const [overlayShow, setOverlayShow] = useState(false)
  // Holds descriptive text informing the user about the Google sign-in functionality status.
  const [googleNote, setGoogleNote] = useState('Use the Google email linked to your staff account.')

  const googleBtnRef = useRef<HTMLDivElement>(null)
  const googleCredentialHandlerRef = useRef<(response: GoogleCredentialResponse) => void>(() => {})
  const rememberMeRef = useRef(rememberMe)

  // Synchronizes the rememberMe state variable with its mutable ref counterpart for access within closures.
  useEffect(() => {
    rememberMeRef.current = rememberMe
  }, [rememberMe])

  // Determines the appropriate dashboard redirect URL based on the authenticated user's role.
  function getDashUrl(role?: string): string {
    const r = String(role || '').trim().toLowerCase()
    if (r === 'admin') return '/admin/staff-management'
    if (r === 'manager') return '/admin/dashboard'
    if (r === 'staff') return '/staff/dashboard'
    if (r === 'attendant') return '/staff/dashboard'
    return '/login'
  }

  /* ── Auto-Login Check ───────────────────────── */
  // Checks local and session storage for an existing valid session on mount, redirecting immediately if authenticated.
  useEffect(() => {
    try {
      const raw = sessionStorage.getItem(SESSION_KEY) || localStorage.getItem(SESSION_KEY)
      if (raw) {
        const s: SessionData = JSON.parse(raw)
        if (s && s.authenticated) {
          navigate(getDashUrl(s.role), { replace: true })
        }
      }
    } catch {
      // Ignore parse errors
    }
  }, [navigate])

  /* ── Authentication Handlers ───────────────────────── */
  // Processes the successful login payload, stores session data in the preferred storage mechanism, and initiates the dashboard redirect.
  const completeLogin = (data: Record<string, any>, fallbackName: string) => {
    const role = String(data.role || '').trim().toLowerCase()
    if (!role) {
      setErrorMsg('Login failed: server did not return role.')
      return
    }

    const session: SessionData = {
      authenticated: true,
      staff_id: data.staff_id || data.staffId || '',
      name: data.name || fallbackName || '',
      role,
      token: data.access_token || '',
      loginTime: new Date().toISOString(),
    }

    localStorage.setItem(SESSION_KEY, JSON.stringify(session))
    sessionStorage.setItem(SESSION_KEY, JSON.stringify(session))
    if (data.access_token) {
      localStorage.setItem('access_token', data.access_token)
      sessionStorage.setItem('access_token', data.access_token)
    }
    setAuthRole(role as StaffRole)

    setOverlayShow(true)
    setTimeout(() => {
      navigate(getDashUrl(session.role), { replace: true })
    }, 1000)
  }

  // Exchanges the Google credential token with the backend for a platform session token and triggers the completion flow.
  const handleGoogleCredential = async (response: GoogleCredentialResponse) => {
    setErrorMsg('')
    try {
      const res = await fetch(apiUrl(ENDPOINTS.auth.staff.google), {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams({ credential: response.credential }),
      })
      const data = await res.json()
      if (!res.ok || !data.success) {
        throw new Error(data.message || 'Google sign-in failed.')
      }
      completeLogin(data, 'Google staff')
    } catch (err: any) {
      setErrorMsg(err.message || 'Google sign-in failed.')
    }
  }
  googleCredentialHandlerRef.current = handleGoogleCredential

  /* ── Google Identity Setup ───────────────────────── */
  // Fetches the Google client configuration from the backend, loads the external script, and renders the standard Google sign-in button.
  useEffect(() => {
    let cancelled = false

    async function initGoogle() {
      try {
        const res = await fetch(apiUrl(ENDPOINTS.auth.staff.google))
        if (!res.ok) return
        const config = await res.json()
        if (!config.enabled || !config.clientId) {
          setGoogleNote('Google sign-in is not configured yet.')
          return
        }

        await loadGoogleIdentity()
        if (cancelled || !window.google?.accounts?.id || !googleBtnRef.current) return

        window.google.accounts.id.initialize({
          client_id: config.clientId,
          callback: (response) => { void googleCredentialHandlerRef.current(response) },
        })

        googleBtnRef.current.replaceChildren()
        window.google.accounts.id.renderButton(googleBtnRef.current, {
          type: 'standard',
          theme: 'outline',
          size: 'large',
          text: 'continue_with',
          shape: 'rectangular',
          width: 330,
          logo_alignment: 'left',
          locale: 'en',
        })
        setGoogleNote('Use the Google email linked to your staff account.')
      } catch {
        if (!cancelled) setGoogleNote('Google sign-in is temporarily unavailable.')
      }
    }
    initGoogle()
    return () => { cancelled = true }
  }, [])

  /* ── Form Validation & Submission ───────────────────────── */
  // Validates the username and password inputs, setting specific errors and returning a boolean indicating form readiness.
  const validate = (): boolean => {
    let valid = true
    setNameErr('')
    setPassErr('')
    setErrorMsg('')

    if (!username.trim()) {
      setNameErr('Phone number or email is required.')
      valid = false
    }
    if (!password.trim()) {
      setPassErr('Password is required.')
      valid = false
    }
    return valid
  }

  // Submits the login credentials to the authentication endpoint, parsing the response and updating the UI state based on success or failure.
  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    if (!validate()) return

    setLoading(true)
    const payload = new URLSearchParams()
    payload.append('name', username.trim())
    payload.append('password', password.trim())

    try {
      const res = await fetch(apiUrl(ENDPOINTS.auth.staff.login), {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: payload.toString(),
      })

      const contentType = res.headers.get('content-type') || ''
      const data = contentType.includes('application/json')
        ? await res.json()
        : { success: false, message: await res.text() }

      if (res.ok && (data.success === true || data.success === 'true' || data.status === 'success')) {
        completeLogin(data, username.trim())
      } else {
        setErrorMsg(data.message || 'Invalid username or password.')
      }
    } catch {
      setErrorMsg('Server communication error.')
    } finally {
      setLoading(false)
    }
  }

  /* ── Render ───────────────────────── */
  return (
    <div className="auth-bg">
      {/* ── Overlay Rendering ───────────────────────── */}
      <SuccessOverlay
        show={overlayShow}
        message="Login successful!"
        subtitle="Redirecting to your dashboard…"
      />

      <div className="auth-card">
        {/* ── Header Rendering ───────────────────────── */}
        <div className="auth-logo-wrap">
          <div className="auth-logo-icon">P</div>
          <div className="auth-logo-title">System Login</div>
          <div className="auth-logo-sub">Staff Only</div>
        </div>

        {/* ── Alert Rendering ───────────────────────── */}
        {errorMsg && (
          <div className="auth-alert auth-alert-error" role="alert">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
              <circle cx="12" cy="12" r="10" />
              <line x1="12" y1="8" x2="12" y2="12" />
              <line x1="12" y1="16" x2="12.01" y2="16" />
            </svg>
            <span>{errorMsg}</span>
          </div>
        )}

        {/* ── Login Form Rendering ───────────────────────── */}
        <form onSubmit={handleSubmit} noValidate>
          {/* ── Phone/Email Field Rendering ───────────────────────── */}
          <div className="auth-field">
            <label className="auth-label" htmlFor="name">Phone number or Email</label>
            <div className="auth-input-wrap">
              <span className="auth-ico">
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                  <path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2" />
                  <circle cx="12" cy="7" r="4" />
                </svg>
              </span>
              <input
                type="text"
                id="name"
                className={`auth-input ${nameErr ? 'border-danger bg-light-danger' : ''}`}
                placeholder="Enter phone number or email"
                maxLength={100}
                autoComplete="username"
                value={username}
                onChange={(e) => {
                  setUsername(e.target.value)
                  setNameErr('')
                }}
              />
            </div>
            {nameErr && (
              <div className="auth-err-msg">
                <span>{nameErr}</span>
              </div>
            )}
          </div>

          {/* ── Password Field Rendering ───────────────────────── */}
          <div className="auth-field">
            <label className="auth-label" htmlFor="password">Password</label>
            <div className="auth-input-wrap">
              <span className="auth-ico">
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                  <rect x="3" y="11" width="18" height="11" rx="2" ry="2" />
                  <path d="M7 11V7a5 5 0 0 1 10 0v4" />
                </svg>
              </span>
              <input
                type={showPassword ? 'text' : 'password'}
                id="password"
                className={`auth-input auth-input-has-toggle ${passErr ? 'border-danger bg-light-danger' : ''}`}
                placeholder="Enter your password"
                maxLength={30}
                autoComplete="current-password"
                value={password}
                onChange={(e) => {
                  setPassword(e.target.value)
                  setPassErr('')
                }}
              />
              <button
                type="button"
                className="auth-toggle-pass"
                onClick={() => setShowPassword(!showPassword)}
                aria-label={showPassword ? 'Hide password' : 'Show password'}
              >
                {showPassword ? (
                  <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                    <path d="M17.94 17.94A10.07 10.07 0 0 1 12 20c-7 0-11-8-11-8a18.45 18.45 0 0 1 5.06-5.94M9.9 4.24A9.12 9.12 0 0 1 12 4c7 0 11 8 11 8a18.5 18.5 0 0 1-2.16 3.19m-6.72-1.07a3 3 0 1 1-4.24-4.24" />
                    <line x1="1" y1="1" x2="23" y2="23" />
                  </svg>
                ) : (
                  <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                    <path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z" />
                    <circle cx="12" cy="12" r="3" />
                  </svg>
                )}
              </button>
            </div>
            {passErr && (
              <div className="auth-err-msg">
                <span>{passErr}</span>
              </div>
            )}
          </div>

          {/* ── Sub-Actions Rendering ───────────────────────── */}
          <div className="auth-row-mid">
            <label className="auth-remember">
              <input
                type="checkbox"
                checked={rememberMe}
                onChange={(e) => setRememberMe(e.target.checked)}
              />{' '}
              Remember me
            </label>
            <Link to="/forgot-password" className="auth-forgot">
              Forgot Password?
            </Link>
          </div>

          <button type="submit" className="auth-btn-primary" disabled={loading}>
            {!loading && <span>Login</span>}
            {loading && <span className="auth-spinner" aria-hidden="true" />}
          </button>

          {/* ── Google SSO Rendering ───────────────────────── */}
          <div className="auth-divider">or</div>
          <div ref={googleBtnRef} className="d-flex justify-content-center" />
          <div className="text-center text-muted mt-2" style={{ fontSize: '11px' }}>
            {googleNote}
          </div>

          <div className="d-flex justify-content-center mt-4">
            <Link to="/" className="legal-back-link">
              <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round">
                <path d="M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z" />
                <polyline points="9 22 9 12 15 12 15 22" />
              </svg>
              <span>Back to Home</span>
            </Link>
          </div>
        </form>
      </div>
    </div>
  )
}
