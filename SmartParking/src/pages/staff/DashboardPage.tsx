import { useEffect, useState, type ReactNode } from 'react'
import { Link } from 'react-router-dom'
import PageHeader from '../../components/PageHeader'
import StatCard from '../../components/StatCard'
import { useAuth } from '../../hooks/useAuth'
import { requestJson } from '../admin/adminApi'
import { AdminLayout } from '../admin/adminShared'
import {
  detectPreset,
  effectiveOf,
  listMyAssignments,
  statusLabel,
  toDateKey,
  type StaffAssignment,
} from '../admin/shiftAssignmentApi'

/* ── Types & Interfaces ───────────────────────── */

// Holds the shape of the overview data returned by the backend staff endpoint.
type DashboardData = {
  slots: { total: number; available: number; occupied: number }
  vehicleTypes: { total: number }
  zones: Array<{ area_code: string; total: number; occupied: number }>
}

interface SlotInfo {
  slotId: number
  slotCode: string
  areaCode: string
  status: string
  slotType: string
}

/* ── Main Component ───────────────────────── */

function shiftPresetLabel(row: StaffAssignment): string {
  const preset = detectPreset(row.startAt, row.endAt)
  if (preset === 'morning') return 'Morning'
  if (preset === 'afternoon') return 'Afternoon'
  if (preset === 'night') return 'Night'
  return 'Custom'
}

function statusClass(status: string): string {
  const upper = (status || '').toUpperCase()
  if (upper === 'WAITING' || upper === 'SCHEDULED') return 'status-scheduled'
  if (upper === 'ON_DUTY' || upper === 'ACTIVE') return 'status-active'
  if (upper === 'DONE' || upper === 'COMPLETED') return 'status-completed'
  if (upper === 'REMOVED' || upper === 'CANCELLED') return 'status-cancelled'
  return ''
}

export default function StaffDashboardPage() {
  /* ── State & Hooks ───────────────────────── */

  // Provides navigation function for programmatic routing.
  const { role } = useAuth()

  // Holds the dashboard metrics and zone capacity data.
  const [data, setData] = useState<DashboardData | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [lastUpdated, setLastUpdated] = useState<string>('')

  // Map Preview states
  const [allSlotData, setAllSlotData] = useState<SlotInfo[]>([])
  const [previewZones, setPreviewZones] = useState<string[]>([])
  const [previewCurrentZone, setPreviewCurrentZone] = useState<string>('')
  const [todayShift, setTodayShift] = useState<StaffAssignment | null>(null)

  /* ── Effects ───────────────────────── */

  useEffect(() => {
    let mounted = true

    async function fetchDashboard() {
      try {
        setLoading(true)
        const res = await requestJson<DashboardData>('/api/v1/staff/dashboard')
        if (mounted) {
          setData(res)
          setLastUpdated(new Date().toLocaleString())
          setError('')
        }
      } catch (err) {
        if (mounted) {
          setError(err instanceof Error ? err.message : 'Unable to load dashboard data.')
        }
      } finally {
        if (mounted) {
          setLoading(false)
        }
      }
    }

    fetchDashboard()

    // Load parking slots for map preview
    requestJson<SlotInfo[]>('/api/v1/payment/slots')
      .then((slots) => {
        if (mounted) {
          setAllSlotData(slots)
          const zones = Array.from(new Set(slots.map(s => s.areaCode)))
          setPreviewZones(zones)
          if (zones.length > 0) {
            setPreviewCurrentZone(zones[0])
          }
        }
      })
      .catch((err) => {
        console.error("Failed to load staff map preview", err)
      })

    // Today's shift card (staff / attendant)
    listMyAssignments(toDateKey(new Date()))
      .then((rows) => {
        if (!mounted) return
        const live = rows.filter((row) => effectiveOf(row) !== 'REMOVED')
        const todayKey = toDateKey(new Date())
        const forToday = live.filter((row) => {
          const startKey = String(row.startAt).slice(0, 10)
          const endKey = String(row.endAt).slice(0, 10)
          return startKey === todayKey || endKey === todayKey
        })
        const pool = forToday.length ? forToday : live
        const picked = pool.find((row) => effectiveOf(row) === 'ON_DUTY')
          || pool.find((row) => effectiveOf(row) === 'WAITING')
          || pool.find((row) => effectiveOf(row) === 'DONE')
          || null
        setTodayShift(picked)
      })
      .catch(() => {
        if (mounted) setTodayShift(null)
      })

    return () => {
      mounted = false
    }
  }, [])

  const currentZoneSlots = allSlotData.filter(s => s.areaCode === previewCurrentZone)

  /* ── Render ───────────────────────── */

  return (
    <AdminLayout>
        <PageHeader
          title="Staff Dashboard"
          description="Internal operations"
        />

        {error && (
          <div className="alert alert-danger rounded-4 p-3" role="alert">
            {error}
          </div>
        )}

        {todayShift && (
          <div className="sp-today-shift-card mb-4">
            <div>
              <div className="text-muted small text-uppercase fw-semibold mb-1">Your shift today</div>
              <div className="fw-bold">
                {shiftPresetLabel(todayShift)}
                {' · '}
                {todayShift.buildingName || todayShift.buildingCode}
                {todayShift.buildingCode ? ` (${todayShift.buildingCode})` : ''}
                {todayShift.floorCode ? ` · ${todayShift.floorCode}` : ''}
              </div>
              <div className="small mt-1">
                <span className={`sp-badge ${statusClass(effectiveOf(todayShift))}`}>
                  {statusLabel(effectiveOf(todayShift))}
                </span>
                <span className="text-muted ms-2">
                  {String(todayShift.startAt).slice(11, 16)}–{String(todayShift.endAt).slice(11, 16)}
                </span>
              </div>
            </div>
            <div className="d-flex flex-wrap gap-2">
              <Link to="/staff/walk-in" className="btn btn-sm btn-success">
                Walk-in
              </Link>
              {(role === 'staff' || role === 'attendant') && (
                <Link to="/staff/qr-scanner" className="btn btn-sm btn-outline-primary">
                  QR Scanner
                </Link>
              )}
            </div>
          </div>
        )}

        {/* ── Summary Metrics ───────────────────────── */}
        <div className="row g-3 mb-4">
          <StatCard
            label="Total Slots"
            value={data ? data.slots.total : '-'}
            icon="bi-layers"
            subtitle="Global capacity"
          />
          <StatCard
            label="Available"
            value={data ? data.slots.available : '-'}
            icon="bi-check-circle-fill"
            color="text-success"
            subtitle="Ready for booking"
          />
          <StatCard
            label="Occupied"
            value={data ? data.slots.occupied : '-'}
            icon="bi-car-front-fill"
            color="text-primary"
            subtitle="Currently in use"
          />
          <StatCard
            label="Active Vehicles"
            value={data ? data.vehicleTypes.total : '-'}
            icon="bi-speedometer2"
            subtitle="Tracked today"
          />
        </div>

        {/* ── Main Data Panels ───────────────────────── */}
        <div className="row g-3 mb-4">
          {/* Zone occupancy progress indicators */}
          <div className="col-12 col-lg-7 col-xl-8">
            <div className="card border-0 shadow-sm h-100">
              <div className="card-body">
                <h2 className="h5 mb-4 fw-bold">Zone Occupancy</h2>

                {loading && !data && <div className="text-muted">Loading zone data...</div>}
                
                {!loading && data?.zones.length === 0 && (
                  <div className="text-muted">No zone data available.</div>
                )}

                <div className="d-flex flex-column gap-3">
                  {data?.zones.map((zone) => {
                    const total = Number(zone.total) || 0
                    const occupied = Number(zone.occupied) || 0
                    const percent =
                      total > 0 ? Math.min(100, Math.round((occupied / total) * 100)) : 0

                    return (
                      <div key={zone.area_code} className="d-flex align-items-center gap-3">
                        <strong style={{ width: '80px' }}>{zone.area_code || 'Zone'}</strong>
                        <div className="progress flex-grow-1" style={{ height: '10px' }}>
                          <div
                            className="progress-bar bg-primary"
                            role="progressbar"
                            style={{ width: `${percent}%` }}
                            aria-valuenow={percent}
                            aria-valuemin={0}
                            aria-valuemax={100}
                          />
                        </div>
                        <span
                          className="text-nowrap"
                          style={{ width: '60px', textAlign: 'right' }}
                        >
                          {occupied} / {total}
                        </span>
                      </div>
                    )
                  })}
                </div>

                {lastUpdated && (
                  <div className="text-muted small mt-4">Last updated {lastUpdated}</div>
                )}
              </div>
            </div>
          </div>

          {/* Quick actions panel */}
          <div className="col-12 col-lg-5 col-xl-4">
            <div className="card border-0 shadow-sm h-100">
              <div className="card-body">
                <h2 className="h5 mb-4 fw-bold">Quick Actions</h2>
                <div className="d-flex flex-column gap-2 mb-3">
                  <Link to="/staff/walk-in" className="btn btn-success fw-bold text-start">
                    <i className="bi bi-car-front-fill me-2" /> Start Walk-in Check-in
                  </Link>
                  <Link to="/staff/book" className="btn btn-info text-white fw-bold text-start">
                    <i className="bi bi-calendar-plus-fill me-2" /> Create Customer Booking (Advance)
                  </Link>
                  {(role === 'staff' || role === 'attendant') && (
                    <Link to="/staff/qr-scanner" className="btn btn-primary fw-bold text-start">
                      <i className="bi bi-qr-code-scan me-2" /> Open QR Scanner
                    </Link>
                  )}
                  {(role === 'staff' || role === 'admin' || role === 'manager') && (
                    <Link to="/staff/blacklist" className="btn btn-outline-danger fw-bold text-start">
                      <i className="bi bi-person-fill-slash me-2" /> Manage Customer Blacklist
                    </Link>
                  )}
                </div>
                <p className="text-muted small mb-0">
                  Create an immediate walk-in ticket or manage an advance customer booking.
                </p>
              </div>
            </div>
          </div>
        </div>

        {/* ── Interactive Parking Map Preview Section ───────────────────────── */}
        <div className="card border-0 shadow-sm p-4">
          <div className="d-flex justify-content-between align-items-center mb-3">
            <div>
              <h2 className="h5 m-0 fw-bold text-dark">Parking Map Preview</h2>
              <p className="small text-muted m-0">Live slot occupancy status — use floor pills to switch zones</p>
            </div>
          </div>

          <div className="d-flex gap-2 flex-wrap mb-3">
            {previewZones.map(z => (
              <button
                key={z}
                className={`btn btn-sm rounded-pill fw-semibold border ${z === previewCurrentZone ? 'btn-teal text-white' : 'btn-light text-secondary'}`}
                style={z === previewCurrentZone ? { backgroundColor: '#0f766e', borderColor: '#0f766e' } : {}}
                onClick={() => setPreviewCurrentZone(z)}
              >
                {z}
              </button>
            ))}
          </div>

          <div className="sp-map-preview-wrapper" style={{ minHeight: '180px' }}>
            {currentZoneSlots.length === 0 ? (
              <div className="text-muted text-center py-4">No slots found or map is loading.</div>
            ) : (() => {
              const BAY_LABELS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
              const isMotorbike = currentZoneSlots[0]?.slotType === "Motorbike"
              const baySize = isMotorbike ? 12 : 10
              const totalBays = Math.ceil(currentZoneSlots.length / baySize)
              const halfBays = Math.ceil(totalBays / 2)

              const renderSlotTile = (s: SlotInfo) => {
                const statusClass = (s.status || '').toLowerCase()
                const iconClass = s.slotType === "SUV" ? "bi-truck" : isMotorbike ? "bi-bicycle" : "bi-car-front"
                const width = isMotorbike ? '46px' : '56px'
                const height = isMotorbike ? '38px' : '62px'
                const fontSize = isMotorbike ? '0.55rem' : '0.65rem'
                const iconSize = isMotorbike ? '13px' : '18px'
                
                let bg = '#dcfce7', border = '#86efac', color = '#166534'
                if (statusClass === 'occupied') { bg = '#fee2e2'; border = '#fca5a5'; color = '#991b1b' }
                else if (statusClass === 'reserved') { bg = '#fef3c7'; border = '#fcd34d'; color = '#b45309' }
                else if (statusClass === 'maintenance') { bg = '#f1f5f9'; border = '#cbd5e1'; color = '#94a3b8' }

                return (
                  <div 
                    key={s.slotId}
                    className="d-flex flex-column align-items-center justify-content-center flex-shrink-0"
                    style={{
                      width, height, fontSize,
                      backgroundColor: bg,
                      border: `2px solid ${border}`,
                      color,
                      borderRadius: '6px',
                      fontWeight: 600
                    }}
                    title={`${s.slotCode} - ${s.status}`}
                  >
                    <i className={`bi ${iconClass}`} style={{ fontSize: iconSize, marginBottom: '2px' }} />
                    <span>{s.slotCode.includes('-') ? s.slotCode.split('-')[1] : s.slotCode}</span>
                  </div>
                )
              }

              const leftBays: ReactNode[] = []
              const rightBays: ReactNode[] = []

              for (let i = 0; i < currentZoneSlots.length; i += baySize) {
                const bayIndex = Math.floor(i / baySize)
                const baySlots = currentZoneSlots.slice(i, i + baySize)
                const half = Math.ceil(baySlots.length / 2)
                const topRow = baySlots.slice(0, half)
                const botRow = baySlots.slice(half)
                const label = BAY_LABELS[bayIndex % 26]

                const bayEl = (
                  <div key={bayIndex} className="sp-bay-card">
                    <div className="sp-bay-title">BAY {label}</div>
                    <div className="d-flex flex-column">
                      <div className="sp-bay-row">{topRow.map(renderSlotTile)}</div>
                      <div className="sp-side-runway">
                        <span className="sp-side-runway-text">SIDE RUNWAY</span>
                      </div>
                      <div className="sp-bay-row">{botRow.map(renderSlotTile)}</div>
                    </div>
                  </div>
                )

                if (bayIndex < halfBays) leftBays.push(bayEl)
                else rightBays.push(bayEl)
              }

              return (
                <div className="sp-map-preview-layout">
                  <div className="sp-bay-col">{leftBays}</div>
                  <div className="sp-main-runway">
                    <span className="sp-main-runway-text">MAIN RUNWAY</span>
                  </div>
                  <div className="sp-bay-col">{rightBays}</div>
                </div>
              )
            })()}
          </div>
        </div>
    </AdminLayout>
  )
}
