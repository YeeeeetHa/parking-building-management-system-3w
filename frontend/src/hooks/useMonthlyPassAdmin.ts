import { useState, useEffect, useCallback, type FormEvent } from 'react'
import { useSearchParams } from 'react-router-dom'
import { requestJson } from '../pages/admin/adminApi'
import { ENDPOINTS } from '../api/endpoints'
import type { MonthlyPassRecord, PassPlanRecord, VehicleTypeOption } from '../types/monthlyPass'

const SEARCH_DEBOUNCE_MS = 300
const EMPTY_STATS = { active: 0, revenue: 0, total: 0 }

type PassDirectoryStats = {
  active: number
  revenue: number
  total: number
}

type PassListResponse = {
  success?: boolean
  passes?: MonthlyPassRecord[]
  page?: number
  pageSize?: number
  total?: number
  totalPages?: number
  stats?: PassDirectoryStats
  message?: string
}

function isAbortError(error: unknown) {
  return (
    (error instanceof DOMException && error.name === 'AbortError')
    || (error instanceof Error && error.name === 'AbortError')
  )
}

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
  const [debouncedSearch, setDebouncedSearch] = useState('')
  const [statusFilter, setStatusFilter] = useState('ALL')
  const [vehicleTypeFilter, setVehicleTypeFilter] = useState('ALL')
  const [paymentMethodFilter, setPaymentMethodFilter] = useState('ALL')
  const [startDateFilter, setStartDateFilter] = useState('')
  const [endDateFilter, setEndDateFilter] = useState('')
  const [minPriceFilter, setMinPriceFilter] = useState('')
  const [maxPriceFilter, setMaxPriceFilter] = useState('')
  const [page, setPage] = useState(1)
  const [pageSize, setPageSize] = useState(10)
  const [total, setTotal] = useState(0)
  const [totalPages, setTotalPages] = useState(0)
  const [stats, setStats] = useState<PassDirectoryStats>(EMPTY_STATS)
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
  const loadPasses = useCallback(async (silent = false, signal?: AbortSignal) => {
    if (!silent) setLoading(true)
    try {
      const params = new URLSearchParams()
      params.set('page', String(page))
      params.set('pageSize', String(pageSize))
      const query = debouncedSearch.trim()
      if (query) params.set('q', query)
      if (statusFilter && statusFilter !== 'ALL') params.set('status', statusFilter)
      if (vehicleTypeFilter && vehicleTypeFilter !== 'ALL') params.set('vehicleType', vehicleTypeFilter)
      if (paymentMethodFilter && paymentMethodFilter !== 'ALL') params.set('paymentMethod', paymentMethodFilter)
      if (startDateFilter) params.set('startDate', startDateFilter)
      if (endDateFilter) params.set('endDate', endDateFilter)
      if (minPriceFilter) params.set('minPrice', minPriceFilter)
      if (maxPriceFilter) params.set('maxPrice', maxPriceFilter)

      const data = await requestJson<PassListResponse>(`${ENDPOINTS.monthlyPasses.root}?${params.toString()}`, {
        method: 'GET',
        signal,
      })
      if (signal?.aborted) return
      if (data.success) {
        const nextPasses = Array.isArray(data.passes) ? data.passes : []
        setPasses(nextPasses)
        const nextTotal = typeof data.total === 'number' ? data.total : nextPasses.length
        setTotal(nextTotal)
        setTotalPages(typeof data.totalPages === 'number' ? data.totalPages : 0)
        if (data.stats) {
          setStats({
            active: data.stats.active ?? 0,
            revenue: data.stats.revenue ?? 0,
            total: data.stats.total ?? 0,
          })
        }
        if (nextPasses.length === 0 && page > 1 && nextTotal > 0) {
          setPage((current) => Math.max(1, current - 1))
        } else if (typeof data.page === 'number' && data.page !== page) {
          setPage(data.page)
        }
        setAlertMsg(current => current.type === 'danger' ? { message: '', type: 'success' } : current)
      } else {
        throw new Error(data.message || 'Could not load monthly pass repository.')
      }
    } catch (err: unknown) {
      if (isAbortError(err) || signal?.aborted) return
      const message = err instanceof Error && err.message === 'Failed to fetch'
        ? 'Cannot reach the monthly-pass service. Check that the backend is running, then select Refresh.'
        : err instanceof Error ? err.message : 'Server communication failed.'
      showAlert(message, 'danger')
    } finally {
      if (!signal?.aborted && !silent) setLoading(false)
    }
  }, [page, pageSize, debouncedSearch, statusFilter, vehicleTypeFilter, paymentMethodFilter, startDateFilter, endDateFilter, minPriceFilter, maxPriceFilter, showAlert])

  const loadPlans = useCallback(async (silent = false) => {
    if (!silent) setLoading(true)
    try {
      const data = await requestJson<{ success?: boolean; plans?: PassPlanRecord[]; message?: string }>(ENDPOINTS.monthlyPassPlans.root)
      if (data.success) {
        setPlans(data.plans || [])
        setAlertMsg(current => current.type === 'danger' ? { message: '', type: 'success' } : current)
      } else {
        throw new Error(data.message || 'Could not load subscription plans.')
      }
    } catch (err: unknown) {
      const message = err instanceof Error && err.message === 'Failed to fetch'
        ? 'Cannot reach the monthly-pass service. Check that the backend is running, then select Refresh.'
        : err instanceof Error ? err.message : 'Server communication failed.'
      showAlert(message, 'danger')
    } finally {
      if (!silent) setLoading(false)
    }
  }, [showAlert])

  const loadData = useCallback(async (silent = false) => {
    if (activeTab === 'passes') {
      await loadPasses(silent)
    } else {
      await loadPlans(silent)
    }
  }, [activeTab, loadPasses, loadPlans])

  // ── Fetch vehicle types on mount ───────────────────────────────────────
  useEffect(() => {
    async function fetchVehicleTypes() {
      try {
        const res = await requestJson<{ vehicleTypeId?: number; typeName?: string }[] | { success?: boolean; vehicleTypes?: VehicleTypeOption[] }>(ENDPOINTS.facility.vehicleTypes)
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

  useEffect(() => {
    const timer = window.setTimeout(() => setDebouncedSearch(searchTerm), SEARCH_DEBOUNCE_MS)
    return () => window.clearTimeout(timer)
  }, [searchTerm])

  useEffect(() => {
    setPage(1)
  }, [debouncedSearch, statusFilter, vehicleTypeFilter, paymentMethodFilter, startDateFilter, endDateFilter, minPriceFilter, maxPriceFilter, pageSize])

  useEffect(() => {
    if (activeTab !== 'passes') return
    const controller = new AbortController()
    void loadPasses(false, controller.signal)
    return () => controller.abort()
  }, [activeTab, loadPasses])

  useEffect(() => {
    if (activeTab !== 'plans') return
    void loadPlans()
  }, [activeTab, loadPlans])

  // ── Issue Modal ────────────────────────────────────────────────────────
  const openIssueModal = async () => {
    try {
      const data = await requestJson<{ success?: boolean; plans?: PassPlanRecord[] }>(ENDPOINTS.monthlyPassPlans.root)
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

      const res = await requestJson<{ success?: boolean; message?: string }>(ENDPOINTS.monthlyPasses.root, {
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

      const endpoint = editingPlan ? ENDPOINTS.monthlyPassPlans.byId(editingPlan.planId) : ENDPOINTS.monthlyPassPlans.root
      if (editingPlan) {
        payload.append('planId', String(editingPlan.planId))
      }

      const res = await requestJson<{ success?: boolean; message?: string }>(endpoint, {
        method: editingPlan ? 'PUT' : 'POST',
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

      const res = await requestJson<{ success?: boolean; message?: string }>(ENDPOINTS.monthlyPassPlans.byId(plan.planId), {
        method: 'PUT',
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

      const data = await requestJson<{ success?: boolean; message?: string }>(ENDPOINTS.monthlyPasses.action(pass.passId, 'deactivate'), {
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
    page, setPage,
    pageSize, setPageSize,
    total, totalPages,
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
    filteredPasses: passes,
    activeCount: stats.active,
    totalRevenue: stats.revenue,
    totalRecords: stats.total,
  }
}
