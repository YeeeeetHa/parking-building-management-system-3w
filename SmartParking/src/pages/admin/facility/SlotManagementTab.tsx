import { useState, type FormEvent, type ReactNode } from 'react'
import { requestJson } from '../adminApi'
import { Modal, ModalHeader, ModalFooter } from '../adminShared'
import { BASE, MAP_LAYOUT_OPTIONS } from './types'
import { resolveEffectiveLayout } from './facilityHelpers'
import { useSlotSelection } from './useSlotSelection'
import type { Floor, Area, Slot, VehicleType } from './types'

interface Props {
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
}

/* ── Slot CRUD helpers ───────────────────────────────────────────── */

function useSlotCrud(onRefresh: () => Promise<void>, showAlert: Props['showAlert']): SlotCrud {
  const [modalOpen, setModalOpen] = useState(false)
  const [editing, setEditing] = useState<Slot | null>(null)

  async function submit(e: FormEvent) {
    e.preventDefault()
    const values = Object.fromEntries(new FormData(e.currentTarget as HTMLFormElement).entries()) as any
    try {
      if (editing?.slotId) {
        values.slotId = editing.slotId
        await requestJson(`${BASE}/slots`, {
          method: 'PUT',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: new URLSearchParams(values),
        })
        showAlert('Slot updated successfully')
      } else {
        await requestJson(`${BASE}/slots`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: new URLSearchParams(values),
        })
        showAlert('Slot created successfully')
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
      showAlert('Slot deleted successfully')
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : 'Failed to delete slot', 'danger')
    }
  }

  return {
    modalOpen, editing,
    openCreate: () => { setEditing(null); setModalOpen(true) },
    openEdit: (s: Slot) => { setEditing(s); setModalOpen(true) },
    close: () => setModalOpen(false),
    submit, remove,
  }
}

/* ── Slot Type Dropdown Options ──────────────────────────────────── */

function slotTypeOptions(vehicleTypes: VehicleType[]): ReactNode {
  if (vehicleTypes.length > 0) {
    return vehicleTypes.map(v => (
      <option key={v.vehicleTypeId} value={v.typeName}>{v.typeName}</option>
    ))
  }
  return [
    <option key="motorbike" value="Motorbike">Motorbike</option>,
    <option key="sedan" value="Sedan">Sedan</option>,
    <option key="suv" value="SUV">SUV</option>,
  ]
}

function defaultSlotType(vehicleTypes: VehicleType[]): string {
  return vehicleTypes[0]?.typeName || 'Motorbike'
}

/* ── Main Tab Component ──────────────────────────────────────────── */

export default function SlotManagementTab({ floors, areas, slots, vehicleTypes, onRefresh, showAlert }: Props) {
  const sel = useSlotSelection(areas, slots, onRefresh, showAlert)
  const slotCrud = useSlotCrud(onRefresh, showAlert)
  const concreteVehicleTypes = vehicleTypes.filter(
    v => !v.typeName.toLowerCase().includes('hybrid') && !v.typeName.toLowerCase().includes('multi-vehicle')
  )

  // Bulk Addition state (kept here as it's specific to this tab)
  const [bulkAddModalOpen, setBulkAddModalOpen] = useState(false)

  async function submitBulkAddition(e: FormEvent) {
    e.preventDefault()
    const values = Object.fromEntries(new FormData(e.currentTarget as HTMLFormElement).entries()) as any
    try {
      const res = await requestJson<{ success: boolean; createdCount: number; startCode: string; endCode: string }>(
        `${BASE}/slots/bulk-create`,
        {
          method: 'POST',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: new URLSearchParams(values),
        },
      )
      showAlert(`Bulk Addition complete: ${res.createdCount} slots created (${res.startCode} to ${res.endCode}).`)
      setBulkAddModalOpen(false)
      await onRefresh()
    } catch (err) {
      showAlert(err instanceof Error ? err.message : 'Bulk Addition failed', 'danger')
    }
  }

  return (
    <div>
      {/* ── Action Header & Filtering ─────────────── */}
      <div className="card shadow-sm border-0 mb-3">
        <div className="card-body d-flex flex-wrap align-items-center justify-content-between gap-3 py-2">
          <div className="d-flex align-items-center gap-3">
            <label className="fw-semibold text-muted small mb-0">Filter by Zone:</label>
            <select
              className="form-select form-select-sm"
              style={{ width: '200px' }}
              value={sel.selectedZoneFilter}
              onChange={e => sel.setSelectedZoneFilter(e.target.value === 'ALL' ? 'ALL' : Number(e.target.value))}
            >
              <option value="ALL">All Zones ({slots.length} slots)</option>
              {areas.map(a => (
                <option key={a.areaId} value={a.areaId}>{a.areaCode}</option>
              ))}
            </select>
          </div>

          <div className="d-flex align-items-center gap-2">
            <button className="btn btn-sm btn-outline-primary fw-semibold" onClick={() => setBulkAddModalOpen(true)}>
              <i className="bi bi-plus-square-stack me-1"></i>Bulk Addition
            </button>
            <button className="btn btn-sm btn-primary" onClick={slotCrud.openCreate}>
              <i className="bi bi-plus-lg me-1"></i>Add Single Slot
            </button>
          </div>
        </div>
      </div>

      {/* ── Sticky Multi-Select Toolbar ────────────── */}
      {sel.selectedSlotIds.size > 0 && (
        <div className="alert alert-primary d-flex align-items-center justify-content-between shadow-sm py-2 px-3 mb-3">
          <div className="d-flex align-items-center gap-2">
            <span className="badge bg-primary fs-6">{sel.selectedSlotIds.size}</span>
            <span className="fw-bold">slots selected</span>
          </div>
          <div className="d-flex flex-wrap gap-2">
            <button className="btn btn-sm btn-success" onClick={() => void sel.executeBatchAction('enable')}>
              <i className="bi bi-check-circle me-1"></i>Bulk Enable
            </button>
            <button className="btn btn-sm btn-warning text-dark" onClick={() => void sel.executeBatchAction('disable')}>
              <i className="bi bi-slash-circle me-1"></i>Bulk Disable
            </button>
            <button className="btn btn-sm btn-outline-secondary" onClick={() => { sel.setBulkActionType('reassign-area'); sel.setBulkModalOpen(true) }}>
              <i className="bi bi-arrow-right-left me-1"></i>Change Zone
            </button>
            <button className="btn btn-sm btn-outline-secondary" onClick={() => { sel.setBulkActionType('change-type'); sel.setBulkModalOpen(true) }}>
              <i className="bi bi-tag me-1"></i>Change Slot Type
            </button>
            <button className="btn btn-sm btn-danger" onClick={() => void sel.executeBatchAction('delete')}>
              <i className="bi bi-trash me-1"></i>Bulk Delete
            </button>
            <button className="btn btn-sm btn-link text-decoration-none text-secondary" onClick={sel.clearSelection}>
              Clear
            </button>
          </div>
        </div>
      )}

      {/* ── Categorized Slot Groups ─────────────── */}
      <div className="overflow-auto pe-2" style={{ maxHeight: '620px' }}>
        {sel.slotsByArea
          .filter(g => sel.selectedZoneFilter === 'ALL' || (g.area && g.area.areaId === sel.selectedZoneFilter))
          .map(group => {
            const zoneName = group.area ? group.area.areaCode : 'Unassigned Slots'
            const floorCode = group.area ? floors.find(f => f.floorId === group.area?.floorId)?.floorCode : null
            const layoutVal = resolveEffectiveLayout(group.area)
            const layoutObj = MAP_LAYOUT_OPTIONS.find(l => l.value === layoutVal) || MAP_LAYOUT_OPTIONS[1]
            const allZoneSelected =
              group.slots.length > 0 && group.slots.every(s => s.slotId != null && sel.selectedSlotIds.has(s.slotId))

            return (
              <div key={group.area?.areaId ?? 'unassigned'} className="card shadow-sm border-0 mb-4">
                <div className="card-header bg-light py-2 px-3 d-flex justify-content-between align-items-center">
                  <div className="d-flex align-items-center gap-3">
                    <input
                      type="checkbox"
                      className="form-check-input mt-0"
                      checked={allZoneSelected}
                      onChange={() => sel.toggleSelectAllInZone(group.slots)}
                      title="Select all in this zone"
                    />
                    <h6 className="mb-0 fw-bold">
                      <i className="bi bi-bounding-box-circles me-2 text-primary"></i>
                      Zone: {zoneName}
                      {floorCode && <span className="ms-2 text-muted fw-normal small">(Floor: {floorCode})</span>}
                    </h6>
                    <span className={`badge ${layoutObj.badgeBg}`}>{layoutObj.label}</span>
                    <span className="badge bg-secondary">{group.slots.length} slots</span>
                  </div>
                </div>

                <div className="card-body p-3">
                  {group.slots.length === 0 ? (
                    <p className="text-muted small mb-0">No slots created in this zone yet.</p>
                  ) : (
                    <div className="row g-2" style={{ maxHeight: '350px', overflowY: 'auto' }}>
                      {group.slots.map(s => {
                        const isSelected = s.slotId != null && sel.selectedSlotIds.has(s.slotId)
                        const isOccupied = s.status === 'OCCUPIED'
                        const isDisabled = s.isActive === false

                        return (
                          <div key={s.slotId ?? Math.random()} className="col-6 col-sm-4 col-md-3 col-lg-2">
                            <div
                              className={`card h-100 p-2 border transition-all ${
                                isSelected
                                  ? 'border-primary bg-primary-subtle shadow-sm'
                                  : isDisabled
                                  ? 'border-secondary bg-light opacity-75'
                                  : isOccupied
                                  ? 'border-warning bg-warning-subtle'
                                  : 'border-light-subtle bg-white'
                              }`}
                              style={{ cursor: 'pointer' }}
                              onClick={() => s.slotId && sel.toggleSlotSelection(s.slotId)}
                            >
                              <div className="d-flex justify-content-between align-items-start mb-1">
                                <input
                                  type="checkbox"
                                  className="form-check-input mt-0"
                                  checked={isSelected}
                                  onChange={e => {
                                    e.stopPropagation()
                                    if (s.slotId) sel.toggleSlotSelection(s.slotId)
                                  }}
                                />
                                <span
                                  className={`badge ${
                                    isOccupied ? 'bg-warning text-dark' : isDisabled ? 'bg-secondary' : 'bg-success'
                                  }`}
                                >
                                  {isOccupied ? 'Occupied' : isDisabled ? 'Disabled' : 'Available'}
                                </span>
                              </div>

                              <div className="fw-bold fs-6 mb-1">{s.slotCode}</div>
                              <div className="text-muted extra-small">{s.slotType || 'Standard'}</div>

                              <div
                                className="d-flex justify-content-end gap-1 mt-2 border-top pt-1"
                                onClick={e => e.stopPropagation()}
                              >
                                <button
                                  className="btn btn-link p-0 text-secondary"
                                  title="Edit slot"
                                  onClick={() => slotCrud.openEdit(s)}
                                >
                                  <i className="bi bi-pencil-square"></i>
                                </button>
                                <button
                                  className="btn btn-link p-0 text-danger"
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
          })}
      </div>

      {/* ── Bulk Addition Modal ───────────────────── */}
      {bulkAddModalOpen && (
        <Modal onClose={() => setBulkAddModalOpen(false)}>
          <form onSubmit={submitBulkAddition}>
            <ModalHeader close={() => setBulkAddModalOpen(false)} title="Bulk Addition — Create Multiple Slots" />
            <div className="p-3">
              <div className="mb-3">
                <label className="form-label fw-bold">Target Zone (Area)</label>
                <select name="areaId" required className="form-select">
                  <option value="">-- select target zone --</option>
                  {areas.map(a => (
                    <option key={a.areaId} value={a.areaId}>{a.areaCode}</option>
                  ))}
                </select>
              </div>

              <div className="mb-3">
                <label className="form-label">Slot Type (Vehicle Classification)</label>
                <select name="slotType" defaultValue={defaultSlotType(vehicleTypes)} className="form-select" required>
                  {slotTypeOptions(vehicleTypes)}
                </select>
              </div>

              <div className="mb-3">
                <label className="form-label fw-bold">Vehicle Type Assignment</label>
                <select
                  name="vehicleTypeId"
                  defaultValue=""
                  className="form-select"
                  onChange={e => {
                    const selId = e.target.value
                    const vt = vehicleTypes.find(v => String(v.vehicleTypeId) === selId)
                    if (vt) {
                      const selectEl = e.currentTarget.form?.elements.namedItem('slotType') as HTMLSelectElement | null
                      if (selectEl) selectEl.value = vt.typeName
                    }
                  }}
                >
                  <option value="">-- use zone default vehicle type --</option>
                  {concreteVehicleTypes.map(v => (
                    <option key={v.vehicleTypeId} value={v.vehicleTypeId}>{v.typeName}</option>
                  ))}
                </select>
                <div className="form-text text-muted small mt-1">
                  <i className="bi bi-info-circle me-1"></i>
                  Dedicated zones accept only their designated vehicle type. Update zone type to 'Hybrid / Multi-Vehicle' to host mixed vehicle types.
                </div>
              </div>

              <div className="mb-3">
                <label className="form-label fw-bold">Number of Slots to Create</label>
                <input type="number" name="count" defaultValue={10} min={1} max={100} required className="form-control" />
                <div className="form-text">Will automatically find the highest existing slot number in the zone and append next in sequence.</div>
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
                <label className="form-label fw-bold">Target Zone (Area)</label>
                <select name="areaId" defaultValue={slotCrud.editing?.areaId ?? ''} required className="form-select">
                  <option value="">-- select target zone --</option>
                  {areas.map(a => (
                    <option key={a.areaId} value={a.areaId}>{a.areaCode}</option>
                  ))}
                </select>
              </div>

              <div className="mb-3">
                <label className="form-label">Slot Type (Vehicle Classification)</label>
                <select name="slotType" defaultValue={slotCrud.editing?.slotType ?? defaultSlotType(vehicleTypes)} className="form-select" required>
                  {slotTypeOptions(vehicleTypes)}
                </select>
              </div>

              <div className="mb-3">
                <label className="form-label fw-bold">Vehicle Type Assignment</label>
                <select
                  name="vehicleTypeId"
                  defaultValue={slotCrud.editing?.vehicleTypeId ?? ''}
                  className="form-select"
                  onChange={e => {
                    const selId = e.target.value
                    const vt = vehicleTypes.find(v => String(v.vehicleTypeId) === selId)
                    if (vt) {
                      const selectEl = e.currentTarget.form?.elements.namedItem('slotType') as HTMLSelectElement | null
                      if (selectEl) selectEl.value = vt.typeName
                    }
                  }}
                >
                  <option value="">-- use zone default vehicle type --</option>
                  {concreteVehicleTypes.map(v => (
                    <option key={v.vehicleTypeId} value={v.vehicleTypeId}>{v.typeName}</option>
                  ))}
                </select>
                <div className="form-text text-muted small mt-1">
                  <i className="bi bi-info-circle me-1"></i>
                  Dedicated zones accept only their designated vehicle type. Update zone type to 'Hybrid / Multi-Vehicle' to host mixed vehicle types.
                </div>
              </div>

              <div className="mb-3">
                <label className="form-label">Custom Slot Code (Optional)</label>
                <input
                  name="slotCode"
                  defaultValue={slotCrud.editing?.slotCode ?? ''}
                  className="form-control"
                  placeholder={slotCrud.editing ? 'e.g. A-101' : 'Leave blank to auto-generate next in sequence (e.g. A-005)'}
                  required={!!slotCrud.editing}
                />
                {!slotCrud.editing && (
                  <div className="form-text">Leave blank to automatically find the highest existing slot number in the zone and append next in sequence.</div>
                )}
              </div>

              {!slotCrud.editing && (
                <div className="mb-3">
                  <label className="form-label">Custom Code Prefix (Optional)</label>
                  <input name="prefix" className="form-control" placeholder="Defaults to Zone Code prefix (e.g. A-)" />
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
              void sel.executeBatchAction(sel.bulkActionType!, sel.bulkTargetValue)
            }}
          >
            <ModalHeader
              close={() => sel.setBulkModalOpen(false)}
              title={
                sel.bulkActionType === 'reassign-area'
                  ? 'Change Zone for Selected Slots'
                  : 'Change Slot Type for Selected Slots'
              }
            />
            <div className="p-3">
              <p className="text-muted small">
                Targeting <strong>{sel.selectedSlotIds.size}</strong> selected slots.
              </p>

              {sel.bulkActionType === 'reassign-area' ? (
                <>
                  <div className="mb-3">
                    <label className="form-label fw-bold">Select Target Zone</label>
                    <select className="form-select" value={sel.bulkTargetValue} onChange={e => sel.setBulkTargetValue(e.target.value)}>
                      <option value="">-- select target area --</option>
                      {areas.map(a => (
                        <option key={a.areaId} value={a.areaId}>{a.areaCode}</option>
                      ))}
                    </select>
                  </div>
                  <div className="mb-3">
                    <label className="form-label fw-bold">Slot Code Prefix Option</label>
                    <select
                      className="form-select"
                      value={sel.codeRenumberMode}
                      onChange={e => sel.setCodeRenumberMode(e.target.value as 'target' | 'keep' | 'custom')}
                    >
                      <option value="target">Use Target Zone Code Prefix (Default)</option>
                      <option value="keep">Keep Original Slot Codes Unchanged</option>
                      <option value="custom">Create Brand New Custom Prefix</option>
                    </select>
                    <div className="form-text text-muted small mt-1">
                      {sel.codeRenumberMode === 'target' && 'Moved slots will be re-numbered sequentially using the target zone prefix (e.g. B-001, B-002).'}
                      {sel.codeRenumberMode === 'keep' && 'Moved slots will retain their exact existing slot codes.'}
                      {sel.codeRenumberMode === 'custom' && 'Moved slots will be re-numbered sequentially using your custom prefix.'}
                    </div>
                  </div>
                  {sel.codeRenumberMode === 'custom' && (
                    <div className="mb-3">
                      <label className="form-label fw-bold">Custom Code Prefix</label>
                      <input
                        type="text"
                        className="form-control"
                        placeholder="e.g. VIP- or RES-"
                        value={sel.customRenumberPrefix}
                        onChange={e => sel.setCustomRenumberPrefix(e.target.value)}
                      />
                    </div>
                  )}
                </>
              ) : (
                <div className="mb-3">
                  <label className="form-label">Select Target Slot Type</label>
                  <select className="form-select" value={sel.bulkTargetValue} onChange={e => sel.setBulkTargetValue(e.target.value)} required>
                    <option value="">-- select target type --</option>
                    {slotTypeOptions(vehicleTypes)}
                  </select>
                </div>
              )}
            </div>
            <ModalFooter busy={false} close={() => sel.setBulkModalOpen(false)} label="Apply to Selected Slots" />
          </form>
        </Modal>
      )}
    </div>
  )
}
