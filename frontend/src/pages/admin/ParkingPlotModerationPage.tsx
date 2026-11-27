import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { ENDPOINTS } from '../../api/endpoints'
import { apiUrl, formatDate, requestJson } from './adminApi'
import { AdminPagination, Alert, Modal, ModalFooter, ModalHeader } from './adminShared'
import { formatVnd, type AdminPlotSummary } from '../../types/parkingPlot'

interface AdminPlotListResponse {
  success: boolean
  content: AdminPlotSummary[]
  page: number
  size: number
  totalElements: number
}

function plotStatusClass(status: string) {
  switch (status?.toUpperCase()) {
    case 'PUBLISHED':
      return 'badge bg-success-subtle text-success'
    case 'PAUSED':
      return 'badge bg-warning-subtle text-warning-emphasis'
    case 'SUSPENDED':
      return 'badge bg-danger-subtle text-danger'
    case 'DRAFT':
      return 'badge bg-secondary-subtle text-secondary'
    default:
      return 'badge bg-dark-subtle text-dark'
  }
}

export default function ParkingPlotModerationPage() {
  const [plots, setPlots] = useState<AdminPlotSummary[]>([])
  const [statusFilter, setStatusFilter] = useState('ALL')
  const [cityFilter, setCityFilter] = useState('')
  const [q, setQ] = useState('')
  const [debouncedQ, setDebouncedQ] = useState('')
  const [page, setPage] = useState(1)
  const [pageSize, setPageSize] = useState(20)
  const [totalElements, setTotalElements] = useState(0)
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState(false)
  const [alert, setAlert] = useState<{ message: string; type: 'danger' | 'success' }>({
    message: '',
    type: 'success',
  })

  const [detailPlot, setDetailPlot] = useState<AdminPlotSummary | null>(null)
  const [modModal, setModModal] = useState<{
    plot: AdminPlotSummary
    action: 'SUSPEND' | 'RESTORE'
    moderationNote: string
  } | null>(null)

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setDebouncedQ(q.trim())
      setPage(1)
    }, 300)
    return () => window.clearTimeout(timer)
  }, [q])

  const loadPlots = useCallback(async () => {
    setLoading(true)
    try {
      const params = new URLSearchParams({
        page: String(page - 1),
        size: String(pageSize),
      })
      if (statusFilter !== 'ALL') params.set('status', statusFilter)
      if (cityFilter.trim()) params.set('city', cityFilter.trim())
      if (debouncedQ) params.set('q', debouncedQ)

      const res = await requestJson<AdminPlotListResponse>(
        `${ENDPOINTS.admin.parkingPlots.list}?${params.toString()}`
      )
      setPlots(Array.isArray(res.content) ? res.content : [])
      setTotalElements(res.totalElements || 0)
    } catch (err: any) {
      setAlert({ message: err?.message || 'Unable to load parking plots.', type: 'danger' })
    } finally {
      setLoading(false)
    }
  }, [statusFilter, cityFilter, debouncedQ, page, pageSize])

  useEffect(() => {
    void loadPlots()
  }, [loadPlots])

  const handleModerateSubmit = async (e: FormEvent) => {
    e.preventDefault()
    if (!modModal) return
    const trimmedNote = modModal.moderationNote.trim()
    if (!trimmedNote) {
      setAlert({
        message: 'A moderation note is mandatory for both SUSPEND and RESTORE.',
        type: 'danger',
      })
      return
    }
    if (modModal.action === 'SUSPEND' && trimmedNote.length < 5) {
      setAlert({
        message: 'Suspension note must be at least 5 characters.',
        type: 'danger',
      })
      return
    }

    setBusy(true)
    try {
      await requestJson(ENDPOINTS.admin.parkingPlots.moderate(modModal.plot.plotId), {
        method: 'PATCH',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          action: modModal.action,
          moderationNote: trimmedNote,
        }),
      })
      setAlert({
        message: `Parking plot "${modModal.plot.name}" ${
          modModal.action === 'SUSPEND' ? 'suspended' : 'restored'
        }.`,
        type: 'success',
      })
      setModModal(null)
      await loadPlots()
    } catch (err: any) {
      setAlert({ message: err?.message || 'Moderation failed.', type: 'danger' })
    } finally {
      setBusy(false)
    }
  }

  const totalPages = Math.max(1, Math.ceil(totalElements / pageSize))

  return (
    <>
      <header className="sp-page-header">
        <div>
          <h1>Parking Plot Moderation</h1>
          <p>Audit owner-submitted parking locations and suspend or restore map visibility.</p>
        </div>
      </header>

      <Alert message={alert.message} type={alert.type} />

      <div className="sp-card mb-3">
        <div className="row g-2 align-items-end">
          <div className="col-md-5">
            <label className="form-label small fw-semibold">Search Plot / Address</label>
            <input
              type="text"
              className="form-control form-control-sm"
              placeholder="Plot name, street, district..."
              value={q}
              onChange={(e) => setQ(e.target.value)}
            />
          </div>
          <div className="col-md-3">
            <label className="form-label small fw-semibold">City</label>
            <input
              type="text"
              className="form-control form-control-sm"
              placeholder="e.g. Ho Chi Minh City"
              value={cityFilter}
              onChange={(e) => {
                setCityFilter(e.target.value)
                setPage(1)
              }}
            />
          </div>
          <div className="col-md-4">
            <label className="form-label small fw-semibold">Plot Status</label>
            <select
              className="form-select form-select-sm"
              value={statusFilter}
              onChange={(e) => {
                setStatusFilter(e.target.value)
                setPage(1)
              }}
            >
              <option value="ALL">All Statuses</option>
              <option value="PUBLISHED">Published</option>
              <option value="PAUSED">Paused</option>
              <option value="DRAFT">Draft</option>
              <option value="SUSPENDED">Suspended</option>
              <option value="ARCHIVED">Archived</option>
            </select>
          </div>
        </div>
      </div>

      <div className="sp-card p-0 overflow-hidden">
        <div className="table-responsive">
          <table className="table table-hover align-middle mb-0">
            <thead className="table-light small text-uppercase text-muted">
              <tr>
                <th className="ps-3 py-3">Plot</th>
                <th className="py-3">Owner</th>
                <th className="py-3">Location</th>
                <th className="py-3">Status</th>
                <th className="py-3">Moderation Note</th>
                <th className="pe-3 py-3 text-end">Actions</th>
              </tr>
            </thead>
            <tbody>
              {loading ? (
                <tr>
                  <td colSpan={6} className="text-center py-4 text-muted">
                    Loading parking plots...
                  </td>
                </tr>
              ) : plots.length === 0 ? (
                <tr>
                  <td colSpan={6} className="text-center py-4 text-muted">
                    No matching parking plots found.
                  </td>
                </tr>
              ) : (
                plots.map((plot) => (
                  <tr key={plot.plotId}>
                    <td className="ps-3">
                      <div className="fw-bold">{plot.name}</div>
                      <div className="small text-muted">
                        #{plot.plotId} · {plot.isOpen24h ? '24/7' : plot.operatingHours}
                      </div>
                    </td>
                    <td>
                      <div className="fw-semibold small">{plot.ownerBusinessName || plot.ownerName}</div>
                      <div className="small text-muted">{plot.ownerEmail}</div>
                    </td>
                    <td className="small">
                      <div>{plot.addressLine}</div>
                      <div className="text-muted">
                        {[plot.wardDistrict, plot.city].filter(Boolean).join(', ')}
                      </div>
                    </td>
                    <td>
                      <span className={plotStatusClass(plot.status)}>{plot.status}</span>
                    </td>
                    <td className="small text-muted" style={{ maxWidth: 260 }}>
                      {plot.moderationNote ? (
                        <div>
                          <div className="text-truncate" title={plot.moderationNote}>
                            {plot.moderationNote}
                          </div>
                          {plot.moderatedByName && (
                            <div style={{ fontSize: '0.72rem' }}>By {plot.moderatedByName}</div>
                          )}
                        </div>
                      ) : (
                        '—'
                      )}
                    </td>
                    <td className="pe-3 text-end text-nowrap">
                      <button
                        type="button"
                        className="btn btn-sm btn-outline-secondary me-1"
                        onClick={() => setDetailPlot(plot)}
                      >
                        Inspect
                      </button>
                      {plot.status === 'PUBLISHED' && (
                        <Link
                          to={`/map?plotId=${plot.plotId}`}
                          className="btn btn-sm btn-outline-success me-1"
                        >
                          Map
                        </Link>
                      )}
                      {plot.status === 'SUSPENDED' ? (
                        <button
                          type="button"
                          className="btn btn-sm btn-success"
                          onClick={() =>
                            setModModal({ plot, action: 'RESTORE', moderationNote: '' })
                          }
                        >
                          Restore
                        </button>
                      ) : plot.status !== 'ARCHIVED' ? (
                        <button
                          type="button"
                          className="btn btn-sm btn-outline-danger"
                          onClick={() =>
                            setModModal({ plot, action: 'SUSPEND', moderationNote: '' })
                          }
                        >
                          Suspend
                        </button>
                      ) : null}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        <div className="p-3 border-top">
          <AdminPagination
            page={page}
            pageSize={pageSize}
            total={totalElements}
            totalPages={totalPages}
            onPageChange={setPage}
            onPageSizeChange={(next) => {
              setPageSize(next)
              setPage(1)
            }}
            summaryLabel="plots"
          />
        </div>
      </div>

      {/* Inspect Modal */}
      {detailPlot && (
        <Modal size="lg" onClose={() => setDetailPlot(null)}>
          <ModalHeader title={detailPlot.name} close={() => setDetailPlot(null)} />
          <div className="modal-body p-4 small" style={{ maxHeight: '72vh', overflowY: 'auto' }}>
            <div className="row g-3 mb-3">
              <div className="col-md-6">
                <div><strong>Status:</strong> {detailPlot.status}</div>
                <div><strong>Address:</strong> {[detailPlot.addressLine, detailPlot.wardDistrict, detailPlot.city].filter(Boolean).join(', ')}</div>
                <div><strong>Coordinates:</strong> {detailPlot.latitude}, {detailPlot.longitude}</div>
                <div><strong>Updated:</strong> {formatDate(detailPlot.updatedAt || '')}</div>
              </div>
              <div className="col-md-6">
                <div><strong>Owner:</strong> {detailPlot.ownerName} ({detailPlot.ownerEmail})</div>
                <div><strong>Business:</strong> {detailPlot.ownerBusinessName || '—'}</div>
                <div><strong>Owner Status:</strong> {detailPlot.ownerStatus}</div>
                <div><strong>Capacity:</strong> {detailPlot.totalCapacity ?? '—'}</div>
              </div>
            </div>

            {detailPlot.moderationNote && (
              <div className="alert alert-warning py-2">
                <strong>Latest Moderation Note:</strong> {detailPlot.moderationNote}
              </div>
            )}

            <h6 className="fw-bold mt-3 mb-2">Vehicle Fee Rules</h6>
            <div className="table-responsive mb-3">
              <table className="table table-sm table-bordered mb-0">
                <thead>
                  <tr>
                    <th>Vehicle</th>
                    <th>Model</th>
                    <th>Base Fee</th>
                    <th>Daily Cap</th>
                  </tr>
                </thead>
                <tbody>
                  {(detailPlot.vehicleFees || []).map((vf, idx) => (
                    <tr key={vf.plotFeeId ?? idx}>
                      <td>{vf.vehicleTypeName || vf.vehicleTypeId}</td>
                      <td>{vf.pricingModel}</td>
                      <td>{formatVnd(vf.baseFee)}</td>
                      <td>{vf.dailyMaxFee ? formatVnd(vf.dailyMaxFee) : '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {detailPlot.photos?.length > 0 && (
              <>
                <h6 className="fw-bold mb-2">Photos</h6>
                <div className="d-flex flex-wrap gap-2">
                  {detailPlot.photos.map((p) => (
                    <img
                      key={p.photoId}
                      src={apiUrl(p.filePath)}
                      alt={p.fileName}
                      className="rounded border"
                      style={{ width: 120, height: 84, objectFit: 'cover' }}
                    />
                  ))}
                </div>
              </>
            )}
          </div>
        </Modal>
      )}

      {/* Moderation Action Modal */}
      {modModal && (
        <Modal onClose={() => setModModal(null)}>
          <ModalHeader
            title={`${modModal.action === 'SUSPEND' ? 'Suspend' : 'Restore'} "${modModal.plot.name}"`}
            close={() => setModModal(null)}
          />
          <form onSubmit={handleModerateSubmit}>
            <div className="modal-body p-4">
              <p className="small text-muted">
                {modModal.action === 'SUSPEND'
                  ? 'Suspending removes this plot from the public map and notifies the owner.'
                  : 'Restoring moves this plot from SUSPENDED to PAUSED so the owner can review and publish it again.'}
              </p>
              <label className="form-label fw-semibold">
                Moderation Note <span className="text-danger">*</span>
              </label>
              <textarea
                rows={4}
                required
                maxLength={1000}
                className="form-control"
                placeholder={
                  modModal.action === 'SUSPEND'
                    ? 'Explain the policy or accuracy issue (at least 5 characters)...'
                    : 'Explain why the plot is cleared to be restored...'
                }
                value={modModal.moderationNote}
                onChange={(e) =>
                  setModModal({ ...modModal, moderationNote: e.target.value })
                }
              />
              <div className="form-text">{modModal.moderationNote.length}/1000 characters</div>
            </div>
            <ModalFooter
              busy={busy}
              close={() => setModModal(null)}
              label={modModal.action === 'SUSPEND' ? 'Confirm Suspend' : 'Confirm Restore'}
            />
          </form>
        </Modal>
      )}
    </>
  )
}
