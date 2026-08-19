// ── Shared types and constants for Facility Management ──────────────

export type Building = {
  buildingId?: number
  code: string
  name: string
  address?: string
  status?: 'ACTIVE' | 'INACTIVE' | 'REMOVED' | string
  totalFloors?: number
  totalZones?: number
  totalSlots?: number
  availableSlots?: number
  occupiedSlots?: number
  createdAt?: string
}

export type Floor = {
  floorId?: number
  floorCode: string
  name?: string
  description?: string
  buildingId?: number | null
  buildingName?: string
  buildingStatus?: string
  status?: 'ACTIVE' | 'INACTIVE' | 'REMOVED' | string
  isActive?: boolean
  totalZones?: number
  totalSlots?: number
  availableSlots?: number
  occupiedSlots?: number
  createdAt?: string
}

export type Area = {
  areaId?: number
  areaCode: string
  description?: string
  vehicleTypeId?: number | null
  floorId?: number | null
  floorCode?: string
  buildingName?: string
  status?: 'ACTIVE' | 'INACTIVE' | 'REMOVED' | string
  isActive?: boolean
  mapLayout?: string
  totalSlots?: number
  availableSlots?: number
  occupiedSlots?: number
  slotsByStatus?: {
    Available: number
    Reserved: number
    Occupied: number
    Maintenance: number
    Inactive: number
  }
  createdAt?: string
}

export type SlotFutureBooking = {
  bookingId: number
  startTime?: string
  endTime?: string
  customerName: string
  customerPhone?: string
  licensePlate: string
  vehicleTypeName?: string
  minutesUntilStart: number
}

export type Slot = {
  slotId?: number
  slotCode: string
  slotType?: string
  status?: string
  areaId?: number | null
  areaCode?: string
  vehicleTypeId?: number | null
  vehicleTypeName?: string
  ratePlanId?: number | null
  isActive?: boolean
  createdAt?: string
  hasFutureBooking?: boolean
  futureBooking?: SlotFutureBooking
}

export type SystemNotification = {
  notificationId: number
  eventType: string
  title: string
  body: string
  targetRole: string
  entityType?: string | null
  entityId?: number | null
  createdAt: string
  isRead: boolean
}

export type VehicleType = {
  vehicleTypeId?: number
  typeName: string
  pricePerHour?: number
  pricePerDay?: number
  firstHourPrice?: number
  nextHourPrice?: number
  maxDailyPrice?: number
  description?: string
  isActive?: boolean
  createdAt?: string
}

export const BASE = '/api/v1/admin/facility'

export const MAP_LAYOUT_OPTIONS = [
  { value: 'MOTORBIKE_COMPACT', label: 'Motorbike Compact', badgeBg: 'bg-info text-dark' },
  { value: 'STANDARD_CAR', label: 'Standard Layout', badgeBg: 'bg-primary' },
  { value: 'LARGE_SUV_TRUCK', label: 'Standard Layout', badgeBg: 'bg-primary' },
  { value: 'VIP_CHARGING', label: 'Standard Layout', badgeBg: 'bg-primary' },
  { value: 'HYBRID_MIXED', label: 'Hybrid / Mixed', badgeBg: 'bg-secondary' },
] as const
