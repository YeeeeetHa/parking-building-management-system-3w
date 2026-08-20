import { useState, useEffect, useMemo, useTransition, type FormEvent } from 'react'
import { requestJson } from '../adminApi'
import { Modal, ModalHeader, ModalFooter } from '../adminShared'
import { BASE, MAP_LAYOUT_OPTIONS } from './types'
import { resolveEffectiveLayout } from './facilityHelpers'
import { useSlotSelection } from './useSlotSelection'
import type { Building, Floor, Area, Slot, VehicleType } from './types'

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
  quickSetStatus: (s: Slot, newStatus: 'Available' | 'Maintenance' | 'Disabled') => Promise<void>
}

/* ── Slot CRUD helpers ───────────────────────────────────────────── */

function useSlotCrud(vehicleTypes: VehicleType[], onRefresh: () => Promise<void>, showAlert: Props['showAlert']): SlotCrud {
  const [modalOpen, setModalOpen] = useState(false)
  const [editing, setEditing] = useState<Slot | null>(null)

  async function submit(e: FormEvent) {
    e.preventDefault()
    const values = Object.fromEntries(new FormData(e.currentTarget as HTMLFormElement).entries()) as any
    const chosenVtId = values.vehicleTypeId ? Number(values.vehicleTypeId) : undefined
    const matchedVt = vehicleTypes.find(v => v.vehicleTypeId === chosenVtId)
    if (matchedVt) {
      values.slotType = matchedVt.typeName
    }

    const targetAreaId = values.areaId ? Number(values.areaId) : (editing?.areaId ?? null)
    const targetArea = targetAreaId ? vehicleTypes /* not used */ : null
    // If vehicleTypeId is not selected and zone is hybrid (no dedicated vehicle type in zone), require it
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
        values.slotId = editing.slotId
        await requestJson(`${BASE}/slots`, {
          method: 'PUT',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: new URLSearchParams(values),
        })
        showAlert('Slot updated successfully', 'success')
      } else {
        await requestJson(`${BASE}/slots`, {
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
    if (!confirm('Delete this slot?')) return
    try {
      await requestJson(`${BASE}/slots?slotId=${id}`, { method: 'DELETE' })
      showAlert('Slot deleted successfully', 'success')
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : 'Failed to delete slot', 'danger')
    }
  }

  async function quickSetStatus(s: Slot, newStatus: 'Available' | 'Maintenance' | 'Disabled') {
    if (!s.slotId) return
    const rawSt = (s.status || '').trim().toUpperCase()
    if (rawSt === 'OCCUPIED' && newStatus !== 'Available') {
      showAlert('Cannot change an occupied slot to maintenance or disabled. Release to Available first.', 'danger')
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
      await requestJson(`${BASE}/slots`, {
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
    openEdit: (s: Slot) => { setEditing(s); setModalOpen(true) },
    close: () => setModalOpen(false),
    submit, remove, quickSetStatus,
  }
}

function formatSlotVehicleType(type?: string): string {
  const t = (type || 'Standard').trim()
  if (/motorbike|xe\s*m[áa]y/i.test(t)) return 'Motorbike'
  if (/sedan/i.test(t)) return 'Sedan'
  if (/suv|truck|xe\s*t[ảa]i/i.test(t)) return 'SUV'
  if (/ev|electric/i.test(t)) return 'EV'
  return t
}

/* ── Status Dot & Card Styling Helpers ───────────────────────────── */

function getStatusBadge(status?: string, isActive?: boolean) {
  if (isActive === false) {
    return {
      label: 'Inactive',
      dotClass: 'bg-secondary',
      cardClass: 'border-secondary bg-light opacity-75',
      dotStyle: { backgroundColor: '#6c757d' },
      cardStyle: { borderColor: '#6c757d' },
    }
  }
  const s = (status || 'AVAILABLE').toUpperCase()
  if (s === 'OCCUPIED') {
    return {
      label: 'Occupied',
      dotClass: 'bg-danger',
      cardClass: 'border-danger bg-danger-subtle',
      dotStyle: { backgroundColor: '#dc3545' },
      cardStyle: { borderColor: '#dc3545' },
    }
  }
  if (s === 'RESERVED') {
    return {
      label: 'Reserved',
      dotClass: 'bg-warning',
      cardClass: 'border-warning bg-warning-subtle',
      dotStyle: { backgroundColor: '#ffc107' },
      cardStyle: { borderColor: '#ffc107' },
    }
  }
  if (s === 'MAINTENANCE') {
    return {
      label: 'Maintenance',
      dotClass: 'bg-purple',
      cardClass: 'border-purple',
      dotStyle: { backgroundColor: '#6f42c1' },
      cardStyle: { borderColor: '#bca3f0', backgroundColor: '#f5f0fd' },
    }
  }
  return {
    label: 'Available',
    dotClass: 'bg-success',
    cardClass: 'border-success-subtle bg-white',
    dotStyle: { backgroundColor: '#198754' },
    cardStyle: {},
  }
}

/* ── Main Tab Component ──────────────────────────────────────────── */

export default function SlotManagementTab({ buildings, floors, areas, slots, vehicleTypes, onRefresh, showAlert }: Props) {
  const concreteVehicleTypes = vehicleTypes.filter(
    v => !v.typeName.toLowerCase().includes('hybrid') && !v.typeName.toLowerCase().includes('multi-vehicle')
  )
  const sel = useSlotSelection(areas, slots, onRefresh, showAlert)
  const slotCrud = useSlotCrud(vehicleTypes, onRefresh, showAlert)

  // Filters
  const [selectedBuildingFilter, setSelectedBuildingFilter] = useState<number | 'ALL'>('ALL')
  const [selectedStatusFilter, setSelectedStatusFilter] = useState<string>('ALL')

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

  // Interactive badge dropdown state
  const [activeDropdownSlotId, setActiveDropdownSlotId] = useState<number | null>(null)
  const [dropdownPlacement, setDropdownPlacement] = useState<{ horizontal: 'left' | 'right'; vertical: 'top' | 'bottom' }>({ horizontal: 'left', vertical: 'bottom' })
  const [dropdownSessionData, setDropdownSessionData] = useState<Record<number, any>>({})
  const [dropdownLoadingId, setDropdownLoadingId] = useState<number | null>(null)

  useEffect(() => {
    function handleClickOutside() {
      setActiveDropdownSlotId(null)
    }
    window.addEventListener('click', handleClickOutside)
    return () => window.removeEventListener('click', handleClickOutside)
  }, [])

  // Clear cached dropdown session data whenever slots list updates or refreshes
  useEffect(() => {
    setDropdownSessionData({})
  }, [slots])

  async function toggleSlotDropdown(s: Slot, e: React.MouseEvent) {
    e.stopPropagation()
    if (!s.slotId) return
    if (activeDropdownSlotId === s.slotId) {
      setActiveDropdownSlotId(null)
      return
    }

    const btn = e.currentTarget as HTMLElement
    const card = btn.closest('.rounded.border.position-relative') as HTMLElement | null
    const container = (card?.closest('.d-flex.flex-wrap') || card?.closest('.card-body')) as HTMLElement | null

    const rawSt = (s.status || '').trim().toUpperCase()
    const isOccupiedOrReserved = rawSt === 'OCCUPIED' || rawSt === 'RESERVED'
    const isLargePopover = isOccupiedOrReserved || !!s.hasFutureBooking
    const popoverReach = isLargePopover ? 285 : 210
    const popoverHeight = isLargePopover ? 240 : 180

    if (card && container) {
      const cardRect = card.getBoundingClientRect()
      const containerRect = container.getBoundingClientRect()

      const rightBoundary = Math.min(containerRect.right, window.innerWidth)
      const spaceOnRight = rightBoundary - cardRect.left
      const horizontal = spaceOnRight < popoverReach ? 'right' : 'left'

      const bottomBoundary = Math.min(containerRect.bottom, window.innerHeight)
      const spaceOnBottom = bottomBoundary - cardRect.bottom
      const spaceAboveInContainer = cardRect.top - containerRect.top
      const spaceAboveInWindow = cardRect.top

      // Only flip upwards if there is plenty of visible room above INSIDE the container to prevent clipping top-row slots
      const vertical = (spaceOnBottom < 200 && spaceAboveInContainer >= popoverHeight && spaceAboveInWindow >= popoverHeight) ? 'top' : 'bottom'

      setDropdownPlacement({ horizontal, vertical })
    } else if (card) {
      const rect = card.getBoundingClientRect()
      const horizontal = (window.innerWidth - rect.left < 285) ? 'right' : 'left'
      const vertical = (window.innerHeight - rect.bottom < 220 && rect.top >= popoverHeight) ? 'top' : 'bottom'
      setDropdownPlacement({ horizontal, vertical })
    }

    setActiveDropdownSlotId(s.slotId)
    if (isOccupiedOrReserved || s.hasFutureBooking) {
      setDropdownLoadingId(s.slotId)
      try {
        const res = await requestJson<any>(`${BASE}/slots/session?slotId=${s.slotId}`)
        if (res && res.session) {
          setDropdownSessionData(prev => ({ ...prev, [s.slotId!]: res.session }))
        }
      } catch {
        // ignore
      } finally {
        setDropdownLoadingId(null)
      }
    }
  }

  async function openSessionModal(s: Slot) {
    if (!s.slotId) return
    setSessionModalSlot(s)
    setSessionData(null)
    setLoadingSession(true)
    try {
      const res = await requestJson<any>(`${BASE}/slots/session?slotId=${s.slotId}`)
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

  // Synchronize available areas for Zone filter based on selected Building
  const availableFilterAreas = useMemo(() => {
    if (selectedBuildingFilter === 'ALL') return areas
    const floorIdsInBuilding = new Set(
      floors.filter(f => f.buildingId === selectedBuildingFilter).map(f => f.floorId)
    )
    return areas.filter(a => a.floorId != null && floorIdsInBuilding.has(a.floorId))
  }, [areas, floors, selectedBuildingFilter])

  // Synchronize initial area selection and load session when single slot modal opens
  useEffect(() => {
    if (slotCrud.modalOpen) {
      if (slotCrud.editing?.areaId) {
        setSelectedSingleAreaId(slotCrud.editing.areaId)
      } else {
        const firstActive = areas.find(a => a.status === 'ACTIVE')
        setSelectedSingleAreaId(firstActive ? firstActive.areaId! : (areas[0]?.areaId ?? ''))
      }
      const editSt = (slotCrud.editing?.status || '').trim().toUpperCase()
      if (slotCrud.editing?.slotId && (editSt === 'OCCUPIED' || editSt === 'RESERVED')) {
        void openSessionModal(slotCrud.editing)
      }
    }
  }, [slotCrud.modalOpen, slotCrud.editing, areas])

  // Synchronize initial area selection when bulk modal opens
  useEffect(() => {
    if (bulkAddModalOpen) {
      const firstActive = areas.find(a => a.status === 'ACTIVE')
      setSelectedBulkAreaId(firstActive ? firstActive.areaId! : (areas[0]?.areaId ?? ''))
    }
  }, [bulkAddModalOpen, areas])

  // Real-time 30s background auto-polling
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
          showAlert('Slot statuses updated', 'success')
        })
        .catch(err => showAlert(err instanceof Error ? err.message : 'Refresh failed', 'danger'))
        .finally(() => setIsRefreshing(false))
    })
  }

  async function submitBulkAddition(e: FormEvent) {
    e.preventDefault()
    const values = Object.fromEntries(new FormData(e.currentTarget as HTMLFormElement).entries()) as any
    const chosenVtId = values.vehicleTypeId ? Number(values.vehicleTypeId) : undefined
    const matchedVt = vehicleTypes.find(v => v.vehicleTypeId === chosenVtId)
    if (matchedVt) {
      values.slotType = matchedVt.typeName
    }

    if (!bulkDedicatedVt && !chosenVtId) {
      showAlert('Please select a specific vehicle type for slots in this hybrid zone', 'danger')
      return
    }

    try {
      const res = await requestJson<{ success: boolean; createdCount: number; startCode: string; endCode: string }>(
        `${BASE}/slots/bulk-create`,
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

  // Computed visible slot groups after Building, Zone, and Status filtering
  const visibleGroups = useMemo(() => {
    return sel.slotsByArea
      .filter(g => {
        if (!g.area) return selectedBuildingFilter === 'ALL' && sel.selectedZoneFilter === 'ALL'
        if (selectedBuildingFilter !== 'ALL') {
          const floor = floors.find(f => f.floorId === g.area?.floorId)
          const targetBuilding = buildings?.find(b => Number(b.buildingId) === Number(selectedBuildingFilter))
          const matchesFloorBuilding = floor?.buildingId != null && Number(floor.buildingId) === Number(selectedBuildingFilter)
          const matchesBuildingName = targetBuilding && g.area?.buildingName && g.area.buildingName.toLowerCase() === targetBuilding.name.toLowerCase()
          if (!matchesFloorBuilding && !matchesBuildingName) return false
        }
        if (sel.selectedZoneFilter !== 'ALL' && g.area.areaId !== sel.selectedZoneFilter) {
          return false
        }
        return true
      })
      .map(group => {
        const filteredSlots = group.slots.filter(s => {
          if (selectedStatusFilter === 'ALL') return true
          if (selectedStatusFilter === 'INACTIVE') return s.isActive === false
          if (s.isActive === false) return false
          const st = (s.status || 'AVAILABLE').trim().toUpperCase()
          if (selectedStatusFilter === 'AVAILABLE') {
            return st !== 'OCCUPIED' && st !== 'RESERVED' && st !== 'MAINTENANCE' && st !== 'REMOVED'
          }
          return st === selectedStatusFilter
        })
        return { ...group, slots: filteredSlots }
      })
      .filter(group => group.slots.length > 0)
  }, [sel.slotsByArea, selectedBuildingFilter, sel.selectedZoneFilter, selectedStatusFilter, floors, buildings])

  return (
    <div className="card shadow-sm border-0">
      {/* ── Header ──────────────────────────────────── */}
      <div className="card-header bg-white py-3 d-flex flex-wrap justify-content-between align-items-center gap-2">
        <div>
          <h6 className="mb-0 fw-bold">
            <i className="bi bi-grid-fill me-2 text-primary"></i>Parking Slots ({slots.length})
          </h6>
          <small className="text-muted" style={{ fontSize: '0.75rem' }}>
            Auto-refreshing every 30s • Last sync: {lastRefreshedAt.toLocaleTimeString()}
          </small>
        </div>
        <div className="d-flex gap-2 align-items-center">
          <button
            className="btn btn-sm btn-outline-secondary d-flex align-items-center gap-1"
            onClick={handleManualRefresh}
            disabled={isRefreshing}
            title="Refresh Slot Live Status"
          >
            <i className={`bi bi-arrow-clockwise ${isRefreshing ? 'spinner-border spinner-border-sm' : ''}`}></i>
            <span>{isRefreshing ? 'Refreshing...' : 'Refresh'}</span>
          </button>
          <button className="btn btn-sm btn-outline-primary" onClick={() => setBulkAddModalOpen(true)}>
            <i className="bi bi-layers-fill me-1"></i>Bulk Addition
          </button>
          <button className="btn btn-sm btn-primary" onClick={slotCrud.openCreate}>
            <i className="bi bi-plus-lg me-1"></i>Add Single Slot
          </button>
        </div>
      </div>

      {/* ── Status Legend & Filters ─────────────────── */}
      <div className="bg-light px-3 py-2 border-bottom d-flex flex-wrap align-items-center justify-content-between gap-3">
        {/* Status indicator legend */}
        <div className="d-flex align-items-center gap-3 small">
          <span className="fw-semibold text-muted">Legend:</span>
          <span className="d-flex align-items-center gap-1"><span className="badge rounded-circle p-1 bg-success"> </span> Available</span>
          <span className="d-flex align-items-center gap-1"><span className="badge rounded-circle p-1 bg-warning"> </span> Reserved</span>
          <span className="d-flex align-items-center gap-1"><span className="badge rounded-circle p-1 bg-danger"> </span> Occupied</span>
          <span className="d-flex align-items-center gap-1"><span className="badge rounded-circle p-1" style={{ backgroundColor: '#6f42c1' }}> </span> Maintenance</span>
          <span className="d-flex align-items-center gap-1"><span className="badge rounded-circle p-1 bg-secondary"> </span> Inactive</span>
          {/* Future booking: desaturated warning, shown on available slots with upcoming reservations */}
          <span className="d-flex align-items-center gap-1"><span className="badge rounded-circle p-1 bg-warning bg-opacity-50 border border-warning"> </span> <span className="text-muted fst-italic">Upcoming</span></span>
        </div>

        {/* Dropdown Filters */}
        <div className="d-flex flex-wrap align-items-center gap-2">
          {/* Building filter */}
          {buildings && buildings.length > 0 && (
            <div className="d-flex align-items-center gap-1">
              <label className="small text-muted mb-0 fw-semibold">Building:</label>
              <select
                className="form-select form-select-sm"
                style={{ width: 'auto', minWidth: '130px' }}
                value={selectedBuildingFilter}
                onChange={e => {
                  const val = e.target.value === 'ALL' ? 'ALL' : Number(e.target.value)
                  setSelectedBuildingFilter(val)
                  sel.setSelectedZoneFilter('ALL')
                }}
              >
                <option value="ALL">All Buildings ({buildings.length})</option>
                {buildings.map(b => (
                  <option key={b.buildingId} value={b.buildingId}>{b.code} - {b.name}</option>
                ))}
              </select>
            </div>
          )}

          {/* Zone filter */}
          <div className="d-flex align-items-center gap-1">
            <label className="small text-muted mb-0 fw-semibold">Zone:</label>
            <select
              className="form-select form-select-sm"
              style={{ width: 'auto', minWidth: '120px' }}
              value={sel.selectedZoneFilter}
              onChange={e => sel.setSelectedZoneFilter(e.target.value === 'ALL' ? 'ALL' : Number(e.target.value))}
            >
              <option value="ALL">All Zones ({availableFilterAreas.length})</option>
              {availableFilterAreas.map(a => (
                <option key={a.areaId} value={a.areaId}>{a.areaCode} ({a.totalSlots ?? 0} slots)</option>
              ))}
            </select>
          </div>

          {/* Status filter */}
          <div className="d-flex align-items-center gap-1">
            <label className="small text-muted mb-0 fw-semibold">Status:</label>
            <select
              className="form-select form-select-sm"
              style={{ width: 'auto', minWidth: '125px' }}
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
        </div>
      </div>

      {/* ── Selection Action Toolbar ────────────────── */}
      {sel.selectedSlotIds.size > 0 && (
        <div className="bg-primary-subtle px-3 py-2 d-flex flex-wrap justify-content-between align-items-center gap-2 border-bottom">
          <div className="d-flex align-items-center gap-2">
            <span className="badge bg-primary fs-6">{sel.selectedSlotIds.size}</span>
            <span className="fw-semibold text-primary small">slots selected</span>
          </div>
          <div className="d-flex flex-wrap gap-1">
            <button className="btn btn-xs btn-outline-secondary py-1 px-2" style={{ fontSize: '0.75rem' }} onClick={sel.clearSelection}>Clear</button>
            <button
              className="btn btn-xs btn-outline-info py-1 px-2"
              style={{ fontSize: '0.75rem' }}
              onClick={() => void sel.executeBatchAction('maintenance')}
              title="Put selected slots under Maintenance"
            >
              <i className="bi bi-tools me-1"></i>Maintenance
            </button>
            <button
              className="btn btn-xs btn-outline-success py-1 px-2"
              style={{ fontSize: '0.75rem' }}
              onClick={() => void sel.executeBatchAction('available')}
              title="Set selected slots to Available"
            >
              <i className="bi bi-check-circle me-1"></i>Set Available
            </button>
            <button
              className="btn btn-xs btn-outline-warning py-1 px-2"
              style={{ fontSize: '0.75rem' }}
              onClick={() => void sel.executeBatchAction('disable')}
              title="Disable selected slots"
            >
              <i className="bi bi-slash-circle me-1"></i>Disable
            </button>
            <button
              className="btn btn-xs btn-outline-primary py-1 px-2"
              style={{ fontSize: '0.75rem' }}
              onClick={() => void sel.executeBatchAction('enable')}
              title="Enable selected slots"
            >
              <i className="bi bi-power me-1"></i>Enable
            </button>
            <button
              className="btn btn-xs btn-outline-danger py-1 px-2"
              style={{ fontSize: '0.75rem' }}
              onClick={() => void sel.executeBatchAction('delete')}
              title="Delete selected slots"
            >
              <i className="bi bi-trash me-1"></i>Delete
            </button>
          </div>
        </div>
      )}

      {/* ── Categorized Slot Grid ───────────────────── */}
      <div className="card-body p-3 overflow-auto" style={{ maxHeight: '640px' }}>
        {visibleGroups.length === 0 ? (
          <div className="text-center text-muted py-5">
            <i className="bi bi-search fs-3 d-block mb-2 text-secondary"></i>
            <span>No parking slots match the current filter selection.</span>
          </div>
        ) : (
          visibleGroups.map(group => {
            const zoneName = group.area ? group.area.areaCode : 'Unassigned Slots'
            const floorCode = group.area ? floors.find(f => f.floorId === group.area?.floorId)?.floorCode : null
            const layoutVal = resolveEffectiveLayout(group.area)
            const layoutObj = MAP_LAYOUT_OPTIONS.find(l => l.value === layoutVal) || MAP_LAYOUT_OPTIONS[1]
            const allZoneSelected =
              group.slots.length > 0 && group.slots.every(s => s.slotId != null && sel.selectedSlotIds.has(s.slotId))

            return (
              <div key={group.area?.areaId ?? 'unassigned'} className="card shadow-sm border mb-3">
                <div className="card-header bg-light py-2 px-3 d-flex justify-content-between align-items-center">
                  <div className="d-flex align-items-center gap-2">
                    <input
                      type="checkbox"
                      className="form-check-input mt-0"
                      checked={allZoneSelected}
                      onChange={() => sel.toggleSelectAllInZone(group.slots)}
                      title="Select all visible slots in this zone"
                    />
                    <span className="fw-bold small">Zone: {zoneName}</span>
                    {floorCode && <span className="text-muted small">({floorCode})</span>}
                    <span className={`badge ${layoutObj.badgeBg}`} style={{ fontSize: '0.7rem' }}>{layoutObj.label}</span>
                    <span className="badge bg-secondary" style={{ fontSize: '0.7rem' }}>{group.slots.length} slots</span>
                  </div>
                </div>

                <div className="card-body p-2">
                  {group.slots.length === 0 ? (
                    <p className="text-muted small mb-0 p-2">No matching slots in this zone.</p>
                  ) : (
                    <div className="d-flex flex-wrap gap-2" style={{ maxHeight: '420px', overflowY: 'auto', overflowX: 'hidden', padding: '6px 8px 30px 8px' }}>
                      {group.slots.map(s => {
                        const isSelected = s.slotId != null && sel.selectedSlotIds.has(s.slotId)
                        const rawStatus = (s.status || 'AVAILABLE').trim().toUpperCase()
                        const isOccupied = rawStatus === 'OCCUPIED'
                        const isReserved = rawStatus === 'RESERVED'
                        const isMaintenance = rawStatus === 'MAINTENANCE'
                        const isInactive = s.isActive === false
                        const isOccupiedOrReserved = isOccupied || isReserved
                        const statusInfo = getStatusBadge(rawStatus, s.isActive)
                        const typeDisplay = s.vehicleTypeName || s.slotType || 'Standard'
                        const isDropdownOpen = activeDropdownSlotId === s.slotId

                        return (
                          <div
                            key={s.slotId ?? Math.random()}
                            className={`rounded border position-relative transition-all ${
                              isSelected ? 'border-primary bg-primary-subtle shadow-sm ring-2 ring-primary' : statusInfo.cardClass
                            }`}
                            style={{
                              width: '100px',
                              height: '68px',
                              padding: '5px 6px',
                              cursor: 'pointer',
                              display: 'flex',
                              flexDirection: 'column',
                              justifyContent: 'space-between',
                              userSelect: 'none',
                              zIndex: isDropdownOpen ? 1055 : (isSelected ? 2 : 1),
                              ...(statusInfo.cardStyle || {}),
                            }}
                            onClick={() => {
                              if (s.slotId) {
                                sel.toggleSlotSelection(s.slotId)
                              }
                            }}
                            title={`${s.slotCode} • ${typeDisplay} • ${statusInfo.label}`}
                          >
                            {/* Top row: Checkbox + Status / Info Badge Dropdown */}
                            <div className="d-flex justify-content-between align-items-center position-relative">
                              <input
                                type="checkbox"
                                className="form-check-input mt-0"
                                style={{ width: '13px', height: '13px' }}
                                checked={isSelected}
                                onChange={e => {
                                  e.stopPropagation()
                                  if (s.slotId) sel.toggleSlotSelection(s.slotId)
                                }}
                              />
                              <div className="position-relative" onClick={e => e.stopPropagation()}>
                                {isOccupied ? (
                                  <button
                                    type="button"
                                    className="badge bg-danger text-white border-0 py-0.5 px-1 d-flex align-items-center gap-1 shadow-sm"
                                    style={{ cursor: 'pointer', fontSize: '0.62rem', fontWeight: 600 }}
                                    onClick={e => void toggleSlotDropdown(s, e)}
                                    title="Occupied — Click for customer & vehicle info"
                                  >
                                    <span className="spinner-grow spinner-grow-sm" style={{ width: '4px', height: '4px' }}></span>
                                    <span>Occupied</span>
                                    <i className="bi bi-chevron-down" style={{ fontSize: '0.5rem' }}></i>
                                  </button>
                                ) : isReserved ? (
                                  <button
                                    type="button"
                                    className="badge bg-warning text-dark border-0 py-0.5 px-1 d-flex align-items-center gap-1 shadow-sm"
                                    style={{ cursor: 'pointer', fontSize: '0.62rem', fontWeight: 600 }}
                                    onClick={e => void toggleSlotDropdown(s, e)}
                                    title="Reserved — Click for booking details"
                                  >
                                    <i className="bi bi-clock-fill" style={{ fontSize: '0.55rem' }}></i>
                                    <span>Reserved</span>
                                    <i className="bi bi-chevron-down" style={{ fontSize: '0.5rem' }}></i>
                                  </button>
                                ) : isMaintenance ? (
                                  <button
                                    type="button"
                                    className="badge text-white border-0 py-0.5 px-1 d-flex align-items-center gap-1 shadow-sm"
                                    style={{ backgroundColor: '#6f42c1', cursor: 'pointer', fontSize: '0.62rem', fontWeight: 600 }}
                                    onClick={e => void toggleSlotDropdown(s, e)}
                                    title="Maintenance — Click to manage"
                                  >
                                    <i className="bi bi-tools" style={{ fontSize: '0.55rem' }}></i>
                                    <span>Maint</span>
                                    <i className="bi bi-chevron-down" style={{ fontSize: '0.5rem' }}></i>
                                  </button>
                                ) : isInactive ? (
                                  <button
                                    type="button"
                                    className="badge bg-secondary text-white border-0 py-0.5 px-1 d-flex align-items-center gap-1 shadow-sm"
                                    style={{ cursor: 'pointer', fontSize: '0.62rem', fontWeight: 600 }}
                                    onClick={e => void toggleSlotDropdown(s, e)}
                                    title="Inactive — Click to manage"
                                  >
                                    <span>Inactive</span>
                                    <i className="bi bi-chevron-down" style={{ fontSize: '0.5rem' }}></i>
                                  </button>
                                ) : s.hasFutureBooking && s.futureBooking ? (
                                  <button
                                    type="button"
                                    className="badge bg-warning bg-opacity-75 text-dark border-0 py-0.5 px-1 d-flex align-items-center gap-1 shadow-sm"
                                    style={{ cursor: 'pointer', fontSize: '0.6rem', fontWeight: 600 }}
                                    onClick={e => void toggleSlotDropdown(s, e)}
                                    title={`Upcoming: ${s.futureBooking.customerName} (${s.futureBooking.licensePlate}) at ${s.futureBooking.startTime ? new Date(s.futureBooking.startTime).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }) : 'Soon'}`}
                                  >
                                    <i className="bi bi-clock-history text-dark"></i>
                                    <span>{s.futureBooking.minutesUntilStart > 0 ? (s.futureBooking.minutesUntilStart < 60 ? `${s.futureBooking.minutesUntilStart}m` : `${Math.round(s.futureBooking.minutesUntilStart / 60)}h`) : 'Soon'}</span>
                                    <i className="bi bi-chevron-down" style={{ fontSize: '0.5rem' }}></i>
                                  </button>
                                ) : (
                                  <button
                                    type="button"
                                    className="btn btn-link p-0 d-flex align-items-center text-decoration-none"
                                    style={{ lineHeight: 1 }}
                                    onClick={e => void toggleSlotDropdown(s, e)}
                                    title="Available — Click for options"
                                  >
                                    <span
                                      className="rounded-circle bg-success"
                                      style={{
                                        width: '8px',
                                        height: '8px',
                                        display: 'inline-block',
                                      }}
                                    ></span>
                                    <i className="bi bi-chevron-down ms-1 text-muted" style={{ fontSize: '0.55rem' }}></i>
                                  </button>
                                )}

                                {/* Floating Informational / Action Dropdown Menu */}
                                {activeDropdownSlotId === s.slotId && (
                                  <div
                                    className="card shadow-lg border position-absolute bg-white py-2 px-2 text-start"
                                    style={{
                                      [dropdownPlacement.vertical === 'top' ? 'bottom' : 'top']: '100%',
                                      [dropdownPlacement.horizontal === 'right' ? 'right' : 'left']: 0,
                                      zIndex: 1065,
                                      width: isOccupiedOrReserved ? '240px' : '170px',
                                      fontSize: '0.72rem',
                                      cursor: 'default',
                                      borderRadius: '6px',
                                      marginTop: dropdownPlacement.vertical === 'bottom' ? '4px' : undefined,
                                      marginBottom: dropdownPlacement.vertical === 'top' ? '4px' : undefined,
                                    }}
                                    onClick={e => e.stopPropagation()}
                                  >
                                    <div className="d-flex justify-content-between align-items-center border-bottom pb-1 mb-1">
                                      <span className="fw-bold text-dark">{s.slotCode}</span>
                                      <span
                                        className="badge"
                                        style={{
                                          fontSize: '0.65rem',
                                          backgroundColor: statusInfo.dotStyle.backgroundColor,
                                          color: isReserved ? '#212529' : '#fff',
                                        }}
                                      >
                                        {statusInfo.label}
                                      </span>
                                    </div>

                                    {isOccupiedOrReserved ? (
                                      <div>
                                        {dropdownLoadingId === s.slotId ? (
                                          <div className="py-2 text-center text-muted small">
                                            <span className="spinner-border spinner-border-sm me-1"></span>Loading session info...
                                          </div>
                                        ) : dropdownSessionData[s.slotId] && (dropdownSessionData[s.slotId].bookingId || dropdownSessionData[s.slotId].ticketId || (dropdownSessionData[s.slotId].licensePlate && dropdownSessionData[s.slotId].licensePlate !== 'N/A')) ? (
                                          <div className="space-y-1 mb-2">
                                            {dropdownSessionData[s.slotId].isHistorical && (
                                              <div className="badge bg-warning text-dark w-100 mb-1" style={{ fontSize: '0.62rem' }}>
                                                <i className="bi bi-clock-history me-1"></i>Past / Ended Session
                                              </div>
                                            )}
                                            {dropdownSessionData[s.slotId].hasMonthlyPass && (
                                              <div className="badge bg-success text-white w-100 mb-1" style={{ fontSize: '0.62rem' }}>
                                                <i className="bi bi-patch-check-fill me-1"></i>Active Monthly Pass Holder
                                              </div>
                                            )}
                                            <div className="d-flex justify-content-between align-items-center mb-1">
                                              <span className="text-muted">Plate:</span>
                                              <span className="badge bg-dark text-white font-monospace">{dropdownSessionData[s.slotId].licensePlate || 'N/A'}</span>
                                            </div>
                                            <div><strong>Customer:</strong> {dropdownSessionData[s.slotId].customerName || 'Guest'}</div>
                                            <div><strong>Vehicle:</strong> {dropdownSessionData[s.slotId].vehicleTypeName || s.slotType || 'Car'}</div>
                                            {dropdownSessionData[s.slotId].entryTime && (
                                              <div className="text-muted" style={{ fontSize: '0.68rem' }}>
                                                <strong>Entry:</strong> {new Date(dropdownSessionData[s.slotId].entryTime).toLocaleTimeString()}
                                              </div>
                                            )}
                                            {dropdownSessionData[s.slotId].startTime && (
                                              <div className="text-muted" style={{ fontSize: '0.68rem' }}>
                                                <strong>Start:</strong> {new Date(dropdownSessionData[s.slotId].startTime).toLocaleTimeString()}
                                              </div>
                                            )}
                                            {dropdownSessionData[s.slotId].ticketCode && (
                                              <div className="text-muted" style={{ fontSize: '0.68rem' }}>
                                                <strong>Ticket:</strong> <code>{dropdownSessionData[s.slotId].ticketCode}</code>
                                              </div>
                                            )}
                                          </div>
                                        ) : (
                                          <div className="py-2 text-center text-muted small">
                                            <div className="mb-1 text-dark fw-bold" style={{ fontSize: '0.68rem' }}>
                                              <i className="bi bi-person-fill-lock me-1"></i>Manual {statusInfo.label} State
                                            </div>
                                            <p className="mb-2 text-muted" style={{ fontSize: '0.64rem' }}>No active customer booking attached.</p>
                                            <button
                                              type="button"
                                              className="btn btn-success btn-xs w-100 mb-1"
                                              style={{ fontSize: '0.68rem', padding: '2px 4px' }}
                                              onClick={() => {
                                                setActiveDropdownSlotId(null)
                                                void slotCrud.quickSetStatus(s, 'Available')
                                              }}
                                            >
                                              <i className="bi bi-check2-circle me-1"></i>Release to Available
                                            </button>
                                          </div>
                                        )}
                                        <div className="d-flex gap-1 border-top pt-1 mt-1">
                                          <button
                                            type="button"
                                            className="btn btn-primary btn-xs flex-grow-1"
                                            style={{ fontSize: '0.68rem', padding: '2px 4px' }}
                                            onClick={() => {
                                              setActiveDropdownSlotId(null)
                                              void openSessionModal(s)
                                            }}
                                          >
                                            <i className="bi bi-info-circle me-1"></i>Full Modal
                                          </button>
                                          <button
                                            type="button"
                                            className="btn btn-outline-secondary btn-xs"
                                            style={{ fontSize: '0.68rem', padding: '2px 4px' }}
                                            onClick={() => {
                                              setActiveDropdownSlotId(null)
                                              slotCrud.openEdit(s)
                                            }}
                                          >
                                            <i className="bi bi-pencil"></i>
                                          </button>
                                        </div>
                                      </div>
                                    ) : (
                                      <div className="d-flex flex-column gap-1">
                                        {s.hasFutureBooking && s.futureBooking && (
                                          <div className="bg-warning bg-opacity-10 border border-warning border-opacity-25 rounded p-1 mb-1">
                                            <div className="fw-bold text-dark mb-1" style={{ fontSize: '0.66rem' }}>
                                              <i className="bi bi-clock-history me-1 text-warning"></i>Upcoming Reservation
                                            </div>
                                            <div className="d-flex justify-content-between mb-0.5">
                                              <span className="text-muted">Customer:</span>
                                              <strong className="text-truncate" style={{ maxWidth: '90px' }}>{s.futureBooking.customerName}</strong>
                                            </div>
                                            <div className="d-flex justify-content-between mb-0.5">
                                              <span className="text-muted">Plate:</span>
                                              <span className="badge bg-dark font-monospace" style={{ fontSize: '0.62rem' }}>{s.futureBooking.licensePlate}</span>
                                            </div>
                                            <div className="d-flex justify-content-between mb-0.5">
                                              <span className="text-muted">Starts:</span>
                                              <span>{s.futureBooking.startTime ? new Date(s.futureBooking.startTime).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }) : 'Soon'}</span>
                                            </div>
                                            <button
                                              type="button"
                                              className="btn btn-outline-warning btn-xs w-100 mt-1"
                                              style={{ fontSize: '0.64rem', padding: '1px 3px' }}
                                              onClick={() => {
                                                setActiveDropdownSlotId(null)
                                                void openSessionModal(s)
                                              }}
                                            >
                                              <i className="bi bi-eye me-1"></i>Full Details
                                            </button>
                                          </div>
                                        )}
                                        <button
                                          type="button"
                                          className="btn btn-link text-start text-dark p-0 text-decoration-none d-flex align-items-center gap-1"
                                          style={{ fontSize: '0.72rem' }}
                                          onClick={() => {
                                            setActiveDropdownSlotId(null)
                                            void slotCrud.quickSetStatus(s, 'Available')
                                          }}
                                        >
                                          <span className="rounded-circle bg-success" style={{ width: '6px', height: '6px' }}></span>
                                          <span>Set Available</span>
                                        </button>
                                        <button
                                          type="button"
                                          className="btn btn-link text-start text-dark p-0 text-decoration-none d-flex align-items-center gap-1"
                                          style={{ fontSize: '0.72rem' }}
                                          onClick={() => {
                                            setActiveDropdownSlotId(null)
                                            void slotCrud.quickSetStatus(s, 'Maintenance')
                                          }}
                                        >
                                          <span className="rounded-circle" style={{ width: '6px', height: '6px', backgroundColor: '#6f42c1' }}></span>
                                          <span>Set Maintenance</span>
                                        </button>
                                        <button
                                          type="button"
                                          className="btn btn-link text-start text-dark p-0 text-decoration-none d-flex align-items-center gap-1"
                                          style={{ fontSize: '0.72rem' }}
                                          onClick={() => {
                                            setActiveDropdownSlotId(null)
                                            void slotCrud.quickSetStatus(s, 'Disabled')
                                          }}
                                        >
                                          <span className="rounded-circle bg-secondary" style={{ width: '6px', height: '6px' }}></span>
                                          <span>Disable Slot</span>
                                        </button>
                                        <div className="border-top my-1"></div>
                                        <button
                                          type="button"
                                          className="btn btn-link text-start text-primary p-0 text-decoration-none"
                                          style={{ fontSize: '0.72rem' }}
                                          onClick={() => {
                                            setActiveDropdownSlotId(null)
                                            slotCrud.openEdit(s)
                                          }}
                                        >
                                          <i className="bi bi-pencil me-1"></i>Edit Details
                                        </button>
                                        {s.createdAt && (
                                          <div className="text-muted border-top pt-1 mt-1" style={{ fontSize: '0.62rem' }}>
                                            <i className="bi bi-calendar3 me-1"></i>Created: {new Date(s.createdAt).toLocaleDateString()}
                                          </div>
                                        )}
                                      </div>
                                    )}
                                  </div>
                                )}
                              </div>
                            </div>

                            {/* Middle: Slot Code */}
                            <div className="text-center fw-bold lh-1" style={{ fontSize: '0.8rem' }}>
                              {s.slotCode}
                            </div>

                            {/* Bottom: Type badge + clean edit/delete actions */}
                            <div className="d-flex justify-content-between align-items-center text-muted" style={{ fontSize: '0.65rem' }}>
                              <span
                                className="badge bg-light text-secondary border text-truncate px-1"
                                style={{ fontSize: '0.62rem', fontWeight: 600, maxWidth: '58px', padding: '1px 3px' }}
                                title={typeDisplay}
                              >
                                {formatSlotVehicleType(typeDisplay)}
                              </span>
                              <div className="d-flex gap-1 align-items-center" onClick={e => e.stopPropagation()}>
                                {(isOccupiedOrReserved || s.hasFutureBooking) && (
                                  <button
                                    type="button"
                                    className={`btn btn-link p-0 ${isOccupiedOrReserved ? 'text-primary' : 'text-warning'}`}
                                    style={{ fontSize: '0.75rem', lineHeight: 1 }}
                                    title={isOccupiedOrReserved ? 'View Live Customer & Vehicle Info' : 'View Upcoming Customer & Vehicle Info'}
                                    onClick={() => void openSessionModal(s)}
                                  >
                                    <i className="bi bi-eye-fill"></i>
                                  </button>
                                )}

                                <button
                                  type="button"
                                  className="btn btn-link p-0 text-secondary"
                                  style={{ fontSize: '0.68rem', lineHeight: 1 }}
                                  title="Edit slot"
                                  onClick={() => slotCrud.openEdit(s)}
                                >
                                  <i className="bi bi-pencil"></i>
                                </button>
                                <button
                                  type="button"
                                  className="btn btn-link p-0 text-danger"
                                  style={{ fontSize: '0.68rem', lineHeight: 1 }}
                                  title="Delete slot"
                                  onClick={() => void slotCrud.remove(s.slotId)}
                                >
                                  <i className="bi bi-trash"></i>
                                </button>
                              </div>
                            </div>
                          </div>
                        )
                      })}
                    </div>
                  )}
                </div>
              </div>
            )
          })
        )}
      </div>

      {/* ── Bulk Addition Modal ───────────────────── */}
      {bulkAddModalOpen && (
        <Modal onClose={() => setBulkAddModalOpen(false)}>
          <form onSubmit={submitBulkAddition}>
            <ModalHeader close={() => setBulkAddModalOpen(false)} title="Bulk Addition — Create Multiple Slots" />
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
                  <option value="">-- select target zone --</option>
                  {areas.filter(a => a.status === 'ACTIVE').map(a => (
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
                    ? `This zone is dedicated to ${bulkDedicatedVt.typeName}. Slots will inherit this type.`
                    : 'Hybrid zone: You must select the vehicle type for these slots.'}
                </div>
              </div>

              <div className="mb-3">
                <label className="form-label fw-bold">Number of Slots to Create</label>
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

      {/* ── Single Slot Modal ──────────────────────── */}
      {slotCrud.modalOpen && (
        <Modal onClose={slotCrud.close}>
          <form onSubmit={slotCrud.submit}>
            <ModalHeader close={slotCrud.close} title={slotCrud.editing ? 'Edit Parking Slot' : 'Create Parking Slot'} />
            <div className="p-3">
              <div className="mb-3">
                <label className="form-label fw-bold">Target Zone (Area) *</label>
                <select
                  name="areaId"
                  required
                  className="form-select"
                  value={selectedSingleAreaId}
                  onChange={e => setSelectedSingleAreaId(Number(e.target.value))}
                >
                  <option value="">-- select target zone --</option>
                  {areas.filter(a => a.status === 'ACTIVE' || a.areaId === slotCrud.editing?.areaId).map(a => (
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
                  defaultValue={slotCrud.editing?.vehicleTypeId != null ? String(slotCrud.editing.vehicleTypeId) : ''}
                  required={!singleDedicatedVt}
                  key={`single-vt-${selectedSingleAreaId}-${slotCrud.editing?.slotId ?? 'new'}`}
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

              {/* Operational Status (for Edit mode) */}
              {slotCrud.editing && (() => {
                const editStatus = (slotCrud.editing.status || '').trim().toUpperCase()
                const isEditOccupied = editStatus === 'OCCUPIED'
                const isEditReserved = editStatus === 'RESERVED'
                const isEditMaintenance = editStatus === 'MAINTENANCE'

                if (isEditOccupied) {
                  return (
                    <div className="mb-3">
                      <label className="form-label fw-bold">Operational Status & Live Session</label>
                      <div className="alert alert-danger py-2 px-3 small mb-2">
                        <div className="d-flex align-items-center gap-2 mb-2 fw-bold">
                          <i className="bi bi-slash-circle-fill"></i>
                          <span>Occupied — Active Customer Parking Session</span>
                        </div>
                        {loadingSession ? (
                          <div className="text-muted"><span className="spinner-border spinner-border-sm me-1"></span>Loading session details...</div>
                        ) : sessionData ? (
                          <div className="bg-white p-2 rounded border border-danger-subtle text-dark">
                            <div className="row g-1 small">
                              <div className="col-6"><strong>Customer:</strong> {sessionData.customerName || 'Guest'}</div>
                              <div className="col-6"><strong>Phone:</strong> {sessionData.customerPhone || 'N/A'}</div>
                              <div className="col-6"><strong>Plate:</strong> <span className="badge bg-dark">{sessionData.licensePlate || 'N/A'}</span></div>
                              <div className="col-6"><strong>Type:</strong> {sessionData.vehicleTypeName || 'Car'}</div>
                              {sessionData.entryTime && (
                                <div className="col-12 text-muted"><strong>Entry Time:</strong> {new Date(sessionData.entryTime).toLocaleString()}</div>
                              )}
                              {sessionData.ticketCode && (
                                <div className="col-12 text-muted"><strong>Ticket Code:</strong> {sessionData.ticketCode}</div>
                              )}
                            </div>
                          </div>
                        ) : (
                          <div className="text-muted mb-2">No active customer booking attached.</div>
                        )}
                        <div className="mt-2 pt-2 border-top border-danger-subtle d-flex justify-content-end">
                          <button
                            type="button"
                            className="btn btn-outline-success btn-xs px-2 py-1"
                            onClick={() => {
                              if (slotCrud.editing) {
                                void slotCrud.quickSetStatus(slotCrud.editing, 'Available')
                                slotCrud.close()
                              }
                            }}
                          >
                            <i className="bi bi-check2-circle me-1"></i>Release Slot to Available
                          </button>
                        </div>
                      </div>
                    </div>
                  )
                }

                if (isEditReserved) {
                  return (
                    <div className="mb-3">
                      <label className="form-label fw-bold">Operational Status & Live Session</label>
                      <div className="alert alert-warning py-2 px-3 small mb-2">
                        <div className="d-flex align-items-center gap-2 mb-2 fw-bold">
                          <i className="bi bi-clock-fill"></i>
                          <span>Reserved — Upcoming Reservation</span>
                        </div>
                        {loadingSession ? (
                          <div className="text-muted"><span className="spinner-border spinner-border-sm me-1"></span>Loading reservation details...</div>
                        ) : sessionData ? (
                          <div className="bg-white p-2 rounded border border-warning-subtle text-dark">
                            <div className="row g-1 small">
                              <div className="col-6"><strong>Customer:</strong> {sessionData.customerName || 'Guest'}</div>
                              <div className="col-6"><strong>Phone:</strong> {sessionData.customerPhone || 'N/A'}</div>
                              <div className="col-6"><strong>Plate:</strong> <span className="badge bg-dark">{sessionData.licensePlate || 'N/A'}</span></div>
                              <div className="col-6"><strong>Type:</strong> {sessionData.vehicleTypeName || 'Car'}</div>
                              {sessionData.startTime && (
                                <div className="col-12 text-muted"><strong>Start Window:</strong> {new Date(sessionData.startTime).toLocaleString()}</div>
                              )}
                            </div>
                          </div>
                        ) : (
                          <div className="text-muted">No additional reservation details found.</div>
                        )}
                      </div>
                    </div>
                  )
                }

                return (
                  <div className="mb-3">
                    <label className="form-label fw-bold">Operational Status</label>
                    <select
                      name="status"
                      className="form-select"
                      defaultValue={
                        slotCrud.editing.isActive === false
                          ? 'Disabled'
                          : isEditMaintenance
                          ? 'Maintenance'
                          : 'Available'
                      }
                    >
                      <option value="Available">🟢 Available (Active for booking)</option>
                      <option value="Maintenance">🟣 Maintenance (Temporarily offline)</option>
                      <option value="Disabled">⚫ Disabled (Inactive)</option>
                    </select>
                  </div>
                )
              })()}

              <div className="mb-3">
                <label className="form-label">Custom Slot Code (Optional)</label>
                <input
                  name="slotCode"
                  defaultValue={slotCrud.editing?.slotCode ?? ''}
                  className="form-control"
                  placeholder={slotCrud.editing ? 'e.g. A-101' : 'Leave blank to auto-generate next in sequence (e.g. A-005)'}
                  required={!!slotCrud.editing}
                />
              </div>

              {!slotCrud.editing && (
                <div className="mb-3">
                  <label className="form-label">Custom Code Prefix (Optional)</label>
                  <input name="prefix" className="form-control" placeholder="Defaults to Zone Code prefix (e.g. A-)" />
                </div>
              )}

              {slotCrud.editing?.createdAt && (
                <div className="mb-3">
                  <span className="text-muted small">
                    <i className="bi bi-calendar3 me-1"></i>Created At: {new Date(slotCrud.editing.createdAt).toLocaleString()}
                  </span>
                </div>
              )}
            </div>
            <ModalFooter busy={false} close={slotCrud.close} label={slotCrud.editing ? 'Save Changes' : 'Create Slot'} />
          </form>
        </Modal>
      )}

      {/* ── Bulk Action Target Selection Modal ──────── */}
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
                    <option value="">-- choose target zone --</option>
                    {areas.map(a => (
                      <option key={a.areaId} value={a.areaId}>{a.areaCode} ({a.description || 'Zone'})</option>
                    ))}
                  </select>
                </div>
              )}

              {sel.bulkActionType === 'change-type' && (
                <div className="mb-3">
                  <label className="form-label fw-bold">Select Vehicle Type</label>
                  <select name="targetValue" className="form-select" required>
                    <option value="">-- choose vehicle type --</option>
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

      {/* ── Slot Session Details Modal ──────────────── */}
      {sessionModalSlot && !slotCrud.modalOpen && (
        <Modal onClose={() => setSessionModalSlot(null)}>
          <ModalHeader close={() => setSessionModalSlot(null)} title={`Live Session: Slot ${sessionModalSlot.slotCode}`} />
          <div className="p-3">
            <div className="d-flex align-items-center justify-content-between mb-3 border-bottom pb-2">
              <div>
                <span className="fw-bold fs-6">{sessionModalSlot.slotCode}</span>
                <span className="badge bg-light text-dark border ms-2">{sessionModalSlot.vehicleTypeName || sessionModalSlot.slotType || 'Car'}</span>
              </div>
              <div className="d-flex align-items-center gap-2">
                {sessionModalSlot.createdAt && (
                  <span className="text-muted small" style={{ fontSize: '0.72rem' }}>
                    <i className="bi bi-calendar3 me-1"></i>{new Date(sessionModalSlot.createdAt).toLocaleDateString()}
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
                {sessionData.isHistorical && (
                  <div className="alert alert-warning py-2 px-3 small d-flex align-items-center justify-content-between mb-3 shadow-sm">
                    <div>
                      <i className="bi bi-clock-history me-1 fs-6"></i>
                      <strong>Historical Session:</strong> This customer session has ended, but the slot status is currently still set to {sessionModalSlot.status}.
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
                        <div className="badge bg-success-subtle text-success border border-success px-2 py-1" style={{ fontSize: '0.72rem' }}>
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
                    <div className="col-6"><span className="text-muted d-block">License Plate</span><span className="badge bg-dark fs-6">{sessionData.licensePlate || 'N/A'}</span></div>
                    <div className="col-6"><span className="text-muted d-block">Vehicle Type</span><strong>{sessionData.vehicleTypeName || 'Car'}</strong></div>
                    {sessionData.entryTime && (
                      <div className="col-12"><span className="text-muted d-block">Entry Timestamp</span><strong>{new Date(sessionData.entryTime).toLocaleString()}</strong></div>
                    )}
                    {sessionData.startTime && (
                      <div className="col-6"><span className="text-muted d-block">Booking Start</span><span>{new Date(sessionData.startTime).toLocaleString()}</span></div>
                    )}
                    {sessionData.endTime && (
                      <div className="col-6"><span className="text-muted d-block">Expected Departure</span><span>{new Date(sessionData.endTime).toLocaleString()}</span></div>
                    )}
                    {sessionData.ticketCode && (
                      <div className="col-6"><span className="text-muted d-block">Ticket ID / Code</span><code>{sessionData.ticketCode}</code></div>
                    )}
                    {sessionData.paymentMethod && (
                      <div className="col-6"><span className="text-muted d-block">Payment Method</span><span className="badge bg-secondary">{sessionData.paymentMethod}</span></div>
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
                  This slot was manually set to <strong>{sessionModalSlot.status}</strong> by staff or an administrator. No active digital ticket or customer reservation is attached to this slot.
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
                    <i className="bi bi-tools me-1"></i>Set to Maintenance
                  </button>
                  <button
                    type="button"
                    className="btn btn-outline-primary btn-sm"
                    onClick={() => {
                      const target = sessionModalSlot
                      setSessionModalSlot(null)
                      slotCrud.openEdit(target)
                    }}
                  >
                    <i className="bi bi-pencil me-1"></i>Edit Details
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

