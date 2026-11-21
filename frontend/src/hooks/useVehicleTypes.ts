import { useState, useEffect } from 'react'
import type { VehicleType } from '../types/slot'
import { ENDPOINTS } from '../api/endpoints'

/* ── Types & Constants ───────────────────────── */

const API_URL = ENDPOINTS.public.vehicleTypes

interface UseVehicleTypesReturn {
  /** List of fetched vehicle types (classification only), or null if loading/error. */
  data: VehicleType[] | null
  /** Error message string if the API fetch fails. */
  error: string | null
  /** Loading flag indicating active request status. */
  loading: boolean
}

// Intermediary type representation conforming to expected raw backend mapping responses
type VehicleTypeApiItem = Omit<VehicleType, 'typeId'> & {
  id?: number
  typeId?: number
}

/* ── Hook ───────────────────────── */

/**
 * Hook extracting supported vehicle classes. Rates are not included here —
 * use `usePricingRules` for pricing data. Fetches statically upon mount
 * avoiding continuous update intervals.
 */
export function useVehicleTypes(): UseVehicleTypesReturn {
  /* ── State ───────────────────────── */
  
  // Holds the sanitized collection of active system vehicle types
  // Updated upon successful parsing of network response
  const [data, setData] = useState<VehicleType[] | null>(null)
  
  // Tracks textual descriptions detailing fetch errors
  // Set during network rejection mapping logic
  const [error, setError] = useState<string | null>(null)
  
  // Flag tracking the lifecycle status of the network request
  // Disabled automatically within finally block post request resolution
  const [loading, setLoading] = useState(true)

  /* ── Effects ───────────────────────── */
  
  // Performs the singular network request parsing logic upon component instantiation
  // Triggers once after initial component mount
  useEffect(() => {
    let cancelled = false

    fetch(API_URL)
      .then(r => {
        if (!r.ok) throw new Error(`HTTP ${r.status}`)
        return r.json()
      })
      .then((json: VehicleTypeApiItem[]) => {
        if (!cancelled) {
          // Transforms backend API model representation into standard local interface definition
          setData(json.map((item) => ({
            typeId: Number(item.typeId ?? item.id),
            typeName: item.typeName,
          })))
          setError(null)
        }
      })
      .catch(err => {
        if (!cancelled) {
          setError(err instanceof Error ? err.message : 'Failed to load vehicle types')
        }
      })
      .finally(() => {
        if (!cancelled) setLoading(false)
      })

    // Cleanup prevents async state updates on unmounted components
    return () => { cancelled = true }
  }, [])

  return { data, error, loading }
}
