import { useState, useEffect, useCallback } from 'react'
import type { SlotSummary } from '../types/slot'
import { ENDPOINTS } from '../api/endpoints'

/* ── Types & Constants ───────────────────────── */

const API_URL = ENDPOINTS.public.slotsSummary
const REFRESH_INTERVAL_MS = 15_000

interface UseSlotSummaryReturn {
  /** Current slot summary aggregate statistics, or null if uninitialized/errored. */
  data: SlotSummary | null
  /** Error description string if the API fetch fails. */
  error: string | null
  /** Initial loading indicator state. */
  loading: boolean
  /** Timestamp of the most recent successful API update. */
  lastUpdated: Date | null
  /** Function to trigger an immediate manual data refresh. */
  refresh: () => void
}

/* ── Hook ───────────────────────── */

/**
 * Hook extracting live parking availability statistics from the backend system.
 * Automatically polls for updated data periodically.
 */
export function useSlotSummary(): UseSlotSummaryReturn {
  /* ── State ───────────────────────── */
  
  // Holds the aggregated capacity metrics response data structure
  // Updated upon successful backend API data resolution
  const [data, setData] = useState<SlotSummary | null>(null)
  
  // Holds the human-readable failure string mapping HTTP error conditions
  // Set to null on success, populated on throw catches
  const [error, setError] = useState<string | null>(null)
  
  // Tracks if the initial background data fetch is still active
  // Transitions to false permanently after first network response
  const [loading, setLoading] = useState(true)
  
  // Remembers the precise localized system time of the last successful fetch
  // Updated whenever new data completes mapping into state
  const [lastUpdated, setLastUpdated] = useState<Date | null>(null)

  /* ── Methods ───────────────────────── */
  
  // Performs an asynchronous GET request requesting fresh aggregate data
  const fetchSummary = useCallback(async () => {
    try {
      const res = await fetch(API_URL)
      if (!res.ok) throw new Error(`HTTP ${res.status}`)
      const json: SlotSummary = await res.json()
      setData(json)
      setError(null)
      setLastUpdated(new Date())
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load slot data')
    } finally {
      setLoading(false)
    }
  }, [])

  /* ── Effects ───────────────────────── */
  
  // Schedules continuous polling upon component mount sequence
  // Triggers the first manual fetch, then configures interval timeouts
  useEffect(() => {
    fetchSummary()
    const id = setInterval(fetchSummary, REFRESH_INTERVAL_MS)
    return () => clearInterval(id)
  }, [fetchSummary])

  return { data, error, loading, lastUpdated, refresh: fetchSummary }
}
