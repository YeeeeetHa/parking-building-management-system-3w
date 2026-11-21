import { ENDPOINTS } from '../api/endpoints'

export type BlacklistCheckResult = {
  success: boolean
  emailBlacklisted: boolean
  licensePlateBlacklisted: boolean
  emailDetails?: BlacklistDetails
  licensePlateDetails?: BlacklistDetails
  message?: string
}

export type BlacklistDetails = {
  reason: string
  supportPhone: string
}

type BlacklistIdentifiers = {
  email?: string
  licensePlate?: string
}

function apiPath(path: string) {
  const hasContextPath = window.location.pathname === '/Parking_Slot'
    || window.location.pathname.startsWith('/Parking_Slot/')
  return `${hasContextPath ? '/Parking_Slot' : ''}${path}`
}

export async function checkBlacklistIdentifiers(
  identifiers: BlacklistIdentifiers,
): Promise<BlacklistCheckResult> {
  const params = new URLSearchParams()
  const email = identifiers.email?.trim()
  const licensePlate = identifiers.licensePlate?.trim()
  if (email) params.set('email', email)
  if (licensePlate) params.set('licensePlate', licensePlate)

  if (!params.size) {
    return {
      success: true,
      emailBlacklisted: false,
      licensePlateBlacklisted: false,
    }
  }

  const response = await fetch(apiPath(ENDPOINTS.public.blacklistCheck), {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8' },
    body: params,
    cache: 'no-store',
    credentials: 'same-origin',
  })
  const data = await response.json() as Partial<BlacklistCheckResult>
  if (!response.ok || data.success === false) {
    throw new Error(data.message || 'Unable to verify blacklist status right now.')
  }
  return {
    success: true,
    emailBlacklisted: Boolean(data.emailBlacklisted),
    licensePlateBlacklisted: Boolean(data.licensePlateBlacklisted),
    emailDetails: data.emailDetails,
    licensePlateDetails: data.licensePlateDetails,
  }
}
