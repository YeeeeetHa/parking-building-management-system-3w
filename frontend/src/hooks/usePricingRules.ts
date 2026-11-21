import { useState, useEffect } from 'react'
import type { VehicleTypeWithRules } from '../types/slot'
import { ENDPOINTS } from '../api/endpoints'

/* ── Types & Constants ───────────────────────── */

const API_URL = ENDPOINTS.public.pricingRules

interface UsePricingRulesReturn {
  /** List of vehicle types with their active pricing rules, or null if loading/error. */
  data: VehicleTypeWithRules[] | null
  /** Error message string if the API fetch fails. */
  error: string | null
  /** Loading flag indicating active request status. */
  loading: boolean
}

/* ── Hook ───────────────────────── */

/**
 * Hook that fetches active pricing rules grouped by vehicle type
 * for the public homepage pricing tiers display.
 */
export function usePricingRules(): UsePricingRulesReturn {
  /* ── State ───────────────────────── */

  const [data, setData] = useState<VehicleTypeWithRules[] | null>(null)

  const [error, setError] = useState<string | null>(null)

  const [loading, setLoading] = useState(true)

  /* ── Effects ───────────────────────── */

  useEffect(() => {
    let cancelled = false

    fetch(API_URL)
      .then(r => {
        if (!r.ok) throw new Error(`HTTP ${r.status}`)
        return r.json()
      })
      .then((json: VehicleTypeWithRules[]) => {
        if (!cancelled) {
          setData(json)
          setError(null)
        }
      })
      .catch(err => {
        if (!cancelled) {
          setError(err instanceof Error ? err.message : 'Failed to load pricing')
        }
      })
      .finally(() => {
        if (!cancelled) setLoading(false)
      })

    return () => { cancelled = true }
  }, [])

  return { data, error, loading }
}
