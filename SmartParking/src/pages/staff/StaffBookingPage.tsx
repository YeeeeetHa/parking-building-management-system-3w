import { useEffect, useRef, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import QRCode from 'qrcode'
import FormCard from '../../components/FormCard'
import PageHeader from '../../components/PageHeader'
import { useVehicleTypes } from '../../hooks/useVehicleTypes'
import { requestJson } from '../admin/adminApi'
import { AdminLayout } from '../admin/adminShared'
import styles from './StaffBookingPage.module.css'

type SlotOption = {
  slotId: number
  slotCode: string
  slotType: string
  areaCode: string
}

type SlotsResponse = {
  success: boolean
  slots: SlotOption[]
}

type BookingResult = {
  success: boolean
  replayed: boolean
  bookingId: number
  ticketId: number
  qrText: string
  message: string
}

function newIdempotencyKey() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID()
  }
  return `staffbk-${Date.now()}-${Math.random().toString(36).slice(2)}`
}

export default function StaffBookingPage() {
  const { data: vehicleTypes, loading: loadingVehicleTypes } = useVehicleTypes()

  // Form fields
  const [customerName, setCustomerName] = useState('')
  const [phone, setPhone] = useState('')
  const [email, setEmail] = useState('')
  const [licensePlate, setLicensePlate] = useState('')
  const [vehicleTypeId, setVehicleTypeId] = useState('')
  const [slotId, setSlotId] = useState('')
  const [paymentMethod, setPaymentMethod] = useState('Cash')

  // Set default arrival date-time (15 mins in future)
  const getDefaultArrivalTime = () => {
    const now = new Date(Date.now() + 15 * 60_000)
    now.setMinutes(Math.ceil(now.getMinutes() / 5) * 5) // round to nearest 5 mins
    now.setSeconds(0)
    now.setMilliseconds(0)
    const tzOffset = now.getTimezoneOffset() * 60000; // in ms
    const localISOTime = (new Date(now.getTime() - tzOffset)).toISOString().slice(0, 16);
    return localISOTime;
  }

  // Set default departure date-time (2 hours after default arrival)
  const getDefaultDepartureTime = (arrivalISO: string) => {
    const arr = new Date(arrivalISO)
    const dep = new Date(arr.getTime() + 2 * 60 * 60_000)
    const tzOffset = dep.getTimezoneOffset() * 60000;
    const localISOTime = (new Date(dep.getTime() - tzOffset)).toISOString().slice(0, 16);
    return localISOTime;
  }

  const [arrivalTime, setArrivalTime] = useState(getDefaultArrivalTime())
  const [departureTime, setDepartureTime] = useState(getDefaultDepartureTime(getDefaultArrivalTime()))

  // Slots loading state
  const [slots, setSlots] = useState<SlotOption[]>([])
  const [loadingSlots, setLoadingSlots] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')
  const [result, setResult] = useState<BookingResult | null>(null)

  const idempotencyKey = useRef<string | null>(null)
  const qrCanvas = useRef<HTMLCanvasElement>(null)

  // Load compatible slots whenever times or vehicle type changes
  async function loadSlots() {
    if (!vehicleTypeId || !arrivalTime || !departureTime) {
      setSlots([])
      setSlotId('')
      return
    }
    setLoadingSlots(true)
    setError('')
    try {
      const response = await requestJson<SlotsResponse>(
        `/api/v1/staff/bookings/slots?vehicleType=${encodeURIComponent(vehicleTypeId)}`
        + `&arrivalTime=${encodeURIComponent(arrivalTime)}`
        + `&departureTime=${encodeURIComponent(departureTime)}`
      )
      setSlots(response.slots)
      setSlotId((current) => response.slots.some((slot) => String(slot.slotId) === current) ? current : '')
    } catch (err) {
      setSlots([])
      setSlotId('')
      setError(err instanceof Error ? err.message : 'Unable to load compatible slots.')
    } finally {
      setLoadingSlots(false)
    }
  }

  useEffect(() => {
    void loadSlots()
  }, [vehicleTypeId, arrivalTime, departureTime])

  // Generate QR code canvas
  useEffect(() => {
    if (!result?.qrText || !qrCanvas.current) return
    void QRCode.toCanvas(qrCanvas.current, result.qrText, {
      width: 260,
      margin: 2,
      errorCorrectionLevel: 'M',
      color: { dark: '#1e3a8a', light: '#ffffff' },
    })
  }, [result])

  function markRequestChanged() {
    idempotencyKey.current = null
    setError('')
  }

  const handlePrint = () => {
    window.print()
  }

  const handleReset = () => {
    setCustomerName('')
    setPhone('')
    setEmail('')
    setLicensePlate('')
    setVehicleTypeId('')
    setSlotId('')
    setPaymentMethod('Cash')
    const defaultArrival = getDefaultArrivalTime()
    setArrivalTime(defaultArrival)
    setDepartureTime(getDefaultDepartureTime(defaultArrival))
    setSlots([])
    setError('')
    setResult(null)
    idempotencyKey.current = null
  }

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault()
    if (!customerName.trim() || !phone.trim() || !email.trim() || !licensePlate.trim() 
        || !vehicleTypeId || !slotId || !arrivalTime || !departureTime) {
      setError('Please complete all form fields.')
      return
    }
    if (!/^\d{10}$/.test(phone.trim())) {
      setError('Phone number must be exactly 10 digits.')
      return
    }

    setSubmitting(true)
    setError('')

    if (!idempotencyKey.current) {
      idempotencyKey.current = newIdempotencyKey()
    }

    try {
      const payload = new URLSearchParams()
      payload.append('customerName', customerName.trim())
      payload.append('customerPhone', phone.trim())
      payload.append('customerEmail', email.trim())
      payload.append('licensePlate', licensePlate.trim())
      payload.append('vehicleType', vehicleTypeId)
      payload.append('slotId', slotId)
      payload.append('paymentMethod', paymentMethod)
      payload.append('arrivalTime', arrivalTime)
      payload.append('departureTime', departureTime)
      payload.append('idempotencyKey', idempotencyKey.current)

      const response = await requestJson<BookingResult>('/api/v1/staff/bookings', {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: payload.toString(),
      })

      setResult(response)
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to create staff booking.')
    } finally {
      setSubmitting(false)
    }
  }

  const selectedVehicleType = vehicleTypes?.find((vt) => String(vt.typeId) === vehicleTypeId)

  return (
    <AdminLayout>
        <div className="d-flex align-items-center gap-2 mb-3">
          <Link to="/staff/dashboard" className="btn btn-sm btn-outline-secondary">
            <i className="bi bi-arrow-left me-1" /> Back
          </Link>
          <span className="text-muted">|</span>
          <span className="text-secondary small fw-medium">Staff Operations</span>
        </div>

        <PageHeader
          title="Create Customer Booking"
          description="Create a new advance booking for a customer. Booking integrity constraints and rate limits apply."
        />

        {error && (
          <div className="alert alert-danger rounded-4 p-3 mb-4 shadow-sm" role="alert">
            <i className="bi bi-exclamation-triangle-fill me-2" />
            {error}
          </div>
        )}

        {result ? (
          // Success State (displays QR Ticket)
          <div className={styles.successCard}>
            <div className={styles.successHeader}>
              <i className="bi bi-check-circle-fill" />
              <div>
                <h3 className="h4 mb-1 fw-bold">Advance Booking Created</h3>
                <p className="text-muted small mb-0">
                  {result.replayed ? 'Request replayed. Ticket details retrieved successfully.' : 'The slot is successfully reserved.'}
                </p>
              </div>
            </div>

            <div className="row g-4 align-items-center">
              <div className="col-12 col-md-5 text-center">
                <div className={styles.qrBox}>
                  <canvas ref={qrCanvas} />
                </div>
                <small className={styles.qrText}>Ticket ID: {result.ticketId}</small>
              </div>
              <div className="col-12 col-md-7">
                <dl className={styles.details}>
                  <div>
                    <dt>Customer Name</dt>
                    <dd>{customerName}</dd>
                  </div>
                  <div>
                    <dt>Phone / Email</dt>
                    <dd>{phone}<br /><span className="small text-muted">{email}</span></dd>
                  </div>
                  <div>
                    <dt>Vehicle Info</dt>
                    <dd>{licensePlate} <span className="badge bg-primary ms-1">{selectedVehicleType?.typeName}</span></dd>
                  </div>
                  <div>
                    <dt>Assigned Slot</dt>
                    <dd className="text-primary">{slots.find(s => String(s.slotId) === slotId)?.slotCode || 'N/A'}</dd>
                  </div>
                  <div>
                    <dt>Arrival Time</dt>
                    <dd className="text-success">{new Date(arrivalTime).toLocaleString()}</dd>
                  </div>
                  <div>
                    <dt>Departure Time</dt>
                    <dd className="text-danger">{new Date(departureTime).toLocaleString()}</dd>
                  </div>
                  <div>
                    <dt>Payment Method</dt>
                    <dd>{paymentMethod}</dd>
                  </div>
                  <div>
                    <dt>Status</dt>
                    <dd className="text-info">ACTIVE (RESERVED)</dd>
                  </div>
                </dl>
              </div>
            </div>

            <div className="d-flex justify-content-end gap-2 mt-4">
              <button type="button" className="btn btn-outline-primary" onClick={handlePrint}>
                <i className="bi bi-printer me-2" /> Print Ticket
              </button>
              <button type="button" className="btn btn-primary fw-bold" onClick={handleReset}>
                Create Another Booking
              </button>
            </div>
          </div>
        ) : (
          // Form State
          <FormCard maxWidth="800px">
            <h2 className="h4 fw-bold mb-4 d-flex align-items-center gap-2">
              <i className="bi bi-calendar-plus" /> Reservation Details
            </h2>
            <form onSubmit={handleSubmit}>
              <div className={styles.transactionNote}>
                <i className="bi bi-info-circle-fill me-2 mt-1" />
                <div>
                  <strong>Staff booking mode:</strong> You are acting as staff. No-show limits and active booking count blocks for this customer are bypassed, but slot/vehicle overlapping checks are enforced.
                </div>
              </div>

              <div className="row g-3 mb-4">
                <div className="col-12 col-md-6">
                  <label className="form-label fw-bold text-secondary">Customer Full Name</label>
                  <input
                    type="text"
                    className="form-control"
                    placeholder="Enter customer name"
                    value={customerName}
                    onChange={(e) => { setCustomerName(e.target.value); markRequestChanged(); }}
                    required
                  />
                </div>
                <div className="col-12 col-md-6">
                  <label className="form-label fw-bold text-secondary">Phone Number</label>
                  <input
                    type="tel"
                    className="form-control"
                    placeholder="e.g. 0912345678"
                    maxLength={10}
                    value={phone}
                    onChange={(e) => { setPhone(e.target.value.replace(/\D/g, '').slice(0, 10)); markRequestChanged(); }}
                    required
                  />
                </div>
                <div className="col-12 col-md-6">
                  <label className="form-label fw-bold text-secondary">Email Address</label>
                  <input
                    type="email"
                    className="form-control"
                    placeholder="customer@email.com"
                    value={email}
                    onChange={(e) => { setEmail(e.target.value); markRequestChanged(); }}
                    required
                  />
                </div>
                <div className="col-12 col-md-6">
                  <label className="form-label fw-bold text-secondary">License Plate</label>
                  <input
                    type="text"
                    className="form-control"
                    placeholder="e.g. 30A-12345"
                    value={licensePlate}
                    onChange={(e) => { setLicensePlate(e.target.value); markRequestChanged(); }}
                    required
                  />
                </div>
              </div>

              <div className="row g-3 mb-4">
                <div className="col-12 col-md-6">
                  <label className="form-label fw-bold text-secondary">Arrival Date & Time</label>
                  <input
                    type="datetime-local"
                    inputMode="numeric"
                    step={60}
                    autoComplete="off"
                    title="Type the arrival date and time, or use the calendar button."
                    className="form-control"
                    value={arrivalTime}
                    onChange={(e) => { setArrivalTime(e.target.value); markRequestChanged(); }}
                    required
                  />
                </div>
                <div className="col-12 col-md-6">
                  <label className="form-label fw-bold text-secondary">Departure Date & Time</label>
                  <input
                    type="datetime-local"
                    inputMode="numeric"
                    step={60}
                    autoComplete="off"
                    title="Type the departure date and time, or use the calendar button."
                    className="form-control"
                    value={departureTime}
                    onChange={(e) => { setDepartureTime(e.target.value); markRequestChanged(); }}
                    required
                  />
                </div>
                <div className="col-12 form-text">
                  Type the date and time directly with the keyboard or use the calendar button.
                </div>
              </div>

              <div className="row g-3 mb-4">
                <div className="col-12 col-md-6">
                  <label className="form-label fw-bold text-secondary">Vehicle Type</label>
                  <select
                    className="form-select"
                    value={vehicleTypeId}
                    onChange={(e) => { setVehicleTypeId(e.target.value); markRequestChanged(); }}
                    required
                  >
                    <option value="">-- Select Vehicle Type --</option>
                    {loadingVehicleTypes ? (
                      <option disabled>Loading...</option>
                    ) : (
                      vehicleTypes?.map((vt) => (
                        <option key={vt.typeId} value={vt.typeId}>
                          {vt.typeName}
                        </option>
                      ))
                    )}
                  </select>
                </div>
                <div className="col-12 col-md-6">
                  <label className="form-label fw-bold text-secondary">Payment Method</label>
                  <select
                    className="form-select"
                    value={paymentMethod}
                    onChange={(e) => { setPaymentMethod(e.target.value); markRequestChanged(); }}
                    required
                  >
                    <option value="Cash">Cash</option>
                    <option value="VNPay">VNPay</option>
                  </select>
                </div>
              </div>

              <div className="mb-4">
                <label className="form-label fw-bold text-secondary">Available Compatible Slot</label>
                <select
                  className="form-select"
                  value={slotId}
                  onChange={(e) => { setSlotId(e.target.value); markRequestChanged(); }}
                  disabled={loadingSlots || !slots.length}
                  required
                >
                  <option value="">
                    {loadingSlots
                      ? 'Loading slots...'
                      : !vehicleTypeId
                      ? 'Select vehicle type & times first'
                      : !slots.length
                      ? 'No available compatible slots found for this time range'
                      : `-- Select Slot (${slots.length} available) --`}
                  </option>
                  {slots.map((s) => (
                    <option key={s.slotId} value={s.slotId}>
                      Slot {s.slotCode} (Zone {s.areaCode})
                    </option>
                  ))}
                </select>
              </div>

              <div className="d-flex justify-content-end gap-2 mt-4">
                <Link to="/staff/dashboard" className="btn btn-outline-secondary">
                  Cancel
                </Link>
                <button
                  type="submit"
                  className="btn btn-primary fw-bold"
                  disabled={submitting || loadingSlots || !slotId}
                >
                  {submitting ? 'Creating Booking...' : 'Create Booking'}
                </button>
              </div>
            </form>
          </FormCard>
        )}
    </AdminLayout>
  )
}
