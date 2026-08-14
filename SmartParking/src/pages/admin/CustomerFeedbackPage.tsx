import { useEffect, useState } from 'react'
import { requestJson } from './adminApi'
import { AdminLayout, Alert, Modal } from './adminShared'

/* ── Types & Constants ──────────────────────────────────────────────────── */

type FeedbackAttachment = {
  attachmentId: number
  fileName: string
  filePath: string
  fileType: string
  fileSize: number
}

// Data model representing a customer feedback or incident record from the backend API
type FeedbackRecord = {
  content: string
  createdAt: string
  submittedAt?: string
  customerName: string
  email: string
  feedbackId: number
  feedbackType: string
  licensePlate: string
  phone: string
  refundableAmount?: number
  refundableBookingId?: number
  severity?: string
  staffNote: string
  status: string
  attachments?: FeedbackAttachment[]
}

const STATUS_TABS = [
  { value: '', label: 'All status' },
  { value: 'pending', label: 'Pending' },
  { value: 'in_progress', label: 'Processing' },
  { value: 'resolved', label: 'Resolved' },
  { value: 'rejected', label: 'Rejected' },
] as const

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
  // Holds the state for filterStatus and tracks its changes
  const [filterStatus, setFilterStatus] = useState('')
  // Holds the state for filterSeverity and tracks its changes
  const [filterSeverity, setFilterSeverity] = useState('')
  // Holds the state for filterType and tracks its changes
  const [filterType, setFilterType] = useState('')
  // Holds the state for filterDateFrom and tracks its changes
  const [filterDateFrom, setFilterDateFrom] = useState('')
  // Holds the state for filterDateTo and tracks its changes
  const [filterDateTo, setFilterDateTo] = useState('')

  // Global notification banner state displayed above the page filters
  // Holds the state for globalAlert and tracks its changes
  const [globalAlert, setGlobalAlert] = useState<{
    message: string
    type: 'danger' | 'success' | 'warning'
  } | null>(null)

  // Selected feedback modal and editor form state
  // Holds the state for selectedFeedback and tracks its changes
  const [selectedFeedback, setSelectedFeedback] = useState<FeedbackRecord | null>(null)
  // Holds the state for editStatus and tracks its changes
  const [editStatus, setEditStatus] = useState('')
  // Holds the state for editNote and tracks its changes
  const [editNote, setEditNote] = useState('')
  // Holds the state for noteError and tracks its changes
  const [noteError, setNoteError] = useState(false)
  // Holds the state for saving and tracks its changes
  const [saving, setSaving] = useState(false)

  /* ── Data Fetching Hooks & Side Effects ─────────────────────────────────── */

  // Fetches customer feedback items matching active filter criteria
  /* ── Event Handler ───────────────────────── */
  // Manages the loadFeedbacks execution logic
  const loadFeedbacks = async (statusOverride?: string) => {
    setLoading(true)
    try {
      const params = new URLSearchParams()
      const activeStatus = statusOverride !== undefined ? statusOverride : filterStatus
      if (activeStatus) params.append('status', activeStatus)
      if (filterSeverity) params.append('severity', filterSeverity)
      if (filterType) params.append('type', filterType)
      if (filterDateFrom) params.append('dateFrom', filterDateFrom)
      if (filterDateTo) params.append('dateTo', filterDateTo)

      const res = await requestJson<FeedbackRecord[]>(`/api/feedback?${params.toString()}`)
      setFeedbacks(res)
    } catch (e: unknown) {
      setGlobalAlert({
        type: 'danger',
        message: 'Could not load feedback data. Make sure you are logged in.',
      })
    } finally {
      setLoading(false)
    }
  }

  // Initial load trigger on component mount
  /* ── Effect Hook ───────────────────────── */
  // Triggers on dependency changes to perform component side effects
  useEffect(() => {
    loadFeedbacks()
  }, []) // eslint-disable-line react-hooks/exhaustive-deps

  /* ── Helper Functions & Event Handlers ──────────────────────────────────── */

  // Resets all filter state fields to default empty values and refetches unfiltered list
  /* ── Event Handler ───────────────────────── */
  // Manages the resetFilters execution logic
  const resetFilters = () => {
    setFilterStatus('')
    setFilterSeverity('')
    setFilterType('')
    setFilterDateFrom('')
    setFilterDateTo('')

    setLoading(true)
    requestJson<FeedbackRecord[]>('/api/feedback')
      .then(setFeedbacks)
      .catch(() =>
        setGlobalAlert({ type: 'danger', message: 'Could not load feedback data.' })
      )
      .finally(() => setLoading(false))
  }

  // Opens detail and response modal populated with selected feedback record details
  /* ── Event Handler ───────────────────────── */
  // Manages the openModal execution logic
  const openModal = (fb: FeedbackRecord) => {
    setSelectedFeedback(fb)
    setEditStatus(fb.status)
    setEditNote(fb.staffNote || '')
    setNoteError(false)
  }


  // Submits updated feedback status, staff note, and optional refund request to server API
  /* ── Event Handler ───────────────────────── */
  // Manages the saveFeedback execution logic
  const saveFeedback = async () => {
    if (!selectedFeedback) return
    if (!editNote.trim()) {
      setNoteError(true)
      setGlobalAlert({ type: 'warning', message: 'Please enter a staff note before updating the feedback.' })
      return
    }
    setSaving(true)
    try {
      const params = new URLSearchParams()
      params.append('feedbackId', String(selectedFeedback.feedbackId))
      params.append('status', editStatus)
      params.append('staffNote', editNote.trim())

      const data = await requestJson<{
        emailAvailable?: boolean
        emailSent?: boolean
      }>('/api/feedback', {
        method: 'PUT',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: params.toString(),
      })

      setSelectedFeedback(null)
      const emailMessage = data.emailSent
        ? ' A response email was sent to the customer.'
        : data.emailAvailable
        ? ' The update was saved, but the response email could not be sent.'
        : ' No customer email is available, so no response email was sent.'

      setGlobalAlert({
        type: data.emailAvailable && !data.emailSent ? 'warning' : 'success',
        message: `Feedback #${selectedFeedback.feedbackId} updated successfully.${emailMessage}`,
      })

      setTimeout(() => setGlobalAlert(null), 5000)
      loadFeedbacks()
    } catch (e: unknown) {
      setGlobalAlert({
        type: 'danger',
        message: (e as Error).message || 'Failed to update feedback.',
      })
    } finally {
      setSaving(false)
    }
  }

  // Returns formatted badge component representing feedback processing status
  /* ── Event Handler ───────────────────────── */
  // Manages the getStatusBadge execution logic
  const getStatusBadge = (status: string) => {
    const norm = (status || '').toLowerCase().trim().replace(/-/g, '_')
    switch (norm) {
      case 'pending':
      case 'new':
      case 'open':
        return (
          <span className="badge" style={{ background: '#fef3c7', color: '#92400e' }}>
            <i className="bi bi-clock me-1" />
            Pending
          </span>
        )
      case 'in_progress':
      case 'processing':
        return (
          <span className="badge" style={{ background: '#eff6ff', color: '#1d4ed8' }}>
            <i className="bi bi-arrow-repeat me-1" />
            Processing
          </span>
        )
      case 'resolved':
      case 'closed':
      case 'completed':
        return (
          <span className="badge" style={{ background: '#f0fdf4', color: '#15803d' }}>
            <i className="bi bi-check-circle me-1" />
            Resolved
          </span>
        )
      case 'rejected':
      case 'failed':
        return (
          <span className="badge" style={{ background: '#fef2f2', color: '#b91c1c' }}>
            <i className="bi bi-x-circle me-1" />
            Rejected
          </span>
        )
      default:
        return <span className="badge bg-secondary">{status}</span>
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
          <div className="col-6 col-md-3 col-lg-1" style={{ minWidth: '95px' }}>
            <label
              className="form-label small fw-semibold text-uppercase text-muted mb-1"
              style={{ fontSize: '10px' }}
            >
              SEVERITY
            </label>
            <select
              className="form-select form-select-sm"
              value={filterSeverity}
              onChange={(e) => setFilterSeverity(e.target.value)}
            >
              <option value="">All</option>
              <option value="Low">Low</option>
              <option value="Medium">Medium</option>
              <option value="High">High</option>
              <option value="Critical">Critical</option>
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
          <div className="col-6 col-md-3 col-lg-2">
            <label
              className="form-label small fw-semibold text-uppercase text-muted mb-1"
              style={{ fontSize: '10px' }}
            >
              DATE FROM
            </label>
            <input
              type="date"
              className="form-control form-control-sm"
              value={filterDateFrom}
              onChange={(e) => setFilterDateFrom(e.target.value)}
            />
          </div>
          <div className="col-6 col-md-3 col-lg-2">
            <label
              className="form-label small fw-semibold text-uppercase text-muted mb-1"
              style={{ fontSize: '10px' }}
            >
              DATE TO
            </label>
            <input
              type="date"
              className="form-control form-control-sm"
              value={filterDateTo}
              onChange={(e) => setFilterDateTo(e.target.value)}
            />
          </div>
        </div>
        <div className="d-flex gap-2 mt-3">
          <button
            className="btn btn-sm text-white"
            style={{ background: '#0f766e' }}
            onClick={() => loadFeedbacks()}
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

      <div className="bg-card-custom p-4 border rounded bg-white shadow-sm">
        <div className="d-flex flex-wrap gap-2 mb-3">
          {STATUS_TABS.map((tab) => {
            const active = filterStatus === tab.value
            return (
              <button
                key={tab.value || 'all'}
                type="button"
                className={`btn btn-sm fw-semibold ${active ? 'text-white' : 'btn-outline-secondary'}`}
                style={active ? { background: '#0f766e', borderColor: '#0f766e' } : undefined}
                onClick={() => { setFilterStatus(tab.value); loadFeedbacks(tab.value) }}
              >
                {tab.label}
              </button>
            )
          })}
        </div>
        <div className="d-flex justify-content-between align-items-center mb-3">
          <span className="fw-semibold" style={{ fontSize: '13px' }}>
            {feedbacks.length} result{feedbacks.length !== 1 ? 's' : ''} found
          </span>
        </div>

        <div className="table-responsive">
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
                  Submitted
                </th>
                <th
                  className="text-muted fw-semibold"
                  style={{ fontSize: '11px', textTransform: 'uppercase', letterSpacing: '.05em' }}
                >
                  Status
                </th>
              </tr>
            </thead>
            <tbody>
              {loading ? (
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
                    <td className="text-muted">
                      {fb.createdAt ? fb.createdAt.substring(0, 16) : fb.submittedAt ? fb.submittedAt.substring(0, 16) : '—'}
                    </td>
                    <td>{getStatusBadge(fb.status)}</td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      {selectedFeedback && (
        <Modal
          size="lg"
          className="sp-modal-xl"
          onClose={() => !saving && setSelectedFeedback(null)}
        >
          <div className="modal-header border-bottom">
            <h5 className="modal-title fw-bold" style={{ fontSize: '1.3rem' }}>
              Feedback #{selectedFeedback.feedbackId}
            </h5>
            <button
              type="button"
              className="btn-close"
              disabled={saving}
              onClick={() => setSelectedFeedback(null)}
            />
          </div>
          <div className="modal-body p-4">
            <div className="rounded-4 border p-4 mb-4" style={{ background: '#f8fafc' }}>
              <div
                className="text-muted fw-bold text-uppercase mb-3"
                style={{ fontSize: '11px', letterSpacing: '.07em' }}
              >
                Customer Details
              </div>
              <div className="row g-4">
                <div className="col-sm-6 col-lg-3">
                  <div className="text-muted mb-1" style={{ fontSize: '12px', fontWeight: 600 }}>
                    Customer Name
                  </div>
                  <div style={{ fontSize: '15px', fontWeight: 600, color: '#0f172a', wordBreak: 'break-word' }}>
                    {selectedFeedback.customerName || '—'}
                  </div>
                </div>
                <div className="col-sm-6 col-lg-3">
                  <div className="text-muted mb-1" style={{ fontSize: '12px', fontWeight: 600 }}>
                    Email
                  </div>
                  <div style={{ fontSize: '15px', color: '#0f172a', wordBreak: 'break-word' }}>
                    {selectedFeedback.email || '—'}
                  </div>
                </div>
                <div className="col-sm-6 col-lg-3">
                  <div className="text-muted mb-1" style={{ fontSize: '12px', fontWeight: 600 }}>
                    Feedback Type
                  </div>
                  <div style={{ fontSize: '15px', color: '#0f172a' }}>
                    {selectedFeedback.feedbackType || '—'}
                  </div>
                </div>
                <div className="col-sm-6 col-lg-3">
                  <div className="text-muted mb-1" style={{ fontSize: '12px', fontWeight: 600 }}>
                    Submitted At
                  </div>
                  <div style={{ fontSize: '15px', color: '#0f172a' }}>
                    {selectedFeedback.createdAt || '—'}
                  </div>
                </div>
              </div>
            </div>

            <div className="mb-4">
              <div
                className="text-muted fw-bold text-uppercase mb-2"
                style={{ fontSize: '11px', letterSpacing: '.07em' }}
              >
                Customer Message
              </div>
              <div
                className="rounded-4 p-4"
                style={{
                  fontSize: '15px',
                  lineHeight: 1.7,
                  background: '#f1f5f9',
                  color: '#0f172a',
                  whiteSpace: 'pre-wrap',
                  wordBreak: 'break-word',
                }}
              >
                {selectedFeedback.content || <em className="text-muted">No content provided.</em>}
              </div>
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
                      {att.fileType.startsWith('image/') ? (
                        <a href={att.filePath} target="_blank" rel="noopener noreferrer">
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
                        </a>
                      ) : att.fileType.startsWith('video/') ? (
                        <a
                          href={att.filePath}
                          target="_blank"
                          rel="noopener noreferrer"
                          style={{
                            display: 'flex',
                            alignItems: 'center',
                            justifyContent: 'center',
                            height: '140px',
                            background: '#1f2937',
                            color: '#fff',
                            fontSize: '2rem',
                            textDecoration: 'none',
                          }}
                        >
                          🎬
                        </a>
                      ) : (
                        <a
                          href={att.filePath}
                          target="_blank"
                          rel="noopener noreferrer"
                          style={{
                            display: 'flex',
                            alignItems: 'center',
                            justifyContent: 'center',
                            height: '140px',
                            background: '#f3f4f6',
                            color: '#6b7280',
                            fontSize: '2rem',
                            textDecoration: 'none',
                          }}
                        >
                          📄
                        </a>
                      )}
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

            <div style={{ borderTop: '1px solid #e2e8f0', paddingTop: '1.5rem' }}>
              <div className="fw-bold mb-3" style={{ fontSize: '15px' }}>
                Staff Response
              </div>
              <div className="row g-3">
                <div className="col-md-4">
                  <label className="fw-semibold mb-1 d-block" style={{ fontSize: '13px' }}>
                    Update Status
                  </label>
                  <select
                    className="form-select"
                    value={editStatus}
                    onChange={(e) => setEditStatus(e.target.value)}
                    disabled={saving}
                    style={{ fontSize: '14px' }}
                  >
                    <option value="pending">Pending</option>
                    <option value="in_progress">Processing</option>
                    <option value="resolved">Resolved</option>
                    <option value="rejected">Rejected</option>
                  </select>
                </div>
                <div className="col-12">
                  <label className="fw-semibold mb-1 d-block" style={{ fontSize: '13px' }}>
                    Staff Note <span className="text-danger">*</span>
                  </label>
                  <textarea
                    className={`form-control${noteError ? ' is-invalid' : ''}`}
                    rows={5}
                    placeholder="Write the response that will be emailed to the customer..."
                    style={{ fontSize: '14px', resize: 'vertical' }}
                    value={editNote}
                    onChange={(e) => { setEditNote(e.target.value); if (noteError) setNoteError(false) }}
                    disabled={saving}
                  />
                  {noteError && (
                    <div className="invalid-feedback">
                      A staff note is required before updating the feedback.
                    </div>
                  )}
                  <div className="form-text" style={{ fontSize: '12px' }}>
                    This note is emailed to the customer as your official response.
                  </div>
                </div>
              </div>
            </div>
          </div>
          <div className="modal-footer border-top">
            <button
              type="button"
              className="btn btn-outline-secondary fw-semibold"
              disabled={saving}
              onClick={() => setSelectedFeedback(null)}
            >
              Cancel
            </button>
            <button
              type="button"
              className="btn text-white fw-semibold"
              style={{ background: '#0f766e' }}
              disabled={saving}
              onClick={saveFeedback}
            >
              <i className="bi bi-check-lg me-1" /> {saving ? 'Updating...' : 'Update Feedback'}
            </button>
          </div>
        </Modal>
      )}
    </AdminLayout>
  )
}
