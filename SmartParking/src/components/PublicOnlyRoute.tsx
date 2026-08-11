import { Navigate } from 'react-router-dom';
import { type ReactNode } from 'react';
import { useAuth, type StaffRole } from '../hooks/useAuth';

function getDashboardPath(role: StaffRole): string {
  switch (role) {
    case 'admin':
      return '/admin/staff-management';
    case 'manager':
      return '/admin/dashboard';
    case 'staff':
      return '/staff/dashboard';
    case 'attendant':
      // Field gate attendants are redirected directly to the ticket QR scanner terminal
      return '/staff/qr-scanner';
    default:
      return '/';
  }
}

/** Redirects authenticated staff to their dashboard. */
export default function PublicOnlyRoute({ children }: { children: ReactNode }) {
  const { isAuthenticated, role } = useAuth();

  if (isAuthenticated && role) {
    return <Navigate to={getDashboardPath(role)} replace />;
  }

  return <>{children}</>;
}
