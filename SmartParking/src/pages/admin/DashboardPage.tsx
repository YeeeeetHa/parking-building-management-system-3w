import { useCallback, useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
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
  formatVnd,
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
    refundedCustomers: number
    blacklistedAccounts: number
    customerDebts: number
    issues: number
    feedbacks: number
  }
  revenue: {
    bookingTransactions: number
    bookingAmount: number
    monthlyPassTransactions: number
    monthlyPassAmount: number
    settledTransactions: number
    settledAmount: number
  }
  slots: {
    total: number
    available: number
    occupied: number
    reserved: number
    maintenance: number
    inactive: number
  }
  reservations?: {
    total: number
    awaitingArrival: number
    todayScheduled: number
    advancePipeline: number
    overdue: number
  }
  sessions: { total: number; active: number; completed: number }
  activeVehicles: ActiveVehicleItem[]
}

type ActiveVehicleItem = {
  ticketId: number
  licensePlate: string
  slotCode: string
  checkInTime: string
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
    const operationalTotal = Math.max(1, data.slots.total - (data.slots.maintenance || 0) - (data.slots.inactive || 0))
    return Math.round((data.slots.occupied / operationalTotal) * 1000) / 10
  }, [data])

  function resetFilters() {
    const defaults = defaultAnalyticsFilters()
    const reset = { ...defaults, startDate: defaults.endDate }
    setFilters(reset)
    void loadDashboard(reset)
  }

  return (
    <AdminLayout>
      <header className="sp-page-header">
        <div>
          <h1>System Overview</h1>
          <p>Operational and financial metrics from live sessions and verified payments.</p>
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
          <SystemTotal icon="bi-buildings-fill" label="Buildings" value={data?.systemTotals.buildings} tone="teal" to="/admin/facility?tab=buildings" />
          <SystemTotal icon="bi-layers-fill" label="Floors" value={data?.systemTotals.floors} tone="violet" to="/admin/facility?tab=floors" />
          <SystemTotal icon="bi-grid-3x3-gap-fill" label="Zones" value={data?.systemTotals.zones} tone="blue" to="/admin/facility?tab=floors" />
          <SystemTotal icon="bi-card-checklist" label="Pass types" value={data?.systemTotals.passTypes} tone="amber" to="/admin/monthly-passes?tab=plans" />
          <SystemTotal icon="bi-car-front-fill" label="Vehicle types" value={data?.systemTotals.vehicleTypes} tone="cyan" to="/admin/facility?tab=vehicle-types" />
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
          showRevenueSource={false}
        />

        {!data && loading && <div className="sp-loading-state"><span className="spinner-border spinner-border-sm" /> Loading dashboard...</div>}

        {data && (
          <div className="sp-dashboard-filtered-content">
          <section className="sp-visual-stat-grid sp-dashboard-stat-grid">
            <Link className="sp-dashboard-card-link" to="/admin/reports">
              <article className="sp-visual-stat sp-tone-amber sp-revenue-overview-stat">
                <div className="sp-visual-stat-icon"><i className="bi bi-wallet2" /></div>
                <div className="sp-visual-stat-copy">
                  <span>Total revenue</span>
                  <strong>{formatVnd(data.revenue.settledAmount)}</strong>
                  <small>of income in his period.</small>
                  <div className="sp-revenue-overview-sources" aria-label="Revenue sources">
                    <div>
                      <span><i className="bi bi-ticket-perforated-fill" /> Parking</span>
                      <strong>{formatVnd(data.revenue.bookingAmount)}</strong>
                    </div>
                    <div>
                      <span><i className="bi bi-calendar2-check-fill" /> Subscription</span>
                      <strong>{formatVnd(data.revenue.monthlyPassAmount)}</strong>
                    </div>
                  </div>
                </div>
              </article>
            </Link>
            <Link className="sp-dashboard-card-link" to="/admin/vehicles"><VisualStat icon="bi-car-front-fill" label="New registered vehicles" value={data.vehicles} sub="Vehicles added in this period" tone="violet" /></Link>
            <Link className="sp-dashboard-card-link" to="/admin/vehicle-tracking">
              <VisualStat
                icon="bi-signpost-split-fill"
                label="Parking sessions"
                value={data.sessions.total}
                sub={
                  <span className="sp-session-breakdown-sub">
                    <span className="badge bg-teal-subtle text-teal me-1">
                      <i className="bi bi-box-arrow-in-right me-1" />{data.sessions.total} check-ins
                    </span>
                    <span className="badge bg-slate-subtle text-slate me-1">
                      <i className="bi bi-box-arrow-right me-1" />{data.sessions.completed} check-outs
                    </span>
                    <span className="badge bg-primary-subtle text-primary">
                      <i className="bi bi-car-front-fill me-1" />{data.sessions.active} active inside
                    </span>
                  </span>
                }
                tone="teal"
              />
            </Link>
          </section>

          <section className="sp-dashboard-overview sp-dashboard-overview-compact">
            <AnalyticsCard title="Total slot status" subtitle="Current state across the filtered period and facility.">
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
              <div className="sp-card-footnote d-flex flex-column gap-1">
                <div className="d-flex justify-content-between align-items-center">
                  <span><i className="bi bi-p-square-fill me-1" /> {data.slots.total} slots total</span>
                  {data.reservations && (
                    <span className="text-warning-emphasis fw-semibold small">
                      <i className="bi bi-clock-history me-1" />{data.reservations.awaitingArrival} awaiting arrival
                    </span>
                  )}
                </div>
                {data.reservations && (
                  <div className="d-flex justify-content-between align-items-center pt-1 border-top small text-muted">
                    <span><i className="bi bi-calendar-event me-1 text-teal" />Upcoming Bookings:</span>
                    <span className="fw-semibold text-dark">
                      {data.reservations.todayScheduled} in 24h • {data.reservations.advancePipeline || 0} future (24h+)
                    </span>
                  </div>
                )}
              </div>
            </AnalyticsCard>

            <AnalyticsCard
              className="sp-operational-counts-card"
              title="Operational Overview"
              subtitle="Live facility operations, reservations, customer accounts, and signals."
            >
              <div className="sp-operational-categories">
                {/* Category 1: Facility & Reservations */}
                <div className="sp-operational-category">
                  <div className="sp-operational-category-header">
                    <i className="bi bi-p-square-fill text-primary" />
                    <span>Facility & Reservation Operations</span>
                  </div>
                  <div className="sp-operational-count-grid">
                    {/* Row 1: Live / Imminent / Overdue Operations */}
                    <OperationalCount icon="bi-car-front-fill" label="Occupied Slots" value={data.slots.occupied} tone="rose" to="/admin/facility?tab=slots" />
                    <OperationalCount icon="bi-clock-history" label="Awaiting Arrival" value={data.reservations?.awaitingArrival ?? 0} tone="amber" to="/admin/facility?tab=slots" />
                    <OperationalCount icon="bi-exclamation-triangle-fill" label="Overdue Arrival" value={data.reservations?.overdue ?? 0} tone={(data.reservations?.overdue ?? 0) > 0 ? 'rose' : 'slate'} to="/admin/facility?tab=slots" />

                    {/* Row 2: Future Scheduled Bookings & Facility Maintenance */}
                    <OperationalCount icon="bi-calendar-check" label="Upcoming in 24h" value={data.reservations?.todayScheduled ?? 0} tone="teal" to="/admin/facility?tab=slots" />
                    <OperationalCount icon="bi-calendar-range" label="Future Bookings (>24h)" value={data.reservations?.advancePipeline ?? 0} tone="blue" to="/admin/facility?tab=slots" />
                    <OperationalCount icon="bi-tools" label="In Maintenance" value={data.slots.maintenance} tone="violet" to="/admin/facility?tab=slots" />
                  </div>
                </div>

                {/* Category 2: Customer & Account Activity */}
                <div className="sp-operational-category">
                  <div className="sp-operational-category-header">
                    <i className="bi bi-people-fill text-teal" />
                    <span>Customer & Account Activity</span>
                  </div>
                  <div className="sp-operational-count-grid">
                    {/* Row 1: Positive / Active Engagement */}
                    <OperationalCount icon="bi-person-plus-fill" label="New Customers" value={data.customers} tone="teal" to="/admin/customers" />
                    <OperationalCount icon="bi-chat-left-text-fill" label="Customer Feedback" value={data.operationalSignals.feedbacks} tone="blue" to="/admin/customer-feedback" />
                    <OperationalCount icon="bi-exclamation-diamond-fill" label="Reported Issues" value={data.operationalSignals.issues} tone="violet" to="/staff/issues" />

                    {/* Row 2: Account Restrictions & Exceptions */}
                    <OperationalCount icon="bi-shield-fill-x" label="Blacklisted Users" value={data.operationalSignals.blacklistedAccounts} tone="rose" to="/staff/blacklist" />
                    <OperationalCount icon="bi-cash-coin" label="Unpaid Debts" value={data.operationalSignals.customerDebts} tone="cyan" to="/staff/blacklist" />
                    <OperationalCount icon="bi-arrow-counterclockwise" label="Refund Requests" value={data.operationalSignals.refundedCustomers} tone="amber" to="/admin/refund-exceptions" />
                  </div>
                </div>
              </div>
            </AnalyticsCard>

            <AnalyticsCard
              className="sp-active-vehicles-card"
              title="Active vehicles"
              subtitle="Currently parked vehicles checked in during the selected period."
              action={<Link className="sp-card-action-link" to="/admin/vehicle-tracking">View tracking <i className="bi bi-arrow-right" /></Link>}
            >
              <div className="sp-active-vehicle-list">
                {data.activeVehicles.length ? data.activeVehicles.map((item) => (
                  <Link key={item.ticketId} className="sp-active-vehicle-item" to="/admin/vehicle-tracking">
                    <span className="sp-active-vehicle-icon"><i className="bi bi-car-front-fill" /></span>
                    <div className="sp-active-vehicle-copy">
                      <div>
                        <strong>{item.licensePlate}</strong>
                        <span><i className="bi bi-p-square-fill" /> {item.slotCode}</span>
                      </div>
                      <small><i className="bi bi-clock" /> Checked in {item.checkInTime}</small>
                    </div>
                  </Link>
                )) : (
                  <div className="sp-activity-empty"><i className="bi bi-car-front" />No vehicles are currently parked.</div>
                )}
              </div>
            </AnalyticsCard>
          </section>
          </div>
        )}
      </section>
    </AdminLayout>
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
  to: string
  value?: number
}) {
  return (
    <Link className={`sp-system-total sp-system-total-${tone}`} to={to}>
      <span><i className={`bi ${icon}`} /></span>
      <div><strong>{value ?? '—'}</strong><small>{label}</small></div>
    </Link>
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
