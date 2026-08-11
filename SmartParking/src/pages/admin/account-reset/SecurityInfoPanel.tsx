/* ── SecurityInfoPanel ─────────────────────────
   Static left sidebar shown on the password reset page.
   Displays the shield-lock icon, heading, description,
   and security bullet points. No props needed.
   ───────────────────────────────────────────── */

export default function SecurityInfoPanel() {
  return (
    <aside className="p-5 text-white" style={{ background: 'linear-gradient(155deg, #0f766e 0%, #134e4a 100%)' }}>
      <div className="d-flex align-items-center justify-content-center mb-4 border rounded-3" style={{ width: '56px', height: '56px', background: 'rgba(255, 255, 255, .12)', borderColor: 'rgba(255, 255, 255, .25)', fontSize: '25px' }}>
        <i className="bi bi-shield-lock-fill" />
      </div>
      <h1 className="fw-bold mb-3" style={{ fontSize: 'clamp(25px, 3vw, 34px)', lineHeight: '1.18' }}>Secure account recovery</h1>
      <p style={{ color: 'rgba(255, 255, 255, .76)', lineHeight: '1.65' }}>
        This reset flow belongs to your signed-in account and verifies the registered email before changing the password.
      </p>
      <div className="d-none d-md-grid gap-3 mt-5" style={{ fontSize: '14px' }}>
        <div className="d-flex gap-2 align-items-start"><i className="bi bi-check-circle-fill mt-1" /><span>OTP expires after 10 seconds.</span></div>
        <div className="d-flex gap-2 align-items-start"><i className="bi bi-check-circle-fill mt-1" /><span>Verification tokens can only be used once.</span></div>
        <div className="d-flex gap-2 align-items-start"><i className="bi bi-check-circle-fill mt-1" /><span>Your account email cannot be changed here.</span></div>
      </div>
    </aside>
  );
}
