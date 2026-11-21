import { useState, useMemo } from 'react'
import { useNavigate, useSearchParams, Link } from 'react-router-dom'
import { apiUrl } from '../admin/adminApi'
import { ENDPOINTS } from '../../api/endpoints'

/* ── Component ───────────────────────── */
export default function ResetPasswordPage() {
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()

  /* ── Query Parameter Extraction ───────────────────────── */
  const token = searchParams.get('token') || ''
  const email = searchParams.get('email') || ''

  /* ── State Initialization ───────────────────────── */
  // Stores the user's new password input string.
  const [password, setPassword] = useState('')
  // Stores the confirmation password input string to match against the primary password.
  const [confirmPassword, setConfirmPassword] = useState('')

  // Toggles the visibility of the primary password input field.
  const [showPassword, setShowPassword] = useState(false)
  // Toggles the visibility of the confirmation password input field.
  const [showConfirmPassword, setShowConfirmPassword] = useState(false)

  // Holds validation error messages for the primary password input.
  const [passError, setPassError] = useState('')
  // Holds validation error messages for the confirmation password input.
  const [confirmError, setConfirmError] = useState('')
  // Controls the display message and styling type for feedback alerts.
  const [alertInfo, setAlertInfo] = useState<{ msg: string; type: 'error' | 'success' } | null>(null)
  // Determines if the success overlay modal should be rendered.
  const [overlayShow, setOverlayShow] = useState(false)
  // Tracks the execution state of asynchronous backend requests to toggle loading spinners.
  const [loading, setLoading] = useState(false)

  const isCustomerPortal = searchParams.get('portal') === 'customer'

  /* ── Password Criteria & Strength Evaluation ───────────────────────── */
  // Checks compliance against individual complexity requirements based on the current password state.
  const criteria = useMemo(() => {
    const hasMinLen = password.length >= 8
    const hasUpper = /[A-Z]/.test(password)
    const hasLower = /[a-z]/.test(password)
    const hasNumOrSpec = /[\d!@#$%^&*()_+\-=[\]{};':"\\|,.<>/?]/.test(password)
    return { hasMinLen, hasUpper, hasLower, hasNumOrSpec }
  }, [password])

  // Computes absolute strength score ranging from 0 to 4 derived from the calculated criteria.
  const strengthScore = useMemo(() => {
    if (!password) return 0
    let score = 0
    if (criteria.hasMinLen) score++
    if (criteria.hasUpper) score++
    if (criteria.hasLower) score++
    if (criteria.hasNumOrSpec) score++
    return score
  }, [password, criteria])

  // Maps numerical score to display metadata including color code and progress percentage for UI rendering.
  const strengthLabel = useMemo(() => {
    if (strengthScore <= 1) return { text: 'Weak', color: '#ef4444', percent: '25%' }
    if (strengthScore <= 3) return { text: 'Medium', color: '#f59e0b', percent: '65%' }
    return { text: 'Strong', color: '#10b981', percent: '100%' }
  }, [strengthScore])

  /* ── Input Validation ───────────────────────── */
  // Validates presence of token, minimum password length, and password match before submission.
  const validate = (): boolean => {
    let valid = true
    setPassError('')
    setConfirmError('')
    setAlertInfo(null)

    if (!token) {
      setAlertInfo({ msg: 'Invalid or missing reset token. Please request a new password reset.', type: 'error' })
      return false
    }

    if (!password) {
      setPassError('Password is required.')
      valid = false
    } else if (password.length < 8) {
      setPassError('Password must be at least 8 characters long.')
      valid = false
    }

    if (!confirmPassword) {
      setConfirmError('Please confirm your password.')
      valid = false
    } else if (password !== confirmPassword) {
      setConfirmError('Passwords do not match.')
      valid = false
    }

    return valid
  }

  /* ── API Submission Handler ───────────────────────── */
  // Submits the new password payload to the backend authentication API and triggers redirection on success.
  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    if (!validate()) return

    setLoading(true)

    try {
      const endpoint = isCustomerPortal
        ? ENDPOINTS.auth.customer.resetPassword
        : ENDPOINTS.auth.staff.resetPassword

      const res = await fetch(apiUrl(endpoint), {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams({
          token,
          email,
          password,
          newPassword: password,
        }),
      })
      const data = await res.json()

      if (res.ok && (data.success || data.status === 'success')) {
        setOverlayShow(true)
        setTimeout(() => {
          const redirectTarget = isCustomerPortal ? '/customer/login' : '/login'
          navigate(redirectTarget, { replace: true })
        }, 1500)
      } else {
        setAlertInfo({
          msg: data.message || 'Failed to reset password. Token may be expired.',
          type: 'error',
        })
      }
    } catch {
      setAlertInfo({
        msg: 'Server communication error. Check your connection.',
        type: 'error',
      })
    } finally {
      setLoading(false)
    }
  }

  /* ── Render ───────────────────────── */
  return (
    <div className="auth-bg">
      {/* ── Overlay Rendering ───────────────────────── */}
      {overlayShow && (
        <div className="auth-overlay">
          <div className="auth-overlay-check">
            <svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="#059669" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
              <polyline points="20 6 9 17 4 12" />
            </svg>
          </div>
          <p className="fw-bold fs-5 text-dark m-0">Password reset complete!</p>
          <small className="text-muted">Redirecting you to system login…</small>
        </div>
      )}

      <div className="auth-card">
        {/* ── Header Rendering ───────────────────────── */}
        <div className="auth-logo-wrap">
          <div className="auth-logo-icon">P</div>
          <div className="auth-logo-title">New Password</div>
          <div className="auth-logo-sub">SmartParking Security</div>
        </div>

        {/* ── Alert Rendering ───────────────────────── */}
        {alertInfo && (
          <div className={`auth-alert auth-alert-${alertInfo.type}`} role="alert">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
              <circle cx="12" cy="12" r="10" />
              <line x1="12" y1="8" x2="12" y2="12" />
              <line x1="12" y1="16" x2="12.01" y2="16" />
            </svg>
            <span>{alertInfo.msg}</span>
          </div>
        )}

        {/* ── Reset Form Rendering ───────────────────────── */}
        <form onSubmit={handleSubmit} noValidate>
          {/* ── Password Field Rendering ───────────────────────── */}
          <div className="auth-field">
            <label className="auth-label" htmlFor="newPassword">New Password</label>
            <div className="auth-input-wrap">
              <span className="auth-ico">
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                  <rect x="3" y="11" width="18" height="11" rx="2" ry="2" />
                  <path d="M7 11V7a5 5 0 0 1 10 0v4" />
                </svg>
              </span>
              <input
                type={showPassword ? 'text' : 'password'}
                id="newPassword"
                className={`auth-input auth-input-has-toggle ${passError ? 'border-danger' : ''}`}
                placeholder="Create a new password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
              />
              <button
                type="button"
                className="auth-toggle-pass"
                onClick={() => setShowPassword(!showPassword)}
                aria-label="Toggle password visibility"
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
            {passError && <div className="auth-err-msg"><span>{passError}</span></div>}

            {/* ── Password Strength Rendering ───────────────────────── */}
            {password && (
              <div className="strength-wrap">
                <div className="strength-bar-bg">
                  <div
                    className="strength-bar-fill"
                    style={{
                      width: strengthLabel.percent,
                      backgroundColor: strengthLabel.color,
                    }}
                  />
                </div>
                <div className="strength-text" style={{ color: strengthLabel.color }}>
                  {strengthLabel.text} password
                </div>
              </div>
            )}

            {/* ── Password Criteria Rendering ───────────────────────── */}
            <ul className="req-list">
              <li className={`req-item ${criteria.hasMinLen ? 'ok' : ''}`}>
                <i className={`bi ${criteria.hasMinLen ? 'bi-check-circle-fill' : 'bi-circle'}`}></i> 8+ characters
              </li>
              <li className={`req-item ${criteria.hasUpper ? 'ok' : ''}`}>
                <i className={`bi ${criteria.hasUpper ? 'bi-check-circle-fill' : 'bi-circle'}`}></i> Uppercase (A-Z)
              </li>
              <li className={`req-item ${criteria.hasLower ? 'ok' : ''}`}>
                <i className={`bi ${criteria.hasLower ? 'bi-check-circle-fill' : 'bi-circle'}`}></i> Lowercase (a-z)
              </li>
              <li className={`req-item ${criteria.hasNumOrSpec ? 'ok' : ''}`}>
                <i className={`bi ${criteria.hasNumOrSpec ? 'bi-check-circle-fill' : 'bi-circle'}`}></i> Number / Special
              </li>
            </ul>
          </div>

          {/* ── Confirm Password Field Rendering ───────────────────────── */}
          <div className="auth-field">
            <label className="auth-label" htmlFor="confirmPassword">Confirm Password</label>
            <div className="auth-input-wrap">
              <span className="auth-ico">
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                  <rect x="3" y="11" width="18" height="11" rx="2" ry="2" />
                  <path d="M7 11V7a5 5 0 0 1 10 0v4" />
                </svg>
              </span>
              <input
                type={showConfirmPassword ? 'text' : 'password'}
                id="confirmPassword"
                className={`auth-input auth-input-has-toggle ${confirmError ? 'border-danger' : ''}`}
                placeholder="Re-enter your password"
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
              />
              <button
                type="button"
                className="auth-toggle-pass"
                onClick={() => setShowConfirmPassword(!showConfirmPassword)}
                aria-label="Toggle confirm password visibility"
              >
                {showConfirmPassword ? (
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
            {confirmError && <div className="auth-err-msg"><span>{confirmError}</span></div>}
          </div>

          <button type="submit" className="auth-btn-primary mt-4" disabled={loading}>
            {!loading && <span>Reset Password</span>}
            {loading && <span className="auth-spinner" aria-hidden="true" />}
          </button>

          <div className="d-flex justify-content-center mt-4">
            <Link to="/login" className="legal-back-link">
              <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <line x1="19" y1="12" x2="5" y2="12" />
                <polyline points="12 19 5 12 12 5" />
              </svg>
              <span>Back to Login</span>
            </Link>
          </div>
        </form>
      </div>
    </div>
  )
}
