import React from 'react'
import { getBadgeProps } from '../../../utils/bookingAdminUtils'
import { formatPaymentMethodLabel, isVnpayPaymentMethod } from '../../../utils/paymentMethod'
import type { Booking } from '../../../types/bookingAdmin'

interface BookingRowProps {
  booking: Booking
  isSelected: boolean
  isExpanded: boolean
  selectedCount: number
  submitting: boolean
  onToggleSelect: (id: number, e: React.ChangeEvent<HTMLInputElement>) => void
  onToggleExpand: (id: number) => void
  onExecuteAction: (id: number, action: string, reason?: string) => void
  onInitiateEdit: (booking: Booking) => void
  onOpenSingleCancel: (id: number) => void
}

/**
 * BookingRow — Single table row with inline expansion bar for status-dependent actions.
 */
function BookingRowComponent({
  booking,
  isSelected,
  isExpanded,
  selectedCount,
  submitting,
  onToggleSelect,
  onToggleExpand,
  onExecuteAction,
  onInitiateEdit,
  onOpenSingleCancel,
}: BookingRowProps) {
  const statBadge = getBadgeProps(booking)
  const normalizedStatus = (booking.status || '').trim().toLowerCase()

  // Don't allow expand when multi-selecting
  const handleRowClick = () => {
    if (selectedCount > 0) return
    onToggleExpand(booking.bookingId)
  }

  return (
    <React.Fragment>
      {/* ── Main row ──────────────────────────────────────────────────── */}
      <tr
        onClick={handleRowClick}
        style={{ cursor: 'pointer' }}
        className={isSelected ? 'bg-light' : ''}
      >
        <td className="ps-4" onClick={e => e.stopPropagation()}>
          <input
            className="form-check-input"
            type="checkbox"
            checked={isSelected}
            onChange={e => onToggleSelect(booking.bookingId, e)}
          />
        </td>
        <td className="fw-medium">#{booking.bookingId}</td>
        <td className="fw-semibold text-dark" style={{ fontSize: '0.82rem' }}>
          {booking.customerName || '—'}
          {booking.customerEmail && (
            <div
              className="text-muted fw-normal text-truncate"
              style={{ fontSize: '0.7rem', maxWidth: '220px' }}
            >
              <i className="bi bi-envelope me-1" />
              {booking.customerEmail}
            </div>
          )}
          <div className="mt-1">
            {booking.isMonthlyPass ||
            booking.paymentMethod === 'MONTHLY_PASS' ||
            booking.bookingType === 'MONTHLY_PASS' ? (
              <span className="badge bg-success bg-opacity-10 text-success border border-success border-opacity-25 px-2 py-1">
                <i className="bi bi-upc-scan me-1" />
                Monthly Pass Check-In
              </span>
            ) : (booking.customerId && booking.customerId > 0) ||
              booking.bookingType === 'ACCOUNT_LINKED' ? (
              <span className="badge bg-primary bg-opacity-10 text-primary border border-primary border-opacity-25 px-2 py-1">
                <i className="bi bi-person-check-fill me-1" />
                Account-Linked
              </span>
            ) : (
              <span className="badge bg-secondary bg-opacity-10 text-secondary border border-secondary border-opacity-25 px-2 py-1">
                <i className="bi bi-person me-1" />
                Guest / Walk-In
              </span>
            )}
          </div>
        </td>
        <td className="fw-bold text-dark">{booking.licensePlate}</td>
        <td>{booking.vehicleTypeName}</td>
        <td>
          <span className="badge bg-light text-dark border me-1">{booking.slotCode}</span>
          <small className="text-muted">{booking.areaCode || ''}</small>
        </td>
        <td className="small text-muted">
          <div>
            <i className="bi bi-box-arrow-in-right me-1" />
            {new Date(booking.targetTime).toLocaleString('vi-VN')}
          </div>
          <div>
            <i className="bi bi-box-arrow-right me-1" />
            {booking.departureTime
              ? new Date(booking.departureTime).toLocaleString('vi-VN')
              : '—'}
          </div>
          {Number(booking.overstayPenalty || 0) > 0 && (
            <div className="text-danger fw-semibold mt-1">
              Penalty: {Number(booking.overstayPenalty).toLocaleString('vi-VN')} VND
            </div>
          )}
        </td>
        <td>
          <span
            className={`badge ${
              isVnpayPaymentMethod(booking.paymentMethod)
                ? 'bg-warning-subtle text-warning border border-warning-subtle'
                : 'bg-light text-secondary border'
            }`}
            style={{ fontSize: '0.68rem' }}
          >
            {formatPaymentMethodLabel(booking.paymentMethod)}
          </span>
        </td>
        <td className="pe-4 text-end">
          <span className={`badge ${statBadge.className}`}>{statBadge.text}</span>
        </td>
      </tr>

      {/* ── Expansion bar ─────────────────────────────────────────────── */}
      {isExpanded && (
        <tr style={{ backgroundColor: '#f8fafc' }}>
          <td colSpan={9} className="p-0 border-bottom-0">
            <div className="d-flex gap-2 justify-content-end p-2 bg-light border-bottom">
              {normalizedStatus === 'active' && (
                <>
                  <button
                    className="btn btn-sm btn-success fw-semibold"
                    onClick={() => onExecuteAction(booking.bookingId, 'checkin')}
                    disabled={submitting}
                  >
                    <i className="bi bi-box-arrow-in-right me-1" /> Check-In
                  </button>
                  <button
                    className="btn btn-sm btn-outline-primary fw-semibold"
                    onClick={() => onInitiateEdit(booking)}
                    disabled={submitting}
                  >
                    <i className="bi bi-pencil me-1" /> Edit
                  </button>
                  <button
                    className="btn btn-sm btn-outline-danger fw-semibold"
                    onClick={() => onOpenSingleCancel(booking.bookingId)}
                    disabled={submitting}
                  >
                    <i className="bi bi-x-circle me-1" /> Cancel
                  </button>
                </>
              )}
              {(normalizedStatus === 'pending-approval' ||
                normalizedStatus === 'needs-review') && (
                <>
                  <button
                    className="btn btn-sm btn-success fw-semibold"
                    onClick={() => onExecuteAction(booking.bookingId, 'approve')}
                    disabled={submitting}
                  >
                    <i className="bi bi-check-circle me-1" /> Approve & Reserve
                  </button>
                  <button
                    className="btn btn-sm btn-outline-danger fw-semibold"
                    onClick={() => onOpenSingleCancel(booking.bookingId)}
                    disabled={submitting}
                  >
                    <i className="bi bi-x-circle me-1" /> Reject
                  </button>
                </>
              )}
              {normalizedStatus === 'occupied' && (
                <button
                  className="btn btn-sm btn-warning text-dark fw-semibold"
                  onClick={() => onExecuteAction(booking.bookingId, 'checkout')}
                  disabled={submitting}
                >
                  <i className="bi bi-box-arrow-right me-1" /> Check-Out
                </button>
              )}
              {['canceled', 'cancelled', 'expired', 'checked-out', 'checked_out', 'completed'].includes(
                normalizedStatus,
              ) && (
                <button
                  className="btn btn-sm btn-outline-secondary fw-semibold"
                  onClick={() => onExecuteAction(booking.bookingId, 'remove')}
                  disabled={submitting}
                >
                  <i className="bi bi-trash me-1" /> Remove from History
                </button>
              )}
            </div>
          </td>
        </tr>
      )}
    </React.Fragment>
  )
}

const BookingRow = React.memo(BookingRowComponent)
export default BookingRow
