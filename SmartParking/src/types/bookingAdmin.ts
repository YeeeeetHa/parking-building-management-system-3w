/* ── Booking Admin Types ─────────────────────────────────────────────────── */

export interface Booking {
  bookingId: number
  customerId?: number
  isMonthlyPass?: boolean
  bookingType?: string
  customerName?: string
  customerPhone?: string
  customerEmail?: string
  licensePlate: string
  vehicleTypeId?: string
  slotId?: number
  vehicleTypeName?: string
  slotCode: string
  areaCode?: string
  targetTime: string
  departureTime?: string
  overstayPenalty?: number
  overstayMinutes?: number
  paymentMethod?: string
  status: string
  editReason?: string
}

export interface Slot {
  slotId: number
  slotCode: string
  areaCode: string
  status: string
}

export type AlertState = { message: string; type: 'danger' | 'success' | 'warning' }
