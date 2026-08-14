import { useState, type FormEvent } from 'react'
import { requestJson } from '../adminApi'
import { Modal, ModalHeader, ModalFooter } from '../adminShared'
import DataTable from '../../../components/DataTable'
import { BASE } from './types'
import type { VehicleType } from './types'

interface Props {
  vehicleTypes: VehicleType[]
  loading: boolean
  onRefresh: () => Promise<void>
  showAlert: (message: string, type?: 'danger' | 'success') => void
}

/* ── Column Definitions ──────────────────────────────────────────── */

function vtColumns(openEdit: (v: VehicleType) => void, onRemove: (v: VehicleType) => void) {
  return [
    { header: 'ID', render: (r: VehicleType) => <span className="text-muted small fw-bold">#{r.vehicleTypeId}</span> },
    { header: 'Type Name', render: (r: VehicleType) => <span className="fw-semibold small">{r.typeName}</span> },
    { header: '1st Hour (VND)', render: (r: VehicleType) => <span className="small">{(r.firstHourPrice ?? r.pricePerHour ?? 0).toLocaleString()}</span> },
    { header: 'Next Hour (VND)', render: (r: VehicleType) => <span className="small">{(r.nextHourPrice ?? r.pricePerHour ?? 0).toLocaleString()}</span> },
    { header: 'Max/Day (VND)', render: (r: VehicleType) => <span className="small">{(r.maxDailyPrice ?? r.pricePerDay ?? 0).toLocaleString()}</span> },
    { header: 'Description', render: (r: VehicleType) => <span className="small text-muted">{r.description || '-'}</span> },
    {
      header: 'Status',
      render: (r: VehicleType) => (
        <span className={`badge ${r.isActive !== false ? 'bg-success' : 'bg-secondary'}`} style={{ fontSize: '0.75rem' }}>
          {r.isActive !== false ? 'Active' : 'Inactive'}
        </span>
      ),
    },
    {
      header: 'Actions',
      render: (r: VehicleType) => (
        <div className="btn-group btn-group-sm" role="group">
          <button
            className="btn btn-outline-secondary btn-xs py-1 px-2 me-1"
            style={{ fontSize: '0.75rem' }}
            onClick={() => openEdit(r)}
          >
            <i className="bi bi-pencil me-1"></i>Edit
          </button>
          <button
            className="btn btn-outline-danger btn-xs py-1 px-2"
            style={{ fontSize: '0.75rem' }}
            onClick={() => onRemove(r)}
          >
            <i className="bi bi-trash me-1"></i>Remove
          </button>
        </div>
      ),
    },
  ]
}

/* ── Main Tab Component ──────────────────────────────────────────── */

export default function VehicleTypeTab({ vehicleTypes, loading, onRefresh, showAlert }: Props) {
  const [modalOpen, setModalOpen] = useState(false)
  const [editing, setEditing] = useState<VehicleType | null>(null)

  // Safe delete state
  const [deleteModalOpen, setDeleteModalOpen] = useState(false)
  const [deleting, setDeleting] = useState<VehicleType | null>(null)
  const [fallbackVtId, setFallbackVtId] = useState<string>('')

  /* ── Create / Edit ─────────────────────────────── */
  async function submit(e: FormEvent) {
    e.preventDefault()
    const values = Object.fromEntries(new FormData(e.currentTarget as HTMLFormElement).entries()) as any
    try {
      if (editing?.vehicleTypeId) {
        values.vehicleTypeId = editing.vehicleTypeId
        await requestJson(`${BASE}/vehicle-types`, {
          method: 'PUT',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: new URLSearchParams(values),
        })
        showAlert('Vehicle type updated successfully')
      } else {
        await requestJson(`${BASE}/vehicle-types`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: new URLSearchParams(values),
        })
        showAlert('Vehicle type created successfully')
      }
      setModalOpen(false)
      setEditing(null)
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : 'Failed to save vehicle type', 'danger')
    }
  }

  function openEdit(vt: VehicleType) {
    setEditing(vt)
    setModalOpen(true)
  }

  function openCreate() {
    setEditing(null)
    setModalOpen(true)
  }

  /* ── Safe Delete ───────────────────────────────── */
  function handleOpenDelete(vt: VehicleType) {
    const activeCount = vehicleTypes.filter(v => v.isActive !== false).length
    if (activeCount <= 1 && vt.isActive !== false) {
      showAlert('Cannot remove vehicle type. At least one active vehicle type must remain in the system.', 'danger')
      return
    }
    setDeleting(vt)
    const firstAlt = vehicleTypes.find(v => v.vehicleTypeId !== vt.vehicleTypeId)
    setFallbackVtId(firstAlt ? String(firstAlt.vehicleTypeId) : '')
    setDeleteModalOpen(true)
  }

  async function confirmDelete() {
    if (!deleting?.vehicleTypeId) return
    try {
      const params = new URLSearchParams()
      params.append('vehicleTypeId', String(deleting.vehicleTypeId))
      if (fallbackVtId) params.append('fallbackVehicleTypeId', fallbackVtId)

      await requestJson(`${BASE}/vehicle-types`, {
        method: 'DELETE',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: params,
      })
      showAlert('Vehicle type removed or set to inactive safely')
      setDeleteModalOpen(false)
      setDeleting(null)
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : 'Failed to remove vehicle type', 'danger')
    }
  }

  return (
    <div className="card shadow-sm border-0">
      <div className="card-header bg-white py-3 d-flex justify-content-between align-items-center">
        <h6 className="mb-0 fw-bold">
          <i className="bi bi-truck me-2"></i>Vehicle Types Configuration ({vehicleTypes.length})
        </h6>
        <button className="btn btn-sm btn-primary" onClick={openCreate}>
          <i className="bi bi-plus-lg me-1"></i>Add Vehicle Type
        </button>
      </div>
      <div className="card-body p-0">
        <DataTable
          columns={vtColumns(openEdit, handleOpenDelete)}
          data={vehicleTypes}
          loading={loading}
          keyExtractor={r => r.vehicleTypeId ?? Math.random()}
          emptyMessage="No vehicle types configured"
        />
      </div>

      {/* ── Create / Edit Modal ─────────────────── */}
      {modalOpen && (
        <Modal onClose={() => setModalOpen(false)}>
          <form onSubmit={submit}>
            <ModalHeader close={() => setModalOpen(false)} title={editing ? 'Edit Vehicle Type' : 'Create Vehicle Type'} />
            <div className="p-3">
              <div className="mb-3">
                <label className="form-label">Type Name</label>
                <input name="typeName" defaultValue={editing?.typeName ?? ''} required className="form-control" placeholder="e.g. Motorbike, Car, SUV" />
              </div>
              <hr />
              <small className="text-muted">
                Base pricing — applied to all 3 day-type rules (Weekday daytime, Weekday overnight, Weekend). Refine each in
                System Config → Pricing Rules.
              </small>
              <div className="mb-3">
                <label className="form-label">First Hour Price (VND)</label>
                <input type="number" name="firstHourPrice" defaultValue={editing?.firstHourPrice ?? editing?.pricePerHour ?? 5000} required className="form-control" min="0" step="500" />
              </div>
              <div className="mb-3">
                <label className="form-label">Next Hour Price (VND)</label>
                <input type="number" name="nextHourPrice" defaultValue={editing?.nextHourPrice ?? editing?.pricePerHour ?? 3000} required className="form-control" min="0" step="500" />
              </div>
              <div className="mb-3">
                <label className="form-label">Max Daily Price (VND)</label>
                <input type="number" name="maxDailyPrice" defaultValue={editing?.maxDailyPrice ?? editing?.pricePerDay ?? 50000} required className="form-control" min="0" step="1000" />
              </div>
              <div className="mb-3">
                <label className="form-label">Description</label>
                <textarea name="description" defaultValue={editing?.description ?? ''} className="form-control" />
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
              void confirmDelete()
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
