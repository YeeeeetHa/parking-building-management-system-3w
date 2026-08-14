import type { Booking } from '../types/bookingAdmin'

/* ── Booking filter model ────────────────────────────────────────────────── */

export interface BookingFilters {
  vehicleType: string
  paymentMethod: string
  status: string
  dateFrom: string
  dateTo: string
}

export const DEFAULT_BOOKING_FILTERS: BookingFilters = {
  vehicleType: '',
  paymentMethod: '',
  status: '',
  dateFrom: '',
  dateTo: '',
}

/* ── DateTime helpers ────────────────────────────────────────────────────── */

export function toDateTimeLocalValue(value?: string) {
  if (!value) return ''
  return value.trim().replace(' ', 'T').slice(0, 16)
}

export function toBookingApiDateTime(value: string) {
  return value.length === 16 ? `${value}:00` : value
}

/* ── Status filter options ───────────────────────────────────────────────── */

export const STATUS_FILTER_OPTIONS = [
  { value: '', label: 'All statuses' },
  { value: 'Pending', label: 'Pending' },
  { value: 'Awaiting approval', label: 'Awaiting approval' },
  { value: 'Needs review', label: 'Needs review' },
  { value: 'Occupied', label: 'Occupied' },
  { value: 'Overdue', label: 'Overdue' },
  { value: 'Completed', label: 'Completed' },
  { value: 'Checked-out', label: 'Checked-out' },
  { value: 'Canceled', label: 'Canceled' },
  { value: 'Expired', label: 'Expired' },
]

/* ── Horizontal status tabs (bookings) ──────────────────────────────────── */

export const BOOKING_STATUS_TABS = [
  { value: '', label: 'All status' },
  { value: 'Pending', label: 'Pending' },
  { value: 'Awaiting approval', label: 'Awaiting approval' },
  { value: 'Needs review', label: 'Needs review' },
  { value: 'Occupied', label: 'Occupied' },
  { value: 'Overdue', label: 'Overdue' },
  { value: 'Completed', label: 'Completed' },
  { value: 'Checked-out', label: 'Checked-out' },
  { value: 'Canceled', label: 'Canceled' },
  { value: 'Expired', label: 'Expired' },
]

/* ── Filter box options (bookings) ───────────────────────────────────────── */

export const BOOKING_VEHICLE_TYPE_OPTIONS = [
  { value: '', label: 'All vehicle types' },
  { value: 'Motorbike', label: 'Motorbike' },
  { value: 'Sedan', label: 'Sedan' },
  { value: 'SUV', label: 'SUV' },
  { value: 'Truck', label: 'Truck' },
]

export const BOOKING_PAYMENT_METHOD_OPTIONS = [
  { value: '', label: 'All methods' },
  { value: 'Cash', label: 'Cash' },
  { value: 'VNPay', label: 'VNPay' },
  { value: 'VNPay Sandbox', label: 'VNPay Sandbox' },
]

/* ── Status helpers ──────────────────────────────────────────────────────── */

export function getBookingStatusText(b: Booking) {
  const stat = (b.status || '').trim().toLowerCase()
  const isOverstay = stat === 'occupied' && (b.editReason || '').toUpperCase() === 'OVERSTAY'

  if (isOverstay) return `OVERSTAY (${b.overstayMinutes || 0} min)`
  if (stat === 'active') {
    const isOverdue = new Date(b.departureTime || b.targetTime) < new Date()
    return isOverdue ? 'Overdue' : 'Pending'
  }
  if (stat === 'pending-approval') return 'Awaiting approval'
  if (stat === 'occupied') return 'Occupied'
  if (stat === 'canceled' || stat === 'cancelled') return 'Canceled'
  if (stat === 'expired') return 'Expired'
  if (stat === 'completed') return 'Completed'
  if (stat === 'checked-out') return 'Checked-out'
  if (stat === 'needs-review') return 'Needs review'
  return 'Status unavailable'
}

export function getBadgeProps(b: Booking) {
  const stat = (b.status || '').trim().toLowerCase()
  const text = getBookingStatusText(b)

  if (text.startsWith('OVERSTAY')) return { className: 'bg-danger', text }

  if (stat === 'active') {
    return text === 'Overdue' ? { className: 'bg-warning text-dark', text } : { className: 'bg-primary', text }
  }
  if (stat === 'pending-approval') return { className: 'bg-warning text-dark', text }
  if (stat === 'occupied') return { className: 'bg-success', text }
  if (stat === 'canceled' || stat === 'cancelled') return { className: 'bg-danger', text }
  if (stat === 'expired') return { className: 'bg-secondary', text }
  if (stat === 'completed') return { className: 'bg-success', text }
  if (stat === 'checked-out') return { className: 'bg-secondary text-white', text }
  if (stat === 'needs-review') return { className: 'bg-info text-dark', text }
  return { className: 'bg-secondary', text }
}
