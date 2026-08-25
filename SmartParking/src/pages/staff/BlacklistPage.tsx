import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react'
import { useAuth } from '../../hooks/useAuth'
import PageHeader from '../../components/PageHeader'
import { formatDate, requestJson } from '../admin/adminApi'
import { AdminLayout, Alert, Modal, ModalFooter, ModalHeader } from '../admin/adminShared'
import styles from './BlacklistPage.module.css'

type BlacklistEntry = {
  blacklistId: number
  customerName: string
  email?: string | null
  licensePlate?: string | null
  reason?: string | null
  createdByName?: string | null
  createdAt?: string | null
  updatedByName?: string | null
  updatedAt?: string | null
  entryType?: 'MANUAL' | 'FINANCIAL' | null
  sourceDebtId?: number | null
}

type OutstandingDebt = {
  debtId: number
  bookingId: number
  ticketId?: number | null
  customerId?: number | null
  customerName: string
  email?: string | null
  licensePlate?: string | null
  amount: number
  dueAt: string
  status: 'PENDING' | 'BLACKLISTED'
  blacklistId?: number | null
  createdAt?: string | null
}

type RestrictionRow = {
  key: string
  kind: 'VIOLATION' | 'DEBT'
  customerName: string
  email?: string | null
  licensePlate?: string | null
  status: 'BLOCKED' | 'PENDING' | 'BLACKLISTED'
  reason?: string | null
  amount?: number
  dueAt?: string | null
  updatedAt?: string | null
  staffName?: string | null
  blacklistEntry?: BlacklistEntry
  debt?: OutstandingDebt
}

type FaceEvidence = {
  success: boolean
  ticketId?: number | null
  checkInFace?: string | null
  checkOutFace?: string | null
  checkOutExit?: string | null
}

type ReportStatus = 'PENDING' | 'APPROVED' | 'REJECTED'

type BlacklistReport = {
  reportId: number
  customerName: string
  email?: string | null
  licensePlate?: string | null
  reason: string
  evidenceUrl?: string | null
  bookingId?: number | null
  status: ReportStatus
  reportedByName?: string | null
  createdAt?: string | null
  reviewedByName?: string | null
  reviewedAt?: string | null
  reviewNote?: string | null
  blacklistId?: number | null
}

type BlacklistResponse = { success: boolean; entries: BlacklistEntry[]; debts: OutstandingDebt[] }
type ReportsResponse = { success: boolean; reports: BlacklistReport[] }
type AlertState = { message: string; type: 'danger' | 'success' }
type ReviewTarget = { report: BlacklistReport; decision: 'APPROVE' | 'REJECT' }
type RestrictionTypeFilter = 'all' | 'violation' | 'debt'

const BLACKLIST_API = '/api/v1/blacklist'

function formatBlacklistLicensePlate(rawValue: string) {
  const upper = rawValue.toUpperCase().trim()
  const separatedPlate = upper.match(/^(\d{2})[.-]?([A-Z][A-Z0-9]?)[ -](\d{0,5})$/)
  if (separatedPlate) {
    return `${separatedPlate[1]}-${separatedPlate[2]}`
      + (separatedPlate[3] ? ` ${separatedPlate[3]}` : '')
  }

  const compact = upper.replace(/[^A-Z0-9]/g, '').slice(0, 9)
  const area = compact.slice(0, 2).replace(/\D/g, '')
  const tail = compact.slice(2)
  const completeMotorbikePlate = /^[A-Z][A-Z0-9]\d{5}$/.test(tail)
  const series = completeMotorbikePlate ? tail.slice(0, 2) : (tail.match(/^[A-Z]{0,2}/)?.[0] ?? '')
  const numbers = tail.slice(series.length).replace(/\D/g, '').slice(0, 5)
  return area + (series ? `-${series}` : '') + (numbers ? ` ${numbers}` : '')
}

function formatIdentifierPlate(rawValue?: string | null) {
  if (!rawValue) return 'NONE'
  const compact = rawValue.toUpperCase().replace(/[^A-Z0-9]/g, '')
  const match = compact.match(/^(\d{2})([A-Z][A-Z0-9]?)(\d{4,5})$/)
  return match ? `${match[1]}.${match[2]}-${match[3]}` : rawValue.toUpperCase().trim()
}

function formatIdentifiers(licensePlate?: string | null, email?: string | null) {
  return `${formatIdentifierPlate(licensePlate)} / ${email?.trim() || 'NONE'}`
}

export default function BlacklistPage() {
  const { role } = useAuth()
  const canReview = role === 'admin' || role === 'manager'
  const [entries, setEntries] = useState<BlacklistEntry[]>([])
  const [debts, setDebts] = useState<OutstandingDebt[]>([])
  const [reports, setReports] = useState<BlacklistReport[]>([])
  const [reportSearch, setReportSearch] = useState('')
  const [reportStatusFilter, setReportStatusFilter] = useState<'all' | ReportStatus>('all')
  const [blacklistSearch, setBlacklistSearch] = useState('')
  const [restrictionTypeFilter, setRestrictionTypeFilter] = useState<RestrictionTypeFilter>('all')
  const [loading, setLoading] = useState(true)
  const [submitting, setSubmitting] = useState(false)
  const [reportOpen, setReportOpen] = useState(false)
  const [addOpen, setAddOpen] = useState(false)
  const [editing, setEditing] = useState<BlacklistEntry | null>(null)
  const [detailsRow, setDetailsRow] = useState<RestrictionRow | null>(null)
  const [faceEvidence, setFaceEvidence] = useState<FaceEvidence | null>(null)
  const [faceLoading, setFaceLoading] = useState(false)
  const [faceError, setFaceError] = useState('')
  const [reviewTarget, setReviewTarget] = useState<ReviewTarget | null>(null)
  const [alert, setAlert] = useState<AlertState>({ message: '', type: 'success' })

  const showAlert = useCallback((message: string, type: AlertState['type']) => setAlert({ message, type }), [])

  const loadData = useCallback(async (silent = false) => {
    if (!silent) setLoading(true)
    try {
      const blacklistRequest = requestJson<BlacklistResponse>(BLACKLIST_API)
      const reportsRequest = canReview
        ? requestJson<ReportsResponse>(`${BLACKLIST_API}/reports`)
        : Promise.resolve<ReportsResponse>({ success: true, reports: [] })
      const [blacklistResponse, reportsResponse] = await Promise.all([blacklistRequest, reportsRequest])
      setEntries(Array.isArray(blacklistResponse.entries) ? blacklistResponse.entries : [])
      setDebts(Array.isArray(blacklistResponse.debts) ? blacklistResponse.debts : [])
      setReports(Array.isArray(reportsResponse.reports) ? reportsResponse.reports : [])
    } catch (error) {
      showAlert(error instanceof Error ? error.message : 'Unable to load blacklist data.', 'danger')
    } finally {
      setLoading(false)
    }
  }, [canReview, showAlert])

  useEffect(() => { void loadData() }, [loadData])

  useEffect(() => {
    if (!alert.message) return
    const timer = window.setTimeout(() => setAlert((value) => ({ ...value, message: '' })), 4000)
    return () => window.clearTimeout(timer)
  }, [alert.message])

  const restrictionRows = useMemo<RestrictionRow[]>(() => {
    const debtIds = new Set(debts.map((debt) => debt.debtId))
    const manualRows: RestrictionRow[] = entries
      .filter((entry) => entry.entryType !== 'FINANCIAL')
      .map((entry) => ({
        key: `blacklist-${entry.blacklistId}`,
        kind: 'VIOLATION',
        customerName: entry.customerName,
        email: entry.email,
        licensePlate: entry.licensePlate,
        status: 'BLOCKED',
        reason: entry.reason,
        updatedAt: entry.updatedAt || entry.createdAt,
        staffName: entry.updatedByName || entry.createdByName,
        blacklistEntry: entry,
      }))
    const debtRows: RestrictionRow[] = debts.map((debt) => ({
      key: `debt-${debt.debtId}`,
      kind: 'DEBT',
      customerName: debt.customerName,
      email: debt.email,
      licensePlate: debt.licensePlate,
      status: debt.status,
      amount: debt.amount,
      dueAt: debt.dueAt,
      updatedAt: debt.createdAt,
      debt,
    }))
    const orphanedFinancialRows: RestrictionRow[] = entries
      .filter((entry) => entry.entryType === 'FINANCIAL'
        && (!entry.sourceDebtId || !debtIds.has(entry.sourceDebtId)))
      .map((entry) => ({
        key: `financial-${entry.blacklistId}`,
        kind: 'DEBT',
        customerName: entry.customerName,
        email: entry.email,
        licensePlate: entry.licensePlate,
        status: 'BLACKLISTED',
        reason: entry.reason,
        updatedAt: entry.updatedAt || entry.createdAt,
        blacklistEntry: entry,
      }))
    return [...manualRows, ...debtRows, ...orphanedFinancialRows]
      .sort((left, right) => new Date(right.updatedAt || 0).getTime() - new Date(left.updatedAt || 0).getTime())
  }, [debts, entries])

  const filteredRows = useMemo(() => {
    const query = blacklistSearch.trim().toLowerCase()
    return restrictionRows.filter((row) => {
      const matchesType = restrictionTypeFilter === 'all'
        || (restrictionTypeFilter === 'violation' && row.kind === 'VIOLATION')
        || (restrictionTypeFilter === 'debt' && row.kind === 'DEBT')
      const matchesQuery = !query || [
        row.customerName,
        row.email,
        row.licensePlate,
        row.reason,
        row.staffName,
        row.status,
        row.debt?.debtId,
        row.debt?.bookingId,
      ].some((value) => String(value || '').toLowerCase().includes(query))
      return matchesType && matchesQuery
    })
  }, [blacklistSearch, restrictionRows, restrictionTypeFilter])

  const filteredReports = useMemo(() => {
    const query = reportSearch.trim().toLowerCase()
    return reports.filter((report) => {
      const matchesStatus = reportStatusFilter === 'all' || report.status === reportStatusFilter
      const matchesQuery = !query || [
        report.customerName,
        report.email,
        report.licensePlate,
        report.reason,
        report.status,
        report.reportedByName,
      ].some((value) => String(value || '').toLowerCase().includes(query))
      return matchesStatus && matchesQuery
    })
  }, [reportSearch, reportStatusFilter, reports])

  async function submitReport(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = event.currentTarget
    const values = Object.fromEntries(new FormData(form).entries()) as Record<string, string>
    const body = new URLSearchParams({
      customerName: values.customerName.trim(),
      email: values.email.trim().toLowerCase(),
      licensePlate: values.licensePlate.trim().toUpperCase(),
      reason: values.reason.trim(),
      evidenceUrl: values.evidenceUrl.trim(),
      bookingId: values.bookingId.trim(),
    })

    setSubmitting(true)
    try {
      await requestJson(`${BLACKLIST_API}/reports`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8' },
        body,
      })
      setReportOpen(false)
      await loadData(true)
      showAlert('Violation report submitted for review.', 'success')
    } catch (error) {
      showAlert(error instanceof Error ? error.message : 'Unable to submit the report.', 'danger')
    } finally {
      setSubmitting(false)
    }
  }

  async function reviewReport(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!reviewTarget) return
    const values = Object.fromEntries(new FormData(event.currentTarget).entries()) as Record<string, string>
    setSubmitting(true)
    try {
      await requestJson(`${BLACKLIST_API}/reports/review`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8' },
        body: new URLSearchParams({
          reportId: String(reviewTarget.report.reportId),
          decision: reviewTarget.decision,
          reviewNote: values.reviewNote.trim(),
        }),
      })
      const approved = reviewTarget.decision === 'APPROVE'
      setReviewTarget(null)
      await loadData(true)
      showAlert(approved ? 'Report approved and blacklist updated.' : 'Report rejected.', 'success')
    } catch (error) {
      showAlert(error instanceof Error ? error.message : 'Unable to review the report.', 'danger')
    } finally {
      setSubmitting(false)
    }
  }

  async function submitEntry(event: FormEvent<HTMLFormElement>, entry?: BlacklistEntry) {
    event.preventDefault()
    const form = event.currentTarget
    const values = Object.fromEntries(new FormData(form).entries()) as Record<string, string>
    const body = new URLSearchParams({
      customerName: values.customerName.trim(),
      email: values.email.trim().toLowerCase(),
      licensePlate: values.licensePlate.trim().toUpperCase(),
      reason: values.reason.trim(),
    })
    if (entry) body.set('blacklistId', String(entry.blacklistId))

    setSubmitting(true)
    try {
      await requestJson(entry ? `${BLACKLIST_API}/update` : BLACKLIST_API, {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8' },
        body,
      })
      setAddOpen(false)
      setEditing(null)
      await loadData(true)
      showAlert(entry ? 'Blacklist entry updated.' : 'Customer added directly to the blacklist.', 'success')
    } catch (error) {
      showAlert(error instanceof Error ? error.message : 'Unable to save the blacklist entry.', 'danger')
    } finally {
      setSubmitting(false)
    }
  }

  async function removeRestriction(row: RestrictionRow) {
    const isDebt = row.kind === 'DEBT' && Boolean(row.debt?.debtId)
    const confirmation = isDebt
      ? `Delete debt #${row.debt?.debtId} for ${row.customerName}? The debt will be cancelled and its financial blacklist restriction removed.`
      : `Remove ${row.customerName} from the blacklist? They will be allowed to book and check in again.`
    if (!window.confirm(confirmation)) return

    setSubmitting(true)
    try {
      if (isDebt) {
        await requestJson(`${BLACKLIST_API}/debt/delete`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8' },
          body: new URLSearchParams({ debtId: String(row.debt!.debtId) }),
        })
        showAlert('Debt cancelled and financial blacklist removed.', 'success')
      } else if (row.blacklistEntry) {
        await requestJson(`${BLACKLIST_API}/delete`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8' },
          body: new URLSearchParams({ blacklistId: String(row.blacklistEntry.blacklistId) }),
        })
        showAlert('Customer removed from the blacklist.', 'success')
      } else {
        throw new Error('This restriction cannot be deleted because its source record is unavailable.')
      }
      if (detailsRow?.key === row.key) closeDetails()
      await loadData(true)
    } catch (error) {
      showAlert(error instanceof Error ? error.message : 'Unable to delete this restriction.', 'danger')
    } finally {
      setSubmitting(false)
    }
  }

  async function openDetails(row: RestrictionRow) {
    setDetailsRow(row)
    setFaceEvidence(null)
    setFaceError('')
    setFaceLoading(true)
    const parameters = new URLSearchParams()
    if (row.debt?.ticketId) {
      parameters.set('ticketId', String(row.debt.ticketId))
    } else {
      if (row.email) parameters.set('email', row.email)
      if (row.licensePlate) parameters.set('licensePlate', row.licensePlate)
    }
    try {
      setFaceEvidence(await requestJson<FaceEvidence>(`/api/v1/scan/face?${parameters}`))
    } catch (error) {
      setFaceError(error instanceof Error ? error.message : 'Unable to load gate face evidence.')
    } finally {
      setFaceLoading(false)
    }
  }

  function closeDetails() {
    setDetailsRow(null)
    setFaceEvidence(null)
    setFaceError('')
    setFaceLoading(false)
  }

  const pendingCount = reports.filter((report) => report.status === 'PENDING').length

  return (
    <AdminLayout>
      <PageHeader
        title="Customer Blacklist"
        description="Review violations, outstanding debts, and every active customer restriction in one place."
        action={
          <div className="d-flex gap-2">
            <button type="button" className="btn sp-btn-teal" onClick={() => setReportOpen(true)}>
              <i className="bi bi-flag-fill me-2" />Report violation
            </button>
            {canReview && (
              <button type="button" className="btn btn-outline-danger" onClick={() => setAddOpen(true)}>
                <i className="bi bi-person-fill-slash me-2" />Add directly
              </button>
            )}
          </div>
        }
      />

      <Alert message={alert.message} type={alert.type} />

      <section className="row g-3 my-1 mb-4">
        <Summary label="Blocked Customers" value={entries.length} icon="bi-shield-fill-x" />
        <Summary label="Blocked Emails" value={entries.filter((entry) => entry.email).length} icon="bi-envelope-x-fill" />
        <Summary label="Blocked Plates" value={entries.filter((entry) => entry.licensePlate).length} icon="bi-car-front-fill" />
        {canReview
          ? <Summary label="Pending Reports" value={pendingCount} icon="bi-hourglass-split" />
          : <Summary label="Outstanding Debts" value={debts.length} icon="bi-cash-coin" />}
      </section>

      {canReview && <section className="sp-card p-4 mb-4">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-3">
          <div>
            <h2 className="h5 m-0 fw-bold text-dark">Violation requests</h2>
            <small className="text-muted">
              {canReview ? 'Review evidence before an offender is officially blocked.' : 'You can follow the status of reports submitted by you.'}
            </small>
          </div>
          <div className={styles.reportFilters}>
            <input
              className="form-control form-control-sm"
              type="search"
              aria-label="Search violation reports"
              value={reportSearch}
              onChange={(event) => setReportSearch(event.target.value)}
              placeholder="Search name, email, plate, reason"
            />
            <select
              className="form-select form-select-sm"
              aria-label="Filter violation reports by status"
              value={reportStatusFilter}
              onChange={(event) => setReportStatusFilter(event.target.value as 'all' | ReportStatus)}
            >
              <option value="all">All statuses</option>
              <option value="PENDING">Pending</option>
              <option value="APPROVED">Approved</option>
              <option value="REJECTED">Rejected</option>
            </select>
            <button type="button" className="btn btn-light border btn-sm" onClick={() => void loadData()}>
              <i className="bi bi-arrow-clockwise me-1" />Refresh
            </button>
          </div>
        </div>

        <div className="sp-table-wrap">
          <table className="table table-hover align-middle mb-0" style={{ fontSize: '0.82rem' }}>
            <thead className="table-light text-secondary">
              <tr>
                <th style={{ width: '180px' }}>Customer</th>
                <th style={{ width: '130px' }}>License Plate</th>
                <th style={{ width: '180px' }}>Email</th>
                <th>Violation / Evidence</th>
                <th style={{ width: '150px' }}>Reporter</th>
                <th style={{ width: '100px' }}>Status</th>
                {canReview && <th className="text-end" style={{ width: '140px' }}>Review</th>}
              </tr>
            </thead>
            <tbody>
              {loading && <tr><td colSpan={canReview ? 7 : 6} className="text-center text-muted py-4">Loading reports...</td></tr>}
              {!loading && filteredReports.length === 0 && <tr><td colSpan={canReview ? 7 : 6} className="text-center text-muted py-4">No violation reports found.</td></tr>}
              {!loading && filteredReports.map((report) => (
                <tr key={report.reportId}>
                  <td>
                    <strong className="text-dark">{report.customerName}</strong>
                    <div className="text-muted" style={{ fontSize: '0.72rem' }}>
                      Report #{report.reportId}{report.bookingId ? ` · Booking #${report.bookingId}` : ''}
                    </div>
                  </td>
                  <td>
                    {report.licensePlate ? (
                      <span className="badge bg-light text-dark border font-monospace px-2 py-1" style={{ fontSize: '0.74rem' }}>
                        {formatBlacklistLicensePlate(report.licensePlate)}
                      </span>
                    ) : (
                      <span className="text-muted small">-</span>
                    )}
                  </td>
                  <td>
                    {report.email ? (
                      <span className="text-muted small text-truncate d-inline-block" style={{ maxWidth: '170px', fontSize: '0.76rem' }} title={report.email}>
                        {report.email}
                      </span>
                    ) : (
                      <span className="text-muted small">-</span>
                    )}
                  </td>
                  <td>
                    <div className="text-secondary small">{report.reason}</div>
                    {report.evidenceUrl && (
                      <a href={report.evidenceUrl} target="_blank" rel="noreferrer" className="small d-inline-flex align-items-center gap-1 mt-1 text-decoration-none">
                        <span>Open evidence</span> <i className="bi bi-box-arrow-up-right" style={{ fontSize: '0.7rem' }} />
                      </a>
                    )}
                    {report.reviewNote && <div className="text-muted mt-1" style={{ fontSize: '0.72rem' }}>Review note: {report.reviewNote}</div>}
                  </td>
                  <td>
                    <div className="small text-dark fw-semibold">{report.reportedByName || '-'}</div>
                    <div className="text-muted" style={{ fontSize: '0.72rem' }}>{formatDate(report.createdAt)}</div>
                  </td>
                  <td><StatusBadge status={report.status} /></td>
                  {canReview && (
                    <td className="text-end text-nowrap">
                      {report.status === 'PENDING' ? (
                        <div className="d-flex justify-content-end gap-1">
                          <button type="button" className="btn btn-sm btn-success px-2 py-0.5" style={{ fontSize: '0.72rem' }} onClick={() => setReviewTarget({ report, decision: 'APPROVE' })}>
                            Approve
                          </button>
                          <button type="button" className="btn btn-sm btn-outline-danger px-2 py-0.5" style={{ fontSize: '0.72rem' }} onClick={() => setReviewTarget({ report, decision: 'REJECT' })}>
                            Reject
                          </button>
                        </div>
                      ) : (
                        <span className="text-muted" style={{ fontSize: '0.74rem' }}>{report.reviewedByName || '-'}</span>
                      )}
                    </td>
                  )}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>}

      <section className="sp-card p-4">
        <div className={`${styles.filterHeader} mb-3`}>
          <div>
            <h2 className="h5 m-0 fw-bold text-dark">Customer restrictions &amp; debts</h2>
            <small className="text-muted">Violation blocks and outstanding debts are combined without duplicating financial blacklist rows.</small>
          </div>
          <div className={styles.filterControls}>
            <div className={styles.searchField}>
              <i className="bi bi-search" aria-hidden="true" />
              <input
                className="form-control form-control-sm"
                type="search"
                aria-label="Search customer restrictions and debts"
                value={blacklistSearch}
                onChange={(event) => setBlacklistSearch(event.target.value)}
                placeholder="Search customer, identifier, debt, reason"
              />
            </div>
            <select
              className={`form-select form-select-sm ${styles.identifierSelect}`}
              aria-label="Filter restrictions by type"
              value={restrictionTypeFilter}
              onChange={(event) => setRestrictionTypeFilter(event.target.value as RestrictionTypeFilter)}
            >
              <option value="all">All types</option>
              <option value="violation">Violations</option>
              <option value="debt">Customer debts</option>
            </select>
            {(blacklistSearch || restrictionTypeFilter !== 'all') && (
              <button
                type="button"
                className="btn btn-light border btn-sm"
                onClick={() => {
                  setBlacklistSearch('')
                  setRestrictionTypeFilter('all')
                }}
              >
                <i className="bi bi-x-lg me-1" />Clear
              </button>
            )}
            <span className={styles.resultCount}>{filteredRows.length} / {restrictionRows.length}</span>
          </div>
        </div>
        <div className="sp-table-wrap">
          <table className="table table-hover align-middle mb-0" style={{ fontSize: '0.82rem' }}>
            <thead className="table-light text-secondary">
              <tr>
                <th style={{ width: '170px' }}>Customer</th>
                <th style={{ width: '90px' }}>Type</th>
                <th style={{ width: '130px' }}>License Plate</th>
                <th style={{ width: '180px' }}>Email</th>
                <th>Details / Reason</th>
                <th style={{ width: '135px' }}>Status / Date</th>
                <th style={{ width: '110px' }}>Staff</th>
                <th className="text-end" style={{ width: '150px' }}>Actions</th>
              </tr>
            </thead>
            <tbody>
              {loading && <tr><td colSpan={8} className="text-center text-muted py-4">Loading restrictions and debts...</td></tr>}
              {!loading && filteredRows.length === 0 && <tr><td colSpan={8} className="text-center text-muted py-4">No restrictions or outstanding debts found.</td></tr>}
              {!loading && filteredRows.map((row) => (
                <tr key={row.key}>
                  <td>
                    <strong className="text-dark">{row.customerName}</strong>
                    <div className="text-muted" style={{ fontSize: '0.72rem' }}>
                      {row.kind === 'DEBT'
                        ? `Debt #${row.debt?.debtId || row.blacklistEntry?.sourceDebtId || '-'}`
                        : `Blacklist #${row.blacklistEntry?.blacklistId || '-'}`}
                    </div>
                  </td>
                  <td><RestrictionTypeBadge kind={row.kind} /></td>
                  <td>
                    {row.licensePlate ? (
                      <span className="badge bg-light text-dark border font-monospace px-2 py-1" style={{ fontSize: '0.74rem' }}>
                        {formatBlacklistLicensePlate(row.licensePlate)}
                      </span>
                    ) : (
                      <span className="text-muted small">-</span>
                    )}
                  </td>
                  <td>
                    {row.email ? (
                      <span className="text-muted small text-truncate d-inline-block" style={{ maxWidth: '170px', fontSize: '0.76rem' }} title={row.email}>
                        {row.email}
                      </span>
                    ) : (
                      <span className="text-muted small">-</span>
                    )}
                  </td>
                  <td>
                    {row.kind === 'DEBT'
                      ? (row.debt ? <>
                        <strong className="text-danger small">{Number(row.amount).toLocaleString('vi-VN')} VND</strong>
                        <div className="text-muted" style={{ fontSize: '0.72rem' }}>Booking #{row.debt.bookingId}{row.debt.ticketId ? ` · Ticket #${row.debt.ticketId}` : ''}</div>
                      </> : <span className="text-muted small">{row.reason || 'Debt details unavailable'}</span>)
                      : <span className="text-secondary small">{row.reason || '-'}</span>}
                  </td>
                  <td>
                    <RestrictionStatusBadge status={row.status} />
                    <div className="text-muted" style={{ fontSize: '0.72rem', marginTop: '2px' }}>
                      {row.kind === 'DEBT' ? `Due ${formatDate(row.dueAt)}` : formatDate(row.updatedAt)}
                    </div>
                  </td>
                  <td><span className="small text-secondary">{row.kind === 'DEBT' ? 'System' : (row.staffName || '-')}</span></td>
                  <td className="text-end text-nowrap">
                    <div className="d-flex justify-content-end gap-1">
                      <button type="button" className="btn btn-sm btn-outline-primary px-2 py-0.5" style={{ fontSize: '0.72rem' }} onClick={() => void openDetails(row)}>
                        <i className="bi bi-eye-fill me-1" />Details
                      </button>
                      {canReview && row.kind === 'VIOLATION' && row.blacklistEntry && (
                        <button type="button" className="btn btn-sm btn-light border px-2 py-0.5" style={{ fontSize: '0.72rem' }} onClick={() => setEditing(row.blacklistEntry!)} disabled={submitting}>
                          <i className="bi bi-pencil-square me-1" />Edit
                        </button>
                      )}
                      {canReview && (
                        <button type="button" className="btn btn-sm btn-outline-danger px-2 py-0.5" style={{ fontSize: '0.72rem' }} onClick={() => void removeRestriction(row)} disabled={submitting}>
                          <i className="bi bi-trash3 me-1" />Delete
                        </button>
                      )}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>

      {reportOpen && <ReportModal busy={submitting} close={() => setReportOpen(false)} submit={submitReport} />}
      {reviewTarget && <ReviewModal target={reviewTarget} busy={submitting} close={() => setReviewTarget(null)} submit={reviewReport} />}
      {addOpen && <EntryModal title="Add customer directly to blacklist" busy={submitting} close={() => setAddOpen(false)} submit={submitEntry} />}
      {editing && <EntryModal title="Edit blacklist entry" busy={submitting} close={() => setEditing(null)} submit={(event) => submitEntry(event, editing)} entry={editing} />}
      {detailsRow && <RestrictionDetailsModal row={detailsRow} evidence={faceEvidence} loading={faceLoading} error={faceError} close={closeDetails} />}
    </AdminLayout>
  )
}

function Summary({ label, value, icon }: { label: string; value: number; icon: string }) {
  return <div className="col-6 col-xl-3"><div className="sp-card p-4 h-100 d-flex align-items-center justify-content-between">
    <div><div className="small text-muted fw-bold text-uppercase">{label}</div><div className="fs-3 fw-bold">{value}</div></div>
    <i className={`bi ${icon} fs-3 text-danger`} />
  </div></div>
}

function StatusBadge({ status }: { status: ReportStatus }) {
  const badge = status === 'APPROVED' ? 'text-bg-success' : status === 'REJECTED' ? 'text-bg-secondary' : 'text-bg-warning'
  return <span className={`badge ${badge}`}>{status}</span>
}

function RestrictionTypeBadge({ kind }: { kind: RestrictionRow['kind'] }) {
  return kind === 'DEBT'
    ? <span className="badge text-bg-warning"><i className="bi bi-cash-coin me-1" />Debt</span>
    : <span className="badge text-bg-danger"><i className="bi bi-shield-fill-x me-1" />Violation</span>
}

function RestrictionStatusBadge({ status }: { status: RestrictionRow['status'] }) {
  if (status === 'PENDING') return <span className="badge text-bg-warning">Pending</span>
  if (status === 'BLACKLISTED') return <span className="badge text-bg-danger">Overdue · Blocked</span>
  return <span className="badge text-bg-danger">Blocked</span>
}

function RestrictionDetailsModal({
  row,
  evidence,
  loading,
  error,
  close,
}: {
  row: RestrictionRow
  evidence: FaceEvidence | null
  loading: boolean
  error: string
  close: () => void
}) {
  const entry = row.blacklistEntry
  const debt = row.debt
  return <Modal onClose={close} size="lg" className={styles.detailsModal}>
    <ModalHeader close={close} title={`${row.kind === 'DEBT' ? 'Debt' : 'Blacklist'} details · ${row.customerName}`} />
    <div className="sp-modal-body">
      <div className="d-flex flex-wrap align-items-center gap-2 mb-3">
        <RestrictionTypeBadge kind={row.kind} />
        <RestrictionStatusBadge status={row.status} />
        <code className={styles.identifierValue}>{formatIdentifiers(row.licensePlate, row.email)}</code>
      </div>

      <section className={styles.detailSection} aria-label="Restriction information">
        <h3>Restriction information</h3>
        <div className={styles.detailGrid}>
          <DetailItem label="Customer" value={row.customerName} />
          <DetailItem label="Plate / Email" value={formatIdentifiers(row.licensePlate, row.email)} />
          {row.kind === 'VIOLATION' ? <>
            <DetailItem label="Blacklist ID" value={entry?.blacklistId ? `#${entry.blacklistId}` : '-'} />
            <DetailItem label="Entry type" value={entry?.entryType || 'MANUAL'} />
            <DetailItem label="Reason" value={row.reason || 'No reason provided'} wide />
            <DetailItem label="Created by" value={entry?.createdByName || '-'} />
            <DetailItem label="Created at" value={formatDate(entry?.createdAt)} />
            <DetailItem label="Updated by" value={entry?.updatedByName || entry?.createdByName || '-'} />
            <DetailItem label="Last updated" value={formatDate(entry?.updatedAt || entry?.createdAt)} />
          </> : <>
            <DetailItem label="Debt ID" value={debt?.debtId ? `#${debt.debtId}` : (entry?.sourceDebtId ? `#${entry.sourceDebtId}` : '-')} />
            <DetailItem label="Amount" value={debt ? `${Number(debt.amount).toLocaleString('vi-VN')} VND` : '-'} />
            <DetailItem label="Booking ID" value={debt?.bookingId ? `#${debt.bookingId}` : '-'} />
            <DetailItem label="Ticket ID" value={debt?.ticketId ? `#${debt.ticketId}` : '-'} />
            <DetailItem label="Financial blacklist ID" value={debt?.blacklistId ? `#${debt.blacklistId}` : (entry?.blacklistId ? `#${entry.blacklistId}` : 'Not blocked yet')} />
            <DetailItem label="Payment deadline" value={formatDate(debt?.dueAt)} />
            <DetailItem label="Debt created" value={formatDate(debt?.createdAt || row.updatedAt)} />
            <DetailItem label="Restriction owner" value="System" />
            {row.reason && <DetailItem label="Reason" value={row.reason} wide />}
          </>}
        </div>
      </section>

      <section className={styles.detailSection} aria-label="Gate face evidence">
        <div className={styles.evidenceHeading}>
          <div>
            <h3>Gate face evidence</h3>
            <p>Photo captured by the Face camera during the matching parking session.</p>
          </div>
          {evidence?.ticketId && <span className="badge text-bg-light border">Ticket #{evidence.ticketId}</span>}
        </div>
        {loading && <div className={styles.evidenceState}><span className="spinner-border spinner-border-sm" /> Loading face photos...</div>}
        {!loading && error && <div className="alert alert-warning mb-0">{error}</div>}
        {!loading && !error && <div className={styles.photoGrid}>
          <FacePhoto label="Check-in face" image={evidence?.checkInFace} icon="bi-person-bounding-box" />
        </div>}
      </section>
    </div>
    <div className="sp-modal-footer">
      <button type="button" className="btn btn-light border" onClick={close}>Close</button>
    </div>
  </Modal>
}

function DetailItem({ label, value, wide = false }: { label: string; value: string; wide?: boolean }) {
  return <div className={wide ? styles.detailWide : undefined}>
    <small>{label}</small>
    <strong>{value}</strong>
  </div>
}

function FacePhoto({ label, image, icon }: { label: string; image?: string | null; icon: string }) {
  return <figure className={styles.photoCard}>
    <figcaption><i className={`bi ${icon}`} />{label}</figcaption>
    {image
      ? <img src={image} alt={`${label} captured at the parking gate`} />
      : <div className={styles.photoEmpty}><i className="bi bi-image" /><span>No retained photo</span></div>}
  </figure>
}

function validateIdentity(values: Record<string, string>) {
  const errors: Record<string, string> = {}
  if (!(values.customerName || '').trim()) errors.customerName = 'Customer name is required.'
  const email = (values.email || '').trim()
  if (email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) errors.email = 'Please enter a valid email address.'
  if (!email && !(values.licensePlate || '').trim()) errors.licensePlate = 'At least one identifier—email or license plate—is required.'
  return errors
}

function IdentityFields({ errors, entry }: { errors: Record<string, string>; entry?: BlacklistEntry }) {
  return <>
    <div className="col-12">
      <label className="form-label fw-semibold" htmlFor="blacklist-name">Customer name</label>
      <input id="blacklist-name" name="customerName" className={`form-control${errors.customerName ? ' is-invalid' : ''}`} maxLength={100} required defaultValue={entry?.customerName || ''} />
      {errors.customerName && <div className="invalid-feedback d-block">{errors.customerName}</div>}
    </div>
    <div className="col-md-6">
      <label className="form-label fw-semibold" htmlFor="blacklist-email">Email</label>
      <input id="blacklist-email" name="email" className={`form-control${errors.email ? ' is-invalid' : ''}`} type="email" maxLength={255} defaultValue={entry?.email || ''} placeholder="customer@email.com" />
      {errors.email && <div className="invalid-feedback d-block">{errors.email}</div>}
    </div>
    <div className="col-md-6">
      <label className="form-label fw-semibold" htmlFor="blacklist-plate">License plate</label>
      <input id="blacklist-plate" name="licensePlate" className={`form-control text-uppercase${errors.licensePlate ? ' is-invalid' : ''}`} maxLength={12} defaultValue={formatBlacklistLicensePlate(entry?.licensePlate || '')} onChange={(event) => { event.currentTarget.value = formatBlacklistLicensePlate(event.currentTarget.value) }} placeholder="51-AA 12345" />
      {errors.licensePlate && <div className="invalid-feedback d-block">{errors.licensePlate}</div>}
    </div>
    <div className="col-12"><div className="form-text">At least one identifier—email or license plate—is required.</div></div>
  </>
}

function ReportModal({ busy, close, submit }: { busy: boolean; close: () => void; submit: (event: FormEvent<HTMLFormElement>) => void }) {
  const [errors, setErrors] = useState<Record<string, string>>({})
  function handleClose() { setErrors({}); close() }
  return <Modal onClose={handleClose} size="lg" className={styles.entryModal}>
    <form onSubmit={(event) => {
      event.preventDefault()
      const values = Object.fromEntries(new FormData(event.currentTarget).entries()) as Record<string, string>
      const next = validateIdentity(values)
      if (!values.reason.trim()) next.reason = 'Violation reason is required.'
      setErrors(next)
      if (Object.keys(next).length === 0) submit(event)
    }}>
      <ModalHeader close={handleClose} title="Report a suspected violation" />
      <div className="sp-modal-body"><div className="alert alert-info rounded-3 small">This report will not block the customer until a Manager or Admin approves it.</div>
        <div className="row g-3">
          <IdentityFields errors={errors} />
          <div className="col-12">
            <label className="form-label fw-semibold" htmlFor="report-reason">Violation reason</label>
            <textarea id="report-reason" name="reason" className={`form-control${errors.reason ? ' is-invalid' : ''}`} rows={4} maxLength={1000} required placeholder="Describe what happened, when it happened, and the applicable parking rule." />
            {errors.reason && <div className="invalid-feedback d-block">{errors.reason}</div>}
          </div>
          <div className="col-md-8"><label className="form-label fw-semibold" htmlFor="report-evidence">Evidence URL <span className="text-muted fw-normal">(optional)</span></label><input id="report-evidence" name="evidenceUrl" className="form-control" type="url" maxLength={2000} placeholder="https://..." /></div>
          <div className="col-md-4"><label className="form-label fw-semibold" htmlFor="report-booking">Booking ID <span className="text-muted fw-normal">(optional)</span></label><input id="report-booking" name="bookingId" className="form-control" type="number" min={1} step={1} /></div>
        </div>
      </div>
      <ModalFooter busy={busy} close={handleClose} label="Submit Report" />
    </form>
  </Modal>
}

function ReviewModal({ target, busy, close, submit }: { target: ReviewTarget; busy: boolean; close: () => void; submit: (event: FormEvent<HTMLFormElement>) => void }) {
  const approving = target.decision === 'APPROVE'
  return <Modal onClose={close}>
    <form onSubmit={submit}>
      <ModalHeader close={close} title={`${approving ? 'Approve' : 'Reject'} report #${target.report.reportId}`} />
      <div className="sp-modal-body">
        <p className="mb-2"><strong>{target.report.customerName}</strong></p>
        <p className="text-muted">{target.report.reason}</p>
        <label className="form-label fw-semibold" htmlFor="review-note">Review note <span className="text-muted fw-normal">{approving ? '(optional)' : '(required)'}</span></label>
        <textarea id="review-note" name="reviewNote" className="form-control" rows={3} maxLength={1000} required={!approving} placeholder="Record the basis for this decision." />
        {approving && <div className="alert alert-warning small mt-3 mb-0">Approval immediately creates or links an official blacklist entry.</div>}
      </div>
      <ModalFooter busy={busy} close={close} label={approving ? 'Approve & Block' : 'Reject Report'} />
    </form>
  </Modal>
}

function EntryModal({ title, busy, close, submit, entry }: { title: string; busy: boolean; close: () => void; submit: (event: FormEvent<HTMLFormElement>) => void; entry?: BlacklistEntry }) {
  const [errors, setErrors] = useState<Record<string, string>>({})
  function handleClose() { setErrors({}); close() }
  return <Modal onClose={handleClose} size="lg" className={styles.entryModal}>
    <form onSubmit={(event) => {
      event.preventDefault()
      const values = Object.fromEntries(new FormData(event.currentTarget).entries()) as Record<string, string>
      const next = validateIdentity(values)
      setErrors(next)
      if (Object.keys(next).length === 0) submit(event)
    }}>
      <ModalHeader close={handleClose} title={title} />
      <div className="sp-modal-body">
        <div className="alert alert-warning rounded-3 small">Use direct blocking only for urgent or already-confirmed cases. The customer will be rejected immediately.</div>
        <div className="row g-3">
          <IdentityFields errors={errors} entry={entry} />
          <div className="col-12"><label className="form-label fw-semibold" htmlFor="blacklist-reason">Reason</label><textarea id="blacklist-reason" name="reason" className="form-control" rows={4} maxLength={1000} defaultValue={entry?.reason || ''} placeholder="Unpaid parking fee, repeated rule violation, fraud, ..." /></div>
        </div>
      </div>
      <ModalFooter busy={busy} close={handleClose} label={entry ? 'Save Changes' : 'Block Customer'} />
    </form>
  </Modal>
}
