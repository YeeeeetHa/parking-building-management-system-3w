import { useCallback, useEffect, useState } from 'react'
import { requestJson } from '../adminApi'
import type { Floor, Area, Slot, VehicleType } from './types'
import { BASE } from './types'

export interface FacilityData {
  floors: Floor[]
  areas: Area[]
  slots: Slot[]
  vehicleTypes: VehicleType[]
  loading: boolean
  alert: { message: string; type: 'danger' | 'success' } | null
  loadAll: () => Promise<void>
  showAlert: (message: string, type?: 'danger' | 'success') => void
}

/**
 * Central hook for all facility hierarchy data fetching.
 * Owns the entity arrays and the global alert state so tab components
 * only need to receive props, not manage their own data loading.
 */
export function useFacilityData(): FacilityData {
  const [floors, setFloors] = useState<Floor[]>([])
  const [areas, setAreas] = useState<Area[]>([])
  const [slots, setSlots] = useState<Slot[]>([])
  const [vehicleTypes, setVehicleTypes] = useState<VehicleType[]>([])
  const [loading, setLoading] = useState(true)
  const [alert, setAlert] = useState<{ message: string; type: 'danger' | 'success' } | null>(null)

  const showAlert = (message: string, type: 'danger' | 'success' = 'success') => {
    setAlert({ message, type })
    setTimeout(() => setAlert(null), 3500)
  }

  const loadAll = useCallback(async () => {
    setLoading(true)
    try {
      const [fs, as, ss, vts] = await Promise.all([
        requestJson<Floor[]>(`${BASE}/floors`),
        requestJson<Area[]>(`${BASE}/areas`),
        requestJson<Slot[]>(`${BASE}/slots`),
        requestJson<VehicleType[]>(`${BASE}/vehicle-types`),
      ])

      setFloors(Array.isArray(fs) ? fs : [])
      setAreas(Array.isArray(as) ? as : [])
      setSlots(Array.isArray(ss) ? ss : [])
      setVehicleTypes(Array.isArray(vts) ? vts : [])
    } catch (e) {
      showAlert(e instanceof Error ? e.message : 'Could not load facility data', 'danger')
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    void loadAll()
  }, [loadAll])

  return { floors, areas, slots, vehicleTypes, loading, alert, loadAll, showAlert }
}
