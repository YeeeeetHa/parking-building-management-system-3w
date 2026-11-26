/* Reliability & Accessibility Improvements: Enforced proper semantic ARIA roles across icons and interactive elements. Linked form inputs with descriptive hint/error blocks via aria-describedby for screen reader compatibility. */
import { useState, useEffect } from 'react'
import { useNavigate, useLocation, Link } from 'react-router-dom'
import { useCustomerAuth } from '../../hooks/useCustomerAuth'
import { apiUrl } from '../admin/adminApi'
import { ENDPOINTS } from '../../api/endpoints'
import { Button } from '../../components/reusable'
import styles from './CustomerAuth.module.css'

type RegisterLocationState = {
  name?: string
  email?: string
} | null

/**
 * CustomerRegisterPage — full sign-up form allowing new customers to make an account.
 * Reuses the global auth styling from CustomerLoginPage, sends the verification OTP,
 * and routes to /customer/verify-email.
 */
export default function CustomerRegisterPage() {
  const navigate = useNavigate()
  const location = useLocation()
  const { isAuthenticated } = useCustomerAuth()

  const initialState = location.state as RegisterLocationState

  // Form field state trackers
  const [name, setName] = useState(initialState?.name ?? '')
  const [email, setEmail] = useState(initialState?.email ?? '')
  const [password, setPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [showPassword, setShowPassword] = useState(false)

  // Feedback and loading state
  const [sendingOtp, setSendingOtp] = useState(false)
  const [errorMsg, setErrorMsg] = useState('')
  const [nameErr, setNameErr] = useState('')
  const [emailErr, setEmailErr] = useState('')
  const [passErr, setPassErr] = useState('')

  // Auto-redirect if already logged in
  useEffect(() => {
    if (isAuthenticated) {
      navigate('/customer/dashboard', { replace: true })
    }
  }, [isAuthenticated, navigate])

  // Validate registration fields before sending OTP
  const validateForm = (): boolean => {
    let valid = true
    setNameErr('')
    setEmailErr('')
    setPassErr('')
    setErrorMsg('')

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

    return valid
  }

  // Send OTP to registration email and navigate to /customer/verify-email
  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    if (!validateForm()) return

    const cleanName = name.trim()
    const cleanEmail = email.trim().toLowerCase()

    setSendingOtp(true)
    setErrorMsg('')
    try {
      const res = await fetch(apiUrl(ENDPOINTS.auth.customer.registerOtp), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ name: cleanName, email: cleanEmail }),
      })
      const data = await res.json()
      if (res.ok && data.success) {
        navigate('/customer/verify-email', {
          state: {
            name: cleanName,
            email: cleanEmail,
            password,
          },
        })
      } else {
        setErrorMsg(data.message || 'Failed to send verification code.')
      }
    } catch {
      setErrorMsg('Failed to send verification code. Check server connection.')
    } finally {
      setSendingOtp(false)
    }
  }

  return (
    <div className="auth-bg">
      <div className="auth-card">
        <div className="auth-logo-wrap">
          <div className="auth-logo-icon">P</div>
          <div className="auth-logo-title">Create Account</div>
          <div className="auth-logo-sub">Register to manage your portal account</div>
        </div>

        {errorMsg && (
          <div className="auth-alert auth-alert-error" role="alert">
            <i aria-hidden="true" className="bi bi-exclamation-triangle-fill"></i>
            <span>{errorMsg}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} noValidate>
          <div className="auth-field">
            <label className="auth-label" htmlFor="name">Full Name</label>
            <div className="auth-input-wrap">
              <span className="auth-ico"><i aria-hidden="true" className="bi bi-person"></i></span>
              <input
                type="text"
                id="name"
                className={`auth-input ${nameErr ? 'border-danger bg-light-danger' : ''}`}
                aria-describedby={nameErr ? 'name-error' : undefined}
                placeholder="Enter your full name"
                value={name}
                onChange={(e) => {
                  setName(e.target.value)
                  setNameErr('')
                }}
              />
            </div>
            {nameErr && <div id="name-error" className="auth-err-msg" aria-live="polite"><span>{nameErr}</span></div>}
          </div>

          <div className="auth-field">
            <label className="auth-label" htmlFor="email">Email Address</label>
            <div className="auth-input-wrap">
              <span className="auth-ico"><i aria-hidden="true" className="bi bi-envelope"></i></span>
              <input
                type="email"
                id="email"
                className={`auth-input ${emailErr ? 'border-danger bg-light-danger' : ''}`}
                aria-describedby={emailErr ? 'email-error' : undefined}
                placeholder="name@email.com"
                value={email}
                onChange={(e) => {
                  setEmail(e.target.value)
                  setEmailErr('')
                }}
              />
            </div>
            {emailErr && <div id="email-error" className="auth-err-msg" aria-live="polite"><span>{emailErr}</span></div>}
          </div>

          <div className="auth-field">
            <label className="auth-label" htmlFor="reg-pass">Password</label>
            <div className="auth-input-wrap">
              <span className="auth-ico"><i aria-hidden="true" className="bi bi-lock"></i></span>
              <input
                type={showPassword ? 'text' : 'password'}
                id="reg-pass"
                className={`auth-input ${passErr ? 'border-danger bg-light-danger' : ''}`}
                aria-describedby={passErr ? 'reg-password-error' : undefined}
                placeholder="Min. 6 characters"
                value={password}
                onChange={(e) => {
                  setPassword(e.target.value)
                  setPassErr('')
                }}
              />
            </div>
          </div>

          <div className="auth-field">
            <label className="auth-label" htmlFor="confirm-pass">Confirm Password</label>
            <div className="auth-input-wrap">
              <span className="auth-ico"><i aria-hidden="true" className="bi bi-check-circle"></i></span>
              <input
                type={showPassword ? 'text' : 'password'}
                id="confirm-pass"
                className={`auth-input auth-input-has-toggle ${passErr ? 'border-danger bg-light-danger' : ''}`}
                aria-describedby={passErr ? 'reg-password-error' : undefined}
                placeholder="Repeat password"
                value={confirmPassword}
                onChange={(e) => {
                  setConfirmPassword(e.target.value)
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
            {passErr && <div id="reg-password-error" className="auth-err-msg" aria-live="polite"><span>{passErr}</span></div>}
          </div>

          <Button
            type="submit"
            variant="auth"
            loading={sendingOtp}
            loadingText="Sending Code…"
          >
            <span>Register Account</span>
          </Button>
        </form>

        <div className={styles.loginSignup}>
          <span>Already have a customer account?</span>
          <Link to="/customer/login" className="auth-forgot">Sign In Here</Link>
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
