import { useState, useEffect, useMemo, useTransition, type FormEvent } from 'react'
import { requestJson } from '../adminApi'
import { Modal, ModalHeader, ModalFooter, ThSort } from '../adminShared'
import { ENDPOINTS } from '../../../api/endpoints'
import { useSlotSelection } from './useSlotSelection'
import { formatPaymentMethodLabel } from '../../../utils/paymentMethod'
import type { Building, Floor, Area, Slot, VehicleType, SlotFutureBooking } from './types'

interface Props {
  buildings?: Building[]
  floors: Floor[]
  areas: Area[]
  slots: Slot[]
  vehicleTypes: VehicleType[]
  onRefresh: () => Promise<void>
  showAlert: (message: string, type?: 'danger' | 'success') => void
}

interface SlotCrud {
  modalOpen: boolean
  editing: Slot | null
  openCreate: () => void
  openEdit: (s: Slot) => void
  close: () => void
  submit: (e: FormEvent) => Promise<void>
  remove: (id?: number) => Promise<void>
  handleDeactivate: (s: Slot) => Promise<void>
  handleReactivate: (s: Slot) => Promise<void>
  quickSetStatus: (s: Slot, newStatus: 'Available' | 'Maintenance' | 'Disabled') => Promise<void>
}

/* ── Slot CRUD Hook ──────────────────────────────────────────────── */

function useSlotCrud(vehicleTypes: VehicleType[], onRefresh: () => Promise<void>, showAlert: Props['showAlert']): SlotCrud {
  const [modalOpen, setModalOpen] = useState(false)
  const [editing, setEditing] = useState<Slot | null>(null)

  async function submit(e: FormEvent) {
    e.preventDefault()
    const values = Object.fromEntries(new FormData(e.currentTarget as HTMLFormElement).entries()) as any

    if (editing?.slotId) {
      // When editing an existing slot, preserve its physical location and vehicle specification
      values.slotId = editing.slotId
      if (editing.areaId != null) values.areaId = editing.areaId
      if (editing.vehicleTypeId != null) values.vehicleTypeId = editing.vehicleTypeId
      if (editing.slotType) values.slotType = editing.slotType
    } else {
      const chosenVtId = values.vehicleTypeId ? Number(values.vehicleTypeId) : undefined
      const matchedVt = vehicleTypes.find(v => v.vehicleTypeId === chosenVtId)
      if (matchedVt) {
        values.slotType = matchedVt.typeName
      }
    }

    if (values.status === 'Disabled') {
      values.isActive = 'false'
      values.status = 'Available'
    } else if (values.status === 'Maintenance') {
      values.isActive = 'true'
      values.status = 'Maintenance'
    } else if (values.status === 'Available') {
      values.isActive = 'true'
      values.status = 'Available'
    }

    try {
      if (editing?.slotId) {
        await requestJson(ENDPOINTS.facility.slotById(editing.slotId), {
          method: 'PUT',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: new URLSearchParams(values),
        })
        showAlert('Slot updated successfully', 'success')
      } else {
        await requestJson(ENDPOINTS.facility.slots, {
          method: 'POST',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: new URLSearchParams(values),
        })
        showAlert('Slot created successfully', 'success')
      }
      setModalOpen(false)
      setEditing(null)
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : 'Failed to save slot', 'danger')
    }
  }

  async function remove(id?: number) {
    if (!id) return
    if (!confirm('Permanently delete this slot from database? This action is irreversible.')) return
    try {
      await requestJson(ENDPOINTS.facility.slotById(id), { method: 'DELETE' })
      showAlert('Slot deleted successfully', 'success')
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : 'Failed to delete slot', 'danger')
    }
  }

  async function handleDeactivate(s: Slot) {
    if (!s.slotId) return
    const rawSt = (s.status || '').trim().toUpperCase()
    const isOccupiedOrReserved = rawSt === 'OCCUPIED' || rawSt === 'RESERVED' || s.hasFutureBooking || Boolean(s.futureBooking)

    const confirmMsg = isOccupiedOrReserved
      ? `⚠️ Slot '${s.slotCode}' is currently occupied or reserved.\n\nDeactivating it will keep the current session active until checkout/completion, but will block any future bookings or walk-in entries afterward.\n\nDo you want to proceed?`
      : `Are you sure you want to deactivate slot '${s.slotCode}'? It will be marked as inactive and blocked from new reservations.`

    if (!confirm(confirmMsg)) return
    try {
      const params = new URLSearchParams()
      params.append('slotId', String(s.slotId))
      params.append('isActive', 'false')
      await requestJson(ENDPOINTS.facility.slotById(s.slotId), {
        method: 'PUT',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: params,
      })
      showAlert(`Slot ${s.slotCode} deactivated successfully${isOccupiedOrReserved ? ' (active session will finish normally)' : ''}`, 'success')
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : 'Failed to deactivate slot', 'danger')
    }
  }

  async function handleReactivate(s: Slot) {
    if (!s.slotId) return
    const rawSt = (s.status || '').trim().toUpperCase()
    const isOccupiedOrReserved = rawSt === 'OCCUPIED' || rawSt === 'RESERVED' || s.hasFutureBooking || Boolean(s.futureBooking)

    if (!confirm(`Reactivate slot '${s.slotCode}' for future bookings and standard operations?`)) return
    try {
      const params = new URLSearchParams()
      params.append('slotId', String(s.slotId))
      params.append('isActive', 'true')
      if (!isOccupiedOrReserved) {
        params.append('status', 'Available')
      }
      await requestJson(ENDPOINTS.facility.slotById(s.slotId), {
        method: 'PUT',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: params,
      })
      showAlert(`Slot ${s.slotCode} reactivated successfully`, 'success')
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : 'Failed to reactivate slot', 'danger')
    }
  }

  async function quickSetStatus(s: Slot, newStatus: 'Available' | 'Maintenance' | 'Disabled') {
    if (!s.slotId) return
    const rawSt = (s.status || '').trim().toUpperCase()
    if (rawSt === 'OCCUPIED' && newStatus !== 'Available') {
      showAlert('Cannot change an occupied slot directly to maintenance or disabled. Release to Available first.', 'danger')
      return
    }
    try {
      const params = new URLSearchParams()
      params.append('slotId', String(s.slotId))
      if (newStatus === 'Disabled') {
        params.append('isActive', 'false')
      } else {
        params.append('isActive', 'true')
        params.append('status', newStatus)
      }
      await requestJson(ENDPOINTS.facility.slotById(s.slotId), {
        method: 'PUT',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: params,
      })
      showAlert(`Slot ${s.slotCode} status changed to ${newStatus}`, 'success')
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : 'Failed to update slot status', 'danger')
    }
  }

  return {
    modalOpen, editing,
    openCreate: () => { setEditing(null); setModalOpen(true) },
    openEdit: (s: Slot) => {
      const rawSt = (s.status || '').trim().toUpperCase()
      if (rawSt === 'OCCUPIED' || rawSt === 'RESERVED' || s.hasFutureBooking || Boolean(s.futureBooking)) {
        showAlert(`Cannot edit slot '${s.slotCode}' while an active occupancy or reservation is attached.`, 'danger')
        return
      }
      if (s.isActive === false) {
        showAlert(`Cannot edit an inactive slot ('${s.slotCode}'). Reactivate it first.`, 'danger')
        return
      }
      setEditing(s)
      setModalOpen(true)
    },
    close: () => setModalOpen(false),
    submit, remove, handleDeactivate, handleReactivate, quickSetStatus,
  }
}

/* ── Vehicle Type & Status Helpers ───────────────────────────────── */

function formatSlotVehicleType(type?: string): { name: string; icon: string } {
  const t = (type || 'Standard').trim()
  if (/motorbike|xe\s*m[áa]y/i.test(t)) return { name: 'Motorbike', icon: 'bi-bicycle' }
  if (/sedan/i.test(t)) return { name: 'Sedan', icon: 'bi-car-front' }
  if (/suv|truck|xe\s*t[ảa]i/i.test(t)) return { name: 'SUV / Truck', icon: 'bi-truck' }
  if (/ev|electric/i.test(t)) return { name: 'EV Charging', icon: 'bi-lightning-charge-fill' }
  return { name: t, icon: 'bi-p-square' }
}

function formatCountdown(minutesUntilStart?: number): string {
  if (minutesUntilStart == null) return 'Soon'
  const absMins = Math.abs(minutesUntilStart)
  if (absMins === 0) return 'Now'
  if (absMins < 60) return `${absMins}m`
  if (absMins < 1440) {
    const hours = Math.floor(absMins / 60)
    const mins = absMins % 60
    return mins > 0 ? `${hours}h ${mins}m` : `${hours}h`
  }
  const days = Math.floor(absMins / 1440)
  const remHours = Math.floor((absMins % 1440) / 60)
  return remHours > 0 ? `${days}d ${remHours}h` : `${days}d`
}

function getStatusBadge(status?: string, isActive?: boolean, hasFutureBooking?: boolean, futureBooking?: SlotFutureBooking) {
  const s = (status || 'AVAILABLE').toUpperCase()
  const isInactive = isActive === false

  // 1. Occupied status always takes priority (even if deactivated)
  if (s === 'OCCUPIED') {
    return {
      label: 'Occupied',
      tableLabel: isInactive ? 'Occupied (Inactive)' : 'Occupied',
      fullLabel: hasFutureBooking && futureBooking
        ? `Occupied (Next in ${formatCountdown(futureBooking.minutesUntilStart)})${isInactive ? ' [Inactive]' : ''}`
        : isInactive ? 'Occupied (Inactive)' : 'Occupied',
      badgeClass: isInactive ? 'bg-danger text-white opacity-85' : 'bg-danger text-white',
      tableBadgeClass: isInactive ? 'bg-danger text-white opacity-85' : 'bg-danger text-white',
      cardClass: 'border-danger-subtle bg-danger-subtle text-danger-emphasis',
      cardStyle: isInactive ? { opacity: 0.85, borderStyle: 'dashed' } : undefined,
      dotColor: '#dc3545',
      isUpcoming: false,
      isOccupied: true,
      hasFutureWarning: Boolean(hasFutureBooking && futureBooking),
      futureCountdown: hasFutureBooking && futureBooking ? formatCountdown(futureBooking.minutesUntilStart) : undefined,
    }
  }

  // 2. Reserved status (Future countdown, Awaiting Arrival, Overdue arrival, or Manual Hold)
  if (s === 'RESERVED') {
    const mins = futureBooking?.minutesUntilStart
    const hasBooking = Boolean(futureBooking && mins != null)
    const isFuture = hasBooking && mins! > 0
    const isOverdue = hasBooking && mins! < 0 && Math.abs(mins!) > 15
    const isAwaiting = hasBooking && mins! <= 0 && Math.abs(mins!) <= 15

    if (isFuture) {
      const cd = formatCountdown(mins)
      return {
        label: `in ${cd}`,
        tableLabel: isInactive ? 'Reserved (Inactive)' : 'Reserved',
        fullLabel: `Reserved (in ${cd})${isInactive ? ' [Inactive]' : ''}`,
        badgeClass: isInactive ? 'bg-warning-subtle text-dark border border-warning fw-bold opacity-85' : 'bg-warning text-dark border border-warning fw-bold',
        tableBadgeClass: 'bg-warning text-dark border border-warning fw-semibold',
        badgeStyle: { backgroundColor: '#fef08a' },
        tableBadgeStyle: { backgroundColor: '#fef08a' },
        cardClass: 'border-warning-subtle bg-warning-subtle text-warning-emphasis',
        cardStyle: {
          borderColor: isInactive ? '#ca8a04' : '#fde047',
          backgroundColor: '#fefce8',
          ...(isInactive ? { opacity: 0.85, borderStyle: 'dashed' } : {}),
        },
        dotColor: '#eab308',
        isUpcoming: false,
        futureCountdown: cd,
      }
    }

    if (isOverdue) {
      const overdueCd = formatCountdown(mins)
      return {
        label: `Overdue (+${overdueCd})`,
        tableLabel: isInactive ? 'Overdue Arrival (Inactive)' : 'Overdue Arrival',
        fullLabel: `Overdue Reservation (+${overdueCd})${isInactive ? ' [Inactive]' : ''}`,
        badgeClass: 'text-white fw-bold shadow-sm',
        tableBadgeClass: 'text-white fw-semibold shadow-sm',
        badgeStyle: { backgroundColor: '#ea580c', borderColor: '#c2410c' },
        tableBadgeStyle: { backgroundColor: '#ea580c', borderColor: '#c2410c' },
        cardClass: 'border-danger-subtle bg-danger-subtle text-danger-emphasis',
        cardStyle: {
          borderColor: '#fdba74',
          backgroundColor: '#fff7ed',
          ...(isInactive ? { opacity: 0.85, borderStyle: 'dashed' } : {}),
        },
        dotColor: '#ea580c',
        isUpcoming: false,
        isOverdue: true,
        overdueCountdown: overdueCd,
      }
    }

    if (isAwaiting) {
      return {
        label: 'Awaiting',
        tableLabel: isInactive ? 'Awaiting Arrival (Inactive)' : 'Awaiting Arrival',
        fullLabel: `Reserved (Awaiting Arrival)${isInactive ? ' [Inactive]' : ''}`,
        badgeClass: 'bg-warning text-dark border border-warning fw-bold',
        tableBadgeClass: 'bg-warning text-dark border border-warning fw-semibold',
        badgeStyle: { backgroundColor: '#fde047' },
        tableBadgeStyle: { backgroundColor: '#fde047' },
        cardClass: 'border-warning-subtle bg-warning-subtle text-warning-emphasis',
        cardStyle: {
          borderColor: '#fde047',
          backgroundColor: '#fefce8',
          ...(isInactive ? { opacity: 0.85, borderStyle: 'dashed' } : {}),
        },
        dotColor: '#eab308',
        isUpcoming: false,
        isAwaiting: true,
      }
    }

    // Manual hold / unattached
    return {
      label: isInactive ? 'Reserved' : 'Reserved',
      tableLabel: isInactive ? 'Reserved (Inactive)' : 'Reserved',
      fullLabel: isInactive ? 'Reserved (Inactive)' : 'Reserved',
      badgeClass: 'bg-warning-subtle text-warning-emphasis border border-warning-subtle fw-semibold',
      tableBadgeClass: 'bg-warning-subtle text-warning-emphasis border border-warning-subtle fw-semibold',
      cardClass: 'border-warning-subtle bg-warning-subtle text-warning-emphasis',
      cardStyle: {
        borderColor: '#fde047',
        backgroundColor: '#fefce8',
        ...(isInactive ? { opacity: 0.85, borderStyle: 'dashed' } : {}),
      },
      dotColor: '#eab308',
      isUpcoming: false,
    }
  }

  // 3. Upcoming Reservation attached to slot (whether Available or Inactive)
  if (hasFutureBooking && futureBooking) {
    const mins = futureBooking.minutesUntilStart
    const isOverdue = mins != null && mins < 0 && Math.abs(mins) > 15
    const cd = formatCountdown(mins)
    if (isOverdue) {
      return {
        label: `Overdue (+${cd})`,
        tableLabel: isInactive ? 'Overdue Arrival (Inactive)' : (s === 'AVAILABLE' ? 'Available' : s),
        fullLabel: `${s} (Overdue Reservation +${cd})${isInactive ? ' [Inactive]' : ''}`,
        badgeClass: 'text-white fw-bold shadow-sm',
        tableBadgeClass: isInactive ? 'bg-secondary text-white' : 'bg-success-subtle text-success border border-success-subtle',
        badgeStyle: { backgroundColor: '#ea580c', borderColor: '#c2410c' },
        cardClass: 'border-danger-subtle bg-danger-subtle text-danger-emphasis',
        cardStyle: {
          borderColor: '#fdba74',
          backgroundColor: '#fff7ed',
          ...(isInactive ? { opacity: 0.85, borderStyle: 'dashed' } : {}),
        },
        dotColor: '#ea580c',
        isUpcoming: true,
        isOverdue: true,
        overdueCountdown: cd,
      }
    }
    return {
      label: `in ${cd}`,
      tableLabel: isInactive ? 'Reserved (Inactive)' : (s === 'AVAILABLE' ? 'Available' : s),
      fullLabel: `${s} (Upcoming in ${cd})${isInactive ? ' [Inactive]' : ''}`,
      badgeClass: 'bg-warning text-dark border border-warning fw-bold',
      tableBadgeClass: isInactive ? 'bg-secondary text-white' : 'bg-success-subtle text-success border border-success-subtle',
      badgeStyle: { backgroundColor: '#fef08a' },
      cardClass: 'border-warning-subtle bg-warning-subtle text-warning-emphasis',
      cardStyle: {
        borderColor: isInactive ? '#ca8a04' : '#fde047',
        backgroundColor: '#fefce8',
        ...(isInactive ? { opacity: 0.85, borderStyle: 'dashed' } : {}),
      },
      dotColor: '#eab308',
      isUpcoming: true,
      futureCountdown: cd,
    }
  }

  // 4. Inactive / disabled status (when not currently occupied or reserved)
  if (isInactive) {
    return {
      label: 'Inactive',
      tableLabel: 'Inactive',
      fullLabel: 'Inactive',
      badgeClass: 'bg-secondary text-white',
      tableBadgeClass: 'bg-secondary text-white',
      cardClass: 'border-secondary-subtle bg-light opacity-75',
      dotColor: '#6c757d',
      isUpcoming: false,
    }
  }

  // 5. Maintenance
  if (s === 'MAINTENANCE') {
    return {
      label: 'Maintenance',
      tableLabel: 'Maintenance',
      fullLabel: 'Maintenance',
      badgeClass: 'text-white',
      tableBadgeClass: 'text-white',
      badgeStyle: { backgroundColor: '#7c3aed' },
      tableBadgeStyle: { backgroundColor: '#7c3aed' },
      cardClass: 'border-purple-subtle bg-purple-subtle',
      cardStyle: { borderColor: '#c4b5fd', backgroundColor: '#faf5ff' },
      dotColor: '#7c3aed',
      isUpcoming: false,
    }
  }

  return {
    label: 'Available',
    tableLabel: 'Available',
    fullLabel: 'Available',
    badgeClass: 'bg-success-subtle text-success border border-success-subtle',
    tableBadgeClass: 'bg-success-subtle text-success border border-success-subtle',
    cardClass: 'border-success-subtle bg-white',
    dotColor: '#16a34a',
    isUpcoming: false,
  }
}

function formatFullDateTime(dateStr?: string): string {
  if (!dateStr) return '—'
  const d = new Date(dateStr)
  if (isNaN(d.getTime())) return dateStr
  const pad = (n: number) => String(n).padStart(2, '0')
  const y = d.getFullYear()
  const m = pad(d.getMonth() + 1)
  const day = pad(d.getDate())
  const hr = pad(d.getHours())
  const min = pad(d.getMinutes())
  const sec = pad(d.getSeconds())
  return `${day}/${m}/${y} ${hr}:${min}:${sec}`
}

/* ── Main Tab Component ──────────────────────────────────────────── */

export default function SlotManagementTab({
  buildings,
  floors,
  areas,
  slots,
  vehicleTypes,
  onRefresh,
  showAlert,
}: Props) {
  const concreteVehicleTypes = useMemo(() => {
    return vehicleTypes.filter(
      v => !v.typeName.toLowerCase().includes('hybrid') && !v.typeName.toLowerCase().includes('multi-vehicle') && v.isActive !== false
    )
  }, [vehicleTypes])

  const sel = useSlotSelection(areas, slots, onRefresh, showAlert)
  const slotCrud = useSlotCrud(vehicleTypes, onRefresh, showAlert)

  // View mode: 'grid' vs 'table'
  const [viewMode, setViewMode] = useState<'grid' | 'table'>('grid')

  // Slot Sorting State
  const [slotSortKey, setSlotSortKey] = useState<string>('slotCode')
  const [slotSortDir, setSlotSortDir] = useState<'asc' | 'desc'>('asc')

  const handleSlotSort = (key: string) => {
    if (slotSortKey === key) {
      setSlotSortDir(prev => (prev === 'asc' ? 'desc' : 'asc'))
    } else {
      setSlotSortKey(key)
      setSlotSortDir('asc')
    }
  }

  // Search & Filter States
  const [slotSearchQuery, setSlotSearchQuery] = useState('')
  const [plateSearchQuery, setPlateSearchQuery] = useState('')
  const [customerSearchQuery, setCustomerSearchQuery] = useState('')
  const [selectedBuildingFilter, setSelectedBuildingFilter] = useState<number | 'ALL'>('ALL')
  const [selectedStatusFilter, setSelectedStatusFilter] = useState<string>('ALL')
  const [selectedVehicleTypeFilter, setSelectedVehicleTypeFilter] = useState<string>('ALL')

  const hasActiveFilters = Boolean(
    slotSearchQuery ||
    plateSearchQuery ||
    customerSearchQuery ||
    selectedBuildingFilter !== 'ALL' ||
    sel.selectedZoneFilter !== 'ALL' ||
    selectedStatusFilter !== 'ALL' ||
    selectedVehicleTypeFilter !== 'ALL' ||
    slotSortKey !== 'slotCode' ||
    slotSortDir !== 'asc'
  )

  const resetFilters = () => {
    setSlotSearchQuery('')
    setPlateSearchQuery('')
    setCustomerSearchQuery('')
    setSelectedBuildingFilter('ALL')
    sel.setSelectedZoneFilter('ALL')
    setSelectedStatusFilter('ALL')
    setSelectedVehicleTypeFilter('ALL')
    setSlotSortKey('slotCode')
    setSlotSortDir('asc')
  }

  // Collapsible zone containers (closed by default)
  const [expandedZoneIds, setExpandedZoneIds] = useState<Set<number | 'unassigned'>>(new Set())

  // Modals state
  const [bulkAddModalOpen, setBulkAddModalOpen] = useState(false)
  const [selectedBulkAreaId, setSelectedBulkAreaId] = useState<number | ''>('')
  const [selectedSingleAreaId, setSelectedSingleAreaId] = useState<number | ''>('')
  const [isRefreshing, setIsRefreshing] = useState(false)
  const [, startTransition] = useTransition()
  const [lastRefreshedAt, setLastRefreshedAt] = useState<Date>(new Date())

  // Slot active session inspection state (Full modal)
  const [sessionModalSlot, setSessionModalSlot] = useState<Slot | null>(null)
  const [sessionData, setSessionData] = useState<any | null>(null)
  const [loadingSession, setLoadingSession] = useState<boolean>(false)

  // Auto-refresh background polling (30s)
  useEffect(() => {
    const timer = setInterval(() => {
      onRefresh()
        .then(() => setLastRefreshedAt(new Date()))
        .catch(() => {})
    }, 30000)
    return () => clearInterval(timer)
  }, [onRefresh])

  const handleManualRefresh = () => {
    setIsRefreshing(true)
    startTransition(() => {
      onRefresh()
        .then(() => {
          setLastRefreshedAt(new Date())
          showAlert('Slot statuses synchronized', 'success')
        })
        .catch(err => showAlert(err instanceof Error ? err.message : 'Refresh failed', 'danger'))
        .finally(() => setIsRefreshing(false))
    })
  }

  async function openSessionModal(s: Slot) {
    if (!s.slotId) return
    setSessionModalSlot(s)
    setSessionData(null)
    setLoadingSession(true)
    try {
      const res = await requestJson<any>(ENDPOINTS.facility.slotSession(s.slotId))
      if (res && res.session) {
        setSessionData(res.session)
      } else {
        setSessionData(null)
      }
    } catch {
      setSessionData(null)
    } finally {
      setLoadingSession(false)
    }
  }

  // Toggle zone expansion
  const toggleZoneExpansion = (zoneKey: number | 'unassigned') => {
    setExpandedZoneIds(prev => {
      const next = new Set(prev)
      if (next.has(zoneKey)) next.delete(zoneKey)
      else next.add(zoneKey)
      return next
    })
  }

  // Metric Ribbon Counts
  const metrics = useMemo(() => {
    let available = 0
    let reserved = 0
    let occupied = 0
    let maintenance = 0
    let inactive = 0

    slots.forEach(s => {
      if (s.isActive === false) {
        inactive++
        return
      }
      const st = (s.status || 'AVAILABLE').trim().toUpperCase()
      if (st === 'OCCUPIED') occupied++
      else if (st === 'RESERVED' || Boolean(s.hasFutureBooking)) reserved++
      else if (st === 'MAINTENANCE') maintenance++
      else available++
    })

    return { total: slots.length, available, reserved, occupied, maintenance, inactive }
  }, [slots])

  // Filtered slots list based on search and dropdown filters
  const filteredSlots = useMemo(() => {
    const slotQ = slotSearchQuery.trim().toLowerCase()
    const plateQ = plateSearchQuery.trim().toLowerCase()
    const customerQ = customerSearchQuery.trim().toLowerCase()

    return slots.filter(s => {
      // 1. Slot / Zone Search
      if (slotQ) {
        const codeMatch = s.slotCode.toLowerCase().includes(slotQ)
        const areaMatch = (s.areaCode || '').toLowerCase().includes(slotQ)
        const typeMatch = (s.vehicleTypeName || s.slotType || '').toLowerCase().includes(slotQ)
        if (!codeMatch && !areaMatch && !typeMatch) return false
      }

      // 2. License Plate Search
      if (plateQ) {
        const futurePlateMatch = s.futureBooking?.licensePlate?.toLowerCase().includes(plateQ)
        if (!futurePlateMatch) return false
      }

      // 3. Customer Search (Name, Phone, Email)
      if (customerQ) {
        const futureCustomerMatch = s.futureBooking?.customerName?.toLowerCase().includes(customerQ)
        const futurePhoneMatch = s.futureBooking?.customerPhone?.toLowerCase().includes(customerQ)
        if (!futureCustomerMatch && !futurePhoneMatch) return false
      }

      // 4. Building Filter
      if (selectedBuildingFilter !== 'ALL') {
        const area = areas.find(a => a.areaId === s.areaId)
        const floor = floors.find(f => f.floorId === area?.floorId)
        if (floor?.buildingId !== selectedBuildingFilter) return false
      }

      // 5. Zone Filter
      if (sel.selectedZoneFilter !== 'ALL' && s.areaId !== sel.selectedZoneFilter) {
        return false
      }

      // 6. Status Filter
      if (selectedStatusFilter !== 'ALL') {
        if (selectedStatusFilter === 'INACTIVE') {
          if (s.isActive !== false) return false
        } else {
          if (s.isActive === false) return false
          const st = (s.status || 'AVAILABLE').trim().toUpperCase()
          if (selectedStatusFilter === 'AVAILABLE') {
            if (st === 'OCCUPIED' || st === 'RESERVED' || st === 'MAINTENANCE' || s.hasFutureBooking) return false
          } else if (selectedStatusFilter === 'RESERVED') {
            if (st !== 'RESERVED' && !s.hasFutureBooking) return false
          } else if (st !== selectedStatusFilter) {
            return false
          }
        }
      }

      // 7. Vehicle Type Filter
      if (selectedVehicleTypeFilter !== 'ALL') {
        const t = (s.vehicleTypeName || s.slotType || '').toLowerCase()
        if (!t.includes(selectedVehicleTypeFilter.toLowerCase())) return false
      }

      return true
    })
  }, [slots, slotSearchQuery, plateSearchQuery, customerSearchQuery, selectedBuildingFilter, sel.selectedZoneFilter, selectedStatusFilter, selectedVehicleTypeFilter, areas, floors])

  // Group filtered slots by area with dynamic sorting
  const visibleGroups = useMemo(() => {
    const areaMap = new Map<number | 'unassigned', { area: Area | null; slots: Slot[] }>()

    filteredSlots.forEach(s => {
      const key = s.areaId ?? 'unassigned'
      if (!areaMap.has(key)) {
        const matchingArea = areas.find(a => a.areaId === s.areaId) || null
        areaMap.set(key, { area: matchingArea, slots: [] })
      }
      areaMap.get(key)!.slots.push(s)
    })

    const groups = Array.from(areaMap.values())

    // 1. Sort slots within each zone
    groups.forEach(group => {
      group.slots.sort((a: any, b: any) => {
        let valA: any = a[slotSortKey]
        let valB: any = b[slotSortKey]

        if (slotSortKey === 'slotCode') {
          return slotSortDir === 'asc'
            ? (a.slotCode || '').localeCompare(b.slotCode || '', undefined, { numeric: true, sensitivity: 'base' })
            : (b.slotCode || '').localeCompare(a.slotCode || '', undefined, { numeric: true, sensitivity: 'base' })
        }

        if (slotSortKey === 'createdAt') {
          const timeA = a.createdAt ? new Date(a.createdAt).getTime() : 0
          const timeB = b.createdAt ? new Date(b.createdAt).getTime() : 0
          return slotSortDir === 'asc' ? timeA - timeB : timeB - timeA
        }

        if (slotSortKey === 'futureBooking') {
          valA = a.futureBooking?.customerName || a.futureBooking?.licensePlate || ''
          valB = b.futureBooking?.customerName || b.futureBooking?.licensePlate || ''
        }

        if (valA == null && valB == null) return 0
        if (valA == null || valA === '') return slotSortDir === 'asc' ? 1 : -1
        if (valB == null || valB === '') return slotSortDir === 'asc' ? -1 : 1

        const strA = String(valA).trim().toLowerCase()
        const strB = String(valB).trim().toLowerCase()
        return slotSortDir === 'asc'
          ? strA.localeCompare(strB, undefined, { numeric: true, sensitivity: 'base' })
          : strB.localeCompare(strA, undefined, { numeric: true, sensitivity: 'base' })
      })
    })

    // 2. Order zone groups according to the selected sort direction
    groups.sort((gA, gB) => {
      if (!gA.area && !gB.area) return 0
      if (!gA.area) return 1
      if (!gB.area) return -1
      const codeA = gA.area.areaCode || ''
      const codeB = gB.area.areaCode || ''
      if (slotSortKey === 'slotCode') {
        return slotSortDir === 'asc'
          ? codeA.localeCompare(codeB, undefined, { numeric: true, sensitivity: 'base' })
          : codeB.localeCompare(codeA, undefined, { numeric: true, sensitivity: 'base' })
      }
      return codeA.localeCompare(codeB, undefined, { numeric: true, sensitivity: 'base' })
    })

    return groups
  }, [filteredSlots, areas, slotSortKey, slotSortDir])

  // Auto-expand zones containing matching slots when searching
  useEffect(() => {
    if (slotSearchQuery.trim() || plateSearchQuery.trim() || customerSearchQuery.trim()) {
      const matchingKeys = new Set<number | 'unassigned'>(
        visibleGroups.filter(g => g.slots.length > 0).map(g => g.area?.areaId ?? 'unassigned')
      )
      setExpandedZoneIds(matchingKeys)
    }
  }, [slotSearchQuery, plateSearchQuery, customerSearchQuery, visibleGroups])

  // Expand / Collapse All Zones
  const handleToggleExpandAll = () => {
    if (expandedZoneIds.size >= visibleGroups.length && visibleGroups.length > 0) {
      setExpandedZoneIds(new Set())
    } else {
      const allKeys = new Set<number | 'unassigned'>(visibleGroups.map(g => g.area?.areaId ?? 'unassigned'))
      setExpandedZoneIds(allKeys)
    }
  }

  // ── Batch Selection Context Analysis ──────────────────────────────────
  const selectedSlotObjects = useMemo(() => {
    return slots.filter(s => s.slotId != null && sel.selectedSlotIds.has(s.slotId))
  }, [slots, sel.selectedSlotIds])

  const anySelectedHasSession = useMemo(() => {
    return selectedSlotObjects.some(s => {
      const st = (s.status || '').trim().toUpperCase()
      return st === 'OCCUPIED' || st === 'RESERVED' || Boolean(s.hasFutureBooking) || Boolean(s.futureBooking)
    })
  }, [selectedSlotObjects])

  const allSelectedFullyEmpty = useMemo(() => {
    return selectedSlotObjects.length > 0 && selectedSlotObjects.every(s => {
      const st = (s.status || '').trim().toUpperCase()
      return st !== 'OCCUPIED' && st !== 'RESERVED' && !s.hasFutureBooking && !s.futureBooking
    })
  }, [selectedSlotObjects])

  const allSelectedDeactivatedAndEmpty = useMemo(() => {
    return selectedSlotObjects.length > 0 && selectedSlotObjects.every(s => {
      const st = (s.status || '').trim().toUpperCase()
      const isDeact = s.isActive === false || st === 'DISABLED' || st === 'INACTIVE'
      const isNoSession = st !== 'OCCUPIED' && st !== 'RESERVED' && !s.hasFutureBooking && !s.futureBooking
      return isDeact && isNoSession
    })
  }, [selectedSlotObjects])

  const anySelectedActive = useMemo(() => {
    return selectedSlotObjects.some(s => {
      const st = (s.status || '').trim().toUpperCase()
      return s.isActive !== false && st !== 'DISABLED' && st !== 'INACTIVE'
    })
  }, [selectedSlotObjects])

  const anySelectedUnderMaintenance = useMemo(() => {
    return selectedSlotObjects.some(s => (s.status || '').trim().toUpperCase() === 'MAINTENANCE')
  }, [selectedSlotObjects])

  const anySelectedDeactivated = useMemo(() => {
    return selectedSlotObjects.some(s => {
      const st = (s.status || '').trim().toUpperCase()
      return s.isActive === false || st === 'DISABLED' || st === 'INACTIVE'
    })
  }, [selectedSlotObjects])

  // Bulk creation handler
  async function submitBulkAddition(e: FormEvent) {
    e.preventDefault()
    const values = Object.fromEntries(new FormData(e.currentTarget as HTMLFormElement).entries()) as any
    const chosenVtId = values.vehicleTypeId ? Number(values.vehicleTypeId) : undefined
    const matchedVt = vehicleTypes.find(v => v.vehicleTypeId === chosenVtId)
    if (matchedVt) {
      values.slotType = matchedVt.typeName
    }

    try {
      const res = await requestJson<{ success: boolean; createdCount: number; startCode: string; endCode: string }>(
        ENDPOINTS.facility.slotsBulk,
        {
          method: 'POST',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: new URLSearchParams(values),
        },
      )
      showAlert(`Created ${res.createdCount} slots (${res.startCode} → ${res.endCode})`, 'success')
      setBulkAddModalOpen(false)
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : 'Failed to bulk-create slots', 'danger')
    }
  }

  const bulkTargetArea = areas.find(a => a.areaId === selectedBulkAreaId)
  const bulkDedicatedVt = bulkTargetArea?.vehicleTypeId
    ? vehicleTypes.find(v => v.vehicleTypeId === bulkTargetArea.vehicleTypeId)
    : null

  const singleTargetArea = areas.find(a => a.areaId === selectedSingleAreaId)
  const singleDedicatedVt = singleTargetArea?.vehicleTypeId
    ? vehicleTypes.find(v => v.vehicleTypeId === singleTargetArea.vehicleTypeId)
    : null

  return (
    <div className="card shadow-sm border-0">
      {/* ── Top Header & Actions ─────────────────────────── */}
      <div className="card-header bg-white py-3 border-bottom d-flex flex-wrap justify-content-between align-items-center gap-3">
        <div>
          <div className="d-flex align-items-center gap-2">
            <h5 className="mb-0 fw-bold text-dark">
              <i className="bi bi-grid-3x3-gap-fill text-primary me-2"></i>Parking Slot Management
            </h5>
            <span className="badge bg-primary-subtle text-primary border border-primary-subtle px-2 py-1">
              {filteredSlots.length} of {slots.length} Slots
            </span>
          </div>
          <small className="text-muted" style={{ fontSize: '0.78rem' }}>
            Live status synchronized • Last updated {lastRefreshedAt.toLocaleTimeString()}
          </small>
        </div>

        <div className="d-flex flex-wrap gap-2 align-items-center">
          {/* View Mode Toggle: Grid vs Table */}
          <div className="btn-group btn-group-sm" role="group" aria-label="View mode">
            <button
              type="button"
              className={`btn ${viewMode === 'grid' ? 'btn-primary' : 'btn-outline-secondary'}`}
              onClick={() => setViewMode('grid')}
              title="Visual Grid View"
            >
              <i className="bi bi-grid-fill me-1"></i>Grid
            </button>
            <button
              type="button"
              className={`btn ${viewMode === 'table' ? 'btn-primary' : 'btn-outline-secondary'}`}
              onClick={() => setViewMode('table')}
              title="Table View by Zones"
            >
              <i className="bi bi-table me-1"></i>Table
            </button>
          </div>

          <button
            className="btn btn-sm btn-outline-secondary d-flex align-items-center gap-1"
            onClick={handleManualRefresh}
            disabled={isRefreshing}
            title="Refresh Live Status"
          >
            <i className={`bi bi-arrow-clockwise ${isRefreshing ? 'spinner-border spinner-border-sm' : ''}`}></i>
            <span>{isRefreshing ? 'Refreshing...' : 'Sync'}</span>
          </button>

          <button className="btn btn-sm btn-outline-primary" onClick={() => setBulkAddModalOpen(true)}>
            <i className="bi bi-layers-fill me-1"></i>Bulk Addition
          </button>

          <button className="btn btn-sm btn-primary" onClick={slotCrud.openCreate}>
            <i className="bi bi-plus-lg me-1"></i>Add Single Slot
          </button>
        </div>
      </div>

      {/* ── Executive Metric Ribbon ──────────────────────── */}
      <div className="bg-light p-3 border-bottom">
        <div className="row g-2">
          {/* Total */}
          <div className="col-6 col-md-2">
            <div
              className={`card border p-2 h-100 cursor-pointer text-center transition-all ${
                selectedStatusFilter === 'ALL' ? 'border-primary bg-primary-subtle shadow-sm' : 'bg-white'
              }`}
              style={{ cursor: 'pointer' }}
              onClick={() => setSelectedStatusFilter('ALL')}
            >
              <span className="text-muted small fw-semibold" style={{ fontSize: '0.72rem' }}>Total Slots</span>
              <strong className="fs-5 text-dark">{metrics.total}</strong>
            </div>
          </div>

          {/* Available */}
          <div className="col-6 col-md-2">
            <div
              className={`card border p-2 h-100 cursor-pointer text-center transition-all ${
                selectedStatusFilter === 'AVAILABLE' ? 'border-success bg-success-subtle shadow-sm' : 'bg-white'
              }`}
              style={{ cursor: 'pointer' }}
              onClick={() => setSelectedStatusFilter(selectedStatusFilter === 'AVAILABLE' ? 'ALL' : 'AVAILABLE')}
            >
              <span className="text-success small fw-semibold d-flex align-items-center justify-content-center gap-1" style={{ fontSize: '0.72rem' }}>
                <span className="badge rounded-circle p-1 bg-success"> </span> Available
              </span>
              <strong className="fs-5 text-success">{metrics.available}</strong>
            </div>
          </div>

          {/* Reserved */}
          <div className="col-6 col-md-2">
            <div
              className={`card border p-2 h-100 cursor-pointer text-center transition-all ${
                selectedStatusFilter === 'RESERVED' ? 'border-warning bg-warning-subtle shadow-sm' : 'bg-white'
              }`}
              style={{ cursor: 'pointer' }}
              onClick={() => setSelectedStatusFilter(selectedStatusFilter === 'RESERVED' ? 'ALL' : 'RESERVED')}
            >
              <span className="text-warning-emphasis small fw-semibold d-flex align-items-center justify-content-center gap-1" style={{ fontSize: '0.72rem' }}>
                <span className="badge rounded-circle p-1 bg-warning"> </span> Reserved
              </span>
              <strong className="fs-5 text-warning-emphasis">{metrics.reserved}</strong>
            </div>
          </div>

          {/* Occupied */}
          <div className="col-6 col-md-2">
            <div
              className={`card border p-2 h-100 cursor-pointer text-center transition-all ${
                selectedStatusFilter === 'OCCUPIED' ? 'border-danger bg-danger-subtle shadow-sm' : 'bg-white'
              }`}
              style={{ cursor: 'pointer' }}
              onClick={() => setSelectedStatusFilter(selectedStatusFilter === 'OCCUPIED' ? 'ALL' : 'OCCUPIED')}
            >
              <span className="text-danger small fw-semibold d-flex align-items-center justify-content-center gap-1" style={{ fontSize: '0.72rem' }}>
                <span className="badge rounded-circle p-1 bg-danger"> </span> Occupied
              </span>
              <strong className="fs-5 text-danger">{metrics.occupied}</strong>
            </div>
          </div>

          {/* Maintenance */}
          <div className="col-6 col-md-2">
            <div
              className="card border p-2 h-100 text-center transition-all"
              style={{
                cursor: 'pointer',
                borderColor: selectedStatusFilter === 'MAINTENANCE' ? '#7c3aed' : '#dee2e6',
                backgroundColor: selectedStatusFilter === 'MAINTENANCE' ? '#f5f0fd' : '#ffffff',
                boxShadow: selectedStatusFilter === 'MAINTENANCE' ? '0 0 0 2px #7c3aed' : undefined,
              }}
              onClick={() => setSelectedStatusFilter(selectedStatusFilter === 'MAINTENANCE' ? 'ALL' : 'MAINTENANCE')}
            >
              <span className="small fw-semibold d-flex align-items-center justify-content-center gap-1" style={{ fontSize: '0.72rem', color: '#7c3aed' }}>
                <span className="badge rounded-circle p-1" style={{ backgroundColor: '#7c3aed' }}> </span> Maintenance
              </span>
              <strong className="fs-5" style={{ color: '#7c3aed' }}>{metrics.maintenance}</strong>
            </div>
          </div>

          {/* Inactive */}
          <div className="col-6 col-md-2">
            <div
              className={`card border p-2 h-100 cursor-pointer text-center transition-all ${
                selectedStatusFilter === 'INACTIVE' ? 'border-secondary bg-secondary-subtle shadow-sm' : 'bg-white'
              }`}
              style={{ cursor: 'pointer' }}
              onClick={() => setSelectedStatusFilter(selectedStatusFilter === 'INACTIVE' ? 'ALL' : 'INACTIVE')}
            >
              <span className="text-secondary small fw-semibold d-flex align-items-center justify-content-center gap-1" style={{ fontSize: '0.72rem' }}>
                <span className="badge rounded-circle p-1 bg-secondary"> </span> Inactive
              </span>
              <strong className="fs-5 text-secondary">{metrics.inactive}</strong>
            </div>
          </div>
        </div>
      </div>

      {/* ── Search & Filter Controls Toolbar ──── */}
      <div className="p-3 bg-white border-bottom">
        {/* Row 1: Search Inputs & Action Buttons (All on Same Row) */}
        <div
          style={{
            display: 'grid',
            gridTemplateColumns: 'minmax(200px, 1.2fr) minmax(180px, 1fr) minmax(180px, 1fr) auto',
            gap: '8px',
            alignItems: 'end',
            marginBottom: '10px',
          }}
        >
          {/* 1. Slot / Zone Search */}
          <div>
            <label className="text-muted small fw-bold mb-1 d-block" style={{ fontSize: '0.7rem', letterSpacing: '0.5px' }}>
              SLOT / ZONE
            </label>
            <div className="input-group input-group-sm">
              <span className="input-group-text bg-light border-end-0 px-2.5">
                <i className="bi bi-search text-muted"></i>
              </span>
              <input
                type="text"
                className="form-control border-start-0 ps-2"
                placeholder="Search Slot, Zone..."
                value={slotSearchQuery}
                onChange={e => setSlotSearchQuery(e.target.value)}
                style={{ fontSize: '0.8rem' }}
              />
              {slotSearchQuery && (
                <button className="btn btn-outline-secondary border-start-0" type="button" onClick={() => setSlotSearchQuery('')}>
                  <i className="bi bi-x"></i>
                </button>
              )}
            </div>
          </div>

          {/* 2. License Plate Search */}
          <div>
            <label className="text-muted small fw-bold mb-1 d-block" style={{ fontSize: '0.7rem', letterSpacing: '0.5px' }}>
              LICENSE PLATE
            </label>
            <div className="input-group input-group-sm">
              <span className="input-group-text bg-light border-end-0 px-2.5">
                <i className="bi bi-card-text text-muted"></i>
              </span>
              <input
                type="text"
                className="form-control border-start-0 ps-2"
                placeholder="Search Plate..."
                value={plateSearchQuery}
                onChange={e => setPlateSearchQuery(e.target.value)}
                style={{ fontSize: '0.8rem' }}
              />
              {plateSearchQuery && (
                <button className="btn btn-outline-secondary border-start-0" type="button" onClick={() => setPlateSearchQuery('')}>
                  <i className="bi bi-x"></i>
                </button>
              )}
            </div>
          </div>

          {/* 3. Customer Search */}
          <div>
            <label className="text-muted small fw-bold mb-1 d-block" style={{ fontSize: '0.7rem', letterSpacing: '0.5px' }}>
              CUSTOMER
            </label>
            <div className="input-group input-group-sm">
              <span className="input-group-text bg-light border-end-0 px-2.5">
                <i className="bi bi-person-badge text-muted"></i>
              </span>
              <input
                type="text"
                className="form-control border-start-0 ps-2"
                placeholder="Search Customer..."
                value={customerSearchQuery}
                onChange={e => setCustomerSearchQuery(e.target.value)}
                style={{ fontSize: '0.8rem' }}
              />
              {customerSearchQuery && (
                <button className="btn btn-outline-secondary border-start-0" type="button" onClick={() => setCustomerSearchQuery('')}>
                  <i className="bi bi-x"></i>
                </button>
              )}
            </div>
          </div>

          {/* Action Buttons: Stacked Reset and Refresh */}
          <div className="d-flex flex-column justify-content-end align-items-end" style={{ minWidth: '88px', minHeight: '48px' }}>
            <div style={{ height: '16px', marginBottom: '2px' }}>
              {hasActiveFilters && (
                <button
                  type="button"
                  className="btn btn-link btn-sm p-0 text-decoration-none text-muted d-inline-flex align-items-center gap-1"
                  onClick={resetFilters}
                  style={{ fontSize: '0.72rem', fontWeight: 600, lineHeight: '1' }}
                >
                  <i className="bi bi-x-circle" />
                  Reset
                </button>
              )}
            </div>
            <button
              type="button"
              className="btn btn-outline-primary btn-sm w-100 d-flex align-items-center justify-content-center"
              onClick={handleManualRefresh}
              disabled={isRefreshing}
              style={{ fontSize: '0.78rem', height: '32px' }}
              title="Synchronize slot live statuses"
            >
              <i className={`bi bi-arrow-clockwise me-1 ${isRefreshing ? 'spinner-border spinner-border-sm' : ''}`} />
              {isRefreshing ? 'Syncing...' : 'Refresh'}
            </button>
          </div>
        </div>

        {/* Row 2: Dropdowns & Expand All Toggle */}
        <div className="d-flex flex-wrap align-items-center justify-content-between gap-2 pt-1">
          <div className="d-flex flex-wrap align-items-center gap-2">
            {/* Building Filter */}
            {buildings && buildings.length > 0 && (
              <div className="d-flex align-items-center gap-1">
                <label className="small text-muted mb-0 fw-semibold" style={{ fontSize: '0.75rem' }}>Building:</label>
                <select
                  className="form-select form-select-sm"
                  style={{ width: 'auto', minWidth: '125px', fontSize: '0.8rem' }}
                  value={selectedBuildingFilter}
                  onChange={e => {
                    const val = e.target.value === 'ALL' ? 'ALL' : Number(e.target.value)
                    setSelectedBuildingFilter(val)
                    sel.setSelectedZoneFilter('ALL')
                  }}
                >
                  <option value="ALL">All Buildings</option>
                  {buildings
                    .slice()
                    .sort((a, b) => (a.code || '').localeCompare(b.code || '', undefined, { numeric: true }))
                    .map(b => (
                      <option key={b.buildingId} value={b.buildingId}>{b.code} - {b.name}</option>
                    ))}
                </select>
              </div>
            )}

            {/* Zone Filter */}
            {areas && areas.length > 0 && (
              <div className="d-flex align-items-center gap-1">
                <label className="small text-muted mb-0 fw-semibold" style={{ fontSize: '0.75rem' }}>Zone:</label>
                <select
                  className="form-select form-select-sm"
                  style={{ width: 'auto', minWidth: '110px', fontSize: '0.8rem' }}
                  value={sel.selectedZoneFilter}
                  onChange={e => {
                    const val = e.target.value === 'ALL' ? 'ALL' : Number(e.target.value)
                    sel.setSelectedZoneFilter(val)
                  }}
                >
                  <option value="ALL">All Zones</option>
                  {(selectedBuildingFilter === 'ALL'
                    ? areas
                    : areas.filter(a => {
                        const floor = floors.find(f => f.floorId === a.floorId)
                        return floor?.buildingId === selectedBuildingFilter
                      })
                  )
                    .slice()
                    .sort((a, b) => (a.areaCode || '').localeCompare(b.areaCode || '', undefined, { numeric: true }))
                    .map(a => (
                      <option key={a.areaId} value={a.areaId}>Zone {a.areaCode}</option>
                    ))}
                </select>
              </div>
            )}

            {/* Status Filter */}
            <div className="d-flex align-items-center gap-1">
              <label className="small text-muted mb-0 fw-semibold" style={{ fontSize: '0.75rem' }}>Status:</label>
              <select
                className="form-select form-select-sm"
                style={{ width: 'auto', minWidth: '135px', fontSize: '0.8rem' }}
                value={selectedStatusFilter}
                onChange={e => setSelectedStatusFilter(e.target.value)}
              >
                <option value="ALL">All Statuses</option>
                <option value="AVAILABLE">🟢 Available Only</option>
                <option value="RESERVED">🟠 Reserved Only</option>
                <option value="OCCUPIED">🔴 Occupied Only</option>
                <option value="MAINTENANCE">🟣 Maintenance Only</option>
                <option value="INACTIVE">⚫ Inactive Only</option>
              </select>
            </div>

            {/* Vehicle Type Filter */}
            <div className="d-flex align-items-center gap-1">
              <label className="small text-muted mb-0 fw-semibold" style={{ fontSize: '0.75rem' }}>Type:</label>
              <select
                className="form-select form-select-sm"
                style={{ width: 'auto', minWidth: '110px', fontSize: '0.8rem' }}
                value={selectedVehicleTypeFilter}
                onChange={e => setSelectedVehicleTypeFilter(e.target.value)}
              >
                <option value="ALL">All Types</option>
                {concreteVehicleTypes.map(v => (
                  <option key={v.vehicleTypeId} value={v.typeName}>{v.typeName}</option>
                ))}
              </select>
            </div>

            {/* Slot Sort Option */}
            <div className="d-flex align-items-center gap-1">
              <label className="small text-muted mb-0 fw-semibold" style={{ fontSize: '0.75rem' }}>Sort:</label>
              <select
                className="form-select form-select-sm"
                style={{ width: 'auto', minWidth: '160px', fontSize: '0.8rem' }}
                value={`${slotSortKey}-${slotSortDir}`}
                onChange={e => {
                  const [k, d] = e.target.value.split('-')
                  setSlotSortKey(k)
                  setSlotSortDir((d as 'asc' | 'desc') || 'asc')
                }}
              >
                <option value="slotCode-asc">Slot Code (A → Z)</option>
                <option value="slotCode-desc">Slot Code (Z → A)</option>
                <option value="createdAt-desc">Newest Added (Created)</option>
                <option value="createdAt-asc">Oldest Added</option>
                <option value="status-asc">Operational Status</option>
                <option value="vehicleTypeName-asc">Vehicle Type</option>
              </select>
            </div>
          </div>

          {/* Expand/Collapse All Zones Button */}
          <button
            type="button"
            className="btn btn-outline-secondary btn-sm"
            style={{ fontSize: '0.78rem' }}
            onClick={handleToggleExpandAll}
            title={expandedZoneIds.size >= visibleGroups.length && visibleGroups.length > 0 ? 'Collapse All Zones' : 'Expand All Zones'}
          >
            <i className={`bi ${expandedZoneIds.size >= visibleGroups.length && visibleGroups.length > 0 ? 'bi-chevron-contract' : 'bi-chevron-expand'} me-1`}></i>
            <span>{expandedZoneIds.size >= visibleGroups.length && visibleGroups.length > 0 ? 'Collapse All' : 'Expand All'}</span>
          </button>
        </div>
      </div>

      {/* ── Selection Action Toolbar ─────────────────────── */}
      {sel.selectedSlotIds.size > 0 && (
        <div className="bg-primary-subtle px-3 py-2 d-flex flex-wrap justify-content-between align-items-center gap-2 border-bottom shadow-sm">
          <div className="d-flex align-items-center gap-2">
            <span className="badge bg-primary fs-6">{sel.selectedSlotIds.size}</span>
            <span className="fw-semibold text-primary small">slots selected for batch action</span>
          </div>

          <div className="d-flex flex-wrap gap-1 align-items-center">
            <button className="btn btn-xs btn-outline-secondary py-1 px-2" style={{ fontSize: '0.75rem' }} onClick={sel.clearSelection}>
              Clear
            </button>

            {/* Case 1: If selected slots include ones with a live or upcoming session */}
            {anySelectedHasSession ? (
              <>
                {anySelectedDeactivated && (
                  <button
                    className="btn btn-xs btn-outline-success py-1 px-2"
                    style={{ fontSize: '0.75rem' }}
                    onClick={() => void sel.executeBatchAction('available')}
                    title="Reactivate selected deactivated slots (maintains ongoing session)"
                  >
                    <i className="bi bi-play-circle me-1"></i>Reactivate
                  </button>
                )}
                {anySelectedActive && (
                  <button
                    className="btn btn-xs btn-outline-danger py-1 px-2"
                    style={{ fontSize: '0.75rem', color: '#ef4444', borderColor: '#fca5a5' }}
                    onClick={() => void sel.executeBatchAction('disable')}
                    title="Deactivate selected slots (takes effect after current session finishes)"
                  >
                    <i className="bi bi-pause-circle me-1"></i>Deactivate
                  </button>
                )}
              </>
            ) : allSelectedDeactivatedAndEmpty ? (
              /* Case 2: All selected slots are deactivated AND fully empty -> Reactivate & Permanently Delete */
              <>
                <button
                  className="btn btn-xs btn-outline-success py-1 px-2"
                  style={{ fontSize: '0.75rem' }}
                  onClick={() => void sel.executeBatchAction('available')}
                  title="Reactivate selected slots to Available"
                >
                  <i className="bi bi-play-circle me-1"></i>Reactivate
                </button>
                <button
                  className="btn btn-xs py-1 px-2"
                  style={{ fontSize: '0.75rem', color: '#ffffff', backgroundColor: '#991b1b', borderColor: '#991b1b' }}
                  onClick={() => void sel.executeBatchAction('delete')}
                  title="Permanently delete deactivated empty slots"
                >
                  <i className="bi bi-trash me-1"></i>Delete
                </button>
              </>
            ) : allSelectedFullyEmpty ? (
              /* Case 3: All selected slots are fully empty (active or mixed) -> Maintenance & Deactivate */
              <>
                {anySelectedDeactivated ? (
                  <button
                    className="btn btn-xs btn-outline-success py-1 px-2"
                    style={{ fontSize: '0.75rem' }}
                    onClick={() => void sel.executeBatchAction('available')}
                    title="Reactivate selected deactivated slots"
                  >
                    <i className="bi bi-play-circle me-1"></i>Reactivate
                  </button>
                ) : anySelectedUnderMaintenance ? (
                  <button
                    className="btn btn-xs btn-outline-success py-1 px-2"
                    style={{ fontSize: '0.75rem' }}
                    onClick={() => void sel.executeBatchAction('available')}
                    title="Set selected slots to Available"
                  >
                    <i className="bi bi-check-circle me-1"></i>Set Available
                  </button>
                ) : null}
                <button
                  className="btn btn-xs btn-outline-info py-1 px-2"
                  style={{ fontSize: '0.75rem' }}
                  onClick={() => void sel.executeBatchAction('maintenance')}
                  title="Put selected slots under Maintenance"
                >
                  <i className="bi bi-tools me-1"></i>Maintenance
                </button>
                {anySelectedActive && (
                  <button
                    className="btn btn-xs btn-outline-danger py-1 px-2"
                    style={{ fontSize: '0.75rem', color: '#ef4444', borderColor: '#fca5a5' }}
                    onClick={() => void sel.executeBatchAction('disable')}
                    title="Deactivate / Disable selected slots"
                  >
                    <i className="bi bi-pause-circle me-1"></i>Deactivate
                  </button>
                )}
              </>
            ) : null}
          </div>
        </div>
      )}

      {/* ── Content: Collapsible Zones for Grid vs Table View ─── */}
      <div className="card-body p-3 overflow-auto" style={{ maxHeight: '740px' }}>
        {visibleGroups.length === 0 ? (
          <div className="text-center text-muted py-5">
            <i className="bi bi-search fs-1 d-block mb-2 text-secondary opacity-50"></i>
            <h6 className="fw-bold">No parking slots found</h6>
            <p className="small mb-0">Try adjusting your search query or filters.</p>
          </div>
        ) : (
          visibleGroups.map(group => {
            const zoneKey = group.area?.areaId ?? 'unassigned'
            const isExpanded = expandedZoneIds.has(zoneKey)
            const zoneName = group.area ? group.area.areaCode : 'Unassigned Slots'
            const floorCode = group.area ? floors.find(f => f.floorId === group.area?.floorId)?.floorCode : null
            const isHybridZone = group.area?.vehicleTypeId == null
            const rawZoneTypeName = !isHybridZone
              ? (vehicleTypes.find(v => v.vehicleTypeId === group.area?.vehicleTypeId)?.typeName || 'Designated Vehicle')
              : 'Hybrid / Mixed'
            const zoneVtInfo = !isHybridZone
              ? formatSlotVehicleType(rawZoneTypeName)
              : { name: 'Hybrid / Mixed', icon: 'bi-shuffle' }
            const allZoneSelected =
              group.slots.length > 0 && group.slots.every(s => s.slotId != null && sel.selectedSlotIds.has(s.slotId))

            // Compute zone-level occupancy metrics
            const zoneOccupiedCount = group.slots.filter(s => (s.status || '').toUpperCase() === 'OCCUPIED').length
            const zoneReservedCount = group.slots.filter(s => (s.status || '').toUpperCase() === 'RESERVED' || Boolean(s.hasFutureBooking)).length
            const zoneMaintCount = group.slots.filter(s => (s.status || '').toUpperCase() === 'MAINTENANCE').length
            const zoneInactiveCount = group.slots.filter(s => s.isActive === false).length
            const zoneAvailableCount = group.slots.filter(s => (s.status || 'AVAILABLE').toUpperCase() === 'AVAILABLE' && !s.hasFutureBooking && s.isActive !== false).length

            return (
              <div key={zoneKey} className="card shadow-sm border mb-3">
                {/* ── Collapsible Zone Accordion Header ──────────────── */}
                <div
                  className="card-header bg-light py-2.5 px-3 d-flex flex-wrap justify-content-between align-items-center gap-2 cursor-pointer user-select-none"
                  style={{ cursor: 'pointer' }}
                  onClick={() => toggleZoneExpansion(zoneKey)}
                >
                  <div className="d-flex align-items-center gap-2">
                    {/* Toggle Chevron */}
                    <button
                      type="button"
                      className="btn btn-link p-0 text-dark text-decoration-none"
                      style={{ fontSize: '0.9rem', lineHeight: 1 }}
                      onClick={e => {
                        e.stopPropagation()
                        toggleZoneExpansion(zoneKey)
                      }}
                      title={isExpanded ? 'Collapse Zone' : 'Expand Zone'}
                    >
                      <i className={`bi ${isExpanded ? 'bi-chevron-down' : 'bi-chevron-right'} text-primary fw-bold`}></i>
                    </button>

                    {/* Zone Checkbox */}
                    <input
                      type="checkbox"
                      className="form-check-input mt-0"
                      checked={allZoneSelected}
                      onClick={e => e.stopPropagation()}
                      onChange={() => sel.toggleSelectAllInZone(group.slots)}
                      title="Select all slots in this zone"
                    />

                    {/* Zone Info */}
                    <span className="fw-bold text-dark fs-6">Zone {zoneName}</span>
                    {floorCode && <span className="badge bg-secondary-subtle text-secondary border">{floorCode}</span>}
                    <span
                      className="badge bg-primary-subtle text-primary border border-primary-subtle"
                      style={{ fontSize: '0.72rem' }}
                    >
                      <i className={`bi ${zoneVtInfo.icon} me-1`}></i>
                      {zoneVtInfo.name}
                    </span>
                  </div>

                  {/* Zone Overview Summary Metrics (Dynamic by Filter) */}
                  <div className="d-flex align-items-center justify-content-end gap-2 flex-wrap small ms-auto">
                    {selectedStatusFilter === 'ALL' ? (
                      <>
                        {zoneAvailableCount > 0 && (
                          <span className="badge bg-success-subtle text-success border border-success-subtle px-2 py-1">
                            🟢 {zoneAvailableCount} Available
                          </span>
                        )}
                        {zoneReservedCount > 0 && (
                          <span className="badge bg-warning-subtle text-warning-emphasis border border-warning-subtle px-2 py-1">
                            🟠 {zoneReservedCount} Reserved
                          </span>
                        )}
                        {zoneOccupiedCount > 0 && (
                          <span className="badge bg-danger-subtle text-danger border border-danger-subtle px-2 py-1">
                            🔴 {zoneOccupiedCount} Occupied
                          </span>
                        )}
                        {zoneMaintCount > 0 && (
                          <span className="badge px-2 py-1" style={{ color: '#7c3aed', backgroundColor: '#faf5ff', border: '1px solid #c4b5fd' }}>
                            🟣 {zoneMaintCount} Maintenance
                          </span>
                        )}
                        {zoneInactiveCount > 0 && (
                          <span className="badge bg-secondary-subtle text-secondary border px-2 py-1">
                            ⚫ {zoneInactiveCount} Inactive
                          </span>
                        )}
                      </>
                    ) : (
                      <>
                        {selectedStatusFilter === 'AVAILABLE' && (
                          <span className="badge bg-success-subtle text-success border border-success-subtle px-2 py-1">
                            🟢 {zoneAvailableCount} Available
                          </span>
                        )}
                        {selectedStatusFilter === 'RESERVED' && (
                          <span className="badge bg-warning-subtle text-warning-emphasis border border-warning-subtle px-2 py-1">
                            🟠 {zoneReservedCount} Reserved
                          </span>
                        )}
                        {selectedStatusFilter === 'OCCUPIED' && (
                          <span className="badge bg-danger-subtle text-danger border border-danger-subtle px-2 py-1">
                            🔴 {zoneOccupiedCount} Occupied
                          </span>
                        )}
                        {selectedStatusFilter === 'MAINTENANCE' && (
                          <span className="badge px-2 py-1" style={{ color: '#7c3aed', backgroundColor: '#faf5ff', border: '1px solid #c4b5fd' }}>
                            🟣 {zoneMaintCount} Maintenance
                          </span>
                        )}
                        {selectedStatusFilter === 'INACTIVE' && (
                          <span className="badge bg-secondary-subtle text-secondary border px-2 py-1">
                            ⚫ {zoneInactiveCount} Inactive
                          </span>
                        )}
                      </>
                    )}

                    <span className="badge bg-dark text-white px-2 py-1">
                      {group.slots.length} Slots Total
                    </span>

                    <button
                      type="button"
                      className="btn btn-xs btn-outline-primary ms-1 py-0.5 px-2"
                      style={{ fontSize: '0.75rem' }}
                      onClick={e => {
                        e.stopPropagation()
                        toggleZoneExpansion(zoneKey)
                      }}
                    >
                      {isExpanded ? 'Collapse' : 'Expand Slots'}
                    </button>
                  </div>
                </div>

                {/* ── Expanded Content (Grid or Table) ───────────────── */}
                {isExpanded && (
                  <div className="card-body p-3 border-top">
                    {group.slots.length === 0 ? (
                      <p className="text-muted small mb-0">No matching slots in this zone.</p>
                    ) : viewMode === 'grid' ? (
                      /* ── Grid View Slot Cards ──────────────────── */
                      <div className="d-flex flex-wrap gap-2.5" style={{ gap: '10px' }}>
                        {group.slots.map(s => {
                          const isSelected = s.slotId != null && sel.selectedSlotIds.has(s.slotId)
                          const rawStatus = (s.status || 'AVAILABLE').trim().toUpperCase()
                          const isOccupied = rawStatus === 'OCCUPIED'
                          const isReserved = rawStatus === 'RESERVED'
                          const isOccupiedOrReserved = isOccupied || isReserved
                          const statusInfo = getStatusBadge(rawStatus, s.isActive, s.hasFutureBooking, s.futureBooking)
                          const typeInfo = formatSlotVehicleType(s.vehicleTypeName || s.slotType)

                          return (
                            <div
                              key={s.slotId ?? Math.random()}
                              className={`rounded border position-relative transition-all ${
                                isSelected
                                  ? 'border-primary bg-primary-subtle shadow-sm ring-2 ring-primary'
                                  : statusInfo.cardClass
                              }`}
                              style={{
                                width: '124px',
                                height: '86px',
                                padding: '6px 8px',
                                cursor: 'pointer',
                                display: 'flex',
                                flexDirection: 'column',
                                justifyContent: 'space-between',
                                userSelect: 'none',
                                zIndex: isSelected ? 2 : 1,
                                transition: 'all 0.15s ease-in-out',
                                boxShadow: isSelected ? '0 0 0 2px #0d6efd' : '0 1px 2px rgba(0,0,0,0.04)',
                                ...(statusInfo.cardStyle || {}),
                              }}
                              onClick={() => {
                                if (s.slotId) sel.toggleSlotSelection(s.slotId)
                              }}
                              title={`${s.slotCode} • ${typeInfo.name} • ${statusInfo.fullLabel || statusInfo.label}${
                                s.futureBooking ? ` (${s.futureBooking.customerName} - ${s.futureBooking.licensePlate})` : ''
                              }`}
                            >
                              {/* Top Row: Checkbox + Status Pill (with Upcoming Countdown) */}
                              <div className="d-flex justify-content-between align-items-center">
                                <input
                                  type="checkbox"
                                  className="form-check-input mt-0"
                                  style={{ width: '13px', height: '13px', cursor: 'pointer' }}
                                  checked={isSelected}
                                  onChange={e => {
                                    e.stopPropagation()
                                    if (s.slotId) sel.toggleSlotSelection(s.slotId)
                                  }}
                                />

                                <span
                                  className={`badge ${statusInfo.badgeClass} d-flex align-items-center gap-1 py-0.5 px-1`}
                                  style={{
                                    fontSize: '0.6rem',
                                    fontWeight: 600,
                                    borderRadius: '4px',
                                    maxWidth: 'calc(100% - 20px)',
                                    whiteSpace: 'nowrap',
                                    overflow: 'hidden',
                                    textOverflow: 'ellipsis',
                                    lineHeight: 1.2,
                                    ...(statusInfo.badgeStyle || {}),
                                  }}
                                  onClick={e => {
                                    e.stopPropagation()
                                    if (isOccupiedOrReserved || s.hasFutureBooking) {
                                      void openSessionModal(s)
                                    }
                                  }}
                                >
                                  {isOccupied && (
                                    <span className="spinner-grow spinner-grow-sm text-white flex-shrink-0" style={{ width: '4px', height: '4px' }}></span>
                                  )}
                                  {statusInfo.isOverdue && (
                                    <i className="bi bi-exclamation-triangle-fill me-0.5 flex-shrink-0" style={{ fontSize: '0.65rem' }}></i>
                                  )}
                                  {statusInfo.isAwaiting && (
                                    <span className="spinner-grow spinner-grow-sm text-dark me-0.5 flex-shrink-0" style={{ width: '4px', height: '4px' }}></span>
                                  )}
                                  {statusInfo.isUpcoming && (
                                    <i className="bi bi-clock-history me-0.5 flex-shrink-0" style={{ fontSize: '0.65rem' }}></i>
                                  )}
                                  <span className="text-truncate">{statusInfo.label}</span>
                                </span>
                              </div>

                              {/* Center: Slot Code */}
                              <div className="text-center fw-bold lh-1 text-dark" style={{ fontSize: '0.92rem', letterSpacing: '-0.02em' }}>
                                {s.slotCode}
                              </div>

                              {/* Bottom: Vehicle Type + Action Buttons */}
                              <div className="d-flex justify-content-between align-items-center text-muted" style={{ fontSize: '0.68rem' }}>
                                <span className="d-flex align-items-center gap-1 text-truncate" style={{ maxWidth: '68px' }} title={typeInfo.name}>
                                  <i className={`bi ${typeInfo.icon}`}></i>
                                  <span className="text-truncate">{typeInfo.name}</span>
                                </span>

                                <div className="d-flex gap-1 align-items-center" onClick={e => e.stopPropagation()}>
                                  {(isOccupied || isReserved || s.hasFutureBooking) && (
                                    <button
                                      type="button"
                                      className="btn btn-link p-0 text-decoration-none"
                                      style={{
                                        fontSize: '0.78rem',
                                        lineHeight: 1,
                                        color: isOccupied
                                          ? '#b91c1c'
                                          : statusInfo.isOverdue
                                          ? '#c2410c'
                                          : s.hasFutureBooking
                                          ? '#92400e'
                                          : '#475569',
                                        transition: 'transform 0.15s ease, opacity 0.15s ease',
                                      }}
                                      title={
                                        isOccupied
                                          ? s.hasFutureBooking
                                            ? `Occupied • Next: ${s.futureBooking?.customerName}`
                                            : 'View Live Session Info'
                                          : statusInfo.isOverdue
                                          ? `Overdue Arrival: ${s.futureBooking?.customerName}`
                                          : s.hasFutureBooking
                                          ? `Upcoming Booking: ${s.futureBooking?.customerName} (${formatCountdown(s.futureBooking?.minutesUntilStart)})${
                                              (s.futureBooking?.totalBookings ?? 1) > 1
                                                ? ` • ${s.futureBooking?.totalBookings} bookings total`
                                                : ''
                                            }`
                                          : 'Manual Reserved Hold'
                                      }
                                      onClick={() => void openSessionModal(s)}
                                    >
                                      <i
                                        className={
                                          isOccupied
                                            ? 'bi bi-info-circle-fill'
                                            : statusInfo.isOverdue
                                            ? 'bi bi-exclamation-triangle-fill'
                                            : s.hasFutureBooking
                                            ? 'bi bi-clock-fill'
                                            : 'bi bi-bookmark-fill'
                                        }
                                      ></i>
                                    </button>
                                  )}

                                  {/* Edit Button: Hidden when slot has active occupancy, reservations, or is inactive */}
                                  {!isOccupiedOrReserved && !s.hasFutureBooking && s.isActive !== false && (
                                    <button
                                      type="button"
                                      className="btn btn-link p-0 text-secondary"
                                      style={{ fontSize: '0.72rem', lineHeight: 1 }}
                                      title="Edit slot"
                                      onClick={() => slotCrud.openEdit(s)}
                                    >
                                      <i className="bi bi-pencil"></i>
                                    </button>
                                  )}

                                  {/* Lifecycle: Deactivate when active, Reactivate / Delete when inactive */}
                                  {s.isActive !== false ? (
                                    <button
                                      type="button"
                                      className="btn btn-link p-0"
                                      style={{ fontSize: '0.72rem', lineHeight: 1, color: '#ef4444' }}
                                      title="Deactivate slot"
                                      onClick={() => void slotCrud.handleDeactivate(s)}
                                    >
                                      <i className="bi bi-pause-circle"></i>
                                    </button>
                                  ) : (
                                    <>
                                      <button
                                        type="button"
                                        className="btn btn-link p-0 text-success"
                                        style={{ fontSize: '0.72rem', lineHeight: 1 }}
                                        title="Reactivate slot"
                                        onClick={() => void slotCrud.handleReactivate(s)}
                                      >
                                        <i className="bi bi-play-circle"></i>
                                      </button>
                                      {!isOccupiedOrReserved && !s.hasFutureBooking && (
                                        <button
                                          type="button"
                                          className="btn btn-link p-0"
                                          style={{ fontSize: '0.72rem', lineHeight: 1, color: '#991b1b' }}
                                          title="Permanently delete slot"
                                          onClick={() => void slotCrud.remove(s.slotId)}
                                        >
                                          <i className="bi bi-trash"></i>
                                        </button>
                                      )}
                                    </>
                                  )}
                                </div>
                              </div>
                            </div>
                          )
                        })}
                      </div>
                    ) : (
                      /* ── Table View by Zone ────────────────────── */
                      <div className="table-responsive">
                        <table className="table table-sm table-hover align-middle mb-0" style={{ fontSize: '0.84rem' }}>
                          <thead className="table-light text-uppercase text-secondary" style={{ fontSize: '0.67rem', letterSpacing: '0.01em', fontWeight: 600 }}>
                            <tr>
                              <th style={{ width: '38px' }} className="text-center">#</th>
                              <ThSort
                                label="Slot Code"
                                sortKey="slotCode"
                                currentSortKey={slotSortKey}
                                currentSortDir={slotSortDir}
                                onSort={handleSlotSort}
                                style={{ width: '110px', whiteSpace: 'nowrap' }}
                              />
                              <ThSort
                                label="Vehicle Type"
                                sortKey="vehicleTypeName"
                                currentSortKey={slotSortKey}
                                currentSortDir={slotSortDir}
                                onSort={handleSlotSort}
                                style={{ width: '130px', whiteSpace: 'nowrap' }}
                              />
                              <ThSort
                                label="Operational Status"
                                sortKey="status"
                                currentSortKey={slotSortKey}
                                currentSortDir={slotSortDir}
                                onSort={handleSlotSort}
                                style={{ width: '145px', whiteSpace: 'nowrap' }}
                              />
                              <ThSort
                                label="Active Reservation / Occupant"
                                sortKey="futureBooking"
                                currentSortKey={slotSortKey}
                                currentSortDir={slotSortDir}
                                onSort={handleSlotSort}
                                style={{ whiteSpace: 'nowrap' }}
                              />
                              <ThSort
                                label="Created Date & Time"
                                sortKey="createdAt"
                                currentSortKey={slotSortKey}
                                currentSortDir={slotSortDir}
                                onSort={handleSlotSort}
                                style={{ width: '160px', whiteSpace: 'nowrap' }}
                              />
                              <th style={{ width: '100px', whiteSpace: 'nowrap' }} className="text-end pe-2">Actions</th>
                            </tr>
                          </thead>
                          <tbody>
                            {group.slots.map(s => {
                              const isSelected = s.slotId != null && sel.selectedSlotIds.has(s.slotId)
                              const rawStatus = (s.status || 'AVAILABLE').trim().toUpperCase()
                              const isOccupied = rawStatus === 'OCCUPIED'
                              const isReserved = rawStatus === 'RESERVED'
                              const isOccupiedOrReserved = isOccupied || isReserved
                              const statusInfo = getStatusBadge(rawStatus, s.isActive, s.hasFutureBooking, s.futureBooking)
                              const typeInfo = formatSlotVehicleType(s.vehicleTypeName || s.slotType)

                              return (
                                <tr key={s.slotId} className={isSelected ? 'table-primary' : ''}>
                                  <td className="text-center">
                                    <input
                                      type="checkbox"
                                      className="form-check-input"
                                      checked={isSelected}
                                      onChange={() => s.slotId && sel.toggleSlotSelection(s.slotId)}
                                    />
                                  </td>
                                  <td className="text-nowrap pe-3">
                                    <span className="fw-bold font-monospace text-dark">{s.slotCode}</span>
                                  </td>
                                  <td className="text-nowrap">
                                    <span className="d-inline-flex align-items-center" style={{ whiteSpace: 'nowrap' }}>
                                      <i className={`bi ${typeInfo.icon} text-secondary`} style={{ fontSize: '0.9rem', marginRight: '5px' }}></i>
                                      <span>{typeInfo.name}</span>
                                    </span>
                                  </td>
                                  <td className="text-nowrap">
                                    <span
                                      className={`badge ${statusInfo.tableBadgeClass || statusInfo.badgeClass}`}
                                      style={statusInfo.tableBadgeStyle || statusInfo.badgeStyle}
                                    >
                                      {statusInfo.tableLabel || statusInfo.label}
                                    </span>
                                  </td>
                                  <td>
                                    <div className="d-flex flex-wrap align-items-center gap-1">
                                      {isOccupiedOrReserved && (
                                        <button
                                          className="btn btn-xs btn-outline-primary py-0 px-2 fw-semibold"
                                          style={{ fontSize: '0.72rem', height: '22px' }}
                                          onClick={() => void openSessionModal(s)}
                                        >
                                          <i className="bi bi-eye me-1"></i>Inspect Session
                                        </button>
                                      )}
                                      {s.hasFutureBooking && s.futureBooking && (
                                        <span className="badge bg-warning bg-opacity-25 text-dark border border-warning" title={`Booking #${s.futureBooking.bookingId}`}>
                                          <i className="bi bi-clock-history me-1 text-warning-emphasis"></i>
                                          in {formatCountdown(s.futureBooking.minutesUntilStart)} — {s.futureBooking.customerName} ({s.futureBooking.licensePlate})
                                        </span>
                                      )}
                                      {!isOccupiedOrReserved && !(s.hasFutureBooking && s.futureBooking) && (
                                        <span className="text-muted small">—</span>
                                      )}
                                    </div>
                                  </td>
                                  <td className="text-nowrap">
                                    <span className="text-muted small font-monospace" style={{ whiteSpace: 'nowrap' }}>
                                      {formatFullDateTime(s.createdAt)}
                                    </span>
                                  </td>
                                  <td className="text-end pe-2">
                                    <div className="btn-group btn-group-sm">
                                      {(isOccupiedOrReserved || s.hasFutureBooking) && (
                                        <button
                                          className="btn btn-outline-primary btn-sm py-0 px-2"
                                          title="View Live Session Details"
                                          onClick={() => void openSessionModal(s)}
                                        >
                                          <i className="bi bi-info-circle"></i>
                                        </button>
                                      )}
                                      {!isOccupiedOrReserved && !s.hasFutureBooking && s.isActive !== false && (
                                        <button
                                          className="btn btn-outline-secondary btn-sm py-0 px-2"
                                          title="Edit slot details"
                                          onClick={() => slotCrud.openEdit(s)}
                                        >
                                          <i className="bi bi-pencil"></i>
                                        </button>
                                      )}
                                      {s.isActive !== false ? (
                                        <button
                                          className="btn btn-outline-danger btn-sm py-0 px-2"
                                          style={{ color: '#ef4444', borderColor: '#fca5a5' }}
                                          title="Deactivate slot"
                                          onClick={() => void slotCrud.handleDeactivate(s)}
                                        >
                                          <i className="bi bi-pause-circle"></i>
                                        </button>
                                      ) : (
                                        <>
                                          <button
                                            className="btn btn-outline-success btn-sm py-0 px-2"
                                            title="Reactivate slot"
                                            onClick={() => void slotCrud.handleReactivate(s)}
                                          >
                                            <i className="bi bi-play-circle"></i>
                                          </button>
                                          {!isOccupiedOrReserved && !s.hasFutureBooking && (
                                            <button
                                              className="btn btn-sm py-0 px-2"
                                              style={{ color: '#ffffff', backgroundColor: '#991b1b', borderColor: '#991b1b' }}
                                              title="Permanently delete slot"
                                              onClick={() => void slotCrud.remove(s.slotId)}
                                            >
                                              <i className="bi bi-trash"></i>
                                            </button>
                                          )}
                                        </>
                                      )}
                                    </div>
                                  </td>
                                </tr>
                              )
                            })}
                          </tbody>
                        </table>
                      </div>
                    )}
                  </div>
                )}
              </div>
            )
          })
        )}
      </div>

      {/* ── Bulk Addition Modal ──────────────────────────── */}
      {bulkAddModalOpen && (
        <Modal onClose={() => setBulkAddModalOpen(false)}>
          <form onSubmit={submitBulkAddition}>
            <ModalHeader close={() => setBulkAddModalOpen(false)} title="Bulk Addition — Create Multiple Slots in Sequence" />
            <div className="p-3">
              <div className="mb-3">
                <label className="form-label fw-bold">Target Zone (Area) *</label>
                <select
                  name="areaId"
                  required
                  className="form-select"
                  value={selectedBulkAreaId}
                  onChange={e => setSelectedBulkAreaId(Number(e.target.value))}
                >
                  <option value="">-- Select target zone --</option>
                  {areas
                    .filter(a => a.status === 'ACTIVE')
                    .slice()
                    .sort((a, b) => (a.areaCode || '').localeCompare(b.areaCode || '', undefined, { numeric: true }))
                    .map(a => (
                      <option key={a.areaId} value={a.areaId}>
                        {a.areaCode} ({a.vehicleTypeId ? 'Dedicated' : 'Hybrid'} • {a.description || 'Zone'})
                      </option>
                    ))}
                </select>
              </div>

              <div className="mb-3">
                <label className="form-label fw-bold">Vehicle Type</label>
                <select
                  name="vehicleTypeId"
                  className="form-select"
                  defaultValue=""
                  required={!bulkDedicatedVt}
                  key={`bulk-vt-${selectedBulkAreaId}`}
                >
                  {bulkDedicatedVt ? (
                    <option value="">-- Use zone default ({bulkDedicatedVt.typeName}) --</option>
                  ) : (
                    <>
                      <option value="">-- Select vehicle type (Required) --</option>
                      {concreteVehicleTypes.map(v => (
                        <option key={v.vehicleTypeId} value={v.vehicleTypeId}>{v.typeName}</option>
                      ))}
                    </>
                  )}
                </select>
                <div className="form-text text-muted small mt-1">
                  {bulkDedicatedVt
                    ? `This zone is dedicated to ${bulkDedicatedVt.typeName}. Created slots will inherit this type.`
                    : 'Hybrid zone: You must select the vehicle type for these slots.'}
                </div>
              </div>

              <div className="mb-3">
                <label className="form-label fw-bold">Number of Slots to Create *</label>
                <input type="number" name="count" defaultValue={10} min={1} max={100} required className="form-control" />
                <div className="form-text">Automatically finds highest slot number in zone and appends next in sequence.</div>
              </div>

              <div className="mb-3">
                <label className="form-label">Custom Code Prefix (Optional)</label>
                <input name="prefix" className="form-control" placeholder="Defaults to Zone Code prefix (e.g. A-)" />
              </div>
            </div>
            <ModalFooter busy={false} close={() => setBulkAddModalOpen(false)} label="Create Slots in Sequence" />
          </form>
        </Modal>
      )}

      {/* ── Single Slot Modal ────────────────────────────── */}
      {slotCrud.modalOpen && (
        <Modal onClose={slotCrud.close} className={slotCrud.editing ? 'sp-modal-sm' : ''}>
          <form onSubmit={slotCrud.submit}>
            <ModalHeader close={slotCrud.close} title={slotCrud.editing ? `Edit Slot ${slotCrud.editing.slotCode}` : 'Create Parking Slot'} />
            <div className="p-3">
              {slotCrud.editing ? (
                (() => {
                  const editSlotArea = areas.find(a => a.areaId === slotCrud.editing?.areaId)
                  const isHybridZone = editSlotArea ? editSlotArea.vehicleTypeId == null : false
                  const dedicatedVt = editSlotArea?.vehicleTypeId != null
                    ? vehicleTypes.find(v => v.vehicleTypeId === editSlotArea.vehicleTypeId)
                    : null
                  const currentVtId = slotCrud.editing.vehicleTypeId != null
                    ? String(slotCrud.editing.vehicleTypeId)
                    : (concreteVehicleTypes.find(v => v.typeName?.toLowerCase() === (slotCrud.editing?.slotType || '').toLowerCase())?.vehicleTypeId != null
                        ? String(concreteVehicleTypes.find(v => v.typeName?.toLowerCase() === (slotCrud.editing?.slotType || '').toLowerCase())!.vehicleTypeId)
                        : '')

                  return (
                    <>
                      {/* Hidden metadata preserving slot's physical zone */}
                      <input type="hidden" name="areaId" value={String(slotCrud.editing.areaId || '')} />

                      {/* Vehicle Type: Editable if Hybrid Zone, Locked Single View if Dedicated Zone */}
                      {isHybridZone ? (
                        <div className="mb-3">
                          <div className="d-flex align-items-center justify-content-between mb-1">
                            <label className="form-label fw-bold mb-0">Vehicle Type *</label>
                            <span className="badge bg-primary-subtle text-primary border border-primary-subtle" style={{ fontSize: '0.72rem' }}>
                              <i className="bi bi-shuffle me-1"></i>Hybrid Zone
                            </span>
                          </div>
                          <select
                            name="vehicleTypeId"
                            className="form-select"
                            required
                            defaultValue={currentVtId}
                          >
                            <option value="" disabled>-- Select Vehicle Type --</option>
                            {concreteVehicleTypes.map(vt => (
                              <option key={vt.vehicleTypeId} value={vt.vehicleTypeId}>
                                {vt.typeName} {vt.description ? `(${vt.description})` : ''}
                              </option>
                            ))}
                          </select>
                          <div className="form-text small text-muted mt-1">
                            Since this zone is Hybrid, you can designate this specific slot's vehicle type.
                          </div>
                        </div>
                      ) : (
                        <div className="mb-3">
                          <input
                            type="hidden"
                            name="vehicleTypeId"
                            value={slotCrud.editing.vehicleTypeId != null ? String(slotCrud.editing.vehicleTypeId) : (dedicatedVt?.vehicleTypeId != null ? String(dedicatedVt.vehicleTypeId) : '')}
                          />
                          <input type="hidden" name="slotType" value={slotCrud.editing.slotType || dedicatedVt?.typeName || ''} />
                          <label className="form-label fw-bold">Vehicle Type (Locked to Zone)</label>
                          <div className="input-group">
                            <span className="input-group-text bg-light">
                              <i className={`bi ${formatSlotVehicleType(dedicatedVt?.typeName || slotCrud.editing.vehicleTypeName || slotCrud.editing.slotType).icon}`}></i>
                            </span>
                            <input
                              type="text"
                              className="form-control bg-light text-muted"
                              readOnly
                              disabled
                              value={`${dedicatedVt?.typeName || slotCrud.editing.vehicleTypeName || slotCrud.editing.slotType || 'Standard'} (Zone Dedicated)`}
                            />
                          </div>
                          <div className="form-text small text-muted mt-1">
                            Vehicle type is governed by parent zone {editSlotArea?.areaCode || 'Dedicated'}.
                          </div>
                        </div>
                      )}

                      {/* Operational Status */}
                      <div className="mb-3">
                        <label className="form-label fw-bold">Operational Status</label>
                        <select
                          name="status"
                          className="form-select"
                          defaultValue={
                            slotCrud.editing.isActive === false
                              ? 'Disabled'
                              : (slotCrud.editing.status || '').trim().toUpperCase() === 'MAINTENANCE'
                              ? 'Maintenance'
                              : 'Available'
                          }
                        >
                          <option value="Available">🟢 Available (Active for booking)</option>
                          <option value="Maintenance">🟣 Maintenance (Temporarily offline)</option>
                          <option value="Disabled">⚫ Disabled (Inactive)</option>
                        </select>
                      </div>

                      {/* Slot Code */}
                      <div className="mb-3">
                        <label className="form-label fw-bold">Slot Code *</label>
                        <input
                          name="slotCode"
                          defaultValue={slotCrud.editing.slotCode ?? ''}
                          className="form-control font-monospace fw-semibold"
                          placeholder="e.g. A-101"
                          required
                        />
                      </div>

                      {slotCrud.editing.createdAt && (
                        <div className="text-muted small d-flex align-items-center gap-1 mt-2">
                          <i className="bi bi-calendar3"></i>Created At: {formatFullDateTime(slotCrud.editing.createdAt)}
                        </div>
                      )}
                    </>
                  )
                })()
              ) : (
                <>
                  <div className="mb-3">
                    <label className="form-label fw-bold">Target Zone (Area) *</label>
                    <select
                      name="areaId"
                      required
                      className="form-select"
                      value={selectedSingleAreaId}
                      onChange={e => setSelectedSingleAreaId(Number(e.target.value))}
                    >
                      <option value="">-- Select target zone --</option>
                      {areas
                        .filter(a => a.status === 'ACTIVE')
                        .slice()
                        .sort((a, b) => (a.areaCode || '').localeCompare(b.areaCode || '', undefined, { numeric: true }))
                        .map(a => (
                          <option key={a.areaId} value={a.areaId}>
                            {a.areaCode} ({a.vehicleTypeId ? 'Dedicated' : 'Hybrid'} • {a.description || 'Zone'})
                          </option>
                        ))}
                    </select>
                  </div>

                  <div className="mb-3">
                    <label className="form-label fw-bold">Vehicle Type</label>
                    <select
                      name="vehicleTypeId"
                      className="form-select"
                      defaultValue=""
                      required={!singleDedicatedVt}
                      key={`single-vt-${selectedSingleAreaId}-new`}
                    >
                      {singleDedicatedVt ? (
                        <option value="">-- Use zone default ({singleDedicatedVt.typeName}) --</option>
                      ) : (
                        <>
                          <option value="">-- Select vehicle type (Required) --</option>
                          {concreteVehicleTypes.map(v => (
                            <option key={v.vehicleTypeId} value={v.vehicleTypeId}>{v.typeName}</option>
                          ))}
                        </>
                      )}
                    </select>
                    <div className="form-text text-muted small mt-1">
                      {singleDedicatedVt
                        ? `This zone is dedicated to ${singleDedicatedVt.typeName}. Slots will inherit this type.`
                        : 'Hybrid zone: Select the vehicle type for this slot.'}
                    </div>
                  </div>

                  <div className="mb-3">
                    <label className="form-label">Custom Slot Code (Optional)</label>
                    <input
                      name="slotCode"
                      className="form-control"
                      placeholder="Leave blank to auto-generate next in sequence (e.g. A-005)"
                    />
                  </div>
                </>
              )}
            </div>
            <ModalFooter busy={false} close={slotCrud.close} label={slotCrud.editing ? 'Save Changes' : 'Create Slot'} />
          </form>
        </Modal>
      )}

      {/* ── Bulk Action Target Selection Modal ───────────── */}
      {sel.bulkModalOpen && sel.bulkActionType && (
        <Modal onClose={() => sel.setBulkModalOpen(false)}>
          <form
            onSubmit={e => {
              e.preventDefault()
              const fd = new FormData(e.currentTarget)
              const val = String(fd.get('targetValue') || '')
              void sel.executeBatchAction(sel.bulkActionType!, val)
            }}
          >
            <ModalHeader
              close={() => sel.setBulkModalOpen(false)}
              title={`Batch Action: ${sel.bulkActionType === 'reassign-area' ? 'Move Slots to Zone' : 'Change Slot Vehicle Type'}`}
            />
            <div className="p-3">
              <p className="text-muted small">
                Apply this change to all <strong>{sel.selectedSlotIds.size} selected slots</strong>.
              </p>

              {sel.bulkActionType === 'reassign-area' && (
                <div className="mb-3">
                  <label className="form-label fw-bold">Select Destination Zone</label>
                  <select name="targetValue" className="form-select" required>
                    <option value="">-- Choose target zone --</option>
                    {areas
                      .slice()
                      .sort((a, b) => (a.areaCode || '').localeCompare(b.areaCode || '', undefined, { numeric: true }))
                      .map(a => (
                        <option key={a.areaId} value={a.areaId}>{a.areaCode} ({a.description || 'Zone'})</option>
                      ))}
                  </select>
                </div>
              )}

              {sel.bulkActionType === 'change-type' && (
                <div className="mb-3">
                  <label className="form-label fw-bold">Select Vehicle Type</label>
                  <select name="targetValue" className="form-select" required>
                    <option value="">-- Choose vehicle type --</option>
                    {concreteVehicleTypes.map(v => (
                      <option key={v.vehicleTypeId} value={v.vehicleTypeId}>{v.typeName}</option>
                    ))}
                  </select>
                </div>
              )}
            </div>
            <ModalFooter busy={false} close={() => sel.setBulkModalOpen(false)} label="Apply Batch Change" />
          </form>
        </Modal>
      )}

      {/* ── Slot Session Details Modal ───────────────────── */}
      {sessionModalSlot && (
        <Modal onClose={() => setSessionModalSlot(null)}>
          <ModalHeader close={() => setSessionModalSlot(null)} title={`Live Session: Slot ${sessionModalSlot.slotCode}`} />
          <div className="p-3">
            <div className="d-flex align-items-center justify-content-between mb-3 border-bottom pb-2">
              <div>
                <span className="fw-bold fs-5 text-dark">{sessionModalSlot.slotCode}</span>
                <span className="badge bg-light text-dark border ms-2">{sessionModalSlot.vehicleTypeName || sessionModalSlot.slotType || 'Car'}</span>
              </div>
              <div className="d-flex align-items-center gap-2">
                {sessionModalSlot.createdAt && (
                  <span className="text-muted small">
                    <i className="bi bi-calendar3 me-1"></i>{formatFullDateTime(sessionModalSlot.createdAt)}
                  </span>
                )}
                <span className={`badge ${(sessionModalSlot.status || '').trim().toUpperCase() === 'OCCUPIED' ? 'bg-danger' : 'bg-warning text-dark'}`}>
                  {sessionModalSlot.status}
                </span>
              </div>
            </div>

            {loadingSession ? (
              <div className="p-4 text-center text-muted">
                <div className="spinner-border spinner-border-sm me-2" role="status"></div>
                Loading live session details...
              </div>
            ) : sessionData && (sessionData.bookingId || sessionData.ticketId || (sessionData.licensePlate && sessionData.licensePlate !== 'N/A')) ? (
              <div className="space-y-3">
                {sessionModalSlot.hasFutureBooking && sessionModalSlot.futureBooking && sessionModalSlot.futureBooking.minutesUntilStart < -15 && (
                  <div className="alert alert-danger py-2 px-3 small d-flex align-items-center justify-content-between mb-3 shadow-sm">
                    <div>
                      <i className="bi bi-exclamation-triangle-fill me-1 fs-6 text-danger"></i>
                      <strong>Overdue Arrival:</strong> Customer has missed their scheduled arrival time by {formatCountdown(sessionModalSlot.futureBooking.minutesUntilStart)}.
                    </div>
                  </div>
                )}

                {sessionModalSlot.hasFutureBooking && sessionModalSlot.futureBooking && sessionModalSlot.futureBooking.minutesUntilStart <= 0 && sessionModalSlot.futureBooking.minutesUntilStart >= -15 && (
                  <div className="alert alert-warning py-2 px-3 small d-flex align-items-center justify-content-between mb-3 shadow-sm">
                    <div>
                      <i className="bi bi-clock-history me-1 fs-6 text-warning-emphasis"></i>
                      <strong>Awaiting Arrival:</strong> Customer occupation window is active. Customer is expected to arrive now.
                    </div>
                  </div>
                )}

                {sessionModalSlot.hasFutureBooking && sessionModalSlot.futureBooking && sessionModalSlot.futureBooking.minutesUntilStart > 0 && (
                  <div className="alert alert-info py-2 px-3 small d-flex align-items-center justify-content-between mb-3 shadow-sm">
                    <div>
                      <i className="bi bi-clock me-1 fs-6 text-info-emphasis"></i>
                      <strong>Upcoming Reservation:</strong> Customer arrival is scheduled in {formatCountdown(sessionModalSlot.futureBooking.minutesUntilStart)}.
                    </div>
                  </div>
                )}

                {sessionModalSlot.hasFutureBooking && sessionModalSlot.futureBooking && (sessionModalSlot.futureBooking.totalBookings ?? 1) > 1 && (
                  <div className="alert alert-secondary py-2 px-3 small d-flex align-items-center mb-3 shadow-sm border">
                    <i className="bi bi-calendar-range me-2 fs-6 text-primary"></i>
                    <div>
                      <strong>Multiple Scheduled Reservations:</strong> This slot has {sessionModalSlot.futureBooking.totalBookings} upcoming bookings across different time periods.
                    </div>
                  </div>
                )}

                {sessionData.isHistorical && (
                  <div className="alert alert-warning py-2 px-3 small d-flex align-items-center justify-content-between mb-3 shadow-sm">
                    <div>
                      <i className="bi bi-clock-history me-1 fs-6"></i>
                      <strong>Historical Session:</strong> This customer session has completed, but the slot status is currently still set to {sessionModalSlot.status}.
                    </div>
                    <button
                      type="button"
                      className="btn btn-success btn-sm ms-2 text-nowrap"
                      onClick={() => {
                        void slotCrud.quickSetStatus(sessionModalSlot, 'Available')
                        setSessionModalSlot(null)
                      }}
                    >
                      <i className="bi bi-check2-circle me-1"></i>Release to Available
                    </button>
                  </div>
                )}

                <div className="card border-0 bg-light p-3 mb-3">
                  <h6 className="fw-bold mb-2 text-primary"><i className="bi bi-person me-1"></i>Customer Details</h6>
                  <div className="row g-2 small">
                    <div className="col-6"><span className="text-muted d-block">Full Name</span><strong>{sessionData.customerName || 'Guest'}</strong></div>
                    <div className="col-12"><span className="text-muted d-block">Email</span><span>{sessionData.customerEmail || 'N/A'}</span></div>
                    {sessionData.hasMonthlyPass && (
                      <div className="col-12 mt-1">
                        <div className="badge bg-success-subtle text-success border border-success px-2 py-1" style={{ fontSize: '0.75rem' }}>
                          <i className="bi bi-patch-check-fill me-1"></i>
                          Active Monthly Pass Holder {sessionData.monthlyPassCode ? `(${sessionData.monthlyPassCode})` : ''}
                          {sessionData.monthlyPassPlan ? ` • ${sessionData.monthlyPassPlan}` : ''}
                        </div>
                      </div>
                    )}
                  </div>
                </div>

                <div className="card border-0 bg-light p-3 mb-3">
                  <h6 className="fw-bold mb-2 text-info"><i className="bi bi-car-front me-1"></i>Vehicle & Ticket Details</h6>
                  <div className="row g-2 small">
                    <div className="col-6"><span className="text-muted d-block">License Plate</span><span className="badge bg-dark fs-6 font-monospace">{sessionData.licensePlate || 'N/A'}</span></div>
                    <div className="col-6"><span className="text-muted d-block">Vehicle Type</span><strong>{sessionData.vehicleTypeName || 'Car'}</strong></div>
                    {sessionData.entryTime && (
                      <div className="col-12"><span className="text-muted d-block">Entry Timestamp</span><strong>{formatFullDateTime(sessionData.entryTime)}</strong></div>
                    )}
                    {sessionData.startTime && (
                      <div className="col-6"><span className="text-muted d-block">Booking Start</span><span>{formatFullDateTime(sessionData.startTime)}</span></div>
                    )}
                    {sessionData.endTime && (
                      <div className="col-6"><span className="text-muted d-block">Expected Departure</span><span>{formatFullDateTime(sessionData.endTime)}</span></div>
                    )}
                    {sessionData.ticketCode && (
                      <div className="col-6"><span className="text-muted d-block">Ticket ID</span><code>{sessionData.ticketCode}</code></div>
                    )}
                    {sessionData.paymentMethod && (
                      <div className="col-6"><span className="text-muted d-block">Payment Method</span><span className="badge bg-secondary">{formatPaymentMethodLabel(sessionData.paymentMethod)}</span></div>
                    )}
                  </div>
                </div>
              </div>
            ) : (
              <div className="p-3 text-center">
                <div className="mb-2">
                  <span className="badge bg-secondary fs-6 px-3 py-1">
                    <i className="bi bi-person-fill-lock me-1"></i>Manual Slot Override
                  </span>
                </div>
                <h6 className="fw-bold mb-1">Slot is marked as {sessionModalSlot.status}</h6>
                <p className="text-muted small mb-3">
                  This slot was manually set to <strong>{sessionModalSlot.status}</strong> by staff or an administrator. No active customer reservation is attached.
                </p>
                <div className="d-flex justify-content-center gap-2">
                  <button
                    type="button"
                    className="btn btn-success btn-sm"
                    onClick={() => {
                      void slotCrud.quickSetStatus(sessionModalSlot, 'Available')
                      setSessionModalSlot(null)
                    }}
                  >
                    <i className="bi bi-check2-circle me-1"></i>Release to Available
                  </button>
                  <button
                    type="button"
                    className="btn btn-outline-secondary btn-sm"
                    onClick={() => {
                      void slotCrud.quickSetStatus(sessionModalSlot, 'Maintenance')
                      setSessionModalSlot(null)
                    }}
                  >
                    <i className="bi bi-tools me-1"></i>Set Maintenance
                  </button>
                </div>
              </div>
            )}
          </div>
          <div className="modal-footer border-top bg-light p-2 d-flex justify-content-end">
            <button type="button" className="btn btn-secondary btn-sm" onClick={() => setSessionModalSlot(null)}>Close</button>
          </div>
        </Modal>
      )}
    </div>
  )
}
