import { useState, useMemo } from 'react'

export type SortDirection = 'asc' | 'desc'

export function useTableSort<T>(
  items: T[],
  initialKey: string = 'createdAt',
  initialDirection: SortDirection = 'desc',
  customResolvers?: Record<string, (item: T) => any>
) {
  const [sortKey, setSortKey] = useState<string>(initialKey)
  const [sortDir, setSortDir] = useState<SortDirection>(initialDirection)

  const handleSort = (key: string) => {
    if (sortKey === key) {
      setSortDir(prev => (prev === 'asc' ? 'desc' : 'asc'))
    } else {
      setSortKey(key)
      setSortDir('asc')
    }
  }

  const resetSort = (defaultKey: string = initialKey, defaultDir: SortDirection = initialDirection) => {
    setSortKey(defaultKey)
    setSortDir(defaultDir)
  }

  const sortedItems = useMemo(() => {
    if (!sortKey || !Array.isArray(items) || items.length === 0) return items

    return [...items].sort((a: any, b: any) => {
      let valA: any
      let valB: any

      if (customResolvers && customResolvers[sortKey]) {
        valA = customResolvers[sortKey](a)
        valB = customResolvers[sortKey](b)
      } else {
        valA = a[sortKey]
        valB = b[sortKey]

        // Automatic fallback for common date/ID aliases if field is undefined
        if (valA === undefined && valB === undefined) {
          if (sortKey === 'createdAt' || sortKey === 'create_at' || sortKey === 'created_at') {
            valA = a.create_at ?? a.created_at ?? a.createdAt ?? a.submittedAt ?? a.submitted_at ?? a.reportedAt
            valB = b.create_at ?? b.created_at ?? b.createdAt ?? b.submittedAt ?? b.submitted_at ?? b.reportedAt
          } else if (sortKey === 'id') {
            valA = a.id ?? a.staff_id ?? a.customerId ?? a.bookingId ?? a.passId ?? a.planId ?? a.feedbackId ?? a.customerIssueId ?? a.auditId ?? a.logId
            valB = b.id ?? b.staff_id ?? b.customerId ?? b.bookingId ?? b.passId ?? b.planId ?? b.feedbackId ?? b.customerIssueId ?? b.auditId ?? b.logId
          }
        }
      }

      if (valA == null && valB == null) return 0
      if (valA == null || valA === '') return sortDir === 'asc' ? 1 : -1
      if (valB == null || valB === '') return sortDir === 'asc' ? -1 : 1

      // Number comparison
      if (typeof valA === 'number' && typeof valB === 'number') {
        return sortDir === 'asc' ? valA - valB : valB - valA
      }

      // Date instance comparison
      if (valA instanceof Date && valB instanceof Date) {
        return sortDir === 'asc' ? valA.getTime() - valB.getTime() : valB.getTime() - valA.getTime()
      }

      // Boolean comparison
      if (typeof valA === 'boolean' && typeof valB === 'boolean') {
        return sortDir === 'asc' ? (valA === valB ? 0 : valA ? 1 : -1) : (valA === valB ? 0 : valA ? -1 : 1)
      }

      const strA = String(valA).trim()
      const strB = String(valB).trim()

      // Date detection & parsing
      const isDateA = !isNaN(Date.parse(strA)) && (strA.includes('-') || strA.includes('/') || strA.includes('T'))
      const isDateB = !isNaN(Date.parse(strB)) && (strB.includes('-') || strB.includes('/') || strB.includes('T'))

      if (isDateA && isDateB) {
        const timeA = new Date(strA).getTime()
        const timeB = new Date(strB).getTime()
        if (!isNaN(timeA) && !isNaN(timeB)) {
          return sortDir === 'asc' ? timeA - timeB : timeB - timeA
        }
      }

      // Numeric string comparison (e.g. "$120,000", "150000", "15 mins")
      const numA = Number(strA.replace(/[^0-9.-]/g, ''))
      const numB = Number(strB.replace(/[^0-9.-]/g, ''))
      if (!isNaN(numA) && !isNaN(numB) && /^[#$€₫]?\s*[0-9,.-]+%?$/.test(strA) && /^[#$€₫]?\s*[0-9,.-]+%?$/.test(strB)) {
        return sortDir === 'asc' ? numA - numB : numB - numA
      }

      return sortDir === 'asc'
        ? strA.toLowerCase().localeCompare(strB.toLowerCase(), undefined, { numeric: true, sensitivity: 'base' })
        : strB.toLowerCase().localeCompare(strA.toLowerCase(), undefined, { numeric: true, sensitivity: 'base' })
    })
  }, [items, sortKey, sortDir, customResolvers])

  return { sortedItems, sortKey, sortDir, handleSort, setSortKey, setSortDir, resetSort }
}
