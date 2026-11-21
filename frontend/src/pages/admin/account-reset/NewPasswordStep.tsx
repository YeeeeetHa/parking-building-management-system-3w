/* ── NewPasswordStep ────────────────────────────
   Step 3 of the password reset flow.
   After OTP verification, the user sets a new
   password (minimum 6 characters, with confirmation).
   ───────────────────────────────────────────── */

interface NewPasswordStepProps {
  loading: boolean;
  newPassword: string;
  confirmPassword: string;
  onNewPasswordChange: (value: string) => void;
  onConfirmPasswordChange: (value: string) => void;
  onSubmit: () => void;
}

export default function NewPasswordStep({
  loading,
  newPassword,
  confirmPassword,
  onNewPasswordChange,
  onConfirmPasswordChange,
  onSubmit,
}: NewPasswordStepProps) {
  return (
    <div style={{ animation: 'reveal .25s ease both' }}>
      <div className="mb-3">
        <label className="form-label fw-semibold" style={{ fontSize: '13px' }}>New password</label>
        <input
          className="form-control"
          style={{ minHeight: '48px', borderRadius: '10px' }}
          type="password"
          minLength={6}
          value={newPassword}
          onChange={e => onNewPasswordChange(e.target.value)}
          autoFocus
        />
        <div className="mt-1" style={{ fontSize: '12px', color: '#64748b' }}>Use at least 6 characters.</div>
      </div>
      <div className="mb-4">
        <label className="form-label fw-semibold" style={{ fontSize: '13px' }}>Confirm new password</label>
        <input
          className="form-control"
          style={{ minHeight: '48px', borderRadius: '10px' }}
          type="password"
          minLength={6}
          value={confirmPassword}
          onChange={e => onConfirmPasswordChange(e.target.value)}
          onKeyDown={e => e.key === 'Enter' && onSubmit()}
        />
      </div>
      <button
        className="btn w-100 fw-bold text-white d-flex justify-content-center align-items-center"
        style={{ minHeight: '48px', background: 'var(--sp-primary)', borderRadius: '10px' }}
        onClick={onSubmit}
        disabled={loading}
      >
        {loading ? <span className="spinner-border spinner-border-sm me-2" /> : null}
        Update password
      </button>
    </div>
  );
}
