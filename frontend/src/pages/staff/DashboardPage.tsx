import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import PageHeader from '../../components/PageHeader'
import StatCard from '../../components/StatCard'
import { useAuth } from '../../hooks/useAuth'
import { requestJson } from '../admin/adminApi'
import { ENDPOINTS } from '../../api/endpoints'
import { DonutChart } from '../admin/AnalyticsCharts'
import {
  addDays,
  effectiveOf,
  formatDayShort,
  formatRangeClock,
  listMyCurrent,
  shiftDisplayName,
  statusLabel,
  toDateKey,
  type StaffAssignment,
} from '../admin/shiftAssignmentApi'

type DashboardData = {
  reservations: {
    total: number
    awaitingArrival: number
    todayScheduled: number
    advancePipeline: number
    overdue: number
  }
  sessions: {
    total: number
    active: number
    completed: number
    averageDurationMinutes: number
  }
  vehicleTypes: Array<{ label: string; count: number }>
  activeVehicles: Array<{
    ticketId: number
    licensePlate: string
    checkInTime: string
  }>
}

function statusClass(status: string): string {
  const upper = (status || '').toUpperCase()
  if (upper === 'WAITING' || upper === 'SCHEDULED') return 'status-scheduled'
  if (upper === 'ON_DUTY' || upper === 'ACTIVE') return 'status-active'
  if (upper === 'DONE' || upper === 'COMPLETED') return 'status-completed'
  if (upper === 'REMOVED' || upper === 'CANCELLED') return 'status-cancelled'
  return ''
}

function formatDuration(ms: number): string {
  const totalMin = Math.max(0, Math.round(ms / 60000))
  const hours = Math.floor(totalMin / 60)
  const mins = totalMin % 60
  if (hours >= 24) {
    const days = Math.floor(hours / 24)
    const remH = hours % 24
    return remH > 0 ? `${days}d ${remH}h` : `${days}d`
  }
  if (hours > 0) return mins > 0 ? `${hours}h ${mins}m` : `${hours}h`
  return `${mins}m`
}

function shiftCountdown(row: StaffAssignment, now = Date.now()): string {
  const status = effectiveOf(row)
  const start = Date.parse(String(row.startAt).replace(' ', 'T'))
  const end = Date.parse(String(row.endAt).replace(' ', 'T'))
  if (status === 'WAITING' && Number.isFinite(start) && start > now) {
    return `Starts in ${formatDuration(start - now)}`
  }
  if (status === 'ON_DUTY' && Number.isFinite(end) && end > now) {
    return `On duty · ${formatDuration(end - now)} left`
  }
  return ''
}

function nextShiftSummary(row: StaffAssignment): string {
  const startKey = String(row.startAt).slice(0, 10)
  const today = toDateKey(new Date())
  const time = String(row.startAt).slice(11, 16)
  let when = `${formatDayShort(startKey).weekday} ${time}`
  if (startKey === today) when = `Today ${time}`
  else if (startKey === addDays(today, 1)) when = `Tomorrow ${time}`
  return `Next: ${when} · Duty ${row.dutyType || 'BOTH'}`
}

const CHART_COLORS = ['#0d9488', '#0ea5e9', '#f59e0b', '#6366f1', '#ec4899']

export default function StaffDashboardPage() {
  const { role } = useAuth()

  const [data, setData] = useState<DashboardData | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [lastUpdated, setLastUpdated] = useState<string>('')

  const [todayShift, setTodayShift] = useState<StaffAssignment | null>(null)
  const [nextShift, setNextShift] = useState<StaffAssignment | null>(null)
  const [nowTick, setNowTick] = useState(() => Date.now())

  useEffect(() => {
    let mounted = true

    async function loadAssignedDashboard() {
      try {
        setLoading(true)
        const snapshot = await listMyCurrent()
        if (!mounted) return

        const todayKey = toDateKey(new Date())
        const shift = snapshot.current
          || snapshot.today.find((row) => effectiveOf(row) === 'ON_DUTY')
          || snapshot.today.find((row) => effectiveOf(row) === 'WAITING')
          || snapshot.today.find((row) => effectiveOf(row) === 'DONE')
          || null
        setTodayShift(shift)
        setNextShift(
          snapshot.next && (!shift || snapshot.next.assignmentId !== shift.assignmentId)
            ? snapshot.next
            : null,
        )

        if (!shift) {
          setData(null)
          setLastUpdated('')
          setError('')
          return
        }

        const query = new URLSearchParams({
          startDate: todayKey,
          endDate: todayKey,
        })
        const dashboard = await requestJson<DashboardData>(
          `${ENDPOINTS.dashboard.staff}?${query.toString()}`,
        )
        if (!mounted) return

        setData(dashboard)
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
    const tick = window.setInterval(() => setNowTick(Date.now()), 30_000)

    return () => {
      mounted = false
      window.clearInterval(tick)
    }
  }, [])

  return (
    <>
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
            <div className="fw-bold">{shiftDisplayName(todayShift)}</div>
            <div className="sp-my-shift-time mt-1">
              {formatRangeClock(todayShift.startAt, todayShift.endAt)}
            </div>
            {shiftCountdown(todayShift, nowTick) ? (
              <div className="small text-muted mt-1">{shiftCountdown(todayShift, nowTick)}</div>
            ) : null}
            <div className="d-flex flex-wrap gap-2 mt-2">
              <span className="sp-shift-scope-pill">
                <i className="bi bi-shield-check" />
                Duty: {todayShift.dutyType || 'BOTH'}
              </span>
            </div>
            <div className="small mt-2">
              <span className={`sp-badge ${statusClass(effectiveOf(todayShift))}`}>
                {statusLabel(effectiveOf(todayShift))}
              </span>
            </div>
          </div>
          <div className="d-flex flex-wrap gap-2">
            <Link to="/staff/book" className="btn btn-sm btn-success">
              Create Booking
            </Link>
            {(role === 'staff' || role === 'attendant') && (
              <>
                <Link to="/staff/qr-scanner" className="btn btn-sm btn-outline-primary">
                  QR Scanner
                </Link>
                <Link to="/staff/schedule" className="btn btn-sm btn-outline-secondary">
                  View week
                </Link>
              </>
            )}
          </div>
        </div>
      )}

      {!loading && !todayShift && !error && (
        <div className="sp-no-shift-state mb-4" role="status">
          <i className="bi bi-calendar2-x" />
          <div>
            <strong>No shift assigned today</strong>
            <span>
              {nextShift
                ? nextShiftSummary(nextShift)
                : 'Dashboard data will appear once a shift is assigned to you.'}
            </span>
            {(role === 'staff' || role === 'attendant') && (
              <Link to="/staff/schedule" className="d-inline-block mt-2 small fw-semibold">
                View week schedule
              </Link>
            )}
          </div>
        </div>
      )}

      {todayShift && (
        <>
          <div className="row g-3 mb-4">
            <StatCard
              label="Active Sessions"
              value={data ? data.sessions.active : '-'}
              icon="bi-car-front-fill"
              color="text-primary"
              subtitle="Currently parked"
            />
            <StatCard
              label="Completed Today"
              value={data ? data.sessions.completed : '-'}
              icon="bi-check-circle-fill"
              color="text-success"
              subtitle="Checked out sessions"
            />
            <StatCard
              label="Upcoming Arrivals"
              value={data ? data.reservations.awaitingArrival : '-'}
              icon="bi-clock-history"
              color="text-warning"
              subtitle="Expected within 30 min"
            />
            <StatCard
              label="Open Reservations"
              value={data ? data.reservations.total : '-'}
              icon="bi-calendar-check-fill"
              subtitle="Total active queue"
            />
          </div>

          <div className="row g-3 mb-4">
            <div className="col-12 col-xl-4">
              <div className="card border-0 shadow-sm h-100">
                <div className="card-body">
                  <h2 className="h5 mb-1 fw-bold">Sessions by Vehicle Type</h2>
                  <p className="small text-muted mb-3">Parking traffic recorded today.</p>

                  {loading && !data && <div className="text-muted">Loading session data...</div>}

                  {data && (
                    <>
                      <DonutChart
                        centerLabel="sessions"
                        centerValue={String(data.sessions.total)}
                        data={(data.vehicleTypes || []).map((row, idx) => ({
                          label: row.label,
                          value: row.count,
                          color: CHART_COLORS[idx % CHART_COLORS.length],
                        }))}
                      />
                      <div className="sp-card-footnote">
                        <i className="bi bi-stopwatch" /> Avg duration: {data.sessions.averageDurationMinutes} min
                      </div>
                    </>
                  )}

                  {lastUpdated && (
                    <div className="text-muted small mt-4">Last updated {lastUpdated}</div>
                  )}
                </div>
              </div>
            </div>

            <div className="col-12 col-xl-8">
              <div className="card border-0 shadow-sm h-100">
                <div className="card-body">
                  <div className="d-flex justify-content-between align-items-center mb-3">
                    <div>
                      <h2 className="h5 m-0 fw-bold text-dark">Active Vehicles Inside</h2>
                      <p className="small text-muted m-0">Currently checked-in vehicles awaiting check-out</p>
                    </div>
                  </div>

                  {!data || data.activeVehicles.length === 0 ? (
                    <div className="text-muted text-center py-4">No active vehicles parked right now.</div>
                  ) : (
                    <div className="table-responsive">
                      <table className="table table-hover align-middle mb-0">
                        <thead>
                          <tr>
                            <th>Ticket ID</th>
                            <th>License Plate</th>
                            <th>Check-in Time</th>
                          </tr>
                        </thead>
                        <tbody>
                          {data.activeVehicles.map((v) => (
                            <tr key={v.ticketId}>
                              <td className="fw-semibold">#{v.ticketId}</td>
                              <td className="font-monospace">{v.licensePlate}</td>
                              <td className="text-muted small">{v.checkInTime}</td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  )}
                </div>
              </div>
            </div>
          </div>
        </>
      )}
    </>
  )
}
