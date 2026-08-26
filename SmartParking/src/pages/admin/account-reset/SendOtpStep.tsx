/* ── SendOtpStep ────────────────────────────────
   Step 1 of the password reset flow.
   Collects the username and sends an OTP to the
   registered email address.
   ───────────────────────────────────────────── */

interface SendOtpStepProps {
  accountEmail: string;
  accountUsername: string;
  loading: boolean;
  alertMessage: string | null;
  onUsernameChange: (value: string) => void;
  onClearAlert: () => void;
  onSend: () => void;
}

export default function SendOtpStep({
  accountEmail,
  accountUsername,
  loading,
  alertMessage,
  onUsernameChange,
  onClearAlert,
  onSend,
}: SendOtpStepProps) {
  return (
    <div style={{ animation: 'reveal .25s ease both' }}>
      <div className="mb-3">
        <label className="form-label fw-semibold" htmlFor="accountResetUsername" style={{ fontSize: '13px' }}>
          Username
        </label>
        <input
          id="accountResetUsername"
          className="form-control"
          style={{ minHeight: '48px', borderRadius: '10px' }}
          type="text"
          autoComplete="username"
          placeholder="Enter your username"
          value={accountUsername}
          onChange={event => {
            onUsernameChange(event.target.value);
            if (alertMessage === 'Username is required.') onClearAlert();
          }}
        />
      </div>
      <div className="d-flex align-items-center gap-3 mb-4 p-3 rounded-3" style={{ background: '#f0fdfa', border: '1px solid #cde8e4' }}>
        <i className="bi bi-envelope-check-fill" style={{ color: 'var(--sp-primary)', fontSize: '20px' }} />
        <div>
          <div style={{ color: '#64748b', fontSize: '12px' }}>OTP will be sent to</div>
          <div className="fw-bold" style={{ overflowWrap: 'anywhere' }}>{accountEmail || 'Loading...'}</div>
        </div>
      </div>
      <button
        className="btn w-100 fw-bold text-white d-flex justify-content-center align-items-center"
        style={{ minHeight: '48px', background: 'var(--sp-primary)', borderRadius: '10px' }}
        onClick={() => onSend()}
        disabled={loading || !accountEmail || !accountUsername.trim()}
      >
        {loading ? <span className="spinner-border spinner-border-sm me-2" /> : null}
        Send verification code
      </button>
    </div>
  );
}
