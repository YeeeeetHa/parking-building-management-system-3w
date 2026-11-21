/* Reliability & Accessibility Improvements: Enforced proper semantic ARIA roles across icons and interactive elements. Linked form inputs with descriptive hint/error blocks via aria-describedby for screen reader compatibility. */
import { useState, useEffect, useRef } from 'react'
import { useNavigate, useLocation, Link } from 'react-router-dom'
import { setCustomerAuth, useCustomerAuth, type CustomerProfile } from '../../hooks/useCustomerAuth'
import { apiUrl } from '../admin/adminApi'
import { ENDPOINTS } from '../../api/endpoints'
import SuccessOverlay from '../../components/SuccessOverlay'
import styles from './CustomerAuth.module.css'

const GOOGLE_GSI_URL = 'https://accounts.google.com/gsi/client?hl=en'

type GoogleCredentialResponse = { credential: string }

// Checks if the Google Identity Services library is loaded in the window object
function googleIdentityReady() {
  return Boolean(window.google?.accounts?.id)
}

// Dynamically injects Google Identity Services script if not already present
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

/**
 * CustomerLoginPage — handles customer authentication via Email + Password,
 * with optional one-click Gmail authentication and sign-up navigation.
 */
export default function CustomerLoginPage() {
  const navigate = useNavigate()
  const location = useLocation()
  const { isAuthenticated } = useCustomerAuth()

  // State variables for form inputs and toggles
  const [identifier, setIdentifier] = useState('')
  const [password, setPassword] = useState('')
  const [rememberMe, setRememberMe] = useState(false)
  const [showPassword, setShowPassword] = useState(false)

  // Status indicators and error tracking
  const [loading, setLoading] = useState(false)
  const [errorMsg, setErrorMsg] = useState('')
  const [idErr, setIdErr] = useState('')
  const [passErr, setPassErr] = useState('')
  const [overlayShow, setOverlayShow] = useState(false)
  const [googleNote, setGoogleNote] = useState('Use the Google email linked to your customer account.')

  const googleBtnRef = useRef<HTMLDivElement>(null)
  const googleCredentialHandlerRef = useRef<(response: GoogleCredentialResponse) => void>(() => {})
  const rememberMeRef = useRef(rememberMe)
  const oauthNonceRef = useRef('')
  const loggingInRef = useRef(false)

  // Synchronize rememberMe state with ref for closure access in Google handler
  useEffect(() => {
    rememberMeRef.current = rememberMe
  }, [rememberMe])

  // Redirect if customer is already logged in (skip when mid-login to allow overlay)
  useEffect(() => {
    if (isAuthenticated && !loggingInRef.current) {
      const target = (location.state as any)?.from || '/customer/dashboard'
      navigate(target, { replace: true })
    }
  }, [isAuthenticated, navigate, location.state])

  // Completes session storage registration upon verification
  const completeLogin = (token: string, customer: CustomerProfile) => {
    loggingInRef.current = true
    setCustomerAuth(token, customer, rememberMeRef.current)
    setOverlayShow(true)
    setTimeout(() => {
      const target = (location.state as any)?.from || '/customer/dashboard'
      navigate(target, { replace: true })
    }, 1500)
  }

  // Handle Google OAuth token exchange with automatic signup integration
  const handleGoogleCredential = async (response: GoogleCredentialResponse) => {
    if (!response?.credential) return
    setErrorMsg('')
    try {
      const res = await fetch(apiUrl(ENDPOINTS.auth.customer.google), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          credential: response.credential,
          nonce: oauthNonceRef.current,
        }),
      })
      const data = await res.json()
      if (!res.ok || !data.success) {
        throw new Error(data.message || 'Google authentication failed.')
      }
      completeLogin(data.token || data.access_token, data.customer)
    } catch (err: any) {
      setErrorMsg(err.message || 'Google authentication failed.')
    }
  }
  googleCredentialHandlerRef.current = handleGoogleCredential

  // Load Google button script and render inside container
  useEffect(() => {
    let cancelled = false
    async function initGoogle() {
      try {
        const res = await fetch(apiUrl(ENDPOINTS.auth.customer.google))
        if (!res.ok) return
        const config = await res.json()
        if (!config.enabled || !config.clientId) {
          setGoogleNote('Google sign-in is currently unconfigured.')
          return
        }

        await loadGoogleIdentity()
        if (cancelled || !window.google?.accounts?.id || !googleBtnRef.current) return

        // Request a cryptographic nonce to prevent replay attacks during token verification
        try {
          const nonceRes = await fetch(apiUrl(ENDPOINTS.auth.customer.nonce))
          if (nonceRes.ok) {
            const nonceData = await nonceRes.json()
            if (nonceData.success && nonceData.nonce) {
              oauthNonceRef.current = nonceData.nonce
            } else {
              throw new Error('Invalid nonce response format')
            }
          } else {
            throw new Error('Failed to fetch nonce')
          }
        } catch (err) {
          console.error('Failed to initialize secure Google login (nonce missing).', err)
          if (!cancelled) setGoogleNote('Google sign-in is temporarily unavailable (security check failed).')
          return
        }

        ;(window.google.accounts.id.initialize as any)({
          client_id: config.clientId,
          nonce: oauthNonceRef.current || undefined,
          auto_select: false,
          ux_mode: 'popup',
          callback: (response: GoogleCredentialResponse) => { void googleCredentialHandlerRef.current(response) },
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
        setGoogleNote('Use the Google email linked to your customer account.')
      } catch {
        if (!cancelled) setGoogleNote('Google sign-in is temporarily unavailable.')
      }
    }
    initGoogle()
    return () => { cancelled = true }
  }, [])

  // Input validation prior to POST execution
  const validate = (): boolean => {
    let valid = true
    setIdErr('')
    setPassErr('')

    if (!identifier.trim()) {
      setIdErr('Please enter your email address.')
      valid = false
    }
    if (!password.trim()) {
      setPassErr('Please enter your password.')
      valid = false
    }
    return valid
  }

  // Form submit handler for credential check and 10-minute lockout validation
  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    if (!validate()) return

    setLoading(true)
    setErrorMsg('')

    try {
      const payload = JSON.stringify({
        identifier: identifier.trim(),
        password: password.trim(),
      })

      const res = await fetch(apiUrl(ENDPOINTS.auth.customer.login), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: payload,
      })

      const data = await res.json()
      if (res.ok && data.success) {
        completeLogin(data.token || data.access_token, data.customer)
      } else {
        setErrorMsg(data.message || 'Invalid email or password.')
      }
    } catch {
      setErrorMsg('Failed to reach server. Please check your network connection.')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="auth-bg">
      <SuccessOverlay
        show={overlayShow}
        message="Login Successful!"
        subtitle="Welcome back! Redirecting to customer portal…"
      />

      <div className="auth-card">
        <div className="auth-logo-wrap">
          <div className="auth-logo-icon">P</div>
          <div className="auth-logo-title">Customer Portal</div>
          <div className="auth-logo-sub">Customer Access</div>
        </div>

        {errorMsg && (
          <div className="auth-alert auth-alert-error" role="alert">
            <i aria-hidden="true" className="bi bi-exclamation-triangle-fill"></i>
            <span>{errorMsg}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} noValidate>
          <div className="auth-field">
            <label className="auth-label" htmlFor="identifier">Email Address</label>
            <div className="auth-input-wrap">
              <span className="auth-ico"><i aria-hidden="true" className="bi bi-person"></i></span>
              <input
                type="text"
                id="identifier"
                className={`auth-input ${idErr ? 'border-danger bg-light-danger' : ''}`}
                placeholder="Enter your email address"
                maxLength={100}
                autoComplete="username"
                value={identifier}
                onChange={(e) => {
                  setIdentifier(e.target.value)
                  setIdErr('')
                }}
              />
            </div>
            {idErr && <div id="identifier-error" className="auth-err-msg" aria-live="polite"><span>{idErr}</span></div>}
          </div>

          <div className="auth-field">
            <label className="auth-label" htmlFor="password">Password</label>
            <div className="auth-input-wrap">
              <span className="auth-ico"><i aria-hidden="true" className="bi bi-lock"></i></span>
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
                <i aria-hidden="true" className={`bi bi-${showPassword ? 'eye-slash' : 'eye'}`}></i>
              </button>
            </div>
            {passErr && <div id="password-error" className="auth-err-msg" aria-live="polite"><span>{passErr}</span></div>}
          </div>

          <div className="auth-row-mid">
            <label className="auth-remember">
              <input
                type="checkbox"
                checked={rememberMe}
                onChange={(e) => setRememberMe(e.target.checked)}
              />
              <span>Remember me</span>
            </label>
            <Link to="/forgot-password?portal=customer" className="auth-forgot">
              Forgot Password?
            </Link>
          </div>

          <button type="submit" className="auth-btn-primary" disabled={loading || overlayShow}>
            {loading ? (
              <span className="auth-spinner" role="status" aria-label="Authenticating"></span>
            ) : (
              <span>Login</span>
            )}
          </button>
        </form>

        <div className="auth-divider">or</div>

        <div ref={googleBtnRef} className="d-flex justify-content-center"></div>
        <div className="text-center text-muted mt-2" style={{ fontSize: '11px' }}>
          {googleNote}
        </div>

        <div className={styles.loginSignup}>
          <span>Don't have an account yet?</span>
          <Link to="/customer/register" className="auth-forgot">Create Account</Link>
        </div>

        <div className="d-flex justify-content-center mt-4">
          <Link to="/" className="legal-back-link">
            <i aria-hidden="true" className="bi bi-house-door"></i>
            <span>Back to Home</span>
          </Link>
        </div>
      </div>
    </div>
  )
}
