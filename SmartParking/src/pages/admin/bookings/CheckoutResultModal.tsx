import { Modal } from '../adminShared'
import type { CheckoutResult } from '../../../types/bookingAdmin'

interface CheckoutResultModalProps {
  result: CheckoutResult | null
  onClose: () => void
}

const TONE_META: Record<CheckoutResult['tone'], { icon: string; color: string; title: string }> = {
  success: { icon: 'bi-check-circle-fill', color: 'text-success', title: 'Checkout Successful' },
  warning: { icon: 'bi-exclamation-triangle-fill', color: 'text-warning', title: 'Checkout Completed' },
  danger: { icon: 'bi-x-circle-fill', color: 'text-danger', title: 'Checkout Failed' },
}

/**
 * CheckoutResultModal — Popup showing the checkout success/failure message
 * after confirming a cash payment.
 */
export default function CheckoutResultModal({ result, onClose }: CheckoutResultModalProps) {
  if (!result) return null

  const meta = TONE_META[result.tone]

  return (
    <Modal onClose={onClose}>
      <div className="p-4 text-center">
        <i className={`bi ${meta.icon} ${meta.color}`} style={{ fontSize: '2.75rem' }} />
        <h5 className="fw-bold mt-2 mb-1">{meta.title}</h5>
        <p className="text-muted mb-4">{result.message}</p>
        <button className="btn btn-primary fw-semibold px-4" onClick={onClose}>
          Close
        </button>
      </div>
    </Modal>
  )
}
