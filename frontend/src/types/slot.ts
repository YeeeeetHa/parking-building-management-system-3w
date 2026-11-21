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
}

export interface PricingRule {
  ruleId: number
  firstHourPrice: number
  nextHourPrice: number
  maxDailyPrice: number
}

export interface VehicleTypeWithRules {
  typeId: number
  typeName: string
  description: string
  ruleCount: number
  rules: PricingRule[]
}


