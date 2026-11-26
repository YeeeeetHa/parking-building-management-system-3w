/* ── VerifyOtpStep ──────────────────────────────
   Step 2 of the password reset flow.
   Accepts a 6-digit OTP and verifies it against
   the backend. Supports resend with a countdown.
   ───────────────────────────────────────────── */

import { Button } from '../../../components/reusable';

interface VerifyOtpStepProps {
  accountEmail: string;
  devOtp: string;
  otp: string;
  loading: boolean;
  resendSeconds: number;
  onOtpChange: (value: string) => void;
  onVerify: () => void;
  onResend: () => void;
}

export default function VerifyOtpStep({
  accountEmail,
  devOtp,
  otp,
  loading,
  resendSeconds,
  onOtpChange,
  onVerify,
  onResend,
}: VerifyOtpStepProps) {
  return (
    <div style={{ animation: 'reveal .25s ease both' }}>
      <div className="d-flex align-items-center gap-3 mb-4 p-3 rounded-3" style={{ background: '#f0fdfa', border: '1px solid #cde8e4' }}>
        <i className="bi bi-envelope-check-fill" style={{ color: 'var(--sp-primary)', fontSize: '20px' }} />
        <div>
          <div style={{ color: '#64748b', fontSize: '12px' }}>Code sent to</div>
          <div className="fw-bold" style={{ overflowWrap: 'anywhere' }}>{accountEmail}</div>
        </div>
      </div>

      {devOtp && (
        <div className="mb-3 p-3 rounded-3" style={{ border: '1px dashed #f59e0b', background: '#fffbeb', color: '#92400e', fontSize: '13px' }}>
          Development fallback OTP: {devOtp}
        </div>
      )}

      <div className="mb-2">
        <label className="form-label fw-semibold" style={{ fontSize: '13px' }}>6-digit OTP</label>
        <input
          className="form-control text-center fw-bold"
          style={{ minHeight: '48px', fontSize: '24px', letterSpacing: '.45em', paddingLeft: 'calc(.45em + .75rem)', borderRadius: '10px' }}
          inputMode="numeric"
          maxLength={6}
          placeholder="••••••"
          value={otp}
          onChange={e => onOtpChange(e.target.value.replace(/\D/g, '').slice(0, 6))}
          onKeyDown={e => e.key === 'Enter' && onVerify()}
          autoFocus
        />
      </div>

      <div className="d-flex justify-content-between align-items-center mb-4" style={{ fontSize: '13px', color: '#64748b' }}>
        <span>{resendSeconds > 0 ? `You can resend in ${resendSeconds}s` : 'Did not receive the code?'}</span>
        <Button
          variant="link"
          className="p-0 fw-bold text-decoration-none"
          style={{ color: resendSeconds > 0 ? '#94a3b8' : 'var(--sp-primary)' }}
          onClick={() => onResend()}
          disabled={resendSeconds > 0 || loading}
        >
          Resend OTP
        </Button>
      </div>

      <Button
        variant="primary"
        fullWidth
        className="fw-bold d-flex justify-content-center align-items-center"
        style={{ minHeight: '48px', borderRadius: '10px' }}
        onClick={onVerify}
        loading={loading}
        loadingText="Verify OTP"
        disabled={otp.length !== 6}
      >
        Verify OTP
      </Button>
    </div>
  );
}
