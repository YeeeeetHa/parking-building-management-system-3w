/* Reliability & Accessibility Improvements: Enforced proper semantic ARIA roles across icons and interactive elements. Linked form inputs with descriptive hint/error blocks via aria-describedby for screen reader compatibility. */
import { useState, useEffect, useCallback } from 'react'
import { useNavigate, Link } from 'react-router-dom'
import { useCustomerAuth } from '../../hooks/useCustomerAuth'
import { apiUrl } from '../admin/adminApi'
import { ENDPOINTS } from '../../api/endpoints'
import SuccessOverlay from '../../components/SuccessOverlay'
import CaptchaWidget from '../../components/booking/CaptchaWidget'
import styles from './CustomerAuth.module.css'

/**
 * CustomerRegisterPage — full sign-up form allowing new customers to make an account.
 * Enforces strong validation and sends the customer to sign in after success.
 */
export default function CustomerRegisterPage() {
  const navigate = useNavigate()
  const { isAuthenticated } = useCustomerAuth()

  // Form field state trackers
  const [name, setName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [showPassword, setShowPassword] = useState(false)

  // OTP Verification state trackers
  const [otp, setOtp] = useState('')
  const [otpSent, setOtpSent] = useState(false)
  const [sendingOtp, setSendingOtp] = useState(false)
  const [otpTimer, setOtpTimer] = useState(0)
  const [otpSuccessMsg, setOtpSuccessMsg] = useState('')
  const [otpErr, setOtpErr] = useState('')

  // Feedback and loading state
  const [loading, setLoading] = useState(false)
  const [errorMsg, setErrorMsg] = useState('')
  const [nameErr, setNameErr] = useState('')
  const [emailErr, setEmailErr] = useState('')
  const [passErr, setPassErr] = useState('')
  const [overlayShow, setOverlayShow] = useState(false)
  const [overlaySubtitle, setOverlaySubtitle] = useState('Redirecting you to sign in with your new account…')

  // Math CAPTCHA before creating an account
  const [captchaEnabled, setCaptchaEnabled] = useState(false)
  const [captchaToken, setCaptchaToken] = useState('')
  const [captchaQuestion, setCaptchaQuestion] = useState('')
  const [captchaAnswer, setCaptchaAnswer] = useState('')

  // Auto-redirect if already logged in
  useEffect(() => {
    if (isAuthenticated) {
      navigate('/customer/dashboard', { replace: true })
    }
  }, [isAuthenticated, navigate])

  // Countdown timer for OTP resend cooldown
  useEffect(() => {
    if (otpTimer > 0) {
      const timer = setTimeout(() => setOtpTimer(otpTimer - 1), 1000)
      return () => clearTimeout(timer)
    }
  }, [otpTimer])

  /* ── CAPTCHA (security verification) ──────────────────────────────────── */
  const loadCaptcha = useCallback(async () => {
    try {
      const res = await fetch(apiUrl(ENDPOINTS.public.captcha))
      if (res.ok) {
        const data = await res.json()
        if (data.success) {
          setCaptchaEnabled(data.captchaEnabled || false)
          setCaptchaToken(data.captchaToken || '')
          setCaptchaQuestion(data.question || '')
          setCaptchaAnswer('')
        }
      }
    } catch {
      // CAPTCHA unavailable — registration will still be allowed
    }
  }, [])

  useEffect(() => {
    void loadCaptcha()
  }, [loadCaptcha])

  // Send OTP to registration email
  const handleSendOtp = async () => {
    setEmailErr('')
    setErrorMsg('')
    setOtpSuccessMsg('')
    setOtpErr('')

    if (!name.trim() || name.trim().length < 2) {
      setNameErr('Please provide your full legal name first.')
      return
    }

    if (!email.trim() || !email.includes('@') || !email.includes('.')) {
      setEmailErr('Please enter a valid email address first.')
      return
    }

    setSendingOtp(true)
    try {
      const res = await fetch(apiUrl(ENDPOINTS.auth.customer.registerOtp), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ name: name.trim(), email: email.trim().toLowerCase() }),
      })
      const data = await res.json()
      if (res.ok && data.success) {
        setOtpSent(true)
        setOtpSuccessMsg('Verification code sent to your email.')
        setOtpTimer(60)
      } else {
        setErrorMsg(data.message || 'Failed to send verification code.')
      }
    } catch {
      setErrorMsg('Failed to send verification code. Check server connection.')
    } finally {
      setSendingOtp(false)
    }
  }

  // Field verification and constraint checking
  const validate = (): boolean => {
    let valid = true
    setNameErr('')
    setEmailErr('')
    setPassErr('')

    if (!name.trim() || name.trim().length < 2) {
      setNameErr('Please provide your full legal name.')
      valid = false
    }

    if (!email.trim() || !email.includes('@') || !email.includes('.')) {
      setEmailErr('Please enter a valid email address.')
      valid = false
    }

    if (!password || password.length < 6) {
      setPassErr('Password must be at least 6 characters long.')
      valid = false
    } else if (password !== confirmPassword) {
      setPassErr('Passwords do not match.')
      valid = false
    }

    if (!otpSent) {
      setErrorMsg('Please request a verification code and verify your email first.')
      valid = false
    } else if (!otp.trim()) {
      setOtpErr('Verification code is required.')
      valid = false
    }

    return valid
  }

  // Submit registration payload to backend endpoint
  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    if (!validate()) return
    if (captchaEnabled && !captchaAnswer.trim()) {
      setErrorMsg('Please solve the security verification before creating your account.')
      return
    }

    setLoading(true)
    setErrorMsg('')

    try {
      const payload = JSON.stringify({
        name: name.trim(),
        email: email.trim().toLowerCase(),
        password: password,
        otp: otp.trim(),
        captchaToken,
        captchaAnswer: captchaAnswer.trim(),
      })

      const res = await fetch(apiUrl(ENDPOINTS.auth.customer.register), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: payload,
      })

      const data = await res.json()
      if (res.ok && data.success) {
        const hasOutstandingFee = data.outstandingFeeBlocked === true
        setOverlaySubtitle(hasOutstandingFee
          ? (data.warning || 'You have an outstanding unpaid parking fee. Sign in and settle it before booking.')
          : 'Redirecting you to sign in with your new account…')
        setOverlayShow(true)
        setTimeout(() => {
          navigate('/customer/login', {
            replace: true,
            state: {
              registered: true,
              identifier: email.trim().toLowerCase(),
            },
          })
        }, hasOutstandingFee ? 4500 : 1500)
      } else {
        setErrorMsg(data.message || 'Registration failed. Email may already be in use.')
        // CAPTCHA tokens are single-use, so issue a fresh challenge on failure
        void loadCaptcha()
      }
    } catch {
      setErrorMsg('Server connection error. Please try again later.')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className={styles.authContainer}>
      <SuccessOverlay
        show={overlayShow}
        message="Account Created!"
        subtitle={overlaySubtitle}
      />

      <div className={styles.authCard} style={{ maxWidth: '520px' }}>
        <div className={styles.headerWrap}>
          <div className={styles.logoBadge}>+</div>
          <h1 className={styles.title}>Create Account</h1>
          <p className={styles.subtitle}>Register to unlock monthly passes and smart tracking</p>
        </div>

        {errorMsg && (
          <div className="alert alert-danger d-flex align-items-center mb-4" role="alert">
            <i aria-hidden="true" className="bi bi-exclamation-octagon-fill me-2"></i>
            <span className="small">{errorMsg}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} noValidate>
          <div className={styles.formGroup}>
            <label className={styles.label} htmlFor="name">Full Name</label>
            <div className={styles.inputWrap}>
              <i aria-hidden="true" className={`bi bi-person-badge-fill ${styles.inputIcon}`}></i>
              <input
                type="text"
                id="name"
                className={styles.inputField}
                aria-describedby={nameErr ? "name-error" : undefined}
                placeholder="Enter your full name"
                value={name}
                onChange={(e) => {
                  setName(e.target.value)
                  setNameErr('')
                }}
              />
            </div>
            {nameErr && <div id="name-error" className={styles.errorText} aria-live="polite"><i aria-hidden="true" className="bi bi-x-circle"></i> {nameErr}</div>}
          </div>

          <div className={styles.formGroup}>
            <label className={styles.label} htmlFor="email">Email Address</label>
            <div className="d-flex gap-2">
              <div className={styles.inputWrap} style={{ flex: 1 }}>
                <i aria-hidden="true" className={`bi bi-envelope-fill ${styles.inputIcon}`}></i>
                <input
                  type="email"
                  id="email"
                  className={styles.inputField}
                  placeholder="name@email.com"
                  value={email}
                  onChange={(e) => {
                    setEmail(e.target.value)
                    setEmailErr('')
                    setOtpSent(false)
                    setOtpSuccessMsg('')
                    setOtpTimer(0)
                  }}
                />
              </div>
              <button
                type="button"
                className="btn btn-outline-info"
                style={{
                  borderColor: '#0f8b82',
                  color: '#0f8b82',
                  fontWeight: 600,
                  minWidth: '110px',
                }}
                onClick={handleSendOtp}
                disabled={sendingOtp || otpTimer > 0}
              >
                {sendingOtp ? (
                  <span className="spinner-border spinner-border-sm" role="status" aria-hidden="true"></span>
                ) : otpTimer > 0 ? (
                  `Resend (${otpTimer}s)`
                ) : (
                  'Send Code'
                )}
              </button>
            </div>
            {emailErr && <div id="email-error" className={styles.errorText} aria-live="polite"><i aria-hidden="true" className="bi bi-x-circle"></i> {emailErr}</div>}
            {otpSuccessMsg && <div className="text-success small mt-1"><i aria-hidden="true" className="bi bi-check-circle-fill"></i> {otpSuccessMsg}</div>}
          </div>

          <div className={styles.formGroup}>
            <label className={styles.label} htmlFor="otp">Verification Code (OTP)</label>
            <div className={styles.inputWrap}>
              <i aria-hidden="true" className={`bi bi-shield-fill-check ${styles.inputIcon}`}></i>
              <input
                type="text"
                id="otp"
                className={styles.inputField}
                placeholder="6-digit code"
                maxLength={6}
                value={otp}
                onChange={(e) => {
                  setOtp(e.target.value)
                  setOtpErr('')
                }}
                disabled={!otpSent}
              />
            </div>
            {otpErr && <div id="otp-error" className={styles.errorText} aria-live="polite"><i aria-hidden="true" className="bi bi-x-circle"></i> {otpErr}</div>}
          </div>

          <div className="row">
            <div className="col-md-6">
              <div className={styles.formGroup}>
                <label className={styles.label} htmlFor="reg-pass">Password</label>
                <div className={styles.inputWrap}>
                  <i aria-hidden="true" className={`bi bi-lock-fill ${styles.inputIcon}`}></i>
                  <input
                    type={showPassword ? 'text' : 'password'}
                    id="reg-pass"
                    className={styles.inputField}
                    aria-describedby={passErr ? "reg-password-error" : undefined}
                    placeholder="Min. 6 characters"
                    value={password}
                    onChange={(e) => {
                      setPassword(e.target.value)
                      setPassErr('')
                    }}
                  />
                </div>
              </div>
            </div>

            <div className="col-md-6">
              <div className={styles.formGroup}>
                <label className={styles.label} htmlFor="confirm-pass">Confirm Password</label>
                <div className={styles.inputWrap}>
                  <i aria-hidden="true" className={`bi bi-check2-circle ${styles.inputIcon}`}></i>
                  <input
                    type={showPassword ? 'text' : 'password'}
                    id="confirm-pass"
                    className={styles.inputField}
                    aria-describedby={passErr ? "reg-password-error" : undefined}
                    placeholder="Repeat password"
                    value={confirmPassword}
                    onChange={(e) => {
                      setConfirmPassword(e.target.value)
                      setPassErr('')
                    }}
                  />
                  <button
                    type="button"
                    className={styles.eyeButton}
                    onClick={() => setShowPassword(!showPassword)}
                    aria-label="Toggle password visibility"
                  >
                    <i aria-hidden="true" className={`bi bi-${showPassword ? 'eye-slash' : 'eye'}`}></i>
                  </button>
                </div>
              </div>
            </div>
          </div>
          {passErr && <div id="reg-password-error" className={`${styles.errorText} mb-3`} aria-live="polite"><i aria-hidden="true" className="bi bi-x-circle"></i> {passErr}</div>}

          {/* Security verification */}
          {captchaEnabled && (
            <CaptchaWidget
              question={captchaQuestion}
              answer={captchaAnswer}
              onAnswerChange={setCaptchaAnswer}
              onRefresh={loadCaptcha}
            />
          )}

          <button type="submit" className={`${styles.submitBtn} mt-2`} disabled={loading || overlayShow}>
            {loading ? (
              <>
                <span className="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true"></span>
                Creating Account…
              </>
            ) : (
              <>
                <span>Register Account</span>
                <i aria-hidden="true" className="bi bi-check-lg fs-5"></i>
              </>
            )}
          </button>
        </form>

        <div className={styles.footerNav}>
          <span>Already have a customer account?</span>
          <Link to="/customer/login" className={styles.navLink}>Sign In Here</Link>
        </div>

        <div className="text-center mt-2">
          <Link to="/" className={styles.backLink}>
            <i aria-hidden="true" className="bi bi-arrow-left"></i>
            <span>Back to Home</span>
          </Link>
        </div>
      </div>
    </div>
  )
}
