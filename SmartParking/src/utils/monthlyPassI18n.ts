/**
 * Normalises subscription plan names stored in the database to English.
 * The database may contain Vietnamese names for legacy/imported data;
 * this mapping ensures consistent English presentation across all staff views.
 */
export function translatePlanName(raw: string, vehicleType?: string): string {
  const s = (raw || vehicleType || '').trim()
  if (!s) return 'Monthly Parking Pass'
  if (/xe\s*m[áa]y|motorbike/i.test(s))  return 'Monthly Motorbike Pass'
  if (/sedan/i.test(s))                  return 'Monthly Sedan Pass'
  if (/suv|xe\s*t[ảa]i|truck/i.test(s)) return 'Monthly SUV / Truck Pass'
  if (/[áàâãăạảấầẩẫậắằẳẵặéèêẹẻẽếềểễệíìịỉĩóòôõơọỏốồổỗộớờởỡợúùûưụủứừửữựýỳỵỷỹđ]/i.test(s)) {
    // Generic Vietnamese text — return a clean English fallback
    return 'Monthly Parking Pass'
  }
  return s
}

/**
 * Normalises subscription plan descriptions to English.
 * Converts Vietnamese description text to professional English equivalents.
 */
export function translatePlanDesc(raw: string, vehicleTypeId?: number): string {
  const s = (raw || '').trim()
  if (!s) return 'Standard monthly parking subscription.'
  if (/xe\s*m[áa]y|motorbike/i.test(s)) return 'Monthly subscription for motorbikes and scooters. Valid across all parking zones in the building.'
  if (/sedan/i.test(s))                 return 'Monthly subscription for standard sedans (4–5 seats). Designated parking on Floors B1 and B2.'
  if (/suv|xe\s*t[ảa]i|truck/i.test(s))return 'Monthly subscription for large SUVs and trucks. Designated parking on Floor C1 (large-format zones).'
  if (/[áàâãăạảấầẩẫậắằẳẵặéèêẹẻẽếềểễệíìịỉĩóòôõơọỏốồổỗộớờởỡợúùûưụủứừửữựýỳỵỷỹđ]/i.test(s)) {
    // Fallback for unrecognised Vietnamese content
    if (vehicleTypeId === 2) return 'Monthly subscription for motorbikes and scooters. Valid across all parking zones in the building.'
    if (vehicleTypeId === 3) return 'Monthly subscription for large SUVs and trucks. Designated parking on Floor C1 (large-format zones).'
    return 'Monthly subscription for standard passenger vehicles. Designated parking on Floors B1 and B2.'
  }
  return s
}
