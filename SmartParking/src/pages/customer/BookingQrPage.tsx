import { useState, useEffect, useCallback, useRef } from 'react'
import { useSearchParams, Link } from 'react-router-dom'
import QRCode from 'qrcode'
import NavBar from '../../components/NavBar'
import InfoField from '../../components/InfoField'
import LoadingSpinner from '../../components/LoadingSpinner'
import styles from './BookingQrPage.module.css'

/* ── Types ───────────────────────────────────────────────────────── */

interface BookingQrData {
  success: boolean
  ticketId?: string
  bookingId?: number
  slot?: string
  licensePlate?: string
  targetTime?: string
  departureTime?: string
  customerName?: string
  qrText?: string
  ticketCode?: string
  expiresInSeconds?: number
  message?: string
}

/* ── Constants ───────────────────────────────────────────────────── */

const LOCAL_STORAGE_KEY = 'lastBookingQr'

/* ── Helpers ─────────────────────────────────────────────────────── */

/**
 * Formats a date string into a localized en-US time format.
 * Returns a fallback character if the input is undefined or invalid.
 */
function formatTime(value: string | undefined): string {
  if (!value) return '-'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  return date.toLocaleString('en-US')
}

/* ── Component ───────────────────────────────────────────────────── */

export default function CustomerBookingQrPage() {
  /* ── State ─────────────────────────────────────────────────────── */
  
  // Extracts search parameters from the URL.
  const [searchParams] = useSearchParams()
  const ticketId = searchParams.get('ticketId')

  // Holds the booking details retrieved from the API or local storage. Changes after a successful fetch or cache read.
  const [data, setData] = useState<BookingQrData | null>(null)
  
  // Controls the loading spinner visibility. Changes to false when data fetching completes or fails.
  const [loading, setLoading] = useState(true)
  
  // Holds any error messages encountered during data fetching. Changes when API calls fail or data is missing.
  const [error, setError] = useState('')
  
  // References the HTML canvas element for rendering the QR code.
  const qrCanvasRef = useRef<HTMLCanvasElement>(null)

  // Seconds remaining until the current QR token expires.
  const [secondsLeft, setSecondsLeft] = useState(0)

  /* ── Handlers ──────────────────────────────────────────────────── */

  /**
   * Fetches booking data based on the ticket ID.
   * Attempts an API call first, then falls back to local storage if the API is unavailable.
   * Updates loading, error, and data states accordingly.
   */
  const loadQrData = useCallback(async () => {
    if (!ticketId) {
      setError('Missing ticket ID. Please use a valid booking QR link.')
      setLoading(false)
      return
    }

    setLoading(true)
    setError('')

    try {
      const res = await fetch(`/api/v1/ticket/qr?ticketId=${encodeURIComponent(ticketId)}`)
      const json: BookingQrData = await res.json()
      if (json.success) {
        localStorage.setItem(LOCAL_STORAGE_KEY, JSON.stringify(json))
        setData(json)
        setLoading(false)
        return
      }
    } catch {
      // API call failed, proceeding to local storage fallback
    }

    try {
      const cached = JSON.parse(localStorage.getItem(LOCAL_STORAGE_KEY) || '{}') as BookingQrData
      if (String(cached.ticketId) === String(ticketId) && cached.qrText) {
        setData(cached)
        setLoading(false)
        return
      }
    } catch {
      // Local storage parsing failed, proceeding to error state
    }

    setError('Failed to load QR code. Please check your booking or try again later.')
    setLoading(false)
  }, [ticketId])

  /* ── Effects ───────────────────────────────────────────────────── */

  /**
   * Triggers the initial data load on component mount or when loadQrData changes.
   * Side effect: Updates component state with fetched data or error messages.
   */
  useEffect(() => {
    loadQrData()
  }, [loadQrData])

  /**
   * Auto-refreshes the QR shortly before its token expires so the customer
   * never presents an expired code at the gate.
   */
  useEffect(() => {
    if (!data?.qrText) {
      setSecondsLeft(0)
      return
    }
    const ttlSeconds = data.expiresInSeconds && data.expiresInSeconds > 0 ? data.expiresInSeconds : 2
    const expiresAt = Date.now() + ttlSeconds * 1000
    setSecondsLeft(ttlSeconds)
    const id = window.setInterval(() => {
      const remaining = Math.max(0, Math.ceil((expiresAt - Date.now()) / 1000))
      setSecondsLeft(remaining)
      if (remaining <= 0) {
        window.clearInterval(id)
        void loadQrData()
      }
    }, 1000)
    return () => window.clearInterval(id)
  }, [data, loadQrData])

  /**
   * Renders the QR code onto the canvas whenever the data changes.
   * Side effect: Modifies the canvas pixel data. Draws a placeholder if the QR library fails.
   */
  useEffect(() => {
    const canvas = qrCanvasRef.current
    if (!canvas || !data?.qrText) return

    QRCode.toCanvas(canvas, data.qrText, {
      width: 320,
      margin: 2,
      color: { dark: '#0f172a', light: '#ffffff' },
      errorCorrectionLevel: 'M',
    }).catch(() => {
      const ctx = canvas.getContext('2d')
      if (ctx) {
        canvas.width = 320
        canvas.height = 320
        ctx.fillStyle = '#0f766e'
        ctx.fillRect(0, 0, 320, 320)
        ctx.fillStyle = '#fff'
        ctx.font = '600 12px monospace'
        ctx.textAlign = 'center'
        ctx.fillText('QR: ' + data.qrText, 160, 160)
      }
    })
  }, [data])

  /* ── Render ────────────────────────────────────────────────────── */

  // Renders the loading spinner while data is being fetched.
  if (loading) {
    return (
      <div className={styles.page}>
        <NavBar
          layout="compact"
          rightContent={
            <div className="d-flex gap-2 flex-wrap justify-content-end">
              <Link className="btn btn-outline-secondary btn-sm" to="/" aria-label="Home"><i className="bi bi-house-door" /><span className="d-none d-md-inline ms-1">Home</span></Link>
              <Link className="btn btn-outline-primary btn-sm" to="/customer/dashboard" aria-label="Customer Dashboard"><i className="bi bi-speedometer2" /><span className="d-none d-md-inline ms-1">Customer Dashboard</span></Link>
              <Link className="btn btn-outline-success btn-sm" to="/customer/track" aria-label="Track Booking"><i className="bi bi-search" /><span className="d-none d-md-inline ms-1">Track Booking</span></Link>
            </div>
          }
        />
        <main className={`${styles.qrCard} p-4 p-md-5`}>
          <LoadingSpinner text="Loading booking details…" />
        </main>
      </div>
    )
  }

  // Renders the error state if data fetching failed or no data is available.
  if (error || !data) {
    return (
      <div className={styles.page}>
        <NavBar
          layout="compact"
          rightContent={
            <div className="d-flex gap-2 flex-wrap justify-content-end">
              <Link className="btn btn-outline-secondary btn-sm" to="/" aria-label="Home"><i className="bi bi-house-door" /><span className="d-none d-md-inline ms-1">Home</span></Link>
              <Link className="btn btn-outline-primary btn-sm" to="/customer/dashboard" aria-label="Customer Dashboard"><i className="bi bi-speedometer2" /><span className="d-none d-md-inline ms-1">Customer Dashboard</span></Link>
              <Link className="btn btn-outline-success btn-sm" to="/customer/track" aria-label="Track Booking"><i className="bi bi-search" /><span className="d-none d-md-inline ms-1">Track Booking</span></Link>
            </div>
          }
        />
        <main className={`${styles.qrCard} p-4 p-md-5`}>
          <div className={styles.errorState}>
            <i className="bi bi-exclamation-triangle-fill" style={{ fontSize: '2rem' }} />
            <span>{error || 'No booking data available.'}</span>
            <Link to="/customer/track" className="btn btn-outline-secondary btn-sm mt-2">
              Track Booking
            </Link>
          </div>
        </main>
      </div>
    )
  }

  // Renders the success state displaying the QR code and booking details.
  return (
    <div className={styles.page}>
      <NavBar
        layout="compact"
        rightContent={
          <div className="d-flex gap-2 flex-wrap justify-content-end">
            <Link className="btn btn-outline-secondary btn-sm" to="/" aria-label="Home"><i className="bi bi-house-door" /><span className="d-none d-md-inline ms-1">Home</span></Link>
            <Link className="btn btn-outline-primary btn-sm" to="/customer/dashboard" aria-label="Customer Dashboard"><i className="bi bi-speedometer2" /><span className="d-none d-md-inline ms-1">Customer Dashboard</span></Link>
            <Link className="btn btn-outline-success btn-sm" to="/customer/track" aria-label="Track Booking"><i className="bi bi-search" /><span className="d-none d-md-inline ms-1">Track Booking</span></Link>
          </div>
        }
      />

      <main className={`${styles.qrCard} p-4 p-md-5`}>
        {/* Renders the success icon and instructions */}
        <div className="text-center mb-4">
          <div className={styles.successIconWrap} aria-hidden="true">
            <i className="bi bi-check-circle-fill" />
          </div>
          <span className={styles.successEyebrow}>Reservation confirmed</span>
          <h1 className={styles.successTitle}>Booking Successful</h1>
          <p className="text-muted mb-0" style={{ fontSize: '0.9rem' }}>
            Please present this QR code to the staff when entering and exiting the parking lot.
          </p>
        </div>

        <div className="row g-4 align-items-start">
          {/* Renders the generated QR code and underlying text value */}
          <div className="col-lg-5">
            <div className={styles.qrBox}>
              <canvas ref={qrCanvasRef} style={{ maxWidth: '100%', height: 'auto' }} />
            </div>
            <code className={`d-block mt-3 ${styles.qrTextDisplay}`}>
              {data.qrText || 'No QR text available'}
            </code>
            {secondsLeft > 0 && (
              <div className="text-center mt-2">
                <span className="badge bg-light text-dark border rounded-pill px-3 py-2">
                  <i className="bi bi-clock me-1" />
                  QR refreshes in {secondsLeft}s
                </span>
              </div>
            )}
          </div>

          {/* Renders a grid containing the fetched booking details */}
          <div className="col-lg-7">
            <div className={styles.infoGrid}>
              <InfoField label="Ticket code" value={data.ticketCode || data.ticketId} />
              <InfoField label="Ticket" value={data.ticketId} />
              <InfoField label="Booking" value={data.bookingId != null ? String(data.bookingId) : undefined} />
              <InfoField label="Slot" value={data.slot} />
              <InfoField label="License Plate" value={data.licensePlate} />
              <InfoField label="Arrival Time" value={formatTime(data.targetTime)} />
              <InfoField label="Expected Departure" value={formatTime(data.departureTime)} />
              <InfoField label="Customer" value={data.customerName} />
            </div>

            {/* Renders a usage alert for the customer */}
            <div className={styles.alertBox}>
              <i className="bi bi-info-circle-fill" />
              This QR code is short-lived and refreshes automatically. Present it for both check-in and check-out.
            </div>
          </div>
        </div>
      </main>
    </div>
  )
}
