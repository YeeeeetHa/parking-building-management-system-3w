import { useEffect, useRef, useState } from 'react'
import { requestJson, formatDate, ApiError } from '../pages/admin/adminApi'
import { useVehicleTypes } from '../hooks/useVehicleTypes'

type ScanResult = {
  success?: boolean
  error?: string
  errorCode?: string
  message?: string
  action?: string
  ticketId?: string
  qrCardCode?: string
  slot?: string
  slotStatus?: string
  relocationRequired?: boolean
  bookingId?: string
  customerName?: string
  licensePlate?: string
  vehicleType?: string
  targetTime?: string
  status?: string
  entryTime?: string
  exitTime?: string
  parkingFee?: number
  overdueFee?: number
  overstayMinutes?: number
  accountCustomer?: boolean
  debtCreated?: boolean
  debtId?: number | null
  dueAt?: string
  debtAmount?: number | null
  refundAmount?: number
  creditAmount?: number
  refundPercent?: number
  paymentMethod?: string
  monthlyPass?: boolean
  slotMismatch?: boolean
  actualSlot?: string
}

type CameraDevice = {
  id: string
  label: string
}

type FaceApiResponse = {
  success?: boolean
  ticketId?: number
  checkInFace?: string | null
  checkOutFace?: string | null
  checkOutExit?: string | null
}

type RelocateSuggestion = {
  slotId: number
  slotCode: string
  areaCode: string
  floorId: number | null
  sameFloor: boolean
}

type FaceOverride = {
  qrText: string
  reason: string
}

declare global {
  interface Window {
    Html5Qrcode: any
  }
}

const CAMERA_STORAGE_KEY = 'sp_selected_camera_id'
const FACE_CAMERA_STORAGE_KEY = 'sp_face_camera_id'
const PREFERRED_CAMERA_LABELS = ['iriun webcam', 'iriun', 'droidcam', 'droid cam']
const POST_SCAN_COOLDOWN_MS = 3000
// Relocate is only allowed within this many minutes after the customer checks in.
const RELOCATE_WINDOW_MINUTES = 15

const RELOCATE_REASONS = [
  'Incorrect Vehicle Type',
  'Previous vehicle has not left',
  'Vehicle does not fit the slot',
  'Customer request',
]

const VEHICLE_TYPE_RELOCATE_REASONS = [
  'Incorrect Vehicle Type',
  'Vehicle does not fit the slot',
]

const SCAN_ERROR_MESSAGES: Record<string, string> = {
  INVALID_QR: 'Invalid QR code — could not be read.',
  TOKEN_MISMATCH: 'Invalid QR code — security token does not match.',
  TICKET_NOT_FOUND: 'Ticket not found in the system.',
  BOOKING_EXPIRED: 'Booking has expired — create a walk-in ticket and assign another slot.',
  BOOKING_CANCELLED: 'Booking / ticket has been cancelled.',
  TICKET_CANCELLED: 'Booking / ticket has been cancelled.',
  ALREADY_CHECKED_OUT: 'This ticket has already been checked out.',
  EARLY_ARRIVAL: 'Arrived too early — check-in is not open yet.',
  LATE_NO_SHOW: 'Customer arrived after the holding period — the booking/ticket was cancelled.',
  BOOKING_WINDOW_ENDED: 'The booking window has ended.',
  BOOKING_NOT_ACTIVE: 'Booking is not in an active state.',
  INVALID_TICKET_STATE: 'Ticket has not been checked in yet.',
  BOOKING_NOT_OCCUPIED: 'Booking has no vehicle checked in.',
  PAYMENT_REQUIRED: 'Customer has an outstanding balance — choose Paid / Unpaid.',
  SYSTEM_UNAVAILABLE: 'System is temporarily offline — do not open the barrier; use the manual outage procedure.',
  CHECKOUT_REFUSED: 'ATTENTION: Checkout refused due to face mismatch.',
}

export default function QrScanner() {
  const [scriptLoaded, setScriptLoaded] = useState(false)
  const [scriptError, setScriptError] = useState(false)
  const [cameras, setCameras] = useState<CameraDevice[]>([])
  const [selectedCameraId, setSelectedCameraId] = useState('')
  const [faceCameraId, setFaceCameraId] = useState('')
  const [cameraStatus, setCameraStatus] = useState('Idle')
  const [scanning, setScanning] = useState(false)
  const [starting, setStarting] = useState(false)
  const [processingScan, setProcessingScan] = useState(false)
  const [awaitingDecision, setAwaitingDecision] = useState(false)
  const [awaitingRelocation, setAwaitingRelocation] = useState(false)
  const [pendingDecisionQr, setPendingDecisionQr] = useState<string | null>(null)
  const [manualQrText, setManualQrText] = useState('')
  const [observedVehicleType, setObservedVehicleType] = useState('')
  const [observedSlot, setObservedSlot] = useState('')
  const [resultTitle, setResultTitle] = useState('Ready')
  const [resultMessage, setResultMessage] = useState('Camera is not running.')
  const [resultType, setResultType] = useState<'' | 'success' | 'error'>('')
  const [scanData, setScanData] = useState<ScanResult | null>(null)
  const [decodedText, setDecodedText] = useState('-')
  const [faceStatus, setFaceStatus] = useState('Face camera idle')
  const [faceRunning, setFaceRunning] = useState(false)
  const [checkInFace, setCheckInFace] = useState<string | null>(null)
  const [checkOutFace, setCheckOutFace] = useState<string | null>(null)
  const [faceOverride, setFaceOverride] = useState<FaceOverride | null>(null)
  const [relocateReason, setRelocateReason] = useState('')
  const [relocateVehicleTypeId, setRelocateVehicleTypeId] = useState('')
  const [relocateSuggestions, setRelocateSuggestions] = useState<RelocateSuggestion[]>([])
  const [relocateIndex, setRelocateIndex] = useState(0)
  const [relocating, setRelocating] = useState(false)
  const [relocateMessage, setRelocateMessage] = useState('')
  const { data: vehicleTypes } = useVehicleTypes()

  const html5QrCodeRef = useRef<any>(null)
  const lastProcessedQrRef = useRef('')
  const lastProcessedAtRef = useRef(0)
  const resumeScanTimeoutIdRef = useRef<any>(null)
  const faceVideoRef = useRef<HTMLVideoElement | null>(null)
  const faceStreamRef = useRef<MediaStream | null>(null)
  const processingRef = useRef(false)
  const awaitingDecisionRef = useRef(false)
  const awaitingRelocationRef = useRef(false)
  const faceOverrideRef = useRef(false)
  const scanningRef = useRef(false)
  const startingRef = useRef(false)
  const selectedCameraIdRef = useRef('')
  const faceCameraIdRef = useRef('')

  useEffect(() => {
    processingRef.current = processingScan
    awaitingDecisionRef.current = awaitingDecision
    awaitingRelocationRef.current = awaitingRelocation
    faceOverrideRef.current = Boolean(faceOverride)
    scanningRef.current = scanning
  }, [processingScan, awaitingDecision, awaitingRelocation, faceOverride, scanning])

  useEffect(() => {
    selectedCameraIdRef.current = selectedCameraId
  }, [selectedCameraId])

  useEffect(() => {
    faceCameraIdRef.current = faceCameraId
  }, [faceCameraId])

  useEffect(() => {
    if (window.Html5Qrcode) {
      setScriptLoaded(true)
      return
    }

    const script = document.createElement('script')
    script.src = 'https://unpkg.com/html5-qrcode'
    script.async = true
    script.onload = () => setScriptLoaded(true)
    script.onerror = () => setScriptError(true)
    document.body.appendChild(script)
  }, [])

  useEffect(() => {
    if (!scriptLoaded) return

    async function fetchCameras() {
      try {
        setCameraStatus('Loading cameras')
        const devs = await window.Html5Qrcode.getCameras()
        setCameras(devs)

        if (devs.length === 0) {
          setCameraStatus('No camera')
          return
        }

        const savedQrId = localStorage.getItem(CAMERA_STORAGE_KEY)
        const preferredCamera = findPreferredCamera(devs)
        let qrCameraId = devs[0].id
        if (savedQrId && devs.some((c: CameraDevice) => c.id === savedQrId)) qrCameraId = savedQrId
        else if (preferredCamera) qrCameraId = preferredCamera.id

        const savedFaceId = localStorage.getItem(FACE_CAMERA_STORAGE_KEY)
        const faceCamera = validCameraId(devs, savedFaceId)
          || devs.find((c: CameraDevice) => c.id !== qrCameraId)?.id
          || qrCameraId

        setSelectedCameraId(qrCameraId)
        setFaceCameraId(faceCamera)
        setCameraStatus('Camera ready')
      } catch (err) {
        setCameraStatus('Camera error')
        showError('Camera List Error', err instanceof Error ? err.message : 'Unable to read camera list.')
      }
    }

    fetchCameras()

    return () => {
      stopCamera()
      stopFaceCamera()
    }
  // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [scriptLoaded])

  const validCameraId = (devs: CameraDevice[], id: string | null) => {
    if (!id) return ''
    return devs.some((camera) => camera.id === id) ? id : ''
  }

  const findPreferredCamera = (devs: CameraDevice[]) => {
    return devs.find((camera) => {
      const label = String(camera.label || '').toLowerCase()
      return PREFERRED_CAMERA_LABELS.some((preferredLabel) => label.includes(preferredLabel))
    })
  }

  const friendlyError = (code?: string, fallback?: string) => {
    const key = String(code || '').toUpperCase()
    // EARLY_ARRIVAL includes the live admin-configured window in the API message.
    if (key === 'EARLY_ARRIVAL' && fallback) return fallback
    if (key && SCAN_ERROR_MESSAGES[key]) return SCAN_ERROR_MESSAGES[key]
    if (fallback && !fallback.includes('Mã QR')) return fallback
    return fallback || 'Scan rejected.'
  }

  const isVnpayMethod = (method?: string) => {
    const normalized = String(method || '').trim().toLowerCase()
    return normalized === 'vnpay' || normalized === 'vnpay_sandbox'
  }

  const showError = (title: string, message: string, data?: ScanResult) => {
    setResultType('error')
    setResultTitle(title)
    setResultMessage(message)
    if (data) setScanData(data)
  }

  const showSuccess = (title: string, message: string, data?: ScanResult) => {
    setResultType('success')
    setResultTitle(title)
    setResultMessage(message)
    if (data) setScanData(data)
  }

  const showNeutral = (title: string, message: string) => {
    setResultType('')
    setResultTitle(title)
    setResultMessage(message)
    setScanData(null)
  }

  const startCamera = async () => {
    if (startingRef.current || scanningRef.current || !window.Html5Qrcode) return
    if (!selectedCameraId) {
      showError('Camera Error', 'Please select a QR scanner camera.')
      return
    }

    startingRef.current = true
    setStarting(true)
    setCameraStatus('Starting')
    localStorage.setItem(CAMERA_STORAGE_KEY, selectedCameraId)

    try {
      // Tear down any previous scanner instance so the container never
      // accumulates duplicate camera <video> elements.
      const previous = html5QrCodeRef.current
      html5QrCodeRef.current = null
      if (previous) {
        try { await previous.stop() } catch {}
        try { await previous.clear() } catch {}
      }

      const scanner = new window.Html5Qrcode('qr-reader-container')
      html5QrCodeRef.current = scanner

      await scanner.start(
        selectedCameraId,
        { fps: 15, qrbox: { width: 240, height: 240 } },
        onScanSuccess,
        onScanFailure
      )

      scanningRef.current = true
      setScanning(true)
      setCameraStatus('Scanning')
      showNeutral('Ready', 'Camera is scanning.')
    } catch (e) {
      showError('Camera Error', e instanceof Error ? e.message : 'Unable to open camera.')
      await stopCamera()
    } finally {
      startingRef.current = false
      setStarting(false)
    }
  }

  const stopCamera = async () => {
    if (resumeScanTimeoutIdRef.current) {
      clearTimeout(resumeScanTimeoutIdRef.current)
      resumeScanTimeoutIdRef.current = null
    }

    const scanner = html5QrCodeRef.current
    html5QrCodeRef.current = null
    if (scanner) {
      try { await scanner.stop() } catch {}
      try { await scanner.clear() } catch {}
    }

    scanningRef.current = false
    setScanning(false)
    setProcessingScan(false)
    setAwaitingDecision(false)
    setPendingDecisionQr(null)
    setCameraStatus('Idle')
  }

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
    setFaceRunning(false)
  }

  const startFaceCamera = async () => {
    const selectedId = faceCameraIdRef.current
    const video = faceVideoRef.current
    if (!selectedId || !video) {
      setFaceStatus('Face camera not selected')
      return
    }

    const activeStream = faceStreamRef.current
    const activeTrack = activeStream?.getVideoTracks()[0]
    if (activeStream && activeTrack && activeTrack.readyState === 'live') {
      return
    }

    try {
      setFaceStatus('Starting face camera...')

      // Release the QR scanner camera first if it is active on the same device
      if (html5QrCodeRef.current && (selectedCameraIdRef.current === selectedId || !selectedId)) {
        try {
          await html5QrCodeRef.current.stop()
        } catch {}
        html5QrCodeRef.current = null
        scanningRef.current = false
        setScanning(false)
        setCameraStatus('Paused for face capture')
      }

      stopFaceCamera()
      localStorage.setItem(FACE_CAMERA_STORAGE_KEY, selectedId)

      let stream
      try {
        stream = await navigator.mediaDevices.getUserMedia({
          audio: false,
          video: {
            deviceId: { exact: selectedId },
            width: { ideal: 1280 },
            height: { ideal: 720 },
          },
        })
      } catch (firstErr) {
        console.warn('Exact deviceId face camera access failed, trying ideal fallback:', firstErr)
        try {
          stream = await navigator.mediaDevices.getUserMedia({
            audio: false,
            video: {
              deviceId: { ideal: selectedId },
              width: { ideal: 1280 },
              height: { ideal: 720 },
            },
          })
        } catch (secondErr) {
          console.warn('Ideal deviceId face camera access failed, trying generic video fallback:', secondErr)
          stream = await navigator.mediaDevices.getUserMedia({
            audio: false,
            video: true,
          })
        }
      }

      faceStreamRef.current = stream
      video.srcObject = stream
      video.muted = true
      video.playsInline = true
      await video.play()
      setFaceRunning(true)
      setFaceStatus('Face camera live')
    } catch (err) {
      console.error('Failed to start face camera:', err)
      setFaceStatus(err instanceof Error ? err.message : 'Unable to start face camera')
      stopFaceCamera()
    }
  }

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

  const captureFromQrCamera = async () => {
    const qrVideo = document.querySelector<HTMLVideoElement>('#qr-reader-container video')
    if (!qrVideo) return ''
    return drawVideoFrame(qrVideo)
  }

  const captureFacePhoto = async () => {
    if (faceCameraIdRef.current && faceCameraIdRef.current === selectedCameraIdRef.current) {
      const qrPhoto = await captureFromQrCamera()
      if (qrPhoto) return qrPhoto
    }
    await startFaceCamera()
    const video = faceVideoRef.current
    if (!video) throw new Error('Face camera preview is not available.')
    return drawVideoFrame(video)
  }

  const previewQrScan = async (qrText: string) => {
    return requestJson<ScanResult>('/api/v1/scan/qr/preview', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ qrText }),
    })
  }

  const saveFacePhoto = async (ticketId: string, action: string, image: string) => {
    return requestJson<FaceApiResponse>('/api/v1/scan/face', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ ticketId, action, image }),
    })
  }

  const loadStoredFace = async (ticketId?: string) => {
    if (!ticketId) return
    try {
      const data = await requestJson<FaceApiResponse>(`/api/v1/scan/face?ticketId=${encodeURIComponent(ticketId)}`)
      if (data?.checkInFace) setCheckInFace(data.checkInFace)
      const checkoutFace = data?.checkOutFace || data?.checkOutExit
      if (checkoutFace) setCheckOutFace(checkoutFace)
    } catch {
      setFaceStatus('Unable to load saved face photo')
    }
  }

  const onScanSuccess = async (decodedString: string) => {
    if (processingRef.current || awaitingDecisionRef.current || awaitingRelocationRef.current || faceOverrideRef.current) return
    const normalizedText = (decodedString || '').trim()
    const now = Date.now()

    if (normalizedText && normalizedText === lastProcessedQrRef.current && (now - lastProcessedAtRef.current) < POST_SCAN_COOLDOWN_MS) {
      return
    }

    setProcessingScan(true)
    setDecodedText(normalizedText || '-')

    if (html5QrCodeRef.current && scanningRef.current) {
      try { html5QrCodeRef.current.pause(true) } catch {}
    }

    await submitScan(normalizedText)
  }

  const onScanFailure = (_errorMessage: string) => {}

  const submitScan = async (qrText: string, scanDecision?: string, bypassFace = false) => {
    showNeutral('Processing', 'Checking ticket...')
    if (!scanDecision) {
      setAwaitingDecision(false)
      setFaceOverride(null)
      setCheckInFace(null)
      setCheckOutFace(null)
      setFaceStatus('Face camera idle')
    }

    try {
      if (!scanDecision && !bypassFace) {
        const preview = await previewQrScan(qrText)
        setScanData(preview)

        if (preview.action === 'CHECK_IN' && preview.relocationRequired) {
          awaitingRelocationRef.current = true
          setAwaitingRelocation(true)
          setRelocateSuggestions([])
          setRelocateReason('')
          setRelocateMessage('')
          const reason = String(preview.slotStatus || '').toLowerCase() === 'maintenance'
            ? 'The assigned slot is under maintenance.'
            : 'The assigned slot is occupied by another vehicle.'
          showError('Slot relocation required', `${reason} Relocate the booking before check-in.`, preview)
          return
        }

        if (preview.action === 'CHECK_IN' && preview.ticketId) {
          setResultTitle('Capturing face')
          setResultMessage('Capturing the customer face before check-in.')
          try {
            const face = await captureFacePhoto()
            if (face) {
              await saveFacePhoto(String(preview.ticketId), 'CHECK_IN', face)
              setCheckInFace(face)
              setFaceStatus('Saved check-in face photo')
            } else {
              throw new Error('No face photo captured.')
            }
          } catch (err: any) {
            faceOverrideRef.current = true
            lastProcessedQrRef.current = (qrText || '').trim()
            lastProcessedAtRef.current = Date.now()
            setFaceOverride({ qrText, reason: err?.message || 'Face camera unavailable.' })
            showError('Face capture required', 'Face photo could not be captured. Use staff visual confirmation to continue check-in.', preview)
            return
          }
        }
      }

      const payload: any = { qrText }
      if (observedVehicleType) payload.observedVehicleType = observedVehicleType
      if (observedSlot.trim()) payload.observedSlot = observedSlot.trim()
      if (scanDecision) payload.scanDecision = scanDecision

      const data = await requestJson<ScanResult>('/api/v1/scan/qr', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload),
      })

      setAwaitingDecision(false)
      setPendingDecisionQr(null)
      faceOverrideRef.current = false
      setFaceOverride(null)
      lastProcessedQrRef.current = (qrText || '').trim()
      lastProcessedAtRef.current = Date.now()
      setScanData(data)

      if (data.action === 'CHECK_OUT') {
        await loadStoredFace(String(data.ticketId || ''))
        if (!checkOutFace) {
          try {
            const checkoutFace = await captureFacePhoto()
            if (checkoutFace && data.ticketId) {
              await saveFacePhoto(String(data.ticketId), 'CHECK_OUT', checkoutFace)
              setCheckOutFace(checkoutFace)
              setFaceStatus('Saved check-out face photo')
            }
          } catch {
            setFaceStatus('Check-out face photo not saved')
          }
        }
      }

      const title = data.action === 'CHECK_OUT' ? 'Check-out successful' : 'Check-in successful'
      showSuccess(title, data.message || title, data)
    } catch (err: any) {
      const apiMessage = err.message || 'API error'
      const errorData = err instanceof ApiError ? err.data : undefined
      const isPaymentRequired = apiMessage.includes('PAYMENT_REQUIRED') || (errorData && errorData.action === 'PAYMENT_REQUIRED')
      const isFaceVerifyRequired = apiMessage.includes('FACE_VERIFY_REQUIRED') || (errorData && errorData.action === 'FACE_VERIFY_REQUIRED')

      if (isPaymentRequired || isFaceVerifyRequired) {
        setAwaitingDecision(true)
        setPendingDecisionQr(qrText)
        const options = errorData?.monthlyPass
          ? 'Monthly pass booking. Verify the customer face, then Continue the checkout — or press Refuse Mismatch if the face does not match.'
          : isVnpayMethod(errorData?.paymentMethod)
            ? 'VNPay booking. Verify the customer face, then Continue the checkout — or press Refuse Mismatch if the face does not match.'
            : 'Choose Cash Paid or Unpaid. Unpaid checkout creates a debt and financial blacklist immediately.'
        showError(
          isFaceVerifyRequired ? 'Face verification required' : 'Payment required',
          options,
          errorData || { action: isFaceVerifyRequired ? 'FACE_VERIFY_REQUIRED' : 'PAYMENT_REQUIRED' }
        )
        if (errorData?.ticketId) {
          await loadStoredFace(String(errorData.ticketId))
          // Automatically capture and save the check-out face immediately on scan!
          try {
            const checkoutFace = await captureFacePhoto()
            if (checkoutFace) {
              await saveFacePhoto(String(errorData.ticketId), 'CHECK_OUT', checkoutFace)
              setCheckOutFace(checkoutFace)
              setFaceStatus('Saved check-out face photo')
            }
          } catch {
            setFaceStatus('Check-out face photo not saved')
          }
        }
      } else {
        setAwaitingDecision(false)
        setPendingDecisionQr(null)
        faceOverrideRef.current = false
        setFaceOverride(null)
        const errorCode = String(errorData?.error || errorData?.errorCode || '').toUpperCase()
        showError('Scan rejected', friendlyError(errorCode, errorData?.message || apiMessage), errorData || { action: 'REJECTED' })
      }
    } finally {
      setProcessingScan(false)
      if (!awaitingDecisionRef.current && !awaitingRelocationRef.current && !faceOverrideRef.current && html5QrCodeRef.current && scanningRef.current) {
        if (resumeScanTimeoutIdRef.current) {
          clearTimeout(resumeScanTimeoutIdRef.current)
        }
        resumeScanTimeoutIdRef.current = setTimeout(() => {
          resumeScanTimeoutIdRef.current = null
          if (!awaitingDecisionRef.current && !awaitingRelocationRef.current && !faceOverrideRef.current && html5QrCodeRef.current && scanningRef.current) {
            try { html5QrCodeRef.current.resume() } catch {}
          }
        }, POST_SCAN_COOLDOWN_MS)
      }
    }
  }

  const submitManualQr = async () => {
    const value = manualQrText.trim()
    if (!value) {
      showError('Missing QR text', 'Paste the QR text printed below the ticket QR.')
      return
    }
    setDecodedText(value)
    setProcessingScan(true)
    await submitScan(value)
  }

  const handleDecision = async (decision: string) => {
    if (!pendingDecisionQr || processingScan) return
    setProcessingScan(true)
    await submitScan(pendingDecisionQr, decision)
  }

  const handleFaceOverride = async () => {
    if (!faceOverride || processingScan) return
    setProcessingScan(true)
    await submitScan(faceOverride.qrText, undefined, true)
  }

  const handleUnpaid = async () => handleDecision('unpaid')

  const handleRelocateReasonChange = (value: string) => {
    setRelocateReason(value)
    setRelocateSuggestions([])
    setRelocateIndex(0)
    setRelocateMessage('')
    if (!VEHICLE_TYPE_RELOCATE_REASONS.includes(value)) {
      setRelocateVehicleTypeId('')
    }
  }

  const suggestRelocate = async () => {
    const bookingId = scanData?.bookingId
    if (!bookingId || !relocateReason) {
      setRelocateMessage('Select a relocate reason first.')
      return
    }
    if (!relocateAvailable) {
      setRelocateMessage(relocateHint || 'Relocation is not available right now.')
      return
    }
    if (VEHICLE_TYPE_RELOCATE_REASONS.includes(relocateReason) && !relocateVehicleTypeId) {
      setRelocateMessage('Select the actual vehicle type first.')
      return
    }
    setRelocating(true)
    setRelocateMessage('')
    try {
      let url = `/api/v1/bookings/relocate/suggest?bookingId=${encodeURIComponent(bookingId)}`
      if (relocateVehicleTypeId) url += `&vehicleTypeId=${encodeURIComponent(relocateVehicleTypeId)}`
      const data = await requestJson<{ success?: boolean; suggestions?: RelocateSuggestion[]; message?: string }>(url)
      setRelocateSuggestions(data?.suggestions || [])
      setRelocateIndex(0)
      setRelocateMessage(data?.message || (data?.suggestions?.length ? '' : 'No compatible slot found.'))
    } catch (err: any) {
      setRelocateSuggestions([])
      setRelocateIndex(0)
      setRelocateMessage(err?.message || 'Unable to suggest a slot.')
    } finally {
      setRelocating(false)
    }
  }

  const executeRelocate = async (newSlotId: number) => {
    const bookingId = scanData?.bookingId
    if (!bookingId || !relocateReason) return
    setRelocating(true)
    setRelocateMessage('')
    try {
      let query = `bookingId=${encodeURIComponent(bookingId)}&newSlotId=${encodeURIComponent(String(newSlotId))}&reason=${encodeURIComponent(relocateReason)}`
      if (relocateVehicleTypeId) query += `&vehicleTypeId=${encodeURIComponent(relocateVehicleTypeId)}`
      const result = await requestJson<{ success?: boolean; message?: string }>(
        `/api/v1/bookings/relocate?${query}`,
        { method: 'POST' }
      )
      setRelocateSuggestions([])
      setRelocateIndex(0)
      setRelocateMessage(result?.message || 'Vehicle relocated successfully.')
      setRelocateReason('')
      setRelocateVehicleTypeId('')
    } catch (err: any) {
      setRelocateMessage(err?.message || 'Unable to relocate the vehicle.')
    } finally {
      setRelocating(false)
    }
  }

  const formatMoney = (val?: number) => {
    if (val == null) return '-'
    return `${Number(val).toLocaleString('vi-VN')} VND`
  }

  const formatRefund = (amount?: number, percent?: number) => {
    if (amount == null || amount <= 0 || percent == null || percent <= 0) return '-'
    return `${Number(amount).toLocaleString('vi-VN')} VND (${percent}%)`
  }

  const cameraOptions = cameras.map((camera) => (
    <option key={camera.id} value={camera.id}>{camera.label || camera.id}</option>
  ))

  const needsRelocateVehicleType = VEHICLE_TYPE_RELOCATE_REASONS.includes(relocateReason)
  const currentRelocateSuggestion = relocateSuggestions[relocateIndex] || null

  const entryTimeMs = scanData?.entryTime
    ? new Date(String(scanData.entryTime).replace(' ', 'T')).getTime()
    : NaN
  const isCheckedIn = (scanData?.status || '').toUpperCase() === 'CHECKED_IN'
    || (!Number.isNaN(entryTimeMs) && scanData?.action === 'CHECK_OUT')
  const minutesSinceCheckIn = !Number.isNaN(entryTimeMs)
    ? Math.floor((Date.now() - entryTimeMs) / 60000)
    : null
  const relocateWindowExpired = minutesSinceCheckIn !== null
    && minutesSinceCheckIn >= RELOCATE_WINDOW_MINUTES
  const relocateAvailable = Boolean(scanData?.bookingId) && isCheckedIn
    && minutesSinceCheckIn !== null && !relocateWindowExpired
  const relocateHint = !scanData?.bookingId
    ? 'Scan a ticket to enable relocation.'
    : !isCheckedIn
      ? 'Relocation is available only after the customer has checked in.'
      : minutesSinceCheckIn === null
        ? 'Waiting for check-in time…'
        : relocateWindowExpired
          ? `Relocation window (${RELOCATE_WINDOW_MINUTES} min after check-in) has passed.`
          : ''

  // VNPay online / monthly-pass bookings get their own decision buttons at
  // checkout: Continue (staff verified the face) and Refuse Mismatch (face mismatch).
  const faceVerifyBooking = awaitingDecision
    && (isVnpayMethod(scanData?.paymentMethod) || scanData?.monthlyPass === true)

  return (
    <>
      {scriptError && (
        <div className="alert alert-danger rounded-4 p-3" role="alert">
          Failed to load scanner library. Please check your internet connection and refresh.
        </div>
      )}

      <div className="row g-3 align-items-start">
        <div className="col-12 col-xl-7">
          <div className="card shadow-sm border-0 overflow-hidden">
            <div className="card-body border-bottom">
              <div className="d-flex flex-wrap gap-2 align-items-center">
                <div className="d-flex align-items-center gap-2 flex-grow-1">
                  <label htmlFor="cameraSelect" className="fw-bold mb-0">QR camera</label>
                  <select
                    id="cameraSelect"
                    className="form-select flex-grow-1"
                    style={{ maxWidth: '290px' }}
                    value={selectedCameraId}
                    onChange={(event) => setSelectedCameraId(event.target.value)}
                    disabled={scanning || starting || cameras.length === 0}
                  >
                    {cameras.length === 0 && <option value="">No camera found</option>}
                    {cameraOptions}
                  </select>
                </div>

                <button
                  className="btn btn-primary fw-bold"
                  onClick={startCamera}
                  disabled={scanning || starting || cameras.length === 0}
                >
                  <i className="bi bi-camera-video me-1" />
                  Open
                </button>
                <button
                  className="btn btn-outline-danger fw-bold"
                  onClick={stopCamera}
                  disabled={!scanning}
                >
                  <i className="bi bi-stop-circle me-1" />
                  Stop
                </button>
                <span className="badge bg-light text-dark border p-2">{cameraStatus}</span>
              </div>
            </div>

            <div className="bg-dark d-flex align-items-center justify-content-center position-relative" style={{ minHeight: '260px' }}>
              <div id="qr-reader-container" style={{ width: '100%', minHeight: '260px', color: '#fff' }}></div>
            </div>

            <div className="card-body">
              <div className={`border rounded p-3 mb-3 ${resultType === 'success' ? 'bg-success bg-opacity-10 border-success' : resultType === 'error' ? 'bg-danger bg-opacity-10 border-danger' : 'bg-light'}`}>
                <div className="d-flex flex-wrap align-items-start gap-3">
                  <div className="me-auto">
                    <h2 className="h5 mb-1">{resultTitle}</h2>
                    <p className="text-muted small mb-0">{resultMessage}</p>
                  </div>
                  <div className="text-end small">
                    <div>Ticket: <strong>{scanData?.ticketId || '-'}</strong></div>
                    <div>QR card: <strong>{scanData?.qrCardCode || '-'}</strong></div>
                    <div>Slot: <strong>{scanData?.slot || '-'}</strong></div>
                    <div>Action: <strong>{scanData?.action || '-'}</strong></div>
                  </div>
                </div>

                {scanData?.slotMismatch && (
                  <div className="alert alert-warning d-flex align-items-center gap-2 mt-3 mb-0 p-2 rounded small fw-bold">
                    <i className="bi bi-exclamation-triangle-fill text-warning fs-6" />
                    <span>⚠️ Slot Mismatch: Customer directed to {scanData.actualSlot || observedSlot} (Booked: {scanData.slot}). Logged in vehicle tracking.</span>
                  </div>
                )}

                {scanData?.creditAmount != null && Number(scanData.creditAmount) > 0 && (
                  <div className="alert alert-info d-flex align-items-center gap-2 mt-3 mb-0 p-2 rounded small">
                    <i className="bi bi-info-circle-fill text-primary fs-6" />
                    <span>ℹ️ Pre-payment Surplus: {formatMoney(Number(scanData.creditAmount))} prepaid credit (settled online). Actual parking fee: {formatMoney(scanData?.parkingFee)}.</span>
                  </div>
                )}

                {awaitingDecision && (
                  <div className="d-flex gap-2 mt-3 flex-wrap">
                    {faceVerifyBooking ? (
                      <>
                        <button className="btn btn-success fw-bold flex-grow-1" onClick={() => handleDecision('paid')}>
                          Continue
                        </button>
                        <button className="btn btn-danger fw-bold flex-grow-1" onClick={() => handleDecision('refuse')}>
                          Refuse Mismatch
                        </button>
                      </>
                    ) : (
                      <>
                        <button className="btn btn-success fw-bold flex-grow-1" onClick={() => handleDecision('paid')}>
                          Cash Paid
                        </button>
                        <button className="btn btn-outline-warning fw-bold flex-grow-1" onClick={() => void handleUnpaid()}>
                          Unpaid
                        </button>
                        <button className="btn btn-danger fw-bold flex-grow-1" onClick={() => handleDecision('refuse')}>
                          Refuse Exit (Mismatch)
                        </button>
                      </>
                    )}
                  </div>
                )}

                {faceOverride && (
                  <div className="border rounded bg-white p-3 mt-3">
                    <div className="fw-bold mb-1">Staff visual confirmation</div>
                    <div className="small text-muted mb-2">
                      Face camera unavailable or face capture failed. If staff can visually verify the customer, continue check-in manually.
                    </div>
                    <button
                      className="btn btn-warning fw-bold"
                      onClick={handleFaceOverride}
                      disabled={processingScan}
                    >
                      {processingScan ? <span className="spinner-border spinner-border-sm me-1" /> : <i className="bi bi-check2-circle me-1" />}
                      Confirm check-in
                    </button>
                  </div>
                )}
              </div>

              <div className="row g-2 mb-3">
                {[
                  ['Customer', scanData?.customerName],
                  ['Registered plate', scanData?.licensePlate],
                  ['Vehicle', scanData?.vehicleType],
                  ['Parking Space / Slot', scanData?.slot],
                  ['Check-in time', scanData?.entryTime ? formatDate(scanData.entryTime) : null],
                  ['Check-out time', scanData?.exitTime ? formatDate(scanData.exitTime) : null],
                  ['Fee', formatMoney(scanData?.parkingFee)],
                  ['Overstay fee', formatMoney(scanData?.overdueFee)],
                  ['Payment deadline', scanData?.dueAt ? formatDate(scanData.dueAt) : null],
                  ['Debt ID', scanData?.debtId ? `#${scanData.debtId}` : null],
                ]
                  .filter(([_, value]) => value !== null && value !== undefined && value !== '' && value !== '-')
                  .map(([label, value]) => (
                    <div key={label} className="col-6 col-md-4">
                      <div className="border rounded p-2 bg-white h-100">
                        <div className="text-muted small fw-bold text-uppercase" style={{ fontSize: '10px' }}>{label}</div>
                        <div className="fw-bold small text-break">{value}</div>
                      </div>
                    </div>
                  ))}
              </div>

              <details className="border rounded p-3 bg-light">
                <summary className="fw-bold">Manual tools & slot override</summary>
                <div className="mt-3">
                  <div className="border rounded p-3 bg-white mb-3 text-break small">
                    <div className="fw-bold text-muted mb-1">Decoded QR</div>
                    <code className="text-dark">{decodedText}</code>
                  </div>

                  <textarea
                    className="form-control mb-3"
                    rows={3}
                    placeholder="PARKING_TICKET:TICKET_ID=...;TOKEN=..."
                    value={manualQrText}
                    onChange={(event) => setManualQrText(event.target.value)}
                  />

                  <div className="row g-2 mb-3">
                    <div className="col-12 col-md-6">
                      <label className="fw-bold d-block mb-1 small">Actual vehicle type</label>
                      <select
                        className="form-select"
                        value={observedVehicleType}
                        onChange={(event) => setObservedVehicleType(event.target.value)}
                      >
                        <option value="">Matches booking / not checked</option>
                        <option value="Motorbike">Motorbike</option>
                        <option value="Sedan">Sedan / Car</option>
                        <option value="Truck">SUV / Van / Truck</option>
                      </select>
                    </div>
                    <div className="col-12 col-md-6">
                      <label className="fw-bold d-block mb-1 small">Observed / Directed Slot</label>
                      <input
                        type="text"
                        className="form-control"
                        placeholder="e.g. A1-005 (if different from booking)"
                        value={observedSlot}
                        onChange={(event) => setObservedSlot(event.target.value)}
                      />
                    </div>
                  </div>

                  <button
                    className="btn btn-primary fw-bold"
                    onClick={submitManualQr}
                    disabled={processingScan}
                  >
                    Submit QR text
                  </button>
                </div>
              </details>
            </div>
          </div>
        </div>

        <div className="col-12 col-xl-5">
          <div className="card shadow-sm border-0">
            <div className="card-body">
              <div className="d-flex flex-wrap align-items-center gap-2 mb-3">
                <div className="me-auto">
                  <h2 className="h5 mb-1">Face capture</h2>
                  <div className="small text-muted">Customer face at check-in and check-out</div>
                </div>
                <span className="badge bg-light text-dark border">{faceStatus}</span>
              </div>

              <div className="d-flex flex-wrap gap-2 mb-3">
                <button
                  className="btn btn-sm btn-outline-primary fw-bold"
                  onClick={() => void startFaceCamera()}
                  disabled={cameras.length === 0}
                >
                  <i className="bi bi-camera-video me-1" />
                  Start face camera
                </button>
                <button
                  className="btn btn-sm btn-outline-danger fw-bold"
                  onClick={stopFaceCamera}
                  disabled={!faceRunning}
                >
                  <i className="bi bi-stop-circle me-1" />
                  Stop
                </button>
              </div>

              <div className="mb-3">
                <label className="form-label fw-bold small" htmlFor="faceCameraSelect">Face camera</label>
                <select
                  id="faceCameraSelect"
                  className="form-select form-select-sm mb-2"
                  value={faceCameraId}
                  onChange={(event) => setFaceCameraId(event.target.value)}
                  disabled={faceRunning || cameras.length === 0}
                >
                  {cameras.length === 0 && <option value="">No camera found</option>}
                  {cameraOptions}
                </select>
                <div className="bg-dark rounded overflow-hidden position-relative" style={{ aspectRatio: '16 / 9' }}>
                  <video ref={faceVideoRef} className="w-100 h-100 object-fit-cover" muted playsInline />
                  {!faceRunning && (
                    <div className="position-absolute top-50 start-50 translate-middle text-white-50 small text-center">
                      Preview
                    </div>
                  )}
                </div>
              </div>

              <div className="row g-2 mb-3">
                <div className="col-6">
                  <div className="border rounded bg-white overflow-hidden h-100">
                    <div className="d-flex align-items-center gap-2 px-2 py-2 border-bottom">
                      <span className={`badge ${checkInFace ? 'bg-success' : 'bg-secondary'} bg-opacity-75`}>Check-in face</span>
                    </div>
                    <div className="bg-light d-flex align-items-center justify-content-center position-relative" style={{ aspectRatio: '16 / 9' }}>
                      {checkInFace ? (
                        <img src={checkInFace} alt="Check-in face" className="w-100 h-100 object-fit-cover" />
                      ) : (
                        <span className="text-muted small text-center px-2">Not captured at check-in (or missing)</span>
                      )}
                    </div>
                  </div>
                </div>
                <div className="col-6">
                  <div className="border rounded bg-white overflow-hidden h-100">
                    <div className="d-flex align-items-center gap-2 px-2 py-2 border-bottom">
                      <span className={`badge ${checkOutFace ? 'bg-success' : 'bg-secondary'} bg-opacity-75`}>Check-out face</span>
                    </div>
                    <div className="bg-light d-flex align-items-center justify-content-center position-relative" style={{ aspectRatio: '16 / 9' }}>
                      {checkOutFace ? (
                        <img src={checkOutFace} alt="Check-out face" className="w-100 h-100 object-fit-cover" />
                      ) : (
                        <span className="text-muted small text-center px-2">Will capture on checkout completion</span>
                      )}
                    </div>
                  </div>
                </div>
              </div>

              {scanData?.action === 'CHECK_IN' && scanData?.relocationRequired && (
              <div className="border rounded p-3 bg-light mb-3">
                <div className="d-flex align-items-center gap-2 mb-2">
                  <div className="me-auto">
                    <h3 className="h6 mb-0">Relocate slot</h3>
                    <div className="small text-muted">Select a reason, then relocate</div>
                  </div>
                </div>
                <select
                  className="form-select mb-2"
                  value={relocateReason}
                  onChange={(event) => handleRelocateReasonChange(event.target.value)}
                  disabled={!relocateAvailable}
                >
                  <option value="">Select reason…</option>
                  {RELOCATE_REASONS.map((reason) => (
                    <option key={reason} value={reason}>{reason}</option>
                  ))}
                </select>

                {!relocateAvailable && (
                  <div className="form-text text-muted mb-2">{relocateHint}</div>
                )}

                {needsRelocateVehicleType && (
                  <div className="border rounded bg-white p-2 mb-2">
                    <label className="form-label fw-bold small mb-1">Actual vehicle type</label>
                    <select
                      className="form-select"
                      value={relocateVehicleTypeId}
                      disabled={!relocateAvailable}
                      onChange={(event) => {
                        setRelocateVehicleTypeId(event.target.value)
                        setRelocateSuggestions([])
                        setRelocateIndex(0)
                        setRelocateMessage('')
                      }}
                    >
                      <option value="">Select vehicle type…</option>
                      {(vehicleTypes || []).map((vt) => (
                        <option key={vt.typeId} value={vt.typeId}>{vt.typeName}</option>
                      ))}
                    </select>
                    <div className="small text-muted mt-1">
                      The booking's vehicle type will be corrected to the selected type.
                    </div>
                  </div>
                )}

                <button
                  className="btn btn-outline-primary fw-bold w-100 mb-2"
                  onClick={suggestRelocate}
                  disabled={!relocateAvailable || !relocateReason || relocating || (needsRelocateVehicleType && !relocateVehicleTypeId)}
                >
                  {relocating ? <span className="spinner-border spinner-border-sm me-1" /> : <i className="bi bi-arrow-left-right me-1" />}
                  Relocate
                </button>

                {relocateSuggestions.length > 0 && currentRelocateSuggestion && (
                  <div className="border rounded bg-white p-2">
                    <div className="d-flex align-items-center justify-content-between gap-2 mb-2">
                      <button
                        type="button"
                        className="btn btn-sm btn-outline-secondary fw-bold"
                        onClick={() => setRelocateIndex((prev) => Math.max(0, prev - 1))}
                        disabled={relocateIndex <= 0 || relocating}
                      >
                        <i className="bi bi-chevron-left me-1" />
                        Previous
                      </button>
                      <span className="small text-muted">
                        Slot {relocateIndex + 1} of {relocateSuggestions.length}
                      </span>
                      <button
                        type="button"
                        className="btn btn-sm btn-outline-secondary fw-bold"
                        onClick={() => setRelocateIndex((prev) => Math.min(relocateSuggestions.length - 1, prev + 1))}
                        disabled={relocateIndex >= relocateSuggestions.length - 1 || relocating}
                      >
                        Next
                        <i className="bi bi-chevron-right ms-1" />
                      </button>
                    </div>

                    <div className="d-flex justify-content-between align-items-center mb-2">
                      <span>
                        <strong>{currentRelocateSuggestion.slotCode}</strong>{' '}
                        <span className="text-muted small">
                          ({currentRelocateSuggestion.areaCode}
                          {currentRelocateSuggestion.sameFloor ? ' · same floor' : ' · other floor'})
                        </span>
                      </span>
                      <span className="badge bg-primary">Use</span>
                    </div>
                    <button
                      type="button"
                      className="btn btn-primary fw-bold w-100"
                      onClick={() => executeRelocate(currentRelocateSuggestion.slotId)}
                      disabled={relocating}
                    >
                      {relocating ? <span className="spinner-border spinner-border-sm me-1" /> : <i className="bi bi-check2-circle me-1" />}
                      Relocate here
                    </button>
                  </div>
                )}
                {relocateMessage && <div className="small text-muted mt-2">{relocateMessage}</div>}
              </div>
              )}

              <div className="row g-2">
                <div className="col-6">
                  <div className="border rounded p-2 bg-white h-100">
                    <div className="text-muted small fw-bold text-uppercase" style={{ fontSize: '10px' }}>Target</div>
                    <div className="fw-bold small text-break">{scanData?.targetTime ? formatDate(scanData.targetTime) : '-'}</div>
                  </div>
                </div>
                <div className="col-6">
                  <div className="border rounded p-2 bg-white h-100">
                    <div className="text-muted small fw-bold text-uppercase" style={{ fontSize: '10px' }}>Overdue</div>
                    <div className="fw-bold small text-break">{formatMoney(scanData?.overdueFee)}</div>
                  </div>
                </div>
                <div className="col-6">
                  <div className="border rounded p-2 bg-white h-100">
                    <div className="text-muted small fw-bold text-uppercase" style={{ fontSize: '10px' }}>Refund</div>
                    <div className="fw-bold small text-break">{formatRefund(scanData?.refundAmount, scanData?.refundPercent)}</div>
                  </div>
                </div>
                <div className="col-6">
                  <div className="border rounded p-2 bg-white h-100">
                    <div className="text-muted small fw-bold text-uppercase" style={{ fontSize: '10px' }}>Booking</div>
                    <div className="fw-bold small text-break">{scanData?.bookingId || '-'}</div>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </>
  )
}
