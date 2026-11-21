import { useState, useMemo } from 'react'
import { requestJson } from '../adminApi'
import { Modal, ModalFooter, ModalHeader, useTableSort } from '../adminShared'
import DataTable from '../../../components/DataTable'
import type { Building } from './types'
import { ENDPOINTS } from '../../../api/endpoints'

interface Props {
  buildings: Building[]
  loading: boolean
  onRefresh: () => Promise<void>
  showAlert: (message: string, type?: 'danger' | 'success') => void
}

/**
 * BuildingTab Component — Provides CRUD administration for top-level Building entities.
 * Includes dynamic aggregate counts (# Floors, # Zones, # Slots), per-column filters,
 * compact action buttons, and simplified ACTIVE -> INACTIVE -> REMOVED lifecycle handling.
 */
export default function BuildingTab({ buildings, loading, onRefresh, showAlert }: Props) {
  const [modalOpen, setModalOpen] = useState(false)
  const [editing, setEditing] = useState<Building | null>(null)
  const [busy, setBusy] = useState(false)

  // Per-column filter states
  const [codeFilter, setCodeFilter] = useState('')
  const [nameFilter, setNameFilter] = useState('')
  const [addressFilter, setAddressFilter] = useState('')
  const [statusFilter, setStatusFilter] = useState('ALL')
  const [startDate, setStartDate] = useState('')
  const [endDate, setEndDate] = useState('')

  const openCreate = () => {
    setEditing(null)
    setModalOpen(true)
  }

  const openEdit = (b: Building) => {
    if (b.status === 'INACTIVE' || b.status === 'REMOVED') {
      showAlert(`Cannot edit attributes of an ${b.status} building. Please re-activate it first.`, 'danger')
      return
    }
    setEditing(b)
    setModalOpen(true)
  }

  const closeModal = () => {
    setModalOpen(false)
    setEditing(null)
  }

  /**
   * Handles creation or update of a Building entity via backend API.
   */
  const handleSubmit = async (e: React.FormEvent<HTMLFormElement>) => {
    e.preventDefault()
    setBusy(true)
    const formData = new FormData(e.currentTarget)
    const payload = {
      buildingId: editing?.buildingId ? String(editing.buildingId) : '',
      code: String(formData.get('code') || ''),
      name: String(formData.get('name') || ''),
      address: String(formData.get('address') || ''),
      status: String(formData.get('status') || (editing?.status || 'ACTIVE')),
    }

    try {
      if (editing?.buildingId) {
        await requestJson(ENDPOINTS.facility.buildingById(editing.buildingId), {
          method: 'PUT',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: new URLSearchParams(payload).toString(),
        })
        showAlert('Building updated successfully', 'success')
      } else {
        await requestJson(ENDPOINTS.facility.buildings, {
          method: 'POST',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: new URLSearchParams(payload).toString(),
        })
        showAlert('Building created successfully', 'success')
      }
      closeModal()
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : 'Operation failed', 'danger')
    } finally {
      setBusy(false)
    }
  }

  /**
   * Updates the lifecycle status of a building (ACTIVE <-> INACTIVE <-> REMOVED).
   */
  const handleStatusChange = async (b: Building, nextStatus: 'ACTIVE' | 'INACTIVE' | 'REMOVED') => {
    const actionLabel = nextStatus === 'INACTIVE' ? 'deactivate' : nextStatus === 'REMOVED' ? 'remove' : 'reactivate'
    if (!window.confirm(`Are you sure you want to ${actionLabel} building '${b.code} - ${b.name}'?`)) return

    try {
      await requestJson(ENDPOINTS.facility.buildingById(b.buildingId), {
        method: 'PUT',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams({
          buildingId: String(b.buildingId),
          status: nextStatus,
        }).toString(),
      })
      showAlert(`Building status transitioned to ${nextStatus}`, 'success')
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : `Failed to ${actionLabel} building`, 'danger')
    }
  }

  /**
   * Permanently purges a building from database history (only allowed for REMOVED status).
   */
  const handlePurgeHistory = async (b: Building) => {
    if (!window.confirm(`Permanently purge building '${b.code}' from database? This action is irreversible.`)) return
    try {
      await requestJson(ENDPOINTS.facility.buildingById(b.buildingId), {
        method: 'DELETE',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams({ buildingId: String(b.buildingId) }).toString(),
      })
      showAlert('Building purged from history successfully', 'success')
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : 'Could not purge building from history', 'danger')
    }
  }

  // Filtered dataset
  const filteredBuildings = useMemo(() => {
    return buildings.filter(b => {
      if (codeFilter && !b.code.toLowerCase().includes(codeFilter.trim().toLowerCase())) return false
      if (nameFilter && !b.name.toLowerCase().includes(nameFilter.trim().toLowerCase())) return false
      if (addressFilter && !(b.address || '').toLowerCase().includes(addressFilter.trim().toLowerCase())) return false
      if (statusFilter !== 'ALL' && (b.status || 'ACTIVE').toUpperCase() !== statusFilter) return false
      if (startDate || endDate) {
        if (!b.createdAt) return false
        const bDate = typeof b.createdAt === 'string'
          ? b.createdAt.substring(0, 10)
          : new Date(b.createdAt).toISOString().substring(0, 10)
        if (startDate && bDate < startDate) return false
        if (endDate && bDate > endDate) return false
      }
      return true
    })
  }, [buildings, codeFilter, nameFilter, addressFilter, statusFilter, startDate, endDate])

  const { sortedItems: sortedBuildings, sortKey, sortDir, handleSort, resetSort } = useTableSort(filteredBuildings, 'createdAt', 'desc')

  const hasActiveFilters = Boolean(
    codeFilter ||
    nameFilter ||
    addressFilter ||
    statusFilter !== 'ALL' ||
    startDate ||
    endDate ||
    sortKey !== 'createdAt' ||
    sortDir !== 'desc'
  )

  const resetFilters = () => {
    setCodeFilter('')
    setNameFilter('')
    setAddressFilter('')
    setStatusFilter('ALL')
    setStartDate('')
    setEndDate('')
    resetSort('createdAt', 'desc')
  }

  const columns = [
    {
      header: 'Code',
      sortKey: 'code',
      render: (b: Building) => (
        <span
          className={`badge ${
            b.status === 'REMOVED' ? 'bg-secondary text-decoration-line-through' : 'bg-dark'
          }`}
          style={{ fontSize: '0.72rem', padding: '0.18rem 0.4rem' }}
        >
          {b.code}
        </span>
      ),
    },
    {
      header: 'Name',
      sortKey: 'name',
      render: (b: Building) => (
        <span className={`fw-semibold ${b.status === 'REMOVED' ? 'text-muted text-decoration-line-through' : ''}`} style={{ fontSize: '0.82rem' }}>
          {b.name}
        </span>
      ),
    },
    { header: 'Address', sortKey: 'address', render: (b: Building) => <span className="text-muted" style={{ fontSize: '0.78rem' }}>{b.address || '-'}</span> },
    {
      header: 'Floors',
      sortKey: 'totalFloors',
      render: (b: Building) => (
        <span className="badge bg-light text-dark border fw-medium px-1.5 py-0.5" style={{ fontSize: '0.72rem' }}>
          <i className="bi bi-layers me-1 text-primary"></i>
          {b.totalFloors ?? 0}
        </span>
      ),
    },
    {
      header: 'Zones',
      sortKey: 'totalZones',
      render: (b: Building) => (
        <span className="badge bg-light text-dark border fw-medium px-1.5 py-0.5" style={{ fontSize: '0.72rem' }}>
          <i className="bi bi-grid-3x3-gap me-1 text-info"></i>
          {b.totalZones ?? 0}
        </span>
      ),
    },
    {
      header: 'Slots Capacity',
      sortKey: 'totalSlots',
      render: (b: Building) => (
        <span className="badge bg-light text-dark border fw-medium px-1.5 py-0.5" style={{ fontSize: '0.72rem' }} title={`${b.availableSlots ?? 0} Available / ${b.occupiedSlots ?? 0} Occupied`}>
          <i className="bi bi-p-square me-1 text-success"></i>
          {b.totalSlots ?? 0}
          <span className="text-muted ms-1" style={{ fontSize: '0.7rem' }}>
            ({b.availableSlots ?? 0} free)
          </span>
        </span>
      ),
    },
    {
      header: 'Status',
      sortKey: 'status',
      render: (b: Building) => {
        const st = (b.status || 'ACTIVE').toUpperCase()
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
      render: (b: Building) => (
        <span className="text-muted" style={{ fontSize: '0.75rem', whiteSpace: 'nowrap' }}>
          <i className="bi bi-clock me-1 text-secondary"></i>
          {b.createdAt ? new Date(b.createdAt).toLocaleString('en-GB', { year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' }) : '-'}
        </span>
      ),
    },
    {
      header: 'Actions',
      render: (b: Building) => {
        const st = (b.status || 'ACTIVE').toUpperCase()
        return (
          <div className="d-flex align-items-center gap-1 flex-nowrap">
            {st === 'ACTIVE' && (
              <>
                <button
                  type="button"
                  className="btn btn-outline-primary btn-xs py-0.5 px-2"
                  style={{ fontSize: '0.72rem', whiteSpace: 'nowrap' }}
                  onClick={() => openEdit(b)}
                  title="Edit Building Details"
                >
                  <i className="bi bi-pencil me-1"></i>Edit
                </button>
                <button
                  type="button"
                  className="btn btn-outline-danger btn-xs py-0.5 px-2"
                  style={{ fontSize: '0.72rem', whiteSpace: 'nowrap', color: '#ef4444', borderColor: '#fca5a5' }}
                  onClick={() => void handleStatusChange(b, 'INACTIVE')}
                  title="Deactivate Building (allow active sessions to finish)"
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
                  onClick={() => void handleStatusChange(b, 'ACTIVE')}
                  title="Reactivate Building & Children"
                >
                  <i className="bi bi-play-circle me-1"></i>Reactivate
                </button>
                <button
                  type="button"
                  className="btn btn-outline-danger btn-xs py-0.5 px-2"
                  style={{ fontSize: '0.72rem', whiteSpace: 'nowrap' }}
                  onClick={() => void handleStatusChange(b, 'REMOVED')}
                  title="Remove Building (Requires 0 active sessions)"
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
                  onClick={() => void handleStatusChange(b, 'ACTIVE')}
                  title="Restore Building"
                >
                  <i className="bi bi-arrow-counterclockwise me-1"></i>Restore
                </button>
                <button
                  type="button"
                  className="btn btn-outline-secondary btn-xs py-0.5 px-2"
                  style={{ fontSize: '0.72rem', whiteSpace: 'nowrap' }}
                  onClick={() => void handlePurgeHistory(b)}
                  title="Clear from History (Permanent DB Purge)"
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
    <div className="card shadow-sm border-0 mb-4">
      <div className="card-header bg-white py-3 d-flex justify-content-between align-items-center">
        <h5 className="mb-0 fw-bold">
          <i className="bi bi-building me-2 text-primary"></i>Buildings ({buildings.length})
        </h5>
        <button className="btn btn-primary btn-sm fw-semibold" onClick={openCreate}>
          <i className="bi bi-plus-lg me-1"></i>Add Building
        </button>
      </div>

      {/* Two-row filter bar */}
      <div className="bg-light p-3 border-bottom">
        {/* Row 1: Code, Name, Address */}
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
              CODE
            </label>
            <input
              type="text"
              className="form-control form-control-sm"
              placeholder="Search code..."
              value={codeFilter}
              onChange={e => setCodeFilter(e.target.value)}
              style={{ fontSize: '0.8rem' }}
            />
          </div>
          <div>
            <label className="text-muted small fw-bold mb-1 d-block" style={{ fontSize: '0.7rem', letterSpacing: '0.5px' }}>
              NAME
            </label>
            <input
              type="text"
              className="form-control form-control-sm"
              placeholder="Search name..."
              value={nameFilter}
              onChange={e => setNameFilter(e.target.value)}
              style={{ fontSize: '0.8rem' }}
            />
          </div>
          <div>
            <label className="text-muted small fw-bold mb-1 d-block" style={{ fontSize: '0.7rem', letterSpacing: '0.5px' }}>
              ADDRESS
            </label>
            <input
              type="text"
              className="form-control form-control-sm"
              placeholder="Search address..."
              value={addressFilter}
              onChange={e => setAddressFilter(e.target.value)}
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
              value={statusFilter}
              onChange={e => setStatusFilter(e.target.value)}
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
                value={startDate}
                onChange={e => setStartDate(e.target.value)}
                style={{ fontSize: '0.8rem' }}
                title="Building creation start date"
              />
              <span className="text-muted small fw-bold px-1" style={{ fontSize: '0.75rem' }}>→</span>
              <input
                type="date"
                className="form-control form-control-sm"
                value={endDate}
                onChange={e => setEndDate(e.target.value)}
                style={{ fontSize: '0.8rem' }}
                title="Building creation end date"
              />
            </div>
          </div>
          <div />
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
              onClick={() => void onRefresh()}
              style={{ fontSize: '0.78rem', height: '32px' }}
            >
              <i className="bi bi-arrow-clockwise me-1" />
              Refresh
            </button>
          </div>
        </div>
      </div>

      <div className="card-body p-0">
        {loading ? (
          <div className="p-4 text-center text-muted">
            <div className="spinner-border spinner-border-sm me-2" role="status"></div>
            Loading buildings...
          </div>
        ) : (
          <DataTable
            columns={columns}
            data={sortedBuildings}
            loading={loading}
            currentSortKey={sortKey}
            currentSortDir={sortDir}
            onSort={handleSort}
            keyExtractor={b => b.buildingId ?? Math.random()}
            emptyMessage="No parking buildings match the current filters."
          />
        )}
      </div>

      {/* ── Building Create/Edit Modal ─────────────────────────────── */}
      {modalOpen && (
        <Modal onClose={closeModal}>
          <form onSubmit={e => void handleSubmit(e)}>
            <ModalHeader close={closeModal} title={editing ? 'Edit Building' : 'Create Building'} />
            <div className="p-3">
              <div className="mb-3">
                <label className="form-label fw-semibold">Building Code *</label>
                <input
                  name="code"
                  type="text"
                  className="form-control"
                  defaultValue={editing?.code || ''}
                  placeholder="e.g. B01"
                  required
                />
                <div className="form-text">Unique identifier code for this building structure.</div>
              </div>
              <div className="mb-3">
                <label className="form-label fw-semibold">Building Name *</label>
                <input
                  name="name"
                  type="text"
                  className="form-control"
                  defaultValue={editing?.name || ''}
                  placeholder="e.g. Main Central Complex"
                  required
                />
              </div>
              <div className="mb-3">
                <label className="form-label fw-semibold">Physical Address</label>
                <textarea
                  name="address"
                  className="form-control"
                  rows={2}
                  defaultValue={editing?.address || ''}
                  placeholder="Street address, city, district"
                />
              </div>
            </div>
            <ModalFooter busy={busy} close={closeModal} label={editing ? 'Save Changes' : 'Create Building'} />
          </form>
        </Modal>
      )}
    </div>
  )
}
