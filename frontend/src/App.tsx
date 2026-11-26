import { useEffect } from 'react'
import { BrowserRouter, Routes, Route, Navigate, useLocation } from 'react-router-dom'
import ProtectedRoute from './components/ProtectedRoute'
import PublicOnlyRoute from './components/PublicOnlyRoute'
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

// Admin Pages
import AdminDashboardPage from './pages/admin/DashboardPage'
import AdminStaffManagementPage from './pages/admin/StaffManagementPage'
import AdminCustomerFeedbackPage from './pages/admin/CustomerFeedbackPage'
import AdminSystemConfigPage from './pages/admin/SystemConfigPage'
import AdminProfilePage from './pages/admin/ProfilePage'
import AdminAccountPasswordResetPage from './pages/admin/AccountPasswordResetPage'
import AdminCustomerManagementPage from './pages/admin/CustomerManagementPage'
import AdminAuditLogPage from './pages/admin/AuditLogPage'

// Customer Pages
import CustomerFeedbackPage from './pages/customer/FeedbackPage'
import CustomerEntryPage from './pages/customer/CustomerEntryPage'
import CustomerLoginPage from './pages/customer/CustomerLoginPage'
import CustomerRegisterPage from './pages/customer/CustomerRegisterPage'
import CustomerVerifyEmailPage from './pages/customer/CustomerVerifyEmailPage'
import CustomerDashboardPage from './pages/customer/CustomerDashboardPage'

// Staff Pages
import StaffDashboardPage from './pages/staff/DashboardPage'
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
  '/privacy-policy': 'Privacy Policy',
  '/terms-of-service': 'Terms of Service',
  '/terms': 'Terms of Service',
  '/access-denied': 'Access Denied',
  '/login': 'Staff Login',
  '/register': 'Register Account',
  '/forgot-password': 'Forgot Password',
  '/reset-password': 'Reset Password',
  '/customer/feedback': 'Customer Feedback',
  '/customer/entry': 'Customer Portal',
  '/customer/login': 'Customer Login',
  '/customer/register': 'Customer Sign Up',
  '/customer/verify-email': 'Verify Your Email',
  '/customer/dashboard': 'Customer Dashboard',
  '/customer-entry': 'Customer Portal',
  '/Customer_Portal': 'Customer Portal',
  '/customer/index': 'Customer Portal',
  '/admin/dashboard': 'System Overview',
  '/admin/customers': 'Customer Accounts Management',
  '/admin/staff-management': 'Staff Management',
  '/staff/blacklist': 'Customer Blacklist',
  '/admin/customer-feedback': 'Customer Feedback Management',
  '/admin/system-config': 'System Configuration',
  '/admin/profile': 'Profile',
  '/admin/account-password-reset': 'Change Password',
  '/staff/dashboard': 'Staff Dashboard',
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
  '/customer/login',
  '/customer/register',
  '/customer/verify-email',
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
        <Route path="/privacy-policy" element={<PrivacyPolicyPage />} />
        <Route path="/terms-of-service" element={<TermsOfServicePage />} />
        <Route path="/terms" element={<TermsOfServicePage />} />
        <Route path="/access-denied" element={<AccessDeniedPage />} />

        {/* ── Guest Only Authentication Routes ───────────────────────── */}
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

        {/* ── Customer Portal Routes (Public Access) ───────────────────────── */}
        <Route path="/customer/feedback" element={<CustomerFeedbackPage />} />
        <Route path="/customer/entry" element={<CustomerEntryPage />} />
        <Route path="/customer/login" element={<CustomerLoginPage />} />
        <Route path="/customer/register" element={<CustomerRegisterPage />} />
        <Route path="/customer/verify-email" element={<CustomerVerifyEmailPage />} />
        <Route path="/customer/dashboard" element={<CustomerDashboardPage />} />
        <Route path="/customer-entry" element={<CustomerEntryPage />} />
        <Route path="/Customer_Portal" element={<CustomerEntryPage />} />
        <Route path="/customer/index" element={<CustomerEntryPage />} />

        <Route
          path="/admin/account-password-reset"
          element={
            <ProtectedRoute allowedRoles={['admin', 'manager', 'staff', 'attendant']}>
              <AdminAccountPasswordResetPage />
            </ProtectedRoute>
          }
        />

        <Route
          element={
            <ProtectedRoute allowedRoles={['admin', 'manager', 'staff', 'attendant']}>
              <AdminLayout />
            </ProtectedRoute>
          }
        >
          <Route
            path="/admin/dashboard"
            element={
              <ProtectedRoute allowedRoles={['manager']}>
                <AdminDashboardPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/admin/staff-management"
            element={
              <ProtectedRoute allowedRoles={['admin']}>
                <AdminStaffManagementPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/admin/customers"
            element={
              <ProtectedRoute allowedRoles={['manager']}>
                <AdminCustomerManagementPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/admin/customer-feedback"
            element={
              <ProtectedRoute allowedRoles={['manager', 'staff']}>
                <AdminCustomerFeedbackPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/admin/system-config"
            element={
              <ProtectedRoute allowedRoles={['admin', 'manager']}>
                <AdminSystemConfigPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/admin/audit-logs"
            element={
              <ProtectedRoute allowedRoles={['admin']}>
                <AdminAuditLogPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/admin/profile"
            element={
              <ProtectedRoute allowedRoles={['admin', 'manager', 'staff', 'attendant']}>
                <AdminProfilePage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/staff/dashboard"
            element={
              <ProtectedRoute allowedRoles={['manager', 'staff', 'attendant']}>
                <StaffDashboardPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/staff/blacklist"
            element={
              <ProtectedRoute allowedRoles={['manager', 'staff', 'attendant']}>
                <StaffBlacklistPage />
              </ProtectedRoute>
            }
          />
        </Route>
        {/* ── Fallback Route ───────────────────────── */}
        {/* Catches any unknown URLs and redirects backwards to the public homepage */}
        <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </PageTransition>
  )
}

export default App
