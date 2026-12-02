import { useEffect } from 'react'
import { BrowserRouter, Routes, Route, Navigate, useLocation } from 'react-router-dom'
import ProtectedRoute from './components/ProtectedRoute'
import PublicOnlyRoute from './components/PublicOnlyRoute'
import OwnerProfileGuard from './components/OwnerProfileGuard'
import PageTransition from './components/PageTransition'
import ErrorBoundary from './components/ErrorBoundary'
import ThemeProvider from './context/ThemeContext'
import { ThemeSwitcher } from './components/reusable'
import { AdminLayout } from './pages/admin/adminShared'

/* ── Page Component Imports ───────────────────────── */

// Auth Pages
import LoginPage from './pages/auth/LoginPage'
import RegisterPage from './pages/auth/RegisterPage'
import ForgotPasswordPage from './pages/auth/ForgotPasswordPage'
import ResetPasswordPage from './pages/auth/ResetPasswordPage'

// Map Page
import ParkingMapPage from './pages/map/ParkingMapPage'

// Owner Pages
import OwnerLayout from './pages/owner/OwnerLayout'
import OwnerAccountSetupPage from './pages/owner/OwnerAccountSetupPage'
import OwnerDashboardPage from './pages/owner/OwnerDashboardPage'
import ParkingPlotFormPage from './pages/owner/ParkingPlotFormPage'

// Admin Pages
import AdminDashboardPage from './pages/admin/DashboardPage'
import AdminAccountManagementPage from './pages/admin/AccountManagementPage'
import AdminParkingPlotModerationPage from './pages/admin/ParkingPlotModerationPage'
import AdminCustomerFeedbackPage from './pages/admin/CustomerFeedbackPage'
import AdminSystemConfigPage from './pages/admin/SystemConfigPage'
import AdminProfilePage from './pages/admin/ProfilePage'
import AdminAccountPasswordResetPage from './pages/admin/AccountPasswordResetPage'
import AdminAuditLogPage from './pages/admin/AuditLogPage'

// Customer Pages
import CustomerFeedbackPage from './pages/customer/FeedbackPage'
import CustomerDashboardPage from './pages/customer/CustomerDashboardPage'

// Moderation / Blacklist Page
import StaffBlacklistPage from './pages/staff/BlacklistPage'

// Public Pages
import HomePage from './pages/public/HomePage'
import PrivacyPolicyPage from './pages/public/PrivacyPolicyPage'
import TermsOfServicePage from './pages/public/TermsOfServicePage'
import AccessDeniedPage from './pages/public/AccessDeniedPage'

/* ── Component ───────────────────────── */

/**
 * Root Application component assembling the main view tree.
 * Assigns path strings to specific page components utilizing React Router.
 * Wraps routes requiring authentication with guards based on role access limits.
 */
const PAGE_TITLES: Record<string, string> = {
  '/': 'SmartParking',
  '/map': 'Parking Map — SmartParking',
  '/parking-map': 'Parking Map — SmartParking',
  '/privacy-policy': 'Privacy Policy',
  '/terms-of-service': 'Terms of Service',
  '/terms': 'Terms of Service',
  '/access-denied': 'Access Denied',
  '/login': 'Sign In — SmartParking',
  '/register': 'Create Account — SmartParking',
  '/forgot-password': 'Forgot Password',
  '/reset-password': 'Reset Password',
  '/customer/feedback': 'Customer Feedback',
  '/customer/dashboard': 'Customer Dashboard',
  '/owner/setup-account': 'Owner Business Setup',
  '/owner/account-setup': 'Owner Business Setup',
  '/owner/dashboard': 'Owner Parking Plots',
  '/owner/parking-plots/new': 'Create Parking Plot',
  '/admin/dashboard': 'System Overview',
  '/admin/accounts': 'Account Directory',
  '/admin/parking-plots': 'Parking Plot Moderation',
  '/staff/blacklist': 'Customer Blacklist',
  '/admin/customer-feedback': 'Customer Feedback Management',
  '/admin/system-config': 'System Configuration',
  '/admin/audit-logs': 'System Audit Logs',
  '/admin/profile': 'Profile',
  '/admin/account-password-reset': 'Change Password',
}

function PageTitle() {
  const { pathname } = useLocation()

  useEffect(() => {
    document.title = PAGE_TITLES[pathname] ?? 'SmartParking'
  }, [pathname])

  return null
}

const STANDALONE_THEME_ROUTES = new Set([
  '/login',
  '/register',
  '/forgot-password',
  '/reset-password',
  '/access-denied',
])

function FloatingThemeSwitcher() {
  const { pathname } = useLocation()
  if (!STANDALONE_THEME_ROUTES.has(pathname)) return null

  return (
    <div className="fixed top-4 right-4 z-[1100]">
      <ThemeSwitcher />
    </div>
  )
}

function App() {
  const routerBasename = window.location.pathname === '/Parking_Slot'
    || window.location.pathname.startsWith('/Parking_Slot/')
    ? '/Parking_Slot'
    : undefined

  /* ── Render ───────────────────────── */
  return (
    <ThemeProvider>
      <ErrorBoundary>
        {/* Wraps the main layout inside the browser history manager */}
        <BrowserRouter basename={routerBasename}>
          <PageTitle />
          <FloatingThemeSwitcher />
          <AppRoutes />
        </BrowserRouter>
      </ErrorBoundary>
    </ThemeProvider>
  )
}

function AppRoutes() {
  const location = useLocation()

  return (
    <PageTransition>
      <Routes location={location}>
        {/* ── Public Unauthenticated Routes ───────────────────────── */}
        <Route path="/" element={<HomePage />} />
        <Route path="/map" element={<ParkingMapPage />} />
        <Route path="/parking-map" element={<ParkingMapPage />} />
        <Route path="/privacy-policy" element={<PrivacyPolicyPage />} />
        <Route path="/terms-of-service" element={<TermsOfServicePage />} />
        <Route path="/terms" element={<TermsOfServicePage />} />
        <Route path="/access-denied" element={<AccessDeniedPage />} />

        {/* ── Authentication Routes ───────────────────────── */}
        <Route
          path="/login"
          element={
            <PublicOnlyRoute>
              <LoginPage />
            </PublicOnlyRoute>
          }
        />
        <Route
          path="/register"
          element={
            <PublicOnlyRoute>
              <RegisterPage />
            </PublicOnlyRoute>
          }
        />
        <Route
          path="/owner/register"
          element={<Navigate to="/register?type=parking_owner" replace />}
        />
        <Route
          path="/forgot-password"
          element={
            <PublicOnlyRoute>
              <ForgotPasswordPage />
            </PublicOnlyRoute>
          }
        />
        <Route
          path="/reset-password"
          element={
            <PublicOnlyRoute>
              <ResetPasswordPage />
            </PublicOnlyRoute>
          }
        />

        {/* ── Legacy Auth/Portal Redirects ───────────────────────── */}
        <Route path="/customer/login" element={<Navigate to="/login" replace />} />
        <Route path="/customer/register" element={<Navigate to="/register?type=customer" replace />} />
        <Route path="/customer/verify-email" element={<Navigate to="/register?type=customer" replace />} />
        <Route path="/customer/entry" element={<Navigate to="/customer/dashboard" replace />} />
        <Route path="/customer-entry" element={<Navigate to="/customer/dashboard" replace />} />
        <Route path="/Customer_Portal" element={<Navigate to="/customer/dashboard" replace />} />
        <Route path="/customer/index" element={<Navigate to="/customer/dashboard" replace />} />

        {/* ── Authenticated Customer Routes ───────────────────────── */}
        <Route
          path="/customer/feedback"
          element={
            <ProtectedRoute allowedRoles={['customer']}>
              <CustomerFeedbackPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/customer/dashboard"
          element={
            <ProtectedRoute allowedRoles={['customer']}>
              <CustomerDashboardPage />
            </ProtectedRoute>
          }
        />

        {/* ── Authenticated Parking Owner Portal Routes ───────────────────────── */}
        <Route
          element={
            <ProtectedRoute allowedRoles={['parking_owner']}>
              <OwnerLayout />
            </ProtectedRoute>
          }
        >
          <Route path="/owner/setup-account" element={<OwnerAccountSetupPage />} />
          <Route path="/owner/account-setup" element={<Navigate to="/owner/setup-account" replace />} />
          <Route
            path="/owner/dashboard"
            element={
              <OwnerProfileGuard>
                <OwnerDashboardPage />
              </OwnerProfileGuard>
            }
          />
          <Route
            path="/owner/parking-plots/new"
            element={
              <OwnerProfileGuard>
                <ParkingPlotFormPage />
              </OwnerProfileGuard>
            }
          />
          <Route
            path="/owner/parking-plots/:plotId/edit"
            element={
              <OwnerProfileGuard>
                <ParkingPlotFormPage />
              </OwnerProfileGuard>
            }
          />
        </Route>

        <Route
          path="/admin/account-password-reset"
          element={
            <ProtectedRoute allowedRoles={['admin', 'parking_owner', 'customer']}>
              <AdminAccountPasswordResetPage />
            </ProtectedRoute>
          }
        />

        <Route
          element={
            <ProtectedRoute allowedRoles={['admin']}>
              <AdminLayout />
            </ProtectedRoute>
          }
        >
          <Route path="/admin/dashboard" element={<AdminDashboardPage />} />
          <Route path="/admin/accounts" element={<AdminAccountManagementPage />} />
          <Route path="/admin/parking-plots" element={<AdminParkingPlotModerationPage />} />
          <Route path="/admin/staff-management" element={<Navigate to="/admin/accounts" replace />} />
          <Route path="/admin/customers" element={<Navigate to="/admin/accounts?accountType=CUSTOMER" replace />} />
          <Route path="/admin/customer-feedback" element={<AdminCustomerFeedbackPage />} />
          <Route path="/admin/system-config" element={<AdminSystemConfigPage />} />
          <Route path="/admin/audit-logs" element={<AdminAuditLogPage />} />
          <Route path="/admin/profile" element={<AdminProfilePage />} />
          <Route path="/staff/dashboard" element={<Navigate to="/admin/dashboard" replace />} />
          <Route path="/staff/blacklist" element={<StaffBlacklistPage />} />
        </Route>
        {/* ── Fallback Route ───────────────────────── */}
        {/* Catches any unknown URLs and redirects backwards to the public homepage */}
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </PageTransition>
  )
}

export default App
