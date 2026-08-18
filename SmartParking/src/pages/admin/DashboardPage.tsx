import { useCallback, useEffect, useMemo, useState } from 'react'
import { AdminLayout, Alert } from './adminShared'
import { requestJson } from './adminApi'
import AnalyticsFilterBar from './AnalyticsFilterBar'
import {
  AnalyticsCard,
  DonutChart,
  VisualStat,
} from './AnalyticsCharts'
import {
  analyticsQuery,
  defaultAnalyticsFilters,
  type AnalyticsFilterOptions,
  type AnalyticsFilters,
} from './analytics'
import './adminPages.css'

type DashboardData = {
  startDate: string
  endDate: string
  customers: number
  vehicles: number
  slots: { total: number; available: number; occupied: number; reserved: number }
  sessions: { total: number; active: number; completed: number }
}

export default function DashboardPage() {
  const [filters, setFilters] = useState<AnalyticsFilters>(() => defaultAnalyticsFilters())
  const [options, setOptions] = useState<AnalyticsFilterOptions | null>(null)
  const [data, setData] = useState<DashboardData | null>(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')

  const loadDashboard = useCallback(async (selectedFilters = filters) => {
    setError('')
    if (!selectedFilters.allTimes && (!selectedFilters.startDate || !selectedFilters.endDate
      || selectedFilters.startDate > selectedFilters.endDate)) {
      setError('Select a valid date range before applying filters.')
      return
    }
    setLoading(true)
    try {
      const query = analyticsQuery({ ...selectedFilters, revenueSource: '' })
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
        onSubmit={(selectedFilters) => void loadDashboard(selectedFilters)}
        showRevenueSource={false}
      />

      {!data && loading && <div className="sp-loading-state"><span className="spinner-border spinner-border-sm" /> Loading dashboard...</div>}

      {data && (
        <>
          <section className="sp-visual-stat-grid sp-dashboard-stat-grid">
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
          </section>

          <section className="sp-dashboard-overview sp-dashboard-overview-compact">
            <AnalyticsCard title="Total slot status" subtitle="Current state across the filtered facility.">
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

            <AnalyticsCard title="Facility structure" subtitle="Current parking hierarchy configured in the system.">
              <div className="sp-facility-summary">
                <article className="sp-facility-stat sp-facility-stat-building">
                  <span><i className="bi bi-buildings-fill" /></span>
                  <div>
                    <strong>{options ? options.buildings.length : '—'}</strong>
                    <p>Buildings</p>
                    <small>Parking facilities</small>
                  </div>
                </article>
                <article className="sp-facility-stat sp-facility-stat-floor">
                  <span><i className="bi bi-layers-fill" /></span>
                  <div>
                    <strong>{options ? options.floors.length : '—'}</strong>
                    <p>Floors</p>
                    <small>Configured levels</small>
                  </div>
                </article>
                <article className="sp-facility-stat sp-facility-stat-zone">
                  <span><i className="bi bi-grid-3x3-gap-fill" /></span>
                  <div>
                    <strong>{options ? options.areas.length : '—'}</strong>
                    <p>Zones</p>
                    <small>Parking areas</small>
                  </div>
                </article>
              </div>
            </AnalyticsCard>
          </section>
        </>
      )}
    </AdminLayout>
  )
}
