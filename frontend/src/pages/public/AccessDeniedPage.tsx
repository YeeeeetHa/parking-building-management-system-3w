/* ── Component ──────────────────────────────────────────────────────────── */

/**
 * Access denied fallback page displayed when an authenticated user attempts
 * to navigate to a route requiring permissions or roles beyond their authorization.
 */
export default function AccessDeniedPage() {
  /* ── Render ─────────────────────────────────────────────────────────── */
  return (
    <div
      style={{
        minHeight: '100vh',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        padding: 24,
        fontFamily: '"Inter", sans-serif',
        background: 'transparent',
      }}
    >
      <div
        className="sp-route-content"
        style={{
          width: '100%',
          maxWidth: 440,
          padding: '40px 32px',
          borderRadius: 16,
          background: 'var(--sp-surface)',
          border: '1px solid var(--sp-line)',
          textAlign: 'center',
          boxShadow: 'var(--sp-shadow)',
        }}
      >
        {/* Brand Logo */}
        <div
          style={{
            width: 52,
            height: 52,
            margin: '0 auto 24px',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            borderRadius: 4,
            background: 'var(--sp-primary)',
            color: 'var(--sp-on-primary)',
            fontSize: 22,
            fontWeight: 700,
          }}
        >
          P
        </div>

        {/* Shield Lock Icon */}
        <div
          style={{
            width: 64,
            height: 64,
            margin: '0 auto 20px',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            borderRadius: '50%',
            background: 'var(--sp-primary-soft)',
            color: 'var(--sp-link)',
          }}
          aria-hidden="true"
        >
          <svg
            width="30"
            height="30"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            strokeWidth="2"
            strokeLinecap="round"
            strokeLinejoin="round"
          >
            <rect width="18" height="11" x="3" y="11" rx="2" />
            <path d="M7 11V7a5 5 0 0 1 9.5-2" />
          </svg>
        </div>

        {/* Messaging & Actions */}
        <h1 style={{ margin: '0 0 10px', fontSize: 24, color: 'var(--sp-ink)' }}>
          You Don't Have Access
        </h1>
        <p
          style={{
            margin: '0 auto 26px',
            maxWidth: 340,
            color: 'var(--sp-muted)',
            fontSize: 14,
            lineHeight: 1.6,
          }}
        >
          Your account does not have permission to view this page. Return to your
          dashboard or contact an administrator if you need access.
        </p>

        <a
          href="/"
          style={{
            width: '100%',
            height: 44,
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            borderRadius: 8,
            background: 'var(--sp-primary)',
            color: 'var(--sp-on-primary)',
            fontSize: 14,
            fontWeight: 600,
            textDecoration: 'none',
          }}
        >
          Return to Home
        </a>

        <button
          type="button"
          onClick={() => window.history.back()}
          style={{
            display: 'inline-block',
            marginTop: 18,
            border: 0,
            background: 'none',
            color: 'var(--sp-link)',
            font: '500 13px "Inter", sans-serif',
            cursor: 'pointer',
          }}
        >
          &larr; Go Back
        </button>
      </div>
    </div>
  )
}

