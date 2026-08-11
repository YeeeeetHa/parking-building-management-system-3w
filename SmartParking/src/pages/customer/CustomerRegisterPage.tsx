/* Reliability & Accessibility Improvements: Enforced proper semantic ARIA roles across icons and interactive elements. Linked form inputs with descriptive hint/error blocks via aria-describedby for screen reader compatibility. */
import { useState, useEffect } from 'react'
import { useNavigate, Link } from 'react-router-dom'
import { useCustomerAuth } from '../../hooks/useCustomerAuth'
import { apiUrl } from '../admin/adminApi'
import SuccessOverlay from '../../components/SuccessOverlay'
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
  const [phone, setPhone] = useState('')
  const [password, setPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [showPassword, setShowPassword] = useState(false)

  // Feedback and loading state
  const [loading, setLoading] = useState(false)
  const [errorMsg, setErrorMsg] = useState('')
  const [nameErr, setNameErr] = useState('')
  const [emailErr, setEmailErr] = useState('')
  const [phoneErr, setPhoneErr] = useState('')
  const [passErr, setPassErr] = useState('')
  const [overlayShow, setOverlayShow] = useState(false)

  // Auto-redirect if already logged in
  useEffect(() => {
    if (isAuthenticated) {
      navigate('/customer/dashboard', { replace: true })
    }
  }, [isAuthenticated, navigate])

  // Field verification and constraint checking
  const validate = (): boolean => {
    let valid = true
    setNameErr('')
    setEmailErr('')
    setPhoneErr('')
    setPassErr('')

    if (!name.trim() || name.trim().length < 2) {
      setNameErr('Please provide your full legal name.')
      valid = false
    }

    if (!email.trim() || !email.includes('@') || !email.includes('.')) {
      setEmailErr('Please enter a valid email address.')
      valid = false
    }

    if (!phone.trim() || phone.trim().length < 8) {
      setPhoneErr('Please enter a reachable contact phone number.')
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

  // Submit registration payload to backend endpoint
  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    if (!validate()) return

    setLoading(true)
    setErrorMsg('')

    try {
      const payload = JSON.stringify({
        name: name.trim(),
        email: email.trim().toLowerCase(),
        phone: phone.trim(),
        password: password,
      })

      const res = await fetch(apiUrl('/api/v1/customer/auth/register'), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: payload,
      })

      const data = await res.json()
      if (res.ok && data.success) {
        setOverlayShow(true)
        setTimeout(() => {
          navigate('/customer/login', {
            replace: true,
            state: {
              registered: true,
              identifier: email.trim().toLowerCase(),
            },
          })
        }, 1500)
      } else {
        setErrorMsg(data.message || 'Registration failed. Email or phone may already be in use.')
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
        subtitle="Redirecting you to sign in with your new account…"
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

          <div className="row">
            <div className="col-md-6">
              <div className={styles.formGroup}>
                <label className={styles.label} htmlFor="email">Email Address</label>
                <div className={styles.inputWrap}>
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
                    }}
                  />
                </div>
                {emailErr && <div id="email-error" className={styles.errorText} aria-live="polite"><i aria-hidden="true" className="bi bi-x-circle"></i> {emailErr}</div>}
              </div>
            </div>

            <div className="col-md-6">
              <div className={styles.formGroup}>
                <label className={styles.label} htmlFor="phone">Phone Number</label>
                <div className={styles.inputWrap}>
                  <i aria-hidden="true" className={`bi bi-telephone-fill ${styles.inputIcon}`}></i>
                  <input
                    type="tel"
                    id="phone"
                    className={styles.inputField}
                    placeholder="0901234567"
                    value={phone}
                    onChange={(e) => {
                      setPhone(e.target.value)
                      setPhoneErr('')
                    }}
                  />
                </div>
                {phoneErr && <div id="phone-error" className={styles.errorText} aria-live="polite"><i aria-hidden="true" className="bi bi-x-circle"></i> {phoneErr}</div>}
              </div>
            </div>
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
