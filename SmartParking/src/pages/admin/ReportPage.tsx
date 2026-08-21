import { useCallback, useEffect, useMemo, useState } from 'react'
import { AdminLayout, Alert } from './adminShared'
import { requestJson } from './adminApi'
import AnalyticsFilterBar from './AnalyticsFilterBar'
import {
  AnalyticsCard,
  MultiLineChart,
  type ChartDatum,
} from './AnalyticsCharts'
import {
  analyticsQuery,
  defaultAnalyticsFilters,
  formatVnd,
  type AnalyticsFilterOptions,
  type AnalyticsFilters,
  type MetricRow,
} from './analytics'

type TimeRow = MetricRow & { period: string }
type TrendMode = 'day' | 'week' | 'month'
type ComparisonMode = 'day' | 'month' | 'year'

type ComparisonSelection = {
  mode: ComparisonMode
  first: string
  second: string
}

type TransactionHistoryItem = {
  id: string
  type: 'PAYMENT' | 'SUBSCRIPTION' | 'RENEWAL'
  createdAt: string
  amount: number
  customer: string
  licensePlate: string
  detail: string
}

type ReportData = {
  startDate: string
  endDate: string
  totalSessions: number
  activeSessions: number
  completedSessions: number
  revenue: {
    bookingTransactions: number
    bookingAmount: number
    monthlyPassTransactions: number
    monthlyPassPurchases: number
    monthlyPassRenewals: number
    monthlyPassAmount: number
    settledTransactions: number
    settledAmount: number
  }
  byDay: TimeRow[]
  byWeek: TimeRow[]
  byMonth: TimeRow[]
  nonMonthlyPassByDay: TimeRow[]
  nonMonthlyPassByWeek: TimeRow[]
  nonMonthlyPassByMonth: TimeRow[]
  monthlyPassByDay: TimeRow[]
  monthlyPassByWeek: TimeRow[]
  monthlyPassByMonth: TimeRow[]
  comparisonByDay: TimeRow[]
  comparisonByMonth: TimeRow[]
  comparisonByYear: TimeRow[]
  selectedComparison: TimeRow[]
  transactionHistory: TransactionHistoryItem[]
}

export default function AdminReportPage() {
  const [filters, setFilters] = useState<AnalyticsFilters>(() => {
    const defaults = defaultAnalyticsFilters()
    return { ...defaults, startDate: defaults.endDate }
  })
  const [options, setOptions] = useState<AnalyticsFilterOptions | null>(null)
  const [report, setReport] = useState<ReportData | null>(null)
  const [chartReport, setChartReport] = useState<ReportData | null>(null)
  const [trendMode, setTrendMode] = useState<TrendMode>('day')
  const [comparisonMode, setComparisonMode] = useState<ComparisonMode>('month')
  const [comparisonFirst, setComparisonFirst] = useState(() => comparisonDefaults('month').first)
  const [comparisonSecond, setComparisonSecond] = useState(() => comparisonDefaults('month').second)
  const [comparisonResultMode, setComparisonResultMode] = useState<ComparisonMode>('month')
  const [loading, setLoading] = useState(false)
  const [chartLoading, setChartLoading] = useState(false)
  const [error, setError] = useState('')

  const runFilteredReport = useCallback(async (selectedFilters = filters) => {
    setError('')
    if (!selectedFilters.allTimes && (!selectedFilters.startDate || !selectedFilters.endDate
      || selectedFilters.startDate > selectedFilters.endDate)) {
      setError('Select a valid date range before generating the report.')
      return
    }
    setLoading(true)
    try {
      const query = analyticsQuery(selectedFilters)
      setReport(await requestJson<ReportData>(`/api/v1/admin/reports?${query}`))
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : 'Report generation failed.')
    } finally {
      setLoading(false)
    }
  }, [filters])

  const runChartReport = useCallback(async (
    selectedComparison: ComparisonSelection = {
      mode: comparisonMode,
      first: comparisonFirst,
      second: comparisonSecond,
    },
  ) => {
    setError('')
    setChartLoading(true)
    try {
      const unfiltered = { ...defaultAnalyticsFilters(), allTimes: true }
      const query = new URLSearchParams(analyticsQuery(unfiltered))
      query.set('compareMode', selectedComparison.mode)
      query.set('compareFirst', selectedComparison.first)
      query.set('compareSecond', selectedComparison.second)
      setChartReport(await requestJson<ReportData>(`/api/v1/admin/reports?${query}`))
      setComparisonResultMode(selectedComparison.mode)
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : 'Revenue charts failed to load.')
    } finally {
      setChartLoading(false)
    }
  }, [comparisonFirst, comparisonMode, comparisonSecond])

  useEffect(() => {
    requestJson<AnalyticsFilterOptions>('/api/v1/admin/analytics/filters')
      .then(setOptions)
      .catch((requestError) => {
        setError(requestError instanceof Error ? requestError.message : 'Analytics filters failed to load.')
      })
  }, [])

  useEffect(() => {
    void runFilteredReport()
    void runChartReport()
  }, []) // oxlint-disable-line react-hooks/exhaustive-deps

  const trendSeries = useMemo(() => {
    if (!chartReport) return []
    const nonMonthlyRows = trendMode === 'day'
      ? chartReport.nonMonthlyPassByDay
      : trendMode === 'week' ? chartReport.nonMonthlyPassByWeek : chartReport.nonMonthlyPassByMonth
    const monthlyRows = trendMode === 'day'
      ? chartReport.monthlyPassByDay
      : trendMode === 'week' ? chartReport.monthlyPassByWeek : chartReport.monthlyPassByMonth
    const toChartData = (rows: TimeRow[]): ChartDatum[] => rows.map((row) => ({
      label: row.period,
      value: row.revenue,
      meta: `${row.count} transactions`,
    }))
    return [
      { label: 'Parking', color: '#0f766e', data: toChartData(nonMonthlyRows) },
      { label: 'Subscriptions', color: '#7c3aed', data: toChartData(monthlyRows) },
    ]
  }, [chartReport, trendMode])

  const comparisonRows = useMemo(() => {
    if (!chartReport) return []
    return chartReport.selectedComparison || []
  }, [chartReport])

  const comparisonMax = Math.max(...comparisonRows.map((row) => row.revenue), 1)
  const previousComparison = comparisonRows[0]?.revenue || 0
  const currentComparison = comparisonRows[1]?.revenue || 0
  const comparisonChange = previousComparison
    ? ((currentComparison - previousComparison) / previousComparison) * 100
    : currentComparison ? null : 0

  function changeComparisonMode(mode: ComparisonMode) {
    const defaults = comparisonDefaults(mode)
    setComparisonMode(mode)
    setComparisonFirst(defaults.first)
    setComparisonSecond(defaults.second)
  }

  function resetFilters() {
    const defaults = defaultAnalyticsFilters()
    const reset = { ...defaults, startDate: defaults.endDate }
    setFilters(reset)
    void runFilteredReport(reset)
  }

  return (
    <AdminLayout>
      <header className="sp-page-header">
        <div>
          <h1>Analytics & Reports</h1>
          <p>Verified revenue and real parking sessions grouped for operations review.</p>
        </div>
      </header>

      <Alert message={error} />
      <section className="sp-card sp-report-filtered-block" aria-label="Filtered revenue and payment history">
        <AnalyticsFilterBar
          filters={filters}
          loading={loading}
          options={options}
          onChange={setFilters}
          onReset={resetFilters}
          onSubmit={(selectedFilters) => void runFilteredReport(selectedFilters)}
        />

        {!report && loading && <div className="sp-loading-state"><span className="spinner-border spinner-border-sm" /> Generating report...</div>}

        {report && (
          <section className="sp-report-summary-grid">
            <AnalyticsCard
              className="sp-revenue-spotlight sp-report-total-revenue sp-report-summary-revenue"
              title="Total revenue"
              subtitle="Verified booking and subscriptions payments."
            >
              <div className="sp-report-total-revenue-body">
                <div className="sp-revenue-main">
                  <span><i className="bi bi-wallet2" /></span>
                  <div><strong>{formatVnd(report.revenue.settledAmount)}</strong></div>
                </div>
                <div className="sp-revenue-breakdown">
                  <div>
                    <span className="sp-exception-icon"><i className="bi bi-ticket-perforated-fill" /></span>
                    <span>Booking revenue<small>{report.revenue.bookingTransactions} payments</small></span>
                    <strong>{formatVnd(report.revenue.bookingAmount)}</strong>
                  </div>
                  <div>
                    <span className="sp-exception-icon"><i className="bi bi-calendar2-check-fill" /></span>
                    <span>Monthly-pass revenue<small>{report.revenue.monthlyPassPurchases} subscriptions · {report.revenue.monthlyPassRenewals} renewals</small></span>
                    <strong>{formatVnd(report.revenue.monthlyPassAmount)}</strong>
                  </div>
                </div>
              </div>
            </AnalyticsCard>

            <AnalyticsCard
              className="sp-transaction-history-card"
              title="Payment & subscription history"
              subtitle="Filtered payment, pass subscriptions and renewal details."
            >
              <div className="sp-transaction-summary">
                <span><i className="bi bi-receipt-cutoff" /></span>
                <div>
                  <small>Total transactions</small>
                  <strong>{report.revenue.settledTransactions}</strong>
                  <p>{report.revenue.bookingTransactions} booking payments · {report.revenue.monthlyPassPurchases} subscriptions · {report.revenue.monthlyPassRenewals} renewals</p>
                </div>
              </div>
              <div className="sp-transaction-history">
                {report.transactionHistory.length ? report.transactionHistory.map((item) => (
                  <article key={item.id} className="sp-transaction-history-item">
                    <span className={`sp-transaction-type sp-transaction-${item.type.toLowerCase()}`}>
                      <i className={`bi ${item.type === 'PAYMENT' ? 'bi-credit-card-fill' : item.type === 'RENEWAL' ? 'bi-arrow-repeat' : 'bi-calendar2-check-fill'}`} />
                    </span>
                    <div>
                      <div><strong>{item.customer}</strong><b>{formatVnd(item.amount)}</b></div>
                      <p>{item.detail}</p>
                      <small>{item.type} · {item.licensePlate} · {item.createdAt}</small>
                    </div>
                  </article>
                )) : (
                  <div className="sp-transaction-history-empty"><i className="bi bi-receipt" />No payment or subscription history for these filters.</div>
                )}
              </div>
            </AnalyticsCard>
          </section>
        )}
      </section>

      {!chartReport && chartLoading && <div className="sp-loading-state"><span className="spinner-border spinner-border-sm" /> Loading revenue charts...</div>}

      {chartReport && (
          <section className="sp-report-chart-grid">
            <AnalyticsCard
              className="sp-trend-card"
              title="Revenue trend"
              subtitle="System-wide trend independent of the revenue and history filters above."
              action={
                <div className="sp-chart-tabs" role="group" aria-label="Revenue grouping">
                  {(['day', 'week', 'month'] as TrendMode[]).map((mode) => (
                    <button key={mode} type="button" className={trendMode === mode ? 'active' : ''} onClick={() => setTrendMode(mode)}>
                      {mode[0].toUpperCase() + mode.slice(1)}
                    </button>
                  ))}
                </div>
              }
            >
              <div className="sp-trend-main-chart">
                <MultiLineChart series={trendSeries} formatValue={formatVnd} />
              </div>
            </AnalyticsCard>

            <AnalyticsCard
              className="sp-comparison-card"
              title="Revenue comparison"
              subtitle="Compare system-wide revenue for any two calendar periods."
              action={(
                  <div className="sp-comparison-tabs" role="group" aria-label="Comparison period">
                    {(['day', 'month', 'year'] as ComparisonMode[]).map((mode) => (
                      <button key={mode} type="button" className={comparisonMode === mode ? 'active' : ''} onClick={() => changeComparisonMode(mode)}>
                        {mode[0].toUpperCase() + mode.slice(1)}
                      </button>
                    ))}
                  </div>
              )}
            >
              <div className="sp-comparison-controls">
                <label>
                  <span>Period A</span>
                  <input
                    type={comparisonInputType(comparisonMode)}
                    min={comparisonMode === 'year' ? '1900' : undefined}
                    value={comparisonFirst}
                    onChange={(event) => setComparisonFirst(event.target.value)}
                  />
                </label>
                <label>
                  <span>Period B</span>
                  <input
                    type={comparisonInputType(comparisonMode)}
                    min={comparisonMode === 'year' ? '1900' : undefined}
                    value={comparisonSecond}
                    onChange={(event) => setComparisonSecond(event.target.value)}
                  />
                </label>
                <button
                  type="button"
                  onClick={() => void runChartReport({ mode: comparisonMode, first: comparisonFirst, second: comparisonSecond })}
                  disabled={chartLoading || !comparisonFirst || !comparisonSecond}
                >
                  <i className="bi bi-bar-chart-fill" /> {chartLoading ? 'Comparing...' : 'Compare'}
                </button>
              </div>

              <div className="sp-comparison-bars">
                {comparisonRows.map((row, index) => (
                  <div className="sp-comparison-column" key={row.period}>
                    <strong>{formatVnd(row.revenue)}</strong>
                    <div className="sp-comparison-track">
                      <span
                        className={index === comparisonRows.length - 1 ? 'current' : ''}
                        style={{ height: `${Math.max(row.revenue ? 8 : 2, (row.revenue / comparisonMax) * 100)}%` }}
                      />
                    </div>
                    <b>{formatComparisonPeriod(row.period, comparisonResultMode)}</b>
                    <small>{row.count} transactions</small>
                  </div>
                ))}
              </div>

              <div className={`sp-comparison-change ${comparisonChange !== null && comparisonChange < 0 ? 'negative' : ''}`}>
                <i className={`bi ${comparisonChange !== null && comparisonChange < 0 ? 'bi-arrow-down-right' : 'bi-arrow-up-right'}`} />
                <span>
                  {comparisonChange === null
                    ? 'New revenue compared with a zero previous period'
                    : `${Math.abs(comparisonChange).toFixed(1)}% ${comparisonChange < 0 ? 'decrease' : 'increase'} from previous period`}
                </span>
              </div>
            </AnalyticsCard>
          </section>
      )}
    </AdminLayout>
  )
}

function formatComparisonPeriod(value: string, mode: ComparisonMode) {
  if (mode === 'year') return value
  if (mode === 'month') {
    const [year, month] = value.split('-').map(Number)
    return new Intl.DateTimeFormat('en', { month: 'short', year: 'numeric' })
      .format(new Date(year, month - 1, 1))
  }
  const [year, month, day] = value.split('-').map(Number)
  return new Intl.DateTimeFormat('en', { day: '2-digit', month: 'short' })
    .format(new Date(year, month - 1, day))
}

function comparisonInputType(mode: ComparisonMode) {
  if (mode === 'day') return 'date'
  if (mode === 'month') return 'month'
  return 'number'
}

function comparisonDefaults(mode: ComparisonMode): Omit<ComparisonSelection, 'mode'> {
  const current = new Date()
  const previous = new Date(current)
  if (mode === 'day') previous.setDate(previous.getDate() - 1)
  if (mode === 'month') previous.setMonth(previous.getMonth() - 1)
  if (mode === 'year') previous.setFullYear(previous.getFullYear() - 1)
  const value = (date: Date) => {
    if (mode === 'year') return String(date.getFullYear())
    const month = String(date.getMonth() + 1).padStart(2, '0')
    if (mode === 'month') return `${date.getFullYear()}-${month}`
    return `${date.getFullYear()}-${month}-${String(date.getDate()).padStart(2, '0')}`
  }
  return { first: value(previous), second: value(current) }
}
