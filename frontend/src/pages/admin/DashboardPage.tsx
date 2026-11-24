import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { Alert } from './adminShared'
import { requestJson } from './adminApi'
import { ENDPOINTS } from '../../api/endpoints'
import AnalyticsFilterBar from './AnalyticsFilterBar'
import { AnalyticsCard } from './AnalyticsCharts'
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

export default function DashboardPage() {
  const [filters, setFilters] = useState<AnalyticsFilters>(() => {
    const defaults = defaultAnalyticsFilters()
    return { ...defaults, startDate: defaults.endDate }
  })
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
      const query = analyticsQuery(selectedFilters)
      setData(await requestJson<DashboardData>(`${ENDPOINTS.dashboard.staff}?${query}`))
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : 'Dashboard data failed to load.')
    } finally {
      setLoading(false)
    }
  }, [filters])

  useEffect(() => {
    requestJson<AnalyticsFilterOptions>(ENDPOINTS.reports.filters)
      .then(setOptions)
      .catch((requestError) => {
        setError(requestError instanceof Error ? requestError.message : 'Analytics filters failed to load.')
      })
  }, [])

  useEffect(() => {
    void loadDashboard()
  }, []) // oxlint-disable-line react-hooks/exhaustive-deps

  function resetFilters() {
    const defaults = defaultAnalyticsFilters()
    const reset = { ...defaults, startDate: defaults.endDate }
    setFilters(reset)
    void loadDashboard(reset)
  }

  return (
    <>
      <header className="sp-page-header">
        <div>
          <h1>System Overview</h1>
          <p>Operational metrics across registered vehicles, customer accounts, and support signals.</p>
        </div>
      </header>

      <Alert message={error} />

      <section className="sp-general-overview" aria-labelledby="general-overview-title">
        <div className="sp-section-heading">
          <div>
            <h2 id="general-overview-title">General</h2>
            <p>Current totals across the entire parking system, independent of the selected date range.</p>
          </div>
          <span><i className="bi bi-globe2" /> System-wide</span>
        </div>
        <div className="sp-system-total-grid" aria-label="System totals">
          <SystemTotal icon="bi-car-front-fill" label="Vehicle types" value={data?.systemTotals.vehicleTypes} tone="cyan" to="/admin/facility" />
          <SystemTotal icon="bi-person-badge-fill" label="Customer accounts" value={data?.systemTotals.customerAccounts} tone="teal" to="/admin/customers" />
          <SystemTotal icon="bi-people-fill" label="Staff accounts" value={data?.systemTotals.staffAccounts} tone="violet" />
        </div>
      </section>

      <section className="sp-card sp-dashboard-filtered-block" aria-label="Filtered dashboard metrics">
        <AnalyticsFilterBar
          filters={filters}
          loading={loading}
          options={options}
          onChange={setFilters}
          onReset={resetFilters}
          onSubmit={(selectedFilters) => void loadDashboard(selectedFilters)}
        />

        {!data && loading && <div className="sp-loading-state"><span className="spinner-border spinner-border-sm" /> Loading dashboard...</div>}

        {data && (
          <div className="sp-dashboard-filtered-content">
          <section className="sp-visual-stat-grid sp-dashboard-stat-grid">
            <Link className="sp-dashboard-card-link" to="/admin/vehicles">
              <article className="sp-visual-stat sp-tone-violet sp-vehicle-overview-stat">
                <div className="sp-visual-stat-icon"><i className="bi bi-car-front-fill" /></div>
                <div className="sp-visual-stat-copy">
                  <span>New vehicles registered</span>
                  <strong>{data.vehicles}</strong>
                  <small>Vehicles added in this period</small>
                  <div className="sp-vehicle-type-breakdown" aria-label="New vehicles by type">
                    {data.registeredVehicleTypes?.length ? data.registeredVehicleTypes.map((item) => (
                      <div key={item.label} title={`${item.label}: ${item.count}`}>
                        <span>{item.label}</span>
                        <strong>{item.count}</strong>
                      </div>
                    )) : <small>No new vehicles by type</small>}
                  </div>
                </div>
              </article>
            </Link>
          </section>

          <section className="sp-dashboard-overview sp-dashboard-overview-compact">
            <AnalyticsCard
              className="sp-operational-counts-card"
              title="Operational Overview"
              subtitle="Signals and exception events recorded within the selected period."
            >
              <div className="sp-operational-categories">
                <div className="sp-operational-category">
                  <div className="sp-operational-count-grid sp-operational-customer-grid">
                    <OperationalCount icon="bi-person-plus-fill" label="New Customers" value={data.customers} tone="teal" to="/admin/customers" />
                    <OperationalCount icon="bi-chat-left-text-fill" label="Period Feedback" value={data.operationalSignals.feedbacks} tone="blue" to="/admin/customer-feedback" />
                    <OperationalCount icon="bi-shield-fill-x" label="New Blacklists" value={data.operationalSignals.blacklistedAccounts} tone="rose" to="/staff/blacklist" />
                  </div>
                </div>
              </div>
            </AnalyticsCard>
          </section>
          </div>
        )}
      </section>
    </>
  )
}

function SystemTotal({
  icon,
  label,
  tone,
  to,
  value,
}: {
  icon: string
  label: string
  tone: string
  to?: string
  value?: number
}) {
  const content = (
    <>
      <span><i className={`bi ${icon}`} /></span>
      <div><strong>{value ?? '—'}</strong><small>{label}</small></div>
    </>
  )
  return to ? (
    <Link className={`sp-system-total sp-system-total-${tone}`} to={to}>
      {content}
    </Link>
  ) : (
    <div className={`sp-system-total sp-system-total-${tone}`}>
      {content}
    </div>
  )
}

function OperationalCount({
  icon,
  label,
  tone,
  to,
  value,
}: {
  icon: string
  label: string
  tone: string
  to: string
  value: number
}) {
  return (
    <Link className={`sp-operational-count sp-operational-count-${tone}`} to={to}>
      <span><i className={`bi ${icon}`} /></span>
      <div><strong>{value}</strong><small>{label}</small></div>
    </Link>
  )
}
