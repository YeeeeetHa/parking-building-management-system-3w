import { useState, useEffect, useRef, useCallback, useMemo } from 'react'
import QRCode from 'qrcode'
import { Link, useNavigate, useLocation, useSearchParams } from 'react-router-dom'
import { AttachmentLightbox } from '../admin/adminShared'
import { useCustomerAuth, updateCustomerProfile, clearCustomerAuth } from '../../hooks/useCustomerAuth'
import NavBar, { type CustomerNotification } from '../../components/NavBar'
import BlacklistDetailsModal, { type BlacklistDetails } from '../../components/BlacklistDetailsModal'
import ParkingAssistantChat from '../../components/ParkingAssistantChat'
import { apiUrl } from '../admin/adminApi'
import { checkBlacklistIdentifiers } from '../../utils/blacklistCheck'
import { getPlateRule, formatLicensePlateInput } from '../../utils/bookingUtils'
import { SUPPORT_PHONE } from '../../utils/contactInfo'
import { formatPaymentMethodLabel } from '../../utils/paymentMethod'
import { formatPlanName } from '../../utils/monthlyPassI18n'
import { useVehicleTypes } from '../../hooks/useVehicleTypes'
import styles from './CustomerDashboard.module.css'

interface BookingRecord {
  bookingId: number;
  ticketId: string;
  slotCode: string;
  vehicleTypeName: string;
  licensePlate: string;
  targetTime: string;
  status: string;
  paymentMethod: string;
  departureTime?: string;
  createdAt?: string;
  bookingType?: string;
  sourceType?: string;
}

interface MonthlyPassRecord {
  passId: number;
  passCode: string;
  licensePlate: string;
  vehicleType: string;
  status: string;
  amountPaid: number;
  paymentMethod: string;
  startDate: string;
  endDate: string;
  planName?: string;
}

interface FeedbackRecord {
  feedbackId: number;
  customerName: string;
  email: string;
  licensePlate: string;
  feedbackType: string;
  content: string;
  status: string;
  severity: string;
  createdAt: string;
  staffNote: string | null;
  handledBy: string | null;
}

interface VehicleRecord {
  vehicleId: number;
  licensePlate: string;
  vehicleTypeId: number;
  vehicleTypeName: string;
  model: string;
  color: string;
  registrationCard?: string;
  createdAt?: string;
  approved?: boolean;
}

interface OverstayDebtRecord {
  debtId: number;
  bookingId: number;
  ticketId?: number | null;
  amount: number;
  dueAt: string;
  status: 'PENDING' | 'BLACKLISTED';
  createdAt: string;
  payable: boolean;
}

type AccountBlacklistStatus = {
  emailBlacklisted: boolean;
  emailReason?: string;
  emailSupportPhone?: string;
  blacklistedPlates: Array<{ licensePlate: string; reason: string; supportPhone: string }>;
}

function collectAccountPlates(
  bookings: BookingRecord[],
  passes: MonthlyPassRecord[],
  vehicles: VehicleRecord[],
) {
  return Array.from(new Set(
    [
      ...bookings.map((booking) => booking.licensePlate),
      ...passes.map((pass) => pass.licensePlate),
      ...vehicles.map((vehicle) => vehicle.licensePlate),
    ]
      .map((plate) => plate?.trim().toUpperCase())
      .filter((plate): plate is string => Boolean(plate)),
  ))
}

const normalizePlate = (plate: string) => {
  return (plate || '').trim().replace(/[^a-zA-Z0-9]/g, '').toUpperCase()
}

async function fetchAccountBlacklistStatus(
  email: string,
  plates: string[],
): Promise<AccountBlacklistStatus> {
  const [emailResult, ...plateResults] = await Promise.all([
    checkBlacklistIdentifiers({ email }),
    ...plates.map((licensePlate) => checkBlacklistIdentifiers({ licensePlate })),
  ])
  return {
    emailBlacklisted: emailResult.emailBlacklisted,
    emailReason: emailResult.emailDetails?.reason,
    emailSupportPhone: emailResult.emailDetails?.supportPhone,
    blacklistedPlates: plates.flatMap((licensePlate, index) => {
      const result = plateResults[index]
      if (!result?.licensePlateBlacklisted) return []
      return [{
        licensePlate,
        reason: result.licensePlateDetails?.reason || 'No specific reason was provided by parking staff.',
        supportPhone: result.licensePlateDetails?.supportPhone || SUPPORT_PHONE,
      }]
    }),
  }
}

function primaryBlacklistDetails(email: string, status: AccountBlacklistStatus): BlacklistDetails | null {
  if (status.emailBlacklisted) {
    return {
      identifierLabel: 'Email address',
      identifierValue: email,
      reason: status.emailReason || 'No specific reason was provided by parking staff.',
      supportPhone: status.emailSupportPhone || SUPPORT_PHONE,
    }
  }
  const plate = status.blacklistedPlates[0]
  return plate ? {
    identifierLabel: 'License plate',
    identifierValue: plate.licensePlate,
    reason: plate.reason,
    supportPhone: plate.supportPhone,
  } : null
}

const TEMP_PLATE_PATTERN = /^(?:[Tt][0-9]{2}|[Tt][Ee][Mm][Pp]|[Tt])[- ]?(?:[A-Za-z0-9.-]{4,12})$/

function isTemporaryPlate(value: string): boolean {
  return TEMP_PLATE_PATTERN.test((value ?? '').trim())
}

/**
 * CustomerDashboardPage — main account hub displaying server status, quick action portals,
 * active pass countdown timer, and tabbed historical record views (Bookings, Passes, Feedback, Settings).
 */
export default function CustomerDashboardPage() {
  const navigate = useNavigate()
  const location = useLocation()
  const [searchParams, setSearchParams] = useSearchParams()
  const tabParam = searchParams.get('tab') as 'bookings' | 'history' | 'passes' | 'vehicles' | 'feedback' | 'settings' | null
  const VALID_CUSTOMER_DASHBOARD_TABS = ['bookings', 'history', 'passes', 'vehicles', 'feedback', 'settings'] as const
  type CustomerDashboardTab = typeof VALID_CUSTOMER_DASHBOARD_TABS[number]
  const { isAuthenticated, customer, token } = useCustomerAuth()

  const [activeTab, setActiveTabState] = useState<CustomerDashboardTab>(() => {
    if (tabParam && VALID_CUSTOMER_DASHBOARD_TABS.includes(tabParam)) {
      return tabParam
    }
    try {
      const saved = localStorage.getItem('customer_dashboard_tab') as CustomerDashboardTab | null
      if (saved && VALID_CUSTOMER_DASHBOARD_TABS.includes(saved)) {
        return saved
      }
    } catch { }
    return 'bookings'
  })

  const setActiveTab = (tab: CustomerDashboardTab) => {
    setActiveTabState(tab)
    try {
      localStorage.setItem('customer_dashboard_tab', tab)
    } catch { }
    setSearchParams(prev => {
      const next = new URLSearchParams(prev)
      next.set('tab', tab)
      return next
    }, { replace: true })
  }

  useEffect(() => {
    if (tabParam && VALID_CUSTOMER_DASHBOARD_TABS.includes(tabParam) && tabParam !== activeTab) {
      setActiveTabState(tabParam)
      try {
        localStorage.setItem('customer_dashboard_tab', tabParam)
      } catch { }
    }
  }, [tabParam])

  const [bookings, setBookings] = useState<BookingRecord[]>([])
  const [overstayDebts, setOverstayDebts] = useState<OverstayDebtRecord[]>([])
  const [payingDebtId, setPayingDebtId] = useState<number | null>(null)
  const [passes, setPasses] = useState<MonthlyPassRecord[]>([])
  const [feedbacks, setFeedbacks] = useState<FeedbackRecord[]>([])
  const [vehicles, setVehicles] = useState<VehicleRecord[]>([])
  const [bookingTypeFilter, setBookingTypeFilter] = useState<string>('all')

  const sortedVehicles = useMemo(() => {
    return [...vehicles].sort((a, b) => {
      const dateA = a.createdAt ? new Date(a.createdAt).getTime() : 0
      const dateB = b.createdAt ? new Date(b.createdAt).getTime() : 0
      return dateB - dateA
    })
  }, [vehicles])

   const activeBookingsCount = useMemo(() => {
     return bookings.filter(b => ['confirmed', 'pending-approval', 'needs-review', 'active', 'occupied'].includes(b.status.toLowerCase())).length
   }, [bookings])

   const historyBookingsCount = useMemo(() => {
     return bookings.filter(b => !['confirmed', 'pending-approval', 'needs-review', 'active', 'occupied'].includes(b.status.toLowerCase())).length
   }, [bookings])

   const filteredBookings = bookings.filter((b) => {
     const isActive = ['confirmed', 'pending-approval', 'needs-review', 'active', 'occupied'].includes(b.status.toLowerCase())
     if (activeTab === 'bookings' && !isActive) return false
     if (activeTab === 'history' && isActive) return false

     if (bookingTypeFilter === 'all') return true
     if (bookingTypeFilter === 'walk_in') return b.bookingType === 'WALK_IN'
     if (bookingTypeFilter === 'monthly_pass') return b.bookingType === 'MONTHLY_PASS'
     if (bookingTypeFilter === 'online') {
       return !b.bookingType || b.bookingType === 'ACCOUNT_LINKED' || b.bookingType === 'GUEST'
     }
     return true
   }).sort((a, b) => new Date(b.targetTime).getTime() - new Date(a.targetTime).getTime())
  const { data: vehicleTypes, loading: vehicleTypesLoading } = useVehicleTypes()
  const [dbNotifications, setDbNotifications] = useState<CustomerNotification[]>([])
  const [previewFile, setPreviewFile] = useState<{ fileName: string, filePath: string, fileType: string } | null>(null)
  const [loading, setLoading] = useState(true)
  const [now, setNow] = useState(Date.now())
  const [blacklistStatus, setBlacklistStatus] = useState<AccountBlacklistStatus>(
    { emailBlacklisted: false, blacklistedPlates: [] },
  )
  const [bookingRestriction, setBookingRestriction] = useState<BlacklistDetails | null>(null)
  const [checkingBookingRestriction, setCheckingBookingRestriction] = useState(false)

  useEffect(() => {
    const timer = window.setInterval(() => setNow(Date.now()), 60_000)
    return () => window.clearInterval(timer)
  }, [])

  // Profile Settings & Password form state
  const [profileForm, setProfileForm] = useState({
    name: customer?.name || '',
    email: customer?.email || '',
    identityCard: customer?.identityCard || '',
    address: customer?.address || '',
  })
  const [passwordForm, setPasswordForm] = useState({
    oldPassword: '',
    newPassword: '',
    confirmPassword: '',
  })
  const [savingProfile, setSavingProfile] = useState(false)
  const [savingPassword, setSavingPassword] = useState(false)
  const [toast, setToast] = useState<{ type: 'success' | 'danger' | 'warning'; message: string } | null>(null)

  // Email change OTP state
  const [changeEmailOtp, setChangeEmailOtp] = useState('')
  const [changeEmailOtpSent, setChangeEmailOtpSent] = useState(false)
  const [sendingChangeEmailOtp, setSendingChangeEmailOtp] = useState(false)
  const [changeEmailOtpTimer, setChangeEmailOtpTimer] = useState(0)
  const [changeEmailOtpSuccessMsg, setChangeEmailOtpSuccessMsg] = useState('')
  const [changeEmailOtpErr, setChangeEmailOtpErr] = useState('')

  // Countdown timer for email change OTP
  useEffect(() => {
    if (changeEmailOtpTimer > 0) {
      const timer = setTimeout(() => setChangeEmailOtpTimer(changeEmailOtpTimer - 1), 1000)
      return () => clearTimeout(timer)
    }
  }, [changeEmailOtpTimer])

  useEffect(() => {
    if (toast) {
      const timer = window.setTimeout(() => setToast(null), 3500)
      return () => window.clearTimeout(timer)
    }
  }, [toast])

  useEffect(() => {
    const paymentResult = searchParams.get('overstayPayment')
    if (!paymentResult) return
    setToast(paymentResult === 'success'
      ? { type: 'success', message: 'Outstanding parking fee paid successfully. Any financial restriction has been lifted.' }
      : { type: 'danger', message: 'VNPay payment was not completed. The outstanding fee remains payable.' })
    navigate('/customer/dashboard', { replace: true })
  }, [navigate, searchParams])

  const payOverstayDebt = async (debtId: number) => {
    setPayingDebtId(debtId)
    try {
      const response = await fetch(apiUrl('/api/v1/overstay/pay'), {
        method: 'POST',
        headers: {
          'Authorization': `Bearer ${token || ''}`,
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({ debtId }),
      })
      const data = await response.json()
      if (response.status === 401) {
        clearCustomerAuth()
        navigate('/customer/login', { replace: true })
        return
      }
      if (!response.ok || !data.success || !data.paymentUrl) {
        throw new Error(data.message || 'Unable to start VNPay payment.')
      }
      window.location.assign(data.paymentUrl)
    } catch (error) {
      setToast({
        type: 'danger',
        message: error instanceof Error ? error.message : 'Unable to start VNPay payment.',
      })
      setPayingDebtId(null)
    }
  }

  // Per-field validation errors for the profile form
  const [profileErrors, setProfileErrors] = useState<Record<string, string>>({})

  // Vehicle management states
  const [showAddVehicleModal, setShowAddVehicleModal] = useState(false)
  const [showTransferReviewModal, setShowTransferReviewModal] = useState(false)
  const [transferReviewPlate, setTransferReviewPlate] = useState('')
  const [submittingVehicle, setSubmittingVehicle] = useState(false)
  const [deletingVehicleId, setDeletingVehicleId] = useState<number | null>(null)
  const [vehiclesAlert, setVehiclesAlert] = useState<{ type: 'success' | 'danger'; message: string } | null>(null)
  const [showEditVehicleModal, setShowEditVehicleModal] = useState(false)
  const [editingVehicle, setEditingVehicle] = useState<VehicleRecord | null>(null)
  const [disputeNotification, setDisputeNotification] = useState<CustomerNotification | null>(null)
  const [editVehicleForm, setEditVehicleForm] = useState({
    vehicleId: 0,
    licensePlate: '',
    model: '',
    color: '',
  })

  // "Use booking" QR modal state
  const [useBookingId, setUseBookingId] = useState<number | null>(null)
  const [useQr, setUseQr] = useState<{ qrText: string; ticketCode?: string } | null>(null)
  const [useQrLoading, setUseQrLoading] = useState(false)
  const [useQrError, setUseQrError] = useState('')
  const useQrCanvasRef = useRef<HTMLCanvasElement>(null)

  const loadUseQr = useCallback(async (bookingId: number) => {
    setUseQrLoading(true)
    setUseQrError('')
    try {
      const res = await fetch(apiUrl(`/api/v1/customer/auth/ticket-qr?bookingId=${bookingId}`), {
        headers: { Authorization: `Bearer ${token}` },
      })
      const json = await res.json()
      if (res.ok && json.success && json.qrText) {
        setUseQr(json)
      } else {
        setUseQrError(json?.message || 'Unable to load the QR code.')
      }
    } catch {
      setUseQrError('Unable to load the QR code. Please try again.')
    } finally {
      setUseQrLoading(false)
    }
  }, [token])

  const openUseBooking = useCallback((bookingId: number) => {
    setUseBookingId(bookingId)
    setUseQr(null)
    setUseQrError('')
    void loadUseQr(bookingId)
  }, [loadUseQr])
  if (typeof window !== 'undefined') (window as any).openUseBooking = openUseBooking

  const closeUseBooking = useCallback(() => {
    setUseBookingId(null)
    setUseQr(null)
    setUseQrError('')
  }, [])

  useEffect(() => {
    const canvas = useQrCanvasRef.current
    if (!canvas || !useQr?.qrText) return
    QRCode.toCanvas(canvas, useQr.qrText, {
      width: 280,
      margin: 2,
      color: { dark: '#0f172a', light: '#ffffff' },
      errorCorrectionLevel: 'M',
    }).catch(() => { })
  }, [useQr])

  useEffect(() => {
    if (location.state && typeof location.state === 'object' && 'message' in location.state) {
      setToast({ type: 'danger', message: String((location.state as any).message) })
      window.history.replaceState({}, document.title)
    }
  }, [location])

  const [modalError, setModalError] = useState<string | null>(null)
  const [tempDocFile, setTempDocFile] = useState<File | null>(null)
  const [registrationCardFile, setRegistrationCardFile] = useState<File | null>(null)
  const [requireOwnershipProof, setRequireOwnershipProof] = useState(false)
  const [addVehicleForm, setAddVehicleForm] = useState({
    licensePlate: '',
    vehicleTypeId: '',
    model: '',
    color: '',
    tempDocId: '',
  })

  const resetAddVehicleForm = () => {
    setAddVehicleForm({
      licensePlate: '',
      vehicleTypeId: '',
      model: '',
      color: '',
      tempDocId: '',
    })
    setTempDocFile(null)
    setRegistrationCardFile(null)
    setModalError(null)
    setRequireOwnershipProof(false)
    setShowAddVehicleModal(false)
  }

  const handleAddVehicleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    setModalError(null)
    const { licensePlate, vehicleTypeId, model, color } = addVehicleForm

    if (!vehicleTypeId) {
      setModalError("Please select a vehicle type first.")
      return
    }

    if (!licensePlate.trim()) {
      setModalError("License plate is required.")
      return
    }

    // Normalize using the same formatter/validator as the booking "Your Details" step.
    const normalizedPlate = formatLicensePlateInput(licensePlate, vehicleTypeId)
    const isTempPlate = isTemporaryPlate(normalizedPlate)
    const rule = getPlateRule(vehicleTypeId)

    if (!isTempPlate && !rule.pattern.test(normalizedPlate)) {
      setModalError(`Please enter a valid Vietnamese ${rule.label} license plate format (e.g., ${rule.example}) or a temporary plate (e.g., T51-123.45, TEMP-MATBIEN).`)
      return
    }

    if (!registrationCardFile) {
      setModalError("Vehicle registration card file is required.")
      return
    }

    if (isTempPlate && !tempDocFile) {
      setModalError("An attachment of your temporary registration document is required.")
      return
    }

    const formData = new FormData()
    formData.append('licensePlate', normalizedPlate)
    formData.append('vehicleTypeId', vehicleTypeId)
    formData.append('model', model)
    formData.append('color', color)
    if (tempDocFile) {
      formData.append('tempDocFile', tempDocFile)
    } else if (requireOwnershipProof && registrationCardFile) {
      formData.append('tempDocFile', registrationCardFile)
    }
    if (registrationCardFile) formData.append('registrationCardFile', registrationCardFile)

    setSubmittingVehicle(true)
    try {
      const res = await fetch(apiUrl('/api/v1/customer/auth/vehicles'), {
        method: 'POST',
        headers: {
          'Authorization': `Bearer ${token || ''}`,
        },
        body: formData,
      })
      if (res.status === 401) {
        clearCustomerAuth()
        return
      }
      let data;
      const text = await res.text();
      try {
        data = JSON.parse(text);
      } catch (e) {
        throw new Error(`Server error (${res.status}). Please check your input format.`);
      }

      if (res.ok && data.success) {
        if (data.approved === false) {
          setToast({ type: 'warning', message: 'Vehicle registered! Waiting for admin review.' })
          setTransferReviewPlate(normalizedPlate)
          setShowTransferReviewModal(true)
        } else {
          setToast({ type: 'success', message: 'Vehicle registered successfully!' })
        }
        resetAddVehicleForm()
        await fetchVehicles()
      } else {
        if (data.errorCode === 'OUTSTANDING_PARKING_FEE') {
          setModalError(data.message || 'Please settle your outstanding parking fee before registering a vehicle.')
        } else if (data.errorCode === 'OWNERSHIP_CONFLICT_PROOF_REQUIRED') {
          setRequireOwnershipProof(true)
          setModalError(data.message)
        } else if (data.errorCode === 'VERIFICATION_ALREADY_PENDING') {
          setShowAddVehicleModal(false)
          setToast({ type: 'warning', message: 'A verification request for this plate is already pending review.' })
          setTransferReviewPlate(normalizedPlate)
          setShowTransferReviewModal(true)
          resetAddVehicleForm()
        } else {
          throw new Error(data.message || 'Failed to register vehicle.')
        }
      }
    } catch (err) {
      setModalError(err instanceof Error ? err.message : 'Error registering vehicle.')
    } finally {
      setSubmittingVehicle(false)
    }
  }

  const handleDeleteVehicleClick = async (vehicleId: number) => {
    const v = vehicles.find(x => x.vehicleId === vehicleId)
    let msg = "Are you sure you want to remove this vehicle? This will unlink it from your account."
    if (v) {
      const origPlateNorm = normalizePlate(v.licensePlate)
      const hasPass = passes.some(p =>
        normalizePlate(p.licensePlate) === origPlateNorm &&
        ['ACTIVE', 'PENDING_PAYMENT', 'SUSPENDED', 'PENDING_APPROVAL'].includes(p.status.toUpperCase())
      )
      const hasBooking = bookings.some(b =>
        normalizePlate(b.licensePlate) === origPlateNorm &&
        ['ACTIVE', 'CONFIRMED', 'PENDING-APPROVAL', 'NEEDS-REVIEW'].includes(b.status.toUpperCase())
      )
      if (hasPass || hasBooking) {
        msg += `\n\n⚠️ WARNING:`
        if (hasPass) {
          msg += `\n- Any active, pending, or suspended monthly subscriptions associated with this vehicle (${v.licensePlate}) will be CANCELLED automatically to prevent abuse.`
        }
        if (hasBooking) {
          msg += `\n- Any active, confirmed, or pending bookings associated with this vehicle (${v.licensePlate}) will be CANCELLED automatically.`
        }
      }
    }
    if (!window.confirm(msg)) {
      return
    }
    setDeletingVehicleId(vehicleId)
    setToast(null)
    try {
      const res = await fetch(apiUrl(`/api/v1/customer/auth/vehicles?vehicleId=${vehicleId}`), {
        method: 'DELETE',
        headers: {
          'Authorization': `Bearer ${token || ''}`,
        },
      })
      if (res.status === 401) {
        clearCustomerAuth()
        return
      }
      let data;
      const text = await res.text();
      try {
        data = JSON.parse(text);
      } catch (e) {
        throw new Error(`Server error (${res.status}). Failed to parse error details.`);
      }

      if (res.ok && data.success) {
        setToast({ type: 'success', message: 'Vehicle removed successfully.' })
        await fetchVehicles()
        try {
          const headers = { 'Authorization': `Bearer ${token || ''}` }
          const resBook = await fetch(apiUrl('/api/v1/customer/auth/bookings'), { headers })
          if (resBook.ok) {
            const bData = await resBook.json()
            if (bData.success && bData.bookings) {
              setBookings(bData.bookings)
            }
          }
        } catch (e) {
          console.error("Failed to refetch bookings after deleting vehicle", e)
        }
      } else {
        throw new Error(data.message || 'Failed to remove vehicle.')
      }
    } catch (err) {
      setToast({
        type: 'danger',
        message: err instanceof Error ? err.message : 'Error removing vehicle.',
      })
    } finally {
      setDeletingVehicleId(null)
    }
  }

  const handleEditVehicleClick = (v: VehicleRecord) => {
    setEditingVehicle(v)
    setEditVehicleForm({
      vehicleId: v.vehicleId,
      licensePlate: v.licensePlate || '',
      model: v.model || '',
      color: v.color || '',
    })
    setModalError('')
    setShowEditVehicleModal(true)
  }

  const handleEditVehicleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()

    if (editingVehicle) {
      const origPlateNorm = normalizePlate(editingVehicle.licensePlate)
      const newPlateNorm = normalizePlate(editVehicleForm.licensePlate)
      if (origPlateNorm !== newPlateNorm) {
        const hasAssociatedPass = passes.some(p =>
          normalizePlate(p.licensePlate) === origPlateNorm &&
          ['ACTIVE', 'PENDING_PAYMENT', 'SUSPENDED', 'PENDING_APPROVAL'].includes(p.status.toUpperCase())
        )
        if (hasAssociatedPass) {
          const confirmMsg = `⚠️ WARNING: Changing the license plate of this vehicle will immediately CANCEL all associated active or pending monthly passes for vehicle ${editingVehicle.licensePlate}.\n\nAre you sure you want to proceed?`
          if (!window.confirm(confirmMsg)) {
            return
          }
        }
      }
    }

    setSubmittingVehicle(true)
    setModalError('')
    try {
      const res = await fetch(apiUrl('/api/v1/customer/auth/vehicles'), {
        method: 'PUT',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${token || ''}`,
        },
        body: JSON.stringify(editVehicleForm),
      })
      if (res.status === 401) {
        clearCustomerAuth()
        return
      }
      let data
      const text = await res.text()
      try {
        data = JSON.parse(text)
      } catch (err) {
        throw new Error(`Server returned code ${res.status}.`)
      }
      if (res.ok && data.success) {
        setVehiclesAlert({ type: 'success', message: 'Vehicle details updated successfully.' })
        setShowEditVehicleModal(false)
        if (data.approved === false) {
          setTransferReviewPlate(editVehicleForm.licensePlate)
          setShowTransferReviewModal(true)
        }
        await fetchVehicles()
      } else {
        if (data.errorCode === 'VERIFICATION_ALREADY_PENDING') {
          setShowEditVehicleModal(false)
          setToast({ type: 'warning', message: 'A verification request for this plate is already pending review.' })
          setTransferReviewPlate(editVehicleForm.licensePlate)
          setShowTransferReviewModal(true)
        } else {
          throw new Error(data.message || 'Failed to update vehicle details.')
        }
      }
    } catch (err) {
      setModalError(err instanceof Error ? err.message : 'Error updating vehicle.')
    } finally {
      setSubmittingVehicle(false)
    }
  }

  const fetchVehicles = async () => {
    try {
      const resVehicles = await fetch(apiUrl('/api/v1/customer/auth/vehicles'), {
        headers: {
          'Authorization': `Bearer ${token || ''}`,
        },
      })
      if (resVehicles.status === 401) {
        clearCustomerAuth()
        return
      }
      if (resVehicles.ok) {
        const vData = await resVehicles.json()
        if (vData.success && vData.vehicles) {
          setVehicles(vData.vehicles)
        }
      }
    } catch (err) {
      console.error("Failed to fetch vehicles", err)
    }
  }

  /* ── Profile field validators ─────────────────────────────── */

  const validateName = (v: string) => {
    if (!v.trim()) return 'Full name is required.'
    if (!/^[a-zA-ZÀ-ỹ\s]+$/.test(v.trim())) return 'Full name must contain only letters and spaces.'
    return ''
  }

  const validateEmail = (v: string) => {
    if (!v.trim()) return 'Email address is required.'
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(v.trim())) return 'Enter a valid email address.'
    return ''
  }

  const validateIdentityCard = (v: string) => {
    if (!v.trim()) return '' // optional
    if (!/^\d+$/.test(v.trim())) return 'Citizen ID / Passport must contain numbers only.'
    return ''
  }

  const validateAddress = (v: string) => {
    if (!v.trim()) return '' // optional
    if (!/^[\w\s,À-ỹ]+$/.test(v.trim())) return 'Address may only contain letters, numbers, spaces, and commas.'
    return ''
  }

  useEffect(() => {
    if (customer) {
      setProfileForm({
        name: customer.name || '',
        email: customer.email || '',
        identityCard: customer.identityCard || '',
        address: customer.address || '',
      })
    }
  }, [customer])

  // Send OTP for email change
  const handleSendChangeEmailOtp = async () => {
    setProfileErrors({})
    setChangeEmailOtpSuccessMsg('')
    setChangeEmailOtpErr('')
    setToast(null)

    const emailErr = validateEmail(profileForm.email)
    if (emailErr) {
      setProfileErrors({ email: emailErr })
      return
    }

    if (profileForm.email.trim().toLowerCase() === customer?.email?.trim().toLowerCase()) {
      setProfileErrors({ email: 'Please enter a different email address.' })
      return
    }

    setSendingChangeEmailOtp(true)
    try {
      const res = await fetch(apiUrl('/api/v1/customer/auth/send-change-email-otp'), {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${token || ''}`,
        },
        body: JSON.stringify({ email: profileForm.email.trim().toLowerCase() }),
      })
      const data = await res.json()
      if (res.ok && data.success) {
        setChangeEmailOtpSent(true)
        setChangeEmailOtpSuccessMsg('Verification code sent to your new email.')
        setChangeEmailOtpTimer(60)
      } else {
        setToast({ type: 'danger', message: data.message || 'Failed to send verification code.' })
      }
    } catch {
      setToast({ type: 'danger', message: 'Failed to send verification code. Check server connection.' })
    } finally {
      setSendingChangeEmailOtp(false)
    }
  }

  const handleSaveProfile = async (e: React.FormEvent) => {
    e.preventDefault()
    setToast(null)
    setProfileErrors({})
    setChangeEmailOtpErr('')

    const errors: Record<string, string> = {}
    const nameErr = validateName(profileForm.name)
    const emailErr = validateEmail(profileForm.email)
    const idErr = validateIdentityCard(profileForm.identityCard)
    const addrErr = validateAddress(profileForm.address)

    if (nameErr) errors.name = nameErr
    if (emailErr) errors.email = emailErr
    if (idErr) errors.identityCard = idErr
    if (addrErr) errors.address = addrErr

    if (Object.keys(errors).length > 0) {
      setProfileErrors(errors)
      return
    }

    const emailChanged = profileForm.email.trim().toLowerCase() !== customer?.email?.trim().toLowerCase()
    if (emailChanged) {
      if (!changeEmailOtpSent) {
        setToast({ type: 'danger', message: 'Please request a verification code and verify your new email first.' })
        return
      }
      if (!changeEmailOtp.trim()) {
        setChangeEmailOtpErr('Verification code is required.')
        return
      }
    }

    setSavingProfile(true)
    try {
      const res = await fetch(apiUrl('/api/v1/customer/auth/profile'), {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${token || ''}`,
        },
        body: JSON.stringify({
          ...profileForm,
          otp: changeEmailOtp.trim()
        }),
      })
      if (res.status === 401) {
        clearCustomerAuth()
        return
      }
      const data = await res.json()
      if (res.ok && data.success && data.customer) {
        setToast({ type: 'success', message: 'Profile information updated successfully!' })
        updateCustomerProfile(data.customer)
      } else {
        throw new Error(data.message || 'Failed to update profile information.')
      }
    } catch (err) {
      setToast({
        type: 'danger',
        message: err instanceof Error ? err.message : 'Error updating profile.',
      })
    } finally {
      setSavingProfile(false)
    }
  }

  const handleChangePassword = async (e: React.FormEvent) => {
    e.preventDefault()
    setToast(null)
    const { oldPassword, newPassword, confirmPassword } = passwordForm
    if (!oldPassword || !newPassword || !confirmPassword) {
      setToast({ type: 'danger', message: 'Please fill out all password fields.' })
      return
    }
    if (newPassword !== confirmPassword) {
      setToast({ type: 'danger', message: 'New password and confirm password do not match.' })
      return
    }
    if (newPassword.length < 6) {
      setToast({ type: 'danger', message: 'New password must be at least 6 characters.' })
      return
    }
    setSavingPassword(true)
    try {
      const res = await fetch(apiUrl('/api/v1/customer/auth/password'), {
        method: 'PUT',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${token || ''}`,
        },
        body: JSON.stringify({ oldPassword, newPassword, confirmPassword }),
      })
      if (res.status === 401) {
        clearCustomerAuth()
        return
      }
      const data = await res.json()
      if (res.ok && data.success) {
        setToast({ type: 'success', message: 'Your password has been changed successfully!' })
        setPasswordForm({ oldPassword: '', newPassword: '', confirmPassword: '' })
      } else {
        throw new Error(data.message || 'Failed to change password.')
      }
    } catch (err) {
      setToast({
        type: 'danger',
        message: err instanceof Error ? err.message : 'Error changing password.',
      })
    } finally {
      setSavingPassword(false)
    }
  }

  // Validate session integrity on initialization
  useEffect(() => {
    if (!isAuthenticated || !customer) {
      navigate('/customer/login', { replace: true, state: { from: location.pathname + location.search } })
    }
  }, [isAuthenticated, customer, navigate, location.pathname, location.search])

  // Fetch account-associated bookings and active monthly subscriptions
  useEffect(() => {
    if (!customer) return
    let isMounted = true

    async function loadData(isInitial = false) {
      if (isInitial) {
        setLoading(true)
      }
      try {
        const headers = {
          'Authorization': `Bearer ${token || ''}`,
        }

        // Fetch bookings through the authenticated customer endpoint. It also
        // includes legacy bookings whose customer_id is null but contact details match.
        const resBook = await fetch(apiUrl('/api/v1/customer/auth/bookings'), { headers })
        if (resBook.status === 401) {
          clearCustomerAuth()
          if (isMounted) navigate('/customer/login', { replace: true, state: { from: location.pathname + location.search } })
          return
        }
        if (resBook.ok) {
          const data = await resBook.json()
          if (data.success && data.bookings) {
            if (isMounted) setBookings(data.bookings)
          }
        }

        const resDebts = await fetch(apiUrl('/api/v1/overstay/debts'), { headers })
        if (resDebts.status === 401) {
          clearCustomerAuth()
          return
        }
        if (resDebts.ok) {
          const debtData = await resDebts.json()
          if (debtData.success && Array.isArray(debtData.debts)) {
            if (isMounted) setOverstayDebts(debtData.debts)
          }
        }

        // Fetch user monthly pass list
        const resPass = await fetch(apiUrl('/api/v1/monthly-pass/my-passes'), { headers })
        if (resPass.status === 401) {
          clearCustomerAuth()
          return
        }
        if (resPass.ok) {
          const pData = await resPass.json()
          if (pData.success && pData.passes) {
            if (isMounted) setPasses(pData.passes)
          }
        }

        // Fetch customer feedback history
        const resFeedback = await fetch(apiUrl('/api/feedback'), { headers })
        if (resFeedback.status === 401) {
          clearCustomerAuth()
          return
        }
        if (resFeedback.ok) {
          const fData = await resFeedback.json()
          if (Array.isArray(fData)) {
            if (isMounted) setFeedbacks(fData)
          }
        }

        // Fetch user vehicles list
        const resVehicles = await fetch(apiUrl('/api/v1/customer/auth/vehicles'), { headers })
        if (resVehicles.status === 401) {
          clearCustomerAuth()
          return
        }
        if (resVehicles.ok) {
          const vData = await resVehicles.json()
          if (vData.success && vData.vehicles) {
            if (isMounted) setVehicles(vData.vehicles)
          }
        }

        const resNotifications = await fetch(apiUrl('/api/v1/customer/auth/notifications'), { headers })
        if (resNotifications.ok) {
          const nData = await resNotifications.json()
          if (nData.success && nData.notifications) {
            if (isMounted) {
              setDbNotifications(nData.notifications)
              const dispute = nData.notifications.find((n: any) => n.isOriginalOwnerNotice)
              if (dispute) {
                const storageKey = `has_shown_dispute_${dispute.id}`
                if (!sessionStorage.getItem(storageKey)) {
                  setDisputeNotification(dispute)
                  sessionStorage.setItem(storageKey, 'true')
                }
              }
            }
          }
        }
      } catch {
        // Silently preserve fallback arrays on network glitch
      } finally {
        if (isMounted && isInitial) {
          setLoading(false)
        }
      }
    }

    void loadData(true)
    const timer = setInterval(() => {
      void loadData(false)
    }, 5000)

    return () => {
      isMounted = false
      clearInterval(timer)
    }
  }, [customer, token, navigate])

  useEffect(() => {
    if (!customer) return
    const plates = collectAccountPlates(bookings, passes, vehicles)
    let active = true

    async function loadBlacklistStatus() {
      try {
        const status = await fetchAccountBlacklistStatus(customer!.email, plates)
        if (!active) return
        setBlacklistStatus(status)
      } catch {
        if (active) setBlacklistStatus({ emailBlacklisted: false, blacklistedPlates: [] })
      }
    }

    void loadBlacklistStatus()
    return () => { active = false }
  }, [customer, bookings, passes, vehicles])

  const handleBookParking = useCallback(async () => {
    if (!customer || checkingBookingRestriction) return
    setCheckingBookingRestriction(true)
    try {
      const status = await fetchAccountBlacklistStatus(
        customer.email,
        collectAccountPlates(bookings, passes, vehicles),
      )
      setBlacklistStatus(status)
      const details = primaryBlacklistDetails(customer.email, status)
      if (details) {
        setBookingRestriction(details)
        return
      }
      navigate('/customer/member-book')
    } catch {
      // The booking API performs the authoritative blacklist check again.
      navigate('/customer/member-book')
    } finally {
      setCheckingBookingRestriction(false)
    }
  }, [bookings, checkingBookingRestriction, customer, navigate, passes, vehicles])

  if (!customer) return null

  // Determine active pass with the latest expiration date
  const activePasses = passes.filter(p => p.status.toUpperCase() === 'ACTIVE')
  const primaryPass = activePasses.length > 0 ? activePasses[0] : null

  // Compute remaining countdown days for active monthly pass
  let daysRemaining = 0
  if (primaryPass && primaryPass.endDate) {
    const diff = new Date(primaryPass.endDate).getTime() - Date.now()
    daysRemaining = Math.max(0, Math.ceil(diff / (1000 * 3600 * 24)))
  }

  const notifications: CustomerNotification[] = []
  if (blacklistStatus.emailBlacklisted) {
    notifications.push({
      id: `blacklist-email-${customer.email.toLowerCase()}`,
      type: 'danger',
      title: 'Email address blacklisted',
      message: `Your email address ${customer.email} is currently blacklisted. Please contact parking staff for assistance.`,
      blacklistDetails: {
        identifierLabel: 'Email address',
        identifierValue: customer.email,
        reason: blacklistStatus.emailReason || 'No specific reason was provided by parking staff.',
        supportPhone: blacklistStatus.emailSupportPhone || SUPPORT_PHONE,
      },
    })
  }
  blacklistStatus.blacklistedPlates.forEach(({ licensePlate, reason, supportPhone }) => {
    notifications.push({
      id: `blacklist-plate-${licensePlate.replace(/[^A-Z0-9]/g, '')}`,
      type: 'danger',
      title: 'License plate blacklisted',
      message: `Your license plate ${licensePlate} is currently blacklisted. Please contact parking staff for assistance.`,
      blacklistDetails: {
        identifierLabel: 'License plate',
        identifierValue: licensePlate,
        reason,
        supportPhone,
      },
    })
  })

  bookings.forEach(booking => {
    const status = booking.status?.trim().toLowerCase()
    const arrival = new Date(booking.targetTime).getTime()
    const timeUntilArrival = arrival - now
    if (status === 'active' && timeUntilArrival > 0 && timeUntilArrival <= 2 * 60 * 60 * 1000) {
      const totalMinutes = Math.max(1, Math.ceil(timeUntilArrival / 60_000))
      const hours = Math.floor(totalMinutes / 60)
      const minutes = totalMinutes % 60
      const remaining = [
        hours ? `${hours} hour${hours === 1 ? '' : 's'}` : '',
        minutes ? `${minutes} minute${minutes === 1 ? '' : 's'}` : '',
      ].filter(Boolean).join(' ')
      notifications.push({
        id: `checkin-reminder-${booking.bookingId}-${new Date(booking.targetTime).toISOString()}`,
        type: 'warning',
        title: 'Check-in reminder',
        message: `Booking #${booking.bookingId} for ${booking.licensePlate} starts in ${remaining}.`,
        link: '/customer/dashboard?tab=bookings',
      })
    }

    const createdAt = booking.createdAt ? new Date(booking.createdAt).getTime() : Number.NaN
    if (Number.isFinite(createdAt) && now - createdAt >= 0 && now - createdAt <= 7 * 24 * 60 * 60 * 1000) {
      notifications.push({
        id: `booking-confirmed-${booking.bookingId}`,
        type: 'success',
        title: 'Booking confirmed',
        message: `Booking #${booking.bookingId} for ${booking.licensePlate} was booked successfully.`,
        link: '/customer/dashboard?tab=bookings',
      })
    }
  })

  notifications.push(...dbNotifications)

  const getStatusBadge = (status: string) => {
    const s = status.toUpperCase()
    if (s === 'ACTIVE' || s === 'COMPLETED' || s === 'CHECKED_IN') {
      return `${styles.badge} ${styles.badgeActive}`
    }
    if (s === 'CANCELLED' || s === 'INACTIVE') {
      return `${styles.badge} ${styles.badgeInactive}`
    }
    return `${styles.badge} ${styles.badgePending}`
  }

  return (
    <div className={styles.dashboardContainer}>
      <NavBar notifications={notifications} />
      {bookingRestriction && (
        <BlacklistDetailsModal
          details={bookingRestriction}
          onClose={() => setBookingRestriction(null)}
        />
      )}

      <header className={styles.dashboardHeader}>
        <div className="container">
          <div className={styles.heroContent}>
            <div className="d-flex align-items-center gap-4">
              <div className={styles.avatar}>
                {customer.name.charAt(0).toUpperCase()}
              </div>
              <div className={styles.userMeta}>
                <h1>Welcome, {customer.name}!</h1>
                <p>
                  <span><i className="bi bi-envelope me-1"></i> {customer.email}</span>
                </p>
              </div>
            </div>
          </div>
        </div>
      </header>

      <main className="container">
        <section className={styles.gridSection}>
          {primaryPass ? (
            <div className={styles.countdownBox}>
              <div className={styles.countdownText}>
                <h4><i className="bi bi-shield-check me-2"></i> Active Monthly Pass: {formatPlanName(primaryPass.planName, primaryPass.vehicleType)}</h4>
                <p>Vehicle: <strong>{primaryPass.licensePlate}</strong> — Expires on {primaryPass.endDate.split(' ')[0]}</p>
              </div>
              <div className={styles.timerTag}>
                {daysRemaining} {daysRemaining === 1 ? 'Day' : 'Days'} Left
              </div>
            </div>
          ) : (
            <div className={styles.countdownBox}>
              <div className={styles.countdownText}>
                <h4 className="fw-bold text-dark"><i className="bi bi-info-circle me-2 text-warning"></i> No Active Monthly Pass</h4>
                <p className="text-secondary mb-0">Upgrade to a monthly subscription to park faster and save on daily parking fees.</p>
              </div>
              <Link to="/customer/my-passes#plans" className="btn btn-teal fw-bold px-4 py-2 rounded-3 text-white" style={{ background: 'var(--sp-primary)' }}>
                View Plans
              </Link>
            </div>
          )}

          <div className={styles.statsRow}>
            <div className={styles.statCard}>
              <div className={styles.statInfo}>
                <h3>Total Bookings</h3>
                <p>{bookings.length}</p>
              </div>
              <div className={`${styles.statIcon} ${styles.iconPurple}`}>
                <i className="bi bi-calendar-check"></i>
              </div>
            </div>

            <div className={styles.statCard}>
              <div className={styles.statInfo}>
                <h3>Active Passes</h3>
                <p>{activePasses.length}</p>
              </div>
              <div className={`${styles.statIcon} ${styles.iconGreen}`}>
                <i className="bi bi-upc-scan"></i>
              </div>
            </div>

            <div className={styles.statCard}>
              <div className={styles.statInfo}>
                <h3>Outstanding Fees</h3>
                <p>{overstayDebts.length}</p>
              </div>
              <div className={`${styles.statIcon} ${styles.iconOrange}`}>
                <i className="bi bi-receipt-cutoff"></i>
              </div>
            </div>
          </div>
        </section>

        {overstayDebts.length > 0 && (
          <section className="mb-4" aria-labelledby="outstanding-fees-heading">
            <div className="card border-warning shadow-sm overflow-hidden">
              <div className="card-header bg-warning bg-opacity-10 border-warning d-flex align-items-center gap-2 py-3">
                <i className="bi bi-exclamation-triangle-fill text-warning fs-5" />
                <div>
                  <h2 id="outstanding-fees-heading" className="h5 fw-bold mb-0">Outstanding parking fees</h2>
                  <div className="small text-muted">Pay before the deadline to avoid or lift a financial booking restriction.</div>
                </div>
              </div>
              <div className="table-responsive">
                <table className="table align-middle mb-0">
                  <thead className="table-light">
                    <tr>
                      <th>Debt</th>
                      <th>Booking</th>
                      <th>Amount</th>
                      <th>Deadline</th>
                      <th>Status</th>
                      <th className="text-end">Action</th>
                    </tr>
                  </thead>
                  <tbody>
                    {overstayDebts.map((debt) => {
                      const overdue = new Date(debt.dueAt).getTime() < now
                      return (
                        <tr key={debt.debtId}>
                          <td className="fw-bold">#{debt.debtId}</td>
                          <td>#{debt.bookingId}</td>
                           <td className="fw-bold text-danger">
                             {Number(debt.amount).toLocaleString('vi-VN')} VND
                             {Number(debt.amount) === 10000 && (
                               <span className="d-block text-warning small fw-normal" style={{ fontSize: '0.7rem', marginTop: '2px' }}>
                                 <i className="bi bi-info-circle me-1"></i> Minimum fee is 10,000 VND
                               </span>
                             )}
                           </td>
                          <td>
                            {new Date(debt.dueAt).toLocaleString('vi-VN')}
                          </td>
                          <td>
                            <span className={`badge ${debt.status === 'BLACKLISTED' ? 'bg-danger' : overdue ? 'bg-warning text-dark' : 'bg-info text-dark'}`}>
                              {debt.status === 'BLACKLISTED' ? 'Restricted' : overdue ? 'Overdue' : 'Pending'}
                            </span>
                          </td>
                          <td className="text-end">
                            <button
                              type="button"
                              className="btn btn-primary btn-sm fw-semibold"
                              disabled={!debt.payable || payingDebtId !== null}
                              onClick={() => void payOverstayDebt(debt.debtId)}
                            >
                              {payingDebtId === debt.debtId
                                ? <><span className="spinner-border spinner-border-sm me-1" />Redirecting…</>
                                : <><i className="bi bi-credit-card me-1" />Pay now (VNPay)</>}
                            </button>
                          </td>
                        </tr>
                      )
                    })}
                  </tbody>
                </table>
              </div>
            </div>
          </section>
        )}

        <section aria-labelledby="quick-actions-heading">
          <h2 id="quick-actions-heading" className={styles.sectionTitle}>
            <i aria-hidden="true" className="bi bi-grid-fill text-primary"></i>
            Quick Actions
          </h2>
          <div className={styles.quickActionsGrid}>
            <Link
              to="/customer/member-book"
              className={styles.actionBtn}
              aria-busy={checkingBookingRestriction}
              onClick={(event) => {
                event.preventDefault()
                void handleBookParking()
              }}
            >
              <div className={styles.actionIcon}><i aria-hidden="true" className="bi bi-car-front-fill"></i></div>
              <div className={styles.actionText}>
                <h4>Book Parking Slot</h4>
                <p>{checkingBookingRestriction
                  ? 'Checking account eligibility…'
                  : 'Reserve a space with auto-filled details and automatic monthly-pass coverage.'}</p>
              </div>
            </Link>

            <Link to="/customer/my-passes#plans" className={styles.actionBtn}>
              <div className={styles.actionIcon}><i aria-hidden="true" className="bi bi-ticket-perforated-fill"></i></div>
              <div className={styles.actionText}>
                <h4>Monthly Passes</h4>
                <p>Purchase passes securely through VNPay.</p>
              </div>
            </Link>

            <Link to="/customer/track" className={styles.actionBtn}>
              <div className={styles.actionIcon}><i aria-hidden="true" className="bi bi-search"></i></div>
              <div className={styles.actionText}>
                <h4>Track Bookings</h4>
                <p>View ticket QR codes, departure estimates, and cancellation options.</p>
              </div>
            </Link>

            <Link to="/customer/my-bookings-passes" className={styles.actionBtn}>
              <div className={styles.actionIcon}><i aria-hidden="true" className="bi bi-journal-check"></i></div>
              <div className={styles.actionText}>
                <h4>My Bookings</h4>
                <p>Use an active booking or report an issue against any booking.</p>
              </div>
            </Link>

            <Link to="/customer/feedback" className={styles.actionBtn}>
              <div className={styles.actionIcon}><i aria-hidden="true" className="bi bi-chat-heart-fill"></i></div>
              <div className={styles.actionText}>
                <h4>Submit Feedback</h4>
                <p>Rate parking cleanliness, attendant service, and report bugs.</p>
              </div>
            </Link>
          </div>
        </section>

        <section className="mb-4">
          <div className={styles.tabbedCard}>
            <div className={styles.tabNav} role="tablist" aria-label="Customer account sections">
              <button
                id="dashboard-tab-bookings"
                type="button"
                role="tab"
                aria-selected={activeTab === 'bookings'}
                aria-controls="dashboard-tab-panel"
                className={`${styles.tabBtn} ${activeTab === 'bookings' ? styles.tabActive : ''}`}
                onClick={() => setActiveTab('bookings')}
              >
                <i className="bi bi-journal-check me-2"></i>
                My Bookings ({activeBookingsCount})
              </button>
              <button
                id="dashboard-tab-history"
                type="button"
                role="tab"
                aria-selected={activeTab === 'history'}
                aria-controls="dashboard-tab-panel"
                className={`${styles.tabBtn} ${activeTab === 'history' ? styles.tabActive : ''}`}
                onClick={() => setActiveTab('history')}
              >
                <i className="bi bi-clock-history me-2"></i>
                Parking History ({historyBookingsCount})
              </button>
              <button
                id="dashboard-tab-passes"
                type="button"
                role="tab"
                aria-selected={activeTab === 'passes'}
                aria-controls="dashboard-tab-panel"
                className={`${styles.tabBtn} ${activeTab === 'passes' ? styles.tabActive : ''}`}
                onClick={() => setActiveTab('passes')}
              >
                <i className="bi bi-card-heading me-2"></i>
                Monthly Subscriptions ({passes.length})
              </button>
              <button
                id="dashboard-tab-vehicles"
                type="button"
                role="tab"
                aria-selected={activeTab === 'vehicles'}
                aria-controls="dashboard-tab-panel"
                className={`${styles.tabBtn} ${activeTab === 'vehicles' ? styles.tabActive : ''}`}
                onClick={() => setActiveTab('vehicles')}
              >
                <i className="bi bi-car-front me-2"></i>
                My Vehicles ({vehicles.length})
              </button>
              <button
                id="dashboard-tab-feedback"
                type="button"
                role="tab"
                aria-selected={activeTab === 'feedback'}
                aria-controls="dashboard-tab-panel"
                className={`${styles.tabBtn} ${activeTab === 'feedback' ? styles.tabActive : ''}`}
                onClick={() => setActiveTab('feedback')}
              >
                <i className="bi bi-chat-left-text me-2"></i>
                Feedback History
              </button>
              <button
                id="dashboard-tab-settings"
                type="button"
                role="tab"
                aria-selected={activeTab === 'settings'}
                aria-controls="dashboard-tab-panel"
                className={`${styles.tabBtn} ${activeTab === 'settings' ? styles.tabActive : ''}`}
                onClick={() => setActiveTab('settings')}
              >
                <i className="bi bi-gear-fill me-2"></i>
                Profile Settings
              </button>
            </div>

            <div className={styles.tabContent}>
              <div
                key={loading ? 'loading' : activeTab}
                id="dashboard-tab-panel"
                className={styles.tabPanel}
                role="tabpanel"
                aria-labelledby={`dashboard-tab-${activeTab}`}
                tabIndex={0}
              >
                {loading ? (
                  <div className="text-center py-5">
                    <div className="spinner-border text-teal" style={{ color: 'var(--sp-primary)' }} role="status"></div>
                    <p className="text-muted mt-2 mb-0">Loading account data…</p>
                  </div>
                ) : (
                  <>
                    {(activeTab === 'bookings' || activeTab === 'history') && (
                      <>
                        <div className="mb-3 d-flex flex-wrap gap-2 justify-content-between align-items-center">
                          <h5 className="fw-bold m-0 text-dark" style={{ fontSize: '1.1rem' }}>
                            {activeTab === 'bookings' ? 'Parking Bookings Ledger' : 'Parking Session History'}
                          </h5>
                          <div className="d-flex gap-2 align-items-center">
                            <label htmlFor="dashboardBookingFilter" className="small fw-semibold text-muted mb-0">Filter Type:</label>
                            <select
                              id="dashboardBookingFilter"
                              className="form-select form-select-sm text-dark bg-white"
                              style={{ width: '170px', borderRadius: '8px', border: '1px solid #cbd5e1' }}
                              value={bookingTypeFilter}
                              onChange={(e) => setBookingTypeFilter(e.target.value)}
                            >
                              <option value="all">All Bookings</option>
                              <option value="online">Online Reservation</option>
                              <option value="walk_in">Walk-In</option>
                              <option value="monthly_pass">Monthly Pass</option>
                            </select>
                          </div>
                        </div>

                        {filteredBookings.length > 0 ? (
                          <table className={styles.dataTable}>
                            <thead>
                              <tr>
                                <th>Ticket ID</th>
                                <th>Slot Details</th>
                                <th>License Plate</th>
                                <th>Type</th>
                                <th>Booking Time</th>
                                <th>Payment</th>
                                <th>Status</th>
                              </tr>
                            </thead>
                            <tbody>
                              {filteredBookings.map((b) => (
                                <tr key={b.bookingId}>
                                  <td className="fw-bold text-dark">#{b.ticketId || b.bookingId}</td>
                                  <td>{b.slotCode} ({b.vehicleTypeName})</td>
                                  <td className="font-monospace text-warning">{b.licensePlate}</td>
                                  <td>
                                    <span className="badge bg-light text-dark border fw-medium" style={{ fontSize: '0.75rem' }}>
                                      {b.bookingType === 'WALK_IN' ? 'Walk-in' : b.bookingType === 'MONTHLY_PASS' ? 'Monthly Pass' : 'Online'}
                                    </span>
                                  </td>
                                  <td>{b.targetTime ? new Date(b.targetTime).toLocaleString() : 'N/A'}</td>
                                  <td>{formatPaymentMethodLabel(b.paymentMethod)}</td>
                                  <td><span className={getStatusBadge(b.status)}>{b.status}</span></td>
                                </tr>
                              ))}
                            </tbody>
                          </table>
                        ) : (bookings.filter(b => (activeTab === 'bookings' ? ['confirmed', 'pending-approval', 'needs-review', 'active', 'occupied'].includes(b.status.toLowerCase()) : !['confirmed', 'pending-approval', 'needs-review', 'active', 'occupied'].includes(b.status.toLowerCase()))).length > 0) ? (
                          <div className={styles.emptyState}>
                            <i className="bi bi-folder2-open"></i>
                            <p>No records matching the selected filter.</p>
                          </div>
                        ) : (
                          <div className={styles.emptyState}>
                            <i className="bi bi-folder2-open"></i>
                            <p>{activeTab === 'bookings' ? 'No active parking bookings linked to your account yet.' : 'No completed or historical parking logs found.'}</p>
                            {activeTab === 'bookings' && <Link to="/customer/member-book" className="btn btn-outline-primary mt-2">Make a Reservation</Link>}
                          </div>
                        )}
                      </>
                    )}

                    {activeTab === 'passes' && (
                      passes.length > 0 ? (
                        <table className={styles.dataTable}>
                          <thead>
                            <tr>
                              <th>Pass Code</th>
                              <th>Plan Name</th>
                              <th>License Plate</th>
                              <th>Validity Period</th>
                              <th>Paid Amount</th>
                              <th>Payment</th>
                              <th>Status</th>
                              <th className="text-end">Actions</th>
                            </tr>
                          </thead>
                          <tbody>
                            {passes.map((p) => (
                              <tr key={p.passId}>
                                <td className="fw-bold text-dark font-monospace">{p.passCode}</td>
                                <td>{formatPlanName(p.planName, p.vehicleType)}</td>
                                <td className="font-monospace text-warning">{p.licensePlate}</td>
                                <td>{p.startDate.split(' ')[0]} ➔ {p.endDate.split(' ')[0]}</td>
                                <td className="fw-bold text-success">{p.amountPaid.toLocaleString()} VND</td>
                                <td>{formatPaymentMethodLabel(p.paymentMethod, 'Online')}</td>
                                <td><span className={getStatusBadge(p.status)}>{p.status}</span></td>
                                <td className="text-end">
                                  {/* Link through to the full self-service portal for this pass */}
                                  <Link
                                    to="/customer/my-passes"
                                    className="btn btn-outline-primary btn-sm rounded-pill px-3"
                                    title="Pause, renew, change plate, or cancel this subscription"
                                  >
                                    <i aria-hidden="true" className="bi bi-sliders me-1" />
                                    Manage
                                  </Link>
                                </td>
                              </tr>
                            ))}
                          </tbody>
                        </table>
                      ) : (
                        <div className={styles.emptyState}>
                          <i className="bi bi-card-heading"></i>
                          <p>No monthly parking subscriptions active on your account.</p>
                          <Link to="/customer/my-passes" className="btn btn-outline-primary mt-2">Explore Monthly Plans</Link>
                        </div>
                      )
                    )}

                    {activeTab === 'vehicles' && (
                      <div className="vehicles-section">
                        <div className="d-flex justify-content-between align-items-center mb-3">
                          <h3 className={styles.sectionTitleSm}>
                            <i className="bi bi-car-front text-primary" /> My Registered Vehicles
                          </h3>
                          <button
                            className="btn btn-primary"
                            onClick={() => setShowAddVehicleModal(true)}
                          >
                            <i className="bi bi-plus-circle me-1" /> Add Vehicle
                          </button>
                        </div>

                        {vehiclesAlert && (
                          <div className={`alert alert-${vehiclesAlert.type} alert-dismissible fade show`} role="alert">
                            {vehiclesAlert.message}
                            <button type="button" className="btn-close" onClick={() => setVehiclesAlert(null)}></button>
                          </div>
                        )}

                        {vehicles.length > 0 ? (
                          <div className="table-responsive">
                            <table className={styles.dataTable}>
                              <thead>
                                <tr>
                                  <th>License Plate</th>
                                  <th>Vehicle Type</th>
                                  <th>Model</th>
                                  <th>Color</th>
                                  <th>Registration Card</th>
                                  <th>Registered On</th>
                                  <th className="text-end">Actions</th>
                                </tr>
                              </thead>
                              <tbody>
                                {sortedVehicles.map((v) => (
                                  <tr key={v.vehicleId}>
                                    <td className="fw-bold text-dark font-monospace">
                                      {v.licensePlate}
                                      {v.approved === false ? (
                                        <span className="badge ms-2 rounded-pill px-2.5 py-1 bg-warning text-dark" style={{ fontSize: '11px' }}>
                                          Under Review
                                        </span>
                                      ) : (() => {
                                        const notif = dbNotifications.find(n => n.licensePlate === v.licensePlate);
                                        if (!notif) return null;
                                        if (notif.status === 'resolved' || notif.status === 'approved') return null;
                                        const badgeClass = notif.status === 'rejected'
                                          ? 'bg-danger text-white'
                                          : 'bg-warning text-dark';
                                        const label = notif.status === 'rejected'
                                          ? 'Rejected'
                                          : 'Pending Approval';
                                        return (
                                          <span className={`badge ms-2 rounded-pill px-2.5 py-1 ${badgeClass}`} style={{ fontSize: '11px', textTransform: 'capitalize' }}>
                                            {label}
                                          </span>
                                        );
                                      })()}
                                    </td>
                                    <td>{v.vehicleTypeName}</td>
                                    <td>{v.model || '-'}</td>
                                    <td>{v.color || '-'}</td>
                                    <td>
                                      {v.registrationCard ? (
                                        <button
                                          type="button"
                                          onClick={() => setPreviewFile({
                                            fileName: v.registrationCard ? v.registrationCard.split('/').pop() || 'Registration Card' : 'Registration Card',
                                            filePath: apiUrl(v.registrationCard || ''),
                                            fileType: v.registrationCard?.toLowerCase().endsWith('.pdf') ? 'application/pdf' : 'image/jpeg'
                                          })}
                                          className="btn btn-sm btn-outline-secondary rounded-pill px-2.5 py-0.5"
                                          style={{ fontSize: '11px' }}
                                        >
                                          <i className={`bi ${v.registrationCard.toLowerCase().endsWith('.pdf') ? 'bi-file-earmark-pdf-fill text-danger' : 'bi-image'} me-1`}></i>View Card
                                        </button>
                                      ) : (
                                        <span className="text-muted small">—</span>
                                      )}
                                    </td>
                                    <td className="small text-muted text-nowrap">
                                      {v.createdAt ? new Date(v.createdAt).toLocaleDateString() : '—'}
                                    </td>
                                    <td className="text-end">
                                      <button
                                        className="btn btn-outline-primary btn-sm rounded-pill px-3 me-2"
                                        onClick={() => handleEditVehicleClick(v)}
                                        disabled={deletingVehicleId === v.vehicleId}
                                      >
                                        <i className="bi bi-pencil me-1"></i>Edit
                                      </button>
                                      <button
                                        className="btn btn-outline-danger btn-sm rounded-pill px-3"
                                        onClick={() => handleDeleteVehicleClick(v.vehicleId)}
                                        disabled={deletingVehicleId === v.vehicleId}
                                      >
                                        <i className="bi bi-trash me-1"></i>
                                        {deletingVehicleId === v.vehicleId ? 'Removing...' : 'Remove'}
                                      </button>
                                    </td>
                                  </tr>
                                ))}
                              </tbody>
                            </table>
                          </div>
                        ) : (
                          <div className={styles.emptyState}>
                            <i className="bi bi-car-front"></i>
                            <p>No vehicles registered to your account yet.</p>
                            <button
                              className="btn btn-primary mt-2"
                              onClick={() => setShowAddVehicleModal(true)}
                            >
                              Register a Vehicle
                            </button>
                          </div>
                        )}
                      </div>
                    )}

                    {activeTab === 'feedback' && (
                      <>
                        {feedbacks.length > 0 ? (
                          <div className="table-responsive">
                            <table className="table table-hover align-middle mb-0">
                              <thead className="table-light text-uppercase small text-secondary">
                                <tr>
                                  <th className="ps-3 py-3">#</th>
                                  <th className="py-3">Type</th>
                                  <th className="py-3">Content</th>
                                  <th className="py-3">Status</th>
                                  <th className="py-3">Submitted</th>
                                  <th className="pe-3 py-3">Response</th>
                                </tr>
                              </thead>
                              <tbody>
                                {feedbacks.map((fb) => {
                                  const statusLower = (fb.status || '').toLowerCase()
                                  const statusClass =
                                    statusLower === 'open'
                                      ? 'badge bg-warning bg-opacity-10 text-warning border border-warning border-opacity-25 rounded-pill px-3 py-1'
                                      : statusLower === 'processing'
                                        ? 'badge bg-info bg-opacity-10 text-info border border-info border-opacity-25 rounded-pill px-3 py-1'
                                        : statusLower === 'confirmed'
                                          ? 'badge bg-success bg-opacity-10 text-success border border-success border-opacity-25 rounded-pill px-3 py-1'
                                          : statusLower === 'rejected'
                                            ? 'badge bg-danger bg-opacity-10 text-danger border border-danger border-opacity-25 rounded-pill px-3 py-1'
                                            : 'badge bg-secondary bg-opacity-10 text-secondary border border-secondary border-opacity-25 rounded-pill px-3 py-1'
                                  return (
                                    <tr key={fb.feedbackId}>
                                      <td className="ps-3 fw-bold text-dark">{fb.feedbackId}</td>
                                      <td className="text-nowrap">
                                        <span className="badge bg-dark bg-opacity-10 text-dark border px-2 py-1">
                                          {fb.feedbackType}
                                        </span>
                                      </td>
                                      <td className="text-secondary" style={{ maxWidth: '280px' }}>
                                        <span className="d-inline-block text-truncate" style={{ maxWidth: '260px' }}>
                                          {fb.content}
                                        </span>
                                      </td>
                                      <td><span className={statusClass}>{fb.status}</span></td>
                                      <td className="small text-muted text-nowrap">
                                        {fb.createdAt ? fb.createdAt.split(' ')[0] : '-'}
                                      </td>
                                      <td className="pe-3 small text-muted" style={{ maxWidth: '180px' }}>
                                        {fb.staffNote ? (
                                          <span className="d-inline-block text-truncate" style={{ maxWidth: '160px' }}>
                                            {fb.staffNote}
                                          </span>
                                        ) : (
                                          <span className="text-muted">-</span>
                                        )}
                                      </td>
                                    </tr>
                                  )
                                })}
                              </tbody>
                            </table>
                          </div>
                        ) : (
                          <div className={styles.emptyState}>
                            <i className="bi bi-chat-left-text"></i>
                            <p>No feedback submitted yet.</p>
                            <Link to="/customer/feedback" className="btn btn-primary mt-2">Submit Feedback</Link>
                          </div>
                        )}
                      </>
                    )}

                    {activeTab === 'settings' && customer && (
                      <div className={styles.settingsForm}>
                        <h3 className={styles.sectionTitleSm}>
                          <i className="bi bi-person-lines-fill" style={{ color: 'var(--sp-primary)' }} />
                          Personal & Contact Details
                        </h3>
                        <p className={styles.sectionDescSm}>
                          Update your display name, contact email, and vehicle billing address.
                        </p>
                        <form onSubmit={handleSaveProfile}>
                          <div className="row g-3">
                            <div className="col-md-6">
                              <div className={styles.formGroup}>
                                <label htmlFor="profName">Full Name *</label>
                                <input
                                  id="profName"
                                  type="text"
                                  className={`${styles.inputDark} ${profileErrors.name ? styles.inputInvalid : ''}`}
                                  placeholder="Your Name"
                                  value={profileForm.name}
                                  onChange={(e) => { setProfileForm({ ...profileForm, name: e.target.value }); if (profileErrors.name) setProfileErrors(p => ({ ...p, name: '' })) }}
                                />
                                {profileErrors.name && <div className={styles.fieldError}>{profileErrors.name}</div>}
                              </div>
                            </div>
                            <div className="col-md-6">
                              <div className={styles.formGroup}>
                                <label htmlFor="profEmail">Email Address *</label>
                                <div className="d-flex gap-2">
                                  <input
                                    id="profEmail"
                                    type="email"
                                    className={`${styles.inputDark} ${profileErrors.email ? styles.inputInvalid : ''}`}
                                    placeholder="you@example.com"
                                    value={profileForm.email}
                                    onChange={(e) => {
                                      setProfileForm({ ...profileForm, email: e.target.value });
                                      if (profileErrors.email) setProfileErrors(p => ({ ...p, email: '' }));
                                      setChangeEmailOtpSent(false);
                                      setChangeEmailOtpSuccessMsg('');
                                      setChangeEmailOtpTimer(0);
                                    }}
                                    style={{ flex: 1 }}
                                  />
                                  {profileForm.email.trim().toLowerCase() !== customer?.email?.trim().toLowerCase() && (
                                    <button
                                      type="button"
                                      className="btn btn-outline-info"
                                      style={{
                                        borderColor: '#14b8a6',
                                        color: '#14b8a6',
                                        fontWeight: 600,
                                        minWidth: '110px',
                                      }}
                                      onClick={handleSendChangeEmailOtp}
                                      disabled={sendingChangeEmailOtp || changeEmailOtpTimer > 0}
                                    >
                                      {sendingChangeEmailOtp ? (
                                        <span className="spinner-border spinner-border-sm" role="status" aria-hidden="true"></span>
                                      ) : changeEmailOtpTimer > 0 ? (
                                        `Resend (${changeEmailOtpTimer}s)`
                                      ) : (
                                        'Send Code'
                                      )}
                                    </button>
                                  )}
                                </div>
                                {profileForm.email.trim().toLowerCase() !== customer?.email?.trim().toLowerCase() && (
                                  <div className="mt-1">
                                    <button
                                      type="button"
                                      className="btn btn-link btn-sm text-decoration-none p-0"
                                      style={{ color: '#ef4444', fontSize: '0.8rem', fontWeight: 500 }}
                                      onClick={() => {
                                        setProfileForm({ ...profileForm, email: customer.email });
                                        setChangeEmailOtpSent(false);
                                        setChangeEmailOtpSuccessMsg('');
                                        setChangeEmailOtpTimer(0);
                                      }}
                                    >
                                      <i className="bi bi-x-circle me-1"></i> Cancel Change
                                    </button>
                                  </div>
                                )}
                                {profileErrors.email && <div className={styles.fieldError}>{profileErrors.email}</div>}
                                {changeEmailOtpSuccessMsg && <div className="text-success small mt-1"><i aria-hidden="true" className="bi bi-check-circle-fill"></i> {changeEmailOtpSuccessMsg}</div>}
                              </div>
                            </div>

                            {profileForm.email.trim().toLowerCase() !== customer?.email?.trim().toLowerCase() && changeEmailOtpSent && (
                              <div className="col-md-6">
                                <div className={styles.formGroup}>
                                  <label htmlFor="changeEmailOtp">Verification Code (OTP)</label>
                                  <input
                                    id="changeEmailOtp"
                                    type="text"
                                    className={`${styles.inputDark} ${changeEmailOtpErr ? styles.inputInvalid : ''}`}
                                    placeholder="Enter 6-digit code"
                                    maxLength={6}
                                    value={changeEmailOtp}
                                    onChange={(e) => {
                                      setChangeEmailOtp(e.target.value);
                                      setChangeEmailOtpErr('');
                                    }}
                                  />
                                  {changeEmailOtpErr && <div className={styles.fieldError}>{changeEmailOtpErr}</div>}
                                </div>
                              </div>
                            )}
                            <div className="col-md-6">
                              <div className={styles.formGroup}>
                                <label htmlFor="profIdentity">Citizen ID / Passport</label>
                                <input
                                  id="profIdentity"
                                  type="text"
                                  className={`${styles.inputDark} ${profileErrors.identityCard ? styles.inputInvalid : ''}`}
                                  placeholder="Optional identification number"
                                  value={profileForm.identityCard}
                                  onChange={(e) => { setProfileForm({ ...profileForm, identityCard: e.target.value }); if (profileErrors.identityCard) setProfileErrors(p => ({ ...p, identityCard: '' })) }}
                                />
                                {profileErrors.identityCard && <div className={styles.fieldError}>{profileErrors.identityCard}</div>}
                              </div>
                            </div>
                            <div className="col-12">
                              <div className={styles.formGroup}>
                                <label htmlFor="profAddress">Billing & Contact Address</label>
                                <input
                                  id="profAddress"
                                  type="text"
                                  className={`${styles.inputDark} ${profileErrors.address ? styles.inputInvalid : ''}`}
                                  placeholder="Street address, city, district"
                                  value={profileForm.address}
                                  onChange={(e) => { setProfileForm({ ...profileForm, address: e.target.value }); if (profileErrors.address) setProfileErrors(p => ({ ...p, address: '' })) }}
                                />
                                {profileErrors.address && <div className={styles.fieldError}>{profileErrors.address}</div>}
                              </div>
                            </div>
                          </div>
                          <div className="mt-2">
                            <button type="submit" className={styles.btnSave} disabled={savingProfile}>
                              <i className="bi bi-floppy-fill me-1" />
                              {savingProfile ? 'Saving Changes...' : 'Save Profile Details'}
                            </button>
                          </div>
                        </form>

                        <div className={styles.divider} />

                        {/* Section 3: Password change */}
                        <h3 className={styles.sectionTitleSm}>
                          <i className="bi bi-key-fill text-warning" />
                          Change Account Password
                        </h3>
                        <p className={styles.sectionDescSm}>
                          To update your login credentials, provide your current password followed by your new password.
                        </p>
                        <form onSubmit={handleChangePassword}>
                          <div className="row g-3">
                            <div className="col-md-4">
                              <div className={styles.formGroup}>
                                <label htmlFor="oldPass">Current Password</label>
                                <input
                                  id="oldPass"
                                  type="password"
                                  autoComplete="current-password"
                                  className={styles.inputDark}
                                  placeholder="Current password"
                                  value={passwordForm.oldPassword}
                                  onChange={(e) => setPasswordForm({ ...passwordForm, oldPassword: e.target.value })}
                                />
                              </div>
                            </div>
                            <div className="col-md-4">
                              <div className={styles.formGroup}>
                                <label htmlFor="newPass">New Password</label>
                                <input
                                  id="newPass"
                                  type="password"
                                  autoComplete="new-password"
                                  className={styles.inputDark}
                                  placeholder="At least 6 characters"
                                  value={passwordForm.newPassword}
                                  onChange={(e) => setPasswordForm({ ...passwordForm, newPassword: e.target.value })}
                                />
                              </div>
                            </div>
                            <div className="col-md-4">
                              <div className={styles.formGroup}>
                                <label htmlFor="confirmPass">Confirm New Password</label>
                                <input
                                  id="confirmPass"
                                  type="password"
                                  autoComplete="new-password"
                                  className={styles.inputDark}
                                  placeholder="Repeat new password"
                                  value={passwordForm.confirmPassword}
                                  onChange={(e) => setPasswordForm({ ...passwordForm, confirmPassword: e.target.value })}
                                />
                              </div>
                            </div>
                          </div>
                          <div className="mt-2">
                            <button type="submit" className={styles.btnPassword} disabled={savingPassword}>
                              <i className="bi bi-check2-circle me-1" />
                              {savingPassword ? 'Updating Password...' : 'Change Password'}
                            </button>
                          </div>
                        </form>
                      </div>
                    )}
                  </>
                )}
              </div>
            </div>
          </div>
        </section>
      </main>

      {/* Add Vehicle Modal */}
      {showAddVehicleModal && (
        <div
          className="modal fade show d-block"
          tabIndex={-1}
          role="dialog"
          style={{ backgroundColor: 'rgba(0,0,0,0.55)', zIndex: 1055 }}
        >
          <div className="modal-dialog modal-dialog-centered">
            <div className="modal-content text-dark">
              <div className="modal-header">
                <h5 className="modal-title fw-bold">
                  <i className="bi bi-car-front me-2" />
                  Register New Vehicle
                </h5>
                <button type="button" className="btn-close" onClick={() => setShowAddVehicleModal(false)} aria-label="Close" />
              </div>
              <form onSubmit={handleAddVehicleSubmit}>
                <div className="modal-body">
                  {modalError && (
                    <div className="alert alert-danger p-2 mb-3 small">
                      {modalError}
                    </div>
                  )}
                  <div className="mb-3">
                    <label className="form-label">Vehicle Type <span className="text-danger">*</span></label>
                    <select
                      className="form-select"
                      value={addVehicleForm.vehicleTypeId}
                      onChange={(e) => setAddVehicleForm({ ...addVehicleForm, vehicleTypeId: e.target.value })}
                      required
                    >
                      <option value="">Select a type...</option>
                      {vehicleTypes?.map(vt => (
                        <option key={vt.typeId} value={vt.typeId}>
                          {vt.typeName}
                        </option>
                      ))}
                    </select>
                  </div>
                  <div className="mb-3">
                    <label className="form-label">License Plate <span className="text-danger">*</span></label>
                    <input
                      type="text"
                      className="form-control"
                      placeholder={
                        addVehicleForm.vehicleTypeId === '1'
                          ? "e.g. 59-C1 12345"
                          : addVehicleForm.vehicleTypeId === '2'
                            ? "e.g. 29A-123.45"
                            : addVehicleForm.vehicleTypeId === '3'
                              ? "e.g. 29A-123.45"
                              : "e.g. 29A-123.45"
                      }
                      value={addVehicleForm.licensePlate}
                      onChange={(e) => {
                        const formatted = formatLicensePlateInput(e.target.value, addVehicleForm.vehicleTypeId);
                        setAddVehicleForm({ ...addVehicleForm, licensePlate: formatted });
                        setRequireOwnershipProof(false);
                      }}
                      required
                    />
                    <div className="form-text text-muted small mt-1">
                      Must match a valid Vietnamese license plate format:
                      <ul className="ps-3 mb-0 mt-1">
                        <li><strong>Motorbike:</strong> e.g., 59-C1 123.45 or 59-AA 123.45</li>
                        <li><strong>Sedan:</strong> e.g., 29A-123.45 or 30H-12345</li>
                        <li><strong>SUV:</strong> e.g., 29A-123.45 or 30H-12345</li>
                        <li><strong>Temporary:</strong> e.g., T51-123.45, TEMP-MATBIEN</li>
                      </ul>
                    </div>
                  </div>
                  <div className="row mb-3">
                    <div className="col-6">
                      <label className="form-label">Model (Optional)</label>
                      <input
                        type="text"
                        className="form-control"
                        placeholder="e.g. Honda Vision"
                        value={addVehicleForm.model}
                        onChange={(e) => setAddVehicleForm({ ...addVehicleForm, model: e.target.value })}
                      />
                    </div>
                    <div className="col-6">
                      <label className="form-label">Color (Optional)</label>
                      <input
                        type="text"
                        className="form-control"
                        placeholder="e.g. Black"
                        value={addVehicleForm.color}
                        onChange={(e) => setAddVehicleForm({ ...addVehicleForm, color: e.target.value })}
                      />
                    </div>
                  </div>
                  <div className="mb-3">
                    <label className="form-label fw-semibold">Vehicle Registration Certificate <span className="text-danger">*</span></label>
                    <input
                      type="file"
                      accept="image/*,application/pdf"
                      className="form-control"
                      onChange={(e) => {
                        if (e.target.files && e.target.files.length > 0) {
                          setRegistrationCardFile(e.target.files[0])
                        } else {
                          setRegistrationCardFile(null)
                        }
                      }}
                      required
                    />
                    <div className="form-text text-muted small mt-1">
                      Upload an image or PDF of your vehicle's registration card.
                    </div>
                  </div>
                  {requireOwnershipProof && (
                    <div className="alert alert-warning p-3 small mb-3">
                      <strong>Ownership Transfer Required!</strong>
                      <p className="mb-0 mt-1">
                        This vehicle is registered to another account. The file uploaded above under "Vehicle Registration Certificate" will serve as the verification proof for your ownership transfer request.
                      </p>
                    </div>
                  )}
                  {isTemporaryPlate(addVehicleForm.licensePlate) && (
                    <div className="alert alert-warning p-3 small mb-0">
                      <strong>Temporary Plate Detected!</strong>
                      <div className="mb-0 mt-2">
                        <label className="form-label mb-1">
                          Attachment (Image/PDF) <span className="text-danger">*</span>
                        </label>
                        <input
                          type="file"
                          accept="image/*,application/pdf"
                          className="form-control form-control-sm"
                          onChange={(e) => {
                            if (e.target.files && e.target.files.length > 0) {
                              setTempDocFile(e.target.files[0])
                            } else {
                              setTempDocFile(null)
                            }
                          }}
                          required
                        />
                      </div>
                    </div>
                  )}
                </div>
                <div className="modal-footer">
                  <button type="button" className="btn btn-light" onClick={() => setShowAddVehicleModal(false)}>
                    Cancel
                  </button>
                  <button type="submit" className="btn btn-primary" disabled={submittingVehicle || vehicleTypesLoading}>
                    {submittingVehicle ? (
                      <><span className="spinner-border spinner-border-sm me-2" />Registering...</>
                    ) : (
                      'Register Vehicle'
                    )}
                  </button>
                </div>
              </form>
            </div>
          </div>
        </div>
      )}

      {/* Edit Vehicle Modal */}
      {showEditVehicleModal && editingVehicle && (
        <div
          className="modal fade show d-block"
          tabIndex={-1}
          role="dialog"
          style={{ backgroundColor: 'rgba(0,0,0,0.55)', zIndex: 1055 }}
        >
          <div className="modal-dialog modal-dialog-centered">
            <div className="modal-content text-dark">
              <div className="modal-header">
                <h5 className="modal-title fw-bold">
                  <i className="bi bi-pencil-square me-2" />
                  Edit Vehicle Details
                </h5>
                <button type="button" className="btn-close" onClick={() => setShowEditVehicleModal(false)} aria-label="Close" />
              </div>
              <form onSubmit={handleEditVehicleSubmit}>
                <div className="modal-body text-start">
                  {modalError && (
                    <div className="alert alert-danger p-2 mb-3 small">
                      {modalError}
                    </div>
                  )}
                  {editingVehicle &&
                    normalizePlate(editVehicleForm.licensePlate) !== normalizePlate(editingVehicle.licensePlate) &&
                    passes.some(p =>
                      normalizePlate(p.licensePlate) === normalizePlate(editingVehicle.licensePlate) &&
                      ['ACTIVE', 'PENDING_PAYMENT', 'SUSPENDED', 'PENDING_APPROVAL'].includes(p.status.toUpperCase())
                    ) && (
                      <div className="alert alert-warning p-2.5 mb-3 small d-flex align-items-start gap-2">
                        <i className="bi bi-exclamation-triangle-fill fs-5 text-warning flex-shrink-0" />
                        <div>
                          <strong>Monthly Pass Warning!</strong> Changing the license plate from <strong>{editingVehicle.licensePlate}</strong> to <strong>{editVehicleForm.licensePlate}</strong> will immediately <strong>CANCEL</strong> all active, pending, or suspended monthly subscriptions associated with this vehicle.
                        </div>
                      </div>
                    )}
                  <div className="mb-3">
                    <label className="form-label fw-semibold text-muted">Vehicle Type</label>
                    <input
                      type="text"
                      className="form-control bg-light"
                      value={editingVehicle.vehicleTypeName}
                      disabled
                    />
                  </div>
                  <div className="mb-3">
                    <label className="form-label fw-semibold">License Plate</label>
                    <input
                      type="text"
                      className="form-control font-monospace text-uppercase"
                      placeholder="e.g. 59A-123.45"
                      value={editVehicleForm.licensePlate}
                      onChange={(e) => {
                        const formatted = formatLicensePlateInput(
                          e.target.value,
                          String(editingVehicle.vehicleTypeId),
                        );
                        setEditVehicleForm({ ...editVehicleForm, licensePlate: formatted });
                      }}
                    />
                  </div>
                  <div className="mb-3">
                    <label className="form-label fw-semibold">Model</label>
                    <input
                      type="text"
                      className="form-control"
                      placeholder="e.g. Honda Vision"
                      value={editVehicleForm.model}
                      onChange={(e) => setEditVehicleForm({ ...editVehicleForm, model: e.target.value })}
                    />
                  </div>
                  <div className="mb-3">
                    <label className="form-label fw-semibold">Color</label>
                    <input
                      type="text"
                      className="form-control"
                      placeholder="e.g. Black"
                      value={editVehicleForm.color}
                      onChange={(e) => setEditVehicleForm({ ...editVehicleForm, color: e.target.value })}
                    />
                  </div>
                </div>
                <div className="modal-footer">
                  <button type="button" className="btn btn-light" onClick={() => setShowEditVehicleModal(false)}>
                    Cancel
                  </button>
                  <button type="submit" className="btn btn-primary" disabled={submittingVehicle}>
                    {submittingVehicle ? 'Saving...' : 'Save Changes'}
                  </button>
                </div>
              </form>
            </div>
          </div>
        </div>
      )}

      {/* Transfer Review Modal */}
      {showTransferReviewModal && (
        <div
          className="modal fade show d-block"
          tabIndex={-1}
          role="dialog"
          style={{ backgroundColor: 'rgba(0,0,0,0.55)', zIndex: 1056 }}
          onClick={() => setShowTransferReviewModal(false)}
        >
          <div className="modal-dialog modal-dialog-centered" onClick={(e) => e.stopPropagation()}>
            <div className="modal-content text-dark border-0 shadow-lg">
              <div className="modal-header border-0 bg-warning bg-opacity-10 text-warning-emphasis">
                <h5 className="modal-title fw-bold d-flex align-items-center">
                  <i className="bi bi-exclamation-triangle-fill me-2 text-warning fs-4" />
                  Vehicle Registration Under Review
                </h5>
                <button type="button" className="btn-close" onClick={() => setShowTransferReviewModal(false)} aria-label="Close" />
              </div>
              <div className="modal-body p-4 text-start">
                <p className="mb-3 fw-semibold">
                  License Plate: <span className="font-monospace text-primary fw-bold text-uppercase">{transferReviewPlate}</span>
                </p>
                <p className="text-muted mb-0">
                  {requireOwnershipProof ? (
                    <span>Your vehicle ownership transfer request is currently pending manager review. We have notified the original owner of this dispute. The transfer will be complete once the manager approves the request.</span>
                  ) : (
                    <span>Your vehicle registration is currently <strong>Under Review</strong> (either due to a special temporary plate verification or an ownership transfer request).</span>
                  )}
                </p>
                <p className="text-muted mt-2 mb-0">
                  Please wait for a system administrator to verify and approve this vehicle before you can purchase monthly passes or make bookings with this plate.
                </p>
              </div>
              <div className="modal-footer border-0">
                <button type="button" className="btn btn-warning text-white px-4 rounded-pill" onClick={() => setShowTransferReviewModal(false)}>
                  I Understand
                </button>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* Original Owner Dispute Notice Popup */}
      {disputeNotification && (
        <div
          className="modal fade show d-block"
          tabIndex={-1}
          role="dialog"
          style={{ backgroundColor: 'rgba(0,0,0,0.55)', zIndex: 1056 }}
          onClick={() => setDisputeNotification(null)}
        >
          <div className="modal-dialog modal-dialog-centered" onClick={(e) => e.stopPropagation()}>
            <div className="modal-content text-dark border-0 shadow-lg">
              <div className="modal-header border-0 bg-danger bg-opacity-10 text-danger-emphasis">
                <h5 className="modal-title fw-bold d-flex align-items-center">
                  <i className="bi bi-exclamation-octagon-fill me-2 text-danger fs-4" />
                  Ownership Dispute Notice
                </h5>
                <button type="button" className="btn-close" onClick={() => setDisputeNotification(null)} aria-label="Close" />
              </div>
              <div className="modal-body p-4 text-start">
                <p className="mb-3">
                  Our system has detected an ownership dispute regarding one of your registered vehicles:
                </p>
                <div className="p-3 bg-light rounded border mb-3">
                  <span className="text-muted small d-block">VEHICLE IN DISPUTE</span>
                  <span className="font-monospace text-danger fw-bold text-uppercase fs-5">{disputeNotification.licensePlate}</span>
                </div>
                <p className="text-muted small mb-0">
                  {disputeNotification.message}
                </p>
                <p className="text-muted small mt-2 mb-0">
                  No action is required from you at this moment. You can continue using your vehicle and active monthly passes normally. A manager will contact you if any further verification is needed.
                </p>
              </div>
              <div className="modal-footer border-0">
                <button type="button" className="btn btn-danger px-4 rounded-pill" onClick={() => setDisputeNotification(null)}>
                  I Understand
                </button>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* "Use booking" QR modal */}
      {useBookingId != null && (
        <div
          className="modal fade show d-block"
          tabIndex={-1}
          role="dialog"
          style={{ backgroundColor: 'rgba(0,0,0,0.55)', zIndex: 1055 }}
          onClick={closeUseBooking}
        >
          <div className="modal-dialog modal-dialog-centered" onClick={(e) => e.stopPropagation()}>
            <div className="modal-content text-dark">
              <div className="modal-header">
                <h5 className="modal-title fw-bold">
                  <i className="bi bi-qr-code me-2" />
                  Use Booking #{useBookingId}
                </h5>
                <button type="button" className="btn-close" onClick={closeUseBooking} aria-label="Close" />
              </div>
              <div className="modal-body text-center">
                {useQrLoading && (
                  <div className="py-4 text-muted">
                    <div className="spinner-border spinner-border-sm me-2" role="status" />
                    Loading QR code…
                  </div>
                )}
                {!useQrLoading && useQrError && (
                  <div className="alert alert-danger">{useQrError}</div>
                )}
                {!useQrLoading && useQr && (
                  <>
                    <canvas ref={useQrCanvasRef} style={{ maxWidth: '100%', height: 'auto' }} />
                    {useQr.ticketCode && (
                      <div className="mt-3">
                        <span className="text-muted small">Ticket code: </span>
                        <code className="fw-bold">{useQr.ticketCode}</code>
                      </div>
                    )}
                    <div className="text-muted small mt-2">
                      This QR is valid for your whole stay.
                    </div>
                  </>
                )}
              </div>
            </div>
          </div>
        </div>
      )}

      <ParkingAssistantChat />

      {/* Floating Toast Notification */}
      {toast && (
        <div className={`sp-toast sp-toast-${toast.type} show`} role="alert">
          <i className={`bi bi-${toast.type === 'success' ? 'check-circle-fill' : 'exclamation-triangle-fill'} me-2`} />
          {toast.message}
        </div>
      )}

      {previewFile && (
        <AttachmentLightbox
          fileName={previewFile.fileName}
          filePath={previewFile.filePath}
          fileType={previewFile.fileType}
          onClose={() => setPreviewFile(null)}
        />
      )}
    </div>
  )
}
