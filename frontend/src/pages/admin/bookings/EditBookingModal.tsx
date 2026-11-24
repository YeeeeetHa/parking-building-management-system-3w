import { Modal } from '../adminShared'
import type { Booking } from '../../../types/bookingAdmin'

interface EditBookingModalProps {
  open: boolean
  booking: Booking | null
  customerName: string
  customerEmail: string
  targetTime: string
  departureTime: string
  reason: string
  error: string
  submitting: boolean
  onClose: () => void
  onCustomerNameChange: (value: string) => void
  onCustomerEmailChange: (value: string) => void
  onTargetTimeChange: (value: string) => void
  onDepartureTimeChange: (value: string) => void
  onReasonChange: (value: string) => void
  onSubmit: () => void
}

/**
 * EditBookingModal — Full edit form for updating a booking's customer info and time window.
 */
export default function EditBookingModal({
  open,
  booking,
  customerName,
  customerEmail,
  targetTime,
  departureTime,
  reason,
  error,
  submitting,
  onClose,
  onCustomerNameChange,
  onCustomerEmailChange,
  onTargetTimeChange,
  onDepartureTimeChange,
  onReasonChange,
  onSubmit,
}: EditBookingModalProps) {
  if (!open || !booking) return null

  return (
    <Modal onClose={() => !submitting && onClose()}>
      <div className="p-4">
        <h5 className="fw-bold mb-3">Edit Booking #{booking.bookingId}</h5>
        {error && <div className="alert alert-warning py-2 small">{error}</div>}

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

        {/* Reason */}
        <div className="mb-4">
          <label className="form-label fw-semibold small">Reason for Edit</label>
          <textarea
            className="form-control"
            rows={2}
            placeholder="Reason to include in the updated ticket email."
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
            disabled={submitting}
          >
            {submitting ? 'Saving...' : 'Save & Notify'}
          </button>
        </div>
      </div>
    </Modal>
  )
}
