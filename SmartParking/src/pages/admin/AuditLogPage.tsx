import { useCallback, useEffect, useMemo, useState } from 'react'
import { requestJson } from './adminApi'
import { AdminLayout, ThSort, useTableSort } from './adminShared'
import PageHeader from '../../components/PageHeader'

type AuditEntry = {
  auditId: number
  action: string
  targetType: string
  targetId: string
  detail: string
  createdAt: string
  staffName: string
  staffEmail: string
}

const ALL_SYSTEM_ACTIONS = [
  'LOGIN',
  'LOGOUT',
  'LOGIN_FAILED',
  'LOGIN_LOCKED',
  'LOGIN_BLOCKED',
  'STAFF_CREATE',
  'STAFF_UPDATE',
  'STAFF_STATUS',
  'STAFF_ROLE',
  'CONFIG_UPDATE',
  'PRICING_RULE_UPDATE',
  'BLACKLIST_CREATED',
  'BLACKLIST_UPDATED',
  'BLACKLIST_REMOVED',
  'BLACKLIST_REPORT_CREATED',
  'BLACKLIST_REPORT_APPROVED',
  'BLACKLIST_REPORT_REJECTED',
  'OVERSTAY_DEBT_CANCELLED_BY_STAFF',
  'OVERSTAY_DEBT_PAID_BY_STAFF',
  'SLOT_CREATED',
  'SLOT_STATUS_UPDATE',
  'SLOT_REMOVED',
  'SLOT_STATE_UPDATE',
  'SLOT_BATCH_ACTIVATE',
  'SLOT_BATCH_DEACTIVATE',
  'SLOT_BATCH_MAINTENANCE',
  'SLOT_BATCH_REASSIGN_AREA',
  'SLOT_BATCH_SET_VEHICLE_TYPE',
  'SLOT_BATCH_DELETE',
  'BUILDING_CREATE',
  'BUILDING_UPDATE',
  'BUILDING_STATUS',
  'FLOOR_CREATE',
  'FLOOR_UPDATE',
  'AREA_CREATE',
  'AREA_UPDATE',
  'BOOKING_APPROVE',
  'BOOKING_CANCEL',
  'BOOKING_RESCHEDULE',
  'BOOKING_REMOVE',
  'BOOKING_CHECK_IN',
  'BOOKING_CHECK_OUT',
  'SLOT_RELOCATE',
  'QR_CHECK_IN',
  'QR_CHECK_OUT',
  'QR_SCAN_FAILED',
  'FACE_CAPTURED_IN',
  'FACE_CAPTURED_OUT',
  'PAYMENT_COLLECTED',
  'PAYMENT_VERIFIED',
  'PAYMENT_OVERRIDE',
  'MONTHLY_PASS_PLAN_CREATED',
  'MONTHLY_PASS_PLAN_UPDATED',
  'MONTHLY_PASS_STAFF_ISSUED',
  'MONTHLY_PASS_DEACTIVATED',
  'MONTHLY_PASS_CANCELLED',
  'MONTHLY_PASS_SUSPENDED',
  'MONTHLY_PASS_RESUMED',
  'DAMAGE_INCIDENT_CREATED',
  'DAMAGE_INCIDENT_UPDATED',
  'CUSTOMER_ISSUE_CREATED',
  'CUSTOMER_ISSUE_UPDATED',
  'CUSTOMER_ISSUE_RESOLVED',
  'CUSTOMER_ISSUE_CLOSED',
]

export default function AdminAuditLogPage() {
  const [logs, setLogs] = useState<AuditEntry[]>([])
  const [nameQuery, setNameQuery] = useState('')
  const [targetQuery, setTargetQuery] = useState('')
  const [detailQuery, setDetailQuery] = useState('')
  const [actionFilter, setActionFilter] = useState('ALL')
  const [startDate, setStartDate] = useState('')
  const [endDate, setEndDate] = useState('')
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  const fetchLogs = useCallback(async () => {
    setLoading(true)
    try {
      const data = await requestJson<AuditEntry[]>('/api/v1/admin/audit-logs')
      setLogs(Array.isArray(data) ? data : [])
      setError('')
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not retrieve audit logs.')
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    fetchLogs()
  }, [fetchLogs])

  const allActionOptions = useMemo(() => {
    const actionSet = new Set<string>(ALL_SYSTEM_ACTIONS)
    logs.forEach((log) => {
      if (log.action) actionSet.add(log.action)
    })
    return Array.from(actionSet).sort()
  }, [logs])

  const filteredLogs = useMemo(() => {
    const nq = nameQuery.trim().toLowerCase()
    const tq = targetQuery.trim().toLowerCase()
    const dq = detailQuery.trim().toLowerCase()

    return logs.filter((log) => {
      if (actionFilter !== 'ALL' && log.action !== actionFilter) {
        return false
      }

      if (nq) {
        const staffCombined = `${log.staffName || 'system'} ${log.staffEmail || ''}`.toLowerCase()
        if (!staffCombined.includes(nq)) return false
      }

      if (tq) {
        const targetCombined = `${log.targetType || ''} ${log.targetId || ''}`.toLowerCase()
        if (!targetCombined.includes(tq)) return false
      }

      if (dq) {
        const detailStr = (log.detail || '').toLowerCase()
        if (!detailStr.includes(dq)) return false
      }

      if (startDate || endDate) {
        const logDateStr = log.createdAt ? log.createdAt.substring(0, 10) : ''
        if (!logDateStr) return false
        if (startDate && logDateStr < startDate) return false
        if (endDate && logDateStr > endDate) return false
      }

      return true
    })
  }, [logs, nameQuery, targetQuery, detailQuery, actionFilter, startDate, endDate])

  const { sortedItems: sortedLogs, sortKey, sortDir, handleSort, resetSort } = useTableSort(filteredLogs, 'createdAt', 'desc')

  const hasActiveFilters = Boolean(
    nameQuery ||
    targetQuery ||
    detailQuery ||
    actionFilter !== 'ALL' ||
    startDate ||
    endDate ||
    sortKey !== 'createdAt' ||
    sortDir !== 'desc'
  )

  const clearFilters = () => {
    setNameQuery('')
    setTargetQuery('')
    setDetailQuery('')
    setActionFilter('ALL')
    setStartDate('')
    setEndDate('')
    resetSort('createdAt', 'desc')
  }

  return (
    <AdminLayout>
      <div className="admin-page">
        <PageHeader
          title="System Audit Logs"
          description="Review security events and administrative actions performed by staff."
        />

        {/* Multi-field Filter Suite */}
        <div className="card shadow-sm border-0 mb-4 animate__animated animate__fadeIn" style={{ borderRadius: '12px', background: '#fff' }}>
          <div className="card-body p-3">
            {/* Row 1: Search and Selection Fields */}
            <div className="row g-2 mb-2">
              {/* Staff Name / Email search */}
              <div className="col-12 col-sm-6 col-lg-3">
                <label className="form-label text-muted fw-bold small mb-1" style={{ fontSize: '0.7rem', letterSpacing: '0.03em' }}>
                  STAFF ACTOR
                </label>
                <div className="input-group input-group-sm">
                  <span className="input-group-text bg-light border-end-0"><i className="bi bi-person text-muted" /></span>
                  <input
                    type="text"
                    className="form-control border-start-0"
                    placeholder="Search name/email..."
                    value={nameQuery}
                    onChange={(e) => setNameQuery(e.target.value)}
                  />
                </div>
              </div>

              {/* Action Dropdown with ALL possible system actions */}
              <div className="col-12 col-sm-6 col-lg-3">
                <label className="form-label text-muted fw-bold small mb-1" style={{ fontSize: '0.7rem', letterSpacing: '0.03em' }}>
                  ACTION
                </label>
                <select
                  className="form-select form-select-sm"
                  value={actionFilter}
                  onChange={(e) => setActionFilter(e.target.value)}
                >
                  <option value="ALL">All actions</option>
                  {allActionOptions.map((act) => (
                    <option key={act} value={act}>
                      {act}
                    </option>
                  ))}
                </select>
              </div>

              {/* Target Entity search */}
              <div className="col-12 col-sm-6 col-lg-3">
                <label className="form-label text-muted fw-bold small mb-1" style={{ fontSize: '0.7rem', letterSpacing: '0.03em' }}>
                  TARGET ENTITY
                </label>
                <div className="input-group input-group-sm">
                  <span className="input-group-text bg-light border-end-0"><i className="bi bi-bullseye text-muted" /></span>
                  <input
                    type="text"
                    className="form-control border-start-0"
                    placeholder="e.g. Staff, Blacklist..."
                    value={targetQuery}
                    onChange={(e) => setTargetQuery(e.target.value)}
                  />
                </div>
              </div>

              {/* Details search */}
              <div className="col-12 col-sm-6 col-lg-3">
                <label className="form-label text-muted fw-bold small mb-1" style={{ fontSize: '0.7rem', letterSpacing: '0.03em' }}>
                  DETAILS
                </label>
                <div className="input-group input-group-sm">
                  <span className="input-group-text bg-light border-end-0"><i className="bi bi-card-text text-muted" /></span>
                  <input
                    type="text"
                    className="form-control border-start-0"
                    placeholder="Search details..."
                    value={detailQuery}
                    onChange={(e) => setDetailQuery(e.target.value)}
                  />
                </div>
              </div>
            </div>

            {/* Row 2: Date Range & Action Buttons */}
            <div className="row g-2 align-items-end pt-1 border-top">
              {/* LOGGED AT Date Range Filter */}
              <div className="col-12 col-md-7 col-lg-6">
                <label className="form-label text-muted fw-bold small mb-1" style={{ fontSize: '0.7rem', letterSpacing: '0.03em' }}>
                  LOGGED AT (DATE RANGE)
                </label>
                <div className="d-flex align-items-center gap-2">
                  <input
                    type="date"
                    className="form-control form-control-sm"
                    value={startDate}
                    onChange={(e) => setStartDate(e.target.value)}
                    title="Audit log start date"
                  />
                  <span className="text-muted small fw-bold px-1" style={{ fontSize: '0.75rem' }}>→</span>
                  <input
                    type="date"
                    className="form-control form-control-sm"
                    value={endDate}
                    onChange={(e) => setEndDate(e.target.value)}
                    title="Audit log end date"
                  />
                </div>
              </div>

              {/* Reset & Refresh Buttons */}
              <div className="col-12 col-md-5 col-lg-6 d-flex align-items-center justify-content-end gap-2 ms-auto">
                {hasActiveFilters && (
                  <button
                    type="button"
                    className="btn btn-sm btn-outline-secondary d-inline-flex align-items-center gap-1"
                    style={{ height: '32px', fontSize: '0.75rem', fontWeight: 600, borderRadius: '7px', whiteSpace: 'nowrap' }}
                    onClick={clearFilters}
                    title="Clear all filters & reset sorting"
                  >
                    <i className="bi bi-x-circle" /> Reset Filters
                  </button>
                )}
                <button
                  type="button"
                  className="btn btn-sm btn-outline-primary d-inline-flex align-items-center justify-content-center gap-1"
                  style={{ height: '32px', fontSize: '0.75rem', fontWeight: 600, borderRadius: '7px', whiteSpace: 'nowrap', minWidth: '95px' }}
                  onClick={fetchLogs}
                  disabled={loading}
                >
                  <i className={`bi bi-arrow-clockwise ${loading ? 'spin' : ''}`} /> Refresh
                </button>
              </div>
            </div>
          </div>
        </div>

        {error && (
          <div className="alert alert-danger animate__animated animate__shakeX" role="alert">
            <i className="bi bi-exclamation-triangle-fill me-2" />
            {error}
          </div>
        )}

        <div className="card shadow-sm border-0 animate__animated animate__fadeInUp" style={{ borderRadius: '12px', overflow: 'hidden' }}>
          <div className="table-responsive" style={{ maxHeight: '70vh' }}>
            <table className="table table-hover align-middle mb-0" style={{ fontSize: '0.8rem' }}>
              <thead className="table-light text-secondary">
                <tr>
                  <ThSort label="Timestamp" sortKey="createdAt" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} style={{ width: '150px', paddingLeft: '16px' }} />
                  <ThSort label="Staff Actor" sortKey="staffName" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} style={{ width: '180px' }} />
                  <ThSort label="Action" sortKey="action" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} style={{ width: '150px' }} />
                  <ThSort label="Target Entity" sortKey="targetType" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} style={{ width: '135px' }} />
                  <ThSort label="Details" sortKey="detail" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} style={{ paddingRight: '16px' }} />
                </tr>
              </thead>
              <tbody>
                {loading ? (
                  <tr>
                    <td colSpan={5} className="text-center py-5 text-muted">
                      <div className="spinner-border spinner-border-sm me-2 text-primary" role="status" />
                      Loading audit logs...
                    </td>
                  </tr>
                ) : sortedLogs.length === 0 ? (
                  <tr>
                    <td colSpan={5} className="text-center py-5 text-muted">
                      No audit log entries found matching criteria.
                    </td>
                  </tr>
                ) : (
                  sortedLogs.map((log) => (
                    <tr key={log.auditId}>
                      <td style={{ paddingLeft: '20px', whiteSpace: 'nowrap' }}>
                        <span className="text-dark small font-monospace" style={{ whiteSpace: 'nowrap' }}>
                          {log.createdAt}
                        </span>
                      </td>
                      <td>
                        <div className="d-flex flex-column">
                          <span className="fw-semibold text-dark small">{log.staffName || 'System'}</span>
                          {log.staffEmail && (
                            <span className="text-muted text-truncate" style={{ fontSize: '11px', maxWidth: '180px' }} title={log.staffEmail}>
                              {log.staffEmail}
                            </span>
                          )}
                        </div>
                      </td>
                      <td>
                        <span className="badge rounded-pill bg-primary-subtle text-primary border border-primary-subtle px-2 py-1 small">
                          {log.action}
                        </span>
                      </td>
                      <td>
                        <div className="d-flex align-items-center gap-1">
                          <span className="fw-semibold text-secondary small">{log.targetType}</span>
                          {log.targetId && (
                            <span className="badge bg-secondary-subtle text-secondary-emphasis font-monospace px-1.5 py-0.5" style={{ fontSize: '10px' }}>
                              ID: {log.targetId}
                            </span>
                          )}
                        </div>
                      </td>
                      <td style={{ paddingRight: '20px' }}>
                        <span className="text-muted small text-wrap-break-word">
                          {log.detail || '-'}
                        </span>
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </div>
      </div>
    </AdminLayout>
  )
}
