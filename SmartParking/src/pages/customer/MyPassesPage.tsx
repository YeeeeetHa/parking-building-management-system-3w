/* Reliability & Accessibility Improvements: Enforced proper semantic ARIA roles across icons and interactive elements. Linked form inputs with descriptive hint/error blocks via aria-describedby for screen reader compatibility. */
import { useState, useEffect, useCallback, useMemo, type FormEvent } from 'react'
import { Link, useNavigate, useLocation } from 'react-router-dom'
import { useCustomerAuth } from '../../hooks/useCustomerAuth'
import NavBar from '../../components/NavBar'
import ParkingAssistantChat from '../../components/ParkingAssistantChat'
import SuccessOverlay from '../../components/SuccessOverlay'
import { apiUrl } from '../admin/adminApi'
import { formatPlanName } from './CustomerDashboardPage'
import styles from './CustomerDashboard.module.css'

interface MonthlyPlan {
  planId: number;
  planName: string;
  vehicleType: string;
  vehicleTypeId: number;
  price: number;
  durationDays: number;
  description: string;
}

interface MonthlyPassRecord {
  passId: number;
  passCode: string;
  licensePlate: string;
  vehicleType: string;
  status: string;
  amountPaid: number;
  totalPaid?: number;
  lastRenewalPrice?: number;
  renewalCount?: number;
  paymentMethod: string;
  startDate: string;
  endDate: string;
  planName?: string;
}

type ConfirmablePassAction = 'suspend' | 'renew' | 'cancel'

type PassActionConfirmation = {
  action: ConfirmablePassAction
  pass: MonthlyPassRecord
}

/** Returns the validation pattern and example for a given vehicle type ID. */
function getPlateRule(vehicleTypeId: number) {
  if (vehicleTypeId === 1) {
    return {
      pattern: /^[0-9]{2}-?[A-Za-z][A-Za-z0-9][ -]?[0-9]{4,5}$/,
      example: '59-C1 12345 or 59-AA 12345',
      label: 'motorbike',
    };
  }
  return {
    pattern: /^[0-9]{2}[A-Za-z]{1,2}-?[0-9]{4,5}$/,
    example: '59A-12345',
    label: 'car/SUV',
  };
}

/**
 * Auto-formats a raw license plate string according to Vietnamese plate rules
 * for the given vehicle type, preventing the user from typing invalid characters.
 */
function formatLicensePlateInput(rawValue: string, vehicleTypeId: number): string {
  const upper = String(rawValue ?? '').toUpperCase();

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

  if (vehicleTypeId === 1) {
    const compact = upper.replace(/[^0-9A-Z]/g, '').slice(0, 9);
    const area = compact.slice(0, 2).replace(/[^0-9]/g, '');
    const tail = compact.slice(2);
    const seriesFirst = tail.slice(0, 1).replace(/[^A-Z]/g, '');
    const seriesSecond = seriesFirst
      ? tail.slice(1, 2).replace(/[^A-Z0-9]/g, '')
      : '';
    const numbers = tail
      .slice(seriesFirst.length + seriesSecond.length)
      .replace(/[^0-9]/g, '')
      .slice(0, 5);
    let formatted = area;
    const series = seriesFirst + seriesSecond;
    if (series) formatted += '-' + series;
    if (numbers) formatted += ' ' + numbers;
    return formatted;
  }

  const compact = upper.replace(/[^0-9A-Z]/g, '').slice(0, 9);
  const area = compact.slice(0, 2).replace(/[^0-9]/g, '');
  const tail = compact.slice(2);
  const lettersMatch = tail.match(/^[A-Z]{0,2}/);
  const letters = lettersMatch ? lettersMatch[0] : '';
  const numbers = tail
    .slice(letters.length)
    .replace(/[^0-9]/g, '')
    .slice(0, 5);

  let formatted = area + letters;
  if (numbers && area.length === 2 && letters.length >= 1) {
    formatted += '-' + numbers;
  } else {
    formatted += numbers;
  }
  return formatted;
}

/**
 * MyPassesPage — Comprehensive self-service interface where registered customers can subscribe to
 * recurring monthly parking plans, temporarily pause subscriptions,
 * process duration extensions, or terminate existing passes.
 */
export default function MyPassesPage() {
  const navigate = useNavigate()
  const location = useLocation()
  const { isAuthenticated, token } = useCustomerAuth()

  const [plans, setPlans] = useState<MonthlyPlan[]>([])
  const [passes, setPasses] = useState<MonthlyPassRecord[]>([])
  const [loading, setLoading] = useState(true)
  const [actionLoading, setActionLoading] = useState<number | null>(null)

  // System configuration flag for VNPay payment gateway (false = Mock Sandbox, true = Real VNPay Sandbox)
  const USE_REAL_VNPAY = true

  // Modal purchasing states
  const [selectedPlan, setSelectedPlan] = useState<MonthlyPlan | null>(null)
  const [licensePlate, setLicensePlate] = useState('')
  const [purchaseLoading, setPurchaseLoading] = useState(false)
  const [vehicles, setVehicles] = useState<any[]>([])
  const [selectedVehicleId, setSelectedVehicleId] = useState<string>('new')

  const fetchVehicles = useCallback(async () => {
    if (isAuthenticated && token) {
      try {
        const res = await fetch(apiUrl('/api/v1/customer/auth/vehicles'), {
          headers: { 'Authorization': `Bearer ${token}` }
        })
        const data = await res.json()
        if (data.success && data.vehicles) {
          setVehicles(data.vehicles)
        }
      } catch (err) {
        console.error("Failed to fetch vehicles", err)
      }
    }
  }, [isAuthenticated, token])

  useEffect(() => {
    void fetchVehicles()
  }, [fetchVehicles])

  const eligibleVehicles = useMemo(() => {
    if (!selectedPlan) return []
    return vehicles.filter(v => v.vehicleTypeId === selectedPlan.vehicleTypeId)
  }, [vehicles, selectedPlan])

  useEffect(() => {
    if (selectedPlan) {
      const eligible = vehicles.filter(v => v.vehicleTypeId === selectedPlan.vehicleTypeId)
      if (eligible.length > 0) {
        setSelectedVehicleId(String(eligible[0].vehicleId))
        setLicensePlate(eligible[0].licensePlate)
      } else {
        setSelectedVehicleId('new')
        setLicensePlate('')
      }
    }
  }, [selectedPlan, vehicles])

  const handleVehicleSelect = (vehicleIdStr: string) => {
    setSelectedVehicleId(vehicleIdStr)
    setErrorMsg('')
    if (vehicleIdStr === 'new') {
      setLicensePlate('')
    } else {
      const found = vehicles.find(v => String(v.vehicleId) === vehicleIdStr)
      if (found) {
        setLicensePlate(found.licensePlate)
      }
    }
  }
  
  const [actionConfirmation, setActionConfirmation] = useState<PassActionConfirmation | null>(null)

  // Notifications and alerts
  const [errorMsg, setErrorMsg] = useState('')
  const [successMsg, setSuccessMsg] = useState('')
  const [overlayShow, setOverlayShow] = useState(false)
  const [overlayTitle, setOverlayTitle] = useState('Pass Activated Successfully!')
  const [overlaySubtitle, setOverlaySubtitle] = useState('Your vehicle is now eligible for 0 VND check-out waivers.')

  useEffect(() => {
    const result = new URLSearchParams(location.search).get('result')
    if (result === 'success') {
      setOverlayTitle('Payment Confirmed!')
      setOverlaySubtitle('Your monthly pass is active and the purchase price snapshot has been recorded.')
      setOverlayShow(true)
      window.setTimeout(() => setOverlayShow(false), 1800)
    } else if (result === 'renew-success') {
      setOverlayTitle('Renewal Payment Confirmed!')
      setOverlaySubtitle('Your monthly pass was extended by 30 days using the snapshotted renewal price.')
      setOverlayShow(true)
      window.setTimeout(() => setOverlayShow(false), 1800)
    } else if (result === 'renew-failed') {
      setErrorMsg('VNPay did not confirm the renewal payment. The monthly pass was not extended.')
    } else if (result === 'failed') {
      setErrorMsg('VNPay did not confirm the transaction. The pending pass was not activated.')
    }
    if (result) navigate(location.pathname, { replace: true })
  }, [location.pathname, location.search, navigate])

  // Redirect if guest
  useEffect(() => {
    if (!isAuthenticated) {
      navigate('/customer/login', { replace: true, state: { from: location.pathname } })
    }
  }, [isAuthenticated, navigate, location.pathname])

  const showToast = useCallback((msg: string, isError = false) => {
    if (isError) {
      setErrorMsg(msg)
      setTimeout(() => setErrorMsg(''), 5000)
    } else {
      setSuccessMsg(msg)
      setTimeout(() => setSuccessMsg(''), 4000)
    }
  }, [])

  // Load plans and customer passes from server
  const loadRecords = useCallback(async () => {
    setLoading(true)
    try {
      const resPlans = await fetch(apiUrl('/api/v1/monthly-pass/plans'))
      if (resPlans.ok) {
        const data = await resPlans.json()
        if (data.success) setPlans(data.plans || [])
      }

      if (token) {
        const resMy = await fetch(apiUrl('/api/v1/monthly-pass/my-passes'), {
          headers: { 'Authorization': `Bearer ${token}` },
        })
        if (resMy.ok) {
          const mData = await resMy.json()
          if (mData.success) setPasses(mData.passes || [])
        }
      }
    } catch {
      // Retain previous state on communication fail
    } finally {
      setLoading(false)
    }
  }, [token])

  useEffect(() => {
    if (isAuthenticated) void loadRecords()
  }, [isAuthenticated, loadRecords])

  // Purchase checkout handler; activation happens only after a verified VNPay callback.
  const handlePurchase = async (e: FormEvent) => {
    e.preventDefault()
    if (!selectedPlan) return
    const tempPattern = /^(?:[Tt][0-9]{2}|[Tt][Ee][Mm][Pp]|[Tt])[- ]?(?:[A-Za-z0-9.-]{4,12})$/
    const isTempPlate = tempPattern.test(licensePlate.trim())
    const rule = getPlateRule(selectedPlan.vehicleTypeId);
    if (!licensePlate.trim() || (!isTempPlate && !rule.pattern.test(licensePlate.trim()))) {
      setErrorMsg(`Please enter a valid Vietnamese ${rule.label} license plate (e.g., ${rule.example}) or a temporary plate (e.g., T51-123.45, TEMP-MATBIEN).`);
      return
    }

    if (isTempPlate) {
      const cleanInput = licensePlate.trim().toUpperCase().replace(/[^A-Z0-9]/g, '');
      const foundApproved = vehicles.some(v => {
        const cleanVPlate = (v.licensePlate || '').trim().toUpperCase().replace(/[^A-Z0-9]/g, '');
        return cleanVPlate === cleanInput && v.approved;
      });
      if (!foundApproved) {
        setErrorMsg("This temporary license plate is pending approval. You must wait for admin approval of your vehicle registration before you can register a monthly pass.");
        return
      }
    }

    setPurchaseLoading(true)
    setErrorMsg('')

    try {
      const payload = JSON.stringify({
        planId: selectedPlan.planId,
        licensePlate: licensePlate.trim().toUpperCase(),
        paymentMethod: 'VNPay_Sandbox',
      })

      const res = await fetch(apiUrl('/api/v1/monthly-pass/purchase'), {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${token || ''}`,
        },
        body: payload,
      })

      const data = await res.json()
      if (res.ok && data.success) {
        if (data.requiresRedirect && data.paymentUrl) {
          window.location.href = data.paymentUrl
          return
        }
        setOverlayTitle('Pass Activated Successfully!')
        setOverlaySubtitle('Your vehicle is now eligible for automated 0 VND check-out waivers.')
        setOverlayShow(true)
        setSelectedPlan(null)
        setLicensePlate('')
        setTimeout(() => {
          setOverlayShow(false)
          void loadRecords()
          void fetchVehicles()
        }, 1600)
      } else {
        setErrorMsg(data.message || 'Could not activate pass for this vehicle.')
      }
    } catch {
      setErrorMsg('Network connectivity failure during payment transaction.')
    } finally {
      setPurchaseLoading(false)
    }
  }

  // Handle temporary pass suspension (pause)
  const handleSuspend = async (pass: MonthlyPassRecord) => {
    setActionLoading(pass.passId)
    try {
      const payload = new URLSearchParams()
      payload.append('passId', String(pass.passId))

      const res = await fetch(apiUrl('/api/v1/monthly-pass/suspend'), {
        method: 'POST',
        headers: {
          'Content-Type': 'application/x-www-form-urlencoded',
          'Authorization': `Bearer ${token || ''}`,
        },
        body: payload.toString(),
      })
      const data = await res.json()
      if (data.success) {
        showToast(`Subscription ${pass.passCode} paused successfully.`)
        void loadRecords()
      } else {
        showToast(data.message || 'Could not pause subscription.', true)
      }
    } catch {
      showToast('Network error while pausing subscription.', true)
    } finally {
      setActionLoading(null)
    }
  }

  // Handle restoring pass from paused status
  const handleResume = async (pass: MonthlyPassRecord) => {
    setActionLoading(pass.passId)
    try {
      const payload = new URLSearchParams()
      payload.append('passId', String(pass.passId))

      const res = await fetch(apiUrl('/api/v1/monthly-pass/resume'), {
        method: 'POST',
        headers: {
          'Content-Type': 'application/x-www-form-urlencoded',
          'Authorization': `Bearer ${token || ''}`,
        },
        body: payload.toString(),
      })
      const data = await res.json()
      if (data.success) {
        showToast(`Subscription ${pass.passCode} reactivated successfully.`)
        void loadRecords()
      } else {
        showToast(data.message || 'Could not reactivate pass.', true)
      }
    } catch {
      showToast('Network error while reactivating subscription.', true)
    } finally {
      setActionLoading(null)
    }
  }

  const handlePayPending = async (pass: MonthlyPassRecord) => {
    const tempPattern = /^(?:[Tt][0-9]{2}|[Tt][Ee][Mm][Pp]|[Tt])[- ]?(?:[A-Za-z0-9.-]{4,12})$/
    const isTempPlate = tempPattern.test((pass.licensePlate || '').trim())
    if (isTempPlate) {
      const cleanInput = (pass.licensePlate || '').trim().toUpperCase().replace(/[^A-Z0-9]/g, '');
      const foundApproved = vehicles.some(v => {
        const cleanVPlate = (v.licensePlate || '').trim().toUpperCase().replace(/[^A-Z0-9]/g, '');
        return cleanVPlate === cleanInput && v.approved;
      });
      if (!foundApproved) {
        showToast("This temporary license plate is pending approval. You must wait for admin approval before you can pay for this monthly pass.", true)
        return
      }
    }

    setActionLoading(pass.passId)
    try {
      const activeToken = token || localStorage.getItem('sp_cust_token') || ''
      const payload = new URLSearchParams()
      payload.append('passId', String(pass.passId))

      const res = await fetch(apiUrl('/api/v1/monthly-pass/pay-pending'), {
        method: 'POST',
        headers: {
          'Content-Type': 'application/x-www-form-urlencoded',
          'Authorization': `Bearer ${activeToken}`,
        },
        body: payload.toString(),
      })
      const data = await res.json().catch(() => ({}))
      if (res.ok && data.success) {
        if (data.requiresRedirect && data.paymentUrl) {
          window.location.href = data.paymentUrl
          return
        }
      } else {
        showToast(data.message || 'Failed to initiate payment.', true)
      }
    } catch {
      showToast('Network error while initiating payment.', true)
    } finally {
      setActionLoading(null)
    }
  }

  // Handle duration renewal (+30 days)
  const handleRenew = async (pass: MonthlyPassRecord) => {
    setActionLoading(pass.passId)
    try {
      const payload = new URLSearchParams()
      payload.append('passId', String(pass.passId))
      payload.append('paymentMethod', 'VNPay_Sandbox')

      const res = await fetch(apiUrl('/api/v1/monthly-pass/renew'), {
        method: 'POST',
        headers: {
          'Content-Type': 'application/x-www-form-urlencoded',
          'Authorization': `Bearer ${token || ''}`,
        },
        body: payload.toString(),
      })
      const data = await res.json()
      if (data.success) {
        if (data.requiresRedirect && data.paymentUrl) {
          window.location.href = data.paymentUrl
          return
        }
        setOverlayTitle('Subscription Renewed!')
        const renewalPrice = Number(data.pass?.lastRenewalPrice || 0)
        setOverlaySubtitle(`Pass ${pass.passCode} was extended by 30 days${renewalPrice > 0 ? ` at the snapshotted price of ${renewalPrice.toLocaleString()} VND` : ''}.`)
        setOverlayShow(true)
        setTimeout(() => {
          setOverlayShow(false)
          void loadRecords()
        }, 1600)
      } else {
        showToast(data.message || 'Renewal transaction failed.', true)
      }
    } catch {
      showToast('Network communication error during renewal transaction.', true)
    } finally {
      setActionLoading(null)
    }
  }

  // Handle final cancellation / termination
  const handleCancel = async (pass: MonthlyPassRecord) => {
    setActionLoading(pass.passId)
    try {
      const activeToken = token || localStorage.getItem('sp_cust_token') || ''
      const payload = new URLSearchParams()
      payload.append('passId', String(pass.passId))
      payload.append('reason', 'Customer voluntary self-service termination')

      const res = await fetch(apiUrl('/api/v1/monthly-pass/deactivate'), {
        method: 'POST',
        headers: {
          'Content-Type': 'application/x-www-form-urlencoded',
          'Authorization': `Bearer ${activeToken}`,
        },
        body: payload.toString(),
      })
      const data = await res.json().catch(() => ({}))
      if (res.ok && data.success) {
        showToast(`Subscription ${pass.passCode} has been terminated.`)
        void loadRecords()
      } else {
        showToast(data.message || 'Could not terminate pass.', true)
      }
    } catch (err: any) {
      showToast(err?.message || 'Network error while processing cancellation.', true)
    } finally {
      setActionLoading(null)
    }
  }

  const confirmPassAction = () => {
    if (!actionConfirmation) return
    const { action, pass } = actionConfirmation
    setActionConfirmation(null)
    if (action === 'suspend') void handleSuspend(pass)
    if (action === 'renew') void handleRenew(pass)
    if (action === 'cancel') void handleCancel(pass)
  }

  const confirmationContent = actionConfirmation
    ? actionConfirmation.action === 'suspend'
      ? {
          icon: 'bi-pause-circle-fill',
          eyebrow: 'Pause subscription',
          title: 'Pause this monthly pass?',
          message: `Barrier check-in privileges for ${actionConfirmation.pass.passCode} will be disabled until you resume the pass.`,
          confirmLabel: 'Pause pass',
          tone: styles.confirmWarning,
        }
      : actionConfirmation.action === 'renew'
        ? {
            icon: 'bi-arrow-repeat',
            eyebrow: 'Renew subscription',
            title: 'Add 30 more days?',
            message: `Pay the snapshotted renewal price through VNPay Sandbox. The validity of ${actionConfirmation.pass.passCode} is extended only after a verified callback.`,
            confirmLabel: 'Pay & renew',
            tone: styles.confirmPrimary,
          }
        : {
            icon: 'bi-exclamation-triangle-fill',
            eyebrow: 'Permanent cancellation',
            title: 'Cancel this monthly pass?',
            message: `Subscription ${actionConfirmation.pass.passCode} will end immediately. Remaining validity will be forfeited without a refund.`,
            confirmLabel: 'Cancel subscription',
            tone: styles.confirmDanger,
          }
    : null

  return (
    <div className={styles.dashboardContainer}>
      <NavBar />
      <SuccessOverlay
        show={overlayShow}
        message={overlayTitle}
        subtitle={overlaySubtitle}
      />

      <header className={styles.dashboardHeader} style={{ padding: '2.5rem 0 2rem' }}>
        <div className="container">
          <div className="d-flex align-items-center justify-content-between flex-wrap gap-3">
            <div>
              <Link to="/customer/dashboard" className="text-white-50 text-decoration-none small mb-2 d-inline-block">
                <i aria-hidden="true" className="bi bi-arrow-left me-1"></i> Back to Dashboard
              </Link>
              <h1 className="text-white fw-bold fs-2 mb-0">Monthly Parking Passes</h1>
              <p className="text-white-50 mb-0">Subscribe once, park freely for 30 days with automated ANPR gate recognition.</p>
            </div>
          </div>
        </div>
      </header>

      <main className="container mt-4">
        {errorMsg && (
          <div className="alert alert-danger d-flex align-items-center mb-4 rounded-3 shadow-sm bg-danger bg-opacity-10 text-danger border-danger border-opacity-25" role="alert">
            <i aria-hidden="true" className="bi bi-exclamation-triangle-fill flex-shrink-0 me-3 fs-5"></i>
            <div>{errorMsg}</div>
          </div>
        )}
        {successMsg && (
          <div className="alert alert-success d-flex align-items-center mb-4 rounded-3 shadow-sm bg-success bg-opacity-10 text-success border-success border-opacity-25" role="alert">
            <i aria-hidden="true" className="bi bi-check-circle-fill flex-shrink-0 me-3 fs-5"></i>
            <div>{successMsg}</div>
          </div>
        )}

        {/* Active Subscriptions Repository */}
        {passes.length > 0 && (
          <section className="mb-5">
            <h2 className="fw-bold fs-4 mb-3 text-dark d-flex align-items-center gap-2">
              <i aria-hidden="true" className="bi bi-person-check-fill text-success"></i>
              Your Registered Subscriptions ({passes.length})
            </h2>
            <div className="card shadow-sm border-0 rounded-4 p-3 bg-white mb-4">
              <div className="table-responsive">
                <table className="table table-hover align-middle mb-0">
                  <thead className="table-light text-uppercase small text-secondary">
                    <tr>
                      <th className="ps-3 py-3 text-nowrap" style={{ minWidth: '170px' }}>Pass Code</th>
                      <th className="py-3 text-nowrap" style={{ minWidth: '140px' }}>Registered Plate</th>
                      <th className="py-3 text-nowrap" style={{ minWidth: '140px' }}>Vehicle Category</th>
                      <th className="py-3 text-nowrap" style={{ minWidth: '130px' }}>Valid Expiration</th>
                      <th className="py-3 text-nowrap" style={{ minWidth: '120px' }}>Payment Mode</th>
                      <th className="py-3 text-nowrap" style={{ minWidth: '120px' }}>Current State</th>
                      <th className="text-end pe-3 py-3 text-nowrap" style={{ minWidth: '190px' }}>Self-Service Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    {passes.map(p => {
                      const statusUp = p.status.toUpperCase()
                      const isProcessing = actionLoading === p.passId
                      return (
                        <tr key={p.passId}>
                          <td className="ps-3 font-monospace fw-bold text-dark text-nowrap" style={{ minWidth: '170px' }}>{p.passCode}</td>
                          <td className="text-nowrap" style={{ minWidth: '140px' }}><span className="badge bg-dark font-monospace fs-6 text-warning px-2 py-1">{p.licensePlate}</span></td>
                          <td className="text-secondary fw-semibold text-nowrap" style={{ minWidth: '140px' }}>{p.vehicleType}</td>
                          <td className="small text-muted text-nowrap" style={{ minWidth: '130px' }}>{p.endDate ? p.endDate.split(' ')[0] : 'N/A'}</td>
                          <td className="text-nowrap" style={{ minWidth: '120px' }}><span className="badge bg-secondary bg-opacity-10 text-secondary border px-2 py-1">{p.paymentMethod || 'ONLINE'}</span></td>
                          <td className="text-nowrap" style={{ minWidth: '120px' }}>
                            <span className={
                              statusUp === 'ACTIVE'
                                ? 'badge bg-success bg-opacity-10 text-success border border-success border-opacity-25 rounded-pill px-3 py-1'
                                : statusUp === 'SUSPENDED' || statusUp === 'PAUSED'
                                ? 'badge bg-warning bg-opacity-10 text-warning border border-warning border-opacity-25 rounded-pill px-3 py-1'
                                : 'badge bg-danger bg-opacity-10 text-danger border border-danger border-opacity-25 rounded-pill px-3 py-1'
                            }>
                              {p.status}
                            </span>
                          </td>
                          <td className="text-end pe-3">
                            <div className={styles.passActionGroup}>
                              {statusUp === 'PENDING_PAYMENT' && (
                                <button
                                  type="button"
                                  onClick={() => void handlePayPending(p)}
                                  className={`${styles.compactActionButton} ${styles.actionPrimary}`}
                                  disabled={isProcessing}
                                  aria-label="Pay outstanding balance"
                                  title="Pay outstanding balance"
                                >
                                  <i aria-hidden="true" className="bi bi-credit-card"></i>
                                  <span className={styles.actionButtonLabel}>Pay Now</span>
                                </button>
                              )}
                              {(statusUp === 'ACTIVE' || statusUp === 'SUSPENDED' || statusUp === 'PAUSED') && (
                                <>
                                  {statusUp === 'ACTIVE' ? (
                                    <button
                                      type="button"
                                      onClick={() => setActionConfirmation({ action: 'suspend', pass: p })}
                                      className={`${styles.compactActionButton} ${styles.actionWarning}`}
                                      disabled={isProcessing}
                                      aria-label="Pause subscription"
                                      title="Pause subscription"
                                    >
                                      <i aria-hidden="true" className="bi bi-pause-circle"></i>
                                      <span className={styles.actionButtonLabel}>Pause</span>
                                    </button>
                                  ) : (
                                    <button
                                      type="button"
                                      onClick={() => void handleResume(p)}
                                      className={`${styles.compactActionButton} ${styles.actionSuccess}`}
                                      disabled={isProcessing}
                                      aria-label="Resume subscription"
                                      title="Resume subscription"
                                    >
                                      <i aria-hidden="true" className="bi bi-play-circle"></i>
                                      <span className={styles.actionButtonLabel}>Resume</span>
                                    </button>
                                  )}
                                  <button
                                    type="button"
                                    onClick={() => setActionConfirmation({ action: 'renew', pass: p })}
                                    className={`${styles.compactActionButton} ${styles.actionPrimary}`}
                                    disabled={isProcessing}
                                    aria-label="Renew subscription for 30 days"
                                    title="Renew subscription for 30 days"
                                  >
                                    <i aria-hidden="true" className="bi bi-arrow-repeat"></i>
                                    <span className={styles.actionButtonLabel}>Renew +30d</span>
                                  </button>
                                  <button
                                    type="button"
                                    onClick={() => setActionConfirmation({ action: 'cancel', pass: p })}
                                    className={`${styles.compactActionButton} ${styles.actionDanger}`}
                                    disabled={isProcessing}
                                    aria-label="Cancel subscription"
                                    title="Cancel subscription"
                                  >
                                    <i aria-hidden="true" className="bi bi-x-circle"></i>
                                    <span className={styles.actionButtonLabel}>Cancel</span>
                                  </button>
                                </>
                              )}

                              {(statusUp === 'CANCELLED' || statusUp === 'INACTIVE' || statusUp === 'EXPIRED') && (
                                <span className="text-muted small fst-italic">No further actions available</span>
                              )}
                            </div>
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

        {/* Subscription Plan Selection */}
        <section id="plans">
          <h2 className={styles.sectionTitle}>
            <i aria-hidden="true" className="bi bi-ticket-detailed-fill text-primary"></i>
            Available Subscription Pricing Tiers
          </h2>

          {!loading && vehicles.length === 0 && (
            <div className="alert alert-info d-flex flex-wrap align-items-center justify-content-between gap-3 rounded-4 border-0 shadow-sm" role="status">
              <span>
                <i className="bi bi-info-circle-fill me-2" aria-hidden="true"></i>
                You can review all plans now. Register a vehicle before selecting <strong>Subscribe Now</strong>.
              </span>
              <Link to="/customer/dashboard?tab=vehicles" className="btn btn-sm btn-outline-primary rounded-pill px-3">
                Register Vehicle
              </Link>
            </div>
          )}

          {loading ? (
            <div className="text-center py-5">
              <div className="spinner-border text-primary" role="status"></div>
              <p className="text-muted mt-2">Fetching subscription pricing tiers…</p>
            </div>
          ) : (
            <div className={styles.planCardGrid}>
              {plans.map(p => (
                <div key={p.planId} className={styles.planCard}>
                  <h3 className={styles.planName}>{formatPlanName(p.planName, p.vehicleType)}</h3>
                  <div className={styles.planPrice}>
                    {(p.price || 0).toLocaleString()} <span>VND / month</span>
                  </div>
                  <p className={styles.planDesc}>{p.description || 'Standard recurring monthly parking privileges.'}</p>
                  <ul className={styles.planList}>
                    <li><i aria-hidden="true" className="bi bi-check2-circle"></i> Valid for <strong>{p.vehicleType || 'Motor vehicle'}</strong> classes</li>
                    <li><i aria-hidden="true" className="bi bi-check2-circle"></i> Instant 30-day digital pass activation</li>
                    <li><i aria-hidden="true" className="bi bi-check2-circle"></i> 0 VND automated ANPR checkout fees</li>
                    <li><i aria-hidden="true" className="bi bi-check2-circle"></i> Unlimited daily entry & exit events</li>
                  </ul>
                  <button
                    onClick={() => {
                      const hasMatchingVehicle = vehicles.some(v => v.vehicleTypeId === p.vehicleTypeId)
                      if (!hasMatchingVehicle) {
                        navigate('/customer/dashboard?tab=vehicles', {
                          state: { message: `Please register a ${p.vehicleType || 'vehicle'} before subscribing to the ${formatPlanName(p.planName, p.vehicleType)}.` }
                        })
                        return
                      }
                      setSelectedPlan(p)
                      setErrorMsg('')
                    }}
                    className={styles.purchaseBtn}
                  >
                    Subscribe Now
                  </button>
                </div>
              ))}
            </div>
          )}
        </section>
      </main>

      {actionConfirmation && confirmationContent && (
        <div className={styles.confirmBackdrop} role="presentation">
          <section
            className={`${styles.confirmDialog} ${confirmationContent.tone}`}
            role="alertdialog"
            aria-modal="true"
            aria-labelledby="pass-action-title"
            aria-describedby="pass-action-message"
          >
            <button
              type="button"
              className={styles.confirmClose}
              onClick={() => setActionConfirmation(null)}
              aria-label="Close confirmation"
            >
              <i aria-hidden="true" className="bi bi-x-lg"></i>
            </button>
            <div className={styles.confirmIcon}>
              <i aria-hidden="true" className={`bi ${confirmationContent.icon}`}></i>
            </div>
            <div className={styles.confirmEyebrow}>{confirmationContent.eyebrow}</div>
            <h2 id="pass-action-title" className={styles.confirmTitle}>{confirmationContent.title}</h2>
            <p id="pass-action-message" className={styles.confirmMessage}>{confirmationContent.message}</p>
            {actionConfirmation.action === 'renew' && (
              <div className="alert alert-primary text-start d-flex align-items-center gap-3 mb-3" role="status">
                <input type="radio" checked readOnly className="form-check-input mt-0" aria-label="VNPay Sandbox" />
                <div>
                  <strong className="d-block">VNPay Sandbox</strong>
                  <span className="small">Test payment; renewal activates only after VNPay confirms it.</span>
                </div>
              </div>
            )}
            <div className={styles.confirmActions}>
              <button
                type="button"
                className={styles.confirmCancelButton}
                onClick={() => setActionConfirmation(null)}
                autoFocus
              >
                Keep pass
              </button>
              <button type="button" className={styles.confirmSubmitButton} onClick={confirmPassAction}>
                {confirmationContent.confirmLabel}
              </button>
            </div>
          </section>
        </div>
      )}

      {/* Subscription Checkout Modal */}
      {selectedPlan && (
        <div className="modal d-block" style={{ backgroundColor: 'rgba(15, 23, 42, 0.65)', backdropFilter: 'blur(4px)', zIndex: 1050 }}>
          <div className="modal-dialog modal-dialog-centered">
            <div className="modal-content border-0 rounded-4 shadow-lg bg-white">
              <div className="modal-header border-bottom py-3 px-4">
                <h5 className="modal-title fw-bold text-dark fs-5 d-flex align-items-center gap-2">
                  <i aria-hidden="true" className="bi bi-shield-check text-success"></i>
                  Activate {formatPlanName(selectedPlan.planName, selectedPlan.vehicleType)}
                </h5>
                <button type="button" className="btn-close" onClick={() => setSelectedPlan(null)}></button>
              </div>
              
              <form onSubmit={handlePurchase}>
                <div className="modal-body p-4">
                  <div className="alert alert-info border-0 rounded-3 bg-info bg-opacity-10 text-info-emphasis d-flex align-items-center py-2 px-3 mb-4">
                    <i aria-hidden="true" className="bi bi-info-circle me-2 fs-5 flex-shrink-0"></i>
                    <span className="small">Your pass will activate instantly for 30 calendar days upon digital payment confirmation.</span>
                  </div>

                  {errorMsg && (
                    <div className="alert alert-danger border-0 rounded-3 py-2 px-3 small mb-3 d-flex align-items-center gap-2">
                      <i aria-hidden="true" className="bi bi-exclamation-triangle-fill flex-shrink-0"></i>
                      <div>{errorMsg}</div>
                    </div>
                  )}

                  {eligibleVehicles.length > 0 && (
                    <div className="mb-3">
                      <label htmlFor="vehicleSelect" className="form-label text-dark fw-bold small text-uppercase">Select Registered Vehicle</label>
                      <select
                        id="vehicleSelect"
                        className="form-select border-secondary-subtle"
                        value={selectedVehicleId}
                        onChange={(e) => handleVehicleSelect(e.target.value)}
                      >
                        {eligibleVehicles.map((v) => (
                          <option key={v.vehicleId} value={String(v.vehicleId)}>
                            {v.licensePlate} {v.model ? `(${v.model})` : ''}
                          </option>
                        ))}
                        <option value="new">-- Enter a different license plate --</option>
                      </select>
                    </div>
                  )}

                  <div className="mb-4">
                    <label htmlFor="purchasePlateInput" className="form-label text-dark fw-bold small text-uppercase">Vehicle License Plate <span className="text-danger">*</span></label>
                    <div className="input-group shadow-sm">
                      <span className="input-group-text bg-warning bg-opacity-25 text-dark fw-bold border-secondary-subtle">VN</span>
                      <input
                        id="purchasePlateInput"
                        type="text"
                        className="form-control bg-white text-dark font-monospace text-uppercase border-secondary-subtle"
                        placeholder={`e.g. ${getPlateRule(selectedPlan.vehicleTypeId).example}`}
                        value={licensePlate}
                        onChange={e => {
                          setLicensePlate(formatLicensePlateInput(e.target.value, selectedPlan.vehicleTypeId));
                          setErrorMsg('');
                        }}
                        aria-describedby="purchasePlateHint"
                        maxLength={15}
                        required
                      />
                    </div>
                    <div id="purchasePlateHint" className="form-text text-muted small mt-1">Must match a valid Vietnamese {getPlateRule(selectedPlan.vehicleTypeId).label} license plate or a temporary plate starting with T or TEMP (e.g. T51-123.45, TEMP-MATBIEN).</div>
                  </div>

                  <div className="mb-4">
                    <label className="form-label text-dark fw-bold small text-uppercase mb-2">Payment Method & Gateway</label>
                    <div className="d-flex flex-column gap-3">
                      {/* Explicit sandbox choice */}
                      <label className="p-3 rounded-3 border d-flex align-items-center gap-3 bg-primary bg-opacity-10 border-primary shadow-sm">
                        <input
                          type="radio"
                          name="payMethod"
                          checked={true}
                          readOnly
                          className="form-check-input mt-0"
                        />
                        <div>
                          <div className="fw-bold text-dark d-flex align-items-center gap-2">
                            <i aria-hidden="true" className="bi bi-credit-card-2-front text-warning fs-5"></i>
                            VNPay Sandbox
                          </div>
                          <div className="text-secondary small">Test payment through the VNPay sandbox; activation waits for a verified callback</div>
                        </div>
                      </label>
                    </div>
                  </div>

                  <div className="d-flex justify-content-between align-items-center pt-3 border-top mt-4">
                    <span className="text-secondary fw-semibold">Total Subscription Fee:</span>
                    <span className="fs-4 fw-bold text-success">{(selectedPlan.price || 0).toLocaleString()} VND</span>
                  </div>
                </div>

                <div className="modal-footer border-top px-4 py-3 bg-light rounded-bottom-4">
                  <button type="button" className="btn btn-outline-secondary rounded-pill px-4" onClick={() => setSelectedPlan(null)} disabled={purchaseLoading}>
                    Cancel
                  </button>
                  <button type="submit" className="btn btn-primary rounded-pill px-4 fw-bold d-flex align-items-center gap-2" disabled={purchaseLoading}>
                    {purchaseLoading ? <span className="spinner-border spinner-border-sm" role="status" /> : <i className="bi bi-wallet2" />}
                    <span>Pay in Sandbox & Activate ({(selectedPlan.price || 0).toLocaleString()} VND)</span>
                  </button>
                </div>
              </form>
            </div>
          </div>
        </div>
      )}
      <ParkingAssistantChat />
    </div>
  )
}
