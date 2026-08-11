import { useState } from 'react'
import { requestJson } from '../adminApi'
import { ModalFooter, ModalHeader } from '../adminShared'
import DataTable from '../../../components/DataTable'
import type { Building } from './types'
import { BASE } from './types'

interface Props {
  buildings: Building[]
  loading: boolean
  onRefresh: () => Promise<void>
  showAlert: (message: string, type?: 'danger' | 'success') => void
}

/**
 * BuildingTab Component — Provides CRUD administration for top-level Building entities.
 * Allows administrators to view, create, update, and deactivate parking building structures.
 */
export default function BuildingTab({ buildings, loading, onRefresh, showAlert }: Props) {
  const [modalOpen, setModalOpen] = useState(false)
  const [editing, setEditing] = useState<Building | null>(null)
  const [busy, setBusy] = useState(false)

  const openCreate = () => {
    setEditing(null)
    setModalOpen(true)
  }

  const openEdit = (b: Building) => {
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
      status: String(formData.get('status') || 'ACTIVE'),
    }

    try {
      if (editing?.buildingId) {
        await requestJson(`${BASE}/buildings`, {
          method: 'PUT',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: new URLSearchParams(payload).toString(),
        })
        showAlert('Building updated successfully', 'success')
      } else {
        await requestJson(`${BASE}/buildings`, {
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
   * Removes or deactivates a building. Hard deletion is prevented if floors are attached.
   */
  const handleDelete = async (id?: number) => {
    if (!id || !window.confirm('Are you sure you want to delete this building? Ensure no floors are assigned to it first.')) return
    try {
      await requestJson(`${BASE}/buildings`, {
        method: 'DELETE',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams({ buildingId: String(id) }).toString(),
      })
      showAlert('Building deleted successfully', 'success')
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : 'Could not delete building', 'danger')
    }
  }

  const columns = [
    { header: 'ID', render: (b: Building) => b.buildingId },
    { header: 'Code', render: (b: Building) => <span className="badge bg-dark fs-6">{b.code}</span> },
    { header: 'Name', render: (b: Building) => <span className="fw-semibold">{b.name}</span> },
    { header: 'Address', render: (b: Building) => b.address || '-' },
    {
      header: 'Status',
      render: (b: Building) => (
        <span className={`badge ${b.status === 'ACTIVE' ? 'bg-success' : 'bg-secondary'}`}>
          {b.status || 'ACTIVE'}
        </span>
      ),
    },
    {
      header: 'Actions',
      render: (b: Building) => (
        <div className="btn-group btn-group-sm">
          <button className="btn btn-outline-primary" onClick={() => openEdit(b)} title="Edit Building">
            <i className="bi bi-pencil me-1"></i>Edit
          </button>
          <button className="btn btn-outline-danger" onClick={() => void handleDelete(b.buildingId)} title="Delete Building">
            <i className="bi bi-trash"></i>
          </button>
        </div>
      ),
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
      <div className="card-body p-0">
        {loading ? (
          <div className="p-4 text-center text-muted">
            <div className="spinner-border spinner-border-sm me-2" role="status"></div>
            Loading buildings...
          </div>
        ) : (
          <DataTable columns={columns} data={buildings} loading={loading} keyExtractor={b => b.buildingId ?? Math.random()} emptyMessage="No parking buildings configured yet." />
        )}
      </div>

      {/* ── Building Create/Edit Modal ─────────────────────────────── */}
      {modalOpen && (
        <div className="modal show d-block tab-modal-backdrop" tabIndex={-1}>
          <div className="modal-dialog modal-dialog-centered">
            <div className="modal-content shadow-lg border-0">
              <form onSubmit={(e) => void handleSubmit(e)}>
                <ModalHeader close={closeModal} title={editing ? 'Edit Building' : 'Create Building'} />
                <div className="modal-body">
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
                  {editing && (
                    <div className="mb-3">
                      <label className="form-label fw-semibold">Operational Status</label>
                      <select name="status" className="form-select" defaultValue={editing.status || 'ACTIVE'}>
                        <option value="ACTIVE">ACTIVE</option>
                        <option value="INACTIVE">INACTIVE</option>
                      </select>
                    </div>
                  )}
                </div>
                <ModalFooter busy={busy} close={closeModal} label={editing ? 'Save Changes' : 'Create Building'} />
              </form>
            </div>
          </div>
        </div>
      )}
    </div>
  )
}
