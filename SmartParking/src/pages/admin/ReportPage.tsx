import { useCallback, useEffect, useMemo, useState } from 'react'
import { requestJson } from './adminApi'
import { AdminLayout, Alert } from './adminShared'

/* ── Types & Constants ──────────────────────────────────────────────────── */

type RevenueDay = {
  date: string
  revenue: number | string
  tickets: number | string
}

type RevenueMonth = {
  month: string
  revenue: number | string
  tickets: number | string
}

type RevenueType = {
  revenue: number | string
  turns: number | string
  typeName: string
}

type RevenueVenue = {
  revenue: number | string
  tickets: number | string
  venue: string
}

type ReportData = {
  avgPerTicket: number | string
  byDay?: RevenueDay[]
  byMonth?: RevenueMonth[]
  canceled?: number | string
  endDate: string
  failed?: number | string
  grossEarnings: number | string
  paid: number | string
  pending?: number | string
  refunded?: number | string
  revenueByVehicleType?: RevenueType[]
  revenueByVenue?: RevenueVenue[]
  slotUtilizationRate: number | string
  startDate: string
  totalServed: number | string
  unpaid: number | string
  vehicleTurns: number | string
}

/* ── Helper Functions ────────────────────────────────────────────────────── */

// Formats a Date object into a YYYY-MM-DD string format
/* ── Event Handler ───────────────────────── */
// Handles the localDate action, processes inputs and state
function localDate(date: Date) {
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(
    date.getDate()
  ).padStart(2, '0')}`
}

// Converts arbitrary numeric or string input safely to a float number
/* ── Event Handler ───────────────────────── */
// Handles the numberValue action, processes inputs and state
function numberValue(value: unknown) {
  if (typeof value === 'number') return Number.isFinite(value) ? value : 0
  return Number.parseFloat(String(value ?? '').replace(/[^0-9.-]+/g, '')) || 0
}

// Formats numeric currency values into Vietnamese Dong currency display
/* ── Event Handler ───────────────────────── */
// Handles the formatVnd action, processes inputs and state
function formatVnd(value: unknown) {
  return new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(
    numberValue(value)
  )
}

// Escapes CSV cell content to prevent CSV injection or breaking characters
/* ── Event Handler ───────────────────────── */
// Handles the csvCell action, processes inputs and state
function csvCell(value: unknown) {
  let text = String(value ?? '')
  if (/^[=+@-]/.test(text)) text = `'${text}`
  return `"${text.replace(/"/g, '""')}"`
}

/* ── Component Definition ───────────────────────────────────────────────── */

/* ── Component Definition ───────────────────────── */
// Defines the AdminReportPage component, managing its local state and rendering
export default function AdminReportPage() {
  /* ── State Initialization ───────────────────────────────────────────────── */

  // Calculates default start date (30 days ago) and end date (today)
  const defaults = useMemo(() => {
    const end = new Date()
    const start = new Date()
    start.setDate(start.getDate() - 30)
    return { start: localDate(start), end: localDate(end) }
  }, [])

  // Date range filter picker state variables
  // Holds the state for startDate and tracks its changes
  const [startDate, setStartDate] = useState(defaults.start)
  // Holds the state for endDate and tracks its changes
  const [endDate, setEndDate] = useState(defaults.end)

  // Report analytical payload data state
  // Holds the state for report and tracks its changes
  const [report, setReport] = useState<ReportData | null>(null)
  // Request loading state indicator
  // Holds the state for loading and tracks its changes
  const [loading, setLoading] = useState(false)
  // Error message alert state
  // Holds the state for error and tracks its changes
  const [error, setError] = useState('')

  /* ── Data Fetching Hooks & Side Effects ─────────────────────────────────── */

  // Requests analytical data from backend report controller API for the selected date range
  const runReport = useCallback(async () => {
    setError('')
    if (!startDate || !endDate) {
      setError('Please select both a start and end date.')
      return
    }
    if (startDate > endDate) {
      setError('Start date cannot be after end date.')
      return
    }
    setLoading(true)
    try {
      setReport(
        await requestJson<ReportData>(
          `/Parking_Slot/ReportController?startDate=${encodeURIComponent(
            startDate
          )}&endDate=${encodeURIComponent(endDate)}`
        )
      )
    } catch (requestError) {
      setError(
        requestError instanceof Error ? requestError.message : 'Report generation failed.'
      )
    } finally {
      setLoading(false)
    }
  }, [endDate, startDate])

  // Trigger initial report generation on initial render
  /* ── Effect Hook ───────────────────────── */
  // Triggers on dependency changes to perform component side effects
  useEffect(() => {
    void runReport()
  }, []) // oxlint-disable-line react-hooks/exhaustive-deps

  /* ── Helper Functions & Event Handlers ──────────────────────────────────── */

  // Compiles generated report data into UTF-8 CSV format and triggers browser file download
  /* ── Event Handler ───────────────────────── */
  // Handles the exportCsv action, processes inputs and state
  function exportCsv() {
    if (!report) return
    const lines = [
      ['Date', 'Tickets', 'Revenue (VND)'],
      ...(report.byDay || []).map((row) => [row.date, row.tickets, row.revenue]),
      ['TOTAL', report.totalServed, report.grossEarnings],
      [],
      ['Month', 'Turns', 'Revenue (VND)'],
      ...(report.byMonth || []).map((row) => [row.month, row.tickets, row.revenue]),
      [],
      ['Vehicle Type', 'Turns', 'Revenue (VND)'],
      ...(report.revenueByVehicleType || []).map((row) => [row.typeName, row.turns, row.revenue]),
      [],
      ['Venue', 'Tickets', 'Revenue (VND)'],
      ...(report.revenueByVenue || []).map((row) => [row.venue, row.tickets, row.revenue]),
    ]
    const csv = `\uFEFF${lines.map((line) => line.map(csvCell).join(',')).join('\r\n')}`
    const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }))
    const link = document.createElement('a')
    link.href = url
    link.download = `report_${report.startDate}_to_${report.endDate}.csv`
    link.click()
    URL.revokeObjectURL(url)
  }

  /* ── Computed Properties ────────────────────────────────────────────────── */

  const served = numberValue(report?.totalServed)
  const paid = numberValue(report?.paid)
  const unpaid = numberValue(report?.unpaid)
  const collectionRate = paid + unpaid > 0 ? Math.round((paid / (paid + unpaid)) * 100) : 0
  const maxRevenue = Math.max(...(report?.byDay || []).map((day) => numberValue(day.revenue)), 0)

  /* ── Render ─────────────────────────────────────────────────────────────── */

  /* ── Render ───────────────────────── */
  // Renders the user interface and passes down props
  return (
    <AdminLayout>
      <header className="sp-page-header">
        <div>
          <h1>Analytics & Reports</h1>
          <p>Historical parking and payment data pulled directly from the system.</p>
        </div>
      </header>

      <Alert message={error} />

      <section className="sp-card p-4 mt-3 mb-4">
        <div className="row align-items-end g-3">
          <div className="col-md-3">
            <label className="form-label small fw-semibold text-uppercase text-muted">
              Start Date
            </label>
            <input
              type="date"
              className="form-control"
              value={startDate}
              onChange={(event) => setStartDate(event.target.value)}
            />
          </div>
          <div className="col-md-3">
            <label className="form-label small fw-semibold text-uppercase text-muted">
              End Date
            </label>
            <input
              type="date"
              className="form-control"
              value={endDate}
              onChange={(event) => setEndDate(event.target.value)}
            />
          </div>
          <div className="col-md-3">
            <button
              type="button"
              className="btn sp-btn-teal"
              disabled={loading}
              onClick={() => void runReport()}
            >
              {loading ? (
                'Loading...'
              ) : (
                <>
                  <i className="bi bi-file-earmark-bar-graph me-1" />
                  Show Report
                </>
              )}
            </button>
          </div>
          <div className="col-md-3 text-end">
            {report && (
              <button type="button" className="btn btn-outline-secondary" onClick={exportCsv}>
                <i className="bi bi-download me-1" />
                Export File
              </button>
            )}
          </div>
        </div>
      </section>

      {!report && !loading && (
        <section className="sp-card sp-empty-state">
          <div>
            <i className="bi bi-bar-chart-line display-5 text-muted" />
            <h2 className="h6 fw-bold text-dark mt-3">No report generated yet</h2>
            <p className="small text-muted">
              Dates default to the last 30 days. Click <strong>Show Report</strong> to load data.
            </p>
          </div>
        </section>
      )}

      {report && (
        <>
          <section className="row g-3 mb-4">
            <Stat label="Total Served" value={String(served)} sub="tickets in period" />
            <Stat
              label="Gross Earnings"
              value={formatVnd(report.grossEarnings)}
              sub="total revenue"
              color="text-success"
            />
            <Stat
              label="Avg per Ticket"
              value={formatVnd(report.avgPerTicket)}
              sub="average transaction"
              color="text-warning"
            />
            <Stat
              label="Collection Rate"
              value={`${collectionRate}%`}
              sub={`${paid} paid · ${unpaid} unpaid`}
              color="text-primary"
            />
          </section>

          <section className="row g-3 mb-4">
            <Stat
              label="Vehicle Turns"
              value={String(numberValue(report.vehicleTurns))}
              sub="completed checkout count"
              width="col-md-4"
            />
            <Stat
              label="Slot Utilization"
              value={`${numberValue(report.slotUtilizationRate).toFixed(2)}%`}
              sub="occupied minutes / capacity minutes"
              width="col-md-4"
              color="text-primary"
            />
            <div className="col-md-4">
              <div className="sp-stat-card">
                <span className="sp-stat-label">Payment Status Mix</span>
                <div className="small mt-2 text-secondary lh-lg">
                  Pending: <strong>{numberValue(report.pending)}</strong>
                  <br />
                  Failed: <strong>{numberValue(report.failed)}</strong>
                  <br />
                  Canceled: <strong>{numberValue(report.canceled)}</strong>
                  <br />
                  Refunded: <strong>{numberValue(report.refunded)}</strong>
                </div>
              </div>
            </div>
          </section>

          <section className="row g-3">
            <div className="col-lg-8">
              <div className="sp-card p-4 h-100">
                <h2 className="h5 fw-bold text-dark mb-1">Daily Revenue Breakdown</h2>
                <p className="small text-muted mb-4">
                  {report.startDate} to {report.endDate}
                </p>
                {!(report.byDay || []).length && (
                  <p className="text-muted text-center py-3">No data.</p>
                )}
                {(report.byDay || []).map((day) => (
                  <div className="sp-bar-row" key={day.date}>
                    <div className="sp-bar-date">{day.date}</div>
                    <div className="sp-bar-bg">
                      <div
                        className="sp-bar-fill"
                        style={{
                          width: `${
                            maxRevenue > 0
                              ? Math.max(
                                  4,
                                  Math.round((numberValue(day.revenue) / maxRevenue) * 100)
                                )
                              : 0
                          }%`,
                        }}
                      />
                    </div>
                    <div className="sp-bar-value">{formatVnd(day.revenue)}</div>
                  </div>
                ))}
              </div>
            </div>

            <ReportTable
              title="Period Summary"
              headers={['Date', 'Tickets', 'Revenue']}
              rows={[
                ...(report.byDay || []).map((day) => [
                  day.date,
                  day.tickets,
                  formatVnd(day.revenue),
                ]),
                ['TOTAL', served, formatVnd(report.grossEarnings)],
              ]}
            />
            <ReportTable
              title="Monthly Revenue"
              headers={['Month', 'Turns', 'Revenue']}
              rows={(report.byMonth || []).map((row) => [
                row.month,
                row.tickets,
                formatVnd(row.revenue),
              ])}
            />
            <ReportTable
              title="Revenue by Vehicle Type"
              headers={['Vehicle Type', 'Turns', 'Revenue']}
              rows={(report.revenueByVehicleType || []).map((row) => [
                row.typeName,
                row.turns,
                formatVnd(row.revenue),
              ])}
            />
            <ReportTable
              title="Revenue by Venue"
              headers={['Venue', 'Tickets', 'Revenue']}
              rows={(report.revenueByVenue || []).map((row) => [
                row.venue,
                row.tickets,
                formatVnd(row.revenue),
              ])}
            />
          </section>
        </>
      )}
    </AdminLayout>
  )
}

/* ── Sub-components ─────────────────────────────────────────────────────── */

// Stat summary card component
/* ── Event Handler ───────────────────────── */
// Handles the Stat action, processes inputs and state
function Stat({
  color = '',
  label,
  sub,
  value,
  width = 'col-md-3',
}: {
  color?: string
  label: string
  sub: string
  value: string
  width?: string
}) {
  /* ── Render ───────────────────────── */
  // Renders the user interface and passes down props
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

// Reusable table component for rendering metric breakdown tables
/* ── Event Handler ───────────────────────── */
// Handles the ReportTable action, processes inputs and state
function ReportTable({
  headers,
  rows,
  title,
}: {
  headers: string[]
  rows: (string | number)[][]
  title: string
}) {
  /* ── Render ───────────────────────── */
  // Renders the user interface and passes down props
  return (
    <div className="col-lg-4">
      <div className="sp-card p-4 h-100">
        <h2 className="h5 fw-bold text-dark mb-3">{title}</h2>
        <div className="table-responsive">
          <table className="table table-sm table-hover mb-0 small">
            <thead className="table-light">
              <tr>
                {headers.map((header) => (
                  <th key={header}>{header}</th>
                ))}
              </tr>
            </thead>
            <tbody>
              {rows.length ? (
                rows.map((row, index) => (
                  <tr
                    key={`${row[0]}-${index}`}
                    className={String(row[0]) === 'TOTAL' ? 'fw-bold table-light' : ''}
                  >
                    {row.map((value, column) => (
                      <td
                        key={column}
                        className={column === row.length - 1 ? 'text-success fw-semibold' : ''}
                      >
                        {value}
                      </td>
                    ))}
                  </tr>
                ))
              ) : (
                <tr>
                  <td colSpan={headers.length} className="text-muted">
                    No data
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  )
}
