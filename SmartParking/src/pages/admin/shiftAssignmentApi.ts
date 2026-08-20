import { requestJson } from './adminApi'

export const ASSIGNMENTS_API = '/api/v1/staff-assignments'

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
  dutyType: string
  startAt: string
  endAt: string
  status: AssignmentStatus | string
  effectiveStatus?: EffectiveStatus | string
  note: string | null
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

export type BulkAssignResult = {
  created: number
  skipped: number
  errors: Array<{ staffId: number | null; date: string; reason: string }>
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

export function statusLabel(status: string): string {
  const upper = (status || '').toUpperCase()
  if (upper === 'WAITING' || upper === 'SCHEDULED') return 'Waiting'
  if (upper === 'ON_DUTY' || upper === 'ACTIVE') return 'On duty'
  if (upper === 'DONE' || upper === 'COMPLETED') return 'Done'
  if (upper === 'REMOVED' || upper === 'CANCELLED') return 'Removed'
  return status || '-'
}

export function effectiveOf(row: StaffAssignment): EffectiveStatus {
  const value = (row.effectiveStatus || '').toUpperCase()
  if (value === 'WAITING' || value === 'ON_DUTY' || value === 'DONE' || value === 'REMOVED') {
    return value
  }
  const db = (row.status || '').toUpperCase()
  if (db === 'CANCELLED') return 'REMOVED'
  const now = Date.now()
  const start = Date.parse(row.startAt.replace(' ', 'T'))
  const end = Date.parse(row.endAt.replace(' ', 'T'))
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
  const rows = await requestJson<AssignmentBuilding[]>(`${ASSIGNMENTS_API}/buildings`)
  return Array.isArray(rows) ? rows : []
}

export async function listAssignmentFloors(buildingId: number): Promise<AssignmentFloor[]> {
  const rows = await requestJson<AssignmentFloor[]>(`${ASSIGNMENTS_API}/floors?buildingId=${buildingId}`)
  return Array.isArray(rows) ? rows : []
}

export async function listAssignmentAreas(floorId: number): Promise<AssignmentArea[]> {
  const rows = await requestJson<AssignmentArea[]>(`${ASSIGNMENTS_API}/areas?floorId=${floorId}`)
  return Array.isArray(rows) ? rows : []
}

export async function createAssignment(body: {
  staffId: number
  buildingId: number
  floorId: number
  areaId?: number | null
  dutyType?: string
  startAt: string
  endAt: string
  note?: string | null
}): Promise<StaffAssignment> {
  return requestJson<StaffAssignment>(ASSIGNMENTS_API, {
    method: 'POST',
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

export async function bulkAssign(body: {
  staffIds: number[]
  dates: string[]
  preset: ShiftPreset
  buildingId: number
  floorId: number
  areaId?: number | null
  startTime?: string
  endTime?: string
}): Promise<BulkAssignResult> {
  return requestJson<BulkAssignResult>(`${ASSIGNMENTS_API}/bulk`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })
}

export async function copyWeek(fromWeekStart: string, toWeekStart: string): Promise<BulkAssignResult> {
  return requestJson<BulkAssignResult>(`${ASSIGNMENTS_API}/copy-week`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ fromWeekStart, toWeekStart }),
  })
}

export async function cancelAssignment(id: number): Promise<void> {
  await requestJson(`${ASSIGNMENTS_API}/${id}/cancel`, { method: 'POST' })
}

export async function listMyAssignments(dateKey?: string): Promise<StaffAssignment[]> {
  const q = new URLSearchParams()
  if (dateKey) {
    q.set('from', `${addDays(dateKey, -1)}T22:00:00`)
    q.set('to', `${addDays(dateKey, 1)}T06:00:00`)
  }
  const suffix = q.toString() ? `?${q.toString()}` : ''
  const rows = await requestJson<StaffAssignment[]>(`${ASSIGNMENTS_API}/my${suffix}`)
  return Array.isArray(rows) ? rows : []
}
