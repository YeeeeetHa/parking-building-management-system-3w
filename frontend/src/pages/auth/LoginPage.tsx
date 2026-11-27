import { useState, useEffect, useRef } from 'react'
import { useNavigate, useSearchParams, Link } from 'react-router-dom'
import { setAuthSession, useAuth } from '../../hooks/useAuth'
import { getDefaultRouteForAccount } from '../../components/PublicOnlyRoute'
import { apiUrl } from '../admin/adminApi'
import { ENDPOINTS } from '../../api/endpoints'
import SuccessOverlay from '../../components/SuccessOverlay'
import { Button } from '../../components/reusable'

const GOOGLE_GSI_URL = 'https://accounts.google.com/gsi/client?hl=en'

type GoogleCredentialResponse = { credential: string }

declare global {
  interface Window {
    google?: {
      accounts?: {
        id?: {
          initialize: (options: {
            client_id: string
            nonce?: string
            callback: (response: GoogleCredentialResponse) => void
          }) => void
          renderButton: (parent: HTMLElement, options: Record<string, unknown>) => void
        }
      }
    }
  }
}

function googleIdentityReady() {
  return Boolean(window.google?.accounts?.id)
}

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
  const [searchParams] = useSearchParams()
  const { isAuthenticated, accountType, profileCompleted } = useAuth()

  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [showPassword, setShowPassword] = useState(false)
  const [loading, setLoading] = useState(false)
  const [errorMsg, setErrorMsg] = useState('')
  const [emailErr, setEmailErr] = useState('')
  const [passErr, setPassErr] = useState('')
  const [overlayShow, setOverlayShow] = useState(false)
  const [googleNote, setGoogleNote] = useState('Sign in with Google for quick access.')

  const googleBtnRef = useRef<HTMLDivElement>(null)
  const nonceRef = useRef<string>('')
  const googleHandlerRef = useRef<(response: GoogleCredentialResponse) => void>(() => {})

  const resolveRedirectTarget = (rawType: string, completed: boolean): string => {
    const lowerType = rawType.trim().toLowerCase() as 'customer' | 'parking_owner' | 'admin'
    if (lowerType === 'parking_owner' && !completed) {
      return '/owner/setup-account'
    }
    const nextParam = searchParams.get('next') || searchParams.get('redirect')
    if (nextParam && nextParam.startsWith('/') && !nextParam.startsWith('//')) {
      return nextParam
    }
    return getDefaultRouteForAccount(lowerType, completed)
  }

  useEffect(() => {
    if (isAuthenticated && accountType) {
      navigate(resolveRedirectTarget(accountType, profileCompleted), { replace: true })
    }
  }, [isAuthenticated, accountType, profileCompleted])

  const completeLogin = (data: Record<string, any>) => {
    const type = String(data.accountType || data.account?.accountType || '').trim()
    if (!type) {
      setErrorMsg('Login failed: server did not return accountType.')
      return
    }
    const completed = Boolean(data.profileCompleted ?? data.account?.profileCompleted ?? true)
    setAuthSession({
      token: data.token || data.access_token,
      accountType: type,
      profileCompleted: completed,
      account: data.account ?? null,
    })

    setOverlayShow(true)
    setTimeout(() => {
      navigate(resolveRedirectTarget(type, completed), { replace: true })
    }, 650)
  }

  const handleGoogleCredential = async (response: GoogleCredentialResponse) => {
    setErrorMsg('')
    try {
      const res = await fetch(apiUrl(ENDPOINTS.auth.google), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        credentials: 'same-origin',
        body: JSON.stringify({
          idToken: response.credential,
          nonce: nonceRef.current || undefined,
        }),
      })
      const data = await res.json()
      if (!res.ok || !data.success) {
        throw new Error(data.message || 'Google sign-in failed.')
      }
      completeLogin(data)
    } catch (err: any) {
      setErrorMsg(err?.message || 'Google sign-in failed.')
    }
  }
  googleHandlerRef.current = handleGoogleCredential

  useEffect(() => {
    let cancelled = false
    async function initGoogle() {
      try {
        const [cfgRes, nonceRes] = await Promise.all([
          fetch(apiUrl(ENDPOINTS.auth.google)),
          fetch(apiUrl(ENDPOINTS.auth.nonce)),
        ])
        if (!cfgRes.ok) return
        const config = await cfgRes.json()
        if (nonceRes.ok) {
          const nonceData = await nonceRes.json()
          if (nonceData?.nonce) nonceRef.current = nonceData.nonce
        }
        if (!config.enabled || !config.clientId) {
          setGoogleNote('Google sign-in is not configured yet.')
          return
        }
        await loadGoogleIdentity()
        if (cancelled || !window.google?.accounts?.id || !googleBtnRef.current) return

        window.google.accounts.id.initialize({
          client_id: config.clientId,
          nonce: nonceRef.current || undefined,
          callback: (response) => { void googleHandlerRef.current(response) },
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
      } catch {
        if (!cancelled) setGoogleNote('Google sign-in is temporarily unavailable.')
      }
    }
    void initGoogle()
    return () => { cancelled = true }
  }, [])

  const validate = (): boolean => {
    let valid = true
    setEmailErr('')
    setPassErr('')
    setErrorMsg('')

    const cleanEmail = email.trim()
    if (!cleanEmail) {
      setEmailErr('Email address is required.')
      valid = false
    } else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(cleanEmail)) {
      setEmailErr('Please enter a valid email address.')
      valid = false
    }
    if (!password) {
      setPassErr('Password is required.')
      valid = false
    }
    return valid
  }

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    if (!validate()) return

    setLoading(true)
    try {
      const res = await fetch(apiUrl(ENDPOINTS.auth.login), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        credentials: 'same-origin',
        body: JSON.stringify({ email: email.trim(), password }),
      })
      const contentType = res.headers.get('content-type') || ''
      const data = contentType.includes('application/json')
        ? await res.json()
        : { success: false, message: await res.text() }

      if (res.ok && data.success) {
        completeLogin(data)
      } else {
        setErrorMsg(data.message || 'Invalid email or password.')
      }
    } catch {
      setErrorMsg('Server communication error.')
    } finally {
      setLoading(false)
    }
  }

  const nextQuery = searchParams.get('next') ? `?next=${encodeURIComponent(searchParams.get('next') || '')}` : ''

  return (
    <div className="auth-bg">
      <SuccessOverlay
        show={overlayShow}
        message="Login successful!"
        subtitle="Redirecting to your workspace…"
      />

      <div className="auth-card">
        <div className="auth-logo-wrap">
          <div className="auth-logo-icon">P</div>
          <div className="auth-logo-title">Sign In to SmartParking</div>
          <div className="auth-logo-sub">Customer, Parking Owner &amp; Admin Portal</div>
        </div>

        {errorMsg && (
          <div className="auth-alert auth-alert-error" role="alert">
            <span>{errorMsg}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} noValidate>
          <div className="auth-field">
            <label className="auth-label" htmlFor="email">Email Address</label>
            <div className="auth-input-wrap">
              <span className="auth-ico">
                <i className="bi bi-envelope" />
              </span>
              <input
                type="email"
                id="email"
                className={`auth-input ${emailErr ? 'border-danger bg-light-danger' : ''}`}
                placeholder="you@example.com"
                maxLength={100}
                autoComplete="email"
                value={email}
                onChange={(e) => {
                  setEmail(e.target.value)
                  setEmailErr('')
                }}
              />
            </div>
            {emailErr && <div className="auth-err-msg"><span>{emailErr}</span></div>}
          </div>

          <div className="auth-field">
            <label className="auth-label" htmlFor="password">Password</label>
            <div className="auth-input-wrap">
              <span className="auth-ico">
                <i className="bi bi-lock" />
              </span>
              <input
                type={showPassword ? 'text' : 'password'}
                id="password"
                className={`auth-input auth-input-has-toggle ${passErr ? 'border-danger bg-light-danger' : ''}`}
                placeholder="Enter your password"
                maxLength={64}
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
                <i className={`bi ${showPassword ? 'bi-eye-slash' : 'bi-eye'}`} />
              </button>
            </div>
            {passErr && <div className="auth-err-msg"><span>{passErr}</span></div>}
          </div>

          <div className="auth-row-mid">
            <Link to="/register" className="auth-forgot">
              Create an account
            </Link>
            <Link to="/forgot-password" className="auth-forgot">
              Forgot Password?
            </Link>
          </div>

          <Button type="submit" variant="auth" loading={loading}>
            <span>Sign In</span>
          </Button>

          <div className="auth-divider">or</div>
          <div ref={googleBtnRef} className="d-flex justify-content-center" />
          <div className="text-center text-muted mt-2" style={{ fontSize: '11px' }}>
            {googleNote}
          </div>

          <div className="d-flex justify-content-between align-items-center mt-4">
            <Link to="/" className="legal-back-link">
              <i className="bi bi-house-door me-1" />
              <span>Back to Home</span>
            </Link>
            <Link to={`/register${nextQuery}`} className="legal-back-link">
              <span>Sign up instead</span>
              <i className="bi bi-arrow-right ms-1" />
            </Link>
          </div>
        </form>
      </div>
    </div>
  )
}
