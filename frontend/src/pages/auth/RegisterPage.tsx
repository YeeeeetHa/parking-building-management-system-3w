import { useEffect } from 'react'
import { useNavigate, Link } from 'react-router-dom'

/* ── Component ───────────────────────── */
export default function RegisterPage() {
  const navigate = useNavigate()

  /* ── Automatic Navigation Effect ───────────────────────── */
  // Redirects the visitor to the customer registration portal 2.5 seconds after the component mounts.
  useEffect(() => {
    const timer = setTimeout(() => {
      navigate('/customer/register', { replace: true })
    }, 2500)
    return () => clearTimeout(timer)
  }, [navigate])

  /* ── Render ───────────────────────── */
  return (
    <div className="auth-bg">
      <div className="auth-card text-center">
        {/* ── Header Rendering ───────────────────────── */}
        <div className="auth-logo-wrap">
          <div className="auth-logo-icon">P</div>
          <div className="auth-logo-title">SmartParking</div>
          <div className="auth-logo-sub">Registration Notice</div>
        </div>

        {/* ── Information Alert Rendering ───────────────────────── */}
        <div className="alert alert-info border-0 shadow-sm p-3 my-3">
          <i className="bi bi-info-circle-fill me-2"></i>
          Customer registration has moved to the Customer Portal.
        </div>

        {/* ── Redirection Status Rendering ───────────────────────── */}
        <p className="text-muted small mb-4">
          Redirecting you to the registration page in 2.5 seconds…
        </p>

        {/* ── Navigation Links Rendering ───────────────────────── */}
        <div className="d-flex flex-column gap-2">
          <Link to="/customer/register" className="auth-btn-primary text-decoration-none">
            Go to Customer Registration
          </Link>

          <Link to="/" className="legal-back-link justify-content-center mt-2">
            Back to Home
          </Link>
        </div>
      </div>
    </div>
  )
}
