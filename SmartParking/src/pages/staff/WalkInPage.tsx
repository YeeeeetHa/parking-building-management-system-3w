import { useEffect, useRef, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import FormCard from '../../components/FormCard'
import PageHeader from '../../components/PageHeader'
import { useVehicleTypes } from '../../hooks/useVehicleTypes'
import { checkBlacklistIdentifiers } from '../../utils/blacklistCheck'
import { ApiError, requestJson } from '../admin/adminApi'
import { AdminLayout } from '../admin/adminShared'
import styles from './WalkInPage.module.css'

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

type QrCardsResponse = {
  success: boolean
  cards: Array<{ cardCode: string; qrCardText: string }>
}

type WalkInResult = {
  success: boolean
  replayed: boolean
  bookingId: number
  ticketId: number
  qrText: string
  qrCardCode: string
  qrCardText: string
  slotCode: string
  licensePlate: string
  vehicleType: string
  customerName: string
  customerPhone: string
  customerEmail: string
  entryTime: string
  status: string
}

const FALLBACK_FIXED_QR_CARD = 'WALKIN_CARD:CARD_CODE=WALKIN-001;TOKEN=walkin-card-001-fixed-token-2026'

function newIdempotencyKey() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID()
  }
  return `walkin-${Date.now()}-${Math.random().toString(36).slice(2)}`
}

function formatLicensePlateInput(rawValue: string, vehicleTypeId: string) {
  const upper = rawValue.toUpperCase()
  // Check if it's a temporary plate (starts with T or TEMP) and format accordingly
  if (/^T/i.test(upper)) {
    const clean = upper.replace(/[^0-9A-Z]/g, "");
    
    // 1. Starts with TEMP
    if (clean.startsWith("TEMP")) {
      const rest = clean.slice(4).slice(0, 12);
      return rest ? `TEMP-${rest}` : "TEMP";
    }
    
    // 2. Starts with T followed by 2 digits (e.g. T51)
    const matchT2 = clean.match(/^T([0-9]{0,2})/);
    if (matchT2 && matchT2[1].length === 2) {
      const prefix = "T" + matchT2[1];
      const rest = clean.slice(3);
      if (rest) {
        if (/^[0-9]+$/.test(rest)) {
          if (rest.length <= 3) {
            return `${prefix}-${rest}`;
          } else {
            const firstThree = rest.slice(0, 3);
            const lastTwo = rest.slice(3, 5);
            return `${prefix}-${firstThree}.${lastTwo}`;
          }
        } else {
          return `${prefix}-${rest.slice(0, 12)}`;
        }
      }
      return prefix;
    }
    
    // 3. Starts with T followed by non-digits, or just T
    const matchT1 = clean.match(/^T[0-9]?$/);
    if (matchT1) {
      return clean;
    }
    
    // Otherwise it is T + letters, format as T-rest
    const rest = clean.slice(1).slice(0, 12);
    return rest ? `T-${rest}` : "T";
  }
  const compact = upper.replace(/[^A-Z0-9]/g, '').slice(0, 9)
  const area = compact.slice(0, 2).replace(/\D/g, '')
  const tail = compact.slice(2)

  if (vehicleTypeId === '1') {
    const firstSeriesCharacter = tail.slice(0, 1).replace(/[^A-Z]/g, '')
    const secondSeriesCharacter = firstSeriesCharacter
      ? tail.slice(1, 2).replace(/[^A-Z0-9]/g, '')
      : ''
    const series = firstSeriesCharacter + secondSeriesCharacter
    const numbers = tail.slice(series.length).replace(/\D/g, '').slice(0, 5)
    let formattedNumbers = numbers
    if (numbers.length === 5) {
      formattedNumbers = numbers.slice(0, 3) + "." + numbers.slice(3)
    }
    return area
      + (series ? `-${series}` : '')
      + (formattedNumbers ? ` ${formattedNumbers}` : '')
  }

  const series = tail.match(/^[A-Z]{0,2}/)?.[0] ?? ''
  const numbers = tail.slice(series.length).replace(/\D/g, '').slice(0, 5)
  let formattedNumbers = numbers
  if (numbers.length === 5) {
    formattedNumbers = numbers.slice(0, 3) + "." + numbers.slice(3)
  }
  return area
    + (series ? `-${series}` : '')
    + (formattedNumbers ? `-${formattedNumbers}` : '')
}

function isValidFormattedLicensePlate(value: string, vehicleTypeId: string) {
  const plate = value.trim().toUpperCase()
  const tempPattern = /^(?:[Tt][0-9]{2}|[Tt][Ee][Mm][Pp]|[Tt])[- ]?(?:[A-Za-z0-9.-]{4,12})$/
  if (tempPattern.test(plate)) {
    return true
  }
  return vehicleTypeId === '1'
    ? /^\d{2}-[A-Z][A-Z0-9] (?:\d{4,5}|\d{3}\.\d{2})$/.test(plate)
    : /^\d{2}-[A-Z]{1,2}-(?:\d{4,5}|\d{3}\.\d{2})$/.test(plate)
}

function toBackendCompatibleLicensePlate(value: string, vehicleTypeId: string) {
  const plate = value.trim().toUpperCase()
  const tempPattern = /^(?:[Tt][0-9]{2}|[Tt][Ee][Mm][Pp]|[Tt])[- ]?(?:[A-Za-z0-9.-]{4,12})$/
  if (tempPattern.test(plate)) {
    return plate
  }
  if (vehicleTypeId === '1') return plate

  const compact = value.toUpperCase().replace(/[^A-Z0-9]/g, '')
  const area = compact.slice(0, 2)
  const tail = compact.slice(2)
  const series = tail.match(/^[A-Z]{1,2}/)?.[0] ?? ''
  const numbers = tail.slice(series.length)
  return `${area}${series}-${numbers}`
}

function isValidWalkInQrCard(value: string) {
  const text = value.trim()
  if (!text.startsWith('WALKIN_CARD:')) return false

  const fields = new Map(
    text.slice('WALKIN_CARD:'.length).split(';').map((part) => {
      const separator = part.indexOf('=')
      return separator < 0
        ? ['', '']
        : [part.slice(0, separator).trim(), part.slice(separator + 1).trim()]
    }),
  )
  return Boolean(fields.get('CARD_CODE')) && (fields.get('TOKEN')?.length ?? 0) >= 16
}

export default function StaffWalkInPage() {
  const { data: vehicleTypes, error: vehicleTypeError, loading: loadingVehicleTypes } = useVehicleTypes()
  const [customerName, setCustomerName] = useState('')
  const [phone, setPhone] = useState('')
  const [email, setEmail] = useState('')
  const [licensePlate, setLicensePlate] = useState('')
  const [vehicleTypeId, setVehicleTypeId] = useState('')
  const [slotId, setSlotId] = useState('')
  const [qrCardText, setQrCardText] = useState(FALLBACK_FIXED_QR_CARD)
  const [slots, setSlots] = useState<SlotOption[]>([])
  const [loadingSlots, setLoadingSlots] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')
  const [licensePlateError, setLicensePlateError] = useState('')
  const [qrCardError, setQrCardError] = useState('')
  const [blacklistErrors, setBlacklistErrors] = useState<{ email?: string; licensePlate?: string }>({})
  const [result, setResult] = useState<WalkInResult | null>(null)
  const [autoPicking, setAutoPicking] = useState(false)
  const [faceImage, setFaceImage] = useState('')
  const [capturingFace, setCapturingFace] = useState(false)
  const idempotencyKey = useRef<string | null>(null)
  const faceVideoRef = useRef<HTMLVideoElement | null>(null)

  async function loadSlots(typeId: string) {
    if (!typeId) {
      setSlots([])
      setSlotId('')
      return
    }
    setLoadingSlots(true)
    setError('')
    try {
      const response = await requestJson<SlotsResponse>(
        `/api/v1/walk-ins/slots?vehicleTypeId=${encodeURIComponent(typeId)}`,
      )
      setSlots(response.slots)
      setSlotId((current) => response.slots.some((slot) => String(slot.slotId) === current) ? current : '')
    } catch (err) {
      setSlots([])
      setSlotId('')
      setError(err instanceof Error ? err.message : 'Unable to load available slots.')
    } finally {
      setLoadingSlots(false)
    }
  }

  async function autoPickSlot() {
    if (!vehicleTypeId) return
    setAutoPicking(true)
    setError('')
    try {
      const response = await requestJson<SlotsResponse>(
        `/api/v1/walk-ins/slots/auto-pick?vehicleTypeId=${encodeURIComponent(vehicleTypeId)}`,
      )
      setSlots(response.slots)
      if (response.slots.length > 0) setSlotId(String(response.slots[0].slotId))
      else setError('No compatible slot found for auto-select.')
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to auto-select a slot.')
    } finally {
      setAutoPicking(false)
    }
  }

  async function captureFace() {
    if (!navigator.mediaDevices?.getUserMedia) {
      setError('Browser does not support camera capture.')
      return
    }
    setCapturingFace(true)
    setError('')
    try {
      const stream = await navigator.mediaDevices.getUserMedia({
        audio: false,
        video: { facingMode: 'user', width: { ideal: 640 }, height: { ideal: 480 } },
      })
      const video = faceVideoRef.current
      if (!video) throw new Error('Face camera preview unavailable.')
      video.srcObject = stream
      video.muted = true
      video.playsInline = true
      await video.play()
      await new Promise<void>((resolve) => { video.onloadeddata = () => resolve() })
      const canvas = document.createElement('canvas')
      canvas.width = video.videoWidth || 640
      canvas.height = video.videoHeight || 480
      canvas.getContext('2d')?.drawImage(video, 0, 0, canvas.width, canvas.height)
      setFaceImage(canvas.toDataURL('image/jpeg', 0.9))
      stream.getTracks().forEach((track) => track.stop())
      video.srcObject = null
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to capture face photo.')
    } finally {
      setCapturingFace(false)
    }
  }

  async function loadDefaultQrCard() {
    try {
      const response = await requestJson<QrCardsResponse>('/api/v1/walk-ins/qr-cards')
      const availableCard = response.cards[0]
      setQrCardText(availableCard?.qrCardText || '')
      setQrCardError(availableCard ? '' : 'No fixed QR card is currently available.')
    } catch {
      // Keep walk-in usable while an older backend version without the
      // discovery endpoint is still running. The transaction still validates
      // that this registered fallback card is available before assigning it.
      setQrCardText(FALLBACK_FIXED_QR_CARD)
      setQrCardError('')
    }
  }

  useEffect(() => {
    void loadSlots(vehicleTypeId)
  }, [vehicleTypeId])

  useEffect(() => {
    void loadDefaultQrCard()
  }, [])

  function markRequestChanged() {
    idempotencyKey.current = null
    setError('')
  }

  async function validateBlacklist(checkEmail = true, checkLicensePlate = true) {
    const checkedEmail = checkEmail && /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())
      ? email.trim()
      : undefined
    const checkedPlate = checkLicensePlate && licensePlate.trim()
      ? licensePlate.trim()
      : undefined
    if (!checkedEmail && !checkedPlate) return false

    try {
      const status = await checkBlacklistIdentifiers({
        email: checkedEmail,
        licensePlate: checkedPlate,
      })
      setBlacklistErrors((current) => ({
        ...current,
        ...(checkEmail ? { email: status.emailBlacklisted ? 'Mail is blacklisted' : undefined } : {}),
        ...(checkLicensePlate
          ? { licensePlate: status.licensePlateBlacklisted ? 'License plate is blacklisted' : undefined }
          : {}),
      }))
      return status.emailBlacklisted || status.licensePlateBlacklisted
    } catch {
      // The create endpoint performs the same check transactionally.
      return false
    }
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!vehicleTypeId || !slotId || !licensePlate.trim() || !qrCardText.trim()) {
      setError('Enter the vehicle details, select an available slot, and scan a fixed QR card.')
      return
    }

    const plateExample = vehicleTypeId === '1' ? '51-AA 12345' : '60-A 12544'
    const nextLicensePlateError = isValidFormattedLicensePlate(licensePlate, vehicleTypeId)
      ? ''
      : `Enter a plate matching the selected vehicle type, for example ${plateExample}.`
    const nextQrCardError = isValidWalkInQrCard(qrCardText)
      ? ''
      : 'Scan the full registered QR card. A slot/card number such as O12 is not a valid QR payload.'
    setLicensePlateError(nextLicensePlateError)
    setQrCardError(nextQrCardError)
    if (nextLicensePlateError || nextQrCardError) {
      setError('Please correct the highlighted fields before creating the ticket.')
      return
    }

    setSubmitting(true)
    setError('')
    if (await validateBlacklist()) {
      setError('This walk-in cannot be created because the highlighted information is blacklisted.')
      setSubmitting(false)
      return
    }
    const requestKey = idempotencyKey.current ?? newIdempotencyKey()
    idempotencyKey.current = requestKey

    const body = new URLSearchParams({
      customerName: customerName.trim(),
      phone: phone.trim(),
      email: email.trim().toLowerCase(),
      licensePlate: toBackendCompatibleLicensePlate(licensePlate, vehicleTypeId),
      vehicleTypeId,
      slotId,
      qrCardText: qrCardText.trim(),
    })
    try {
      const created = await requestJson<WalkInResult>('/api/v1/walk-ins', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8',
          'Idempotency-Key': requestKey,
        },
        body,
      })
      setResult({
        ...created,
        licensePlate: formatLicensePlateInput(created.licensePlate, vehicleTypeId),
      })
      if (faceImage && created.ticketId) {
        try {
          await requestJson('/api/v1/scan/face', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
              ticketId: String(created.ticketId),
              action: 'CHECK_IN',
              image: faceImage,
            }),
          })
        } catch {
          // Face photo is best-effort check-in evidence; never block the walk-in.
        }
      }
    } catch (err) {
      const requestError = err instanceof Error
        ? err.message
        : 'Walk-in check-in failed. Retry the same request.'
      if (err instanceof ApiError) {
        const code = String(err.data?.error || err.data?.errorCode || '')
        if (code === 'INVALID_LICENSE_PLATE') setLicensePlateError(err.message)
        if (code.startsWith('QR_CARD_')) setQrCardError(err.message)
      }
      await validateBlacklist()
      await loadSlots(vehicleTypeId)
      await loadDefaultQrCard()
      setError(requestError)
    } finally {
      setSubmitting(false)
    }
  }

  function startAnother() {
    setCustomerName('')
    setPhone('')
    setEmail('')
    setLicensePlate('')
    setQrCardText(FALLBACK_FIXED_QR_CARD)
    setSlotId('')
    setResult(null)
    setError('')
    setLicensePlateError('')
    setQrCardError('')
    setBlacklistErrors({})
    idempotencyKey.current = null
    void loadSlots(vehicleTypeId)
    void loadDefaultQrCard()
  }

  return (
    <AdminLayout>
        <PageHeader
          title="Walk-in check-in"
          description="Create the booking, secure ticket, and occupied-slot transition in one operation."
        />

        {error && <div className="alert alert-danger rounded-4" role="alert">{error}</div>}
        {vehicleTypeError && (
          <div className="alert alert-warning rounded-4" role="alert">
            Vehicle types could not be loaded: {vehicleTypeError}
          </div>
        )}

        {!result ? (
          <FormCard maxWidth="960px">
            <div className={styles.flowLabel}>
              <span className="badge text-bg-primary">Walk-in</span>
              <span>Staff-operated immediate entry</span>
            </div>

            <form onSubmit={handleSubmit} noValidate>
              <div className="row g-3">
                <div className="col-md-6">
                  <label className="form-label fw-semibold" htmlFor="walk-in-name">Customer name <span className="text-muted fw-normal">(optional)</span></label>
                  <input
                    id="walk-in-name"
                    className="form-control"
                    maxLength={100}
                    value={customerName}
                    onChange={(event) => { markRequestChanged(); setCustomerName(event.target.value) }}
                    placeholder="Walk-in Customer"
                  />
                </div>
                <div className="col-md-6">
                  <label className="form-label fw-semibold" htmlFor="walk-in-phone">Phone number <span className="text-muted fw-normal">(optional)</span></label>
                  <input
                    id="walk-in-phone"
                    className="form-control"
                    inputMode="numeric"
                    maxLength={10}
                    value={phone}
                    onChange={(event) => { markRequestChanged(); setPhone(event.target.value.replace(/\D/g, '').slice(0, 10)) }}
                    placeholder="09xxxxxxxx"
                  />
                  <div className="form-text">Use this only when staff need a contact number.</div>
                </div>
                <div className="col-md-6">
                  <label className="form-label fw-semibold" htmlFor="walk-in-email">Email address <span className="text-muted fw-normal">(optional)</span></label>
                  <input
                    id="walk-in-email"
                    className={`form-control ${blacklistErrors.email ? 'is-invalid' : ''}`}
                    type="email"
                    maxLength={255}
                    value={email}
                    onChange={(event) => {
                      markRequestChanged()
                      setEmail(event.target.value)
                      setBlacklistErrors((current) => ({ ...current, email: undefined }))
                    }}
                    onBlur={() => { void validateBlacklist(true, false) }}
                    placeholder="customer@email.com"
                    aria-invalid={Boolean(blacklistErrors.email)}
                  />
                  {blacklistErrors.email
                    ? <div className="invalid-feedback d-block">{blacklistErrors.email}</div>
                    : <div className="form-text">Optional for walk-in customers.</div>}
                </div>
                <div className="col-md-6">
                  <label className="form-label fw-semibold" htmlFor="walk-in-vehicle-type">Vehicle type</label>
                  <select
                    id="walk-in-vehicle-type"
                    className="form-select"
                    required
                    disabled={loadingVehicleTypes}
                    value={vehicleTypeId}
                    onChange={(event) => {
                      markRequestChanged()
                      setVehicleTypeId(event.target.value)
                      setLicensePlate((current) => formatLicensePlateInput(current, event.target.value))
                    }}
                  >
                    <option value="">{loadingVehicleTypes ? 'Loading vehicle types...' : 'Select vehicle type'}</option>
                    {vehicleTypes?.map((type) => (
                      <option key={type.typeId} value={type.typeId}>{type.typeName}</option>
                    ))}
                  </select>
                </div>
                <div className="col-md-6">
                  <label className="form-label fw-semibold" htmlFor="walk-in-plate">License plate</label>
                  <input
                    id="walk-in-plate"
                    className={`form-control text-uppercase ${blacklistErrors.licensePlate || licensePlateError ? 'is-invalid' : ''}`}
                    maxLength={20}
                    required
                    value={licensePlate}
                    onChange={(event) => {
                      markRequestChanged()
                      setLicensePlate(formatLicensePlateInput(event.target.value, vehicleTypeId))
                      setLicensePlateError('')
                      setBlacklistErrors((current) => ({ ...current, licensePlate: undefined }))
                    }}
                    onBlur={() => { void validateBlacklist(false, true) }}
                    placeholder={vehicleTypeId === '1' ? '51-AA 12345' : '60-A 12544'}
                    aria-invalid={Boolean(blacklistErrors.licensePlate || licensePlateError)}
                  />
                  {(blacklistErrors.licensePlate || licensePlateError) && (
                    <div className="invalid-feedback d-block">{blacklistErrors.licensePlate || licensePlateError}</div>
                  )}
                </div>
                <div className="col-12">
                  <div className="d-flex align-items-center justify-content-between gap-3 mb-2">
                    <label className="form-label fw-semibold mb-0" htmlFor="walk-in-slot">Available slot</label>
                    <button
                      type="button"
                      className="btn btn-sm btn-outline-primary"
                      disabled={!vehicleTypeId || loadingSlots || autoPicking}
                      onClick={() => void autoPickSlot()}
                    >
                      <i className="bi bi-magic me-1" /> Auto-select
                    </button>
                    <button
                      type="button"
                      className="btn btn-sm btn-outline-secondary"
                      disabled={!vehicleTypeId || loadingSlots}
                      onClick={() => void loadSlots(vehicleTypeId)}
                    >
                      <i className="bi bi-arrow-clockwise me-1" /> Refresh
                    </button>
                  </div>
                  <select
                    id="walk-in-slot"
                    className="form-select"
                    required
                    disabled={!vehicleTypeId || loadingSlots}
                    value={slotId}
                    onChange={(event) => { markRequestChanged(); setSlotId(event.target.value) }}
                  >
                    <option value="">
                      {loadingSlots ? 'Checking live availability...'
                        : !vehicleTypeId ? 'Select a vehicle type first'
                          : slots.length === 0 ? 'No compatible slots available' : 'Select an available slot'}
                    </option>
                    {slots.map((slot) => (
                      <option key={slot.slotId} value={slot.slotId}>
                        {slot.slotCode} - {slot.areaCode} ({slot.slotType})
                      </option>
                    ))}
                  </select>
                  <div className="form-text">Availability is checked again inside the creation transaction.</div>
                </div>
                <div className="col-12">
                  <label className="form-label fw-semibold" htmlFor="walk-in-qr-card">Fixed QR card</label>
                  <textarea
                    id="walk-in-qr-card"
                    className={`form-control ${qrCardError ? 'is-invalid' : ''}`}
                    required
                    readOnly
                    aria-readonly="true"
                    rows={3}
                    value={qrCardText}
                  />
                  {qrCardError
                    ? <div className="invalid-feedback d-block">{qrCardError}</div>
                    : <div className="form-text">The system automatically fills the first available fixed QR card.</div>}
                </div>
                <div className="col-12">
                  <label className="form-label fw-semibold">Customer face <span className="text-muted fw-normal">(check-in evidence)</span></label>
                  <div className="d-flex align-items-center gap-3">
                    <button
                      type="button"
                      className="btn btn-outline-primary"
                      onClick={() => void captureFace()}
                      disabled={capturingFace}
                    >
                      {capturingFace
                        ? <><span className="spinner-border spinner-border-sm me-1" />Capturing…</>
                        : <><i className="bi bi-person-bounding-box me-1" />Capture face</>}
                    </button>
                    {faceImage && (
                      <div className="d-flex align-items-center gap-2">
                        <img src={faceImage} alt="Captured face" style={{ height: '80px', borderRadius: '8px' }} />
                        <button type="button" className="btn btn-sm btn-link" onClick={() => setFaceImage('')}>Retake</button>
                      </div>
                    )}
                  </div>
                  <video ref={faceVideoRef} className="d-none" muted playsInline />
                  <div className="form-text">The face photo is saved as check-in evidence after the walk-in is created.</div>
                </div>
              </div>

              <div className={styles.transactionNote}>
                <i className="bi bi-shield-check" />
                One submission assigns the selected slot, locks this QR card to the ticket, and checks the vehicle in.
              </div>

              <button
                type="submit"
                className="btn btn-primary w-100 fw-bold"
                disabled={submitting || slots.length === 0 || !slotId || !qrCardText.trim()
                  || Boolean(blacklistErrors.email || blacklistErrors.licensePlate)}
              >
                {submitting ? <><span className="spinner-border spinner-border-sm me-2" />Completing check-in...</>
                  : <><i className="bi bi-car-front-fill me-2" />Create ticket and check in</>}
              </button>
            </form>
          </FormCard>
        ) : (
          <section className={styles.successCard} aria-live="polite">
            <div className={styles.successHeader}>
              <i className="bi bi-check-circle-fill" />
              <div>
                <div className="text-uppercase small fw-bold">Walk-in completed</div>
                <h1 className="h3 mb-0">Vehicle checked in to {result.slotCode}</h1>
              </div>
            </div>

            {result.replayed && (
              <div className="alert alert-info rounded-3 mt-3 mb-0">
                This is the original result of a safely retried request; no duplicate booking was created.
              </div>
            )}

            <div className="row g-4 align-items-center mt-1">
              <div className="col-md-5 text-center">
                <div className={styles.cardHandoff}>
                  <div className={styles.cardIcon}><i className="bi bi-qr-code" /></div>
                  <div className="text-uppercase small fw-bold text-muted">Hand this card to customer</div>
                  <div className={styles.cardCode}>{result.qrCardCode || 'Fixed QR card'}</div>
                  <code className={styles.qrText}>{result.qrCardText}</code>
                </div>
              </div>
              <div className="col-md-7">
                <dl className={styles.details}>
                  <div><dt>Booking</dt><dd>#{result.bookingId}</dd></div>
                  <div><dt>Ticket</dt><dd>#{result.ticketId}</dd></div>
                  <div><dt>QR card</dt><dd>{result.qrCardCode || '-'}</dd></div>
                  <div><dt>License plate</dt><dd>{result.licensePlate}</dd></div>
                  <div><dt>Vehicle type</dt><dd>{result.vehicleType}</dd></div>
                  <div><dt>Phone</dt><dd>{result.customerPhone || '-'}</dd></div>
                  <div><dt>Email</dt><dd>{result.customerEmail || '-'}</dd></div>
                  <div><dt>Status</dt><dd><span className="badge text-bg-success">{result.status}</span></dd></div>
                </dl>
                <div className="d-flex flex-wrap gap-2 mt-4">
                  <button type="button" className="btn btn-primary" onClick={startAnother}>New walk-in</button>
                  <Link to="/staff/dashboard" className="btn btn-outline-secondary">Back to dashboard</Link>
                </div>
              </div>
            </div>
          </section>
        )}
    </AdminLayout>
  )
}
