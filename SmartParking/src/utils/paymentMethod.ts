export function isVnpayPaymentMethod(value?: string | null): boolean {
  const normalized = String(value || '').trim().toUpperCase().replace(/[\s-]+/g, '_')
  return normalized === 'VNPAY' || normalized === 'VNPAY_SANDBOX'
}

export function formatPaymentMethodLabel(value?: string | null, fallback = 'Cash'): string {
  const raw = String(value || '').trim()
  if (!raw) return fallback
  if (isVnpayPaymentMethod(raw)) return 'VNPay'
  if (raw.toUpperCase() === 'MONTHLY_PASS') return 'Monthly Pass'
  return raw.replace(/_/g, ' ')
}
