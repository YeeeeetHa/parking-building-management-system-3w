import { useEffect, useState } from 'react'
import { Modal } from './adminShared'
import { requestJson, formatDate } from './adminApi'
import { ENDPOINTS } from '../../api/endpoints'

// Define the shape of our vehicle record returned by the backend
// Expect a robust set of fields representing the booking and check-in/out status
type VehicleRecord = {
  ticket_id: number;
  booking_id: number;
  customer_name: string;
  customer_email: string;
  customer_type: string;
  license_plate: string;
  vehicle_type: string;
  slot_code: string;
  ticket_status: string;
  booking_status: string;
  latest_action: string;
  entry_time: string;
  check_in_staff: string;
  check_out_time: string;
  check_out_staff: string;
  latest_action_staff: string;
  latest_action_time: string;
  mismatch_note?: string;
}

// Minimal slot definition needed for relocation drop-down
type Slot = {
  slotId: number;
  slotCode: string;
  operationalState: string;
  slotType: string;
}

type FaceEvidenceResponse = {
  success?: boolean;
  ticketId?: number | string;
  checkInFace?: string | null;
  checkOutFace?: string | null;
  checkOutExit?: string | null;
}

type FaceEvidenceImages = {
  checkInFace: string | null;
  checkOutFace: string | null;
}

// Formats raw base64 or URL strings into safe image sources without allocating browser blob URLs
function createFaceImageUrl(source?: string | null): string | null {
  if (!source) return null
  const value = source.trim()
  if (value.startsWith('data:') || value.startsWith('http://') || value.startsWith('https://')) {
    return value
  }
  return `data:image/jpeg;base64,${value}`
}

/* ── Component Definition ───────────────────────── */
// Defines the VehicleTrackingPage component, managing its local state and rendering
export default function VehicleTrackingPage() {
  // Store all vehicles fetched from the backend
  // Holds the state for vehicles and tracks its changes
  const [vehicles, setVehicles] = useState<VehicleRecord[]>([])
  
  // Store the currently filtered subset of vehicles based on user input
  // Holds the state for filteredVehicles and tracks its changes
  const [filteredVehicles, setFilteredVehicles] = useState<VehicleRecord[]>([])
  
  // Holds the current text entered in the search box
  // Holds the state for filterQuery and tracks its changes
  const [filterQuery, setFilterQuery] = useState('')

  // Additional filter and sort controls for faster staff lookups
  const [statusFilter, setStatusFilter] = useState('all')
  const [vehicleTypeFilter, setVehicleTypeFilter] = useState('all')
  const [sortBy, setSortBy] = useState('none')

  // Canonical status category used by the status filter dropdown.
  const getStatusCategory = (v: VehicleRecord): 'inside' | 'checked_out' | 'pending' => {
    // Normalize the API values so "checked-out", "checked_out" and "CHECKED_OUT"
    // all resolve to the same canonical token.
    const normalize = (value?: string) => (value || '').trim().toUpperCase().replace(/[-\s]+/g, '_')
    const action = normalize(v.latest_action)
    const ticketStatus = normalize(v.ticket_status)
    const bookingStatus = normalize(v.booking_status)

    // Checked out: explicit action/status, or a completed booking.
    if (action === 'CHECK_OUT' || ticketStatus === 'CHECKED_OUT' || bookingStatus === 'COMPLETED') {
      return 'checked_out'
    }
    // Inside: explicit action/status, or an occupied booking.
    if (action === 'CHECK_IN' || ticketStatus === 'CHECKED_IN' || bookingStatus === 'OCCUPIED') {
      return 'inside'
    }
    return 'pending'
  }

  // Badge text/color per status category — keeps the badge label identical to
  // the status filter options so the two can never disagree.
  const STATUS_PRESENTATION: Record<string, { text: string; cls: string }> = {
    inside: { text: 'Inside', cls: 'bg-success text-white' },
    checked_out: { text: 'Checked out', cls: 'bg-secondary text-white' },
    pending: { text: 'Pending', cls: 'bg-warning text-dark' },
  }

  const resetFilters = () => {
    setFilterQuery('')
    setStatusFilter('all')
    setVehicleTypeFilter('all')
    setSortBy('none')
  }
  
  // Indicates if the initial data fetch is still ongoing
  // Holds the state for loading and tracks its changes
  const [loading, setLoading] = useState(true)
  
  // Keeps track of any errors that occur during data fetch, to display to the user
  // Holds the state for error and tracks its changes
  const [error, setError] = useState('')
  
  // State for the relocation modal
  // When true, the modal to move a vehicle to another slot pops up
  // Holds the state for relocateModalOpen and tracks its changes
  const [relocateModalOpen, setRelocateModalOpen] = useState(false)
  
  // Keep track of which booking is being relocated
  // Holds the state for relocateBookingId and tracks its changes
  const [relocateBookingId, setRelocateBookingId] = useState(0)
  
  // Store the original slot code for display in the modal
  // Holds the state for relocateCurrentSlot and tracks its changes
  const [relocateCurrentSlot, setRelocateCurrentSlot] = useState('')
  
  // The list of slots that are empty and match the vehicle's type
  // Holds the state for compatibleSlots and tracks its changes
  const [compatibleSlots, setCompatibleSlots] = useState<Slot[]>([])
  
  // The currently selected slot in the drop-down
  // Holds the state for relocateNewSlot and tracks its changes
  const [relocateNewSlot, setRelocateNewSlot] = useState('')
  
  // The reason text provided by the staff for why the relocation occurred
  // Holds the state for relocateReason and tracks its changes
  const [relocateReason, setRelocateReason] = useState('')
  
  // Error specific to the relocation process
  // Holds the state for relocateError and tracks its changes
  const [relocateError, setRelocateError] = useState('')
  
  // Disables the form while submitting the relocation
  // Holds the state for relocating and tracks its changes
  const [relocating, setRelocating] = useState(false)

  const [evidenceModalOpen, setEvidenceModalOpen] = useState(false)
  const [evidenceLoading, setEvidenceLoading] = useState(false)
  const [evidenceError, setEvidenceError] = useState('')
  const [evidenceVehicle, setEvidenceVehicle] = useState<VehicleRecord | null>(null)
  const [evidenceData, setEvidenceData] = useState<FaceEvidenceResponse | null>(null)
  const [evidenceImages, setEvidenceImages] = useState<FaceEvidenceImages>({ checkInFace: null, checkOutFace: null })

  useEffect(() => {
    const images: FaceEvidenceImages = {
      checkInFace: createFaceImageUrl(evidenceData?.checkInFace),
      checkOutFace: createFaceImageUrl(evidenceData?.checkOutFace || evidenceData?.checkOutExit),
    }
    setEvidenceImages(images)

    return () => {
      Object.values(images).forEach((imageUrl) => {
        if (imageUrl?.startsWith('blob:')) URL.revokeObjectURL(imageUrl)
      })
    }
  }, [evidenceData])

  const [lastSyncedAt, setLastSyncedAt] = useState<Date | null>(null)
  const [syncWarning, setSyncWarning] = useState(false)

  // This function fetches the active vehicle scan history from the backend
  const fetchVehicles = async () => {
    try {
      const data = await requestJson<VehicleRecord[]>(ENDPOINTS.vehicles.active)
      setVehicles(data)
      setLastSyncedAt(new Date())
      setSyncWarning(false)
      setLoading(false)
      setError('')
    } catch (e: any) {
      // If an error is encountered but no data is available yet, show the error message.
      // If data is already available, fail silently and let the old data remain visible.
      if (vehicles.length === 0) {
        const reason = e?.message ? ` ${e.message}` : ''
        setError(`Failed to load tracking data.${reason} Retrying...`)
      }
      // Always leave the loading state so the error/empty states can render
      // instead of showing the loading row forever.
      setLoading(false)
    }
  }

  // Set up the polling mechanism to fetch fresh data immediately,
  // and then continue refreshing every 5 seconds so the ledger stays real-time.
  useEffect(() => {
    fetchVehicles()
    const interval = setInterval(fetchVehicles, 5000)
    return () => clearInterval(interval)
  }, [])

  // This effect recalculates the filtered list of vehicles whenever the raw vehicles list
  // or the filter query string changes. It ensures instant visual feedback when searching.
  /* ── Effect Hook ───────────────────────── */
  // Triggers on dependency changes to perform component side effects
  useEffect(() => {
    const query = filterQuery.toLowerCase().trim()
    let result = vehicles

    // Search across the most commonly used lookup fields.
    if (query) {
      result = result.filter((v) =>
        [v.license_plate, v.customer_name, v.slot_code, v.vehicle_type].some((value) =>
          (value || '').toLowerCase().includes(query),
        ),
      )
    }

    if (statusFilter !== 'all') {
      result = result.filter((v) => getStatusCategory(v) === statusFilter)
    }

    if (vehicleTypeFilter !== 'all') {
      result = result.filter((v) => (v.vehicle_type || '').toLowerCase() === vehicleTypeFilter)
    }

    // Apply the selected sort order. By default leave the list in the order the
    // server returned it; only sort when the user picks an explicit order.
    let sorted = result
    if (sortBy !== 'none') {
      sorted = [...result].sort((a, b) => {
        switch (sortBy) {
          case 'check-in-asc':
            return new Date(a.entry_time || 0).getTime() - new Date(b.entry_time || 0).getTime()
          case 'check-in-desc':
            return new Date(b.entry_time || 0).getTime() - new Date(a.entry_time || 0).getTime()
          case 'plate-asc':
            return (a.license_plate || '').localeCompare(b.license_plate || '')
          case 'plate-desc':
            return (b.license_plate || '').localeCompare(a.license_plate || '')
          case 'customer-asc':
            return (a.customer_name || '').localeCompare(b.customer_name || '')
          default:
            return 0
        }
      })
    }

    setFilteredVehicles(sorted)
  }, [vehicles, filterQuery, statusFilter, vehicleTypeFilter, sortBy])

  // Triggers the relocation process for a specific vehicle inside the parking lot
  /* ── Event Handler ───────────────────────── */
  // Manages the openRelocation execution logic
  const openRelocation = async (bookingId: number, currentSlot: string, vehicleType: string) => {
    // Populate the modal state with the vehicle's info
    setRelocateBookingId(bookingId)
    setRelocateCurrentSlot(currentSlot)
    setRelocateReason('')
    setRelocateNewSlot('')
    setRelocateError('')
    setRelocateModalOpen(true) // Display the modal immediately
    
    try {
      // Fetch the master list of slots to find compatible alternatives
      const slots = await requestJson<Slot[]>(ENDPOINTS.facility.slotsOperational)
      
      // Filter the slots to only those that are empty and meant for this vehicle type (e.g. car vs motor)
      const compatible = slots.filter(s => 
        String(s.operationalState || '').toLowerCase() === 'empty' && 
        String(s.slotType || '').toLowerCase() === String(vehicleType || '').toLowerCase()
      )
      
      setCompatibleSlots(compatible)
      
      // Auto-select the first compatible slot if available
      if (compatible.length > 0) setRelocateNewSlot(String(compatible[0].slotId))
    } catch {
      // If fetching slots fails, provide an empty list
      setCompatibleSlots([])
    }
  }

  // Handles the form submission inside the relocation modal
  /* ── Event Handler ───────────────────────── */
  // Manages the submitRelocation execution logic
  const submitRelocation = async () => {
    // A destination slot and a documented reason are required
    if (!relocateNewSlot || !relocateReason.trim()) {
      setRelocateError('Select a slot and enter a reason.')
      return
    }
    
    setRelocating(true)
    try {
      // Post the relocation details via standard form URL encoding
      await requestJson(ENDPOINTS.bookings.relocate(relocateBookingId!), {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams({
          newSlotId: relocateNewSlot,
          reason: relocateReason.trim(),
        }),
      })
      
      // Close the modal and instantly refresh the table to reflect the new slot
      setRelocateModalOpen(false)
      fetchVehicles()
    } catch (e: any) {
      // Show server-side errors inside the modal
      setRelocateError(e.message || 'Unable to relocate vehicle.')
    } finally {
      // Always reset the loading state
      setRelocating(false)
    }
  }

  const openEvidence = async (vehicle: VehicleRecord) => {
    setEvidenceVehicle(vehicle)
    setEvidenceData(null)
    setEvidenceImages({ checkInFace: null, checkOutFace: null })
    setEvidenceError('')
    setEvidenceModalOpen(true)

    if (!vehicle.ticket_id) {
      setEvidenceError('This record does not have a ticket ID.')
      return
    }

    setEvidenceLoading(true)
    try {
      const data = await requestJson<FaceEvidenceResponse>(`${ENDPOINTS.gate.face}?ticketId=${encodeURIComponent(String(vehicle.ticket_id))}`)
      setEvidenceData(data)
      if (!data.checkInFace && !data.checkOutFace && !data.checkOutExit) {
        setEvidenceError('No gate evidence photos have been saved for this ticket yet.')
      }
    } catch (e: any) {
      setEvidenceError(e.message || 'Unable to load evidence photos.')
    } finally {
      setEvidenceLoading(false)
    }
  }

  // A helper function to determine the color and text of the vehicle's status badge
  /* ── Event Handler ───────────────────────── */
  // Manages the getStatusLabel execution logic
  const getStatusLabel = (v: VehicleRecord) => {
    return STATUS_PRESENTATION[getStatusCategory(v)]
  }

  const vehicleTypeOptions = Array.from(
    new Set(vehicles.map((v) => (v.vehicle_type || '').trim()).filter(Boolean)),
  ).sort()

  const evidenceTiles = [
    {
      key: 'check-in-face',
      title: 'Check-in face',
      image: evidenceImages.checkInFace,
      capturedAt: evidenceVehicle?.entry_time,
      action: 'CHECK_IN',
      emptyLabel: 'No face photo saved',
    },
    {
      key: 'check-out-qr',
      title: 'Check-out QR',
      image: evidenceImages.checkOutFace,
      capturedAt: evidenceVehicle?.check_out_time,
      action: 'CHECK_OUT',
      emptyLabel: 'No QR photo saved',
    },
  ]

  /* ── Render ───────────────────────── */
  // Renders the user interface and passes down props
  return (
    <>
      {/* Top Header section containing the title */}
      <header className="d-flex justify-content-between align-items-center flex-wrap gap-3 mb-4 sp-account-safe-header">
        <div>
          <h1 className="h3 fw-bold text-dark m-0">Vehicle Tracking</h1>
          <p className="small text-muted m-0">Real-time check-in/check-out records created from QR scans.</p>
        </div>
      </header>

      {/* Filter box for fast lookups */}
      <div className="bg-card-custom p-4 mb-4 border rounded bg-white shadow-sm">
        <div className="row g-2 align-items-end">
          <div className="col-6 col-md-3 col-lg-2">
            <label className="form-label small fw-semibold text-uppercase text-muted mb-1" style={{ fontSize: '10px' }}>STATUS</label>
            <select className="form-select form-select-sm" value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)}>
              <option value="all">All</option>
              <option value="inside">Inside</option>
              <option value="checked_out">Checked out</option>
              <option value="pending">Pending</option>
            </select>
          </div>
          <div className="col-6 col-md-3 col-lg-2">
            <label className="form-label small fw-semibold text-uppercase text-muted mb-1" style={{ fontSize: '10px' }}>TYPE</label>
            <select className="form-select form-select-sm" value={vehicleTypeFilter} onChange={(e) => setVehicleTypeFilter(e.target.value)}>
              <option value="all">All</option>
              {vehicleTypeOptions.map((type) => (
                <option key={type} value={type.toLowerCase()}>{type}</option>
              ))}
            </select>
          </div>
          <div className="col-6 col-md-3 col-lg-2">
            <label className="form-label small fw-semibold text-uppercase text-muted mb-1" style={{ fontSize: '10px' }}>SORT BY</label>
            <select className="form-select form-select-sm" value={sortBy} onChange={(e) => setSortBy(e.target.value)}>
              <option value="none">Default order</option>
              <option value="check-in-desc">Newest check-in</option>
              <option value="check-in-asc">Oldest check-in</option>
              <option value="plate-asc">Plate A–Z</option>
              <option value="plate-desc">Plate Z–A</option>
              <option value="customer-asc">Customer A–Z</option>
            </select>
          </div>
          <div className="col-6 col-md-3 col-lg-3">
            <label className="form-label small fw-semibold text-uppercase text-muted mb-1" style={{ fontSize: '10px' }}>SEARCH</label>
            <input className="form-control form-control-sm" placeholder="Plate, customer, slot…" value={filterQuery} onChange={(e) => setFilterQuery(e.target.value)} />
          </div>
          <div className="col d-flex gap-2">
            <button className="btn btn-sm btn-outline-secondary" onClick={resetFilters}>Reset</button>
          </div>
        </div>
      </div>

      {/* Main card wrapping the data table */}
      <section className="card bg-card-custom border-0 shadow-sm flex-grow-1 d-flex flex-column" style={{ minHeight: '500px' }}>
        <div className="p-4 border-bottom d-flex justify-content-between align-items-center">
          <div>
            <h5 className="m-0 fw-bold text-dark">Vehicle Scan Ledger</h5>
            <p className="small text-muted m-0">Real-time check-in/check-out records created from QR scans.</p>
          </div>
          <div className="d-flex align-items-center gap-2">
            {syncWarning && (
              <span className="badge bg-warning bg-opacity-10 text-warning border border-warning border-opacity-25 px-2 py-1 small">
                <i className="bi bi-arrow-repeat spin me-1"></i>Sync retry...
              </span>
            )}
            <span className="small text-muted">
              <i className="bi bi-clock-history me-1"></i>
              Last updated: {lastSyncedAt ? lastSyncedAt.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' }) : 'Loading...'}
            </span>
          </div>
        </div>

        {/* Scrollable table container to handle lots of rows gracefully */}
        <div className="table-responsive flex-grow-1 p-0 m-0">
          <table className="table table-hover align-middle mb-0">
            <thead className="bg-light text-muted small">
              <tr>
                <th className="py-3 fw-semibold border-bottom-0 ps-4">Customer</th>
                <th className="py-3 fw-semibold border-bottom-0">License Plate</th>
                <th className="py-3 fw-semibold border-bottom-0">Vehicle Type</th>
                <th className="py-3 fw-semibold border-bottom-0">Slot</th>
                <th className="py-3 fw-semibold border-bottom-0">Status</th>
                <th className="py-3 fw-semibold border-bottom-0">Check-in</th>
                <th className="py-3 fw-semibold border-bottom-0">Check-out</th>
                <th className="py-3 fw-semibold border-bottom-0">Scan Staff</th>
                <th className="py-3 fw-semibold border-bottom-0">Action</th>
              </tr>
            </thead>
            <tbody>
              {/* Conditional rendering depending on whether we're loading, have an error, or are empty */}
              {loading && vehicles.length === 0 ? (
                <tr>
                  <td colSpan={9} className="text-center text-muted py-4">Loading vehicle scan history...</td>
                </tr>
              ) : error && vehicles.length === 0 ? (
                <tr>
                  <td colSpan={9} className="text-center text-danger py-4">
                    <i className="bi bi-exclamation-triangle me-2"></i>{error}
                  </td>
                </tr>
              ) : filteredVehicles.length === 0 ? (
                <tr>
                  <td colSpan={9} className="text-center text-muted py-4">No QR scan records yet.</td>
                </tr>
              ) : (
                // Iterate over our filtered dataset and render a row for each scan record
                filteredVehicles.map((v, i) => {
                  const status = getStatusLabel(v)
                  
                  // Pick out the correct staff name depending on the latest action performed
                  const scanStaff = v.latest_action === 'CHECK_OUT'
                    ? (v.check_out_staff || v.latest_action_staff || 'N/A')
                    : (v.check_in_staff || v.latest_action_staff || 'N/A')
                    
                  // Choose an icon based on whether it is a bike/motorcycle or a car
                  const typeIcon = (v.vehicle_type || '').toLowerCase().includes('motor') ? 'bi-bicycle' : 'bi-car-front'
                  
                  /* ── Render ───────────────────────── */
                  // Renders the user interface and passes down props
                  return (
                    <tr key={v.booking_id || i}>
                      <td className="ps-4">
                        <div className="fw-semibold d-flex align-items-center gap-2 flex-wrap">
                          {v.customer_name || 'N/A'}
                          {v.customer_type === 'ACCOUNT' ? (
                            <span className="badge bg-primary bg-opacity-10 text-primary border border-primary border-opacity-25 px-2 py-1">Account</span>
                          ) : (
                            <span className="badge bg-secondary bg-opacity-10 text-secondary border border-secondary border-opacity-25 px-2 py-1">Guest</span>
                          )}
                        </div>
                        {v.customer_email && (
                          <div className="small text-muted">{v.customer_email}</div>
                        )}
                      </td>
                      <td className="fw-bold">{v.license_plate || 'N/A'}</td>
                      <td>
                        <i className={`bi ${typeIcon} me-2 text-muted`}></i>
                        {v.vehicle_type || 'Unknown'}
                      </td>
                      <td>
                        <span className="badge bg-success bg-opacity-10 text-success border border-success border-opacity-25 px-2 py-1">
                          {v.slot_code || 'Unassigned'}
                        </span>
                        {v.mismatch_note && (
                          <div className="mt-1">
                            <span className="badge bg-warning bg-opacity-10 text-dark border border-warning px-2 py-1 small text-wrap" style={{ maxWidth: '180px', display: 'inline-block' }} title={v.mismatch_note}>
                              <i className="bi bi-exclamation-triangle-fill text-warning me-1"></i>
                              {v.mismatch_note}
                            </span>
                          </div>
                        )}
                      </td>
                      <td>
                        <span className={`badge ${status.cls} px-2 py-1`}>{status.text}</span>
                      </td>
                      <td className="text-muted">
                        <div>{formatDate(v.entry_time)}</div>
                        <div className="small">{v.check_in_staff || ''}</div>
                      </td>
                      <td className="text-muted">
                        <div>{formatDate(v.check_out_time)}</div>
                        <div className="small">{v.check_out_staff || ''}</div>
                      </td>
                      <td>
                        <div>{scanStaff}</div>
                        <div className="small text-muted">{v.latest_action || 'N/A'} {formatDate(v.latest_action_time)}</div>
                      </td>
                      <td>
                        <div className="d-flex flex-wrap gap-2">
                           <button
                             className="btn btn-sm btn-outline-secondary"
                             onClick={() => openEvidence(v)}
                            disabled={!v.ticket_id}
                          >
                            <i className="bi bi-images me-1"></i>
                             Evidence
                           </button>
                           {getStatusCategory(v) === 'inside' && v.booking_id ? (
                             <button
                               className="btn btn-sm btn-outline-primary"
                               onClick={() => void openRelocation(v.booking_id, v.slot_code, v.vehicle_type)}
                             >
                               <i className="bi bi-arrow-left-right me-1"></i>
                               Move
                             </button>
                           ) : null}
                         </div>
                      </td>
                    </tr>
                  )
                })
              )}
            </tbody>
          </table>
        </div>
      </section>

      {evidenceModalOpen && (
        <Modal size="lg" onClose={() => !evidenceLoading && setEvidenceModalOpen(false)}>
          <div className="modal-header">
            <div>
              <h5 className="modal-title">Gate evidence</h5>
              <div className="small text-muted">
                Ticket #{evidenceVehicle?.ticket_id || '-'} · {evidenceVehicle?.license_plate || 'N/A'} · {evidenceVehicle?.slot_code || 'No slot'}
              </div>
            </div>
            <button
              type="button"
              className="btn-close"
              disabled={evidenceLoading}
              onClick={() => setEvidenceModalOpen(false)}
            ></button>
          </div>
          <div className="modal-body">
            {evidenceLoading ? (
              <div className="text-center text-muted py-5">
                <div className="spinner-border spinner-border-sm me-2" role="status"></div>
                Loading evidence photos...
              </div>
            ) : (
              <>
                {evidenceError && (
                  <div className="alert alert-warning py-2 px-3">{evidenceError}</div>
                )}

                <div className="row g-3">
                  {evidenceTiles.map((tile) => (
                    <div key={tile.key} className="col-12 col-md-6">
                      <div className="border rounded bg-white overflow-hidden h-100">
                        <div className="d-flex align-items-center gap-2 px-3 py-2 border-bottom">
                          <span className={`badge ${tile.image ? 'bg-success' : 'bg-secondary'} bg-opacity-75`}>
                            {tile.title}
                          </span>
                          <strong className="small">{tile.image ? 'Photo saved' : 'Not captured'}</strong>
                        </div>
                        <div className="bg-dark d-flex align-items-center justify-content-center" style={{ height: '260px' }}>
                          {tile.image ? (
                            <img
                              src={tile.image}
                              alt={`${tile.title} captured at the parking gate`}
                              decoding="sync"
                              loading="eager"
                              style={{ display: 'block', width: '100%', height: '260px', objectFit: 'contain', background: '#1f2429' }}
                            />
                          ) : (
                            <span className="text-white-50 small">{tile.emptyLabel}</span>
                          )}
                        </div>
                        <div className="px-3 py-2 small text-secondary">
                          <div>Captured: <strong className="text-dark">{tile.image ? formatDate(tile.capturedAt) : '-'}</strong></div>
                          <div>Action: <strong className="text-dark">{tile.action}</strong></div>
                        </div>
                      </div>
                    </div>
                  ))}
                </div>
              </>
            )}
          </div>
          <div className="modal-footer">
            <button className="btn btn-secondary" disabled={evidenceLoading} onClick={() => setEvidenceModalOpen(false)}>
              Close
            </button>
          </div>
        </Modal>
      )}

      {/* Relocation Modal Dialog */}
      {relocateModalOpen && (
        <Modal onClose={() => !relocating && setRelocateModalOpen(false)}>
          <div className="modal-header">
            <h5 className="modal-title">Move checked-in vehicle</h5>
            <button 
              type="button" 
              className="btn-close" 
              disabled={relocating} 
              onClick={() => setRelocateModalOpen(false)}
            ></button>
          </div>
          <div className="modal-body">
            <p>Current slot: <strong>{relocateCurrentSlot}</strong></p>
            
            <label className="form-label">New compatible slot</label>
            <select 
              className="form-select mb-3" 
              value={relocateNewSlot} 
              onChange={e => setRelocateNewSlot(e.target.value)}
              disabled={relocating}
            >
              {compatibleSlots.length === 0 ? (
                <option value="">No compatible available slot</option>
              ) : (
                compatibleSlots.map(s => <option key={s.slotId} value={s.slotId}>{s.slotCode}</option>)
              )}
            </select>
            
            <label className="form-label">Reason</label>
            <textarea 
              className="form-control" 
              maxLength={500}
              value={relocateReason}
              onChange={e => setRelocateReason(e.target.value)}
              disabled={relocating}
              placeholder="Provide a brief explanation for why this vehicle is being relocated..."
            ></textarea>
            
            {/* If there was a server error processing the relocation, print it here */}
            {relocateError && <div className="alert alert-danger mt-3">{relocateError}</div>}
          </div>
          
          <div className="modal-footer">
            <button 
              className="btn btn-secondary" 
              disabled={relocating} 
              onClick={() => setRelocateModalOpen(false)}
            >
              Cancel
            </button>
            <button 
              className="btn btn-primary" 
              disabled={relocating} 
              onClick={submitRelocation}
            >
              {relocating ? 'Moving...' : 'Move vehicle'}
            </button>
          </div>
        </Modal>
      )}
    </>
  )
}
