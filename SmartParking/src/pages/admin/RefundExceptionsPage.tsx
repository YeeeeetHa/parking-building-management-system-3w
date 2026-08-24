import { useCallback, useEffect, useState } from 'react'
import { formatDate, requestJson, titleCase } from './adminApi'
import { AdminLayout, Modal, ModalHeader } from './adminShared'

/* ── Types & Constants ──────────────────────────────────────────────────── */

type ExceptionItem = {
  booking_id?: number | string
  created_at?: string
  exception_category?: string
  exception_type?: string
  priority?: string
  reference_id?: string
  reference_type?: string
  refund_exception_id: number | string
  status: string
  title?: string
}

type ExceptionDetail = ExceptionItem & {
  [key: string]: unknown
  customer_email?: string
}

type TimelineEntry = {
  action?: string
  created_at?: string
  detail?: string
}

type Filters = {
  category: string
  priority: string
  q: string
  status: string
}

const API = '/api/v1/admin/refund-exceptions'

<<<<<<< HEAD
// Allowed workflow transition actions mapped per status
const ACTIONS: Record<string, string[]> = {
  pending_review: ['acknowledge', 'start', 'hold', 'escalate', 'reject', 'cancel'],
  acknowledged: ['start', 'hold', 'escalate', 'reject', 'cancel'],
  manual_required: ['acknowledge', 'start', 'hold', 'escalate', 'reject', 'cancel'],
  processing: ['hold', 'escalate', 'fail', 'cancel'],
  on_hold: ['start', 'escalate', 'reject', 'cancel'],
  escalated: ['start', 'hold', 'fail', 'reject', 'cancel'],
  failed: ['retry', 'escalate', 'reject', 'cancel'],
  approved: ['fail', 'cancel'],
  resolved: ['reopen'],
  rejected: ['reopen'],
  cancelled: ['reopen'],
}

=======
>>>>>>> refund
const PRIORITIES = ['critical', 'high', 'medium', 'low']
const STATUSES = ['pending_review', 'escalated', 'failed', 'resolved', 'rejected', 'cancelled']

/* ── Helper Functions ────────────────────────────────────────────────────── */

// Formats numeric currency values into Vietnamese Dong format string
/* ── Event Handler ───────────────────────── */
// Manages the money execution logic
const money = (value: unknown) => `${Number(value || 0).toLocaleString('vi-VN')} VND`

// Renders safe default display string for null or missing values
/* ── Event Handler ───────────────────────── */
// Manages the display execution logic
const display = (value: unknown) =>
  value === null || value === undefined || value === '' ? '-' : String(value)

/* ── Component Definition ───────────────────────────────────────────────── */

/* ── Component Definition ───────────────────────── */
// Defines the AdminRefundExceptionsPage component, managing its local state and rendering
export default function AdminRefundExceptionsPage() {
  /* ── State Initialization ───────────────────────────────────────────────── */

  // Active filter criteria state for listing operational exceptions
  // Holds the state for filters and tracks its changes
  const [filters, setFilters] = useState<Filters>({ q: '', category: 'refund', status: '', priority: '' })
  // Exception list collection
  // Holds the state for items and tracks its changes
  const [items, setItems] = useState<ExceptionItem[]>([])
  // Loading and error indicators for list operations
  // Holds the state for loading and tracks its changes
  const [loading, setLoading] = useState(true)
  // Holds the state for loadError and tracks its changes
  const [loadError, setLoadError] = useState('')

  // Exception detail modal and audit timeline states
  // Holds the state for detail and tracks its changes
  const [detail, setDetail] = useState<ExceptionDetail | null>(null)
  // Holds the state for timeline and tracks its changes
  const [timeline, setTimeline] = useState<TimelineEntry[]>([])
  // Holds the state for detailLoading and tracks its changes
  const [detailLoading, setDetailLoading] = useState(false)

  /* ── Data Fetching Hooks & Side Effects ─────────────────────────────────── */

  // Loads exception records matching active search and filter criteria
  const load = useCallback(async (current: Filters) => {
    setLoading(true)
    setLoadError('')
    const params = new URLSearchParams()
    Object.entries(current).forEach(([key, value]) => {
      if (value.trim()) params.set(key, value.trim())
    })
    try {
      const data = await requestJson<{ items?: ExceptionItem[] }>(
        `${API}${params.size ? `?${params}` : ''}`
      )
      setItems(Array.isArray(data.items) ? data.items : [])
    } catch (error) {
      setLoadError(error instanceof Error ? error.message : 'Could not load refund logs.')
    } finally {
      setLoading(false)
    }
  }, [])

  // Debounced search trigger when filter values change
  /* ── Effect Hook ───────────────────────── */
  // Triggers on dependency changes to perform component side effects
  useEffect(() => {
    const timer = window.setTimeout(() => void load(filters), filters.q ? 250 : 0)
    /* ── Render ───────────────────────── */
    // Renders the user interface and passes down props
    return () => window.clearTimeout(timer)
  }, [filters, load])

  /* ── Helper Functions & Event Handlers ──────────────────────────────────── */

  // Opens detailed exception view with complete audit trail timeline
  /* ── Event Handler ───────────────────────── */
  // Handles the openDetail action, processes inputs and state
  async function openDetail(id: string) {
    setDetail(null)
    setTimeline([])
    setDetailLoading(true)
    try {
      const data = await requestJson<{ item: ExceptionDetail; timeline?: TimelineEntry[] }>(
        `${API}/${id}`
      )
      setDetail(data.item)
      setTimeline(data.timeline || [])
    } catch (error) {
      setLoadError(error instanceof Error ? error.message : 'Could not load exception detail.')
    } finally {
      setDetailLoading(false)
    }
  }

  // Key-value attributes mapping for rendering detail modal
  const fields: [string, unknown][] = detail
    ? [
        ['Title', detail.title],
        ['Category', titleCase(detail.exception_category)],
        ['Priority', titleCase(detail.priority)],
        ['Type', titleCase(detail.exception_type)],
        ['Status', titleCase(detail.status)],
        ['Description', detail.description || detail.refund_reason],
        ['Reference type', detail.reference_type],
        ['Reference ID', detail.reference_id],
        ['Booking', detail.booking_id],
        ['Ticket', detail.ticket_id],
        ['Payment', detail.payment_id],
        ['Customer', detail.customer_name],
        ['Email', detail.customer_email],
        ['Plate', detail.license_plate],
        ['Payment method', detail.payment_method],
        ['Original amount', money(detail.original_amount)],
        ['Refund amount', money(detail.refund_amount)],
        ['Retry count', detail.retry_count],
        ['Staff note', detail.staff_note],
        ['Created by', detail.created_by],
        ['Handled by', detail.handled_by],
        ['Created', formatDate(detail.created_at)],
        ['Updated', formatDate(detail.updated_at)],
        ['Resolved', formatDate(detail.resolved_at)],
      ]
    : []

  /* ── Render ─────────────────────────────────────────────────────────────── */

  /* ── Render ───────────────────────── */
  // Renders the user interface and passes down props
  return (
    <AdminLayout>
      <header className="sp-page-header">
        <div>
          <h1>Refund Logs</h1>
          <p>Log of customers who cancelled a booking paid with VNPay online payment.</p>
        </div>
      </header>

      <section className="sp-panel p-3 mb-3">
        <div className="row g-2 align-items-end">
          <div className="col-lg-4">
            <label className="form-label small fw-semibold">Search</label>
            <input
              className="form-control"
              value={filters.q}
              onChange={(event) =>
                setFilters((value) => ({ ...value, q: event.target.value }))
              }
              placeholder="Title, reference, booking, customer, plate"
            />
          </div>
          <FilterSelect
            label="Status"
            value={filters.status}
            options={STATUSES}
            all="All statuses"
            onChange={(status) => setFilters((value) => ({ ...value, status }))}
          />
          <FilterSelect
            label="Priority"
            value={filters.priority}
            options={PRIORITIES}
            all="All priorities"
            onChange={(priority) => setFilters((value) => ({ ...value, priority }))}
          />
          <div className="col-md-3 col-lg-2 d-grid">
            <button
              type="button"
              className="btn btn-outline-secondary"
              onClick={() => void load(filters)}
            >
              <i className="bi bi-arrow-clockwise me-1" />
              Reload
            </button>
          </div>
        </div>
      </section>

      <section className="sp-panel overflow-visible">
        {loading && <div className="sp-empty-state">Loading refund logs...</div>}
        {!loading && loadError && <div className="sp-empty-state text-danger">{loadError}</div>}
        {!loading && !loadError && !items.length && (
          <div className="sp-empty-state">No refund logs found.</div>
        )}
        {!loading && !loadError && items.length > 0 && (
          <div className="sp-table-wrap">
            <table className="table table-hover align-middle mb-0">
              <thead className="table-light">
                <tr>
                  <th>ID</th>
                  <th>Priority</th>
                  <th>Refund</th>
                  <th>Reference</th>
                  <th>Status</th>
                  <th>Created</th>
                  <th className="text-end">Actions</th>
                </tr>
              </thead>
              <tbody>
                {items.map((item) => {
                  const id = String(item.refund_exception_id)
                  const reference =
                    item.reference_type || item.booking_id
                      ? `${titleCase(item.reference_type || 'booking')} ${
                          item.reference_id || item.booking_id || ''
                        }`
                      : '-'

                  /* ── Render ───────────────────────── */
                  // Renders the user interface and passes down props
                  return (
                    <tr key={id}>
                      <td className="fw-semibold">#{id}</td>
                      <td>
                        <span className={`sp-badge priority-${item.priority || 'medium'}`}>
                          {titleCase(item.priority || 'medium')}
                        </span>
                      </td>
                      <td>
                        <div className="fw-semibold">
                          {item.title || titleCase(item.exception_type)}
                        </div>
                        <div className="small text-muted">{titleCase(item.exception_type)}</div>
                      </td>
                      <td>{reference}</td>
                      <td>
                        <span className={`sp-badge status-${item.status}`}>
                          {titleCase(item.status)}
                        </span>
                      </td>
                      <td>{formatDate(item.created_at)}</td>
                      <td className="text-end text-nowrap">
                        <div className="sp-actions">
                          <button
                            className="btn btn-sm btn-outline-success"
                            onClick={() => void openDetail(id)}
                            title="View refund log"
                          >
                            <i className="bi bi-eye" />
                          </button>
                        </div>
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {(detailLoading || detail) && (
        <Modal
          size="lg"
          onClose={() => {
            setDetail(null)
            setDetailLoading(false)
          }}
        >
          <ModalHeader title="Refund Log Detail" close={() => setDetail(null)} />
          <div className="sp-modal-body">
            {detailLoading ? (
              <div className="text-center text-muted py-4">Loading...</div>
            ) : (
              <>
                <div className="row g-3">
                  {fields.map(([label, value]) => (
                    <div className="col-md-6" key={label}>
                      <div className="small text-muted fw-semibold">{label}</div>
                      <div>{display(value)}</div>
                    </div>
                  ))}
                </div>
                <section className="mt-4 border-top pt-3">
                  <h3 className="h6">Timeline</h3>
                  {timeline.length ? (
                    <div className="list-group list-group-flush">
                      {timeline.map((entry, index) => (
                        <div
                          className="list-group-item px-0"
                          key={`${entry.created_at}-${index}`}
                        >
                          <div className="d-flex justify-content-between">
                            <strong>{titleCase(entry.action)}</strong>
                            <small className="text-muted">{formatDate(entry.created_at)}</small>
                          </div>
                          <div className="small text-muted">{entry.detail}</div>
                        </div>
                      ))}
                    </div>
                  ) : (
                    <p className="small text-muted">No audit events yet.</p>
                  )}
                </section>
              </>
            )}
          </div>
        </Modal>
      )}

    </AdminLayout>
  )
}

/* ── Sub-components & Modals ────────────────────────────────────────────── */

// Filter dropdown element for exception query toolbar
/* ── Event Handler ───────────────────────── */
// Handles the FilterSelect action, processes inputs and state
function FilterSelect({
  all,
  label,
  onChange,
  options,
  value,
}: {
  all: string
  label: string
  onChange: (value: string) => void
  options: readonly string[]
  value: string
}) {
  /* ── Render ───────────────────────── */
  // Renders the user interface and passes down props
  return (
    <div className="col-md-3 col-lg-2">
      <label className="form-label small fw-semibold">{label}</label>
      <select
        className="form-select"
        value={value}
        onChange={(event) => onChange(event.target.value)}
      >
        <option value="">{all}</option>
        {options.map((option) => (
          <option key={option} value={option}>
            {titleCase(option)}
          </option>
        ))}
      </select>
    </div>
  )
}




