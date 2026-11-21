import { useCallback, useEffect, useState } from 'react'
import { formatDate, requestJson, apiUrl } from './adminApi'
import { ENDPOINTS } from '../../api/endpoints'
import { AdminPagination, Alert, Modal, AttachmentLightbox } from './adminShared'

type VehicleOwner = {
  customerId: number
  name: string
  email: string
}

type OwnershipHistoryItem = {
  historyId: number
  oldOwnerName: string
  newOwnerName: string
  changedAt: string
  notes: string
}

type VehicleRecord = {
  vehicleId: number
  licensePlate: string
  vehicleTypeId: number
  vehicleTypeName: string
  model: string
  color: string
  registrationCard?: string
  createdAt: string
  owner: VehicleOwner | null
  history: OwnershipHistoryItem[]
}

type VehicleDirectoryStats = {
  total: number
  cars: number
  motorbikes: number
  disputed: number
}

type VehicleListResponse = {
  success: boolean
  vehicles?: VehicleRecord[]
  page?: number
  pageSize?: number
  total?: number
  totalPages?: number
  stats?: VehicleDirectoryStats
  vehicleTypes?: string[]
  message?: string
}

type AlertState = {
  message: string
  type: 'danger' | 'success'
}

const VEHICLES_API = ENDPOINTS.vehicles.root
const VEHICLE_PAGE_SIZE_OPTIONS = [10, 25, 50]
const SEARCH_DEBOUNCE_MS = 300
const EMPTY_STATS: VehicleDirectoryStats = { total: 0, cars: 0, motorbikes: 0, disputed: 0 }

function isAbortError(error: unknown) {
  return (
    (error instanceof DOMException && error.name === 'AbortError')
    || (error instanceof Error && error.name === 'AbortError')
  )
}

export default function AdminVehiclesPage() {
  const [vehicles, setVehicles] = useState<VehicleRecord[]>([])
  const [loading, setLoading] = useState(true)
  const [alert, setAlert] = useState<AlertState>({ message: '', type: 'success' })
  const [previewFile, setPreviewFile] = useState<{ fileName: string, filePath: string, fileType: string } | null>(null)

  const [searchQuery, setSearchQuery] = useState('')
  const [debouncedSearch, setDebouncedSearch] = useState('')
  const [typeFilter, setTypeFilter] = useState('all')
  const [ownerFilter, setOwnerFilter] = useState('all')
  const [startDate, setStartDate] = useState('')
  const [endDate, setEndDate] = useState('')
  const [page, setPage] = useState(1)
  const [pageSize, setPageSize] = useState(10)
  const [total, setTotal] = useState(0)
  const [totalPages, setTotalPages] = useState(0)
  const [stats, setStats] = useState<VehicleDirectoryStats>(EMPTY_STATS)
  const [vehicleTypes, setVehicleTypes] = useState<string[]>([])

  const hasActiveFilters = Boolean(
    searchQuery ||
    typeFilter !== 'all' ||
    ownerFilter !== 'all' ||
    startDate ||
    endDate
  )

  const resetFilters = () => {
    setSearchQuery('')
    setTypeFilter('all')
    setOwnerFilter('all')
    setStartDate('')
    setEndDate('')
  }

  const [selectedVehicle, setSelectedVehicle] = useState<VehicleRecord | null>(null)
  const [historyModalOpen, setHistoryModalOpen] = useState(false)

  const loadVehicles = useCallback(async (silent = false, signal?: AbortSignal) => {
    if (!silent) setLoading(true)
    try {
      const params = new URLSearchParams()
      params.set('page', String(page))
      params.set('pageSize', String(pageSize))
      const query = debouncedSearch.trim()
      if (query) params.set('q', query)
      if (typeFilter && typeFilter !== 'all') params.set('vehicleType', typeFilter)
      if (ownerFilter && ownerFilter !== 'all') params.set('ownership', ownerFilter)
      if (startDate) params.set('startDate', startDate)
      if (endDate) params.set('endDate', endDate)

      const data = await requestJson<VehicleListResponse>(`${VEHICLES_API}?${params.toString()}`, {
        method: 'GET',
        signal,
      })
      if (signal?.aborted) return
      if (data?.success && Array.isArray(data.vehicles)) {
        setVehicles(data.vehicles)
        const nextTotal = typeof data.total === 'number' ? data.total : data.vehicles.length
        setTotal(nextTotal)
        setTotalPages(typeof data.totalPages === 'number' ? data.totalPages : 0)
        if (data.stats) setStats(data.stats)
        if (Array.isArray(data.vehicleTypes)) setVehicleTypes(data.vehicleTypes)
        if (data.vehicles.length === 0 && page > 1 && nextTotal > 0) {
          setPage((current) => Math.max(1, current - 1))
        } else if (typeof data.page === 'number' && data.page !== page) {
          setPage(data.page)
        }
      } else {
        setAlert({ message: data?.message || 'Failed to retrieve vehicles list.', type: 'danger' })
      }
    } catch (err) {
      if (isAbortError(err) || signal?.aborted) return
      setAlert({ message: err instanceof Error ? err.message : 'Error fetching vehicles directory.', type: 'danger' })
    } finally {
      if (!signal?.aborted && !silent) setLoading(false)
    }
  }, [page, pageSize, debouncedSearch, typeFilter, ownerFilter, startDate, endDate])

  useEffect(() => {
    const timer = window.setTimeout(() => setDebouncedSearch(searchQuery), SEARCH_DEBOUNCE_MS)
    return () => window.clearTimeout(timer)
  }, [searchQuery])

  useEffect(() => {
    setPage(1)
  }, [debouncedSearch, typeFilter, ownerFilter, startDate, endDate, pageSize])

  useEffect(() => {
    const controller = new AbortController()
    void loadVehicles(false, controller.signal)
    return () => controller.abort()
  }, [loadVehicles])

  const openHistoryModal = (vehicle: VehicleRecord) => {
    setSelectedVehicle(vehicle)
    setHistoryModalOpen(true)
  }

  return (
    <>
      <div className="container-fluid px-0 pb-4 sp-vehicles-page">
        {/* Header */}
        <div className="sp-account-safe-header mb-4">
          <div>
            <h1 className="h3 mb-1 fw-bold text-dark">Registered Vehicles Directory</h1>
            <p className="text-muted small mb-0">
              View and audit all registered customer vehicles, current owner details, and historical ownership disputes/transfers.
            </p>
          </div>
        </div>

        {/* Alerts */}
        {alert.message && (
          <Alert message={alert.message} type={alert.type} onClose={() => setAlert({ message: '', type: 'success' })} />
        )}

        {/* Stats Cards */}
        <div className="row g-3 mb-4">
          <div className="col-12 col-sm-6 col-md-3">
            <div className="card border-0 shadow-sm rounded-4 p-3 h-100 bg-white">
              <div className="d-flex align-items-center gap-3">
                <div className="rounded-circle bg-primary bg-opacity-10 p-3 text-primary d-flex align-items-center justify-content-center" style={{ width: '50px', height: '50px' }}>
                  <i className="bi bi-car-front-fill fs-4"></i>
                </div>
                <div>
                  <h6 className="text-muted small mb-1 fw-semibold">Total Vehicles</h6>
                  <h4 className="mb-0 fw-bold text-dark">{stats.total}</h4>
                </div>
              </div>
            </div>
          </div>
          <div className="col-12 col-sm-6 col-md-3">
            <div className="card border-0 shadow-sm rounded-4 p-3 h-100 bg-white">
              <div className="d-flex align-items-center gap-3">
                <div className="rounded-circle bg-success bg-opacity-10 p-3 text-success d-flex align-items-center justify-content-center" style={{ width: '50px', height: '50px' }}>
                  <i className="bi bi-truck fs-4"></i>
                </div>
                <div>
                  <h6 className="text-muted small mb-1 fw-semibold">Cars</h6>
                  <h4 className="mb-0 fw-bold text-dark">{stats.cars}</h4>
                </div>
              </div>
            </div>
          </div>
          <div className="col-12 col-sm-6 col-md-3">
            <div className="card border-0 shadow-sm rounded-4 p-3 h-100 bg-white">
              <div className="d-flex align-items-center gap-3">
                <div className="rounded-circle bg-info bg-opacity-10 p-3 text-info d-flex align-items-center justify-content-center" style={{ width: '50px', height: '50px' }}>
                  <i className="bi bi-bicycle fs-4"></i>
                </div>
                <div>
                  <h6 className="text-muted small mb-1 fw-semibold">Motorbikes</h6>
                  <h4 className="mb-0 fw-bold text-dark">{stats.motorbikes}</h4>
                </div>
              </div>
            </div>
          </div>
          <div className="col-12 col-sm-6 col-md-3">
            <div className="card border-0 shadow-sm rounded-4 p-3 h-100 bg-white">
              <div className="d-flex align-items-center gap-3">
                <div className="rounded-circle bg-danger bg-opacity-10 p-3 text-danger d-flex align-items-center justify-content-center" style={{ width: '50px', height: '50px' }}>
                  <i className="bi bi-arrow-left-right fs-4"></i>
                </div>
                <div>
                  <h6 className="text-muted small mb-1 fw-semibold">Ownership Transfers</h6>
                  <h4 className="mb-0 fw-bold text-dark">{stats.disputed}</h4>
                </div>
              </div>
            </div>
          </div>
        </div>

        {/* Filters Panel */}
        <div className="card border-0 shadow-sm rounded-4 p-3 mb-4 bg-white">
          <div className="row g-3 mb-3">
            <div className="col-12 col-md-6">
              <label className="form-label text-muted small fw-semibold">Search Vehicles / Owners</label>
              <div className="input-group">
                <span className="input-group-text bg-light border-0 text-muted"><i className="bi bi-search"></i></span>
                <input
                  type="text"
                  className="form-control bg-light border-0"
                  placeholder="Search plate, owner name, email..."
                  value={searchQuery}
                  onChange={(e) => setSearchQuery(e.target.value)}
                />
              </div>
            </div>
            <div className="col-6 col-md-3">
              <label className="form-label text-muted small fw-semibold">Vehicle Type</label>
              <select
                className="form-select bg-light border-0"
                value={typeFilter}
                onChange={(e) => setTypeFilter(e.target.value)}
              >
                <option value="all">All Types</option>
                {vehicleTypes.map(t => (
                  <option key={t} value={t}>{t}</option>
                ))}
              </select>
            </div>
            <div className="col-6 col-md-3">
              <label className="form-label text-muted small fw-semibold">Ownership Filter</label>
              <select
                className="form-select bg-light border-0"
                value={ownerFilter}
                onChange={(e) => setOwnerFilter(e.target.value)}
              >
                <option value="all">All Ownerships</option>
                <option value="owned">Registered Owner Only</option>
                <option value="unowned">Unowned / Walk-in</option>
                <option value="history">Has Transfer History</option>
              </select>
            </div>
          </div>

          {/* Row 2: Date Filters & Action Controls */}
          <div
            style={{
              display: 'grid',
              gridTemplateColumns: 'minmax(280px, 1.8fr) 1fr auto',
              gap: '8px',
              alignItems: 'end',
            }}
          >
            <div>
              <label className="text-muted small fw-bold mb-1 d-block" style={{ fontSize: '0.7rem', letterSpacing: '0.5px' }}>
                REGISTERED AT
              </label>
              <div className="d-flex align-items-center gap-1">
                <input
                  type="date"
                  className="form-control form-control-sm"
                  value={startDate}
                  onChange={e => setStartDate(e.target.value)}
                  style={{ fontSize: '0.8rem' }}
                  title="Vehicle registration start date"
                />
                <span className="text-muted small fw-bold px-1" style={{ fontSize: '0.75rem' }}>→</span>
                <input
                  type="date"
                  className="form-control form-control-sm"
                  value={endDate}
                  onChange={e => setEndDate(e.target.value)}
                  style={{ fontSize: '0.8rem' }}
                  title="Vehicle registration end date"
                />
              </div>
            </div>
            <div />
            <div className="d-flex flex-column justify-content-end align-items-end" style={{ minWidth: '88px', minHeight: '48px' }}>
              <div style={{ height: '16px', marginBottom: '2px' }}>
                {hasActiveFilters && (
                  <button
                    type="button"
                    className="btn btn-link btn-sm p-0 text-decoration-none text-muted d-inline-flex align-items-center gap-1"
                    onClick={resetFilters}
                    style={{ fontSize: '0.72rem', fontWeight: 600, lineHeight: '1' }}
                  >
                    <i className="bi bi-x-circle" />
                    Reset
                  </button>
                )}
              </div>
              <button
                type="button"
                className="btn btn-outline-primary btn-sm w-100 d-flex align-items-center justify-content-center"
                onClick={() => void loadVehicles(true)}
                style={{ fontSize: '0.78rem', height: '32px' }}
              >
                <i className="bi bi-arrow-clockwise me-1" />
                Refresh
              </button>
            </div>
          </div>
        </div>

        {/* Vehicles Table Card */}
        <div className="card border-0 shadow-sm rounded-4 overflow-hidden bg-white">
          {loading && vehicles.length === 0 ? (
            <div className="text-center py-5">
              <div className="spinner-border text-primary" role="status">
                <span className="visually-hidden">Loading...</span>
              </div>
              <p className="text-muted mt-2 small">Loading vehicles directory...</p>
            </div>
          ) : vehicles.length === 0 ? (
            <>
            <div className="text-center py-5">
              <i className="bi bi-car-front text-muted fs-1 d-block mb-2"></i>
              <h5 className="fw-semibold text-secondary">No Vehicles Found</h5>
              <p className="text-muted small mb-0">Try adjusting your filters or search terms.</p>
            </div>
            <div className="px-4 py-3 border-top">
              <AdminPagination
                page={page}
                pageSize={pageSize}
                total={total}
                totalPages={totalPages}
                pageSizeOptions={VEHICLE_PAGE_SIZE_OPTIONS}
                summaryLabel="vehicles"
                onPageChange={setPage}
                onPageSizeChange={(size) => {
                  setPageSize(size)
                  setPage(1)
                }}
              />
            </div>
            </>
          ) : (
            <>
            <div className="table-responsive position-relative">
              {loading && (
                <div className="sp-customer-table-overlay" aria-hidden="true">
                  <div className="spinner-border spinner-border-sm text-primary" role="status"></div>
                </div>
              )}
              <table className="table table-hover align-middle mb-0 sp-hover-rows-table">
                <thead className="table-light">
                  <tr>
                    <th className="py-3 px-4 border-0 text-muted small fw-bold text-uppercase">License Plate</th>
                    <th className="py-3 border-0 text-muted small fw-bold text-uppercase">Type</th>
                    <th className="py-3 border-0 text-muted small fw-bold text-uppercase">Model & Color</th>
                    <th className="py-3 border-0 text-muted small fw-bold text-uppercase">Current Owner</th>
                    <th className="py-3 border-0 text-muted small fw-bold text-uppercase">Registration Card</th>
                    <th className="py-3 border-0 text-muted small fw-bold text-uppercase">Registered On</th>
                    <th className="py-3 border-0 text-muted small fw-bold text-uppercase text-center">Ownership History</th>
                  </tr>
                </thead>
                <tbody>
                  {vehicles.map((v) => {
                    const hasHistory = v.history && v.history.length > 0
                    return (
                      <tr key={v.vehicleId} className="border-bottom border-light">
                        <td className="py-3 px-4 fw-semibold text-dark">
                          <span className="badge bg-secondary bg-opacity-10 text-dark border px-2 py-1 font-monospace fs-6">
                            {v.licensePlate}
                          </span>
                        </td>
                        <td className="py-3">
                          <span className={`badge ${v.vehicleTypeName?.toLowerCase().includes('car') ? 'bg-primary' : 'bg-info'} bg-opacity-10 text-dark border px-2 py-1`}>
                            {v.vehicleTypeName}
                          </span>
                        </td>
                        <td className="py-3">
                          <div className="small text-dark fw-medium">{v.model || '—'}</div>
                          <div className="small text-muted">{v.color || '—'}</div>
                        </td>
                        <td className="py-3">
                          {v.owner ? (
                            <div>
                              <div className="fw-semibold text-dark small">{v.owner.name}</div>
                              <div className="text-muted small font-monospace" style={{ fontSize: '0.75rem' }}>{v.owner.email}</div>
                            </div>
                          ) : (
                            <span className="badge bg-light text-secondary border px-2 py-1">Unowned / Walk-in</span>
                          )}
                        </td>
                        <td className="py-3">
                          {v.registrationCard ? (
                            <button
                              type="button"
                              onClick={() => setPreviewFile({
                                fileName: v.registrationCard ? v.registrationCard.split('/').pop() || 'Registration Card' : 'Registration Card',
                                filePath: apiUrl(v.registrationCard || ''),
                                fileType: v.registrationCard?.toLowerCase().endsWith('.pdf') ? 'application/pdf' : 'image/jpeg'
                              })}
                              className="btn btn-sm btn-outline-info rounded-pill px-2.5 py-0.5"
                              style={{ fontSize: '12px' }}
                            >
                              <i className={`bi ${v.registrationCard.toLowerCase().endsWith('.pdf') ? 'bi-file-earmark-pdf-fill text-danger' : 'bi-file-image'} me-1`}></i>View Card
                            </button>
                          ) : (
                            <span className="text-muted small">—</span>
                          )}
                        </td>
                        <td className="py-3 small text-muted">
                          {v.createdAt ? formatDate(v.createdAt) : '—'}
                        </td>
                        <td className="py-3 text-center">
                          <button
                            type="button"
                            className={`btn btn-sm rounded-pill px-3 py-1 fw-semibold d-inline-flex align-items-center gap-1 ${
                              hasHistory 
                                ? 'btn-outline-danger' 
                                : 'btn-outline-secondary'
                            }`}
                            onClick={() => openHistoryModal(v)}
                            aria-label={`View ownership transfer history for ${v.licensePlate}`}
                          >
                            <i className="bi bi-clock-history"></i>
                            <span>{hasHistory ? `History (${v.history.length})` : 'No History'}</span>
                          </button>
                        </td>
                      </tr>
                    )
                  })}
                </tbody>
              </table>
            </div>
            <div className="px-4 py-3 border-top">
              <AdminPagination
                page={page}
                pageSize={pageSize}
                total={total}
                totalPages={totalPages}
                pageSizeOptions={VEHICLE_PAGE_SIZE_OPTIONS}
                summaryLabel="vehicles"
                onPageChange={setPage}
                onPageSizeChange={(size) => {
                  setPageSize(size)
                  setPage(1)
                }}
              />
            </div>
            </>
          )}
        </div>

        {/* Ownership History Modal */}
        {historyModalOpen && selectedVehicle && (
          <Modal onClose={() => setHistoryModalOpen(false)} size="lg">
            <div className="modal-header border-0 pb-0">
              <h5 className="modal-title fw-bold text-dark">
                Ownership History: <span className="font-monospace text-primary">{selectedVehicle.licensePlate}</span>
              </h5>
              <button type="button" className="btn-close" onClick={() => setHistoryModalOpen(false)} aria-label="Close"></button>
            </div>
            <div className="modal-body pt-3">
              <div className="card bg-light border-0 rounded-4 p-3 mb-4">
                <div className="row g-2 small">
                  <div className="col-12 col-sm-6">
                    <span className="text-muted fw-medium d-block">Vehicle Category:</span>
                    <strong className="text-dark">{selectedVehicle.vehicleTypeName}</strong>
                  </div>
                  <div className="col-12 col-sm-6">
                    <span className="text-muted fw-medium d-block">Model & Color:</span>
                    <strong className="text-dark">{selectedVehicle.model || '—'} ({selectedVehicle.color || '—'})</strong>
                  </div>
                  <div className="col-12 col-sm-6">
                    <span className="text-muted fw-medium d-block">Current Registered Owner:</span>
                    <strong className="text-dark">{selectedVehicle.owner ? selectedVehicle.owner.name : 'Unowned / Walk-in'}</strong>
                  </div>
                  <div className="col-12 col-sm-6">
                    <span className="text-muted fw-medium d-block">Original Registry Date:</span>
                    <strong className="text-dark">{selectedVehicle.createdAt ? formatDate(selectedVehicle.createdAt) : '—'}</strong>
                  </div>
                </div>
              </div>

              <h6 className="fw-bold mb-3 text-secondary">Transfer & Dispute Logs</h6>
              {!selectedVehicle.history || selectedVehicle.history.length === 0 ? (
                <div className="text-center py-4 bg-light rounded-4">
                  <i className="bi bi-shield-check text-success fs-2 d-block mb-1"></i>
                  <p className="text-muted small mb-0">No ownership changes or dispute resolutions logged for this vehicle.</p>
                </div>
              ) : (
                <div className="timeline-container ps-3 border-start border-2 border-primary border-opacity-20 ms-2">
                  {selectedVehicle.history.map((h, idx) => (
                    <div key={h.historyId} className="timeline-item position-relative mb-4">
                      {/* Timeline dot */}
                      <span className="position-absolute start-0 translate-middle rounded-circle bg-primary d-flex align-items-center justify-content-center" style={{ width: '12px', height: '12px', left: '-18px', top: '10px' }}></span>
                      
                      <div className="card border-0 shadow-sm rounded-4 p-3 bg-white">
                        <div className="d-flex justify-content-between align-items-center mb-2">
                          <span className="badge bg-primary bg-opacity-10 text-primary small px-2 py-1">
                            Transfer #{selectedVehicle.history.length - idx}
                          </span>
                          <span className="text-muted small font-monospace">{formatDate(h.changedAt)}</span>
                        </div>
                        <div className="row g-2 mb-2 align-items-center">
                          <div className="col-5 text-end text-muted small fw-medium truncate-text">
                            {h.oldOwnerName || 'None'}
                          </div>
                          <div className="col-2 text-center text-primary fw-bold">
                            <i className="bi bi-arrow-right-short fs-4"></i>
                          </div>
                          <div className="col-5 text-start text-dark fw-bold truncate-text">
                            {h.newOwnerName}
                          </div>
                        </div>
                        {h.notes && (
                          <div className="mt-2 pt-2 border-top border-light">
                            <span className="text-muted small fw-medium d-block">Notes:</span>
                            <p className="text-secondary small mb-0 lh-base italic">{h.notes}</p>
                          </div>
                        )}
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>
            <div className="modal-footer border-0">
              <button type="button" className="btn btn-secondary btn-sm px-4 rounded-pill" onClick={() => setHistoryModalOpen(false)}>
                Close
              </button>
            </div>
          </Modal>
        )}

        {previewFile && (
          <AttachmentLightbox
            fileName={previewFile.fileName}
            filePath={previewFile.filePath}
            fileType={previewFile.fileType}
            onClose={() => setPreviewFile(null)}
          />
        )}
      </div>
    </>
  )
}
