const enc = (value: string | number) => encodeURIComponent(String(value))

/**
 * Centralized v1 backend endpoint definitions and resource path builders.
 */
export const ENDPOINTS = {
  auth: {
    staff: {
      login: '/api/v1/auth/staff/login',
      google: '/api/v1/auth/staff/google',
      logout: '/api/v1/auth/staff/logout',
      refresh: '/api/v1/auth/staff/refresh',
      forgotPassword: '/api/v1/auth/staff/forgot-password',
      verifyOtp: '/api/v1/auth/staff/verify-otp',
      resetPassword: '/api/v1/auth/staff/reset-password',
    },
    customer: {
      login: '/api/v1/auth/customer/login',
      register: '/api/v1/auth/customer/register',
      registerOtp: '/api/v1/auth/customer/register/otp',
      google: '/api/v1/auth/customer/google',
      nonce: '/api/v1/auth/customer/nonce',
      forgotPassword: '/api/v1/auth/customer/forgot-password',
      verifyOtp: '/api/v1/auth/customer/verify-otp',
      resetPassword: '/api/v1/auth/customer/reset-password',
      logout: '/api/v1/auth/customer/logout',
      me: '/api/v1/auth/customer/me',
    },
  },
  public: {
    captcha: '/api/v1/public/captcha',
    config: '/api/v1/public/config',
    maintenanceStatus: '/api/v1/public/maintenance-status',
    blacklistCheck: '/api/v1/public/blacklist-check',
    vehicleTypes: '/api/v1/public/vehicle-types',
    feedback: '/api/v1/public/feedback',
    bookings: {
      root: '/api/v1/public/bookings',
      vehicleConflict: '/api/v1/public/bookings/vehicle-conflict',
      trackingOtp: '/api/v1/public/bookings/tracking/otp',
      trackingVerify: '/api/v1/public/bookings/tracking/verify',
      cancel: (id: string | number) => `/api/v1/public/bookings/${enc(id)}/cancel`,
    },
  },
  customer: {
    profile: '/api/v1/customer/profile',
    profileEmailOtp: '/api/v1/customer/profile/email-otp',
    password: '/api/v1/customer/password',
    bookings: '/api/v1/customer/bookings',
    cancelBooking: (id: string | number) => `/api/v1/customer/bookings/${enc(id)}/cancel`,
    vehicles: '/api/v1/customer/vehicles',
    vehicleById: (id: string | number) => `/api/v1/customer/vehicles/${enc(id)}`,
    vehicleAlerts: '/api/v1/customer/vehicle-alerts',
    feedback: '/api/v1/customer/feedback',
    notifications: '/api/v1/customer/notifications',
    markNotificationRead: (id: string | number) => `/api/v1/customer/notifications/${enc(id)}/read`,
    markAllNotificationsRead: '/api/v1/customer/notifications/read-all',
  },
  me: {
    profile: '/api/v1/me/profile',
    password: '/api/v1/me/password',
    notifications: '/api/v1/me/notifications',
    markNotificationRead: (id: string | number) => `/api/v1/me/notifications/${enc(id)}/read`,
    markAllNotificationsRead: '/api/v1/me/notifications/read-all',
  },
  facility: {
    vehicleTypes: '/api/v1/vehicle-types',
    vehicleTypeById: (id: string | number) => `/api/v1/vehicle-types/${enc(id)}`,
  },
  bookings: {
    root: '/api/v1/bookings',
    byId: (id: string | number) => `/api/v1/bookings/${enc(id)}`,
    schedule: (id: string | number) => `/api/v1/bookings/${enc(id)}/schedule`,
    cancel: (id: string | number) => `/api/v1/bookings/${enc(id)}/cancel`,
    approve: (id: string | number) => `/api/v1/bookings/${enc(id)}/approve`,
    vehicleChange: (id: string | number) => `/api/v1/bookings/${enc(id)}/vehicle-change`,
    vehicleTypeChange: (id: string | number) => `/api/v1/bookings/${enc(id)}/vehicle-type-change`,
    checkIn: (id: string | number) => `/api/v1/bookings/${enc(id)}/check-in`,
    checkOut: (id: string | number) => `/api/v1/bookings/${enc(id)}/check-out`,
  },
  vehicles: {
    root: '/api/v1/vehicles',
  },
  blacklist: {
    root: '/api/v1/blacklist',
    byId: (id: string | number) => `/api/v1/blacklist/${enc(id)}`,
    reports: '/api/v1/blacklist-reports',
    approveReport: (id: string | number) => `/api/v1/blacklist-reports/${enc(id)}/approve`,
    rejectReport: (id: string | number) => `/api/v1/blacklist-reports/${enc(id)}/reject`,
  },
  feedback: {
    root: '/api/v1/feedback',
    acknowledge: (id: string | number) => `/api/v1/feedback/${enc(id)}/acknowledge`,
    resolve: (id: string | number) => `/api/v1/feedback/${enc(id)}/resolve`,
  },
  customers: {
    root: '/api/v1/customers',
    byId: (id: string | number) => `/api/v1/customers/${enc(id)}`,
    status: (id: string | number) => `/api/v1/customers/${enc(id)}/status`,
    blacklist: (id: string | number) => `/api/v1/customers/${enc(id)}/blacklist`,
  },
  staff: {
    root: '/api/v1/staff',
    byId: (id: string | number) => `/api/v1/staff/${enc(id)}`,
    lock: (id: string | number) => `/api/v1/staff/${enc(id)}/lock`,
    role: (id: string | number) => `/api/v1/staff/${enc(id)}/role`,
  },
  refundExceptions: {
    root: '/api/v1/refund-exceptions',
    byId: (id: string | number) => `/api/v1/refund-exceptions/${enc(id)}`,
    resolve: (id: string | number) => `/api/v1/refund-exceptions/${enc(id)}/resolve`,
    reject: (id: string | number) => `/api/v1/refund-exceptions/${enc(id)}/reject`,
  },
  systemConfig: '/api/v1/system-config',
  dashboard: {
    staff: '/api/v1/dashboard/staff',
  },
  reports: {
    root: '/api/v1/reports',
    filters: '/api/v1/reports/filters',
  },
  auditLogs: '/api/v1/audit-logs',
  notifications: '/api/v1/notifications',
} as const
