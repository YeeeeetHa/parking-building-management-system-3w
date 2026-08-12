/** Slot/zone summary types — used by HomePage and customer pages. */

export interface ZoneSummary {
  name: string
  total: number
  occupied: number
}

export interface SlotSummary {
  available: number
  occupied: number
  reserved: number
  zones: ZoneSummary[]
}

export interface VehicleType {
  typeId: number
  typeName: string
  pricePerHour: number
}

export interface PricingRule {
  ruleId: number
  dayType: string
  startTime: string
  endTime: string
  firstHourPrice: number
  nextHourPrice: number
  maxDailyPrice: number
}

export interface VehicleTypeWithRules {
  typeId: number
  typeName: string
  pricePerHour: number
  pricePerDay: number
  description: string
  ruleCount: number
  rules: PricingRule[]
}

export interface AiSlotResponse {
  success: boolean
  message?: string
  vehicleType: string
  vehicleTypeId: number
  slotId: number
  slotCode: string
  areaCode: string
  strategy: string
}
