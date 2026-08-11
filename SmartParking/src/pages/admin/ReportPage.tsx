import { useCallback, useEffect, useMemo, useState } from 'react'
import { AdminLayout, Alert } from './adminShared'
import { requestJson } from './adminApi'
import AnalyticsFilterBar from './AnalyticsFilterBar'
import {
  analyticsQuery,
  csvCell,
  defaultAnalyticsFilters,
  formatVnd,
  numberValue,
  type AnalyticsFilterOptions,
  type AnalyticsFilters,
  type MetricRow,
} from './analytics'

type TimeRow = MetricRow & { period: string }

type ReportData = {
  startDate: string
  endDate: string
  totalSessions: number
  activeSessions: number
  completedSessions: number
  averageDurationMinutes: number
  slotUtilizationRate: number
  revenue: {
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

  const averageSettlement = useMemo(() => {
    if (!report?.revenue.settledTransactions) return 0
    return report.revenue.settledAmount / report.revenue.settledTransactions
  }, [report])

  function exportCsv() {
    if (!report) return
    const sections: unknown[][] = [
      ['Metric', 'Value'],
      ['Total sessions', report.totalSessions],
      ['Completed sessions', report.completedSessions],
      ['Average duration (minutes)', report.averageDurationMinutes],
      ['Slot utilization (%)', report.slotUtilizationRate],
      ['Verified revenue (VND)', report.revenue.settledAmount],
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
      <header className="sp-page-header d-flex justify-content-between align-items-start">
        <div>
          <h1>Analytics & Reports</h1>
          <p>Verified revenue and real parking sessions grouped for operations review.</p>
        </div>
        {report && (
          <button type="button" className="btn btn-outline-secondary" onClick={exportCsv}>
            <i className="bi bi-download me-1" />Export CSV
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

      {!report && loading && <div className="text-muted">Generating report...</div>}

      {report && (
        <>
          <section className="row g-3 mb-4">
            <Stat label="Sessions" value={report.totalSessions} sub={`${report.completedSessions} completed`} />
            <Stat
              label="Verified Revenue"
              value={formatVnd(report.revenue.settledAmount)}
              sub={`${report.revenue.settledTransactions} settled payments`}
              color="text-success"
            />
            <Stat label="Avg Settlement" value={formatVnd(averageSettlement)} sub="per settled payment" />
            <Stat
              label="Slot Utilization"
              value={`${numberValue(report.slotUtilizationRate).toFixed(2)}%`}
              sub="occupied minutes / filtered capacity"
              color="text-primary"
            />
          </section>

          <section className="row g-3 mb-4">
            <Stat
              label="Average Duration"
              value={`${Math.round(numberValue(report.averageDurationMinutes))} min`}
              sub="completed sessions"
              width="col-lg-4"
            />
            <Stat
              label="Refunds"
              value={formatVnd(report.revenue.refundAmount)}
              sub={`${report.revenue.refundCount} posted refunds — not counted as revenue`}
              color="text-danger"
              width="col-lg-4"
            />
            <Stat
              label="Other Adjustments"
              value={formatVnd(report.revenue.adjustmentAmount)}
              sub={`${report.revenue.adjustmentCount} posted adjustments — separate total`}
              color="text-primary"
              width="col-lg-4"
            />
          </section>

          <section className="row g-3">
            <MetricTable title="Revenue by Day" label="Date" rows={report.byDay} />
            <MetricTable title="Revenue by Week" label="Week starting" rows={report.byWeek} />
            <MetricTable title="Revenue by Month" label="Month" rows={report.byMonth} />
            <NamedTable title="Revenue by Source" label="Source" rows={report.bySource} />
            <NamedTable title="Revenue by Vehicle Type" label="Vehicle Type" rows={report.byVehicleType} />
            <NamedTable title="Revenue by Floor" label="Floor" rows={report.byFloor} />
            <NamedTable title="Payment Status Mix" label="Status" rows={report.paymentStatuses} showRevenue={false} />
          </section>
        </>
      )}
    </AdminLayout>
  )
}

function Stat({
  color = '', label, sub, value, width = 'col-md-3',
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
    <div className="col-lg-6">
      <div className="sp-card p-4 h-100">
        <h2 className="h5 fw-bold text-dark mb-3">{title}</h2>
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
    </div>
  )
}
