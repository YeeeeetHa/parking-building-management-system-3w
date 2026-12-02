const enc = (value: string | number) => encodeURIComponent(String(value));

/**
 * Mirrors frontend/src/api/endpoints.ts for SmartParking REST v1 endpoints.
 */
export const ENDPOINTS = {
  auth: {
    login: '/api/v1/auth/login',
    register: '/api/v1/auth/register',
    registerOtp: '/api/v1/auth/register/otp',
    me: '/api/v1/auth/me',
    refresh: '/api/v1/auth/refresh',
    logout: '/api/v1/auth/logout',
    forgotPassword: '/api/v1/auth/forgot-password',
    verifyOtp: '/api/v1/auth/verify-otp',
    resetPassword: '/api/v1/auth/reset-password',
  },
  public: {
    health: '/api/v1/public/health',
    vehicleTypes: '/api/v1/public/vehicle-types',
    parkingPlots: {
      list: '/api/v1/public/parking-plots',
      byId: (plotId: string | number) => `/api/v1/public/parking-plots/${enc(plotId)}`,
      calculateFee: (plotId: string | number) =>
        `/api/v1/public/parking-plots/${enc(plotId)}/calculate-fee`,
    },
  },
  me: {
    profile: '/api/v1/me/profile',
  },
} as const;
