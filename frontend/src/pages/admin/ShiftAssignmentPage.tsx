import { Fragment, useCallback, useEffect, useMemo, useState, type FormEvent } from 'react'
import { ApiError } from './adminApi'
import { Alert, Modal, ModalHeader } from './adminShared'
import {
  addDays,
  bulkAssign,
  cancelAssignment,
  cellHoursDiffer,
  copyWeek,
  createAssignment,
  effectiveOf,
  formatBoardTemplateHours,
  formatDayShort,
  formatRangeClock,
  formatTemplateHours,
  formatWeekLabel,
  listAvailable,
  listBoard,
  listShiftTemplates,
  shiftDisplayName,
  shortShiftName,
  shortStaffName,
  skipReasonLabel,
  startOfWeek,
  statusLabel,
  toDateKey,
  updateAssignment,
  weekDays,
  type AvailableResponse,
  type BoardCell,
  type BoardResponse,
  type BoardTemplate,
  type BulkAssignResult,
  type EffectiveStatus,
  type ShiftTemplate,
  type StaffAssignment,
} from './shiftAssignmentApi'

type AlertState = { message: string; type: 'danger' | 'success' }
type ViewMode = 'coverage' | 'staff'
type DatePreset = 'week' | 'weekdays' | 'custom'

function weekdayKeys(days: string[]): string[] {
  return days.slice(0, 5)
}

function datesMatch(left: string[], right: string[]): boolean {
  if (left.length !== right.length) return false
  const sortedRight = [...right].sort()
  return [...left].sort().every((key, index) => key === sortedRight[index])
}

function statusClass(status: EffectiveStatus | string): string {
  const upper = (status || '').toUpperCase()
  if (upper === 'WAITING' || upper === 'SCHEDULED') return 'status-scheduled'
  if (upper === 'ON_DUTY' || upper === 'ACTIVE') return 'status-active'
  if (upper === 'DONE' || upper === 'COMPLETED') return 'status-completed'
  if (upper === 'REMOVED' || upper === 'CANCELLED') return 'status-cancelled'
  return ''
}

function canRemove(row: StaffAssignment): boolean {
  return effectiveOf(row) === 'WAITING'
}

function assignmentDateLabel(row: StaffAssignment): string {
  const key = String(row.startAt || '').slice(0, 10)
  if (!key) return ''
  const day = formatDayShort(key)
  return `${day.weekday} ${day.date}`
}

function cellPhaseOf(cell: BoardCell): string {
  if (cell.phase) return String(cell.phase).toUpperCase()
  const start = Date.parse(String(cell.startAt || '').replace(' ', 'T'))
  const end = Date.parse(String(cell.endAt || '').replace(' ', 'T'))
  const now = Date.now()
  if (Number.isFinite(start) && now < start) return 'UPCOMING'
  if (Number.isFinite(end) && now >= end) return 'ENDED'
  return 'LIVE'
}

function cellAssignable(cell: BoardCell | undefined): boolean {
  if (!cell) return false
  if (cellPhaseOf(cell) !== 'UPCOMING') return false
  if ((cell.status || 'OPEN').toUpperCase() !== 'OPEN') return false
  if (typeof cell.assignable === 'boolean') return cell.assignable
  return true
}

function emptyBoard(): BoardResponse {
  return {
    templates: [],
    staff: [],
    summary: { open: 0, filled: 0, missed: 0, total: 0, staffWithNoShifts: 0 },
    cells: [],
    unmatched: [],
  }
}

function cellMapKey(date: string | undefined, templateId: number | undefined): string {
  return `${String(date || '').slice(0, 10)}|${templateId}`
}

function normalizeBoard(data: BoardResponse): BoardResponse {
  const cells = Array.isArray(data.cells) ? data.cells : []
  return {
    ...data,
    templates: Array.isArray(data.templates) ? data.templates : [],
    staff: Array.isArray(data.staff) ? data.staff : [],
    cells: cells.filter(Boolean).map((cell) => ({
      ...cell,
      date: String(cell.date || '').slice(0, 10),
      assignments: Array.isArray(cell.assignments) ? cell.assignments : [],
    })),
    unmatched: Array.isArray(data.unmatched) ? data.unmatched : [],
    summary: data.summary || { open: 0, filled: 0, missed: 0, total: 0, staffWithNoShifts: 0 },
  }
}

export default function ShiftAssignmentPage() {
  const today = toDateKey(new Date())
  const [weekStart, setWeekStart] = useState(() => startOfWeek(today))
  const [board, setBoard] = useState<BoardResponse>(emptyBoard)
  const [loading, setLoading] = useState(true)
  const [boardError, setBoardError] = useState('')
  const [alert, setAlert] = useState<AlertState>({ message: '', type: 'success' })
  const [view, setView] = useState<ViewMode>('coverage')
  const [shiftFilter, setShiftFilter] = useState('')
  const [openOnly, setOpenOnly] = useState(false)
  const [mobileDay, setMobileDay] = useState(today)
  const [submitting, setSubmitting] = useState(false)

  const [fillCell, setFillCell] = useState<BoardCell | null>(null)
  const [replaceRow, setReplaceRow] = useState<StaffAssignment | null>(null)
  const [fillNote, setFillNote] = useState('')
  const [available, setAvailable] = useState<AvailableResponse>({ available: [], busy: [] })
  const [availableLoading, setAvailableLoading] = useState(false)
  const [availableSearch, setAvailableSearch] = useState('')
  const [busyOpen, setBusyOpen] = useState(false)
  const [pickedStaffId, setPickedStaffId] = useState('')
  const [idleStaffOnly, setIdleStaffOnly] = useState(false)

  const [removeRows, setRemoveRows] = useState<StaffAssignment[]>([])
  const [copyOpen, setCopyOpen] = useState(false)
  const [copyResult, setCopyResult] = useState<BulkAssignResult | null>(null)
  const [patternOpen, setPatternOpen] = useState(false)
  const [patternResult, setPatternResult] = useState<BulkAssignResult | null>(null)
  const [patternStaffId, setPatternStaffId] = useState('')
  const [patternTemplateId, setPatternTemplateId] = useState('')
  const [patternPreset, setPatternPreset] = useState<DatePreset>('weekdays')
  const [patternDates, setPatternDates] = useState<string[]>([])
  const [manageOpen, setManageOpen] = useState(false)
  const [templates, setTemplates] = useState<ShiftTemplate[]>([])
  const [viewingTemplate, setViewingTemplate] = useState<ShiftTemplate | null>(null)

  const days = useMemo(() => weekDays(weekStart), [weekStart])
  const weekEnd = days[6]
  const weekIsOver = weekEnd < today
  const currentWeekStart = startOfWeek(today)
  const isCurrentWeek = weekStart === currentWeekStart

  const showAlert = useCallback((message: string, type: AlertState['type']) => {
    setAlert({ message, type })
  }, [])

  useEffect(() => {
    if (!alert.message) return
    const timer = window.setTimeout(() => setAlert((v) => ({ ...v, message: '' })), 4000)
    return () => window.clearTimeout(timer)
  }, [alert.message])

  useEffect(() => {
    if (!days.includes(mobileDay)) {
      setMobileDay(days.includes(today) ? today : days[0])
    }
  }, [days, mobileDay, today])

  const loadBoard = useCallback(
    async (silent = false) => {
      if (!silent) setLoading(true)
      try {
        const data = await listBoard(weekStart, weekEnd)
        setBoardError('')
        setBoard(normalizeBoard(data))
      } catch (error) {
        setBoard(emptyBoard())
        const message = error instanceof Error ? error.message : 'Could not load the week board.'
        setBoardError(message)
        showAlert(message, 'danger')
      } finally {
        if (!silent) setLoading(false)
      }
    },
    [weekStart, weekEnd, showAlert]
  )

  useEffect(() => {
    void loadBoard()
  }, [loadBoard])

  useEffect(() => {
    setOpenOnly(false)
    setIdleStaffOnly(false)
  }, [weekStart])

  useEffect(() => {
    if (!patternOpen || patternResult) return
    if (patternPreset === 'week') {
      setPatternDates(days)
      return
    }
    if (patternPreset === 'weekdays') {
      setPatternDates(weekdayKeys(days))
      return
    }
    setPatternDates((prev) => prev.filter((key) => days.includes(key)))
  }, [days, patternOpen, patternPreset, patternResult])

  const visibleTemplates = useMemo(() => {
    if (!shiftFilter) return board.templates
    return board.templates.filter((row) => String(row.shiftTemplateId) === shiftFilter)
  }, [board.templates, shiftFilter])

  const visibleStaff = useMemo(() => {
    if (!idleStaffOnly) return board.staff
    return board.staff.filter((person) => person.shiftsThisWeek === 0)
  }, [board.staff, idleStaffOnly])

  const filteredAvailable = useMemo(() => {
    const rows = Array.isArray(available.available) ? available.available : []
    const query = availableSearch.trim().toLowerCase()
    if (!query) return rows
    return rows.filter((person) => {
      const name = (person.name || '').toLowerCase()
      const role = (person.role || '').toLowerCase()
      return name.includes(query) || role.includes(query)
    })
  }, [available.available, availableSearch])

  const cellMap = useMemo(() => {
    const map = new Map<string, BoardCell>()
    board.cells.forEach((cell) => {
      if (!cell) return
      map.set(cellMapKey(cell.date, cell.shiftTemplateId), cell)
    })
    return map
  }, [board.cells])

  const activeTemplates = useMemo(
    () => (Array.isArray(board.templates) ? board.templates : []).filter((row) => row && row.isActive),
    [board.templates],
  )

  const staffByDay = useMemo(() => {
    const map = new Map<string, StaffAssignment[]>()
    const push = (row: StaffAssignment, dateKey: string) => {
      if (!row) return
      const key = `${row.staffId}|${String(dateKey || '').slice(0, 10)}`
      const current = map.get(key) || []
      current.push(row)
      map.set(key, current)
    }
    board.cells.forEach((cell) => {
      const assignments = cell?.assignments
      if (!Array.isArray(assignments)) return
      assignments.forEach((row) => push(row, cell.date))
    })
    board.unmatched.forEach((row) => push(row, String(row?.startAt || '').slice(0, 10)))
    return map
  }, [board.cells, board.unmatched])

  const sortedUnmatched = useMemo(() => {
    return [...board.unmatched].sort((a, b) =>
      String(a.startAt || '').localeCompare(String(b.startAt || '')),
    )
  }, [board.unmatched])

  const getCell = (dateKey: string, templateId: number) =>
    cellMap.get(cellMapKey(dateKey, templateId))

  const patternStaff = board.staff.find((row) => String(row.staffId) === patternStaffId)
  const patternTemplate = activeTemplates.find((row) => String(row.shiftTemplateId) === patternTemplateId)
  const patternDayPreview = (Array.isArray(patternDates) ? [...patternDates] : [])
    .sort()
    .map((key) => formatDayShort(key).weekday)
    .join(', ')
  const fillTemplate = fillCell
    ? board.templates.find((row) => row.shiftTemplateId === fillCell.shiftTemplateId)
    : undefined
  const fillOpen = Boolean(fillCell || replaceRow)

  const resetFill = () => {
    setFillCell(null)
    setReplaceRow(null)
    setFillNote('')
    setAvailableSearch('')
    setPickedStaffId('')
    setBusyOpen(false)
    setAvailable({ available: [], busy: [] })
  }

  const loadAvailableFor = (startAt: string, endAt: string, shiftTemplateId?: number | null) => {
    setPickedStaffId('')
    setBusyOpen(false)
    setAvailableSearch('')
    setAvailable({ available: [], busy: [] })
    setAvailableLoading(true)
    listAvailable({
      startAt,
      endAt,
      shiftTemplateId: shiftTemplateId || undefined,
      weekFrom: weekStart,
      weekTo: weekEnd,
    })
      .then((data) => setAvailable({
        available: Array.isArray(data.available) ? data.available : [],
        busy: Array.isArray(data.busy) ? data.busy : [],
      }))
      .catch((error) => {
        showAlert(error instanceof Error ? error.message : 'Could not load available staff.', 'danger')
      })
      .finally(() => setAvailableLoading(false))
  }

  const openFill = (cell: BoardCell) => {
    if (!cellAssignable(cell)) return
    setReplaceRow(null)
    setFillCell(cell)
    setFillNote('')
    loadAvailableFor(cell.startAt, cell.endAt, cell.shiftTemplateId)
  }

  const openReplace = (row: StaffAssignment) => {
    if (!canRemove(row)) return
    setRemoveRows([])
    setFillCell(null)
    setReplaceRow(row)
    setFillNote(row.note || '')
    loadAvailableFor(row.startAt, row.endAt, row.shiftTemplateId)
  }

  const handleAssign = async (event: FormEvent) => {
    event.preventDefault()
    if (!pickedStaffId) return
    if (!replaceRow && (!fillCell || !cellAssignable(fillCell))) return
    const note = fillNote.trim() || null
    setSubmitting(true)
    try {
      if (replaceRow) {
        await updateAssignment(replaceRow.assignmentId, {
          staffId: Number(pickedStaffId),
          dutyType: replaceRow.dutyType || 'BOTH',
          startAt: replaceRow.startAt,
          endAt: replaceRow.endAt,
          note,
        })
        resetFill()
        showAlert('Shift reassigned.', 'success')
      } else if (fillCell) {
        await createAssignment({
          staffId: Number(pickedStaffId),
          shiftTemplateId: fillCell.shiftTemplateId,
          date: fillCell.date,
          note,
        })
        resetFill()
        showAlert('Shift assigned.', 'success')
      }
      await loadBoard(true)
    } catch (error) {
      showAlert(error instanceof ApiError ? error.message : error instanceof Error ? error.message : 'Could not assign.', 'danger')
    } finally {
      setSubmitting(false)
    }
  }

  const confirmRemove = async (row: StaffAssignment) => {
    if (!canRemove(row)) return
    setSubmitting(true)
    try {
      await cancelAssignment(row.assignmentId)
      const remaining = removeRows.filter((item) => item.assignmentId !== row.assignmentId)
      setRemoveRows(remaining)
      showAlert('Shift removed.', 'success')
      await loadBoard(true)
    } catch (error) {
      showAlert(error instanceof Error ? error.message : 'Could not remove shift.', 'danger')
    } finally {
      setSubmitting(false)
    }
  }

  const handleCopyWeek = async () => {
    if (weekIsOver) {
      showAlert('This week is over. Nothing to fill.', 'danger')
      setCopyOpen(false)
      setCopyResult(null)
      return
    }
    setSubmitting(true)
    try {
      const result = await copyWeek(addDays(weekStart, -7), weekStart)
      const errors = Array.isArray(result.errors) ? result.errors : []
      const stillOpen = result.openRemaining ?? 0
      const tooLateSkips = errors.filter((row) =>
        row.reason === 'SHIFT_ENDED' || row.reason === 'SHIFT_STARTED').length
      const skipNote = result.skipped
        ? `, skipped ${result.skipped}${tooLateSkips ? ` (${tooLateSkips} already started or ended)` : ''}`
        : ''
      showAlert(
        `Filled ${result.created} shift${result.created === 1 ? '' : 's'}${skipNote}${stillOpen ? `, ${stillOpen} still open` : ''}.`,
        result.created ? 'success' : 'danger',
      )
      if (errors.length > 0) {
        setCopyResult({ ...result, errors })
      } else {
        setCopyOpen(false)
        setCopyResult(null)
      }
      await loadBoard(true)
    } catch (error) {
      showAlert(error instanceof Error ? error.message : 'Fill from last week failed.', 'danger')
    } finally {
      setSubmitting(false)
    }
  }

  const canAssignByPattern = !weekIsOver
    && activeTemplates.length > 0
    && board.staff.length > 0

  const openPattern = () => {
    const firstTemplate = activeTemplates[0]
    setPatternStaffId('')
    setPatternTemplateId(firstTemplate ? String(firstTemplate.shiftTemplateId) : '')
    setPatternPreset('weekdays')
    setPatternDates(weekdayKeys(days))
    setPatternResult(null)
    setPatternOpen(true)
  }

  const applyPatternPreset = (preset: DatePreset) => {
    setPatternPreset(preset)
    if (preset === 'week') setPatternDates(days)
    if (preset === 'weekdays') setPatternDates(weekdayKeys(days))
  }

  const togglePatternDate = (key: string) => {
    const next = patternDates.includes(key)
      ? patternDates.filter((item) => item !== key)
      : [...patternDates, key]
    setPatternDates(next)
    if (datesMatch(next, days)) setPatternPreset('week')
    else if (datesMatch(next, weekdayKeys(days))) setPatternPreset('weekdays')
    else setPatternPreset('custom')
  }

  const handlePatternAssign = async (event: FormEvent) => {
    event.preventDefault()
    if (!patternStaffId || !patternTemplateId || patternDates.length === 0) {
      return
    }
    if (weekIsOver) {
      showAlert('This week is over. Nothing to fill.', 'danger')
      setPatternOpen(false)
      setPatternResult(null)
      return
    }
    setSubmitting(true)
    try {
      const result = await bulkAssign({
        staffIds: [Number(patternStaffId)],
        dates: [...patternDates].sort(),
        shiftTemplateId: Number(patternTemplateId),
      })
      const errors = Array.isArray(result.errors) ? result.errors : []
      const stillOpen = result.openRemaining ?? 0
      const tooLateSkips = errors.filter((row) =>
        row.reason === 'SHIFT_ENDED' || row.reason === 'SHIFT_STARTED').length
      const skipNote = result.skipped
        ? `, skipped ${result.skipped}${tooLateSkips ? ` (${tooLateSkips} already started or ended)` : ''}`
        : ''
      showAlert(
        `Filled ${result.created} shift${result.created === 1 ? '' : 's'}${skipNote}${stillOpen ? `, ${stillOpen} still open` : ''}.`,
        result.created ? 'success' : 'danger',
      )
      if (errors.length > 0) {
        setPatternResult({ ...result, errors })
      } else {
        setPatternOpen(false)
        setPatternResult(null)
      }
      await loadBoard(true)
    } catch (error) {
      showAlert(error instanceof ApiError ? error.message : error instanceof Error ? error.message : 'Assign by pattern failed.', 'danger')
    } finally {
      setSubmitting(false)
    }
  }

  const openManage = async () => {
    setManageOpen(true)
    setViewingTemplate(null)
    try {
      setTemplates(await listShiftTemplates(false))
    } catch (error) {
      showAlert(error instanceof Error ? error.message : 'Could not load shift types.', 'danger')
    }
  }

  const renderChip = (item: StaffAssignment, all: StaffAssignment[] = [item]) => {
    if (!item) return null
    const effective = effectiveOf(item)
    const extra = Math.max(0, all.length - 1)
    return (
      <button
        key={item.assignmentId}
        type="button"
        className={`sp-shift-chip ${statusClass(effective)}`}
        title={`${item.staffName} · ${statusLabel(effective)}`}
        onClick={() => setRemoveRows(all)}
      >
        <span className="sp-shift-chip-name">{shortStaffName(item.staffName)}</span>
        {extra > 0 ? <span className="sp-shift-chip-extra">+{extra}</span> : null}
      </button>
    )
  }

  const renderCellHours = (cell: BoardCell) => {
    if (!cellHoursDiffer(cell)) return null
    return (
      <span
        className="sp-shift-chip-hours"
        title="Scheduled before the shift type hours were changed."
      >
        {formatRangeClock(cell.startAt, cell.endAt)}
      </span>
    )
  }

  const renderCoverageCell = (dateKey: string, template: BoardTemplate) => {
    const cell = getCell(dateKey, template.shiftTemplateId)
    const status = (cell?.status || 'OPEN').toUpperCase()
    const assignments = cell?.assignments || []
    const assignable = cellAssignable(cell)
    const phase = cell ? cellPhaseOf(cell) : 'UPCOMING'
    const dimFilled = openOnly && !(status === 'OPEN' && assignable)
    if (status === 'OPEN' || !cell) {
      if (!assignable) {
        const late = phase === 'LIVE'
        return (
          <span
            className={`sp-week-cell ${late ? 'sp-post-late' : 'sp-post-unfilled'}${dimFilled ? ' is-dim' : ''}`}
            title={cell ? `${cell.startAt} – ${cell.endAt}` : undefined}
          >
            {late ? 'Late' : 'Unfilled'}
          </span>
        )
      }
      return (
        <button
          type="button"
          className={`sp-week-cell sp-post-open${dimFilled ? ' is-dim' : ''}`}
          onClick={() => cell && openFill(cell)}
          disabled={!cell}
          title={cell ? `${cell.startAt} – ${cell.endAt}` : undefined}
        >
          OPEN
        </button>
      )
    }
    return (
      <div className={`sp-week-cell${dimFilled ? ' is-dim' : ''}`} title={cell ? `${cell.startAt} – ${cell.endAt}` : undefined}>
        {renderChip(assignments[0], assignments)}
        {renderCellHours(cell)}
      </div>
    )
  }

  const templateLabel = (templateId: number | null) => {
    const found = board.templates.find((row) => row.shiftTemplateId === templateId)
    return found ? shortShiftName(found.name) : 'Shift'
  }

  return (
    <>
      <div className="sp-page-header">
        <div>
          <h1>Shift schedule</h1>
          <p>Cover every shift this week. Red means nobody assigned.</p>
        </div>
        <div className="sp-page-header-action d-flex flex-wrap gap-2 justify-content-end">
          <button
            type="button"
            className="btn btn-outline-secondary"
            onClick={openPattern}
            disabled={!canAssignByPattern}
            title={
              weekIsOver
                ? 'This week is over. Nothing to fill.'
                : !canAssignByPattern
                  ? 'Need staff and an active shift type.'
                  : undefined
            }
          >
            Assign by pattern
          </button>
          <button
            type="button"
            className="btn btn-outline-secondary"
            onClick={() => {
              setCopyResult(null)
              setCopyOpen(true)
            }}
            disabled={weekIsOver}
            title={weekIsOver ? 'This week is over. Nothing to fill.' : undefined}
          >
            Fill from last week
          </button>
          <button type="button" className="btn sp-btn-teal" onClick={() => void openManage()}>
            Manage shifts
          </button>
        </div>
      </div>

      {alert.message ? <Alert message={alert.message} type={alert.type} /> : null}

      <div className="sp-shift-summary" aria-label="Week coverage summary">
        <button
          type="button"
          className={`sp-shift-summary-item${openOnly ? ' is-on' : ''}`}
          onClick={() => setOpenOnly((value) => !value)}
        >
          <strong>{board.summary.open}</strong> open
        </button>
        <span className="sp-shift-summary-item">
          <strong>{board.summary.filled}/{board.summary.total}</strong> filled
        </span>
        {(board.summary.missed ?? 0) > 0 ? (
          <span className="sp-shift-summary-item sp-shift-summary-missed">
            <strong>{board.summary.missed}</strong> missed
          </span>
        ) : null}
        <button
          type="button"
          className={`sp-shift-summary-item${idleStaffOnly ? ' is-on' : ''}`}
          onClick={() => {
            if (idleStaffOnly) {
              setIdleStaffOnly(false)
              return
            }
            setView('staff')
            setIdleStaffOnly(true)
          }}
        >
          <strong>{board.summary.staffWithNoShifts}</strong> staff with no shifts
        </button>
        {board.summary.open === 0 && (board.summary.missed ?? 0) === 0 && board.summary.total > 0 ? (
          <span className="sp-shift-summary-ok">All shifts covered</span>
        ) : null}
      </div>

      <div className="sp-shift-legend" aria-label="Shift status colors">
        <span className="sp-shift-legend-item">
          <span className="sp-shift-legend-swatch sp-post-open-swatch" />
          Open — upcoming, nobody assigned
        </span>
        <span className="sp-shift-legend-item">
          <span className="sp-shift-legend-swatch sp-post-late-swatch" />
          Late — already started, cannot assign
        </span>
        <span className="sp-shift-legend-item">
          <span className="sp-shift-legend-swatch sp-post-unfilled-swatch" />
          Unfilled — shift already ended
        </span>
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
        <button
          type="button"
          className="btn btn-outline-secondary btn-sm"
          onClick={() => {
            setWeekStart(currentWeekStart)
            setMobileDay(today)
          }}
          disabled={isCurrentWeek}
          title={isCurrentWeek ? 'Already viewing this week' : 'Jump to the current week'}
        >
          Current week
        </button>
        <div className="sp-shift-view-toggle">
          <button type="button" className={`btn btn-sm ${view === 'coverage' ? 'sp-btn-teal' : 'btn-outline-secondary'}`} onClick={() => setView('coverage')}>
            Coverage
          </button>
          <button type="button" className={`btn btn-sm ${view === 'staff' ? 'sp-btn-teal' : 'btn-outline-secondary'}`} onClick={() => setView('staff')}>
            By staff
          </button>
        </div>
        <select
          className="form-select form-select-sm"
          style={{ maxWidth: 160 }}
          value={shiftFilter}
          onChange={(e) => setShiftFilter(e.target.value)}
        >
          <option value="">Shift: All</option>
          {board.templates.map((row) => (
            <option key={row.shiftTemplateId} value={row.shiftTemplateId}>{row.name}</option>
          ))}
        </select>
      </div>

      {loading ? (
        <div className="text-muted py-4">Loading week…</div>
      ) : boardError ? (
        <div className="text-danger py-4">{boardError}</div>
      ) : board.templates.length === 0 ? (
        <div className="text-muted py-4">
          No shift types.
        </div>
      ) : view === 'coverage' ? (
        <>
          <div className="sp-week-grid-wrap d-none d-lg-block">
            <div className="sp-week-grid sp-post-grid">
              <div className="sp-week-corner">SHIFT</div>
              {days.map((key) => {
                const label = formatDayShort(key)
                return (
                  <div key={key} className={`sp-week-dayhead${key === today ? ' is-today' : ''}`}>
                    <div>{label.weekday}</div>
                    <strong>{label.date}</strong>
                  </div>
                )
              })}
              {visibleTemplates.map((template) => (
                <Fragment key={template.shiftTemplateId}>
                  <div className="sp-week-rowhead">
                    <strong>{template.name}</strong>
                    <div className="text-muted small">
                      {formatBoardTemplateHours(template)}
                      {template.hoursVary ? ' · mixed hours' : ''}
                      {!template.isActive ? ' · inactive' : ''}
                    </div>
                  </div>
                  {days.map((key) => (
                    <Fragment key={`${template.shiftTemplateId}-${key}`}>
                      {renderCoverageCell(key, template)}
                    </Fragment>
                  ))}
                </Fragment>
              ))}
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
            {visibleTemplates.map((template) => {
              const cell = getCell(mobileDay, template.shiftTemplateId)
              const status = (cell?.status || 'OPEN').toUpperCase()
              const assignment = cell?.assignments?.[0]
              const assignable = cellAssignable(cell)
              const phase = cell ? cellPhaseOf(cell) : 'UPCOMING'
              return (
                <div key={template.shiftTemplateId} className="sp-mobile-post-row mb-2">
                  <div>
                    <div className="fw-semibold">{template.name}</div>
                    <div className="text-muted small">{formatBoardTemplateHours(template)}</div>
                  </div>
                  {status === 'OPEN' || !assignment ? (
                    assignable ? (
                      <button
                        type="button"
                        className="btn btn-sm btn-outline-danger"
                        onClick={() => cell && openFill(cell)}
                        disabled={!cell}
                      >
                        Assign
                      </button>
                    ) : (
                      <span className="text-muted small">{phase === 'LIVE' ? 'Late' : 'Unfilled'}</span>
                    )
                  ) : (
                    <>
                      {renderChip(assignment, cell?.assignments || [assignment])}
                      {cell ? renderCellHours(cell) : null}
                    </>
                  )}
                </div>
              )
            })}
          </div>

          {sortedUnmatched.length > 0 ? (
            <div className="sp-week-unmatched">
              <div className="sp-week-unmatched-head">
                <strong>Other hours</strong>
                <span className="text-muted">
                  {' '}· {board.unmatched.length} shift{board.unmatched.length === 1 ? '' : 's'} that do not
                  match any current shift type — custom hours, or hours changed after they were scheduled.
                </span>
              </div>
              <div className="sp-week-unmatched-items">
                {sortedUnmatched.map((row) => {
                  const label = formatDayShort(String(row.startAt).slice(0, 10))
                  return (
                    <button
                      key={row.assignmentId}
                      type="button"
                      className={`sp-shift-chip ${statusClass(effectiveOf(row))}`}
                      title={`${row.staffName} · ${row.startAt} – ${row.endAt}`}
                      onClick={() => setRemoveRows([row])}
                    >
                      <span className="sp-shift-chip-name">
                        {label.weekday} {shortStaffName(row.staffName)}
                      </span>
                      <span className="sp-shift-chip-hours">
                        {formatRangeClock(row.startAt, row.endAt)}
                      </span>
                    </button>
                  )
                })}
              </div>
            </div>
          ) : null}
        </>
      ) : idleStaffOnly && visibleStaff.length === 0 ? (
        <div className="text-muted py-4">Everyone on this roster has at least one shift this week.</div>
      ) : (
        <>
          <div className="sp-week-grid-wrap d-none d-lg-block">
            <div className="sp-week-grid sp-staff-grid">
              <div className="sp-week-corner">STAFF</div>
              {days.map((key) => {
                const label = formatDayShort(key)
                return (
                  <div key={key} className={`sp-week-dayhead${key === today ? ' is-today' : ''}`}>
                    <div>{label.weekday}</div>
                    <strong>{label.date}</strong>
                  </div>
                )
              })}
              {visibleStaff.map((person) => (
                <Fragment key={person.staffId}>
                  <div className="sp-week-rowhead">
                    <strong>{person.name}</strong>
                    <div className="text-muted small">{person.role} · {person.shiftsThisWeek} shift{person.shiftsThisWeek === 1 ? '' : 's'}</div>
                  </div>
                  {days.map((key) => {
                    const items = staffByDay.get(`${person.staffId}|${key}`) || []
                    return (
                      <div key={`${person.staffId}-${key}`} className="sp-week-cell">
                        {items.length === 0 ? (
                          <span className="sp-staff-off">OFF</span>
                        ) : items.map((row) => (
                          <button
                            key={row.assignmentId}
                            type="button"
                            className={`sp-shift-chip ${statusClass(effectiveOf(row))}`}
                            onClick={() => setRemoveRows([row])}
                          >
                            <span className="sp-shift-chip-name">
                              {templateLabel(row.shiftTemplateId)}
                            </span>
                          </button>
                        ))}
                      </div>
                    )
                  })}
                </Fragment>
              ))}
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
            {visibleStaff.map((person) => {
              const items = staffByDay.get(`${person.staffId}|${mobileDay}`) || []
              return (
                <div key={person.staffId} className="sp-mobile-post-row">
                  <span className="sp-mobile-post-label">{person.name}</span>
                  {items.length === 0 ? (
                    <span className="sp-staff-off">Off</span>
                  ) : items.map((row) => (
                    <button
                      key={row.assignmentId}
                      type="button"
                      className={`sp-shift-chip ${statusClass(effectiveOf(row))}`}
                      onClick={() => setRemoveRows([row])}
                    >
                      {templateLabel(row.shiftTemplateId)}
                    </button>
                  ))}
                </div>
              )
            })}
          </div>
        </>
      )}

      {fillOpen && (
        <Modal onClose={() => !submitting && resetFill()}>
          <form onSubmit={(e) => void handleAssign(e)}>
            <ModalHeader
              title={replaceRow ? 'Replace staff' : 'Assign shift'}
              close={() => !submitting && resetFill()}
            />
            <div className="sp-modal-body">
              <div className="sp-shift-locked mb-3">
                <strong>
                  {fillTemplate?.name || (replaceRow ? shiftDisplayName(replaceRow) : 'Shift')}{' '}
                  {fillTemplate
                    ? formatTemplateHours(fillTemplate)
                    : replaceRow
                      ? formatRangeClock(replaceRow.startAt, replaceRow.endAt)
                      : ''}
                </strong>
                <span>
                  {fillCell
                    ? `${formatDayShort(fillCell.date).weekday} ${formatDayShort(fillCell.date).date}`
                    : replaceRow
                      ? assignmentDateLabel(replaceRow)
                      : ''}
                </span>
                {replaceRow ? (
                  <span>Currently: {replaceRow.staffName}</span>
                ) : null}
              </div>
              {availableLoading ? (
                <div className="text-muted">Checking who is free…</div>
              ) : (available.available || []).length === 0 ? (
                <p className="text-muted mb-0">Everyone is busy during this shift.</p>
              ) : (
                <>
                  <div className="form-label fw-semibold">{(available.available || []).length} people free this time</div>
                  <input
                    type="search"
                    className="form-control form-control-sm sp-available-search"
                    placeholder="Search name or role"
                    value={availableSearch}
                    onChange={(e) => setAvailableSearch(e.target.value)}
                    aria-label="Search available staff"
                  />
                  <div className="sp-available-list mb-3">
                    {filteredAvailable.length === 0 ? (
                      <div className="text-muted py-2">No one matches that search.</div>
                    ) : filteredAvailable.map((person) => (
                      <label key={person.staffId} className="sp-available-item">
                        <input
                          type="radio"
                          name="fill-staff"
                          value={person.staffId}
                          checked={pickedStaffId === String(person.staffId)}
                          onChange={() => setPickedStaffId(String(person.staffId))}
                        />
                        <span>
                          <strong>{person.name}</strong>
                          <span className="text-muted"> {person.role}</span>
                          <div className="small text-muted">{person.shiftsThisWeek} shift{person.shiftsThisWeek === 1 ? '' : 's'} this week</div>
                        </span>
                      </label>
                    ))}
                  </div>
                </>
              )}
              <label className="form-label fw-semibold" htmlFor="fill-note">Note</label>
              <textarea
                id="fill-note"
                className="form-control mb-3"
                rows={2}
                maxLength={500}
                value={fillNote}
                onChange={(e) => setFillNote(e.target.value)}
                placeholder="Optional note for the audit trail."
              />
              {available.busy?.length ? (
                <div>
                  <button type="button" className="btn btn-link p-0" onClick={() => setBusyOpen((v) => !v)}>
                    {busyOpen ? 'Hide' : 'Busy'} ({available.busy.length})
                  </button>
                  {busyOpen ? (
                    <ul className="sp-busy-list mt-2">
                      {(available.busy || []).map((person) => (
                        <li key={person.staffId}>
                          {person.name} — {person.detail || person.reason}
                        </li>
                      ))}
                    </ul>
                  ) : null}
                </div>
              ) : null}
            </div>
            {(available.available || []).length ? (
              <div className="sp-modal-footer">
                <button type="button" className="btn btn-outline-secondary" onClick={() => resetFill()} disabled={submitting}>Cancel</button>
                <button type="submit" className="btn sp-btn-teal" disabled={submitting || !pickedStaffId}>
                  {submitting ? 'Saving...' : replaceRow ? 'Replace' : 'Assign'}
                </button>
              </div>
            ) : (
              <div className="sp-modal-footer">
                <button type="button" className="btn btn-outline-secondary" onClick={() => resetFill()}>Close</button>
              </div>
            )}
          </form>
        </Modal>
      )}

      {removeRows.length > 0 && (
        <Modal onClose={() => setRemoveRows([])}>
          <ModalHeader title={removeRows.length > 1 ? 'Shift staff' : 'Shift details'} close={() => setRemoveRows([])} />
          <div className="sp-modal-body">
            {removeRows.map((row) => {
              const effective = effectiveOf(row)
              const hours = formatRangeClock(row.startAt, row.endAt)
              const nextDay = row.crossesMidnight ? ' (next day)' : ''
              return (
                <div key={row.assignmentId} className="sp-shift-detail">
                  <span className={`sp-shift-detail-status ${statusClass(effective)}`}>{statusLabel(effective)}</span>
                  <p className="sp-shift-detail-name">{row.staffName}</p>
                  {row.staffRole ? <div className="sp-shift-detail-role">{row.staffRole}</div> : null}
                  <div className="sp-shift-detail-grid">
                    <div className="sp-shift-detail-meta">
                      <strong>{shiftDisplayName(row)}</strong>
                      <span>{hours}{nextDay}</span>
                    </div>
                    <div className="sp-shift-detail-meta">
                      <strong>{assignmentDateLabel(row)}</strong>
                      <span>Duty: {row.dutyType || 'BOTH'}</span>
                    </div>
                  </div>
                  {row.assignedByName ? (
                    <div className="sp-shift-detail-extra">Assigned by {row.assignedByName}</div>
                  ) : null}
                  {row.note ? <div className="sp-shift-detail-extra">{row.note}</div> : null}
                  {removeRows.length > 1 && canRemove(row) ? (
                    <div className="d-flex flex-wrap gap-2 mt-3">
                      <button
                        type="button"
                        className="btn btn-sm btn-outline-secondary"
                        disabled={submitting}
                        onClick={() => openReplace(row)}
                      >
                        Replace
                      </button>
                      <button
                        type="button"
                        className="btn btn-sm btn-danger"
                        disabled={submitting}
                        onClick={() => void confirmRemove(row)}
                      >
                        Remove
                      </button>
                    </div>
                  ) : null}
                </div>
              )
            })}
          </div>
          <div className="sp-modal-footer">
            <button type="button" className="btn btn-outline-secondary" onClick={() => setRemoveRows([])}>Close</button>
            {removeRows.length === 1 && canRemove(removeRows[0]) ? (
              <>
                <button
                  type="button"
                  className="btn btn-outline-secondary"
                  disabled={submitting}
                  onClick={() => openReplace(removeRows[0])}
                >
                  Replace
                </button>
                <button
                  type="button"
                  className="btn btn-danger"
                  disabled={submitting}
                  onClick={() => void confirmRemove(removeRows[0])}
                >
                  {submitting ? 'Removing...' : 'Remove'}
                </button>
              </>
            ) : null}
          </div>
        </Modal>
      )}

      {copyOpen && (
        <Modal onClose={() => { if (!submitting) { setCopyOpen(false); setCopyResult(null) } }}>
          <ModalHeader title="Fill from last week" close={() => { if (!submitting) { setCopyOpen(false); setCopyResult(null) } }} />
          <div className="sp-modal-body">
            {copyResult ? (
              <>
                <p className="mb-2">
                  Filled {copyResult.created} shift{copyResult.created === 1 ? '' : 's'}
                  {copyResult.skipped ? `, skipped ${copyResult.skipped}` : ''}
                  {copyResult.openRemaining ? `, ${copyResult.openRemaining} still open` : ''}.
                </p>
                {copyResult.errors.length > 0 ? (
                  <>
                    <div className="form-label fw-semibold mb-1">Skipped shifts</div>
                    <ul className="sp-copy-skip-list">
                      {copyResult.errors.map((row, index) => {
                        const dateKey = String(row.date || '').slice(0, 10)
                        const day = dateKey ? formatDayShort(dateKey) : null
                        const who = row.staffName || (row.staffId != null ? `Staff #${row.staffId}` : 'Unknown staff')
                        return (
                          <li key={`${row.staffId || 'x'}-${row.date}-${row.reason}-${index}`}>
                            {who}
                            {day ? ` · ${day.weekday} ${day.date}` : row.date ? ` · ${row.date}` : ''}
                            {row.shiftName ? ` · ${row.shiftName}` : ''}
                            {' — '}
                            {skipReasonLabel(row.reason)}
                          </li>
                        )
                      })}
                    </ul>
                  </>
                ) : null}
              </>
            ) : (
              <p>
                Copy shifts from{' '}
                <strong>{formatWeekLabel(addDays(weekStart, -7))}</strong> into{' '}
                <strong>{formatWeekLabel(weekStart)}</strong>? Overlapping shifts and shifts that have already started or ended are skipped.
              </p>
            )}
          </div>
          <div className="sp-modal-footer">
            {copyResult ? (
              <button type="button" className="btn btn-outline-secondary" onClick={() => { setCopyOpen(false); setCopyResult(null) }}>Close</button>
            ) : (
              <>
                <button type="button" className="btn btn-outline-secondary" onClick={() => setCopyOpen(false)}>Cancel</button>
                <button type="button" className="btn sp-btn-teal" disabled={submitting || weekIsOver} onClick={() => void handleCopyWeek()}>
                  {submitting ? 'Copying…' : 'Fill week'}
                </button>
              </>
            )}
          </div>
        </Modal>
      )}

      {patternOpen && (
        <Modal onClose={() => { if (!submitting) { setPatternOpen(false); setPatternResult(null) } }}>
          <form onSubmit={(e) => void handlePatternAssign(e)}>
            <ModalHeader
              title="Assign by pattern"
              close={() => { if (!submitting) { setPatternOpen(false); setPatternResult(null) } }}
            />
            <div className="sp-modal-body">
              {patternResult ? (
                <>
                  <p className="mb-2">
                    Filled {patternResult.created} shift{patternResult.created === 1 ? '' : 's'}
                    {patternResult.skipped ? `, skipped ${patternResult.skipped}` : ''}
                    {patternResult.openRemaining ? `, ${patternResult.openRemaining} still open` : ''}.
                  </p>
                  {Array.isArray(patternResult.errors) && patternResult.errors.length > 0 ? (
                    <>
                      <div className="form-label fw-semibold mb-1">Skipped shifts</div>
                      <ul className="sp-copy-skip-list">
                        {patternResult.errors.map((row, index) => {
                          const dateKey = String(row.date || '').slice(0, 10)
                          const day = dateKey ? formatDayShort(dateKey) : null
                          const who = row.staffName || (row.staffId != null ? `Staff #${row.staffId}` : 'Unknown staff')
                          return (
                            <li key={`${row.staffId || 'x'}-${row.date}-${row.reason}-${index}`}>
                              {who}
                              {day ? ` · ${day.weekday} ${day.date}` : row.date ? ` · ${row.date}` : ''}
                              {row.shiftName ? ` · ${row.shiftName}` : ''}
                              {' — '}
                              {skipReasonLabel(row.reason)}
                            </li>
                          )
                        })}
                      </ul>
                    </>
                  ) : null}
                </>
              ) : (
                <>
                  <p className="text-muted">
                    Assign one person to the same shift across selected days this week.
                    Overlaps and shifts that already started are skipped.
                  </p>
                  <label className="form-label fw-semibold" htmlFor="pattern-staff">Staff</label>
                  <select
                    id="pattern-staff"
                    className="form-select mb-3"
                    value={patternStaffId}
                    onChange={(e) => setPatternStaffId(e.target.value)}
                    required
                  >
                    <option value="">Select staff</option>
                    {board.staff.map((person) => (
                      <option key={person.staffId} value={person.staffId}>
                        {person.name} · {person.role} · {person.shiftsThisWeek} shift{person.shiftsThisWeek === 1 ? '' : 's'}
                      </option>
                    ))}
                  </select>
                  <label className="form-label fw-semibold" htmlFor="pattern-shift">Shift type</label>
                  <select
                    id="pattern-shift"
                    className="form-select mb-3"
                    value={patternTemplateId}
                    onChange={(e) => setPatternTemplateId(e.target.value)}
                    required
                  >
                    {activeTemplates.length === 0 ? <option value="">No active shift types</option> : null}
                    {activeTemplates.map((row) => (
                      <option key={row.shiftTemplateId} value={row.shiftTemplateId}>
                        {row.name} · {formatTemplateHours(row)}
                      </option>
                    ))}
                  </select>
                  <div className="form-label fw-semibold">Days</div>
                  <div className="sp-pattern-presets mb-2">
                    <button
                      type="button"
                      className={`btn btn-sm ${patternPreset === 'week' ? 'sp-btn-teal' : 'btn-outline-secondary'}`}
                      onClick={() => applyPatternPreset('week')}
                    >
                      This week
                    </button>
                    <button
                      type="button"
                      className={`btn btn-sm ${patternPreset === 'weekdays' ? 'sp-btn-teal' : 'btn-outline-secondary'}`}
                      onClick={() => applyPatternPreset('weekdays')}
                    >
                      Weekdays
                    </button>
                    <button
                      type="button"
                      className={`btn btn-sm ${patternPreset === 'custom' ? 'sp-btn-teal' : 'btn-outline-secondary'}`}
                      onClick={() => applyPatternPreset('custom')}
                    >
                      Custom
                    </button>
                  </div>
                  <div className="sp-pattern-days mb-3">
                    {days.map((key) => {
                      const label = formatDayShort(key)
                      const checked = patternDates.includes(key)
                      return (
                        <label key={key} className={`sp-pattern-day${checked ? ' is-on' : ''}`}>
                          <input
                            type="checkbox"
                            checked={checked}
                            onChange={() => togglePatternDate(key)}
                          />
                          <span>{label.weekday}</span>
                          <strong>{label.date}</strong>
                        </label>
                      )
                    })}
                  </div>
                  {patternDates.length > 0 && patternStaff && patternTemplate ? (
                    <p className="sp-pattern-preview mb-0">
                      Will try {patternDates.length} shift{patternDates.length === 1 ? '' : 's'}:{' '}
                      {patternStaff.name} · {patternTemplate.name}
                      {patternDayPreview ? ` · ${patternDayPreview}` : ''}
                    </p>
                  ) : (
                    <p className="text-muted mb-0">Select staff, shift, and at least one day.</p>
                  )}
                </>
              )}
            </div>
            <div className="sp-modal-footer">
              {patternResult ? (
                <button
                  type="button"
                  className="btn btn-outline-secondary"
                  onClick={() => { setPatternOpen(false); setPatternResult(null) }}
                >
                  Close
                </button>
              ) : (
                <>
                  <button
                    type="button"
                    className="btn btn-outline-secondary"
                    onClick={() => { setPatternOpen(false); setPatternResult(null) }}
                    disabled={submitting}
                  >
                    Cancel
                  </button>
                  <button
                    type="submit"
                    className="btn sp-btn-teal"
                    disabled={
                      submitting
                      || weekIsOver
                      || !patternStaffId
                      || !patternTemplateId
                      || patternDates.length === 0
                    }
                  >
                    {submitting ? 'Assigning…' : `Assign ${patternDates.length} shift${patternDates.length === 1 ? '' : 's'}`}
                  </button>
                </>
              )}
            </div>
          </form>
        </Modal>
      )}

      {manageOpen && (
        <Modal onClose={() => !submitting && setManageOpen(false)} size="lg">
          <ModalHeader title="Manage shifts" close={() => !submitting && setManageOpen(false)} />
          <div className="sp-modal-body">
            {viewingTemplate ? (
              <>
                <label className="form-label" htmlFor="tpl-name">Name</label>
                <input id="tpl-name" className="form-control mb-3" value={viewingTemplate.name} readOnly />
                <div className="d-flex gap-2 mb-3">
                  <div className="flex-grow-1">
                    <label className="form-label" htmlFor="tpl-start">Start</label>
                    <input id="tpl-start" type="time" className="form-control" value={viewingTemplate.startTime.slice(0, 5)} readOnly />
                  </div>
                  <div className="flex-grow-1">
                    <label className="form-label" htmlFor="tpl-end">End</label>
                    <input id="tpl-end" type="time" className="form-control" value={viewingTemplate.endTime.slice(0, 5)} readOnly />
                  </div>
                </div>
                <p className="text-muted small mb-3">
                  {viewingTemplate.isActive ? 'Active' : 'Inactive'}
                  {viewingTemplate.crossesMidnight ? ' · ends next day' : ''}
                </p>
                <button type="button" className="btn btn-outline-secondary" onClick={() => setViewingTemplate(null)}>Back</button>
              </>
            ) : (
              <div className="table-responsive">
                <table className="table align-middle">
                  <thead>
                    <tr>
                      <th>Name</th>
                      <th>Hours</th>
                      <th>Status</th>
                      <th />
                    </tr>
                  </thead>
                  <tbody>
                    {(Array.isArray(templates) ? templates : []).map((row) => (
                      <tr key={row.shiftTemplateId}>
                        <td>{row.name}</td>
                        <td>{formatTemplateHours(row)}{row.crossesMidnight ? ' (next day)' : ''}</td>
                        <td>{row.isActive ? 'Active' : 'Inactive'}</td>
                        <td className="text-end">
                          <button type="button" className="btn btn-sm btn-outline-secondary" onClick={() => setViewingTemplate(row)}>View</button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </Modal>
      )}
    </>
  )
}
