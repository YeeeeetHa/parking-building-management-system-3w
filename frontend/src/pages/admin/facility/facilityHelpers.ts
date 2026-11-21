import type { Area, VehicleType } from './types'

/**
 * Resolves the effective slot map layout for an area based on its assigned vehicle type.
 * - Motorbike -> MOTORBIKE_COMPACT
 * - Dedicated car/four-wheeler (Sedan, SUV, Truck, etc.) -> STANDARD_CAR
 * - Hybrid / Multi-Vehicle (null vehicleTypeId) -> HYBRID_MIXED
 *
 * @param area the parking area to inspect
 * @param vehicleTypes optional list of loaded vehicle types for exact name lookup
 * @returns the layout key
 */
export function resolveEffectiveLayout(area?: Area | null, vehicleTypes?: VehicleType[]): string {
  if (!area) return 'STANDARD_CAR'
  if (area.vehicleTypeId == null) return 'HYBRID_MIXED'

  if (vehicleTypes && vehicleTypes.length > 0) {
    const vt = vehicleTypes.find(v => v.vehicleTypeId === area.vehicleTypeId)
    if (vt) {
      const name = vt.typeName.toLowerCase()
      if (name.includes('motor') || name.includes('bike') || name.includes('two')) {
        return 'MOTORBIKE_COMPACT'
      }
      return 'STANDARD_CAR'
    }
  }

  if (area.vehicleTypeId === 1) return 'MOTORBIKE_COMPACT'
  return 'STANDARD_CAR'
}

