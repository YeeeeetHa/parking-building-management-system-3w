import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { ENDPOINTS } from '../../api/endpoints'
import { apiUrl } from '../admin/adminApi'
import { Button } from '../../components/reusable'

export default function ForgotPasswordPage() {
  const navigate = useNavigate()
  const [step, setStep] = useState<'email' | 'otp'>('email')
  const [email, setEmail] = useState('')
  const [name, setName] = useState('')
  const [otp, setOtp] = useState('')
  const [loading, setLoading] = useState(false)
  const [errorMsg, setErrorMsg] = useState('')
  const [infoMsg, setInfoMsg] = useState('')

  const handleSendOtp = async (e: React.FormEvent) => {
    e.preventDefault()
    setErrorMsg('')
    setInfoMsg('')
    if (!email.trim()) {
      setErrorMsg('Email address is required.')
      return
    }
    setLoading(true)
    try {
      const res = await fetch(apiUrl(ENDPOINTS.auth.forgotPassword), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email: email.trim(), name: name.trim() || undefined }),
      })
      const data = await res.json()
      if (!res.ok || !data.success) {
        throw new Error(data.message || 'Unable to send OTP.')
      }
      setStep('otp')
      setInfoMsg(`Verification code sent to ${data.email || email.trim()}.`)
    } catch (err: any) {
      setErrorMsg(err?.message || 'Unable to send OTP.')
    } finally {
      setLoading(false)
    }
  }

  const handleVerifyOtp = async (e: React.FormEvent) => {
    e.preventDefault()
    setErrorMsg('')
    if (!/^\d{6}$/.test(otp.trim())) {
      setErrorMsg('Please enter the 6-digit OTP sent to your email.')
      return
    }
    setLoading(true)
    try {
      const res = await fetch(apiUrl(ENDPOINTS.auth.verifyOtp), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email: email.trim(), otp: otp.trim() }),
      })
      const data = await res.json()
      if (!res.ok || !data.success) {
        throw new Error(data.message || 'Invalid or expired OTP.')
      }
      const token = data.resetToken || data.reset_token
      navigate(`/reset-password?email=${encodeURIComponent(email.trim())}&token=${encodeURIComponent(token)}`)
    } catch (err: any) {
      setErrorMsg(err?.message || 'Invalid or expired OTP.')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="auth-bg">
      <div className="auth-card">
        <div className="auth-logo-wrap">
          <div className="auth-logo-icon">P</div>
          <div className="auth-logo-title">Forgot Password</div>
          <div className="auth-logo-sub">Recover access to your SmartParking account</div>
        </div>

        {errorMsg && <div className="auth-alert auth-alert-error" role="alert"><span>{errorMsg}</span></div>}
        {infoMsg && <div className="alert alert-success py-2 small" role="status">{infoMsg}</div>}

        {step === 'email' ? (
          <form onSubmit={handleSendOtp} noValidate>
            <div className="auth-field">
              <label className="auth-label" htmlFor="fp-email">Account Email</label>
              <input
                id="fp-email"
                type="email"
                className="auth-input"
                style={{ paddingLeft: '0.9rem' }}
                placeholder="you@example.com"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                required
              />
            </div>
            <div className="auth-field">
              <label className="auth-label" htmlFor="fp-name">Full Name (optional)</label>
              <input
                id="fp-name"
                type="text"
                className="auth-input"
                style={{ paddingLeft: '0.9rem' }}
                placeholder="Account holder name"
                value={name}
                onChange={(e) => setName(e.target.value)}
              />
            </div>
            <Button type="submit" variant="auth" loading={loading}>
              <span>Send Verification Code</span>
            </Button>
          </form>
        ) : (
          <form onSubmit={handleVerifyOtp} noValidate>
            <div className="auth-field">
              <label className="auth-label" htmlFor="fp-otp">6-Digit OTP</label>
              <input
                id="fp-otp"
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
            <Button type="submit" variant="auth" loading={loading}>
              <span>Verify OTP</span>
            </Button>
          </form>
        )}

        <div className="d-flex justify-content-between mt-4">
          <Link to="/login" className="legal-back-link">Back to Sign In</Link>
          <Link to="/" className="legal-back-link">Home</Link>
        </div>
      </div>
    </div>
  )
}
