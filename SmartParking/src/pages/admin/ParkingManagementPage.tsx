import { useCallback, useEffect, useMemo, useState } from 'react'
import { requestJson } from './adminApi'
import { AdminLayout, Alert, Modal } from './adminShared'

// Standard interface mapping the backend slot payload. Ensure all optional features like live bookings are accurately typed.
type Slot = {
  slotId: number
  slotCode: string
  areaCode: string
  slotType: string
  status: string
  hasLiveBooking?: boolean
}

type AlertState = { message: string; type: 'danger' | 'success' | 'warning' }

/* ── Component Definition ───────────────────────── */
// Defines the AdminParkingManagementPage component, managing its local state and rendering
export default function AdminParkingManagementPage() {
  /* ── State Management ───────────────────────── */
  // Holds the state for slots and tracks its changes
  const [slots, setSlots] = useState<Slot[]>([])
  // Holds the state for loading and tracks its changes
  const [loading, setLoading] = useState(true)
  // Holds the state for alert and tracks its changes
  const [alert, setAlert] = useState<AlertState>({ message: '', type: 'success' })
  
  // View filters for segmenting large car parks by logical zone or physical state
  // Stores the active filter criteria for the slot grid.
  // Holds the state for zoneFilter and tracks its changes
  const [zoneFilter, setZoneFilter] = useState('all')
  // Holds the state for stateFilter and tracks its changes
  const [stateFilter, setStateFilter] = useState('all')

  // Slot modal state handling for administrative overrides
  // Holds the state for modalOpen and tracks its changes
  const [modalOpen, setModalOpen] = useState(false)
  // Holds the state for modalSlot and tracks its changes
  const [modalSlot, setModalSlot] = useState<Slot | null>(null)
  // Holds the state for modalNewState and tracks its changes
  const [modalNewState, setModalNewState] = useState('')
  // Holds the state for modalReason and tracks its changes
  const [modalReason, setModalReason] = useState('')
  // Holds the state for submitting and tracks its changes
  const [submitting, setSubmitting] = useState(false)

  // Standard auto-dismissing alert effect to keep UI tidy
  const showAlert = useCallback((message: string, type: AlertState['type']) => setAlert({ message, type }), [])
  /* ── Effect Hook ───────────────────────── */
  // Triggers on dependency changes to perform component side effects
  useEffect(() => {
    if (!alert.message) return
    const timer = window.setTimeout(() => setAlert((value) => ({ ...value, message: '' })), 3600)
    /* ── Render ───────────────────────── */
    // Renders the user interface and passes down props
    return () => window.clearTimeout(timer)
  }, [alert.message])

  /* ── Data Fetching ───────────────────────── */
  // Core data fetch mechanism - calls out to the backend to get the latest slot states.
  // Retrieves parking slot statuses from the API and updates the local state.
  const fetchSlots = useCallback(async () => {
    setLoading(true)
    try {
      const data = await requestJson<Slot[]>('/api/v1/admin/slots/list')
      setSlots(data)
    } catch (err: any) {
      showAlert(err.message || 'Unable to load protected slot data.', 'danger')
    } finally {
      setLoading(false)
    }
  }, [showAlert])

  /* ── Effect Hook ───────────────────────── */
  // Triggers on dependency changes to perform component side effects
  useEffect(() => {
    fetchSlots()
  }, [fetchSlots])

  /* ── Data Processing ───────────────────────── */
  // Dynamically derive the available zones from the slot dataset.
  // Extracts a unique list of area codes for the zone filter dropdown.
  const zones = useMemo(() => {
    const unique = new Set(slots.map((s) => s.areaCode))
    return Array.from(unique).sort()
  }, [slots])

  // Process filters and metrics to display the management grid and top metrics cards.
  // Calculates slot statistics and filters the slot list based on active criteria.
  const { filteredSlots, counts } = useMemo(() => {
    let filteredTotal = 0
    let total = 0
    let Empty = 0
    let Occupied = 0
    let Reserved = 0
    let Maintenance = 0
    let Blocked = 0

    const visible = slots.filter((slot) => {
      const zoneMatch = zoneFilter === 'all' || slot.areaCode === zoneFilter
      const stateMatch = stateFilter === 'all' || slot.status === stateFilter
      
      // Update counts based on zone match only (like the legacy UI logic did for metrics)
      if (zoneMatch) {
        total++
        if (slot.status === 'Empty') Empty++
        else if (slot.status === 'Occupied') Occupied++
        else if (slot.status === 'Reserved') Reserved++
        else if (slot.status === 'Maintenance') Maintenance++
        else if (slot.status === 'Blocked') Blocked++
      }
      
      if (zoneMatch && stateMatch) filteredTotal++
      return zoneMatch && stateMatch
    })

    return {
      filteredSlots: visible,
      counts: { total, filteredTotal, Empty, Occupied, Reserved, Maintenance, Blocked }
    }
  }, [slots, zoneFilter, stateFilter])

  /* ── Action Handlers ───────────────────────── */
  // Handle the modal opening logic when an admin selects "Manage" on a given slot.
  // Prepares the modal state with the selected slot's details.
  /* ── Event Handler ───────────────────────── */
  // Manages the openManageModal execution logic
  const openManageModal = (slot: Slot) => {
    setModalSlot(slot)
    setModalNewState(slot.status)
    setModalReason('')
    setModalOpen(true)
  }

  // Handle submission of a slot state override. Requires a formal reason.
  // Transmits the requested slot status change and corresponding reason to the backend.
  /* ── Event Handler ───────────────────────── */
  // Manages the handleSaveState execution logic
  const handleSaveState = async () => {
    if (!modalSlot) return
    const reason = modalReason.trim()
    if (!reason) {
      document.getElementById('modalStateReason')?.focus()
      return
    }

    setSubmitting(true)
    try {
      const body = new URLSearchParams()
      body.append('slotId', String(modalSlot.slotId))
      body.append('state', modalNewState)
      body.append('reason', reason)

      await requestJson('/api/v1/admin/slots/state', {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: body.toString()
      })
      
      const statusLabel = modalNewState === 'Empty' ? 'Available' : (modalNewState === 'Blocked' ? 'Temporarily blocked' : modalNewState)
      showAlert(`Slot status updated to ${statusLabel}.`, 'success')
      setModalOpen(false)
      fetchSlots()
    } catch (err: any) {
      showAlert(err.message || 'Unable to update slot state.', 'danger')
    } finally {
      setSubmitting(false)
    }
  }

  // Visual helper to render nice bootstrap badges for slots.
  /* ── Event Handler ───────────────────────── */
  // Manages the renderStatusBadge execution logic
  const renderStatusBadge = (status: string) => {
    let classes = 'bg-light text-dark'
    let label = status
    if (status === 'Empty') {
      classes = 'bg-success-subtle text-success-emphasis'
      label = 'Available'
    } else if (status === 'Occupied') {
      classes = 'bg-danger-subtle text-danger-emphasis'
    } else if (status === 'Reserved') {
      classes = 'bg-warning-subtle text-warning-emphasis'
    } else if (status === 'Maintenance') {
      classes = 'bg-secondary-subtle text-secondary-emphasis'
    } else if (status === 'Blocked') {
      classes = 'bg-primary-subtle text-primary-emphasis'
      label = 'Temporarily blocked'
    }
    /* ── Render ───────────────────────── */
    // Renders the user interface and passes down props
    return <span className={`badge ${classes}`}>{label}</span>
  }

  const headerAction = (
    <button className="btn btn-sm btn-light border fw-semibold" onClick={fetchSlots} disabled={loading}>
      <i className={`bi bi-arrow-clockwise me-1 ${loading ? 'spin' : ''}`} /> Refresh
    </button>
  )

  /* ── Render ───────────────────────── */
  // Renders the user interface and passes down props
  return (
    <AdminLayout>
      <div className="d-flex flex-column gap-4">
        <header className="d-flex justify-content-between align-items-center flex-wrap gap-3 sp-account-safe-header">
          <div>
            <h1 className="h3 fw-bold text-dark m-0">Parking Management</h1>
            <p className="small text-muted m-0">Control protected slot state by zone and operational status.</p>
          </div>
          {headerAction}
        </header>

        <Alert message={alert.message} type={alert.type} />

        {/* Top-level statistics metric blocks */}
        <section className="row g-3">
          <div className="col-md-3">
            <div className="bg-white border rounded-4 p-3 h-100 shadow-sm">
              <span className="small text-muted fw-bold text-uppercase">Total</span>
              <h3 className="fs-3 fw-bold my-1 text-dark">{counts.total || '-'}</h3>
            </div>
          </div>
          <div className="col-md-3">
            <div className="bg-white border rounded-4 p-3 h-100 shadow-sm">
              <span className="small text-muted fw-bold text-uppercase">Available</span>
              <h3 className="fs-3 fw-bold my-1 text-success">{counts.Empty || '0'}</h3>
            </div>
          </div>
          <div className="col-md-3">
            <div className="bg-white border rounded-4 p-3 h-100 shadow-sm">
              <span className="small text-muted fw-bold text-uppercase">Occupied / Reserved</span>
              <h3 className="fs-3 fw-bold my-1 text-danger">{(counts.Occupied + counts.Reserved) || '0'}</h3>
            </div>
          </div>
          <div className="col-md-3">
            <div className="bg-white border rounded-4 p-3 h-100 shadow-sm">
              <span className="small text-muted fw-bold text-uppercase">Maintenance</span>
              <h3 className="fs-3 fw-bold my-1 text-secondary">{counts.Maintenance || '0'}</h3>
            </div>
          </div>
        </section>

        {/* Main interactive grid and filtering header */}
        <div className="bg-white border rounded-4 p-4 shadow-sm">
          <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
            <div>
              <h5 className="m-0 fw-bold text-dark">Slot Grid</h5>
              <span className="small text-muted">
                {loading ? 'Loading slots...' : `${counts.filteredTotal} matching slots shown`}
              </span>
            </div>
            <div className="d-flex flex-wrap gap-2">
              <select 
                className="form-select form-select-sm" 
                style={{ width: '150px' }} 
                value={zoneFilter} 
                onChange={e => setZoneFilter(e.target.value)}
                disabled={loading}
              >
                <option value="all">All zones</option>
                {zones.map(z => <option key={z} value={z}>{z}</option>)}
              </select>
              <select 
                className="form-select form-select-sm" 
                style={{ width: '170px' }} 
                value={stateFilter} 
                onChange={e => setStateFilter(e.target.value)}
                disabled={loading}
              >
                <option value="all">All states</option>
                <option value="Empty">Available</option>
                <option value="Reserved">Reserved</option>
                <option value="Occupied">Occupied</option>
                <option value="Maintenance">Maintenance</option>
                <option value="Blocked">Temporarily blocked</option>
              </select>
            </div>
          </div>

          <div className="border rounded-3" style={{ maxHeight: '680px', overflowY: 'auto' }}>
            {loading ? (
              <div className="text-muted small p-3">Loading slot operations...</div>
            ) : filteredSlots.length === 0 ? (
              <div className="text-muted small p-3">No slots match the selected filters.</div>
            ) : (
              <table className="table table-hover align-middle mb-0">
                <thead className="table-light sticky-top">
                  <tr>
                    <th className="ps-3 border-bottom-0">Slot</th>
                    <th className="border-bottom-0">Zone</th>
                    <th className="border-bottom-0">Vehicle type</th>
                    <th className="border-bottom-0">Status</th>
                    <th className="pe-3 text-end border-bottom-0">Action</th>
                  </tr>
                </thead>
                <tbody className="border-top-0">
                  {filteredSlots.map(slot => (
                    <tr key={slot.slotId}>
                      <td className="ps-3 fw-semibold text-dark">{slot.slotCode}</td>
                      <td>{slot.areaCode}</td>
                      <td>{slot.slotType}</td>
                      <td>{renderStatusBadge(slot.status)}</td>
                      <td className="pe-3 text-end">
                        <button 
                          className="btn btn-sm btn-outline-primary fw-semibold" 
                          onClick={() => openManageModal(slot)}
                        >
                          Manage
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>
        </div>
      </div>

      {/* The management modal shown when 'Manage' is clicked */}
      {modalOpen && modalSlot && (
        <Modal onClose={() => !submitting && setModalOpen(false)}>
          <div className="p-4">
            <div className="d-flex justify-content-between align-items-center mb-4">
              <h5 className="fw-bold m-0">Manage slot {modalSlot.slotCode}</h5>
              <button type="button" className="btn-close" onClick={() => setModalOpen(false)} disabled={submitting} />
            </div>

            {modalSlot.hasLiveBooking && (
              <div className="alert alert-warning">
                This slot has an active or occupied booking. Cancel, check out, or move that booking before changing the slot state.
              </div>
            )}

            <div className="mb-3">
              <label htmlFor="modalSlotStatus" className="form-label fw-semibold">Status</label>
              <select 
                id="modalSlotStatus" 
                className="form-select" 
                value={modalNewState} 
                onChange={e => setModalNewState(e.target.value)}
                disabled={modalSlot.hasLiveBooking || submitting}
              >
                <option value="Empty">Available</option>
                <option value="Reserved">Reserved</option>
                <option value="Occupied">Occupied</option>
                <option value="Maintenance">Maintenance</option>
                <option value="Blocked">Temporarily blocked</option>
              </select>
            </div>

            <div className="mb-4">
              <label htmlFor="modalStateReason" className="form-label fw-semibold">Reason for change</label>
              <textarea 
                id="modalStateReason" 
                className="form-control" 
                rows={3} 
                maxLength={500}
                placeholder="Explain why this slot status is changing."
                value={modalReason}
                onChange={e => setModalReason(e.target.value)}
                disabled={submitting}
              />
            </div>

            <div className="d-flex justify-content-end gap-2">
              <button type="button" className="btn btn-outline-secondary fw-semibold" onClick={() => setModalOpen(false)} disabled={submitting}>
                Cancel
              </button>
              <button 
                type="button" 
                className="btn btn-primary fw-semibold" 
                onClick={handleSaveState} 
                disabled={modalSlot.hasLiveBooking || submitting}
              >
                {submitting ? 'Saving...' : 'Save change'}
              </button>
            </div>
          </div>
        </Modal>
      )}
    </AdminLayout>
  )
}
