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
  const [search, setSearch] = useState('')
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

  const filteredLogs = useMemo(() => {
    const query = search.trim().toLowerCase()
    if (!query) return logs
    return logs.filter((log) =>
      [
        log.action,
        log.targetType,
        log.targetId,
        log.detail,
        log.staffName,
        log.staffEmail,
      ].some((val) => String(val || '').toLowerCase().includes(query))
    )
  }, [search, logs])

  return (
    <AdminLayout>
      <div className="admin-page">
        <PageHeader title="System Audit Logs" description="Review security events and administrative actions performed by staff." />

        <div className="admin-toolbar animate__animated animate__fadeIn" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '20px', gap: '15px' }}>
          <div className="search-bar flex-grow-1" style={{ maxWidth: '400px' }}>
            <div className="input-group">
              <span className="input-group-text bg-white border-end-0"><i className="bi bi-search text-muted"></i></span>
              <input
                type="text"
                className="form-control border-start-0 ps-0"
                placeholder="Search by action, staff, target..."
                value={search}
                onChange={(e) => setSearch(e.target.value)}
              />
            </div>
          </div>
          <button className="btn btn-outline-primary d-flex align-items-center gap-2 px-3" onClick={fetchLogs} disabled={loading}>
            <i className={`bi bi-arrow-clockwise ${loading ? 'spin' : ''}`}></i> Refresh
          </button>
        </div>

        {error && (
          <div className="alert alert-danger animate__animated animate__shakeX" role="alert">
            <i className="bi bi-exclamation-triangle-fill me-2"></i>
            {error}
          </div>
        )}

        <div className="card shadow-sm border-0 animate__animated animate__fadeInUp" style={{ borderRadius: '12px', overflow: 'hidden' }}>
          <div className="table-responsive" style={{ maxHeight: '70vh' }}>
            <table className="table table-hover align-middle mb-0">
              <thead className="table-light text-secondary">
                <tr>
                  <th style={{ width: '80px', paddingLeft: '20px' }}>ID</th>
                  <th style={{ width: '180px' }}>Timestamp</th>
                  <th style={{ width: '180px' }}>Staff Actor</th>
                  <th style={{ width: '180px' }}>Action</th>
                  <th style={{ width: '160px' }}>Target Entity</th>
                  <th style={{ paddingRight: '20px' }}>Details</th>
                </tr>
              </thead>
              <tbody>
                {loading ? (
                  <tr>
                    <td colSpan={6} className="text-center py-5 text-muted">
                      <div className="spinner-border spinner-border-sm me-2 text-primary" role="status"></div>
                      Loading audit logs...
                    </td>
                  </tr>
                ) : filteredLogs.length === 0 ? (
                  <tr>
                    <td colSpan={6} className="text-center py-5 text-muted">
                      No audit log entries found.
                    </td>
                  </tr>
                ) : (
                  filteredLogs.map((log) => (
                    <tr key={log.auditId}>
                      <td className="text-muted fw-bold" style={{ paddingLeft: '20px' }}>#{log.auditId}</td>
                      <td>
                        <span className="text-dark small">
                          {log.createdAt}
                        </span>
                      </td>
                      <td>
                        <div className="d-flex flex-column">
                          <span className="fw-semibold text-dark small">{log.staffName || 'System'}</span>
                          {log.staffEmail && (
                            <span className="text-muted text-truncate" style={{ fontSize: '11px', maxWidth: '160px' }} title={log.staffEmail}>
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
