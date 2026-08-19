import { useEffect, useState } from 'react'
import { requestJson } from './adminApi'
import { AdminLayout, Alert, AttachmentLightbox, Modal } from './adminShared'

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
  // Holds the state for sortOrder and tracks its changes
  const [sortOrder, setSortOrder] = useState<'newest' | 'oldest'>('newest')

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

  /* ── Data Fetching Hooks & Side Effects ─────────────────────────────────── */

  // Fetches customer feedback items matching active filter criteria
  /* ── Event Handler ───────────────────────── */
  // Manages the loadFeedbacks execution logic
  const loadFeedbacks = async () => {
    setLoading(true)
    try {
      const params = new URLSearchParams()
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
    setFilterType('')
    setFilterDateFrom('')
    setFilterDateTo('')
    setSortOrder('newest')

    setLoading(true)
    requestJson<FeedbackRecord[]>('/api/feedback')
      .then(setFeedbacks)
      .catch(() =>
        setGlobalAlert({ type: 'danger', message: 'Could not load feedback data.' })
      )
      .finally(() => setLoading(false))
  }

  // Opens the detail modal populated with the selected feedback record
  /* ── Event Handler ───────────────────────── */
  // Manages the openModal execution logic
  const openModal = (fb: FeedbackRecord) => {
    setSelectedFeedback(fb)
  }

  // Derives the sorted feedback list based on the selected sort order
  const sortedFeedbacks = [...feedbacks].sort((a, b) => {
    const dateA = a.createdAt || a.submittedAt || ''
    const dateB = b.createdAt || b.submittedAt || ''
    if (sortOrder === 'newest') return dateB.localeCompare(dateA)
    return dateA.localeCompare(dateB)
  })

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
              onChange={(e) => setSortOrder(e.target.value as 'newest' | 'oldest')}
            >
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
        <div className="d-flex justify-content-between align-items-center mb-3">
          <span className="fw-semibold" style={{ fontSize: '13px' }}>
            {sortedFeedbacks.length} result{sortedFeedbacks.length !== 1 ? 's' : ''} found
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
              </tr>
            </thead>
            <tbody>
              {loading ? (
                <tr>
                  <td colSpan={5} className="text-center py-4">
                    Loading feedbacks...
                  </td>
                </tr>
              ) : sortedFeedbacks.length === 0 ? (
                <tr>
                  <td colSpan={5} className="text-center text-muted py-4">
                    <i className="bi bi-chat-square-dots fs-3 d-block mb-2" />
                    No feedbacks found. Try adjusting your filters.
                  </td>
                </tr>
              ) : (
                sortedFeedbacks.map((fb) => (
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
          onClose={() => setSelectedFeedback(null)}
        >
          <div className="modal-header border-bottom">
            <h5 className="modal-title fw-bold" style={{ fontSize: '1.3rem' }}>
              Feedback #{selectedFeedback.feedbackId}
            </h5>
            <button
              type="button"
              className="btn-close"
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

          </div>
          <div className="modal-footer border-top">
            <button
              type="button"
              className="btn btn-outline-secondary fw-semibold"
              onClick={() => setSelectedFeedback(null)}
            >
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
    </AdminLayout>
  )
}
