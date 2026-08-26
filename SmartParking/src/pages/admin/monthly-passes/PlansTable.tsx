import { translatePlanName, translatePlanDesc } from '../../../utils/monthlyPassI18n'
import type { PassPlanRecord } from '../../../types/monthlyPass'
import { ThSort, useTableSort } from '../adminShared'

interface PlansTableProps {
  plans: PassPlanRecord[]
  loading: boolean
  isAdmin: boolean
  onRefresh: () => void
  onEdit: (plan: PassPlanRecord) => void
  onToggleStatus: (plan: PassPlanRecord, makeActive: boolean) => void
}

/**
 * PlansTable — Tabular view of subscription pricing tiers.
 * Admins can edit, enable, or disable individual plans.
 */
export default function PlansTable({
  plans,
  loading,
  isAdmin,
  onRefresh,
  onEdit,
  onToggleStatus,
}: PlansTableProps) {
  const { sortedItems: sortedPlans, sortKey, sortDir, handleSort } = useTableSort(plans, 'planId', 'asc')

  return (
    <div className="card shadow-sm border-0 rounded-4 mb-4 sp-monthly-table-card">
      {/* ── Header ───────────────────────────────────────────────────── */}
      <div className="card-header bg-transparent border-bottom p-3 d-flex justify-content-between align-items-center">
        <h5 className="h6 mb-0 fw-bold text-dark">
          <i className="bi bi-currency-dollar text-success me-2"></i>
          Configured Subscription Tiers ({plans.length})
        </h5>
        <button
          onClick={onRefresh}
          disabled={loading}
          className="btn btn-outline-secondary btn-sm rounded-pill px-3"
        >
          <i className="bi bi-arrow-clockwise me-1"></i> Refresh Tiers
        </button>
      </div>

      {/* ── Table body ───────────────────────────────────────────────── */}
      <div className="card-body p-0">
        {loading ? (
          <div className="text-center py-5">
            <div className="spinner-border text-primary" role="status"></div>
            <p className="text-muted mt-2 small">Loading tariff structures…</p>
          </div>
        ) : plans.length > 0 ? (
          <div className="table-responsive">
            <table className="table table-hover align-middle mb-0 sp-monthly-table sp-monthly-plans-table">
              <thead className="table-light text-uppercase small text-secondary">
                <tr>
                  <ThSort label="Plan Name" sortKey="planName" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} className="ps-4 py-3" />
                  <ThSort label="Description" sortKey="description" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} className="py-3" />
                  <ThSort label="Price & Duration" sortKey="price" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} className="py-3" />
                  <ThSort label="Target Vehicle" sortKey="vehicleType" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} className="py-3" />
                  <ThSort label="Status" sortKey="status" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} className="py-3" align="center" />
                  {isAdmin && <th className="text-end pe-4 py-3">Actions</th>}
                </tr>
              </thead>
              <tbody>
                {sortedPlans.map((pl) => (
                  <tr key={pl.planId}>
                    <td className="ps-4 fw-bold text-dark">
                      {translatePlanName(pl.planName, pl.vehicleType)}
                    </td>
                    <td className="text-secondary small" style={{ maxWidth: '300px' }}>
                      {translatePlanDesc(pl.description, pl.vehicleTypeId)}
                    </td>
                    <td>
                      <div className="fw-bold text-success fs-6">
                        {(pl.price || 0).toLocaleString()} VND
                      </div>
                      <div className="text-muted small">
                        Valid for {pl.durationDays || 30} calendar days
                      </div>
                    </td>
                    <td>
                      <span className="badge bg-dark text-white px-3 py-1 rounded-pill">
                        {pl.vehicleType ||
                          (pl.vehicleTypeId === 1
                            ? 'Automobile (Car)'
                            : pl.vehicleTypeId === 2
                              ? 'Motorbike'
                              : 'Electric / Heavy')}
                      </span>
                    </td>
                    <td className="text-center">
                      <span
                        className={`badge ${
                          pl.isActive
                            ? 'bg-success bg-opacity-10 text-success border border-success border-opacity-25'
                            : 'bg-secondary bg-opacity-10 text-secondary border border-secondary border-opacity-25'
                        } rounded-pill px-3 py-1`}
                      >
                        {pl.isActive ? 'Active' : 'Disabled'}
                      </span>
                    </td>
                    {isAdmin && (
                      <td className="text-end pe-4">
                        <div className="btn-group shadow-sm" role="group">
                          <button
                            type="button"
                            onClick={() => onEdit(pl)}
                            className="btn btn-outline-primary btn-sm px-3"
                            title="Edit tariff parameters"
                          >
                            <i className="bi bi-pencil me-1"></i> Edit
                          </button>
                          {pl.isActive ? (
                            <button
                              type="button"
                              onClick={() => onToggleStatus(pl, false)}
                              className="btn btn-outline-danger btn-sm px-3"
                              style={{ color: '#ef4444', borderColor: '#fca5a5' }}
                              title="Disable public purchases"
                            >
                              <i className="bi bi-pause me-1"></i> Disable
                            </button>
                          ) : (
                            <button
                              type="button"
                              onClick={() => onToggleStatus(pl, true)}
                              className="btn btn-outline-success btn-sm px-3"
                              title="Enable public purchases"
                            >
                              <i className="bi bi-play me-1"></i> Enable
                            </button>
                          )}
                        </div>
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <div className="text-center py-5 text-muted">
            <i className="bi bi-tags fs-1 d-block mb-2 text-secondary"></i>
            No monthly subscription pricing tiers configured yet.
          </div>
        )}
      </div>
    </div>
  )
}
