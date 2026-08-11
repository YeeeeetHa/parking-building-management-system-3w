import { useEffect, useRef, useState, type ChangeEvent } from 'react'
import { requestJson, formatDate, ApiError } from '../pages/admin/adminApi'

type ScanResult = {
  success?: boolean
  error?: string
  message?: string
  action?: string
  ticketId?: string
  qrCardCode?: string
  slot?: string
  bookingId?: string
  customerName?: string
  customerPhone?: string
  licensePlate?: string
  vehicleType?: string
  targetTime?: string
  status?: string
  entryTime?: string
  exitTime?: string
  parkingFee?: number
  overdueFee?: number
  refundAmount?: number
  refundPercent?: number
}

type CameraDevice = {
  id: string
  label: string
}

type EvidenceCameraKey = 'cameraA' | 'cameraB'

type EvidenceCapture = {
  cameraA?: string
  cameraB?: string
  capturedAt?: string
  action?: string
  ticketId?: string
  qrText?: string
  error?: string
}

type EvidenceCaptures = {
  checkIn?: EvidenceCapture
  checkOut?: EvidenceCapture
}

type EvidenceApiResponse = {
  success?: boolean
  ticketId?: string | number
  checkIn?: EvidenceCapture | null
  checkOut?: EvidenceCapture | null
}

type LicensePlateOcrResult = {
  success?: boolean
  ocrLogId?: number
  ticketId?: string | number | null
  action?: string
  ocrStatus?: string
  matchResult?: 'MATCH' | 'MISMATCH' | 'UNREADABLE' | 'OCR_UNAVAILABLE' | 'NOT_COMPARED' | string
  message?: string
  expectedPlate?: string
  detectedPlate?: string
  confidence?: number | null
  imagePath?: string
}

type ManualCheckInOverride = {
  qrText: string
  preview: ScanResult
  reason: string
}

declare global {
  interface Window {
    Html5Qrcode: any
  }
}

const CAMERA_STORAGE_KEY = 'sp_selected_camera_id'
const EVIDENCE_CAMERA_STORAGE_KEYS: Record<EvidenceCameraKey, string> = {
  cameraA: 'sp_evidence_camera_a_id',
  cameraB: 'sp_evidence_camera_b_id',
}
const PREFERRED_CAMERA_LABELS = ['iriun webcam', 'iriun', 'droidcam', 'droid cam']
const POST_SCAN_COOLDOWN_MS = 5000

export default function QrScanner() {
  const [scriptLoaded, setScriptLoaded] = useState(false)
  const [scriptError, setScriptError] = useState(false)
  const [cameras, setCameras] = useState<CameraDevice[]>([])
  const [selectedCameraId, setSelectedCameraId] = useState('')
  const [cameraAId, setCameraAId] = useState('')
  const [cameraBId, setCameraBId] = useState('')
  const [cameraStatus, setCameraStatus] = useState('Idle')
  const [scanning, setScanning] = useState(false)
  const [processingScan, setProcessingScan] = useState(false)
  const [awaitingDecision, setAwaitingDecision] = useState(false)
  const [pendingDecisionQr, setPendingDecisionQr] = useState<string | null>(null)
  const [manualQrText, setManualQrText] = useState('')
  const [observedVehicleType, setObservedVehicleType] = useState('')
  const [resultTitle, setResultTitle] = useState('Ready')
  const [resultMessage, setResultMessage] = useState('Camera is not running.')
  const [resultType, setResultType] = useState<'' | 'success' | 'error'>('')
  const [scanData, setScanData] = useState<ScanResult | null>(null)
  const [decodedText, setDecodedText] = useState('-')
  const [evidenceStatus, setEvidenceStatus] = useState('Evidence cameras idle')
  const [evidenceRunning, setEvidenceRunning] = useState<Record<EvidenceCameraKey, boolean>>({
    cameraA: false,
    cameraB: false,
  })
  const [evidenceCaptures, setEvidenceCaptures] = useState<EvidenceCaptures>({})
  const [ocrRunning, setOcrRunning] = useState(false)
  const [ocrStatus, setOcrStatus] = useState('OCR idle')
  const [ocrResult, setOcrResult] = useState<LicensePlateOcrResult | null>(null)
  const [manualCheckInOverride, setManualCheckInOverride] = useState<ManualCheckInOverride | null>(null)

  const html5QrCodeRef = useRef<any>(null)
  const lastProcessedQrRef = useRef('')
  const lastProcessedAtRef = useRef(0)
  const resumeScanTimeoutIdRef = useRef<any>(null)
  const cameraAVideoRef = useRef<HTMLVideoElement | null>(null)
  const cameraBVideoRef = useRef<HTMLVideoElement | null>(null)
  const ocrFileInputRef = useRef<HTMLInputElement | null>(null)
  const cameraAStreamRef = useRef<MediaStream | null>(null)
  const cameraBStreamRef = useRef<MediaStream | null>(null)
  const processingRef = useRef(false)
  const awaitingDecisionRef = useRef(false)
  const manualOverrideRef = useRef(false)
  const scanningRef = useRef(false)
  const selectedCameraIdRef = useRef('')
  const evidenceCameraIdsRef = useRef<Record<EvidenceCameraKey, string>>({
    cameraA: '',
    cameraB: '',
  })

  useEffect(() => {
    processingRef.current = processingScan
    awaitingDecisionRef.current = awaitingDecision
    manualOverrideRef.current = Boolean(manualCheckInOverride)
    scanningRef.current = scanning
  }, [processingScan, awaitingDecision, manualCheckInOverride, scanning])

  useEffect(() => {
    selectedCameraIdRef.current = selectedCameraId
  }, [selectedCameraId])

  useEffect(() => {
    evidenceCameraIdsRef.current = { cameraA: cameraAId, cameraB: cameraBId }
  }, [cameraAId, cameraBId])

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

        const savedCameraAId = localStorage.getItem(EVIDENCE_CAMERA_STORAGE_KEYS.cameraA)
        const savedCameraBId = localStorage.getItem(EVIDENCE_CAMERA_STORAGE_KEYS.cameraB)
        const cameraA = validCameraId(devs, savedCameraAId) || qrCameraId
        const cameraB = validCameraId(devs, savedCameraBId)
          || devs.find((c: CameraDevice) => c.id !== cameraA)?.id
          || cameraA

        setSelectedCameraId(qrCameraId)
        setCameraAId(cameraA)
        setCameraBId(cameraB)
        setCameraStatus('Camera ready')
      } catch (err) {
        setCameraStatus('Camera error')
        showError('Camera List Error', err instanceof Error ? err.message : 'Unable to read camera list.')
      }
    }

    fetchCameras()

    return () => {
      stopCamera()
      stopAllEvidenceCameras()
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

  const captureSlotForAction = (action?: string) => (
    String(action || '').toUpperCase() === 'CHECK_OUT' ? 'checkOut' : 'checkIn'
  )

  const checkoutEvidenceScan = (scan?: ScanResult): ScanResult | undefined => {
    if (!scan) return undefined
    return String(scan.action || '').toUpperCase() === 'PAYMENT_REQUIRED'
      ? { ...scan, action: 'CHECK_OUT' }
      : scan
  }

  const sameTicket = (left?: string | number, right?: string | number) => (
    left != null && right != null && String(left) === String(right)
  )

  const hasCheckoutEvidenceForTicket = (ticketId?: string | number) => {
    const capture = evidenceCaptures.checkOut
    return Boolean((capture?.cameraA || capture?.cameraB) && sameTicket(capture?.ticketId, ticketId))
  }

  const hasCheckInEvidenceForTicket = (ticketId?: string | number) => {
    const capture = evidenceCaptures.checkIn
    return Boolean((capture?.cameraA || capture?.cameraB) && sameTicket(capture?.ticketId, ticketId))
  }

  const previewQrScan = async (qrText: string) => {
    return requestJson<ScanResult>('/api/v1/scan/qr/preview', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ qrText }),
    })
  }

  const ocrAllowsCheckIn = (result?: LicensePlateOcrResult | null) => (
    String(result?.matchResult || '').toUpperCase() === 'MATCH'
  )

  const ocrBlockMessage = (result?: LicensePlateOcrResult | null) => {
    const status = String(result?.matchResult || result?.ocrStatus || '').toUpperCase()
    if (status === 'MISMATCH') return 'Biển số OCR không khớp với biển số đã đăng ký trong booking.'
    if (status === 'UNREADABLE') return 'Không đọc được biển số xe từ ảnh, không thể check-in.'
    if (status === 'OCR_UNAVAILABLE') return 'OCR đang không khả dụng, không thể xác minh biển số để check-in.'
    return 'Không thể xác minh biển số xe, không thể check-in.'
  }

  const mergeStoredEvidence = (data?: EvidenceApiResponse) => {
    if (!data) return
    setEvidenceCaptures((current) => ({
      checkIn: data.checkIn || current.checkIn,
      checkOut: data.checkOut || current.checkOut,
    }))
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
    if (scanning || !window.Html5Qrcode) return
    if (!selectedCameraId) {
      showError('Camera Error', 'Please select a QR scanner camera.')
      return
    }

    try {
      setCameraStatus('Starting')
      localStorage.setItem(CAMERA_STORAGE_KEY, selectedCameraId)

      const scanner = new window.Html5Qrcode('qr-reader-container', { rememberLastUsedCamera: true })
      html5QrCodeRef.current = scanner

      await scanner.start(
        selectedCameraId,
        { fps: 15, qrbox: { width: 350, height: 350 } },
        onScanSuccess,
        onScanFailure
      )

      setScanning(true)
      setCameraStatus('Scanning')
      showNeutral('Ready', 'Camera is scanning.')
    } catch (e) {
      showError('Camera Error', e instanceof Error ? e.message : 'Unable to open camera.')
      await stopCamera()
    }
  }

  const stopCamera = async () => {
    if (resumeScanTimeoutIdRef.current) {
      clearTimeout(resumeScanTimeoutIdRef.current)
      resumeScanTimeoutIdRef.current = null
    }
    try {
      if (html5QrCodeRef.current && scanningRef.current) {
        await html5QrCodeRef.current.stop()
        await html5QrCodeRef.current.clear()
      }
    } catch {
      // Ignore cleanup errors from an already stopped scanner.
    }
    html5QrCodeRef.current = null
    setScanning(false)
    setProcessingScan(false)
    setAwaitingDecision(false)
    setPendingDecisionQr(null)
    setCameraStatus('Idle')
  }

  const videoFor = (key: EvidenceCameraKey) => (
    key === 'cameraA' ? cameraAVideoRef.current : cameraBVideoRef.current
  )

  const streamFor = (key: EvidenceCameraKey) => (
    key === 'cameraA' ? cameraAStreamRef.current : cameraBStreamRef.current
  )

  const setStreamFor = (key: EvidenceCameraKey, stream: MediaStream | null) => {
    if (key === 'cameraA') cameraAStreamRef.current = stream
    else cameraBStreamRef.current = stream
  }

  const setEvidenceCameraRunning = (key: EvidenceCameraKey, running: boolean) => {
    setEvidenceRunning((current) => ({ ...current, [key]: running }))
  }

  const stopEvidenceCamera = (key: EvidenceCameraKey) => {
    const stream = streamFor(key)
    if (stream) {
      stream.getTracks().forEach((track) => track.stop())
    }

    const video = videoFor(key)
    if (video) {
      video.pause()
      video.srcObject = null
    }

    setStreamFor(key, null)
    setEvidenceCameraRunning(key, false)
  }

  const stopAllEvidenceCameras = () => {
    stopEvidenceCamera('cameraA')
    stopEvidenceCamera('cameraB')
    setEvidenceStatus('Evidence cameras idle')
  }

  const startEvidenceCamera = async (key: EvidenceCameraKey) => {
    const selectedId = evidenceCameraIdsRef.current[key]
    const video = videoFor(key)
    if (!selectedId || !video) {
      throw new Error(`${key === 'cameraA' ? 'Camera 1' : 'Camera 2'} is not selected.`)
    }

    const activeStream = streamFor(key)
    const activeTrack = activeStream?.getVideoTracks()[0]
    if (activeStream && activeTrack && activeTrack.readyState === 'live') {
      return
    }

    stopEvidenceCamera(key)
    localStorage.setItem(EVIDENCE_CAMERA_STORAGE_KEYS[key], selectedId)

    const stream = await navigator.mediaDevices.getUserMedia({
      audio: false,
      video: {
        deviceId: { exact: selectedId },
        width: { ideal: 1280 },
        height: { ideal: 720 },
      },
    })

    setStreamFor(key, stream)
    video.srcObject = stream
    video.muted = true
    video.playsInline = true
    await video.play()
    setEvidenceCameraRunning(key, true)
  }

  const startAllEvidenceCameras = async () => {
    if (!navigator.mediaDevices?.getUserMedia) {
      setEvidenceStatus('Browser does not support camera capture')
      return
    }

    setEvidenceStatus('Starting evidence cameras')
    const cameraIds = evidenceCameraIdsRef.current
    const results = cameraIds.cameraA && cameraIds.cameraA === cameraIds.cameraB
      ? [await Promise.resolve(startEvidenceCamera('cameraA')).then(
          () => ({ status: 'fulfilled' as const, value: undefined }),
          (reason) => ({ status: 'rejected' as const, reason })
        )]
      : await Promise.allSettled([
          startEvidenceCamera('cameraA'),
          startEvidenceCamera('cameraB'),
        ])
    const failed = results.filter((result) => result.status === 'rejected')
    setEvidenceStatus(failed.length ? 'Some evidence cameras could not start' : 'Evidence cameras live')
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

  const captureEvidenceCamera = async (key: EvidenceCameraKey) => {
    const selectedId = evidenceCameraIdsRef.current[key]
    if (selectedId && selectedId === selectedCameraIdRef.current && scanningRef.current) {
      const qrPhoto = await captureFromQrCamera()
      if (qrPhoto) return qrPhoto
    }

    await startEvidenceCamera(key)
    const video = videoFor(key)
    if (!video) throw new Error('Evidence camera preview is not available.')
    return drawVideoFrame(video)
  }

  const loadStoredEvidence = async (ticketId?: string) => {
    if (!ticketId) return
    try {
      const data = await requestJson<EvidenceApiResponse>(`/api/v1/scan/evidence?ticketId=${encodeURIComponent(ticketId)}`)
      mergeStoredEvidence(data)
    } catch {
      setEvidenceStatus('Unable to load saved check-in photos')
    }
  }

  const saveEvidenceCapture = async (capture: EvidenceCapture) => {
    if (!capture.ticketId || !capture.action || (!capture.cameraA && !capture.cameraB)) {
      return null
    }

    const data = await requestJson<EvidenceApiResponse>('/api/v1/scan/evidence', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        ticketId: capture.ticketId,
        action: capture.action,
        cameraA: capture.cameraA || '',
        cameraB: capture.cameraB || '',
      }),
    })
    return data
  }

  const dataUrlToBlob = async (dataUrl: string) => {
    const response = await fetch(dataUrl)
    return response.blob()
  }

  const runLicensePlateOcr = async (source?: Blob, context?: ScanResult): Promise<LicensePlateOcrResult | null> => {
    if (ocrRunning) return null
    setOcrRunning(true)
    setOcrStatus('Reading plate')
    try {
      const ocrContext = context || scanData || undefined
      const imageBlob = source || await dataUrlToBlob(await captureEvidenceCamera('cameraA'))
      const formData = new FormData()
      formData.append('image', imageBlob, 'license-plate.jpg')
      if (ocrContext?.ticketId) formData.append('ticketId', String(ocrContext.ticketId))
      if (ocrContext?.action) formData.append('action', String(ocrContext.action))
      if (ocrContext?.licensePlate) formData.append('expectedPlate', ocrContext.licensePlate)

      const data = await requestJson<LicensePlateOcrResult>('/api/v1/ocr/license-plate', {
        method: 'POST',
        body: formData,
      })
      setOcrResult(data)
      setOcrStatus(data.message || data.matchResult || data.ocrStatus || 'OCR complete')
      return data
    } catch (err) {
      const fallback = {
        success: true,
        ocrStatus: 'OCR_UNAVAILABLE',
        matchResult: 'OCR_UNAVAILABLE',
        message: err instanceof Error ? err.message : 'OCR_UNAVAILABLE',
      }
      setOcrResult(fallback)
      setOcrStatus('OCR unavailable')
      return fallback
    } finally {
      setOcrRunning(false)
    }
  }

  const handleOcrFile = async (event: ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0]
    event.target.value = ''
    if (!file) return
    await runLicensePlateOcr(file)
  }

  const captureEvidencePhotos = async (scan?: ScanResult, qrText?: string): Promise<EvidenceCapture | null> => {
    if (!navigator.mediaDevices?.getUserMedia) {
      setEvidenceStatus('Browser does not support camera capture')
      return null
    }

    setEvidenceStatus('Capturing both cameras')
    const cameraIds = evidenceCameraIdsRef.current
    const results = cameraIds.cameraA && cameraIds.cameraA === cameraIds.cameraB
      ? await Promise.allSettled([captureEvidenceCamera('cameraA')])
      : await Promise.allSettled([
          captureEvidenceCamera('cameraA'),
          captureEvidenceCamera('cameraB'),
        ])

    const nextCapture: EvidenceCapture = {
      capturedAt: new Date().toISOString(),
      action: scan?.action,
      ticketId: scan?.ticketId,
      qrText,
    }

    const cameraAResult = results[0]
    const cameraBResult = results[1]

    if (cameraAResult?.status === 'fulfilled') nextCapture.cameraA = cameraAResult.value
    if (cameraIds.cameraA && cameraIds.cameraA === cameraIds.cameraB) {
      nextCapture.cameraB = nextCapture.cameraA
    } else if (cameraBResult?.status === 'fulfilled') {
      nextCapture.cameraB = cameraBResult.value
    }

    const errors = results
      .filter((result): result is PromiseRejectedResult => result.status === 'rejected')
      .map((result) => result.reason instanceof Error ? result.reason.message : String(result.reason))

    const actionSlot = captureSlotForAction(scan?.action)
    if (errors.length) {
      nextCapture.error = errors.join(' ')
      setEvidenceStatus('Capture incomplete')
    } else {
      setEvidenceStatus(actionSlot === 'checkOut' ? 'Captured check-out cameras' : 'Captured check-in cameras')
    }

    let savedResponse: EvidenceApiResponse | null = null
    try {
      savedResponse = await saveEvidenceCapture(nextCapture)
      if (savedResponse) {
        setEvidenceStatus(actionSlot === 'checkOut' ? 'Saved check-out evidence' : 'Saved check-in evidence')
      }
    } catch (err: any) {
      nextCapture.error = [nextCapture.error, err?.message || 'Unable to save evidence photos.']
        .filter(Boolean)
        .join(' ')
      setEvidenceStatus('Captured but not saved')
    }

    const savedCapture = actionSlot === 'checkOut'
      ? (savedResponse?.checkOut || nextCapture)
      : (savedResponse?.checkIn || nextCapture)

    setEvidenceCaptures((current) => {
      if (actionSlot === 'checkIn') {
        return { checkIn: savedCapture }
      }

      const storedCheckIn = savedResponse?.checkIn || current.checkIn
      const sameTicket = !storedCheckIn?.ticketId
        || !savedCapture.ticketId
        || String(storedCheckIn.ticketId) === String(savedCapture.ticketId)
      return {
        checkIn: sameTicket ? storedCheckIn : undefined,
        checkOut: savedCapture,
      }
    })

    return savedCapture
  }

  const onScanSuccess = async (decodedString: string) => {
    if (processingRef.current || awaitingDecisionRef.current || manualOverrideRef.current) return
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

  const submitScan = async (qrText: string, scanDecision?: string, bypassOcrCheckIn = false) => {
    showNeutral('Processing', 'Checking ticket...')
    if (!scanDecision) {
      setAwaitingDecision(false)
      if (!bypassOcrCheckIn) {
        setManualCheckInOverride(null)
        setOcrResult(null)
        setOcrStatus('OCR idle')
      }
    }

    try {
      let verifiedPlate = ''
      let verifiedCapture: EvidenceCapture | null = null
      if (!scanDecision && !bypassOcrCheckIn) {
        const preview = await previewQrScan(qrText)
        setScanData(preview)

        if (preview.action === 'CHECK_IN') {
          setResultTitle('Checking license plate')
          setResultMessage('Capturing evidence and reading the vehicle plate before check-in.')
          verifiedCapture = await captureEvidencePhotos(preview, qrText)

          if (!verifiedCapture?.cameraA) {
            showError('Mã QR không hợp lệ', 'Không chụp được ảnh biển số để xác minh check-in.', preview)
            return
          }

          const ocr = await runLicensePlateOcr(await dataUrlToBlob(verifiedCapture.cameraA), preview)
          if (!ocrAllowsCheckIn(ocr)) {
            const reason = ocrBlockMessage(ocr)
            manualOverrideRef.current = true
            lastProcessedQrRef.current = (qrText || '').trim()
            lastProcessedAtRef.current = Date.now()
            setManualCheckInOverride({ qrText, preview, reason })
            showError('Mã QR không hợp lệ', reason, preview)
            return
          }
          verifiedPlate = ocr?.detectedPlate || ''
        }
      }

      const payload: any = { qrText }
      if (observedVehicleType) payload.observedVehicleType = observedVehicleType
      if (scanDecision) payload.scanDecision = scanDecision
      if (verifiedPlate) payload.observedPlate = verifiedPlate

      const data = await requestJson<ScanResult>('/api/v1/scan/qr', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload),
      })

      setAwaitingDecision(false)
      setPendingDecisionQr(null)
      manualOverrideRef.current = false
      setManualCheckInOverride(null)
      lastProcessedQrRef.current = (qrText || '').trim()
      lastProcessedAtRef.current = Date.now()
      setScanData(data)

      if (data.action === 'CHECK_OUT') {
        await loadStoredEvidence(String(data.ticketId || ''))
      }
      const hasExistingEvidence = data.action === 'CHECK_OUT'
        ? hasCheckoutEvidenceForTicket(data.ticketId)
        : hasCheckInEvidenceForTicket(data.ticketId)
      const capture = verifiedCapture || (!hasExistingEvidence
        ? await captureEvidencePhotos(data, qrText)
        : (data.action === 'CHECK_OUT' ? evidenceCaptures.checkOut : evidenceCaptures.checkIn))
      if (!verifiedCapture && !bypassOcrCheckIn && capture?.cameraA) {
        await runLicensePlateOcr(await dataUrlToBlob(capture.cameraA), data)
      }

      const title = data.action === 'CHECK_OUT' ? 'Check-out successful' : 'Check-in successful'
      showSuccess(title, data.message || title, data)
    } catch (err: any) {
      const apiMessage = err.message || 'API error'
      const errorData = err instanceof ApiError ? err.data : undefined
      const isPaymentRequired = apiMessage.includes('PAYMENT_REQUIRED') || (errorData && errorData.action === 'PAYMENT_REQUIRED')

      if (isPaymentRequired) {
        const paymentScan = checkoutEvidenceScan(errorData || { action: 'PAYMENT_REQUIRED' })
        setAwaitingDecision(true)
        setPendingDecisionQr(qrText)
        showError('Payment required', 'Customer has an outstanding balance.', paymentScan)
        if (paymentScan?.ticketId) {
          await loadStoredEvidence(String(paymentScan.ticketId))
        }
        const capture = await captureEvidencePhotos(paymentScan, qrText)
        if (capture?.cameraA) {
          await runLicensePlateOcr(await dataUrlToBlob(capture.cameraA), paymentScan)
        }
      } else {
        setAwaitingDecision(false)
        setPendingDecisionQr(null)
        manualOverrideRef.current = false
        setManualCheckInOverride(null)
        const errorCode = String(errorData?.error || errorData?.errorCode || '').toUpperCase()
        const invalidQr = apiMessage.includes('Mã QR không hợp lệ')
          || ['INVALID_QR', 'TOKEN_MISMATCH', 'VEHICLE_CHANGE_APPROVAL_REQUIRED'].includes(errorCode)
        const message = errorCode === 'VEHICLE_CHANGE_APPROVAL_REQUIRED'
          ? 'Biển số OCR không khớp với biển số đã đăng ký trong booking.'
          : apiMessage
        showError(invalidQr ? 'Mã QR không hợp lệ' : 'Scan rejected', message, errorData || { action: 'REJECTED' })
      }
    } finally {
      setProcessingScan(false)
      if (!awaitingDecisionRef.current && !manualOverrideRef.current && html5QrCodeRef.current && scanningRef.current) {
        if (resumeScanTimeoutIdRef.current) {
          clearTimeout(resumeScanTimeoutIdRef.current)
        }
        resumeScanTimeoutIdRef.current = setTimeout(() => {
          resumeScanTimeoutIdRef.current = null
          if (!awaitingDecisionRef.current && !manualOverrideRef.current && html5QrCodeRef.current && scanningRef.current) {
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

  const handleManualCheckInOverride = async () => {
    if (!manualCheckInOverride || processingScan) return
    setProcessingScan(true)
    await submitScan(manualCheckInOverride.qrText, undefined, true)
  }

  const handleUnpaid = () => {
    if (processingScan) return

    if (pendingDecisionQr) {
      lastProcessedQrRef.current = pendingDecisionQr.trim()
      lastProcessedAtRef.current = Date.now()
    }
    if (resumeScanTimeoutIdRef.current) {
      clearTimeout(resumeScanTimeoutIdRef.current)
      resumeScanTimeoutIdRef.current = null
    }

    awaitingDecisionRef.current = false
    manualOverrideRef.current = false
    processingRef.current = false
    setAwaitingDecision(false)
    setPendingDecisionQr(null)
    setManualCheckInOverride(null)
    setProcessingScan(false)
    setDecodedText('-')
    setManualQrText('')
    setObservedVehicleType('')
    showNeutral('Ready', scanningRef.current ? 'Camera is scanning.' : 'Camera is not running.')

    if (html5QrCodeRef.current && scanningRef.current) {
      try { html5QrCodeRef.current.resume() } catch {}
      setCameraStatus('Scanning')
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

  const formatEvidenceTime = (value?: string) => {
    if (!value) return '-'
    return new Date(value).toLocaleString('vi-VN')
  }

  const ocrBadgeClass = (result?: LicensePlateOcrResult | null) => {
    if (!result) return 'bg-secondary'
    if (result.matchResult === 'MATCH') return 'bg-success'
    if (result.matchResult === 'MISMATCH') return 'bg-danger'
    if (result.matchResult === 'UNREADABLE') return 'bg-warning text-dark'
    if (result.matchResult === 'OCR_UNAVAILABLE') return 'bg-secondary'
    return 'bg-info text-dark'
  }

  const formatConfidence = (value?: number | null) => {
    if (value == null) return '-'
    return `${Math.round(Number(value) * 100)}%`
  }

  const cameraOptions = cameras.map((camera) => (
    <option key={camera.id} value={camera.id}>{camera.label || camera.id}</option>
  ))

  const evidenceCameraControlsDisabled = cameras.length === 0
  const evidenceTiles = [
    { key: 'check-in-a', title: 'Check-in', camera: 'Camera 1', image: evidenceCaptures.checkIn?.cameraA, capture: evidenceCaptures.checkIn },
    { key: 'check-in-b', title: 'Check-in', camera: 'Camera 2', image: evidenceCaptures.checkIn?.cameraB, capture: evidenceCaptures.checkIn },
    { key: 'check-out-a', title: 'Check-out', camera: 'Camera 1', image: evidenceCaptures.checkOut?.cameraA, capture: evidenceCaptures.checkOut },
    { key: 'check-out-b', title: 'Check-out', camera: 'Camera 2', image: evidenceCaptures.checkOut?.cameraB, capture: evidenceCaptures.checkOut },
  ]
  const completedEvidenceCount = evidenceTiles.filter((tile) => Boolean(tile.image)).length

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
                    disabled={scanning || cameras.length === 0}
                  >
                    {cameras.length === 0 && <option value="">No camera found</option>}
                    {cameraOptions}
                  </select>
                </div>

                <button
                  className="btn btn-primary fw-bold"
                  onClick={startCamera}
                  disabled={scanning || cameras.length === 0}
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

            <div className="bg-dark d-flex align-items-center justify-content-center position-relative" style={{ minHeight: '420px' }}>
              <div id="qr-reader-container" style={{ width: '100%', minHeight: '420px', color: '#fff' }}></div>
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

                {awaitingDecision && (
                  <div className="d-flex gap-2 mt-3">
                    <button className="btn btn-success fw-bold flex-grow-1" onClick={() => handleDecision('paid')}>
                      Paid
                    </button>
                    <button className="btn btn-outline-warning fw-bold flex-grow-1" onClick={handleUnpaid}>
                      Unpaid
                    </button>
                  </div>
                )}

                {manualCheckInOverride && (
                  <div className="border rounded bg-white p-3 mt-3">
                    <div className="fw-bold mb-1">Staff visual confirmation</div>
                    <div className="small text-muted mb-2">
                      OCR reads from Camera 1. If staff can clearly verify the plate matches the booking, continue check-in manually.
                    </div>
                    <button
                      className="btn btn-warning fw-bold"
                      onClick={handleManualCheckInOverride}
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
                  ['Phone', scanData?.customerPhone],
                  ['Registered plate', scanData?.licensePlate],
                  ['Vehicle', scanData?.vehicleType],
                  ['Time', (scanData?.action === 'CHECK_OUT' ? scanData?.exitTime : scanData?.entryTime) ? formatDate((scanData?.action === 'CHECK_OUT' ? scanData?.exitTime : scanData?.entryTime)) : null],
                  ['Fee', formatMoney(scanData?.parkingFee)],
                ].map(([label, value]) => (
                  <div key={label} className="col-6 col-md-4">
                    <div className="border rounded p-2 bg-white h-100">
                      <div className="text-muted small fw-bold text-uppercase" style={{ fontSize: '10px' }}>{label}</div>
                      <div className="fw-bold small text-break">{value || '-'}</div>
                    </div>
                  </div>
                ))}
              </div>

              <details className="border rounded p-3 bg-light">
                <summary className="fw-bold">Manual tools</summary>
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

                  <label className="fw-bold d-block mb-2">Actual vehicle type</label>
                  <select
                    className="form-select mb-3"
                    value={observedVehicleType}
                    onChange={(event) => setObservedVehicleType(event.target.value)}
                  >
                    <option value="">Matches booking / not checked</option>
                    <option value="Motorbike">Motorbike</option>
                    <option value="Sedan">Sedan / Car</option>
                    <option value="Truck">SUV / Van / Truck</option>
                  </select>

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
                  <h2 className="h5 mb-1">Capture Evidence</h2>
                  <div className="small text-muted">{completedEvidenceCount}/4 photos captured</div>
                </div>
                <span className="badge bg-light text-dark border">{evidenceStatus}</span>
              </div>

              <div className="d-flex flex-wrap gap-2 mb-3">
                <button
                  className="btn btn-sm btn-outline-primary fw-bold"
                  onClick={startAllEvidenceCameras}
                  disabled={evidenceCameraControlsDisabled}
                >
                  <i className="bi bi-camera-video me-1" />
                  Start both
                </button>
                <button
                  className="btn btn-sm btn-outline-danger fw-bold"
                  onClick={stopAllEvidenceCameras}
                  disabled={!evidenceRunning.cameraA && !evidenceRunning.cameraB}
                >
                  <i className="bi bi-stop-circle me-1" />
                  Stop both
                </button>
              </div>

              <div className="border rounded p-3 bg-light mb-3">
                <div className="d-flex flex-wrap align-items-center gap-2 mb-2">
                  <div className="me-auto">
                    <h3 className="h6 mb-0">License Plate OCR</h3>
                    <div className="small text-muted">Reads from Camera 1</div>
                  </div>
                  <span className={`badge ${ocrBadgeClass(ocrResult)}`}>
                    {ocrResult?.message || ocrStatus}
                  </span>
                </div>
                <div className="d-flex flex-wrap gap-2 mb-3">
                  <button
                    type="button"
                    className="btn btn-sm btn-outline-primary fw-bold"
                    onClick={() => void runLicensePlateOcr()}
                    disabled={ocrRunning || cameras.length === 0}
                  >
                    {ocrRunning ? <span className="spinner-border spinner-border-sm me-1" /> : <i className="bi bi-card-image me-1" />}
                    Read plate
                  </button>
                  <button
                    type="button"
                    className="btn btn-sm btn-outline-secondary fw-bold"
                    onClick={() => ocrFileInputRef.current?.click()}
                    disabled={ocrRunning}
                  >
                    <i className="bi bi-upload me-1" />
                    Upload
                  </button>
                  <input
                    ref={ocrFileInputRef}
                    type="file"
                    accept="image/*"
                    className="d-none"
                    onChange={handleOcrFile}
                  />
                </div>
                <div className="row g-2">
                  {[
                    ['Registered plate', ocrResult?.expectedPlate || scanData?.licensePlate],
                    ['OCR detected', ocrResult?.detectedPlate],
                    ['Confidence', formatConfidence(ocrResult?.confidence)],
                    ['OCR log', ocrResult?.ocrLogId ? `#${ocrResult.ocrLogId}` : '-'],
                  ].map(([label, value]) => (
                    <div key={label} className="col-6">
                      <div className="border rounded p-2 bg-white h-100">
                        <div className="text-muted small fw-bold text-uppercase" style={{ fontSize: '10px' }}>{label}</div>
                        <div className="fw-bold small text-break">{value || '-'}</div>
                      </div>
                    </div>
                  ))}
                </div>
              </div>

              <div className="row g-2 mb-3">
                <div className="col-6">
                  <label className="form-label fw-bold small" htmlFor="cameraASelect">Camera 1</label>
                  <select
                    id="cameraASelect"
                    className="form-select form-select-sm mb-2"
                    value={cameraAId}
                    onChange={(event) => setCameraAId(event.target.value)}
                    disabled={evidenceRunning.cameraA || cameras.length === 0}
                  >
                    {cameras.length === 0 && <option value="">No camera found</option>}
                    {cameraOptions}
                  </select>
                  <div className="bg-dark rounded overflow-hidden position-relative" style={{ aspectRatio: '16 / 9' }}>
                    <video ref={cameraAVideoRef} className="w-100 h-100 object-fit-cover" muted playsInline />
                    {!evidenceRunning.cameraA && (
                      <div className="position-absolute top-50 start-50 translate-middle text-white-50 small text-center">
                        Preview
                      </div>
                    )}
                  </div>
                </div>

                <div className="col-6">
                  <label className="form-label fw-bold small" htmlFor="cameraBSelect">Camera 2</label>
                  <select
                    id="cameraBSelect"
                    className="form-select form-select-sm mb-2"
                    value={cameraBId}
                    onChange={(event) => setCameraBId(event.target.value)}
                    disabled={evidenceRunning.cameraB || cameras.length === 0}
                  >
                    {cameras.length === 0 && <option value="">No camera found</option>}
                    {cameraOptions}
                  </select>
                  <div className="bg-dark rounded overflow-hidden position-relative" style={{ aspectRatio: '16 / 9' }}>
                    <video ref={cameraBVideoRef} className="w-100 h-100 object-fit-cover" muted playsInline />
                    {!evidenceRunning.cameraB && (
                      <div className="position-absolute top-50 start-50 translate-middle text-white-50 small text-center">
                        Preview
                      </div>
                    )}
                  </div>
                </div>
              </div>

              <div className="row g-2">
                {evidenceTiles.map((tile) => (
                  <div key={tile.key} className="col-6">
                    <div className="border rounded bg-white overflow-hidden h-100">
                      <div className="d-flex align-items-center gap-2 px-2 py-2 border-bottom">
                        <span className={`badge ${tile.image ? 'bg-success' : 'bg-secondary'} bg-opacity-75`}>
                          {tile.title}
                        </span>
                        <strong className="small">{tile.camera}</strong>
                      </div>
                      <div className="bg-light d-flex align-items-center justify-content-center position-relative" style={{ aspectRatio: '16 / 9' }}>
                        {tile.image ? (
                          <img src={tile.image} alt={`${tile.title} ${tile.camera}`} className="w-100 h-100 object-fit-cover" />
                        ) : (
                          <span className="text-muted small">Waiting</span>
                        )}
                      </div>
                      <div className="px-2 py-2 small text-secondary">
                        <div className="text-truncate">Ticket: <strong className="text-dark">{tile.capture?.ticketId || '-'}</strong></div>
                        <div className="text-truncate">Captured: <strong className="text-dark">{formatEvidenceTime(tile.capture?.capturedAt)}</strong></div>
                        {tile.capture?.error && (
                          <div className="text-warning fw-bold text-truncate">{tile.capture.error}</div>
                        )}
                      </div>
                    </div>
                  </div>
                ))}
              </div>

              <div className="row g-2 mt-2">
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
