import { useEffect, useState, type ReactNode } from 'react';
import { Navigate } from 'react-router-dom';
import { ENDPOINTS } from '../api/endpoints';
import { setOwnerProfileCompleted, useAuth } from '../hooks/useAuth';
import { apiUrl, getAuthToken } from '../pages/admin/adminApi';
import type { AccountSummary } from '../types/parkingPlot';

/**
 * Ensures PARKING_OWNER has completed mandatory account setup before accessing owner plot routes.
 */
export default function OwnerProfileGuard({ children }: { children: ReactNode }) {
  const { accountType, profileCompleted } = useAuth();
  const [checking, setChecking] = useState(true);
  const [verifiedComplete, setVerifiedComplete] = useState(profileCompleted);

  useEffect(() => {
    let cancelled = false;
    if (accountType !== 'parking_owner') {
      setChecking(false);
      return;
    }

    const token = getAuthToken();
    fetch(apiUrl(ENDPOINTS.owner.profile), {
      headers: token ? { Authorization: `Bearer ${token}` } : undefined,
      credentials: 'same-origin',
    })
      .then((res) => (res.ok ? res.json() : null))
      .then((data: { profileCompleted?: boolean; account?: AccountSummary } | null) => {
        if (cancelled) return;
        if (data && typeof data.profileCompleted === 'boolean') {
          setVerifiedComplete(data.profileCompleted);
          setOwnerProfileCompleted(data.profileCompleted, data.account ?? null);
        }
      })
      .catch(() => {
        if (!cancelled) setVerifiedComplete(profileCompleted);
      })
      .finally(() => {
        if (!cancelled) setChecking(false);
      });

    return () => {
      cancelled = true;
    };
  }, [accountType, profileCompleted]);

  if (checking && !verifiedComplete) {
    return (
      <div className="d-flex justify-content-center align-items-center p-5 text-muted">
        <span className="spinner-border spinner-border-sm me-2" />
        Verifying owner profile setup...
      </div>
    );
  }

  if (!verifiedComplete) {
    return <Navigate to="/owner/setup-account" replace />;
  }

  return <>{children}</>;
}
