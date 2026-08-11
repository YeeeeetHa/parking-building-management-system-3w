import { useEffect, useState, type ReactNode } from 'react'
import { Link } from 'react-router-dom'
import { AdminLayout } from './adminShared'
import { requestJson } from './adminApi'
import './adminPages.css'

interface DashboardStats {
  slots: {
    total: number
    available: number
    occupied: number
  }
  paymentsToday: {
    totalAmount: number
    transactions: number
  }
  zones: Array<{
    area_code: string
    total: number
    occupied: number
  }>
  vehicleTypes: {
    total: number
    cars: number
    motorbikes: number
  }
}

interface SlotInfo {
  slotId: number
  slotCode: string
  areaCode: string
  status: string
  slotType: string
}

/* ── Component Definition ───────────────────────── */
// Defines the DashboardPage component, managing its local state and rendering
export default function DashboardPage() {
  // We'll manage the dashboard statistics in state. We'll start with null to indicate loading.
  // Holds the state for stats and tracks its changes
  const [stats, setStats] = useState<DashboardStats | null>(null)
  
  // Also store the error if something fails during the dashboard fetch.
  // Holds the state for statsError and tracks its changes
  const [statsError, setStatsError] = useState('')
  
  // To match the legacy HTML behaviour, fetch the system config to determine if maintenance mode is enabled
  // and what the currency symbol is.
  // Holds the state for config and tracks its changes
  const [config, setConfig] = useState<Record<string, string>>({})
  
  // This state will hold all of our parking slot data for the map preview feature.
  // Holds the state for allSlotData and tracks its changes
  const [allSlotData, setAllSlotData] = useState<SlotInfo[]>([])
  // Holds the state for previewZones and tracks its changes
  const [previewZones, setPreviewZones] = useState<string[]>([])
  // Holds the state for previewCurrentZone and tracks its changes
  const [previewCurrentZone, setPreviewCurrentZone] = useState<string>('')

  /* ── Effect Hook ───────────────────────── */
  // Triggers on dependency changes to perform component side effects
  useEffect(() => {
    // When the component mounts, load multiple resources concurrently.
    // Let's fire off our API requests to get everything set up for the user.
    
    // First, let's load the configuration. This gives us our maintenance mode flag and currency formatting rules.
    requestJson<Record<string, string>>('/api/v1/admin/config')
      .then(setConfig)
      .catch(() => {
        // If the config fails to load, swallow the error and use defaults to avoid breaking the page.
        console.warn('Failed to load dashboard config')
      })

    // Now, grab the high-level dashboard statistics: the occupancy counters, revenue, and vehicle breakdowns.
    requestJson<DashboardStats>('/api/v1/staff/dashboard')
      .then(setStats)
      .catch((err) => {
        // Inform the user if stats fail to load by storing the error message.
        setStatsError(err instanceof Error ? err.message : 'Dashboard data failed to load. Please refresh.')
      })

    // Finally, load the parking map slots. This is used to render the mini visual map at the bottom.
    requestJson<SlotInfo[]>('/api/v1/payment/slots')
      .then((slots) => {
        setAllSlotData(slots)
        // Extract the unique zone codes from the slot list to populate floor tabs.
        const zones = Array.from(new Set(slots.map(s => s.areaCode)))
        setPreviewZones(zones)
        // By default, select the first zone available, if any exist.
        if (zones.length > 0) {
          setPreviewCurrentZone(zones[0])
        }
      })
      .catch((err) => {
        console.error("Failed to load preview map", err)
      })
  }, [])

  // The user might have configured a custom currency symbol, or default to VND.
  /* ── Event Handler ───────────────────────── */
  // Manages the formatCurrency execution logic
  const formatCurrency = (amount: number) => {
    const symbol = (config.CURRENCY_SYMBOL || "VND").trim()
    if (symbol.toUpperCase() === "VND") {
      return new Intl.NumberFormat("vi-VN", { style: "currency", currency: "VND" }).format(amount || 0)
    }
    return new Intl.NumberFormat("en-US", { maximumFractionDigits: 2 }).format(amount || 0) + " " + symbol
  }

  // The capacity threshold determines when the progress bars turn red or yellow. It defaults to 80%.
  /* ── Event Handler ───────────────────────── */
  // Manages the capacityThreshold execution logic
  const capacityThreshold = () => {
    const value = Number(config.CAPACITY_THRESHOLD)
    return Number.isFinite(value) && value >= 1 && value <= 100 ? value : 80
  }

  // Filter the slots to only show those that belong to the currently selected zone tab.
  const currentZoneSlots = allSlotData.filter(s => s.areaCode === previewCurrentZone)

  /* ── Render ───────────────────────── */
  // Renders the user interface and passes down props
  return (
    <AdminLayout>
      <header className="d-flex justify-content-between align-items-center mb-4">
        <h1 className="h3 fw-bold text-dark m-0">System Overview</h1>
      </header>

      {/* If the system is in maintenance mode, show this prominent warning to the staff. */}
      {config.MAINTENANCE_MODE?.toUpperCase() === 'TRUE' && (
        <div className="alert alert-warning rounded-4 mb-4" role="alert">
          <i className="bi bi-cone-striped me-2" />
          <strong>Maintenance mode is enabled.</strong> New customer bookings are currently paused.
        </div>
      )}

      {statsError ? (
        // A full-page error alert if the dashboard stats fail to load.
        <div className="alert alert-danger">{statsError}</div>
      ) : !stats ? (
        // Just a simple loading indicator while the fetch is pending.
        <div className="text-muted">Loading dashboard...</div>
      ) : (
        <>
          {/* Top row of 4 KPI cards: Total, Available, Occupied, and Revenue */}
          <section className="row g-3 mb-4">
            <div className="col-md-3">
              <div className="bg-card-custom p-4 h-100 d-flex flex-column position-relative overflow-hidden">
                <span className="small text-muted fw-bold text-uppercase">
                  Total Slots <i className="bi bi-layers ms-1" />
                </span>
                <h3 className="fs-2 fw-bold my-2 text-break" style={{ color: '#0f766e' }}>
                  {stats.slots.total}
                </h3>
                <div className="mt-auto">
                  <span className="small text-muted-custom">Global capacity</span>
                </div>
              </div>
            </div>
            
            <div className="col-md-3">
              <div className="bg-card-custom p-4 h-100 d-flex flex-column position-relative overflow-hidden">
                <span className="small text-muted fw-bold text-uppercase">
                  Available <i className="bi bi-check-circle-fill text-success ms-1" />
                </span>
                <h3 className="fs-2 fw-bold my-2 text-success text-break">
                  {stats.slots.available}
                </h3>
                <div className="mt-auto">
                  <div className="progress bg-success-subtle mb-2" style={{ height: '6px' }}>
                    <div 
                      className="progress-bar bg-success" 
                      style={{ width: `${stats.slots.total > 0 ? (stats.slots.available / stats.slots.total) * 100 : 0}%` }} 
                    />
                  </div>
                  <span className="small text-success d-block">
                    {stats.slots.total > 0 ? Math.round((stats.slots.available / stats.slots.total) * 100) : 0}% Left
                  </span>
                </div>
              </div>
            </div>

            <div className="col-md-3">
              <div className="bg-card-custom p-4 h-100 d-flex flex-column position-relative overflow-hidden">
                <span className="small text-muted fw-bold text-uppercase">
                  Occupied <i className="bi bi-car-front-fill ms-1" />
                </span>
                <h3 className="fs-2 fw-bold my-2 text-danger text-break">
                  {stats.slots.occupied}
                </h3>
                <div className="mt-auto">
                  <div className="progress bg-danger-subtle mb-2" style={{ height: '6px' }}>
                    <div 
                      className="progress-bar bg-danger" 
                      style={{ width: `${stats.slots.total > 0 ? (stats.slots.occupied / stats.slots.total) * 100 : 0}%` }} 
                    />
                  </div>
                  <span className="small text-danger d-block">
                    {stats.slots.total > 0 ? Math.round((stats.slots.occupied / stats.slots.total) * 100) : 0}% Utilization
                  </span>
                </div>
              </div>
            </div>

            <div className="col-md-3">
              <div className="bg-card-custom p-4 h-100 d-flex flex-column position-relative overflow-hidden">
                <span className="small text-muted fw-bold text-uppercase">
                  Today's Revenue <i className="bi bi-cash-coin ms-1" />
                </span>
                <h3 className="fs-2 fw-bold my-2 text-dark text-break">
                  {formatCurrency(stats.paymentsToday.totalAmount)}
                </h3>
                <div className="mt-auto">
                  <span className="small text-muted-custom">
                    {stats.paymentsToday.transactions} transactions today
                  </span>
                </div>
              </div>
            </div>
          </section>

          {/* Vehicle Types Summary Section (Horizontal) */}
          <section className="mb-4">
            <div className="bg-card-custom p-4">
              <div className="d-flex justify-content-between align-items-center mb-3">
                <h5 className="m-0 fw-bold text-dark">Vehicle Types Distribution</h5>
                <span className="badge bg-success-subtle text-success border border-success-subtle px-3 py-2 fw-semibold">
                  Total Active: {stats.vehicleTypes.total}
                </span>
              </div>
              <div className="row g-3">
                <div className="col-12 col-md-4">
                  <div className="p-3 text-center rounded-4 h-100 d-flex flex-column justify-content-center" style={{ backgroundColor: '#f0fdf4', border: '1px solid #bbf7d0' }}>
                    <h2 className="display-6 fw-bold m-0 text-success">
                      {stats.vehicleTypes.total}
                    </h2>
                    <span className="small fw-semibold text-success">Total Active Vehicles</span>
                  </div>
                </div>
                <div className="col-12 col-md-4">
                  <div className="p-3 rounded-4 h-100 d-flex flex-column justify-content-center" style={{ backgroundColor: '#eff6ff', border: '1px solid #bfdbfe' }}>
                    <div className="d-flex justify-content-between align-items-center mb-1 text-dark">
                      <span className="fw-semibold text-primary">
                        <i className="bi bi-car-front-fill me-2" />Cars
                      </span>
                      <strong className="text-primary fs-5">
                        {stats.vehicleTypes.cars}
                      </strong>
                    </div>
                    <div className="progress bg-white" style={{ height: '8px', borderRadius: '4px' }}>
                      <div className="progress-bar bg-primary" style={{ width: `${stats.vehicleTypes.total > 0 ? Math.round((stats.vehicleTypes.cars / stats.vehicleTypes.total) * 100) : 0}%` }} />
                    </div>
                    <span className="small text-muted-custom mt-1">
                      {stats.vehicleTypes.total > 0 ? Math.round((stats.vehicleTypes.cars / stats.vehicleTypes.total) * 100) : 0}% of active fleet
                    </span>
                  </div>
                </div>
                <div className="col-12 col-md-4">
                  <div className="p-3 rounded-4 h-100 d-flex flex-column justify-content-center" style={{ backgroundColor: '#fffbeb', border: '1px solid #fde68a' }}>
                    <div className="d-flex justify-content-between align-items-center mb-1 text-dark">
                      <span className="fw-semibold text-warning">
                        <i className="bi bi-bicycle me-2" />Motorbikes
                      </span>
                      <strong className="text-warning fs-5">
                        {stats.vehicleTypes.motorbikes}
                      </strong>
                    </div>
                    <div className="progress bg-white" style={{ height: '8px', borderRadius: '4px' }}>
                      <div className="progress-bar bg-warning" style={{ width: `${stats.vehicleTypes.total > 0 ? Math.round((stats.vehicleTypes.motorbikes / stats.vehicleTypes.total) * 100) : 0}%` }} />
                    </div>
                    <span className="small text-muted-custom mt-1">
                      {stats.vehicleTypes.total > 0 ? Math.round((stats.vehicleTypes.motorbikes / stats.vehicleTypes.total) * 100) : 0}% of active fleet
                    </span>
                  </div>
                </div>
              </div>
            </div>
          </section>

          {/* Second row: Breakdown by zone and vertical quick actions */}
          <section className="row g-3 mb-4">
            <div className="col-md-8">
              <div className="bg-card-custom p-4 h-100">
                <h5 className="mb-4 fw-bold text-dark">Occupancy by Zone</h5>
                <div>
                  {stats.zones.length === 0 ? (
                    <div className="text-muted small">No zones available.</div>
                  ) : (
                    stats.zones.map(z => {
                      // Calculate the percentage to determine the bar width and color
                      const pct = z.total > 0 ? Math.round((z.occupied / z.total) * 100) : 0
                      const thresh = capacityThreshold()
                      const barColor = pct >= thresh ? 'bg-danger' : pct >= thresh * 0.625 ? 'bg-warning' : 'bg-success'
                      /* ── Render ───────────────────────── */
                      // Renders the user interface and passes down props
                      return (
                        <div key={z.area_code} className="mb-4">
                          <div className="d-flex justify-content-between small mb-2">
                            <span className="fw-semibold">Zone {z.area_code}</span>
                            <span className="text-muted-custom">{z.occupied}/{z.total} Slots</span>
                          </div>
                          <div className="progress bg-light" style={{ height: '12px', borderRadius: '6px' }}>
                            <div className={`progress-bar ${barColor}`} style={{ width: `${pct}%` }} />
                          </div>
                        </div>
                      )
                    })
                  )}
                </div>
              </div>
            </div>

            <div className="col-md-4">
              <div className="bg-card-custom p-4 h-100">
                <h5 className="mb-4 fw-bold text-dark">Quick Operational Actions</h5>
                <div className="d-flex flex-column gap-2 mb-3">
                  <Link to="/staff/walk-in" className="btn btn-success fw-bold text-start">
                    <i className="bi bi-car-front-fill me-2" /> Start Walk-in Check-in
                  </Link>
                  <Link to="/staff/book" className="btn btn-info text-white fw-bold text-start">
                    <i className="bi bi-calendar-plus-fill me-2" /> Create Customer Booking
                  </Link>
                  <Link to="/staff/qr-scanner" className="btn btn-primary fw-bold text-start">
                    <i className="bi bi-qr-code-scan me-2" /> Open QR Scanner
                  </Link>
                  <Link to="/staff/blacklist" className="btn btn-outline-danger fw-bold text-start">
                    <i className="bi bi-person-fill-slash me-2" /> Manage Blacklist
                  </Link>
                </div>
                <p className="text-muted-custom small mb-0">
                  Perform immediate walk-in check-in, advance bookings, or scan entry/exit QR codes.
                </p>
              </div>
            </div>
          </section>

          {/* Bottom section: The parking map preview */}
          <section className="bg-card-custom p-4">
            <div className="d-flex justify-content-between align-items-center mb-3">
              <div>
                <h5 className="m-0 fw-bold text-dark">Parking Map Preview</h5>
                <p className="small text-muted-custom m-0">Current slot status — use the floor buttons to switch views</p>
              </div>
            </div>

            {/* Render the floor navigation pills so the user can flip between different zones */}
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

            {/* Structured Parking Map Preview */}
            <div className="sp-map-preview-wrapper" style={{ minHeight: '180px' }}>
              {currentZoneSlots.length === 0 ? (
                <div className="text-muted text-center py-4">No slots found or map is loading.</div>
              ) : (() => {
                const BAY_LABELS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
                const isMotorbike = currentZoneSlots[0]?.slotType === "Motorbike"
                const baySize = isMotorbike ? 12 : 10
                const totalBays = Math.ceil(currentZoneSlots.length / baySize)
                const halfBays = Math.ceil(totalBays / 2)

                /* ── Event Handler ───────────────────────── */
                // Manages the renderSlotTile execution logic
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

                  /* ── Render ───────────────────────── */
                  // Renders the user interface and passes down props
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

                /* ── Render ───────────────────────── */
                // Renders the user interface and passes down props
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

            {/* The colour legend sitting at the bottom of the map for quick reference */}
            <div className="d-flex flex-wrap gap-4 small text-dark fw-medium mt-3">
              <div className="d-flex align-items-center">
                <span className="badge bg-light border me-2" style={{ width: '16px', height: '16px' }}>&nbsp;</span>
                Available
              </div>
              <div className="d-flex align-items-center">
                <span className="badge me-2" style={{ background: '#fee2e2', border: '1px solid #fca5a5', width: '16px', height: '16px' }}>&nbsp;</span>
                Occupied
              </div>
              <div className="d-flex align-items-center">
                <span className="badge me-2" style={{ background: '#fef3c7', border: '1px solid #fde68a', width: '16px', height: '16px' }}>&nbsp;</span>
                Reserved
              </div>
              <div className="d-flex align-items-center">
                <span className="badge me-2" style={{ background: '#f1f5f9', border: '1px solid #cbd5e1', width: '16px', height: '16px' }}>&nbsp;</span>
                Maintenance
              </div>
            </div>
          </section>
        </>
      )}
    </AdminLayout>
  )
}
