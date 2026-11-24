import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import PageHeader from '../../components/PageHeader'
import StatCard from '../../components/StatCard'
import { useAuth } from '../../hooks/useAuth'
import { requestJson } from '../admin/adminApi'
import { ENDPOINTS } from '../../api/endpoints'
import { DonutChart } from '../admin/AnalyticsCharts'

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
    bookingId: number
    licensePlate: string
    checkInTime: string
  }>
}

function todayDateKey(): string {
  const now = new Date()
  const year = now.getFullYear()
  const month = String(now.getMonth() + 1).padStart(2, '0')
  const day = String(now.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

const CHART_COLORS = ['#0d9488', '#0ea5e9', '#f59e0b', '#6366f1', '#ec4899']

export default function StaffDashboardPage() {
  const { role } = useAuth()

  const [data, setData] = useState<DashboardData | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [lastUpdated, setLastUpdated] = useState<string>('')

  useEffect(() => {
    let mounted = true

    async function loadDashboard() {
      try {
        setLoading(true)
        const todayKey = todayDateKey()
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

    void loadDashboard()

    return () => {
      mounted = false
    }
  }, [])

  const quickActions = (
    <div className="d-flex flex-wrap gap-2">
      {(role === 'manager' || role === 'staff') && (
        <Link to="/staff/book" className="btn btn-sm btn-success">
          Create Booking
        </Link>
      )}
    </div>
  )

  return (
    <>
      <PageHeader
        title="Staff Dashboard"
        description="Internal operations"
        action={quickActions}
      />

      {error && (
        <div className="alert alert-danger rounded-4 p-3" role="alert">
          {error}
        </div>
      )}

      {loading && !data ? (
        <div className="text-muted py-4">Loading dashboard data...</div>
      ) : (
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
                            <th>Booking ID</th>
                            <th>License Plate</th>
                            <th>Check-in Time</th>
                          </tr>
                        </thead>
                        <tbody>
                          {data.activeVehicles.map((v) => (
                            <tr key={v.bookingId}>
                              <td className="fw-semibold">#{v.bookingId}</td>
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
