import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import PageHeader from '../../components/PageHeader'
import StatCard from '../../components/StatCard'
import { requestJson } from '../admin/adminApi'
import { ENDPOINTS } from '../../api/endpoints'
import { DonutChart } from '../admin/AnalyticsCharts'

type DashboardData = {
  customers: number
  vehicles: number
  systemTotals: {
    vehicleTypes: number
    customerAccounts: number
    staffAccounts: number
  }
  operationalSignals: {
    blacklistedAccounts: number
    feedbacks: number
  }
  registeredVehicleTypes?: Array<{ label: string; count: number }>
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
      <Link to="/staff/blacklist" className="btn btn-sm btn-outline-secondary">
        Blacklist &amp; Reports
      </Link>
      <Link to="/admin/customer-feedback" className="btn btn-sm btn-outline-primary">
        Customer Feedback
      </Link>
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
              label="Registered Vehicles Today"
              value={data ? data.vehicles : '-'}
              icon="bi-car-front-fill"
              color="text-primary"
              subtitle="Added today"
            />
            <StatCard
              label="New Customers Today"
              value={data ? data.customers : '-'}
              icon="bi-person-plus-fill"
              color="text-success"
              subtitle="Registered today"
            />
            <StatCard
              label="Feedback Today"
              value={data ? data.operationalSignals.feedbacks : '-'}
              icon="bi-chat-left-text-fill"
              color="text-info"
              subtitle="Customer submissions"
            />
            <StatCard
              label="New Blacklists Today"
              value={data ? data.operationalSignals.blacklistedAccounts : '-'}
              icon="bi-shield-fill-x"
              color="text-danger"
              subtitle="Restrictions created today"
            />
          </div>

          <div className="row g-3 mb-4">
            <div className="col-12 col-xl-5">
              <div className="card border-0 shadow-sm h-100">
                <div className="card-body">
                  <h2 className="h5 mb-1 fw-bold">Vehicles Registered by Type</h2>
                  <p className="small text-muted mb-3">New vehicles registered today.</p>

                  {data && (
                    <DonutChart
                      centerLabel="vehicles"
                      centerValue={String(data.vehicles)}
                      data={(data.registeredVehicleTypes || []).map((row, idx) => ({
                        label: row.label,
                        value: row.count,
                        color: CHART_COLORS[idx % CHART_COLORS.length],
                      }))}
                    />
                  )}

                  {lastUpdated && (
                    <div className="text-muted small mt-4">Last updated {lastUpdated}</div>
                  )}
                </div>
              </div>
            </div>

            <div className="col-12 col-xl-7">
              <div className="card border-0 shadow-sm h-100">
                <div className="card-body">
                  <div className="d-flex justify-content-between align-items-center mb-3">
                    <div>
                      <h2 className="h5 m-0 fw-bold text-dark">System Totals</h2>
                      <p className="small text-muted m-0">Active operational directory totals</p>
                    </div>
                  </div>
                  <div className="row g-3">
                    <div className="col-md-4">
                      <div className="p-3 rounded-3 bg-light">
                        <div className="small text-muted">Customer Accounts</div>
                        <div className="fs-4 fw-bold text-dark">{data ? data.systemTotals.customerAccounts : '-'}</div>
                      </div>
                    </div>
                    <div className="col-md-4">
                      <div className="p-3 rounded-3 bg-light">
                        <div className="small text-muted">Vehicle Types</div>
                        <div className="fs-4 fw-bold text-dark">{data ? data.systemTotals.vehicleTypes : '-'}</div>
                      </div>
                    </div>
                    <div className="col-md-4">
                      <div className="p-3 rounded-3 bg-light">
                        <div className="small text-muted">Staff Accounts</div>
                        <div className="fs-4 fw-bold text-dark">{data ? data.systemTotals.staffAccounts : '-'}</div>
                      </div>
                    </div>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </>
      )}
    </>
  )
}
