// ── Shared types and constants for Vehicle Type Management ──────────────

export type VehicleType = {
  vehicleTypeId?: number
  typeName: string
  description?: string
  isActive?: boolean
  createdAt?: string
}

export const BASE = '/api/v1'
