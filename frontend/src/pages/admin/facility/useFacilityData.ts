import { useCallback, useEffect, useState } from 'react'
import { requestJson } from '../adminApi'
import type { VehicleType } from './types'
import { BASE } from './types'

export interface FacilityData {
  vehicleTypes: VehicleType[]
  loading: boolean
  alert: { message: string; type: 'danger' | 'success' } | null
  loadAll: () => Promise<void>
  showAlert: (message: string, type?: 'danger' | 'success') => void
}

/**
 * Data-fetching hook for vehicle types management.
 */
export function useFacilityData(): FacilityData {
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
      const vts = await requestJson<VehicleType[]>(`${BASE}/vehicle-types`)
      setVehicleTypes(Array.isArray(vts) ? vts : [])
    } catch (e) {
      showAlert(e instanceof Error ? e.message : 'Could not load vehicle types', 'danger')
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    void loadAll()
  }, [loadAll])

  return { vehicleTypes, loading, alert, loadAll, showAlert }
}
