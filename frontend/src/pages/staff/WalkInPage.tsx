import { useEffect, useLayoutEffect, useRef, useState, useMemo, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import FormCard from '../../components/FormCard'
import PageHeader from '../../components/PageHeader'
import SlotMap from '../../components/booking/SlotMap'
import bookingStyles from '../../components/booking/bookingComponents.module.css'
import { MOTORBIKE_BAY_SIZE, CAR_BAY_SIZE } from '../../constants/bookingConstants'
import { useVehicleTypes } from '../../hooks/useVehicleTypes'
import { formatLicensePlateInput, getPlateRule } from '../../utils/bookingUtils'
import { checkBlacklistIdentifiers } from '../../utils/blacklistCheck'
import { ApiError, requestJson } from '../admin/adminApi'
import { ENDPOINTS } from '../../api/endpoints'
import QRCode from 'qrcode'
import styles from './WalkInPage.module.css'

type SlotOption = {
  slotId: number
  slotCode: string
  slotType: string
  areaCode: string
  status: string
  areaId: string
  mapLayout: string
  floorId: string
  floorName: string
  floorCode: string
  buildingId: string
  buildingCode: string
  buildingName: string
}

type SlotsResponse = {
  success: boolean
  slots: SlotOption[]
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
  customerEmail: string
  entryTime: string
  status: string
}

// Fixed QR Card is no longer used. QR code is generated dynamically and emailed.

function newIdempotencyKey() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID()
  }
  return `walkin-${Date.now()}-${Math.random().toString(36).slice(2)}`
}

// License plate formatting and validation are shared with the customer book
// page (utils/bookingUtils): cars/SUVs format as 29A-123.45 and motorbikes as
// 59-C1 123.45.

// Physical QR Card validation removed.

export default function StaffWalkInPage() {
  const { data: vehicleTypes, error: vehicleTypeError, loading: loadingVehicleTypes } = useVehicleTypes()
  const [customerName, setCustomerName] = useState('')
  const [email, setEmail] = useState('')
  const [licensePlate, setLicensePlate] = useState('')
  const [vehicleTypeId, setVehicleTypeId] = useState('')
  const [slotId, setSlotId] = useState('')
  const [slots, setSlots] = useState<SlotOption[]>([])
  const [loadingSlots, setLoadingSlots] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')
  const [licensePlateError, setLicensePlateError] = useState('')
  const [blacklistErrors, setBlacklistErrors] = useState<{ email?: string; licensePlate?: string }>({})
  const [result, setResult] = useState<WalkInResult | null>(null)
  const [autoPicking, setAutoPicking] = useState(false)
  const [faceImage, setFaceImage] = useState('')
  const [capturingFace, setCapturingFace] = useState(false)
  const [currentZone, setCurrentZone] = useState<string | null>(null)
  const [selectedBuildingId, setSelectedBuildingId] = useState<string | null>(null)
  const [selectedFloorId, setSelectedFloorId] = useState<string | null>(null)
  const [mapScale, setMapScale] = useState(1)
  const mapOuterRef = useRef<HTMLDivElement | null>(null)
  const mapInnerRef = useRef<HTMLDivElement | null>(null)
  const autoScaled = useRef(false)

  type WalkInBuilding = { buildingId: string; buildingCode: string; buildingName: string }
  type WalkInFloor = { floorId: string; floorCode: string; floorName: string; buildingId: string }
  type WalkInZone = {
    areaId: string
    areaCode: string
    floorId: string
    floorCode: string
    floorName: string
    buildingId: string
    buildingCode: string
    buildingName: string
    mapLayout: string
    slotType: string
  }

  // Same building → floor → zone hierarchy the customer book page derives
  // from the flat slot list returned by the backend.
  const hierarchy = useMemo(() => {
    const zoneMap = new Map<string, WalkInZone>()
    const buildingMap = new Map<string, WalkInBuilding>()
    const floorMap = new Map<string, WalkInFloor>()
    slots.forEach((slot) => {
      const areaId = slot.areaId || slot.areaCode
      const floorId = slot.floorId || ''
      const buildingId = slot.buildingId || ''
      if (!zoneMap.has(areaId)) {
        zoneMap.set(areaId, {
          areaId,
          areaCode: slot.areaCode,
          floorId,
          floorCode: slot.floorCode || '',
          floorName: slot.floorName || '',
          buildingId,
          buildingCode: slot.buildingCode || '',
          buildingName: slot.buildingName || '',
          mapLayout: slot.mapLayout || 'STANDARD_CAR',
          slotType: slot.slotType,
        })
      }
      if (buildingId && !buildingMap.has(buildingId)) {
        buildingMap.set(buildingId, {
          buildingId,
          buildingCode: slot.buildingCode || '',
          buildingName: slot.buildingName || '',
        })
      }
      if (floorId && !floorMap.has(floorId)) {
        floorMap.set(floorId, {
          floorId,
          floorCode: slot.floorCode || '',
          floorName: slot.floorName || '',
          buildingId,
        })
      }
    })
    return {
      zones: Array.from(zoneMap.values()),
      buildings: Array.from(buildingMap.values()),
      floors: Array.from(floorMap.values()),
    }
  }, [slots])

  const filteredFloors = useMemo(
    () => hierarchy.floors.filter((floor) => !selectedBuildingId || floor.buildingId === selectedBuildingId),
    [hierarchy.floors, selectedBuildingId],
  )

  const filteredZones = useMemo(
    () => hierarchy.zones.filter(
      (zone) =>
        (!selectedBuildingId || zone.buildingId === selectedBuildingId) &&
        (!selectedFloorId || zone.floorId === selectedFloorId),
    ),
    [hierarchy.zones, selectedBuildingId, selectedFloorId],
  )

  const zoneSlots = useMemo(() => {
    return currentZone
      ? slots.filter((slot) => (slot.areaId || slot.areaCode) === currentZone)
      : []
  }, [slots, currentZone])

  const emptySlots = useMemo(
    () => slots.filter((slot) => String(slot.status ?? '').trim().toLowerCase() === 'empty'),
    [slots],
  )

  useEffect(() => {
    if (slots.length === 0) {
      setCurrentZone(null)
      setSelectedBuildingId(null)
      setSelectedFloorId(null)
      return
    }
    const nextBuilding = selectedBuildingId && hierarchy.buildings.some((b) => b.buildingId === selectedBuildingId)
      ? selectedBuildingId
      : hierarchy.buildings[0]?.buildingId ?? null
    const nextFloor = selectedFloorId && hierarchy.floors.some(
      (floor) => floor.floorId === selectedFloorId && (!nextBuilding || floor.buildingId === nextBuilding),
    )
      ? selectedFloorId
      : hierarchy.floors.find((floor) => !nextBuilding || floor.buildingId === nextBuilding)?.floorId ?? null
    const nextZone = currentZone && hierarchy.zones.some((zone) => zone.areaId === currentZone)
      ? currentZone
      : hierarchy.zones.find(
          (zone) =>
            (!nextBuilding || zone.buildingId === nextBuilding) &&
            (!nextFloor || zone.floorId === nextFloor),
        )?.areaId ?? hierarchy.zones[0]?.areaId ?? null
    setSelectedBuildingId(nextBuilding)
    setSelectedFloorId(nextFloor)
    setCurrentZone(nextZone)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [slots, hierarchy])

  const idempotencyKey = useRef<string | null>(null)
  const faceVideoRef = useRef<HTMLVideoElement | null>(null)
  const qrCanvasRef = useRef<HTMLCanvasElement | null>(null)

  const [cameras, setCameras] = useState<Array<{ id: string; label: string }>>([])
  const [selectedFaceCameraId, setSelectedFaceCameraId] = useState('')
  const [faceCameraRunning, setFaceCameraRunning] = useState(false)
  const faceStreamRef = useRef<MediaStream | null>(null)
  const [capturedPhotoUrl, setCapturedPhotoUrl] = useState('')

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
        `${ENDPOINTS.walkIns.availableSlots}?vehicleTypeId=${encodeURIComponent(typeId)}`,
      )
      setSlots(response.slots)
      setSlotId((current) => response.slots.some((slot) => String(slot.slotId) === current
        && String(slot.status ?? '').trim().toLowerCase() === 'empty') ? current : '')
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
        `${ENDPOINTS.walkIns.autoPick}?vehicleTypeId=${encodeURIComponent(vehicleTypeId)}`,
      )
      const candidates = response.slots
      if (candidates.length === 0) {
        setError('No compatible slot found for auto-select.')
        return
      }
      const picked = candidates[0]
      setSlots((current) => (current.some((slot) => slot.slotId === picked.slotId) ? current : [picked, ...current]))
      setSlotId(String(picked.slotId))
      setCurrentZone(picked.areaId || picked.areaCode)
      if (picked.buildingId) setSelectedBuildingId(picked.buildingId)
      if (picked.floorId) setSelectedFloorId(picked.floorId)
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to auto-select a slot.')
    } finally {
      setAutoPicking(false)
    }
  }

  function handleBuildingChange(buildingId: string) {
    setSelectedBuildingId(buildingId || null)
    const buildingFloors = hierarchy.floors.filter((floor) => floor.buildingId === buildingId)
    const firstFloorId = buildingFloors[0]?.floorId ?? null
    setSelectedFloorId(firstFloorId)
    const firstZone = hierarchy.zones.find(
      (zone) => zone.buildingId === buildingId && (firstFloorId ? zone.floorId === firstFloorId : true),
    )
    setCurrentZone(firstZone?.areaId ?? null)
  }

  function handleFloorChange(floorId: string) {
    setSelectedFloorId(floorId || null)
    const firstZone = hierarchy.zones.find(
      (zone) => zone.buildingId === selectedBuildingId && (floorId ? zone.floorId === floorId : true),
    )
    setCurrentZone(firstZone?.areaId ?? null)
  }

  // Auto-scale the slot map to fit, mirroring the customer book page.
  useLayoutEffect(() => {
    if (autoScaled.current || !mapOuterRef.current || !mapInnerRef.current) return
    if (slots.length === 0 || loadingSlots) return
    const outerWidth = mapOuterRef.current.clientWidth
    const innerWidth = mapInnerRef.current.scrollWidth
    if (innerWidth > 0 && outerWidth > 0) {
      if (innerWidth > outerWidth) {
        const neededScale = +(outerWidth / innerWidth).toFixed(2)
        setMapScale(Math.max(0.4, neededScale - 0.05))
      } else {
        setMapScale(1)
      }
      autoScaled.current = true
    }
  }, [slots, loadingSlots])

  useEffect(() => {
    return () => {
      if (faceStreamRef.current) {
        faceStreamRef.current.getTracks().forEach((track) => track.stop())
      }
    }
  }, [])

  const stopFaceCamera = () => {
    const stream = faceStreamRef.current
    if (stream) {
      stream.getTracks().forEach((track) => track.stop())
    }
    const video = faceVideoRef.current
    if (video) {
      video.pause()
      video.srcObject = null
    }
    faceStreamRef.current = null
    setFaceCameraRunning(false)
  }

  const startFaceCamera = async () => {
    setError('')
    try {
      stopFaceCamera()
      localStorage.setItem('sp_walkin_face_camera_id', selectedFaceCameraId)

      let stream
      try {
        stream = await navigator.mediaDevices.getUserMedia({
          audio: false,
          video: {
            deviceId: selectedFaceCameraId ? { exact: selectedFaceCameraId } : undefined,
            width: { ideal: 640 },
            height: { ideal: 480 }
          }
        })
      } catch (firstErr) {
        console.warn('Exact deviceId failed for walk-in face camera, trying ideal fallback:', firstErr)
        try {
          stream = await navigator.mediaDevices.getUserMedia({
            audio: false,
            video: {
              deviceId: selectedFaceCameraId ? { ideal: selectedFaceCameraId } : undefined,
              width: { ideal: 640 },
              height: { ideal: 480 }
            }
          })
        } catch (secondErr) {
          console.warn('Ideal fallback failed, trying generic video fallback:', secondErr)
          stream = await navigator.mediaDevices.getUserMedia({
            audio: false,
            video: true
          })
        }
      }

      const video = faceVideoRef.current
      if (!video) throw new Error('Face camera element unavailable.')
      faceStreamRef.current = stream
      video.srcObject = stream
      video.muted = true
      video.playsInline = true
      await video.play()
      setFaceCameraRunning(true)
    } catch (err) {
      console.error('Failed to start face camera:', err)
      setError(err instanceof Error ? err.message : 'Unable to start face camera.')
      stopFaceCamera()
    }
  }

  async function captureFace() {
    setError('')
    setCapturingFace(true)
    try {
      // If the face camera is running, capture directly from its visible preview video element
      if (faceCameraRunning && faceVideoRef.current) {
        const photo = await drawVideoFrame(faceVideoRef.current)
        setFaceImage(photo)
        stopFaceCamera()
        return
      }

      // Otherwise, start the face camera, capture the frame, and stop the camera
      await startFaceCamera()
      const video = faceVideoRef.current
      if (!video) throw new Error('Face camera element unavailable.')
      const photo = await drawVideoFrame(video)
      setFaceImage(photo)
      stopFaceCamera()
    } catch (err) {
      console.error('Capture face failed:', err)
      setError(err instanceof Error ? err.message : 'Capture face failed.')
    } finally {
      setCapturingFace(false)
    }
  }

  useEffect(() => {
    if (result?.qrText && qrCanvasRef.current) {
      QRCode.toCanvas(qrCanvasRef.current, result.qrText, {
        width: 200,
        margin: 1,
        color: {
          dark: '#0f8b82',
          light: '#ffffff'
        }
      }).catch((err) => console.error('Failed to draw QR code:', err))
    }
  }, [result])

  useEffect(() => {
    void loadSlots(vehicleTypeId)
  }, [vehicleTypeId])

  const waitForVideoReady = async (video: HTMLVideoElement) => {
    if (video.readyState >= 2 && video.videoWidth > 0) return
    await new Promise<void>((resolve, reject) => {
      const timeout = window.setTimeout(() => reject(new Error('Camera frame was not ready in time.')), 4000)
      const done = () => {
        window.clearTimeout(timeout)
        resolve()
      }
      video.addEventListener('loadeddata', done, { once: true })
      video.addEventListener('canplay', done, { once: true })
    })
  }

  const drawVideoFrame = async (video: HTMLVideoElement) => {
    await waitForVideoReady(video)
    const canvas = document.createElement('canvas')
    canvas.width = video.videoWidth || 1280
    canvas.height = video.videoHeight || 720
    const context = canvas.getContext('2d')
    if (!context) throw new Error('Unable to prepare photo canvas.')
    context.drawImage(video, 0, 0, canvas.width, canvas.height)
    return canvas.toDataURL('image/jpeg', 0.9)
  }

  // Vehicle camera useEffect removed

  useEffect(() => {
    async function initCameras() {
      try {
        const initialStream = await navigator.mediaDevices.getUserMedia({ video: true })
        initialStream.getTracks().forEach((track) => track.stop())

        const devices = await navigator.mediaDevices.enumerateDevices()
        const videoDevices = devices
          .filter((d) => d.kind === 'videoinput')
          .map((d) => ({
            id: d.deviceId,
            label: d.label || `Camera ${d.deviceId.slice(0, 5)}`,
          }))
        setCameras(videoDevices)
        if (videoDevices.length > 0) {
          const savedFaceCameraId = localStorage.getItem('sp_walkin_face_camera_id')
          const selectedFace = videoDevices.some((c) => c.id === savedFaceCameraId)
            ? (savedFaceCameraId || '')
            : videoDevices.length > 1 ? videoDevices[1].id : videoDevices[0].id
          setSelectedFaceCameraId(selectedFace)
        }
      } catch (err) {
        console.error('Failed to initialize cameras:', err)
      }
    }
    void initCameras()
  }, [result])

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
      return false
    }
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    // Only the real submit button may trigger a walk-in; stray button clicks
    // (e.g. slot-map buttons) must never create a check-in.
    const submitter = (event.nativeEvent as SubmitEvent).submitter as HTMLButtonElement | null
    if (submitter && submitter.type !== 'submit') {
      return
    }
    const selectedSlot = slots.find((slot) => String(slot.slotId) === slotId)
    if (!selectedSlot || String(selectedSlot.status ?? '').trim().toLowerCase() !== 'empty') {
      setError('The selected slot is no longer available. Pick an available (green) slot.')
      void loadSlots(vehicleTypeId)
      return
    }
    if (!vehicleTypeId || !slotId || !licensePlate.trim() || !email.trim()) {
      setError('Enter the vehicle details, customer email, and select an available slot.')
      return
    }

    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) {
      setError('Enter a valid customer email address.')
      return
    }

    const plateRule = getPlateRule(vehicleTypeId)
    const nextLicensePlateError = plateRule.pattern.test(licensePlate.trim())
      ? ''
      : `Enter a plate matching the selected vehicle type, for example ${plateRule.example}.`
    setLicensePlateError(nextLicensePlateError)
    if (nextLicensePlateError) {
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
      email: email.trim().toLowerCase(),
      licensePlate: formatLicensePlateInput(licensePlate, vehicleTypeId),
      vehicleTypeId,
      slotId,
      qrCardText: '',
    })
    // Auto-capture the face photo on registration if it hasn't been captured manually
    let facePhoto = faceImage
    if (!facePhoto) {
      // 1. Try active face camera if running
      if (faceCameraRunning && faceVideoRef.current) {
        try {
          facePhoto = await drawVideoFrame(faceVideoRef.current)
        } catch (err) {
          console.warn('Auto-capture from running face camera failed:', err)
        }
      }

      // 2. Try to open the face camera dynamically in background
      if (!facePhoto) {
        try {
          const stream = await navigator.mediaDevices.getUserMedia({
            audio: false,
            video: {
              deviceId: selectedFaceCameraId ? { ideal: selectedFaceCameraId } : undefined,
              width: { ideal: 640 },
              height: { ideal: 480 }
            }
          })
          const tempVideo = document.createElement('video')
          tempVideo.srcObject = stream
          tempVideo.muted = true
          tempVideo.playsInline = true
          await tempVideo.play()
          facePhoto = await drawVideoFrame(tempVideo)
          stream.getTracks().forEach((track) => track.stop())
        } catch (err) {
          console.error('Auto-capture face camera failed:', err)
        }
      }
    }

    if (facePhoto) {
      setCapturedPhotoUrl(facePhoto)
    }

    try {
      const created = await requestJson<WalkInResult>(ENDPOINTS.walkIns.root, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8',
          'Idempotency-Key': requestKey,
        },
        body,
      })

      if (facePhoto && created.ticketId) {
        try {
          await requestJson(ENDPOINTS.gate.evidence, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
              ticketId: created.ticketId,
              action: 'CHECK_IN',
              cameraA: facePhoto,
              cameraB: facePhoto,
            }),
          })
        } catch (err) {
          console.error('Failed to save evidence:', err)
        }

        try {
          await requestJson(ENDPOINTS.gate.face, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
              ticketId: String(created.ticketId),
              action: 'CHECK_IN',
              image: facePhoto,
            }),
          })
        } catch {
          // Face photo is best-effort check-in evidence; never block the walk-in.
        }
      }

      setResult({
        ...created,
        licensePlate: formatLicensePlateInput(created.licensePlate, vehicleTypeId),
      })
    } catch (err) {
      const requestError = err instanceof Error
        ? err.message
        : 'Walk-in check-in failed. Retry the same request.'
      if (err instanceof ApiError) {
        const code = String(err.data?.error || err.data?.errorCode || '')
        if (code === 'INVALID_LICENSE_PLATE') setLicensePlateError(err.message)
      }
      await validateBlacklist()
      await loadSlots(vehicleTypeId)
      setError(requestError)
    } finally {
      setSubmitting(false)
    }
  }

  function startAnother() {
    setCustomerName('')
    setEmail('')
    setLicensePlate('')
    setSlotId('')
    setResult(null)
    setCapturedPhotoUrl('')
    setError('')
    setLicensePlateError('')
    setBlacklistErrors({})
    idempotencyKey.current = null
    void loadSlots(vehicleTypeId)
  }

  const zoneSlotType = zoneSlots[0]?.slotType || ''
  const isMotorbikeZone = /motor|bike/i.test(zoneSlotType)
  const isSuvTruckZone = /suv|truck|van/i.test(zoneSlotType)
  const isVipEvZone = /ev|vip/i.test(zoneSlotType)
  const baySize = isMotorbikeZone ? MOTORBIKE_BAY_SIZE : isSuvTruckZone ? 6 : CAR_BAY_SIZE

  return (
    <>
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
          <FormCard maxWidth="1280px">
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
                  <label className="form-label fw-semibold" htmlFor="walk-in-email">Email address <span className="text-danger fw-bold">*</span></label>
                  <input
                    id="walk-in-email"
                    className={`form-control ${blacklistErrors.email ? 'is-invalid' : ''}`}
                    type="email"
                    required
                    maxLength={255}
                    value={email}
                    onChange={(event) => {
                      markRequestChanged()
                      setEmail(event.target.value)
                      setBlacklistErrors((current) => ({ ...current, email: undefined }))
                    }}
                    onBlur={() => { void validateBlacklist(true, false) }}
                    placeholder="customer@domain.com"
                    aria-invalid={Boolean(blacklistErrors.email)}
                  />
                  {blacklistErrors.email
                    ? <div className="invalid-feedback d-block">{blacklistErrors.email}</div>
                    : <div className="form-text">Required to receive the ticket QR code via email.</div>}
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
                    placeholder={vehicleTypeId ? getPlateRule(vehicleTypeId).example : '51-AA 12345'}
                    aria-invalid={Boolean(blacklistErrors.licensePlate || licensePlateError)}
                  />
                  {(blacklistErrors.licensePlate || licensePlateError) && (
                    <div className="invalid-feedback d-block">{blacklistErrors.licensePlate || licensePlateError}</div>
                  )}
                </div>
                <div className="col-12">
                  <div className="d-flex align-items-center justify-content-between gap-3 mb-2">
                    <label className="form-label fw-semibold mb-0" htmlFor="walk-in-slot">Available slot</label>
                    <div className="d-flex gap-2">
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
                  </div>
                  {loadingSlots ? (
                    <div className="text-center py-3 text-muted border rounded-3 bg-light">
                      <span className="spinner-border spinner-border-sm me-2" role="status" />
                      Checking live availability…
                    </div>
                  ) : !vehicleTypeId ? (
                    <div className="text-center py-3 text-muted border rounded-3 bg-light">
                      Select a vehicle type first
                    </div>
                  ) : slots.length === 0 ? (
                    <div className="text-center py-3 text-muted border rounded-3 bg-light">
                      No compatible slots available
                    </div>
                  ) : (
                    <>
                      <div className="row g-2 mb-2">
                        <div className="col-md-6">
                          <label className="form-label fw-semibold" style={{ fontSize: "0.78rem" }} htmlFor="walk-in-building">
                            Building
                          </label>
                          <select
                            id="walk-in-building"
                            className="form-select"
                            value={selectedBuildingId ?? ""}
                            onChange={(event) => handleBuildingChange(event.target.value)}
                          >
                            <option value="">All buildings</option>
                            {hierarchy.buildings.map((building) => (
                              <option key={building.buildingId} value={building.buildingId}>
                                {building.buildingName || building.buildingCode || `Building ${building.buildingId}`}
                              </option>
                            ))}
                          </select>
                        </div>
                        <div className="col-md-6">
                          <label className="form-label fw-semibold" style={{ fontSize: "0.78rem" }} htmlFor="walk-in-floor">
                            Floor
                          </label>
                          <select
                            id="walk-in-floor"
                            className="form-select"
                            value={selectedFloorId ?? ""}
                            onChange={(event) => handleFloorChange(event.target.value)}
                          >
                            <option value="">All floors</option>
                            {filteredFloors.map((floor) => (
                              <option key={floor.floorId} value={floor.floorId}>
                                {floor.floorName || floor.floorCode || `Floor ${floor.floorId}`}
                              </option>
                            ))}
                          </select>
                        </div>
                      </div>

                      {filteredZones.length > 1 && (
                        <div className={bookingStyles.floorNav}>
                          {filteredZones.map((zone) => (
                            <button
                              key={zone.areaId}
                              type="button"
                              className={`${bookingStyles.floorPill} ${currentZone === zone.areaId ? bookingStyles.floorPillActive : ""}`}
                              onClick={() => setCurrentZone(zone.areaId)}
                            >
                              Zone {zone.areaCode}
                            </button>
                          ))}
                        </div>
                      )}

                      {emptySlots.length === 0 && (
                        <div className="alert alert-warning py-2 px-3 mb-2 rounded-3" role="alert">
                          <i className="bi bi-exclamation-triangle me-1" /> No slots are currently available — reserved and occupied slots are shown for reference.
                        </div>
                      )}

                      <div className={bookingStyles.mapOuter} ref={mapOuterRef}>
                        <div
                          className={bookingStyles.mapInner}
                          ref={mapInnerRef}
                          style={{ transform: `scale(${mapScale})` }}
                        >
                          <SlotMap
                            zoneSlots={zoneSlots}
                            baySize={baySize}
                            mapLayout={zoneSlots[0]?.mapLayout}
                            isMotorbike={isMotorbikeZone}
                            isSuvTruck={isSuvTruckZone}
                            isVipEv={isVipEvZone}
                            selectedSlotId={slotId ? Number(slotId) : null}
                            onSelectSlot={(selectedSlot) => {
                              markRequestChanged()
                              setSlotId(String(selectedSlot.slotId))
                            }}
                          />
                        </div>
                      </div>

                      <div className="d-flex flex-wrap gap-3 mt-2 small text-muted" style={{ fontSize: "0.72rem" }}>
                        <span><span className={bookingStyles.legendDot} style={{ background: "#dcfce7", border: "1px solid #86efac" }} /> Available</span>
                        <span><span className={bookingStyles.legendDot} style={{ background: "var(--sp-primary)" }} /> Selected</span>
                        <span><span className={bookingStyles.legendDot} style={{ background: "#fee2e2", border: "1px solid #fca5a5" }} /> Occupied</span>
                        <span><span className={bookingStyles.legendDot} style={{ background: "#fef3c7", border: "1px solid #fcd34d" }} /> Reserved</span>
                        <span><span className={bookingStyles.legendDot} style={{ background: "#f1f5f9", border: "1px solid #cbd5e1" }} /> Unavailable</span>
                      </div>

                      {slotId && (
                        (() => {
                          const selectedSlot = slots.find((s) => String(s.slotId) === slotId)
                          if (!selectedSlot) return null
                          return (
                            <div className={styles.selectedSlotSummary}>
                              <div className="text-muted small">Selected Parking Space</div>
                              <div className="fs-5 fw-bold text-success">
                                {selectedSlot.slotCode}
                                <span className="badge bg-light text-dark border ms-2" style={{ fontSize: "0.75rem" }}>
                                  {selectedSlot.slotType}
                                </span>
                              </div>
                              <div className="small text-muted">
                                <i className="bi bi-geo-alt me-1" />
                                Zone {selectedSlot.areaCode}
                                {selectedSlot.floorName ? ` · ${selectedSlot.floorName}` : ""}
                                {selectedSlot.buildingName ? ` · ${selectedSlot.buildingName}` : ""}
                              </div>
                            </div>
                          )
                        })()
                      )}
                    </>
                  )}
                  <div className="form-text">Availability is checked again inside the creation transaction.</div>
                </div>
                <div className="col-12">
                  <label className="form-label fw-semibold">Customer face <span className="text-muted fw-normal">(check-in evidence)</span></label>
                  {cameras.length > 0 && (
                    <select
                      className="form-select form-select-sm mb-2"
                      style={{ maxWidth: '320px' }}
                      value={selectedFaceCameraId}
                      onChange={(event) => {
                        setSelectedFaceCameraId(event.target.value)
                        localStorage.setItem('sp_walkin_face_camera_id', event.target.value)
                      }}
                      disabled={faceCameraRunning || capturingFace}
                    >
                      {cameras.map((camera) => (
                        <option key={camera.id} value={camera.id}>
                          {camera.label}
                        </option>
                      ))}
                    </select>
                  )}

                  <div className="bg-dark rounded overflow-hidden position-relative my-2" style={{ aspectRatio: '16 / 9', maxWidth: '320px', display: faceCameraRunning ? 'block' : 'none' }}>
                    <video ref={faceVideoRef} className="w-100 h-100 object-fit-cover" muted playsInline />
                  </div>

                  <div className="d-flex align-items-center gap-2 flex-wrap">
                    {!faceCameraRunning ? (
                      <button
                        type="button"
                        className="btn btn-outline-success btn-sm"
                        onClick={() => void startFaceCamera()}
                        disabled={submitting}
                      >
                        <i className="bi bi-camera-video me-1" /> Start face camera
                      </button>
                    ) : (
                      <>
                        <button
                          type="button"
                          className="btn btn-primary btn-sm"
                          onClick={() => void captureFace()}
                          disabled={capturingFace}
                        >
                          {capturingFace ? <span className="spinner-border spinner-border-sm me-1" /> : <i className="bi bi-person-bounding-box me-1" />}
                          Capture face
                        </button>
                        <button
                          type="button"
                          className="btn btn-outline-danger btn-sm"
                          onClick={stopFaceCamera}
                        >
                          <i className="bi bi-stop-circle me-1" /> Stop
                        </button>
                      </>
                    )}
                    {faceImage && (
                      <div className="d-flex align-items-center gap-2 ms-2">
                        <img src={faceImage} alt="Captured face" style={{ height: '60px', borderRadius: '8px' }} />
                        <button type="button" className="btn btn-sm btn-link text-danger" onClick={() => setFaceImage('')}>Clear</button>
                      </div>
                    )}
                  </div>
                  <div className="form-text mt-1">The face photo is saved as check-in evidence after the walk-in is created.</div>
                </div>
              </div>

              <div className={styles.transactionNote}>
                <i className="bi bi-shield-check" />
                One submission assigns the selected slot, generates the ticket, and checks the vehicle in.
              </div>

              <button
                type="submit"
                className="btn btn-primary w-100 fw-bold"
                disabled={submitting || !slotId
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
                  <div className="text-uppercase small fw-bold text-muted mb-2">QR Code Emailed to Customer</div>
                  <div className="d-flex justify-content-center bg-white p-3 rounded shadow-sm border mb-2" style={{ maxWidth: '240px', margin: '0 auto' }}>
                    <canvas ref={qrCanvasRef} style={{ width: '100%', height: 'auto' }} />
                  </div>
                  <code className={styles.qrText} style={{ fontSize: '11px', display: 'block', wordBreak: 'break-all' }}>{result.qrText}</code>
                </div>
                {capturedPhotoUrl && (
                  <div className="mt-3 border rounded overflow-hidden bg-light" style={{ maxWidth: '320px', margin: '0 auto' }}>
                    <div className="fw-bold small text-muted py-1 border-bottom bg-white">Captured Snapshot</div>
                    <img src={capturedPhotoUrl} alt="Captured Entry Snapshot" className="w-100 object-fit-cover" style={{ aspectRatio: '16 / 9' }} />
                  </div>
                )}
              </div>
              <div className="col-md-7">
                <dl className={styles.details}>
                  <div><dt>Booking</dt><dd>#{result.bookingId}</dd></div>
                  <div><dt>Ticket</dt><dd>#{result.ticketId}</dd></div>
                  <div><dt>License plate</dt><dd>{result.licensePlate}</dd></div>
                  <div><dt>Vehicle type</dt><dd>{result.vehicleType}</dd></div>
                  <div><dt>Email</dt><dd>{result.customerEmail || '-'}</dd></div>
                  <div><dt>Email Status</dt><dd><span className="text-success fw-semibold"><i className="bi bi-envelope-fill me-1" /> Sent successfully</span></dd></div>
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
    </>
  )
}
