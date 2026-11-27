import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { ENDPOINTS } from '../../api/endpoints'
import { apiUrl, requestJson } from '../admin/adminApi'
import { formatVnd, type OwnerPlotDetail, type PlotStatus } from '../../types/parkingPlot'
import styles from './OwnerPortal.module.css'

interface PlotSummaryCounters {
  total: number
  published: number
  paused: number
  draft: number
  suspended: number
}

const STATUS_TABS: Array<{ key: string; label: string }> = [
  { key: 'ALL', label: 'All Plots' },
  { key: 'PUBLISHED', label: 'Published' },
  { key: 'PAUSED', label: 'Paused' },
  { key: 'DRAFT', label: 'Drafts' },
  { key: 'SUSPENDED', label: 'Suspended' },
]

function plotBadgeClass(status: PlotStatus) {
  switch (status) {
    case 'PUBLISHED':
      return 'badge bg-success-subtle text-success border border-success-subtle'
    case 'PAUSED':
      return 'badge bg-warning-subtle text-warning-emphasis border border-warning-subtle'
    case 'SUSPENDED':
      return 'badge bg-danger-subtle text-danger border border-danger-subtle'
    case 'DRAFT':
      return 'badge bg-secondary-subtle text-secondary border border-secondary-subtle'
    default:
      return 'badge bg-dark-subtle text-dark'
  }
}

export default function OwnerDashboardPage() {
  const [statusFilter, setStatusFilter] = useState('ALL')
  const [summary, setSummary] = useState<PlotSummaryCounters>({
    total: 0,
    published: 0,
    paused: 0,
    draft: 0,
    suspended: 0,
  })
  const [plots, setPlots] = useState<OwnerPlotDetail[]>([])
  const [loading, setLoading] = useState(true)
  const [busyId, setBusyId] = useState<number | null>(null)
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')

  const loadData = useCallback(async () => {
    setLoading(true)
    setError('')
    try {
      const statusParam = statusFilter === 'ALL' ? '' : `?status=${encodeURIComponent(statusFilter)}`
      const [profileRes, plotsRes] = await Promise.all([
        requestJson<{ success: boolean; plotSummary?: PlotSummaryCounters }>(ENDPOINTS.owner.profile),
        requestJson<{ success: boolean; plots: OwnerPlotDetail[] }>(
          `${ENDPOINTS.owner.parkingPlots.list}${statusParam}`
        ),
      ])
      if (profileRes.plotSummary) {
        setSummary(profileRes.plotSummary)
      }
      setPlots(Array.isArray(plotsRes.plots) ? plotsRes.plots : [])
    } catch (err: any) {
      setError(err?.message || 'Unable to load your parking plots.')
    } finally {
      setLoading(false)
    }
  }, [statusFilter])

  useEffect(() => {
    void loadData()
  }, [loadData])

  const handleStatusChange = async (plotId: number, targetStatus: 'PUBLISHED' | 'PAUSED' | 'DRAFT') => {
    setBusyId(plotId)
    setError('')
    setSuccess('')
    try {
      await requestJson(ENDPOINTS.owner.parkingPlots.status(plotId), {
        method: 'PATCH',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ status: targetStatus }),
      })
      setSuccess(`Parking plot #${plotId} updated to ${targetStatus}.`)
      await loadData()
    } catch (err: any) {
      setError(err?.message || 'Failed to update parking plot status.')
    } finally {
      setBusyId(null)
    }
  }

  const handleArchive = async (plot: OwnerPlotDetail) => {
    if (!window.confirm(`Archive "${plot.name}"? Archived plots are hidden permanently from the map.`)) {
      return
    }
    setBusyId(plot.plotId)
    setError('')
    setSuccess('')
    try {
      await requestJson(ENDPOINTS.owner.parkingPlots.byId(plot.plotId), {
        method: 'DELETE',
      })
      setSuccess(`Parking plot "${plot.name}" has been archived.`)
      await loadData()
    } catch (err: any) {
      setError(err?.message || 'Failed to archive parking plot.')
    } finally {
      setBusyId(null)
    }
  }

  return (
    <div>
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4">
        <div>
          <h1 className="fw-bold mb-1" style={{ fontSize: '1.55rem' }}>
            Parking Plots Portfolio
          </h1>
          <p className="text-muted small mb-0">
            Manage parking plot locations, vehicle fee schedules, photos, and publication visibility.
          </p>
        </div>
        <Link to="/owner/parking-plots/new" className="btn btn-success fw-bold">
          <i className="bi bi-plus-lg me-1" />
          New Parking Plot
        </Link>
      </div>

      {/* KPI Summary Cards */}
      <div className={styles.summaryGrid}>
        <div className={styles.kpiCard}>
          <div className="small text-muted fw-semibold">Total Active Portfolio</div>
          <div className="fs-3 fw-bold mt-1">{summary.total}</div>
        </div>
        <div className={styles.kpiCard}>
          <div className="small text-success fw-semibold">Published on Map</div>
          <div className="fs-3 fw-bold text-success mt-1">{summary.published}</div>
        </div>
        <div className={styles.kpiCard}>
          <div className="small text-warning-emphasis fw-semibold">Paused</div>
          <div className="fs-3 fw-bold text-warning-emphasis mt-1">{summary.paused}</div>
        </div>
        <div className={styles.kpiCard}>
          <div className="small text-muted fw-semibold">Drafts</div>
          <div className="fs-3 fw-bold mt-1">{summary.draft}</div>
        </div>
        <div className={styles.kpiCard}>
          <div className="small text-danger fw-semibold">Suspended</div>
          <div className="fs-3 fw-bold text-danger mt-1">{summary.suspended}</div>
        </div>
      </div>

      {error && (
        <div className="alert alert-danger py-2 small" role="alert">
          {error}
        </div>
      )}
      {success && (
        <div className="alert alert-success py-2 small" role="alert">
          {success}
        </div>
      )}

      {/* Status Filter Tabs */}
      <div className="d-flex flex-wrap gap-2 mb-3">
        {STATUS_TABS.map((tab) => (
          <button
            key={tab.key}
            type="button"
            className={`btn btn-sm fw-semibold ${
              statusFilter === tab.key ? 'btn-success' : 'btn-outline-secondary'
            }`}
            onClick={() => setStatusFilter(tab.key)}
          >
            {tab.label}
          </button>
        ))}
      </div>

      {loading ? (
        <div className={`${styles.surfaceCard} text-center py-5`}>
          <div className="spinner-border text-success" role="status" />
          <p className="text-muted small mt-2 mb-0">Loading your parking plots...</p>
        </div>
      ) : plots.length === 0 ? (
        <div className={`${styles.surfaceCard} text-center py-5`}>
          <i className="bi bi-geo-alt display-5 text-success opacity-50 d-block mb-2" />
          <h5 className="fw-bold mb-1">No parking plots in this view</h5>
          <p className="text-muted small mb-3">
            Add your parking garage or lot to configure vehicle fees and appear on the public map.
          </p>
          <Link to="/owner/parking-plots/new" className="btn btn-success btn-sm fw-bold">
            Create First Parking Plot
          </Link>
        </div>
      ) : (
        <div className="d-flex flex-column gap-3">
          {plots.map((plot) => {
            const cover = plot.photos?.find((p) => p.isCover) || plot.photos?.[0]
            const isSuspended = plot.status === 'SUSPENDED'
            const isBusy = busyId === plot.plotId

            return (
              <div key={plot.plotId} className={styles.surfaceCard}>
                <div className="row g-3 align-items-center">
                  <div className="col-md-2">
                    {cover ? (
                      <img
                        src={apiUrl(cover.filePath)}
                        alt={plot.name}
                        className="w-100 rounded-3 border"
                        style={{ height: 104, objectFit: 'cover' }}
                      />
                    ) : (
                      <div
                        className="w-100 rounded-3 border bg-light-subtle d-flex align-items-center justify-content-center text-success"
                        style={{ height: 104, fontSize: '1.8rem' }}
                      >
                        <i className="bi bi-p-square-fill" />
                      </div>
                    )}
                  </div>

                  <div className="col-md-6">
                    <div className="d-flex align-items-center gap-2 mb-1">
                      <h5 className="fw-bold mb-0">{plot.name}</h5>
                      <span className={plotBadgeClass(plot.status)}>{plot.status}</span>
                    </div>
                    <div className="small text-muted mb-2">
                      <i className="bi bi-geo-alt me-1" />
                      {[plot.addressLine, plot.wardDistrict, plot.city].filter(Boolean).join(', ')}
                    </div>
                    <div className="d-flex flex-wrap gap-2 small">
                      <span className="badge text-bg-light border">
                        <i className="bi bi-clock me-1" />
                        {plot.isOpen24h ? '24/7' : plot.operatingHours || 'Custom hours'}
                      </span>
                      {plot.totalCapacity != null && (
                        <span className="badge text-bg-light border">
                          Capacity: {plot.totalCapacity}
                        </span>
                      )}
                      <span className="badge text-bg-light border">
                        {plot.vehicleFees?.length || 0} vehicle fee rules
                      </span>
                      {plot.vehicleFees?.[0] && (
                        <span className="badge bg-success-subtle text-success border border-success-subtle">
                          From {formatVnd(plot.vehicleFees[0].baseFee)} ({plot.vehicleFees[0].pricingModel})
                        </span>
                      )}
                    </div>

                    {plot.moderationNote && (
                      <div
                        className={`alert ${
                          isSuspended ? 'alert-danger' : 'alert-info'
                        } py-1 px-2 small mt-2 mb-0`}
                      >
                        <strong>Admin Note:</strong> {plot.moderationNote}
                      </div>
                    )}
                  </div>

                  <div className="col-md-4 d-flex flex-wrap justify-content-md-end gap-2">
                    {plot.status === 'PUBLISHED' && (
                      <Link
                        to={`/map?plotId=${plot.plotId}`}
                        className="btn btn-sm btn-outline-success fw-semibold"
                      >
                        <i className="bi bi-map me-1" />
                        View on Map
                      </Link>
                    )}

                    {!isSuspended && (
                      <Link
                        to={`/owner/parking-plots/${plot.plotId}/edit`}
                        className="btn btn-sm btn-outline-primary fw-semibold"
                      >
                        <i className="bi bi-pencil-square me-1" />
                        Edit
                      </Link>
                    )}

                    {(plot.status === 'DRAFT' || plot.status === 'PAUSED') && (
                      <button
                        type="button"
                        className="btn btn-sm btn-success fw-semibold"
                        disabled={isBusy}
                        onClick={() => void handleStatusChange(plot.plotId, 'PUBLISHED')}
                      >
                        Publish
                      </button>
                    )}

                    {plot.status === 'PUBLISHED' && (
                      <button
                        type="button"
                        className="btn btn-sm btn-outline-warning fw-semibold"
                        disabled={isBusy}
                        onClick={() => void handleStatusChange(plot.plotId, 'PAUSED')}
                      >
                        Pause
                      </button>
                    )}

                    {!isSuspended && (
                      <button
                        type="button"
                        className="btn btn-sm btn-outline-danger"
                        disabled={isBusy}
                        onClick={() => void handleArchive(plot)}
                      >
                        Archive
                      </button>
                    )}
                  </div>
                </div>
              </div>
            )
          })}
        </div>
      )}
    </div>
  )
}
