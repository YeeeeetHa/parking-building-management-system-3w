import { useCallback, useEffect, useMemo, useState } from 'react'
import { AdminLayout, Alert } from './adminShared'
import { requestJson } from './adminApi'
import AnalyticsFilterBar from './AnalyticsFilterBar'
import {
  analyticsQuery,
  defaultAnalyticsFilters,
  formatVnd,
  numberValue,
  type AnalyticsFilterOptions,
  type AnalyticsFilters,
  type MetricRow,
} from './analytics'
import './adminPages.css'

type DashboardData = {
  startDate: string
  endDate: string
  customers: number
  vehicles: number
  slots: { total: number; available: number; occupied: number; reserved: number }
  sessions: { total: number; active: number; completed: number; averageDurationMinutes: number }
  revenue: {
    settledTransactions: number
    settledAmount: number
    refundCount: number
    refundAmount: number
    adjustmentCount: number
    adjustmentAmount: number
  }
  monthlyPasses: { purchased: number; active: number }
  vehicleTypes: { total: number; items: MetricRow[] }
  zones: Array<{
    areaId: number
    areaCode: string
    floorCode: string
    total: number
    occupied: number
  }>
}

export default function DashboardPage() {
  const [filters, setFilters] = useState<AnalyticsFilters>(() => defaultAnalyticsFilters())
  const [options, setOptions] = useState<AnalyticsFilterOptions | null>(null)
  const [data, setData] = useState<DashboardData | null>(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')

  const loadDashboard = useCallback(async () => {
    setError('')
    if (!filters.startDate || !filters.endDate || filters.startDate > filters.endDate) {
      setError('Select a valid date range before applying filters.')
      return
    }
    setLoading(true)
    try {
      const query = analyticsQuery(filters)
      setData(await requestJson<DashboardData>(`/api/v1/staff/dashboard?${query}`))
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : 'Dashboard data failed to load.')
    } finally {
      setLoading(false)
    }
  }, [filters])

  useEffect(() => {
    requestJson<AnalyticsFilterOptions>('/api/v1/admin/analytics/filters')
      .then(setOptions)
      .catch((requestError) => {
        setError(requestError instanceof Error ? requestError.message : 'Analytics filters failed to load.')
      })
  }, [])

  useEffect(() => {
    void loadDashboard()
  }, []) // oxlint-disable-line react-hooks/exhaustive-deps

  const occupancyRate = useMemo(() => {
    if (!data?.slots.total) return 0
    return Math.round((data.slots.occupied / data.slots.total) * 100)
  }, [data])

  return (
    <AdminLayout>
      <header className="sp-page-header">
        <div>
          <h1>Dashboard</h1>
          <p>Operational and financial metrics from live sessions and verified payments.</p>
        </div>
      </header>

      <Alert message={error} />
      <AnalyticsFilterBar
        filters={filters}
        loading={loading}
        options={options}
        onChange={setFilters}
        onSubmit={() => void loadDashboard()}
      />

      {!data && loading && <div className="text-muted">Loading dashboard...</div>}

      {data && (
        <>
          <section className="row g-3 mb-4">
            <Metric label="Customers" value={data.customers} sub="created in selected period" />
            <Metric label="Vehicles" value={data.vehicles} sub="registered in selected period" />
            <Metric label="Sessions" value={data.sessions.total} sub={`${data.sessions.completed} completed`} />
            <Metric
              label="Average Duration"
              value={`${Math.round(numberValue(data.sessions.averageDurationMinutes))} min`}
              sub="completed sessions"
            />
          </section>

          <section className="row g-3 mb-4">
            <Metric label="Total Slots" value={data.slots.total} sub="active filtered capacity" />
            <Metric label="Available" value={data.slots.available} sub="ready for allocation" color="text-success" />
            <Metric label="Occupied" value={data.slots.occupied} sub={`${occupancyRate}% current occupancy`} color="text-danger" />
            <Metric label="Reserved" value={data.slots.reserved} sub="held for bookings" color="text-warning" />
          </section>

          <section className="row g-3 mb-4">
            <Metric
              label="Verified Revenue"
              value={formatVnd(data.revenue.settledAmount)}
              sub={`${data.revenue.settledTransactions} settled payments`}
              color="text-success"
              width="col-lg-4"
            />
            <Metric
              label="Refunds"
              value={formatVnd(data.revenue.refundAmount)}
              sub={`${data.revenue.refundCount} posted refunds — excluded from revenue`}
              color="text-danger"
              width="col-lg-4"
            />
            <Metric
              label="Other Adjustments"
              value={formatVnd(data.revenue.adjustmentAmount)}
              sub={`${data.revenue.adjustmentCount} posted adjustments — shown separately`}
              color="text-primary"
              width="col-lg-4"
            />
          </section>

          <section className="row g-3 mb-4">
            <div className="col-lg-7">
              <div className="sp-card p-4 h-100">
                <h2 className="h5 fw-bold text-dark mb-1">Occupancy by Floor and Zone</h2>
                <p className="small text-muted mb-4">Current slot state after facility filters.</p>
                {data.zones.length === 0 && <p className="text-muted">No matching zones.</p>}
                {data.zones.map((zone) => {
                  const percent = zone.total ? Math.round((zone.occupied / zone.total) * 100) : 0
                  return (
                    <div className="mb-3" key={zone.areaId}>
                      <div className="d-flex justify-content-between small mb-1">
                        <strong>{zone.floorCode} / {zone.areaCode}</strong>
                        <span>{zone.occupied} / {zone.total} ({percent}%)</span>
                      </div>
                      <div className="progress" style={{ height: 10 }}>
                        <div
                          className={`progress-bar ${percent >= 80 ? 'bg-danger' : percent >= 50 ? 'bg-warning' : 'bg-success'}`}
                          style={{ width: `${percent}%` }}
                        />
                      </div>
                    </div>
                  )
                })}
              </div>
            </div>

            <div className="col-lg-5">
              <div className="sp-card p-4 h-100">
                <h2 className="h5 fw-bold text-dark mb-1">Sessions by Vehicle Type</h2>
                <p className="small text-muted mb-4">Sessions started in the selected period.</p>
                {data.vehicleTypes.items.length === 0 && <p className="text-muted">No matching sessions.</p>}
                {data.vehicleTypes.items.map((row) => (
                  <div className="d-flex justify-content-between border-bottom py-2" key={row.label}>
                    <span>{row.label}</span>
                    <strong>{row.count}</strong>
                  </div>
                ))}
                <div className="rounded-4 bg-light p-3 mt-4">
                  <div className="d-flex justify-content-between">
                    <span>Monthly passes purchased</span><strong>{data.monthlyPasses.purchased}</strong>
                  </div>
                  <div className="d-flex justify-content-between mt-2">
                    <span>Active among new passes</span><strong>{data.monthlyPasses.active}</strong>
                  </div>
                </div>
              </div>
            </div>
          </section>
        </>
      )}
    </AdminLayout>
  )
}

function Metric({
  color = '',
  label,
  sub,
  value,
  width = 'col-md-3',
}: {
  color?: string
  label: string
  sub: string
  value: number | string
  width?: string
}) {
  return (
    <div className={width}>
      <div className="sp-stat-card">
        <span className="sp-stat-label">{label}</span>
        <h2 className={`sp-stat-value ${color}`}>{value}</h2>
        <span className="sp-stat-sub">{sub}</span>
      </div>
    </div>
  )
}
