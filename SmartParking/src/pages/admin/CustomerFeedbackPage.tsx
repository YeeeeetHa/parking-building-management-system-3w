import { useCallback, useEffect, useState } from 'react'
import { requestJson } from './adminApi'
import { AdminLayout, AdminPagination, Alert, AttachmentLightbox, MessageModal, Modal, ModalHeader } from './adminShared'

/* ── Types & Constants ──────────────────────────────────────────────────── */

type FeedbackAttachment = {
  attachmentId: number
  fileName: string
  filePath: string
  fileType: string
  fileSize: number
}

// Data model representing a customer feedback record from the backend API
type FeedbackRecord = {
  content: string
  createdAt: string
  submittedAt?: string
  customerName: string
  email: string
  feedbackId: number
  feedbackType: string
  licensePlate: string
  status: string
  severity: string
  staffNote: string
  handledBy: string
  resolvedAt: string
  attachments?: FeedbackAttachment[]
}

const STATUS_TABS = [
  { value: '', label: 'All' },
  { value: 'open', label: 'Open' },
  { value: 'processing', label: 'Processing' },
  { value: 'confirmed', label: 'Confirmed' },
  { value: 'rejected', label: 'Rejected' },
]
const FEEDBACK_PAGE_SIZE_OPTIONS = [10, 25, 50]

type FeedbackListResponse = {
  success: boolean
  feedbacks: FeedbackRecord[]
  page?: number
  pageSize?: number
  total?: number
  totalPages?: number
  message?: string
}

function isAbortError(error: unknown) {
  return (
    (error instanceof DOMException && error.name === 'AbortError')
    || (error instanceof Error && error.name === 'AbortError')
  )
}

/* ── Component Definition ───────────────────────────────────────────────── */

/* ── Component Definition ───────────────────────── */
// Defines the CustomerFeedbackPage component, managing its local state and rendering
export default function CustomerFeedbackPage() {
  /* ── State Initialization ───────────────────────────────────────────────── */

  // Stores the list of customer feedback records retrieved from the backend
  // Holds the state for feedbacks and tracks its changes
  const [feedbacks, setFeedbacks] = useState<FeedbackRecord[]>([])
  // Loading status indicator for data requests
  // Holds the state for loading and tracks its changes
  const [loading, setLoading] = useState(true)

  // Search and filter options state
  // Holds the state for filterType and tracks its changes
  const [filterType, setFilterType] = useState('')
  // Holds the state for filterDateFrom and tracks its changes
  const [filterDateFrom, setFilterDateFrom] = useState('')
  // Holds the state for filterDateTo and tracks its changes
  const [filterDateTo, setFilterDateTo] = useState('')
  const [appliedType, setAppliedType] = useState('')
  const [appliedDateFrom, setAppliedDateFrom] = useState('')
  const [appliedDateTo, setAppliedDateTo] = useState('')
  // Holds the state for sortOrder and tracks its changes
  const [sortOrder, setSortOrder] = useState<'id' | 'newest' | 'oldest'>('id')
  // Holds the active status tab filter
  const [filterStatus, setFilterStatus] = useState('')
  const [page, setPage] = useState(1)
  const [pageSize, setPageSize] = useState(10)
  const [total, setTotal] = useState(0)
  const [totalPages, setTotalPages] = useState(0)

  // Global notification banner state displayed above the page filters
  // Holds the state for globalAlert and tracks its changes
  const [globalAlert, setGlobalAlert] = useState<{
    message: string
    type: 'danger' | 'success' | 'warning'
  } | null>(null)

  // Selected feedback modal state
  // Holds the state for selectedFeedback and tracks its changes
  const [selectedFeedback, setSelectedFeedback] = useState<FeedbackRecord | null>(null)

  // Attachment preview (lightbox) state
  const [previewAttachment, setPreviewAttachment] = useState<FeedbackAttachment | null>(null)

  // Workflow form state (decision + reply + save in-flight)
  const [decision, setDecision] = useState<'Confirmed' | 'Rejected' | ''>('')
  const [reply, setReply] = useState('')
  const [saving, setSaving] = useState(false)
  const [dialog, setDialog] = useState<{ message: string; type: 'success' | 'danger' } | null>(null)

  /* ── Data Fetching Hooks & Side Effects ─────────────────────────────────── */

  // Fetches customer feedback items matching active filter criteria
  /* ── Event Handler ───────────────────────── */
  // Manages the loadFeedbacks execution logic
  const loadFeedbacks = useCallback(async (silent = false, signal?: AbortSignal) => {
    if (!silent) setLoading(true)
    try {
      const params = new URLSearchParams()
      params.set('page', String(page))
      params.set('pageSize', String(pageSize))
      params.set('sort', sortOrder)
      if (filterStatus) params.set('status', filterStatus)
      if (appliedType) params.set('type', appliedType)
      if (appliedDateFrom) params.set('dateFrom', appliedDateFrom)
      if (appliedDateTo) params.set('dateTo', appliedDateTo)

      const res = await requestJson<FeedbackListResponse>(`/api/feedback?${params.toString()}`, { signal })
      if (signal?.aborted) return
      if (res.success && Array.isArray(res.feedbacks)) {
        setFeedbacks(res.feedbacks)
        const nextTotal = typeof res.total === 'number' ? res.total : res.feedbacks.length
        setTotal(nextTotal)
        setTotalPages(typeof res.totalPages === 'number' ? res.totalPages : 0)
        if (res.feedbacks.length === 0 && page > 1 && nextTotal > 0) {
          setPage((current) => Math.max(1, current - 1))
        } else if (typeof res.page === 'number' && res.page !== page) {
          setPage(res.page)
        }
      } else {
        throw new Error(res.message || 'Could not load feedback data.')
      }
    } catch (error) {
      if (isAbortError(error) || signal?.aborted) return
      setGlobalAlert({
        type: 'danger',
        message: 'Could not load feedback data. Make sure you are logged in.',
      })
    } finally {
      if (!signal?.aborted && !silent) setLoading(false)
    }
  }, [page, pageSize, sortOrder, filterStatus, appliedType, appliedDateFrom, appliedDateTo])

  useEffect(() => {
    setPage(1)
  }, [sortOrder, filterStatus, appliedType, appliedDateFrom, appliedDateTo, pageSize])

  useEffect(() => {
    const controller = new AbortController()
    void loadFeedbacks(false, controller.signal)
    return () => controller.abort()
  }, [loadFeedbacks])

  const applyStatusTab = (status: string) => {
    setFilterStatus(status)
    setPage(1)
  }

  const applyFilters = () => {
    setAppliedType(filterType)
    setAppliedDateFrom(filterDateFrom)
    setAppliedDateTo(filterDateTo)
    setPage(1)
  }

  const resetFilters = () => {
    setFilterType('')
    setFilterDateFrom('')
    setFilterDateTo('')
    setAppliedType('')
    setAppliedDateFrom('')
    setAppliedDateTo('')
    setSortOrder('id')
    setFilterStatus('')
    setPage(1)
  }

  // Opens the detail modal populated with the selected feedback record
  /* ── Event Handler ───────────────────────── */
  // Manages the openModal execution logic
  const openModal = (fb: FeedbackRecord) => {
    setSelectedFeedback(fb)
    setDecision('')
    setReply('')
  }

  // Normalizes a status value to its canonical capitalized form
  const normalizeStatus = (status: string) => {
    const s = (status || '').trim().toLowerCase()
    if (s === 'open' || s === 'pending' || s === 'new') return 'Open'
    if (s === 'processing' || s === 'in_progress') return 'Processing'
    if (s === 'confirmed' || s === 'resolved' || s === 'closed' || s === 'completed') return 'Confirmed'
    if (s === 'rejected') return 'Rejected'
    return status ? status.charAt(0).toUpperCase() + status.slice(1) : 'Unknown'
  }

  // Renders a colored badge for the feedback workflow status
  const statusBadge = (status: string) => {
    const normalized = normalizeStatus(status)
    if (normalized === 'Open') return <span className="badge bg-warning text-dark">Open</span>
    if (normalized === 'Processing') return <span className="badge bg-info text-dark">Processing</span>
    if (normalized === 'Confirmed') return <span className="badge bg-success">Confirmed</span>
    if (normalized === 'Rejected') return <span className="badge bg-danger">Rejected</span>
    return <span className="badge bg-secondary">{normalized}</span>
  }

  // Marks an Open feedback as Processing and emails the customer
  const markReceived = async (fb: FeedbackRecord) => {
    setSaving(true)
    try {
      await requestJson('/api/feedback', {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ feedbackId: fb.feedbackId, action: 'received' }),
      })
      setSelectedFeedback({ ...fb, status: 'Processing' })
      setDialog({ type: 'success', message: 'Feedback marked as Processing and the customer has been emailed.' })
      void loadFeedbacks(true)
    } catch (e: unknown) {
      setDialog({ type: 'danger', message: e instanceof Error ? e.message : 'Could not update feedback.' })
    } finally {
      setSaving(false)
    }
  }

  // Resolves a Processing feedback as Confirmed or Rejected and emails the customer
  const saveResolution = async (fb: FeedbackRecord) => {
    if (!decision) {
      setDialog({ type: 'danger', message: 'Choose Confirmed or Rejected before saving.' })
      return
    }
    if (!reply.trim()) {
      setDialog({ type: 'danger', message: 'Reply to customer is required.' })
      return
    }
    setSaving(true)
    try {
      await requestJson('/api/feedback', {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ feedbackId: fb.feedbackId, action: 'resolve', decision, reply: reply.trim() }),
      })
      setSelectedFeedback({ ...fb, status: decision, staffNote: reply.trim() })
      setDecision('')
      setReply('')
      setDialog({ type: 'success', message: 'Feedback resolved and the customer has been emailed.' })
      void loadFeedbacks(true)
    } catch (e: unknown) {
      setDialog({ type: 'danger', message: e instanceof Error ? e.message : 'Could not resolve feedback.' })
    } finally {
      setSaving(false)
    }
  }

  /* ── Render ─────────────────────────────────────────────────────────────── */

  /* ── Render ───────────────────────── */
  // Renders the user interface and passes down props
  return (
    <AdminLayout>
      <header className="d-flex justify-content-between align-items-center flex-wrap gap-3 mb-4 sp-account-safe-header">
        <div>
          <h1 className="h3 fw-bold text-dark m-0">Customer Feedback & Report</h1>
          <p className="small text-muted m-0">
            Review and resolve customer-submitted reports and system-generated incidents.
          </p>
        </div>
      </header>

      {globalAlert && <Alert type={globalAlert.type} message={globalAlert.message} />}

      <div className="bg-card-custom p-4 mb-4 border rounded bg-white shadow-sm">
        <div className="row g-2 align-items-end">
          <div className="col-6 col-md-3 col-lg-2" style={{ minWidth: '130px' }}>
            <label
              className="form-label small fw-semibold text-uppercase text-muted mb-1"
              style={{ fontSize: '10px' }}
            >
              SORT BY
            </label>
            <select
              className="form-select form-select-sm"
              value={sortOrder}
              onChange={(e) => {
                setSortOrder(e.target.value as 'id' | 'newest' | 'oldest')
                setPage(1)
              }}
            >
              <option value="id">Feedback # (1 → n)</option>
              <option value="newest">Newest first</option>
              <option value="oldest">Oldest first</option>
            </select>
          </div>
          <div className="col-12 col-md-6 col-lg-3">
            <label
              className="form-label small fw-semibold text-uppercase text-muted mb-1"
              style={{ fontSize: '10px' }}
            >
              TYPE
            </label>
            <select
              className="form-select form-select-sm text-truncate"
              value={filterType}
              onChange={(e) => setFilterType(e.target.value)}
              title={filterType || "All Types"}
            >
              <option value="">All Types</option>
              <option value="Suggestion">Suggestion for Improvement</option>
              <option value="Staff Conduct">Staff Behavior</option>
              <option value="Facility Condition">Facility Condition</option>
              <option value="Other">Other Feedback</option>
            </select>
          </div>
          <div className="col-12 col-md-6 col-lg-4">
            <label
              className="form-label small fw-semibold text-uppercase text-muted mb-1"
              style={{ fontSize: '10px' }}
            >
              SUBMITTED AT
            </label>
            <div className="d-flex align-items-center gap-1">
              <input
                type="date"
                className="form-control form-control-sm"
                value={filterDateFrom}
                onChange={(e) => setFilterDateFrom(e.target.value)}
                title="Feedback submission start date"
              />
              <span className="text-muted small fw-bold px-1" style={{ fontSize: '0.75rem' }}>→</span>
              <input
                type="date"
                className="form-control form-control-sm"
                value={filterDateTo}
                onChange={(e) => setFilterDateTo(e.target.value)}
                title="Feedback submission end date"
              />
            </div>
          </div>
        </div>
        <div className="d-flex gap-2 mt-3">
          <button
            className="btn btn-sm text-white"
            style={{ background: 'var(--sp-primary)' }}
            onClick={applyFilters}
          >
            <i className="bi bi-funnel-fill me-1" /> Apply Filters
          </button>
          <button
            className="btn btn-sm btn-outline-secondary fw-semibold"
            onClick={resetFilters}
          >
            <i className="bi bi-arrow-counterclockwise me-1" /> Reset
          </button>
        </div>
      </div>

      <div className="d-flex flex-wrap gap-2 mb-3">
        {STATUS_TABS.map((tab) => {
          const isActive = filterStatus === tab.value
          return (
            <button
              key={tab.value || 'all'}
              type="button"
              className={`btn btn-sm fw-semibold ${isActive ? 'text-white' : 'btn-outline-secondary'}`}
              style={isActive ? { background: 'var(--sp-primary)', borderColor: 'var(--sp-primary)' } : undefined}
              onClick={() => applyStatusTab(tab.value)}
            >
              {tab.label}
            </button>
          )
        })}
      </div>

      <div className="bg-card-custom p-4 border rounded bg-white shadow-sm">
        <div className="d-flex justify-content-between align-items-center mb-3">
          <span className="fw-semibold" style={{ fontSize: '13px' }}>
            {total} result{total !== 1 ? 's' : ''} found
          </span>
        </div>

        <div className="table-responsive position-relative">
          {loading && feedbacks.length > 0 && (
            <div className="sp-customer-table-overlay" aria-hidden="true">
              <div className="spinner-border spinner-border-sm text-primary" role="status"></div>
            </div>
          )}
          <table className="table table-hover" style={{ fontSize: '13px' }}>
            <thead>
              <tr style={{ borderBottom: '2px solid #e2e8f0' }}>
                <th
                  className="text-muted fw-semibold"
                  style={{ fontSize: '11px', textTransform: 'uppercase', letterSpacing: '.05em' }}
                >
                  #
                </th>
                <th
                  className="text-muted fw-semibold"
                  style={{ fontSize: '11px', textTransform: 'uppercase', letterSpacing: '.05em' }}
                >
                  Customer
                </th>
                <th
                  className="text-muted fw-semibold"
                  style={{ fontSize: '11px', textTransform: 'uppercase', letterSpacing: '.05em' }}
                >
                  Email
                </th>
                <th
                  className="text-muted fw-semibold"
                  style={{ fontSize: '11px', textTransform: 'uppercase', letterSpacing: '.05em' }}
                >
                  Type
                </th>
                <th
                  className="text-muted fw-semibold"
                  style={{ fontSize: '11px', textTransform: 'uppercase', letterSpacing: '.05em' }}
                >
                  Status
                </th>
                <th
                  className="text-muted fw-semibold"
                  style={{ fontSize: '11px', textTransform: 'uppercase', letterSpacing: '.05em' }}
                >
                  Submitted
                </th>
              </tr>
            </thead>
            <tbody>
              {loading && feedbacks.length === 0 ? (
                <tr>
                  <td colSpan={6} className="text-center py-4">
                    Loading feedbacks...
                  </td>
                </tr>
              ) : feedbacks.length === 0 ? (
                <tr>
                  <td colSpan={6} className="text-center text-muted py-4">
                    <i className="bi bi-chat-square-dots fs-3 d-block mb-2" />
                    No feedbacks found. Try adjusting your filters.
                  </td>
                </tr>
              ) : (
                feedbacks.map((fb) => (
                  <tr key={fb.feedbackId} style={{ cursor: 'pointer' }} onClick={() => openModal(fb)}>
                    <td className="text-muted">#{fb.feedbackId}</td>
                    <td>
                      <div className="fw-semibold">{fb.customerName || 'N/A'}</div>
                    </td>
                    <td className="text-muted">{fb.email || 'N/A'}</td>
                    <td>{fb.feedbackType || 'N/A'}</td>
                    <td>{statusBadge(fb.status)}</td>
                    <td className="text-muted">
                      {fb.createdAt ? fb.createdAt.substring(0, 16) : fb.submittedAt ? fb.submittedAt.substring(0, 16) : '—'}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
        <div className="pt-3">
          <AdminPagination
            page={page}
            pageSize={pageSize}
            total={total}
            totalPages={totalPages}
            pageSizeOptions={FEEDBACK_PAGE_SIZE_OPTIONS}
            summaryLabel="results"
            onPageChange={setPage}
            onPageSizeChange={(size) => {
              setPageSize(size)
              setPage(1)
            }}
          />
        </div>
      </div>

      {selectedFeedback && (
        <Modal onClose={() => setSelectedFeedback(null)} size="lg">
          <ModalHeader close={() => setSelectedFeedback(null)} title={`Feedback #${selectedFeedback.feedbackId}`} />
          <div className="p-4">
            <div className="d-flex gap-2 mb-3 flex-wrap">
              {statusBadge(selectedFeedback.status)}
              <span className="badge bg-light text-dark border">{selectedFeedback.feedbackType || 'N/A'}</span>
            </div>

            <p className="mb-1">
              <strong>Customer:</strong> {selectedFeedback.customerName || '—'}
              {selectedFeedback.email ? <> · <strong>Email:</strong> {selectedFeedback.email}</> : null}
            </p>
            <p className="mb-3"><strong>Submitted:</strong> {selectedFeedback.createdAt || '—'}</p>
            <label className="form-label fw-semibold mb-2">Message</label>
            <div className="p-3 rounded border mb-3" style={{ background: '#f8fafc', whiteSpace: 'pre-wrap', wordBreak: 'break-word' }}>
              {selectedFeedback.content || <em className="text-muted">No content provided.</em>}
            </div>

            {/* Attachments */}
            {selectedFeedback.attachments && selectedFeedback.attachments.length > 0 && (
              <div className="mb-4">
                <div
                  className="text-muted fw-bold text-uppercase mb-2"
                  style={{ fontSize: '10px', letterSpacing: '.06em' }}
                >
                  📎 Attachments ({selectedFeedback.attachments.length})
                </div>
                <div style={{ display: 'flex', flexWrap: 'wrap', gap: '10px' }}>
                  {selectedFeedback.attachments.map((att) => (
                    <div
                      key={att.attachmentId}
                      style={{
                        border: '1px solid #e5e7eb',
                        borderRadius: '8px',
                        overflow: 'hidden',
                        background: '#f9fafb',
                        maxWidth: '200px',
                      }}
                    >
                      <button type="button" className="sp-attachment-trigger" onClick={() => setPreviewAttachment(att)} aria-label={`Preview ${att.fileName}`}>
                        {att.fileType.startsWith('image/') ? (
                          <img
                            src={att.filePath}
                            alt={att.fileName}
                            style={{
                              width: '100%',
                              height: '140px',
                              objectFit: 'cover',
                              display: 'block',
                            }}
                          />
                        ) : att.fileType.startsWith('video/') ? (
                          <span
                            style={{
                              display: 'flex',
                              alignItems: 'center',
                              justifyContent: 'center',
                              height: '140px',
                              background: '#1f2937',
                              color: '#fff',
                              fontSize: '2rem',
                            }}
                          >
                            🎬
                          </span>
                        ) : (
                          <span
                            style={{
                              display: 'flex',
                              alignItems: 'center',
                              justifyContent: 'center',
                              height: '140px',
                              background: '#f3f4f6',
                              color: '#6b7280',
                              fontSize: '2rem',
                            }}
                          >
                            📄
                          </span>
                        )}
                      </button>
                      <div style={{ padding: '6px 8px' }}>
                        <div
                          style={{
                            fontSize: '11px',
                            fontWeight: 600,
                            overflow: 'hidden',
                            textOverflow: 'ellipsis',
                            whiteSpace: 'nowrap',
                          }}
                          title={att.fileName}
                        >
                          {att.fileName}
                        </div>
                        <div style={{ fontSize: '10px', color: '#9ca3af' }}>
                          {att.fileType} • {(att.fileSize / 1024).toFixed(1)} KB
                        </div>
                      </div>
                    </div>
                  ))}
                </div>
              </div>
            )}

            {/* ── Status-dependent action area ─────────────────────── */}
            {normalizeStatus(selectedFeedback.status) === 'Open' && (
              <div className="p-3 mb-3 rounded border" style={{ background: '#fffbeb', borderColor: '#fde68a' }}>
                <div className="small text-muted mb-2">
                  This feedback has not been reviewed yet. Press Received to start working on it.
                </div>
                <button
                  type="button"
                  className="btn btn-sm text-white"
                  style={{ background: 'var(--sp-primary)' }}
                  onClick={() => markReceived(selectedFeedback)}
                  disabled={saving}
                >
                  <i className="bi bi-inbox me-1" />
                  {saving ? 'Saving…' : 'Received'}
                </button>
              </div>
            )}

            {normalizeStatus(selectedFeedback.status) === 'Processing' && (
              <div className="p-3 mb-3 rounded border" style={{ background: '#f8fafc' }}>
                <div className="fw-semibold mb-2">Review Decision</div>
                <div className="mb-2 d-flex gap-3">
                  <div className="form-check">
                    <input
                      className="form-check-input"
                      type="radio"
                      name="feedbackDecision"
                      id="decisionConfirmed"
                      checked={decision === 'Confirmed'}
                      onChange={() => setDecision('Confirmed')}
                    />
                    <label className="form-check-label" htmlFor="decisionConfirmed">Confirmed</label>
                  </div>
                  <div className="form-check">
                    <input
                      className="form-check-input"
                      type="radio"
                      name="feedbackDecision"
                      id="decisionRejected"
                      checked={decision === 'Rejected'}
                      onChange={() => setDecision('Rejected')}
                    />
                    <label className="form-check-label" htmlFor="decisionRejected">Rejected</label>
                  </div>
                </div>
                <label className="form-label fw-semibold mb-2">Reply to customer *</label>
                <textarea
                  className="form-control mb-3"
                  rows={4}
                  value={reply}
                  onChange={(e) => setReply(e.target.value)}
                  placeholder="Type your response to the customer…"
                />
                <button
                  type="button"
                  className="btn btn-sm text-white"
                  style={{ background: 'var(--sp-primary)' }}
                  onClick={() => saveResolution(selectedFeedback)}
                  disabled={saving}
                >
                  {saving ? 'Saving…' : 'Save'}
                </button>
              </div>
            )}

            {(normalizeStatus(selectedFeedback.status) === 'Confirmed' || normalizeStatus(selectedFeedback.status) === 'Rejected') && (
              <div
                className="p-3 mb-3 rounded border"
                style={{ background: normalizeStatus(selectedFeedback.status) === 'Confirmed' ? '#f0fdf4' : '#fef2f2' }}
              >
                <div className="fw-semibold mb-2">
                  {normalizeStatus(selectedFeedback.status) === 'Confirmed' ? '✓ Confirmed' : '✗ Rejected'}
                </div>
                <div style={{ whiteSpace: 'pre-wrap', wordBreak: 'break-word' }}>
                  {selectedFeedback.staffNote || <em className="text-muted">No reply provided.</em>}
                </div>
              </div>
            )}

          </div>
          <div className="sp-modal-footer">
            <button type="button" className="btn btn-outline-secondary" onClick={() => setSelectedFeedback(null)}>
              Close
            </button>
          </div>
        </Modal>
      )}

      {previewAttachment && (
        <AttachmentLightbox
          fileName={previewAttachment.fileName}
          filePath={previewAttachment.filePath}
          fileType={previewAttachment.fileType}
          onClose={() => setPreviewAttachment(null)}
        />
      )}

      {dialog && (
        <MessageModal
          message={dialog.message}
          type={dialog.type}
          onClose={() => setDialog(null)}
        />
      )}
    </AdminLayout>
  )
}
