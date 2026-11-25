# 🅿 SmartParking — Admin-Side Ultimate Guide

> **Scope**: Every tab, page, and panel accessible to `ADMIN`, `MANAGER`, and `STAFF` roles in the admin portal.  
> **Role Hierarchy**: `ADMIN` ≥ `MANAGER` > `STAFF`. Items restricted to Admin/Manager are flagged with ⚙ (Admin only) or 🔒 (Manager+Admin).

---

## Table of Contents

1. [Authentication & Session](#1-authentication--session)
2. [Dashboard (System Overview)](#2-dashboard-system-overview)
3. [Bookings](#3-bookings)
4. [Vehicle Tracking](#4-vehicle-tracking)
5. [Customer Management](#5-customer-management)
6. [Registered Vehicles](#6-registered-vehicles)
7. [Customer Feedback](#7-customer-feedback)
8. [Customer Issues](#8-customer-issues)
9. [Blacklist & Violation Reports](#9-blacklist--violation-reports)
10. [Monthly Passes](#10-monthly-passes)
11. [Refund Exceptions](#11-refund-exceptions)
12. [Revenue Adjustments](#12-revenue-adjustments)
13. [Shift Assignment](#13-shift-assignment)
14. [Facility Management](#14-facility-management)
    - [14a. Buildings](#14a-buildings-tab)
    - [14b. Floors & Zones](#14b-floors--zones-tab)
    - [14c. Parking Slots](#14c-parking-slots-tab)
    - [14d. Vehicle Types & Pricing](#14d-vehicle-types--pricing-tab)
15. [Staff Management](#15-staff-management)
16. [Audit Log](#16-audit-log)
17. [Revenue Reports](#17-revenue-reports)
18. [System Configuration](#18-system-configuration)
19. [Profile & Account Settings](#19-profile--account-settings)
20. [Shared Components & Utilities](#20-shared-components--utilities)

---

## 1. Authentication & Session

### Login Flow
- Routes: `/login` (credential login) and `/api/v1/auth/google` (Google OAuth ID token verification).
- Submits credentials to `POST /api/v1/auth/login` or `POST /api/v1/auth/google` → returns JWT access token + refresh token.
- Both credential and Google logins record an immutable `LOGIN` event in `Audit_log` with staff ID, target type `Staff`, and role details.
- Token stored in `sessionStorage` / `localStorage` under keys `access_token`, `accessToken`, `role`, `sp_session`.
- All admin API calls inject `Authorization: Bearer <token>` automatically via `requestJson`.

### Token Refresh
- On any `401 Unauthorized` API response, `requestJson` automatically calls `POST /api/v1/auth/refresh` once to silently renew the token.
- Uses singleton promise locking to avoid race conditions during concurrent parallel requests.
- If refresh fails, `clearAuth()` purges all keys and redirects to `/login`.

### Session Verification
- `AdminLayout` calls a session validation check at mount.
- The sidebar `NotificationBell` and `StaffShiftChip` poll on 60-second intervals for live updates.

### Password Reset Flow
- Route: `/admin/reset-password`
- Multi-step wizard: Send OTP → Verify OTP → New Password → Success.
- Components in `account-reset/`: `SendOtpStep`, `VerifyOtpStep`, `NewPasswordStep`, `ResetSuccessStep`, `SecurityInfoPanel`.

### Logout
- Submits `POST /api/v1/auth/logout`, records `LOGOUT` audit log, calls `clearAuth()`, and redirects to `/login`.

---

## 2. Dashboard (System Overview)

**Route**: `/admin/dashboard`  
**Access**: All roles  
**Source**: [`DashboardPage.tsx`](file:///f:/.JohanKM/Documents/JavaProjects/Parking_Slot/SmartParking/src/pages/admin/DashboardPage.tsx)  
**API**: `GET /api/v1/staff/dashboard?{analyticsQuery}`

### What It Shows

#### System-Wide Totals (always current, unfiltered)
Displayed as clickable cards that deep-link to the relevant admin section:
| Card | Links To |
|---|---|
| Buildings count | `/admin/facility?tab=buildings` |
| Floors count | `/admin/facility?tab=floors` |
| Zones count | `/admin/facility?tab=floors` |
| Pass types count | `/admin/monthly-passes?tab=plans` |
| Vehicle types count | `/admin/facility?tab=vehicle-types` |

#### Period-Filtered Metrics (controlled by AnalyticsFilterBar)
- **Total Revenue** → broken down by Parking vs Subscription sources (respecting 10k VND baseline).
- **New Vehicles Registered** → with per-vehicle-type breakdown.
- **Parking Sessions** → total, currently active, completed.
- **Total Slot Status** → Donut chart (Available / Occupied / Reserved / Maintenance / Inactive) with real-time occupancy %.
- **Operational Overview** → New Customers, Customer Feedback count, Reported Issues, Blacklisted Users, Unpaid Debts, Refund Requests — each clickable to navigate to the relevant page.
- **Active Vehicles List** → Live scroll list of vehicles currently checked in (license plate, slot code, check-in time) linking to `/admin/vehicle-tracking`.

---

## 3. Bookings

**Route**: `/admin/bookings`  
**Access**: All roles  
**Source**: [`BookingPage.tsx`](file:///f:/.JohanKM/Documents/JavaProjects/Parking_Slot/SmartParking/src/pages/admin/BookingPage.tsx) + `bookings/` directory  
**Hook**: `useBookingAdmin`

### Booking Status Lifecycle
```
PENDING → CONFIRMED → OCCUPIED → COMPLETED
    ↘ CANCELLED (by customer or staff)
```

### Search, Sort & Filter
- **Interactive Sorting**: Column-header sort (`ThSort`) on all columns (Booking ID, Customer, License Plate, Slot Code, Window, Status, Amount) with sort-direction indicator. Resetting filters resets sorting to `bookingId desc`.
- **Search Bar** (`BookingSearchBar`): Search by Booking ID, Customer Name, License Plate, Slot Code.
- **Filter Bar** (`BookingFilterBar`): Booking date range, Status dropdown, Building dropdown, Payment Method dropdown.
- **Early Arrival Tolerance**: Configurable check-in window allowing early arrivals according to `EARLY_CHECK_IN_MINUTES` config.

---

## 4. Vehicle Tracking

**Route**: `/admin/vehicle-tracking`  
**Access**: All roles  
**Source**: [`VehicleTrackingPage.tsx`](file:///f:/.JohanKM/Documents/JavaProjects/Parking_Slot/SmartParking/src/pages/admin/VehicleTrackingPage.tsx)  
**API**: `GET /api/v1/vehicles/active` — auto-polled every 5 seconds

### Features
- Real-time ledger of vehicles currently inside or recently exited.
- Live OCR plate verification and entry/exit face image evidence inspection.
- In-place relocation action to move active vehicles to alternative available slots.

---

## 5. Customer Management

**Route**: `/admin/customers`  
**Access**: 🔒 Manager/Admin  
**Source**: [`CustomerManagementPage.tsx`](file:///f:/.JohanKM/Documents/JavaProjects/Parking_Slot/SmartParking/src/pages/admin/CustomerManagementPage.tsx)

### Features
- **Server-Side & Client Sorting**: Multi-column sorting (`ThSort`) on Customer Name, Email, Phone, Status, Created Date.
- **Plate Approvals Subtab**: Review and approve/reject license plate ownership dispute claims with full vehicle registration evidence inspection.
- **Customer Detail Modal**: View registered vehicles, active passes, and isolated parking history.
- **Security Lockouts**: Displays failed login lockout status (`Auth Locked`) alongside account status (`Active`/`Suspended`/`Blacklisted`).

---

## 6. Registered Vehicles

**Route**: `/admin/vehicles`  
**Access**: All roles  
**Source**: [`RegisteredVehiclesPage.tsx`](file:///f:/.JohanKM/Documents/JavaProjects/Parking_Slot/SmartParking/src/pages/admin/RegisteredVehiclesPage.tsx)

### Features
- Full vehicle ledger with license plate, vehicle type, current owner, and verification status (`Verified`, `Pending Review`, `Rejected`).
- History isolation: When ownership of a plate is transferred to a new customer, historical parking sessions remain archived under the previous owner's account.

---

## 7. Customer Feedback

**Route**: `/admin/feedback`  
**Access**: All roles  
**Source**: [`CustomerFeedbackPage.tsx`](file:///f:/.JohanKM/Documents/JavaProjects/Parking_Slot/SmartParking/src/pages/admin/CustomerFeedbackPage.tsx)

### Features
- Client sorting on Feedback ID, Rating, Subject, Customer, Status, Created At.
- Full attachment lightbox viewer for customer-uploaded image/video evidence.
- Status workflow (`NEW` → `IN_PROGRESS` → `RESOLVED` / `REJECTED`) with staff response notes.

---

## 8. Customer Issues

**Route**: `/admin/issues`  
**Access**: All roles  
**Source**: [`CustomerIssuesPage.tsx`](file:///f:/.JohanKM/Documents/JavaProjects/Parking_Slot/SmartParking/src/pages/staff/CustomerIssuesPage.tsx)

### Features
- Operational incident desk (parking obstacles, sensor faults, damaged barriers, overstay assistance).
- Sorting by Priority (Critical > High > Medium > Low), Date, Slot Code.
- Auto-relocation suggestions for blocked slots.

---

## 9. Blacklist & Violation Reports

**Route**: `/admin/blacklist`  
**Access**: All roles (Review actions restricted to 🔒 Manager/Admin)  
**Source**: [`BlacklistPage.tsx`](file:///f:/.JohanKM/Documents/JavaProjects/Parking_Slot/SmartParking/src/pages/staff/BlacklistPage.tsx)

### Features
- **Compact Table Styling**: Fits 100% container width with zero horizontal scrollbars on desktop displays.
- **Full Column Sorting**: Sort by Customer, Type, License Plate, Email, Details/Reason, Status/Date, Staff.
- **Guest Debt Email Payment Instructions**:
  - Staff can click **"Send Payment Info"** to trigger `POST /api/v1/blacklist/send-debt-email`, delivering exact debt breakdown, booking ID, bank transfer details, and VNPay online payment instructions to guest debtors.
- **Review Workflow**: `POST /api/v1/blacklist/reports/{id}/review` (`APPROVED` / `REJECTED`). Approvals enforce gate access blocks.

---

## 10. Monthly Passes

**Route**: `/admin/monthly-passes`  
**Access**: All roles (Plan creation/pricing restricted to 🔒 Manager/Admin)  
**Source**: [`MonthlyPassManagementPage.tsx`](file:///f:/.JohanKM/Documents/JavaProjects/Parking_Slot/SmartParking/src/pages/admin/MonthlyPassManagementPage.tsx)

### Features
- Pass plans catalog, issued pass directory, validity period filters, suspend, reactivate, or cancel passes.
- Multi-column sorting on pass codes, customer names, validity periods, and statuses.

---

## 11. Refund Exceptions

**Route**: `/admin/refund-exceptions`  
**Access**: 🔒 Manager/Admin  
**Source**: [`RefundExceptionsPage.tsx`](file:///f:/.JohanKM/Documents/JavaProjects/Parking_Slot/SmartParking/src/pages/admin/RefundExceptionsPage.tsx)

### Features
- Disputed refund requests for VNPay online payments and premature pass cancellations.
- Multi-column sorting (`useTableSort`), search filter, status filter, and server-side pagination.
- VNPay automated reversal integration upon approval.

---

## 12. Revenue Adjustments

**Route**: `/admin/revenue-adjustments`  
**Access**: 🔒 Manager/Admin  
**Source**: [`RevenueAdjustmentLogPage.tsx`](file:///f:/.JohanKM/Documents/JavaProjects/Parking_Slot/SmartParking/src/pages/admin/RevenueAdjustmentLogPage.tsx)

### Features
- Immutable ledger of all accounting adjustments, refunds, and fee waivers.
- Read-only audit log feeding into the financial reports engine.

---

## 13. Shift Assignment

**Route**: `/admin/shifts`  
**Access**: 🔒 Manager/Admin  
**Source**: [`ShiftAssignmentPage.tsx`](file:///f:/.JohanKM/Documents/JavaProjects/Parking_Slot/SmartParking/src/pages/admin/ShiftAssignmentPage.tsx)

### Features
- Weekly scheduling matrix by Shift Template (Coverage View) or by Staff Member.
- "Fill From Last Week" automated assignment copy.
- Real-time "On Duty" chip tracking active attendant shifts.

---

## 14. Facility Management

**Route**: `/admin/facility?tab={buildings|floors|slots|vehicle-types}`  
**Access**: 🔒 Manager/Admin  
**Source**: [`AdminFacilityManagementPage.tsx`](file:///f:/.JohanKM/Documents/JavaProjects/Parking_Slot/SmartParking/src/pages/admin/AdminFacilityManagementPage.tsx)

### Safe Hierarchy Reactivation Rules
- **Non-Destructive Reactivation**: Reactivating a Building, Floor, or Zone reactivates child entities without reviving `REMOVED` items and strictly preserves existing operational states:
  - Slots in `MAINTENANCE` remain offline in `Maintenance`.
  - Slots in `OCCUPIED` or `RESERVED` preserve their live session and reservation state.
  - Slots previously inactive are set to `Available`.
- **Cascading Deactivation**: Deactivating a parent deactivates children gracefully, allowing ongoing customer sessions to finish normally while blocking new bookings.

### 14a. Buildings Tab
- Multi-column sorting (`ThSort`) on Building Code, Name, Address, Capacity, Status, Created At.

### 14b. Floors & Zones Tab
- Side-by-side management of Floors and Zones with independent sorting and filters.
- **Zone Slot Availability Popover**: Chevron button expands a live status breakdown (🟢 Available, 🟠 Reserved, 🔴 Occupied, 🟣 Maintenance, ⚫ Inactive).
- **Vehicle Type Cascade**: Assigning a vehicle type to a zone automatically updates all child slots.

### 14c. Parking Slots Tab
- **Zone Accordion Vehicle Type Badges**: Displays designated vehicle type (e.g. `Motorbike Compact`, `Standard Sedan`, `SUV / Truck`) or `Hybrid / Mixed`.
- **Stable Zone Hierarchy & In-Zone Sorting**: Zone accordion containers remain in geographical order (`Zone A1`, `Zone A2`...) while table header sorts sort slots within that specific zone.
- **Lingering Deactivation Lifecycle**:
  - Deactivating an **Occupied** or **Reserved** slot displays a confirmation warning.
  - The slot card renders a softer pastel hue (`opacity: 0.85`, dashed border) and `(Inactive)` label.
  - Ongoing sessions continue until checkout. The deactivation icon is replaced with the **Reactivation button** (`<i className="bi bi-play-circle" />`).
  - Slots are protected from permanent deletion until the session finishes.
- **Session Inspection**: Live modal showing customer details, active ticket, upcoming reservations, and monthly pass indicator.
- **Harmonized Action Icons**: Deep ruby for live inspection, warm amber for upcoming booking radar.

### 14d. Vehicle Types & Pricing Tab
- Enforces system-wide **10,000 VND minimum baseline** for tariff rules to ensure full compliance with VNPay gateway transaction minimums.
- Immutable revisions in `Pricing_rules`: Historical tickets reference the rate snapshot at booking creation.

---

## 15. Staff Management

**Route**: `/admin/staff`  
**Access**: 🔒 Manager/Admin  
**Source**: [`StaffManagementPage.tsx`](file:///f:/.JohanKM/Documents/JavaProjects/Parking_Slot/SmartParking/src/pages/admin/StaffManagementPage.tsx)

### Features
- **KPI Metrics**: Total Staff, Active Staff, Locked Accounts, and **Logins Today** (synchronized with `Audit_log` across all authentication channels).
- Directory sorting (`ThSort`) on Name, Role, Phone, Email, Status, Created At.
- Account lifecycle: Add Staff, Edit Profile, Lock/Unlock Access, and Deactivate Account with audit trail.

---

## 16. Audit Log

**Route**: `/admin/audit-log`  
**Access**: 🔒 Manager/Admin  
**Source**: [`AuditLogPage.tsx`](file:///f:/.JohanKM/Documents/JavaProjects/Parking_Slot/SmartParking/src/pages/admin/AuditLogPage.tsx)  
**API**: `GET /api/v1/admin/audit-logs?page={page}&pageSize={pageSize}&actorQuery={q}&action={act}&targetQuery={t}&detailQuery={d}&startDate={s}&endDate={e}&sortKey={k}&sortDir={dir}`

### Features
- **Server-Side Pagination & Debouncing**: Powered by `AuditlogJpaController.findDirectoryPage` and `countDirectory`. Handles massive audit datasets with fast response times and zero client memory overload.
- **2-Row Filter Suite**:
  - **Row 1**: Staff Actor search, Action dropdown (65+ system action types), Target Entity search, Details search (equal 25% width).
  - **Row 2**: `LOGGED AT` date range (50% width) + right-aligned **Reset Filters** and **Refresh** buttons.
- **Server-Side Multi-Column Sorting**: Timestamp, Staff Actor, Action, Target Entity, Details with `ThSort` direction indicators.
- **Pagination Controls**: `AdminPagination` with page sizes `10`, `25`, `50`, `100` and total events summary counter.

---

## 17. Revenue Reports

**Route**: `/admin/reports`  
**Access**: 🔒 Manager/Admin  
**Source**: [`ReportPage.tsx`](file:///f:/.JohanKM/Documents/JavaProjects/Parking_Slot/SmartParking/src/pages/admin/ReportPage.tsx)

### Features
- Revenue breakdowns by source (Walk-In, Booking, Monthly Pass, Overstay Penalty).
- Trend curves (Day / Week / Month) and settled transaction ledger.

---

## 18. System Configuration

**Route**: `/admin/config`  
**Access**: ⚙ Admin only  
**Source**: [`SystemConfigPage.tsx`](file:///f:/.JohanKM/Documents/JavaProjects/Parking_Slot/SmartParking/src/pages/admin/SystemConfigPage.tsx)

### Key Parameters
- `EARLY_CHECK_IN_MINUTES`: Configurable early arrival tolerance before booking start.
- `MIN_PARKING_FEE`: 10,000 VND baseline fee.
- `OVERSTAY_PAYMENT_DEADLINE_DAYS`: Grace period before overstay debts trigger security blacklisting.
- `MAINTENANCE_MODE`: Emergency global booking gate lock.
- `FACE_CAPTURE_ENABLED` & `FACE_IMAGE_RETENTION_DAYS`: Gate camera audit settings.

---

## 19. Profile & Account Settings

**Route**: `/admin/profile`  
**Access**: All roles  
**Source**: [`ProfilePage.tsx`](file:///f:/.JohanKM/Documents/JavaProjects/Parking_Slot/SmartParking/src/pages/admin/ProfilePage.tsx)

---

## 20. Shared Components & Utilities

### `useTableSort` & `ThSort`
- Standardized sortable table headers with direction arrows and pure hook isolation.

### `AdminPagination`
- Standardized pagination controls with customizable page sizes and summary labels.

---

*Last updated: 2026-08-26. Reflects current codebase state including server-side audit logs pagination and safe hierarchy reactivation.*
