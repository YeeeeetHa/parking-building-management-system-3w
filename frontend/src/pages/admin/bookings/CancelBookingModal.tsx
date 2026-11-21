import { Modal } from '../adminShared'

interface CancelBookingModalProps {
  open: boolean
  count: number
  skippedCount?: number
  reason: string
  error: string
  submitting: boolean
  onClose: () => void
  onReasonChange: (value: string) => void
  onSubmit: () => void
}

/**
 * CancelBookingModal — Modal for entering a cancellation reason
 * before cancelling one or more bookings.
 */
export default function CancelBookingModal({
  open,
  count,
  skippedCount = 0,
  reason,
  error,
  submitting,
  onClose,
  onReasonChange,
  onSubmit,
}: CancelBookingModalProps) {
  if (!open) return null

  return (
    <Modal onClose={() => !submitting && onClose()}>
      <div className="p-4">
        <h5 className="fw-bold">
          {count > 1 ? `Cancel ${count} bookings` : 'Cancel pending booking'}
        </h5>
        <p className="text-muted small">
          {count > 1
            ? 'The same reason will be emailed to each customer.'
            : 'Tell the customer why this reservation is being cancelled.'}
        </p>
        {skippedCount > 0 && (
          <div className="alert alert-warning py-2 small mb-3">
            <i className="bi bi-exclamation-triangle me-1"></i>
            <strong>Notice:</strong> {skippedCount} selected reservation(s) are active, occupied, or completed and cannot be cancelled. They will be skipped automatically.
          </div>
        )}
        {error && <div className="alert alert-warning py-2 small">{error}</div>}
        <textarea
          className="form-control mb-3"
          rows={3}
          placeholder="e.g. Unforeseen zone maintenance required..."
          value={reason}
          onChange={e => onReasonChange(e.target.value)}
          disabled={submitting}
        />
        <div className="d-flex justify-content-end gap-2">
          <button
            className="btn btn-outline-secondary"
            onClick={onClose}
            disabled={submitting}
          >
            Close
          </button>
          <button className="btn btn-danger" onClick={onSubmit} disabled={submitting}>
            {submitting ? 'Cancelling...' : 'Confirm Cancellation'}
          </button>
        </div>
      </div>
    </Modal>
  )
}
