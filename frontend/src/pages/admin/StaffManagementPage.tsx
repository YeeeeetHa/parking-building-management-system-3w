import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router-dom'
import { formatDate, requestJson, titleCase } from './adminApi'
import { ENDPOINTS } from '../../api/endpoints'
import { Alert, Modal, ModalFooter, ModalHeader, ThSort, useTableSort } from './adminShared'

/* ── Types & Constants ──────────────────────────────────────────────────── */

type Staff = {
  create_at?: string
  email: string
  is_online?: boolean
  name: string
  phone?: string
  role: string
  staff_id: number
  status: string
}

type StaffMetrics = {
  totalStaff: number
  activeStaff: number
  lockedStaff: number
  deletedStaff: number
  loginsToday: number
  adminsCount: number
  managersCount: number
  staffCount: number
}

type StaffApiResponse = {
  success?: boolean
  metrics?: StaffMetrics
  staff?: Staff[]
}

type AlertState = {
  message: string
  type: 'danger' | 'success'
}

const STAFF_API = ENDPOINTS.staff.root
const ROLES = ['admin', 'manager', 'staff']

/* ── Component Definition ───────────────────────────────────────────────── */

export default function AdminStaffManagementPage() {
  const navigate = useNavigate()

  /* ── State Initialization ───────────────────────────────────────────────── */

  const [staff, setStaff] = useState<Staff[]>([])
  const [metrics, setMetrics] = useState<StaffMetrics | null>(null)
  const [loading, setLoading] = useState(true)
  const [alert, setAlert] = useState<AlertState>({ message: '', type: 'success' })

  // Multi-field search and filter states
  const [nameSearch, setNameSearch] = useState('')
  const [phoneSearch, setPhoneSearch] = useState('')
  const [emailSearch, setEmailSearch] = useState('')
  const [roleFilter, setRoleFilter] = useState('ALL')
  const [statusFilter, setStatusFilter] = useState('ALL')
  const [startDate, setStartDate] = useState('')
  const [endDate, setEndDate] = useState('')

  // Modals & Action States
  const [addOpen, setAddOpen] = useState(false)
  const [editing, setEditing] = useState<Staff | null>(null)
  const [locking, setLocking] = useState<Staff | null>(null)
  const [lockReason, setLockReason] = useState('')
  const [lockSubmitting, setLockSubmitting] = useState(false)
  const [removing, setRemoving] = useState<Staff | null>(null)
  const [removeReason, setRemoveReason] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [removeSubmitting, setRemoveSubmitting] = useState(false)

  // Validation error states
  const [addErrors, setAddErrors] = useState<Record<string, string>>({})
  const [editErrors, setEditErrors] = useState<Record<string, string>>({})

  // Logged-in administrator ID from active session
  const currentAdminId = useMemo(() => {
    try {
      const raw = sessionStorage.getItem('sp_session') || localStorage.getItem('sp_session')
      if (raw) {
        const s = JSON.parse(raw)
        return s?.staff_id != null ? Number(s.staff_id) : null
      }
    } catch {}
    return null
  }, [])

  // Helper callback for displaying alert notifications
  const showAlert = useCallback(
    (message: string, type: AlertState['type']) => setAlert({ message, type }),
    []
  )

  /* ── Data Fetching Hooks & Side Effects ─────────────────────────────────── */

  useEffect(() => {
    if (!alert.message) return
    const timer = window.setTimeout(() => setAlert((value) => ({ ...value, message: '' })), 4000)
    return () => window.clearTimeout(timer)
  }, [alert.message])

  const loadStaff = useCallback(
    async (silent = false) => {
      if (!silent) setLoading(true)
      try {
        const res = await requestJson<Staff[] | StaffApiResponse>(STAFF_API)
        if (Array.isArray(res)) {
          setStaff(res)
        } else if (res && Array.isArray(res.staff)) {
          setStaff(res.staff)
          if (res.metrics) setMetrics(res.metrics)
        }
      } catch (error) {
        showAlert(
          error instanceof Error ? error.message : 'Could not load staff accounts.',
          'danger'
        )
      } finally {
        setLoading(false)
      }
    },
    [showAlert]
  )

  useEffect(() => {
    void loadStaff()
  }, [loadStaff])

  /* ── Filter & Search Logic ──────────────────────────────────────────────── */

  const filtered = useMemo(() => {
    const qName = nameSearch.trim().toLowerCase()
    const qPhone = phoneSearch.trim().toLowerCase()
    const qEmail = emailSearch.trim().toLowerCase()
    const rFilter = roleFilter.toUpperCase()
    const sFilter = statusFilter.toUpperCase()

    return staff.filter((row) => {
      if (qName && !row.name.toLowerCase().includes(qName)) return false
      if (qPhone && !(row.phone || '').toLowerCase().includes(qPhone)) return false
      if (qEmail && !row.email.toLowerCase().includes(qEmail)) return false

      if (rFilter !== 'ALL' && row.role.toUpperCase() !== rFilter) return false

      const rowStatus = (row.status || 'ACTIVE').toUpperCase()
      if (sFilter === 'ACTIVE' && rowStatus !== 'ACTIVE') return false
      if (sFilter === 'LOCKED' && rowStatus !== 'INACTIVE' && rowStatus !== 'LOCKED') return false
      if (sFilter === 'DELETED' && rowStatus !== 'DELETED' && rowStatus !== 'REMOVED') return false

      if (startDate || endDate) {
        if (!row.create_at) return false
        const rowDate = row.create_at.substring(0, 10)
        if (startDate && rowDate < startDate) return false
        if (endDate && rowDate > endDate) return false
      }

      return true
    })
  }, [staff, nameSearch, phoneSearch, emailSearch, roleFilter, statusFilter, startDate, endDate])

  const { sortedItems: sortedStaff, sortKey, sortDir, handleSort, resetSort } = useTableSort(filtered, 'create_at', 'desc')

  const hasActiveFilters = Boolean(
    nameSearch ||
    phoneSearch ||
    emailSearch ||
    roleFilter !== 'ALL' ||
    statusFilter !== 'ALL' ||
    startDate ||
    endDate ||
    sortKey !== 'create_at' ||
    sortDir !== 'desc'
  )

  function resetFilters() {
    setNameSearch('')
    setPhoneSearch('')
    setEmailSearch('')
    setRoleFilter('ALL')
    setStatusFilter('ALL')
    setStartDate('')
    setEndDate('')
    resetSort('create_at', 'desc')
  }

  // Calculated counts fallback
  const activeCount = useMemo(
    () => staff.filter((r) => r.status.toLowerCase() === 'active').length,
    [staff]
  )
  const lockedCount = useMemo(
    () => staff.filter((r) => r.status.toLowerCase() === 'inactive' || r.status.toLowerCase() === 'locked').length,
    [staff]
  )
  const totalCount = staff.length

  const adminsCount = useMemo(
    () => staff.filter((r) => r.role.toLowerCase() === 'admin').length,
    [staff]
  )
  const managersCount = useMemo(
    () => staff.filter((r) => r.role.toLowerCase() === 'manager').length,
    [staff]
  )
  const staffCount = useMemo(
    () => staff.filter((r) => r.role.toLowerCase() === 'staff' || r.role.toLowerCase() === 'attendant').length,
    [staff]
  )

  /* ── Form Validation ────────────────────────────────────────────────────── */

  function validateStaffForm(fields: Record<string, string>): Record<string, string> {
    const errors: Record<string, string> = {}

    const name = (fields.name || '').trim()
    if (!name) {
      errors.name = 'Name is required.'
    } else if (name.length < 2) {
      errors.name = 'Name must be at least 2 characters.'
    } else if (!/^[A-Za-zÀ-ỹ\s]+$/.test(name)) {
      errors.name = 'Name may only contain letters and spaces.'
    }

    const phone = (fields.phone || '').trim()
    if (phone && !/^\d{10,11}$/.test(phone)) {
      errors.phone = 'Phone must be 10 or 11 digits.'
    }

    const email = (fields.email || '').trim()
    if (!email) {
      errors.email = 'Email is required.'
    } else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
      errors.email = 'Please enter a valid email address.'
    }

    return errors
  }

  /* ── Event Handlers ─────────────────────────────────────────────────────── */

  async function createStaff(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = event.currentTarget
    const fields = Object.fromEntries(new FormData(form).entries()) as Record<string, string>
    const errors = validateStaffForm(fields)
    setAddErrors(errors)
    if (Object.keys(errors).length > 0) return
    setSubmitting(true)
    try {
      await requestJson(STAFF_API, {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams(fields),
      })
      form.reset()
      setAddOpen(false)
      await loadStaff(true)
      showAlert('Staff account created successfully.', 'success')
    } catch (error) {
      showAlert(
        error instanceof Error ? error.message : 'Could not create staff.',
        'danger'
      )
    } finally {
      setSubmitting(false)
    }
  }

  async function updateStaff(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!editing) return
    const values = Object.fromEntries(new FormData(event.currentTarget).entries()) as Record<string, string>
    const errors = validateStaffForm(values)
    setEditErrors(errors)
    if (Object.keys(errors).length > 0) return
    setSubmitting(true)
    try {
      await requestJson(ENDPOINTS.staff.byId(editing.staff_id), {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(values),
      })
      setEditing(null)
      await loadStaff(true)
      showAlert('Staff information updated successfully.', 'success')
    } catch (error) {
      showAlert(
        error instanceof Error ? error.message : 'Could not update staff.',
        'danger'
      )
    } finally {
      setSubmitting(false)
    }
  }

  async function handleUnlock(row: Staff) {
    if (!window.confirm(`Are you sure you want to unlock ${row.name}'s account?`)) return
    try {
      await requestJson(ENDPOINTS.staff.lock(row.staff_id), {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams({ action: 'unlock' }),
      })
      await loadStaff(true)
      showAlert(`Staff account for ${row.name} has been unlocked successfully.`, 'success')
    } catch (error) {
      showAlert(
        error instanceof Error ? error.message : 'Could not unlock staff account.',
        'danger'
      )
    }
  }

  async function handleConfirmLock(event: FormEvent) {
    event.preventDefault()
    if (!locking) return
    const reason = lockReason.trim()
    if (!reason) {
      showAlert('Please provide a reason for account suspension.', 'danger')
      return
    }

    setLockSubmitting(true)
    try {
      await requestJson(ENDPOINTS.staff.lock(locking.staff_id), {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams({
          action: 'lock',
          reason: reason,
        }),
      })
      setLocking(null)
      setLockReason('')
      await loadStaff(true)
      showAlert(`Staff account for ${locking.name} has been suspended. Notice email delivered.`, 'success')
    } catch (error) {
      showAlert(
        error instanceof Error ? error.message : 'Could not lock staff account.',
        'danger'
      )
    } finally {
      setLockSubmitting(false)
    }
  }

  async function handleConfirmRemove(event: FormEvent) {
    event.preventDefault()
    if (!removing) return
    const reason = removeReason.trim()
    if (!reason) {
      showAlert('Please provide a reason for account removal.', 'danger')
      return
    }

    setRemoveSubmitting(true)
    try {
      await requestJson(ENDPOINTS.staff.byId(removing.staff_id), {
        method: 'DELETE',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams({
          reason: reason,
        }),
      })
      setRemoving(null)
      setRemoveReason('')
      await loadStaff(true)
      showAlert(`Staff account for ${removing.name} has been removed. Deactivation email delivered.`, 'success')
    } catch (error) {
      showAlert(
        error instanceof Error ? error.message : 'Could not remove staff account.',
        'danger'
      )
    } finally {
      setRemoveSubmitting(false)
    }
  }

  /* ── Render Helpers ─────────────────────────────────────────────────────── */

  function renderRoleBadge(role: string) {
    const r = (role || '').toLowerCase()
    switch (r) {
      case 'admin':
        return (
          <span
            className="badge rounded-pill px-2 py-1 fw-semibold d-inline-flex align-items-center"
            style={{ backgroundColor: '#f3e8ff', color: '#6b21a8', border: '1px solid #e9d5ff', fontSize: '0.74rem' }}
          >
            <i className="bi bi-shield-lock-fill me-1" />
            Admin
          </span>
        )
      case 'manager':
        return (
          <span
            className="badge rounded-pill px-2 py-1 fw-semibold d-inline-flex align-items-center"
            style={{ backgroundColor: '#e0f2fe', color: '#0369a1', border: '1px solid #bae6fd', fontSize: '0.74rem' }}
          >
            <i className="bi bi-briefcase-fill me-1" />
            Manager
          </span>
        )
      case 'staff':
      case 'attendant':
      default:
        return (
          <span
            className="badge rounded-pill px-2 py-1 fw-semibold d-inline-flex align-items-center"
            style={{ backgroundColor: '#ecfdf5', color: '#047857', border: '1px solid #a7f3d0', fontSize: '0.74rem' }}
          >
            <i className="bi bi-person-workspace me-1" />
            Staff
          </span>
        )
    }
  }

  function renderStatusBadge(status: string, isOnline?: boolean) {
    const s = (status || '').toLowerCase()
    return (
      <div className="d-flex flex-column gap-1 align-items-start">
        {s === 'active' ? (
          <span className="badge bg-success-subtle text-success border border-success-subtle px-2 py-1 d-inline-flex align-items-center" style={{ fontSize: '0.74rem' }}>
            <i className="bi bi-check-circle-fill me-1" />
            Active
          </span>
        ) : s === 'deleted' || s === 'removed' ? (
          <span className="badge bg-secondary-subtle text-secondary border border-secondary-subtle px-2 py-1 d-inline-flex align-items-center" style={{ fontSize: '0.74rem' }}>
            <i className="bi bi-trash-fill me-1" />
            Deleted
          </span>
        ) : (
          <span className="badge bg-danger-subtle text-danger border border-danger-subtle px-2 py-1 d-inline-flex align-items-center" style={{ fontSize: '0.74rem' }}>
            <i className="bi bi-lock-fill me-1" />
            Locked
          </span>
        )}
        {s === 'active' && (
          <span
            className={`badge ${
              isOnline
                ? 'bg-success-subtle text-success border border-success-subtle'
                : 'bg-light text-muted border'
            } d-inline-flex align-items-center`}
            style={{ fontSize: '0.67rem', padding: '0.12rem 0.38rem' }}
            title={isOnline ? 'Currently active online session' : 'Currently offline'}
          >
            <i
              className={`bi ${isOnline ? 'bi-circle-fill text-success' : 'bi-circle text-muted'} me-1`}
              style={{ fontSize: '0.52rem' }}
            />
            {isOnline ? 'Online' : 'Offline'}
          </span>
        )}
      </div>
    )
  }

  /* ── Render ─────────────────────────────────────────────────────────────── */

  return (
    <>
      <header className="sp-page-header">
        <div>
          <h1>Staff Management</h1>
          <p>Create accounts, edit profile details, lock access, and update staff roles.</p>
        </div>
        <button type="button" className="btn sp-btn-teal" onClick={() => setAddOpen(true)}>
          <i className="bi bi-person-plus-fill me-2" />
          Add Staff
        </button>
      </header>

      <Alert message={alert.message} type={alert.type} />

      {/* Top 4 Stat Metric Cards (Clean, standard SmartParking card style) */}
      <section className="row g-3 my-1 mb-4">
        <div className="col-6 col-md-3">
          <div className="sp-card p-3 h-100">
            <span className="small text-muted fw-bold text-uppercase d-block" style={{ fontSize: '0.72rem', letterSpacing: '0.5px' }}>
              Total Staff
            </span>
            <h2 className="fs-2 fw-bold my-1 text-dark">{metrics?.totalStaff ?? totalCount}</h2>
            <small className="text-muted" style={{ fontSize: '0.73rem' }}>All registered employees</small>
          </div>
        </div>

        <div className="col-6 col-md-3">
          <div className="sp-card p-3 h-100">
            <span className="small text-muted fw-bold text-uppercase d-block" style={{ fontSize: '0.72rem', letterSpacing: '0.5px' }}>
              Active Staff
            </span>
            <h2 className="fs-2 fw-bold my-1 text-success">{metrics?.activeStaff ?? activeCount}</h2>
            <small className="text-muted" style={{ fontSize: '0.73rem' }}>Operational & authorized</small>
          </div>
        </div>

        <div className="col-6 col-md-3">
          <div className="sp-card p-3 h-100">
            <span className="small text-muted fw-bold text-uppercase d-block" style={{ fontSize: '0.72rem', letterSpacing: '0.5px' }}>
              Locked
            </span>
            <h2 className="fs-2 fw-bold my-1 text-danger">{metrics?.lockedStaff ?? lockedCount}</h2>
            <small className="text-muted" style={{ fontSize: '0.73rem' }}>Suspended access</small>
          </div>
        </div>

        <div className="col-6 col-md-3">
          <div className="sp-card p-3 h-100">
            <span className="small text-muted fw-bold text-uppercase d-block" style={{ fontSize: '0.72rem', letterSpacing: '0.5px' }}>
              Logins Today
            </span>
            <h2 className="fs-2 fw-bold my-1 text-info">{metrics?.loginsToday ?? 0}</h2>
            <small className="text-muted" style={{ fontSize: '0.73rem' }}>Recorded in audit logs</small>
          </div>
        </div>
      </section>

      {/* Main Staff Accounts Table & Filter Toolbar */}
      <section className="sp-card p-4">
        {/* Header with Title and Top-Right Role Counts Summary */}
        <div className="d-flex justify-content-between align-items-center mb-3 flex-wrap gap-2">
          <div>
            <h2 className="h5 m-0 fw-bold text-dark">Employee Accounts</h2>
            <p className="text-muted small mb-0 mt-1">
              Showing {filtered.length} of {staff.length} registered staff members
            </p>
          </div>
          <div className="d-flex align-items-center gap-2">
            <span
              className="badge px-2 py-1 fw-semibold"
              style={{ backgroundColor: '#f3e8ff', color: '#6b21a8', border: '1px solid #e9d5ff', fontSize: '0.75rem' }}
            >
              <i className="bi bi-shield-lock-fill me-1" />
              <strong>{metrics?.adminsCount ?? adminsCount}</strong> Admin{(metrics?.adminsCount ?? adminsCount) === 1 ? '' : 's'}
            </span>
            <span
              className="badge px-2 py-1 fw-semibold"
              style={{ backgroundColor: '#e0f2fe', color: '#0369a1', border: '1px solid #bae6fd', fontSize: '0.75rem' }}
            >
              <i className="bi bi-briefcase-fill me-1" />
              <strong>{metrics?.managersCount ?? managersCount}</strong> Manager{(metrics?.managersCount ?? managersCount) === 1 ? '' : 's'}
            </span>
            <span
              className="badge px-2 py-1 fw-semibold"
              style={{ backgroundColor: '#ecfdf5', color: '#047857', border: '1px solid #a7f3d0', fontSize: '0.75rem' }}
            >
              <i className="bi bi-person-workspace me-1" />
              <strong>{metrics?.staffCount ?? staffCount}</strong> Staff
            </span>
          </div>
        </div>

        {/* Two-Row Filter Suite */}
        {/* Row 1: Search Inputs */}
        <div
          style={{
            display: 'grid',
            gridTemplateColumns: 'repeat(3, 1fr)',
            gap: '8px',
            marginBottom: '8px',
          }}
        >
          <div>
            <label className="text-muted small fw-bold mb-1 d-block" style={{ fontSize: '0.72rem', letterSpacing: '0.5px' }}>
              NAME
            </label>
            <div className="input-group input-group-sm">
              <span className="input-group-text bg-white text-muted border-end-0" style={{ padding: '0.25rem 0.5rem' }}>
                <i className="bi bi-person" />
              </span>
              <input
                type="search"
                className="form-control form-control-sm border-start-0"
                placeholder="Search staff name..."
                value={nameSearch}
                onChange={(e) => setNameSearch(e.target.value)}
                style={{ fontSize: '0.8rem' }}
              />
            </div>
          </div>
          <div>
            <label className="text-muted small fw-bold mb-1 d-block" style={{ fontSize: '0.72rem', letterSpacing: '0.5px' }}>
              PHONE
            </label>
            <div className="input-group input-group-sm">
              <span className="input-group-text bg-white text-muted border-end-0" style={{ padding: '0.25rem 0.5rem' }}>
                <i className="bi bi-telephone" />
              </span>
              <input
                type="search"
                className="form-control form-control-sm border-start-0"
                placeholder="Search phone number..."
                value={phoneSearch}
                onChange={(e) => setPhoneSearch(e.target.value)}
                style={{ fontSize: '0.8rem' }}
              />
            </div>
          </div>
          <div>
            <label className="text-muted small fw-bold mb-1 d-block" style={{ fontSize: '0.72rem', letterSpacing: '0.5px' }}>
              EMAIL
            </label>
            <div className="input-group input-group-sm">
              <span className="input-group-text bg-white text-muted border-end-0" style={{ padding: '0.25rem 0.5rem' }}>
                <i className="bi bi-envelope" />
              </span>
              <input
                type="search"
                className="form-control form-control-sm border-start-0"
                placeholder="Search email address..."
                value={emailSearch}
                onChange={(e) => setEmailSearch(e.target.value)}
                style={{ fontSize: '0.8rem' }}
              />
            </div>
          </div>
        </div>

        {/* Row 2: Dropdowns, Dates, Spacer, and Stacked Buttons */}
        <div
          style={{
            display: 'grid',
            gridTemplateColumns: 'minmax(130px, 1fr) minmax(130px, 1fr) minmax(280px, 2.2fr) 1fr auto',
            gap: '8px',
            alignItems: 'end',
            marginBottom: '14px',
          }}
        >
          <div>
            <label className="text-muted small fw-bold mb-1 d-block" style={{ fontSize: '0.72rem', letterSpacing: '0.5px' }}>
              ROLE
            </label>
            <select
              className="form-select form-select-sm"
              value={roleFilter}
              onChange={(e) => setRoleFilter(e.target.value)}
              style={{ fontSize: '0.8rem' }}
            >
              <option value="ALL">All Roles</option>
              <option value="ADMIN">Admin</option>
              <option value="MANAGER">Manager</option>
              <option value="STAFF">Staff</option>
            </select>
          </div>
          <div>
            <label className="text-muted small fw-bold mb-1 d-block" style={{ fontSize: '0.72rem', letterSpacing: '0.5px' }}>
              STATUS
            </label>
            <select
              className="form-select form-select-sm"
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value)}
              style={{ fontSize: '0.8rem' }}
            >
              <option value="ALL">All Statuses</option>
              <option value="ACTIVE">Active</option>
              <option value="LOCKED">Locked</option>
              <option value="DELETED">Deleted</option>
            </select>
          </div>
          <div>
            <label className="text-muted small fw-bold mb-1 d-block" style={{ fontSize: '0.72rem', letterSpacing: '0.5px' }}>
              CREATED AT
            </label>
            <div className="d-flex align-items-center gap-1">
              <input
                type="date"
                className="form-control form-control-sm"
                value={startDate}
                onChange={(e) => setStartDate(e.target.value)}
                style={{ fontSize: '0.8rem' }}
                title="Account creation start date"
              />
              <span className="text-muted small fw-bold px-1" style={{ fontSize: '0.75rem' }}>→</span>
              <input
                type="date"
                className="form-control form-control-sm"
                value={endDate}
                onChange={(e) => setEndDate(e.target.value)}
                style={{ fontSize: '0.8rem' }}
                title="Account creation end date"
              />
            </div>
          </div>
          <div />
          <div className="d-flex flex-column justify-content-end align-items-end" style={{ minWidth: '88px', minHeight: '48px' }}>
            <div style={{ height: '16px', marginBottom: '2px' }}>
              {hasActiveFilters && (
                <button
                  type="button"
                  className="btn btn-link btn-sm p-0 text-decoration-none text-muted d-inline-flex align-items-center gap-1"
                  onClick={resetFilters}
                  style={{ fontSize: '0.72rem', fontWeight: 600, lineHeight: '1' }}
                >
                  <i className="bi bi-x-circle" />
                  Reset
                </button>
              )}
            </div>
            <button
              type="button"
              className="btn btn-light border btn-sm w-100 d-flex align-items-center justify-content-center"
              onClick={() => void loadStaff()}
              style={{ fontSize: '0.78rem', padding: '0.2rem 0.5rem', height: '32px' }}
            >
              <i className="bi bi-arrow-clockwise me-1" />
              Refresh
            </button>
          </div>
        </div>

        {/* Data Table */}
        <div className="sp-table-wrap">
          <table className="table table-hover align-middle mb-0" style={{ fontSize: '0.81rem' }}>
            <thead className="table-light">
              <tr style={{ fontSize: '0.73rem', letterSpacing: '0.5px' }}>
                <ThSort label="ID" sortKey="staff_id" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} style={{ width: '50px' }} />
                <ThSort label="NAME" sortKey="name" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} />
                <ThSort label="PHONE" sortKey="phone" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} style={{ width: '115px' }} />
                <ThSort label="EMAIL" sortKey="email" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} />
                <ThSort label="ROLE" sortKey="role" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} style={{ width: '90px' }} />
                <ThSort label="STATUS" sortKey="status" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} style={{ width: '90px' }} />
                <ThSort label="CREATED AT" sortKey="create_at" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} style={{ width: '135px' }} />
                <th className="text-end pe-3" style={{ width: '90px' }}>ACTIONS</th>
              </tr>
            </thead>
            <tbody>
              {loading && (
                <tr>
                  <td colSpan={8} className="text-center text-muted py-4">
                    <div className="spinner-border spinner-border-sm text-primary me-2" role="status" />
                    Loading staff accounts...
                  </td>
                </tr>
              )}
              {!loading && !sortedStaff.length && (
                <tr>
                  <td colSpan={8} className="text-center text-muted py-4">
                    <i className="bi bi-inbox fs-4 d-block mb-1 text-secondary" />
                    No staff members match the selected filters.
                  </td>
                </tr>
              )}
              {!loading &&
                sortedStaff.map((row) => {
                  const isActive = row.status.toLowerCase() === 'active'
                  const isDeleted = row.status.toLowerCase() === 'deleted' || row.status.toLowerCase() === 'removed'
                  const isSelf = currentAdminId != null && row.staff_id === currentAdminId
                  const isPeerAdmin = (row.role || '').toLowerCase() === 'admin' && !isSelf
                  const isOnline = Boolean(row.is_online)

                  return (
                    <tr key={row.staff_id}>
                      <td className="fw-bold text-muted">#{row.staff_id}</td>
                      <td className="fw-semibold text-dark">
                        <div className="d-flex align-items-center gap-1 flex-wrap">
                          <span>{row.name}</span>
                          {isSelf && (
                            <span className="badge bg-primary-subtle text-primary border border-primary-subtle" style={{ fontSize: '0.67rem' }}>
                              You
                            </span>
                          )}
                        </div>
                      </td>
                      <td>{row.phone || '-'}</td>
                      <td style={{ wordBreak: 'break-all' }}>{row.email}</td>
                      <td>{renderRoleBadge(row.role)}</td>
                      <td>{renderStatusBadge(row.status, isOnline)}</td>
                      <td className="text-muted text-nowrap" style={{ fontSize: '0.76rem' }}>
                        {formatDate(row.create_at)}
                      </td>
                      <td className="text-end pe-2" style={{ width: '90px' }}>
                        {isPeerAdmin ? (
                          <span
                            className="badge bg-secondary-subtle text-secondary border d-inline-flex align-items-center justify-content-center"
                            style={{ fontSize: '0.69rem', padding: '0.22rem 0.4rem', whiteSpace: 'nowrap' }}
                            title="Admin Protected — Administrator accounts cannot be modified or managed by peer administrators."
                          >
                            <i className="bi bi-shield-lock me-1" />
                            Protected
                          </span>
                        ) : isSelf ? (
                          <div className="d-flex flex-column gap-1 align-items-end" style={{ width: '76px', marginLeft: 'auto' }}>
                            <button
                              type="button"
                              className="btn btn-sm btn-light border w-100 d-flex align-items-center justify-content-center"
                              style={{ fontSize: '0.71rem', padding: '0.15rem 0.35rem' }}
                              onClick={() => navigate('/admin/profile')}
                              title="Go to your personal Profile settings"
                            >
                              <i className="bi bi-person-gear me-1 text-primary" />
                              Profile
                            </button>
                          </div>
                        ) : !isDeleted ? (
                          <div className="d-flex flex-column gap-1 align-items-end" style={{ width: '76px', marginLeft: 'auto' }}>
                            <button
                              type="button"
                              className="btn btn-sm btn-light border w-100 d-flex align-items-center justify-content-center"
                              style={{ fontSize: '0.71rem', padding: '0.15rem 0.35rem' }}
                              onClick={() => setEditing(row)}
                              disabled={isOnline}
                              title={isOnline ? 'Cannot edit account details while staff member is actively online.' : 'Edit Profile & Role'}
                            >
                              <i className={`bi ${isOnline ? 'bi-lock-fill me-1 text-muted' : 'bi-pencil-square me-1'}`} />
                              Edit
                            </button>
                            <button
                              type="button"
                              className={`btn btn-sm w-100 d-flex align-items-center justify-content-center ${
                                isActive ? 'btn-outline-danger' : 'btn-outline-success'
                              }`}
                              style={{ fontSize: '0.71rem', padding: '0.15rem 0.35rem' }}
                              onClick={() => {
                                if (isActive) {
                                  setLocking(row)
                                  setLockReason('')
                                } else {
                                  void handleUnlock(row)
                                }
                              }}
                              title={isActive ? 'Lock Account' : 'Unlock Account'}
                            >
                              <i className={`bi ${isActive ? 'bi-lock-fill' : 'bi-unlock-fill'} me-1`} />
                              {isActive ? 'Lock' : 'Unlock'}
                            </button>
                            <button
                              type="button"
                              className="btn btn-sm btn-outline-secondary w-100 d-flex align-items-center justify-content-center"
                              style={{ fontSize: '0.71rem', padding: '0.15rem 0.35rem' }}
                              onClick={() => { setRemoving(row); setRemoveReason('') }}
                              title="Remove Account"
                            >
                              <i className="bi bi-trash3 me-1 text-danger" />
                              Remove
                            </button>
                          </div>
                        ) : (
                          <span className="text-muted small fst-italic" style={{ fontSize: '0.73rem' }}>
                            Deactivated
                          </span>
                        )}
                      </td>
                    </tr>
                  )
                })}
            </tbody>
          </table>
        </div>
      </section>

      {/* Add Staff Modal */}
      {addOpen && (
        <Modal onClose={() => { setAddOpen(false); setAddErrors({}) }}>
          <form onSubmit={createStaff}>
            <ModalHeader title="Add Staff Member" close={() => { setAddOpen(false); setAddErrors({}) }} />
            <div className="sp-modal-body">
              <Field id="addName" name="name" label="Full Name" maxLength={100} required error={addErrors.name} />
              <Field id="addPhone" name="phone" label="Phone Number" maxLength={15} error={addErrors.phone} />
              <Field id="addEmail" name="email" label="Email Address" type="email" maxLength={100} required error={addErrors.email} />
              <label className="form-label fw-semibold" htmlFor="addRole">
                Assigned Role <span className="text-danger">*</span>
              </label>
              <select className="form-select mb-3" id="addRole" name="role" defaultValue="staff">
                {ROLES.map((role) => (
                  <option key={role} value={role}>
                    {titleCase(role)}
                  </option>
                ))}
              </select>
              <Field
                id="addPassword"
                name="password"
                label="Initial Password"
                type="password"
                minLength={3}
                maxLength={30}
                required
                last
              />
            </div>
            <ModalFooter close={() => setAddOpen(false)} busy={submitting} label="Create Account" />
          </form>
        </Modal>
      )}

      {/* Edit Staff Modal (Includes Safe Role Modification) */}
      {editing && (
        <Modal onClose={() => { setEditing(null); setEditErrors({}) }}>
          <form onSubmit={updateStaff}>
            <ModalHeader title="Edit Staff Member" close={() => { setEditing(null); setEditErrors({}) }} />
            <div className="sp-modal-body">
              <input type="hidden" name="staff_id" value={editing.staff_id} />
              <Field
                id="editName"
                name="name"
                label="Full Name"
                maxLength={100}
                defaultValue={editing.name}
                required
                error={editErrors.name}
              />
              <Field
                id="editPhone"
                name="phone"
                label="Phone Number"
                maxLength={15}
                defaultValue={editing.phone || ''}
                error={editErrors.phone}
              />
              <Field
                id="editEmail"
                name="email"
                label="Email Address"
                type="email"
                maxLength={100}
                defaultValue={editing.email}
                required
                error={editErrors.email}
              />
              <label className="form-label fw-semibold" htmlFor="editRole">
                Assigned Role <span className="text-danger">*</span>
              </label>
              <select
                className="form-select mb-3"
                id="editRole"
                name="role"
                defaultValue={editing.role.toLowerCase() === 'attendant' ? 'staff' : editing.role.toLowerCase()}
              >
                {ROLES.map((role) => (
                  <option key={role} value={role}>
                    {titleCase(role)}
                  </option>
                ))}
              </select>
            </div>
            <ModalFooter close={() => setEditing(null)} busy={submitting} label="Save Changes" />
          </form>
        </Modal>
      )}

      {/* Lock / Suspend Staff Account Modal (Requires Reason, Sends Email) */}
      {locking && (
        <Modal onClose={() => { setLocking(null); setLockReason('') }}>
          <form onSubmit={handleConfirmLock}>
            <ModalHeader title="Suspend Staff Account" close={() => { setLocking(null); setLockReason('') }} />
            <div className="sp-modal-body">
              <div className="alert alert-warning d-flex align-items-start gap-2 mb-3" style={{ fontSize: '0.85rem' }}>
                <i className="bi bi-lock-fill fs-5 mt-1 flex-shrink-0 text-warning" />
                <div>
                  <strong>Account Access Suspension</strong>
                  <p className="mb-0 mt-1">
                    You are about to suspend <strong>{locking.name}</strong> ({locking.email}). Their system and gate access will be temporarily locked, and an official suspension notice email will be delivered to their address with the reason provided below.
                  </p>
                </div>
              </div>

              <div className="mb-3 p-3 bg-light rounded border" style={{ fontSize: '0.82rem' }}>
                <div className="row g-2">
                  <div className="col-4 text-muted fw-bold">EMPLOYEE:</div>
                  <div className="col-8 fw-semibold text-dark">{locking.name} (ID #{locking.staff_id})</div>
                  <div className="col-4 text-muted fw-bold">ROLE:</div>
                  <div className="col-8">{titleCase(locking.role)}</div>
                  <div className="col-4 text-muted fw-bold">EMAIL:</div>
                  <div className="col-8 text-break">{locking.email}</div>
                </div>
              </div>

              <label className="form-label fw-semibold" htmlFor="lockReason">
                Reason for Account Suspension <span className="text-danger">*</span>
              </label>
              <textarea
                id="lockReason"
                className="form-control"
                rows={3}
                value={lockReason}
                onChange={(e) => setLockReason(e.target.value)}
                placeholder="Please explain the reason for suspending this account (e.g. pending investigation, schedule hiatus, security precaution)..."
                required
                maxLength={500}
              />
              <div className="form-text text-muted mt-1" style={{ fontSize: '0.75rem' }}>
                This reason will be included in the suspension notice email sent to <strong>{locking.email}</strong> and saved to audit logs.
              </div>
            </div>
            <div className="modal-footer border-top px-4 py-3 d-flex justify-content-between">
              <button
                type="button"
                className="btn btn-light border"
                onClick={() => { setLocking(null); setLockReason('') }}
                disabled={lockSubmitting}
              >
                Cancel
              </button>
              <button
                type="submit"
                className="btn btn-warning text-dark fw-semibold"
                disabled={lockSubmitting || !lockReason.trim()}
              >
                {lockSubmitting ? (
                  <>
                    <span className="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true" />
                    Locking...
                  </>
                ) : (
                  <>
                    <i className="bi bi-lock-fill me-1" />
                    Confirm & Lock Account
                  </>
                )}
              </button>
            </div>
          </form>
        </Modal>
      )}

      {/* Remove Staff Account Modal (Requires Reason, Sends Email) */}
      {removing && (
        <Modal onClose={() => { setRemoving(null); setRemoveReason('') }}>
          <form onSubmit={handleConfirmRemove}>
            <ModalHeader title="Remove Staff Account" close={() => { setRemoving(null); setRemoveReason('') }} />
            <div className="sp-modal-body">
              <div className="alert alert-danger d-flex align-items-start gap-2 mb-3" style={{ fontSize: '0.85rem' }}>
                <i className="bi bi-exclamation-triangle-fill fs-5 mt-1 flex-shrink-0" />
                <div>
                  <strong>Warning: Deactivating Employee Account</strong>
                  <p className="mb-0 mt-1">
                    You are about to remove <strong>{removing.name}</strong> ({removing.email}). This will deactivate their login access and send an official notification email to their address with the reason provided below.
                  </p>
                </div>
              </div>

              <div className="mb-3 p-3 bg-light rounded border" style={{ fontSize: '0.82rem' }}>
                <div className="row g-2">
                  <div className="col-4 text-muted fw-bold">EMPLOYEE:</div>
                  <div className="col-8 fw-semibold text-dark">{removing.name} (ID #{removing.staff_id})</div>
                  <div className="col-4 text-muted fw-bold">ROLE:</div>
                  <div className="col-8">{titleCase(removing.role)}</div>
                  <div className="col-4 text-muted fw-bold">EMAIL:</div>
                  <div className="col-8 text-break">{removing.email}</div>
                </div>
              </div>

              <label className="form-label fw-semibold" htmlFor="removalReason">
                Reason for Account Removal <span className="text-danger">*</span>
              </label>
              <textarea
                id="removalReason"
                className="form-control"
                rows={3}
                value={removeReason}
                onChange={(e) => setRemoveReason(e.target.value)}
                placeholder="Please explain the reason for deactivating this account (e.g. contract termination, resignation, policy violation)..."
                required
                maxLength={500}
              />
              <div className="form-text text-muted mt-1" style={{ fontSize: '0.75rem' }}>
                This reason will be included in the deactivation email sent to <strong>{removing.email}</strong> and saved to audit logs.
              </div>
            </div>
            <div className="modal-footer border-top px-4 py-3 d-flex justify-content-between">
              <button
                type="button"
                className="btn btn-light border"
                onClick={() => { setRemoving(null); setRemoveReason('') }}
                disabled={removeSubmitting}
              >
                Cancel
              </button>
              <button
                type="submit"
                className="btn btn-danger"
                disabled={removeSubmitting || !removeReason.trim()}
              >
                {removeSubmitting ? (
                  <>
                    <span className="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true" />
                    Removing...
                  </>
                ) : (
                  <>
                    <i className="bi bi-trash3-fill me-1" />
                    Confirm Removal
                  </>
                )}
              </button>
            </div>
          </form>
        </Modal>
      )}
    </>
  )
}

/* ── Helper Input Component ──────────────────────────────────────────────── */

function Field({
  error,
  last = false,
  label,
  ...props
}: React.InputHTMLAttributes<HTMLInputElement> & { error?: string; label: string; last?: boolean }) {
  return (
    <>
      <label className="form-label fw-semibold" htmlFor={props.id}>
        {label}
      </label>
      <input className={`form-control${error ? ' is-invalid' : ''}${last ? '' : ' mb-1'}`} {...props} />
      {error ? (
        <div className={`invalid-feedback d-block${last ? '' : ' mb-3'}`}>{error}</div>
      ) : last ? null : (
        <div className="mb-3" />
      )}
    </>
  )
}
