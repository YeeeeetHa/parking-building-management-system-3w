import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react'
import { ApiError } from './adminApi'
import { AdminLayout, Alert, Modal, ModalFooter, ModalHeader } from './adminShared'
import {
  addDays,
  cancelAssignment,
  completeAssignment,
  createAssignment,
  formatDayLabel,
  listAssignableStaff,
  listAssignmentBuildings,
  listAssignmentsForDay,
  shiftRange,
  splitByPreset,
  startAssignment,
  statusLabel,
  toDateKey,
  type AssignableStaff,
  type AssignmentBuilding,
  type ShiftPreset,
  type StaffAssignment,
} from './shiftAssignmentApi'

type AlertState = { message: string; type: 'danger' | 'success' }

function statusClass(status: string): string {
  const upper = (status || '').toUpperCase()
  if (upper === 'SCHEDULED') return 'status-scheduled'
  if (upper === 'ACTIVE') return 'status-active'
  if (upper === 'COMPLETED') return 'status-completed'
  if (upper === 'CANCELLED') return 'status-cancelled'
  return ''
}

export default function ShiftAssignmentPage() {
  const [dayKey, setDayKey] = useState(() => toDateKey(new Date()))
  const [rows, setRows] = useState<StaffAssignment[]>([])
  const [loading, setLoading] = useState(true)
  const [alert, setAlert] = useState<AlertState>({ message: '', type: 'success' })
  const [assignOpen, setAssignOpen] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [actionId, setActionId] = useState<number | null>(null)

  const [staffOptions, setStaffOptions] = useState<AssignableStaff[]>([])
  const [buildingOptions, setBuildingOptions] = useState<AssignmentBuilding[]>([])
  const [staffId, setStaffId] = useState('')
  const [buildingId, setBuildingId] = useState('')
  const [preset, setPreset] = useState<ShiftPreset>('morning')
  const [removeTarget, setRemoveTarget] = useState<StaffAssignment | null>(null)

  const showAlert = useCallback((message: string, type: AlertState['type']) => {
    setAlert({ message, type })
  }, [])

  useEffect(() => {
    if (!alert.message) return
    const timer = window.setTimeout(() => setAlert((v) => ({ ...v, message: '' })), 3600)
    return () => window.clearTimeout(timer)
  }, [alert.message])

  const loadDay = useCallback(
    async (silent = false) => {
      if (!silent) setLoading(true)
      try {
        const data = await listAssignmentsForDay(dayKey)
        setRows(data)
      } catch (error) {
        showAlert(error instanceof Error ? error.message : 'Could not load shifts.', 'danger')
      } finally {
        if (!silent) setLoading(false)
      }
    },
    [dayKey, showAlert]
  )

  useEffect(() => {
    void loadDay()
  }, [loadDay])

  useEffect(() => {
    let mounted = true
    async function loadOptions() {
      try {
        const [staff, buildings] = await Promise.all([
          listAssignableStaff(),
          listAssignmentBuildings(),
        ])
        if (!mounted) return
        setStaffOptions(staff)
        setBuildingOptions(buildings)
        if (staff.length && !staffId) setStaffId(String(staff[0].staffId))
        if (buildings.length && !buildingId) setBuildingId(String(buildings[0].buildingId))
      } catch (error) {
        if (mounted) {
          showAlert(
            error instanceof Error ? error.message : 'Could not load assign options.',
            'danger'
          )
        }
      }
    }
    void loadOptions()
    return () => {
      mounted = false
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [showAlert])

  const { morning, afternoon } = useMemo(() => splitByPreset(rows), [rows])

  const openAssign = (preferred?: ShiftPreset) => {
    if (preferred) setPreset(preferred)
    setAssignOpen(true)
  }

  const handleAssign = async (event: FormEvent) => {
    event.preventDefault()
    const sid = Number(staffId)
    const bid = Number(buildingId)
    if (!sid || !bid) {
      showAlert('Choose a staff member and a building.', 'danger')
      return
    }
    setSubmitting(true)
    try {
      const range = shiftRange(dayKey, preset)
      await createAssignment({
        staffId: sid,
        buildingId: bid,
        dutyType: 'BOTH',
        startAt: range.startAt,
        endAt: range.endAt,
      })
      setAssignOpen(false)
      showAlert('Shift assigned.', 'success')
      await loadDay(true)
    } catch (error) {
      const message =
        error instanceof ApiError
          ? error.message
          : error instanceof Error
            ? error.message
            : 'Could not assign shift.'
      showAlert(message, 'danger')
    } finally {
      setSubmitting(false)
    }
  }

  const runAction = async (id: number, action: 'start' | 'complete') => {
    setActionId(id)
    try {
      if (action === 'start') await startAssignment(id)
      else await completeAssignment(id)
      showAlert(action === 'start' ? 'Shift started.' : 'Shift ended.', 'success')
      await loadDay(true)
    } catch (error) {
      showAlert(error instanceof Error ? error.message : 'Action failed.', 'danger')
    } finally {
      setActionId(null)
    }
  }

  const confirmRemove = async () => {
    if (!removeTarget) return
    setActionId(removeTarget.assignmentId)
    try {
      await cancelAssignment(removeTarget.assignmentId)
      setRemoveTarget(null)
      showAlert('Shift removed.', 'success')
      await loadDay(true)
    } catch (error) {
      showAlert(error instanceof Error ? error.message : 'Could not remove shift.', 'danger')
    } finally {
      setActionId(null)
    }
  }

  const renderColumn = (title: string, timeLabel: string, items: StaffAssignment[], columnPreset: ShiftPreset) => (
    <div className="sp-shift-column">
      <div className="sp-shift-column-header">
        <div>
          <strong>{title}</strong>
          <div className="text-muted small">{timeLabel}</div>
        </div>
        <button type="button" className="btn btn-sm btn-outline-secondary" onClick={() => openAssign(columnPreset)}>
          + Assign
        </button>
      </div>
      {items.length === 0 ? (
        <button type="button" className="sp-shift-empty" onClick={() => openAssign(columnPreset)}>
          No one assigned — tap to assign
        </button>
      ) : (
        <div className="sp-shift-cards">
          {items.map((item) => {
            const status = (item.status || '').toUpperCase()
            const busy = actionId === item.assignmentId
            return (
              <div key={item.assignmentId} className="sp-shift-card">
                <div className="sp-shift-card-main">
                  <div className="fw-semibold">{item.staffName}</div>
                  <div className="text-muted small">
                    {item.buildingCode}
                    {item.buildingName ? ` · ${item.buildingName}` : ''}
                  </div>
                  <span className={`sp-badge ${statusClass(status)}`}>{statusLabel(status)}</span>
                </div>
                <div className="sp-shift-card-actions">
                  {status === 'SCHEDULED' && (
                    <button
                      type="button"
                      className="btn btn-sm sp-btn-teal"
                      disabled={busy}
                      onClick={() => void runAction(item.assignmentId, 'start')}
                    >
                      {busy ? '…' : 'Start'}
                    </button>
                  )}
                  {status === 'ACTIVE' && (
                    <button
                      type="button"
                      className="btn btn-sm btn-primary"
                      disabled={busy}
                      onClick={() => void runAction(item.assignmentId, 'complete')}
                    >
                      {busy ? '…' : 'End'}
                    </button>
                  )}
                  {(status === 'SCHEDULED' || status === 'ACTIVE') && (
                    <button
                      type="button"
                      className="btn btn-link btn-sm text-danger px-0"
                      disabled={busy}
                      onClick={() => setRemoveTarget(item)}
                    >
                      Remove
                    </button>
                  )}
                </div>
              </div>
            )
          })}
        </div>
      )}
    </div>
  )

  return (
    <AdminLayout>
      <div className="sp-page-header">
        <div>
          <h1>Today&apos;s shifts</h1>
          <p>Assign who works Morning or Afternoon — three taps.</p>
        </div>
        <div className="sp-page-header-action">
          <button type="button" className="btn sp-btn-teal" onClick={() => openAssign()}>
            + Assign
          </button>
        </div>
      </div>

      {alert.message ? <Alert message={alert.message} type={alert.type} /> : null}

      <div className="sp-shift-day-nav">
        <button
          type="button"
          className="btn btn-outline-secondary btn-sm"
          onClick={() => setDayKey((k) => addDays(k, -1))}
          aria-label="Previous day"
        >
          <i className="bi bi-chevron-left" /> Yesterday
        </button>
        <div className="sp-shift-day-label">
          <strong>{formatDayLabel(dayKey)}</strong>
          {dayKey === toDateKey(new Date()) ? <span className="sp-badge status-active ms-2">Today</span> : null}
        </div>
        <button
          type="button"
          className="btn btn-outline-secondary btn-sm"
          onClick={() => setDayKey((k) => addDays(k, 1))}
          aria-label="Next day"
        >
          Tomorrow <i className="bi bi-chevron-right" />
        </button>
      </div>

      {loading ? (
        <div className="text-muted py-4">Loading shifts…</div>
      ) : (
        <div className="sp-shift-board">
          {renderColumn('Morning', '06:00 – 14:00', morning, 'morning')}
          {renderColumn('Afternoon', '14:00 – 22:00', afternoon, 'afternoon')}
        </div>
      )}

      {assignOpen && (
        <Modal onClose={() => !submitting && setAssignOpen(false)}>
          <form onSubmit={(e) => void handleAssign(e)}>
            <ModalHeader title="Assign shift" close={() => !submitting && setAssignOpen(false)} />
            <div className="sp-modal-body">
              <p className="text-muted small mb-3">For {formatDayLabel(dayKey)}</p>

              <label className="form-label fw-semibold" htmlFor="shift-who">
                Who
              </label>
              <select
                id="shift-who"
                className="form-select mb-3"
                value={staffId}
                onChange={(e) => setStaffId(e.target.value)}
                required
              >
                {staffOptions.length === 0 ? <option value="">No staff available</option> : null}
                {staffOptions.map((s) => (
                  <option key={s.staffId} value={s.staffId}>
                    {s.name} ({s.role})
                  </option>
                ))}
              </select>

              <label className="form-label fw-semibold" htmlFor="shift-where">
                Where
              </label>
              <select
                id="shift-where"
                className="form-select mb-3"
                value={buildingId}
                onChange={(e) => setBuildingId(e.target.value)}
                required
              >
                {buildingOptions.length === 0 ? <option value="">No buildings</option> : null}
                {buildingOptions.map((b) => (
                  <option key={b.buildingId} value={b.buildingId}>
                    {b.code} — {b.name}
                  </option>
                ))}
              </select>

              <div className="form-label fw-semibold">When</div>
              <div className="sp-shift-preset-row mb-2">
                <button
                  type="button"
                  className={`btn ${preset === 'morning' ? 'sp-btn-teal' : 'btn-outline-secondary'}`}
                  onClick={() => setPreset('morning')}
                >
                  Morning
                  <span className="d-block small fw-normal">06:00 – 14:00</span>
                </button>
                <button
                  type="button"
                  className={`btn ${preset === 'afternoon' ? 'sp-btn-teal' : 'btn-outline-secondary'}`}
                  onClick={() => setPreset('afternoon')}
                >
                  Afternoon
                  <span className="d-block small fw-normal">14:00 – 22:00</span>
                </button>
              </div>
            </div>
            <ModalFooter busy={submitting} close={() => setAssignOpen(false)} label="Assign" />
          </form>
        </Modal>
      )}

      {removeTarget && (
        <Modal onClose={() => setRemoveTarget(null)}>
          <ModalHeader title="Remove shift" close={() => setRemoveTarget(null)} />
          <div className="sp-modal-body">
            <p>
              Remove <strong>{removeTarget.staffName}</strong> from this shift?
            </p>
          </div>
          <div className="sp-modal-footer">
            <button type="button" className="btn btn-outline-secondary" onClick={() => setRemoveTarget(null)}>
              Keep
            </button>
            <button
              type="button"
              className="btn btn-danger"
              disabled={actionId === removeTarget.assignmentId}
              onClick={() => void confirmRemove()}
            >
              Remove
            </button>
          </div>
        </Modal>
      )}
    </AdminLayout>
  )
}
