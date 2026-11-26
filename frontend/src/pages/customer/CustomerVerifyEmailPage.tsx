import { useState, useEffect, useRef } from 'react'
import { useNavigate, useLocation } from 'react-router-dom'
import { useCustomerAuth } from '../../hooks/useCustomerAuth'
import { apiUrl } from '../admin/adminApi'
import { ENDPOINTS } from '../../api/endpoints'
import SuccessOverlay from '../../components/SuccessOverlay'
import { Button } from '../../components/reusable'
import styles from './CustomerAuth.module.css'

type RegisterLocationState = {
  name?: string
  email?: string
  password?: string
} | null

const OTP_LENGTH = 6

/**
 * CustomerVerifyEmailPage — verifies the 6-digit email OTP before completing registration.
 */
export default function CustomerVerifyEmailPage() {
  const navigate = useNavigate()
  const location = useLocation()
  const { isAuthenticated } = useCustomerAuth()

  const state = location.state as RegisterLocationState
  const name = state?.name ?? ''
  const email = state?.email ?? ''
  const password = state?.password ?? ''

  const [digits, setDigits] = useState<string[]>(Array(OTP_LENGTH).fill(''))
  const [loading, setLoading] = useState(false)
  const [resending, setResending] = useState(false)
  const [otpTimer, setOtpTimer] = useState(0)
  const [errorMsg, setErrorMsg] = useState('')
  const [otpErr, setOtpErr] = useState('')
  const [otpSuccessMsg, setOtpSuccessMsg] = useState('')
  const [overlayShow, setOverlayShow] = useState(false)

  const inputRefs = useRef<Array<HTMLInputElement | null>>([])

  useEffect(() => {
    if (isAuthenticated) {
      navigate('/customer/dashboard', { replace: true })
      return
    }
    if (!name || !email || !password) {
      navigate('/customer/register', { replace: true })
    }
  }, [isAuthenticated, name, email, password, navigate])

  useEffect(() => {
    if (otpTimer > 0) {
      const timer = setTimeout(() => setOtpTimer(otpTimer - 1), 1000)
      return () => clearTimeout(timer)
    }
  }, [otpTimer])

  const handleDigitChange = (idx: number, raw: string) => {
    const cleaned = raw.replace(/\D/g, '')
    setOtpErr('')
    setErrorMsg('')

    if (!cleaned) {
      setDigits((prev) => {
        const next = [...prev]
        next[idx] = ''
        return next
      })
      return
    }

    if (cleaned.length > 1) {
      const chars = cleaned.slice(0, OTP_LENGTH).split('')
      setDigits((prev) => {
        const next = [...prev]
        chars.forEach((char, offset) => {
          if (idx + offset < OTP_LENGTH) {
            next[idx + offset] = char
          }
        })
        return next
      })
      const targetIdx = Math.min(idx + chars.length, OTP_LENGTH - 1)
      inputRefs.current[targetIdx]?.focus()
      return
    }

    setDigits((prev) => {
      const next = [...prev]
      next[idx] = cleaned
      return next
    })
    if (idx < OTP_LENGTH - 1) {
      inputRefs.current[idx + 1]?.focus()
    }
  }

  const handleKeyDown = (idx: number, e: React.KeyboardEvent<HTMLInputElement>) => {
    if (e.key === 'Backspace') {
      if (!digits[idx] && idx > 0) {
        e.preventDefault()
        setDigits((prev) => {
          const next = [...prev]
          next[idx - 1] = ''
          return next
        })
        inputRefs.current[idx - 1]?.focus()
      }
    } else if (e.key === 'ArrowLeft' && idx > 0) {
      e.preventDefault()
      inputRefs.current[idx - 1]?.focus()
    } else if (e.key === 'ArrowRight' && idx < OTP_LENGTH - 1) {
      e.preventDefault()
      inputRefs.current[idx + 1]?.focus()
    }
  }

  const handlePaste = (e: React.ClipboardEvent<HTMLInputElement>) => {
    const pasted = e.clipboardData.getData('text').replace(/\D/g, '')
    if (!pasted) return
    e.preventDefault()
    const chars = pasted.slice(0, OTP_LENGTH).split('')
    setDigits(Array.from({ length: OTP_LENGTH }, (_, i) => chars[i] ?? ''))
    setOtpErr('')
    setErrorMsg('')
    const focusIdx = Math.min(Math.max(chars.length - 1, 0), OTP_LENGTH - 1)
    inputRefs.current[focusIdx]?.focus()
  }

  const handleResendOtp = async () => {
    if (otpTimer > 0 || resending) return
    setResending(true)
    setErrorMsg('')
    setOtpErr('')
    setOtpSuccessMsg('')

    try {
      const res = await fetch(apiUrl(ENDPOINTS.auth.customer.registerOtp), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ name, email }),
      })
      const data = await res.json()
      if (res.ok && data.success) {
        setOtpSuccessMsg('A new verification code has been sent to your email.')
        setOtpTimer(60)
      } else {
        setErrorMsg(data.message || 'Failed to resend verification code.')
      }
    } catch {
      setErrorMsg('Failed to resend verification code. Check server connection.')
    } finally {
      setResending(false)
    }
  }

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    setOtpErr('')
    setErrorMsg('')

    const otp = digits.join('')
    if (otp.length < OTP_LENGTH) {
      setOtpErr('Please enter the complete 6-digit verification code.')
      return
    }

    setLoading(true)
    try {
      const res = await fetch(apiUrl(ENDPOINTS.auth.customer.register), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          name,
          email,
          password,
          otp,
        }),
      })
      const data = await res.json()
      if (res.ok && data.success) {
        setOverlayShow(true)
        setTimeout(() => {
          navigate('/customer/login', {
            replace: true,
            state: {
              registered: true,
              identifier: email,
            },
          })
        }, 1500)
      } else {
        setErrorMsg(data.message || 'Verification failed. Please check the code and try again.')
      }
    } catch {
      setErrorMsg('Server connection error. Please try again later.')
    } finally {
      setLoading(false)
    }
  }

  if (!name || !email || !password) {
    return null
  }

  return (
    <div className={styles.authContainer}>
      <SuccessOverlay
        show={overlayShow}
        message="Account Created!"
        subtitle="Redirecting you to sign in with your new account…"
      />

      <div className={styles.authCard}>
        <div className={styles.headerWrap}>
          <div className={styles.logoBadge}>
            <i aria-hidden="true" className="bi bi-envelope"></i>
          </div>
          <h1 className={styles.title}>Verify Your Email</h1>
          <p className={styles.subtitle}>
            We&apos;ve sent a 6-digit verification code to{' '}
            <strong className={styles.subtitleStrong}>{email}</strong>. Enter the code below to complete registration.
          </p>
        </div>

        {errorMsg && (
          <div className="alert alert-danger d-flex align-items-center mb-3" role="alert">
            <i aria-hidden="true" className="bi bi-exclamation-octagon-fill me-2"></i>
            <span className="small">{errorMsg}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} noValidate>
          <div className={styles.otpGrid} onPaste={handlePaste}>
            {digits.map((digit, idx) => (
              <input
                key={idx}
                ref={(el) => { inputRefs.current[idx] = el }}
                type="text"
                inputMode="numeric"
                maxLength={1}
                aria-label={`Verification digit ${idx + 1}`}
                autoComplete={idx === 0 ? 'one-time-code' : 'off'}
                className={styles.otpBox}
                value={digit}
                onChange={(e) => handleDigitChange(idx, e.target.value)}
                onKeyDown={(e) => handleKeyDown(idx, e)}
              />
            ))}
          </div>

          {otpErr && (
            <div className={`${styles.errorText} justify-content-center mb-3`} aria-live="polite">
              <i aria-hidden="true" className="bi bi-x-circle"></i> {otpErr}
            </div>
          )}

          {otpSuccessMsg && (
            <div className="text-success small text-center mb-3" aria-live="polite">
              <i aria-hidden="true" className="bi bi-check-circle-fill me-1"></i>
              {otpSuccessMsg}
            </div>
          )}

          <div className={styles.resendRow}>
            <span>Didn&apos;t receive the code?</span>
            <button
              type="button"
              className={styles.resendBtn}
              onClick={handleResendOtp}
              disabled={otpTimer > 0 || resending || loading}
            >
              {otpTimer > 0 ? `Resend Code (${otpTimer}s)` : resending ? 'Sending…' : 'Resend Code'}
            </button>
          </div>

          <Button
            type="submit"
            variant="unstyled"
            className={styles.submitBtn}
            loading={loading}
            loadingText="Verifying…"
            disabled={overlayShow}
          >
            <span>Verify &amp; Complete Registration</span>
          </Button>
        </form>

        <div className={styles.verifyBackWrap}>
          <button
            type="button"
            className={styles.verifyBackBtn}
            onClick={() => navigate('/customer/register', { state: { name, email } })}
          >
            <i aria-hidden="true" className="bi bi-arrow-left"></i>
            <span>Back to registration details</span>
          </button>
        </div>
      </div>
    </div>
  )
}
