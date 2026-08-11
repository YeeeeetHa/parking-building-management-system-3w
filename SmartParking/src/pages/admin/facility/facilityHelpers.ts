import type { Area } from './types'

/**
 * Resolve the effective map layout for an area.
 * Falls back through vehicle type ID heuristics, description keywords,
 * and ultimately STANDARD_CAR as default.
 */
export function resolveEffectiveLayout(area?: Area | null): string {
  if (!area) return 'STANDARD_CAR'
  if (area.mapLayout && area.mapLayout !== 'STANDARD_CAR') return area.mapLayout
  if (area.vehicleTypeId === 1) return 'MOTORBIKE_COMPACT'
  if (area.vehicleTypeId === 3) return 'LARGE_SUV_TRUCK'
  const d = (area.description || '').toLowerCase()
  if (d.includes('motorbike') || d.includes('motor')) return 'MOTORBIKE_COMPACT'
  if (d.includes('suv') || d.includes('truck')) return 'LARGE_SUV_TRUCK'
  if (d.includes('ev') || d.includes('charging') || d.includes('vip')) return 'VIP_CHARGING'
  return area.mapLayout || 'STANDARD_CAR'
}
