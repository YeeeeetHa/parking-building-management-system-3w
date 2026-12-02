export type BackendAccountType = 'CUSTOMER' | 'PARKING_OWNER' | 'ADMIN';

export interface AccountSummary {
  accountId: number;
  accountType: BackendAccountType;
  name: string;
  email: string;
  phone?: string;
  identityCard?: string;
  address?: string;
  businessName?: string;
  supportEmail?: string;
  profilePicture?: string;
  description?: string;
  profileCompleted: boolean;
  status: string;
  online?: boolean;
  createdAt?: string;
}

export interface AuthSessionResponse {
  success?: boolean;
  token?: string;
  access_token?: string;
  accountType: BackendAccountType;
  profileCompleted: boolean;
  account: AccountSummary | null;
}

export interface LoginPayload {
  email: string;
  password: string;
}

export interface RegisterOtpPayload {
  name: string;
  email: string;
  accountType: 'CUSTOMER' | 'PARKING_OWNER';
}

export interface RegisterPayload {
  name: string;
  email: string;
  password: string;
  confirmPassword: string;
  otp: string;
  accountType: 'CUSTOMER' | 'PARKING_OWNER';
  identityCard?: string;
  address?: string;
}

export interface ForgotPasswordPayload {
  email: string;
  name?: string;
}

export interface VerifyOtpPayload {
  email: string;
  otp: string;
}

export interface ResetPasswordPayload {
  email: string;
  resetToken: string;
  newPassword: string;
  confirmPassword: string;
}
