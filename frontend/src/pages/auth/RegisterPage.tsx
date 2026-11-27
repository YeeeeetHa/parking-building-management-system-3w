import { useEffect, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { ENDPOINTS } from '../../api/endpoints'
import { setAuthSession } from '../../hooks/useAuth'
import { apiUrl } from '../admin/adminApi'
import { Button } from '../../components/reusable'
import SuccessOverlay from '../../components/SuccessOverlay'

type RegAccountType = 'CUSTOMER' | 'PARKING_OWNER'

export default function RegisterPage({ defaultAccountType }: { defaultAccountType?: RegAccountType }) {
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()

  const initialType = (): RegAccountType => {
    if (defaultAccountType) return defaultAccountType
    const q = (searchParams.get('type') || '').trim().toUpperCase()
    return q === 'PARKING_OWNER' || q === 'OWNER' ? 'PARKING_OWNER' : 'CUSTOMER'
  }

  const [accountType, setAccountType] = useState<RegAccountType>(initialType)
  const [name, setName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [otp, setOtp] = useState('')
  const [otpSent, setOtpSent] = useState(false)
  const [countdown, setCountdown] = useState(0)
  const [sendingOtp, setSendingOtp] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [errorMsg, setErrorMsg] = useState('')
  const [infoMsg, setInfoMsg] = useState('')
  const [overlayShow, setOverlayShow] = useState(false)

  useEffect(() => {
    if (countdown <= 0) return
    const timer = window.setTimeout(() => setCountdown((c) => c - 1), 1000)
    return () => window.clearTimeout(timer)
  }, [countdown])

  const handleSendOtp = async () => {
    setErrorMsg('')
    setInfoMsg('')
    if (!name.trim() || !email.trim()) {
      setErrorMsg('Please enter your full name and email address first.')
      return
    }
    setSendingOtp(true)
    try {
      const res = await fetch(apiUrl(ENDPOINTS.auth.registerOtp), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          name: name.trim(),
          email: email.trim(),
          accountType,
        }),
      })
      const data = await res.json()
      if (!res.ok || !data.success) {
        throw new Error(data.message || 'Unable to send verification code.')
      }
      setOtpSent(true)
      setCountdown(60)
      setInfoMsg(`Verification code sent to ${data.email || email.trim()}.`)
    } catch (err: any) {
      setErrorMsg(err?.message || 'Unable to send verification code.')
    } finally {
      setSendingOtp(false)
    }
  }

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    setErrorMsg('')
    setInfoMsg('')

    if (!name.trim() || !email.trim() || !password || !confirmPassword || !otp.trim()) {
      setErrorMsg('Please complete all required fields including the 6-digit OTP.')
      return
    }
    if (password !== confirmPassword) {
      setErrorMsg('Password and confirmation do not match.')
      return
    }

    setSubmitting(true)
    try {
      const res = await fetch(apiUrl(ENDPOINTS.auth.register), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        credentials: 'same-origin',
        body: JSON.stringify({
          name: name.trim(),
          email: email.trim(),
          password,
          confirmPassword,
          otp: otp.trim(),
          accountType,
        }),
      })
      const data = await res.json()
      if (!res.ok || !data.success) {
        throw new Error(data.message || 'Registration failed.')
      }

      const completed = Boolean(data.profileCompleted ?? (accountType === 'CUSTOMER'))
      setAuthSession({
        token: data.token,
        accountType: data.accountType || accountType,
        profileCompleted: completed,
        account: data.account ?? null,
      })

      setOverlayShow(true)
      setTimeout(() => {
        if (accountType === 'PARKING_OWNER') {
          navigate('/owner/setup-account', { replace: true })
        } else {
          const next = searchParams.get('next')
          navigate(next && next.startsWith('/') ? next : '/map', { replace: true })
        }
      }, 750)
    } catch (err: any) {
      setErrorMsg(err?.message || 'Registration failed.')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <div className="auth-bg">
      <SuccessOverlay
        show={overlayShow}
        message="Account created!"
        subtitle={accountType === 'PARKING_OWNER' ? 'Proceeding to mandatory owner setup…' : 'Opening SmartParking Map…'}
      />

      <div className="auth-card" style={{ maxWidth: 480 }}>
        <div className="auth-logo-wrap">
          <div className="auth-logo-icon">P</div>
          <div className="auth-logo-title">Create SmartParking Account</div>
          <div className="auth-logo-sub">Choose your account role and verify via email OTP</div>
        </div>

        {/* Account Type Selector */}
        <div className="row g-2 mb-3">
          <div className="col-6">
            <button
              type="button"
              className={`btn w-100 text-start p-3 rounded-3 border ${
                accountType === 'CUSTOMER'
                  ? 'btn-primary text-white border-primary'
                  : 'btn-light border-secondary-subtle'
              }`}
              onClick={() => setAccountType('CUSTOMER')}
            >
              <div className="fw-bold small"><i className="bi bi-car-front-fill me-1" /> Customer</div>
              <div style={{ fontSize: '0.72rem', opacity: 0.85 }}>Find &amp; navigate to parking</div>
            </button>
          </div>
          <div className="col-6">
            <button
              type="button"
              className={`btn w-100 text-start p-3 rounded-3 border ${
                accountType === 'PARKING_OWNER'
                  ? 'btn-primary text-white border-primary'
                  : 'btn-light border-secondary-subtle'
              }`}
              onClick={() => setAccountType('PARKING_OWNER')}
            >
              <div className="fw-bold small"><i className="bi bi-building-fill-add me-1" /> Parking Owner</div>
              <div style={{ fontSize: '0.72rem', opacity: 0.85 }}>List &amp; manage your plots</div>
            </button>
          </div>
        </div>

        {errorMsg && <div className="auth-alert auth-alert-error" role="alert"><span>{errorMsg}</span></div>}
        {infoMsg && <div className="alert alert-success py-2 small" role="status">{infoMsg}</div>}

        <form onSubmit={handleSubmit} noValidate>
          <div className="auth-field">
            <label className="auth-label" htmlFor="reg-name">Full Name</label>
            <input
              id="reg-name"
              type="text"
              className="auth-input"
              style={{ paddingLeft: '0.9rem' }}
              placeholder="e.g. Nguyễn Văn An or John O'Connor"
              value={name}
              onChange={(e) => setName(e.target.value)}
              required
            />
          </div>

          <div className="auth-field">
            <label className="auth-label" htmlFor="reg-email">Email Address</label>
            <div className="d-flex gap-2">
              <input
                id="reg-email"
                type="email"
                className="auth-input"
                style={{ paddingLeft: '0.9rem' }}
                placeholder="you@example.com"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                required
              />
              <button
                type="button"
                className="btn btn-outline-primary text-nowrap"
                disabled={sendingOtp || countdown > 0}
                onClick={() => void handleSendOtp()}
              >
                {sendingOtp ? 'Sending…' : countdown > 0 ? `${countdown}s` : otpSent ? 'Resend OTP' : 'Send OTP'}
              </button>
            </div>
          </div>

          <div className="auth-field">
            <label className="auth-label" htmlFor="reg-otp">6-Digit Email OTP</label>
            <input
              id="reg-otp"
              type="text"
              inputMode="numeric"
              maxLength={6}
              className="auth-input"
              style={{ paddingLeft: '0.9rem', letterSpacing: '0.2em' }}
              placeholder="123456"
              value={otp}
              onChange={(e) => setOtp(e.target.value.replace(/\D/g, '').slice(0, 6))}
              required
            />
          </div>

          <div className="row g-2">
            <div className="col-md-6 auth-field">
              <label className="auth-label" htmlFor="reg-password">Password</label>
              <input
                id="reg-password"
                type="password"
                className="auth-input"
                style={{ paddingLeft: '0.9rem' }}
                placeholder="Min 6 chars"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                required
              />
            </div>
            <div className="col-md-6 auth-field">
              <label className="auth-label" htmlFor="reg-confirm">Confirm Password</label>
              <input
                id="reg-confirm"
                type="password"
                className="auth-input"
                style={{ paddingLeft: '0.9rem' }}
                placeholder="Repeat password"
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
                required
              />
            </div>
          </div>

          <Button type="submit" variant="auth" loading={submitting}>
            <span>Create {accountType === 'PARKING_OWNER' ? 'Parking Owner' : 'Customer'} Account</span>
          </Button>

          <div className="d-flex justify-content-between align-items-center mt-4">
            <Link to="/" className="legal-back-link">
              <i className="bi bi-house-door me-1" />
              <span>Home</span>
            </Link>
            <Link to="/login" className="legal-back-link">
              <span>Already have an account? Sign In</span>
            </Link>
          </div>
        </form>
      </div>
    </div>
  )
}
