/* ── Booking Admin Types ─────────────────────────────────────────────────── */

export interface Booking {
  bookingId: number
  customerId?: number | null
  isMonthlyPass?: boolean
  bookingType?: string
  customerName?: string
  customerEmail?: string
  licensePlate: string
  vehicleTypeId?: string
  vehicleTypeName?: string
  targetTime: string
  departureTime?: string
  overstayMinutes?: number
  status: string
  editReason?: string
}

export type AlertState = { message: string; type: 'danger' | 'success' | 'warning' }
