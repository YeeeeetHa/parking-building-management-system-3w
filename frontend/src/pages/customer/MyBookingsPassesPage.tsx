import { useCallback, useEffect, useMemo, useState } from 'react'
import { useNavigate, useLocation } from 'react-router-dom'
import { useCustomerAuth } from '../../hooks/useCustomerAuth'
import NavBar from '../../components/NavBar'
import { apiUrl } from '../admin/adminApi'
import { ENDPOINTS } from '../../api/endpoints'
import styles from './MyBookingsPassesPage.module.css'

/* ── Types ─────────────────────────────────────────────────────────────── */

type BookingRecord = {
  bookingId: number
  vehicleTypeName: string
  licensePlate: string
  targetTime: string
  departureTime: string
  createdAt: string
  status: string
  bookingType?: string
  sourceType?: string
}

type Tone = 'active' | 'occupied' | 'canceled' | 'checkedOut' | 'overdue'
type StatusMeta = { label: string; tone: Tone }

/* ── Constants ─────────────────────────────────────────────────────────── */

const ACTIVE_BOOKING = ['confirmed', 'pending-approval', 'needs-review', 'active', 'occupied']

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
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [group, setGroup] = useState<'active' | 'finished'>('active')
  const [typeFilter, setTypeFilter] = useState<'all' | 'online'>('all')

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

  const loadBookings = useCallback(async (silent = false) => {
    if (!isAuthenticated || !token) return
    if (!silent) {
      setLoading(true)
      setError('')
    }
    try {
      const bookRes = await fetch(apiUrl(ENDPOINTS.customer.bookings), { headers: authHeaders })

      if (bookRes.ok) {
        const data = await bookRes.json()
        if (data.success && Array.isArray(data.bookings)) setBookings(data.bookings)
      }
    } catch {
      if (!silent) setError('Could not load your bookings.')
    } finally {
      if (!silent) setLoading(false)
    }
  }, [isAuthenticated, token, authHeaders])

  useEffect(() => {
    if (!isAuthenticated || !token) {
      setLoading(false)
      return
    }
    void loadBookings()
    const timer = setInterval(() => { void loadBookings(true) }, 15000)
    return () => clearInterval(timer)
  }, [isAuthenticated, token, loadBookings])

  const activeBookings = bookings.filter((b) => ACTIVE_BOOKING.includes(String(b.status).toLowerCase()))
  const finishedBookings = bookings.filter((b) => !ACTIVE_BOOKING.includes(String(b.status).toLowerCase()))

  const filteredActiveBookings = useMemo(() => {
    return activeBookings
      .filter((b) => {
        if (typeFilter === 'all') return true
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
        if (typeFilter === 'online') {
          return !b.bookingType || b.bookingType === 'ACCOUNT_LINKED' || b.bookingType === 'GUEST'
        }
        return true
      })
      .sort((a, b) => new Date(b.targetTime).getTime() - new Date(a.targetTime).getTime())
  }, [finishedBookings, typeFilter])

  if (!isAuthenticated) {
    return null
  }

  return (
    <div className={styles.page}>
      <NavBar />

      <main className={styles.workspace}>
        <div className={`sp-route-content ${styles.shell}`}>
          <div className={styles.heading}>
            <span className={styles.eyebrow}>Account activity</span>
            <h1>My Bookings</h1>
            <p>View your active and completed parking bookings.</p>
          </div>

          <div className="d-flex flex-wrap gap-3 justify-content-between align-items-center mb-4">
            <div className={styles.tabs} role="tablist" aria-label="Booking groups">
              <button
                type="button"
                role="tab"
                aria-selected={group === 'active'}
                className={`${styles.tabBtn} ${group === 'active' ? styles.tabActive : ''}`}
                onClick={() => setGroup('active')}
              >
                Unused / In use
                <span className={styles.tabCount}>{activeBookings.length}</span>
              </button>
              <button
                type="button"
                role="tab"
                aria-selected={group === 'finished'}
                className={`${styles.tabBtn} ${group === 'finished' ? styles.tabActive : ''}`}
                onClick={() => setGroup('finished')}
              >
                Used / Finished
                <span className={styles.tabCount}>{finishedBookings.length}</span>
              </button>
            </div>

            <div className="d-flex gap-2 align-items-center">
              <button
                type="button"
                className="btn btn-outline-secondary btn-sm d-inline-flex align-items-center gap-1"
                title="Refresh now (auto-refreshes every 15 seconds)"
                onClick={() => void loadBookings()}
              >
                <i className="bi bi-arrow-clockwise" /> Refresh
              </button>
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
              </select>
            </div>
          </div>

          {error && <div className="alert alert-danger" role="alert" style={{ borderRadius: 12, fontSize: '0.88rem' }}>{error}</div>}

          {loading ? (
            <div className={styles.loading}>
              <span className="spinner-border spinner-border-sm" role="status" />
              <span>Loading your bookings…</span>
            </div>
          ) : group === 'active' ? (
            <div className={styles.cardList}>
              {filteredActiveBookings.map((b) => (
                <BookingCard
                  key={`b-${b.bookingId}`}
                  booking={b}
                />
              ))}
              {filteredActiveBookings.length === 0 && (
                <div className={styles.emptyState}>
                  <i className="bi bi-inbox" />
                  <span>No active bookings matching current filter.</span>
                </div>
              )}
            </div>
          ) : (
            <div className={styles.cardList}>
              {filteredFinishedBookings.map((b) => (
                <BookingCard
                  key={`b-${b.bookingId}`}
                  booking={b}
                />
              ))}
              {filteredFinishedBookings.length === 0 && (
                <div className={styles.emptyState}>
                  <i className="bi bi-inbox" />
                  <span>No used or finished bookings matching current filter.</span>
                </div>
              )}
            </div>
          )}
        </div>
      </main>
    </div>
  )
}

/* ── Sub-components ─────────────────────────────────────────────────────── */

function BookingCard({
  booking: b,
}: {
  booking: BookingRecord
}) {
  const meta = bookingMeta(b.status)

  return (
    <div className={styles.bookingCard}>
      <div className={`${styles.statusStripe} ${STRIPE_CLASSES[meta.tone]}`} />

      <div className={styles.bookingIcon}>
        <i className="bi bi-car-front-fill" />
      </div>

      <div className={styles.bookingInfo}>
        <span className={styles.bookingTitle}>Booking #{b.bookingId}</span>
        <span className={styles.bookingLocation}>{b.licensePlate || '—'}</span>
      </div>

      <div className={styles.bookingColumn}>
        <span className={styles.infoLabel}>Vehicle Type</span>
        <span className={styles.infoValue}>{b.vehicleTypeName || '—'}</span>
      </div>

      <div className={styles.bookingColumn}>
        <span className={styles.infoLabel}>Arrival</span>
        <span className={styles.infoValue}>{fmt(b.targetTime)}</span>
        <span className={styles.infoLabel} style={{ marginTop: '0.6rem' }}>Departure</span>
        <span className={styles.infoValue}>{fmt(b.departureTime)}</span>
      </div>

      <span className={`${styles.badgeBase} ${BADGE_CLASSES[meta.tone]}`}>{meta.label}</span>
    </div>
  )
}
