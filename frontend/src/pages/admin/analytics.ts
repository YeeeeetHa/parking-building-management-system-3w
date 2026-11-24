export type AnalyticsOption = { id: number; name: string }

export type AnalyticsFilterOptions = {
  vehicleTypes: AnalyticsOption[]
}

export type AnalyticsFilters = {
  startDate: string
  endDate: string
  allTimes: boolean
  vehicleTypeId: string
}

export type MetricRow = {
  label: string
  count: number
}

export function localDate(date: Date) {
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(
    date.getDate(),
  ).padStart(2, '0')}`
}

export function defaultAnalyticsFilters(): AnalyticsFilters {
  const end = new Date()
  const start = new Date()
  start.setDate(start.getDate() - 29)
  return {
    startDate: localDate(start),
    endDate: localDate(end),
    allTimes: false,
    vehicleTypeId: '',
  }
}

export function analyticsQuery(filters: AnalyticsFilters) {
  const query = new URLSearchParams()
  if (filters.allTimes) query.set('allTimes', 'true')
  Object.entries(filters).forEach(([key, value]) => {
    if (key === 'allTimes' || (filters.allTimes && (key === 'startDate' || key === 'endDate'))) return
    if (value) query.set(key, String(value))
  })
  return query.toString()
}

export function numberValue(value: unknown) {
  if (typeof value === 'number') return Number.isFinite(value) ? value : 0
  return Number.parseFloat(String(value ?? '').replace(/[^0-9.-]+/g, '')) || 0
}

export function formatDurationMinutes(value: unknown) {
  const minutes = Math.max(0, Math.round(numberValue(value)))
  const hours = Math.floor(minutes / 60)
  const remainingMinutes = minutes % 60
  if (!hours) return `${remainingMinutes} min`
  return remainingMinutes ? `${hours}h ${remainingMinutes}m` : `${hours}h`
}

export function csvCell(value: unknown) {
  let text = String(value ?? '')
  if (/^[=+@-]/.test(text)) text = `'${text}`
  return `"${text.replace(/"/g, '""')}"`
}
