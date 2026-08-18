# API-to-Page Mapping

> Generated: 2026-07-20  
> Maps every API endpoint from the `src/java/controller` package to the HTML/JS pages that consume it.

---

## 1. BookingAPIController

**Base URL:** `/api/v1/bookings/*`

| Method | Endpoint | Consuming Pages |
|--------|----------|----------------|
| `GET` | `/list` | `admin/dashboard.html`, `admin/booking.html`, `web/swagger.html`, `js/refund-exception-actions.js` |
| `GET` | `/track` | `customer/track.html` |
| `POST` | `/checkin` | `admin/dashboard.html`, `admin/booking.html`, `web/swagger.html` |
| `POST` | `/checkout` | `admin/dashboard.html`, `admin/booking.html`, `web/swagger.html` |
| `POST` | `/relocate` | `admin/vehicle_tracking.html` |
| `POST` | `/approve` | `admin/booking.html` |
| `POST` | `/approve-vehicle-change` | *(no frontend consumer — not yet wired)* |
| `POST` | `/approve-vehicle-type-change` | *(no frontend consumer — not yet wired)* |
| `DELETE` | `/cancel` | `admin/dashboard.html`, `admin/booking.html`, `web/swagger.html` |
| `DELETE` | `/remove` | *(no frontend consumer — not yet wired)* |
| `PUT` | `/edit` | `admin/dashboard.html`, `admin/booking.html`, `web/swagger.html`, `js/refund-exception-actions.js` |

---

## 2. BookingExpirationScheduler

**Type:** Background daemon (no HTTP API).  
**Consumed by:** *(internal scheduler — expires no-show bookings every 60 seconds)*

---

## 3. DamageIncidentController

**Base URL:** `/api/v1/damage-incidents/*`

| Method | Endpoint | Consuming Pages |
|--------|----------|----------------|
| `GET` | `/list` (or `/`, `?status=`) | *(no frontend consumer — not yet wired)* |
| `GET` | `/{id}` | *(no frontend consumer — not yet wired)* |
| `POST` | `/create` (or `/`) | *(no frontend consumer — not yet wired)* |
| `PUT` | `/{id}/approve\|reject\|charge` | *(no frontend consumer — not yet wired)* |

---

## 4. DashboardController

**Base URL:** `/dashboard`

| Method | Endpoint | Consuming Pages |
|--------|----------|----------------|
| `GET` | `/dashboard` | *(server-side forward to `admin/dashboard.html`; linked from HomeRedirectController & nav menus)* |

---

## 5. FeedbackAPIController

**Base URL:** `/api/feedback`

| Method | Endpoint | Consuming Pages |
|--------|----------|----------------|
| `POST` | `/api/feedback` | `customer/feedback.html` |
| `GET` | `/api/feedback?status=&type=&phone=&plate=&dateFrom=&dateTo=` | `admin/customer-feedback.html` |
| `PUT` | `/api/feedback` | `admin/customer-feedback.html` |

---

## 6. ForgotPasswordController

**Base URL:** `/api/v1/auth/forgot-password`

| Method | Endpoint | Consuming Pages |
|--------|----------|----------------|
| `POST` | `/api/v1/auth/forgot-password` | `forgot-password.html` |

---

## 7. GoogleLoginAPIController

**Base URL:** `/api/v1/auth/google`

| Method | Endpoint | Consuming Pages |
|--------|----------|----------------|
| `GET` | `/api/v1/auth/google` | `login.html` (checks if Google sign-in is enabled) |
| `POST` | `/api/v1/auth/google` | `login.html` (verifies Google credential token) |

---

## 8. HomeRedirectController

**Base URL:** `/home.html`, `/home`

| Method | Endpoint | Consuming Pages |
|--------|----------|----------------|
| `GET` | `/home` (or `/home.html`) | *(server-side redirect → `/dashboard`)* |

---

## 9. LoginAPIController

**Base URL:** `/api/v1/auth/login`

| Method | Endpoint | Consuming Pages |
|--------|----------|----------------|
| `POST` | `/api/v1/auth/login` | `login.html` |

---

## 10. LogoutAPIController

**Base URL:** `/api/v1/auth/logout`

| Method | Endpoint | Consuming Pages |
|--------|----------|----------------|
| `POST` / `GET` | `/api/v1/auth/logout` | `js/admin-account-menu.js`, `admin/dashboard.html`, `admin/parking-management.html`, `admin/profile.html`, `admin/staff-management.html`, `admin/system-config.html`, `admin/vehicle_tracking.html`, `scan/qr-scanner.html`, `staff/dashboard.html`, `staff/qr-scanner.html`, `js/refund-exception-actions.js`, `web/swagger.html` |

---

## 11. ParkingAssistantChatController

**Base URL:** `/api/v1/assistant/chat`

| Method | Endpoint | Consuming Pages |
|--------|----------|----------------|
| `POST` | `/api/v1/assistant/chat` | `js/parking-assistant-chat.js` *(embedded on multiple admin pages)* |

---

## 12. PaymentController

**Base URL:** `/api/v1/payment/*`

| Method | Endpoint | Consuming Pages |
|--------|----------|----------------|
| `POST` | `/create` | `customer/book.html` |
| `POST` | `/hold` | `customer/book.html` |
| `POST` | `/hold/release` | `customer/book.html` |
| `POST` | `/hold/renew` | `customer/book.html` |
| `POST` | `/ai-slot` | `main-home.html`, `customer/index.html`, `js/refund-exception-actions.js` |
| `POST` | `/confirm` | `customer/book.html` |
| `GET` | `/return` | *(VNPay callback — server-side redirect to success/failure)* |
| `GET` | `/slots` | `customer/book.html`, `admin/dashboard.html`, `admin/booking.html`, `web/swagger.html` |
| `GET` | `/quote` | `customer/book.html` |
| `GET` | `/ticket` | `customer/book.html` |

---

## 13. PricingRuleController

**Base URL:** `/api/v1/admin/pricing-rules`

| Method | Endpoint | Consuming Pages |
|--------|----------|----------------|
| `GET` | `/api/v1/admin/pricing-rules` | `admin/system-config.html` |
| `POST` | `/api/v1/admin/pricing-rules` | `admin/system-config.html` |

---

## 14. ProfileController

**Base URL:** `/api/v1/admin/profile`

| Method | Endpoint | Consuming Pages |
|--------|----------|----------------|
| `GET` | `/api/v1/admin/profile` | `admin/profile.html`, `admin/account-password-reset.html` |
| `POST` | `/api/v1/admin/profile` | `admin/profile.html` |
| `PUT` | `/api/v1/admin/profile` | `admin/profile.html` |

---

## 15. QRScanController

**Base URL:** `/api/v1/scan/qr`

| Method | Endpoint | Consuming Pages |
|--------|----------|----------------|
| `POST` | `/api/v1/scan/qr` | `scan/qr-scanner.html`, `staff/qr-scanner.html` |

---

## 16. RefundExceptionController

**Base URL:** `/api/v1/admin/refund-exceptions/*`

| Method | Endpoint | Consuming Pages |
|--------|----------|----------------|
| `GET` | `/api/v1/admin/refund-exceptions?status=&type=&payment=&category=&priority=&q=` | `admin/refund-exceptions.html` |
| `GET` | `/api/v1/admin/refund-exceptions/{id}` | `admin/refund-exceptions.html`, `js/refund-exception-actions.js` |
| `POST` | `/api/v1/admin/refund-exceptions` | `admin/refund-exceptions.html` |
| `PUT` | `/api/v1/admin/refund-exceptions/{id}/{action}` | `js/refund-exception-actions.js` |
| | *(actions: acknowledge, approve, start, hold, escalate, retry, resolve, fine, fail, reject, cancel, reopen)* | |

---

## 17. ReportController

**Base URL:** `/api/v1/admin/reports` (legacy alias: `/ReportController`)

| Method | Endpoint | Consuming Pages |
|--------|----------|----------------|
| `GET` | `/api/v1/admin/reports?startDate=&endDate=&buildingId=&floorId=&areaId=&vehicleTypeId=&revenueSource=` | `SmartParking/src/pages/admin/ReportPage.tsx` |
| `GET` | `/api/v1/admin/analytics/filters` | `SmartParking/src/pages/admin/DashboardPage.tsx`, `SmartParking/src/pages/admin/ReportPage.tsx` |

---

## 18. ResetPasswordController

**Base URL:** `/api/v1/auth/reset-password`

| Method | Endpoint | Consuming Pages |
|--------|----------|----------------|
| `POST` | `/api/v1/auth/reset-password` | `reset-password.html` |

---

## 19. SlotOperationalStateController

**Base URL:** `/api/v1/admin/slots/*`

| Method | Endpoint | Consuming Pages |
|--------|----------|----------------|
| `GET` | `/list` | `admin/dashboard.html`, `admin/booking.html`, `admin/parking-management.html`, `admin/vehicle_tracking.html`, `web/swagger.html` |
| `POST` | `/state` | `admin/dashboard.html`, `admin/booking.html`, `admin/parking-management.html`, `web/swagger.html` |

---

## 20. SlotStatusController

**Base URL:** `/api/v1/slots/status`

| Method | Endpoint | Consuming Pages |
|--------|----------|----------------|
| `GET` / `POST` | `/api/v1/slots/status` | *(no frontend consumer — appears to be a legacy/deprecated endpoint superseded by `/api/v1/slots/summary` and `/api/v1/admin/slots/list`)* |

---

## 21. SlotSummaryController

**Base URL:** `/api/v1/slots/summary`

| Method | Endpoint | Consuming Pages |
|--------|----------|----------------|
| `GET` | `/api/v1/slots/summary` | `main-home.html`, `customer/index.html` |

---

## 22. StaffDashboardController

**Base URL:** `/api/v1/staff/dashboard`

| Method | Endpoint | Consuming Pages |
|--------|----------|----------------|
| `GET` | `/api/v1/staff/dashboard?startDate=&endDate=&buildingId=&floorId=&areaId=&vehicleTypeId=&revenueSource=` | `SmartParking/src/pages/admin/DashboardPage.tsx`, `SmartParking/src/pages/staff/DashboardPage.tsx` |

---

## 23. StaffManagementController

**Base URL:** `/api/v1/staff`, `/api/v1/staff/lock`, `/api/v1/staff/role`

| Method | Endpoint | Consuming Pages |
|--------|----------|----------------|
| `GET` | `/api/v1/staff` | `admin/staff-management.html` |
| `POST` | `/api/v1/staff` | `admin/staff-management.html` |
| `PUT` | `/api/v1/staff` | `admin/staff-management.html` |
| `POST` | `/api/v1/staff/lock` | `admin/staff-management.html` |
| `POST` | `/api/v1/staff/role` | `admin/staff-management.html` |

---

## 24. SystemConfigController

**Base URL:** `/api/v1/admin/config`

| Method | Endpoint | Consuming Pages |
|--------|----------|----------------|
| `GET` | `/api/v1/admin/config` | `admin/dashboard.html`, `admin/booking.html`, `admin/system-config.html`, `web/swagger.html` |
| `POST` | `/api/v1/admin/config` | `admin/dashboard.html`, `admin/booking.html`, `admin/system-config.html`, `web/swagger.html` |

---

## 25. TicketQRController

**Base URL:** `/api/v1/ticket/qr`

| Method | Endpoint | Consuming Pages |
|--------|----------|----------------|
| `GET` | `/api/v1/ticket/qr?ticketId=` | `customer/booking-qr.html` |

---

## 26. VehicleTrackingController

**Base URL:** `/api/v1/vehicles/active`

| Method | Endpoint | Consuming Pages |
|--------|----------|----------------|
| `GET` | `/api/v1/vehicles/active` | `admin/vehicle_tracking.html` |

---

## 27. VehicleTypeAPIController

**Base URL:** `/api/v1/vehicle-types`

| Method | Endpoint | Consuming Pages |
|--------|----------|----------------|
| `GET` | `/api/v1/vehicle-types` | `main-home.html`, `customer/index.html` |

---

## 28. VerifyOtpController

**Base URL:** `/api/v1/auth/verify-otp`

| Method | Endpoint | Consuming Pages |
|--------|----------|----------------|
| `POST` | `/api/v1/auth/verify-otp` | `forgot-password.html` |

---

## Summary: Orphaned / Not-Yet-Wired APIs

The following endpoints exist in controllers but are **not currently called from any HTML/JS frontend page**:

| Controller | Endpoint(s) |
|-----------|-------------|
| `BookingAPIController` | `POST /approve-vehicle-change`, `POST /approve-vehicle-type-change`, `DELETE /remove` |
| `DamageIncidentController` | All endpoints (`GET /list`, `GET /{id}`, `POST /create`, `PUT /{id}/{action}`) |
| `SlotStatusController` | `GET/POST /api/v1/slots/status` (legacy, superseded) |

---

## Summary: Page-by-Page API Consumption

| Page | APIs Consumed |
|------|--------------|
| `login.html` | `POST /api/v1/auth/login`, `GET+POST /api/v1/auth/google` |
| `forgot-password.html` | `POST /api/v1/auth/forgot-password`, `POST /api/v1/auth/verify-otp` |
| `reset-password.html` | `POST /api/v1/auth/reset-password` |
| `main-home.html` | `GET /api/v1/slots/summary`, `GET /api/v1/vehicle-types`, `POST /api/v1/payment/ai-slot` |
| `admin/dashboard.html` | `POST /api/v1/auth/logout`, `GET+POST /api/v1/admin/config`, `GET /api/v1/admin/slots/list`, `POST /api/v1/admin/slots/state`, `GET /api/v1/staff/dashboard`, `GET /api/v1/bookings/list`, `PUT /api/v1/bookings/edit`, `POST /api/v1/bookings/checkin`, `POST /api/v1/bookings/checkout`, `DELETE /api/v1/bookings/cancel`, `GET /api/v1/payment/slots` |
| `admin/booking.html` | `GET+POST /api/v1/admin/config`, `GET /api/v1/admin/slots/list`, `POST /api/v1/admin/slots/state`, `GET /api/v1/staff/dashboard`, `GET /api/v1/bookings/list`, `PUT /api/v1/bookings/edit`, `POST /api/v1/bookings/checkin`, `POST /api/v1/bookings/checkout`, `POST /api/v1/bookings/approve`, `DELETE /api/v1/bookings/cancel`, `GET /api/v1/payment/slots` |
| `admin/parking-management.html` | `POST /api/v1/auth/logout`, `GET /api/v1/admin/slots/list`, `POST /api/v1/admin/slots/state` |
| `admin/profile.html` | `GET+POST+PUT /api/v1/admin/profile`, `POST /api/v1/auth/logout` |
| `admin/account-password-reset.html` | `GET /api/v1/admin/profile` (+ OTP/reset flow via auth endpoints) |
| `admin/staff-management.html` | `POST /api/v1/auth/logout`, `GET+POST+PUT /api/v1/staff`, `POST /api/v1/staff/lock`, `POST /api/v1/staff/role` |
| `admin/system-config.html` | `POST /api/v1/auth/logout`, `GET+POST /api/v1/admin/config`, `GET+POST /api/v1/admin/pricing-rules` |
| `admin/customer-feedback.html` | `GET /api/feedback`, `POST /api/feedback/{id}/escalate` |
| `admin/refund-exceptions.html` | `GET+POST /api/v1/admin/refund-exceptions` (+ actions via `js/refund-exception-actions.js`) |
| `admin/report.html` | `GET /ReportController` |
| `admin/vehicle_tracking.html` | `POST /api/v1/auth/logout`, `GET /api/v1/admin/slots/list`, `POST /api/v1/bookings/relocate`, `GET /api/v1/vehicles/active` |
| `customer/index.html` | `GET /api/v1/slots/summary`, `GET /api/v1/vehicle-types`, `POST /api/v1/payment/ai-slot` |
| `customer/book.html` | `GET /api/v1/payment/slots`, `POST /api/v1/payment/hold`, `POST /api/v1/payment/hold/release`, `POST /api/v1/payment/hold/renew`, `GET /api/v1/payment/quote`, `POST /api/v1/payment/create`, `GET /api/v1/payment/ticket` |
| `customer/booking-qr.html` | `GET /api/v1/ticket/qr` |
| `customer/track.html` | `GET /api/v1/bookings/track` |
| `customer/feedback.html` | `POST /api/feedback` |
| `scan/qr-scanner.html` | `POST /api/v1/scan/qr`, `POST /api/v1/auth/logout` |
| `staff/dashboard.html` | `GET /api/v1/staff/dashboard`, `POST /api/v1/auth/logout` |
| `staff/qr-scanner.html` | `POST /api/v1/scan/qr`, `POST /api/v1/auth/logout` |
| `web/swagger.html` | `POST /api/v1/auth/logout`, `GET+POST /api/v1/admin/config`, `GET /api/v1/admin/slots/list`, `POST /api/v1/admin/slots/state`, `GET /api/v1/staff/dashboard`, `GET /api/v1/bookings/list`, `PUT /api/v1/bookings/edit`, `POST /api/v1/bookings/checkin`, `POST /api/v1/bookings/checkout`, `DELETE /api/v1/bookings/cancel`, `GET /api/v1/payment/slots` |
| `js/parking-assistant-chat.js` | `POST /api/v1/assistant/chat` |
| `js/auth-guard.js` | `GET /api/v1/staff/dashboard` (token validation) |
| `js/refund-exception-actions.js` | `GET /api/v1/admin/refund-exceptions/{id}`, `PUT /api/v1/admin/refund-exceptions/{id}/{action}`, `GET /api/v1/bookings/list`, `POST /api/v1/payment/ai-slot`, `PUT /api/v1/bookings/edit`, `POST /api/v1/auth/logout` |
| `js/admin-account-menu.js` | `POST /api/v1/auth/logout` |
