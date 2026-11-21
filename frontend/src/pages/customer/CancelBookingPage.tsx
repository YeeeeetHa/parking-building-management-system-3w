import { useState, useEffect, useCallback } from 'react'
import { useSearchParams, Link } from 'react-router-dom'
import NavBar from '../../components/NavBar'
import { formatPaymentMethodLabel } from '../../utils/paymentMethod'
import { apiUrl } from '../admin/adminApi'
import { ENDPOINTS } from '../../api/endpoints'
import styles from './CancelBookingPage.module.css'

/* ── Types & Interfaces ─────────────────────────────────────────────────── */

interface CancelBookingData {
  bookingId: number
  slotCode: string
  areaCode: string
  vehicleTypeName: string
  licensePlate: string
  targetTime: string
  status: string
  paymentMethod: string
}

/* ── Refund policy fallbacks (mirror SystemConfig defaults) ─────────────── */

const FALLBACK_FULL_REFUND_HOURS = 24
const FALLBACK_FULL_PERCENT = 100
const FALLBACK_PARTIAL_PERCENT = 75

/* ── Component ──────────────────────────────────────────────────────────── */

export default function CancelBookingPage() {
  /* ── State & Hooks ────────────────────────────────────────────────────── */

  const [searchParams] = useSearchParams()
  const requestedId = Number(searchParams.get('bookingId'))

  // Holds the cached booking details loaded from session storage for review. Changes on initial load if data is valid.
  const [booking, setBooking] = useState<CancelBookingData | null>(null)

  // Holds validation or backend network request error messages. Changes on missing data, invalid state, or API failures.
  const [error, setError] = useState('')

  // Holds the user-entered verification value (email or license plate). Changes on text input.
  const [verification, setVerification] = useState('')

  // Controls the loading spinner during the active API cancellation request. Changes while waiting for the server response.
  const [submitting, setSubmitting] = useState(false)

  // Holds the success summary message returned after a successful cancellation. Changes when the API confirms cancellation.
  const [successMsg, setSuccessMsg] = useState('')

  // Holds the config-driven refund policy (threshold hours + tier percentages).
  const [refundPolicy, setRefundPolicy] = useState({
    fullRefundHours: FALLBACK_FULL_REFUND_HOURS,
    fullPercent: FALLBACK_FULL_PERCENT,
    partialPercent: FALLBACK_PARTIAL_PERCENT,
  })

  /* ── Effects ──────────────────────────────────────────────────────────── */

  /**
   * Validates the booking ID parameter and retrieves cached details from session storage.
   * Triggered on component mount or when requestedId changes.
   * Side effect: Updates booking state if valid, or sets an error message if missing, invalid, or non-cancellable.
   */
  useEffect(() => {
    if (!requestedId) {
      setError('Booking ID is missing. Return to tracking and select Cancel Booking again.')
      return
    }

    try {
      const cachedStr = sessionStorage.getItem('smartparking.cancelBooking')
      if (!cachedStr) {
        setError('Booking details are unavailable. Return to tracking and select Cancel Booking again.')
        return
      }

      const cached = JSON.parse(cachedStr) as CancelBookingData
      if (Number(cached.bookingId) !== requestedId) {
        setError('Booking details are unavailable. Return to tracking and select Cancel Booking again.')
        return
      }

      const normalizedStatus = String(cached.status).toLowerCase()
      const isCancellable =
        normalizedStatus === 'active' ||
        normalizedStatus === 'confirmed' ||
        normalizedStatus === 'pending-approval' ||
        normalizedStatus === 'needs-review'

      if (!isCancellable) {
        setError('Only active bookings can be cancelled from this page.')
        return
      }

      const hours = (new Date(cached.targetTime).getTime() - Date.now()) / 3600000
      if (hours <= 0) {
        setError('Cannot cancel a booking that has already started.')
        return
      }

      setBooking(cached)
    } catch {
      setError('Booking details are invalid. Return to tracking and select Cancel Booking again.')
    }
  }, [requestedId])

  /**
   * Pre-populates the verification input field if cached from a previous tracking search.
   * Triggered once on component mount.
   * Side effect: Updates the verification state.
   */
  useEffect(() => {
    const savedVerif = sessionStorage.getItem('smartparking.cancelVerification')
    if (savedVerif) {
      setVerification(savedVerif)
    }
  }, [])

  /**
   * Loads the public refund policy configuration so the displayed tiers always
   * match what the backend enforces. Falls back to the seeded defaults.
   */
  useEffect(() => {
    fetch(apiUrl(ENDPOINTS.public.config))
      .then((res) => (res.ok ? res.json() : null))
      .then((data: Record<string, string> | null) => {
        if (!data) return
        const hours = parseInt(data.REFUND_FULL_REFUND_HOURS, 10)
        const full = parseInt(data.REFUND_FULL_PERCENT, 10)
        const partial = parseInt(data.REFUND_PARTIAL_PERCENT, 10)
        setRefundPolicy({
          fullRefundHours: Number.isFinite(hours)
            ? Math.max(0, hours)
            : FALLBACK_FULL_REFUND_HOURS,
          fullPercent: Number.isFinite(full)
            ? Math.min(100, Math.max(0, full))
            : FALLBACK_FULL_PERCENT,
          partialPercent: Number.isFinite(partial)
            ? Math.min(100, Math.max(0, partial))
            : FALLBACK_PARTIAL_PERCENT,
        })
      })
      .catch(() => {
        /* keep fallbacks */
      })
  }, [])

  /* ── Handlers ─────────────────────────────────────────────────────────── */

  /**
   * Submits the cancellation request using verification credentials to the server endpoint.
   * Validates input, updates submission state, and processes the API response.
   * Clears session storage and sets success or error states based on the result.
   */
  const handleCancelSubmit = useCallback(async () => {
    if (!booking) return
    const trimmed = verification.trim()

    if (!trimmed) {
      setError('Enter the email or license plate used for this booking.')
      return
    }

    setSubmitting(true)
    setError('')

    try {
      const body = new URLSearchParams({
        bookingId: String(booking.bookingId),
        emailOrPhone: trimmed,
      })

      const res = await fetch(apiUrl(ENDPOINTS.public.bookings.cancel(booking.bookingId)), {
        method: 'POST',
        headers: {
          'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8',
        },
        body,
      })

      const data = await res.json()
      if (res.ok && data.success) {
        sessionStorage.removeItem('smartparking.cancelBooking')
        sessionStorage.removeItem('smartparking.cancelVerification')

        const emailText = data.emailSent
          ? 'A confirmation email was sent.'
          : 'The cancellation was saved, but the confirmation email could not be sent.'
        const vnpayMethod = booking ? String(booking.paymentMethod).toLowerCase() === 'vnpay' : false
        const paymentText = vnpayMethod
          ? data.refundPercentage > 0
            ? `${data.refundPercentage}% refund: ${Number(data.refundAmount || 0).toLocaleString('vi-VN')} VND.`
            : 'VNPay booking: cancelled without a refund for this cancellation window.'
          : 'Cash-at-booth booking: no prepaid amount and no refund.'

        setSuccessMsg(`${paymentText} ${emailText}`)
        setBooking(null)
      } else {
        setError(data.message || 'Unable to cancel this booking.')
      }
    } catch {
      setError('Network error. Please try again.')
    } finally {
      setSubmitting(false)
    }
  }, [booking, verification])

  /**
   * Listens for keyboard events on the verification input field.
   * Triggers the cancellation submission if the Enter key is pressed.
   */
  const handleKeyDown = (e: React.KeyboardEvent) => {
    if (e.key === 'Enter') handleCancelSubmit()
  }

  /* ── Render & Computations ────────────────────────────────────────────── */

  const isVnpay = booking ? String(booking.paymentMethod).toLowerCase() === 'vnpay' : false
  const targetTimeObj = booking ? new Date(booking.targetTime) : new Date()
  const hoursRemaining = booking ? (targetTimeObj.getTime() - Date.now()) / 3600000 : 0
  const estimatedRefund = isVnpay
    ? hoursRemaining >= refundPolicy.fullRefundHours
      ? refundPolicy.fullPercent
      : refundPolicy.partialPercent
    : 0

  return (
    <div className={styles.page}>
      {/* Renders the top navigation bar with a back button */}
      <NavBar
        rightContent={
          <div className="d-flex gap-2 flex-wrap justify-content-end">
            <Link to="/customer/track" className="btn btn-sm btn-outline-secondary">
              <i className="bi bi-arrow-left me-1" />
              <span className="d-none d-sm-inline">Back to Tracking</span>
            </Link>
          </div>
        }
      />

      <main className={styles.cancelShell}>
        {/* Renders the page header section */}
        <div className="text-center mb-4 text-dark">
          <div className="text-danger mb-2" style={{ fontSize: '2rem' }}>
            <i className="bi bi-calendar-x" />
          </div>
          <h1 className="fw-bold" style={{ fontSize: '1.65rem' }}>
            Cancel Your Booking
          </h1>
          <p className="text-secondary mb-0">
            Review your booking and VNPay refund before confirming.
          </p>
        </div>

        {/* Renders the main cancellation form card */}
        <section className={styles.cancelCard} id="cancelCard">
          <div className={styles.cardHeading}>
            <h2 className="h5 fw-bold mb-1 text-dark">Cancellation details</h2>
            <div className="small text-secondary">Only active bookings can be cancelled here.</div>
          </div>

          <div className={styles.cardBodyCustom}>
            {/* Conditionally renders error alerts */}
            {error && (
              <div className="alert alert-danger" role="alert">
                {error}
              </div>
            )}

            {/* Conditionally renders the form and summary area if booking data is available and no success message exists */}
            {booking && !successMsg && (
              <div id="cancelForm">
                {/* Renders the booking details summary box */}
                <div className={`${styles.bookingSummary} mb-3`}>
                  <div className="d-flex justify-content-between align-items-start mb-3">
                    <div>
                      <div className="small text-secondary">Parking space</div>
                      <div className="fw-bold fs-5 text-dark">
                        {booking.slotCode}{' '}
                        <span className="small text-secondary">{booking.areaCode}</span>
                      </div>
                    </div>
                    {isVnpay && estimatedRefund > 0 ? (
                      <span className="badge bg-danger px-3 py-2">{estimatedRefund}% refund</span>
                    ) : (
                      <span className="badge bg-secondary px-3 py-2">No refund</span>
                    )}
                  </div>

                  <div className={styles.infoRow}>
                    <span>License plate</span>
                    <span>{booking.licensePlate}</span>
                  </div>
                  <div className={styles.infoRow}>
                    <span>Vehicle type</span>
                    <span>{booking.vehicleTypeName}</span>
                  </div>
                  <div className={styles.infoRow}>
                    <span>Arrival</span>
                    <span>{targetTimeObj.toLocaleString('vi-VN')}</span>
                  </div>
                  <div className={styles.infoRow}>
                    <span>Payment</span>
                    <span>
                      {isVnpay ? (
                        <i className="bi bi-credit-card text-warning me-1" />
                      ) : (
                        <i className="bi bi-cash text-success me-1" />
                      )}
                      {formatPaymentMethodLabel(booking.paymentMethod)}
                    </span>
                  </div>
                </div>

                {/* Conditionally renders the relevant cancellation policy notice based on payment method */}
                {isVnpay ? (
                  <div className={`${styles.policy} mb-4`}>
                    <div className="fw-bold mb-2">
                      <i className="bi bi-shield-check me-2" />
                      Refund policy
                    </div>
                    <div className="d-flex justify-content-between small mb-1">
                      <span>{refundPolicy.fullRefundHours} hours or more before arrival</span>
                      <strong>
                        {refundPolicy.fullPercent > 0 ? `${refundPolicy.fullPercent}%` : 'No refund'}
                      </strong>
                    </div>
                    <div className="d-flex justify-content-between small">
                      <span>Less than {refundPolicy.fullRefundHours} hours before arrival</span>
                      <strong>
                        {refundPolicy.partialPercent > 0
                          ? `${refundPolicy.partialPercent}%`
                          : 'No refund'}
                      </strong>
                    </div>
                  </div>
                ) : (
                  <div className={`${styles.policyCash} mb-4`}>
                    <div className="fw-bold mb-1">
                      <i className="bi bi-info-circle me-2" />
                      Cash Booking
                    </div>
                    <div className="small">
                      No pre-payment was made for this booking. Cancellation is free and releases the
                      reserved slot immediately.
                    </div>
                  </div>
                )}

                {/* Renders the identity verification input field */}
                <div className="mb-4">
                  <label
                    htmlFor="verification"
                    className="form-label fw-semibold text-dark"
                    style={{ fontSize: '0.88rem' }}
                  >
                    Email or license plate <span className="text-danger">*</span>
                  </label>
                  <input
                    id="verification"
                    className={`form-control ${styles.formControl}`}
                    placeholder="Use the same value you searched with"
                    autoComplete="off"
                    value={verification}
                    onChange={(e) => setVerification(e.target.value)}
                    onKeyDown={handleKeyDown}
                  />
                  <div className="form-text text-secondary">
                    For security, this must match the original booking.
                  </div>
                </div>

                {/* Renders the action buttons for keeping or confirming cancellation */}
                <div className="d-flex flex-column-reverse flex-sm-row justify-content-end gap-2">
                  <Link to="/customer/track" className="btn btn-outline-secondary text-dark">
                    Keep Booking
                  </Link>
                  <button
                    id="confirmButton"
                    className="btn btn-danger fw-semibold"
                    type="button"
                    onClick={handleCancelSubmit}
                    disabled={submitting}
                  >
                    {submitting ? (
                      <>
                        <span className="spinner-border spinner-border-sm me-2" />
                        Processing...
                      </>
                    ) : (
                      <>
                        <i className="bi bi-x-circle me-1" />
                        Confirm Cancellation
                      </>
                    )}
                  </button>
                </div>
              </div>
            )}

            {/* Conditionally renders the success status panel after a successful cancellation */}
            {successMsg && (
              <div id="successPanel" className="text-center py-3">
                <div className={styles.resultIcon}>
                  <i className="bi bi-check-lg" />
                </div>
                <h2 className="h4 fw-bold text-dark">Booking cancelled</h2>
                <p id="successMessage" className="text-secondary">
                  {successMsg}
                </p>
                <Link
                  to="/customer/track"
                  className="btn text-white fw-semibold"
                  style={{ background: 'var(--sp-primary)' }}
                >
                  Return to Tracking
                </Link>
              </div>
            )}

            {/* Conditionally renders a fallback action if no booking is selected and no errors occurred */}
            {!booking && !successMsg && !error && (
              <div className="text-center py-3">
                <Link to="/customer/track" className="btn btn-outline-secondary text-dark">
                  Go to Tracking
                </Link>
              </div>
            )}
          </div>
        </section>
      </main>
    </div>
  )
}

