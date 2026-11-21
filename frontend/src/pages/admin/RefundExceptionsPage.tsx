import { useCallback, useEffect, useState } from 'react'
import { formatDate, requestJson } from './adminApi'
import { ENDPOINTS } from '../../api/endpoints'
import { AdminPagination, Modal, ModalHeader, ThSort, useTableSort } from './adminShared'

/* ── Types & Constants ──────────────────────────────────────────────────── */

type ExceptionItem = {
  booking_id?: number | string
  created_at?: string
  customer_email?: string
  customer_name?: string
  exception_category?: string
  exception_type?: string
  license_plate?: string
  original_amount?: number | string
  refund_amount?: number | string
  refund_exception_id: number | string
  refund_percent?: number | string
  refund_status?: string
  status: string
  title?: string
}

type ExceptionDetail = ExceptionItem & {
  [key: string]: unknown
}

type Filters = {
  category: string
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

const API = ENDPOINTS.refundExceptions.root
const SEARCH_DEBOUNCE_MS = 300
const PAGE_SIZE_OPTIONS = [10, 25, 50]

function isAbortError(error: unknown) {
  return (
    (error instanceof DOMException && error.name === 'AbortError')
    || (error instanceof Error && error.name === 'AbortError')
  )
}

const STATUSES = [
  { value: 'refunded', label: 'Refunded' },
  { value: 'auto_canceled', label: 'Auto-Canceled' },
]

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

// Resolves the refund percentage for a log entry, using the server-computed
// value and falling back to the original/refund amounts.
const refundPercent = (item: ExceptionItem) => {
  const supplied = item.refund_percent
  if (supplied !== undefined && supplied !== null && supplied !== '') {
    const parsed = Number(supplied)
    if (Number.isFinite(parsed)) return Math.max(0, Math.min(100, Math.round(parsed)))
  }
  const original = Number(item.original_amount)
  const refund = Number(item.refund_amount)
  if (!Number.isFinite(original) || original <= 0 || !Number.isFinite(refund)) return 0
  return Math.max(0, Math.min(100, Math.round((refund / original) * 100)))
}

// Maps a log entry to one of the two refund log statuses.
const refundStatusInfo = (item: ExceptionItem) => {
  const refunded =
    item.refund_status === 'refunded' ||
    (item.refund_status !== 'auto_canceled' && item.exception_type === 'customer_cancellation')
  return refunded
    ? {
        value: 'refunded',
        label: 'Refunded',
        description: 'Customer refunded before arrival time',
        className: 'status-refunded',
      }
    : {
        value: 'auto_canceled',
        label: 'Auto-Canceled',
        description: 'Customer did not cancel before arrival or check-in time',
        className: 'status-auto_canceled',
      }
}

/* ── Component Definition ───────────────────────────────────────────────── */

/* ── Component Definition ───────────────────────── */
// Defines the AdminRefundExceptionsPage component, managing its local state and rendering
export default function AdminRefundExceptionsPage() {
  /* ── State Initialization ───────────────────────────────────────────────── */

  // Active filter criteria state for listing operational exceptions
  // Holds the state for filters and tracks its changes
  const [filters, setFilters] = useState<Filters>({ q: '', category: 'refund', status: '' })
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

  // Exception detail modal state
  // Holds the state for detail and tracks its changes
  const [detail, setDetail] = useState<ExceptionDetail | null>(null)
  // Holds the state for detailLoading and tracks its changes
  const [detailLoading, setDetailLoading] = useState(false)

  /* ── Data Fetching Hooks & Side Effects ─────────────────────────────────── */

  const load = useCallback(async (silent = false, signal?: AbortSignal) => {
    if (!silent) setLoading(true)
    setLoadError('')
    const params = new URLSearchParams()
    params.set('page', String(page))
    params.set('pageSize', String(pageSize))
    const query = debouncedSearch.trim()
    if (query) params.set('q', query)
    if (filters.category.trim()) params.set('category', filters.category.trim())
    if (filters.status) {
      // Display statuses map onto the stored exception types.
      params.set('type', filters.status === 'refunded' ? 'customer_cancellation' : 'auto_cancelled')
    }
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
      setLoadError(error instanceof Error ? error.message : 'Could not load refund logs.')
    } finally {
      if (!signal?.aborted && !silent) setLoading(false)
    }
  }, [page, pageSize, debouncedSearch, filters.status, filters.category])

  useEffect(() => {
    const timer = window.setTimeout(() => setDebouncedSearch(filters.q), SEARCH_DEBOUNCE_MS)
    return () => window.clearTimeout(timer)
  }, [filters.q])

  useEffect(() => {
    setPage(1)
  }, [debouncedSearch, filters.status, filters.category, pageSize])

  useEffect(() => {
    const controller = new AbortController()
    void load(false, controller.signal)
    return () => controller.abort()
  }, [load])

  /* ── Helper Functions & Event Handlers ──────────────────────────────────── */

  // Opens detailed exception view with complete audit trail timeline
  /* ── Event Handler ───────────────────────── */
  // Handles the openDetail action, processes inputs and state
  async function openDetail(id: string) {
    setDetail(null)
    setDetailLoading(true)
    try {
      const data = await requestJson<{ item: ExceptionDetail }>(`${API}/${id}`)
      setDetail(data.item)
    } catch (error) {
      setLoadError(error instanceof Error ? error.message : 'Could not load exception detail.')
    } finally {
      setDetailLoading(false)
    }
  }

  // Key-value attributes mapping for rendering detail modal
  const detailStatus = detail ? refundStatusInfo(detail) : null
  const fields: [string, unknown][] = detail
    ? [
        ['Title', detail.title || `Refund of booking #${detail.booking_id ?? '-'}`],
        ['Status', detailStatus ? `${detailStatus.label} (${detailStatus.description})` : detail.status],
        ['Booking ID', detail.booking_id],
        ['Customer Name', detail.customer_name],
        ['Customer Email', detail.customer_email],
        ['Plate', detail.license_plate],
        ['Original Amount', money(detail.original_amount)],
        ['Refund Amount', money(detail.refund_amount)],
        ['Refund Percent', `${refundPercent(detail)}%`],
        ['Created Date', formatDate(detail.created_at)],
      ]
    : []

  const { sortedItems, sortKey, sortDir, handleSort } = useTableSort(items, 'created_at', 'desc')

  /* ── Render ─────────────────────────────────────────────────────────────── */

  /* ── Render ───────────────────────── */
  // Renders the user interface and passes down props
  return (
    <>
      <header className="sp-page-header">
        <div>
          <h1>Refund Logs</h1>
          <p>Log of customers who refunded their booking paid with VNPay online payment.</p>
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
              placeholder="Title, booking, customer, plate"
            />
          </div>
          <FilterSelect
            label="Status"
            value={filters.status}
            options={STATUSES}
            all="All statuses"
            onChange={(status) => setFilters((value) => ({ ...value, status }))}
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
          <div className="sp-empty-state">Loading refund logs...</div>
        )}
        {(!loading || items.length > 0) && !loadError && items.length === 0 && (
          <>
            <div className="sp-empty-state">No refund logs found.</div>
            <div className="px-4 py-3 border-top">
              <AdminPagination
                page={page}
                pageSize={pageSize}
                total={total}
                totalPages={totalPages}
                pageSizeOptions={PAGE_SIZE_OPTIONS}
                summaryLabel="logs"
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
                  <ThSort label="ID" sortKey="refund_exception_id" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} style={{ width: '80px' }} />
                  <ThSort label="Customer" sortKey="customer_name" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} />
                  <ThSort label="Refund Target" sortKey="booking_id" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} />
                  <ThSort label="Status" sortKey="status" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} />
                  <ThSort label="Amount Refund" sortKey="refund_amount" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} />
                  <ThSort label="Created" sortKey="created_at" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} />
                  <th className="text-end">View Details</th>
                </tr>
              </thead>
              <tbody>
                {sortedItems.map((item) => {
                  const id = String(item.refund_exception_id)
                  const statusInfo = refundStatusInfo(item)

                  /* ── Render ───────────────────────── */
                  // Renders the user interface and passes down props
                  return (
                    <tr key={id}>
                      <td className="fw-semibold">#{id}</td>
                      <td>
                        <div className="fw-semibold">{display(item.customer_name)}</div>
                        <div className="small text-muted">{display(item.customer_email)}</div>
                      </td>
                      <td>
                        <div className="fw-semibold">Refund of booking #{item.booking_id ?? '-'}</div>
                      </td>
                      <td>
                        <span className={`sp-badge ${statusInfo.className}`}>{statusInfo.label}</span>
                        <div className="small text-muted">{statusInfo.description}</div>
                      </td>
                      <td>
                        <div className="fw-semibold">
                          {money(item.refund_amount)}
                          <span className="text-muted fw-normal"> ({refundPercent(item)}%)</span>
                        </div>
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
          <div className="px-4 py-3 border-top">
            <AdminPagination
              page={page}
              pageSize={pageSize}
              total={total}
              totalPages={totalPages}
              pageSizeOptions={PAGE_SIZE_OPTIONS}
              summaryLabel="logs"
              onPageChange={setPage}
              onPageSizeChange={setPageSize}
            />
          </div>
          </>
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
              <div className="row g-3">
                {fields.map(([label, value]) => (
                  <div className="col-md-6" key={label}>
                    <div className="small text-muted fw-semibold">{label}</div>
                    <div>{display(value)}</div>
                  </div>
                ))}
              </div>
            )}
          </div>
          <div className="sp-modal-footer">
            <button
              type="button"
              className="btn sp-btn-teal"
              onClick={() => setDetail(null)}
            >
              Close
            </button>
          </div>
        </Modal>
      )}

    </>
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
  options: readonly { label: string; value: string }[]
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
          <option key={option.value} value={option.value}>
            {option.label}
          </option>
        ))}
      </select>
    </div>
  )
}
