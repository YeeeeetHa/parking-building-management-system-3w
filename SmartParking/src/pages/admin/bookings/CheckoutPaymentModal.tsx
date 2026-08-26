import { Modal } from '../adminShared'
import { getBadgeProps, getBookingStatusText } from '../../../utils/bookingAdminUtils'
import { formatPaymentMethodLabel } from '../../../utils/paymentMethod'
import type { Booking } from '../../../types/bookingAdmin'

interface CheckoutPaymentModalProps {
  open: boolean
  booking: Booking | null
  submitting: boolean
  onClose: () => void
  onConfirmCash: () => void
  onConfirmUnpaid: () => void
}

function InfoRow({ label, value }: { label: string; value: string }) {
  return (
    <div className="d-flex justify-content-between align-items-start py-2 border-bottom">
      <span className="text-muted small">{label}</span>
      <span className="fw-semibold text-end ms-3">{value}</span>
    </div>
  )
}

function formatTime(value?: string) {
  if (!value) return '—'
  const date = new Date(value)
  return isNaN(date.getTime()) ? value : date.toLocaleString('vi-VN')
}

/**
 * CheckoutPaymentModal — booking summary and allowed checkout payment choices.
 */
export default function CheckoutPaymentModal({
  open,
  booking,
  submitting,
  onClose,
  onConfirmCash,
  onConfirmUnpaid,
}: CheckoutPaymentModalProps) {
  if (!open || !booking) return null

  const badge = getBadgeProps(booking)

  return (
    <Modal onClose={() => !submitting && onClose()}>
      <div className="p-4">
        <h5 className="fw-bold mb-1">Choose Checkout Payment</h5>
        <p className="small text-muted mb-3">
          Confirm cash collection or record the balance as unpaid. Unpaid checkout immediately creates a debt and financial blacklist for either a guest or account customer.
        </p>

        <div className="border rounded-3 p-3 mb-3 bg-light">
          <InfoRow label="Booking ID" value={`#${booking.bookingId}`} />
          <InfoRow label="Customer" value={booking.customerName || '—'} />
          <InfoRow label="License Plate" value={booking.licensePlate || '—'} />
          <InfoRow label="Vehicle" value={booking.vehicleTypeName || '—'} />
          <InfoRow
            label="Slot"
            value={`${booking.slotCode || '—'}${booking.areaCode ? ` · Zone ${booking.areaCode}` : ''}`}
          />
          <InfoRow
            label="Reserved Window"
            value={`${formatTime(booking.targetTime)} → ${formatTime(booking.departureTime)}`}
          />
          <InfoRow label="Payment Method" value={formatPaymentMethodLabel(booking.paymentMethod)} />
          <div className="d-flex justify-content-between align-items-center py-2">
            <span className="text-muted small">Status</span>
            <span className={`badge ${badge.className}`}>{getBookingStatusText(booking)}</span>
          </div>
        </div>

        <div className="d-flex gap-2 flex-wrap">
          <button
            className="btn btn-outline-warning fw-semibold flex-grow-1"
            onClick={onConfirmUnpaid}
            disabled={submitting}
          >
            Unpaid
          </button>
          <button
            className="btn btn-success fw-semibold flex-grow-1"
            onClick={onConfirmCash}
            disabled={submitting}
          >
            {submitting ? 'Processing...' : 'Cash Paid'}
          </button>
        </div>
      </div>
    </Modal>
  )
}
