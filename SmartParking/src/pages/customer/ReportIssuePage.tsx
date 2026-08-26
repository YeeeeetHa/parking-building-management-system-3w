import { useEffect, useMemo, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { useCustomerAuth } from '../../hooks/useCustomerAuth'
import NavBar from '../../components/NavBar'
import ParkingAssistantChat from '../../components/ParkingAssistantChat'
import { apiUrl } from '../admin/adminApi'

/* ── Types ─────────────────────────────────────────────────────────────── */

type BookingRecord = {
  bookingId: number
  slotCode: string
  vehicleTypeName: string
  licensePlate: string
  targetTime: string
  departureTime: string
  createdAt: string
  status: string
  paymentMethod: string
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

type IssueRecord = {
  customerIssueId: number
  issueType: string
  description: string
  status: string
  priority: string
  staffResponse: string
  bookingId: number | null
  passId: number | null
  createdAt: string
}

type ReportTarget = { kind: 'booking' | 'pass'; id: number; label: string }

/* ── Constants ─────────────────────────────────────────────────────────── */

const ISSUE_TYPES = [
  { value: 'forgot_slot', label: 'I forgot where I parked (need slot location)' },
  { value: 'lost_ticket', label: 'Lost parking card / ticket' },
  { value: 'vehicle_damage', label: 'Damage / incident on my vehicle' },
  { value: 'wrong_fee', label: 'Wrong fee / billing dispute' },
  { value: 'occupied_slot', label: 'My booked slot was occupied' },
  { value: 'facility_problem', label: 'Facility / safety problem' },
  { value: 'other', label: 'Other issue' },
] as const

const ACTIVE_BOOKING = ['confirmed', 'pending-approval', 'needs-review', 'active', 'occupied']
const ACTIVE_PASS = ['pending_payment', 'active']

function typeLabel(value: string): string {
  return ISSUE_TYPES.find((t) => t.value === value)?.label ?? value.replace(/_/g, ' ')
}

function fmt(value: string): string {
  if (!value) return '-'
  const d = new Date(String(value).replace(' ', 'T'))
  return Number.isNaN(d.getTime()) ? value : d.toLocaleString('vi-VN')
}

/* ── Component ─────────────────────────────────────────────────────────── */

export default function ReportIssuePage() {
  const { isAuthenticated, token } = useCustomerAuth()

  const [bookings, setBookings] = useState<BookingRecord[]>([])
  const [passes, setPasses] = useState<PassRecord[]>([])
  const [issues, setIssues] = useState<IssueRecord[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  const [target, setTarget] = useState<ReportTarget | null>(null)
  const [issueType, setIssueType] = useState('')
  const [description, setDescription] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [alert, setAlert] = useState<{ type: 'success' | 'danger'; message: string } | null>(null)

  // Stable headers object — avoids re-running the effect on every render.
  const authHeaders = useMemo<Record<string, string>>(() => {
    const headers: Record<string, string> = {}
    if (isAuthenticated && token) headers.Authorization = `Bearer ${token}`
    return headers
  }, [isAuthenticated, token])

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
        const [bookRes, passRes, issueRes] = await Promise.all([
          fetch(apiUrl('/api/v1/customer/auth/bookings'), { headers: authHeaders }),
          fetch(apiUrl('/api/v1/monthly-pass/my-passes'), { headers: authHeaders }),
          fetch(apiUrl('/api/v1/customer/issues'), { headers: authHeaders }),
        ])

        if (bookRes.ok) {
          const data = await bookRes.json()
          if (data.success && Array.isArray(data.bookings)) setBookings(data.bookings)
        }
        if (passRes.ok) {
          const data = await passRes.json()
          if (data.success && Array.isArray(data.passes)) setPasses(data.passes)
        }
        if (issueRes.ok) {
          const data = await issueRes.json()
          if (data.success && Array.isArray(data.issues)) setIssues(data.issues)
        }
      } catch {
        if (!cancelled) setError('Could not load your bookings, passes, or issues.')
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

  function openReport(kind: 'booking' | 'pass', id: number, label: string) {
    setTarget({ kind, id, label })
    setIssueType('')
    setDescription('')
    setAlert(null)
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
      const body: Record<string, unknown> = { issueType, description: description.trim() }
      if (target.kind === 'booking') body.bookingId = target.id
      else body.passId = target.id

      const res = await fetch(apiUrl('/api/v1/customer/issues/create'), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', ...authHeaders },
        body: JSON.stringify(body),
      })
      const data = await res.json()
      if (res.ok && data.success) {
        setTarget(null)
        setAlert({ type: 'success', message: `Issue #${data.customerIssueId} submitted. Our staff will contact you.` })
        const issueRes = await fetch(apiUrl('/api/v1/customer/issues'), { headers: authHeaders })
        if (issueRes.ok) {
          const iData = await issueRes.json()
          if (iData.success && Array.isArray(iData.issues)) setIssues(iData.issues)
        }
      } else {
        setAlert({ type: 'danger', message: data.message || 'Could not submit the issue.' })
      }
    } catch {
      setAlert({ type: 'danger', message: 'Could not connect to the server.' })
    } finally {
      setSubmitting(false)
    }
  }

  if (!isAuthenticated) {
    return (
      <div className="sp-route-content container py-5 text-center">
        <NavBar />
        <h1 className="h3 fw-bold">Report an Issue</h1>
        <p className="text-muted">Sign in to your customer account to report an issue against your bookings or passes.</p>
        <Link to="/customer/login" className="btn btn-teal px-4 text-white" style={{ background: 'var(--sp-primary)' }}>Customer Login</Link>
      </div>
    )
  }

  const renderBookings = (list: BookingRecord[]) => list.map((b) => (
    <tr key={`b-${b.bookingId}`}>
      <td className="ps-3 fw-semibold">#{b.bookingId}</td>
      <td>{b.slotCode || '-'}</td>
      <td>{b.vehicleTypeName || '-'}</td>
      <td>{b.licensePlate || '-'}</td>
      <td>{fmt(b.targetTime)}</td>
      <td><span className="badge bg-light text-dark border">{String(b.status).toLowerCase()}</span></td>
      <td>
        <button className="btn btn-sm btn-outline-danger" onClick={() => openReport('booking', b.bookingId, `Booking #${b.bookingId}`)}>
          <i className="bi bi-exclamation-triangle me-1" />Report Issue
        </button>
      </td>
    </tr>
  ))

  const renderPasses = (list: PassRecord[]) => list.map((p) => (
    <tr key={`p-${p.passId}`}>
      <td className="ps-3 fw-semibold">{p.passCode || `#${p.passId}`}</td>
      <td>{p.planName || 'Monthly Pass'}</td>
      <td>{p.licensePlate || '-'}</td>
      <td>{fmt(p.startDate)}</td>
      <td>{fmt(p.endDate)}</td>
      <td><span className="badge bg-light text-dark border">{String(p.status).toLowerCase()}</span></td>
      <td>
        <button className="btn btn-sm btn-outline-danger" onClick={() => openReport('pass', p.passId, `Pass ${p.passCode || p.passId}`)}>
          <i className="bi bi-exclamation-triangle me-1" />Report Issue
        </button>
      </td>
    </tr>
  ))

  return (
    <div className="sp-route-content container py-4">
      <NavBar />
      <ParkingAssistantChat />

      <div className="d-flex justify-content-between align-items-center mb-1 flex-wrap gap-2">
        <div>
          <h1 className="h3 fw-bold text-dark m-0">Report an Issue</h1>
          <p className="text-muted mb-0">Report an operational problem against one of your bookings or monthly passes.</p>
        </div>
      </div>

      {alert && (
        <div className={`alert alert-${alert.type} mt-3`} role="alert">{alert.message}</div>
      )}
      {error && <div className="alert alert-danger mt-3">{error}</div>}

      {loading ? (
        <div className="text-center text-muted py-5">Loading…</div>
      ) : (
        <>
          <section className="my-4">
            <h2 className="h6 fw-bold text-uppercase text-muted">Active — upcoming or currently in use</h2>
            <div className="card border-0 shadow-sm mb-3">
              <div className="card-header bg-white fw-semibold">Bookings</div>
              <div className="table-responsive">
                <table className="table align-middle mb-0">
                  <thead className="table-light">
                    <tr>
                      <th>Booking</th><th>Slot</th><th>Vehicle</th><th>Plate</th><th>Arrival</th><th>Status</th><th></th>
                    </tr>
                  </thead>
                  <tbody>
                    {activeBookings.length ? renderBookings(activeBookings) : (
                      <tr><td colSpan={7} className="text-muted text-center py-3">No active bookings.</td></tr>
                    )}
                  </tbody>
                </table>
              </div>
            </div>
            <div className="card border-0 shadow-sm">
              <div className="card-header bg-white fw-semibold">Monthly Passes</div>
              <div className="table-responsive">
                <table className="table align-middle mb-0">
                  <thead className="table-light">
                    <tr>
                      <th>Pass</th><th>Plan</th><th>Plate</th><th>Start</th><th>End</th><th>Status</th><th></th>
                    </tr>
                  </thead>
                  <tbody>
                    {activePasses.length ? renderPasses(activePasses) : (
                      <tr><td colSpan={7} className="text-muted text-center py-3">No active monthly passes.</td></tr>
                    )}
                  </tbody>
                </table>
              </div>
            </div>
          </section>

          <section className="my-4">
            <h2 className="h6 fw-bold text-uppercase text-muted">Used / finished</h2>
            <div className="card border-0 shadow-sm mb-3">
              <div className="card-header bg-white fw-semibold">Bookings</div>
              <div className="table-responsive">
                <table className="table align-middle mb-0">
                  <thead className="table-light">
                    <tr>
                      <th>Booking</th><th>Slot</th><th>Vehicle</th><th>Plate</th><th>Arrival</th><th>Status</th><th></th>
                    </tr>
                  </thead>
                  <tbody>
                    {finishedBookings.length ? renderBookings(finishedBookings) : (
                      <tr><td colSpan={7} className="text-muted text-center py-3">No finished bookings.</td></tr>
                    )}
                  </tbody>
                </table>
              </div>
            </div>
            <div className="card border-0 shadow-sm">
              <div className="card-header bg-white fw-semibold">Monthly Passes</div>
              <div className="table-responsive">
                <table className="table align-middle mb-0">
                  <thead className="table-light">
                    <tr>
                      <th>Pass</th><th>Plan</th><th>Plate</th><th>Start</th><th>End</th><th>Status</th><th></th>
                    </tr>
                  </thead>
                  <tbody>
                    {finishedPasses.length ? renderPasses(finishedPasses) : (
                      <tr><td colSpan={7} className="text-muted text-center py-3">No finished monthly passes.</td></tr>
                    )}
                  </tbody>
                </table>
              </div>
            </div>
          </section>

          <section className="my-4">
            <h2 className="h6 fw-bold text-uppercase text-muted">My Issues</h2>
            <div className="card border-0 shadow-sm">
              <div className="table-responsive">
                <table className="table align-middle mb-0">
                  <thead className="table-light">
                    <tr><th>#</th><th>Type</th><th>Status</th><th>Priority</th><th>Staff response</th><th>Submitted</th></tr>
                  </thead>
                  <tbody>
                    {issues.length ? issues.map((i) => (
                      <tr key={i.customerIssueId}>
                        <td className="ps-3 fw-semibold">#{i.customerIssueId}</td>
                        <td>{typeLabel(i.issueType)}</td>
                        <td><span className="badge bg-light text-dark border">{String(i.status)}</span></td>
                        <td><span className="badge bg-info text-dark">{String(i.priority)}</span></td>
                        <td style={{ maxWidth: 320 }}>{i.staffResponse || <span className="text-muted">No response yet</span>}</td>
                        <td>{fmt(i.createdAt)}</td>
                      </tr>
                    )) : (
                      <tr><td colSpan={6} className="text-muted text-center py-3">You have not reported any issues yet.</td></tr>
                    )}
                  </tbody>
                </table>
              </div>
            </div>
          </section>
        </>
      )}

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
                </div>
                <div className="modal-footer">
                  <button type="button" className="btn btn-outline-secondary" onClick={() => setTarget(null)} disabled={submitting}>Cancel</button>
                  <button type="submit" className="btn text-white" style={{ background: 'var(--sp-primary)' }} disabled={submitting}>
                    {submitting ? 'Submitting…' : 'Submit Issue'}
                  </button>
                </div>
              </form>
            </div>
          </div>
        </div>
      )}
    </div>
  )
}
