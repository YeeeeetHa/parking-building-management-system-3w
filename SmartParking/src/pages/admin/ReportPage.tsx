import { useCallback, useEffect, useMemo, useState } from 'react'
import { AdminLayout, Alert } from './adminShared'
import { requestJson } from './adminApi'
import AnalyticsFilterBar from './AnalyticsFilterBar'
import {
  AnalyticsCard,
  DonutChart,
  HorizontalBarChart,
  LineChart,
  VisualStat,
  type ChartDatum,
} from './AnalyticsCharts'
import {
  analyticsQuery,
  csvCell,
  defaultAnalyticsFilters,
  formatDurationMinutes,
  formatVnd,
  numberValue,
  type AnalyticsFilterOptions,
  type AnalyticsFilters,
  type MetricRow,
} from './analytics'

type TimeRow = MetricRow & { period: string }
type TrendMode = 'day' | 'week' | 'month'

type ReportData = {
  startDate: string
  endDate: string
  totalSessions: number
  activeSessions: number
  completedSessions: number
  averageDurationMinutes: number
  slotUtilizationRate: number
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
  byDay: TimeRow[]
  byWeek: TimeRow[]
  byMonth: TimeRow[]
  bySource: MetricRow[]
  byVehicleType: MetricRow[]
  byFloor: MetricRow[]
  paymentStatuses: MetricRow[]
}

export default function AdminReportPage() {
  const [filters, setFilters] = useState<AnalyticsFilters>(() => defaultAnalyticsFilters())
  const [options, setOptions] = useState<AnalyticsFilterOptions | null>(null)
  const [report, setReport] = useState<ReportData | null>(null)
  const [trendMode, setTrendMode] = useState<TrendMode>('day')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')

  const runReport = useCallback(async () => {
    setError('')
    if (!filters.startDate || !filters.endDate || filters.startDate > filters.endDate) {
      setError('Select a valid date range before generating the report.')
      return
    }
    setLoading(true)
    try {
      setReport(await requestJson<ReportData>(`/api/v1/admin/reports?${analyticsQuery(filters)}`))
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
    void runReport()
  }, []) // oxlint-disable-line react-hooks/exhaustive-deps

  const netRevenue = report
    ? report.revenue.settledAmount - report.revenue.refundAmount + report.revenue.adjustmentAmount
    : 0

  const averageBookingPayment = report?.revenue.bookingTransactions
    ? report.revenue.bookingAmount / report.revenue.bookingTransactions
    : 0

  const averageMonthlyPassPayment = report?.revenue.monthlyPassTransactions
    ? report.revenue.monthlyPassAmount / report.revenue.monthlyPassTransactions
    : 0

  const trendData = useMemo<ChartDatum[]>(() => {
    if (!report) return []
    const rows = trendMode === 'day' ? report.byDay : trendMode === 'week' ? report.byWeek : report.byMonth
    return rows.map((row) => ({ label: row.period, value: row.revenue, meta: `${row.count} transactions` }))
  }, [report, trendMode])

  function exportCsv() {
    if (!report) return
    const sections: unknown[][] = [
      ['Metric', 'Value'],
      ['Total sessions', report.totalSessions],
      ['Completed sessions', report.completedSessions],
      ['Average duration (minutes)', report.averageDurationMinutes],
      ['Slot utilization (%)', report.slotUtilizationRate],
      ['Total verified revenue (VND)', report.revenue.settledAmount],
      ['Net revenue (VND)', netRevenue],
      ['Total verified transactions', report.revenue.settledTransactions],
      ['Booking revenue (VND)', report.revenue.bookingAmount],
      ['Booking payments', report.revenue.bookingTransactions],
      ['Monthly-pass revenue (VND)', report.revenue.monthlyPassAmount],
      ['Monthly-pass purchases / renewals', report.revenue.monthlyPassTransactions],
      ['Refunds - separate (VND)', report.revenue.refundAmount],
      ['Other adjustments - separate (VND)', report.revenue.adjustmentAmount],
      [],
      ['Daily period', 'Settled transactions', 'Verified revenue (VND)'],
      ...report.byDay.map((row) => [row.period, row.count, row.revenue]),
      [],
      ['Week starting', 'Settled transactions', 'Verified revenue (VND)'],
      ...report.byWeek.map((row) => [row.period, row.count, row.revenue]),
      [],
      ['Month', 'Settled transactions', 'Verified revenue (VND)'],
      ...report.byMonth.map((row) => [row.period, row.count, row.revenue]),
      [],
      ['Source', 'Settled transactions', 'Verified revenue (VND)'],
      ...report.bySource.map((row) => [row.label, row.count, row.revenue]),
      [],
      ['Vehicle type', 'Settled transactions', 'Verified revenue (VND)'],
      ...report.byVehicleType.map((row) => [row.label, row.count, row.revenue]),
      [],
      ['Floor', 'Settled transactions', 'Verified revenue (VND)'],
      ...report.byFloor.map((row) => [row.label, row.count, row.revenue]),
    ]
    const csv = `\uFEFF${sections.map((line) => line.map(csvCell).join(',')).join('\r\n')}`
    const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }))
    const link = document.createElement('a')
    link.href = url
    link.download = `analytics_${report.startDate}_to_${report.endDate}.csv`
    link.click()
    URL.revokeObjectURL(url)
  }

  return (
    <AdminLayout>
      <header className="sp-page-header">
        <div>
          <h1>Analytics & Reports</h1>
          <p>Verified revenue and real parking sessions grouped for operations review.</p>
        </div>
        {report && (
          <button type="button" className="btn sp-export-btn" onClick={exportCsv}>
            <i className="bi bi-download" />Export CSV
          </button>
        )}
      </header>

      <Alert message={error} />
      <AnalyticsFilterBar
        filters={filters}
        loading={loading}
        options={options}
        onChange={setFilters}
        onSubmit={() => void runReport()}
      />

      {!report && loading && <div className="sp-loading-state"><span className="spinner-border spinner-border-sm" /> Generating report...</div>}

      {report && (
        <>
          <section className="sp-visual-stat-grid">
            <VisualStat
              icon="bi-signpost-split-fill"
              label="Parking sessions"
              value={report.totalSessions}
              sub={`${report.completedSessions} completed · ${report.activeSessions} active`}
              tone="teal"
              progress={report.totalSessions ? (report.completedSessions / report.totalSessions) * 100 : 0}
            />
            <VisualStat icon="bi-cash-stack" label="Total revenue" value={formatVnd(report.revenue.settledAmount)} sub={`${report.revenue.settledTransactions} verified transactions`} tone="blue" />
            <VisualStat icon="bi-graph-up-arrow" label="Net revenue" value={formatVnd(netRevenue)} sub="Revenue - refunds + adjustments" tone="violet" />
            <VisualStat icon="bi-pie-chart-fill" label="Period utilization" value={`${numberValue(report.slotUtilizationRate).toFixed(2)}%`} sub="Occupied minutes / total capacity" tone="amber" progress={report.slotUtilizationRate} />
          </section>

          <section className="sp-report-revenue-split">
            <VisualStat
              icon="bi-ticket-perforated-fill"
              label="Booking revenue"
              value={formatVnd(report.revenue.bookingAmount)}
              sub={`${report.revenue.bookingTransactions} payments · avg ${formatVnd(averageBookingPayment)}`}
              tone="teal"
            />
            <VisualStat
              icon="bi-calendar2-check-fill"
              label="Monthly-pass revenue"
              value={formatVnd(report.revenue.monthlyPassAmount)}
              sub={`${report.revenue.monthlyPassTransactions} purchases / renewals · avg ${formatVnd(averageMonthlyPassPayment)}`}
              tone="violet"
            />
          </section>

          <AnalyticsCard
            className="sp-trend-card"
            title="Revenue trend"
            subtitle="Track verified revenue movement across the selected date range."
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
            <LineChart data={trendData} formatValue={formatVnd} />
          </AnalyticsCard>

          <section className="sp-report-breakdowns">
            <AnalyticsCard title="Revenue by source" subtitle="Where verified revenue originated.">
              <HorizontalBarChart
                data={report.bySource.map((row) => ({ label: row.label, value: row.revenue, meta: `${row.count} · ${formatVnd(row.revenue)}` }))}
                formatValue={formatVnd}
              />
            </AnalyticsCard>
            <AnalyticsCard title="Revenue by vehicle type" subtitle="Booking and monthly-pass revenue by vehicle category.">
              <HorizontalBarChart
                data={report.byVehicleType.map((row) => ({ label: row.label, value: row.revenue, meta: `${row.count} · ${formatVnd(row.revenue)}` }))}
                formatValue={formatVnd}
              />
            </AnalyticsCard>
            <AnalyticsCard title="Revenue by floor" subtitle="Booking and monthly-pass revenue by assigned facility level.">
              <HorizontalBarChart
                data={report.byFloor.map((row) => ({ label: row.label, value: row.revenue, meta: `${row.count} · ${formatVnd(row.revenue)}` }))}
                formatValue={formatVnd}
              />
            </AnalyticsCard>
            <AnalyticsCard title="Booking payment status" subtitle="Status distribution for per-booking payment records.">
              <DonutChart
                centerLabel="payments"
                centerValue={String(report.paymentStatuses.reduce((sum, row) => sum + row.count, 0))}
                data={report.paymentStatuses.map((row) => ({ label: row.label, value: row.count }))}
              />
            </AnalyticsCard>
          </section>

          <section className="sp-exception-strip">
            <VisualStat icon="bi-stopwatch-fill" label="Average parking duration" value={formatDurationMinutes(report.averageDurationMinutes)} sub="Completed parking sessions" tone="teal" />
            <VisualStat icon="bi-arrow-counterclockwise" label="Refunds" value={formatVnd(report.revenue.refundAmount)} sub={`${report.revenue.refundCount} posted · excluded from revenue`} tone="rose" />
            <VisualStat icon="bi-sliders" label="Other adjustments" value={formatVnd(report.revenue.adjustmentAmount)} sub={`${report.revenue.adjustmentCount} posted · separate total`} tone="blue" />
          </section>

          <details className="sp-detail-panel">
            <summary><span><i className="bi bi-table" /> Detailed report tables</span></summary>
            <div className="sp-card sp-detail-grid">
              <MetricTable title="Revenue by Day" label="Date" rows={report.byDay} />
              <MetricTable title="Revenue by Week" label="Week starting" rows={report.byWeek} />
              <MetricTable title="Revenue by Month" label="Month" rows={report.byMonth} />
              <NamedTable title="Revenue by Source" label="Source" rows={report.bySource} />
              <NamedTable title="Revenue by Vehicle Type" label="Vehicle Type" rows={report.byVehicleType} />
              <NamedTable title="Revenue by Floor" label="Floor" rows={report.byFloor} />
              <NamedTable title="Booking Payment Status" label="Status" rows={report.paymentStatuses} showRevenue={false} />
            </div>
          </details>
        </>
      )}
    </AdminLayout>
  )
}

function MetricTable({ title, label, rows }: { title: string; label: string; rows: TimeRow[] }) {
  return <NamedTable title={title} label={label} rows={rows.map((row) => ({ ...row, label: row.period }))} />
}

function NamedTable({
  label,
  rows,
  showRevenue = true,
  title,
}: {
  label: string
  rows: MetricRow[]
  showRevenue?: boolean
  title: string
}) {
  return (
    <div className="sp-detail-table">
      <h3>{title}</h3>
      <div className="table-responsive">
        <table className="table table-sm table-hover mb-0 small align-middle">
          <thead className="table-light">
            <tr><th>{label}</th><th className="text-end">Count</th>{showRevenue && <th className="text-end">Revenue</th>}</tr>
          </thead>
          <tbody>
            {rows.length ? rows.map((row) => (
              <tr key={row.label}>
                <td>{row.label}</td>
                <td className="text-end">{row.count}</td>
                {showRevenue && <td className="text-end text-success fw-semibold">{formatVnd(row.revenue)}</td>}
              </tr>
            )) : (
              <tr><td colSpan={showRevenue ? 3 : 2} className="text-muted">No data</td></tr>
            )}
          </tbody>
        </table>
      </div>
    </div>
  )
}
