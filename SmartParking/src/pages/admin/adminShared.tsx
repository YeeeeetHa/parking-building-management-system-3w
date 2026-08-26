import { useEffect, useRef, useState, type ReactNode } from 'react'
import type { SortDirection } from '../../hooks/useTableSort'
import { createPortal } from 'react-dom'
import { AnimatePresence, motion, useReducedMotion } from 'framer-motion'
import { NavLink, useLocation, useNavigate, useOutlet } from 'react-router-dom'
import { clearAuth, getAuthToken, readSession, requestJson } from './adminApi'
import NotificationBell from '../../components/NotificationBell'
import {
  addDays,
  formatDayShort,
  formatRangeClock,
  listMyCurrent,
  toDateKey,
  type MyCurrentResponse,
  type StaffAssignment,
} from './shiftAssignmentApi'
import './adminPages.css'
import {
  modalBackdropVariants,
  modalPanelVariants,
  pageVariants,
  toastSlideVariants,
} from '../../motion/presets'

const navItems = [
  ['/admin/dashboard', 'bi-grid-1x2-fill', 'System Overview', ['manager']],
  ['/admin/bookings', 'bi-calendar-check-fill', 'Bookings', ['manager', 'staff', 'attendant']],
  ['/admin/monthly-passes', 'bi-card-checklist', 'Monthly Passes', ['manager']],
  ['/admin/facility', 'bi-buildings-fill', 'Facility Management', ['admin']],
  ['/admin/vehicle-tracking', 'bi-geo-alt-fill', 'Vehicle Tracking', ['manager']],
  ['/admin/vehicles', 'bi-car-front-fill', 'Registered Vehicles', ['manager']],
  ['/admin/reports', 'bi-file-earmark-bar-graph-fill', 'Reports', ['manager']],
  ['/admin/customer-feedback', 'bi-chat-dots-fill', 'Customer Feedback', ['manager', 'staff']],
  ['/staff/issues', 'bi-exclamation-triangle-fill', 'Customer Issues', ['manager']],
  ['/admin/refund-exceptions', 'bi-exclamation-diamond-fill', 'Refund Logs', ['manager']],
  ['/admin/customers', 'bi-person-badge-fill', 'Customer Accounts', ['manager']],
  ['/admin/shift-assignment', 'bi-calendar2-week-fill', 'Shift Assignment', ['manager']],
  ['/admin/staff-management', 'bi-people-fill', 'Staff Management', ['admin']],
  ['/staff/blacklist', 'bi-person-fill-slash', 'Blacklist & Reports', ['admin', 'manager']],
  ['/admin/audit-logs', 'bi-journal-text', 'System Audit Logs', ['admin']],
  ['/admin/system-config', 'bi-gear-fill', 'System Config', ['admin', 'manager']],
] as const

const staffNavItems = [
  ['/staff/dashboard', 'bi-grid-1x2-fill', 'Dashboard', ['manager', 'staff', 'attendant']],
  ['/staff/schedule', 'bi-calendar2-week-fill', 'My Schedule', ['staff', 'attendant']],
  ['/staff/walk-in', 'bi-car-front-fill', 'Walk-in Check-in', ['manager', 'staff', 'attendant']],
  ['/staff/book', 'bi-calendar-plus-fill', 'Create Booking', ['manager', 'staff']],
  ['/staff/qr-scanner', 'bi-qr-code-scan', 'QR Check-in / Check-out', ['staff', 'attendant']],
  ['/admin/vehicle-tracking', 'bi-geo-alt-fill', 'Vehicle Tracking', ['manager', 'staff', 'attendant']],
  ['/admin/customer-feedback', 'bi-chat-dots-fill', 'Customer Feedback', ['manager', 'staff']],
  ['/staff/issues', 'bi-exclamation-triangle-fill', 'Customer Issues', ['manager', 'staff', 'attendant']],
  ['/admin/customers', 'bi-person-badge-fill', 'Customer Accounts', ['manager']],
  ['/staff/blacklist', 'bi-person-fill-slash', 'Blacklist & Reports', ['manager', 'staff', 'attendant']],
] as const

function upcomingWhen(row: StaffAssignment): string {
  const startKey = String(row.startAt).slice(0, 10)
  const today = toDateKey(new Date())
  const time = String(row.startAt).slice(11, 16)
  if (startKey === today) return `Today ${time}`
  if (startKey === addDays(today, 1)) return `Tomorrow ${time}`
  return `${formatDayShort(startKey).weekday} ${time}`
}

function shiftChipLabel(data: MyCurrentResponse | null): { text: string; live: boolean } {
  if (!data) return { text: 'My Schedule', live: false }
  if (data.current) {
    const loc = data.current.floorCode || data.current.areaCode || data.current.buildingCode || ''
    const hours = formatRangeClock(data.current.startAt, data.current.endAt)
    return { text: loc ? `On duty · ${loc} · ${hours}` : `On duty · ${hours}`, live: true }
  }
  if (data.next) return { text: `Next · ${upcomingWhen(data.next)}`, live: false }
  return { text: 'Off today', live: false }
}

function StaffShiftChip() {
  const [snapshot, setSnapshot] = useState<MyCurrentResponse | null>(null)

  useEffect(() => {
    let mounted = true
    async function load() {
      try {
        const data = await listMyCurrent()
        if (mounted) setSnapshot(data)
      } catch {
        /* layout chip is best-effort */
      }
    }
    void load()
    const timer = window.setInterval(() => void load(), 60_000)
    return () => {
      mounted = false
      window.clearInterval(timer)
    }
  }, [])

  const chip = shiftChipLabel(snapshot)
  return (
    <NavLink
      to="/staff/schedule"
      className={`sp-header-shift-chip${chip.live ? ' is-live' : ''}`}
      title={chip.text}
    >
      <i className="bi bi-clock-history" />
      <span className="sp-header-shift-chip-text">{chip.text}</span>
    </NavLink>
  )
}

/* ── Component Definition ───────────────────────────────────── */
// Defines the AdminLayout component, managing its local state and rendering
export function AdminLayout({ headerAction }: { headerAction?: ReactNode } = {}) {
  const navigate = useNavigate()
  const location = useLocation()
  const locationRef = useRef(location)
  locationRef.current = location
  const outlet = useOutlet()
  const reduceMotion = useReducedMotion() === true
  // Holds the state for accountOpen and tracks its changes
  const [accountOpen, setAccountOpen] = useState(false)
  const [sidebarCollapsed, setSidebarCollapsed] = useState(() => {
    try {
      return localStorage.getItem('sp_sidebar_collapsed') === 'true'
    } catch {
      return false
    }
  })
  const accountMenuRef = useRef<HTMLDivElement>(null)
  const session = readSession()
  const name = session.name || session.fullName || session.username || session.email || 'Parking User'
  const role = session.role || session.staffRole || 'Signed in'
  const normalizedRole = role.trim().toLowerCase()
  const initial = name.trim().charAt(0).toUpperCase() || 'P'
  const usesStaffNavigation = normalizedRole === 'staff' || normalizedRole === 'attendant'
  const visibleNavItems = usesStaffNavigation
    ? staffNavItems.filter(([, , , allowedRoles]) => allowedRoles.some((allowed) => allowed === normalizedRole))
    : navItems.filter(([, , , allowedRoles]) => (allowedRoles as readonly string[]).some((allowed) => allowed === normalizedRole))

  /* ── Effect Hook ───────────────────────────────────────────── */
  // Session ping once when the ops shell mounts — not on every tab change.
  useEffect(() => {
    const token = getAuthToken()
    const redirectToLogin = () => {
      const { pathname, search } = locationRef.current
      navigate(`/login?redirect=${encodeURIComponent(pathname + search)}`, { replace: true })
    }
    if (!token) {
      clearAuth()
      redirectToLogin()
      return
    }
    fetch(`/api/v1/staff/dashboard`, {
      headers: { Authorization: 'Bearer ' + token },
      credentials: 'same-origin',
    }).then((res) => {
      if (res.status === 401) {
        clearAuth()
        redirectToLogin()
      }
    }).catch(() => {
      // Network error – ignore, let the page's own data-fetching handle it
    })
  }, [navigate])

  useEffect(() => {
    if (!accountOpen) return

    const closeOnOutsideClick = (event: PointerEvent) => {
      if (!accountMenuRef.current?.contains(event.target as Node)) {
        setAccountOpen(false)
      }
    }
    const closeOnEscape = (event: KeyboardEvent) => {
      if (event.key === 'Escape') setAccountOpen(false)
    }

    document.addEventListener('pointerdown', closeOnOutsideClick)
    document.addEventListener('keydown', closeOnEscape)
    return () => {
      document.removeEventListener('pointerdown', closeOnOutsideClick)
      document.removeEventListener('keydown', closeOnEscape)
    }
  }, [accountOpen])

  /* ── Event Handler ─────────────────────────────────────────── */
  // Handles the logout action, processes inputs and state
  async function logout() {
    try { await requestJson('/api/v1/auth/logout', { method: 'POST' }) } catch { /* local logout still completes */ }
    sessionStorage.clear()
    localStorage.clear()
    navigate('/login', { replace: true })
  }

  function toggleSidebar() {
    setSidebarCollapsed((collapsed) => {
      const next = !collapsed
      try {
        localStorage.setItem('sp_sidebar_collapsed', String(next))
      } catch {}
      return next
    })
  }

  /* ── Render ────────────────────────────────────────────────── */
  // Renders the user interface and passes down props
  return <div className={`sp-admin-page ${sidebarCollapsed ? 'sp-sidebar-collapsed' : ''}`}>
    <aside className="sp-admin-sidebar">
      <div><div className="sp-brand"><div className="sp-brand-main"><div className="sp-brand-icon">P</div><div className="sp-brand-copy"><strong>SmartParking</strong><small>Management System</small></div></div><button type="button" className="sp-sidebar-toggle" aria-label={sidebarCollapsed ? 'Expand sidebar' : 'Collapse sidebar'} aria-pressed={sidebarCollapsed} onClick={toggleSidebar}><i className={`bi ${sidebarCollapsed ? 'bi-chevron-right' : 'bi-chevron-left'}`} /></button></div>
        <nav className="sp-admin-nav" aria-label={usesStaffNavigation ? 'Staff navigation' : 'Admin navigation'}>{visibleNavItems.map(([to, icon, label]) => <NavLink key={to} to={to} title={sidebarCollapsed ? label : undefined} className={({ isActive }) => isActive ? 'active' : ''}><i className={`bi ${icon}`} /><span>{label}</span></NavLink>)}</nav>
      </div>
      <NavLink className="sp-account-link" to="/admin/profile" title={sidebarCollapsed ? 'Account' : undefined}><i className="bi bi-person-circle" /><span>Account</span></NavLink>
    </aside>
    <main className="sp-admin-content">
      <div className={`sp-account-host ${headerAction ? 'has-action' : ''}`}>
        <div id="sp-account-page-actions" className="sp-account-page-actions" />
        {headerAction}
        <div className="d-flex align-items-center gap-2">
          {usesStaffNavigation ? <StaffShiftChip /> : null}
          <NotificationBell />
          <div className="sp-account-menu" ref={accountMenuRef} onMouseEnter={() => setAccountOpen(true)} onMouseLeave={() => setAccountOpen(false)}>
            <button type="button" className="sp-account-button" aria-label="Account menu" aria-expanded={accountOpen} onClick={() => setAccountOpen((open) => !open)}>{initial}</button>
            {accountOpen && <div className="sp-account-popover"><div className="sp-account-profile"><span>{initial}</span><div><strong>{name}</strong><small>{role}</small></div></div><button type="button" onClick={() => void logout()}><i className="bi bi-box-arrow-left me-2" />Log out</button></div>}
          </div>
        </div>
      </div>
      <AnimatePresence mode="wait" initial={false}>
        <motion.div
          key={location.pathname}
          className="sp-admin-view"
          variants={pageVariants('ops', reduceMotion)}
          initial="initial"
          animate="enter"
          exit={reduceMotion ? undefined : 'exit'}
        >
          {outlet}
        </motion.div>
      </AnimatePresence>
    </main>
  </div>
}

/* ── Component Definition ───────────────────────────────────── */
// Defines the Modal component, managing its local state and rendering
export function Modal({ children, onClose, size = '', className = '' }: {
  children: ReactNode
  onClose: () => void
  size?: 'lg' | ''
  className?: string
}) {
  /* ── Effect Hook ───────────────────────────────────────────── */
  // Triggers on dependency changes to perform component side effects
  useEffect(() => {
    /* ── Event Handler ─────────────────────────────────────────── */
    // Manages the close execution logic
    const close = (event: KeyboardEvent) => { if (event.key === 'Escape') onClose() }
    document.addEventListener('keydown', close)
    /* ── Render ────────────────────────────────────────────────── */
    // Renders the user interface and passes down props
    return () => document.removeEventListener('keydown', close)
  }, [onClose])

  useEffect(() => {
    const previousOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    return () => {
      document.body.style.overflow = previousOverflow
    }
  }, [])
  const reduceMotion = useReducedMotion() === true
  /* ── Render ────────────────────────────────────────────────── */
  // Renders the user interface and passes down props
  return createPortal(
    <motion.div
      className="sp-modal-backdrop sp-modal-motion"
      role="presentation"
      variants={modalBackdropVariants(reduceMotion)}
      initial="initial"
      animate="animate"
      onMouseDown={(event: React.MouseEvent<HTMLDivElement>) => { if (event.target === event.currentTarget) onClose() }}
    >
      <motion.div
        className={`sp-modal sp-modal-motion ${size ? `sp-modal-${size}` : ''} ${className}`.trim()}
        role="dialog"
        aria-modal="true"
        variants={modalPanelVariants(reduceMotion)}
        initial="initial"
        animate="animate"
      >
        {children}
      </motion.div>
    </motion.div>,
    document.body,
  )
}

/* ── Component Definition ───────────────────────────────────── */
// Defines the Alert component, managing its local state and rendering
export function Alert({ message, type = 'danger', onClose }: { message: string; type?: 'danger' | 'success' | 'warning'; onClose?: () => void }) {
  return message ? (
    <div className={`alert alert-${type} alert-dismissible fade show rounded-4 p-3`} role="alert">
      {message}
      {onClose && (
        <button type="button" className="btn-close" onClick={onClose} aria-label="Close" />
      )}
    </div>
  ) : null
}

/** Floating toast notification — always visible regardless of scroll position. */
export function Toast({ message, type = 'success' }: { message: string; type?: 'success' | 'danger' }) {
  const reduceMotion = useReducedMotion() === true
  const colors = type === 'danger'
    ? { bg: '#fef2f2', border: '#fecaca', text: '#991b1b' }
    : { bg: '#f0fdf4', border: '#86efac', text: '#166534' }
  return createPortal(
    <AnimatePresence>
      {message ? (
        <motion.div
          key={`${type}:${message}`}
          className="sp-toast sp-toast-js"
          role="status"
          variants={toastSlideVariants(reduceMotion)}
          initial="initial"
          animate="animate"
          exit={reduceMotion ? undefined : 'exit'}
          style={{ background: colors.bg, borderColor: colors.border, color: colors.text }}
        >
          <i className={`bi bi-${type === 'danger' ? 'exclamation-triangle' : 'check-circle'} me-2`}></i>
          {message}
        </motion.div>
      ) : null}
    </AnimatePresence>,
    document.body,
  )
}

/** Centered modal popup with a message, icon, and close button. */
export function MessageModal({ message, type, onClose }: {
  message: string
  type: 'success' | 'danger'
  onClose: () => void
}) {
  const icon = type === 'danger' ? 'bi-exclamation-triangle text-danger' : 'bi-check-circle text-success'
  return (
    <Modal onClose={onClose}>
      <div className="p-4 text-center" style={{ minWidth: 320 }}>
        <i className={`bi ${icon} display-3 mb-3 d-block`}></i>
        <p className="fs-5 mb-4">{message}</p>
        <button className="btn sp-btn-teal px-4" onClick={onClose}>Close</button>
      </div>
    </Modal>
  )
}

/**
 * Shared modal header. Standardizes the duplicated header pattern
 * used in StaffManagementPage, RefundExceptionsPage, etc.
 */
/* ── Component Definition ───────────────────────────────────── */
// Defines the ModalHeader component, managing its local state and rendering
export function ModalHeader({ close, title }: { close: () => void; title: string }) {
  /* ── Render ────────────────────────────────────────────────── */
  // Renders the user interface and passes down props
  return (
    <div className="sp-modal-header">
      <h2>{title}</h2>
      <button type="button" aria-label="Close" onClick={close}>
        &times;
      </button>
    </div>
  )
}

function buildPageWindow(current: number, totalPages: number): Array<number | 'ellipsis'> {
  if (totalPages <= 7) {
    return Array.from({ length: Math.max(0, totalPages) }, (_, i) => i + 1)
  }
  const pages = new Set<number>()
  pages.add(1)
  pages.add(totalPages)
  for (let p = current - 1; p <= current + 1; p++) {
    if (p >= 1 && p <= totalPages) pages.add(p)
  }
  const sorted = [...pages].sort((a, b) => a - b)
  const items: Array<number | 'ellipsis'> = []
  for (let i = 0; i < sorted.length; i++) {
    if (i > 0 && sorted[i] - sorted[i - 1] > 1) items.push('ellipsis')
    items.push(sorted[i])
  }
  return items
}

/**
 * Windowed pager + page-size selector for admin tables.
 * Hides page buttons when there is only one page; summary and size control stay visible.
 */
export function AdminPagination({
  page,
  pageSize,
  total,
  totalPages,
  onPageChange,
  onPageSizeChange,
  pageSizeOptions = [10, 25, 50],
  summaryLabel = 'accounts',
}: {
  page: number
  pageSize: number
  total: number
  totalPages: number
  onPageChange: (page: number) => void
  onPageSizeChange: (size: number) => void
  pageSizeOptions?: number[]
  summaryLabel?: string
}) {
  const from = total === 0 ? 0 : (page - 1) * pageSize + 1
  const to = Math.min(page * pageSize, total)
  const items = buildPageWindow(page, totalPages)

  return (
    <div className="sp-admin-pagination">
      <span className="sp-admin-pagination-summary text-muted small">
        Showing {from}-{to} of {total} {summaryLabel}
      </span>
      {totalPages > 1 && (
        <ul className="pagination pagination-sm m-0">
          <li className={`page-item ${page <= 1 ? 'disabled' : ''}`}>
            <button
              type="button"
              className="page-link"
              aria-label="Previous page"
              disabled={page <= 1}
              onClick={() => onPageChange(page - 1)}
            >
              &laquo;
            </button>
          </li>
          {items.map((item, index) =>
            item === 'ellipsis' ? (
              <li key={`ellipsis-${index}`} className="page-item disabled">
                <span className="page-link">&hellip;</span>
              </li>
            ) : (
              <li key={item} className={`page-item ${page === item ? 'active' : ''}`}>
                <button type="button" className="page-link" onClick={() => onPageChange(item)}>
                  {item}
                </button>
              </li>
            ),
          )}
          <li className={`page-item ${page >= totalPages ? 'disabled' : ''}`}>
            <button
              type="button"
              className="page-link"
              aria-label="Next page"
              disabled={page >= totalPages}
              onClick={() => onPageChange(page + 1)}
            >
              &raquo;
            </button>
          </li>
        </ul>
      )}
      <label className="sp-admin-pagination-size small text-muted mb-0 d-flex align-items-center gap-2">
        <span className="text-nowrap">Rows</span>
        <select
          className="form-select form-select-sm"
          style={{ width: '4.75rem' }}
          value={pageSize}
          onChange={(e) => onPageSizeChange(Number(e.target.value))}
          aria-label="Rows per page"
        >
          {pageSizeOptions.map((size) => (
            <option key={size} value={size}>{size}</option>
          ))}
        </select>
      </label>
    </div>
  )
}

/**
 * Shared modal footer with Cancel + Save button pair.
 * Standardizes the duplicated footer pattern across 5+ admin pages.
 */
/* ── Component Definition ───────────────────────────────────── */
// Defines the ModalFooter component, managing its local state and rendering
export function ModalFooter({ busy, close, label }: { busy: boolean; close: () => void; label: string }) {
  /* ── Render ────────────────────────────────────────────────── */
  // Renders the user interface and passes down props
  return (
    <div className="sp-modal-footer">
      <button type="button" className="btn btn-outline-secondary" onClick={close} disabled={busy}>
        Cancel
      </button>
      <button type="submit" className="btn sp-btn-teal" disabled={busy}>
        {busy ? 'Saving...' : label}
      </button>
    </div>
  )
}

/**
 * Full-screen lightbox that previews an attachment in place (no new tab).
 * Supports images, videos, and a fallback for other file types.
 */
export function AttachmentLightbox({ fileName, filePath, fileType, onClose }: {
  fileName: string
  filePath: string
  fileType: string
  onClose: () => void
}) {
  /* ── Effect Hook ───────────────────────────────────────────── */
  // Triggers on dependency changes to perform component side effects
  useEffect(() => {
    const close = (event: KeyboardEvent) => { if (event.key === 'Escape') onClose() }
    document.addEventListener('keydown', close)
    return () => document.removeEventListener('keydown', close)
  }, [onClose])

  useEffect(() => {
    const previousOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    return () => {
      document.body.style.overflow = previousOverflow
    }
  }, [])

  const isImage = fileType.startsWith('image/')
  const isVideo = fileType.startsWith('video/')
  const isPdf = fileType === 'application/pdf' || filePath.toLowerCase().endsWith('.pdf')

  return createPortal(
    <div
      className="sp-attachment-lightbox"
      role="presentation"
      onMouseDown={(event) => { if (event.target === event.currentTarget) onClose() }}
    >
      <button type="button" className="sp-attachment-lightbox-close" onClick={onClose} aria-label="Close preview">
        &times;
      </button>
      <div className="sp-attachment-lightbox-body" style={isPdf ? { width: '85vw', height: '85vh' } : undefined}>
        {isImage && <img src={filePath} alt={fileName} />}
        {isVideo && <video src={filePath} controls autoPlay />}
        {isPdf && (
          <iframe
            src={filePath}
            title={fileName}
            style={{ width: '100%', height: '100%', border: 'none', borderRadius: '8px', background: '#fff' }}
          />
        )}
        {!isImage && !isVideo && !isPdf && (
          <div className="sp-attachment-lightbox-file">
            <i className="bi bi-file-earmark-text" style={{ fontSize: '3rem' }} />
            <p className="mb-0">{fileName}</p>
            <a href={filePath} target="_blank" rel="noopener noreferrer" className="btn btn-outline-light">
              Open file
            </a>
          </div>
        )}
      </div>
    </div>,
    document.body,
  )
}

/* ── Universal Table Sorting Helpers ────────────────────────── */

import { useTableSort } from '../../hooks/useTableSort'
export { useTableSort, type SortDirection }

export function ThSort({
  label,
  sortKey,
  currentSortKey,
  currentSortDir,
  onSort,
  style,
  className = '',
  align = 'start',
}: {
  label: string
  sortKey: string
  currentSortKey: string
  currentSortDir: SortDirection
  onSort: (key: string) => void
  style?: React.CSSProperties
  className?: string
  align?: 'start' | 'center' | 'end'
}) {
  const isActive = currentSortKey === sortKey
  const justifyClass = align === 'end' ? 'justify-content-end' : align === 'center' ? 'justify-content-center' : 'justify-content-start'

  return (
    <th
      style={{ cursor: 'pointer', userSelect: 'none', transition: 'background-color 0.15s ease', ...style }}
      className={`th-sortable ${isActive ? 'th-sort-active text-primary' : ''} ${className}`.trim()}
      onClick={() => onSort(sortKey)}
      title={`Sort by ${label} (${isActive && currentSortDir === 'asc' ? 'descending' : 'ascending'})`}
    >
      <div className={`d-inline-flex align-items-center gap-1 ${justifyClass} w-100`}>
        <span>{label}</span>
        <span className={`sp-sort-triangles ${isActive ? (currentSortDir === 'asc' ? 'sort-asc' : 'sort-desc') : ''}`} aria-hidden="true">
          <span className="sp-tri sp-tri-up" />
          <span className="sp-tri sp-tri-down" />
        </span>
      </div>
    </th>
  )
}

