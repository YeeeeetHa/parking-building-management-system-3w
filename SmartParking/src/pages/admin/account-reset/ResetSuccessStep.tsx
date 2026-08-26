/* ── ResetSuccessStep ───────────────────────────
   Final step of the password reset flow.
   Displays a success checkmark and a link back
   to the account profile. No props needed.
   ───────────────────────────────────────────── */

import { Link } from 'react-router-dom';

export default function ResetSuccessStep() {
  return (
    <div className="text-center py-4" style={{ animation: 'reveal .25s ease both' }}>
      <div className="d-flex align-items-center justify-content-center mx-auto mb-4" style={{ width: '68px', height: '68px', borderRadius: '50%', background: '#d1fae5', color: '#047857', fontSize: '30px' }}>
        <i className="bi bi-check-lg" />
      </div>
      <h3 className="h4 fw-bold mb-3">Password updated</h3>
      <p className="text-secondary mb-4">Your account password has been changed successfully.</p>
      <Link to="/admin/profile" className="btn fw-bold text-white px-4 py-2" style={{ background: 'var(--sp-primary)', borderRadius: '10px' }}>
        Return to Account
      </Link>
    </div>
  );
}
