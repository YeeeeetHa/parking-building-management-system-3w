const enc = (value: string | number) => encodeURIComponent(String(value))

/**
 * Centralized v1 backend endpoint definitions for Unified Account, Owner Setup, Interactive Map, and Admin Console.
 */
export const ENDPOINTS = {
  auth: {
    login: '/api/v1/auth/login',
    register: '/api/v1/auth/register',
    registerOtp: '/api/v1/auth/register/otp',
    google: '/api/v1/auth/google',
    nonce: '/api/v1/auth/nonce',
    me: '/api/v1/auth/me',
    refresh: '/api/v1/auth/refresh',
    logout: '/api/v1/auth/logout',
    forgotPassword: '/api/v1/auth/forgot-password',
    verifyOtp: '/api/v1/auth/verify-otp',
    resetPassword: '/api/v1/auth/reset-password',
  },
  public: {
    health: '/api/v1/public/health',
    config: '/api/v1/public/config',
    vehicleTypes: '/api/v1/public/vehicle-types',
    parkingPlots: {
      list: '/api/v1/public/parking-plots',
      byId: (plotId: string | number) => `/api/v1/public/parking-plots/${enc(plotId)}`,
      calculateFee: (plotId: string | number) => `/api/v1/public/parking-plots/${enc(plotId)}/calculate-fee`,
    },
  },
  geocode: {
    forward: '/api/v1/geocode',
    reverse: '/api/v1/geocode/reverse',
  },
  me: {
    profile: '/api/v1/me/profile',
    profilePicture: '/api/v1/me/profile/picture',
    password: '/api/v1/me/password',
    notifications: '/api/v1/me/notifications',
    markNotificationRead: (id: string | number) => `/api/v1/me/notifications/${enc(id)}/read`,
    markAllNotificationsRead: '/api/v1/me/notifications/read-all',
  },
  customer: {
    profile: '/api/v1/customer/profile',
    profileEmailOtp: '/api/v1/customer/profile/email-otp',
    password: '/api/v1/customer/password',
    feedback: '/api/v1/customer/feedback',
    notifications: '/api/v1/me/notifications',
  },
  owner: {
    profile: '/api/v1/owner/profile',
    parkingPlots: {
      list: '/api/v1/owner/parking-plots',
      byId: (plotId: string | number) => `/api/v1/owner/parking-plots/${enc(plotId)}`,
      status: (plotId: string | number) => `/api/v1/owner/parking-plots/${enc(plotId)}/status`,
      photos: (plotId: string | number) => `/api/v1/owner/parking-plots/${enc(plotId)}/photos`,
      deletePhoto: (plotId: string | number, photoId: string | number) =>
        `/api/v1/owner/parking-plots/${enc(plotId)}/photos/${enc(photoId)}`,
    },
  },
  admin: {
    accounts: {
      root: '/api/v1/admin/accounts',
      byId: (accountId: string | number) => `/api/v1/admin/accounts/${enc(accountId)}`,
      status: (accountId: string | number) => `/api/v1/admin/accounts/${enc(accountId)}/status`,
      blacklist: (accountId: string | number) => `/api/v1/admin/accounts/${enc(accountId)}/blacklist`,
    },
    parkingPlots: {
      list: '/api/v1/admin/parking-plots',
      moderate: (plotId: string | number) => `/api/v1/admin/parking-plots/${enc(plotId)}/moderate`,
    },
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
  systemConfig: '/api/v1/system-config',
  dashboard: {
    staff: '/api/v1/dashboard/staff',
    admin: '/api/v1/admin/dashboard',
  },
  auditLogs: '/api/v1/audit-logs',
} as const
