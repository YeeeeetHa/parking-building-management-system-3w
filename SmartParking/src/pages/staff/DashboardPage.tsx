import { useEffect, useMemo, useState, type ReactNode } from 'react'
import { Link } from 'react-router-dom'
import PageHeader from '../../components/PageHeader'
import StatCard from '../../components/StatCard'
import { useAuth } from '../../hooks/useAuth'
import { requestJson } from '../admin/adminApi'
import { DonutChart } from '../admin/AnalyticsCharts'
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
  slots: {
    total: number
    available: number
    occupied: number
    reserved: number
    maintenance: number
    inactive: number
  }
  vehicleTypes: { total: number }
  zones: Array<{ area_code: string; total: number; occupied: number }>
}

interface SlotInfo {
  slotId: number
  slotCode: string
  areaCode: string
  status: string
  slotType: string
  floorId?: string
  floorName?: string
  buildingName?: string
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

    async function loadAssignedDashboard() {
      try {
        setLoading(true)
        const todayKey = toDateKey(new Date())
        const rows = await listMyAssignments(todayKey)
        if (!mounted) return

        const live = rows.filter((row) => effectiveOf(row) !== 'REMOVED')
        const forToday = live.filter((row) => {
          const startKey = String(row.startAt).slice(0, 10)
          const endKey = String(row.endAt).slice(0, 10)
          return startKey === todayKey || endKey === todayKey
        })
        const shift = forToday.find((row) => effectiveOf(row) === 'ON_DUTY')
          || forToday.find((row) => effectiveOf(row) === 'WAITING')
          || forToday.find((row) => effectiveOf(row) === 'DONE')
          || null
        setTodayShift(shift)

        if (!shift) {
          setData(null)
          setAllSlotData([])
          setPreviewZones([])
          setPreviewCurrentZone('')
          setLastUpdated('')
          setError('')
          return
        }

        const query = new URLSearchParams({
          startDate: todayKey,
          endDate: todayKey,
          buildingId: String(shift.buildingId),
        })
        if (shift.floorId) query.set('floorId', String(shift.floorId))
        if (shift.areaId) query.set('areaId', String(shift.areaId))

        const [dashboard, slots] = await Promise.all([
          requestJson<DashboardData>(`/api/v1/staff/dashboard?${query.toString()}`),
          requestJson<SlotInfo[]>('/api/v1/payment/slots'),
        ])
        if (!mounted) return

        const scopedSlots = slots.filter((slot) => {
          if (shift.areaId && shift.areaCode) {
            return slot.areaCode === shift.areaCode
              && (!shift.floorId || String(slot.floorId || '') === String(shift.floorId))
          }
          if (shift.floorId) return String(slot.floorId || '') === String(shift.floorId)
          return slot.buildingName === shift.buildingName
        })
        const zones = Array.from(new Set(scopedSlots.map((slot) => slot.areaCode))).filter(Boolean)

        setData(dashboard)
        setAllSlotData(scopedSlots)
        setPreviewZones(zones)
        setPreviewCurrentZone((current) => current && zones.includes(current) ? current : (zones[0] || ''))
        setLastUpdated(new Date().toLocaleString())
        setError('')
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

    void loadAssignedDashboard()

    return () => {
      mounted = false
    }
  }, [])

  const currentZoneSlots = allSlotData.filter(s => s.areaCode === previewCurrentZone)
  const occupancyRate = useMemo(() => {
    if (!data?.slots.total) return 0
    return Math.round((data.slots.occupied / data.slots.total) * 1000) / 10
  }, [data])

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
                {shiftPresetLabel(todayShift)} shift
              </div>
              <div className="d-flex flex-wrap gap-2 mt-2">
                <span className="sp-shift-scope-pill">
                  <i className="bi bi-buildings-fill" />
                  {todayShift.buildingName || 'Building'}{todayShift.buildingCode ? ` (${todayShift.buildingCode})` : ''}
                </span>
                {todayShift.floorId && (
                  <span className="sp-shift-scope-pill">
                    <i className="bi bi-layers-fill" />
                    {todayShift.floorName || 'Floor'}{todayShift.floorCode ? ` (${todayShift.floorCode})` : ''}
                  </span>
                )}
                {todayShift.areaId && (
                  <span className="sp-shift-scope-pill">
                    <i className="bi bi-grid-3x3-gap-fill" /> Zone {todayShift.areaCode}
                  </span>
                )}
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

        {!loading && !todayShift && !error && (
          <div className="sp-no-shift-state mb-4" role="status">
            <i className="bi bi-calendar2-x" />
            <div>
              <strong>No shift assigned today</strong>
              <span>Dashboard data will appear after a building, floor or zone is assigned to you.</span>
            </div>
          </div>
        )}

        {/* ── Summary Metrics ───────────────────────── */}
        {todayShift && <div className="row g-3 mb-4">
          <StatCard
            label="Total Slots"
            value={data ? data.slots.total : '-'}
            icon="bi-layers"
            subtitle="Assigned capacity"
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
            subtitle="Tracked in your area today"
          />
        </div>}

        {/* ── Main Data Panels ───────────────────────── */}
        {todayShift && <div className="row g-3 mb-4">
          {/* Zone occupancy progress indicators */}
          <div className="col-12 col-xl-4">
            <div className="card border-0 shadow-sm h-100">
              <div className="card-body">
                <h2 className="h5 mb-1 fw-bold">Zone Occupancy</h2>
                <p className="small text-muted mb-3">Current slot status in your assigned area.</p>

                {loading && !data && <div className="text-muted">Loading zone data...</div>}

                {data && (
                  <>
                    <DonutChart
                      centerLabel="occupied"
                      centerValue={`${occupancyRate}%`}
                      data={[
                        { label: 'Available', value: data.slots.available, color: '#14b8a6' },
                        { label: 'Occupied', value: data.slots.occupied, color: '#ef4444' },
                        { label: 'Reserved', value: data.slots.reserved, color: '#f59e0b' },
                        { label: 'Maintenance', value: data.slots.maintenance, color: '#8b5cf6' },
                        { label: 'Inactive', value: data.slots.inactive, color: '#64748b' },
                      ]}
                    />
                    <div className="sp-card-footnote">
                      <i className="bi bi-p-square-fill" /> {data.slots.total} assigned slots
                    </div>
                  </>
                )}

                {lastUpdated && (
                  <div className="text-muted small mt-4">Last updated {lastUpdated}</div>
                )}
              </div>
            </div>
          </div>

          {/* Interactive parking map preview */}
          <div className="col-12 col-xl-8">
            <div className="card border-0 shadow-sm h-100">
              <div className="card-body">
          <div className="d-flex justify-content-between align-items-center mb-3">
            <div>
              <h2 className="h5 m-0 fw-bold text-dark">Parking Map Preview</h2>
              <p className="small text-muted m-0">Live slot occupancy status — use zone pills to switch areas</p>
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
            </div>
          </div>
        </div>}
    </AdminLayout>
  )
}
