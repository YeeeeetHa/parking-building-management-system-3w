import { useCallback, useEffect, useMemo, useState } from 'react'
import { AdminLayout, Alert } from './adminShared'
import { requestJson } from './adminApi'
import AnalyticsFilterBar from './AnalyticsFilterBar'
import {
  AnalyticsCard,
  DonutChart,
  HorizontalBarChart,
  VisualStat,
} from './AnalyticsCharts'
import {
  analyticsQuery,
  defaultAnalyticsFilters,
  formatDurationMinutes,
  formatVnd,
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
    bookingTransactions: number
    bookingAmount: number
    monthlyPassTransactions: number
    monthlyPassAmount: number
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
    return Math.round((data.slots.occupied / data.slots.total) * 1000) / 10
  }, [data])

  return (
    <AdminLayout>
      <header className="sp-page-header">
        <div>
          <h1>System Overview</h1>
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

      {!data && loading && <div className="sp-loading-state"><span className="spinner-border spinner-border-sm" /> Loading dashboard...</div>}

      {data && (
        <>
          <section className="sp-visual-stat-grid">
            <VisualStat icon="bi-people-fill" label="New customers" value={data.customers} sub="Accounts created in this period" tone="blue" />
            <VisualStat icon="bi-car-front-fill" label="New registered vehicles" value={data.vehicles} sub="Vehicles added in this period" tone="violet" />
            <VisualStat
              icon="bi-signpost-split-fill"
              label="Parking sessions"
              value={data.sessions.total}
              sub={`${data.sessions.completed} completed · ${data.sessions.active} active`}
              tone="teal"
              progress={data.sessions.total ? (data.sessions.completed / data.sessions.total) * 100 : 0}
            />
            <VisualStat
              icon="bi-clock-history"
              label="Average duration"
              value={formatDurationMinutes(data.sessions.averageDurationMinutes)}
              sub="Across completed sessions"
              tone="amber"
            />
          </section>

          <section className="sp-dashboard-overview">
            <AnalyticsCard title="Live slot occupancy" subtitle="Current state across the filtered facility.">
              <DonutChart
                centerLabel="occupied"
                centerValue={`${occupancyRate}%`}
                data={[
                  { label: 'Available', value: data.slots.available, color: '#14b8a6' },
                  { label: 'Occupied', value: data.slots.occupied, color: '#ef4444' },
                  { label: 'Reserved', value: data.slots.reserved, color: '#f59e0b' },
                ]}
              />
              <div className="sp-card-footnote"><i className="bi bi-p-square-fill" /> {data.slots.total} active slots in filtered capacity</div>
            </AnalyticsCard>

            <AnalyticsCard title="Session completion" subtitle="Progress of sessions started in the selected period.">
              <DonutChart
                centerLabel="sessions"
                centerValue={String(data.sessions.total)}
                data={[
                  { label: 'Completed', value: data.sessions.completed, color: '#0f766e' },
                  { label: 'Active', value: data.sessions.active, color: '#0ea5e9' },
                  {
                    label: 'Other',
                    value: Math.max(0, data.sessions.total - data.sessions.completed - data.sessions.active),
                    color: '#cbd5e1',
                  },
                ]}
              />
            </AnalyticsCard>

            <AnalyticsCard className="sp-revenue-spotlight" title="Total revenue" subtitle="Booking and monthly-pass revenue from verified payments.">
              <div className="sp-revenue-main">
                <span><i className="bi bi-wallet2" /></span>
                <div><strong>{formatVnd(data.revenue.settledAmount)}</strong><small>{data.revenue.settledTransactions} verified transactions</small></div>
              </div>
              <div className="sp-revenue-breakdown">
                <div>
                  <span className="sp-exception-icon"><i className="bi bi-ticket-perforated-fill" /></span>
                  <span>Booking revenue<small>{data.revenue.bookingTransactions} payments</small></span>
                  <strong>{formatVnd(data.revenue.bookingAmount)}</strong>
                </div>
                <div>
                  <span className="sp-exception-icon"><i className="bi bi-calendar2-check-fill" /></span>
                  <span>Monthly-pass revenue<small>{data.revenue.monthlyPassTransactions} purchases / renewals</small></span>
                  <strong>{formatVnd(data.revenue.monthlyPassAmount)}</strong>
                </div>
              </div>
              <div className="sp-revenue-exceptions">
                <div><span className="sp-exception-icon danger"><i className="bi bi-arrow-counterclockwise" /></span><span>Refunds<small>{data.revenue.refundCount} posted</small></span><strong>{formatVnd(data.revenue.refundAmount)}</strong></div>
                <div><span className="sp-exception-icon blue"><i className="bi bi-sliders" /></span><span>Adjustments<small>{data.revenue.adjustmentCount} posted</small></span><strong>{formatVnd(data.revenue.adjustmentAmount)}</strong></div>
              </div>
            </AnalyticsCard>
          </section>

          <section className="sp-dashboard-charts">
            <AnalyticsCard title="Occupancy by floor & zone" subtitle="Live occupancy percentage and capacity breakdown by zone.">
              <HorizontalBarChart
                maxValue={100}
                data={data.zones.map((zone) => {
                  const percent = zone.total ? Math.round((zone.occupied / zone.total) * 1000) / 10 : 0
                  return {
                    label: `Zone ${zone.areaCode} (${zone.floorCode})`,
                    value: percent,
                    meta: `${zone.occupied} / ${zone.total} occupied · ${percent}%`,
                    color: percent >= 80 ? '#ef4444' : percent >= 50 ? '#f59e0b' : '#14b8a6',
                  }
                })}
              />
            </AnalyticsCard>

            <AnalyticsCard title="Sessions by vehicle type" subtitle="Traffic mix during the selected period.">
              <HorizontalBarChart data={data.vehicleTypes.items.map((row) => ({ label: row.label, value: row.count }))} />
              <div className="sp-pass-summary">
                <span><i className="bi bi-credit-card-2-front-fill" /></span>
                <div><small>Monthly passes purchased</small><strong>{data.monthlyPasses.purchased}</strong></div>
                <div><small>Active new passes</small><strong>{data.monthlyPasses.active}</strong></div>
              </div>
            </AnalyticsCard>
          </section>
        </>
      )}
    </AdminLayout>
  )
}
