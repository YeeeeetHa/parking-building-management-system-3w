import { useCallback, useEffect, useMemo, useState } from 'react'
import { Alert } from './adminShared'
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
} from './analytics'

type TimeRow = { period: string; count: number; revenue: number }
type TrendMode = 'day' | 'week' | 'month'
type ComparisonMode = 'day' | 'month' | 'year'
type RevenueGroup = 'all' | 'parking' | 'subscription'

type TransactionHistoryItem = {
  id: string
  type: 'PAYMENT' | 'SUBSCRIPTION' | 'RENEWAL' | 'REFUND' | 'ADJUSTMENT'
  createdAt: string
  amount: number
  customer: string
  licensePlate: string
  detail: string
}

type ReportData = {
  startDate: string
  endDate: string
  revenue: {
    bookingTransactions: number
    bookingAmount: number
    monthlyPassTransactions: number
    monthlyPassPurchases: number
    monthlyPassRenewals: number
    monthlyPassAmount: number
    settledTransactions: number
    settledAmount: number
    refundCount: number
    refundAmount: number
    adjustmentCount: number
    adjustmentAmount: number
  }
  nonMonthlyPassByDay: TimeRow[]
  nonMonthlyPassByWeek: TimeRow[]
  nonMonthlyPassByMonth: TimeRow[]
  monthlyPassByDay: TimeRow[]
  monthlyPassByWeek: TimeRow[]
  monthlyPassByMonth: TimeRow[]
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
  const [bookingTrendMode, setBookingTrendMode] = useState<TrendMode>('day')
  const [passTrendMode, setPassTrendMode] = useState<TrendMode>('day')
  const [loading, setLoading] = useState(false)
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
      const query = analyticsQuery({ ...selectedFilters, revenueSource: '' })
      setReport(await requestJson<ReportData>(`/api/v1/admin/reports?${query}`))
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : 'Report generation failed.')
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
    void runFilteredReport()
  }, []) // oxlint-disable-line react-hooks/exhaustive-deps

  const bookingTrend = useMemo(
    () => toChartData(selectTrendRows(report, 'booking', bookingTrendMode)),
    [bookingTrendMode, report],
  )
  const passTrend = useMemo(
    () => toChartData(selectTrendRows(report, 'pass', passTrendMode)),
    [passTrendMode, report],
  )

  function resetFilters() {
    const defaults = defaultAnalyticsFilters()
    const reset = { ...defaults, startDate: defaults.endDate }
    setFilters(reset)
    void runFilteredReport(reset)
  }

  const bookingShare = shareOf(report?.revenue.bookingAmount, report?.revenue.settledAmount)
  const passShare = shareOf(report?.revenue.monthlyPassAmount, report?.revenue.settledAmount)

  return (
    <>
      <header className="sp-page-header">
        <div>
          <h1>Analytics & Reports</h1>
          <p>Track total revenue and compare the performance of each revenue source.</p>
        </div>
      </header>

      <Alert message={error} />
      <section className="sp-card sp-report-filtered-block" aria-label="Filtered revenue report">
        <AnalyticsFilterBar
          filters={filters}
          loading={loading}
          options={options}
          onChange={setFilters}
          onReset={resetFilters}
          onSubmit={(selectedFilters) => void runFilteredReport(selectedFilters)}
          showRevenueSource={false}
        />

        {!report && loading && <div className="sp-loading-state"><span className="spinner-border spinner-border-sm" /> Generating report...</div>}

        {report && (
          <div className={`sp-report-content ${loading ? 'is-loading' : ''}`} aria-live="polite">
            <AnalyticsCard
              className="sp-revenue-spotlight sp-report-total-overview"
              title="Financial summary"
              subtitle="Overview of gross income, refunds, adjustments, and net revenue."
            >
              {(() => {
                const netAmount = report.revenue.settledAmount - report.revenue.refundAmount + report.revenue.adjustmentAmount;
                return (
                  <div className="sp-report-total-overview-body">
                    <div className="sp-report-total-amount">
                      <span><i className="bi bi-wallet2" /></span>
                      <div>
                        <small>Net revenue</small>
                        <strong>{formatVnd(netAmount)}</strong>
                        <p>{formatReportRange(filters, report)}</p>
                      </div>
                    </div>
                    <div className="sp-report-total-facts" style={{ gridTemplateColumns: 'repeat(4, minmax(0, 1fr))' }}>
                      <div>
                        <span>Gross Revenue</span>
                        <strong>{formatVnd(report.revenue.settledAmount)}</strong>
                        <small>{report.revenue.settledTransactions} settled pmts</small>
                      </div>
                      <div>
                        <span>Parking Gross</span>
                        <strong>{bookingShare.toFixed(1)}%</strong>
                        <small>{formatVnd(report.revenue.bookingAmount)}</small>
                      </div>
                      <div>
                        <span>Subscription Gross</span>
                        <strong>{passShare.toFixed(1)}%</strong>
                        <small>{formatVnd(report.revenue.monthlyPassAmount)}</small>
                      </div>
                      <div>
                        <span>Refunds / Adjusts</span>
                        <strong style={{ color: report.revenue.refundAmount > 0 ? '#ef4444' : undefined }}>
                          -{formatVnd(report.revenue.refundAmount - report.revenue.adjustmentAmount)}
                        </strong>
                        <small>{report.revenue.refundCount + report.revenue.adjustmentCount} operations</small>
                      </div>
                    </div>
                  </div>
                );
              })()}
            </AnalyticsCard>

            <section className="sp-report-source-grid" aria-label="Revenue by source">
              <RevenueSourceCard
                accent="booking"
                amount={report.revenue.bookingAmount}
                icon="bi-ticket-perforated-fill"
                mode={bookingTrendMode}
                onModeChange={setBookingTrendMode}
                series={{ label: 'Parking', color: '#0f8f83', data: bookingTrend }}
                subtitle="Walk-in, booking and parking-related payments."
                title="Parking revenue"
                transactionLabel="payments"
                transactionHistory={report.transactionHistory.filter((item) => item.type === 'PAYMENT')}
                transactions={report.revenue.bookingTransactions}
              />

              <RevenueSourceCard
                accent="pass"
                amount={report.revenue.monthlyPassAmount}
                icon="bi-calendar2-check-fill"
                mode={passTrendMode}
                onModeChange={setPassTrendMode}
                series={{ label: 'Subscription', color: '#7c3aed', data: passTrend }}
                subtitle="New monthly-pass subscriptions and renewals."
                title="Subscription revenue"
                transactionLabel={`${report.revenue.monthlyPassPurchases} new · ${report.revenue.monthlyPassRenewals} renewals`}
                transactionHistory={report.transactionHistory.filter((item) => item.type === 'SUBSCRIPTION' || item.type === 'RENEWAL')}
                transactions={report.revenue.monthlyPassTransactions}
              />
            </section>

            {/* Refunds & Adjustments Card */}
            <div style={{ marginTop: '1.25rem' }}>
              <AnalyticsCard
                className="sp-report-source-card sp-report-source-refund"
                title="Refunds & Adjustments"
                subtitle="Track details of payments that were refunded or adjusted by managers."
              >
                <div className="sp-report-source-top-grid" style={{ gridTemplateColumns: '1fr 1fr' }}>
                  <div className="sp-report-source-kpi">
                    <span className="sp-report-source-icon" style={{ background: 'rgba(239, 68, 68, 0.15)', color: '#ef4444', display: 'inline-flex', alignItems: 'center', justifyContent: 'center', width: '38px', height: '38px', borderRadius: '50%' }}>
                      <i className="bi bi-reply-all-fill" />
                    </span>
                    <div style={{ marginLeft: '0.75rem', display: 'inline-block', verticalAlign: 'middle' }}>
                      <small style={{ color: 'var(--sp-primary-soft)', fontSize: '0.68rem', textTransform: 'uppercase', display: 'block' }}>Total refunded / removed</small>
                      <strong style={{ color: '#ef4444', fontSize: '1.4rem', display: 'block', marginTop: '0.15rem' }}>-{formatVnd(report.revenue.refundAmount)}</strong>
                    </div>
                    <div className="sp-report-source-transactions" style={{ marginTop: '0.5rem' }}>
                      <strong>{report.revenue.refundCount}</strong>
                      <span>refunds</span>
                    </div>
                  </div>

                  <div className="sp-report-source-kpi" style={{ borderLeft: '1px solid rgba(255,255,255,0.1)', paddingLeft: '1.5rem' }}>
                    <span className="sp-report-source-icon" style={{ background: 'rgba(59, 130, 246, 0.15)', color: '#3b82f6', display: 'inline-flex', alignItems: 'center', justifyContent: 'center', width: '38px', height: '38px', borderRadius: '50%' }}>
                      <i className="bi bi-arrow-left-right" />
                    </span>
                    <div style={{ marginLeft: '0.75rem', display: 'inline-block', verticalAlign: 'middle' }}>
                      <small style={{ color: 'var(--sp-primary-soft)', fontSize: '0.68rem', textTransform: 'uppercase', display: 'block' }}>Other Adjustments</small>
                      <strong style={{ color: report.revenue.adjustmentAmount >= 0 ? '#10b981' : '#ef4444', fontSize: '1.4rem', display: 'block', marginTop: '0.15rem' }}>
                        {report.revenue.adjustmentAmount >= 0 ? '+' : ''}{formatVnd(report.revenue.adjustmentAmount)}
                      </strong>
                    </div>
                    <div className="sp-report-source-transactions" style={{ marginTop: '0.5rem' }}>
                      <strong>{report.revenue.adjustmentCount}</strong>
                      <span>adjustments</span>
                    </div>
                  </div>
                </div>

                <section className="sp-compact-history" aria-label="Refunds and adjustments transaction history" style={{ marginTop: '1.5rem' }}>
                  <header>
                    <div>
                      <strong>Adjustment history</strong>
                      <small>Latest refunds and manual balance updates</small>
                    </div>
                    <span>{report.transactionHistory.filter((item) => item.type === 'REFUND' || item.type === 'ADJUSTMENT').length}</span>
                  </header>
                  <div className="sp-compact-history-list">
                    {report.transactionHistory.filter((item) => item.type === 'REFUND' || item.type === 'ADJUSTMENT').length ? (
                      report.transactionHistory.filter((item) => item.type === 'REFUND' || item.type === 'ADJUSTMENT').map((item) => (
                        <article key={item.id} className="sp-compact-history-item">
                          <span className="sp-compact-history-icon" style={{ background: item.type === 'REFUND' ? 'rgba(239, 68, 68, 0.15)' : 'rgba(59, 130, 246, 0.15)', color: item.type === 'REFUND' ? '#ef4444' : '#3b82f6' }}>
                            <i className={`bi ${item.type === 'REFUND' ? 'bi-reply-all-fill' : 'bi-arrow-left-right'}`} />
                          </span>
                          <div>
                            <div><strong>{item.customer}</strong><b style={{ color: item.amount < 0 ? '#ef4444' : '#10b981' }}>{item.amount < 0 ? '' : '+'}{formatVnd(item.amount)}</b></div>
                            <p>{item.detail}</p>
                            <small>{item.licensePlate} · {formatTransactionTime(item.createdAt)}</small>
                          </div>
                        </article>
                      ))
                    ) : (
                      <div className="sp-compact-history-empty"><i className="bi bi-receipt" />No refunds or adjustments recorded.</div>
                    )}
                  </div>
                </section>
              </AnalyticsCard>
            </div>
          </div>
        )}
      </section>

      <section className="sp-source-comparison-grid sp-source-comparison-single" aria-label="Revenue comparison">
        <RevenueComparisonCard onError={setError} />
      </section>
    </>
  )
}

function RevenueSourceCard({
  accent,
  amount,
  icon,
  mode,
  onModeChange,
  series,
  subtitle,
  title,
  transactionHistory,
  transactionLabel,
  transactions,
}: {
  accent: 'booking' | 'pass'
  amount: number
  icon: string
  mode: TrendMode
  onModeChange: (mode: TrendMode) => void
  series: { label: string; color: string; data: ChartDatum[] }
  subtitle: string
  title: string
  transactionHistory: TransactionHistoryItem[]
  transactionLabel: string
  transactions: number
}) {
  return (
    <AnalyticsCard
      className={`sp-report-source-card sp-report-source-${accent}`}
      title={title}
      subtitle={subtitle}
    >
      <div className="sp-report-source-top-grid">
        <div className="sp-report-source-kpi">
          <span className="sp-report-source-icon"><i className={`bi ${icon}`} /></span>
          <div>
            <small>Total revenue</small>
            <strong>{formatVnd(amount)}</strong>
          </div>
          <div className="sp-report-source-transactions">
            <strong>{transactions}</strong>
            <span>{transactionLabel}</span>
          </div>
        </div>
        <section className="sp-compact-history" aria-label={`${title} transaction history`}>
          <header>
            <div>
              <strong>Transaction history</strong>
              <small>Latest activity within the selected filters</small>
            </div>
            <span>{transactionHistory.length}</span>
          </header>
          <div className="sp-compact-history-list">
            {transactionHistory.length ? transactionHistory.map((item) => (
              <article key={item.id} className="sp-compact-history-item">
                <span className="sp-compact-history-icon">
                  <i className={`bi ${item.type === 'PAYMENT' ? 'bi-credit-card-fill' : item.type === 'RENEWAL' ? 'bi-arrow-repeat' : 'bi-calendar2-check-fill'}`} />
                </span>
                <div>
                  <div><strong>{item.customer}</strong><b>{formatVnd(item.amount)}</b></div>
                  <p>{item.detail}</p>
                  <small>{item.licensePlate} · {formatTransactionTime(item.createdAt)}</small>
                </div>
              </article>
            )) : (
              <div className="sp-compact-history-empty"><i className="bi bi-receipt" />No transactions for this source.</div>
            )}
          </div>
        </section>
      </div>

      <section className="sp-report-source-trend-panel">
        <div className="sp-report-source-trend-header">
          <div>
            <strong>Revenue trend</strong>
            <small>Performance within the selected filters</small>
          </div>
          <TrendTabs mode={mode} onChange={onModeChange} label={`${title} grouping`} />
        </div>
        <MultiLineChart series={[series]} formatValue={formatVnd} />
      </section>
    </AnalyticsCard>
  )
}

function RevenueComparisonCard({ onError }: { onError: (message: string) => void }) {
  const initial = comparisonDefaults('month')
  const [source, setSource] = useState<RevenueGroup>('all')
  const [mode, setMode] = useState<ComparisonMode>('month')
  const [first, setFirst] = useState(initial.first)
  const [second, setSecond] = useState(initial.second)
  const [resultMode, setResultMode] = useState<ComparisonMode>('month')
  const [rows, setRows] = useState<TimeRow[]>([])
  const [loading, setLoading] = useState(false)

  async function compare(
    selection: { mode: ComparisonMode; first: string; second: string } = { mode, first, second },
    selectedSource = source,
  ) {
    setLoading(true)
    try {
      setRows(await loadSourceComparison(selectedSource, selection.mode, selection.first, selection.second))
      setResultMode(selection.mode)
    } catch (requestError) {
      onError(requestError instanceof Error ? requestError.message : 'Revenue comparison failed to load.')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    void compare({ mode: 'month', first: initial.first, second: initial.second })
  }, []) // oxlint-disable-line react-hooks/exhaustive-deps

  function changeMode(nextMode: ComparisonMode) {
    const next = comparisonDefaults(nextMode)
    setMode(nextMode)
    setFirst(next.first)
    setSecond(next.second)
  }

  function changeSource(nextSource: RevenueGroup) {
    setSource(nextSource)
    setRows([])
    void compare({ mode, first, second }, nextSource)
  }

  const max = Math.max(...rows.map((row) => row.revenue), 1)
  const previous = rows[0]?.revenue || 0
  const current = rows[1]?.revenue || 0
  const change = previous ? ((current - previous) / previous) * 100 : current ? null : 0

  return (
    <AnalyticsCard
      className={`sp-comparison-card sp-source-comparison-card sp-source-comparison-${source}`}
      title="Revenue comparison"
      subtitle="Compare all revenue or focus on a single revenue source."
      action={(
        <div className="sp-comparison-source-tabs" role="group" aria-label="Revenue source">
          {(['all', 'parking', 'subscription'] as RevenueGroup[]).map((item) => (
            <button key={item} type="button" className={source === item ? 'active' : ''} onClick={() => changeSource(item)}>
              {item === 'subscription' ? 'Subscriptions' : item[0].toUpperCase() + item.slice(1)}
            </button>
          ))}
        </div>
      )}
    >
      <div className="sp-source-comparison-label">
        <span><i className={`bi ${source === 'all' ? 'bi-wallet2' : source === 'parking' ? 'bi-ticket-perforated-fill' : 'bi-calendar2-check-fill'}`} /></span>
        <div><small>Comparing</small><strong>{source === 'all' ? 'All revenue' : source === 'parking' ? 'Parking' : 'Subscriptions'}</strong></div>
        <div className="sp-comparison-tabs" role="group" aria-label="Comparison period">
          {(['day', 'month', 'year'] as ComparisonMode[]).map((item) => (
            <button key={item} type="button" className={mode === item ? 'active' : ''} onClick={() => changeMode(item)}>
              {item[0].toUpperCase() + item.slice(1)}
            </button>
          ))}
        </div>
      </div>

      <div className="sp-comparison-controls">
        <label>
          <span>Period A</span>
          <input
            type={comparisonInputType(mode)}
            min={mode === 'year' ? '1900' : undefined}
            value={first}
            onChange={(event) => setFirst(event.target.value)}
          />
        </label>
        <label>
          <span>Period B</span>
          <input
            type={comparisonInputType(mode)}
            min={mode === 'year' ? '1900' : undefined}
            value={second}
            onChange={(event) => setSecond(event.target.value)}
          />
        </label>
        <button type="button" onClick={() => void compare()} disabled={loading || !first || !second}>
          <i className="bi bi-bar-chart-fill" /> {loading ? 'Comparing...' : 'Compare'}
        </button>
      </div>

      <div className="sp-comparison-bars">
        {rows.map((row, index) => (
          <div className="sp-comparison-column" key={`${row.period}-${index}`}>
            <strong>{formatVnd(row.revenue)}</strong>
            <div className="sp-comparison-track">
              <span
                className={index === rows.length - 1 ? 'current' : ''}
                style={{ height: `${Math.max(row.revenue ? 8 : 2, (row.revenue / max) * 100)}%` }}
              />
            </div>
            <b>{formatComparisonPeriod(row.period, resultMode)}</b>
            <small>{row.count} transactions</small>
          </div>
        ))}
      </div>

      <div className={`sp-comparison-change ${change !== null && change < 0 ? 'negative' : ''}`}>
        <i className={`bi ${change !== null && change < 0 ? 'bi-arrow-down-right' : 'bi-arrow-up-right'}`} />
        <span>
          {change === null
            ? 'New revenue compared with a zero previous period'
            : `${Math.abs(change).toFixed(1)}% ${change < 0 ? 'decrease' : 'increase'} from previous period`}
        </span>
      </div>
    </AnalyticsCard>
  )
}

function TrendTabs({ mode, onChange, label }: { mode: TrendMode; onChange: (mode: TrendMode) => void; label: string }) {
  return (
    <div className="sp-chart-tabs" role="group" aria-label={label}>
      {(['day', 'week', 'month'] as TrendMode[]).map((item) => (
        <button key={item} type="button" className={mode === item ? 'active' : ''} onClick={() => onChange(item)}>
          {item[0].toUpperCase() + item.slice(1)}
        </button>
      ))}
    </div>
  )
}

function selectTrendRows(report: ReportData | null, source: 'booking' | 'pass', mode: TrendMode) {
  if (!report) return []
  if (source === 'booking') {
    if (mode === 'day') return report.nonMonthlyPassByDay
    if (mode === 'week') return report.nonMonthlyPassByWeek
    return report.nonMonthlyPassByMonth
  }
  if (mode === 'day') return report.monthlyPassByDay
  if (mode === 'week') return report.monthlyPassByWeek
  return report.monthlyPassByMonth
}

function toChartData(rows: TimeRow[]): ChartDatum[] {
  return rows.map((row) => ({
    label: row.period,
    value: row.revenue,
    meta: `${row.count} transactions`,
  }))
}

function shareOf(amount = 0, total = 0) {
  if (!total) return 0
  return Math.max(0, Math.min(100, (amount / total) * 100))
}

function formatReportRange(filters: AnalyticsFilters, report: ReportData) {
  if (filters.allTimes) return 'All-time revenue'
  return `${formatShortDate(report.startDate)} – ${formatShortDate(report.endDate)}`
}

function formatShortDate(value: string) {
  const [year, month, day] = value.split('-').map(Number)
  return new Intl.DateTimeFormat('en', { day: '2-digit', month: 'short', year: 'numeric' })
    .format(new Date(year, month - 1, day))
}

async function loadSourceComparison(
  source: RevenueGroup,
  mode: ComparisonMode,
  first: string,
  second: string,
) {
  const revenueSources = source === 'all'
    ? ['']
    : source === 'subscription' ? ['MONTHLY_PASS'] : ['', 'MONTHLY_PASS']
  const reports = await Promise.all(revenueSources.map(async (revenueSource) => {
    const base = { ...defaultAnalyticsFilters(), allTimes: true, revenueSource }
    const query = new URLSearchParams(analyticsQuery(base))
    query.set('compareMode', mode)
    query.set('compareFirst', first)
    query.set('compareSecond', second)
    return requestJson<ReportData>(`/api/v1/admin/reports?${query}`)
  }))

  return [first, second].map((period) => {
    const combined = reports[0].selectedComparison.find((candidate) => candidate.period === period)
    if (source === 'all' || source === 'subscription') {
      return { period, count: combined?.count || 0, revenue: combined?.revenue || 0 }
    }
    const subscription = reports[1].selectedComparison.find((candidate) => candidate.period === period)
    return {
      period,
      count: Math.max(0, (combined?.count || 0) - (subscription?.count || 0)),
      revenue: Math.max(0, (combined?.revenue || 0) - (subscription?.revenue || 0)),
    }
  })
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

function comparisonDefaults(mode: ComparisonMode) {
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

function formatTransactionTime(value: string) {
  const normalized = value.includes('T') ? value : value.replace(' ', 'T')
  const date = new Date(normalized)
  if (Number.isNaN(date.getTime())) return value
  return new Intl.DateTimeFormat('en', {
    day: '2-digit',
    month: 'short',
    hour: '2-digit',
    minute: '2-digit',
  }).format(date)
}
