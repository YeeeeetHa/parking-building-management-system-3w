import { useCallback, useEffect, useMemo, useState } from 'react'
import { requestJson } from './adminApi'
import { AdminLayout } from './adminShared'
import PageHeader from '../../components/PageHeader'

type RevenueAdjustment = {
  adjustmentId: number
  exceptionId: number
  bookingId: number | null
  paymentId: number | null
  adjustmentType: string
  amount: number
  status: string
  reference: string
  createdAt: string
  updatedAt: string
}

export default function AdminRevenueAdjustmentLogPage() {
  const [adjustments, setAdjustments] = useState<RevenueAdjustment[]>([])
  const [search, setSearch] = useState('')
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  const fetchAdjustments = useCallback(async () => {
    setLoading(true)
    try {
      const data = await requestJson<RevenueAdjustment[]>('/api/v1/admin/revenue-adjustments')
      setAdjustments(Array.isArray(data) ? data : [])
      setError('')
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not retrieve revenue adjustments.')
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    fetchAdjustments()
  }, [fetchAdjustments])

  const filteredAdjustments = useMemo(() => {
    const query = search.trim().toLowerCase()
    if (!query) return adjustments
    return adjustments.filter((adj) =>
      [
        adj.adjustmentType,
        adj.status,
        adj.reference,
        String(adj.bookingId || ''),
        String(adj.paymentId || ''),
        String(adj.exceptionId || ''),
      ].some((val) => String(val || '').toLowerCase().includes(query))
    )
  }, [search, adjustments])

  return (
    <AdminLayout>
      <div className="admin-page">
        <PageHeader title="Revenue Adjustment Logs" description="Track financial corrections, exception adjustments, and manual status overrides." />

        <div className="admin-toolbar animate__animated animate__fadeIn" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '20px', gap: '15px' }}>
          <div className="search-bar flex-grow-1" style={{ maxWidth: '400px' }}>
            <div className="input-group">
              <span className="input-group-text bg-white border-end-0"><i className="bi bi-search text-muted"></i></span>
              <input
                type="text"
                className="form-control border-start-0 ps-0"
                placeholder="Search by status, type, reference..."
                value={search}
                onChange={(e) => setSearch(e.target.value)}
              />
            </div>
          </div>
          <button className="btn btn-outline-primary d-flex align-items-center gap-2 px-3" onClick={fetchAdjustments} disabled={loading}>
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
                  <th style={{ width: '120px' }}>Type</th>
                  <th style={{ width: '150px' }}>Amount</th>
                  <th style={{ width: '120px' }}>Status</th>
                  <th style={{ width: '180px' }}>Relations</th>
                  <th style={{ paddingRight: '20px' }}>Reference</th>
                </tr>
              </thead>
              <tbody>
                {loading ? (
                  <tr>
                    <td colSpan={7} className="text-center py-5 text-muted">
                      <div className="spinner-border spinner-border-sm me-2 text-primary" role="status"></div>
                      Loading adjustments...
                    </td>
                  </tr>
                ) : filteredAdjustments.length === 0 ? (
                  <tr>
                    <td colSpan={7} className="text-center py-5 text-muted">
                      No revenue adjustments found.
                    </td>
                  </tr>
                ) : (
                  filteredAdjustments.map((adj) => (
                    <tr key={adj.adjustmentId}>
                      <td className="text-muted fw-bold" style={{ paddingLeft: '20px' }}>#{adj.adjustmentId}</td>
                      <td>
                        <span className="text-dark small">
                          {adj.createdAt}
                        </span>
                      </td>
                      <td>
                        <span className={`badge rounded-pill px-2.5 py-1 small fw-semibold ${
                          adj.adjustmentType?.toLowerCase() === 'credit'
                            ? 'bg-success-subtle text-success border border-success-subtle'
                            : 'bg-warning-subtle text-warning border border-warning-subtle'
                        }`}>
                          {adj.adjustmentType}
                        </span>
                      </td>
                      <td className="fw-bold">
                        <span className={adj.adjustmentType?.toLowerCase() === 'credit' ? 'text-success' : 'text-danger'}>
                          {adj.adjustmentType?.toLowerCase() === 'credit' ? '+' : '-'}
                          {adj.amount?.toLocaleString('vi-VN', { style: 'currency', currency: 'VND' })}
                        </span>
                      </td>
                      <td>
                        <span className={`badge rounded px-2 py-0.5 small ${
                          adj.status?.toLowerCase() === 'posted'
                            ? 'bg-success'
                            : adj.status?.toLowerCase() === 'pending'
                            ? 'bg-warning text-dark'
                            : 'bg-secondary'
                        }`}>
                          {adj.status}
                        </span>
                      </td>
                      <td>
                        <div className="d-flex flex-column gap-1 small text-secondary">
                          {adj.bookingId && (
                            <span>
                              Booking: <span className="text-dark fw-semibold">#{adj.bookingId}</span>
                            </span>
                          )}
                          {adj.paymentId && (
                            <span>
                              Payment: <span className="text-dark fw-semibold">#{adj.paymentId}</span>
                            </span>
                          )}
                          {adj.exceptionId && (
                            <span>
                              Exception: <span className="text-dark fw-semibold">#{adj.exceptionId}</span>
                            </span>
                          )}
                        </div>
                      </td>
                      <td style={{ paddingRight: '20px' }}>
                        <span className="text-muted small text-wrap-break-word">
                          {adj.reference || '-'}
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
