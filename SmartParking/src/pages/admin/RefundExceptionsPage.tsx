import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { formatDate, requestJson, titleCase } from './adminApi'
import { AdminLayout, AdminPagination, Alert, Modal, ModalHeader } from './adminShared'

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

type ListResponse = {
  items?: ExceptionItem[]
  page?: number
  pageSize?: number
  total?: number
  totalPages?: number
  message?: string
}

type ActionState = {
  action: string
  id: string
} | null

const API = '/api/v1/admin/refund-exceptions'
const SEARCH_DEBOUNCE_MS = 300
const PAGE_SIZE_OPTIONS = [10, 25, 50]

function isAbortError(error: unknown) {
  return (
    (error instanceof DOMException && error.name === 'AbortError')
    || (error instanceof Error && error.name === 'AbortError')
  )
}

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

const PRIORITIES = ['critical', 'high', 'medium', 'low']
const STATUSES = ['pending_review', 'escalated', 'failed', 'resolved', 'rejected', 'cancelled']
const TYPES = [
  'manual_staff_request',
  'customer_dispute',
  'no_show',
  'duplicate_payment',
  'amount_mismatch',
  'gateway_timeout',
  'booking_conflict',
  'other',
]
const REQUIRED_NOTE = ['reject', 'fail', 'resolve', 'cancel', 'escalate', 'hold', 'reopen']
const CAN_NOTIFY = ['resolve', 'approve', 'reject', 'cancel']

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

// Returns formatted label string for workflow action buttons
/* ── Event Handler ───────────────────────── */
// Manages the actionLabel execution logic
const actionLabel = (action: string) => titleCase(action)

/* ── Component Definition ───────────────────────────────────────────────── */

/* ── Component Definition ───────────────────────── */
// Defines the AdminRefundExceptionsPage component, managing its local state and rendering
export default function AdminRefundExceptionsPage() {
  /* ── State Initialization ───────────────────────────────────────────────── */

  // Active filter criteria state for listing operational exceptions
  // Holds the state for filters and tracks its changes
  const [filters, setFilters] = useState<Filters>({ q: '', category: 'refund', status: '', priority: '' })
  const [debouncedSearch, setDebouncedSearch] = useState('')
  const [page, setPage] = useState(1)
  const [pageSize, setPageSize] = useState(10)
  const [total, setTotal] = useState(0)
  const [totalPages, setTotalPages] = useState(0)
  const [items, setItems] = useState<ExceptionItem[]>([])
  // Loading and error indicators for list operations
  // Holds the state for loading and tracks its changes
  const [loading, setLoading] = useState(true)
  // Holds the state for loadError and tracks its changes
  const [loadError, setLoadError] = useState('')

  // Exception creation modal and request submission states
  // Holds the state for createOpen and tracks its changes
  const [createOpen, setCreateOpen] = useState(false)
  // Holds the state for createError and tracks its changes
  const [createError, setCreateError] = useState('')
  // Holds the state for creating and tracks its changes
  const [creating, setCreating] = useState(false)

  // Exception detail modal and audit timeline states
  // Holds the state for detail and tracks its changes
  const [detail, setDetail] = useState<ExceptionDetail | null>(null)
  // Holds the state for timeline and tracks its changes
  const [timeline, setTimeline] = useState<TimelineEntry[]>([])
  // Holds the state for detailLoading and tracks its changes
  const [detailLoading, setDetailLoading] = useState(false)

  // Action modal state (action type, target exception ID, notes, notifications)
  // Holds the state for actionState and tracks its changes
  const [actionState, setActionState] = useState<ActionState>(null)
  // Holds the state for actionError and tracks its changes
  const [actionError, setActionError] = useState('')
  // Holds the state for actionNote and tracks its changes
  const [actionNote, setActionNote] = useState('')
  // Holds the state for actionBusy and tracks its changes
  const [actionBusy, setActionBusy] = useState(false)
  // Holds the state for notifyCustomer and tracks its changes
  const [notifyCustomer, setNotifyCustomer] = useState(true)
  // Holds the state for notifyEmail and tracks its changes
  const [notifyEmail, setNotifyEmail] = useState('')

  // Toast notification message state
  // Holds the state for toast and tracks its changes
  const [toast, setToast] = useState('')

  /* ── Data Fetching Hooks & Side Effects ─────────────────────────────────── */

  const load = useCallback(async (silent = false, signal?: AbortSignal) => {
    if (!silent) setLoading(true)
    setLoadError('')
    const params = new URLSearchParams()
    params.set('page', String(page))
    params.set('pageSize', String(pageSize))
    const query = debouncedSearch.trim()
    if (query) params.set('q', query)
    if (filters.status.trim()) params.set('status', filters.status.trim())
    if (filters.priority.trim()) params.set('priority', filters.priority.trim())
    if (filters.category.trim()) params.set('category', filters.category.trim())
    try {
      const data = await requestJson<ListResponse>(`${API}?${params.toString()}`, { signal })
      if (signal?.aborted) return
      const nextItems = Array.isArray(data.items) ? data.items : []
      setItems(nextItems)
      const nextTotal = typeof data.total === 'number' ? data.total : nextItems.length
      setTotal(nextTotal)
      setTotalPages(typeof data.totalPages === 'number' ? data.totalPages : 0)
      if (nextItems.length === 0 && page > 1 && nextTotal > 0) {
        setPage((current) => Math.max(1, current - 1))
      } else if (typeof data.page === 'number' && data.page !== page) {
        setPage(data.page)
      }
    } catch (error) {
      if (isAbortError(error) || signal?.aborted) return
      setLoadError(error instanceof Error ? error.message : 'Could not load refund exceptions.')
    } finally {
      if (!signal?.aborted && !silent) setLoading(false)
    }
  }, [page, pageSize, debouncedSearch, filters.status, filters.priority, filters.category])

  useEffect(() => {
    const timer = window.setTimeout(() => setDebouncedSearch(filters.q), SEARCH_DEBOUNCE_MS)
    return () => window.clearTimeout(timer)
  }, [filters.q])

  useEffect(() => {
    setPage(1)
  }, [debouncedSearch, filters.status, filters.priority, filters.category, pageSize])

  useEffect(() => {
    const controller = new AbortController()
    void load(false, controller.signal)
    return () => controller.abort()
  }, [load])

  // Automatically clears toast message after 3.5 seconds
  /* ── Effect Hook ───────────────────────── */
  // Triggers on dependency changes to perform component side effects
  useEffect(() => {
    if (!toast) return
    const timer = window.setTimeout(() => setToast(''), 3500)
    /* ── Render ───────────────────────── */
    // Renders the user interface and passes down props
    return () => window.clearTimeout(timer)
  }, [toast])

  /* ── Helper Functions & Event Handlers ──────────────────────────────────── */

  // Creates a new operational exception item via backend API
  /* ── Event Handler ───────────────────────── */
  // Handles the createException action, processes inputs and state
  async function createException(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setCreateError('')
    const form = event.currentTarget
    const values = Object.fromEntries(new FormData(form).entries()) as Record<
      string,
      string
    >
    if (!values.booking_id.trim()) {
      setCreateError('Booking ID is required to create a refund exception.')
      return
    }
    setCreating(true)
    try {
      await requestJson(API, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ ...values, status: 'pending_review' }),
      })
      form.reset()
      setCreateOpen(false)
      await load()
      setToast('Refund exception created successfully.')
    } catch (error) {
      setCreateError(error instanceof Error ? error.message : 'Could not create exception.')
    } finally {
      setCreating(false)
    }
  }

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

  // Initializes action execution state for updating, resolving, or fining exceptions
  /* ── Event Handler ───────────────────────── */
  // Handles the openAction action, processes inputs and state
  async function openAction(id: string, action: string) {
    setActionState({ id, action })
    setActionError('')
    setActionNote('')
    setNotifyCustomer(CAN_NOTIFY.includes(action))
    setNotifyEmail('')

    if (!CAN_NOTIFY.includes(action)) return
    try {
      const data = await requestJson<{ item: ExceptionDetail }>(`${API}/${id}`)
      setNotifyEmail(data.item?.customer_email || '')

    } catch {
      /* Optional customer/booking info fetch failure */
    }
  }

  // Submits state transition or penalty action to exception management API
  /* ── Event Handler ───────────────────────── */
  // Handles the submitAction action, processes inputs and state
  async function submitAction(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!actionState) return
    setActionError('')

    let note = actionNote.trim()
    if (REQUIRED_NOTE.includes(actionState.action) && !note) {
      setActionError('A note or reason is required.')
      return
    }

    const canNotify = CAN_NOTIFY.includes(actionState.action)
    if (canNotify && notifyCustomer && !/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(notifyEmail.trim())) {
      setActionError('Enter a valid customer email address or turn off the email option.')
      return
    }

    setActionBusy(true)
    try {
      const data = await requestJson<{
        emailRequested?: boolean
        emailSent?: boolean
        message?: string
      }>(`${API}/${actionState.id}/${actionState.action}`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          note,
          notifyCustomer: canNotify && notifyCustomer,
          notifyEmail: notifyEmail.trim(),
        }),
      })
      const email = data.emailRequested
        ? data.emailSent
          ? ' Customer email sent.'
          : ' Update saved, but email could not be sent.'
        : ''
      setToast(`${data.message || 'Exception updated.'}${email}`)
      setActionState(null)
      setDetail(null)
      await load()
    } catch (error) {
      setActionError(error instanceof Error ? error.message : 'Could not update exception.')
    } finally {
      setActionBusy(false)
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
          <h1>Refund Exceptions</h1>
          <p>Review and resolve refund requests from cancellations and payment disputes.</p>
        </div>
        <button type="button" className="btn sp-btn-teal" onClick={() => setCreateOpen(true)}>
          <i className="bi bi-plus-lg me-1" />
          New Refund Exception
        </button>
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
              onClick={() => void load()}
            >
              <i className="bi bi-arrow-clockwise me-1" />
              Reload
            </button>
          </div>
        </div>
      </section>

      <section className="sp-panel overflow-visible">
        {loadError && !loading && (
          <div className="sp-empty-state text-danger">{loadError}</div>
        )}
        {loading && items.length === 0 && !loadError && (
          <div className="sp-empty-state">Loading refund exceptions...</div>
        )}
        {(!loading || items.length > 0) && !loadError && items.length === 0 && (
          <>
            <div className="sp-empty-state">No refund exceptions found.</div>
            <div className="px-4 py-3 border-top">
              <AdminPagination
                page={page}
                pageSize={pageSize}
                total={total}
                totalPages={totalPages}
                pageSizeOptions={PAGE_SIZE_OPTIONS}
                summaryLabel="exceptions"
                onPageChange={setPage}
                onPageSizeChange={setPageSize}
              />
            </div>
          </>
        )}
        {items.length > 0 && !loadError && (
          <>
          <div className="sp-table-wrap position-relative">
            {loading && (
              <div className="sp-customer-table-overlay" aria-hidden="true">
                <div className="spinner-border spinner-border-sm text-primary" role="status"></div>
              </div>
            )}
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
                  const actions = ACTIONS[item.status] || []
                  const canResolve = !['resolved', 'rejected', 'cancelled'].includes(item.status)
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
                          >
                            <i className="bi bi-eye" />
                          </button>
                          {canResolve && (
                            <button
                              className="btn btn-sm btn-success"
                              onClick={() => void openAction(id, 'resolve')}
                            >
                              Resolve
                            </button>
                          )}
                          {actions.length > 0 && (
                            <details className="sp-action-menu">
                              <summary>Handle</summary>
                              <div>
                                {actions.map((action) => (
                                  <button
                                    type="button"
                                    key={action}
                                    onClick={() => void openAction(id, action)}
                                  >
                                    {actionLabel(action)}
                                  </button>
                                ))}
                              </div>
                            </details>
                          )}
                        </div>
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
          <div className="px-4 py-3 border-top">
            <AdminPagination
              page={page}
              pageSize={pageSize}
              total={total}
              totalPages={totalPages}
              pageSizeOptions={PAGE_SIZE_OPTIONS}
              summaryLabel="exceptions"
              onPageChange={setPage}
              onPageSizeChange={setPageSize}
            />
          </div>
          </>
        )}
      </section>

      {createOpen && (
        <CreateModal
          close={() => setCreateOpen(false)}
          error={createError}
          busy={creating}
          submit={createException}
        />
      )}

      {(detailLoading || detail) && (
        <Modal
          size="lg"
          onClose={() => {
            setDetail(null)
            setDetailLoading(false)
          }}
        >
          <ModalHeader title="Refund Exception Detail" close={() => setDetail(null)} />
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

      {actionState && (
        <Modal onClose={() => setActionState(null)}>
          <form onSubmit={submitAction}>
            <ModalHeader
              title={`${actionLabel(actionState.action)} Refund #${actionState.id}`}
              close={() => setActionState(null)}
            />
            <div className="sp-modal-body">
              <Alert message={actionError} />
              <p className="text-muted">Confirm that you want to {actionState.action} this refund exception.</p>
              <label className="form-label">Note / reason</label>
              <textarea
                className="form-control"
                rows={4}
                maxLength={1000}
                required={REQUIRED_NOTE.includes(actionState.action)}
                value={actionNote}
                onChange={(event) => setActionNote(event.target.value)}
              />
              <div className="form-text">
                {REQUIRED_NOTE.includes(actionState.action)
                  ? 'A note or reason is required.'
                  : 'Optional note for the audit trail.'}
              </div>

              {CAN_NOTIFY.includes(actionState.action) && (
                <NotifyBox
                  checked={notifyCustomer}
                  setChecked={setNotifyCustomer}
                  email={notifyEmail}
                  setEmail={setNotifyEmail}
                />
              )}

            </div>
            <div className="sp-modal-footer">
              <button
                type="button"
                className="btn btn-outline-secondary"
                onClick={() => setActionState(null)}
              >
                Cancel
              </button>
              <button type="submit" className="btn sp-btn-teal" disabled={actionBusy}>
                {actionBusy ? 'Saving...' : 'Confirm'}
              </button>
            </div>
          </form>
        </Modal>
      )}

      {toast && (
        <div className="sp-toast" role="status">
          {toast}
        </div>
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

// Select dropdown input component wrapper
/* ── Event Handler ───────────────────────── */
// Handles the SelectField action, processes inputs and state
function SelectField({
  label,
  name,
  options,
  value,
}: {
  label: string
  name: string
  options: readonly string[]
  value: string
}) {
  /* ── Render ───────────────────────── */
  // Renders the user interface and passes down props
  return (
    <div className="col-md-6">
      <label className="form-label">{label}</label>
      <select name={name} className="form-select" defaultValue={value}>
        {options.map((option) => (
          <option key={option} value={option}>
            {titleCase(option)}
          </option>
        ))}
      </select>
    </div>
  )
}

// Modal dialog component for manual operational exception creation
/* ── Event Handler ───────────────────────── */
// Handles the CreateModal action, processes inputs and state
function CreateModal({
  busy,
  close,
  error,
  submit,
}: {
  busy: boolean
  close: () => void
  error: string
  submit: (event: FormEvent<HTMLFormElement>) => void
}) {
  /* ── Render ───────────────────────── */
  // Renders the user interface and passes down props
  return (
    <Modal size="lg" onClose={close}>
      <form onSubmit={submit}>
        <ModalHeader title="Create Refund Exception" close={close} />
        <div className="sp-modal-body">
          <Alert message={error} />
          <div className="row g-3 mt-0">
            <input type="hidden" name="exception_category" value="refund" />
            <SelectField
              name="priority"
              label="Priority *"
              options={['medium', 'low', 'high', 'critical']}
              value="medium"
            />
            <div className="col-12">
              <label className="form-label">Title *</label>
              <input name="title" className="form-control" maxLength={150} required />
            </div>
            <SelectField
              name="exception_type"
              label="Type *"
              options={TYPES}
              value="manual_staff_request"
            />
            <div className="col-md-6">
              <label className="form-label">Booking ID *</label>
              <input name="booking_id" className="form-control" inputMode="numeric" required />
            </div>
            <div className="col-md-6">
              <label className="form-label">Reference type</label>
              <input name="reference_type" className="form-control" maxLength={50} />
            </div>
            <div className="col-md-6">
              <label className="form-label">Reference ID</label>
              <input name="reference_id" className="form-control" maxLength={100} />
            </div>
            <div className="col-12">
              <label className="form-label">Description *</label>
              <textarea
                name="description"
                className="form-control"
                rows={4}
                maxLength={1000}
                required
              />
            </div>
          </div>
        </div>
        <div className="sp-modal-footer">
          <button type="button" className="btn btn-outline-secondary" onClick={close}>
            Cancel
          </button>
          <button type="submit" className="btn sp-btn-teal" disabled={busy}>
            {busy ? 'Creating...' : 'Create Refund Exception'}
          </button>
        </div>
      </form>
    </Modal>
  )
}

// Checkbox and email field box for triggering customer email notifications
/* ── Event Handler ───────────────────────── */
// Handles the NotifyBox action, processes inputs and state
function NotifyBox({
  checked,
  email,
  setChecked,
  setEmail,
}: {
  checked: boolean
  email: string
  setChecked: (value: boolean) => void
  setEmail: (value: string) => void
}) {
  /* ── Render ───────────────────────── */
  // Renders the user interface and passes down props
  return (
    <div className="border rounded p-3 mt-3">
      <div className="form-check">
        <input
          id="notify"
          className="form-check-input"
          type="checkbox"
          checked={checked}
          onChange={(event) => setChecked(event.target.checked)}
        />
        <label className="form-check-label fw-semibold" htmlFor="notify">
          Send email to customer
        </label>
      </div>
      <label className="form-label small mt-2">Customer email</label>
      <input
        className="form-control form-control-sm"
        type="email"
        value={email}
        disabled={!checked}
        onChange={(event) => setEmail(event.target.value)}
      />
    </div>
  )
}


