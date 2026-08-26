import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react'
import QRCode from 'qrcode'
import { useAuth } from '../../hooks/useAuth'
import PageHeader from '../../components/PageHeader'
import { formatDate, requestJson } from '../admin/adminApi'
import { AdminLayout, Alert, Modal, ModalFooter, ModalHeader, AttachmentLightbox, ThSort, useTableSort } from '../admin/adminShared'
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

type DebtPaymentRequest = {
  bankName: string
  accountName: string
  accountNumber: string
  reference: string
  reason: string
  qrPayload: string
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
  paymentRequest?: DebtPaymentRequest | null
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
const MOCK_PAYMENT_BANK = 'NCB'
const MOCK_PAYMENT_ACCOUNT_NAME = 'SMARTPARKING'
const MOCK_PAYMENT_ACCOUNT_NUMBER = '0123456789'

function resolveDebtPaymentRequest(debt: OutstandingDebt): DebtPaymentRequest | null {
  if (debt.paymentRequest) return debt.paymentRequest
  if (!debt.email?.trim() || !['PENDING', 'BLACKLISTED'].includes(debt.status)) return null
  const reference = `SP-DEBT-${debt.debtId}`
  const reason = `Unpaid parking overstay charge for Booking #${debt.bookingId}`
    + (debt.ticketId ? ` and Ticket #${debt.ticketId}` : '') + '.'
  return {
    bankName: MOCK_PAYMENT_BANK,
    accountName: MOCK_PAYMENT_ACCOUNT_NAME,
    accountNumber: MOCK_PAYMENT_ACCOUNT_NUMBER,
    reference,
    reason,
    qrPayload: `BANK=${MOCK_PAYMENT_BANK}|ACC=${MOCK_PAYMENT_ACCOUNT_NUMBER}`
      + `|NAME=${MOCK_PAYMENT_ACCOUNT_NAME}|AMT=${debt.amount}|REF=${reference}`,
  }
}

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
  const [debts, setDebts] = useState<OutstandingDebt[]>([])
  const [reports, setReports] = useState<BlacklistReport[]>([])
  const [previewFile, setPreviewFile] = useState<{ fileName: string, filePath: string, fileType: string } | null>(null)

  // Violation reports filters
  const [reportCustomerSearch, setReportCustomerSearch] = useState('')
  const [reportReporterSearch, setReportReporterSearch] = useState('')
  const [reportPlateSearch, setReportPlateSearch] = useState('')
  const [reportEmailSearch, setReportEmailSearch] = useState('')
  const [reportReasonSearch, setReportReasonSearch] = useState('')
  const [reportStatusFilter, setReportStatusFilter] = useState<'all' | ReportStatus>('all')
  const [reportStartDate, setReportStartDate] = useState('')
  const [reportEndDate, setReportEndDate] = useState('')

  // Customer restrictions filters
  const [resCustomerSearch, setResCustomerSearch] = useState('')
  const [resPlateSearch, setResPlateSearch] = useState('')
  const [resEmailSearch, setResEmailSearch] = useState('')
  const [resReasonSearch, setResReasonSearch] = useState('')
  const [restrictionTypeFilter, setRestrictionTypeFilter] = useState<RestrictionTypeFilter>('all')
  const [resStatusFilter, setResStatusFilter] = useState<string>('all')
  const [resStartDate, setResStartDate] = useState('')
  const [resEndDate, setResEndDate] = useState('')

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
  const [paymentRequestRow, setPaymentRequestRow] = useState<RestrictionRow | null>(null)
  const [paymentQrDataUrl, setPaymentQrDataUrl] = useState('')
  const [sendingPaymentRequest, setSendingPaymentRequest] = useState(false)
  const [paymentRequestNotice, setPaymentRequestNotice] = useState<AlertState | null>(null)
  const [alert, setAlert] = useState<AlertState>({ message: '', type: 'success' })

  const showAlert = useCallback((message: string, type: AlertState['type']) => setAlert({ message, type }), [])

  const loadData = useCallback(async (silent = false) => {
    if (!silent) setLoading(true)
    try {
      const blacklistRequest = requestJson<BlacklistResponse>(BLACKLIST_API)
      const reportsRequest = requestJson<ReportsResponse>(`${BLACKLIST_API}/reports`).catch(() => ({ success: true, reports: [] }))
      const [blacklistResponse, reportsResponse] = await Promise.all([blacklistRequest, reportsRequest])
      setEntries(Array.isArray(blacklistResponse.entries) ? blacklistResponse.entries : [])
      setDebts(Array.isArray(blacklistResponse.debts) ? blacklistResponse.debts : [])
      setReports(Array.isArray(reportsResponse.reports) ? reportsResponse.reports : [])
    } catch (error) {
      showAlert(error instanceof Error ? error.message : 'Unable to load blacklist data.', 'danger')
    } finally {
      setLoading(false)
    }
  }, [showAlert])

  useEffect(() => { void loadData() }, [loadData])

  useEffect(() => {
    if (!alert.message) return
    const timer = window.setTimeout(() => setAlert((value) => ({ ...value, message: '' })), 4000)
    return () => window.clearTimeout(timer)
  }, [alert.message])

  useEffect(() => {
    const payload = paymentRequestRow?.debt?.paymentRequest?.qrPayload
    if (!payload) {
      setPaymentQrDataUrl('')
      return
    }
    let active = true
    QRCode.toDataURL(payload, { width: 220, margin: 1, errorCorrectionLevel: 'M' })
      .then((value) => { if (active) setPaymentQrDataUrl(value) })
      .catch(() => { if (active) setPaymentQrDataUrl('') })
    return () => { active = false }
  }, [paymentRequestRow])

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
    const debtRows: RestrictionRow[] = debts.map((debt) => {
      const paymentRequest = resolveDebtPaymentRequest(debt)
      const displayDebt = debt.paymentRequest === paymentRequest
        ? debt : { ...debt, paymentRequest }
      return {
        key: `debt-${debt.debtId}`,
        kind: 'DEBT',
        customerName: debt.customerName,
        email: debt.email,
        licensePlate: debt.licensePlate,
        status: debt.status,
        reason: paymentRequest?.reason,
        amount: debt.amount,
        dueAt: debt.dueAt,
        updatedAt: debt.createdAt,
        debt: displayDebt,
      }
    })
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
    const custQ = resCustomerSearch.trim().toLowerCase()
    const plateQ = resPlateSearch.trim().toLowerCase().replace(/[^a-z0-9]/g, '')
    const emailQ = resEmailSearch.trim().toLowerCase()
    const reasonQ = resReasonSearch.trim().toLowerCase()

    return restrictionRows.filter((row) => {
      if (restrictionTypeFilter === 'violation' && row.kind !== 'VIOLATION') return false
      if (restrictionTypeFilter === 'debt' && row.kind !== 'DEBT') return false
      if (resStatusFilter !== 'all' && row.status !== resStatusFilter) return false

      if (custQ && !String(row.customerName || '').toLowerCase().includes(custQ)) return false
      if (emailQ && !String(row.email || '').toLowerCase().includes(emailQ)) return false
      if (reasonQ && !String(row.reason || '').toLowerCase().includes(reasonQ)) return false

      if (plateQ) {
        const rawPlate = String(row.licensePlate || '').toLowerCase().replace(/[^a-z0-9]/g, '')
        if (!rawPlate.includes(plateQ)) return false
      }

      if (resStartDate || resEndDate) {
        const rawDate = row.updatedAt || row.dueAt || row.debt?.createdAt || row.blacklistEntry?.createdAt || ''
        const rDate = rawDate ? String(rawDate).substring(0, 10) : ''
        if (!rDate) return false
        if (resStartDate && rDate < resStartDate) return false
        if (resEndDate && rDate > resEndDate) return false
      }

      return true
    })
  }, [resCustomerSearch, resPlateSearch, resEmailSearch, resReasonSearch, restrictionRows, restrictionTypeFilter, resStatusFilter, resStartDate, resEndDate])

  const { sortedItems: sortedRestrictions, sortKey: restSortKey, sortDir: restSortDir, handleSort: handleRestSort, resetSort: resetRestSort } = useTableSort(
    filteredRows,
    'createdAt',
    'desc',
    {
      createdAt: (r) => r.blacklistEntry?.createdAt || r.debt?.createdAt || r.dueAt || '',
      status: (r) => r.debt?.status || 'ACTIVE',
      kind: (r) => r.kind,
      reason: (r) => r.reason || '',
      createdByName: (r) => r.staffName || '',
    }
  )

  const hasActiveResFilters = Boolean(
    resCustomerSearch ||
    resPlateSearch ||
    resEmailSearch ||
    resReasonSearch ||
    restrictionTypeFilter !== 'all' ||
    resStatusFilter !== 'all' ||
    resStartDate ||
    resEndDate ||
    restSortKey !== 'createdAt' ||
    restSortDir !== 'desc'
  )

  const clearResFilters = () => {
    setResCustomerSearch('')
    setResPlateSearch('')
    setResEmailSearch('')
    setResReasonSearch('')
    setRestrictionTypeFilter('all')
    setResStatusFilter('all')
    setResStartDate('')
    setResEndDate('')
    resetRestSort('createdAt', 'desc')
  }

  const filteredReports = useMemo(() => {
    const custQ = reportCustomerSearch.trim().toLowerCase()
    const reporterQ = reportReporterSearch.trim().toLowerCase()
    const plateQ = reportPlateSearch.trim().toLowerCase().replace(/[^a-z0-9]/g, '')
    const emailQ = reportEmailSearch.trim().toLowerCase()
    const reasonQ = reportReasonSearch.trim().toLowerCase()

    return reports.filter((report) => {
      if (reportStatusFilter !== 'all' && report.status !== reportStatusFilter) return false

      if (custQ && !String(report.customerName || '').toLowerCase().includes(custQ)) return false
      if (reporterQ && !String(report.reportedByName || '').toLowerCase().includes(reporterQ)) return false
      if (emailQ && !String(report.email || '').toLowerCase().includes(emailQ)) return false
      if (reasonQ && !String(report.reason || '').toLowerCase().includes(reasonQ)) return false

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
  }, [reportCustomerSearch, reportReporterSearch, reportPlateSearch, reportEmailSearch, reportReasonSearch, reportStatusFilter, reportStartDate, reportEndDate, reports])

  const { sortedItems: sortedReports, sortKey: repSortKey, sortDir: repSortDir, handleSort: handleRepSort, resetSort: resetRepSort } = useTableSort(
    filteredReports,
    'createdAt',
    'desc'
  )

  const hasActiveReportFilters = Boolean(
    reportCustomerSearch ||
    reportReporterSearch ||
    reportPlateSearch ||
    reportEmailSearch ||
    reportReasonSearch ||
    reportStatusFilter !== 'all' ||
    reportStartDate ||
    reportEndDate ||
    repSortKey !== 'createdAt' ||
    repSortDir !== 'desc'
  )

  const clearReportFilters = () => {
    setReportCustomerSearch('')
    setReportReporterSearch('')
    setReportPlateSearch('')
    setReportEmailSearch('')
    setReportReasonSearch('')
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
      const response = await requestJson<{ success: boolean; message?: string }>(`${BLACKLIST_API}/reports`, {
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
      const response = await requestJson<{ success: boolean; message?: string }>(
        `${BLACKLIST_API}/reports/review`,
        {
          method: 'POST',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: new URLSearchParams({
            reportId: String(reviewTarget.report.reportId),
            decision: reviewTarget.decision,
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
      const url = existing ? `${BLACKLIST_API}/update` : BLACKLIST_API
      const response = await requestJson<{ success: boolean; message?: string }>(url, {
        method: 'POST',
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
    const isDebt = row.kind === 'DEBT'
    const promptMessage = isDebt
      ? `Clear debt record #${row.debt?.debtId || row.blacklistEntry?.sourceDebtId} for ${row.customerName}?`
      : `Remove customer ${row.customerName} from blacklist?`
    if (!window.confirm(promptMessage)) return

    setSubmitting(true)
    try {
      const url = isDebt ? `${BLACKLIST_API}/debt/delete` : `${BLACKLIST_API}/delete`
      const body = new URLSearchParams(
        isDebt
          ? { debtId: String(row.debt?.debtId || row.blacklistEntry?.sourceDebtId) }
          : { blacklistId: String(row.blacklistEntry?.blacklistId) }
      )
      const response = await requestJson<{ success: boolean; message?: string }>(url, {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: body.toString(),
      })
      if (!response.success) throw new Error(response.message || 'Unable to delete restriction.')
      showAlert(response.message || 'Restriction removed successfully.', 'success')
      if (detailsRow?.key === row.key) closeDetails()
      await loadData(true)
    } catch (error) {
      showAlert(error instanceof Error ? error.message : 'Unable to delete restriction.', 'danger')
    } finally {
      setSubmitting(false)
    }
  }

  async function sendGuestDebtPaymentRequest() {
    const debt = paymentRequestRow?.debt
    if (!debt?.paymentRequest) return
    setPaymentRequestNotice(null)
    setSendingPaymentRequest(true)
    try {
      const response = await requestJson<{ success: boolean; message?: string }>(
        `${BLACKLIST_API}/debt/payment-request`,
        {
          method: 'POST',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: new URLSearchParams({ debtId: String(debt.debtId) }).toString(),
        },
      )
      setPaymentRequestNotice({
        message: response.message || `Payment request sent to ${debt.email}.`,
        type: 'success',
      })
    } catch (error) {
      setPaymentRequestNotice({
        message: error instanceof Error ? error.message : 'Unable to send the payment request.',
        type: 'danger',
      })
    } finally {
      setSendingPaymentRequest(false)
    }
  }

  function openPaymentRequest(row: RestrictionRow) {
    setPaymentRequestNotice(null)
    setPaymentRequestRow(row)
  }

  function closePaymentRequest() {
    if (sendingPaymentRequest) return
    setPaymentRequestRow(null)
    setPaymentRequestNotice(null)
  }

  async function openDetails(row: RestrictionRow) {
    setDetailsRow(row)
    setFaceEvidence(null)
    setFaceError('')

    const bookingId = row.debt?.bookingId || row.blacklistEntry?.sourceDebtId
    const ticketId = row.debt?.ticketId
    const email = row.email
    const licensePlate = row.licensePlate

    setFaceLoading(true)
    const parameters = new URLSearchParams()
    if (ticketId) {
      parameters.set('ticketId', String(ticketId))
    } else if (bookingId) {
      parameters.set('bookingId', String(bookingId))
    }
    if (email) parameters.set('email', email)
    if (licensePlate) parameters.set('licensePlate', licensePlate)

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

        <div className="p-3 bg-light rounded-3 mb-3 border">
          {/* Row 1: Enlarged Text Searches */}
          <div
            style={{
              display: 'grid',
              gridTemplateColumns: '1.15fr 1.05fr 1fr 1.15fr 1.45fr',
              gap: '0.6rem',
              marginBottom: '0.6rem',
            }}
          >
            <div>
              <label className="form-label text-muted fw-bold small mb-1" style={{ fontSize: '0.7rem' }}>CUSTOMER</label>
              <input
                className="form-control form-control-sm"
                type="text"
                value={reportCustomerSearch}
                onChange={(e) => setReportCustomerSearch(e.target.value)}
                placeholder="Search customer..."
              />
            </div>
            <div>
              <label className="form-label text-muted fw-bold small mb-1" style={{ fontSize: '0.7rem' }}>REPORTER</label>
              <input
                className="form-control form-control-sm"
                type="text"
                value={reportReporterSearch}
                onChange={(e) => setReportReporterSearch(e.target.value)}
                placeholder="Search reporter..."
              />
            </div>
            <div>
              <label className="form-label text-muted fw-bold small mb-1" style={{ fontSize: '0.7rem' }}>LICENSE PLATE</label>
              <input
                className="form-control form-control-sm text-uppercase font-monospace"
                type="text"
                value={reportPlateSearch}
                onChange={(e) => setReportPlateSearch(e.target.value)}
                placeholder="e.g. 29A-123.45"
              />
            </div>
            <div>
              <label className="form-label text-muted fw-bold small mb-1" style={{ fontSize: '0.7rem' }}>EMAIL</label>
              <input
                className="form-control form-control-sm"
                type="text"
                value={reportEmailSearch}
                onChange={(e) => setReportEmailSearch(e.target.value)}
                placeholder="Search email..."
              />
            </div>
            <div>
              <label className="form-label text-muted fw-bold small mb-1" style={{ fontSize: '0.7rem' }}>VIOLATION REASON</label>
              <input
                className="form-control form-control-sm"
                type="text"
                value={reportReasonSearch}
                onChange={(e) => setReportReasonSearch(e.target.value)}
                placeholder="Search reason..."
              />
            </div>
          </div>

          {/* Row 2: Status, Date Filters, and Buttons */}
          <div
            style={{
              display: 'grid',
              gridTemplateColumns: 'minmax(140px, 1.2fr) minmax(280px, 2fr) 1fr 95px',
              gap: '0.6rem',
              alignItems: 'end',
            }}
          >
            <div>
              <label className="form-label text-muted fw-bold small mb-1" style={{ fontSize: '0.7rem' }}>STATUS</label>
              <select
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
            <div>
              <label className="form-label text-muted fw-bold small mb-1" style={{ fontSize: '0.7rem' }}>REPORTED AT</label>
              <div className="d-flex align-items-center gap-1">
                <input
                  type="date"
                  className="form-control form-control-sm"
                  value={reportStartDate}
                  onChange={(e) => setReportStartDate(e.target.value)}
                  title="Report submission start date"
                />
                <span className="text-muted small fw-bold px-1" style={{ fontSize: '0.75rem' }}>→</span>
                <input
                  type="date"
                  className="form-control form-control-sm"
                  value={reportEndDate}
                  onChange={(e) => setReportEndDate(e.target.value)}
                  title="Report submission end date"
                />
              </div>
            </div>
            <div />
            <div className="d-flex flex-column justify-content-end align-items-end" style={{ minHeight: '48px' }}>
              <div style={{ height: '16px', marginBottom: '2px' }}>
                {hasActiveReportFilters && (
                  <button
                    type="button"
                    className="btn btn-link p-0 text-muted text-decoration-none d-inline-flex align-items-center gap-1"
                    style={{ fontSize: '0.68rem', fontWeight: 700 }}
                    onClick={clearReportFilters}
                  >
                    <i className="bi bi-x-circle" /> Reset
                  </button>
                )}
              </div>
              <button
                type="button"
                className="btn btn-sm btn-outline-primary w-100 d-flex align-items-center justify-content-center gap-1"
                style={{ height: '32px', fontSize: '0.75rem', fontWeight: 600, borderRadius: '7px' }}
                onClick={() => void loadData()}
              >
                <i className="bi bi-arrow-clockwise" /> Refresh
              </button>
            </div>
          </div>
        </div>

        <div className="sp-table-wrap">
          <table className="table table-hover align-middle mb-0" style={{ fontSize: '0.78rem' }}>
            <thead className="table-light text-secondary text-uppercase" style={{ fontSize: '0.68rem', letterSpacing: '0.04em' }}>
              <tr>
                <ThSort label="Customer" sortKey="customerName" currentSortKey={repSortKey} currentSortDir={repSortDir} onSort={handleRepSort} style={{ width: '135px' }} />
                <ThSort label="License Plate" sortKey="licensePlate" currentSortKey={repSortKey} currentSortDir={repSortDir} onSort={handleRepSort} style={{ width: '95px' }} />
                <ThSort label="Email" sortKey="email" currentSortKey={repSortKey} currentSortDir={repSortDir} onSort={handleRepSort} style={{ width: '135px' }} />
                <ThSort label="Violation / Evidence" sortKey="reason" currentSortKey={repSortKey} currentSortDir={repSortDir} onSort={handleRepSort} />
                <ThSort label="Reporter" sortKey="reportedByName" currentSortKey={repSortKey} currentSortDir={repSortDir} onSort={handleRepSort} style={{ width: '115px' }} />
                <ThSort label="Status" sortKey="status" currentSortKey={repSortKey} currentSortDir={repSortDir} onSort={handleRepSort} style={{ width: '80px' }} />
                <th className="text-end pe-2" style={{ width: '80px' }}>Review</th>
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
                      <span className="text-muted small text-truncate d-inline-block" style={{ maxWidth: '160px', fontSize: '0.75rem' }} title={report.email}>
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
            <h2 className="h5 m-0 fw-bold text-dark">Customer restrictions &amp; debts</h2>
            <small className="text-muted">Violation blocks and outstanding debts are combined without duplicating financial blacklist rows.</small>
          </div>
          <span className="badge bg-light text-secondary border">
            {filteredRows.length} / {restrictionRows.length} restrictions
          </span>
        </div>

        <div className="p-3 bg-light rounded-3 mb-3 border">
          {/* Row 1: Enlarged Text Searches */}
          <div
            style={{
              display: 'grid',
              gridTemplateColumns: '1.2fr 1fr 1.2fr 1.5fr',
              gap: '0.6rem',
              marginBottom: '0.6rem',
            }}
          >
            <div>
              <label className="form-label text-muted fw-bold small mb-1" style={{ fontSize: '0.7rem' }}>CUSTOMER</label>
              <input
                className="form-control form-control-sm"
                type="text"
                value={resCustomerSearch}
                onChange={(e) => setResCustomerSearch(e.target.value)}
                placeholder="Search name..."
              />
            </div>
            <div>
              <label className="form-label text-muted fw-bold small mb-1" style={{ fontSize: '0.7rem' }}>LICENSE PLATE</label>
              <input
                className="form-control form-control-sm text-uppercase font-monospace"
                type="text"
                value={resPlateSearch}
                onChange={(e) => setResPlateSearch(e.target.value)}
                placeholder="e.g. 60-AA 12345"
              />
            </div>
            <div>
              <label className="form-label text-muted fw-bold small mb-1" style={{ fontSize: '0.7rem' }}>EMAIL</label>
              <input
                className="form-control form-control-sm"
                type="text"
                value={resEmailSearch}
                onChange={(e) => setResEmailSearch(e.target.value)}
                placeholder="Search email..."
              />
            </div>
            <div>
              <label className="form-label text-muted fw-bold small mb-1" style={{ fontSize: '0.7rem' }}>DETAILS / REASON</label>
              <input
                className="form-control form-control-sm"
                type="text"
                value={resReasonSearch}
                onChange={(e) => setResReasonSearch(e.target.value)}
                placeholder="Search details or reason..."
              />
            </div>
          </div>

          {/* Row 2: Status, Date Filters, and Buttons */}
          <div
            style={{
              display: 'grid',
              gridTemplateColumns: 'minmax(130px, 1fr) minmax(130px, 1fr) minmax(280px, 2fr) 1fr 95px',
              gap: '0.6rem',
              alignItems: 'end',
            }}
          >
            <div>
              <label className="form-label text-muted fw-bold small mb-1" style={{ fontSize: '0.7rem' }}>TYPE</label>
              <select
                className="form-select form-select-sm"
                value={restrictionTypeFilter}
                onChange={(e) => setRestrictionTypeFilter(e.target.value as RestrictionTypeFilter)}
              >
                <option value="all">All types</option>
                <option value="violation">Violations</option>
                <option value="debt">Customer debts</option>
              </select>
            </div>
            <div>
              <label className="form-label text-muted fw-bold small mb-1" style={{ fontSize: '0.7rem' }}>STATUS</label>
              <select
                className="form-select form-select-sm"
                value={resStatusFilter}
                onChange={(e) => setResStatusFilter(e.target.value)}
              >
                <option value="all">All statuses</option>
                <option value="BLOCKED">Blocked</option>
                <option value="PENDING">Pending</option>
                <option value="BLACKLISTED">Overdue · Blocked</option>
              </select>
            </div>
            <div>
              <label className="form-label text-muted fw-bold small mb-1" style={{ fontSize: '0.7rem' }}>RESTRICTION DATE</label>
              <div className="d-flex align-items-center gap-1">
                <input
                  type="date"
                  className="form-control form-control-sm"
                  value={resStartDate}
                  onChange={(e) => setResStartDate(e.target.value)}
                  title="Restriction record start date"
                />
                <span className="text-muted small fw-bold px-1" style={{ fontSize: '0.75rem' }}>→</span>
                <input
                  type="date"
                  className="form-control form-control-sm"
                  value={resEndDate}
                  onChange={(e) => setResEndDate(e.target.value)}
                  title="Restriction record end date"
                />
              </div>
            </div>
            <div />
            <div className="d-flex flex-column justify-content-end align-items-end" style={{ minHeight: '48px' }}>
              <div style={{ height: '16px', marginBottom: '2px' }}>
                {hasActiveResFilters && (
                  <button
                    type="button"
                    className="btn btn-link p-0 text-muted text-decoration-none d-inline-flex align-items-center gap-1"
                    style={{ fontSize: '0.68rem', fontWeight: 700 }}
                    onClick={clearResFilters}
                  >
                    <i className="bi bi-x-circle" /> Reset
                  </button>
                )}
              </div>
              <button
                type="button"
                className="btn btn-sm btn-outline-primary w-100 d-flex align-items-center justify-content-center gap-1"
                style={{ height: '32px', fontSize: '0.75rem', fontWeight: 600, borderRadius: '7px' }}
                onClick={() => void loadData()}
              >
                <i className="bi bi-arrow-clockwise" /> Refresh
              </button>
            </div>
          </div>
        </div>
        <div className="sp-table-wrap">
          <table className="table table-hover align-middle mb-0" style={{ fontSize: '0.78rem' }}>
            <thead className="table-light text-secondary text-uppercase" style={{ fontSize: '0.68rem', letterSpacing: '0.04em' }}>
              <tr>
                <ThSort label="Customer" sortKey="customerName" currentSortKey={restSortKey} currentSortDir={restSortDir} onSort={handleRestSort} style={{ width: '125px' }} />
                <ThSort label="Type" sortKey="kind" currentSortKey={restSortKey} currentSortDir={restSortDir} onSort={handleRestSort} style={{ width: '70px' }} />
                <ThSort label="License Plate" sortKey="licensePlate" currentSortKey={restSortKey} currentSortDir={restSortDir} onSort={handleRestSort} style={{ width: '95px' }} />
                <ThSort label="Email" sortKey="email" currentSortKey={restSortKey} currentSortDir={restSortDir} onSort={handleRestSort} style={{ width: '130px' }} />
                <ThSort label="Details / Reason" sortKey="reason" currentSortKey={restSortKey} currentSortDir={restSortDir} onSort={handleRestSort} />
                <ThSort label="Status / Date" sortKey="createdAt" currentSortKey={restSortKey} currentSortDir={restSortDir} onSort={handleRestSort} style={{ width: '100px' }} />
                <ThSort label="Staff" sortKey="createdByName" currentSortKey={restSortKey} currentSortDir={restSortDir} onSort={handleRestSort} style={{ width: '70px' }} />
                <th className="text-end pe-2" style={{ width: '110px' }}>Actions</th>
              </tr>
            </thead>
            <tbody>
              {loading && <tr><td colSpan={8} className="text-center text-muted py-4">Loading restrictions and debts...</td></tr>}
              {!loading && sortedRestrictions.length === 0 && <tr><td colSpan={8} className="text-center text-muted py-4">No restrictions or outstanding debts found matching criteria.</td></tr>}
              {!loading && sortedRestrictions.map((row) => (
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
                      <span className="text-muted small text-truncate d-inline-block" style={{ maxWidth: '155px', fontSize: '0.75rem' }} title={row.email}>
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
                  <td className="text-end text-nowrap" style={{ width: '110px' }}>
                    <div className="d-flex flex-column gap-1 align-items-end">
                      <button
                        type="button"
                        className="btn btn-sm btn-outline-primary w-100 py-0 px-1"
                        style={{ fontSize: '0.7rem', height: '22px', lineHeight: '20px' }}
                        onClick={() => void openDetails(row)}
                      >
                        <i className="bi bi-eye-fill me-1" />Details
                      </button>
                      {row.kind === 'DEBT' && row.debt?.paymentRequest && (
                        <button
                          type="button"
                          className="btn btn-sm btn-outline-success w-100 py-0 px-1"
                          style={{ fontSize: '0.7rem', height: '22px', lineHeight: '20px' }}
                          onClick={() => openPaymentRequest(row)}
                          disabled={sendingPaymentRequest}
                          title={`Send payment instructions to ${row.email}`}
                        >
                          <i className="bi bi-send-fill me-1" />Send payment
                        </button>
                      )}
                      {canReview && row.kind === 'VIOLATION' && row.blacklistEntry && (
                        <button
                          type="button"
                          className="btn btn-sm btn-light border w-100 py-0 px-1"
                          style={{ fontSize: '0.7rem', height: '22px', lineHeight: '20px' }}
                          onClick={() => setEditing(row.blacklistEntry!)}
                          disabled={submitting}
                        >
                          <i className="bi bi-pencil-square me-1" />Edit
                        </button>
                      )}
                      {canReview && (
                        <button
                          type="button"
                          className="btn btn-sm btn-outline-danger w-100 py-0 px-1"
                          style={{ fontSize: '0.7rem', height: '22px', lineHeight: '20px' }}
                          onClick={() => void removeRestriction(row)}
                          disabled={submitting}
                        >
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
      {paymentRequestRow?.debt?.paymentRequest && (
        <GuestDebtPaymentModal
          row={paymentRequestRow}
          qrDataUrl={paymentQrDataUrl}
          busy={sendingPaymentRequest}
          notice={paymentRequestNotice}
          close={closePaymentRequest}
          send={() => void sendGuestDebtPaymentRequest()}
        />
      )}

      {previewFile && (
        <AttachmentLightbox
          fileName={previewFile.fileName}
          filePath={previewFile.filePath}
          fileType={previewFile.fileType}
          onClose={() => setPreviewFile(null)}
        />
      )}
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

function GuestDebtPaymentModal({
  row,
  qrDataUrl,
  busy,
  notice,
  close,
  send,
}: {
  row: RestrictionRow
  qrDataUrl: string
  busy: boolean
  notice: AlertState | null
  close: () => void
  send: () => void
}) {
  const debt = row.debt!
  const instructions = debt.paymentRequest!
  return <Modal onClose={close} size="lg" className={styles.paymentRequestModal}>
    <ModalHeader close={close} title={`Send payment request · Debt #${debt.debtId}`} />
    <div className="sp-modal-body">
      <div className="alert alert-warning small">
        Preview the payment request before sending it to <strong>{debt.email}</strong>.
      </div>
      {notice && (
        <div className={`alert alert-${notice.type} small d-flex align-items-start gap-2`} role="alert">
          <i className={`bi ${notice.type === 'success' ? 'bi-check-circle-fill' : 'bi-exclamation-triangle-fill'} mt-1`} />
          <span>{notice.message}</span>
        </div>
      )}
      <div className={styles.paymentRequestLayout}>
        <section className={styles.detailSection} aria-label="Payment request details">
          <h3>Debt and recipient</h3>
          <div className={styles.detailGrid}>
            <DetailItem label="Customer" value={debt.customerName} />
            <DetailItem label="Email" value={debt.email || '-'} />
            <DetailItem label="Amount" value={`${Number(debt.amount).toLocaleString('vi-VN')} VND`} />
            <DetailItem label="Payment deadline" value={formatDate(debt.dueAt)} />
            <DetailItem label="Reason" value={instructions.reason} wide />
          </div>
        </section>
        <section className={styles.detailSection} aria-label="Bank transfer instructions">
          <h3>Bank transfer details</h3>
          <div className={styles.bankInstructionGrid}>
            <div className={styles.detailGrid}>
              <DetailItem label="Bank" value={instructions.bankName} />
              <DetailItem label="Account name" value={instructions.accountName} />
              <DetailItem label="Account number" value={instructions.accountNumber} />
              <DetailItem label="Transfer reference" value={instructions.reference} />
            </div>
            <div className={styles.paymentQr}>
              {qrDataUrl
                ? <img src={qrDataUrl} alt={`Payment QR for debt ${debt.debtId}`} />
                : <span className="spinner-border spinner-border-sm" aria-label="Generating payment QR" />}
              <small>Payment QR</small>
            </div>
          </div>
        </section>
      </div>
    </div>
    <div className="sp-modal-footer">
      <button type="button" className="btn btn-light border" onClick={close} disabled={busy}>Cancel</button>
      <button type="button" className="btn sp-btn-teal" onClick={send} disabled={busy || notice?.type === 'success'}>
        {notice?.type === 'success'
          ? <><i className="bi bi-check-circle-fill me-2" />Sent</>
          : busy
          ? <><span className="spinner-border spinner-border-sm me-2" />Sending...</>
          : <><i className="bi bi-send-fill me-2" />Send to customer</>}
      </button>
    </div>
  </Modal>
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
          <div className="col-12"><label className="form-label fw-semibold" htmlFor="blacklist-reason">Reason</label><textarea id="blacklist-reason" name="reason" className="form-control" rows={4} maxLength={1000} defaultValue={entry?.reason || ''} placeholder="Unpaid parking fee, repeated rule violation, fraud, ..." /></div>
        </div>
      </div>
      <ModalFooter busy={busy} close={handleClose} label={entry ? 'Save Changes' : 'Block Customer'} />
    </form>
  </Modal>
}
