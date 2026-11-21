import { useState, useMemo, type FormEvent } from 'react'
import { requestJson } from '../adminApi'
import { Modal, ModalHeader, ModalFooter, useTableSort } from '../adminShared'
import DataTable from '../../../components/DataTable'
import { ENDPOINTS } from '../../../api/endpoints'
import type { Building, Floor, Area, VehicleType } from './types'

interface Props {
  buildings?: Building[]
  floors: Floor[]
  areas: Area[]
  vehicleTypes: VehicleType[]
  loading: boolean
  onRefresh: () => Promise<void>
  showAlert: (message: string, type?: 'danger' | 'success') => void
}

/* ── Floor CRUD ──────────────────────────────────────────────────── */

function useFloorCrud(onRefresh: () => Promise<void>, showAlert: Props['showAlert']) {
  const [modalOpen, setModalOpen] = useState(false)
  const [editing, setEditing] = useState<Floor | null>(null)

  async function submit(e: FormEvent) {
    e.preventDefault()
    const values = Object.fromEntries(new FormData(e.currentTarget as HTMLFormElement).entries()) as any
    try {
      if (editing?.floorId) {
        values.floorId = editing.floorId
        await requestJson(ENDPOINTS.facility.floorById(editing.floorId), {
          method: 'PUT',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: new URLSearchParams(values),
        })
        showAlert('Floor updated successfully', 'success')
      } else {
        await requestJson(ENDPOINTS.facility.floors, {
          method: 'POST',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: new URLSearchParams(values),
        })
        showAlert('Floor created successfully', 'success')
      }
      setModalOpen(false)
      setEditing(null)
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : 'Failed to save floor', 'danger')
    }
  }

  async function handleStatusChange(f: Floor, nextStatus: 'ACTIVE' | 'INACTIVE' | 'REMOVED') {
    const actionLabel = nextStatus === 'INACTIVE' ? 'deactivate' : nextStatus === 'REMOVED' ? 'remove' : 'reactivate'
    if (!confirm(`Are you sure you want to ${actionLabel} floor '${f.floorCode}'?`)) return
    try {
      await requestJson(ENDPOINTS.facility.floorById(f.floorId!), {
        method: 'PUT',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams({
          floorId: String(f.floorId),
          status: nextStatus,
        }),
      })
      showAlert(`Floor '${f.floorCode}' transitioned to ${nextStatus}`, 'success')
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : `Failed to ${actionLabel} floor`, 'danger')
    }
  }

  async function purge(id?: number) {
    if (!id) return
    if (!confirm('Permanently purge this floor from database? This is irreversible.')) return
    try {
      await requestJson(ENDPOINTS.facility.floorById(id), {
        method: 'DELETE',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams({ floorId: String(id) }),
      })
      showAlert('Floor purged from history successfully', 'success')
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : 'Failed to purge floor', 'danger')
    }
  }

  return {
    modalOpen,
    editing,
    openCreate: () => { setEditing(null); setModalOpen(true) },
    openEdit: (f: Floor) => {
      if (f.status === 'INACTIVE' || f.status === 'REMOVED') {
        showAlert(`Cannot edit attributes of an ${f.status} floor. Reactivate it first.`, 'danger')
        return
      }
      setEditing(f)
      setModalOpen(true)
    },
    close: () => setModalOpen(false),
    submit,
    handleStatusChange,
    purge,
  }
}

/* ── Area (Zone) CRUD ────────────────────────────────────────────── */

function useAreaCrud(onRefresh: () => Promise<void>, showAlert: Props['showAlert']) {
  const [modalOpen, setModalOpen] = useState(false)
  const [editing, setEditing] = useState<Area | null>(null)

  async function submit(e: FormEvent) {
    e.preventDefault()
    const values = Object.fromEntries(new FormData(e.currentTarget as HTMLFormElement).entries()) as any
    try {
      if (editing?.areaId) {
        const oldVt = editing.vehicleTypeId != null ? String(editing.vehicleTypeId) : ''
        const newVt = values.vehicleTypeId ? String(values.vehicleTypeId) : ''
        if (oldVt !== newVt) {
          if (!confirm(`Warning: Changing this zone's designated vehicle type will overwrite the vehicle type and rate plan on all slots in this zone. Are you sure you want to proceed?`)) {
            return
          }
        }
        values.areaId = editing.areaId
        await requestJson(ENDPOINTS.facility.areaById(editing.areaId), {
          method: 'PUT',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: new URLSearchParams(values),
        })
        showAlert('Zone updated successfully', 'success')
      } else {
        await requestJson(ENDPOINTS.facility.areas, {
          method: 'POST',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: new URLSearchParams(values),
        })
        showAlert('Zone created successfully', 'success')
      }
      setModalOpen(false)
      setEditing(null)
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : 'Failed to save zone', 'danger')
    }
  }

  async function handleStatusChange(a: Area, nextStatus: 'ACTIVE' | 'INACTIVE' | 'REMOVED') {
    const actionLabel = nextStatus === 'INACTIVE' ? 'deactivate' : nextStatus === 'REMOVED' ? 'remove' : 'reactivate'
    if (!confirm(`Are you sure you want to ${actionLabel} zone '${a.areaCode}'?`)) return
    try {
      await requestJson(ENDPOINTS.facility.areaById(a.areaId!), {
        method: 'PUT',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams({
          areaId: String(a.areaId),
          status: nextStatus,
        }),
      })
      showAlert(`Zone '${a.areaCode}' transitioned to ${nextStatus}`, 'success')
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : `Failed to ${actionLabel} zone`, 'danger')
    }
  }

  async function purge(id?: number) {
    if (!id) return
    if (!confirm('Permanently purge this zone from database? This is irreversible.')) return
    try {
      await requestJson(ENDPOINTS.facility.areaById(id), {
        method: 'DELETE',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams({ areaId: String(id) }),
      })
      showAlert('Zone purged from history successfully', 'success')
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : 'Failed to purge zone', 'danger')
    }
  }

  return {
    modalOpen,
    editing,
    openCreate: () => { setEditing(null); setModalOpen(true) },
    openEdit: (a: Area) => {
      if (a.status === 'INACTIVE' || a.status === 'REMOVED') {
        showAlert(`Cannot edit attributes of an ${a.status} zone. Reactivate it first.`, 'danger')
        return
      }
      setEditing(a)
      setModalOpen(true)
    },
    close: () => setModalOpen(false),
    submit,
    handleStatusChange,
    purge,
  }
}

/* ── Main Tab Component ──────────────────────────────────────────── */

export default function FloorAndZoneTab({ buildings, floors, areas, vehicleTypes, loading, onRefresh, showAlert }: Props) {
  const floorCrud = useFloorCrud(onRefresh, showAlert)
  const areaCrud = useAreaCrud(onRefresh, showAlert)

  // Floor filters
  const [floorCodeFilter, setFloorCodeFilter] = useState('')
  const [floorNameFilter, setFloorNameFilter] = useState('')
  const [floorBuildingFilter, setFloorBuildingFilter] = useState('')
  const [floorStatusFilter, setFloorStatusFilter] = useState('ALL')
  const [floorStartDate, setFloorStartDate] = useState('')
  const [floorEndDate, setFloorEndDate] = useState('')

  // Zone filters
  const [areaCodeFilter, setAreaCodeFilter] = useState('')
  const [areaFloorFilter, setAreaFloorFilter] = useState('')
  const [areaVehicleTypeFilter, setAreaVehicleTypeFilter] = useState('')
  const [areaStatusFilter, setAreaStatusFilter] = useState('ALL')
  const [areaStartDate, setAreaStartDate] = useState('')
  const [areaEndDate, setAreaEndDate] = useState('')
  const [openStatusDropdownAreaId, setOpenStatusDropdownAreaId] = useState<number | null>(null)

  // Filtered floors
  const filteredFloors = useMemo(() => {
    return floors.filter(f => {
      if (floorCodeFilter && !f.floorCode.toLowerCase().includes(floorCodeFilter.trim().toLowerCase())) return false
      if (floorNameFilter && !(f.name || '').toLowerCase().includes(floorNameFilter.trim().toLowerCase())) return false
      if (floorBuildingFilter && !(f.buildingName || '').toLowerCase().includes(floorBuildingFilter.trim().toLowerCase())) return false
      if (floorStatusFilter !== 'ALL' && (f.status || (f.isActive ? 'ACTIVE' : 'INACTIVE')).toUpperCase() !== floorStatusFilter) return false
      if (floorStartDate || floorEndDate) {
        if (!f.createdAt) return false
        const fDate = typeof f.createdAt === 'string'
          ? f.createdAt.substring(0, 10)
          : new Date(f.createdAt).toISOString().substring(0, 10)
        if (floorStartDate && fDate < floorStartDate) return false
        if (floorEndDate && fDate > floorEndDate) return false
      }
      return true
    })
  }, [floors, floorCodeFilter, floorNameFilter, floorBuildingFilter, floorStatusFilter, floorStartDate, floorEndDate])

  // Filtered areas
  const filteredAreas = useMemo(() => {
    return areas.filter(a => {
      if (areaCodeFilter && !a.areaCode.toLowerCase().includes(areaCodeFilter.trim().toLowerCase())) return false
      if (areaFloorFilter && !(a.floorCode || '').toLowerCase().includes(areaFloorFilter.trim().toLowerCase())) return false
      if (areaVehicleTypeFilter) {
        if (areaVehicleTypeFilter === 'HYBRID' && a.vehicleTypeId != null) return false
        if (areaVehicleTypeFilter !== 'HYBRID' && String(a.vehicleTypeId) !== areaVehicleTypeFilter) return false
      }
      if (areaStatusFilter !== 'ALL' && (a.status || (a.isActive ? 'ACTIVE' : 'INACTIVE')).toUpperCase() !== areaStatusFilter) return false
      if (areaStartDate || areaEndDate) {
        if (!a.createdAt) return false
        const aDate = typeof a.createdAt === 'string'
          ? a.createdAt.substring(0, 10)
          : new Date(a.createdAt).toISOString().substring(0, 10)
        if (areaStartDate && aDate < areaStartDate) return false
        if (areaEndDate && aDate > areaEndDate) return false
      }
      return true
    })
  }, [areas, areaCodeFilter, areaFloorFilter, areaVehicleTypeFilter, areaStatusFilter, areaStartDate, areaEndDate])

  const { sortedItems: sortedFloors, sortKey: floorSortKey, sortDir: floorSortDir, handleSort: handleFloorSort, resetSort: resetFloorSort } = useTableSort(filteredFloors, 'createdAt', 'desc')
  const { sortedItems: sortedAreas, sortKey: areaSortKey, sortDir: areaSortDir, handleSort: handleAreaSort, resetSort: resetAreaSort } = useTableSort(filteredAreas, 'createdAt', 'desc')

  const hasActiveFloorFilters = Boolean(
    floorCodeFilter ||
    floorNameFilter ||
    floorBuildingFilter ||
    floorStatusFilter !== 'ALL' ||
    floorStartDate ||
    floorEndDate ||
    floorSortKey !== 'createdAt' ||
    floorSortDir !== 'desc'
  )

  const resetFloorFilters = () => {
    setFloorCodeFilter('')
    setFloorNameFilter('')
    setFloorBuildingFilter('')
    setFloorStatusFilter('ALL')
    setFloorStartDate('')
    setFloorEndDate('')
    resetFloorSort('createdAt', 'desc')
  }

  const hasActiveAreaFilters = Boolean(
    areaCodeFilter ||
    areaFloorFilter ||
    areaVehicleTypeFilter ||
    areaStatusFilter !== 'ALL' ||
    areaStartDate ||
    areaEndDate ||
    areaSortKey !== 'createdAt' ||
    areaSortDir !== 'desc'
  )

  const resetAreaFilters = () => {
    setAreaCodeFilter('')
    setAreaFloorFilter('')
    setAreaVehicleTypeFilter('')
    setAreaStatusFilter('ALL')
    setAreaStartDate('')
    setAreaEndDate('')
    resetAreaSort('createdAt', 'desc')
  }

  const floorColumnsList = [
    {
      header: 'Code',
      sortKey: 'floorCode',
      render: (r: Floor) => (
        <span
          className={`badge ${r.status === 'REMOVED' ? 'bg-secondary text-decoration-line-through' : 'bg-dark'}`}
          style={{ fontSize: '0.72rem', padding: '0.18rem 0.4rem' }}
        >
          {r.floorCode}
        </span>
      ),
    },
    { header: 'Building', sortKey: 'buildingName', render: (r: Floor) => <span className="text-muted" style={{ fontSize: '0.8rem' }}>{r.buildingName || '-'}</span> },
    { header: 'Name', sortKey: 'name', render: (r: Floor) => <span className="fw-semibold" style={{ fontSize: '0.82rem' }}>{r.name || '-'}</span> },
    {
      header: 'Zones',
      sortKey: 'totalZones',
      render: (r: Floor) => (
        <span className="badge bg-light text-dark border px-1.5 py-0.5" style={{ fontSize: '0.72rem' }}>
          <i className="bi bi-grid-3x3-gap me-1 text-info"></i>
          {r.totalZones ?? 0}
        </span>
      ),
    },
    {
      header: 'Slots Capacity',
      sortKey: 'totalSlots',
      render: (r: Floor) => (
        <span className="badge bg-light text-dark border px-1.5 py-0.5" style={{ fontSize: '0.72rem' }} title={`${r.availableSlots ?? 0} Free / ${r.occupiedSlots ?? 0} Occupied`}>
          <i className="bi bi-p-square me-1 text-success"></i>
          {r.totalSlots ?? 0}
          <span className="text-muted ms-1" style={{ fontSize: '0.7rem' }}>
            ({r.availableSlots ?? 0} free)
          </span>
        </span>
      ),
    },
    {
      header: 'Status',
      sortKey: 'status',
      render: (r: Floor) => {
        const st = (r.status || (r.isActive ? 'ACTIVE' : 'INACTIVE')).toUpperCase()
        const badgeClass =
          st === 'ACTIVE'
            ? 'bg-success'
            : st === 'INACTIVE'
            ? 'bg-warning text-dark'
            : 'bg-secondary text-decoration-line-through'
        return <span className={`badge ${badgeClass}`} style={{ fontSize: '0.72rem', padding: '0.18rem 0.4rem' }}>{st}</span>
      },
    },
    {
      header: 'Created At',
      sortKey: 'createdAt',
      render: (r: Floor) => (
        <span className="text-muted" style={{ fontSize: '0.75rem', whiteSpace: 'nowrap' }}>
          <i className="bi bi-clock me-1 text-secondary"></i>
          {r.createdAt ? new Date(r.createdAt).toLocaleString('en-GB', { year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' }) : '-'}
        </span>
      ),
    },
    {
      header: 'Actions',
      render: (r: Floor) => {
        const st = (r.status || (r.isActive ? 'ACTIVE' : 'INACTIVE')).toUpperCase()
        return (
          <div className="d-flex align-items-center gap-1 flex-nowrap">
            {st === 'ACTIVE' && (
              <>
                <button
                  type="button"
                  className="btn btn-outline-primary btn-xs py-0.5 px-2"
                  style={{ fontSize: '0.72rem', whiteSpace: 'nowrap' }}
                  onClick={() => floorCrud.openEdit(r)}
                  title="Edit Floor"
                >
                  <i className="bi bi-pencil me-1"></i>Edit
                </button>
                <button
                  type="button"
                  className="btn btn-outline-danger btn-xs py-0.5 px-2"
                  style={{ fontSize: '0.72rem', whiteSpace: 'nowrap', color: '#ef4444', borderColor: '#fca5a5' }}
                  onClick={() => void floorCrud.handleStatusChange(r, 'INACTIVE')}
                  title="Deactivate Floor (Preserves active sessions)"
                >
                  <i className="bi bi-pause-circle me-1"></i>Deactivate
                </button>
              </>
            )}
            {st === 'INACTIVE' && (
              <>
                <button
                  type="button"
                  className="btn btn-outline-success btn-xs py-0.5 px-2"
                  style={{ fontSize: '0.72rem', whiteSpace: 'nowrap' }}
                  onClick={() => void floorCrud.handleStatusChange(r, 'ACTIVE')}
                  title="Reactivate Floor"
                >
                  <i className="bi bi-play-circle me-1"></i>Reactivate
                </button>
                <button
                  type="button"
                  className="btn btn-outline-danger btn-xs py-0.5 px-2"
                  style={{ fontSize: '0.72rem', whiteSpace: 'nowrap' }}
                  onClick={() => void floorCrud.handleStatusChange(r, 'REMOVED')}
                  title="Remove Floor (Requires 0 active sessions)"
                >
                  <i className="bi bi-trash me-1"></i>Remove
                </button>
              </>
            )}
            {st === 'REMOVED' && (
              <>
                <button
                  type="button"
                  className="btn btn-outline-success btn-xs py-0.5 px-2"
                  style={{ fontSize: '0.72rem', whiteSpace: 'nowrap' }}
                  onClick={() => void floorCrud.handleStatusChange(r, 'ACTIVE')}
                  title="Restore Floor"
                >
                  <i className="bi bi-arrow-counterclockwise me-1"></i>Restore
                </button>
                <button
                  type="button"
                  className="btn btn-outline-secondary btn-xs py-0.5 px-2"
                  style={{ fontSize: '0.72rem', whiteSpace: 'nowrap' }}
                  onClick={() => void floorCrud.purge(r.floorId)}
                  title="Permanently Purge Floor from History"
                >
                  <i className="bi bi-trash3 me-1"></i>Purge
                </button>
              </>
            )}
          </div>
        )
      },
    },
  ]

  const areaColumnsList = [
    {
      header: 'Zone Code',
      sortKey: 'areaCode',
      render: (r: Area) => (
        <span
          className={`badge ${r.status === 'REMOVED' ? 'bg-secondary text-decoration-line-through' : 'bg-info text-dark'}`}
          style={{ fontSize: '0.72rem', padding: '0.18rem 0.4rem' }}
        >
          {r.areaCode}
        </span>
      ),
    },
    { header: 'Floor', sortKey: 'floorCode', render: (r: Area) => <span className="text-muted" style={{ fontSize: '0.8rem' }}>{r.floorCode || (floors.find(f => f.floorId === r.floorId)?.floorCode) || '-'}</span> },
    {
      header: 'Vehicle Type',
      sortKey: 'vehicleTypeId',
      render: (r: Area) => {
        if (r.vehicleTypeId == null) {
          return <span className="fw-semibold text-primary" style={{ fontSize: '0.8rem' }}>Hybrid / Mixed</span>
        }
        const vt = vehicleTypes.find(v => v.vehicleTypeId === r.vehicleTypeId)
        return <span className="fw-semibold text-primary" style={{ fontSize: '0.8rem' }}>{vt ? vt.typeName : 'Hybrid / Mixed'}</span>
      },
    },
    {
      header: 'Slots Total',
      sortKey: 'totalSlots',
      render: (r: Area) => (
        <span className="badge bg-light text-dark border px-1.5 py-0.5" style={{ fontSize: '0.72rem' }}>
          <i className="bi bi-p-square me-1 text-primary"></i>
          {r.totalSlots ?? 0}
        </span>
      ),
    },
    {
      header: 'Availability',
      sortKey: 'availableSlots',
      render: (r: Area) => {
        const breakdown = r.slotsByStatus || {
          Available: r.availableSlots ?? 0,
          Reserved: 0,
          Occupied: r.occupiedSlots ?? 0,
          Maintenance: 0,
          Inactive: 0,
        }
        const isOpen = openStatusDropdownAreaId === r.areaId
        return (
          <div className="position-relative d-inline-flex align-items-center gap-1">
            <span className="badge bg-success bg-opacity-10 text-success border border-success border-opacity-25 px-1.5 py-0.5" style={{ fontSize: '0.72rem' }}>
              <i className="bi bi-check-circle me-1"></i>
              {r.availableSlots ?? 0} free
            </span>
            <button
              type="button"
              className="btn btn-outline-secondary btn-xs py-0 px-1 d-flex align-items-center"
              style={{ fontSize: '0.7rem', height: '20px' }}
              onClick={() => setOpenStatusDropdownAreaId(isOpen ? null : (r.areaId ?? null))}
              title="View full slot status breakdown"
            >
              <i className={`bi bi-chevron-${isOpen ? 'up' : 'down'}`} style={{ fontSize: '0.62rem' }}></i>
            </button>
            {isOpen && (
              <div
                className="position-absolute bg-white shadow-lg border rounded p-2 text-start"
                style={{ zIndex: 1050, top: '100%', right: 0, minWidth: '175px' }}
              >
                <div className="fw-semibold small border-bottom pb-1 mb-1 text-muted">Slot Breakdown</div>
                <div className="d-flex justify-content-between small py-0.5"><span className="text-success">🟢 Available</span><strong>{breakdown.Available}</strong></div>
                <div className="d-flex justify-content-between small py-0.5"><span className="text-warning">🟠 Reserved</span><strong>{breakdown.Reserved}</strong></div>
                <div className="d-flex justify-content-between small py-0.5"><span className="text-danger">🔴 Occupied</span><strong>{breakdown.Occupied}</strong></div>
                <div className="d-flex justify-content-between small py-0.5"><span className="text-purple" style={{ color: '#6f42c1' }}>🟣 Maintenance</span><strong>{breakdown.Maintenance}</strong></div>
                <div className="d-flex justify-content-between small py-0.5"><span className="text-muted">⚫ Inactive</span><strong>{breakdown.Inactive}</strong></div>
              </div>
            )}
          </div>
        )
      },
    },
    {
      header: 'Status',
      sortKey: 'status',
      render: (r: Area) => {
        const st = (r.status || (r.isActive ? 'ACTIVE' : 'INACTIVE')).toUpperCase()
        const badgeClass =
          st === 'ACTIVE'
            ? 'bg-success'
            : st === 'INACTIVE'
            ? 'bg-warning text-dark'
            : 'bg-secondary text-decoration-line-through'
        return <span className={`badge ${badgeClass}`} style={{ fontSize: '0.72rem', padding: '0.18rem 0.4rem' }}>{st}</span>
      },
    },
    {
      header: 'Created At',
      sortKey: 'createdAt',
      render: (r: Area) => (
        <span className="text-muted" style={{ fontSize: '0.75rem', whiteSpace: 'nowrap' }}>
          <i className="bi bi-clock me-1 text-secondary"></i>
          {r.createdAt ? new Date(r.createdAt).toLocaleString('en-GB', { year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' }) : '-'}
        </span>
      ),
    },
    {
      header: 'Actions',
      render: (r: Area) => {
        const st = (r.status || (r.isActive ? 'ACTIVE' : 'INACTIVE')).toUpperCase()
        return (
          <div className="d-flex align-items-center gap-1 flex-nowrap">
            {st === 'ACTIVE' && (
              <>
                <button
                  type="button"
                  className="btn btn-outline-primary btn-xs py-0.5 px-2"
                  style={{ fontSize: '0.72rem', whiteSpace: 'nowrap' }}
                  onClick={() => areaCrud.openEdit(r)}
                  title="Edit Zone"
                >
                  <i className="bi bi-pencil me-1"></i>Edit
                </button>
                <button
                  type="button"
                  className="btn btn-outline-danger btn-xs py-0.5 px-2"
                  style={{ fontSize: '0.72rem', whiteSpace: 'nowrap', color: '#ef4444', borderColor: '#fca5a5' }}
                  onClick={() => void areaCrud.handleStatusChange(r, 'INACTIVE')}
                  title="Deactivate Zone (Preserves active sessions)"
                >
                  <i className="bi bi-pause-circle me-1"></i>Deactivate
                </button>
              </>
            )}
            {st === 'INACTIVE' && (
              <>
                <button
                  type="button"
                  className="btn btn-outline-success btn-xs py-0.5 px-2"
                  style={{ fontSize: '0.72rem', whiteSpace: 'nowrap' }}
                  onClick={() => void areaCrud.handleStatusChange(r, 'ACTIVE')}
                  title="Reactivate Zone"
                >
                  <i className="bi bi-play-circle me-1"></i>Reactivate
                </button>
                <button
                  type="button"
                  className="btn btn-outline-danger btn-xs py-0.5 px-2"
                  style={{ fontSize: '0.72rem', whiteSpace: 'nowrap' }}
                  onClick={() => void areaCrud.handleStatusChange(r, 'REMOVED')}
                  title="Remove Zone (Requires 0 active sessions)"
                >
                  <i className="bi bi-trash me-1"></i>Remove
                </button>
              </>
            )}
            {st === 'REMOVED' && (
              <>
                <button
                  type="button"
                  className="btn btn-outline-success btn-xs py-0.5 px-2"
                  style={{ fontSize: '0.72rem', whiteSpace: 'nowrap' }}
                  onClick={() => void areaCrud.handleStatusChange(r, 'ACTIVE')}
                  title="Restore Zone"
                >
                  <i className="bi bi-arrow-counterclockwise me-1"></i>Restore
                </button>
                <button
                  type="button"
                  className="btn btn-outline-secondary btn-xs py-0.5 px-2"
                  style={{ fontSize: '0.72rem', whiteSpace: 'nowrap' }}
                  onClick={() => void areaCrud.purge(r.areaId)}
                  title="Permanently Purge Zone from History"
                >
                  <i className="bi bi-trash3 me-1"></i>Purge
                </button>
              </>
            )}
          </div>
        )
      },
    },
  ]

  return (
    <div className="row g-4">
      {/* ── Floors Card ─────────────────────────────── */}
      <div className="col-12">
        <div className="card shadow-sm border-0">
          <div className="card-header bg-white py-3 d-flex justify-content-between align-items-center">
            <h6 className="mb-0 fw-bold"><i className="bi bi-building me-2"></i>Floors ({floors.length})</h6>
            <button className="btn btn-sm btn-primary" onClick={floorCrud.openCreate}>
              <i className="bi bi-plus-lg me-1"></i>Add Floor
            </button>
          </div>

          {/* Floor filters */}
          <div className="bg-light p-3 border-bottom">
            {/* Row 1: Code, Name, Building */}
            <div
              style={{
                display: 'grid',
                gridTemplateColumns: 'repeat(auto-fit, minmax(200px, 1fr))',
                gap: '8px',
                marginBottom: '8px',
              }}
            >
              <div>
                <label className="text-muted small fw-bold mb-1 d-block" style={{ fontSize: '0.7rem', letterSpacing: '0.5px' }}>
                  FLOOR CODE
                </label>
                <input
                  type="text"
                  className="form-control form-control-sm"
                  placeholder="Search code..."
                  value={floorCodeFilter}
                  onChange={e => setFloorCodeFilter(e.target.value)}
                  style={{ fontSize: '0.8rem' }}
                />
              </div>
              <div>
                <label className="text-muted small fw-bold mb-1 d-block" style={{ fontSize: '0.7rem', letterSpacing: '0.5px' }}>
                  FLOOR NAME
                </label>
                <input
                  type="text"
                  className="form-control form-control-sm"
                  placeholder="Search name..."
                  value={floorNameFilter}
                  onChange={e => setFloorNameFilter(e.target.value)}
                  style={{ fontSize: '0.8rem' }}
                />
              </div>
              <div>
                <label className="text-muted small fw-bold mb-1 d-block" style={{ fontSize: '0.7rem', letterSpacing: '0.5px' }}>
                  BUILDING
                </label>
                <input
                  type="text"
                  className="form-control form-control-sm"
                  placeholder="Search building..."
                  value={floorBuildingFilter}
                  onChange={e => setFloorBuildingFilter(e.target.value)}
                  style={{ fontSize: '0.8rem' }}
                />
              </div>
            </div>

            {/* Row 2: Status, Created At, Spacer, and Stacked Reset/Refresh */}
            <div
              style={{
                display: 'grid',
                gridTemplateColumns: 'minmax(140px, 1fr) minmax(280px, 2fr) 1fr auto',
                gap: '8px',
                alignItems: 'end',
              }}
            >
              <div>
                <label className="text-muted small fw-bold mb-1 d-block" style={{ fontSize: '0.7rem', letterSpacing: '0.5px' }}>
                  STATUS
                </label>
                <select
                  className="form-select form-select-sm"
                  value={floorStatusFilter}
                  onChange={e => setFloorStatusFilter(e.target.value)}
                  style={{ fontSize: '0.8rem' }}
                >
                  <option value="ALL">All Floor Statuses</option>
                  <option value="ACTIVE">ACTIVE</option>
                  <option value="INACTIVE">INACTIVE</option>
                  <option value="REMOVED">REMOVED</option>
                </select>
              </div>
              <div>
                <label className="text-muted small fw-bold mb-1 d-block" style={{ fontSize: '0.7rem', letterSpacing: '0.5px' }}>
                  CREATED AT
                </label>
                <div className="d-flex align-items-center gap-1">
                  <input
                    type="date"
                    className="form-control form-control-sm"
                    value={floorStartDate}
                    onChange={e => setFloorStartDate(e.target.value)}
                    style={{ fontSize: '0.8rem' }}
                    title="Floor creation start date"
                  />
                  <span className="text-muted small fw-bold px-1" style={{ fontSize: '0.75rem' }}>→</span>
                  <input
                    type="date"
                    className="form-control form-control-sm"
                    value={floorEndDate}
                    onChange={e => setFloorEndDate(e.target.value)}
                    style={{ fontSize: '0.8rem' }}
                    title="Floor creation end date"
                  />
                </div>
              </div>
              <div />
              <div className="d-flex flex-column justify-content-end align-items-end" style={{ minWidth: '88px', minHeight: '48px' }}>
                <div style={{ height: '16px', marginBottom: '2px' }}>
                  {hasActiveFloorFilters && (
                    <button
                      type="button"
                      className="btn btn-link btn-sm p-0 text-decoration-none text-muted d-inline-flex align-items-center gap-1"
                      onClick={resetFloorFilters}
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
                  onClick={() => void onRefresh()}
                  style={{ fontSize: '0.78rem', height: '32px' }}
                >
                  <i className="bi bi-arrow-clockwise me-1" />
                  Refresh
                </button>
              </div>
            </div>
          </div>

          <div className="card-body p-0" style={{ maxHeight: '450px', overflowY: 'auto' }}>
            <DataTable
              columns={floorColumnsList}
              data={sortedFloors}
              loading={loading}
              currentSortKey={floorSortKey}
              currentSortDir={floorSortDir}
              onSort={handleFloorSort}
              keyExtractor={r => r.floorId ?? Math.random()}
              emptyMessage="No floors match current filters."
              className="shadow-none border-0 p-0"
            />
          </div>
        </div>
      </div>

      {/* ── Areas / Zones Card ──────────────────────── */}
      <div className="col-12">
        <div className="card shadow-sm border-0">
          <div className="card-header bg-white py-3 d-flex justify-content-between align-items-center">
            <h6 className="mb-0 fw-bold"><i className="bi bi-bounding-box me-2"></i>Areas / Zones ({areas.length})</h6>
            <button className="btn btn-sm btn-primary" onClick={areaCrud.openCreate}>
              <i className="bi bi-plus-lg me-1"></i>Add Zone / Area
            </button>
          </div>

          {/* Zone filters */}
          <div className="bg-light p-3 border-bottom">
            {/* Row 1: Zone Code, Floor, Vehicle Type */}
            <div
              style={{
                display: 'grid',
                gridTemplateColumns: 'repeat(auto-fit, minmax(200px, 1fr))',
                gap: '8px',
                marginBottom: '8px',
              }}
            >
              <div>
                <label className="text-muted small fw-bold mb-1 d-block" style={{ fontSize: '0.7rem', letterSpacing: '0.5px' }}>
                  ZONE CODE
                </label>
                <input
                  type="text"
                  className="form-control form-control-sm"
                  placeholder="Search code..."
                  value={areaCodeFilter}
                  onChange={e => setAreaCodeFilter(e.target.value)}
                  style={{ fontSize: '0.8rem' }}
                />
              </div>
              <div>
                <label className="text-muted small fw-bold mb-1 d-block" style={{ fontSize: '0.7rem', letterSpacing: '0.5px' }}>
                  FLOOR
                </label>
                <input
                  type="text"
                  className="form-control form-control-sm"
                  placeholder="Search floor..."
                  value={areaFloorFilter}
                  onChange={e => setAreaFloorFilter(e.target.value)}
                  style={{ fontSize: '0.8rem' }}
                />
              </div>
              <div>
                <label className="text-muted small fw-bold mb-1 d-block" style={{ fontSize: '0.7rem', letterSpacing: '0.5px' }}>
                  VEHICLE TYPE
                </label>
                <select
                  className="form-select form-select-sm"
                  value={areaVehicleTypeFilter}
                  onChange={e => setAreaVehicleTypeFilter(e.target.value)}
                  style={{ fontSize: '0.8rem' }}
                >
                  <option value="">All Vehicle Types</option>
                  <option value="HYBRID">Hybrid / Multi-Vehicle</option>
                  {vehicleTypes.map(v => (
                    <option key={v.vehicleTypeId} value={String(v.vehicleTypeId)}>
                      {v.typeName}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            {/* Row 2: Status, Created At, Spacer, and Stacked Reset/Refresh */}
            <div
              style={{
                display: 'grid',
                gridTemplateColumns: 'minmax(140px, 1fr) minmax(280px, 2fr) 1fr auto',
                gap: '8px',
                alignItems: 'end',
              }}
            >
              <div>
                <label className="text-muted small fw-bold mb-1 d-block" style={{ fontSize: '0.7rem', letterSpacing: '0.5px' }}>
                  STATUS
                </label>
                <select
                  className="form-select form-select-sm"
                  value={areaStatusFilter}
                  onChange={e => setAreaStatusFilter(e.target.value)}
                  style={{ fontSize: '0.8rem' }}
                >
                  <option value="ALL">All Statuses</option>
                  <option value="ACTIVE">ACTIVE</option>
                  <option value="INACTIVE">INACTIVE</option>
                  <option value="REMOVED">REMOVED</option>
                </select>
              </div>
              <div>
                <label className="text-muted small fw-bold mb-1 d-block" style={{ fontSize: '0.7rem', letterSpacing: '0.5px' }}>
                  CREATED AT
                </label>
                <div className="d-flex align-items-center gap-1">
                  <input
                    type="date"
                    className="form-control form-control-sm"
                    value={areaStartDate}
                    onChange={e => setAreaStartDate(e.target.value)}
                    style={{ fontSize: '0.8rem' }}
                    title="Zone creation start date"
                  />
                  <span className="text-muted small fw-bold px-1" style={{ fontSize: '0.75rem' }}>→</span>
                  <input
                    type="date"
                    className="form-control form-control-sm"
                    value={areaEndDate}
                    onChange={e => setAreaEndDate(e.target.value)}
                    style={{ fontSize: '0.8rem' }}
                    title="Zone creation end date"
                  />
                </div>
              </div>
              <div />
              <div className="d-flex flex-column justify-content-end align-items-end" style={{ minWidth: '88px', minHeight: '48px' }}>
                <div style={{ height: '16px', marginBottom: '2px' }}>
                  {hasActiveAreaFilters && (
                    <button
                      type="button"
                      className="btn btn-link btn-sm p-0 text-decoration-none text-muted d-inline-flex align-items-center gap-1"
                      onClick={resetAreaFilters}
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
                  onClick={() => void onRefresh()}
                  style={{ fontSize: '0.78rem', height: '32px' }}
                >
                  <i className="bi bi-arrow-clockwise me-1" />
                  Refresh
                </button>
              </div>
            </div>
          </div>

          <div className="card-body p-0" style={{ maxHeight: '450px', overflowY: 'auto' }}>
            <DataTable
              columns={areaColumnsList}
              data={sortedAreas}
              loading={loading}
              currentSortKey={areaSortKey}
              currentSortDir={areaSortDir}
              onSort={handleAreaSort}
              keyExtractor={r => r.areaId ?? Math.random()}
              emptyMessage="No zones match current filters."
              className="shadow-none border-0 p-0"
            />
          </div>
        </div>
      </div>

      {/* ── Floor Modal ─────────────────────────────── */}
      {floorCrud.modalOpen && (
        <Modal onClose={floorCrud.close}>
          <form onSubmit={floorCrud.submit}>
            <ModalHeader close={floorCrud.close} title={floorCrud.editing ? 'Edit Floor' : 'Create Floor'} />
            <div className="p-3">
              <div className="mb-3">
                <label className="form-label fw-bold">Parent Building *</label>
                <select name="buildingId" className="form-select" defaultValue={floorCrud.editing?.buildingId ?? ''} required>
                  <option value="">-- Select Building --</option>
                  {buildings
                    ?.filter(b => b.status === 'ACTIVE' || b.buildingId === floorCrud.editing?.buildingId)
                    .slice()
                    .sort((a, b) => (a.code || '').localeCompare(b.code || '', undefined, { numeric: true }))
                    .map(b => (
                      <option key={b.buildingId} value={b.buildingId}>{b.code} - {b.name}</option>
                    ))}
                </select>
              </div>
              <div className="mb-3">
                <label className="form-label fw-bold">Floor Code *</label>
                <input name="floorCode" className="form-control" defaultValue={floorCrud.editing?.floorCode || ''} placeholder="e.g. FL-1, FL-2, FL-B1" required />
              </div>
              <div className="mb-3">
                <label className="form-label fw-bold">Floor Name</label>
                <input name="name" className="form-control" defaultValue={floorCrud.editing?.name || ''} placeholder="e.g. Ground Floor" />
              </div>
              <div className="mb-3">
                <label className="form-label fw-bold">Description</label>
                <textarea name="description" className="form-control" rows={2} defaultValue={floorCrud.editing?.description || ''} />
              </div>
            </div>
            <ModalFooter busy={false} close={floorCrud.close} label={floorCrud.editing ? 'Save Changes' : 'Create Floor'} />
          </form>
        </Modal>
      )}

      {/* ── Area / Zone Modal ───────────────────────── */}
      {areaCrud.modalOpen && (
        <Modal onClose={areaCrud.close}>
          <form onSubmit={areaCrud.submit}>
            <ModalHeader close={areaCrud.close} title={areaCrud.editing ? 'Edit Zone' : 'Create Zone'} />
            <div className="p-3">
              <div className="mb-3">
                <label className="form-label fw-bold">Parent Floor *</label>
                <select name="floorId" className="form-select" defaultValue={areaCrud.editing?.floorId ?? ''} required>
                  <option value="">-- Select Floor --</option>
                  {floors
                    .filter(f => f.status === 'ACTIVE' || f.floorId === areaCrud.editing?.floorId)
                    .slice()
                    .sort((a, b) => (a.floorCode || '').localeCompare(b.floorCode || '', undefined, { numeric: true }))
                    .map(f => (
                      <option key={f.floorId} value={f.floorId}>{f.floorCode} - {f.name || 'Floor'}</option>
                    ))}
                </select>
              </div>
              <div className="mb-3">
                <label className="form-label fw-bold">Zone Code *</label>
                <input name="areaCode" className="form-control" defaultValue={areaCrud.editing?.areaCode || ''} placeholder="e.g. A, B, Z1" required />
              </div>
              <div className="mb-3">
                <label className="form-label fw-bold">Designated Vehicle Type</label>
                <select
                  name="vehicleTypeId"
                  className="form-select"
                  defaultValue={areaCrud.editing?.vehicleTypeId != null ? String(areaCrud.editing.vehicleTypeId) : ''}
                >
                  <option value="">Hybrid / Multi-Vehicle</option>
                  {vehicleTypes
                    .filter(v => v.isActive !== false || v.vehicleTypeId === areaCrud.editing?.vehicleTypeId)
                    .map(v => (
                      <option key={v.vehicleTypeId} value={v.vehicleTypeId}>
                        {v.typeName} {v.isActive === false ? '(Inactive)' : ''}
                      </option>
                    ))}
                </select>
                <div className="form-text">
                  Setting a vehicle type automatically adapts slot maps and restricts child slots to that vehicle type.
                </div>
              </div>
              <div className="mb-3">
                <label className="form-label fw-bold">Description</label>
                <textarea name="description" className="form-control" rows={2} defaultValue={areaCrud.editing?.description || ''} />
              </div>
            </div>
            <ModalFooter busy={false} close={areaCrud.close} label={areaCrud.editing ? 'Save Changes' : 'Create Zone'} />
          </form>
        </Modal>
      )}
    </div>
  )
}

