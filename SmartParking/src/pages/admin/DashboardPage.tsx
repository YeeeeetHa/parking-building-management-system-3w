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
  systemTotals: {
    buildings: number
    floors: number
    zones: number
    passTypes: number
    vehicleTypes: number
    customerAccounts: number
    staffAccounts: number
  }
  operationalSignals: {
    visitedVehicles: number
    refundedCustomers: number
    blacklistedAccounts: number
    customerDebts: number
    issues: number
    feedbacks: number
  }
  slots: {
    total: number
    available: number
    occupied: number
    reserved: number
    maintenance: number
    inactive: number
  }
  sessions: { total: number; active: number; completed: number }
  activities: ActivityItem[]
}

type ActivityCategory = 'ALL' | 'CUSTOMER' | 'STAFF' | 'SLOT' | 'SYSTEM' | 'OPERATIONS'

type ActivityItem = {
  id: string
  category: Exclude<ActivityCategory, 'ALL'>
  action: string
  targetType: string
  targetId: string
  title: string
  detail: string
  actor: string
  createdAt: string
}

const activityIcons: Record<Exclude<ActivityCategory, 'ALL'>, string> = {
  CUSTOMER: 'bi-person-fill',
  STAFF: 'bi-person-badge-fill',
  SLOT: 'bi-p-square-fill',
  SYSTEM: 'bi-gear-fill',
  OPERATIONS: 'bi-lightning-charge-fill',
}

export default function DashboardPage() {
  const [filters, setFilters] = useState<AnalyticsFilters>(() => defaultAnalyticsFilters())
  const [options, setOptions] = useState<AnalyticsFilterOptions | null>(null)
  const [data, setData] = useState<DashboardData | null>(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [activityFilter, setActivityFilter] = useState<ActivityCategory>('ALL')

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

  const filteredActivities = useMemo(() => {
    if (!data) return []
    const activities = data.activities || []
    return activityFilter === 'ALL'
      ? activities
      : activities.filter((item) => item.category === activityFilter)
  }, [activityFilter, data])

  return (
    <AdminLayout>
      <header className="sp-page-header">
        <div>
          <h1>System Overview</h1>
          <p>Operational and financial metrics from live sessions and verified payments.</p>
        </div>
      </header>

      <Alert message={error} />

      <section className="sp-system-total-grid" aria-label="System totals">
        <SystemTotal icon="bi-buildings-fill" label="Buildings" value={data?.systemTotals.buildings} tone="teal" />
        <SystemTotal icon="bi-layers-fill" label="Floors" value={data?.systemTotals.floors} tone="violet" />
        <SystemTotal icon="bi-grid-3x3-gap-fill" label="Zones" value={data?.systemTotals.zones} tone="blue" />
        <SystemTotal icon="bi-card-checklist" label="Pass types" value={data?.systemTotals.passTypes} tone="amber" />
        <SystemTotal icon="bi-car-front-fill" label="Vehicle types" value={data?.systemTotals.vehicleTypes} tone="cyan" />
        <SystemTotal icon="bi-people-fill" label="Customers" value={data?.systemTotals.customerAccounts} tone="rose" />
        <SystemTotal icon="bi-person-vcard-fill" label="Staff accounts" value={data?.systemTotals.staffAccounts} tone="slate" />
      </section>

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
                  { label: 'Maintenance', value: data.slots.maintenance, color: '#8b5cf6' },
                  { label: 'Inactive', value: data.slots.inactive, color: '#64748b' },
                ]}
              />
              <div className="sp-card-footnote"><i className="bi bi-p-square-fill" /> {data.slots.total} slots total</div>
            </AnalyticsCard>

            <AnalyticsCard
              className="sp-operational-counts-card"
              title="Operational counts"
              subtitle="Filtered visits, refunds, issues and feedbacks, plus current blacklist and debt totals."
            >
              <div className="sp-operational-count-grid">
                <OperationalCount icon="bi-car-front-fill" label="Vehicles visited" value={data.operationalSignals.visitedVehicles} tone="teal" />
                <OperationalCount icon="bi-arrow-counterclockwise" label="Refunded customers" value={data.operationalSignals.refundedCustomers} tone="amber" />
                <OperationalCount icon="bi-shield-fill-x" label="Blacklisted accounts" value={data.operationalSignals.blacklistedAccounts} tone="rose" />
                <OperationalCount icon="bi-exclamation-diamond-fill" label="Issues" value={data.operationalSignals.issues} tone="violet" />
                <OperationalCount icon="bi-chat-left-text-fill" label="Feedbacks" value={data.operationalSignals.feedbacks} tone="blue" />
                <OperationalCount icon="bi-cash-coin" label="Customer debts" value={data.operationalSignals.customerDebts} tone="cyan" />
              </div>
            </AnalyticsCard>

            <AnalyticsCard
              className="sp-activity-card"
              title="System activity"
              subtitle="Latest audited user, slot, system and operational changes."
              action={(
                <select
                  className="form-select form-select-sm sp-activity-filter"
                  aria-label="Filter system activity"
                  value={activityFilter}
                  onChange={(event) => setActivityFilter(event.target.value as ActivityCategory)}
                >
                  <option value="ALL">All activity</option>
                  <option value="CUSTOMER">Customer</option>
                  <option value="STAFF">Staff / managers</option>
                  <option value="SLOT">Slot</option>
                  <option value="SYSTEM">System</option>
                  <option value="OPERATIONS">Operations</option>
                </select>
              )}
            >
              <div className="sp-activity-list">
                {filteredActivities.length ? filteredActivities.map((item) => (
                  <article key={item.id} className={`sp-activity-item sp-activity-${item.category.toLowerCase()}`}>
                    <span className="sp-activity-icon"><i className={`bi ${activityIcons[item.category]}`} /></span>
                    <div className="sp-activity-copy">
                      <div>
                        <strong>{item.title}</strong>
                        <span>{item.category}</span>
                      </div>
                      {item.detail && <p>{item.detail}</p>}
                      <small>
                        <i className="bi bi-person-circle" /> {item.actor || 'System'}
                        <b>·</b>
                        <i className="bi bi-clock" /> {item.createdAt}
                        {item.targetType && <><b>·</b>{item.targetType}{item.targetId ? ` #${item.targetId}` : ''}</>}
                      </small>
                    </div>
                  </article>
                )) : (
                  <div className="sp-activity-empty"><i className="bi bi-inbox" />No activity in this category.</div>
                )}
              </div>
            </AnalyticsCard>
          </section>
        </>
      )}
    </AdminLayout>
  )
}

function SystemTotal({
  icon,
  label,
  tone,
  value,
}: {
  icon: string
  label: string
  tone: string
  value?: number
}) {
  return (
    <article className={`sp-system-total sp-system-total-${tone}`}>
      <span><i className={`bi ${icon}`} /></span>
      <div><strong>{value ?? '—'}</strong><small>{label}</small></div>
    </article>
  )
}

function OperationalCount({
  icon,
  label,
  tone,
  value,
}: {
  icon: string
  label: string
  tone: string
  value: number
}) {
  return (
    <article className={`sp-operational-count sp-operational-count-${tone}`}>
      <span><i className={`bi ${icon}`} /></span>
      <div><strong>{value}</strong><small>{label}</small></div>
    </article>
  )
}
