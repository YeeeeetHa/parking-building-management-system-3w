import { Fragment, useCallback, useEffect, useMemo, useState, type FormEvent } from 'react'
import { ApiError } from './adminApi'
import { AdminLayout, Alert, Modal, ModalFooter, ModalHeader } from './adminShared'
import {
  addDays,
  bulkAssign,
  cancelAssignment,
  copyWeek,
  createAssignment,
  detectPreset,
  effectiveOf,
  formatDayShort,
  parseDateKey,
  formatWeekLabel,
  listAssignableStaff,
  listAssignmentAreas,
  listAssignmentBuildings,
  listAssignmentFloors,
  listAssignmentsForRange,
  shiftRange,
  startOfWeek,
  statusLabel,
  toDateKey,
  weekDays,
  type AssignableStaff,
  type AssignmentArea,
  type AssignmentBuilding,
  type AssignmentFloor,
  type EffectiveStatus,
  type ShiftPreset,
  type StaffAssignment,
} from './shiftAssignmentApi'

type AlertState = { message: string; type: 'danger' | 'success' }

const PRESET_ROWS: Array<{ key: ShiftPreset; title: string; time: string }> = [
  { key: 'morning', title: 'Morning', time: '06:00–14:00' },
  { key: 'afternoon', title: 'Afternoon', time: '14:00–22:00' },
  { key: 'night', title: 'Night', time: '22:00–06:00' },
]

function statusClass(status: EffectiveStatus | string): string {
  const upper = (status || '').toUpperCase()
  if (upper === 'WAITING' || upper === 'SCHEDULED') return 'status-scheduled'
  if (upper === 'ON_DUTY' || upper === 'ACTIVE') return 'status-active'
  if (upper === 'DONE' || upper === 'COMPLETED') return 'status-completed'
  if (upper === 'REMOVED' || upper === 'CANCELLED') return 'status-cancelled'
  return ''
}

export default function ShiftAssignmentPage() {
  const today = toDateKey(new Date())
  const [weekStart, setWeekStart] = useState(() => startOfWeek(today))
  const [buildingFilter, setBuildingFilter] = useState('')
  const [rows, setRows] = useState<StaffAssignment[]>([])
  const [loading, setLoading] = useState(true)
  const [alert, setAlert] = useState<AlertState>({ message: '', type: 'success' })
  const [mobileDay, setMobileDay] = useState(today)

  const [staffOptions, setStaffOptions] = useState<AssignableStaff[]>([])
  const [buildingOptions, setBuildingOptions] = useState<AssignmentBuilding[]>([])
  const [floorOptions, setFloorOptions] = useState<AssignmentFloor[]>([])
  const [areaOptions, setAreaOptions] = useState<AssignmentArea[]>([])

  const [assignOpen, setAssignOpen] = useState(false)
  const [quickOpen, setQuickOpen] = useState(false)
  const [copyOpen, setCopyOpen] = useState(false)
  const [removeTarget, setRemoveTarget] = useState<StaffAssignment | null>(null)
  const [submitting, setSubmitting] = useState(false)

  const [staffId, setStaffId] = useState('')
  const [buildingId, setBuildingId] = useState('')
  const [floorId, setFloorId] = useState('')
  const [areaId, setAreaId] = useState('')
  const [preset, setPreset] = useState<ShiftPreset>('morning')
  const [assignDate, setAssignDate] = useState(today)
  const [customStart, setCustomStart] = useState('08:00')
  const [customEnd, setCustomEnd] = useState('16:00')

  const [quickStaffIds, setQuickStaffIds] = useState<number[]>([])
  const [quickDates, setQuickDates] = useState<string[]>([])
  const [quickPreset, setQuickPreset] = useState<ShiftPreset>('morning')
  const [quickBuildingId, setQuickBuildingId] = useState('')
  const [quickFloorId, setQuickFloorId] = useState('')
  const [quickAreaId, setQuickAreaId] = useState('')
  const [quickFloors, setQuickFloors] = useState<AssignmentFloor[]>([])
  const [quickAreas, setQuickAreas] = useState<AssignmentArea[]>([])

  const days = useMemo(() => weekDays(weekStart), [weekStart])
  const weekEnd = days[6]

  const showAlert = useCallback((message: string, type: AlertState['type']) => {
    setAlert({ message, type })
  }, [])

  useEffect(() => {
    if (!alert.message) return
    const timer = window.setTimeout(() => setAlert((v) => ({ ...v, message: '' })), 4000)
    return () => window.clearTimeout(timer)
  }, [alert.message])

  const loadWeek = useCallback(
    async (silent = false) => {
      if (!silent) setLoading(true)
      try {
        const data = await listAssignmentsForRange(weekStart, weekEnd)
        setRows(data)
      } catch (error) {
        showAlert(error instanceof Error ? error.message : 'Could not load shifts.', 'danger')
      } finally {
        if (!silent) setLoading(false)
      }
    },
    [weekStart, weekEnd, showAlert]
  )

  useEffect(() => {
    void loadWeek()
  }, [loadWeek])

  useEffect(() => {
    if (!days.includes(mobileDay)) {
      setMobileDay(days.includes(today) ? today : days[0])
    }
  }, [days, mobileDay, today])

  useEffect(() => {
    let mounted = true
    Promise.all([listAssignableStaff(), listAssignmentBuildings()])
      .then(([staff, buildings]) => {
        if (!mounted) return
        setStaffOptions(staff)
        setBuildingOptions(buildings)
        if (staff.length) setStaffId(String(staff[0].staffId))
        if (buildings.length) {
          setBuildingId(String(buildings[0].buildingId))
          setQuickBuildingId(String(buildings[0].buildingId))
        }
      })
      .catch((error) => {
        if (mounted) showAlert(error instanceof Error ? error.message : 'Could not load options.', 'danger')
      })
    return () => {
      mounted = false
    }
  }, [showAlert])

  useEffect(() => {
    if (!buildingId) {
      setFloorOptions([])
      setFloorId('')
      return
    }
    void listAssignmentFloors(Number(buildingId)).then((floors) => {
      setFloorOptions(floors)
      setFloorId(floors[0] ? String(floors[0].floorId) : '')
    })
  }, [buildingId])

  useEffect(() => {
    if (!floorId) {
      setAreaOptions([])
      setAreaId('')
      return
    }
    void listAssignmentAreas(Number(floorId)).then((areas) => {
      setAreaOptions(areas)
      setAreaId('')
    })
  }, [floorId])

  useEffect(() => {
    if (!quickBuildingId) {
      setQuickFloors([])
      setQuickFloorId('')
      return
    }
    void listAssignmentFloors(Number(quickBuildingId)).then((floors) => {
      setQuickFloors(floors)
      setQuickFloorId(floors[0] ? String(floors[0].floorId) : '')
    })
  }, [quickBuildingId])

  useEffect(() => {
    if (!quickFloorId) {
      setQuickAreas([])
      setQuickAreaId('')
      return
    }
    void listAssignmentAreas(Number(quickFloorId)).then((areas) => {
      setQuickAreas(areas)
      setQuickAreaId('')
    })
  }, [quickFloorId])

  const visibleRows = useMemo(() => {
    return rows.filter((row) => {
      if (effectiveOf(row) === 'REMOVED') return false
      if (buildingFilter && String(row.buildingId) !== buildingFilter) return false
      return true
    })
  }, [rows, buildingFilter])

  const cellItems = (dateKey: string, rowPreset: ShiftPreset | 'other') =>
    visibleRows.filter((row) => {
      const key = row.startAt.slice(0, 10)
      const detected = detectPreset(row.startAt, row.endAt)
      if (rowPreset === 'other') return key === dateKey && detected === 'other'
      return key === dateKey && detected === rowPreset
    })

  const openCell = (dateKey: string, rowPreset: ShiftPreset | 'other') => {
    setAssignDate(dateKey)
    setPreset(rowPreset === 'other' ? 'custom' : rowPreset)
    setAssignOpen(true)
  }

  const lockedPreset = PRESET_ROWS.find((row) => row.key === preset)
  const assignDayLabel = `${formatDayShort(assignDate).weekday} ${formatDayShort(assignDate).date}`
  const assignTitle = preset === 'custom' ? 'Assign custom hours' : `Assign ${lockedPreset?.title ?? 'shift'}`

  const handleAssign = async (event: FormEvent) => {
    event.preventDefault()
    const sid = Number(staffId)
    const bid = Number(buildingId)
    const fid = Number(floorId)
    if (!sid || !bid || !fid) {
      showAlert('Choose staff, building, and floor.', 'danger')
      return
    }
    setSubmitting(true)
    try {
      const range = shiftRange(assignDate, preset, { startTime: customStart, endTime: customEnd })
      await createAssignment({
        staffId: sid,
        buildingId: bid,
        floorId: fid,
        areaId: areaId ? Number(areaId) : null,
        startAt: range.startAt,
        endAt: range.endAt,
      })
      setAssignOpen(false)
      showAlert('Shift assigned.', 'success')
      await loadWeek(true)
    } catch (error) {
      showAlert(error instanceof ApiError ? error.message : error instanceof Error ? error.message : 'Could not assign.', 'danger')
    } finally {
      setSubmitting(false)
    }
  }

  const handleQuick = async (event: FormEvent) => {
    event.preventDefault()
    if (!quickStaffIds.length || !quickDates.length || !quickBuildingId || !quickFloorId) {
      showAlert('Pick at least one person, one day, a building, and a floor.', 'danger')
      return
    }
    setSubmitting(true)
    try {
      const result = await bulkAssign({
        staffIds: quickStaffIds,
        dates: quickDates,
        preset: quickPreset,
        buildingId: Number(quickBuildingId),
        floorId: Number(quickFloorId),
        areaId: quickAreaId ? Number(quickAreaId) : null,
      })
      setQuickOpen(false)
      showAlert(`Assigned ${result.created} shift${result.created === 1 ? '' : 's'}${result.skipped ? `, skipped ${result.skipped}` : ''}.`, result.created ? 'success' : 'danger')
      await loadWeek(true)
    } catch (error) {
      showAlert(error instanceof Error ? error.message : 'Quick assign failed.', 'danger')
    } finally {
      setSubmitting(false)
    }
  }

  const handleCopyWeek = async () => {
    setSubmitting(true)
    try {
      const result = await copyWeek(addDays(weekStart, -7), weekStart)
      setCopyOpen(false)
      showAlert(`Copied ${result.created} shift${result.created === 1 ? '' : 's'}${result.skipped ? `, skipped ${result.skipped}` : ''}.`, result.created ? 'success' : 'danger')
      await loadWeek(true)
    } catch (error) {
      showAlert(error instanceof Error ? error.message : 'Copy week failed.', 'danger')
    } finally {
      setSubmitting(false)
    }
  }

  const confirmRemove = async () => {
    if (!removeTarget) return
    setSubmitting(true)
    try {
      await cancelAssignment(removeTarget.assignmentId)
      setRemoveTarget(null)
      showAlert('Shift removed.', 'success')
      await loadWeek(true)
    } catch (error) {
      showAlert(error instanceof Error ? error.message : 'Could not remove shift.', 'danger')
    } finally {
      setSubmitting(false)
    }
  }

  const toggleQuickStaff = (id: number) => {
    setQuickStaffIds((current) => (current.includes(id) ? current.filter((x) => x !== id) : [...current, id]))
  }

  const toggleQuickDate = (key: string) => {
    setQuickDates((current) => (current.includes(key) ? current.filter((x) => x !== key) : [...current, key]))
  }

  const renderChip = (item: StaffAssignment) => {
    const effective = effectiveOf(item)
    return (
      <button
        key={item.assignmentId}
        type="button"
        className={`sp-shift-chip ${statusClass(effective)}`}
        title={`${item.staffName} · ${item.buildingCode}${item.floorCode ? ` · ${item.floorCode}` : ''} · ${statusLabel(effective)}`}
        onClick={() => setRemoveTarget(item)}
      >
        <span className="sp-shift-chip-name">{item.staffName.split(' ').slice(-1)[0] || item.staffName}</span>
        <span className="sp-shift-chip-floor">{item.floorCode || item.buildingCode}</span>
      </button>
    )
  }

  const renderCell = (dateKey: string, rowPreset: ShiftPreset | 'other', cellKey: string) => {
    const items = cellItems(dateKey, rowPreset)
    return (
      <div key={cellKey} className="sp-week-cell">
        {items.map(renderChip)}
        <button
          type="button"
          className="sp-week-add"
          aria-label={`Assign ${rowPreset} on ${dateKey}`}
          onClick={() => openCell(dateKey, rowPreset)}
        >
          +
        </button>
      </div>
    )
  }

  const renderMobileDay = (dateKey: string) => (
    <div className="sp-week-mobile-day">
      {PRESET_ROWS.map((row) => (
        <div key={row.key} className="sp-shift-column mb-3">
          <div className="sp-shift-column-header">
            <div>
              <strong>{row.title}</strong>
              <div className="text-muted small">{row.time}</div>
            </div>
            <button type="button" className="btn btn-sm btn-outline-secondary" onClick={() => openCell(dateKey, row.key)}>
              +
            </button>
          </div>
          <div className="sp-week-cell">{cellItems(dateKey, row.key).map(renderChip)}</div>
        </div>
      ))}
      <div className="sp-shift-column">
        <div className="sp-shift-column-header">
          <div>
            <strong>Other</strong>
            <div className="text-muted small">Custom hours</div>
          </div>
          <button type="button" className="btn btn-sm btn-outline-secondary" onClick={() => openCell(dateKey, 'other')}>
            +
          </button>
        </div>
        <div className="sp-week-cell">{cellItems(dateKey, 'other').map(renderChip)}</div>
      </div>
    </div>
  )

  return (
    <AdminLayout>
      <div className="sp-page-header">
        <div>
          <h1>Shift schedule</h1>
          <p>See the whole week. Click + to assign, click a name to remove.</p>
        </div>
        <div className="sp-page-header-action d-flex gap-2">
          <button type="button" className="btn btn-outline-secondary" onClick={() => {
            setQuickDates(days.filter((d) => {
              const weekday = parseDateKey(d).getDay()
              return weekday !== 0 && weekday !== 6
            }))
            setQuickStaffIds([])
            setQuickOpen(true)
          }}>
            Quick assign
          </button>
          <button type="button" className="btn sp-btn-teal" onClick={() => setCopyOpen(true)}>
            Copy previous week
          </button>
        </div>
      </div>

      {alert.message ? <Alert message={alert.message} type={alert.type} /> : null}

      <div className="sp-shift-legend" aria-label="Shift status colors">
        <span className="sp-shift-legend-item">
          <span className={`sp-shift-legend-swatch ${statusClass('WAITING')}`} />
          Waiting — before start
        </span>
        <span className="sp-shift-legend-item">
          <span className={`sp-shift-legend-swatch ${statusClass('ON_DUTY')}`} />
          On duty — during the shift
        </span>
        <span className="sp-shift-legend-item">
          <span className={`sp-shift-legend-swatch ${statusClass('DONE')}`} />
          Done — after end
        </span>
      </div>

      <div className="sp-shift-day-nav">
        <button type="button" className="btn btn-outline-secondary btn-sm" onClick={() => setWeekStart((w) => addDays(w, -7))}>
          <i className="bi bi-chevron-left" /> Prev week
        </button>
        <div className="sp-shift-day-label">
          <strong>Week of {formatWeekLabel(weekStart)}</strong>
        </div>
        <button type="button" className="btn btn-outline-secondary btn-sm" onClick={() => setWeekStart((w) => addDays(w, 7))}>
          Next week <i className="bi bi-chevron-right" />
        </button>
        <select
          className="form-select form-select-sm"
          style={{ maxWidth: 220 }}
          value={buildingFilter}
          onChange={(e) => setBuildingFilter(e.target.value)}
        >
          <option value="">All buildings</option>
          {buildingOptions.map((b) => (
            <option key={b.buildingId} value={b.buildingId}>{b.code} — {b.name}</option>
          ))}
        </select>
      </div>

      {loading ? (
        <div className="text-muted py-4">Loading week…</div>
      ) : (
        <>
          <div className="sp-week-grid-wrap d-none d-lg-block">
            <div className="sp-week-grid">
              <div className="sp-week-corner" />
              {days.map((key) => {
                const label = formatDayShort(key)
                return (
                  <div key={key} className={`sp-week-dayhead${key === today ? ' is-today' : ''}`}>
                    <div>{label.weekday}</div>
                    <strong>{label.date}</strong>
                  </div>
                )
              })}
              {PRESET_ROWS.map((row) => (
                <Fragment key={row.key}>
                  <div className="sp-week-rowhead">
                    <strong>{row.title}</strong>
                    <div className="text-muted small">{row.time}</div>
                  </div>
                  {days.map((key) => renderCell(key, row.key, `${row.key}-${key}`))}
                </Fragment>
              ))}
              <Fragment key="other">
                <div className="sp-week-rowhead">
                  <strong>Other</strong>
                  <div className="text-muted small">Custom hours</div>
                </div>
                {days.map((key) => renderCell(key, 'other', `other-${key}`))}
              </Fragment>
            </div>
          </div>

          <div className="d-lg-none">
            <div className="sp-week-mobile-tabs mb-3">
              {days.map((key) => {
                const label = formatDayShort(key)
                return (
                  <button
                    key={key}
                    type="button"
                    className={`btn btn-sm ${mobileDay === key ? 'sp-btn-teal' : 'btn-outline-secondary'}`}
                    onClick={() => setMobileDay(key)}
                  >
                    {label.weekday}<br />{label.date}
                  </button>
                )
              })}
            </div>
            {renderMobileDay(mobileDay)}
          </div>
        </>
      )}

      {assignOpen && (
        <Modal onClose={() => !submitting && setAssignOpen(false)}>
          <form onSubmit={(e) => void handleAssign(e)}>
            <ModalHeader title={assignTitle} close={() => !submitting && setAssignOpen(false)} />
            <div className="sp-modal-body">
              <div className="sp-shift-locked mb-3">
                <strong>{preset === 'custom' ? 'Custom hours' : lockedPreset?.title}</strong>
                <span>
                  {assignDayLabel}
                  {preset !== 'custom' && lockedPreset ? ` · ${lockedPreset.time}` : ''}
                </span>
              </div>
              {preset === 'custom' ? (
                <div className="d-flex gap-2 mb-3">
                  <div className="flex-grow-1">
                    <label className="form-label small" htmlFor="custom-start">Start</label>
                    <input id="custom-start" type="time" className="form-control" value={customStart} onChange={(e) => setCustomStart(e.target.value)} required />
                  </div>
                  <div className="flex-grow-1">
                    <label className="form-label small" htmlFor="custom-end">End</label>
                    <input id="custom-end" type="time" className="form-control" value={customEnd} onChange={(e) => setCustomEnd(e.target.value)} required />
                  </div>
                </div>
              ) : null}
              {renderWhoWhereFloor(
                staffId, setStaffId, staffOptions,
                buildingId, setBuildingId, buildingOptions,
                floorId, setFloorId, floorOptions,
                areaId, setAreaId, areaOptions,
                { idPrefix: 'assign' },
              )}
            </div>
            <ModalFooter busy={submitting} close={() => setAssignOpen(false)} label="Assign" />
          </form>
        </Modal>
      )}

      {quickOpen && (
        <Modal onClose={() => !submitting && setQuickOpen(false)}>
          <form onSubmit={(e) => void handleQuick(e)}>
            <ModalHeader title="Quick assign" close={() => !submitting && setQuickOpen(false)} />
            <div className="sp-modal-body">
              <div className="form-label fw-semibold">Days this week</div>
              <div className="d-flex flex-wrap gap-2 mb-3">
                {days.map((key) => (
                  <button
                    key={key}
                    type="button"
                    className={`btn btn-sm ${quickDates.includes(key) ? 'sp-btn-teal' : 'btn-outline-secondary'}`}
                    onClick={() => toggleQuickDate(key)}
                  >
                    {formatDayShort(key).weekday}
                  </button>
                ))}
              </div>
              <div className="form-label fw-semibold">Shift</div>
              <div className="sp-shift-preset-row mb-3">
                {PRESET_ROWS.map((row) => (
                  <button key={row.key} type="button" className={`btn ${quickPreset === row.key ? 'sp-btn-teal' : 'btn-outline-secondary'}`} onClick={() => setQuickPreset(row.key)}>
                    {row.title}
                  </button>
                ))}
              </div>
              {renderWhoWhereFloor(
                '', () => undefined, staffOptions,
                quickBuildingId, setQuickBuildingId, buildingOptions,
                quickFloorId, setQuickFloorId, quickFloors,
                quickAreaId, setQuickAreaId, quickAreas,
                { hideWho: true, idPrefix: 'quick' },
              )}
              <div className="form-label fw-semibold">Who</div>
              <div className="sp-quick-staff-list">
                {staffOptions.map((s) => (
                  <label key={s.staffId} className="sp-quick-staff-item">
                    <input
                      type="checkbox"
                      checked={quickStaffIds.includes(s.staffId)}
                      onChange={() => toggleQuickStaff(s.staffId)}
                    />
                    {s.name} <span className="text-muted">({s.role})</span>
                  </label>
                ))}
              </div>
            </div>
            <ModalFooter busy={submitting} close={() => setQuickOpen(false)} label="Assign all" />
          </form>
        </Modal>
      )}

      {copyOpen && (
        <Modal onClose={() => !submitting && setCopyOpen(false)}>
          <ModalHeader title="Copy previous week" close={() => setCopyOpen(false)} />
          <div className="sp-modal-body">
            <p>
              Copy shifts from <strong>{formatWeekLabel(addDays(weekStart, -7))}</strong> into{' '}
              <strong>{formatWeekLabel(weekStart)}</strong>? Overlapping people will be skipped.
            </p>
          </div>
          <div className="sp-modal-footer">
            <button type="button" className="btn btn-outline-secondary" onClick={() => setCopyOpen(false)}>Cancel</button>
            <button type="button" className="btn sp-btn-teal" disabled={submitting} onClick={() => void handleCopyWeek()}>
              {submitting ? 'Copying…' : 'Copy week'}
            </button>
          </div>
        </Modal>
      )}

      {removeTarget && (
        <Modal onClose={() => setRemoveTarget(null)}>
          <ModalHeader title="Remove shift" close={() => setRemoveTarget(null)} />
          <div className="sp-modal-body">
            <p>
              Remove <strong>{removeTarget.staffName}</strong> from {removeTarget.buildingCode}
              {removeTarget.floorCode ? ` / ${removeTarget.floorCode}` : ''}?
            </p>
          </div>
          <div className="sp-modal-footer">
            <button type="button" className="btn btn-outline-secondary" onClick={() => setRemoveTarget(null)}>Keep</button>
            <button type="button" className="btn btn-danger" disabled={submitting} onClick={() => void confirmRemove()}>Remove</button>
          </div>
        </Modal>
      )}
    </AdminLayout>
  )
}

function renderWhoWhereFloor(
  staffId: string,
  setStaffId: (v: string) => void,
  staffOptions: AssignableStaff[],
  buildingId: string,
  setBuildingId: (v: string) => void,
  buildingOptions: AssignmentBuilding[],
  floorId: string,
  setFloorId: (v: string) => void,
  floorOptions: AssignmentFloor[],
  areaId: string,
  setAreaId: (v: string) => void,
  areaOptions: AssignmentArea[],
  options?: { hideWho?: boolean; idPrefix?: string },
) {
  const prefix = options?.idPrefix || 'shift'
  return (
    <>
      {!options?.hideWho ? (
        <>
          <label className="form-label fw-semibold" htmlFor={`${prefix}-who`}>Who</label>
          <select id={`${prefix}-who`} className="form-select mb-3" value={staffId} onChange={(e) => setStaffId(e.target.value)} required>
            {staffOptions.map((s) => (
              <option key={s.staffId} value={s.staffId}>{s.name} ({s.role})</option>
            ))}
          </select>
        </>
      ) : null}
      <label className="form-label fw-semibold" htmlFor={`${prefix}-where`}>Building</label>
      <select id={`${prefix}-where`} className="form-select mb-3" value={buildingId} onChange={(e) => setBuildingId(e.target.value)} required>
        {buildingOptions.map((b) => (
          <option key={b.buildingId} value={b.buildingId}>{b.code} — {b.name}</option>
        ))}
      </select>
      <label className="form-label fw-semibold" htmlFor={`${prefix}-floor`}>Floor</label>
      <select id={`${prefix}-floor`} className="form-select mb-3" value={floorId} onChange={(e) => setFloorId(e.target.value)} required>
        {floorOptions.length === 0 ? <option value="">No floors</option> : null}
        {floorOptions.map((f) => (
          <option key={f.floorId} value={f.floorId}>{f.floorCode}{f.name ? ` — ${f.name}` : ''}</option>
        ))}
      </select>
      <label className="form-label fw-semibold" htmlFor={`${prefix}-area`}>Area <span className="text-muted fw-normal">(optional)</span></label>
      <select id={`${prefix}-area`} className="form-select mb-3" value={areaId} onChange={(e) => setAreaId(e.target.value)}>
        <option value="">Any area</option>
        {areaOptions.map((a) => (
          <option key={a.areaId} value={a.areaId}>{a.areaCode}</option>
        ))}
      </select>
    </>
  )
}
