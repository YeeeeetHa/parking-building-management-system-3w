import { useCallback, useEffect, useMemo, useState } from 'react'
import { requestJson } from './adminApi'
import { AdminLayout } from './adminShared'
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

  const uniqueActions = useMemo(() => {
    const actions = new Set<string>()
    logs.forEach((log) => {
      if (log.action) actions.add(log.action)
    })
    return Array.from(actions).sort()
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
        const staffCombined = `${log.staffName || ''} ${log.staffEmail || ''}`.toLowerCase()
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
        if (startDate && logDateStr && logDateStr < startDate) return false
        if (endDate && logDateStr && logDateStr > endDate) return false
      }

      return true
    })
  }, [logs, nameQuery, targetQuery, detailQuery, actionFilter, startDate, endDate])

  const hasActiveFilters = Boolean(
    nameQuery || targetQuery || detailQuery || actionFilter !== 'ALL' || startDate || endDate
  )

  const clearFilters = () => {
    setNameQuery('')
    setTargetQuery('')
    setDetailQuery('')
    setActionFilter('ALL')
    setStartDate('')
    setEndDate('')
  }

  return (
    <AdminLayout>
      <div className="admin-page">
        <PageHeader
          title="System Audit Logs"
          description="Review security events and administrative actions performed by staff."
        />

        {/* Multi-field Filter Bar */}
        <div className="card shadow-sm border-0 mb-4 animate__animated animate__fadeIn" style={{ borderRadius: '12px', background: '#fff' }}>
          <div className="card-body p-3">
            <div className="row g-2 align-items-end">
              {/* Staff Name / Email search */}
              <div className="col-12 col-md-4 col-xl-2">
                <label className="form-label text-muted fw-bold small mb-1" style={{ fontSize: '0.72rem', letterSpacing: '0.03em' }}>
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

              {/* Action Dropdown */}
              <div className="col-12 col-md-4 col-xl-2">
                <label className="form-label text-muted fw-bold small mb-1" style={{ fontSize: '0.72rem', letterSpacing: '0.03em' }}>
                  ACTION
                </label>
                <select
                  className="form-select form-select-sm"
                  value={actionFilter}
                  onChange={(e) => setActionFilter(e.target.value)}
                >
                  <option value="ALL">All actions</option>
                  {uniqueActions.map((act) => (
                    <option key={act} value={act}>
                      {act}
                    </option>
                  ))}
                </select>
              </div>

              {/* Target Entity search */}
              <div className="col-12 col-md-4 col-xl-2">
                <label className="form-label text-muted fw-bold small mb-1" style={{ fontSize: '0.72rem', letterSpacing: '0.03em' }}>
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
              <div className="col-12 col-md-4 col-xl-2">
                <label className="form-label text-muted fw-bold small mb-1" style={{ fontSize: '0.72rem', letterSpacing: '0.03em' }}>
                  DETAILS
                </label>
                <div className="input-group input-group-sm">
                  <span className="input-group-text bg-light border-end-0"><i className="bi bi-card-text text-muted" /></span>
                  <input
                    type="text"
                    className="form-control border-start-0"
                    placeholder="Search detail content..."
                    value={detailQuery}
                    onChange={(e) => setDetailQuery(e.target.value)}
                  />
                </div>
              </div>

              {/* Date Filters */}
              <div className="col-6 col-md-2 col-xl-1">
                <label className="form-label text-muted fw-bold small mb-1" style={{ fontSize: '0.72rem', letterSpacing: '0.03em' }}>
                  FROM
                </label>
                <input
                  type="date"
                  className="form-control form-control-sm"
                  value={startDate}
                  onChange={(e) => setStartDate(e.target.value)}
                />
              </div>

              <div className="col-6 col-md-2 col-xl-1">
                <label className="form-label text-muted fw-bold small mb-1" style={{ fontSize: '0.72rem', letterSpacing: '0.03em' }}>
                  TO
                </label>
                <input
                  type="date"
                  className="form-control form-control-sm"
                  value={endDate}
                  onChange={(e) => setEndDate(e.target.value)}
                />
              </div>

              {/* Action Buttons */}
              <div className="col-12 col-xl-2 d-flex gap-2 justify-content-end">
                {hasActiveFilters && (
                  <button
                    type="button"
                    className="btn btn-sm btn-light border d-flex align-items-center gap-1"
                    onClick={clearFilters}
                    title="Clear all filters"
                  >
                    <i className="bi bi-x-circle" /> Reset
                  </button>
                )}
                <button
                  type="button"
                  className="btn btn-sm btn-outline-primary d-flex align-items-center gap-1"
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
            <table className="table table-hover align-middle mb-0">
              <thead className="table-light text-secondary">
                <tr>
                  <th style={{ width: '175px', paddingLeft: '20px', whiteSpace: 'nowrap' }}>Timestamp</th>
                  <th style={{ width: '200px' }}>Staff Actor</th>
                  <th style={{ width: '170px' }}>Action</th>
                  <th style={{ width: '160px' }}>Target Entity</th>
                  <th style={{ paddingRight: '20px' }}>Details</th>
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
                ) : filteredLogs.length === 0 ? (
                  <tr>
                    <td colSpan={5} className="text-center py-5 text-muted">
                      No audit log entries found matching criteria.
                    </td>
                  </tr>
                ) : (
                  filteredLogs.map((log) => (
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
