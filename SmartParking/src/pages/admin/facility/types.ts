// ── Shared types and constants for Facility Management ──────────────

export type Building = {
  buildingId?: number
  code: string
  name: string
  address?: string
  status?: string
}

export type Floor = {
  floorId?: number
  floorCode: string
  name?: string
  description?: string
  buildingId?: number | null
  buildingName?: string
  isActive?: boolean
}

export type Area = {
  areaId?: number
  areaCode: string
  description?: string
  vehicleTypeId?: number
  floorId?: number | null
  isActive?: boolean
  mapLayout?: string
}

export type Slot = {
  slotId?: number
  slotCode: string
  slotType?: string
  status?: string
  areaId?: number | null
  vehicleTypeId?: number | null
  vehicleTypeName?: string
  ratePlanId?: number | null
  isActive?: boolean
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
}

export const BASE = '/api/v1/admin/facility'

export const MAP_LAYOUT_OPTIONS = [
  {
    value: 'MOTORBIKE_COMPACT',
    label: 'Motorbike Compact',
    badgeBg: 'bg-info text-dark',
    description: 'High capacity, smaller slots for motorcycles',
  },
  {
    value: 'STANDARD_CAR',
    label: 'Standard Car',
    badgeBg: 'bg-primary',
    description: 'Regular bay grid for standard sedans',
  },
  {
    value: 'LARGE_SUV_TRUCK',
    label: 'Large SUV / Truck',
    badgeBg: 'bg-warning text-dark',
    description: 'Spacious bays for SUVs, vans, and trucks',
  },
  {
    value: 'VIP_CHARGING',
    label: 'VIP & EV Charging',
    badgeBg: 'bg-success',
    description: 'Wide premium bays with EV chargers',
  },
  {
    value: 'HYBRID_MIXED',
    label: 'Hybrid / Mixed Vehicles',
    badgeBg: 'bg-secondary',
    description: 'Flexible multi-vehicle zone accommodating mixed vehicle types',
  },
] as const
