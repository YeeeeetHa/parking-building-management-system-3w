import { useState, useEffect, useCallback } from 'react'
import { useNavigate } from 'react-router-dom'
import ParkingAssistantChat from '../../components/ParkingAssistantChat'
import NavBar from '../../components/NavBar'
import FormCard from '../../components/FormCard'
import CaptchaWidget from '../../components/booking/CaptchaWidget'
import { useCustomerAuth } from '../../hooks/useCustomerAuth'
import { formatPaymentMethodLabel, isVnpayPaymentMethod } from '../../utils/paymentMethod'
import styles from './TrackPage.module.css'

/* ── Types & Interfaces ─────────────────────────────────────────────────── */

interface TrackBooking {
  bookingId: number
  ticketId: string
  slotCode: string
  areaCode: string
  vehicleTypeName: string
  licensePlate: string
  targetTime: string
  departureTime: string | null
  status: string
  createdAt: string
  paymentMethod: string
  overstayPenalty?: number
  cancellationReason?: string
  originalAmount?: number | null
  refundAmount?: number | null
  retainedAmount?: number | null
  refundPercentage?: number | null
  refundStatus?: string
  bookingType?: string
  sourceType?: string
}

interface TrackResponse {
  success: boolean
  bookings: TrackBooking[]
  verification?: 'account' | 'otp'
  message?: string
}

interface TrackOtpResponse {
  success: boolean
  maskedEmail?: string
  message?: string
}

type StatusKey = 'active' | 'occupied' | 'canceled' | 'checked-out' | 'overdue'

/* ── Constants & Class Mappings ─────────────────────────────────────────── */

// User-facing display labels corresponding to internal status keys
const STATUS_LABELS: Record<StatusKey, string> = {
  active: 'Pending Arrival',
  occupied: 'Checked In',
  canceled: 'Cancelled',
  'checked-out': 'Checked Out',
  overdue: 'Overdue',
}

// CSS class names for visual status stripes
const STRIPE_CLASSES: Record<StatusKey, string> = {
  active: styles.stripeActive,
  occupied: styles.stripeOccupied,
  canceled: styles.stripeCanceled,
  'checked-out': styles.stripeCheckedOut,
  overdue: styles.stripeOverdue,
}

// CSS class names for status badges
const BADGE_CLASSES: Record<StatusKey, string> = {
  active: styles.badgeActive,
  occupied: styles.badgeOccupied,
  canceled: styles.badgeCanceled,
  'checked-out': styles.badgeCheckedOut,
  overdue: styles.badgeOverdue,
}

/* ── Helper Functions ───────────────────────────────────────────────────── */

/**
 * Maps raw backend status strings and target timestamps to unified UI status categories.
 * Returns a typed StatusKey for consistent rendering.
 */
function resolveStatusKey(booking: TrackBooking): StatusKey {
  const normalized = booking.status.trim().toLowerCase()
  if (normalized === 'cancelled') return 'canceled'
  if (normalized === 'completed') return 'checked-out'
  if (normalized === 'active') {
    const targetDate = new Date(booking.targetTime)
    if (targetDate < new Date()) return 'overdue'
  }
  if (normalized === 'confirmed' || normalized === 'pending-approval' || normalized === 'needs-review') {
    return 'active'
  }
  return (normalized as StatusKey) || 'active'
}

/* ── Component ──────────────────────────────────────────────────────────── */

export default function CustomerTrackPage() {
  const { customer, token, isAuthenticated } = useCustomerAuth()

  /* ── State & Hooks ────────────────────────────────────────────────────── */

  // Holds the user's search query (email or license plate). Pre-filled for logged-in users, editable.
  const [query, setQuery] = useState(customer?.email || '')
  const [otp, setOtp] = useState('')
  const [otpRequested, setOtpRequested] = useState(false)
  const [maskedEmail, setMaskedEmail] = useState('')

  // Holds the list of matching booking records retrieved from the backend. Changes after a successful search.
  const [results, setResults] = useState<TrackBooking[] | null>(null)

  // Controls the loading indicator during the search API call. Changes while waiting for the response.
  const [loading, setLoading] = useState(false)

  // Holds error response or validation message strings. Changes when search fails or input is invalid.
  const [error, setError] = useState('')

  // Tracks whether a search has been executed. Changes to true after the first search attempt.
  const [hasSearched, setHasSearched] = useState(false)

  // Math CAPTCHA for guest lookups (signed-in customers skip it)
  const [captchaEnabled, setCaptchaEnabled] = useState(false)
  const [captchaToken, setCaptchaToken] = useState('')
  const [captchaQuestion, setCaptchaQuestion] = useState('')
  const [captchaAnswer, setCaptchaAnswer] = useState('')

  // Pop-up notification for the OTP send result
  const [toast, setToast] = useState<{ type: 'success' | 'danger'; message: string } | null>(null)

  const navigate = useNavigate()

  // Autofill user contact identifier (email) if customer logs in or profile becomes available
  useEffect(() => {
    if (isAuthenticated && customer) {
      const defaultVal = customer.email || ''
      if (defaultVal && !query) {
        setQuery(defaultVal)
      }
    }
  }, [isAuthenticated, customer, query])

  /* ── CAPTCHA (guest security verification) ───────────────────────────── */
  const loadCaptcha = useCallback(async () => {
    try {
      const res = await fetch('/api/v1/bookings/track/captcha')
      if (res.ok) {
        const data = await res.json()
        if (data.success) {
          setCaptchaEnabled(data.captchaEnabled || false)
          setCaptchaToken(data.captchaToken || '')
          setCaptchaQuestion(data.question || '')
          setCaptchaAnswer('')
        }
      }
    } catch {
      // CAPTCHA unavailable — submission will still be allowed
    }
  }, [])

  useEffect(() => {
    void loadCaptcha()
  }, [loadCaptcha])

  // Auto-dismiss the OTP pop-up after a few seconds
  useEffect(() => {
    if (toast) {
      const timer = window.setTimeout(() => setToast(null), 3500)
      return () => window.clearTimeout(timer)
    }
  }, [toast])

  /* ── Handlers ─────────────────────────────────────────────────────────── */

  /**
   * Caches booking details in session storage and redirects the user to the cancellation page.
   * Triggered when the user clicks the "Cancel Booking" button on a specific booking card.
   */
  const handleCancelClick = useCallback(
    (booking: TrackBooking) => {
      sessionStorage.setItem('smartparking.cancelBooking', JSON.stringify(booking))
      sessionStorage.setItem('smartparking.cancelVerification', query.trim())
      navigate(`/customer/cancel-booking?bookingId=${booking.bookingId}`)
    },
    [navigate, query]
  )

  /**
   * Shows account-owned bookings immediately for signed-in customers. If the
   * search value is not owned by that account, continues with the existing OTP
   * verification flow.
   */
  const requestOtp = useCallback(async () => {
    const trimmed = query.trim()
    if (!trimmed) {
      setError('Please enter your search query.')
      return
    }
    if (!isAuthenticated && captchaEnabled && !captchaAnswer.trim()) {
      setError('Please solve the security verification before submitting.')
      return
    }

    setError('')
    setResults(null)
    setHasSearched(false)
    setLoading(true)

    try {
      if (isAuthenticated && token) {
        const accountBody = new URLSearchParams({ query: trimmed })
        const accountRes = await fetch('/api/v1/bookings/track/account', {
          method: 'POST',
          headers: {
            'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8',
            Authorization: `Bearer ${token}`,
          },
          body: accountBody,
        })
        const accountData: TrackResponse = await accountRes.json()

        if (accountRes.ok && accountData.success) {
          setHasSearched(true)
          setOtpRequested(false)
          setMaskedEmail('')
          setOtp('')
          if (accountData.bookings.length > 0) {
            setResults(accountData.bookings)
          } else {
            setResults(null)
            setError('No Booking Found')
          }
          return
        }

        // A different identifier still uses the public email-OTP workflow.
        if (accountRes.status !== 401 && accountRes.status !== 403) {
          setError(accountData.message || 'Could not retrieve bookings.')
          return
        }
      }

      const body = new URLSearchParams({ query: trimmed })
      if (!isAuthenticated) {
        body.set('captchaToken', captchaToken)
        body.set('captchaAnswer', captchaAnswer.trim())
      }
      const res = await fetch('/api/v1/bookings/track/request-otp', {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8' },
        body,
      })
      const data: TrackOtpResponse = await res.json()

      if (res.ok && data.success) {
        setOtpRequested(true)
        setMaskedEmail(data.maskedEmail || '')
        setOtp('')
        setToast({
          type: 'success',
          message: `Verification code sent to ${data.maskedEmail || 'your email'}. Please check your inbox.`,
        })
      } else {
        setOtpRequested(false)
        setMaskedEmail('')
        setError(data.message || 'Could not send verification code.')
        setToast({
          type: 'danger',
          message: data.message || 'Could not send the verification code. Please try again.',
        })
      }
    } catch {
      setResults(null)
      setOtpRequested(false)
      setMaskedEmail('')
      setError('Network error. Please try again.')
      setToast({
        type: 'danger',
        message: 'Could not send the verification code. Please check your connection and try again.',
      })
    } finally {
      setLoading(false)
      // CAPTCHA tokens are single-use, so issue a fresh challenge after each attempt
      if (!isAuthenticated) void loadCaptcha()
    }
  }, [query, isAuthenticated, token, captchaEnabled, captchaToken, captchaAnswer, loadCaptcha])

  /**
   * Verifies the email code and retrieves matching booking records.
   */
  const verifyOtp = useCallback(async () => {
    const trimmed = query.trim()
    const cleanOtp = otp.replace(/\D/g, '')
    if (!trimmed) {
      setError('Please enter your search query.')
      return
    }
    if (cleanOtp.length !== 6) {
      setError('Please enter the 6-digit OTP.')
      return
    }

    setError('')
    setLoading(true)

    try {
      const body = new URLSearchParams({ query: trimmed, otp: cleanOtp })
      const res = await fetch('/api/v1/bookings/track/verify', {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8' },
        body,
      })
      const data: TrackResponse = await res.json()

      setHasSearched(true)
      if (res.ok && data.success && data.bookings.length > 0) {
        setResults(data.bookings)
      } else if (res.ok && data.success && data.bookings.length === 0) {
        setResults(null)
        setError('No Booking Found')
      } else {
        setResults(null)
        setError(data.message || 'Could not retrieve bookings.')
      }
    } catch {
      setResults(null)
      setHasSearched(true)
      setError('Network error. Please try again.')
    } finally {
      setLoading(false)
    }
  }, [query, otp])

  /**
   * Listens for keyboard events in the search input box.
   * Triggers the search function if the Enter key is pressed.
   */
  const handleKeyDown = useCallback(
    (e: React.KeyboardEvent) => {
      if (e.key === 'Enter') {
        if (otpRequested) verifyOtp()
        else requestOtp()
      }
    },
    [otpRequested, requestOtp, verifyOtp]
  )

  /* ── Render ───────────────────────────────────────────────────────────── */

  const hasResults = hasSearched && results && results.length > 0
  const showEmptyError = hasSearched && error && !results

  return (
    <div className={styles.page}>
      {/* Renders the top navigation bar with quick links */}
      <NavBar />

      {/* Renders the floating parking assistant chat widget */}
      <ParkingAssistantChat />

      <main className={`${styles.workspace} ${hasResults ? styles.workspaceHasResults : ''}`}>
        <div className={styles.shell}>
          {/* Renders the search header and form area */}
          <div className={styles.searchPanel}>
            <div className={styles.searchHeading}>
              <span className={styles.eyebrow}>Booking lookup</span>
              <h1>
                Track Your Booking
              </h1>
              <p>
                {isAuthenticated
                  ? 'Use your account email or license plate to view bookings instantly. Other searches require email verification.'
                  : 'Enter your license plate or email, then verify the code sent to your booking email.'}
              </p>
            </div>

            {/* Renders the input form controls for looking up bookings */}
            <FormCard className={styles.lookupCard} maxWidth="560px">
              <div className="mb-3">
                <label
                  className="form-label fw-semibold"
                  htmlFor="queryInput"
                  style={{ fontSize: '0.8rem' }}
                >
                  Search Query <span className="text-danger">*</span>
                </label>
                <input
                  id="queryInput"
                  type="text"
                  className="form-control"
                  placeholder="Enter email or license plate"
                  value={query}
                  onChange={(e) => {
                    setQuery(e.target.value)
                    setOtpRequested(false)
                    setMaskedEmail('')
                    setOtp('')
                    setResults(null)
                    setHasSearched(false)
                    setError('')
                  }}
                  onKeyDown={handleKeyDown}
                />
              </div>

              {otpRequested && (
                <div className="mb-3">
                  <label
                    className="form-label fw-semibold"
                    htmlFor="otpInput"
                    style={{ fontSize: '0.8rem' }}
                  >
                    Email OTP <span className="text-danger">*</span>
                  </label>
                  <input
                    id="otpInput"
                    type="text"
                    inputMode="numeric"
                    className="form-control"
                    placeholder="Enter 6-digit OTP"
                    value={otp}
                    maxLength={6}
                    onChange={(e) => setOtp(e.target.value.replace(/\D/g, '').slice(0, 6))}
                    onKeyDown={handleKeyDown}
                  />
                  <div className="form-text">
                    Code sent to {maskedEmail || 'the email on this booking'}.
                  </div>
                </div>
              )}

              {/* Conditionally renders validation errors not related to empty results */}
              {error && !showEmptyError && (
                <div className="alert alert-danger mb-3" role="alert">
                  {error}
                </div>
              )}

              {/* Security verification for guests — only needed when sending the OTP */}
              {!isAuthenticated && !otpRequested && captchaEnabled && (
                <div className="mb-3">
                  <CaptchaWidget
                    question={captchaQuestion}
                    answer={captchaAnswer}
                    onAnswerChange={setCaptchaAnswer}
                    onRefresh={loadCaptcha}
                  />
                </div>
              )}

              {/* Renders the primary action button to trigger the search */}
              <button
                className="btn text-white w-100 fw-semibold"
                style={{ background: 'var(--sp-primary)' }}
                onClick={otpRequested ? verifyOtp : requestOtp}
                disabled={loading}
              >
                {loading ? (
                  <>
                    <span className="spinner-border spinner-border-sm me-2" role="status" />
                    {otpRequested ? 'Verifying...' : isAuthenticated ? 'Searching...' : 'Sending code...'}
                  </>
                ) : (
                  <>
                    <i className={`bi ${otpRequested ? 'bi-shield-check' : isAuthenticated ? 'bi-search' : 'bi-envelope'} me-2`} />
                    {otpRequested
                      ? 'Verify & Show Bookings'
                      : isAuthenticated
                        ? 'Find My Bookings'
                        : 'Send Verification Code'}
                  </>
                )}
              </button>

              {otpRequested && (
                <button
                  className="btn btn-link w-100 mt-2 text-decoration-none"
                  onClick={() => {
                    // Return to the send step so the guest re-solves the CAPTCHA before resending
                    setOtpRequested(false)
                    setMaskedEmail('')
                    setOtp('')
                    setError('')
                    void loadCaptcha()
                  }}
                  disabled={loading}
                >
                  Resend OTP
                </button>
              )}
            </FormCard>

            {/* Conditionally renders the empty state notification if a search returned no matches */}
            {showEmptyError && (
              <div className={styles.emptyStateError} role="status" aria-live="polite">
                <i className="bi bi-exclamation-circle-fill" aria-hidden="true" />
                <span>{error}</span>
              </div>
            )}
          </div>

          {/* Conditionally renders the list of search results if bookings are found */}
          {hasResults && (
            <div className={styles.resultsArea}>
              <div className="d-flex justify-content-between align-items-center mb-3">
                <h6 className="fw-bold m-0">Your Bookings</h6>
                <span className="badge bg-secondary rounded-pill">{results!.length}</span>
              </div>
              <div className="d-flex flex-column gap-3">
                {results!.map((b) => (
                  <BookingCard key={b.bookingId} booking={b} onCancel={handleCancelClick} />
                ))}
              </div>
            </div>
          )}
        </div>
      </main>

      {/* Floating toast notification for the OTP send result */}
      {toast && (
        <div className={`sp-toast sp-toast-${toast.type} show`} role="alert">
          <i className={`bi bi-${toast.type === 'success' ? 'check-circle-fill' : 'exclamation-triangle-fill'} me-2`} />
          {toast.message}
        </div>
      )}
    </div>
  )
}

/* ── Sub-components ─────────────────────────────────────────────────────── */

/**
 * Renders an individual booking details card with its current status and relevant attributes.
 */
function BookingCard({
  booking: b,
  onCancel,
}: {
  booking: TrackBooking
  onCancel: (booking: TrackBooking) => void
}) {
  const statusKey = resolveStatusKey(b)
  const isFutureCancellable = statusKey === 'active'

  return (
    <div className={styles.bookingCard}>
      <div className={`${styles.statusStripe} ${STRIPE_CLASSES[statusKey]}`} />

      <div className="flex-fill">
        {/* Renders the top row containing the assigned slot code and current status badge */}
        <div className="d-flex justify-content-between align-items-start mb-2">
          <div>
            <span className="fw-bold" style={{ fontSize: '0.9rem' }}>
              {b.slotCode}
            </span>
            <span className="text-muted ms-2" style={{ fontSize: '0.75rem' }}>
              {b.areaCode}
            </span>
          </div>
          <span className={`${styles.badgeBase} ${BADGE_CLASSES[statusKey]}`}>
            {STATUS_LABELS[statusKey]}
          </span>
        </div>

        {/* Renders detailed booking attribute rows */}
        <InfoRow label="Vehicle Type" value={b.vehicleTypeName} />
        <InfoRow label="License Plate" value={b.licensePlate} />
        <InfoRow label="Arrival" value={new Date(b.targetTime).toLocaleString('vi-VN')} />
        <InfoRow
          label="Expected departure"
          value={b.departureTime ? new Date(b.departureTime).toLocaleString('vi-VN') : '-'}
        />

        {/* Conditionally renders the overstay penalty alert if a penalty exists */}
        {Number(b.overstayPenalty || 0) > 0 && (
          <div className={styles.infoRow}>
            <span className={styles.infoLabel} style={{ color: '#dc2626' }}>
              Overstay penalty
            </span>
            <span className={styles.infoValue} style={{ color: '#dc2626' }}>
              {Number(b.overstayPenalty).toLocaleString('vi-VN')} VND
            </span>
          </div>
        )}

        <InfoRow label="Booked On" value={new Date(b.createdAt).toLocaleDateString('vi-VN')} />
        <InfoRow label="Booking Type" value={b.bookingType === 'WALK_IN' ? 'Walk-in' : b.bookingType === 'MONTHLY_PASS' ? 'Monthly Pass' : 'Online'} />

        <div className={styles.infoRow}>
          <span className={styles.infoLabel}>Payment</span>
          <span className={styles.infoValue}>
            {isVnpayPaymentMethod(b.paymentMethod) ? (
              <i className="bi bi-credit-card me-1 text-warning" />
            ) : (
              <i className="bi bi-cash me-1 text-success" />
            )}
            {formatPaymentMethodLabel(b.paymentMethod)}
          </span>
        </div>

        {/* Conditionally renders a note containing the cancellation reason */}
        {b.cancellationReason && (
          <div className={styles.cancelNote}>
            <i className="bi bi-info-circle me-1" />
            Reason: {b.cancellationReason}
          </div>
        )}

        {/* Conditionally renders refund calculation details for canceled bookings */}
        {statusKey === 'canceled' && b.refundAmount != null && (
          <div className={styles.refundSummary}>
            <div className="fw-bold mb-1">
              Refund: {Number(b.refundAmount).toLocaleString('vi-VN')} VND ({b.refundPercentage || 0}%)
            </div>
            <div>Original payment: {Number(b.originalAmount || 0).toLocaleString('vi-VN')} VND</div>
            <div>Amount retained: {Number(b.retainedAmount || 0).toLocaleString('vi-VN')} VND</div>
            <div>Refund status: {(b.refundStatus || 'not applicable').replaceAll('_', ' ')}</div>
          </div>
        )}

        {/* Conditionally renders a button to trigger cancellation for active bookings */}
        {isFutureCancellable && (
          <button
            className="btn btn-outline-danger btn-sm mt-3 w-100 fw-semibold"
            onClick={() => onCancel(b)}
          >
            Cancel Booking
          </button>
        )}
      </div>
    </div>
  )
}

/**
 * Renders a standard key-value layout row for displaying discrete info pieces.
 */
function InfoRow({ label, value }: { label: string; value: string }) {
  return (
    <div className={styles.infoRow}>
      <span className={styles.infoLabel}>{label}</span>
      <span className={styles.infoValue}>{value}</span>
    </div>
  )
}
