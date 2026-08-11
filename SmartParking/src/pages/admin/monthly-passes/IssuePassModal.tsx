import { type FormEvent } from 'react'
import { Modal, ModalHeader } from '../adminShared'
import type { PassPlanRecord } from '../../../types/monthlyPass'

interface IssuePassModalProps {
  open: boolean
  plans: PassPlanRecord[]
  identifier: string
  planId: string
  plate: string
  payment: string
  submitting: boolean
  formError: string
  onClose: () => void
  onSubmit: (e: FormEvent) => void
  onIdentifierChange: (value: string) => void
  onPlanChange: (value: string) => void
  onPlateChange: (value: string) => void
  onPaymentChange: (value: string) => void
}

/**
 * IssuePassModal — Modal form for staff to directly issue a monthly pass
 * to a registered customer vehicle without online checkout.
 */
export default function IssuePassModal({
  open,
  plans,
  identifier,
  planId,
  plate,
  payment,
  submitting,
  formError,
  onClose,
  onSubmit,
  onIdentifierChange,
  onPlanChange,
  onPlateChange,
  onPaymentChange,
}: IssuePassModalProps) {
  if (!open) return null

  return (
    <Modal onClose={onClose}>
      <ModalHeader title="Direct Administrative Pass Issuance" close={onClose} />
      <form onSubmit={onSubmit}>
        <div className="modal-body p-4">
          {formError && (
            <div className="alert alert-danger small mb-3" role="alert">
              {formError}
            </div>
          )}
          <div className="alert alert-info d-flex align-items-center small mb-4">
            <i className="bi bi-info-circle-fill me-2 fs-5 text-info"></i>
            <span>
              Issue instant walk-in or corporate subscription passes directly to a customer
              vehicle without requiring online payment checkout.
            </span>
          </div>

          <div className="mb-3">
            <label htmlFor="issIden" className="form-label fw-semibold small text-dark">
              Customer Email or Phone Number <span className="text-danger">*</span>
            </label>
            <div className="input-group">
              <span className="input-group-text bg-light">
                <i className="bi bi-person"></i>
              </span>
              <input
                id="issIden"
                type="text"
                className="form-control"
                placeholder="Enter customer email or phone number..."
                value={identifier}
                onChange={e => onIdentifierChange(e.target.value)}
                required
              />
            </div>
            <div className="form-text small text-muted">
              Must correspond to an existing registered customer account.
            </div>
          </div>

          <div className="mb-3">
            <label htmlFor="issPlan" className="form-label fw-semibold small text-dark">
              Select Subscription Tier <span className="text-danger">*</span>
            </label>
            <select
              id="issPlan"
              className="form-select"
              value={planId}
              onChange={e => onPlanChange(e.target.value)}
              required
            >
              <option value="" disabled>
                Choose an active pricing plan...
              </option>
              {plans.map(p => (
                <option key={p.planId} value={p.planId}>
                  {p.planName} &bull; {(p.price || 0).toLocaleString()} VND
                </option>
              ))}
            </select>
          </div>

          <div className="row g-3 mb-3">
            <div className="col-7">
              <label htmlFor="issPlate" className="form-label fw-semibold small text-dark">
                License Plate Number <span className="text-danger">*</span>
              </label>
              <input
                id="issPlate"
                type="text"
                className="form-control text-uppercase font-monospace fw-bold"
                placeholder="Enter license plate..."
                value={plate}
                onChange={e => onPlateChange(e.target.value)}
                required
              />
            </div>
            <div className="col-5">
              <label htmlFor="issPay" className="form-label fw-semibold small text-dark">
                Payment Gateway
              </label>
              <select
                id="issPay"
                className="form-select"
                value={payment}
                onChange={e => onPaymentChange(e.target.value)}
              >
                <option value="CASH">Cash / Counter</option>
                <option value="CORPORATE">Corporate Account</option>
                <option value="TRANSFER">Bank Wire Transfer</option>
              </select>
            </div>
          </div>
        </div>
        <div className="sp-modal-footer d-flex justify-content-end gap-2">
          <button type="button" onClick={onClose} className="btn btn-outline-secondary px-4">
            Cancel
          </button>
          <button
            type="submit"
            disabled={submitting}
            className="btn btn-success px-4 text-white d-flex align-items-center gap-2"
          >
            {submitting ? (
              <span className="spinner-border spinner-border-sm" role="status" />
            ) : (
              <i className="bi bi-check-circle-fill" />
            )}
            <span>Issue Active Pass</span>
          </button>
        </div>
      </form>
    </Modal>
  )
}
