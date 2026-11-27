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

export async function checkBlacklistIdentifiers(
  _identifiers: BlacklistIdentifiers,
): Promise<BlacklistCheckResult> {
  return {
    success: true,
    emailBlacklisted: false,
    licensePlateBlacklisted: false,
  }
}
