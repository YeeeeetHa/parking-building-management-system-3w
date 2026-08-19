import { useEffect } from 'react'
import { BrowserRouter, Routes, Route, Navigate, useLocation } from 'react-router-dom'
import ProtectedRoute from './components/ProtectedRoute'
import PublicOnlyRoute from './components/PublicOnlyRoute'
import PageTransition from './components/PageTransition'
import ErrorBoundary from './components/ErrorBoundary'

/* ── Page Component Imports ───────────────────────── */

// Auth Pages
import LoginPage from './pages/auth/LoginPage'
import RegisterPage from './pages/auth/RegisterPage'
import ForgotPasswordPage from './pages/auth/ForgotPasswordPage'
import ResetPasswordPage from './pages/auth/ResetPasswordPage'

// Admin Pages
import AdminDashboardPage from './pages/admin/DashboardPage'
import AdminBookingPage from './pages/admin/BookingPage'
import AdminParkingManagementPage from './pages/admin/ParkingManagementPage'
import AdminStaffManagementPage from './pages/admin/StaffManagementPage'
import AdminCustomerFeedbackPage from './pages/admin/CustomerFeedbackPage'
import AdminRefundExceptionsPage from './pages/admin/RefundExceptionsPage'
import AdminReportPage from './pages/admin/ReportPage'
import AdminVehicleTrackingPage from './pages/admin/VehicleTrackingPage'
import AdminSystemConfigPage from './pages/admin/SystemConfigPage'
import AdminProfilePage from './pages/admin/ProfilePage'
import AdminAccountPasswordResetPage from './pages/admin/AccountPasswordResetPage'
import AdminFacilityManagementPage from './pages/admin/AdminFacilityManagementPage'
import AdminMonthlyPassesPage from './pages/admin/AdminMonthlyPassesPage'
import AdminCustomerManagementPage from './pages/admin/CustomerManagementPage'
import AdminAuditLogPage from './pages/admin/AuditLogPage'
import AdminRevenueAdjustmentLogPage from './pages/admin/RevenueAdjustmentLogPage'
import AdminVehiclesPage from './pages/admin/AdminVehiclesPage'

// Customer Pages
import CustomerBookPage from './pages/customer/BookPage'
import CustomerBookingQrPage from './pages/customer/BookingQrPage'
import UseBookingPage from './pages/customer/UseBookingPage'
import CustomerTrackPage from './pages/customer/TrackPage'
import CustomerFeedbackPage from './pages/customer/FeedbackPage'
import CustomerCancelBookingPage from './pages/customer/CancelBookingPage'
import CustomerMockVnpayPage from './pages/customer/MockVnpayPage'
import CustomerEntryPage from './pages/customer/CustomerEntryPage'
import CustomerLoginPage from './pages/customer/CustomerLoginPage'
import CustomerRegisterPage from './pages/customer/CustomerRegisterPage'
import CustomerDashboardPage from './pages/customer/CustomerDashboardPage'
import MyPassesPage from './pages/customer/MyPassesPage'
import MyBookingsPassesPage from './pages/customer/MyBookingsPassesPage'
import CustomerReportIssuePage from './pages/customer/ReportIssuePage'

// Staff Pages
import StaffDashboardPage from './pages/staff/DashboardPage'
import StaffQrScannerPage from './pages/staff/QrScannerPage'
import StaffWalkInPage from './pages/staff/WalkInPage'
import StaffBookingPage from './pages/staff/StaffBookingPage'
import StaffBlacklistPage from './pages/staff/BlacklistPage'
import CustomerIssuesPage from './pages/staff/CustomerIssuesPage'

// Admin QR Scanner
import AdminQrScannerPage from './pages/admin/QrScannerPage'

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
  '/customer/book': 'Book a Parking Slot',
  '/customer/member-book': 'Book with Monthly Pass',
  '/customer/booking-qr': 'Booking QR Code',
  '/customer/track': 'Track Booking',
  '/customer/feedback': 'Customer Feedback',
  '/customer/cancel-booking': 'Cancel Booking',
  '/customer/mock-vnpay': 'Payment',
  '/customer/mock-vnpay.html': 'Payment',
  '/customer/entry': 'Customer Portal',
  '/customer/login': 'Customer Login',
  '/customer/register': 'Customer Sign Up',
  '/customer/dashboard': 'Customer Dashboard',
  '/customer/my-passes': 'My Monthly Passes',
  '/customer/my-bookings-passes': 'My Bookings & Passes',
  '/customer/issues': 'Report an Issue',
  '/staff/issues': 'Customer Issues',
  '/customer-entry': 'Customer Portal',
  '/Customer_Portal': 'Customer Portal',
  '/customer/index': 'Customer Portal',
  '/admin/dashboard': 'System Overview',
  '/admin/bookings': 'Booking Management',
  '/admin/parking-management': 'Parking Management',
  '/admin/monthly-passes': 'Monthly Pass Management',
  '/admin/customers': 'Customer Accounts Management',
  '/admin/staff-management': 'Staff Management',
  '/staff/blacklist': 'Customer Blacklist',
  '/admin/customer-feedback': 'Customer Feedback Management',
  '/admin/refund-exceptions': 'Refund Exceptions',
  '/admin/reports': 'Reports & Analytics',
  '/admin/vehicle-tracking': 'Vehicle Tracking',
  '/admin/system-config': 'System Configuration',
  '/admin/profile': 'Profile',
  '/admin/account-password-reset': 'Change Password',
  '/staff/dashboard': 'Staff Dashboard',
  '/staff/qr-scanner': 'Staff QR Scanner',
  '/staff/walk-in': 'Walk-in Check-in',
  '/staff/book': 'Create Advance Booking',
  '/admin/qr-scanner': 'Admin QR Scanner',
}

function PageTitle() {
  const { pathname } = useLocation()

  useEffect(() => {
    document.title = PAGE_TITLES[pathname] ?? 'SmartParking'
  }, [pathname])

  return null
}

function App() {
  const routerBasename = window.location.pathname === '/Parking_Slot'
    || window.location.pathname.startsWith('/Parking_Slot/')
    ? '/Parking_Slot'
    : undefined

  /* ── Render ───────────────────────── */
  return (
    <ErrorBoundary>
      {/* Wraps the main layout inside the browser history manager */}
      <BrowserRouter basename={routerBasename}>
        <PageTitle />
        {/* Route collection grouping URL paths to page renderings */}
        <PageTransition>
        <Routes>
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
        <Route path="/customer/book" element={<CustomerBookPage />} />
        <Route path="/customer/member-book" element={<CustomerBookPage monthlyPassEnabled />} />
        <Route path="/customer/booking-qr" element={<CustomerBookingQrPage />} />
        <Route path="/customer/use" element={<UseBookingPage />} />
        <Route path="/customer/track" element={<CustomerTrackPage />} />
        <Route path="/customer/feedback" element={<CustomerFeedbackPage />} />
        <Route path="/customer/cancel-booking" element={<CustomerCancelBookingPage />} />
        <Route path="/customer/mock-vnpay" element={<CustomerMockVnpayPage />} />
        <Route path="/customer/mock-vnpay.html" element={<CustomerMockVnpayPage />} />
        <Route path="/customer/entry" element={<CustomerEntryPage />} />
        <Route path="/customer/login" element={<CustomerLoginPage />} />
        <Route path="/customer/register" element={<CustomerRegisterPage />} />
        <Route path="/customer/dashboard" element={<CustomerDashboardPage />} />
        <Route path="/customer/my-passes" element={<MyPassesPage />} />
        <Route path="/customer/my-bookings-passes" element={<MyBookingsPassesPage />} />
        <Route path="/customer/issues" element={<CustomerReportIssuePage />} />
        <Route path="/customer-entry" element={<CustomerEntryPage />} />
        <Route path="/Customer_Portal" element={<CustomerEntryPage />} />
        <Route path="/customer/index" element={<CustomerEntryPage />} />

        {/* ── Protected Admin Routes (Admin, Manager) ───────────────────────── */}
        {/* ── Protected Admin Routes (Admin, Manager) ───────────────────────── */}
        <Route
          path="/admin/dashboard"
          element={
            <ProtectedRoute allowedRoles={['admin', 'manager']}>
              <AdminDashboardPage />
            </ProtectedRoute>
          }
        />

        {/* ── Protected Booking Management (All Staff & Admin Roles) ───────────────────────── */}
        <Route
          path="/admin/bookings"
          element={
            <ProtectedRoute allowedRoles={['manager', 'staff', 'attendant']}>
              <AdminBookingPage />
            </ProtectedRoute>
          }
        />

        {/* ── Protected Parking Operations (Admin, Manager) ───────────────────────── */}
        <Route
          path="/admin/parking-management"
          element={
            <ProtectedRoute allowedRoles={['manager']}>
              <AdminParkingManagementPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/admin/monthly-passes"
          element={
            <ProtectedRoute allowedRoles={['admin', 'manager']}>
              <AdminMonthlyPassesPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/admin/vehicles"
          element={
            <ProtectedRoute allowedRoles={['manager']}>
              <AdminVehiclesPage />
            </ProtectedRoute>
          }
        />

        {/* ── Admin Facility Management (Admin Only) ───────────────────────── */}
        <Route
          path="/admin/facility"
          element={
            <ProtectedRoute allowedRoles={['admin']}>
              <AdminFacilityManagementPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/admin/hierarchy"
          element={
            <ProtectedRoute allowedRoles={['admin']}>
              <AdminFacilityManagementPage />
            </ProtectedRoute>
          }
        />

        {/* ── Protected Staff Management (Admin Only) ───────────────────────── */}
        <Route
          path="/admin/staff-management"
          element={
            <ProtectedRoute allowedRoles={['admin']}>
              <AdminStaffManagementPage />
            </ProtectedRoute>
          }
        />

        {/* ── Protected Customer Management (Admin, Manager, Staff) ───────────────────────── */}
        <Route
          path="/admin/customers"
          element={
            <ProtectedRoute allowedRoles={['manager']}>
              <AdminCustomerManagementPage />
            </ProtectedRoute>
          }
        />

        {/* ── Protected Customer Feedback (Manager, Staff) ───────────────────────── */}
        <Route
          path="/admin/customer-feedback"
          element={
            <ProtectedRoute allowedRoles={['manager', 'staff']}>
              <AdminCustomerFeedbackPage />
            </ProtectedRoute>
          }
        />

        {/* ── Protected Refund Exceptions (Admin Only) ───────────────────────── */}
        <Route
          path="/admin/refund-exceptions"
          element={
            <ProtectedRoute allowedRoles={['manager']}>
              <AdminRefundExceptionsPage />
            </ProtectedRoute>
          }
        />

        {/* ── Protected Reports & Analytics (Admin, Manager) ───────────────────────── */}
        <Route
          path="/admin/reports"
          element={
            <ProtectedRoute allowedRoles={['admin', 'manager']}>
              <AdminReportPage />
            </ProtectedRoute>
          }
        />

        {/* ── Protected Vehicle Tracking (Operations Staff & Admin Roles) ───────────────────────── */}
        <Route
          path="/admin/vehicle-tracking"
          element={
            <ProtectedRoute allowedRoles={['admin', 'manager', 'staff', 'attendant']}>
              <AdminVehicleTrackingPage />
            </ProtectedRoute>
          }
        />

        {/* ── Protected System Settings (Admin Only) ───────────────────────── */}
        <Route
          path="/admin/system-config"
          element={
            <ProtectedRoute allowedRoles={['admin', 'manager']}>
              <AdminSystemConfigPage />
            </ProtectedRoute>
          }
        />

        {/* ── Protected System Audit Logs (Admin Only) ───────────────────────── */}
        <Route
          path="/admin/audit-logs"
          element={
            <ProtectedRoute allowedRoles={['admin']}>
              <AdminAuditLogPage />
            </ProtectedRoute>
          }
        />

        {/* ── Protected Revenue Adjustments (Admin Only) ───────────────────────── */}
        <Route
          path="/admin/revenue-adjustments"
          element={
            <ProtectedRoute allowedRoles={['admin']}>
              <AdminRevenueAdjustmentLogPage />
            </ProtectedRoute>
          }
        />

        {/* ── Protected User Profile & Password Reset (All Auth Users) ───────────────────────── */}
        <Route
          path="/admin/profile"
          element={
            <ProtectedRoute allowedRoles={['admin', 'manager', 'staff', 'attendant']}>
              <AdminProfilePage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/admin/account-password-reset"
          element={
            <ProtectedRoute allowedRoles={['admin', 'manager', 'staff', 'attendant']}>
              <AdminAccountPasswordResetPage />
            </ProtectedRoute>
          }
        />

        {/* ── Protected Staff Portal & QR Scanners ───────────────────────── */}
        <Route
          path="/staff/dashboard"
          element={
            <ProtectedRoute allowedRoles={['manager', 'staff', 'attendant']}>
              <StaffDashboardPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/staff/qr-scanner"
          element={
            <ProtectedRoute allowedRoles={['manager', 'staff', 'attendant']}>
              <StaffQrScannerPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/staff/walk-in"
          element={
            <ProtectedRoute allowedRoles={['manager', 'staff', 'attendant']}>
              <StaffWalkInPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/staff/book"
          element={
            <ProtectedRoute allowedRoles={['manager', 'staff']}>
              <StaffBookingPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/staff/issues"
          element={
            <ProtectedRoute allowedRoles={['manager', 'staff', 'attendant']}>
              <CustomerIssuesPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/staff/blacklist"
          element={
            <ProtectedRoute allowedRoles={['admin', 'manager', 'staff', 'attendant']}>
              <StaffBlacklistPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="/admin/qr-scanner"
          element={
            <ProtectedRoute allowedRoles={['manager']}>
              <AdminQrScannerPage />
            </ProtectedRoute>
          }
        />

        {/* ── Fallback Route ───────────────────────── */}
        {/* Catches any unknown URLs and redirects backwards to the public homepage */}
        <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </PageTransition>
    </BrowserRouter>
    </ErrorBoundary>
  )
}

export default App
