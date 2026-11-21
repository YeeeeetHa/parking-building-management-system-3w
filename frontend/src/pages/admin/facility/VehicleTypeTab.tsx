import { useState, useMemo, type FormEvent } from 'react'
import { requestJson } from '../adminApi'
import { Modal, ModalHeader, ModalFooter, useTableSort } from '../adminShared'
import DataTable from '../../../components/DataTable'
import { ENDPOINTS } from '../../../api/endpoints'
import type { VehicleType } from './types'

interface Props {
  vehicleTypes: VehicleType[]
  loading: boolean
  onRefresh: () => Promise<void>
  showAlert: (message: string, type?: 'danger' | 'success') => void
}

/* ── Column Definitions ──────────────────────────────────────────── */

function vtColumns(
  openEdit: (v: VehicleType) => void,
  onToggleStatus: (v: VehicleType, nextActive: boolean) => void,
  onRemove: (v: VehicleType) => void,
) {
  return [
    {
      header: 'Type Name',
      sortKey: 'typeName',
      style: { width: '12%', minWidth: '75px' },
      render: (r: VehicleType) => (
        <span className="fw-semibold text-primary" style={{ fontSize: '0.76rem' }}>
          {r.typeName}
        </span>
      ),
    },
    {
      header: '1st Hour',
      sortKey: 'firstHourPrice',
      style: { width: '9%', minWidth: '55px', whiteSpace: 'nowrap' },
      render: (r: VehicleType) => (
        <span className="fw-medium text-dark" style={{ fontSize: '0.74rem' }}>
          {(r.firstHourPrice ?? 0).toLocaleString()}
        </span>
      ),
    },
    {
      header: 'Next Hour',
      sortKey: 'nextHourPrice',
      style: { width: '9%', minWidth: '55px', whiteSpace: 'nowrap' },
      render: (r: VehicleType) => (
        <span className="fw-medium text-dark" style={{ fontSize: '0.74rem' }}>
          {(r.nextHourPrice ?? 0).toLocaleString()}
        </span>
      ),
    },
    {
      header: 'Max/Day',
      sortKey: 'maxDailyPrice',
      style: { width: '10%', minWidth: '60px', whiteSpace: 'nowrap' },
      render: (r: VehicleType) => (
        <span className="fw-medium text-dark" style={{ fontSize: '0.74rem' }}>
          {(r.maxDailyPrice ?? 0).toLocaleString()}
        </span>
      ),
    },
    {
      header: 'Description',
      sortKey: 'description',
      style: { minWidth: '95px', maxWidth: '140px' },
      render: (r: VehicleType) => (
        <span className="text-muted text-truncate d-inline-block" style={{ fontSize: '0.7rem', maxWidth: '140px', verticalAlign: 'middle' }} title={r.description || ''}>
          {r.description || '-'}
        </span>
      ),
    },
    {
      header: 'Status',
      sortKey: 'isActive',
      style: { width: '6%', minWidth: '50px' },
      render: (r: VehicleType) => (
        <span
          className={`badge ${r.isActive !== false ? 'bg-success' : 'bg-secondary'}`}
          style={{ fontSize: '0.64rem', padding: '0.15rem 0.3rem' }}
        >
          {r.isActive !== false ? 'Active' : 'Inactive'}
        </span>
      ),
    },
    {
      header: 'Created At',
      sortKey: 'createdAt',
      style: { width: '12%', minWidth: '85px', whiteSpace: 'nowrap' },
      render: (r: VehicleType) => (
        <span className="text-muted" style={{ fontSize: '0.68rem' }}>
          <i className="bi bi-clock me-1 text-secondary"></i>
          {r.createdAt
            ? new Date(r.createdAt).toLocaleString('en-GB', {
                year: 'numeric',
                month: '2-digit',
                day: '2-digit',
                hour: '2-digit',
                minute: '2-digit',
              })
            : '-'}
        </span>
      ),
    },
    {
      header: 'Actions',
      style: { width: '1%', whiteSpace: 'nowrap' },
      render: (r: VehicleType) => (
        <div className="d-flex align-items-center gap-1 flex-nowrap">
          <button
            type="button"
            className="btn btn-outline-primary btn-xs py-0.5 px-1.5"
            style={{ fontSize: '0.7rem', whiteSpace: 'nowrap' }}
            onClick={() => openEdit(r)}
            title="Edit vehicle type & pricing"
          >
            <i className="bi bi-pencil me-1"></i>Edit
          </button>
          {r.isActive !== false ? (
            <button
              type="button"
              className="btn btn-outline-danger btn-xs py-0.5 px-1.5"
              style={{ fontSize: '0.7rem', whiteSpace: 'nowrap', color: '#ef4444', borderColor: '#fca5a5' }}
              onClick={() => onToggleStatus(r, false)}
              title="Deactivate vehicle type"
            >
              <i className="bi bi-pause-circle me-1"></i>Deactivate
            </button>
          ) : (
            <>
              <button
                type="button"
                className="btn btn-outline-success btn-xs py-0.5 px-1.5"
                style={{ fontSize: '0.7rem', whiteSpace: 'nowrap' }}
                onClick={() => onToggleStatus(r, true)}
                title="Reactivate vehicle type"
              >
                <i className="bi bi-play-circle me-1"></i>Activate
              </button>
              <button
                type="button"
                className="btn btn-outline-danger btn-xs py-0.5 px-1.5"
                style={{ fontSize: '0.7rem', whiteSpace: 'nowrap' }}
                onClick={() => onRemove(r)}
                title="Purge inactive vehicle type from database"
              >
                <i className="bi bi-trash me-1"></i>Remove
              </button>
            </>
          )}
        </div>
      ),
    },
  ]
}

/* ── Main Tab Component ──────────────────────────────────────────── */

export default function VehicleTypeTab({ vehicleTypes, loading, onRefresh, showAlert }: Props) {
  const [modalOpen, setModalOpen] = useState(false)
  const [editing, setEditing] = useState<VehicleType | null>(null)

  // Filters
  const [nameFilter, setNameFilter] = useState('')
  const [statusFilter, setStatusFilter] = useState<'ALL' | 'ACTIVE' | 'INACTIVE'>('ALL')
  const [startDate, setStartDate] = useState('')
  const [endDate, setEndDate] = useState('')

  // Safe delete state
  const [deleteModalOpen, setDeleteModalOpen] = useState(false)
  const [deleting, setDeleting] = useState<VehicleType | null>(null)
  const [fallbackVtId, setFallbackVtId] = useState<string>('')

  // Filtered dataset
  const filteredVehicleTypes = useMemo(() => {
    return vehicleTypes.filter(v => {
      if (nameFilter && !v.typeName.toLowerCase().includes(nameFilter.trim().toLowerCase())) return false
      if (statusFilter === 'ACTIVE' && v.isActive === false) return false
      if (statusFilter === 'INACTIVE' && v.isActive !== false) return false
      if (startDate || endDate) {
        if (!v.createdAt) return false
        const vDate = typeof v.createdAt === 'string'
          ? v.createdAt.substring(0, 10)
          : new Date(v.createdAt).toISOString().substring(0, 10)
        if (startDate && vDate < startDate) return false
        if (endDate && vDate > endDate) return false
      }
      return true
    })
  }, [vehicleTypes, nameFilter, statusFilter, startDate, endDate])

  const { sortedItems: sortedVehicleTypes, sortKey, sortDir, handleSort, resetSort } = useTableSort(filteredVehicleTypes, 'createdAt', 'desc')

  const hasActiveFilters = Boolean(
    nameFilter ||
    statusFilter !== 'ALL' ||
    startDate ||
    endDate ||
    sortKey !== 'createdAt' ||
    sortDir !== 'desc'
  )

  const resetFilters = () => {
    setNameFilter('')
    setStatusFilter('ALL')
    setStartDate('')
    setEndDate('')
    resetSort('createdAt', 'desc')
  }

  /* ── Create / Edit ─────────────────────────────── */
  async function submit(e: FormEvent) {
    e.preventDefault()
    const values = Object.fromEntries(new FormData(e.currentTarget as HTMLFormElement).entries()) as any
    try {
      if (editing?.vehicleTypeId) {
        values.vehicleTypeId = editing.vehicleTypeId
        await requestJson(ENDPOINTS.facility.vehicleTypeById(editing.vehicleTypeId), {
          method: 'PUT',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: new URLSearchParams(values),
        })
        showAlert('Vehicle type updated successfully', 'success')
      } else {
        await requestJson(ENDPOINTS.facility.vehicleTypes, {
          method: 'POST',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: new URLSearchParams(values),
        })
        showAlert('Vehicle type created successfully', 'success')
      }
      setModalOpen(false)
      setEditing(null)
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : 'Failed to save vehicle type', 'danger')
    }
  }

  /* ── Toggle Status (Deactivate / Activate) ──────── */
  async function handleToggleStatus(v: VehicleType, nextActive: boolean) {
    const actionLabel = nextActive ? 'reactivate' : 'deactivate'
    if (!confirm(`Are you sure you want to ${actionLabel} '${v.typeName}'?`)) return
    try {
      await requestJson(ENDPOINTS.facility.vehicleTypeById(v.vehicleTypeId), {
        method: 'PUT',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams({
          vehicleTypeId: String(v.vehicleTypeId),
          typeName: v.typeName,
          firstHourPrice: String(v.firstHourPrice ?? 0),
          nextHourPrice: String(v.nextHourPrice ?? 0),
          maxDailyPrice: String(v.maxDailyPrice ?? 0),
          description: v.description || '',
          isActive: String(nextActive),
        }),
      })
      showAlert(`Vehicle type ${nextActive ? 'reactivated' : 'deactivated'} successfully`, 'success')
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : `Failed to ${actionLabel} vehicle type`, 'danger')
    }
  }

  /* ── Delete / Purge Flow ───────────────────────── */
  function handleOpenDelete(v: VehicleType) {
    setDeleting(v)
    setFallbackVtId('')
    setDeleteModalOpen(true)
  }

  async function handleExecuteDelete() {
    if (!deleting?.vehicleTypeId) return
    try {
      const params = new URLSearchParams({ vehicleTypeId: String(deleting.vehicleTypeId) })
      if (fallbackVtId) params.append('fallbackVehicleTypeId', fallbackVtId)

      await requestJson(ENDPOINTS.facility.vehicleTypeById(deleting.vehicleTypeId), {
        method: 'DELETE',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: params,
      })
      showAlert(`Vehicle type '${deleting.typeName}' removed successfully`, 'success')
      setDeleteModalOpen(false)
      setDeleting(null)
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : 'Failed to remove vehicle type', 'danger')
    }
  }

  function openEdit(v: VehicleType) {
    setEditing(v)
    setModalOpen(true)
  }

  function openCreate() {
    setEditing(null)
    setModalOpen(true)
  }

  return (
    <div className="card shadow-sm border-0 mb-4">
      <div className="card-header bg-white py-3 d-flex justify-content-between align-items-center">
        <h5 className="mb-0 fw-bold">
          <i className="bi bi-car-front me-2 text-primary"></i>Vehicle Types & Pricing ({vehicleTypes.length})
        </h5>
        <button className="btn btn-primary btn-sm fw-semibold" onClick={openCreate}>
          <i className="bi bi-plus-lg me-1"></i>Add Vehicle Type
        </button>
      </div>

      {/* ── Filters (Single Row) ─────────────────── */}
      <div className="bg-light p-3 border-bottom">
        <div
          style={{
            display: 'grid',
            gridTemplateColumns: 'minmax(180px, 1.5fr) minmax(130px, 1fr) minmax(280px, 2fr) auto',
            gap: '8px',
            alignItems: 'end',
          }}
        >
          <div>
            <label className="text-muted small fw-bold mb-1 d-block" style={{ fontSize: '0.7rem', letterSpacing: '0.5px' }}>
              TYPE NAME
            </label>
            <input
              type="text"
              className="form-control form-control-sm"
              placeholder="Search type name..."
              value={nameFilter}
              onChange={e => setNameFilter(e.target.value)}
              style={{ fontSize: '0.8rem' }}
            />
          </div>
          <div>
            <label className="text-muted small fw-bold mb-1 d-block" style={{ fontSize: '0.7rem', letterSpacing: '0.5px' }}>
              STATUS
            </label>
            <select
              className="form-select form-select-sm"
              value={statusFilter}
              onChange={e => setStatusFilter(e.target.value as 'ALL' | 'ACTIVE' | 'INACTIVE')}
              style={{ fontSize: '0.8rem' }}
            >
              <option value="ALL">All Statuses</option>
              <option value="ACTIVE">Active Only</option>
              <option value="INACTIVE">Inactive Only</option>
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
                title="Vehicle type creation start date"
              />
              <span className="text-muted small fw-bold px-1" style={{ fontSize: '0.75rem' }}>→</span>
              <input
                type="date"
                className="form-control form-control-sm"
                value={endDate}
                onChange={e => setEndDate(e.target.value)}
                style={{ fontSize: '0.8rem' }}
                title="Vehicle type creation end date"
              />
            </div>
          </div>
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
        <DataTable
          columns={vtColumns(openEdit, handleToggleStatus, handleOpenDelete)}
          data={sortedVehicleTypes}
          loading={loading}
          currentSortKey={sortKey}
          currentSortDir={sortDir}
          onSort={handleSort}
          keyExtractor={r => r.vehicleTypeId ?? Math.random()}
          emptyMessage="No vehicle types match the current filters."
        />
      </div>

      {/* ── Create / Edit Modal ─────────────────── */}
      {modalOpen && (
        <Modal onClose={() => setModalOpen(false)}>
          <form onSubmit={submit}>
            <ModalHeader close={() => setModalOpen(false)} title={editing ? 'Edit Vehicle Type' : 'Create Vehicle Type'} />
            <div className="p-3">
              <div className="mb-3">
                <label className="form-label fw-bold">Type Name *</label>
                <input name="typeName" defaultValue={editing?.typeName ?? ''} required className="form-control" placeholder="e.g. Motorbike, Sedan, SUV" />
              </div>

              {editing && (
                <div className="mb-3">
                  <label className="form-label fw-bold">Status</label>
                  <select name="isActive" className="form-select" defaultValue={editing.isActive !== false ? 'true' : 'false'}>
                    <option value="true">Active (Enabled for booking)</option>
                    <option value="false">Inactive (Disabled)</option>
                  </select>
                </div>
              )}

              <hr />
              <small className="text-muted d-block mb-2">
                Base pricing — stored on the single active pricing rule for this vehicle type.
              </small>
              <div className="mb-3">
                <label className="form-label fw-bold">First Hour Price (VND) *</label>
                <input type="number" name="firstHourPrice" defaultValue={editing?.firstHourPrice ?? ''} placeholder="e.g. 15000" required className="form-control" min="0" step="500" />
              </div>
              <div className="mb-3">
                <label className="form-label fw-bold">Next Hour Price (VND) *</label>
                <input type="number" name="nextHourPrice" defaultValue={editing?.nextHourPrice ?? ''} placeholder="e.g. 14000" required className="form-control" min="0" step="500" />
              </div>
              <div className="mb-3">
                <label className="form-label fw-bold">Max Daily Price (VND) *</label>
                <input type="number" name="maxDailyPrice" defaultValue={editing?.maxDailyPrice ?? ''} placeholder="e.g. 50000" required className="form-control" min="0" step="1000" />
              </div>
              <div className="mb-3">
                <label className="form-label fw-bold">Description</label>
                <textarea name="description" defaultValue={editing?.description ?? ''} className="form-control" rows={2} />
              </div>
            </div>
            <ModalFooter busy={false} close={() => setModalOpen(false)} label={editing ? 'Save Changes' : 'Create Vehicle Type'} />
          </form>
        </Modal>
      )}

      {/* ── Safe Delete Modal ────────────────────── */}
      {deleteModalOpen && deleting && (
        <Modal onClose={() => setDeleteModalOpen(false)}>
          <form
            onSubmit={e => {
              e.preventDefault()
              void handleExecuteDelete()
            }}
          >
            <ModalHeader close={() => setDeleteModalOpen(false)} title={`Remove Vehicle Type: ${deleting.typeName}`} />
            <div className="p-3">
              <div className="alert alert-warning small">
                <i className="bi bi-exclamation-triangle me-2"></i>
                If this vehicle type is assigned to existing zones or pricing rules, select a{' '}
                <strong>Fallback Vehicle Type</strong> below to safely re-assign them.
              </div>

              <div className="mb-3">
                <label className="form-label fw-bold">Fallback Vehicle Type for Re-assignment</label>
                <select className="form-select" value={fallbackVtId} onChange={e => setFallbackVtId(e.target.value)}>
                  <option value="">-- None (Soft-deactivate only) --</option>
                  {vehicleTypes
                    .filter(v => v.vehicleTypeId !== deleting.vehicleTypeId && v.isActive !== false)
                    .map(v => (
                      <option key={v.vehicleTypeId} value={v.vehicleTypeId}>{v.typeName}</option>
                    ))}
                </select>
              </div>
            </div>
            <ModalFooter busy={false} close={() => setDeleteModalOpen(false)} label="Confirm Safe Removal" />
          </form>
        </Modal>
      )}
    </div>
  )
}
