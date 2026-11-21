import { useState, useEffect, useRef } from 'react'
import { useNavigate, useSearchParams, Link } from 'react-router-dom'
import StepProgress from '../../components/StepProgress'
import { apiUrl } from '../admin/adminApi'
import { ENDPOINTS } from '../../api/endpoints'

export default function ForgotPasswordPage() {
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()

  /* ── State Initialization ───────────────────────── */
  // Manages the current active step in the multi-step form progression.
  const [step, setStep] = useState<1 | 2 | 3>(1)
  // Holds the user email input string.
  const [email, setEmail] = useState('')
  // Stores any validation error associated with the email field.
  const [emailError, setEmailError] = useState('')
  // Holds the user username input string.
  const [username, setUsername] = useState('')
  // Stores any validation error associated with the username field.
  const [usernameError, setUsernameError] = useState('')
  // Controls the display message and styling type for feedback alerts.
  const [alertInfo, setAlertInfo] = useState<{ msg: string; type: 'error' | 'success' } | null>(null)

  // Maintains an array of exactly six characters for the OTP input blocks.
  const [otp, setOtp] = useState<string[]>(Array(6).fill(''))
  // Tracks the remaining seconds before a new OTP can be requested.
  const [timerCount, setTimerCount] = useState(60)
  // Determines if the OTP countdown timer is currently running.
  const [timerActive, setTimerActive] = useState(false)
  // Tracks the execution state of asynchronous backend requests to toggle loading spinners.
  const [loading, setLoading] = useState(false)

  // Holds references to the individual OTP input DOM elements for manual focus management.
  const otpInputsRef = useRef<(HTMLInputElement | null)[]>([])

  /* ── URL Parameter Parsing ───────────────────────── */
  // Extracts the email and step query parameters on mount to pre-fill the form and jump to the verification step if applicable.
  useEffect(() => {
    const queryEmail = searchParams.get('email')
    const queryName = searchParams.get('name') || searchParams.get('username')
    const querySent = searchParams.get('sent')
    if (queryEmail) {
      setEmail(queryEmail.trim())
    }
    if (queryName) {
      setUsername(queryName.trim())
    }
    if (queryEmail && querySent === '1') {
      setStep(3)
      startTimer()
    }
  }, [searchParams])

  /* ── OTP Timer Management ───────────────────────── */
  // Decrements the timer count every second while active, disabling itself when reaching zero.
  useEffect(() => {
    let interval: any = null
    if (timerActive && timerCount > 0) {
      interval = setInterval(() => {
        setTimerCount((prev) => prev - 1)
      }, 1000)
    } else if (timerCount === 0) {
      setTimerActive(false)
      clearInterval(interval)
    }
    return () => clearInterval(interval)
  }, [timerActive, timerCount])

  // Resets the countdown timer to the default duration and activates the interval.
  const startTimer = () => {
    setTimerCount(60)
    setTimerActive(true)
  }

  /* ── Form Validation ───────────────────────── */
  // Validates the provided email string against standard format constraints, updating the error state if invalid.
  const validateEmail = (val: string) => {
    const trimmed = val.trim()
    if (!trimmed) {
      setEmailError('Email address is required.')
      return false
    }
    const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
    if (!emailRegex.test(trimmed)) {
      setEmailError('Please enter a valid email address.')
      return false
    }
    setEmailError('')
    return true
  }

  // Validates the provided username string to ensure it is not empty, updating the error state accordingly.
  const validateUsername = (val: string) => {
    const trimmed = val.trim()
    if (!trimmed) {
      setUsernameError('Username is required.')
      return false
    }
    setUsernameError('')
    return true
  }

  /* ── Step Transitions ───────────────────────── */
  // Advances the form to the email confirmation step if the entered email and username pass validation.
  const handleProceedToConfirm = (e: React.FormEvent) => {
    e.preventDefault()
    setAlertInfo(null)
    const isEmailValid = validateEmail(email)
    const isUsernameValid = validateUsername(username)
    if (isEmailValid && isUsernameValid) {
      setStep(2)
    }
  }

  const isCustomerPortal = searchParams.get('portal') === 'customer'

  /* ── OTP Request Handlers ───────────────────────── */
  // Initiates the forgot password request to the backend, advancing to the OTP verification step and starting the timer upon success.
  const handleSendOTP = async () => {
    setAlertInfo(null)
    setLoading(true)

    try {
      const endpoint = isCustomerPortal
        ? ENDPOINTS.auth.customer.forgotPassword
        : ENDPOINTS.auth.staff.forgotPassword

      const bodyParams: Record<string, string> = { email: email.trim() }
      if (!isCustomerPortal && username.trim()) {
        bodyParams.name = username.trim()
      }

      const res = await fetch(apiUrl(endpoint), {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams(bodyParams),
      })
      const data = await res.json()

      if (res.ok && data.success) {
        if (data.email) setEmail(data.email)
        setStep(3)
        startTimer()
        setTimeout(() => {
          otpInputsRef.current[0]?.focus()
        }, 100)
      } else {
        setAlertInfo({
          msg: data.message || 'Account not found in our system.',
          type: 'error',
        })
      }
    } catch {
      setAlertInfo({
        msg: 'Cannot reach the server. Check your connection.',
        type: 'error',
      })
    } finally {
      setLoading(false)
    }
  }

  // Requests a new OTP from the backend and resets the timer and input fields if successful.
  const handleResendOTP = async () => {
    if (timerActive) return
    setAlertInfo(null)
    setLoading(true)

    try {
      const endpoint = isCustomerPortal
        ? ENDPOINTS.auth.customer.forgotPassword
        : ENDPOINTS.auth.staff.forgotPassword

      const bodyParams: Record<string, string> = { email: email.trim() }
      if (!isCustomerPortal && username.trim()) {
        bodyParams.name = username.trim()
      }

      const res = await fetch(apiUrl(endpoint), {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams(bodyParams),
      })
      const data = await res.json()

      if (res.ok && data.success) {
        setAlertInfo({ msg: `New OTP sent to ${data.email || email}`, type: 'success' })
        setOtp(Array(6).fill(''))
        startTimer()
        setTimeout(() => {
          otpInputsRef.current[0]?.focus()
        }, 100)
      } else {
        setAlertInfo({
          msg: data.message || 'Failed to resend OTP.',
          type: 'error',
        })
      }
    } catch {
      setAlertInfo({ msg: 'Cannot reach the server.', type: 'error' })
    } finally {
      setLoading(false)
    }
  }

  /* ── OTP Input Management ───────────────────────── */
  // Updates the specific OTP digit array index and automatically advances focus to the next input field.
  const handleOtpChange = (index: number, val: string) => {
    const digit = val.replace(/\D/g, '').slice(-1)
    const newOtp = [...otp]
    newOtp[index] = digit
    setOtp(newOtp)

    if (digit && index < 5) {
      otpInputsRef.current[index + 1]?.focus()
    }
  }

  // Moves focus to the previous input field when the backspace key is pressed on an empty digit.
  const handleOtpKeyDown = (index: number, e: React.KeyboardEvent<HTMLInputElement>) => {
    if (e.key === 'Backspace' && !otp[index] && index > 0) {
        otpInputsRef.current[index - 1]?.focus()
    }
  }

  // Intercepts paste events to extract numerical digits and populate the entire OTP input array simultaneously.
  const handleOtpPaste = (e: React.ClipboardEvent<HTMLInputElement>) => {
    e.preventDefault()
    const pasted = e.clipboardData.getData('text').replace(/\D/g, '').slice(0, 6)
    if (pasted) {
      const newOtp = Array(6).fill('')
      pasted.split('').forEach((ch, i) => {
        newOtp[i] = ch
      })
      setOtp(newOtp)
      const nextFocus = Math.min(pasted.length, 5)
      otpInputsRef.current[nextFocus]?.focus()
    }
  }

  /* ── OTP Verification ───────────────────────── */
  // Submits the concatenated OTP string to the backend for validation and redirects to the password reset page upon success.
  const handleVerifyOTP = async (e?: React.FormEvent) => {
    if (e) e.preventDefault()
    setAlertInfo(null)

    const fullOtp = otp.join('')
    if (fullOtp.length < 6) {
      setAlertInfo({
        msg: 'Please enter the complete 6-digit OTP code.',
        type: 'error',
      })
      return
    }

    setLoading(true)

    try {
      const endpoint = isCustomerPortal
        ? ENDPOINTS.auth.customer.verifyOtp
        : ENDPOINTS.auth.staff.verifyOtp

      const res = await fetch(apiUrl(endpoint), {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams({ email: email.trim(), otp: fullOtp }),
      })
      const data = await res.json()

      if (res.ok && data.success) {
        setAlertInfo({
          msg: '✓ OTP verified! Redirecting to reset password…',
          type: 'success',
        })
        setTimeout(() => {
          const resetToken = data.reset_token || ''
          const portalQuery = isCustomerPortal ? '&portal=customer' : ''
          navigate(`/reset-password?token=${encodeURIComponent(resetToken)}&email=${encodeURIComponent(email.trim())}${portalQuery}`)
        }, 1200)
      } else {
        setAlertInfo({
          msg: data.message || 'Invalid OTP. Please try again.',
          type: 'error',
        })
      }
    } catch {
      setAlertInfo({
        msg: 'Cannot reach the server. Check your connection.',
        type: 'error',
      })
    } finally {
      setLoading(false)
    }
  }

  /* ── Render ───────────────────────── */
  return (
    <div className="auth-bg">
      <div className="auth-card">
        {/* ── Header Rendering ───────────────────────── */}
        <div className="auth-logo-wrap">
          <div className="auth-logo-icon">P</div>
          <div className="auth-logo-title">Reset Password</div>
          <div className="auth-logo-sub">SmartParking Account</div>
        </div>

        {/* ── Step Indicator Rendering ───────────────────────── */}
        <StepProgress totalSteps={3} currentStep={step} variant="dots" />

        {/* ── Alert Rendering ───────────────────────── */}
        {alertInfo && (
          <div className={`auth-alert auth-alert-${alertInfo.type}`} role="alert">
            {alertInfo.type === 'error' ? (
              <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <circle cx="12" cy="12" r="10" />
                <line x1="12" y1="8" x2="12" y2="12" />
                <line x1="12" y1="16" x2="12.01" y2="16" />
              </svg>
            ) : (
              <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <path d="M22 11.08V12a10 10 0 1 1-5.93-9.14" />
                <polyline points="22 4 12 14.01 9 11.01" />
              </svg>
            )}
            <span>{alertInfo.msg}</span>
          </div>
        )}

        {/* ── Step 1 Rendering: Enter Details ───────────────────────── */}
        {step === 1 && (
          <form onSubmit={handleProceedToConfirm} noValidate>
            <div className="auth-step-title">Forgot Password?</div>
            <div className="auth-step-sub">
              Enter your registered username and email address to receive a verification code.
            </div>

            <div className="auth-field mb-3">
              <label className="auth-label" htmlFor="usernameInput">Username</label>
              <div className="auth-input-wrap">
                <span className="auth-ico">
                  <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                    <path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2" />
                    <circle cx="12" cy="7" r="4" />
                  </svg>
                </span>
                <input
                  type="text"
                  id="usernameInput"
                  className={`auth-input ${usernameError ? 'border-danger bg-light-danger' : ''}`}
                  placeholder="Your full name"
                  value={username}
                  onChange={(e) => {
                    setUsername(e.target.value)
                    setUsernameError('')
                  }}
                />
              </div>
              {usernameError && (
                <div className="auth-err-msg">
                  <span>{usernameError}</span>
                </div>
              )}
            </div>

            <div className="auth-field">
              <label className="auth-label" htmlFor="emailInput">Email Address</label>
              <div className="auth-input-wrap">
                <span className="auth-ico">
                  <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                    <path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z" />
                    <polyline points="22,6 12,13 2,6" />
                  </svg>
                </span>
                <input
                  type="email"
                  id="emailInput"
                  className={`auth-input ${emailError ? 'border-danger bg-light-danger' : ''}`}
                  placeholder="name@example.com"
                  value={email}
                  onChange={(e) => {
                    setEmail(e.target.value)
                    setEmailError('')
                  }}
                />
              </div>
              {emailError && (
                <div className="auth-err-msg">
                  <span>{emailError}</span>
                </div>
              )}
            </div>

            <button type="submit" className="auth-btn-primary mt-3">
              Continue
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
        )}

        {/* ── Step 2 Rendering: Confirm Details ───────────────────────── */}
        {step === 2 && (
          <div>
            <div className="auth-step-title">Confirm details</div>
            <div className="auth-step-sub">
              We will send a 6-digit verification code to the address below:
            </div>

            <div className="p-3 mb-3 rounded-3 border bg-light d-flex flex-column gap-3">
              <div className="d-flex align-items-center gap-3">
                <div className="rounded-circle bg-teal-subtle text-teal p-2 d-flex align-items-center justify-content-center" style={{ width: 40, height: 40 }}>
                  <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                    <path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2" />
                    <circle cx="12" cy="7" r="4" />
                  </svg>
                </div>
                <div style={{ minWidth: 0 }}>
                  <div className="text-muted small">Username</div>
                  <div className="fw-bold text-truncate">{username}</div>
                </div>
              </div>

              <div className="d-flex align-items-center gap-3">
                <div className="rounded-circle bg-teal-subtle text-teal p-2 d-flex align-items-center justify-content-center" style={{ width: 40, height: 40 }}>
                  <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                    <path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z" />
                    <polyline points="22,6 12,13 2,6" />
                  </svg>
                </div>
                <div style={{ minWidth: 0 }}>
                  <div className="text-muted small">Target Email</div>
                  <div className="fw-bold text-truncate">{email}</div>
                </div>
              </div>
            </div>

            <button
              type="button"
              className="auth-btn-primary mb-2"
              disabled={loading}
              onClick={handleSendOTP}
            >
              {!loading && <span>Send Code</span>}
              {loading && <span className="auth-spinner" aria-hidden="true" />}
            </button>

            <button
              type="button"
              className="btn btn-link w-100 text-decoration-none text-muted small"
              onClick={() => setStep(1)}
            >
              Change email address
            </button>
          </div>
        )}

        {/* ── Step 3 Rendering: Verify OTP ───────────────────────── */}
        {step === 3 && (
          <form onSubmit={handleVerifyOTP} noValidate>
            <div className="auth-step-title">Enter verification code</div>
            <div className="auth-step-sub">
              We sent a 6-digit code to <strong>{email}</strong>
            </div>

            <div className="otp-box-grid">
              {otp.map((digit, idx) => (
                <input
                  key={idx}
                  ref={(el) => {
                    otpInputsRef.current[idx] = el
                  }}
                  type="text"
                  maxLength={1}
                  className={`otp-box ${digit ? 'filled' : ''}`}
                  value={digit}
                  onChange={(e) => handleOtpChange(idx, e.target.value)}
                  onKeyDown={(e) => handleOtpKeyDown(idx, e)}
                  onPaste={handleOtpPaste}
                />
              ))}
            </div>

            <button type="submit" className="auth-btn-primary mb-3" disabled={loading}>
              {!loading && <span>Verify Code</span>}
              {loading && <span className="auth-spinner" aria-hidden="true" />}
            </button>

            <div className="d-flex justify-content-between align-items-center">
              <button
                type="button"
                className="btn btn-link text-decoration-none text-teal p-0 small fw-semibold"
                disabled={timerActive || loading}
                onClick={handleResendOTP}
              >
                {timerActive ? `Resend in ${timerCount}s` : 'Resend Code'}
              </button>

              <button
                type="button"
                className="btn btn-link text-decoration-none text-muted p-0 small"
                onClick={() => setStep(1)}
              >
                Change email
              </button>
            </div>
          </form>
        )}
      </div>
    </div>
  )
}
