import { requestJson } from './adminApi'
import { ENDPOINTS } from '../../api/endpoints'

export const ASSIGNMENTS_API = ENDPOINTS.shiftAssignments.root
export const TEMPLATES_API = ENDPOINTS.shiftTemplates.root

export type ShiftPreset = 'morning' | 'afternoon' | 'night' | 'custom'
export type AssignmentStatus = 'SCHEDULED' | 'ACTIVE' | 'COMPLETED' | 'CANCELLED'
export type EffectiveStatus = 'WAITING' | 'ON_DUTY' | 'DONE' | 'REMOVED'

export type StaffAssignment = {
  assignmentId: number
  staffId: number
  staffName: string
  staffRole: string
  assignedByStaffId: number
  assignedByName: string
  buildingId: number
  buildingCode: string
  buildingName: string
  floorId: number | null
  floorCode: string | null
  floorName: string | null
  areaId: number | null
  areaCode: string | null
  shiftTemplateId: number | null
  shiftTemplateName?: string | null
  crossesMidnight?: boolean
  dutyType: string
  startAt: string
  endAt: string
  status: AssignmentStatus | string
  effectiveStatus?: EffectiveStatus | string
  note: string | null
}

export type ShiftTemplate = {
  shiftTemplateId: number
  name: string
  startTime: string
  endTime: string
  crossesMidnight: boolean
  sortOrder: number
  isActive: boolean
}

/**
 * Template as returned by the board, carrying the hours it actually ran that week.
 * Both fields are null when the week has no shifts, or when the template was edited
 * mid-week and `hoursVary` is set instead.
 */
export type BoardTemplate = ShiftTemplate & {
  effectiveStartTime?: string | null
  effectiveEndTime?: string | null
  hoursVary?: boolean
}

export type BoardFloor = {
  floorId: number
  floorCode: string
  name: string | null
}

export type BoardStaff = {
  staffId: number
  name: string
  role: string
  shiftsThisWeek: number
}

export type BoardCellStatus = 'OPEN' | 'FILLED' | 'OVERSTAFFED'
export type BoardCellPhase = 'UPCOMING' | 'LIVE' | 'ENDED'

export type BoardCell = {
  date: string
  shiftTemplateId: number
  floorId: number
  /** Hours this cell really runs: the assignment's own when filled, planned when open. */
  startAt: string
  endAt: string
  /** Hours the current template would produce for this day. */
  plannedStartAt?: string
  plannedEndAt?: string
  status: BoardCellStatus | string
  phase?: BoardCellPhase | string
  assignable?: boolean
  assignments: StaffAssignment[]
}

export type BoardSummary = {
  open: number
  filled: number
  missed?: number
  total: number
  staffWithNoShifts: number
}

export type BoardResponse = {
  building: { buildingId: number; code: string; name: string }
  templates: BoardTemplate[]
  floors: BoardFloor[]
  staff: BoardStaff[]
  summary: BoardSummary
  cells: BoardCell[]
  /** Shifts in this week that no template cell claimed, e.g. custom hours. */
  unmatched: StaffAssignment[]
}

export type AvailableStaff = {
  staffId: number
  name: string
  role: string
  shiftsThisWeek: number
  reason?: string
  detail?: string | null
}

export type AvailableResponse = {
  available: AvailableStaff[]
  busy: AvailableStaff[]
}

export type AssignableStaff = {
  staffId: number
  name: string
  role: string
  email: string
}

export type AssignmentBuilding = {
  buildingId: number
  code: string
  name: string
  status: string
}

export type AssignmentFloor = {
  floorId: number
  floorCode: string
  name: string | null
  buildingId: number
}

export type AssignmentArea = {
  areaId: number
  areaCode: string
  description: string | null
  floorId: number
}

export type BulkSkipReason =
  | 'OVERLAP'
  | 'POST_FULL'
  | 'SHIFT_STARTED'
  | 'SHIFT_ENDED'
  | 'MISSING_FLOOR'
  | 'INVALID'
  | 'INVALID_TIME'
  | string

export type BulkAssignError = {
  staffId: number | null
  staffName?: string | null
  date: string
  reason: BulkSkipReason
  floorCode?: string | null
  shiftName?: string | null
}

export type BulkAssignResult = {
  created: number
  skipped: number
  openRemaining?: number
  errors: BulkAssignError[]
}

export function skipReasonLabel(reason: string): string {
  const upper = (reason || '').toUpperCase()
  if (upper === 'OVERLAP') return 'Already has an overlapping shift'
  if (upper === 'POST_FULL') return 'Post already filled'
  if (upper === 'SHIFT_STARTED') return 'Shift already started'
  if (upper === 'SHIFT_ENDED') return 'Shift already ended'
  if (upper === 'MISSING_FLOOR') return 'Missing floor'
  if (upper === 'INVALID_TIME') return 'Invalid shift hours'
  if (upper === 'INVALID') return 'Could not copy this post'
  return reason || 'Skipped'
}

export function toDateKey(date: Date): string {
  const y = date.getFullYear()
  const m = String(date.getMonth() + 1).padStart(2, '0')
  const d = String(date.getDate()).padStart(2, '0')
  return `${y}-${m}-${d}`
}

export function parseDateKey(key: string): Date {
  const [y, m, d] = key.split('-').map(Number)
  return new Date(y, m - 1, d)
}

export function addDays(key: string, delta: number): string {
  const date = parseDateKey(key)
  date.setDate(date.getDate() + delta)
  return toDateKey(date)
}

/** Monday of the week containing dateKey (ISO week, Mon–Sun). */
export function startOfWeek(dateKey: string): string {
  const date = parseDateKey(dateKey)
  const day = date.getDay()
  const offset = day === 0 ? -6 : 1 - day
  date.setDate(date.getDate() + offset)
  return toDateKey(date)
}

export function weekDays(weekStart: string): string[] {
  return Array.from({ length: 7 }, (_, i) => addDays(weekStart, i))
}

export function formatWeekLabel(weekStart: string): string {
  const end = parseDateKey(addDays(weekStart, 6))
  const start = parseDateKey(weekStart)
  const startText = start.toLocaleDateString('en-GB', { day: 'numeric', month: 'short' })
  const endText = end.toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' })
  return `${startText} – ${endText}`
}

export function formatDayShort(key: string): { weekday: string; date: string } {
  const date = parseDateKey(key)
  return {
    weekday: date.toLocaleDateString('en-GB', { weekday: 'short' }),
    date: date.toLocaleDateString('en-GB', { day: 'numeric', month: 'short' }),
  }
}

export function formatClock(value: string): string {
  const trimmed = (value || '').trim()
  if (trimmed.length >= 5) return trimmed.slice(0, 5)
  return trimmed
}

export function formatTemplateHours(template: Pick<ShiftTemplate, 'startTime' | 'endTime'>): string {
  return `${formatClock(template.startTime)}–${formatClock(template.endTime)}`
}

/** Hours to show for a template on the board: what it ran that week, else its current hours. */
export function formatBoardTemplateHours(template: BoardTemplate): string {
  if (template.effectiveStartTime && template.effectiveEndTime) {
    return `${formatClock(template.effectiveStartTime)}–${formatClock(template.effectiveEndTime)}`
  }
  return formatTemplateHours(template)
}

/** True when a filled cell runs different hours than the template would produce today. */
export function cellHoursDiffer(cell: BoardCell): boolean {
  if (!cell.plannedStartAt || !cell.plannedEndAt) return false
  return cell.plannedStartAt !== cell.startAt || cell.plannedEndAt !== cell.endAt
}

export function formatRangeClock(startAt: string, endAt: string): string {
  return `${formatClock(String(startAt).slice(11))}–${formatClock(String(endAt).slice(11))}`
}

export function shortShiftName(name: string): string {
  const lower = (name || '').trim().toLowerCase()
  if (lower.startsWith('morn')) return 'Morn'
  if (lower.startsWith('after')) return 'Aft'
  if (lower.startsWith('night')) return 'Night'
  return (name || '').slice(0, 4)
}

export function shortStaffName(name: string): string {
  const parts = (name || '').trim().split(/\s+/)
  return parts[parts.length - 1] || name
}

export function shiftRange(dateKey: string, preset: ShiftPreset, custom?: { startTime: string; endTime: string }): {
  startAt: string
  endAt: string
} {
  if (preset === 'morning') return { startAt: `${dateKey}T06:00:00`, endAt: `${dateKey}T14:00:00` }
  if (preset === 'afternoon') return { startAt: `${dateKey}T14:00:00`, endAt: `${dateKey}T22:00:00` }
  if (preset === 'night') return { startAt: `${dateKey}T22:00:00`, endAt: `${addDays(dateKey, 1)}T06:00:00` }
  const start = normalizeTime(custom?.startTime || '08:00')
  const end = normalizeTime(custom?.endTime || '16:00')
  const startAt = `${dateKey}T${start}`
  const endAt = start < end ? `${dateKey}T${end}` : `${addDays(dateKey, 1)}T${end}`
  return { startAt, endAt }
}

function normalizeTime(value: string): string {
  const trimmed = value.trim()
  if (/^\d{2}:\d{2}:\d{2}$/.test(trimmed)) return trimmed
  if (/^\d{2}:\d{2}$/.test(trimmed)) return `${trimmed}:00`
  return '08:00:00'
}

export function detectPreset(startAt: string, endAt?: string): ShiftPreset | 'other' {
  const startHour = Number(String(startAt).slice(11, 13))
  const endHour = endAt ? Number(String(endAt).slice(11, 13)) : NaN
  if (startHour === 6 && (Number.isNaN(endHour) || endHour === 14)) return 'morning'
  if (startHour === 14 && (Number.isNaN(endHour) || endHour === 22)) return 'afternoon'
  if (startHour === 22 && (Number.isNaN(endHour) || endHour === 6)) return 'night'
  return 'other'
}

export function shiftDisplayName(row: StaffAssignment): string {
  const named = (row.shiftTemplateName || '').trim()
  if (named) return named
  const preset = detectPreset(row.startAt, row.endAt)
  if (preset === 'morning') return 'Morning'
  if (preset === 'afternoon') return 'Afternoon'
  if (preset === 'night') return 'Night'
  return 'Custom'
}

export function statusLabel(status: string): string {
  const upper = (status || '').toUpperCase()
  if (upper === 'WAITING' || upper === 'SCHEDULED') return 'Waiting'
  if (upper === 'ON_DUTY' || upper === 'ACTIVE') return 'On duty'
  if (upper === 'DONE' || upper === 'COMPLETED') return 'Done'
  if (upper === 'REMOVED' || upper === 'CANCELLED') return 'Removed'
  return status || '-'
}

export function effectiveOf(row?: StaffAssignment | null): EffectiveStatus {
  if (!row) return 'WAITING'
  const value = (row.effectiveStatus || '').toUpperCase()
  if (value === 'WAITING' || value === 'ON_DUTY' || value === 'DONE' || value === 'REMOVED') {
    return value
  }
  const db = (row.status || '').toUpperCase()
  if (db === 'CANCELLED') return 'REMOVED'
  const now = Date.now()
  const start = Date.parse(String(row.startAt || '').replace(' ', 'T'))
  const end = Date.parse(String(row.endAt || '').replace(' ', 'T'))
  if (!Number.isNaN(start) && now < start) return 'WAITING'
  if (!Number.isNaN(end) && now >= end) return 'DONE'
  return 'ON_DUTY'
}

export async function listAssignmentsForRange(fromKey: string, toKey: string, buildingId?: number): Promise<StaffAssignment[]> {
  const q = new URLSearchParams({
    from: `${fromKey}T00:00:00`,
    to: `${toKey}T23:59:59`,
  })
  if (buildingId) q.set('buildingId', String(buildingId))
  const rows = await requestJson<StaffAssignment[]>(`${ASSIGNMENTS_API}?${q.toString()}`)
  return Array.isArray(rows) ? rows : []
}

export async function listAssignableStaff(): Promise<AssignableStaff[]> {
  const rows = await requestJson<AssignableStaff[]>(`${ASSIGNMENTS_API}/assignable-staff`)
  return Array.isArray(rows) ? rows : []
}

export async function listAssignmentBuildings(): Promise<AssignmentBuilding[]> {
  const rows = await requestJson<AssignmentBuilding[]>(`${ENDPOINTS.facility.buildings}?status=ACTIVE`)
  return Array.isArray(rows) ? rows : []
}

export async function listAssignmentFloors(buildingId: number): Promise<AssignmentFloor[]> {
  const rows = await requestJson<AssignmentFloor[]>(`${ENDPOINTS.facility.floors}?buildingId=${buildingId}&status=ACTIVE`)
  return Array.isArray(rows) ? rows : []
}

export async function listAssignmentAreas(floorId: number): Promise<AssignmentArea[]> {
  const rows = await requestJson<AssignmentArea[]>(`${ENDPOINTS.facility.areas}?floorId=${floorId}&status=ACTIVE`)
  return Array.isArray(rows) ? rows : []
}

export async function listBoard(fromKey: string, toKey: string, buildingId: number): Promise<BoardResponse> {
  const q = new URLSearchParams({
    from: fromKey,
    to: toKey,
    buildingId: String(buildingId),
  })
  return requestJson<BoardResponse>(`${ASSIGNMENTS_API}/board?${q.toString()}`)
}

export async function listAvailable(params: {
  startAt: string
  endAt: string
  buildingId?: number
  floorId?: number
  shiftTemplateId?: number
  weekFrom?: string
  weekTo?: string
}): Promise<AvailableResponse> {
  const q = new URLSearchParams({
    startAt: params.startAt,
    endAt: params.endAt,
  })
  if (params.buildingId) q.set('buildingId', String(params.buildingId))
  if (params.floorId) q.set('floorId', String(params.floorId))
  if (params.shiftTemplateId) q.set('shiftTemplateId', String(params.shiftTemplateId))
  if (params.weekFrom) q.set('weekFrom', params.weekFrom)
  if (params.weekTo) q.set('weekTo', params.weekTo)
  const data = await requestJson<AvailableResponse>(`${ASSIGNMENTS_API}/available?${q.toString()}`)
  return {
    available: Array.isArray(data?.available) ? data.available : [],
    busy: Array.isArray(data?.busy) ? data.busy : [],
  }
}

export async function listShiftTemplates(activeOnly = true): Promise<ShiftTemplate[]> {
  const q = new URLSearchParams({ activeOnly: String(activeOnly) })
  const rows = await requestJson<ShiftTemplate[]>(`${TEMPLATES_API}?${q.toString()}`)
  return Array.isArray(rows) ? rows : []
}

export async function createShiftTemplate(body: {
  name: string
  startTime: string
  endTime: string
  sortOrder?: number
}): Promise<ShiftTemplate> {
  return requestJson<ShiftTemplate>(TEMPLATES_API, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })
}

export async function updateShiftTemplate(id: number, body: {
  name: string
  startTime: string
  endTime: string
  sortOrder?: number
  isActive?: boolean
}): Promise<ShiftTemplate> {
  return requestJson<ShiftTemplate>(`${TEMPLATES_API}/${id}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })
}

export async function updateAssignment(id: number, body: {
  staffId: number
  buildingId: number
  floorId: number
  areaId?: number | null
  dutyType?: string
  startAt: string
  endAt: string
  note?: string | null
}): Promise<StaffAssignment> {
  return requestJson<StaffAssignment>(`${ASSIGNMENTS_API}/${id}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      staffId: body.staffId,
      buildingId: body.buildingId,
      floorId: body.floorId,
      areaId: body.areaId ?? null,
      dutyType: body.dutyType || 'BOTH',
      startAt: body.startAt,
      endAt: body.endAt,
      note: body.note ?? null,
    }),
  })
}

export async function createAssignment(body: {
  staffId: number
  buildingId: number
  floorId: number
  areaId?: number | null
  dutyType?: string
  shiftTemplateId?: number
  date?: string
  startAt?: string
  endAt?: string
  note?: string | null
}): Promise<StaffAssignment> {
  const payload: Record<string, unknown> = {
    staffId: body.staffId,
    buildingId: body.buildingId,
    floorId: body.floorId,
    areaId: body.areaId ?? null,
    dutyType: body.dutyType || 'BOTH',
    note: body.note ?? null,
  }
  if (body.shiftTemplateId && body.date) {
    payload.shiftTemplateId = body.shiftTemplateId
    payload.date = body.date
  } else {
    payload.startAt = body.startAt
    payload.endAt = body.endAt
  }
  return requestJson<StaffAssignment>(ASSIGNMENTS_API, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  })
}

export async function bulkAssign(body: {
  staffIds: number[]
  dates: string[]
  buildingId: number
  floorId: number
  shiftTemplateId?: number
  areaId?: number | null
  preset?: ShiftPreset
  startTime?: string
  endTime?: string
}): Promise<BulkAssignResult> {
  return requestJson<BulkAssignResult>(`${ASSIGNMENTS_API}/bulk`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })
}

export async function copyWeek(
  fromWeekStart: string,
  toWeekStart: string,
  buildingId: number,
): Promise<BulkAssignResult> {
  return requestJson<BulkAssignResult>(`${ASSIGNMENTS_API}/copy-week`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ fromWeekStart, toWeekStart, buildingId }),
  })
}

export async function cancelAssignment(id: number): Promise<void> {
  await requestJson(`${ASSIGNMENTS_API}/${id}/cancel`, { method: 'POST' })
}

export async function listMyAssignments(fromOrDateKey?: string, to?: string): Promise<StaffAssignment[]> {
  const q = new URLSearchParams()
  if (fromOrDateKey && to) {
    q.set('from', fromOrDateKey)
    q.set('to', to)
  } else if (fromOrDateKey) {
    q.set('from', `${addDays(fromOrDateKey, -1)}T22:00:00`)
    q.set('to', `${addDays(fromOrDateKey, 1)}T06:00:00`)
  }
  const suffix = q.toString() ? `?${q.toString()}` : ''
  const rows = await requestJson<StaffAssignment[]>(`${ENDPOINTS.me.assignments}${suffix}`)
  return Array.isArray(rows) ? rows : []
}

export type MyCurrentResponse = {
  current: StaffAssignment | null
  next: StaffAssignment | null
  today: StaffAssignment[]
}

export async function listMyCurrent(): Promise<MyCurrentResponse> {
  const data = await requestJson<MyCurrentResponse>(ENDPOINTS.me.currentAssignment)
  return {
    current: data?.current ?? null,
    next: data?.next ?? null,
    today: Array.isArray(data?.today) ? data.today : [],
  }
}
