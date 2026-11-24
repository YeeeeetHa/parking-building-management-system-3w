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


