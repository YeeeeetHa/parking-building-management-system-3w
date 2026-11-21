import type { Booking } from '../../../types/bookingAdmin'
import BookingRow from './BookingRow'
import { ThSort } from '../adminShared'

interface BookingsTableProps {
  paginatedBookings: Booking[]
  allSelectedInView: boolean
  selectedIds: Set<number>
  expandedRowId: number | null
  submitting: boolean
  currentPage: number
  totalPages: number
  sortKey: string
  sortDir: 'asc' | 'desc'
  onSort: (key: string) => void
  onToggleSelectAll: () => void
  onToggleRowSelection: (id: number, e: React.ChangeEvent<HTMLInputElement>) => void
  onToggleRowExpand: (id: number) => void
  onExecuteAction: (id: number, action: string, reason?: string) => void
  onInitiateEdit: (booking: Booking) => void
  onOpenSingleCancel: (id: number) => void
  onPageChange: (page: number) => void
}

/**
 * BookingsTable — Full table with select-all header, rows with expansion,
 * inline empty state, and pagination footer.
 */
export default function BookingsTable({
  paginatedBookings,
  allSelectedInView,
  selectedIds,
  expandedRowId,
  submitting,
  currentPage,
  totalPages,
  sortKey,
  sortDir,
  onSort,
  onToggleSelectAll,
  onToggleRowSelection,
  onToggleRowExpand,
  onExecuteAction,
  onInitiateEdit,
  onOpenSingleCancel,
  onPageChange,
}: BookingsTableProps) {
  return (
    <div
      className="bg-white border rounded-4 shadow-sm overflow-hidden d-flex flex-column"
      style={{ minHeight: '500px' }}
    >
      <div
        className="table-responsive flex-grow-1"
        style={{ paddingBottom: selectedIds.size > 0 ? '70px' : '0' }}
      >
        <table className="table table-hover align-middle mb-0">
          <thead className="bg-light text-muted small">
            <tr>
              <th
                className="ps-4 py-3 fw-semibold border-bottom-0"
                style={{ width: '40px' }}
              >
                <input
                  className="form-check-input"
                  type="checkbox"
                  checked={allSelectedInView}
                  onChange={onToggleSelectAll}
                />
              </th>
              <ThSort label="ID" sortKey="bookingId" currentSortKey={sortKey} currentSortDir={sortDir} onSort={onSort} className="py-3 border-bottom-0" style={{ width: '70px' }} />
              <ThSort label="Customer" sortKey="customerName" currentSortKey={sortKey} currentSortDir={sortDir} onSort={onSort} className="py-3 border-bottom-0" />
              <ThSort label="License Plate" sortKey="licensePlate" currentSortKey={sortKey} currentSortDir={sortDir} onSort={onSort} className="py-3 border-bottom-0" />
              <ThSort label="Vehicle" sortKey="vehicleTypeName" currentSortKey={sortKey} currentSortDir={sortDir} onSort={onSort} className="py-3 border-bottom-0" />
              <ThSort label="Slot" sortKey="slotCode" currentSortKey={sortKey} currentSortDir={sortDir} onSort={onSort} className="py-3 border-bottom-0" />
              <ThSort label="Reserved Window" sortKey="targetTime" currentSortKey={sortKey} currentSortDir={sortDir} onSort={onSort} className="py-3 border-bottom-0" />
              <ThSort label="Payment" sortKey="totalAmount" currentSortKey={sortKey} currentSortDir={sortDir} onSort={onSort} className="py-3 border-bottom-0" />
              <ThSort label="Status" sortKey="status" currentSortKey={sortKey} currentSortDir={sortDir} onSort={onSort} className="pe-4 py-3 border-bottom-0 text-end" align="end" />
            </tr>
          </thead>
          <tbody className="border-top-0">
            {paginatedBookings.length === 0 ? (
              <tr>
                <td colSpan={9} className="text-center py-4 text-muted">
                  No reservations found.
                </td>
              </tr>
            ) : (
              paginatedBookings.map(b => (
                <BookingRow
                  key={b.bookingId}
                  booking={b}
                  isSelected={selectedIds.has(b.bookingId)}
                  isExpanded={expandedRowId === b.bookingId}
                  selectedCount={selectedIds.size}
                  submitting={submitting}
                  onToggleSelect={onToggleRowSelection}
                  onToggleExpand={onToggleRowExpand}
                  onExecuteAction={onExecuteAction}
                  onInitiateEdit={onInitiateEdit}
                  onOpenSingleCancel={onOpenSingleCancel}
                />
              ))
            )}
          </tbody>
        </table>
      </div>

      {/* ── Pagination ─────────────────────────────────────────────────── */}
      <div className="p-3 border-top d-flex justify-content-center bg-white">
        {totalPages > 1 && (
          <ul className="pagination pagination-sm m-0">
            <li className={`page-item ${currentPage === 1 ? 'disabled' : ''}`}>
              <button className="page-link" onClick={() => onPageChange(currentPage - 1)}>
                &laquo;
              </button>
            </li>
            {Array.from({ length: totalPages }, (_, i) => i + 1).map(p => (
              <li key={p} className={`page-item ${currentPage === p ? 'active' : ''}`}>
                <button className="page-link" onClick={() => onPageChange(p)}>
                  {p}
                </button>
              </li>
            ))}
            <li className={`page-item ${currentPage === totalPages ? 'disabled' : ''}`}>
              <button className="page-link" onClick={() => onPageChange(currentPage + 1)}>
                &raquo;
              </button>
            </li>
          </ul>
        )}
      </div>
    </div>
  )
}
