import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { useAuth } from '../../hooks/useAuth'
import { formatDate, requestJson, titleCase } from './adminApi'
import { ENDPOINTS } from '../../api/endpoints'
import { AdminPagination, Alert, Modal, ModalHeader, ThSort, useTableSort } from './adminShared'
import { Button } from '../../components/reusable'

/* ── Types & Constants ──────────────────────────────────────────────────── */

type CustomerSummary = {
  customerId: number
  name: string
  email: string
  status: string
  failedLoginAttempts: number
  accountLockoutTime: string
  createdAt: string
}

type CustomerDetail = CustomerSummary & {
  identityCard: string
  address: string
}

type AlertState = {
  message: string
  type: 'danger' | 'success'
}

const CUSTOMERS_API = ENDPOINTS.customers.root
const CUSTOMER_PAGE_SIZE_OPTIONS = [10, 25, 50]
const SEARCH_DEBOUNCE_MS = 300

type CustomerListResponse = {
  success: boolean
  customers: CustomerSummary[]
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

/**
 * CustomerManagementPage — Administrative interface for managing registered customer
 * accounts, auditing individual reservation/pass history, adjusting account operational
 * status (active/suspended), and executing security blacklisting interventions.
 */
export default function CustomerManagementPage() {
  const { role } = useAuth()
  const normalizedRole = (role || '').toLowerCase()
  const canManage = normalizedRole === 'manager' || normalizedRole === 'admin'
  const [customers, setCustomers] = useState<CustomerSummary[]>([])
  const [search, setSearch] = useState('')
  const [debouncedSearch, setDebouncedSearch] = useState('')
  const [statusFilter, setStatusFilter] = useState('all')
  const [startDateFilter, setStartDateFilter] = useState('')
  const [endDateFilter, setEndDateFilter] = useState('')
  const [showAdvanced, setShowAdvanced] = useState(false)
  const [page, setPage] = useState(1)
  const [pageSize, setPageSize] = useState(10)
  const [total, setTotal] = useState(0)
  const [totalPages, setTotalPages] = useState(0)
  const [loading, setLoading] = useState(true)
  const [alert, setAlert] = useState<AlertState>({ message: '', type: 'success' })

  // Modal inspection state
  const [detailModalOpen, setDetailModalOpen] = useState(false)
  const [selectedCustomer, setSelectedCustomer] = useState<CustomerDetail | null>(null)
  const [detailLoading, setDetailLoading] = useState(false)

  const { sortedItems: sortedCustomers, sortKey: custSortKey, sortDir: custSortDir, handleSort: handleCustSort, resetSort: resetCustSort } = useTableSort(
    customers,
    'createdAt',
    'desc'
  )
  const [actionLoading, setActionLoading] = useState(false)

  // Blacklist modal state
  const [blacklistModalOpen, setBlacklistModalOpen] = useState(false)
  const [blacklistCustomerId, setBlacklistCustomerId] = useState<number | null>(null)
  const [blacklistCustomerName, setBlacklistCustomerName] = useState('')
  const [blacklistValue, setBlacklistValue] = useState('')
  const [blacklistReason, setBlacklistReason] = useState('')

  const showAlert = useCallback(
    (message: string, type: AlertState['type']) => setAlert({ message, type }),
    []
  )

  useEffect(() => {
    if (!alert.message) return
    const timer = window.setTimeout(() => setAlert((val) => ({ ...val, message: '' })), 4000)
    return () => window.clearTimeout(timer)
  }, [alert.message])

  const loadCustomers = useCallback(async (silent = false, signal?: AbortSignal) => {
    if (!silent) setLoading(true)
    try {
      const params = new URLSearchParams()
      params.set('page', String(page))
      params.set('pageSize', String(pageSize))
      const query = debouncedSearch.trim()
      if (query) params.set('q', query)
      if (statusFilter && statusFilter !== 'all') params.set('status', statusFilter)
      if (startDateFilter) params.set('startDate', startDateFilter)
      if (endDateFilter) params.set('endDate', endDateFilter)

      const res = await requestJson<CustomerListResponse>(`${CUSTOMERS_API}?${params.toString()}`, { signal })
      if (signal?.aborted) return
      if (res.success && Array.isArray(res.customers)) {
        setCustomers(res.customers)
        const nextTotal = typeof res.total === 'number' ? res.total : res.customers.length
        setTotal(nextTotal)
        setTotalPages(typeof res.totalPages === 'number' ? res.totalPages : 0)
        if (res.customers.length === 0 && page > 1 && nextTotal > 0) {
          setPage((current) => Math.max(1, current - 1))
        } else if (typeof res.page === 'number' && res.page !== page) {
          setPage(res.page)
        }
      } else {
        throw new Error(res.message || 'Unable to fetch customer repository.')
      }
    } catch (error) {
      if (isAbortError(error) || signal?.aborted) return
      showAlert(error instanceof Error ? error.message : 'Error loading customers.', 'danger')
    } finally {
      if (!signal?.aborted && !silent) setLoading(false)
    }
  }, [page, pageSize, debouncedSearch, statusFilter, startDateFilter, endDateFilter, showAlert])

  useEffect(() => {
    const timer = window.setTimeout(() => setDebouncedSearch(search), SEARCH_DEBOUNCE_MS)
    return () => window.clearTimeout(timer)
  }, [search])

  useEffect(() => {
    setPage(1)
  }, [debouncedSearch, statusFilter, startDateFilter, endDateFilter, pageSize])

  useEffect(() => {
    const controller = new AbortController()
    void loadCustomers(false, controller.signal)
    return () => controller.abort()
  }, [loadCustomers])

  const openDetailModal = async (customerId: number) => {
    setDetailLoading(true)
    setDetailModalOpen(true)
    setSelectedCustomer(null)
    try {
      const res = await requestJson<{ success: boolean; customer: CustomerDetail; message?: string }>(ENDPOINTS.customers.byId(customerId))
      if (res.success && res.customer) {
        setSelectedCustomer(res.customer)
      } else {
        throw new Error(res.message || 'Could not load customer details.')
      }
    } catch (error) {
      showAlert(error instanceof Error ? error.message : 'Error loading customer history.', 'danger')
      setDetailModalOpen(false)
    } finally {
      setDetailLoading(false)
    }
  }

  const handleStatusChange = async (customerId: number, newStatus: string) => {
    if (!window.confirm(`Are you certain you wish to transition this account status to "${newStatus.toUpperCase()}"?`)) {
      return
    }
    setActionLoading(true)
    try {
      const payload = new URLSearchParams()
      payload.append('status', newStatus)

      const res = await requestJson<{ success: boolean; message?: string }>(ENDPOINTS.customers.status(customerId), {
        method: 'PUT',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: payload.toString(),
      })
      if (res.success) {
        showAlert(`Customer status successfully updated to ${newStatus}.`, 'success')
        void loadCustomers(true)
        if (selectedCustomer && selectedCustomer.customerId === customerId) {
          setSelectedCustomer({ ...selectedCustomer, status: newStatus })
        }
      } else {
        throw new Error(res.message || 'Status modification rejected.')
      }
    } catch (error) {
      showAlert(error instanceof Error ? error.message : 'Failed to modify account status.', 'danger')
    } finally {
      setActionLoading(false)
    }
  }

  const handleBlacklistSubmit = async (e: FormEvent) => {
    e.preventDefault()
    const cleanValue = blacklistValue.trim()
    const cleanReason = blacklistReason.trim()
    if (!cleanValue || !cleanReason || (blacklistCustomerId == null && !blacklistCustomerName.trim())) {
      showAlert('Please enter all required customer and justification details.', 'danger')
      return
    }
    setActionLoading(true)
    try {
      let res: { success: boolean; message?: string }
      if (blacklistCustomerId != null) {
        const payload = new URLSearchParams()
        payload.append('reason', cleanReason)
        res = await requestJson<{ success: boolean; message?: string }>(
          ENDPOINTS.customers.blacklist(blacklistCustomerId),
          {
            method: 'POST',
            headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
            body: payload.toString(),
          },
        )
      } else {
        const payload = new URLSearchParams()
        payload.append('customerName', blacklistCustomerName.trim())
        if (cleanValue.includes('@')) {
          payload.append('email', cleanValue.toLowerCase())
        } else {
          payload.append('licensePlate', cleanValue.toUpperCase())
        }
        payload.append('reason', cleanReason)
        res = await requestJson<{ success: boolean; message?: string }>(ENDPOINTS.blacklist.root, {
          method: 'POST',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: payload.toString(),
        })
      }
      if (res.success) {
        showAlert(`Target "${blacklistValue}" has been added to the security blacklist.`, 'success')
        setBlacklistModalOpen(false)
        setBlacklistCustomerId(null)
        setBlacklistCustomerName('')
        setBlacklistValue('')
        setBlacklistReason('')
        void loadCustomers(true)
      } else {
        throw new Error(res.message || 'Blacklist operation failed.')
      }
    } catch (error) {
      showAlert(error instanceof Error ? error.message : 'Error applying security blacklist.', 'danger')
    } finally {
      setActionLoading(false)
    }
  }

  const hasActiveAdvancedFilters = Boolean(startDateFilter || endDateFilter)
  const isAdvancedOpen = showAdvanced || hasActiveAdvancedFilters

  const getStatusBadge = (status: string, lockoutTime?: string | null, failedAttempts?: number) => {
    const s = (status || '').toLowerCase()
    const isLocked = Boolean(lockoutTime && lockoutTime !== 'No lockout incidents') || Boolean(failedAttempts && failedAttempts >= 5)

    return (
      <div className="d-inline-flex flex-column align-items-center gap-1">
        {s === 'active' && <span className="badge bg-success bg-opacity-10 text-success px-3 py-2 border border-success border-opacity-25 rounded-pill">Active</span>}
        {(s === 'suspended' || s === 'inactive') && <span className="badge bg-warning bg-opacity-10 text-warning px-3 py-2 border border-warning border-opacity-25 rounded-pill">Suspended</span>}
        {(s === 'blacklisted' || s === 'locked') && <span className="badge bg-danger bg-opacity-10 text-danger px-3 py-2 border border-danger border-opacity-25 rounded-pill">Blacklisted</span>}
        {!['active', 'suspended', 'inactive', 'blacklisted', 'locked'].includes(s) && (
          <span className="badge bg-secondary px-3 py-2 rounded-pill">{titleCase(status)}</span>
        )}
        {isLocked && s !== 'blacklisted' && (
          <span className="badge bg-danger bg-opacity-75 text-white px-2 py-1 rounded-pill" style={{ fontSize: '0.68rem' }} title="Account temporarily locked due to failed authentication attempts">
            <i className="bi bi-lock-fill me-1"></i>Auth Locked
          </span>
        )}
      </div>
    )
  }

  const blacklistAction = canManage ? (
    <Button
      variant="outline-danger"
      size="sm"
      onClick={() => {
        setBlacklistCustomerId(null)
        setBlacklistCustomerName('')
        setBlacklistValue('')
        setBlacklistReason('')
        setBlacklistModalOpen(true)
      }}
      className="d-flex align-items-center gap-2 fw-semibold px-3 py-2 rounded-pill shadow-sm"
      aria-label="Add entry to security blacklist"
      icon="bi-person-fill-slash"
    >
      <span>Security Blacklist Entry</span>
    </Button>
  ) : null

  return (
    <>
      <div className="admin-page-header mb-4">
        <div className="d-flex flex-column flex-md-row align-items-md-center justify-content-between gap-3 sp-account-safe-header">
          <div>
            <h1 className="h3 fw-bold mb-1">Customer Accounts Management</h1>
            <p className="text-secondary small mb-0">
              Audit registered customer profiles and manage security authorizations.
            </p>
          </div>
          {blacklistAction}
        </div>
      </div>

      {alert.message && (
        <div className="mb-4">
          <Alert message={alert.message} type={alert.type} />
        </div>
      )}

      <div className="card shadow-sm border-0 rounded-3 mb-4">
          <div className="card-header bg-transparent border-bottom p-3">
            <div className="row g-3 align-items-center">
              <div className="col-12 col-md-6 col-lg-5">
                <div className="input-group">
                  <span className="input-group-text bg-transparent border-end-0 text-secondary">
                    <i className="bi bi-search"></i>
                  </span>
                  <input
                    type="text"
                    className="form-control border-start-0 ps-0"
                    placeholder="Search by customer name or email address..."
                    value={search}
                    onChange={(e) => setSearch(e.target.value)}
                  />
                  <Button
                    variant={isAdvancedOpen ? 'secondary' : 'outline-secondary'}
                    className={isAdvancedOpen ? 'text-white' : ''}
                    onClick={() => setShowAdvanced(!isAdvancedOpen)}
                    icon="bi-funnel-fill"
                    iconClassName="me-1"
                  >
                    Filters
                  </Button>
                </div>
              </div>
              <div className="col-12 col-md-6 col-lg-4">
                <div className="d-flex align-items-center gap-2">
                  <label htmlFor="statusFilter" className="small fw-semibold text-nowrap text-secondary">
                    Filter Status:
                  </label>
                  <select
                    id="statusFilter"
                    className="form-select form-select-sm border-secondary border-opacity-25"
                    value={statusFilter}
                    onChange={(e) => setStatusFilter(e.target.value)}
                  >
                    <option value="all">All Statuses</option>
                    <option value="active">Active Accounts</option>
                    <option value="suspended">Suspended Accounts</option>
                    <option value="blacklisted">Blacklisted Accounts</option>
                  </select>
                </div>
              </div>
              <div className="col-12 col-lg-3 text-end">
                <Button
                  variant="outline-secondary"
                  size="sm"
                  onClick={() => void loadCustomers(true)}
                  disabled={loading}
                  className="rounded-pill px-3 d-inline-flex align-items-center gap-2"
                  icon="bi-arrow-clockwise"
                  iconClassName={loading ? 'spin' : ''}
                >
                  <span>Refresh Grid</span>
                </Button>
              </div>
            </div>
            {isAdvancedOpen && (
              <div className="row g-3 p-3 bg-light border-top animate__animated animate__fadeIn">
                <div className="col-12 col-md-5">
                  <label className="form-label small fw-semibold text-secondary mb-1">CREATED AT</label>
                  <div className="d-flex align-items-center gap-1">
                    <input
                      type="date"
                      className="form-control form-control-sm"
                      value={startDateFilter}
                      onChange={e => setStartDateFilter(e.target.value)}
                      title="Customer registration start date"
                    />
                    <span className="text-muted small fw-bold px-1" style={{ fontSize: '0.75rem' }}>→</span>
                    <input
                      type="date"
                      className="form-control form-control-sm"
                      value={endDateFilter}
                      onChange={e => setEndDateFilter(e.target.value)}
                      title="Customer registration end date"
                    />
                  </div>
                </div>
                <div className="col-12 text-end">
                  <Button
                    variant="link"
                    size="sm"
                    className="text-decoration-none text-secondary"
                    onClick={() => {
                      setStartDateFilter('')
                      setEndDateFilter('')
                      resetCustSort('createdAt', 'desc')
                    }}
                  >
                    Reset Filters
                  </Button>
                </div>
              </div>
            )}
          </div>

          <div className="card-body p-0">
            <div className="table-responsive position-relative">
              {loading && customers.length > 0 && (
                <div className="sp-customer-table-overlay" aria-hidden="true">
                  <div className="spinner-border spinner-border-sm text-primary" role="status"></div>
                </div>
              )}
              <table className="table table-hover align-middle mb-0">
                <thead className="bg-light text-secondary small text-uppercase">
                  <tr>
                    <ThSort label="Customer Details" sortKey="name" currentSortKey={custSortKey} currentSortDir={custSortDir} onSort={handleCustSort} className="py-3 ps-4" />
                    <ThSort label="Contact Information" sortKey="email" currentSortKey={custSortKey} currentSortDir={custSortDir} onSort={handleCustSort} className="py-3" />
                    <ThSort label="Account Status" sortKey="status" currentSortKey={custSortKey} currentSortDir={custSortDir} onSort={handleCustSort} className="py-3" align="center" />
                    <ThSort label="Joined Date" sortKey="createdAt" currentSortKey={custSortKey} currentSortDir={custSortDir} onSort={handleCustSort} className="py-3" />
                    <th className="py-3 text-end pe-4">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {loading && customers.length === 0 ? (
                    <tr>
                      <td colSpan={5} className="text-center py-5">
                        <div className="spinner-border text-primary me-2" role="status"></div>
                        <span className="text-secondary">Loading customer accounts repository...</span>
                      </td>
                    </tr>
                  ) : sortedCustomers.length === 0 ? (
                    <tr>
                      <td colSpan={5} className="text-center py-5 text-secondary">
                        <i className="bi bi-person-x fs-1 d-block mb-2 text-muted"></i>
                        <span>No customer records matching your filter selection were found.</span>
                      </td>
                    </tr>
                  ) : (
                    sortedCustomers.map((c) => (
                      <tr key={c.customerId} style={{ cursor: 'pointer' }} onClick={() => openDetailModal(c.customerId)}>
                        <td className="ps-4 py-3">
                          <div className="d-flex align-items-center gap-3">
                            <div
                              className="d-flex align-items-center justify-content-center bg-primary bg-opacity-10 text-primary fw-bold rounded-circle flex-shrink-0"
                              style={{ width: '42px', height: '42px' }}
                            >
                              {c.name ? c.name.charAt(0).toUpperCase() : 'C'}
                            </div>
                            <div>
                              <div className="fw-semibold text-dark">{c.name || 'Unnamed Account'}</div>
                              <div className="small text-muted">ID: #{c.customerId} &bull; Joined {formatDate(c.createdAt)}</div>
                            </div>
                          </div>
                        </td>
                        <td className="py-3">
                          <div>
                            <a href={`mailto:${c.email}`} onClick={(e) => e.stopPropagation()} className="text-decoration-none d-flex align-items-center gap-2 mb-1">
                              <i className="bi bi-envelope text-secondary"></i>
                              <span className="text-dark small">{c.email}</span>
                            </a>
                          </div>
                        </td>
                        <td className="py-3 text-center">
                          {getStatusBadge(c.status, c.accountLockoutTime, c.failedLoginAttempts)}
                        </td>
                        <td className="py-3 pe-4 text-end" onClick={(e) => e.stopPropagation()}>
                          <div className="btn-group shadow-sm" role="group" aria-label="Customer Actions">
                            <Button
                              variant="outline-primary"
                              size="sm"
                              onClick={() => openDetailModal(c.customerId)}
                              className="px-3"
                              title="Inspect Profile & History"
                              icon="bi-eye"
                              iconClassName="me-1"
                            >
                              Details
                            </Button>
                            {canManage && (
                              c.status.toLowerCase() === 'active' ? (
                                <Button
                                  variant="outline-danger"
                                  size="sm"
                                  onClick={() => handleStatusChange(c.customerId, 'suspended')}
                                  disabled={actionLoading}
                                  className="px-3"
                                  style={{ color: '#ef4444', borderColor: '#fca5a5' }}
                                  title="Suspend Account Access"
                                  icon="bi-pause-circle"
                                  iconClassName="me-1"
                                >
                                  Suspend
                                </Button>
                              ) : (
                                <Button
                                  variant="outline-success"
                                  size="sm"
                                  onClick={() => handleStatusChange(c.customerId, 'active')}
                                  disabled={actionLoading}
                                  className="px-3"
                                  title="Reactivate Account"
                                  icon="bi-check-circle"
                                  iconClassName="me-1"
                                >
                                  Reactivate
                                </Button>
                              )
                            )}
                          </div>
                        </td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>
          </div>
          <div className="card-footer bg-transparent py-3">
            <AdminPagination
              page={page}
              pageSize={pageSize}
              total={total}
              totalPages={totalPages}
              pageSizeOptions={CUSTOMER_PAGE_SIZE_OPTIONS}
              summaryLabel="accounts"
              onPageChange={setPage}
              onPageSizeChange={(size) => {
                setPageSize(size)
                setPage(1)
              }}
            />
          </div>
        </div>

      {/* Customer Detail & Audit Modal */}
      {detailModalOpen && (
        <Modal size="lg" onClose={() => setDetailModalOpen(false)}>
          <ModalHeader
            title="Account Diagnostic Profile & History"
            close={() => setDetailModalOpen(false)}
          />
          <div className="modal-body p-4" style={{ maxHeight: '72vh', overflowY: 'auto' }}>
            {detailLoading || !selectedCustomer ? (
              <div className="text-center py-5">
                <div className="spinner-border text-primary mb-3" role="status"></div>
                <div className="text-secondary">Loading deep diagnostic records from repository...</div>
              </div>
            ) : (
              <div>
                <div className="d-flex align-items-center justify-content-between p-3 bg-light rounded-3 mb-4 border">
                  <div className="d-flex align-items-center gap-3">
                    <div className="bg-primary text-white fw-bold d-flex align-items-center justify-content-center rounded-circle fs-3" style={{ width: '56px', height: '56px' }}>
                      {selectedCustomer.name ? selectedCustomer.name.charAt(0).toUpperCase() : 'C'}
                    </div>
                    <div>
                      <h4 className="fw-bold mb-1">{selectedCustomer.name}</h4>
                      <div className="text-secondary small">Customer ID: #{selectedCustomer.customerId} &bull; Registered {formatDate(selectedCustomer.createdAt)}</div>
                    </div>
                  </div>
                  <div className="text-end">
                    {getStatusBadge(selectedCustomer.status, selectedCustomer.accountLockoutTime, selectedCustomer.failedLoginAttempts)}
                  </div>
                </div>

                <div className="row g-3 mb-4">
                  <div className="col-12 col-md-6">
                    <div className="p-3 border rounded-3 h-100 bg-white shadow-sm">
                      <h6 className="fw-bold mb-3 text-secondary text-uppercase small"><i className="bi bi-person-lines-fill me-2"></i>Primary Contact Attributes</h6>
                      <div className="mb-2"><span className="text-muted small d-block">Email Address:</span> <span className="fw-semibold text-dark">{selectedCustomer.email}</span></div>
                      <div className="mb-2"><span className="text-muted small d-block">National ID / Document:</span> <span className="fw-semibold text-dark">{selectedCustomer.identityCard || 'Unspecified'}</span></div>
                      <div><span className="text-muted small d-block">Physical Address:</span> <span className="fw-semibold text-dark">{selectedCustomer.address || 'Unspecified'}</span></div>
                    </div>
                  </div>
                  <div className="col-12 col-md-6">
                    <div className="p-3 border rounded-3 h-100 bg-white shadow-sm">
                      <h6 className="fw-bold mb-3 text-secondary text-uppercase small"><i className="bi bi-shield-lock-fill me-2"></i>Security & Lockout Audit</h6>
                      <div className="mb-3">
                        <div className="d-flex justify-content-between align-items-center mb-1">
                          <span className="small text-muted">Failed Authentication Attempts:</span>
                          <span className={`badge ${selectedCustomer.failedLoginAttempts > 0 ? 'bg-danger text-white' : 'bg-light text-dark'}`}>
                            {selectedCustomer.failedLoginAttempts || 0} attempts
                          </span>
                        </div>
                        <div className="small text-muted">Last Lockout Trigger: {selectedCustomer.accountLockoutTime || 'No lockout incidents'}</div>
                      </div>
                       {canManage && (
                        <div className="d-grid gap-2 border-top pt-3">
                          {selectedCustomer.status.toLowerCase() !== 'blacklisted' && (
                            <Button
                              variant="outline-danger"
                              size="sm"
                              onClick={() => {
                                setBlacklistCustomerId(selectedCustomer.customerId)
                                setBlacklistCustomerName(selectedCustomer.name || '')
                                setBlacklistValue(selectedCustomer.email)
                                setBlacklistReason(`Administrative intervention on account #${selectedCustomer.customerId}`)
                                setDetailModalOpen(false)
                                setBlacklistModalOpen(true)
                              }}
                              className="text-start d-flex align-items-center justify-content-between px-3"
                            >
                              <span><i className="bi bi-exclamation-triangle me-2"></i>Add to Security Blacklist</span>
                              <i className="bi bi-arrow-right-short"></i>
                            </Button>
                          )}
                          {selectedCustomer.status.toLowerCase() !== 'active' && (
                            <Button
                              variant="success"
                              size="sm"
                              onClick={() => handleStatusChange(selectedCustomer.customerId, 'active')}
                              disabled={actionLoading}
                              className="text-start d-flex align-items-center justify-content-between px-3 text-white"
                            >
                              <span><i className="bi bi-unlock-fill me-2"></i>Restore Full Account Access</span>
                              <i className="bi bi-arrow-right-short"></i>
                            </Button>
                          )}
                        </div>
                       )}
                    </div>
                  </div>
                </div>
              </div>
            )}
          </div>
          <div className="sp-modal-footer d-flex justify-content-end">
            <Button variant="secondary" onClick={() => setDetailModalOpen(false)} className="px-4">
              Close Preview
            </Button>
          </div>
        </Modal>
      )}

      {/* Security Blacklist Direct Action Modal */}
      {blacklistModalOpen && (
        <Modal onClose={() => setBlacklistModalOpen(false)}>
          <ModalHeader
            title="Enforce Security Blacklist Restriction"
            close={() => setBlacklistModalOpen(false)}
          />
          <form onSubmit={handleBlacklistSubmit}>
            <div className="modal-body p-4">
              <div className="alert alert-warning d-flex align-items-center small mb-4" role="alert">
                <i className="bi bi-exclamation-triangle-fill fs-4 me-3 text-warning"></i>
                <div>
                  <strong>Attention:</strong> Blacklisted identities and license plates are instantly restricted from executing online reservations, monthly pass purchases, and attendant walk-in entries.
                </div>
              </div>

              {blacklistCustomerId == null && (
                <div className="mb-3">
                  <label htmlFor="blackName" className="form-label fw-semibold small text-dark">
                    Customer Name <span className="text-danger">*</span>
                  </label>
                  <input
                    id="blackName"
                    type="text"
                    className="form-control"
                    placeholder="e.g. Nguyen Van A"
                    value={blacklistCustomerName}
                    onChange={(e) => setBlacklistCustomerName(e.target.value)}
                    required
                  />
                </div>
              )}

              <div className="mb-3">
                <label htmlFor="blackValue" className="form-label fw-semibold small text-dark">
                  Target Email Address or License Plate Number <span className="text-danger">*</span>
                </label>
                <div className="input-group">
                  <span className="input-group-text bg-light text-secondary">
                    <i className="bi bi-lock-fill"></i>
                  </span>
                  <input
                    id="blackValue"
                    type="text"
                    className="form-control"
                    placeholder="e.g. user@domain.com or 51A-999.99"
                    value={blacklistValue}
                    readOnly={blacklistCustomerId != null}
                    onChange={(e) => setBlacklistValue(e.target.value)}
                    required
                  />
                </div>
              </div>

              <div className="mb-3">
                <label htmlFor="blackReason" className="form-label fw-semibold small text-dark">
                  Justification / Security Rationale <span className="text-danger">*</span>
                </label>
                <textarea
                  id="blackReason"
                  className="form-control"
                  rows={3}
                  placeholder="Provide detailed context for audit records (e.g. repeated payment disputes, facility safety rules violation)..."
                  value={blacklistReason}
                  onChange={(e) => setBlacklistReason(e.target.value)}
                  required
                />
              </div>
            </div>
            <div className="sp-modal-footer d-flex justify-content-end gap-2">
              <Button variant="outline-secondary" onClick={() => setBlacklistModalOpen(false)} className="px-4">
                Cancel
              </Button>
              <Button
                type="submit"
                variant="danger"
                loading={actionLoading}
                loadingText="Confirm Restriction"
                className="px-4 d-flex align-items-center gap-2"
                icon="bi-shield-slash-fill"
              >
                <span>Confirm Restriction</span>
              </Button>
            </div>
          </form>
        </Modal>
      )}
    </>
  )
}
