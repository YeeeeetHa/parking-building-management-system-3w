import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import QRCode from 'qrcode'
import NavBar from '../../components/NavBar'
import LoadingSpinner from '../../components/LoadingSpinner'
import InfoField from '../../components/InfoField'
import { apiUrl } from '../admin/adminApi'
import styles from './BookingQrPage.module.css'

interface UseTicketData {
  success: boolean
  ticketId?: number
  qrText?: string
  ticketCode?: string
  expiresInSeconds?: number
  slot?: string
  areaCode?: string
  floorName?: string
  buildingName?: string
  licensePlate?: string
  message?: string
}

/**
 * Public "Use booking" page reached from the guest confirmation email link:
 * `/customer/use?code=<ticketCode>&key=<claimToken>`.
 *
 * Shows the short ticket code and a QR that auto-refreshes before its token
 * expires.
 */
export default function UseBookingPage() {
  const [searchParams] = useSearchParams()
  const code = searchParams.get('code') || ''
  const key = searchParams.get('key') || ''

  const [data, setData] = useState<UseTicketData | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [secondsLeft, setSecondsLeft] = useState(0)
  const qrCanvasRef = useRef<HTMLCanvasElement>(null)

  const load = useCallback(async () => {
    if (!code || !key) {
      setError('Missing booking link. Use the "Use booking" button from your confirmation email.')
      setLoading(false)
      return
    }
    setLoading(true)
    setError('')
    try {
      const res = await fetch(
        apiUrl(`/api/v1/ticket/use?code=${encodeURIComponent(code)}&key=${encodeURIComponent(key)}`),
      )
      const json = (await res.json()) as UseTicketData
      if (res.ok && json.success && json.qrText) {
        setData(json)
        setLoading(false)
        return
      }
      setError(json?.message || 'This booking link is invalid or has expired.')
    } catch {
      setError('Unable to load your booking QR code. Please try again.')
    }
    setLoading(false)
  }, [code, key])

  useEffect(() => {
    void load()
  }, [load])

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
        void load()
      }
    }, 1000)
    return () => window.clearInterval(id)
  }, [data, load])

  if (loading) {
    return (
      <div className={styles.page}>
        <NavBar layout="compact" />
        <main className={`${styles.qrCard} p-4 p-md-5`}>
          <LoadingSpinner text="Loading booking details…" />
        </main>
      </div>
    )
  }

  if (error || !data) {
    return (
      <div className={styles.page}>
        <NavBar layout="compact" />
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

  return (
    <div className={styles.page}>
      <NavBar layout="compact" />
      <main className={`${styles.qrCard} p-4 p-md-5`}>
        <div className="text-center mb-4">
          <div className={styles.successIconWrap} aria-hidden="true">
            <i className="bi bi-check-circle-fill" />
          </div>
          <span className={styles.successEyebrow}>Reservation confirmed</span>
          <h1 className={styles.successTitle}>Use Your Booking</h1>
          <p className="text-muted mb-0" style={{ fontSize: '0.9rem' }}>
            Present this QR code at the entrance and exit.
          </p>
        </div>

        <div className="row g-4 align-items-start">
          <div className="col-lg-5">
            <div className={styles.qrBox}>
              <canvas ref={qrCanvasRef} style={{ maxWidth: '100%', height: 'auto' }} />
            </div>
            {data.ticketCode && (
              <div className="text-center mt-3">
                <div className="text-muted small">Ticket code</div>
                <code className={`d-inline-block mt-1 ${styles.qrTextDisplay}`}>{data.ticketCode}</code>
              </div>
            )}
            {secondsLeft > 0 && (
              <div className="text-center mt-2">
                <span className="badge bg-light text-dark border rounded-pill px-3 py-2">
                  <i className="bi bi-clock me-1" />
                  QR refreshes in {secondsLeft}s
                </span>
              </div>
            )}
          </div>

          <div className="col-lg-7">
            <div
              className="border rounded-3 p-3 mb-3"
              style={{ background: '#f0fdfa', borderColor: '#99f6e4' }}
            >
              <div className="text-muted small mb-1">Your assigned slot</div>
              <div className="fs-4 fw-bold text-success">{data.slot || '-'}</div>
              <div className="small text-muted mt-1">
                Zone {data.areaCode || '-'}
                {data.floorName ? ` · ${data.floorName}` : ''}
                {data.buildingName ? ` · ${data.buildingName}` : ''}
              </div>
            </div>

            <InfoField label="Ticket code" value={data.ticketCode} />
            <div className="mt-3">
              <InfoField label="License Plate" value={data.licensePlate} />
            </div>

            <div className={`${styles.alertBox} mt-3`}>
              <i className="bi bi-info-circle-fill" />
              This QR code is short-lived and refreshes automatically for your security.
            </div>
          </div>
        </div>
      </main>
    </div>
  )
}
