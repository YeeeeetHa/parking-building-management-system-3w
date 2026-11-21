import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react'
import { useSearchParams } from 'react-router-dom'
import { useAuth } from '../../hooks/useAuth'
import { formatDate, requestJson, titleCase, apiUrl } from './adminApi'
import { ENDPOINTS } from '../../api/endpoints'
import { AdminPagination, Alert, Modal, ModalHeader, AttachmentLightbox, ThSort, useTableSort } from './adminShared'
import { formatPaymentMethodLabel } from '../../utils/paymentMethod'

/* ── Types & Constants ──────────────────────────────────────────────────── */

type CustomerSummary = {
  customerId: number
  name: string
  email: string
  status: string
  failedLoginAttempts: number
  accountLockoutTime: string
  createdAt: string
  totalBookings: number
  totalPasses: number
}

type CustomerBooking = {
  bookingId: number
  slotCode: string
  licensePlate: string
  targetTime: string
  departureTime: string
  status: string
  sourceType: string
  paymentMethod: string
}

type CustomerPass = {
  passId: number
  planName: string
  licensePlate: string
  slotCode: string
  startDate: string
  endDate: string
  status: string
  model?: string
  color?: string
}

type CustomerDetail = CustomerSummary & {
  identityCard: string
  address: string
  bookings: CustomerBooking[]
  monthlyPasses: CustomerPass[]
  vehicles?: { vehicleId: number; licensePlate: string; model?: string }[]
}

type AlertState = {
  message: string
  type: 'danger' | 'success'
}

const CUSTOMERS_API = ENDPOINTS.customers.root
const EXCEPTIONS_API = ENDPOINTS.refundExceptions.root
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
  const [previewFile, setPreviewFile] = useState<{ fileName: string, filePath: string, fileType: string } | null>(null)
  const [debouncedSearch, setDebouncedSearch] = useState('')
  const [statusFilter, setStatusFilter] = useState('all')
  const [startDateFilter, setStartDateFilter] = useState('')
  const [endDateFilter, setEndDateFilter] = useState('')
  const [minBookingsFilter, setMinBookingsFilter] = useState('')
  const [minPassesFilter, setMinPassesFilter] = useState('')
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
  // Subtab state with persistence
  const [searchParams, setSearchParams] = useSearchParams()
  const tabFromUrl = searchParams.get('tab') as 'accounts' | 'approvals' | null
  const VALID_CUSTOMER_TABS: Array<'accounts' | 'approvals'> = ['accounts', 'approvals']

  const [activeSubTab, setActiveSubTabState] = useState<'accounts' | 'approvals'>(() => {
    if (tabFromUrl && VALID_CUSTOMER_TABS.includes(tabFromUrl)) {
      return tabFromUrl
    }
    try {
      const saved = localStorage.getItem('admin_customers_subtab') as 'accounts' | 'approvals' | null
      if (saved && VALID_CUSTOMER_TABS.includes(saved)) {
        return saved
      }
    } catch {}
    return 'accounts'
  })

  const setActiveSubTab = (tab: 'accounts' | 'approvals') => {
    setActiveSubTabState(tab)
    try {
      localStorage.setItem('admin_customers_subtab', tab)
    } catch {}
    setSearchParams(prev => {
      const next = new URLSearchParams(prev)
      next.set('tab', tab)
      return next
    }, { replace: true })
  }

  useEffect(() => {
    if (tabFromUrl && VALID_CUSTOMER_TABS.includes(tabFromUrl) && tabFromUrl !== activeSubTab) {
      setActiveSubTabState(tabFromUrl)
      try {
        localStorage.setItem('admin_customers_subtab', tabFromUrl)
      } catch {}
    }
  }, [tabFromUrl])
  const [plateApprovals, setPlateApprovals] = useState<any[]>([])
  const [approvalsLoading, setApprovalsLoading] = useState(false)
  const [approvalsStatusFilter, setApprovalsStatusFilter] = useState<'all' | 'pending' | 'resolved' | 'rejected'>('all')

  const { sortedItems: sortedCustomers, sortKey: custSortKey, sortDir: custSortDir, handleSort: handleCustSort, resetSort: resetCustSort } = useTableSort(
    customers,
    'createdAt',
    'desc'
  )

  const filteredPlateApprovals = useMemo(() => {
    return plateApprovals.filter((item) => {
      const status = item.status?.trim().toLowerCase()
      if (approvalsStatusFilter === 'pending') {
        return status === 'pending_review'
      }
      if (approvalsStatusFilter === 'resolved') {
        return status === 'resolved' || status === 'approved'
      }
      if (approvalsStatusFilter === 'rejected') {
        return status === 'rejected'
      }
      return true
    })
  }, [plateApprovals, approvalsStatusFilter])

  const { sortedItems: sortedPlateApprovals, sortKey: approvalsSortKey, sortDir: approvalsSortDir, handleSort: handleApprovalsSort, setSortKey: setApprovalsSortKey, setSortDir: setApprovalsSortDir } = useTableSort(
    filteredPlateApprovals,
    'created_at',
    'desc'
  )
  const [rejectionModalOpen, setRejectionModalOpen] = useState(false)
  const [targetApprovalId, setTargetApprovalId] = useState<number | null>(null)
  const [rejectionReason, setRejectionReason] = useState('')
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
      if (minBookingsFilter !== '') params.set('minBookings', minBookingsFilter)
      if (minPassesFilter !== '') params.set('minPasses', minPassesFilter)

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
  }, [page, pageSize, debouncedSearch, statusFilter, startDateFilter, endDateFilter, minBookingsFilter, minPassesFilter, showAlert])

  useEffect(() => {
    const timer = window.setTimeout(() => setDebouncedSearch(search), SEARCH_DEBOUNCE_MS)
    return () => window.clearTimeout(timer)
  }, [search])

  useEffect(() => {
    setPage(1)
  }, [debouncedSearch, statusFilter, startDateFilter, endDateFilter, minBookingsFilter, minPassesFilter, pageSize])

  useEffect(() => {
    const controller = new AbortController()
    void loadCustomers(false, controller.signal)
    return () => controller.abort()
  }, [loadCustomers])

  const loadPlateApprovals = useCallback(async (silent = false) => {
    if (!silent) setApprovalsLoading(true)
    try {
      const res = await requestJson<{ success: boolean; items: any[]; message?: string }>(
        `${EXCEPTIONS_API}`
      )
      if (res.success && Array.isArray(res.items)) {
        const filtered = res.items.filter(
          (item) => item.exception_type === 'PLATE_APPROVAL' || item.exception_type === 'OWNERSHIP_CONFLICT'
        )
        setPlateApprovals(filtered)
      } else {
        throw new Error(res.message || 'Unable to fetch plate approval records.')
      }
    } catch (error) {
      showAlert(error instanceof Error ? error.message : 'Error loading plate approvals.', 'danger')
    } finally {
      setApprovalsLoading(false)
    }
  }, [showAlert])

  useEffect(() => {
    if (activeSubTab === 'approvals') {
      void loadPlateApprovals()
      const interval = setInterval(() => {
        void loadPlateApprovals(true)
      }, 5000)
      return () => clearInterval(interval)
    }
  }, [activeSubTab, loadPlateApprovals])

  const handleApprovePlate = async (exceptionId: number, type: string) => {
    setActionLoading(true)
    const normalizedType = String(type || '').trim().toUpperCase()
    const isDispute = normalizedType === 'OWNERSHIP_CONFLICT'
    const note = isDispute ? 'Resolved vehicle ownership conflict.' : 'Approved special temporary plate.'
    try {
      const res = await requestJson<{ success: boolean; message?: string }>(
        ENDPOINTS.refundExceptions.resolve(exceptionId),
        {
          method: 'POST',
          body: JSON.stringify({ note }),
        }
      )
      if (res.success) {
        showAlert(isDispute ? 'Vehicle ownership dispute resolved successfully.' : 'Special temporary plate approved successfully.', 'success')
        void loadPlateApprovals(true)
      } else {
        throw new Error(res.message || 'Failed to resolve request.')
      }
    } catch (error) {
      showAlert(error instanceof Error ? error.message : 'Error resolving request.', 'danger')
    } finally {
      setActionLoading(false)
    }
  }

  const handleOpenRejectModal = (exceptionId: number) => {
    setTargetApprovalId(exceptionId)
    setRejectionReason('')
    setRejectionModalOpen(true)
  }

  const handleRejectPlateSubmit = async (e: FormEvent) => {
    e.preventDefault()
    if (!targetApprovalId || !rejectionReason.trim()) return
    setActionLoading(true)
    try {
      const res = await requestJson<{ success: boolean; message?: string }>(
        ENDPOINTS.refundExceptions.reject(targetApprovalId),
        {
          method: 'POST',
          body: JSON.stringify({ note: rejectionReason.trim() }),
        }
      )
      if (res.success) {
        showAlert('Special temporary plate rejected.', 'success')
        setRejectionModalOpen(false)
        void loadPlateApprovals(true)
      } else {
        throw new Error(res.message || 'Failed to reject plate.')
      }
    } catch (error) {
      showAlert(error instanceof Error ? error.message : 'Error rejecting plate.', 'danger')
    } finally {
      setActionLoading(false)
    }
  }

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

  const hasActiveAdvancedFilters = Boolean(startDateFilter || endDateFilter || minBookingsFilter || minPassesFilter)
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
    <button
      type="button"
      onClick={() => {
        setBlacklistCustomerId(null)
        setBlacklistCustomerName('')
        setBlacklistValue('')
        setBlacklistReason('')
        setBlacklistModalOpen(true)
      }}
      className="btn btn-outline-danger btn-sm d-flex align-items-center gap-2 fw-semibold px-3 py-2 rounded-pill shadow-sm"
      aria-label="Add entry to security blacklist"
    >
      <i className="bi bi-person-fill-slash"></i>
      <span>Security Blacklist Entry</span>
    </button>
  ) : null

  return (
    <>
      <div className="admin-page-header mb-4">
        <div className="d-flex flex-column flex-md-row align-items-md-center justify-content-between gap-3 sp-account-safe-header">
          <div>
            <h1 className="h3 fw-bold mb-1">Customer Accounts Management</h1>
            <p className="text-secondary small mb-0">
              Audit registered customer profiles, inspect parking reservation histories, and manage security authorizations.
            </p>
          </div>
          {blacklistAction}
        </div>
      </div>

      {/* Sub tabs for Customer Accounts and Special Plate Approvals */}
      <div className="mb-4">
        <div className="sp-subtabs" role="tablist" aria-label="Customer management subtabs">
          <button
            type="button"
            className={`sp-subtab-btn ${activeSubTab === 'accounts' ? 'active' : ''}`}
            onClick={() => setActiveSubTab('accounts')}
            role="tab"
            aria-selected={activeSubTab === 'accounts'}
          >
            <i className="bi bi-people-fill"></i>Customer Accounts
          </button>
          <button
            type="button"
            className={`sp-subtab-btn ${activeSubTab === 'approvals' ? 'active' : ''}`}
            onClick={() => setActiveSubTab('approvals')}
            role="tab"
            aria-selected={activeSubTab === 'approvals'}
          >
            <i className="bi bi-shield-check"></i>Special Plate Approvals & Disputes
          </button>
        </div>
      </div>

      {alert.message && (
        <div className="mb-4">
          <Alert message={alert.message} type={alert.type} />
        </div>
      )}

      {activeSubTab === 'accounts' ? (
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
                  <button
                    className={`btn ${isAdvancedOpen ? 'btn-secondary text-white' : 'btn-outline-secondary'}`}
                    type="button"
                    onClick={() => setShowAdvanced(!isAdvancedOpen)}
                  >
                    <i className="bi bi-funnel-fill"></i> Filters
                  </button>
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
                <button
                  type="button"
                  onClick={() => void loadCustomers(true)}
                  disabled={loading}
                  className="btn btn-outline-secondary btn-sm rounded-pill px-3 d-inline-flex align-items-center gap-2"
                >
                  <i className={`bi bi-arrow-clockwise ${loading ? 'spin' : ''}`}></i>
                  <span>Refresh Grid</span>
                </button>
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
                <div className="col-12 col-md-3">
                  <label className="form-label small fw-semibold text-secondary mb-1">Min Bookings</label>
                  <input
                    type="number"
                    className="form-control form-control-sm"
                    placeholder="Min bookings count"
                    value={minBookingsFilter}
                    onChange={e => setMinBookingsFilter(e.target.value)}
                  />
                </div>
                <div className="col-12 col-md-3">
                  <label className="form-label small fw-semibold text-secondary mb-1">Min Monthly Passes</label>
                  <input
                    type="number"
                    className="form-control form-control-sm"
                    placeholder="Min passes count"
                    value={minPassesFilter}
                    onChange={e => setMinPassesFilter(e.target.value)}
                  />
                </div>
                <div className="col-12 text-end">
                  <button
                    type="button"
                    className="btn btn-sm btn-link text-decoration-none text-secondary"
                    onClick={() => {
                      setStartDateFilter('')
                      setEndDateFilter('')
                      setMinBookingsFilter('')
                      setMinPassesFilter('')
                      resetCustSort('createdAt', 'desc')
                    }}
                  >
                    Reset Filters
                  </button>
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
                    <ThSort label="Activity Metrics" sortKey="totalBookings" currentSortKey={custSortKey} currentSortDir={custSortDir} onSort={handleCustSort} className="py-3" align="center" />
                    <ThSort label="Account Status" sortKey="status" currentSortKey={custSortKey} currentSortDir={custSortDir} onSort={handleCustSort} className="py-3" align="center" />
                    <ThSort label="Joined Date" sortKey="createdAt" currentSortKey={custSortKey} currentSortDir={custSortDir} onSort={handleCustSort} className="py-3" />
                    <th className="py-3 text-end pe-4">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {loading && customers.length === 0 ? (
                    <tr>
                      <td colSpan={6} className="text-center py-5">
                        <div className="spinner-border text-primary me-2" role="status"></div>
                        <span className="text-secondary">Loading customer accounts repository...</span>
                      </td>
                    </tr>
                  ) : sortedCustomers.length === 0 ? (
                    <tr>
                      <td colSpan={6} className="text-center py-5 text-secondary">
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
                          <div className="d-inline-flex align-items-center gap-3 bg-light px-3 py-2 rounded-3 border">
                            <div title="Total Bookings">
                              <i className="bi bi-calendar-check-fill text-primary me-1"></i>
                              <span className="fw-bold">{c.totalBookings || 0}</span>
                            </div>
                            <div className="border-end" style={{ height: '16px' }}></div>
                            <div title="Monthly Passes">
                              <i className="bi bi-card-checklist text-success me-1"></i>
                              <span className="fw-bold">{c.totalPasses || 0}</span>
                            </div>
                          </div>
                        </td>
                        <td className="py-3 text-center">
                          {getStatusBadge(c.status, c.accountLockoutTime, c.failedLoginAttempts)}
                        </td>
                        <td className="py-3 pe-4 text-end" onClick={(e) => e.stopPropagation()}>
                          <div className="btn-group shadow-sm" role="group" aria-label="Customer Actions">
                            <button
                              type="button"
                              onClick={() => openDetailModal(c.customerId)}
                              className="btn btn-outline-primary btn-sm px-3"
                              title="Inspect Profile & History"
                            >
                              <i className="bi bi-eye"></i> Details
                            </button>
                            {canManage && (
                              c.status.toLowerCase() === 'active' ? (
                                <button
                                  type="button"
                                  onClick={() => handleStatusChange(c.customerId, 'suspended')}
                                  disabled={actionLoading}
                                  className="btn btn-outline-danger btn-sm px-3"
                                  style={{ color: '#ef4444', borderColor: '#fca5a5' }}
                                  title="Suspend Account Access"
                                >
                                  <i className="bi bi-pause-circle"></i> Suspend
                                </button>
                              ) : (
                                <button
                                  type="button"
                                  onClick={() => handleStatusChange(c.customerId, 'active')}
                                  disabled={actionLoading}
                                  className="btn btn-outline-success btn-sm px-3"
                                  title="Reactivate Account"
                                >
                                  <i className="bi bi-check-circle"></i> Reactivate
                                </button>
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
      ) : (
        <div className="card shadow-sm border-0 rounded-3 mb-4">
          <div className="card-header bg-transparent border-bottom p-3">
            <div className="d-flex align-items-center justify-content-between flex-wrap gap-3">
              <h5 className="mb-0 fw-bold text-dark">Special Plate Approvals & Disputes Queue</h5>
              <div className="d-flex align-items-center gap-3 flex-wrap">
                <div className="d-flex align-items-center gap-2">
                  <label className="text-secondary small mb-0" style={{ fontSize: '0.8rem', fontWeight: 600 }}>Status:</label>
                  <select
                    className="form-select form-select-sm rounded-pill"
                    style={{ width: '130px' }}
                    value={approvalsStatusFilter}
                    onChange={(e) => setApprovalsStatusFilter(e.target.value as any)}
                  >
                    <option value="pending">Pending</option>
                    <option value="resolved">Approved</option>
                    <option value="rejected">Rejected</option>
                    <option value="all">All Statuses</option>
                  </select>
                </div>

                <div className="d-flex align-items-center gap-2">
                  <label className="text-secondary small mb-0" style={{ fontSize: '0.8rem', fontWeight: 600 }}>Sort By:</label>
                  <select
                    className="form-select form-select-sm rounded-pill"
                    style={{ width: '150px' }}
                    value={['created_at', 'license_plate', 'status', 'exception_type'].includes(approvalsSortKey) ? approvalsSortKey : 'created_at'}
                    onChange={(e) => setApprovalsSortKey(e.target.value)}
                  >
                    <option value="created_at">Submission Date</option>
                    <option value="license_plate">License Plate</option>
                    <option value="status">Status</option>
                    <option value="exception_type">Request Type</option>
                  </select>
                </div>

                <button
                  type="button"
                  className="btn btn-light btn-sm rounded-circle p-1 d-inline-flex align-items-center justify-content-center border"
                  style={{ width: '32px', height: '32px' }}
                  onClick={() => setApprovalsSortDir((prev) => (prev === 'asc' ? 'desc' : 'asc'))}
                  title={`Toggle order (currently ${approvalsSortDir.toUpperCase()})`}
                >
                  <i className={`bi ${approvalsSortDir === 'asc' ? 'bi-sort-up' : 'bi-sort-down'} fs-5`}></i>
                </button>

                <button
                  type="button"
                  onClick={() => void loadPlateApprovals()}
                  disabled={approvalsLoading}
                  className="btn btn-outline-secondary btn-sm rounded-pill px-3 d-inline-flex align-items-center gap-2"
                >
                  <i className={`bi bi-arrow-clockwise ${approvalsLoading ? 'spin' : ''}`}></i>
                  <span>Refresh Queue</span>
                </button>
              </div>
            </div>
          </div>
          <div className="card-body p-0">
            <div className="table-responsive">
              <table className="table table-hover align-middle mb-0">
                <thead className="bg-light text-secondary small text-uppercase">
                  <tr>
                    <ThSort label="License Plate" sortKey="license_plate" currentSortKey={approvalsSortKey} currentSortDir={approvalsSortDir} onSort={handleApprovalsSort} className="py-3 ps-4" />
                    <ThSort label="Customer Details" sortKey="customer_name" currentSortKey={approvalsSortKey} currentSortDir={approvalsSortDir} onSort={handleApprovalsSort} className="py-3" />
                    <ThSort label="Status" sortKey="status" currentSortKey={approvalsSortKey} currentSortDir={approvalsSortDir} onSort={handleApprovalsSort} className="py-3" />
                    <ThSort label="Submission Date" sortKey="created_at" currentSortKey={approvalsSortKey} currentSortDir={approvalsSortDir} onSort={handleApprovalsSort} className="py-3" />
                    <th className="py-3 text-end pe-4">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {approvalsLoading ? (
                    <tr>
                      <td colSpan={5} className="text-center py-5">
                        <div className="spinner-border text-primary me-2" role="status"></div>
                        <span className="text-secondary">Loading plate approvals...</span>
                      </td>
                    </tr>
                  ) : sortedPlateApprovals.length === 0 ? (
                    <tr>
                      <td colSpan={5} className="text-center py-5 text-secondary">
                        <i className="bi bi-shield-check fs-1 d-block mb-2 text-muted"></i>
                        <span>No plate approval requests found.</span>
                      </td>
                    </tr>
                  ) : (
                    sortedPlateApprovals.map((item) => (
                      <tr key={item.refund_exception_id}>
                        <td className="ps-4 py-3">
                          <span className="fw-bold font-monospace text-dark fs-6 bg-light px-2.5 py-1.5 rounded border border-secondary border-opacity-20 d-inline-block mb-1">
                            {item.license_plate}
                          </span>
                          <span className={`badge d-block text-start ${item.exception_type === 'OWNERSHIP_CONFLICT' ? 'bg-danger text-white' : 'bg-info text-dark'}`} style={{ width: 'fit-content', fontSize: '0.7rem' }}>
                            {item.exception_type === 'OWNERSHIP_CONFLICT' ? 'Dispute / Conflict' : 'Special Plate'}
                          </span>
                        </td>
                        <td className="py-3">
                          <div className="fw-semibold text-dark">{item.customer_name}</div>
                          <div className="small text-muted">{item.customer_email}</div>
                          {(() => {
                            const desc = item.description || '';
                            const fileMatch = desc.match(/\[File:\s*([^\]]+)\]/);
                            const fileUrl = fileMatch ? fileMatch[1] : null;
                            const cleanDesc = desc.replace(/\[File:\s*[^\]]+\]/, '').trim();
                            
                            return (
                              <div className="mt-2 small text-secondary">
                                <div>{cleanDesc}</div>
                                {fileUrl && (
                                  <div className="mt-2">
                                    <span className="d-block text-muted mb-1 small fw-semibold">
                                      {item.exception_type === 'OWNERSHIP_CONFLICT' 
                                        ? "Proof of New Ownership:" 
                                        : "Temporary Registration Document:"}
                                    </span>
                                    <button 
                                      type="button"
                                      onClick={() => setPreviewFile({
                                        fileName: fileUrl.split('/').pop() || 'Verification Doc',
                                        filePath: apiUrl(fileUrl),
                                        fileType: fileUrl.toLowerCase().endsWith('.pdf') ? 'application/pdf' : 'image/jpeg'
                                      })}
                                      className="d-inline-block border rounded p-1 hover-shadow bg-transparent"
                                      style={{ transition: 'all 0.2s', cursor: 'pointer' }}
                                    >
                                      <img 
                                        src={apiUrl(fileUrl)}
                                        alt="Verification Doc" 
                                        className="img-fluid rounded" 
                                        style={{ maxHeight: '80px', objectFit: 'contain' }} 
                                      />
                                    </button>
                                  </div>
                                )}
                              </div>
                            );
                          })()}
                        </td>
                        <td className="py-3">
                          {(() => {
                            const status = item.status?.trim().toLowerCase();
                            if (status === 'resolved' || status === 'approved') {
                              return <span className="badge bg-success bg-opacity-10 text-success px-3 py-2 border border-success border-opacity-25 rounded-pill">Approved</span>;
                            }
                            if (status === 'rejected') {
                              return <span className="badge bg-danger bg-opacity-10 text-danger px-3 py-2 border border-danger border-opacity-25 rounded-pill">Rejected</span>;
                            }
                            return <span className="badge bg-warning bg-opacity-10 text-warning px-3 py-2 border border-warning border-opacity-25 rounded-pill">Pending Review</span>;
                          })()}
                        </td>
                        <td className="py-3 text-secondary small">
                          {formatDate(item.created_at)}
                        </td>
                        <td className="py-3 pe-4 text-end">
                          {item.status?.trim().toLowerCase() === 'pending_review' ? (
                            <div className="d-flex justify-content-end gap-2">
                              <button
                                type="button"
                                className="btn btn-sm btn-success px-3 rounded-pill"
                                onClick={() => handleApprovePlate(item.refund_exception_id, item.exception_type || '')}
                                disabled={actionLoading}
                              >
                                <i className="bi bi-check-circle-fill me-1"></i> Approve
                              </button>
                              <button
                                type="button"
                                className="btn btn-sm btn-outline-danger px-3 rounded-pill"
                                onClick={() => handleOpenRejectModal(item.refund_exception_id)}
                                disabled={actionLoading}
                              >
                                <i className="bi bi-x-circle-fill me-1"></i> Reject
                              </button>
                            </div>
                          ) : (
                            <span className="text-muted small">
                              {item.staff_note ? `Note: ${item.staff_note}` : 'Processed'}
                            </span>
                          )}
                        </td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>
          </div>
          <div className="card-footer bg-transparent py-3 text-muted small d-flex justify-content-between align-items-center">
            <span>Showing {sortedPlateApprovals.length} total verification requests</span>
          </div>
        </div>
      )}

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
                            <button
                              type="button"
                              onClick={() => {
                                setBlacklistCustomerId(selectedCustomer.customerId)
                                setBlacklistCustomerName(selectedCustomer.name || '')
                                setBlacklistValue(selectedCustomer.email)
                                setBlacklistReason(`Administrative intervention on account #${selectedCustomer.customerId}`)
                                setDetailModalOpen(false)
                                setBlacklistModalOpen(true)
                              }}
                              className="btn btn-outline-danger btn-sm text-start d-flex align-items-center justify-content-between px-3"
                            >
                              <span><i className="bi bi-exclamation-triangle me-2"></i>Add to Security Blacklist</span>
                              <i className="bi bi-arrow-right-short"></i>
                            </button>
                          )}
                          {selectedCustomer.status.toLowerCase() !== 'active' && (
                            <button
                              type="button"
                              onClick={() => handleStatusChange(selectedCustomer.customerId, 'active')}
                              disabled={actionLoading}
                              className="btn btn-success btn-sm text-start d-flex align-items-center justify-content-between px-3 text-white"
                            >
                              <span><i className="bi bi-unlock-fill me-2"></i>Restore Full Account Access</span>
                              <i className="bi bi-arrow-right-short"></i>
                            </button>
                          )}
                        </div>
                       )}
                    </div>
                  </div>
                </div>

                {/* Registered Vehicles */}
                <h6 className="fw-bold text-dark mb-3"><i className="bi bi-car-front text-primary me-2"></i>Registered Vehicles ({selectedCustomer.vehicles?.length || 0})</h6>
                {(!selectedCustomer.vehicles || selectedCustomer.vehicles.length === 0) ? (
                  <div className="p-3 border rounded-3 bg-light text-center text-muted small mb-4">
                    No registered vehicles associated with this customer account.
                  </div>
                ) : (
                  <div className="table-responsive border rounded-3 mb-4 shadow-sm">
                    <table className="table table-sm table-striped align-middle mb-0 small">
                      <thead className="bg-light text-secondary">
                        <tr>
                          <th className="py-2 ps-3" style={{ width: '100px' }}>Vehicle ID</th>
                          <th className="py-2">License Plate</th>
                          <th className="py-2">Model Description</th>
                        </tr>
                      </thead>
                      <tbody>
                        {selectedCustomer.vehicles.map((v) => (
                          <tr key={v.vehicleId}>
                            <td className="ps-3 fw-bold text-secondary">#{v.vehicleId}</td>
                            <td className="font-monospace fw-bold text-primary">{v.licensePlate}</td>
                            <td className="text-dark">{v.model || 'No model description recorded'}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}

                {/* Active & Past Monthly Passes */}
                <h6 className="fw-bold text-dark mb-3"><i className="bi bi-card-checklist text-success me-2"></i>Monthly Subscription Plans ({selectedCustomer.monthlyPasses?.length || 0})</h6>
                {(!selectedCustomer.monthlyPasses || selectedCustomer.monthlyPasses.length === 0) ? (
                  <div className="p-3 border rounded-3 bg-light text-center text-muted small mb-4">
                    No active or historical monthly passes registered under this customer identity.
                  </div>
                ) : (
                  <div className="table-responsive border rounded-3 mb-4 shadow-sm">
                    <table className="table table-sm table-striped align-middle mb-0 small">
                      <thead className="bg-light text-secondary">
                        <tr>
                          <th className="py-2 ps-3">Plan Name</th>
                          <th className="py-2">License Plate</th>
                          <th className="py-2">Assigned Slot</th>
                          <th className="py-2">Start Date</th>
                          <th className="py-2">Expiry Date</th>
                          <th className="py-2 text-center pe-3">Status</th>
                        </tr>
                      </thead>
                      <tbody>
                        {selectedCustomer.monthlyPasses.map((mp) => (
                          <tr key={mp.passId}>
                            <td className="ps-3 fw-semibold text-dark">{mp.planName || `Plan #${mp.passId}`}</td>
                             <td className="font-monospace fw-bold text-primary">
                              {mp.licensePlate}
                              {(mp.model || mp.color) && (
                                <span className="d-block text-muted fw-normal" style={{ fontSize: '10px' }}>
                                  {mp.model || ''}{mp.model && mp.color ? ' • ' : ''}{mp.color || ''}
                                </span>
                              )}
                            </td>
                            <td><span className="badge bg-secondary bg-opacity-10 text-secondary border">{mp.slotCode}</span></td>
                            <td>{formatDate(mp.startDate)}</td>
                            <td>{formatDate(mp.endDate)}</td>
                            <td className="text-center pe-3">
                              <span className={`badge ${mp.status.toLowerCase() === 'active' ? 'bg-success text-white' : 'bg-secondary text-white'}`}>
                                {titleCase(mp.status)}
                              </span>
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}

                {/* Booking Transaction Log */}
                <h6 className="fw-bold text-dark mb-3"><i className="bi bi-calendar-check-fill text-primary me-2"></i>Reservation History ({selectedCustomer.bookings?.length || 0})</h6>
                {(!selectedCustomer.bookings || selectedCustomer.bookings.length === 0) ? (
                  <div className="p-3 border rounded-3 bg-light text-center text-muted small">
                    No parking reservations associated with this account.
                  </div>
                ) : (
                  <div className="table-responsive border rounded-3 shadow-sm" style={{ maxHeight: '280px', overflowY: 'auto' }}>
                    <table className="table table-sm table-hover align-middle mb-0 small">
                      <thead className="bg-light text-secondary sticky-top">
                        <tr>
                          <th className="py-2 ps-3">Booking ID</th>
                          <th className="py-2">Plate & Slot</th>
                          <th className="py-2">Schedule</th>
                          <th className="py-2">Booking Type / Source</th>
                          <th className="py-2">Payment</th>
                          <th className="py-2 text-center pe-3">State</th>
                        </tr>
                      </thead>
                      <tbody>
                        {selectedCustomer.bookings.map((b) => (
                          <tr key={b.bookingId}>
                            <td className="ps-3 fw-bold text-secondary">#{b.bookingId}</td>
                            <td>
                              <span className="font-monospace fw-bold text-dark d-block">{b.licensePlate}</span>
                              <span className="text-muted small">Slot: {b.slotCode}</span>
                            </td>
                            <td>
                              <div className="text-dark">{formatDate(b.targetTime)}</div>
                              <div className="text-muted small">to {formatDate(b.departureTime)}</div>
                            </td>
                            <td>
                              <span className="badge bg-info bg-opacity-10 text-info border border-info border-opacity-25 px-2 py-1">
                                {b.sourceType || 'ACCOUNT_LINKED'}
                              </span>
                            </td>
                            <td className="text-uppercase text-secondary">{formatPaymentMethodLabel(b.paymentMethod, 'Standard')}</td>
                            <td className="text-center pe-3">
                              <span className={`badge ${b.status === 'completed' ? 'bg-success' : b.status === 'cancelled' ? 'bg-danger' : 'bg-primary'} text-white`}>
                                {titleCase(b.status)}
                              </span>
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>
            )}
          </div>
          <div className="sp-modal-footer d-flex justify-content-end">
            <button type="button" onClick={() => setDetailModalOpen(false)} className="btn btn-secondary px-4">
              Close Preview
            </button>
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
              <button type="button" onClick={() => setBlacklistModalOpen(false)} className="btn btn-outline-secondary px-4">
                Cancel
              </button>
              <button type="submit" disabled={actionLoading} className="btn btn-danger px-4 d-flex align-items-center gap-2">
                {actionLoading ? <span className="spinner-border spinner-border-sm" role="status" /> : <i className="bi bi-shield-slash-fill" />}
                <span>Confirm Restriction</span>
              </button>
            </div>
          </form>
        </Modal>
      )}

      {/* Rejection Note Dialog Modal */}
      {rejectionModalOpen && (
        <Modal onClose={() => setRejectionModalOpen(false)}>
          <ModalHeader
            title="Reject Special Plate Request"
            close={() => setRejectionModalOpen(false)}
          />
          <form onSubmit={handleRejectPlateSubmit}>
            <div className="modal-body p-4">
              <div className="mb-3">
                <label htmlFor="rejectReason" className="form-label fw-semibold small text-dark">
                  Rejection Reason / Note to Customer <span className="text-danger">*</span>
                </label>
                <textarea
                  id="rejectReason"
                  className="form-control"
                  rows={3}
                  placeholder="Provide detailed feedback on why this special plate is rejected (e.g. invalid document proof, formatting error)..."
                  value={rejectionReason}
                  onChange={(e) => setRejectionReason(e.target.value)}
                  required
                />
              </div>
            </div>
            <div className="sp-modal-footer d-flex justify-content-end gap-2">
              <button type="button" onClick={() => setRejectionModalOpen(false)} className="btn btn-outline-secondary px-4">
                Cancel
              </button>
              <button type="submit" disabled={actionLoading} className="btn btn-danger px-4 d-flex align-items-center gap-2">
                {actionLoading ? <span className="spinner-border spinner-border-sm" role="status" /> : <i className="bi bi-x-circle-fill" />}
                <span>Confirm Rejection</span>
              </button>
            </div>
          </form>
        </Modal>
      )}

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
