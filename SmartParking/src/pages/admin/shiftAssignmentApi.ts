import { requestJson } from './adminApi'

export const ASSIGNMENTS_API = '/api/v1/staff-assignments'

export type ShiftPreset = 'morning' | 'afternoon'

export type AssignmentStatus = 'SCHEDULED' | 'ACTIVE' | 'COMPLETED' | 'CANCELLED'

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
  areaId: number | null
  dutyType: string
  startAt: string
  endAt: string
  status: AssignmentStatus | string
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

/** Local calendar date as yyyy-MM-dd */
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

export function formatDayLabel(key: string): string {
  const date = parseDateKey(key)
  return date.toLocaleDateString('en-GB', {
    weekday: 'short',
    day: 'numeric',
    month: 'short',
    year: 'numeric',
  })
}

/** Backend datetime: yyyy-MM-dd'T'HH:mm:ss */
export function shiftRange(dateKey: string, preset: ShiftPreset): { startAt: string; endAt: string } {
  if (preset === 'morning') {
    return { startAt: `${dateKey}T06:00:00`, endAt: `${dateKey}T14:00:00` }
  }
  return { startAt: `${dateKey}T14:00:00`, endAt: `${dateKey}T22:00:00` }
}

export function detectPreset(startAt: string): ShiftPreset | null {
  const hour = Number(String(startAt).slice(11, 13))
  if (hour === 6) return 'morning'
  if (hour === 14) return 'afternoon'
  return null
}

export function statusLabel(status: string): string {
  const upper = (status || '').toUpperCase()
  if (upper === 'SCHEDULED') return 'Waiting'
  if (upper === 'ACTIVE') return 'On duty'
  if (upper === 'COMPLETED') return 'Done'
  if (upper === 'CANCELLED') return 'Removed'
  return status || '-'
}

export async function listAssignmentsForDay(dateKey: string): Promise<StaffAssignment[]> {
  const from = `${dateKey}T00:00:00`
  const to = `${dateKey}T23:59:59`
  const q = new URLSearchParams({ from, to })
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

export async function createAssignment(body: {
  staffId: number
  buildingId: number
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
      dutyType: body.dutyType || 'BOTH',
      startAt: body.startAt,
      endAt: body.endAt,
      note: body.note ?? null,
    }),
  })
}

export async function startAssignment(id: number): Promise<void> {
  await requestJson(`${ASSIGNMENTS_API}/${id}/start`, { method: 'POST' })
}

export async function completeAssignment(id: number): Promise<void> {
  await requestJson(`${ASSIGNMENTS_API}/${id}/complete`, { method: 'POST' })
}

export async function cancelAssignment(id: number): Promise<void> {
  await requestJson(`${ASSIGNMENTS_API}/${id}/cancel`, { method: 'POST' })
}

export async function listMyAssignments(dateKey?: string): Promise<StaffAssignment[]> {
  const q = new URLSearchParams()
  if (dateKey) {
    q.set('from', `${dateKey}T00:00:00`)
    q.set('to', `${dateKey}T23:59:59`)
  }
  const suffix = q.toString() ? `?${q.toString()}` : ''
  const rows = await requestJson<StaffAssignment[]>(`${ASSIGNMENTS_API}/my${suffix}`)
  return Array.isArray(rows) ? rows : []
}

export function splitByPreset(rows: StaffAssignment[]): {
  morning: StaffAssignment[]
  afternoon: StaffAssignment[]
} {
  const morning: StaffAssignment[] = []
  const afternoon: StaffAssignment[] = []
  for (const row of rows) {
    if ((row.status || '').toUpperCase() === 'CANCELLED') continue
    const preset = detectPreset(row.startAt)
    if (preset === 'morning') morning.push(row)
    else if (preset === 'afternoon') afternoon.push(row)
    else {
      // Fallback: before noon → morning column
      const hour = Number(String(row.startAt).slice(11, 13))
      if (hour < 12) morning.push(row)
      else afternoon.push(row)
    }
  }
  return { morning, afternoon }
}
