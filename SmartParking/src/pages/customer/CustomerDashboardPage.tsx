import { useState, useEffect, useRef, useCallback } from 'react'
import { Link, useNavigate, useLocation, useSearchParams } from 'react-router-dom'
import QRCode from 'qrcode'
import { useCustomerAuth, updateCustomerProfile, clearCustomerAuth } from '../../hooks/useCustomerAuth'
import NavBar, { type CustomerNotification } from '../../components/NavBar'
import ParkingAssistantChat from '../../components/ParkingAssistantChat'
import { apiUrl } from '../admin/adminApi'
import { checkBlacklistIdentifiers } from '../../utils/blacklistCheck'
import { getPlateRule, formatLicensePlateInput } from '../../utils/bookingUtils'
import { SUPPORT_PHONE } from '../../utils/contactInfo'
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
  phone: string;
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
}

export function formatPlanName(planName?: string, vehicleType?: string): string {
  const name = (planName || vehicleType || '').trim()
  if (!name) return 'Monthly Parking Pass'
  if (/xe\s*máy|motorbike/i.test(name)) return 'Monthly Motorbike Pass'
  if (/sedan|ô\s*tô\s*sedan/i.test(name)) return 'Monthly Sedan Pass'
  if (/suv|xe\s*tải|truck/i.test(name)) return 'Monthly SUV / Truck Pass'
  if (name.includes('-')) {
    return name.split('-')[0].trim()
  }
  return name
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
  const [searchParams] = useSearchParams()
  const tabParam = searchParams.get('tab') as 'bookings' | 'passes' | 'vehicles' | 'feedback' | 'settings' | null
  const { isAuthenticated, customer, token } = useCustomerAuth()
  const [activeTab, setActiveTabState] = useState<'bookings' | 'passes' | 'vehicles' | 'feedback' | 'settings'>(
    tabParam && ['bookings', 'passes', 'vehicles', 'feedback', 'settings'].includes(tabParam) ? tabParam : 'bookings'
  )

  useEffect(() => {
    if (tabParam && ['bookings', 'passes', 'vehicles', 'feedback', 'settings'].includes(tabParam)) {
      setActiveTabState(tabParam)
    }
  }, [tabParam])

  const setActiveTab = (tab: 'bookings' | 'passes' | 'vehicles' | 'feedback' | 'settings') => {
    setActiveTabState(tab)
  }

  const [bookings, setBookings] = useState<BookingRecord[]>([])
  const [passes, setPasses] = useState<MonthlyPassRecord[]>([])
  const [feedbacks, setFeedbacks] = useState<FeedbackRecord[]>([])
  const [vehicles, setVehicles] = useState<VehicleRecord[]>([])
  const [dbNotifications, setDbNotifications] = useState<CustomerNotification[]>([])
  const [loading, setLoading] = useState(true)
  const [now, setNow] = useState(Date.now())
  const [blacklistStatus, setBlacklistStatus] = useState<{
    emailBlacklisted: boolean;
    emailReason?: string;
    emailSupportPhone?: string;
    blacklistedPlates: Array<{ licensePlate: string; reason: string; supportPhone: string }>;
  }>({ emailBlacklisted: false, blacklistedPlates: [] })

  useEffect(() => {
    const timer = window.setInterval(() => setNow(Date.now()), 60_000)
    return () => window.clearInterval(timer)
  }, [])

  // Profile Settings & Password form state
  const [profileForm, setProfileForm] = useState({
    name: customer?.name || '',
    phone: customer?.phone || '',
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
  const [profileAlert, setProfileAlert] = useState<{ type: 'success' | 'danger'; message: string } | null>(null)
  const [passwordAlert, setPasswordAlert] = useState<{ type: 'success' | 'danger'; message: string } | null>(null)

  // Per-field validation errors for the profile form
  const [profileErrors, setProfileErrors] = useState<Record<string, string>>({})

  // Vehicle management states
  const [showAddVehicleModal, setShowAddVehicleModal] = useState(false)
  const [submittingVehicle, setSubmittingVehicle] = useState(false)
  const [deletingVehicleId, setDeletingVehicleId] = useState<number | null>(null)
  const [vehiclesAlert, setVehiclesAlert] = useState<{ type: 'success' | 'danger'; message: string } | null>(null)
  const [showEditVehicleModal, setShowEditVehicleModal] = useState(false)
  const [editingVehicle, setEditingVehicle] = useState<VehicleRecord | null>(null)
  const [editVehicleForm, setEditVehicleForm] = useState({
    vehicleId: 0,
    model: '',
    color: '',
  })

  // "Use booking" QR modal state
  const [useBookingId, setUseBookingId] = useState<number | null>(null)
  const [useQr, setUseQr] = useState<{ qrText: string; ticketCode?: string; expiresInSeconds?: number } | null>(null)
  const [useQrLoading, setUseQrLoading] = useState(false)
  const [useQrError, setUseQrError] = useState('')
  const [useQrSecondsLeft, setUseQrSecondsLeft] = useState(0)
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
    }).catch(() => {})
  }, [useQr])

  useEffect(() => {
    if (!useBookingId || !useQr?.qrText) {
      setUseQrSecondsLeft(0)
      return
    }
    const ttlSeconds = useQr.expiresInSeconds && useQr.expiresInSeconds > 0 ? useQr.expiresInSeconds : 2
    const expiresAt = Date.now() + ttlSeconds * 1000
    setUseQrSecondsLeft(ttlSeconds)
    const id = window.setInterval(() => {
      const remaining = Math.max(0, Math.ceil((expiresAt - Date.now()) / 1000))
      setUseQrSecondsLeft(remaining)
      if (remaining <= 0) {
        window.clearInterval(id)
        void loadUseQr(useBookingId)
      }
    }, 1000)
    return () => window.clearInterval(id)
  }, [useQr, useBookingId, loadUseQr])

  useEffect(() => {
    if (location.state && typeof location.state === 'object' && 'message' in location.state) {
      setVehiclesAlert({ type: 'danger', message: String((location.state as any).message) })
      window.history.replaceState({}, document.title)
    }
  }, [location])

  const [modalError, setModalError] = useState<string | null>(null)
  const [tempDocFile, setTempDocFile] = useState<File | null>(null)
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
    setModalError(null)
    setShowAddVehicleModal(false)
  }

  const handleAddVehicleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    setModalError(null)
    const { licensePlate, vehicleTypeId, model, color, tempDocId } = addVehicleForm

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

    if (isTempPlate && !tempDocId.trim()) {
      setModalError("Temporary Registration Document ID / Sales Contract ID is required.")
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
    if (tempDocId) formData.append('tempDocId', tempDocId)
    if (tempDocFile) formData.append('tempDocFile', tempDocFile)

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
        setVehiclesAlert({ type: 'success', message: 'Vehicle registered successfully!' })
        resetAddVehicleForm()
        await fetchVehicles()
      } else {
        throw new Error(data.message || 'Failed to register vehicle.')
      }
    } catch (err) {
      setModalError(err instanceof Error ? err.message : 'Error registering vehicle.')
    } finally {
      setSubmittingVehicle(false)
    }
  }

  const handleDeleteVehicleClick = async (vehicleId: number) => {
    if (!window.confirm("Are you sure you want to remove this vehicle? This will unlink it from your account.")) {
      return
    }
    setDeletingVehicleId(vehicleId)
    setVehiclesAlert(null)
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
        setVehiclesAlert({ type: 'success', message: 'Vehicle removed successfully.' })
        await fetchVehicles()
      } else {
        throw new Error(data.message || 'Failed to remove vehicle.')
      }
    } catch (err) {
      setVehiclesAlert({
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
      model: v.model || '',
      color: v.color || '',
    })
    setModalError(null)
    setShowEditVehicleModal(true)
  }

  const handleEditVehicleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    setModalError(null)
    setSubmittingVehicle(true)

    try {
      const payload = {
        vehicleId: editVehicleForm.vehicleId,
        model: editVehicleForm.model,
        color: editVehicleForm.color,
      }

      const res = await fetch(apiUrl('/api/v1/customer/auth/vehicles'), {
        method: 'PUT',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${token || ''}`,
        },
        body: JSON.stringify(payload),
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
        throw new Error(`Server error (${res.status}).`);
      }

      if (res.ok && data.success) {
        setVehiclesAlert({ type: 'success', message: 'Vehicle updated successfully!' })
        setShowEditVehicleModal(false)
        await fetchVehicles()
      } else {
        throw new Error(data.message || 'Failed to update vehicle.')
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

  const validatePhone = (v: string) => {
    if (!v.trim()) return '' // optional
    if (!/^\d{10,11}$/.test(v.trim())) return 'Phone must be 10–11 digits, numbers only.'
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
        phone: customer.phone || '',
        email: customer.email || '',
        identityCard: customer.identityCard || '',
        address: customer.address || '',
      })
    }
  }, [customer])

  const handleSaveProfile = async (e: React.FormEvent) => {
    e.preventDefault()
    setProfileAlert(null)
    setProfileErrors({})

    const errors: Record<string, string> = {}
    const nameErr = validateName(profileForm.name)
    const emailErr = validateEmail(profileForm.email)
    const phoneErr = validatePhone(profileForm.phone)
    const idErr = validateIdentityCard(profileForm.identityCard)
    const addrErr = validateAddress(profileForm.address)

    if (nameErr) errors.name = nameErr
    if (emailErr) errors.email = emailErr
    if (phoneErr) errors.phone = phoneErr
    if (idErr) errors.identityCard = idErr
    if (addrErr) errors.address = addrErr

    if (Object.keys(errors).length > 0) {
      setProfileErrors(errors)
      return
    }
    setSavingProfile(true)
    try {
      const res = await fetch(apiUrl('/api/v1/customer/auth/profile'), {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${token || ''}`,
        },
        body: JSON.stringify(profileForm),
      })
      if (res.status === 401) {
        clearCustomerAuth()
        return
      }
      const data = await res.json()
      if (res.ok && data.success && data.customer) {
        setProfileAlert({ type: 'success', message: 'Profile information updated successfully!' })
        updateCustomerProfile(data.customer)
      } else {
        throw new Error(data.message || 'Failed to update profile information.')
      }
    } catch (err) {
      setProfileAlert({
        type: 'danger',
        message: err instanceof Error ? err.message : 'Error updating profile.',
      })
    } finally {
      setSavingProfile(false)
    }
  }

  const handleChangePassword = async (e: React.FormEvent) => {
    e.preventDefault()
    setPasswordAlert(null)
    const { oldPassword, newPassword, confirmPassword } = passwordForm
    if (!oldPassword || !newPassword || !confirmPassword) {
      setPasswordAlert({ type: 'danger', message: 'Please fill out all password fields.' })
      return
    }
    if (newPassword !== confirmPassword) {
      setPasswordAlert({ type: 'danger', message: 'New password and confirm password do not match.' })
      return
    }
    if (newPassword.length < 6) {
      setPasswordAlert({ type: 'danger', message: 'New password must be at least 6 characters.' })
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
        setPasswordAlert({ type: 'success', message: 'Your password has been changed successfully!' })
        setPasswordForm({ oldPassword: '', newPassword: '', confirmPassword: '' })
      } else {
        throw new Error(data.message || 'Failed to change password.')
      }
    } catch (err) {
      setPasswordAlert({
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

    async function loadData() {
      setLoading(true)
      try {
        // Fetch bookings through the authenticated customer endpoint. It also
        // includes legacy bookings whose customer_id is null but contact details match.
        const resBook = await fetch(apiUrl('/api/v1/customer/auth/bookings'), {
          headers: {
            'Authorization': `Bearer ${token || ''}`,
          },
        })
        if (resBook.status === 401) {
          clearCustomerAuth()
          return
        }
        if (resBook.ok) {
          const data = await resBook.json()
          if (data.success && data.bookings) {
            if (isMounted) setBookings(data.bookings)
          }
        }

        // Fetch user monthly pass list
        const resPass = await fetch(apiUrl('/api/v1/monthly-pass/my-passes'), {
          headers: {
            'Authorization': `Bearer ${token || ''}`,
          },
        })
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
        const resFeedback = await fetch('/api/feedback', {
          headers: {
            'Authorization': `Bearer ${token || ''}`,
          },
        })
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
            if (isMounted) setVehicles(vData.vehicles)
          }
        }

        const resNotifications = await fetch(apiUrl('/api/v1/customer/auth/notifications'), {
          headers: {
            'Authorization': `Bearer ${token || ''}`,
          },
        })
        if (resNotifications.ok) {
          const nData = await resNotifications.json()
          if (nData.success && nData.notifications) {
            if (isMounted) setDbNotifications(nData.notifications)
          }
        }
      } catch {
        // Silently preserve fallback arrays on network glitch
      } finally {
        if (isMounted) setLoading(false)
      }
    }

    loadData()
    return () => { isMounted = false }
  }, [customer, token])

  useEffect(() => {
    if (!customer) return
    const plates = Array.from(new Set(
      [...bookings.map(booking => booking.licensePlate), ...passes.map(pass => pass.licensePlate)]
        .map(plate => plate?.trim().toUpperCase())
        .filter((plate): plate is string => Boolean(plate)),
    ))
    let active = true

    async function loadBlacklistStatus() {
      try {
        const [emailResult, ...plateResults] = await Promise.all([
          checkBlacklistIdentifiers({ email: customer!.email }),
          ...plates.map(licensePlate => checkBlacklistIdentifiers({ licensePlate })),
        ])
        if (!active) return
        setBlacklistStatus({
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
        })
      } catch {
        if (active) setBlacklistStatus({ emailBlacklisted: false, blacklistedPlates: [] })
      }
    }

    void loadBlacklistStatus()
    return () => { active = false }
  }, [customer, bookings, passes])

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
                  {customer.phone && <span><i className="bi bi-telephone me-1"></i> {customer.phone}</span>}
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
              <Link to="/customer/my-passes#plans" className="btn btn-teal fw-bold px-4 py-2 rounded-3 text-white" style={{ background: '#0f766e' }}>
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
          </div>
        </section>

        <section aria-labelledby="quick-actions-heading">
          <h2 id="quick-actions-heading" className={styles.sectionTitle}>
            <i aria-hidden="true" className="bi bi-grid-fill text-primary"></i>
            Quick Actions
          </h2>
          <div className={styles.quickActionsGrid}>
            <Link to="/customer/member-book" className={styles.actionBtn}>
              <div className={styles.actionIcon}><i aria-hidden="true" className="bi bi-car-front-fill"></i></div>
              <div className={styles.actionText}>
                <h4>Book Parking Slot</h4>
                <p>Reserve a space with auto-filled details and automatic monthly-pass coverage.</p>
              </div>
            </Link>

            <Link to="/customer/my-passes#plans" className={styles.actionBtn}>
              <div className={styles.actionIcon}><i aria-hidden="true" className="bi bi-ticket-perforated-fill"></i></div>
              <div className={styles.actionText}>
                <h4>Monthly Passes</h4>
                <p>Purchase passes securely through the VNPay Sandbox test gateway.</p>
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
                <h4>My Bookings &amp; Passes</h4>
                <p>Use an active booking or report an issue against any booking or pass.</p>
              </div>
            </Link>

            <Link to="/customer/feedback" className={styles.actionBtn}>
              <div className={styles.actionIcon}><i aria-hidden="true" className="bi bi-chat-heart-fill"></i></div>
              <div className={styles.actionText}>
                <h4>Submit Feedback</h4>
                <p>Rate parking cleanliness, attendant service, and report bugs.</p>
              </div>
            </Link>

            <Link to="/customer/issues" className={styles.actionBtn}>
              <div className={styles.actionIcon}><i aria-hidden="true" className="bi bi-exclamation-triangle-fill"></i></div>
              <div className={styles.actionText}>
                <h4>Report an Issue</h4>
                <p>Lost ticket, occupied slot, or vehicle damage tied to a booking or pass.</p>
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
                My Bookings ({bookings.length})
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
                  <div className="spinner-border text-teal" style={{ color: '#0f766e' }} role="status"></div>
                  <p className="text-muted mt-2 mb-0">Loading account data…</p>
                </div>
              ) : (
                <>
              {activeTab === 'bookings' && (
                bookings.length > 0 ? (
                  <table className={styles.dataTable}>
                    <thead>
                      <tr>
                        <th>Ticket ID</th>
                        <th>Slot Details</th>
                        <th>License Plate</th>
                        <th>Booking Time</th>
                        <th>Payment</th>
                        <th>Status</th>
                        <th className="text-end">Actions</th>
                      </tr>
                    </thead>
                    <tbody>
                      {bookings.map((b) => (
                        <tr key={b.bookingId}>
                          <td className="fw-bold text-dark">#{b.ticketId || b.bookingId}</td>
                          <td>{b.slotCode} ({b.vehicleTypeName})</td>
                          <td className="font-monospace text-warning">{b.licensePlate}</td>
                          <td>{b.targetTime ? new Date(b.targetTime).toLocaleString() : 'N/A'}</td>
                          <td>{b.paymentMethod}</td>
                          <td><span className={getStatusBadge(b.status)}>{b.status}</span></td>
                          <td className="text-end">
                            {String(b.status || '').trim().toLowerCase() === 'active' && (
                              <button
                                type="button"
                                className="btn btn-outline-primary btn-sm rounded-pill px-3"
                                onClick={() => openUseBooking(b.bookingId)}
                              >
                                <i className="bi bi-qr-code me-1" />
                                Use
                              </button>
                            )}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                ) : (
                  <div className={styles.emptyState}>
                    <i className="bi bi-folder2-open"></i>
                    <p>No parking bookings linked to your account yet.</p>
                    <Link to="/customer/member-book" className="btn btn-outline-primary mt-2">Make a Reservation</Link>
                  </div>
                )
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
                          <td>{p.paymentMethod}</td>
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
                <div>
                  <div className="d-flex justify-content-between align-items-center mb-4">
                    <h5 className="mb-0 fw-bold">My Registered Vehicles</h5>
                    <button
                      className="btn btn-primary rounded-pill px-4"
                      onClick={() => setShowAddVehicleModal(true)}
                    >
                      <i className="bi bi-plus-circle me-2"></i>Register Vehicle
                    </button>
                  </div>

                  {vehiclesAlert && (
                    <div className={`alert alert-${vehiclesAlert.type} alert-dismissible fade show`} role="alert">
                      {vehiclesAlert.message}
                      <button type="button" className="btn-close" onClick={() => setVehiclesAlert(null)}></button>
                    </div>
                  )}

                  {vehicles.length > 0 ? (
                    <table className={styles.dataTable}>
                      <thead>
                        <tr>
                          <th>License Plate</th>
                          <th>Type</th>
                          <th>Model</th>
                          <th>Color</th>
                          <th className="text-end">Actions</th>
                        </tr>
                      </thead>
                      <tbody>
                        {vehicles.map((v) => (
                          <tr key={v.vehicleId}>
                            <td className="fw-bold text-dark font-monospace">
                              {v.licensePlate}
                              {(() => {
                                const notif = dbNotifications.find(n => n.licensePlate === v.licensePlate);
                                if (!notif) return null;
                                const badgeClass = notif.status === 'resolved' || notif.status === 'approved'
                                  ? 'bg-success text-white'
                                  : notif.status === 'rejected'
                                    ? 'bg-danger text-white'
                                    : 'bg-warning text-dark';
                                const label = notif.status === 'resolved' || notif.status === 'approved'
                                  ? 'Approved'
                                  : notif.status === 'rejected'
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
                            <td>{v.model || '—'}</td>
                            <td>{v.color || '—'}</td>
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
                  ) : (
                    <div className={styles.emptyState}>
                      <i className="bi bi-car-front" style={{ fontSize: '3rem', color: '#ccc' }}></i>
                      <p className="mt-3">No vehicles registered under your account yet.</p>
                      <button
                        className="btn btn-outline-primary mt-2"
                        onClick={() => setShowAddVehicleModal(true)}
                      >
                        Register New Vehicle
                      </button>
                    </div>
                  )}

                  {/* Add Vehicle Modal */}
                  {showAddVehicleModal && (
                    <div className="modal fade show d-block" tabIndex={-1} style={{ backgroundColor: 'rgba(0,0,0,0.5)', zIndex: 1050 }}>
                      <div className="modal-dialog modal-dialog-centered">
                        <div className="modal-content text-dark">
                          <div className="modal-header">
                            <h5 className="modal-title fw-bold">Register a New Vehicle</h5>
                            <button type="button" className="btn-close" onClick={resetAddVehicleForm}></button>
                          </div>
                          <form onSubmit={handleAddVehicleSubmit}>
                            <div className="modal-body text-start">
                              {modalError && (
                                <div className="alert alert-danger" role="alert">
                                  {modalError}
                                </div>
                              )}
                              <div className="mb-3">
                                <label className="form-label fw-semibold">Vehicle Type <span className="text-danger">*</span></label>
                                <select
                                  className="form-select"
                                  value={addVehicleForm.vehicleTypeId}
                                  onChange={(e) => {
                                    setAddVehicleForm({
                                      ...addVehicleForm,
                                      vehicleTypeId: e.target.value,
                                      licensePlate: ''
                                    })
                                    setModalError(null)
                                  }}
                                  required
                                >
                                  <option value="" disabled>Select vehicle type</option>
                                  <option value="1">Motorbike</option>
                                  <option value="2">Car (Sedan)</option>
                                  <option value="3">SUV / Truck</option>
                                </select>
                              </div>
                              <div className="mb-3">
                                <label className="form-label fw-semibold">License Plate <span className="text-danger">*</span></label>
                                <input
                                  type="text"
                                  className="form-control text-uppercase font-monospace"
                                  placeholder={addVehicleForm.vehicleTypeId ? `e.g. ${getPlateRule(addVehicleForm.vehicleTypeId).example}` : 'Select a vehicle type first'}
                                  value={addVehicleForm.licensePlate}
                                  disabled={!addVehicleForm.vehicleTypeId}
                                  onChange={(e) => {
                                    setAddVehicleForm({
                                      ...addVehicleForm,
                                      licensePlate: formatLicensePlateInput(e.target.value, addVehicleForm.vehicleTypeId)
                                    })
                                    setModalError(null)
                                  }}
                                  required
                                />
                                <div className="form-text text-muted small mt-1">Must match a valid Vietnamese {addVehicleForm.vehicleTypeId ? getPlateRule(addVehicleForm.vehicleTypeId).label : 'license plate'} format or a temporary plate starting with T or TEMP (e.g., T51-123.45, TEMP-MATBIEN).</div>
                              </div>
                              {isTemporaryPlate(addVehicleForm.licensePlate) && (
                                <>
                                  <div className="mb-3">
                                    <label className="form-label fw-semibold">Temporary Registration ID / Sales Contract ID <span className="text-danger">*</span></label>
                                    <input
                                      type="text"
                                      className="form-control"
                                      placeholder="e.g. HD-9988/2026"
                                      value={addVehicleForm.tempDocId}
                                      onChange={(e) => setAddVehicleForm({ ...addVehicleForm, tempDocId: e.target.value })}
                                      required
                                    />
                                    <div className="form-text text-muted small mt-1">Provide the ID of the temporary paper or sales contract for manager offline verification.</div>
                                  </div>
                                  <div className="mb-3">
                                    <label className="form-label fw-semibold">Temporary Registration Document / Sales Contract Image <span className="text-danger">*</span></label>
                                    <div 
                                      className="border border-dashed rounded-3 p-4 text-center cursor-pointer position-relative hover-bg-light"
                                      style={{ borderColor: '#dee2e6', borderStyle: 'dashed', borderWidth: '2px', cursor: 'pointer' }}
                                      onClick={() => document.getElementById('temp-doc-file-input')?.click()}
                                    >
                                      <input 
                                        type="file" 
                                        id="temp-doc-file-input" 
                                        className="d-none" 
                                        accept="image/*,video/*"
                                        onChange={(e) => {
                                          if (e.target.files && e.target.files.length > 0) {
                                            setTempDocFile(e.target.files[0]);
                                          }
                                        }}
                                      />
                                      {tempDocFile ? (
                                        <div>
                                          <i className="bi bi-file-earmark-image fs-1 text-primary d-block mb-2"></i>
                                          <span className="fw-semibold text-dark d-block text-truncate px-3">{tempDocFile.name}</span>
                                          <span className="text-muted small">{(tempDocFile.size / (1024 * 1024)).toFixed(2)} MB</span>
                                          <button 
                                            type="button" 
                                            className="btn btn-sm btn-link text-danger d-block mx-auto mt-2"
                                            onClick={(e) => {
                                              e.stopPropagation();
                                              setTempDocFile(null);
                                            }}
                                          >
                                            Remove File
                                          </button>
                                        </div>
                                      ) : (
                                        <div>
                                          <i className="bi bi-folder-fill fs-1 text-warning d-block mb-2"></i>
                                          <span className="fw-semibold text-dark d-block">Click to select document file</span>
                                          <span className="text-muted small">Images and videos only, max 10MB</span>
                                        </div>
                                      )}
                                    </div>
                                  </div>
                                </>
                              )}
                              <div className="mb-3">
                                <label className="form-label fw-semibold">Model (Optional)</label>
                                <input
                                  type="text"
                                  className="form-control"
                                  placeholder="e.g. Honda Civic"
                                  value={addVehicleForm.model}
                                  onChange={(e) => setAddVehicleForm({ ...addVehicleForm, model: e.target.value })}
                                />
                              </div>
                              <div className="mb-3">
                                <label className="form-label fw-semibold">Color (Optional)</label>
                                <input
                                  type="text"
                                  className="form-control"
                                  placeholder="e.g. White"
                                  value={addVehicleForm.color}
                                  onChange={(e) => setAddVehicleForm({ ...addVehicleForm, color: e.target.value })}
                                />
                              </div>
                            </div>
                            <div className="modal-footer">
                              <button type="button" className="btn btn-secondary rounded-pill px-4" onClick={resetAddVehicleForm}>Cancel</button>
                              <button type="submit" className="btn btn-primary rounded-pill px-4" disabled={submittingVehicle}>
                                {submittingVehicle ? 'Registering...' : 'Register'}
                              </button>
                            </div>
                          </form>
                        </div>
                      </div>
                    </div>
                  )}
                  {showEditVehicleModal && editingVehicle && (
                    <div className="modal fade show d-block" tabIndex={-1} style={{ backgroundColor: 'rgba(0,0,0,0.5)', zIndex: 1050 }}>
                      <div className="modal-dialog modal-dialog-centered">
                        <div className="modal-content text-dark">
                          <div className="modal-header">
                            <h5 className="modal-title fw-bold">Edit Vehicle Details</h5>
                            <button type="button" className="btn-close" onClick={() => setShowEditVehicleModal(false)}></button>
                          </div>
                          <form onSubmit={handleEditVehicleSubmit}>
                            <div className="modal-body text-start">
                              {modalError && (
                                <div className="alert alert-danger" role="alert">
                                  {modalError}
                                </div>
                              )}
                              <div className="mb-3">
                                <label className="form-label fw-semibold text-muted">License Plate</label>
                                <input
                                  type="text"
                                  className="form-control bg-light font-monospace text-uppercase"
                                  value={editingVehicle.licensePlate}
                                  disabled
                                />
                              </div>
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
                                <label className="form-label fw-semibold">Model</label>
                                <input
                                  type="text"
                                  className="form-control"
                                  placeholder="e.g. Honda Civic"
                                  value={editVehicleForm.model}
                                  onChange={(e) => setEditVehicleForm({ ...editVehicleForm, model: e.target.value })}
                                />
                              </div>
                              <div className="mb-3">
                                <label className="form-label fw-semibold">Color</label>
                                <input
                                  type="text"
                                  className="form-control"
                                  placeholder="e.g. White"
                                  value={editVehicleForm.color}
                                  onChange={(e) => setEditVehicleForm({ ...editVehicleForm, color: e.target.value })}
                                />
                              </div>
                            </div>
                            <div className="modal-footer">
                              <button type="button" className="btn btn-secondary rounded-pill px-4" onClick={() => setShowEditVehicleModal(false)}>Cancel</button>
                              <button type="submit" className="btn btn-primary rounded-pill px-4" disabled={submittingVehicle}>
                                {submittingVehicle ? 'Saving...' : 'Save Changes'}
                              </button>
                            </div>
                          </form>
                        </div>
                      </div>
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
                              statusLower === 'pending' || statusLower === 'new'
                                ? 'badge bg-warning bg-opacity-10 text-warning border border-warning border-opacity-25 rounded-pill px-3 py-1'
                                : statusLower === 'in_progress' || statusLower === 'processing'
                                ? 'badge bg-info bg-opacity-10 text-info border border-info border-opacity-25 rounded-pill px-3 py-1'
                                : statusLower === 'resolved' || statusLower === 'closed' || statusLower === 'completed'
                                ? 'badge bg-success bg-opacity-10 text-success border border-success border-opacity-25 rounded-pill px-3 py-1'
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
                    <i className="bi bi-person-lines-fill" style={{ color: '#14b8a6' }} />
                    Personal & Contact Details
                  </h3>
                  <p className={styles.sectionDescSm}>
                    Update your display name, contact email, phone number, and vehicle billing address.
                  </p>
                  {profileAlert && (
                    <div className={`alert alert-${profileAlert.type} mb-4`} role="alert">
                      <i className={`bi bi-${profileAlert.type === 'success' ? 'check-circle-fill' : 'exclamation-triangle-fill'} me-2`} />
                      {profileAlert.message}
                    </div>
                  )}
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
                            onChange={(e) => { setProfileForm({ ...profileForm, name: e.target.value }); if (profileErrors.name) setProfileErrors(p => ({...p, name: ''})) }}
                          />
                          {profileErrors.name && <div className={styles.fieldError}>{profileErrors.name}</div>}
                        </div>
                      </div>
                      <div className="col-md-6">
                        <div className={styles.formGroup}>
                          <label htmlFor="profEmail">Email Address *</label>
                          <input
                            id="profEmail"
                            type="email"
                            className={`${styles.inputDark} ${profileErrors.email ? styles.inputInvalid : ''}`}
                            placeholder="you@example.com"
                            value={profileForm.email}
                            onChange={(e) => { setProfileForm({ ...profileForm, email: e.target.value }); if (profileErrors.email) setProfileErrors(p => ({...p, email: ''})) }}
                          />
                          {profileErrors.email && <div className={styles.fieldError}>{profileErrors.email}</div>}
                        </div>
                      </div>
                      <div className="col-md-6">
                        <div className={styles.formGroup}>
                          <label htmlFor="profPhone">Phone Number</label>
                          <input
                            id="profPhone"
                            type="text"
                            className={`${styles.inputDark} ${profileErrors.phone ? styles.inputInvalid : ''}`}
                            placeholder="Optional contact number"
                            value={profileForm.phone}
                            onChange={(e) => { setProfileForm({ ...profileForm, phone: e.target.value }); if (profileErrors.phone) setProfileErrors(p => ({...p, phone: ''})) }}
                          />
                          {profileErrors.phone && <div className={styles.fieldError}>{profileErrors.phone}</div>}
                        </div>
                      </div>
                      <div className="col-md-6">
                        <div className={styles.formGroup}>
                          <label htmlFor="profIdentity">Citizen ID / Passport</label>
                          <input
                            id="profIdentity"
                            type="text"
                            className={`${styles.inputDark} ${profileErrors.identityCard ? styles.inputInvalid : ''}`}
                            placeholder="Optional identification number"
                            value={profileForm.identityCard}
                            onChange={(e) => { setProfileForm({ ...profileForm, identityCard: e.target.value }); if (profileErrors.identityCard) setProfileErrors(p => ({...p, identityCard: ''})) }}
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
                            onChange={(e) => { setProfileForm({ ...profileForm, address: e.target.value }); if (profileErrors.address) setProfileErrors(p => ({...p, address: ''})) }}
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
                  {passwordAlert && (
                    <div className={`alert alert-${passwordAlert.type} mb-4`} role="alert">
                      <i className={`bi bi-${passwordAlert.type === 'success' ? 'check-circle-fill' : 'exclamation-triangle-fill'} me-2`} />
                      {passwordAlert.message}
                    </div>
                  )}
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
                      {useQrSecondsLeft > 0 ? (
                        <>QR refreshes in {useQrSecondsLeft}s.</>
                      ) : (
                        <>This QR refreshes automatically before it expires.</>
                      )}
                    </div>
                  </>
                )}
              </div>
            </div>
          </div>
        </div>
      )}

      <ParkingAssistantChat />
    </div>
  )
}
