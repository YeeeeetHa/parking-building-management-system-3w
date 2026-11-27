import { Navigate, useSearchParams } from 'react-router-dom';
import { type ReactNode } from 'react';
import { useAuth, type AccountType } from '../hooks/useAuth';

export function getDefaultRouteForAccount(accountType: AccountType, profileCompleted: boolean): string {
  switch (accountType) {
    case 'admin':
      return '/admin/dashboard';
    case 'parking_owner':
      return profileCompleted ? '/owner/dashboard' : '/owner/setup-account';
    case 'customer':
    default:
      return '/map';
  }
}

/** Redirects signed-in users away from public auth pages to their destination. */
export default function PublicOnlyRoute({ children }: { children: ReactNode }) {
  const { isAuthenticated, accountType, profileCompleted } = useAuth();
  const [searchParams] = useSearchParams();

  if (isAuthenticated && accountType) {
    const nextParam = searchParams.get('next');
    if (nextParam && nextParam.startsWith('/') && !nextParam.startsWith('//')) {
      if (accountType === 'parking_owner' && !profileCompleted) {
        return <Navigate to="/owner/setup-account" replace />;
      }
      return <Navigate to={nextParam} replace />;
    }
    return <Navigate to={getDefaultRouteForAccount(accountType, profileCompleted)} replace />;
  }

  return <>{children}</>;
}
