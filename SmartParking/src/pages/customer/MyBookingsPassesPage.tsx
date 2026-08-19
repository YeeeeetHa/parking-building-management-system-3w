import { useCallback, useEffect, useMemo, useRef, useState, type FormEvent } from 'react'
import { Link, useNavigate, useLocation } from 'react-router-dom'
import QRCode from 'qrcode'
import { useCustomerAuth } from '../../hooks/useCustomerAuth'
import NavBar from '../../components/NavBar'
import ParkingAssistantChat from '../../components/ParkingAssistantChat'
import { apiUrl } from '../admin/adminApi'
import styles from './MyBookingsPassesPage.module.css'

/* ── Types ─────────────────────────────────────────────────────────────── */

type BookingRecord = {
  bookingId: number
  slotCode: string
  areaCode: string
  floorName: string
  buildingName: string
  vehicleTypeName: string
  licensePlate: string
  targetTime: string
  departureTime: string
  createdAt: string
  status: string
  paymentMethod: string
  bookingType?: string
  sourceType?: string
}

type PassRecord = {
  passId: number
  passCode: string
  licensePlate: string
  vehicleType: string
  status: string
  startDate: string
  endDate: string
  planName?: string
  amountPaid: number
}

type ReportTarget = { kind: 'booking' | 'pass'; id: number; label: string }
type Tone = 'active' | 'occupied' | 'canceled' | 'checkedOut' | 'overdue'
type StatusMeta = { label: string; tone: Tone }

/* ── Constants ─────────────────────────────────────────────────────────── */

const ISSUE_TYPES = [
  { value: 'occupied_slot', label: 'My booked slot was occupied' },
  { value: 'cannot_checkout', label: 'I can not checkout using my ticket' },
  { value: 'lost_ticket', label: 'I lost my ticket' },
  { value: 'slot_maintenance', label: 'Slot is in maintenance' },
] as const

const ACTIVE_BOOKING = ['confirmed', 'pending-approval', 'needs-review', 'active', 'occupied']
const ACTIVE_PASS = ['pending_payment', 'active']

const BOOKING_META: Record<string, StatusMeta> = {
  confirmed: { label: 'Unused', tone: 'active' },
  'pending-approval': { label: 'Unused', tone: 'active' },
  'needs-review': { label: 'Unused', tone: 'active' },
  active: { label: 'Unused', tone: 'active' },
  occupied: { label: 'Checked In', tone: 'occupied' },
  completed: { label: 'Checked Out', tone: 'checkedOut' },
  cancelled: { label: 'Cancelled', tone: 'canceled' },
  expired: { label: 'Expired', tone: 'overdue' },
}

const PASS_META: Record<string, StatusMeta> = {
  pending_payment: { label: 'Pending Payment', tone: 'active' },
  active: { label: 'Active', tone: 'occupied' },
  expired: { label: 'Expired', tone: 'overdue' },
  suspended: { label: 'Suspended', tone: 'canceled' },
  cancelled: { label: 'Cancelled', tone: 'checkedOut' },
}

const STRIPE_CLASSES: Record<Tone, string> = {
  active: styles.stripeActive,
  occupied: styles.stripeOccupied,
  canceled: styles.stripeCanceled,
  checkedOut: styles.stripeCheckedOut,
  overdue: styles.stripeOverdue,
}

const BADGE_CLASSES: Record<Tone, string> = {
  active: styles.badgeActive,
  occupied: styles.badgeOccupied,
  canceled: styles.badgeCanceled,
  checkedOut: styles.badgeCheckedOut,
  overdue: styles.badgeOverdue,
}

function bookingMeta(status: string): StatusMeta {
  return BOOKING_META[String(status).toLowerCase()] ?? { label: String(status), tone: 'active' }
}

function passMeta(status: string): StatusMeta {
  return PASS_META[String(status).toLowerCase()] ?? { label: String(status), tone: 'active' }
}

function fmt(value: string): string {
  if (!value) return '-'
  const d = new Date(String(value).replace(' ', 'T'))
  return Number.isNaN(d.getTime()) ? value : d.toLocaleString('vi-VN')
}

/* ── Component ─────────────────────────────────────────────────────────── */

export default function MyBookingsPassesPage() {
  const { isAuthenticated, token } = useCustomerAuth()
  const navigate = useNavigate()
  const location = useLocation()

  const [bookings, setBookings] = useState<BookingRecord[]>([])
  const [passes, setPasses] = useState<PassRecord[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [group, setGroup] = useState<'active' | 'finished'>('active')
  const [typeFilter, setTypeFilter] = useState<'all' | 'online' | 'walk_in' | 'monthly_pass'>('all')

  // Report-issue modal state
  const [target, setTarget] = useState<ReportTarget | null>(null)
  const [issueType, setIssueType] = useState('')
  const [description, setDescription] = useState('')
  const [files, setFiles] = useState<File[]>([])
  const [submitting, setSubmitting] = useState(false)
  const [alert, setAlert] = useState<{ type: 'success' | 'danger'; message: string } | null>(null)
  const reportFileInputRef = useRef<HTMLInputElement>(null)

  // "Use booking" QR modal state
  const [useBookingId, setUseBookingId] = useState<number | null>(null)
  const [useQr, setUseQr] = useState<{ qrText: string; ticketCode?: string; expiresInSeconds?: number } | null>(null)
  const [useQrLoading, setUseQrLoading] = useState(false)
  const [useQrError, setUseQrError] = useState('')
  const [useQrSecondsLeft, setUseQrSecondsLeft] = useState(0)
  const useQrCanvasRef = useRef<HTMLCanvasElement>(null)

  // Stable headers object — avoids re-running effects on every render.
  const authHeaders = useMemo<Record<string, string>>(() => {
    const headers: Record<string, string> = {}
    if (isAuthenticated && token) headers.Authorization = `Bearer ${token}`
    return headers
  }, [isAuthenticated, token])

  // Redirect guests to the customer login page instead of showing an inline prompt.
  useEffect(() => {
    if (!isAuthenticated) {
      navigate('/customer/login', { replace: true, state: { from: location.pathname + location.search } })
    }
  }, [isAuthenticated, navigate, location.pathname, location.search])

  useEffect(() => {
    if (!isAuthenticated || !token) {
      setLoading(false)
      return
    }
    let cancelled = false

    const load = async () => {
      setLoading(true)
      setError('')
      try {
        const [bookRes, passRes] = await Promise.all([
          fetch(apiUrl('/api/v1/customer/auth/bookings'), { headers: authHeaders }),
          fetch(apiUrl('/api/v1/monthly-pass/my-passes'), { headers: authHeaders }),
        ])

        if (bookRes.ok) {
          const data = await bookRes.json()
          if (data.success && Array.isArray(data.bookings)) setBookings(data.bookings)
        }
        if (passRes.ok) {
          const data = await passRes.json()
          if (data.success && Array.isArray(data.passes)) setPasses(data.passes)
        }
      } catch {
        if (!cancelled) setError('Could not load your bookings or monthly passes.')
      } finally {
        if (!cancelled) setLoading(false)
      }
    }

    load()
    return () => { cancelled = true }
  }, [isAuthenticated, token, authHeaders])

  const activeBookings = bookings.filter((b) => ACTIVE_BOOKING.includes(String(b.status).toLowerCase()))
  const finishedBookings = bookings.filter((b) => !ACTIVE_BOOKING.includes(String(b.status).toLowerCase()))
  const activePasses = passes.filter((p) => ACTIVE_PASS.includes(String(p.status).toLowerCase()))
  const finishedPasses = passes.filter((p) => !ACTIVE_PASS.includes(String(p.status).toLowerCase()))

  const filteredActiveBookings = useMemo(() => {
    return activeBookings
      .filter((b) => {
        if (typeFilter === 'all') return true
        if (typeFilter === 'walk_in') return b.bookingType === 'WALK_IN'
        if (typeFilter === 'monthly_pass') return b.bookingType === 'MONTHLY_PASS'
        if (typeFilter === 'online') {
          return !b.bookingType || b.bookingType === 'ACCOUNT_LINKED' || b.bookingType === 'GUEST'
        }
        return true
      })
      .sort((a, b) => new Date(b.targetTime).getTime() - new Date(a.targetTime).getTime())
  }, [activeBookings, typeFilter])

  const filteredFinishedBookings = useMemo(() => {
    return finishedBookings
      .filter((b) => {
        if (typeFilter === 'all') return true
        if (typeFilter === 'walk_in') return b.bookingType === 'WALK_IN'
        if (typeFilter === 'monthly_pass') return b.bookingType === 'MONTHLY_PASS'
        if (typeFilter === 'online') {
          return !b.bookingType || b.bookingType === 'ACCOUNT_LINKED' || b.bookingType === 'GUEST'
        }
        return true
      })
      .sort((a, b) => new Date(b.targetTime).getTime() - new Date(a.targetTime).getTime())
  }, [finishedBookings, typeFilter])

  const displayedPasses = useMemo(() => {
    if (typeFilter !== 'all') return []
    const list = group === 'active' ? activePasses : finishedPasses
    return [...list].sort((a, b) => new Date(b.startDate).getTime() - new Date(a.startDate).getTime())
  }, [typeFilter, group, activePasses, finishedPasses])

  function openReport(kind: 'booking' | 'pass', id: number, label: string) {
    setTarget({ kind, id, label })
    setIssueType('')
    setDescription('')
    setFiles([])
    setAlert(null)
  }

  function handleIssueFiles(selected: FileList | null) {
    if (!selected) return
    const incoming = Array.from(selected).filter(
      (f) => f.type.startsWith('image/') || f.type.startsWith('video/'),
    )
    setFiles((prev) => [...prev, ...incoming].slice(0, 5))
  }

  function removeIssueFile(index: number) {
    setFiles((prev) => prev.filter((_, i) => i !== index))
  }

  const handlePayPending = async (passId: number) => {
    try {
      const activeToken = token || localStorage.getItem('sp_cust_token') || ''
      const payload = new URLSearchParams()
      payload.append('passId', String(passId))

      const res = await fetch(apiUrl('/api/v1/monthly-pass/pay-pending'), {
        method: 'POST',
        headers: {
          'Content-Type': 'application/x-www-form-urlencoded',
          'Authorization': `Bearer ${activeToken}`,
        },
        body: payload.toString(),
      })
      const data = await res.json().catch(() => ({}))
      if (res.ok && data.success) {
        if (data.requiresRedirect && data.paymentUrl) {
          window.location.href = data.paymentUrl
          return
        }
      } else {
        setError(data.message || 'Failed to initiate payment.')
      }
    } catch {
      setError('Network error while initiating payment.')
    }
  }

  async function submitIssue(e: FormEvent) {
    e.preventDefault()
    if (!target) return
    if (!issueType || !description.trim()) {
      setAlert({ type: 'danger', message: 'Please choose an issue type and describe the problem.' })
      return
    }
    setSubmitting(true)
    setAlert(null)
    try {
      const formData = new FormData()
      formData.append('issueType', issueType)
      formData.append('description', description.trim())
      if (target.kind === 'booking') formData.append('bookingId', String(target.id))
      else formData.append('passId', String(target.id))
      files.forEach((file) => formData.append('attachments', file))

      const res = await fetch(apiUrl('/api/v1/customer/issues/create'), {
        method: 'POST',
        headers: { ...authHeaders },
        body: formData,
      })
      const data = await res.json()
      if (res.ok && data.success) {
        setTarget(null)
        setAlert({ type: 'success', message: `Issue #${data.customerIssueId} submitted. Our staff will contact you.` })
      } else {
        setAlert({ type: 'danger', message: data.message || 'Could not submit the issue.' })
      }
    } catch {
      setAlert({ type: 'danger', message: 'Could not connect to the server.' })
    } finally {
      setSubmitting(false)
    }
  }

  const loadUseQr = useCallback(async (bookingId: number) => {
    setUseQrLoading(true)
    setUseQrError('')
    try {
      const res = await fetch(apiUrl(`/api/v1/customer/auth/ticket-qr?bookingId=${bookingId}`), { headers: authHeaders })
      const json = await res.json()
      if (res.ok && json.success && json.qrText) {
        setUseQr(json)
      } else {
        setUseQrError(json?.message || 'Unable to load the QR code.')
      }
    } catch {
      setUseQrError('Unable to load the QR code. Please try again.')
    } finally {
      setUseQrLoading(false)
    }
  }, [authHeaders])

  const openUseBooking = useCallback((bookingId: number) => {
    setUseBookingId(bookingId)
    setUseQr(null)
    setUseQrError('')
    void loadUseQr(bookingId)
  }, [loadUseQr])

  const closeUseBooking = useCallback(() => {
    setUseBookingId(null)
    setUseQr(null)
    setUseQrError('')
  }, [])

  // Render QR to canvas whenever a new token arrives
  useEffect(() => {
    const canvas = useQrCanvasRef.current
    if (!canvas || !useQr?.qrText) return
    QRCode.toCanvas(canvas, useQr.qrText, { width: 240, margin: 1 }).catch(() => undefined)
  }, [useQr])

  // Countdown that auto-refreshes exactly once per token expiry
  useEffect(() => {
    if (!useBookingId || !useQr?.qrText) {
      setUseQrSecondsLeft(0)
      return
    }
    const ttlSeconds = useQr.expiresInSeconds && useQr.expiresInSeconds > 0 ? useQr.expiresInSeconds : 2
    setUseQrSecondsLeft(ttlSeconds)
    const interval = window.setInterval(() => {
      setUseQrSecondsLeft((remaining) => {
        if (remaining <= 1) {
          void loadUseQr(useBookingId)
          return ttlSeconds
        }
        return remaining - 1
      })
    }, 1000)
    return () => window.clearInterval(interval)
  }, [useQr, useBookingId, loadUseQr])

  if (!isAuthenticated) {
    return null
  }

  return (
    <div className={styles.page}>
      <NavBar />
      <ParkingAssistantChat />

      <main className={styles.workspace}>
        <div className={`sp-route-content ${styles.shell}`}>
          <div className={styles.heading}>
            <span className={styles.eyebrow}>Account activity</span>
            <h1>My Bookings &amp; Passes</h1>
            <p>Use an active booking to enter, or report a problem against any booking or monthly pass.</p>
          </div>

          <div className="d-flex flex-wrap gap-3 justify-content-between align-items-center mb-4">
            <div className={styles.tabs} role="tablist" aria-label="Booking and pass groups">
              <button
                type="button"
                role="tab"
                aria-selected={group === 'active'}
                className={`${styles.tabBtn} ${group === 'active' ? styles.tabActive : ''}`}
                onClick={() => setGroup('active')}
              >
                Unused / In use
                <span className={styles.tabCount}>{activeBookings.length + activePasses.length}</span>
              </button>
              <button
                type="button"
                role="tab"
                aria-selected={group === 'finished'}
                className={`${styles.tabBtn} ${group === 'finished' ? styles.tabActive : ''}`}
                onClick={() => setGroup('finished')}
              >
                Used / Finished
                <span className={styles.tabCount}>{finishedBookings.length + finishedPasses.length}</span>
              </button>
            </div>

            <div className="d-flex gap-2 align-items-center">
              <label htmlFor="typeFilter" className="small fw-semibold text-muted mb-0">Filter Type:</label>
              <select
                id="typeFilter"
                className="form-select form-select-sm text-dark bg-white"
                style={{ width: '170px', borderRadius: '8px', border: '1px solid #cbd5e1' }}
                value={typeFilter}
                onChange={(e) => setTypeFilter(e.target.value as any)}
              >
                <option value="all">All Items</option>
                <option value="online">Online Booking</option>
                <option value="walk_in">Walk-In</option>
                <option value="monthly_pass">Monthly Pass</option>
              </select>
            </div>
          </div>

          {alert && <div className={`alert alert-${alert.type}`} role="alert" style={{ borderRadius: 12, fontSize: '0.88rem' }}>{alert.message}</div>}
          {error && <div className="alert alert-danger" role="alert" style={{ borderRadius: 12, fontSize: '0.88rem' }}>{error}</div>}

          {loading ? (
            <div className={styles.loading}>
              <span className="spinner-border spinner-border-sm" role="status" />
              <span>Loading your bookings and passes…</span>
            </div>
          ) : group === 'active' ? (
            <div className={styles.cardList}>
              {activeBookings.map((b) => {
                const status = String(b.status).toLowerCase()
                return (
                  <BookingCard
                    key={`b-${b.bookingId}`}
                    booking={b}
                    showActions
                    canUse={status === 'active' || status === 'occupied'}
                    onUse={() => openUseBooking(b.bookingId)}
                    onReport={() => openReport('booking', b.bookingId, `Booking #${b.bookingId}`)}
                  />
                )
              })}
              {activePasses.map((p) => (
                <PassCard
                  key={`p-${p.passId}`}
                  pass={p}
                  showManage
                  onReport={() => openReport('pass', p.passId, `Pass ${p.passCode || p.passId}`)}
                  onPay={() => void handlePayPending(p.passId)}
                />
              ))}
              {filteredActiveBookings.length === 0 && displayedPasses.length === 0 && (
                <div className={styles.emptyState}>
                  <i className="bi bi-inbox" />
                  <span>No active bookings or monthly passes matching current filter.</span>
                </div>
              )}
            </div>
          ) : (
            <div className={styles.cardList}>
              {filteredFinishedBookings.map((b) => (
                <BookingCard
                  key={`b-${b.bookingId}`}
                  booking={b}
                  showActions={false}
                />
              ))}
              {displayedPasses.map((p) => (
                <PassCard
                  key={`p-${p.passId}`}
                  pass={p}
                  showManage={false}
                  onReport={() => openReport('pass', p.passId, `Pass ${p.passCode || p.passId}`)}
                />
              ))}
              {filteredFinishedBookings.length === 0 && displayedPasses.length === 0 && (
                <div className={styles.emptyState}>
                  <i className="bi bi-inbox" />
                  <span>No used or finished bookings or passes matching current filter.</span>
                </div>
              )}
            </div>
          )}
        </div>
      </main>

      {/* Report Issue modal */}
      {target && (
        <div className="modal d-block" style={{ background: 'rgba(0,0,0,0.45)' }} role="dialog" aria-modal="true">
          <div className="modal-dialog modal-dialog-centered">
            <div className="modal-content rounded-4">
              <form onSubmit={submitIssue}>
                <div className="modal-header">
                  <h5 className="modal-title">Report Issue — {target.label}</h5>
                  <button type="button" className="btn-close" onClick={() => setTarget(null)} aria-label="Close" />
                </div>
                <div className="modal-body">
                  <label className="form-label fw-semibold">Issue type <span className="text-danger">*</span></label>
                  <select className="form-select mb-3" value={issueType} onChange={(e) => setIssueType(e.target.value)} required>
                    <option value="" disabled>Select an issue type…</option>
                    {ISSUE_TYPES.map((t) => <option key={t.value} value={t.value}>{t.label}</option>)}
                  </select>
                  <label className="form-label fw-semibold">Description <span className="text-danger">*</span></label>
                  <textarea
                    className="form-control"
                    rows={4}
                    maxLength={1000}
                    placeholder="Describe the problem so staff can help you…"
                    value={description}
                    onChange={(e) => setDescription(e.target.value)}
                    required
                  />

                  <label className="form-label fw-semibold mt-3">
                    📎 Attachments <span className="text-muted fw-normal">(optional, max 5 images/videos)</span>
                  </label>
                  <div
                    className="border rounded p-3 text-center"
                    style={{ background: '#f8fafc', cursor: 'pointer' }}
                    onClick={() => reportFileInputRef.current?.click()}
                  >
                    <span style={{ fontSize: '1.2rem' }}>📁</span>
                    <span className="d-block mt-1 small">Click to choose images or videos</span>
                  </div>
                  <input
                    ref={reportFileInputRef}
                    type="file"
                    multiple
                    accept="image/*,video/*"
                    style={{ display: 'none' }}
                    onChange={(e) => { handleIssueFiles(e.target.files); e.target.value = '' }}
                  />
                  {files.length > 0 && (
                    <div className="d-flex flex-wrap gap-2 mt-2">
                      {files.map((file, idx) => (
                        <span key={`${file.name}-${idx}`} className="badge bg-light text-dark border d-inline-flex align-items-center gap-2" style={{ fontSize: '0.75rem' }}>
                          {file.name}
                          <button type="button" className="btn-close" style={{ fontSize: '0.55rem' }} onClick={() => removeIssueFile(idx)} aria-label="Remove file" />
                        </span>
                      ))}
                    </div>
                  )}
                </div>
                <div className="modal-footer">
                  <button type="button" className="btn btn-outline-secondary" onClick={() => setTarget(null)} disabled={submitting}>Cancel</button>
                  <button type="submit" className="btn text-white" style={{ background: '#0f766e' }} disabled={submitting}>
                    {submitting ? 'Submitting…' : 'Submit Issue'}
                  </button>
                </div>
              </form>
            </div>
          </div>
        </div>
      )}

      {/* Use booking QR modal */}
      {useBookingId != null && (
        <div
          className="modal fade show d-block"
          tabIndex={-1}
          role="dialog"
          style={{ backgroundColor: 'rgba(0,0,0,0.55)', zIndex: 1055 }}
          onClick={closeUseBooking}
        >
          <div className="modal-dialog modal-dialog-centered" onClick={(e) => e.stopPropagation()}>
            <div className="modal-content text-dark">
              <div className="modal-header">
                <h5 className="modal-title fw-bold">
                  <i className="bi bi-qr-code me-2" />
                  Use Booking #{useBookingId}
                </h5>
                <button type="button" className="btn-close" onClick={closeUseBooking} aria-label="Close" />
              </div>
              <div className="modal-body text-center">
                {useQrLoading && (
                  <div className="py-4 text-muted">
                    <div className="spinner-border spinner-border-sm me-2" role="status" />
                    Loading QR code…
                  </div>
                )}
                {!useQrLoading && useQrError && (
                  <div className="alert alert-danger">{useQrError}</div>
                )}
                {!useQrLoading && useQr && (
                  <>
                    <canvas ref={useQrCanvasRef} style={{ maxWidth: '100%', height: 'auto' }} />
                    {useQr.ticketCode && (
                      <div className="mt-3">
                        <span className="text-muted small">Ticket code: </span>
                        <code className="fw-bold">{useQr.ticketCode}</code>
                      </div>
                    )}
                    <div className="text-muted small mt-2">
                      {useQrSecondsLeft > 0 ? (
                        <>QR refreshes in {useQrSecondsLeft}s.</>
                      ) : (
                        <>This QR refreshes automatically before it expires.</>
                      )}
                    </div>
                  </>
                )}
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  )
}

/* ── Sub-components ─────────────────────────────────────────────────────── */

function BookingCard({
  booking: b,
  showActions,
  canUse,
  onUse,
  onReport,
}: {
  booking: BookingRecord
  showActions: boolean
  canUse?: boolean
  onUse?: () => void
  onReport?: () => void
}) {
  const meta = bookingMeta(b.status)
  const location = [b.slotCode, b.areaCode, b.floorName, b.buildingName].filter(Boolean).join(' · ')

  return (
    <div className={styles.bookingCard}>
      <div className={`${styles.statusStripe} ${STRIPE_CLASSES[meta.tone]}`} />

      <div className={styles.bookingIcon}>
        <i className="bi bi-car-front-fill" />
      </div>

      <div className={styles.bookingInfo}>
        <span className={styles.bookingTitle}>Booking #{b.bookingId}</span>
        <span className={styles.bookingLocation}>{location || '—'}</span>
      </div>

      <div className={styles.bookingColumn}>
        <span className={styles.infoLabel}>Vehicle Type</span>
        <span className={styles.infoValue}>{b.vehicleTypeName || '—'}</span>
      </div>

      <div className={styles.bookingColumn}>
        <span className={styles.infoLabel}>Arrival</span>
        <span className={styles.infoValue}>{fmt(b.targetTime)}</span>
      </div>

      <span className={`${styles.badgeBase} ${BADGE_CLASSES[meta.tone]}`}>{meta.label}</span>

      {showActions && (
        <div className={styles.bookingActions}>
          {canUse && onUse && (
            <button type="button" className="btn btn-outline-primary btn-sm rounded-pill px-3" onClick={onUse}>
              <i className="bi bi-qr-code me-1" />Use Booking
            </button>
          )}
          {onReport && (
            <button type="button" className="btn btn-outline-danger btn-sm rounded-pill px-3" onClick={onReport}>
              <i className="bi bi-exclamation-triangle me-1" />Report Issue
            </button>
          )}
        </div>
      )}
    </div>
  )
}

function PassCard({
  pass: p,
  showManage,
  onReport,
  onPay,
}: {
  pass: PassRecord
  showManage: boolean
  onReport: () => void
  onPay?: () => void
}) {
  const meta = passMeta(p.status)

  return (
    <div className={styles.passCard}>
      <div className={`${styles.statusStripe} ${STRIPE_CLASSES[meta.tone]}`} />

      <div className="flex-fill">
        <div className="d-flex justify-content-between align-items-start mb-2">
          <div>
            <span className="fw-bold" style={{ fontSize: '0.9rem' }}>{p.passCode || `Pass #${p.passId}`}</span>
            <span className="text-muted ms-2" style={{ fontSize: '0.75rem' }}>{p.planName || 'Monthly Pass'}</span>
          </div>
          <span className={`${styles.badgeBase} ${BADGE_CLASSES[meta.tone]}`}>{meta.label}</span>
        </div>

        <InfoRow label="License Plate" value={p.licensePlate || '-'} />
        <InfoRow label="Valid From" value={fmt(p.startDate)} />
        <InfoRow label="Valid Until" value={fmt(p.endDate)} />
        <InfoRow label="Amount Paid" value={`${Number(p.amountPaid || 0).toLocaleString('vi-VN')} VND`} />

        <div className={styles.actionRow}>
          {p.status.toLowerCase() === 'pending_payment' && onPay && (
            <button type="button" className="btn btn-primary btn-sm rounded-pill px-3" onClick={onPay}>
              <i className="bi bi-credit-card me-1" />Pay Now
            </button>
          )}
          {showManage && (
            <Link to="/customer/my-passes" className="btn btn-outline-primary btn-sm rounded-pill px-3">
              <i className="bi bi-sliders me-1" />Manage
            </Link>
          )}
          <button type="button" className="btn btn-outline-danger btn-sm rounded-pill px-3" onClick={onReport}>
            <i className="bi bi-exclamation-triangle me-1" />Report Issue
          </button>
        </div>
      </div>
    </div>
  )
}

function InfoRow({ label, value }: { label: string; value: string }) {
  return (
    <div className={styles.infoRow}>
      <span className={styles.infoLabel}>{label}</span>
      <span className={styles.infoValue}>{value}</span>
    </div>
  )
}
