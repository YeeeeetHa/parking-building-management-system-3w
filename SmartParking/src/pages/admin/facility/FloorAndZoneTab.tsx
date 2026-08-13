import { useState, type FormEvent } from 'react'
import { requestJson } from '../adminApi'
import { Modal, ModalHeader, ModalFooter } from '../adminShared'
import DataTable from '../../../components/DataTable'
import { BASE, MAP_LAYOUT_OPTIONS } from './types'
import { resolveEffectiveLayout } from './facilityHelpers'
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
        await requestJson(`${BASE}/floors`, {
          method: 'PUT',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: new URLSearchParams(values),
        })
        showAlert('Floor updated successfully')
      } else {
        await requestJson(`${BASE}/floors`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: new URLSearchParams(values),
        })
        showAlert('Floor created successfully')
      }
      setModalOpen(false)
      setEditing(null)
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : 'Failed to save floor', 'danger')
    }
  }

  async function toggleActive(f: Floor) {
    const nextState = !(f.isActive ?? true)
    try {
      await requestJson(`${BASE}/floors`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams({
          floorId: String(f.floorId),
          isActive: String(nextState),
        }),
      })
      showAlert(`Floor '${f.floorCode}' ${nextState ? 'enabled' : 'disabled'} successfully`)
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : 'Failed to change floor status', 'danger')
    }
  }

  async function remove(id?: number) {
    if (!id) return
    if (!confirm('Delete this floor?')) return
    try {
      await requestJson(`${BASE}/floors?floorId=${id}`, { method: 'DELETE' })
      showAlert('Floor deleted successfully')
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : 'Failed to delete floor', 'danger')
    }
  }

  return { modalOpen, editing, openCreate: () => { setEditing(null); setModalOpen(true) }, openEdit: (f: Floor) => { setEditing(f); setModalOpen(true) }, close: () => setModalOpen(false), submit, toggleActive, remove }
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
        values.areaId = editing.areaId
        await requestJson(`${BASE}/areas`, {
          method: 'PUT',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: new URLSearchParams(values),
        })
        showAlert('Zone updated successfully')
      } else {
        await requestJson(`${BASE}/areas`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: new URLSearchParams(values),
        })
        showAlert('Zone created successfully')
      }
      setModalOpen(false)
      setEditing(null)
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : 'Failed to save zone', 'danger')
    }
  }

  async function toggleActive(a: Area) {
    const nextState = !(a.isActive ?? true)
    try {
      await requestJson(`${BASE}/areas`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams({
          areaId: String(a.areaId),
          isActive: String(nextState),
        }),
      })
      showAlert(`Zone '${a.areaCode}' ${nextState ? 'enabled' : 'disabled'} successfully`)
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : 'Failed to change zone status', 'danger')
    }
  }

  async function remove(id?: number) {
    if (!id) return
    if (!confirm('Delete this area?')) return
    try {
      await requestJson(`${BASE}/areas?areaId=${id}`, { method: 'DELETE' })
      showAlert('Zone deleted successfully')
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : 'Failed to delete zone', 'danger')
    }
  }

  return { modalOpen, editing, openCreate: () => { setEditing(null); setModalOpen(true) }, openEdit: (a: Area) => { setEditing(a); setModalOpen(true) }, close: () => setModalOpen(false), submit, toggleActive, remove }
}

/* ── Column Definitions ──────────────────────────────────────────── */

function floorColumns(
  openEdit: (f: Floor) => void,
  toggleActive: (f: Floor) => void,
  remove: (id?: number) => void,
  buildings?: Building[],
) {
  return [
    { header: 'ID', render: (r: Floor) => r.floorId },
    { header: 'Code', render: (r: Floor) => <span className="badge bg-secondary">{r.floorCode}</span> },
    { header: 'Building', render: (r: Floor) => r.buildingName || buildings?.find(b => b.buildingId === r.buildingId)?.name || '-' },
    { header: 'Name', render: (r: Floor) => r.name || '-' },
    { header: 'Description', render: (r: Floor) => r.description || '-' },
    {
      header: 'Status',
      render: (r: Floor) => (
        <span className={`badge ${r.isActive ?? true ? 'bg-success' : 'bg-danger'}`}>
          {r.isActive ?? true ? 'Active' : 'Disabled'}
        </span>
      ),
    },
    {
      header: 'Actions',
      render: (r: Floor) => (
        <div>
          <button
            className={`btn btn-sm ${r.isActive ?? true ? 'btn-outline-warning' : 'btn-outline-success'} me-2`}
            onClick={() => void toggleActive(r)}
            title={r.isActive ?? true ? 'Inactivate floor' : 'Activate floor'}
          >
            <i className={`bi ${r.isActive ?? true ? 'bi-pause-circle' : 'bi-play-circle'} me-1`}></i>
            {r.isActive ?? true ? 'Disable' : 'Enable'}
          </button>
          <button className="btn btn-sm btn-outline-secondary me-2" onClick={() => openEdit(r)}>
            <i className="bi bi-pencil me-1"></i>Edit
          </button>
          <button className="btn btn-sm btn-outline-danger" onClick={() => void remove(r.floorId)}>
            <i className="bi bi-trash me-1"></i>Delete
          </button>
        </div>
      ),
    },
  ]
}

function areaColumns(
  floors: Floor[],
  vehicleTypes: VehicleType[],
  openEdit: (a: Area) => void,
  toggleActive: (a: Area) => void,
  remove: (id?: number) => void,
) {
  return [
    { header: 'ID', render: (r: Area) => r.areaId },
    { header: 'Zone Code', render: (r: Area) => <span className="badge bg-info text-dark">{r.areaCode}</span> },
    { header: 'Floor', render: (r: Area) => floors.find(f => f.floorId === r.floorId)?.floorCode || '-' },
    {
      header: 'Vehicle Type',
      render: (r: Area) => {
        if (r.vehicleTypeId == null) {
          return <span className="badge bg-secondary"><i className="bi bi-shuffle me-1"></i>Hybrid / Multi-Vehicle</span>
        }
        const vt = vehicleTypes.find(v => v.vehicleTypeId === r.vehicleTypeId)
        return vt ? <span className="fw-semibold text-primary">{vt.typeName}</span> : <span className="badge bg-secondary">Hybrid / Multi-Vehicle</span>
      },
    },
    {
      header: 'Map Layout',
      render: (r: Area) => {
        const layoutVal = resolveEffectiveLayout(r)
        const layoutObj = MAP_LAYOUT_OPTIONS.find(l => l.value === layoutVal) || MAP_LAYOUT_OPTIONS[1]
        return <span className={`badge ${layoutObj.badgeBg}`}>{layoutObj.label}</span>
      },
    },
    { header: 'Description', render: (r: Area) => r.description || '-' },
    {
      header: 'Status',
      render: (r: Area) => (
        <span className={`badge ${r.isActive ?? true ? 'bg-success' : 'bg-danger'}`}>
          {r.isActive ?? true ? 'Active' : 'Disabled'}
        </span>
      ),
    },
    {
      header: 'Actions',
      render: (r: Area) => (
        <div>
          <button
            className={`btn btn-sm ${r.isActive ?? true ? 'btn-outline-warning' : 'btn-outline-success'} me-2`}
            onClick={() => void toggleActive(r)}
            title={r.isActive ?? true ? 'Inactivate zone' : 'Activate zone'}
          >
            <i className={`bi ${r.isActive ?? true ? 'bi-pause-circle' : 'bi-play-circle'} me-1`}></i>
            {r.isActive ?? true ? 'Disable' : 'Enable'}
          </button>
          <button className="btn btn-sm btn-outline-secondary me-2" onClick={() => openEdit(r)}>
            <i className="bi bi-pencil me-1"></i>Edit
          </button>
          <button className="btn btn-sm btn-outline-danger" onClick={() => void remove(r.areaId)}>
            <i className="bi bi-trash me-1"></i>Delete
          </button>
        </div>
      ),
    },
  ]
}

/* ── Main Tab Component ──────────────────────────────────────────── */

export default function FloorAndZoneTab({ buildings, floors, areas, vehicleTypes, loading, onRefresh, showAlert }: Props) {
  const floorCrud = useFloorCrud(onRefresh, showAlert)
  const areaCrud = useAreaCrud(onRefresh, showAlert)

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
          <div className="card-body p-0" style={{ maxHeight: '450px', overflowY: 'auto' }}>
            <DataTable
              columns={floorColumns(floorCrud.openEdit, floorCrud.toggleActive, floorCrud.remove, buildings)}
              data={floors}
              loading={loading}
              keyExtractor={r => r.floorId ?? Math.random()}
              emptyMessage="No floors configured"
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
          <div className="card-body p-0" style={{ maxHeight: '450px', overflowY: 'auto' }}>
            <DataTable
              columns={areaColumns(floors, vehicleTypes, areaCrud.openEdit, areaCrud.toggleActive, areaCrud.remove)}
              data={areas}
              loading={loading}
              keyExtractor={r => r.areaId ?? Math.random()}
              emptyMessage="No areas configured"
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
                <label className="form-label fw-bold">Parent Building</label>
                <select name="buildingId" defaultValue={floorCrud.editing?.buildingId ?? ''} className="form-select">
                  <option value="">-- select building --</option>
                  {buildings?.map(b => (
                    <option key={b.buildingId} value={b.buildingId}>{b.code} ({b.name})</option>
                  ))}
                </select>
              </div>
              <div className="mb-3">
                <label className="form-label">Floor Code</label>
                <input name="floorCode" defaultValue={floorCrud.editing?.floorCode ?? ''} required className="form-control" />
              </div>
              <div className="mb-3">
                <label className="form-label">Floor Name</label>
                <input name="name" defaultValue={floorCrud.editing?.name ?? ''} className="form-control" />
              </div>
              {floorCrud.editing && (
                <div className="mb-3">
                  <label className="form-label fw-bold">Status</label>
                  <select name="isActive" defaultValue={String(floorCrud.editing.isActive ?? true)} className="form-select">
                    <option value="true">Active</option>
                    <option value="false">Disabled / Inactive</option>
                  </select>
                </div>
              )}
              <div className="mb-3">
                <label className="form-label">Description</label>
                <textarea name="description" defaultValue={floorCrud.editing?.description ?? ''} className="form-control" />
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
            <ModalHeader close={areaCrud.close} title={areaCrud.editing ? 'Edit Zone / Area' : 'Create Zone / Area'} />
            <div className="p-3">
              <div className="mb-3">
                <label className="form-label">Zone Code</label>
                <input name="areaCode" defaultValue={areaCrud.editing?.areaCode ?? ''} required className="form-control" placeholder="e.g. Zone A, Zone B" />
              </div>
              <div className="mb-3">
                <label className="form-label">Assigned Floor</label>
                <select name="floorId" defaultValue={areaCrud.editing?.floorId ?? ''} className="form-select">
                  <option value="">-- select floor --</option>
                  {floors.map(f => (
                    <option key={f.floorId} value={f.floorId}>{f.floorCode} ({f.name || 'Floor'})</option>
                  ))}
                </select>
              </div>

              <div className="mb-3">
                <label className="form-label fw-bold">Designated Vehicle Type</label>
                <select name="vehicleTypeId" defaultValue={areaCrud.editing?.vehicleTypeId ?? ''} className="form-select">
                  <option value="">Hybrid / Multi-Vehicle</option>
                  {vehicleTypes.map(v => (
                    <option key={v.vehicleTypeId} value={v.vehicleTypeId}>{v.typeName}</option>
                  ))}
                </select>
                <div className="form-text text-muted small mt-1">
                  Select a specific vehicle type for a dedicated zone, or choose 'Hybrid / Multi-Vehicle' to allow slots of multiple vehicle classifications inside the same zone.
                </div>
              </div>

              <div className="mb-3">
                <label className="form-label fw-bold">Map Grid Layout</label>
                <select name="mapLayout" defaultValue={areaCrud.editing?.mapLayout ?? 'STANDARD_CAR'} className="form-select">
                  {MAP_LAYOUT_OPTIONS.map(opt => (
                    <option key={opt.value} value={opt.value}>{opt.label}</option>
                  ))}
                </select>
                <div className="form-text">Controls the visual spacing and grid dimensions when rendering this zone map.</div>
              </div>

              {areaCrud.editing && (
                <div className="mb-3">
                  <label className="form-label fw-bold">Status</label>
                  <select name="isActive" defaultValue={String(areaCrud.editing.isActive ?? true)} className="form-select">
                    <option value="true">Active</option>
                    <option value="false">Disabled / Inactive</option>
                  </select>
                </div>
              )}

              <div className="mb-3">
                <label className="form-label">Description</label>
                <textarea name="description" defaultValue={areaCrud.editing?.description ?? ''} className="form-control" />
              </div>
            </div>
            <ModalFooter busy={false} close={areaCrud.close} label={areaCrud.editing ? 'Save Changes' : 'Create Zone'} />
          </form>
        </Modal>
      )}
    </div>
  )
}
