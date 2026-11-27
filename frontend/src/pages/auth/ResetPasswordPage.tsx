import { useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { ENDPOINTS } from '../../api/endpoints'
import { apiUrl } from '../admin/adminApi'
import { Button } from '../../components/reusable'
import SuccessOverlay from '../../components/SuccessOverlay'

export default function ResetPasswordPage() {
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()
  const token = searchParams.get('token') || ''
  const email = searchParams.get('email') || ''

  const [password, setPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [loading, setLoading] = useState(false)
  const [errorMsg, setErrorMsg] = useState('')
  const [overlayShow, setOverlayShow] = useState(false)

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    setErrorMsg('')

    if (!token || !email) {
      setErrorMsg('Invalid or missing reset link parameters.')
      return
    }
    if (password.length < 6) {
      setErrorMsg('Password must be at least 6 characters.')
      return
    }
    if (password !== confirmPassword) {
      setErrorMsg('Passwords do not match.')
      return
    }

    setLoading(true)
    try {
      const res = await fetch(apiUrl(ENDPOINTS.auth.resetPassword), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          email,
          resetToken: token,
          newPassword: password,
          confirmPassword,
        }),
      })
      const data = await res.json()
      if (!res.ok || !data.success) {
        throw new Error(data.message || 'Failed to reset password.')
      }
      setOverlayShow(true)
      setTimeout(() => navigate('/login', { replace: true }), 1200)
    } catch (err: any) {
      setErrorMsg(err?.message || 'Failed to reset password.')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="auth-bg">
      <SuccessOverlay show={overlayShow} message="Password reset!" subtitle="Redirecting to Sign In…" />
      <div className="auth-card">
        <div className="auth-logo-wrap">
          <div className="auth-logo-icon">P</div>
          <div className="auth-logo-title">Set New Password</div>
          <div className="auth-logo-sub">{email || 'Reset your SmartParking password'}</div>
        </div>

        {errorMsg && <div className="auth-alert auth-alert-error" role="alert"><span>{errorMsg}</span></div>}

        <form onSubmit={handleSubmit} noValidate>
          <div className="auth-field">
            <label className="auth-label" htmlFor="rp-pass">New Password</label>
            <input
              id="rp-pass"
              type="password"
              className="auth-input"
              style={{ paddingLeft: '0.9rem' }}
              placeholder="Min 6 characters"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              required
            />
          </div>
          <div className="auth-field">
            <label className="auth-label" htmlFor="rp-confirm">Confirm Password</label>
            <input
              id="rp-confirm"
              type="password"
              className="auth-input"
              style={{ paddingLeft: '0.9rem' }}
              placeholder="Confirm new password"
              value={confirmPassword}
              onChange={(e) => setConfirmPassword(e.target.value)}
              required
            />
          </div>
          <Button type="submit" variant="auth" loading={loading}>
            <span>Reset Password</span>
          </Button>
        </form>

        <div className="d-flex justify-content-center mt-4">
          <Link to="/login" className="legal-back-link">Back to Sign In</Link>
        </div>
      </div>
    </div>
  )
}
