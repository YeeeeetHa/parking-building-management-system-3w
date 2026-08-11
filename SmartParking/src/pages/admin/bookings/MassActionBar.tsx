interface MassActionBarProps {
  selectedCount: number
  submitting: boolean
  onCheckIn: () => void
  onCheckOut: () => void
  onCancel: () => void
  onRemove: () => void
}

/**
 * MassActionBar — Fixed bottom bar for bulk operations on selected rows.
 */
export default function MassActionBar({
  selectedCount,
  submitting,
  onCheckIn,
  onCheckOut,
  onCancel,
  onRemove,
}: MassActionBarProps) {
  if (selectedCount === 0) return null

  return (
    <div
      className="bg-dark text-white p-3 d-flex justify-content-between align-items-center position-fixed shadow-lg"
      style={{ bottom: 0, left: '260px', right: 0, zIndex: 1000 }}
    >
      <div className="fw-bold">
        <span className="text-warning me-2">{selectedCount}</span> rows selected
      </div>
      <div className="d-flex gap-2">
        <button
          className="btn btn-sm btn-success fw-semibold"
          onClick={onCheckIn}
          disabled={submitting}
        >
          <i className="bi bi-box-arrow-in-right me-1" /> Check-In
        </button>
        <button
          className="btn btn-sm btn-warning text-dark fw-semibold"
          onClick={onCheckOut}
          disabled={submitting}
        >
          <i className="bi bi-box-arrow-right me-1" /> Check-Out
        </button>
        <button
          className="btn btn-sm btn-outline-danger fw-semibold"
          onClick={onCancel}
          disabled={submitting}
        >
          <i className="bi bi-x-circle me-1" /> Cancel
        </button>
        <button
          className="btn btn-sm btn-danger fw-semibold"
          onClick={onRemove}
          disabled={submitting}
        >
          <i className="bi bi-trash me-1" /> Remove Selected
        </button>
      </div>
    </div>
  )
}
