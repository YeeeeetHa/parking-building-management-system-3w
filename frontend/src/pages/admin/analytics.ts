export type AnalyticsFilters = {
  startDate: string
  endDate: string
  allTimes: boolean
}

function localDate(date: Date) {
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
