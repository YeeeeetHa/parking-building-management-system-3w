import { translatePlanName } from '../../../utils/monthlyPassI18n'
import type { MonthlyPassRecord } from '../../../types/monthlyPass'

interface PassesTableProps {
  passes: MonthlyPassRecord[]
  loading: boolean
  searchTerm: string
  statusFilter: string
  processingId: number | null
  onSearchChange: (value: string) => void
  onFilterChange: (value: string) => void
  onRefresh: () => void
  onDeactivate: (pass: MonthlyPassRecord) => void
}

/**
 * PassesTable — Filterable table of issued monthly pass subscriptions.
 */
export default function PassesTable({
  passes,
  loading,
  searchTerm,
  statusFilter,
  processingId,
  onSearchChange,
  onFilterChange,
  onRefresh,
  onDeactivate,
}: PassesTableProps) {
  return (
    <div className="card shadow-sm border-0 rounded-4 mb-4">
      {/* ── Toolbar ──────────────────────────────────────────────────── */}
      <div className="card-body p-3 border-bottom d-flex align-items-center justify-content-between flex-wrap gap-3">
        <div className="input-group" style={{ maxWidth: '340px' }}>
          <span className="input-group-text bg-white border-end-0">
            <i className="bi bi-search text-muted"></i>
          </span>
          <input
            type="text"
            className="form-control border-start-0 ps-0"
            placeholder="Enter search term..."
            value={searchTerm}
            onChange={e => onSearchChange(e.target.value)}
          />
        </div>

        <div className="d-flex align-items-center gap-3">
          <div className="d-flex gap-2">
            <button
              className={`btn btn-sm ${statusFilter === 'ALL' ? 'btn-dark' : 'btn-outline-secondary'} rounded-pill px-3`}
              onClick={() => onFilterChange('ALL')}
            >
              All Status
            </button>
            <button
              className={`btn btn-sm ${statusFilter === 'ACTIVE' ? 'btn-success' : 'btn-outline-secondary'} rounded-pill px-3`}
              onClick={() => onFilterChange('ACTIVE')}
            >
              Active Only
            </button>
            <button
              className={`btn btn-sm ${statusFilter === 'CANCELLED' ? 'btn-danger' : 'btn-outline-secondary'} rounded-pill px-3`}
              onClick={() => onFilterChange('CANCELLED')}
            >
              Terminated
            </button>
          </div>
          <button
            onClick={onRefresh}
            disabled={loading}
            className="btn btn-outline-secondary btn-sm rounded-pill px-3"
          >
            <i className="bi bi-arrow-clockwise me-1"></i> Refresh
          </button>
        </div>
      </div>

      {/* ── Table body ───────────────────────────────────────────────── */}
      <div className="card-body p-0">
        {loading ? (
          <div className="text-center py-5">
            <div className="spinner-border text-primary" role="status"></div>
            <p className="text-muted mt-2 small">Loading pass database…</p>
          </div>
        ) : passes.length > 0 ? (
          <div className="table-responsive">
            <table className="table table-hover align-middle mb-0">
              <thead className="table-light text-uppercase small text-secondary">
                <tr>
                  <th className="ps-4 py-3">Pass Code</th>
                  <th className="py-3">License Plate</th>
                  <th className="py-3">Vehicle Type</th>
                  <th className="py-3">Validity Period</th>
                  <th className="py-3">Amount Paid</th>
                  <th className="py-3">Gateway</th>
                  <th className="py-3">Status</th>
                  <th className="text-end pe-4 py-3">Actions</th>
                </tr>
              </thead>
              <tbody>
                {passes.map(p => (
                  <tr key={p.passId}>
                    <td className="ps-4 font-monospace fw-bold">{p.passCode}</td>
                    <td>
                      <span className="badge bg-dark font-monospace fs-6 text-warning px-2 py-1">
                        {p.licensePlate}
                      </span>
                    </td>
                    <td className="text-secondary">{translatePlanName('', p.vehicleType)}</td>
                    <td className="small text-muted">
                      {p.startDate ? p.startDate.split(' ')[0] : 'N/A'} ➔{' '}
                      <strong>{p.endDate ? p.endDate.split(' ')[0] : 'N/A'}</strong>
                    </td>
                    <td className="fw-bold text-success">
                      {(p.amountPaid || 0).toLocaleString()} VND
                    </td>
                    <td>
                      <span className="badge bg-secondary bg-opacity-10 text-secondary border px-2 py-1">
                        {p.paymentMethod || 'DIRECT'}
                      </span>
                    </td>
                    <td>
                      <span
                        className={`badge ${
                          p.status.toUpperCase() === 'ACTIVE'
                            ? 'bg-success bg-opacity-10 text-success border border-success border-opacity-25'
                            : 'bg-danger bg-opacity-10 text-danger border border-danger border-opacity-25'
                        } rounded-pill px-3 py-1`}
                      >
                        {p.status}
                      </span>
                    </td>
                    <td className="text-end pe-4">
                      {p.status.toUpperCase() === 'ACTIVE' ? (
                        <button
                          onClick={() => onDeactivate(p)}
                          className="btn btn-outline-danger btn-sm rounded-pill px-3"
                          disabled={processingId === p.passId}
                          title="Revoke subscription access"
                        >
                          <i className="bi bi-x-circle me-1"></i>
                          {processingId === p.passId ? 'Revoking…' : 'Deactivate'}
                        </button>
                      ) : (
                        <span className="badge bg-secondary text-white px-3 py-1 rounded-pill">
                          Terminated
                        </span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <div className="text-center py-5 text-muted">
            <i className="bi bi-upc-scan fs-1 d-block mb-2 text-secondary"></i>
            No monthly pass records found matching your filter criteria.
          </div>
        )}
      </div>
    </div>
  )
}
