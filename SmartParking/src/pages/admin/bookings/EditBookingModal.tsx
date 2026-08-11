import { Modal } from '../adminShared'
import type { Booking, Slot } from '../../../types/bookingAdmin'

interface EditBookingModalProps {
  open: boolean
  booking: Booking | null
  customerName: string
  customerPhone: string
  customerEmail: string
  targetTime: string
  departureTime: string
  slotId: string
  availableSlots: Slot[]
  reason: string
  error: string
  submitting: boolean
  onClose: () => void
  onCustomerNameChange: (value: string) => void
  onCustomerPhoneChange: (value: string) => void
  onCustomerEmailChange: (value: string) => void
  onTargetTimeChange: (value: string) => void
  onDepartureTimeChange: (value: string) => void
  onSlotChange: (value: string) => void
  onReasonChange: (value: string) => void
  onSubmit: () => void
}

/**
 * EditBookingModal — Full edit form for remapping a booking's slot, customer info,
 * and time window within the same zone.
 */
export default function EditBookingModal({
  open,
  booking,
  customerName,
  customerPhone,
  customerEmail,
  targetTime,
  departureTime,
  slotId,
  availableSlots,
  reason,
  error,
  submitting,
  onClose,
  onCustomerNameChange,
  onCustomerPhoneChange,
  onCustomerEmailChange,
  onTargetTimeChange,
  onDepartureTimeChange,
  onSlotChange,
  onReasonChange,
  onSubmit,
}: EditBookingModalProps) {
  if (!open || !booking) return null

  return (
    <Modal onClose={() => !submitting && onClose()}>
      <div className="p-4">
        <h5 className="fw-bold mb-3">Edit Booking #{booking.bookingId}</h5>
        {error && <div className="alert alert-warning py-2 small">{error}</div>}

        {/* Current slot info */}
        <div className="mb-3 p-3 bg-light rounded-3 border">
          <div className="small text-muted mb-1">Current Slot</div>
          <div className="fw-semibold">
            {booking.slotCode} ({booking.areaCode})
          </div>
        </div>

        {/* Customer fields */}
        <div className="row g-3 mb-3">
          <div className="col-12">
            <label className="form-label fw-semibold small">Customer Name</label>
            <input
              className="form-control"
              value={customerName}
              onChange={e => onCustomerNameChange(e.target.value)}
              disabled={submitting}
            />
          </div>
          <div className="col-12 col-md-6">
            <label className="form-label fw-semibold small">Phone Number</label>
            <input
              type="tel"
              className="form-control"
              maxLength={10}
              value={customerPhone}
              onChange={e =>
                onCustomerPhoneChange(e.target.value.replace(/\D/g, '').slice(0, 10))
              }
              disabled={submitting}
            />
          </div>
          <div className="col-12 col-md-6">
            <label className="form-label fw-semibold small">Email Address</label>
            <input
              type="email"
              className="form-control"
              value={customerEmail}
              onChange={e => onCustomerEmailChange(e.target.value)}
              disabled={submitting}
            />
          </div>
        </div>

        {/* Date/time fields */}
        <div className="row g-3 mb-3">
          <div className="col-12 col-md-6">
            <label className="form-label fw-semibold small">Arrival Date &amp; Time</label>
            <input
              type="datetime-local"
              inputMode="numeric"
              step={60}
              autoComplete="off"
              className="form-control"
              title="Type the arrival date and time, or use the calendar button."
              value={targetTime}
              onChange={e => onTargetTimeChange(e.target.value)}
              disabled={submitting}
              required
            />
          </div>
          <div className="col-12 col-md-6">
            <label className="form-label fw-semibold small">Departure Date &amp; Time</label>
            <input
              type="datetime-local"
              inputMode="numeric"
              step={60}
              autoComplete="off"
              className="form-control"
              title="Type the departure date and time, or use the calendar button."
              value={departureTime}
              onChange={e => onDepartureTimeChange(e.target.value)}
              disabled={submitting}
              required
            />
          </div>
          <div className="col-12 form-text">
            Type the date and time directly with the keyboard or use the calendar button.
          </div>
        </div>

        {/* Slot selector */}
        <div className="mb-3">
          <label className="form-label fw-semibold small">Slot (Same Zone)</label>
          <select
            className="form-select"
            value={slotId}
            onChange={e => onSlotChange(e.target.value)}
            disabled={submitting || availableSlots.length === 0}
          >
            <option value="" disabled>
              {availableSlots.length === 0
                ? 'No empty slots found in this zone'
                : 'Select a new slot...'}
            </option>
            {availableSlots.map(s => (
              <option key={s.slotId} value={s.slotId}>
                {s.status === 'Current' ? `${s.slotCode} (current)` : s.slotCode}
              </option>
            ))}
          </select>
        </div>

        {/* Reason */}
        <div className="mb-4">
          <label className="form-label fw-semibold small">Reason for Edit</label>
          <textarea
            className="form-control"
            rows={2}
            placeholder="Reason to include in the re-issued ticket email."
            value={reason}
            onChange={e => onReasonChange(e.target.value)}
            disabled={submitting}
          />
        </div>

        {/* Footer */}
        <div className="d-flex justify-content-end gap-2">
          <button
            className="btn btn-outline-secondary"
            onClick={onClose}
            disabled={submitting}
          >
            Cancel
          </button>
          <button
            className="btn btn-primary"
            onClick={onSubmit}
            disabled={submitting || availableSlots.length === 0}
          >
            {submitting ? 'Saving...' : 'Save & Notify'}
          </button>
        </div>
      </div>
    </Modal>
  )
}
