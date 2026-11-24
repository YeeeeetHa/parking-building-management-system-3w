// ── Shared types and constants for Vehicle Type Management ──────────────

export type VehicleType = {
  vehicleTypeId?: number
  typeName: string
  description?: string
  isActive?: boolean
  createdAt?: string
}

export type SystemNotification = {
  notificationId: number
  eventType: string
  title: string
  body?: string
  targetRole?: string
  entityType?: string | null
  entityId?: number | null
  createdAt: string
  isRead: boolean
}

export const BASE = '/api/v1'
