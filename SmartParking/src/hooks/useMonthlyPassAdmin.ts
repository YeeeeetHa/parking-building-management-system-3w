import { useState, useEffect, useCallback, type FormEvent } from 'react'
import { useSearchParams } from 'react-router-dom'
import { requestJson } from '../pages/admin/adminApi'
import type { MonthlyPassRecord, PassPlanRecord, VehicleTypeOption } from '../types/monthlyPass'

/* ── Default vehicle types (fallback when API is unavailable) ─────────────── */
const DEFAULT_VEHICLE_TYPES: VehicleTypeOption[] = [
  { vehicleTypeId: 1, typeName: 'Motorbike' },
  { vehicleTypeId: 2, typeName: 'Sedan' },
  { vehicleTypeId: 3, typeName: 'SUV' },
]

type MonthlyPassTab = 'passes' | 'plans'
const VALID_MONTHLY_TABS: MonthlyPassTab[] = ['passes', 'plans']

/* ── Hook ─────────────────────────────────────────────────────────────────── */

/**
 * useMonthlyPassAdmin — Consolidates all state, API calls, and handlers
 * for the Monthly Passes admin page into a single custom hook.
 */
export default function useMonthlyPassAdmin() {
  // ── Tab ────────────────────────────────────────────────────────────────
  const [searchParams, setSearchParams] = useSearchParams()
  const tabFromUrl = searchParams.get('tab') as MonthlyPassTab | null

  const [activeTab, setActiveTabState] = useState<MonthlyPassTab>(() => {
    if (tabFromUrl && VALID_MONTHLY_TABS.includes(tabFromUrl)) {
      return tabFromUrl
    }
    try {
      const saved = localStorage.getItem('admin_monthly_passes_tab') as MonthlyPassTab | null
      if (saved && VALID_MONTHLY_TABS.includes(saved)) {
        return saved
      }
    } catch {}
    return 'passes'
  })

  const setActiveTab = (tab: MonthlyPassTab) => {
    setActiveTabState(tab)
    try {
      localStorage.setItem('admin_monthly_passes_tab', tab)
    } catch {}
    setSearchParams(prev => {
      const next = new URLSearchParams(prev)
      next.set('tab', tab)
      return next
    }, { replace: true })
  }

  useEffect(() => {
    if (tabFromUrl && VALID_MONTHLY_TABS.includes(tabFromUrl) && tabFromUrl !== activeTab) {
      setActiveTabState(tabFromUrl)
      try {
        localStorage.setItem('admin_monthly_passes_tab', tabFromUrl)
      } catch {}
    }
  }, [tabFromUrl])

  // ── Repository state ───────────────────────────────────────────────────
  const [passes, setPasses] = useState<MonthlyPassRecord[]>([])
  const [plans, setPlans] = useState<PassPlanRecord[]>([])
  const [loading, setLoading] = useState(true)
  const [alertMsg, setAlertMsg] = useState<{ message: string; type: 'success' | 'danger' | 'warning' }>({ message: '', type: 'success' })

  // ── Passes filter state ────────────────────────────────────────────────
  const [searchTerm, setSearchTerm] = useState('')
  const [statusFilter, setStatusFilter] = useState('ALL')
  const [vehicleTypeFilter, setVehicleTypeFilter] = useState('ALL')
  const [paymentMethodFilter, setPaymentMethodFilter] = useState('ALL')
  const [startDateFilter, setStartDateFilter] = useState('')
  const [endDateFilter, setEndDateFilter] = useState('')
  const [minPriceFilter, setMinPriceFilter] = useState('')
  const [maxPriceFilter, setMaxPriceFilter] = useState('')
  const [processingId, setProcessingId] = useState<number | null>(null)

  // ── Issue modal state ──────────────────────────────────────────────────
  const [issueModalOpen, setIssueModalOpen] = useState(false)
  const [issuePlans, setIssuePlans] = useState<PassPlanRecord[]>([])
  const [issueIdentifier, setIssueIdentifier] = useState('')
  const [issuePlanId, setIssuePlanId] = useState('')
  const [issuePlate, setIssuePlate] = useState('')
  const [issuePayment, setIssuePayment] = useState('CASH')
  const [issueSubmitting, setIssueSubmitting] = useState(false)
  const [issueFormError, setIssueFormError] = useState('')

  // ── Plan modal state ───────────────────────────────────────────────────
  const [planModalOpen, setPlanModalOpen] = useState(false)
  const [editingPlan, setEditingPlan] = useState<PassPlanRecord | null>(null)
  const [planName, setPlanName] = useState('')
  const [planDesc, setPlanDesc] = useState('')
  const [planPrice, setPlanPrice] = useState('')
  const [planVehicleType, setPlanVehicleType] = useState('1')
  const [planSubmitting, setPlanSubmitting] = useState(false)
  const [planFormError, setPlanFormError] = useState('')

  // ── Vehicle types ──────────────────────────────────────────────────────
  const [vehicleTypes, setVehicleTypes] = useState<VehicleTypeOption[]>(DEFAULT_VEHICLE_TYPES)

  // ── Alert auto-dismiss ─────────────────────────────────────────────────
  const showAlert = useCallback((message: string, type: 'success' | 'danger' | 'warning') => {
    setAlertMsg({ message, type })
  }, [])

  useEffect(() => {
    if (!alertMsg.message) return
    const timer = window.setTimeout(() => setAlertMsg(m => ({ ...m, message: '' })), 4500)
    return () => window.clearTimeout(timer)
  }, [alertMsg.message])

  // ── Data loading ───────────────────────────────────────────────────────
  const loadData = useCallback(async (silent = false) => {
    if (!silent) setLoading(true)
    try {
      if (activeTab === 'passes') {
        const data = await requestJson<{ success?: boolean; passes?: MonthlyPassRecord[]; message?: string }>('/api/v1/monthly-pass/all')
        if (data.success) {
          setPasses(data.passes || [])
          setAlertMsg(current => current.type === 'danger' ? { message: '', type: 'success' } : current)
        } else {
          throw new Error(data.message || 'Could not load monthly pass repository.')
        }
      } else {
        const data = await requestJson<{ success?: boolean; plans?: PassPlanRecord[]; message?: string }>('/api/v1/monthly-pass/all-plans')
        if (data.success) {
          setPlans(data.plans || [])
          setAlertMsg(current => current.type === 'danger' ? { message: '', type: 'success' } : current)
        } else {
          throw new Error(data.message || 'Could not load subscription plans.')
        }
      }
    } catch (err: any) {
      const message = err?.message === 'Failed to fetch'
        ? 'Cannot reach the monthly-pass service. Check that the backend is running, then select Refresh.'
        : err?.message || 'Server communication failed.'
      showAlert(message, 'danger')
    } finally {
      setLoading(false)
    }
  }, [activeTab, showAlert])

  // ── Fetch vehicle types on mount ───────────────────────────────────────
  useEffect(() => {
    async function fetchVehicleTypes() {
      try {
        const res = await requestJson<{ vehicleTypeId?: number; typeName?: string }[] | { success?: boolean; vehicleTypes?: VehicleTypeOption[] }>('/api/v1/facility/vehicle-types')
        if (Array.isArray(res) && res.length > 0) {
          const valid = res.filter(v => v.vehicleTypeId != null && v.typeName).map(v => ({ vehicleTypeId: v.vehicleTypeId!, typeName: v.typeName! }))
          if (valid.length > 0) {
            setVehicleTypes(valid)
            setPlanVehicleType(String(valid[0].vehicleTypeId))
          }
        } else if (res && 'vehicleTypes' in res && Array.isArray(res.vehicleTypes) && res.vehicleTypes.length > 0) {
          setVehicleTypes(res.vehicleTypes)
          setPlanVehicleType(String(res.vehicleTypes[0].vehicleTypeId))
        }
      } catch {
        // Fallback to default vehicle options
      }
    }
    void fetchVehicleTypes()
  }, [])

  // ── Auto-load data ─────────────────────────────────────────────────────
  useEffect(() => {
    void loadData()
  }, [loadData])

  // ── Issue Modal ────────────────────────────────────────────────────────
  const openIssueModal = async () => {
    try {
      const data = await requestJson<{ success?: boolean; plans?: PassPlanRecord[] }>('/api/v1/monthly-pass/all-plans')
      const available = (data.plans || []).filter(p => p.isActive)
      setIssuePlans(available)
      if (available.length > 0) {
        setIssuePlanId(String(available[0].planId))
      }
    } catch {
      // Continue opening modal even if fetch lags
    }
    setIssueIdentifier('')
    setIssuePlate('')
    setIssuePayment('CASH')
    setIssueFormError('')
    setIssueModalOpen(true)
  }

  const handleIssueSubmit = async (e: FormEvent) => {
    e.preventDefault()
    if (!issuePlanId || !issuePlate.trim() || !issueIdentifier.trim()) {
      const message = 'Please fill in the customer email, subscription plan, and license plate.'
      setIssueFormError(message)
      showAlert(message, 'danger')
      return
    }
    setIssueFormError('')
    setIssueSubmitting(true)
    try {
      const payload = new URLSearchParams()
      payload.append('identifier', issueIdentifier.trim())
      payload.append('planId', issuePlanId)
      payload.append('licensePlate', issuePlate.trim().toUpperCase())
      payload.append('paymentMethod', issuePayment)

      const res = await requestJson<{ success?: boolean; message?: string }>('/api/v1/monthly-pass/staff-issue', {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: payload.toString(),
      })
      if (res.success) {
        showAlert(`Successfully issued monthly pass for vehicle ${issuePlate.toUpperCase()}.`, 'success')
        setIssueFormError('')
        setIssueModalOpen(false)
        if (activeTab === 'passes') void loadData(true)
      } else {
        throw new Error(res.message || 'Pass issuance rejected by server.')
      }
    } catch (err: any) {
      const message = err.message || 'Failed to issue administrative pass.'
      setIssueFormError(message)
      showAlert(message, 'danger')
    } finally {
      setIssueSubmitting(false)
    }
  }

  // ── Plan Modal ─────────────────────────────────────────────────────────
  const openPlanModal = (plan: PassPlanRecord | null = null) => {
    setEditingPlan(plan)
    if (plan) {
      setPlanName(plan.planName)
      setPlanDesc(plan.description || '')
      setPlanPrice(String(plan.price))
      setPlanVehicleType(String(plan.vehicleTypeId || 1))
    } else {
      setPlanName('')
      setPlanDesc('')
      setPlanPrice('1500000')
      setPlanVehicleType('1')
    }
    setPlanFormError('')
    setPlanModalOpen(true)
  }

  const handleSavePlan = async (e: FormEvent) => {
    e.preventDefault()
    const numericPrice = Number(planPrice)
    if (!planName.trim() || !planPrice || !Number.isFinite(numericPrice) || numericPrice <= 0) {
      const message = 'Plan name and a monthly price greater than 0 are required.'
      setPlanFormError(message)
      showAlert(message, 'danger')
      return
    }
    setPlanFormError('')
    setPlanSubmitting(true)
    try {
      const payload = new URLSearchParams()
      payload.append('planName', planName.trim())
      payload.append('description', planDesc.trim())
      payload.append('price', planPrice.trim())
      payload.append('vehicleTypeId', planVehicleType)

      const endpoint = editingPlan ? '/api/v1/monthly-pass/plan/update' : '/api/v1/monthly-pass/plan/create'
      if (editingPlan) {
        payload.append('planId', String(editingPlan.planId))
      }

      const res = await requestJson<{ success?: boolean; message?: string }>(endpoint, {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: payload.toString(),
      })
      if (res.success) {
        showAlert(`Subscription tier "${planName}" saved successfully.`, 'success')
        setPlanFormError('')
        setPlanModalOpen(false)
        if (activeTab === 'plans') void loadData(true)
      } else {
        throw new Error(res.message || 'Failed to save subscription plan.')
      }
    } catch (err: any) {
      const message = err.message || 'Error executing plan modification.'
      setPlanFormError(message)
      showAlert(message, 'danger')
    } finally {
      setPlanSubmitting(false)
    }
  }

  // ── Plan toggle ────────────────────────────────────────────────────────
  const handleTogglePlanStatus = async (plan: PassPlanRecord, makeActive: boolean) => {
    if (!window.confirm(`Are you certain you wish to mark tier "${plan.planName}" as ${makeActive ? 'ACTIVE' : 'INACTIVE'}?`)) {
      return
    }
    try {
      const payload = new URLSearchParams()
      payload.append('planId', String(plan.planId))
      payload.append('isActive', makeActive ? 'true' : 'false')

      const res = await requestJson<{ success?: boolean; message?: string }>('/api/v1/monthly-pass/plan/update', {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: payload.toString(),
      })
      if (res.success) {
        showAlert('Plan availability updated successfully.', 'success')
        void loadData(true)
      } else {
        throw new Error(res.message || 'Status modification rejected.')
      }
    } catch (err: any) {
      showAlert(err.message || 'Error modifying plan availability.', 'danger')
    }
  }

  // ── Pass deactivation ──────────────────────────────────────────────────
  const handleDeactivate = async (pass: MonthlyPassRecord) => {
    if (!window.confirm(`Are you sure you want to administratively terminate pass ${pass.passCode} for vehicle ${pass.licensePlate}?`)) {
      return
    }
    setProcessingId(pass.passId)
    try {
      const payload = new URLSearchParams()
      payload.append('passId', String(pass.passId))
      payload.append('reason', 'Administrative revocation by staff')

      const data = await requestJson<{ success?: boolean; message?: string }>('/api/v1/monthly-pass/deactivate', {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: payload.toString(),
      })
      if (data.success) {
        showAlert(`Pass ${pass.passCode} successfully deactivated.`, 'success')
        void loadData(true)
      } else {
        showAlert(data.message || 'Deactivation failed.', 'danger')
      }
    } catch {
      showAlert('Error processing deactivation request.', 'danger')
    } finally {
      setProcessingId(null)
    }
  }

  // ── Derived values ─────────────────────────────────────────────────────
  const filteredPasses = passes.filter(p => {
    const q = searchTerm.toLowerCase().trim()
    const matchesSearch = !q ||
                          p.passCode.toLowerCase().includes(q) ||
                          p.licensePlate.toLowerCase().includes(q) ||
                          (p.customerName || '').toLowerCase().includes(q) ||
                          (p.customerEmail || '').toLowerCase().includes(q)

    const matchesStatus = statusFilter === 'ALL' || p.status.toUpperCase() === statusFilter.toUpperCase()
    const matchesVehicleType = vehicleTypeFilter === 'ALL' || String(p.vehicleType).toUpperCase() === vehicleTypeFilter.toUpperCase()
    const matchesPaymentMethod = paymentMethodFilter === 'ALL' || String(p.paymentMethod).toUpperCase() === paymentMethodFilter.toUpperCase()

    let matchesDate = true
    if (startDateFilter) {
      const filterStart = new Date(startDateFilter).getTime()
      const passStart = p.startDate ? new Date(p.startDate).getTime() : 0
      if (passStart < filterStart) matchesDate = false
    }
    if (endDateFilter) {
      const filterEnd = new Date(endDateFilter).getTime() + 86400000
      const passEnd = p.endDate ? new Date(p.endDate).getTime() : 0
      if (passEnd > filterEnd) matchesDate = false
    }

    let matchesPrice = true
    const price = p.amountPaid ?? 0
    if (minPriceFilter) {
      const min = Number(minPriceFilter)
      if (Number.isFinite(min) && price < min) matchesPrice = false
    }
    if (maxPriceFilter) {
      const max = Number(maxPriceFilter)
      if (Number.isFinite(max) && price > max) matchesPrice = false
    }

    return matchesSearch && matchesStatus && matchesVehicleType && matchesPaymentMethod && matchesDate && matchesPrice
  })

  filteredPasses.sort((a, b) => {
    const timeA = a.createdAt ? new Date(a.createdAt).getTime() : (a.startDate ? new Date(a.startDate).getTime() : 0)
    const timeB = b.createdAt ? new Date(b.createdAt).getTime() : (b.startDate ? new Date(b.startDate).getTime() : 0)
    return timeB - timeA
  })

  const activeCount = passes.filter(p => p.status.toUpperCase() === 'ACTIVE').length
  const totalRevenue = passes.reduce((acc, p) => acc + (p.totalPaid ?? p.amountPaid ?? 0), 0)

  // ── Return ─────────────────────────────────────────────────────────────
  return {
    // Tab
    activeTab, setActiveTab,
    // Repository
    passes, plans, loading, alertMsg, loadData,
    // Passes filter
    searchTerm, setSearchTerm,
    statusFilter, setStatusFilter,
    vehicleTypeFilter, setVehicleTypeFilter,
    paymentMethodFilter, setPaymentMethodFilter,
    startDateFilter, setStartDateFilter,
    endDateFilter, setEndDateFilter,
    minPriceFilter, setMinPriceFilter,
    maxPriceFilter, setMaxPriceFilter,
    processingId,
    handleDeactivate,
    // Issue modal
    issueModalOpen, setIssueModalOpen, issuePlans,
    issueIdentifier, setIssueIdentifier, issuePlanId, setIssuePlanId,
    issuePlate, setIssuePlate, issuePayment, setIssuePayment,
    issueSubmitting, issueFormError,
    openIssueModal, handleIssueSubmit,
    // Plan modal
    planModalOpen, setPlanModalOpen, editingPlan,
    planName, setPlanName, planDesc, setPlanDesc,
    planPrice, setPlanPrice, planVehicleType, setPlanVehicleType,
    planSubmitting, planFormError,
    openPlanModal, handleSavePlan,
    // Plan toggle
    handleTogglePlanStatus,
    // Vehicle types
    vehicleTypes,
    // Derived
    filteredPasses, activeCount, totalRevenue,
  }
}
