import { useEffect, useMemo, useRef, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import NavBar from '../../components/NavBar'

/* ── Types & Helpers ────────────────────────────────────────────────────── */

interface ConfirmResult {
  success?: boolean
  ticketId?: string | number
  qrText?: string
  message?: string
}

type PaymentState = 'ready' | 'paying' | 'canceling' | 'canceled'

/**
 * Formats a numeric currency string into a Vietnamese Dong (VND) representation.
 * Handles null or invalid inputs by defaulting to 0 VND.
 */
function formatVnd(value: string | null): string {
  const amount = Number(value || 0)
  return Number.isFinite(amount)
    ? new Intl.NumberFormat('vi-VN').format(amount) + ' VND'
    : '0 VND'
}

/* ── Component ──────────────────────────────────────────────────────────── */

export default function MockVnpayPage() {
  /* ── State & Hooks ────────────────────────────────────────────────────── */

  // Extracts URL query parameters for processing the mocked transaction.
  const [searchParams] = useSearchParams()
  const navigate = useNavigate()
  
  // Holds the reference to the redirect timer to allow cleanup on unmount.
  const redirectTimer = useRef<number | null>(null)

  // Tracks the current processing stage of the payment. Changes when actions are triggered (e.g., 'paying', 'canceled').
  const [paymentState, setPaymentState] = useState<PaymentState>('ready')

  // Holds error messages returned from the payment confirmation API. Changes on API failure.
  const [error, setError] = useState('')

  // Extracts transaction identifiers and amounts from the URL query parameters.
  const txnRef = searchParams.get('txnRef') || ''
  const customerName = searchParams.get('customerName') || 'Customer'
  const amount = useMemo(() => formatVnd(searchParams.get('amount')), [searchParams])

  /* ── Effects ──────────────────────────────────────────────────────────── */

  /**
   * Clears the active redirect timer when the component unmounts.
   * Prevents memory leaks and unintended navigation.
   */
  useEffect(() => () => {
    if (redirectTimer.current !== null) window.clearTimeout(redirectTimer.current)
  }, [])

  /* ── Handlers ─────────────────────────────────────────────────────────── */

  /**
   * Confirms the simulated VNPay payment transaction with the server API.
   * Updates the payment state, triggers the confirmation request, and stores the resulting QR code.
   * Navigates to the QR code page upon success.
   */
  const confirmPayment = async () => {
    if (!txnRef || paymentState !== 'ready') return

    setPaymentState('paying')
    setError('')

    try {
      const response = await fetch('/api/v1/payment/confirm', {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8' },
        body: new URLSearchParams({ txnRef }),
      })

      const data = (await response.json()) as ConfirmResult
      if (!response.ok || !data.success || !data.ticketId) {
        throw new Error(data.message || 'Unable to confirm the payment.')
      }

      // Persists generated QR code details locally for instant retrieval
      localStorage.setItem(
        'lastBookingQr',
        JSON.stringify({
          ticketId: data.ticketId,
          qrText: data.qrText || '',
        })
      )

      navigate(`/customer/booking-qr?ticketId=${encodeURIComponent(String(data.ticketId))}`, {
        replace: true,
      })
    } catch (paymentError) {
      setError(paymentError instanceof Error ? paymentError.message : 'Unable to confirm the payment.')
      setPaymentState('ready')
    }
  }

  /**
   * Cancels the simulated payment session via the server API.
   * Updates the payment state to 'canceling', then 'canceled'.
   * Sets a timeout to redirect to the home page after a brief delay.
   */
  const cancelPayment = async () => {
    if (paymentState !== 'ready') return

    setPaymentState('canceling')
    setError('')

    try {
      if (txnRef) {
        await fetch('/api/v1/payment/cancel', {
          method: 'POST',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8' },
          body: new URLSearchParams({ txnRef }),
        })
      }
    } finally {
      setPaymentState('canceled')
      redirectTimer.current = window.setTimeout(() => {
        navigate('/', { replace: true })
      }, 1800)
    }
  }

  /* ── Render ───────────────────────────────────────────────────────────── */

  return (
    <div className="min-vh-100 bg-light">
      {/* Renders the top navigation bar */}
      <NavBar />

      <main className="container py-5" style={{ maxWidth: 640 }}>
        <section className="card border-0 shadow-sm overflow-hidden">
          {/* Renders the mock payment gateway header with styling */}
          <header
            className="p-4 text-white"
            style={{ background: 'linear-gradient(135deg, #0567ad, #008b7d)' }}
          >
            <div className="d-flex align-items-center justify-content-between gap-3">
              <div>
                <div className="small text-uppercase fw-semibold opacity-75">VNPay Sandbox</div>
                <h1 className="h4 fw-bold text-white mb-0">Confirm your payment</h1>
              </div>
              <i className="bi bi-shield-check" style={{ fontSize: '2rem' }} aria-hidden="true" />
            </div>
          </header>

          <div className="card-body p-4 p-md-5">
            {/* Conditionally renders the canceled state view or the active payment view */}
            {paymentState === 'canceled' ? (
              <div className="text-center py-4" role="status" aria-live="polite">
                <div
                  className="d-inline-flex align-items-center justify-content-center rounded-circle bg-danger-subtle text-danger mb-3"
                  style={{ width: 68, height: 68 }}
                >
                  <i className="bi bi-x-lg" style={{ fontSize: '1.8rem' }} />
                </div>
                <h2 className="h3 fw-bold text-dark mb-2">Payment Canceled</h2>
                <p className="text-muted mb-0">Returning to the main Home page...</p>
              </div>
            ) : (
              /* Renders the active payment confirmation view */
              <>
                <p className="text-muted mb-4">
                  This is the local VNPay payment screen used for project testing.
                </p>

                {/* Renders the transaction details extracted from the URL */}
                <dl className="row g-3 mb-4">
                  <dt className="col-sm-5 text-muted">Customer</dt>
                  <dd className="col-sm-7 fw-semibold mb-0">{customerName}</dd>
                  <dt className="col-sm-5 text-muted">Transaction reference</dt>
                  <dd className="col-sm-7 fw-semibold mb-0 text-break">
                    {txnRef || 'Unavailable'}
                  </dd>
                  <dt className="col-sm-5 text-muted">Amount</dt>
                  <dd className="col-sm-7 fw-bold fs-5 text-success mb-0">{amount}</dd>
                </dl>

                {/* Conditionally renders error alerts from failed API requests */}
                {error && <div className="alert alert-danger" role="alert">{error}</div>}

                {/* Renders form action controls for confirming or canceling the payment */}
                <div className="d-grid gap-2 d-sm-flex">
                  <button
                    type="button"
                    className="btn btn-success flex-fill fw-semibold"
                    onClick={() => void confirmPayment()}
                    disabled={paymentState !== 'ready' || !txnRef}
                  >
                    {paymentState === 'paying' ? 'Processing...' : 'Pay with VNPay'}
                  </button>
                  <button
                    type="button"
                    className="btn btn-outline-secondary flex-fill fw-semibold"
                    onClick={() => void cancelPayment()}
                    disabled={paymentState !== 'ready'}
                  >
                    {paymentState === 'canceling' ? 'Canceling...' : 'Cancel payment'}
                  </button>
                </div>

                {/* Renders a fallback link to return to the home page */}
                <div className="text-center mt-4">
                  <Link to="/" className="small text-decoration-none">
                    Return to Home
                  </Link>
                </div>
              </>
            )}
          </div>
        </section>
      </main>
    </div>
  )
}

