import { useCallback, useEffect, useLayoutEffect, useMemo, useState, type FormEvent } from 'react'
import { createPortal } from 'react-dom'
import { useAuth } from '../../hooks/useAuth'
import PageHeader from '../../components/PageHeader'
import { formatDate, requestJson } from '../admin/adminApi'
import { ENDPOINTS } from '../../api/endpoints'
import { Alert, Modal, ModalFooter, ModalHeader, AttachmentLightbox, ThSort, useTableSort } from '../admin/adminShared'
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
  entryType?: 'MANUAL' | 'REPORTED' | null
}

type RestrictionRow = {
  key: string
  kind: 'VIOLATION'
  customerName: string
  email?: string | null
  licensePlate?: string | null
  status: 'BLOCKED'
  reason?: string | null
  updatedAt?: string | null
  staffName?: string | null
  blacklistEntry: BlacklistEntry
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

type BlacklistResponse = { success: boolean; entries: BlacklistEntry[] }
type ReportsResponse = { success: boolean; reports: BlacklistReport[] }
type AlertState = { message: string; type: 'danger' | 'success' }
type ReviewTarget = { report: BlacklistReport; decision: 'APPROVE' | 'REJECT' }

const BLACKLIST_API = ENDPOINTS.blacklist.root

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
  const normalizedRole = (role || '').toLowerCase()
  const canReview = normalizedRole === 'admin' || normalizedRole === 'manager'
  const [entries, setEntries] = useState<BlacklistEntry[]>([])
  const [reports, setReports] = useState<BlacklistReport[]>([])
  const [previewFile, setPreviewFile] = useState<{ fileName: string, filePath: string, fileType: string } | null>(null)
  const [pageActionHost, setPageActionHost] = useState<HTMLElement | null>(null)

  // Violation reports filters
  const [reportIdentitySearch, setReportIdentitySearch] = useState('')
  const [reportPlateSearch, setReportPlateSearch] = useState('')
  const [reportStatusFilter, setReportStatusFilter] = useState<'all' | ReportStatus>('all')
  const [reportStartDate, setReportStartDate] = useState('')
  const [reportEndDate, setReportEndDate] = useState('')

  // Customer restrictions filters
  const [resIdentitySearch, setResIdentitySearch] = useState('')
  const [resPlateSearch, setResPlateSearch] = useState('')
  const [resStartDate, setResStartDate] = useState('')
  const [resEndDate, setResEndDate] = useState('')

  const [loading, setLoading] = useState(true)
  const [submitting, setSubmitting] = useState(false)
  const [reportOpen, setReportOpen] = useState(false)
  const [addOpen, setAddOpen] = useState(false)
  const [editing, setEditing] = useState<BlacklistEntry | null>(null)
  const [deleteTarget, setDeleteTarget] = useState<RestrictionRow | null>(null)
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
      const reportsRequest = requestJson<ReportsResponse>(ENDPOINTS.blacklist.reports).catch(() => ({ success: true, reports: [] }))
      const [blacklistResponse, reportsResponse] = await Promise.all([blacklistRequest, reportsRequest])
      setEntries(Array.isArray(blacklistResponse.entries) ? blacklistResponse.entries : [])
      setReports(Array.isArray(reportsResponse.reports) ? reportsResponse.reports : [])
    } catch (error) {
      showAlert(error instanceof Error ? error.message : 'Unable to load blacklist data.', 'danger')
    } finally {
      setLoading(false)
    }
  }, [showAlert])

  useEffect(() => { void loadData() }, [loadData])

  useLayoutEffect(() => {
    setPageActionHost(document.getElementById('sp-account-page-actions'))
  }, [])

  useEffect(() => {
    if (!alert.message) return
    const timer = window.setTimeout(() => setAlert((value) => ({ ...value, message: '' })), 4000)
    return () => window.clearTimeout(timer)
  }, [alert.message])

  const restrictionRows = useMemo<RestrictionRow[]>(() => {
    return entries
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
      .sort((left, right) => new Date(right.updatedAt || 0).getTime() - new Date(left.updatedAt || 0).getTime())
  }, [entries])

  const filteredRows = useMemo(() => {
    const identityQ = resIdentitySearch.trim().toLowerCase()
    const plateQ = resPlateSearch.trim().toLowerCase().replace(/[^a-z0-9]/g, '')

    return restrictionRows.filter((row) => {
      if (identityQ) {
        const identity = `${row.customerName || ''} ${row.email || ''}`.toLowerCase()
        if (!identity.includes(identityQ)) return false
      }

      if (plateQ) {
        const rawPlate = String(row.licensePlate || '').toLowerCase().replace(/[^a-z0-9]/g, '')
        if (!rawPlate.includes(plateQ)) return false
      }

      if (resStartDate || resEndDate) {
        const rawDate = row.updatedAt || row.blacklistEntry?.createdAt || ''
        const rDate = rawDate ? String(rawDate).substring(0, 10) : ''
        if (!rDate) return false
        if (resStartDate && rDate < resStartDate) return false
        if (resEndDate && rDate > resEndDate) return false
      }

      return true
    })
  }, [resIdentitySearch, resPlateSearch, restrictionRows, resStartDate, resEndDate])

  const { sortedItems: sortedRestrictions, sortKey: restSortKey, sortDir: restSortDir, handleSort: handleRestSort, resetSort: resetRestSort } = useTableSort(
    filteredRows,
    'createdAt',
    'desc',
    {
      createdAt: (r) => r.blacklistEntry?.createdAt || '',
      status: () => 'BLOCKED',
      kind: (r) => r.kind,
      reason: (r) => r.reason || '',
      createdByName: (r) => r.staffName || '',
    }
  )

  const hasActiveResFilters = Boolean(
    resIdentitySearch ||
    resPlateSearch ||
    resStartDate ||
    resEndDate ||
    restSortKey !== 'createdAt' ||
    restSortDir !== 'desc'
  )

  const clearResFilters = () => {
    setResIdentitySearch('')
    setResPlateSearch('')
    setResStartDate('')
    setResEndDate('')
    resetRestSort('createdAt', 'desc')
  }

  const filteredReports = useMemo(() => {
    const identityQ = reportIdentitySearch.trim().toLowerCase()
    const plateQ = reportPlateSearch.trim().toLowerCase().replace(/[^a-z0-9]/g, '')

    return reports.filter((report) => {
      if (reportStatusFilter !== 'all' && report.status !== reportStatusFilter) return false

      if (identityQ) {
        const identity = `${report.customerName || ''} ${report.reportedByName || ''} ${report.email || ''}`.toLowerCase()
        if (!identity.includes(identityQ)) return false
      }

      if (plateQ) {
        const rawPlate = String(report.licensePlate || '').toLowerCase().replace(/[^a-z0-9]/g, '')
        if (!rawPlate.includes(plateQ)) return false
      }

      if (reportStartDate || reportEndDate) {
        const rDate = report.createdAt ? String(report.createdAt).substring(0, 10) : ''
        if (!rDate) return false
        if (reportStartDate && rDate < reportStartDate) return false
        if (reportEndDate && rDate > reportEndDate) return false
      }

      return true
    })
  }, [reportIdentitySearch, reportPlateSearch, reportStatusFilter, reportStartDate, reportEndDate, reports])

  const { sortedItems: sortedReports, sortKey: repSortKey, sortDir: repSortDir, handleSort: handleRepSort, resetSort: resetRepSort } = useTableSort(
    filteredReports,
    'createdAt',
    'desc'
  )

  const hasActiveReportFilters = Boolean(
    reportIdentitySearch ||
    reportPlateSearch ||
    reportStatusFilter !== 'all' ||
    reportStartDate ||
    reportEndDate ||
    repSortKey !== 'createdAt' ||
    repSortDir !== 'desc'
  )

  const clearReportFilters = () => {
    setReportIdentitySearch('')
    setReportPlateSearch('')
    setReportStatusFilter('all')
    setReportStartDate('')
    setReportEndDate('')
    resetRepSort('createdAt', 'desc')
  }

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
      const response = await requestJson<{ success: boolean; message?: string }>(ENDPOINTS.blacklist.reports, {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: body.toString(),
      })
      if (!response.success) throw new Error(response.message || 'Unable to submit report.')
      showAlert(response.message || 'Violation report submitted successfully.', 'success')
      setReportOpen(false)
      await loadData(true)
    } catch (error) {
      showAlert(error instanceof Error ? error.message : 'Unable to submit report.', 'danger')
    } finally {
      setSubmitting(false)
    }
  }

  async function reviewReport(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!reviewTarget) return
    const form = event.currentTarget
    const values = Object.fromEntries(new FormData(form).entries()) as Record<string, string>

    setSubmitting(true)
    try {
      const reviewEndpoint = reviewTarget.decision === 'APPROVE'
        ? ENDPOINTS.blacklist.approveReport(reviewTarget.report.reportId)
        : ENDPOINTS.blacklist.rejectReport(reviewTarget.report.reportId)
      const response = await requestJson<{ success: boolean; message?: string }>(
        reviewEndpoint,
        {
          method: 'POST',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: new URLSearchParams({
            reviewNote: values.reviewNote.trim(),
          }).toString(),
        },
      )
      if (!response.success) throw new Error(response.message || 'Unable to review report.')
      showAlert(response.message || 'Report reviewed successfully.', 'success')
      setReviewTarget(null)
      await loadData(true)
    } catch (error) {
      showAlert(error instanceof Error ? error.message : 'Unable to review report.', 'danger')
    } finally {
      setSubmitting(false)
    }
  }

  async function submitEntry(event: FormEvent<HTMLFormElement>, existing?: BlacklistEntry) {
    event.preventDefault()
    const form = event.currentTarget
    const values = Object.fromEntries(new FormData(form).entries()) as Record<string, string>
    const body = new URLSearchParams({
      customerName: values.customerName.trim(),
      email: values.email.trim().toLowerCase(),
      licensePlate: values.licensePlate.trim().toUpperCase(),
      reason: values.reason.trim(),
    })
    if (existing) body.set('blacklistId', String(existing.blacklistId))

    setSubmitting(true)
    try {
      const url = existing ? ENDPOINTS.blacklist.byId(existing.blacklistId) : BLACKLIST_API
      const response = await requestJson<{ success: boolean; message?: string }>(url, {
        method: existing ? 'PUT' : 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: body.toString(),
      })
      if (!response.success) throw new Error(response.message || 'Unable to save blacklist entry.')
      showAlert(response.message || 'Blacklist entry saved successfully.', 'success')
      setAddOpen(false)
      setEditing(null)
      await loadData(true)
    } catch (error) {
      showAlert(error instanceof Error ? error.message : 'Unable to save blacklist entry.', 'danger')
    } finally {
      setSubmitting(false)
    }
  }

  async function removeRestriction(row: RestrictionRow) {
    setSubmitting(true)
    try {
      const url = ENDPOINTS.blacklist.byId(row.blacklistEntry.blacklistId)
      const response = await requestJson<{ success: boolean; message?: string }>(url, {
        method: 'DELETE',
      })
      if (!response.success) throw new Error(response.message || 'Unable to delete restriction.')
      showAlert(response.message || 'Restriction removed successfully.', 'success')
      setDeleteTarget(null)
      if (detailsRow?.key === row.key) closeDetails()
      await loadData(true)
    } catch (error) {
      showAlert(error instanceof Error ? error.message : 'Unable to delete restriction.', 'danger')
      setDeleteTarget(null)
    } finally {
      setSubmitting(false)
    }
  }

  async function openDetails(row: RestrictionRow) {
    setDetailsRow(row)
    setFaceEvidence(null)
    setFaceError('')

    const email = row.email
    const licensePlate = row.licensePlate

    setFaceLoading(true)
    const parameters = new URLSearchParams()
    if (email) parameters.set('email', email)
    if (licensePlate) parameters.set('licensePlate', licensePlate)

    try {
      setFaceEvidence(await requestJson<FaceEvidence>(`${ENDPOINTS.gate.face}?${parameters}`))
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
  const pageActions = (
    <div className={styles.pageHeaderActions}>
      <button type="button" className="btn btn-sm sp-btn-teal d-inline-flex align-items-center" onClick={() => setReportOpen(true)}>
        <i className="bi bi-flag-fill me-1.5" />Report violation
      </button>
      {canReview && (
        <button type="button" className="btn btn-sm btn-outline-danger d-inline-flex align-items-center" onClick={() => setAddOpen(true)}>
          <i className="bi bi-person-fill-slash me-1.5" />Add directly
        </button>
      )}
    </div>
  )

  return (
    <>
      <PageHeader
        title="Customer Blacklist"
        description="Review violations and manage every active customer blacklist restriction in one place."
      />
      {pageActionHost ? createPortal(pageActions, pageActionHost) : null}

      <Alert message={alert.message} type={alert.type} />

      <section className="row g-3 my-1 mb-4">
        <Summary label="Blocked Customers" value={entries.length} icon="bi-shield-fill-x" />
        <Summary label="Blocked Emails" value={entries.filter((entry) => entry.email).length} icon="bi-envelope-x-fill" />
        <Summary label="Blocked Plates" value={entries.filter((entry) => entry.licensePlate).length} icon="bi-car-front-fill" />
        <Summary label="Pending Reports" value={pendingCount} icon="bi-hourglass-split" />
      </section>

      <section className="sp-card p-4 mb-4">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-3">
          <div>
            <h2 className="h5 m-0 fw-bold text-dark">Violation requests</h2>
            <small className="text-muted">
              {canReview ? 'Review evidence before an offender is officially blocked.' : 'Follow the status of violation reports submitted by staff.'}
            </small>
          </div>
          <span className="badge bg-light text-secondary border">
            {filteredReports.length} / {reports.length} reports
          </span>
        </div>

        <div className={styles.filterPanel}>
          <div className={`${styles.filterGrid} ${styles.reportFilterGrid}`}>
            <div className={`${styles.filterField} ${styles.identityField}`}>
              <label htmlFor="report-identity-search">Customer, reporter or email</label>
              <div className={styles.compactSearch}>
                <i className="bi bi-search" aria-hidden="true" />
                <input
                  id="report-identity-search"
                  className="form-control form-control-sm"
                  type="search"
                  value={reportIdentitySearch}
                  onChange={(e) => setReportIdentitySearch(e.target.value)}
                  placeholder="Search customer, reporter, email..."
                />
              </div>
            </div>
            <div className={styles.filterField}>
              <label htmlFor="report-plate-search">License plate</label>
              <input
                id="report-plate-search"
                className="form-control form-control-sm text-uppercase font-monospace"
                type="search"
                value={reportPlateSearch}
                onChange={(e) => setReportPlateSearch(e.target.value)}
                placeholder="29A-123.45"
              />
            </div>
            <div className={styles.filterField}>
              <label htmlFor="report-status-filter">Status</label>
              <select
                id="report-status-filter"
                className="form-select form-select-sm"
                value={reportStatusFilter}
                onChange={(e) => setReportStatusFilter(e.target.value as 'all' | ReportStatus)}
              >
                <option value="all">All statuses</option>
                <option value="PENDING">Pending</option>
                <option value="APPROVED">Approved</option>
                <option value="REJECTED">Rejected</option>
              </select>
            </div>
          </div>

          <div className={styles.filterRow2}>
            <div className={`${styles.filterField} ${styles.dateFieldWrap}`}>
              <label>Reported at</label>
              <div className={styles.dateRange}>
                <input
                  type="date"
                  className="form-control form-control-sm"
                  value={reportStartDate}
                  onChange={(e) => setReportStartDate(e.target.value)}
                  title="Report submission start date"
                  aria-label="Report submission start date"
                />
                <span aria-hidden="true">→</span>
                <input
                  type="date"
                  className="form-control form-control-sm"
                  value={reportEndDate}
                  onChange={(e) => setReportEndDate(e.target.value)}
                  title="Report submission end date"
                  aria-label="Report submission end date"
                />
              </div>
            </div>
            <div className={styles.filterActions}>
              {hasActiveReportFilters && (
                <button type="button" className={styles.resetButton} onClick={clearReportFilters} title="Reset report filters">
                  <i className="bi bi-x-circle" aria-hidden="true" />
                  <span>Reset</span>
                </button>
              )}
              <button type="button" className={styles.refreshButton} onClick={() => void loadData()}>
                <i className="bi bi-arrow-clockwise" aria-hidden="true" />
                <span>Refresh</span>
              </button>
            </div>
          </div>
        </div>

        <div className="sp-table-wrap">
          <table className="table table-hover align-middle mb-0" style={{ fontSize: '0.78rem' }}>
            <thead className="table-light text-secondary text-uppercase" style={{ fontSize: '0.68rem', letterSpacing: '0.04em' }}>
              <tr>
                <ThSort label="Customer" sortKey="customerName" currentSortKey={repSortKey} currentSortDir={repSortDir} onSort={handleRepSort} style={{ width: '105px' }} />
                <ThSort label="License Plate" sortKey="licensePlate" currentSortKey={repSortKey} currentSortDir={repSortDir} onSort={handleRepSort} style={{ width: '80px' }} />
                <ThSort label="Email" sortKey="email" currentSortKey={repSortKey} currentSortDir={repSortDir} onSort={handleRepSort} style={{ width: '110px' }} />
                <ThSort label="Violation / Evidence" sortKey="reason" currentSortKey={repSortKey} currentSortDir={repSortDir} onSort={handleRepSort} />
                <ThSort label="Reporter" sortKey="reportedByName" currentSortKey={repSortKey} currentSortDir={repSortDir} onSort={handleRepSort} style={{ width: '90px' }} />
                <ThSort label="Status" sortKey="status" currentSortKey={repSortKey} currentSortDir={repSortDir} onSort={handleRepSort} style={{ width: '70px' }} />
                <th className="text-end pe-2" style={{ width: '75px' }}>Review</th>
              </tr>
            </thead>
            <tbody>
              {loading && <tr><td colSpan={7} className="text-center text-muted py-4">Loading reports...</td></tr>}
              {!loading && sortedReports.length === 0 && <tr><td colSpan={7} className="text-center text-muted py-4">No violation reports found matching criteria.</td></tr>}
              {!loading && sortedReports.map((report) => (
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
                      <span className="text-muted small d-inline-block" style={{ fontSize: '0.74rem', wordBreak: 'break-word', lineHeight: 1.25 }} title={report.email}>
                        {report.email}
                      </span>
                    ) : (
                      <span className="text-muted small">-</span>
                    )}
                  </td>
                  <td>
                    <div className="text-secondary small">{report.reason}</div>
                    {report.evidenceUrl && (
                      <button
                        type="button"
                        onClick={() => setPreviewFile({
                          fileName: report.evidenceUrl ? report.evidenceUrl.split('/').pop() || 'Evidence' : 'Evidence',
                          filePath: report.evidenceUrl || '',
                          fileType: report.evidenceUrl?.toLowerCase().endsWith('.pdf') ? 'application/pdf' : 'image/jpeg'
                        })}
                        className="small d-inline-flex align-items-center gap-1 mt-1 text-decoration-none border-0 bg-transparent text-primary p-0"
                        style={{ cursor: 'pointer' }}
                      >
                        <span>Open evidence</span> <i className="bi bi-box-arrow-up-right" style={{ fontSize: '0.68rem' }} />
                      </button>
                    )}
                    {report.reviewNote && <div className="text-muted mt-1" style={{ fontSize: '0.72rem' }}>Review note: {report.reviewNote}</div>}
                  </td>
                  <td>
                    <div className="small text-dark fw-semibold">{report.reportedByName || '-'}</div>
                    <div className="text-muted" style={{ fontSize: '0.72rem' }}>{formatDate(report.createdAt)}</div>
                  </td>
                  <td><StatusBadge status={report.status} /></td>
                  <td className="text-end text-nowrap" style={{ width: '110px' }}>
                    {report.status === 'PENDING' ? (
                      canReview ? (
                        <div className="d-flex flex-column gap-1 align-items-end">
                          <button
                            type="button"
                            className="btn btn-sm btn-success w-100 py-0 px-1"
                            style={{ fontSize: '0.7rem', height: '22px', lineHeight: '20px' }}
                            onClick={() => setReviewTarget({ report, decision: 'APPROVE' })}
                          >
                            Approve
                          </button>
                          <button
                            type="button"
                            className="btn btn-sm btn-outline-danger w-100 py-0 px-1"
                            style={{ fontSize: '0.7rem', height: '22px', lineHeight: '20px' }}
                            onClick={() => setReviewTarget({ report, decision: 'REJECT' })}
                          >
                            Reject
                          </button>
                        </div>
                      ) : (
                        <span
                          className="badge bg-secondary bg-opacity-10 text-secondary border px-2 py-1"
                          style={{ fontSize: '0.72rem' }}
                          title="Requires Manager or Admin role to review"
                        >
                          Pending Review
                        </span>
                      )
                    ) : (
                      <span className="text-muted" style={{ fontSize: '0.74rem' }}>{report.reviewedByName || '-'}</span>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>

      <section className="sp-card p-4">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-3">
          <div>
            <h2 className="h5 m-0 fw-bold text-dark">Customer restrictions</h2>
            <small className="text-muted">Active customer violation blocks.</small>
          </div>
          <span className="badge bg-light text-secondary border">
            {filteredRows.length} / {restrictionRows.length} restrictions
          </span>
        </div>

        <div className={styles.filterPanel}>
          <div className={`${styles.filterGrid} ${styles.restrictionFilterGrid}`}>
            <div className={`${styles.filterField} ${styles.identityField}`}>
              <label htmlFor="restriction-identity-search">Customer or email</label>
              <div className={styles.compactSearch}>
                <i className="bi bi-search" aria-hidden="true" />
                <input
                  id="restriction-identity-search"
                  className="form-control form-control-sm"
                  type="search"
                  value={resIdentitySearch}
                  onChange={(e) => setResIdentitySearch(e.target.value)}
                  placeholder="Search customer, email..."
                />
              </div>
            </div>
            <div className={styles.filterField}>
              <label htmlFor="restriction-plate-search">License plate</label>
              <input
                id="restriction-plate-search"
                className="form-control form-control-sm text-uppercase font-monospace"
                type="search"
                value={resPlateSearch}
                onChange={(e) => setResPlateSearch(e.target.value)}
                placeholder="60-AA 12345"
              />
            </div>
          </div>

          <div className={styles.filterRow2}>
            <div className={`${styles.filterField} ${styles.dateFieldWrap}`}>
              <label>Restriction date</label>
              <div className={styles.dateRange}>
                <input
                  type="date"
                  className="form-control form-control-sm"
                  value={resStartDate}
                  onChange={(e) => setResStartDate(e.target.value)}
                  title="Restriction record start date"
                  aria-label="Restriction record start date"
                />
                <span aria-hidden="true">→</span>
                <input
                  type="date"
                  className="form-control form-control-sm"
                  value={resEndDate}
                  onChange={(e) => setResEndDate(e.target.value)}
                  title="Restriction record end date"
                  aria-label="Restriction record end date"
                />
              </div>
            </div>
            <div className={styles.filterActions}>
              {hasActiveResFilters && (
                <button type="button" className={styles.resetButton} onClick={clearResFilters} title="Reset restriction filters">
                  <i className="bi bi-x-circle" aria-hidden="true" />
                  <span>Reset</span>
                </button>
              )}
              <button type="button" className={styles.refreshButton} onClick={() => void loadData()}>
                <i className="bi bi-arrow-clockwise" aria-hidden="true" />
                <span>Refresh</span>
              </button>
            </div>
          </div>
        </div>
        <div className="sp-table-wrap">
          <table className="table table-hover align-middle mb-0" style={{ fontSize: '0.76rem' }}>
            <thead className="table-light text-secondary text-uppercase" style={{ fontSize: '0.66rem', letterSpacing: '0.04em' }}>
              <tr>
                <ThSort label="Customer" sortKey="customerName" currentSortKey={restSortKey} currentSortDir={restSortDir} onSort={handleRestSort} style={{ width: '95px' }} />
                <ThSort label="Type" sortKey="kind" currentSortKey={restSortKey} currentSortDir={restSortDir} onSort={handleRestSort} style={{ width: '55px' }} />
                <ThSort label="License Plate" sortKey="licensePlate" currentSortKey={restSortKey} currentSortDir={restSortDir} onSort={handleRestSort} style={{ width: '80px' }} />
                <ThSort label="Email" sortKey="email" currentSortKey={restSortKey} currentSortDir={restSortDir} onSort={handleRestSort} style={{ width: '110px' }} />
                <ThSort label="Details / Reason" sortKey="reason" currentSortKey={restSortKey} currentSortDir={restSortDir} onSort={handleRestSort} />
                <ThSort label="Status / Date" sortKey="createdAt" currentSortKey={restSortKey} currentSortDir={restSortDir} onSort={handleRestSort} style={{ width: '80px' }} />
                <ThSort label="Staff" sortKey="createdByName" currentSortKey={restSortKey} currentSortDir={restSortDir} onSort={handleRestSort} style={{ width: '55px' }} />
                <th className="text-end pe-2" style={{ width: '82px' }}>Actions</th>
              </tr>
            </thead>
            <tbody>
              {loading && <tr><td colSpan={8} className="text-center text-muted py-4">Loading restrictions...</td></tr>}
              {!loading && sortedRestrictions.length === 0 && <tr><td colSpan={8} className="text-center text-muted py-4">No restrictions found matching criteria.</td></tr>}
              {!loading && sortedRestrictions.map((row) => (
                <tr key={row.key}>
                  <td>
                    <strong className="text-dark">{row.customerName}</strong>
                    <div className="text-muted" style={{ fontSize: '0.7rem' }}>
                      Blacklist #{row.blacklistEntry.blacklistId}
                    </div>
                  </td>
                  <td><RestrictionTypeBadge /></td>
                  <td>
                    {row.licensePlate ? (
                      <span className="badge bg-light text-dark border font-monospace px-1.5 py-0.5" style={{ fontSize: '0.72rem' }}>
                        {formatBlacklistLicensePlate(row.licensePlate)}
                      </span>
                    ) : (
                      <span className="text-muted small">-</span>
                    )}
                  </td>
                  <td>
                    {row.email ? (
                      <span className="text-muted small d-inline-block" style={{ fontSize: '0.73rem', wordBreak: 'break-word', lineHeight: 1.25 }} title={row.email}>
                        {row.email}
                      </span>
                    ) : (
                      <span className="text-muted small">-</span>
                    )}
                  </td>
                  <td>
                    <span className="text-secondary small">{row.reason || '-'}</span>
                  </td>
                  <td>
                    <RestrictionStatusBadge />
                    <div className="text-muted" style={{ fontSize: '0.7rem', marginTop: '2px' }}>
                      {formatDate(row.updatedAt)}
                    </div>
                  </td>
                  <td><span className="small text-secondary">{row.staffName || '-'}</span></td>
                  <td className="text-end text-nowrap" style={{ width: '82px' }}>
                    <div className={styles.rowActions}>
                      <button
                        type="button"
                        className={`${styles.rowActionButton} ${styles.rowActionView}`}
                        onClick={() => void openDetails(row)}
                      >
                        <i className="bi bi-eye-fill me-0.5" />Details
                      </button>
                      {canReview && (
                        <button
                          type="button"
                          className={`${styles.rowActionButton} ${styles.rowActionEdit}`}
                          onClick={() => setEditing(row.blacklistEntry)}
                          disabled={submitting}
                        >
                          <i className="bi bi-pencil-square me-0.5" />Edit
                        </button>
                      )}
                      {canReview && (
                        <button
                          type="button"
                          className={`${styles.rowActionButton} ${styles.rowActionDelete}`}
                          onClick={() => setDeleteTarget(row)}
                          disabled={submitting}
                        >
                          <i className="bi bi-trash3 me-0.5" />Delete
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
      {deleteTarget && (
        <DeleteRestrictionModal
          row={deleteTarget}
          busy={submitting}
          close={() => { if (!submitting) setDeleteTarget(null) }}
          confirm={() => void removeRestriction(deleteTarget)}
        />
      )}
      {detailsRow && <RestrictionDetailsModal row={detailsRow} evidence={faceEvidence} loading={faceLoading} error={faceError} close={closeDetails} />}

      {previewFile && (
        <AttachmentLightbox
          fileName={previewFile.fileName}
          filePath={previewFile.filePath}
          fileType={previewFile.fileType}
          onClose={() => setPreviewFile(null)}
        />
      )}
    </>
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

function RestrictionTypeBadge() {
  return <span className="badge text-bg-danger"><i className="bi bi-shield-fill-x me-1" />Violation</span>
}

function RestrictionStatusBadge() {
  return <span className="badge text-bg-danger">Blocked</span>
}

function DeleteRestrictionModal({
  row,
  busy,
  close,
  confirm,
}: {
  row: RestrictionRow
  busy: boolean
  close: () => void
  confirm: () => void
}) {
  return (
    <Modal onClose={close} className={styles.deleteModal}>
      <div className={styles.deleteModalBody}>
        <div className={styles.deleteModalIcon} aria-hidden="true">
          <i className="bi bi-person-x-fill" />
        </div>
        <div className={styles.deleteModalCopy}>
          <span className={styles.deleteModalEyebrow}>Blacklist restriction</span>
          <h2>Remove from blacklist?</h2>
          <p>
            <strong>{row.customerName}</strong> will no longer be blocked from using SmartParking services.
          </p>
          <div className={styles.deleteIdentity}>
            <i className="bi bi-person-badge" aria-hidden="true" />
            <span>{formatIdentifiers(row.licensePlate, row.email)}</span>
          </div>
          <small><i className="bi bi-exclamation-triangle-fill" aria-hidden="true" /> This action cannot be undone.</small>
        </div>
      </div>
      <div className={styles.deleteModalFooter}>
        <button type="button" className={styles.deleteCancelButton} onClick={close} disabled={busy}>
          Cancel
        </button>
        <button type="button" className={styles.deleteConfirmButton} onClick={confirm} disabled={busy}>
          {busy
            ? <><span className="spinner-border spinner-border-sm" aria-hidden="true" /> Removing...</>
            : <><i className="bi bi-trash3-fill" aria-hidden="true" /> Remove restriction</>}
        </button>
      </div>
    </Modal>
  )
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
  return <Modal onClose={close} size="lg" className={styles.detailsModal}>
    <ModalHeader close={close} title={`Blacklist details · ${row.customerName}`} />
    <div className="sp-modal-body">
      <div className="d-flex flex-wrap align-items-center gap-2 mb-3">
        <RestrictionTypeBadge />
        <RestrictionStatusBadge />
        <code className={styles.identifierValue}>{formatIdentifiers(row.licensePlate, row.email)}</code>
      </div>

      <section className={styles.detailSection} aria-label="Restriction information">
        <h3>Restriction information</h3>
        <div className={styles.detailGrid}>
          <DetailItem label="Customer" value={row.customerName} />
          <DetailItem label="Plate / Email" value={formatIdentifiers(row.licensePlate, row.email)} />
          <DetailItem label="Blacklist ID" value={entry?.blacklistId ? `#${entry.blacklistId}` : '-'} />
          <DetailItem label="Entry type" value={entry?.entryType || 'MANUAL'} />
          <DetailItem label="Reason" value={row.reason || 'No reason provided'} wide />
          <DetailItem label="Created by" value={entry?.createdByName || '-'} />
          <DetailItem label="Created at" value={formatDate(entry?.createdAt)} />
          <DetailItem label="Updated by" value={entry?.updatedByName || entry?.createdByName || '-'} />
          <DetailItem label="Last updated" value={formatDate(entry?.updatedAt || entry?.createdAt)} />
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
          <FacePhoto label="Check-out face" image={evidence?.checkOutFace} icon="bi-person-check" />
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
  const name = (values.customerName || '').trim()
  if (!name) {
    errors.customerName = 'Customer name is required.'
  } else if (name.length < 2) {
    errors.customerName = 'Customer name must be at least 2 characters.'
  } else if (!/^[A-Za-zÀ-ỹ\s]+$/.test(name)) {
    errors.customerName = 'Customer name may only contain letters and spaces.'
  }

  const email = (values.email || '').trim()
  if (email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
    errors.email = 'Please enter a valid email address.'
  }

  const plate = (values.licensePlate || '').trim().toUpperCase()
  if (!email && !plate) {
    errors.licensePlate = 'At least one identifier—email or license plate—is required.'
  } else if (plate) {
    const isMotorbike = /^[0-9]{2}[- ]?[A-Z][A-Z0-9][ -]?(?:[0-9]{4,5}|[0-9]{3}\.[0-9]{2})$/i.test(plate)
    const isCar = /^[0-9]{2}[- ]?[A-Z]{1,2}[ -]?(?:[0-9]{4,5}|[0-9]{3}\.[0-9]{2})$/i.test(plate)
    const isTemp = /^(?:T[0-9]{2}|TEMP|T)[- ]?(?:[A-Za-z0-9.-]{4,12})$/i.test(plate)
    if (!isMotorbike && !isCar && !isTemp) {
      errors.licensePlate = 'Invalid license plate format. Example: 29A-123.45, 59-C1 123.45, or TEMP-1234.'
    }
  }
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
          <div className="col-12"><label className="form-label fw-semibold" htmlFor="blacklist-reason">Reason</label><textarea id="blacklist-reason" name="reason" className="form-control" rows={4} maxLength={1000} defaultValue={entry?.reason || ''} placeholder="Repeated rule violation, misconduct, safety breach, ..." /></div>
        </div>
      </div>
      <ModalFooter busy={busy} close={handleClose} label={entry ? 'Save Changes' : 'Block Customer'} />
    </form>
  </Modal>
}
