# RoleGuardRemake — Authentication & Authorization Refactoring Guide

> **Date:** 2026-07-21
> **Context:** The old system served static `.html` pages protected by `RoleGuardFilter.java`.
> The frontend is now a **React SPA** (`SmartParking/`) with React Router v7.
> This guide replaces the old filter with React route guards + optional backend consolidation.

---

## 1. System Role Overview

| Role | Access Level |
|------|-------------|
| `admin` | Full access — all features, all pages, all APIs |
| `manager` | Most features except: cannot change roles to admin, cannot lock admin accounts, cannot access system/security settings. Has full access to reports, pricing, system config, bookings, feedback, refunds, vehicle tracking, parking management, audit log. |
| `staff` | Staff dashboard, QR scanner, booking list, customer feedback (view + update). No admin dashboard, no reports, no pricing, no system config, no staff management, no parking management. |
| `attendant` | Staff dashboard, QR scanner, booking list only. Most restricted — no manual check-in/out, no feedback access, no reports, no management features. |
| `customer` | **No staff token** — customer pages are public, no login required |

---

## 2. Complete Feature Permission Matrix

Where the user's permission matrix differed from the backend's actual role checks, the **backend takes precedence** (marked with ★).

| # | Feature | Admin | Manager | Staff | Attendant | Note |
|---|---------|:-----:|:-------:|:-----:|:---------:|------|
| 1 | Admin dashboard | Yes | Yes | No | No | Admin overview page |
| 2 | Staff dashboard | Yes | Yes | Yes | Yes | Attendant sees operational info only |
| 3 | QR scan check-in/check-out | Yes | Yes | Yes | Yes | Staff operate equipment, attendants scan QR |
| 4 | Booking list | Yes | Yes | Yes | Yes | |
| 5 | Check-in/check-out thủ công | Yes | Yes | Yes | **No ★** | Backend `requireManualOps` only allows admin/manager/staff |
| 6 | Approve booking | Yes | Yes | No | No | Booking management rights |
| 7 | Edit booking | Yes | Yes | No | No | |
| 8 | Cancel booking | Yes | Yes | No | No | VNPay paid → Refund Exception |
| 9 | Parking management | Yes | Yes | No | No | |
| 10 | Đổi slot Maintenance/Blocked | Yes | Yes | No | No | Audit log required |
| 11 | Vehicle tracking admin | Yes | Yes | No | No | Vehicle entry/exit history |
| 12 | Customer feedback (view) | Yes | Yes | Yes | No | |
| 13 | Customer feedback (update) | Yes | Yes | Yes | No | Do not allow attendants to update |
| 14 | Report | Yes | Yes | No | No | Staff/attendants do not review sales reports |
| 15 | System config | Yes | Yes | No | No | |
| 16 | Pricing rules | Yes | Yes | No | No | Manager can adjust if team allows |
| 17 | Staff management | Yes | Limited | No | No | Manager cannot change role to admin or lock admin |
| 18 | Refund exceptions | Yes | Yes | No | No | Only admin/manager approve/reject/retry/resolve |
| 19 | Audit log | Yes | Yes | No | No | Admin full view, manager operational view |
| 20 | System/security setting | Yes | No | No | No | Sensitive configs — admin only |
| 21 | Customer blacklist | Yes | Yes | Report only | Report only | Admin/Manager review and manage official records; Staff/Attendant submit and track reports |
| 22 | Monthly passes management | Yes | Yes | Yes | No | View & manage subscriptions; Attendant reads status at gate |

> ★ **Feature #5 note:** The user's permission matrix grants attendants manual check-in/check-out. However, the backend `BookingAPIController.requireManualOps()` only allows `admin, manager, staff`. The backend is the authoritative source — attendants cannot perform manual check-in/check-out. This document follows the backend.

---

## 3. Feature → React Route Mapping

Some routes contain multiple features. The route guard uses the **least restrictive** rule: if a role can access ANY feature on the page, the role can access the route. The page itself hides restricted features via conditional rendering based on `useAuth().role`.

| Route | Features Contained | Allowed Roles |
|-------|-------------------|---------------|
| `/` | Public landing | Public |
| `/login`, `/register`, `/forgot-password`, `/reset-password` | Auth pages | Public (redirect if already logged in) |
| `/privacy-policy`, `/terms-of-service`, `/access-denied` | Static pages | Public |
| `/customer/*` | Customer booking, tracking, feedback, dashboard, monthly passes | Public / Customer Session |
| `/admin/dashboard` | Feature #1 | `admin`, `manager` |
| `/admin/bookings` | Features #4, #5, #6, #7, #8 | `admin`, `manager`, `staff`, `attendant` |
| `/admin/parking-management` | Features #9, #10 | `admin`, `manager` |
| `/admin/monthly-passes` | Feature #22 | `admin`, `manager`, `staff` |
| `/admin/facility` | Features #9, #10 | `admin`, `manager` |
| `/admin/staff-management` | Feature #17 | `admin`, `manager` |
| `/admin/customer-feedback` | Features #12, #13 | `admin`, `manager`, `staff` |
| `/admin/refund-exceptions` | Feature #18 | `admin`, `manager` |
| `/admin/reports` | Feature #14 | `admin`, `manager` |
| `/admin/vehicle-tracking` | Feature #11 | `admin`, `manager` |
| `/admin/system-config` | Features #15, #16, #20 | `admin`, `manager` |
| `/admin/profile` | Staff profile | `admin`, `manager`, `staff`, `attendant` |
| `/admin/account-password-reset` | Password reset | `admin`, `manager`, `staff`, `attendant` |
| `/staff/dashboard` | Feature #2 | `admin`, `manager`, `staff`, `attendant` |
| `/staff/walk-in` | Feature #5 | `admin`, `manager`, `staff`, `attendant` |
| `/staff/book` | Feature #4 | `admin`, `manager`, `staff` |
| `/staff/qr-scanner` | Feature #3 | `admin`, `manager`, `staff`, `attendant` |
| `/staff/blacklist` | Feature #21 | `admin`, `manager`, `staff`, `attendant` |

> **`/admin/bookings`** — All four roles can access. Page must conditionally render:
> - Booking list → all roles
> - Manual check-in/out buttons → admin, manager, staff only (not attendant ★)
> - Approve/Edit/Cancel buttons → admin, manager only

> **`/admin/system-config`** — Both admin and manager can access. Page must hide "System/security setting" section for manager (feature #20 is admin only).

> **`/admin/staff-management`** — Manager has "Limited" access. Page must disable "change role to admin" and "lock admin" actions for manager users.

---

## 4. What to Remove

### Delete: `src/java/filter/RoleGuardFilter.java`

**Why:** It intercepts URL patterns like `/admin/*`, `/staff/*`, `/scan/*`, `/dashboard`, `/home`, `/home.html` — these are static `.html` paths. The React SPA uses client-side routes (`/admin/dashboard`, `/staff/dashboard`, etc.) which this filter never matches. The API auth is handled by `AuthUtils.requireRole()` in each controller.

---

## 5. React Frontend — Files to Create

### 5.1 Create: `SmartParking/src/hooks/useAuth.ts`

This hook reads the `SP_AUTH` cookie (set by the backend after login) and gets the role from `localStorage`. The backend stores tokens in-memory — the role is persisted client-side after login so the route guard can check it without an API call.

```typescript
export type StaffRole = 'admin' | 'manager' | 'staff' | 'attendant';

interface AuthState {
  token: string | null;
  role: StaffRole | null;
  isAuthenticated: boolean;
  isLoading: boolean;
}

const ROLE_STORAGE_KEY = 'sp_user_role';
const VALID_ROLES: StaffRole[] = ['admin', 'manager', 'staff', 'attendant'];

function getCookie(name: string): string | null {
  const match = document.cookie.match(new RegExp(`(?:^|; )${name}=([^;]*)`));
  return match ? decodeURIComponent(match[1]) : null;
}

export function useAuth(): AuthState {
  const token = getCookie('SP_AUTH');
  const storedRole = localStorage.getItem(ROLE_STORAGE_KEY) as StaffRole | null;
  const role = storedRole && VALID_ROLES.includes(storedRole) ? storedRole : null;

  return {
    token,
    role,
    isAuthenticated: !!token && !!role,
    isLoading: false,
  };
}

/** Call after successful login to persist the role. */
export function setAuthRole(role: StaffRole): void {
  localStorage.setItem(ROLE_STORAGE_KEY, role);
}

/** Call on logout. */
export function clearAuth(): void {
  localStorage.removeItem(ROLE_STORAGE_KEY);
}

/**
 * Check if a role can access a feature.
 * Use this inside page components for conditional rendering.
 *
 * @param userRole - the current user's role
 * @param featureKey - identifier from the permission matrix (e.g., 'approve_booking')
 * @returns true if the role can access the feature
 */
export function canAccess(userRole: StaffRole | null, featureKey: string): boolean {
  if (!userRole) return false;

  // Permission matrix — matches Section 2 above
  // ★ = backend takes precedence over the user's permission matrix
  const permissions: Record<string, StaffRole[]> = {
    admin_dashboard:       ['admin', 'manager'],
    staff_dashboard:       ['admin', 'manager', 'staff', 'attendant'],
    qr_scan:               ['admin', 'manager', 'staff', 'attendant'],
    booking_list:          ['admin', 'manager', 'staff', 'attendant'],
    manual_checkin:        ['admin', 'manager', 'staff'],            // ★ backend: no attendant
    approve_booking:       ['admin', 'manager'],
    edit_booking:          ['admin', 'manager'],
    cancel_booking:        ['admin', 'manager'],
    parking_management:    ['admin', 'manager'],
    slot_maintenance:      ['admin', 'manager'],
    vehicle_tracking:      ['admin', 'manager'],
    feedback_view:         ['admin', 'manager', 'staff'],
    feedback_update:       ['admin', 'manager', 'staff'],
    reports:               ['admin', 'manager'],
    system_config:         ['admin', 'manager'],
    pricing_rules:         ['admin', 'manager'],
    staff_management:      ['admin', 'manager'],
    refund_exceptions:     ['admin', 'manager'],
    audit_log:             ['admin', 'manager'],
    security_setting:      ['admin'],                                // admin only
  };

  const allowed = permissions[featureKey];
  return allowed ? allowed.includes(userRole) : false;
}
```

### 5.2 Create: `SmartParking/src/components/ProtectedRoute.tsx`

```tsx
import { Navigate, useLocation } from 'react-router-dom';
import { type ReactNode } from 'react';
import { useAuth, type StaffRole } from '../hooks/useAuth';

interface ProtectedRouteProps {
  children: ReactNode;
  /** Roles allowed to access this route. */
  allowedRoles: StaffRole[];
}

export default function ProtectedRoute({ children, allowedRoles }: ProtectedRouteProps) {
  const { isAuthenticated, role } = useAuth();
  const location = useLocation();

  if (!isAuthenticated) {
    return <Navigate to="/login" state={{ from: location }} replace />;
  }

  if (allowedRoles.length > 0 && role && !allowedRoles.includes(role)) {
    return <Navigate to="/access-denied" replace />;
  }

  return <>{children}</>;
}
```

### 5.3 Create: `SmartParking/src/components/PublicOnlyRoute.tsx`

```tsx
import { Navigate } from 'react-router-dom';
import { type ReactNode } from 'react';
import { useAuth, type StaffRole } from '../hooks/useAuth';

function getDashboardPath(role: StaffRole): string {
  switch (role) {
    case 'admin':
    case 'manager':
      return '/admin/dashboard';
    case 'staff':
    case 'attendant':
      return '/staff/dashboard';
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
```

---

## 6. React Frontend — Modify: `SmartParking/src/App.tsx`

```tsx
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom'
import ProtectedRoute from './components/ProtectedRoute';
import PublicOnlyRoute from './components/PublicOnlyRoute';

// Auth
import LoginPage from './pages/auth/LoginPage'
import RegisterPage from './pages/auth/RegisterPage'
import ForgotPasswordPage from './pages/auth/ForgotPasswordPage'
import ResetPasswordPage from './pages/auth/ResetPasswordPage'

// Admin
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

// Customer
import CustomerBookPage from './pages/customer/BookPage'
import CustomerBookingQrPage from './pages/customer/BookingQrPage'
import CustomerTrackPage from './pages/customer/TrackPage'
import CustomerFeedbackPage from './pages/customer/FeedbackPage'

// Staff
import StaffDashboardPage from './pages/staff/DashboardPage'
import StaffQrScannerPage from './pages/staff/QrScannerPage'

// Public
import HomePage from './pages/public/HomePage'
import PrivacyPolicyPage from './pages/public/PrivacyPolicyPage'
import TermsOfServicePage from './pages/public/TermsOfServicePage'
import AccessDeniedPage from './pages/public/AccessDeniedPage'

function App() {
  return (
    <BrowserRouter>
      <Routes>
        {/* ── Public (no auth) ──────────────────────────────── */}
        <Route path="/" element={<HomePage />} />
        <Route path="/privacy-policy" element={<PrivacyPolicyPage />} />
        <Route path="/terms-of-service" element={<TermsOfServicePage />} />
        <Route path="/terms" element={<TermsOfServicePage />} />
        <Route path="/access-denied" element={<AccessDeniedPage />} />

        {/* ── Auth (redirect if already logged in) ──────────── */}
        <Route path="/login" element={
          <PublicOnlyRoute><LoginPage /></PublicOnlyRoute>
        } />
        <Route path="/register" element={
          <PublicOnlyRoute><RegisterPage /></PublicOnlyRoute>
        } />
        <Route path="/forgot-password" element={
          <PublicOnlyRoute><ForgotPasswordPage /></PublicOnlyRoute>
        } />
        <Route path="/reset-password" element={
          <PublicOnlyRoute><ResetPasswordPage /></PublicOnlyRoute>
        } />

        {/* ── Customer (public — customers have no staff token)  */}
        <Route path="/customer/book" element={<CustomerBookPage />} />
        <Route path="/customer/booking-qr" element={<CustomerBookingQrPage />} />
        <Route path="/customer/track" element={<CustomerTrackPage />} />
        <Route path="/customer/feedback" element={<CustomerFeedbackPage />} />

        {/* ── Admin dashboard — admin, manager ──────────────── */}
        <Route path="/admin/dashboard" element={
          <ProtectedRoute allowedRoles={['admin', 'manager']}>
            <AdminDashboardPage />
          </ProtectedRoute>
        } />

        {/* ── Bookings — ALL staff roles ────────────────────── */}
        {/*   Page must hide manual checkin for attendant (★ backend) */}
        {/*   Page must hide approve/edit/cancel for staff/attendant */}
        <Route path="/admin/bookings" element={
          <ProtectedRoute allowedRoles={['admin', 'manager', 'staff', 'attendant']}>
            <AdminBookingPage />
          </ProtectedRoute>
        } />

        {/* ── Parking management — admin, manager ───────────── */}
        <Route path="/admin/parking-management" element={
          <ProtectedRoute allowedRoles={['admin', 'manager']}>
            <AdminParkingManagementPage />
          </ProtectedRoute>
        } />

        {/* ── Staff management — admin, manager ─────────────── */}
        {/*   Manager: cannot change role to admin or lock admin */}
        <Route path="/admin/staff-management" element={
          <ProtectedRoute allowedRoles={['admin', 'manager']}>
            <AdminStaffManagementPage />
          </ProtectedRoute>
        } />

        {/* ── Customer feedback — admin, manager, staff ─────── */}
        <Route path="/admin/customer-feedback" element={
          <ProtectedRoute allowedRoles={['admin', 'manager', 'staff']}>
            <AdminCustomerFeedbackPage />
          </ProtectedRoute>
        } />

        {/* ── Refund exceptions — admin, manager ────────────── */}
        <Route path="/admin/refund-exceptions" element={
          <ProtectedRoute allowedRoles={['admin', 'manager']}>
            <AdminRefundExceptionsPage />
          </ProtectedRoute>
        } />

        {/* ── Reports — admin, manager ──────────────────────── */}
        <Route path="/admin/reports" element={
          <ProtectedRoute allowedRoles={['admin', 'manager']}>
            <AdminReportPage />
          </ProtectedRoute>
        } />

        {/* ── Vehicle tracking — admin, manager ─────────────── */}
        <Route path="/admin/vehicle-tracking" element={
          <ProtectedRoute allowedRoles={['admin', 'manager']}>
            <AdminVehicleTrackingPage />
          </ProtectedRoute>
        } />

        {/* ── System config — admin, manager ────────────────── */}
        {/*   Manager: hide security setting section (feature #20) */}
        <Route path="/admin/system-config" element={
          <ProtectedRoute allowedRoles={['admin', 'manager']}>
            <AdminSystemConfigPage />
          </ProtectedRoute>
        } />

        {/* ── Profile & password — any authenticated ────────── */}
        <Route path="/admin/profile" element={
          <ProtectedRoute allowedRoles={['admin', 'manager', 'staff', 'attendant']}>
            <AdminProfilePage />
          </ProtectedRoute>
        } />
        <Route path="/admin/account-password-reset" element={
          <ProtectedRoute allowedRoles={['admin', 'manager', 'staff', 'attendant']}>
            <AdminAccountPasswordResetPage />
          </ProtectedRoute>
        } />

        {/* ── Staff — all staff roles ───────────────────────── */}
        <Route path="/staff/dashboard" element={
          <ProtectedRoute allowedRoles={['admin', 'manager', 'staff', 'attendant']}>
            <StaffDashboardPage />
          </ProtectedRoute>
        } />
        <Route path="/staff/qr-scanner" element={
          <ProtectedRoute allowedRoles={['admin', 'manager', 'staff', 'attendant']}>
            <StaffQrScannerPage />
          </ProtectedRoute>
        } />

        {/* ── Fallback ──────────────────────────────────────── */}
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </BrowserRouter>
  )
}

export default App
```

---

## 7. API Endpoint Role Matrix (Backend Authority)

| Endpoint | admin | manager | staff | attendant |
|----------|:-----:|:-------:|:-----:|:---------:|
| `GET /api/v1/bookings/list` | ✅ | ✅ | ✅ | ✅ |
| `POST /api/v1/bookings/checkin` | ✅ | ✅ | ✅ | ❌ ★ |
| `POST /api/v1/bookings/checkout` | ✅ | ✅ | ✅ | ❌ ★ |
| `POST /api/v1/bookings/relocate` | ✅ | ✅ | ✅ | ❌ |
| `DELETE /api/v1/bookings/cancel` | ✅ | ✅ | ❌ | ❌ |
| `DELETE /api/v1/bookings/remove` | ✅ | ✅ | ❌ | ❌ |
| `PUT /api/v1/bookings/edit` | ✅ | ✅ | ❌ | ❌ |
| `GET /api/v1/bookings/track` | Public | Public | Public | Public |
| `GET/PUT /api/v1/admin/profile` | ✅ | ✅ | ✅ | ✅ |
| `GET/POST /api/v1/admin/config` | ✅ | ✅ | ❌ | ❌ |
| `GET /api/v1/admin/slots/list` | ✅ | ✅ | ✅ | ❌ |
| `POST /api/v1/admin/slots/state` | ✅ | ✅ | ❌ | ❌ |
| `GET /api/v1/staff/dashboard` | ✅ | ✅ | ✅ | ✅ |
| `GET/POST/PUT /api/v1/staff` | ✅ | ❌ | ❌ | ❌ |
| `POST /api/v1/staff/lock` | ✅ | ❌ | ❌ | ❌ |
| `POST /api/v1/staff/role` | ✅ | ❌ | ❌ | ❌ |
| `POST /api/v1/scan/checkin` | ✅ | ✅ | ✅ | ✅ |
| `POST /api/v1/scan/checkout` | ✅ | ✅ | ✅ | ✅ |
| `/api/v1/reports/*` | ✅ | ✅ | ❌ | ❌ |
| `/api/v1/pricing/*` | ✅ | ✅ | ❌ | ❌ |
| `/api/v1/feedback/*` (list) | ✅ | ✅ | ✅ | ❌ |
| `/api/v1/feedback/*` (update) | ✅ | ✅ | ✅ | ❌ |
| `/api/v1/refund/*` | ✅ | ✅ | ❌ | ❌ |
| `/api/v1/damage-incidents/*` (create) | ✅ | ✅ | ✅ | ✅ |
| `/api/v1/damage-incidents/*` (review) | ✅ | ✅ | ❌ | ❌ |
| `/api/v1/vehicle-tracking/*` | ✅ | ✅ | ❌ | ❌ |

> ★ The backend `BookingAPIController.requireManualOps()` only allows `admin, manager, staff`. Attendants cannot perform manual check-in/check-out via the API. The frontend must also hide these buttons for attendants.

---

## 7b. Backend — Unified API Auth Filter (Optional but Recommended)

Currently, each of the 14 controllers calls `AuthUtils.requireRole()` or `AuthUtils.requireAuthenticated()` inline. This means auth logic is duplicated across every controller. This section provides a single `ApiAuthFilter` that handles **authentication** (token validation) centrally. Controllers then only handle **authorization** (role checks) where needed.

### 7b.1 Create: `src/java/filter/ApiAuthFilter.java`

```java
package filter;

import dao_old.StaffDAO;
import utils.AuthUtils;
import java.io.IOException;
import javax.servlet.*;
import javax.servlet.annotation.WebFilter;
import javax.servlet.http.*;

/**
 * Centralizes API authentication for all /api/v1/* endpoints.
 *
 * What this filter does:
 *   1. Skips public endpoints (e.g. /api/v1/bookings/track)
 *   2. Validates the SP_AUTH token (from Bearer header, cookie, or query param)
 *   3. Injects auth attributes (token, role, staffId) into the request
 *
 * What this filter does NOT do:
 *   - Role-based authorization (controllers still check roles where needed)
 *   - This keeps the filter simple and avoids duplicating the complex
 *     per-endpoint role logic already in the controllers.
 *
 * After adding this filter, controllers can read request attributes instead
 * of calling AuthUtils.requireRole() for token validation.
 */
@WebFilter(urlPatterns = {"/api/v1/*"})
public class ApiAuthFilter implements Filter {

    private final StaffDAO staffDAO = new StaffDAO();

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;
        String path = request.getRequestURI();

        // ── Public endpoints (no auth required) ────────────────
        if (isPublicPath(path)) {
            chain.doFilter(req, res);
            return;
        }

        // ── Validate token ────────────────────────────────────
        String token = AuthUtils.resolveToken(request);
        if (token == null || !staffDAO.isValidToken(token)) {
            writeJsonError(response, 401, "Unauthorized");
            return;
        }

        String role = staffDAO.getRoleByToken(token);
        String staffId = staffDAO.getStaffIdByToken(token);

        // ── Inject auth context into request ──────────────────
        // Controllers read these instead of calling AuthUtils again
        request.setAttribute("auth_token", token);
        request.setAttribute("auth_role", role != null ? role.trim().toLowerCase() : "");
        request.setAttribute("auth_staff_id", staffId);

        chain.doFilter(req, res);
    }

    /**
     * Paths that do not require authentication.
     * Add more as needed (e.g. registration, password reset endpoints).
     */
    private boolean isPublicPath(String path) {
        return path.endsWith("/api/v1/bookings/track");
        // Add more public paths here as needed:
        // || path.contains("/api/v1/public/");
    }

    private void writeJsonError(HttpServletResponse response, int status, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"error\":\"" + message + "\"}");
    }

    @Override public void init(FilterConfig fConfig) {}
    @Override public void destroy() {}
}
```

### 7b.2 Controller Simplification Examples

**Before** (current code — each controller validates the token itself):

```java
// BookingAPIController.java — CURRENT
private String requireOps(HttpServletRequest request, HttpServletResponse response) throws IOException {
    return AuthUtils.requireRole(request, response, staffDao, "admin", "manager", "staff", "attendant");
}

@Override
protected void doGet(HttpServletRequest request, HttpServletResponse response) {
    String token = requireOps(request, response);
    if (token == null) return;
    // ... handler logic, using token ...
}
```

**After** (with ApiAuthFilter — token already validated):

```java
// BookingAPIController.java — AFTER
private String getToken(HttpServletRequest request) {
    return (String) request.getAttribute("auth_token");
}

private String getRole(HttpServletRequest request) {
    return (String) request.getAttribute("auth_role");
}

private boolean isAllowed(String role, String... allowedRoles) {
    if (role == null) return false;
    for (String allowed : allowedRoles) {
        if (allowed.equalsIgnoreCase(role)) return true;
    }
    return false;
}

@Override
protected void doGet(HttpServletRequest request, HttpServletResponse response) {
    // Token already validated by ApiAuthFilter — just check role
    String role = getRole(request);
    if (!isAllowed(role, "admin", "manager", "staff", "attendant")) {
        response.setStatus(403);
        response.getWriter().write("{\"error\":\"Forbidden\"}");
        return;
    }
    // ... handler logic ...
}
```

**Key differences after adding ApiAuthFilter:**

| Aspect | Before | After |
|--------|--------|-------|
| Token validation | Each controller calls `AuthUtils.requireRole()` | `ApiAuthFilter` does it once |
| StaffDAO dependency | Every controller has `private final StaffDAO` | Controllers that only need role/ID can remove it |
| Auth errors | Controller-specific (some return 401, some 403) | Consistent 401 from filter |
| Role checks | Mixed with token validation in `requireRole()` | Clean separation: filter = auth, controller = role |
| `staffDao.getStaffIdByToken(token)` | Repeated in 14 controllers | Read `request.getAttribute("auth_staff_id")` |

### 7b.3 Migration Strategy

Migrate one controller at a time to avoid breaking everything:

1. **Add `ApiAuthFilter.java`** — it runs alongside existing inline auth. No controllers break because the filter just adds request attributes; controllers can still call `AuthUtils.requireRole()` as before.
2. **Pick one controller** (e.g., `ProfileController`) and simplify it.
3. **Test** — verify the controller still works.
4. **Repeat** for remaining controllers one by one.
5. **Cleanup** — once all controllers are migrated, remove unused `private final StaffDAO` fields from controllers that no longer need them.

---

## 8. How Customer Restrictions Work

Customers have **no `SP_AUTH` token** (not in `Staff` table). The `StaffRole` enum only has: `admin`, `manager`, `staff`, `attendant`.

| Scenario | Result |
|----------|--------|
| Customer visits `/customer/book` | ✅ Renders (public route) |
| Customer visits `/admin/dashboard` | ❌ No token → redirect to `/login` |
| Customer visits `/staff/dashboard` | ❌ No token → redirect to `/login` |
| Customer calls `/api/v1/bookings/track` | ✅ Works (public endpoint) |
| Customer calls any protected API | ❌ 401 Unauthorized |

---

## 9. Page-Level Feature Hiding (IMPORTANT)

The route guard only controls PAGE access. Within each page, use `canAccess()` from `useAuth` to hide restricted features:

```tsx
// Example: inside AdminBookingPage.tsx
import { useAuth, canAccess } from '../../hooks/useAuth';

function AdminBookingPage() {
  const { role } = useAuth();

  return (
    <div>
      {/* Booking list — visible to all roles */}
      <BookingList />

      {/* Manual check-in/out — NOT for attendant (★ backend) */}
      {canAccess(role, 'manual_checkin') && <ManualCheckInOut />}

      {/* Approve/Edit/Cancel — only admin/manager */}
      {canAccess(role, 'approve_booking') && <ApproveBookingButton />}
      {canAccess(role, 'edit_booking') && <EditBookingButton />}
      {canAccess(role, 'cancel_booking') && <CancelBookingButton />}
    </div>
  );
}
```

Similarly for `AdminSystemConfigPage`:
```tsx
import { useAuth, canAccess } from '../../hooks/useAuth';

function AdminSystemConfigPage() {
  const { role } = useAuth();

  return (
    <div>
      <GeneralConfigSection />
      <PricingRulesSection />
      {/* Security settings — admin only (feature #20) */}
      {canAccess(role, 'security_setting') && <SecuritySettingsSection />}
    </div>
  );
}
```

And `AdminStaffManagementPage`:
```tsx
import { useAuth } from '../../hooks/useAuth';

function AdminStaffManagementPage() {
  const { role } = useAuth();

  return (
    <div>
      <StaffList />
      {/* Manager can view but not lock admin or change role to admin */}
      {role === 'admin' && <LockAccountButton />}
      {role === 'admin' && <ChangeRoleToAdminDropdown />}
    </div>
  );
}
```

---

## 10. Step-by-Step Execution Order

| Step | Action | Risk |
|------|--------|------|
| 1 | Create `SmartParking/src/hooks/useAuth.ts` | Low — new file |
| 2 | Create `SmartParking/src/components/ProtectedRoute.tsx` | Low — new file |
| 3 | Create `SmartParking/src/components/PublicOnlyRoute.tsx` | Low — new file |
| 4 | Modify `SmartParking/src/App.tsx` — wrap routes per Section 6 | Medium — test every route after |
| 5 | Update login page to call `setAuthRole(role)` on success | **Critical** — route guards won't work without it |
| 6 | Update logout to call `clearAuth()` | Medium |
| 7 | Add `canAccess()` conditional rendering in each page component | Medium — one page at a time |
| 8 | Delete `src/java/filter/RoleGuardFilter.java` | Low — doesn't intercept React routes |
| 9 | (Optional) Create `src/java/filter/ApiAuthFilter.java` — see Section 7b | Medium — test all API endpoints |
| 10 | (Optional) Simplify controllers one by one — see Section 7b.3 | High — do incrementally, test each |

---

## 11. Verification Checklist

- [ ] **Customer → `/admin/dashboard`** → redirected to `/login`
- [ ] **Customer → `/staff/dashboard`** → redirected to `/login`
- [ ] **Customer → `/customer/book`** → page renders (public)
- [ ] **Attendant → `/admin/dashboard`** → redirected to `/access-denied`
- [ ] **Attendant → `/admin/bookings`** → page renders, but manual checkin + approve/edit/cancel hidden
- [ ] **Attendant → `/admin/customer-feedback`** → redirected to `/access-denied`
- [ ] **Attendant → `/staff/dashboard`** → page renders
- [ ] **Attendant → `/staff/qr-scanner`** → page renders
- [ ] **Staff → `/admin/dashboard`** → redirected to `/access-denied`
- [ ] **Staff → `/admin/bookings`** → page renders, manual checkin visible, approve/edit/cancel hidden
- [ ] **Staff → `/admin/customer-feedback`** → page renders
- [ ] **Staff → `/admin/system-config`** → redirected to `/access-denied`
- [ ] **Staff → `/admin/reports`** → redirected to `/access-denied`
- [ ] **Manager → `/admin/staff-management`** → page renders, lock-admin & role-to-admin disabled
- [ ] **Manager → `/admin/system-config`** → page renders, security settings hidden
- [ ] **Manager → `/admin/dashboard`** → page renders
- [ ] **Admin → any page** → all features visible
- [ ] **Logged-in staff → `/login`** → redirected to their dashboard
- [ ] **Logout** → clears localStorage + cookie
- [ ] **API: no token** → 401 JSON
- [ ] **API: attendant calls POST /api/v1/bookings/checkin** → 403 Forbidden (backend enforcement)
