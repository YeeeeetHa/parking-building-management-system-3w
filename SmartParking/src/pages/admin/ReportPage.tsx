import { useCallback, useEffect, useMemo, useState } from 'react'
import { AdminLayout, Alert } from './adminShared'
import { requestJson } from './adminApi'
import AnalyticsFilterBar from './AnalyticsFilterBar'
import {
  AnalyticsCard,
  MultiLineChart,
  VisualStat,
  type ChartDatum,
} from './AnalyticsCharts'
import {
  analyticsQuery,
  csvCell,
  defaultAnalyticsFilters,
  formatVnd,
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
  revenue: {
    bookingTransactions: number
    bookingAmount: number
    monthlyPassTransactions: number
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
}

export default function AdminReportPage() {
  const [filters, setFilters] = useState<AnalyticsFilters>(() => defaultAnalyticsFilters())
  const [options, setOptions] = useState<AnalyticsFilterOptions | null>(null)
  const [report, setReport] = useState<ReportData | null>(null)
  const [trendMode, setTrendMode] = useState<TrendMode>('day')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')

  const runReport = useCallback(async (selectedFilters = filters) => {
    setError('')
    if (!selectedFilters.allTimes && (!selectedFilters.startDate || !selectedFilters.endDate
      || selectedFilters.startDate > selectedFilters.endDate)) {
      setError('Select a valid date range before generating the report.')
      return
    }
    setLoading(true)
    try {
      setReport(await requestJson<ReportData>(`/api/v1/admin/reports?${analyticsQuery(selectedFilters)}`))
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

  const trendSeries = useMemo(() => {
    if (!report) return []
    const nonMonthlyRows = trendMode === 'day'
      ? report.nonMonthlyPassByDay
      : trendMode === 'week' ? report.nonMonthlyPassByWeek : report.nonMonthlyPassByMonth
    const monthlyRows = trendMode === 'day'
      ? report.monthlyPassByDay
      : trendMode === 'week' ? report.monthlyPassByWeek : report.monthlyPassByMonth
    const toChartData = (rows: TimeRow[]): ChartDatum[] => rows.map((row) => ({
      label: row.period,
      value: row.revenue,
      meta: `${row.count} transactions`,
    }))
    return [
      { label: 'Parking revenue', color: '#0f766e', data: toChartData(nonMonthlyRows) },
      { label: 'Monthly-pass revenue', color: '#7c3aed', data: toChartData(monthlyRows) },
    ]
  }, [report, trendMode])

  function exportCsv() {
    if (!report) return
    const sections: unknown[][] = [
      ['Metric', 'Value'],
      ['Total sessions', report.totalSessions],
      ['Completed sessions', report.completedSessions],
      ['Total verified revenue (VND)', report.revenue.settledAmount],
      ['Total verified transactions', report.revenue.settledTransactions],
      ['Booking revenue (VND)', report.revenue.bookingAmount],
      ['Booking payments', report.revenue.bookingTransactions],
      ['Monthly-pass revenue (VND)', report.revenue.monthlyPassAmount],
      ['Monthly-pass purchases / renewals', report.revenue.monthlyPassTransactions],
      [],
      ['Daily period', 'Settled transactions', 'Verified revenue (VND)'],
      ...report.byDay.map((row) => [row.period, row.count, row.revenue]),
      [],
      ['Week starting', 'Settled transactions', 'Verified revenue (VND)'],
      ...report.byWeek.map((row) => [row.period, row.count, row.revenue]),
      [],
      ['Month', 'Settled transactions', 'Verified revenue (VND)'],
      ...report.byMonth.map((row) => [row.period, row.count, row.revenue]),
    ]
    const csv = `\uFEFF${sections.map((line) => line.map(csvCell).join(',')).join('\r\n')}`
    const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }))
    const link = document.createElement('a')
    link.href = url
    link.download = filters.allTimes
      ? 'analytics_all_times.csv'
      : `analytics_${report.startDate}_to_${report.endDate}.csv`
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
        onSubmit={(selectedFilters) => void runReport(selectedFilters)}
      />

      {!report && loading && <div className="sp-loading-state"><span className="spinner-border spinner-border-sm" /> Generating report...</div>}

      {report && (
        <>
          <section className="sp-report-summary-grid">
            <VisualStat
              icon="bi-signpost-split-fill"
              label="Parking sessions"
              value={report.totalSessions}
              sub={`${report.completedSessions} completed · ${report.activeSessions} active`}
              tone="teal"
              progress={report.totalSessions ? (report.completedSessions / report.totalSessions) * 100 : 0}
            />
            <AnalyticsCard className="sp-revenue-spotlight sp-report-total-revenue" title="Total revenue" subtitle="Verified booking and monthly-pass payments.">
              <div className="sp-report-total-revenue-body">
                <div className="sp-revenue-main">
                  <span><i className="bi bi-wallet2" /></span>
                  <div><strong>{formatVnd(report.revenue.settledAmount)}</strong><small>{report.revenue.settledTransactions} verified transactions</small></div>
                </div>
                <div className="sp-revenue-breakdown">
                  <div>
                    <span className="sp-exception-icon"><i className="bi bi-ticket-perforated-fill" /></span>
                    <span>Booking revenue<small>{report.revenue.bookingTransactions} payments</small></span>
                    <strong>{formatVnd(report.revenue.bookingAmount)}</strong>
                  </div>
                  <div>
                    <span className="sp-exception-icon"><i className="bi bi-calendar2-check-fill" /></span>
                    <span>Monthly-pass revenue<small>{report.revenue.monthlyPassTransactions} purchases / renewals</small></span>
                    <strong>{formatVnd(report.revenue.monthlyPassAmount)}</strong>
                  </div>
                </div>
              </div>
            </AnalyticsCard>
          </section>

          <AnalyticsCard
            className="sp-trend-card"
            title="Revenue trend"
            subtitle="Compare parking revenue excluding monthly passes against monthly-pass revenue."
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
            <MultiLineChart series={trendSeries} formatValue={formatVnd} />
          </AnalyticsCard>
        </>
      )}
    </AdminLayout>
  )
}
