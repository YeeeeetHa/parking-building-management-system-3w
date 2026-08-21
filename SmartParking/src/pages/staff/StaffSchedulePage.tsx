import { useEffect, useMemo, useState } from 'react'
import PageHeader from '../../components/PageHeader'
import { AdminLayout, Alert, Modal, ModalHeader } from '../admin/adminShared'
import {
  addDays,
  effectiveOf,
  formatDayShort,
  formatRangeClock,
  formatWeekLabel,
  listMyAssignments,
  shiftDisplayName,
  startOfWeek,
  statusLabel,
  toDateKey,
  type StaffAssignment,
} from '../admin/shiftAssignmentApi'

function statusClass(status: string): string {
  const upper = (status || '').toUpperCase()
  if (upper === 'WAITING' || upper === 'SCHEDULED') return 'status-scheduled'
  if (upper === 'ON_DUTY' || upper === 'ACTIVE') return 'status-active'
  if (upper === 'DONE' || upper === 'COMPLETED') return 'status-completed'
  if (upper === 'REMOVED' || upper === 'CANCELLED') return 'status-cancelled'
  return ''
}

function dateKeyOf(value: string): string {
  return String(value || '').slice(0, 10)
}

function overlapsDay(row: StaffAssignment, dayKey: string): boolean {
  const startKey = dateKeyOf(row.startAt)
  const endKey = dateKeyOf(row.endAt)
  const endTime = String(row.endAt || '').slice(11, 19)
  if (startKey === dayKey) return true
  if (startKey < dayKey && endKey > dayKey) return true
  return startKey < dayKey && endKey === dayKey && endTime > '00:00:00'
}

function formatShiftSpan(row: StaffAssignment): string {
  const startKey = dateKeyOf(row.startAt)
  const endKey = dateKeyOf(row.endAt)
  const startTime = String(row.startAt).slice(11, 16)
  const endTime = String(row.endAt).slice(11, 16)
  if (startKey === endKey) return `${startTime}–${endTime}`
  const startDay = formatDayShort(startKey)
  const endDay = formatDayShort(endKey)
  return `${startDay.weekday} ${startTime} → ${endDay.weekday} ${endTime}`
}

function LocationPills({ row }: { row: StaffAssignment }) {
  return (
    <div className="d-flex flex-wrap gap-2">
      <span className="sp-shift-scope-pill">
        <i className="bi bi-buildings-fill" />
        {row.buildingName || 'Building'}{row.buildingCode ? ` (${row.buildingCode})` : ''}
      </span>
      {row.floorId ? (
        <span className="sp-shift-scope-pill">
          <i className="bi bi-layers-fill" />
          {row.floorName || 'Floor'}{row.floorCode ? ` (${row.floorCode})` : ''}
        </span>
      ) : null}
      {row.areaId ? (
        <span className="sp-shift-scope-pill">
          <i className="bi bi-grid-3x3-gap-fill" /> Zone {row.areaCode}
        </span>
      ) : null}
    </div>
  )
}

function ShiftCardBody({
  row,
  continuing,
  compact,
}: {
  row: StaffAssignment
  continuing?: boolean
  compact?: boolean
}) {
  const status = effectiveOf(row)
  const removed = status === 'REMOVED'
  return (
    <div className={`sp-my-shift-body${removed ? ' is-removed' : ''}${continuing ? ' is-continuing' : ''}`}>
      {continuing ? (
        <div className="sp-my-continue-label">Continues from {formatDayShort(dateKeyOf(row.startAt)).weekday}</div>
      ) : null}
      <div className="d-flex align-items-start justify-content-between gap-2">
        <strong>{shiftDisplayName(row)}</strong>
        <span className={`sp-badge ${statusClass(status)}`}>{statusLabel(status)}</span>
      </div>
      <div className={`sp-my-shift-time${compact ? ' is-lg' : ''}`}>
        {compact ? formatShiftSpan(row) : formatRangeClock(row.startAt, row.endAt)}
      </div>
      <LocationPills row={row} />
    </div>
  )
}

export default function StaffSchedulePage() {
  const today = toDateKey(new Date())
  const thisWeek = startOfWeek(today)
  const [weekStart, setWeekStart] = useState(thisWeek)
  const [mobileDay, setMobileDay] = useState(today)
  const [rows, setRows] = useState<StaffAssignment[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [selected, setSelected] = useState<StaffAssignment | null>(null)

  const days = useMemo(() => Array.from({ length: 7 }, (_, i) => addDays(weekStart, i)), [weekStart])

  useEffect(() => {
    if (!days.includes(mobileDay)) setMobileDay(days.includes(today) ? today : days[0])
  }, [days, mobileDay, today])

  useEffect(() => {
    let mounted = true
    async function load() {
      try {
        setLoading(true)
        const from = `${addDays(weekStart, -1)}T22:00:00`
        const to = `${addDays(weekStart, 7)}T06:00:00`
        const data = await listMyAssignments(from, to)
        if (!mounted) return
        setRows(data)
        setError('')
      } catch (err) {
        if (mounted) setError(err instanceof Error ? err.message : 'Unable to load your schedule.')
      } finally {
        if (mounted) setLoading(false)
      }
    }
    void load()
    return () => {
      mounted = false
    }
  }, [weekStart])

  const liveCount = rows.filter((row) => (
    effectiveOf(row) !== 'REMOVED' && days.some((dayKey) => overlapsDay(row, dayKey))
  )).length

  function itemsForDay(dayKey: string) {
    const primary: StaffAssignment[] = []
    const continuing: StaffAssignment[] = []
    for (const row of rows) {
      if (!overlapsDay(row, dayKey)) continue
      if (dateKeyOf(row.startAt) === dayKey) primary.push(row)
      else continuing.push(row)
    }
    return { primary, continuing }
  }

  function renderDayCard(dayKey: string, large = false) {
    const label = formatDayShort(dayKey)
    const { primary, continuing } = itemsForDay(dayKey)
    const isToday = dayKey === today
    const empty = primary.length === 0 && continuing.length === 0
    return (
      <div key={dayKey} className={`sp-my-day-card${isToday ? ' is-today' : ''}${empty ? ' is-off' : ''}`}>
        <div className="sp-my-day-head">
          <span>{label.weekday}</span>
          <strong>{label.date}</strong>
          {isToday ? <em>Today</em> : null}
        </div>
        {empty ? (
          <div className="sp-my-day-off">OFF</div>
        ) : (
          <div className="sp-my-day-shifts">
            {primary.map((row) => (
              <button
                key={row.assignmentId}
                type="button"
                className="sp-my-shift-hit"
                onClick={() => setSelected(row)}
              >
                <ShiftCardBody row={row} compact={large} />
              </button>
            ))}
            {continuing.map((row) => (
              <button
                key={`cont-${row.assignmentId}`}
                type="button"
                className="sp-my-shift-hit"
                onClick={() => setSelected(row)}
              >
                <ShiftCardBody row={row} continuing compact={large} />
              </button>
            ))}
          </div>
        )}
      </div>
    )
  }

  return (
    <AdminLayout>
      <PageHeader
        title="My Schedule"
        description="Your assigned shifts this week"
      />

      {error ? <Alert message={error} type="danger" onClose={() => setError('')} /> : null}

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
          className="btn btn-sm sp-btn-teal"
          disabled={weekStart === thisWeek}
          onClick={() => setWeekStart(thisWeek)}
        >
          This week
        </button>
      </div>

      {!loading && liveCount === 0 ? (
        <div className="sp-no-shift-state mb-3" role="status">
          <i className="bi bi-calendar2-week" />
          <div>
            <strong>No shifts this week</strong>
            <span>You are not assigned to any posts in this week.</span>
          </div>
        </div>
      ) : null}

      {loading ? (
        <div className="text-muted py-4">Loading week…</div>
      ) : (
        <>
          <div className="sp-my-week-grid d-none d-lg-grid">
            {days.map((dayKey) => renderDayCard(dayKey))}
          </div>

          <div className="d-lg-none">
            <div className="sp-week-mobile-tabs mb-3">
              {days.map((dayKey) => {
                const label = formatDayShort(dayKey)
                return (
                  <button
                    key={dayKey}
                    type="button"
                    className={`btn btn-sm ${mobileDay === dayKey ? 'sp-btn-teal' : 'btn-outline-secondary'}`}
                    onClick={() => setMobileDay(dayKey)}
                  >
                    {label.weekday}<br />{label.date}
                  </button>
                )
              })}
            </div>
            {renderDayCard(mobileDay, true)}
          </div>
        </>
      )}

      {selected ? (
        <Modal onClose={() => setSelected(null)}>
          <ModalHeader title={shiftDisplayName(selected)} close={() => setSelected(null)} />
          <div className="sp-modal-body">
            <div className="d-flex align-items-center justify-content-between gap-2 mb-3">
              <div className="sp-my-shift-time is-lg">{formatShiftSpan(selected)}</div>
              <span className={`sp-badge ${statusClass(effectiveOf(selected))}`}>
                {statusLabel(effectiveOf(selected))}
              </span>
            </div>
            <LocationPills row={selected} />
            <dl className="sp-my-detail-list mt-3 mb-0">
              <div>
                <dt>Duty</dt>
                <dd>{selected.dutyType || 'BOTH'}</dd>
              </div>
              <div>
                <dt>Assigned by</dt>
                <dd>{selected.assignedByName || '—'}</dd>
              </div>
              {selected.note ? (
                <div>
                  <dt>Note</dt>
                  <dd>{selected.note}</dd>
                </div>
              ) : null}
            </dl>
          </div>
        </Modal>
      ) : null}
    </AdminLayout>
  )
}
