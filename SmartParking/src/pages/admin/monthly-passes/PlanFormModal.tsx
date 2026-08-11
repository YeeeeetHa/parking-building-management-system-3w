import { type FormEvent } from 'react'
import { Modal, ModalHeader } from '../adminShared'
import type { PassPlanRecord, VehicleTypeOption } from '../../../types/monthlyPass'

interface PlanFormModalProps {
  open: boolean
  editingPlan: PassPlanRecord | null
  vehicleTypes: VehicleTypeOption[]
  name: string
  desc: string
  price: string
  vehicleTypeId: string
  submitting: boolean
  formError: string
  onClose: () => void
  onSubmit: (e: FormEvent) => void
  onNameChange: (value: string) => void
  onDescChange: (value: string) => void
  onPriceChange: (value: string) => void
  onVehicleTypeChange: (value: string) => void
}

/**
 * PlanFormModal — Modal form for creating or editing a subscription pricing tier.
 */
export default function PlanFormModal({
  open,
  editingPlan,
  vehicleTypes,
  name,
  desc,
  price,
  vehicleTypeId,
  submitting,
  formError,
  onClose,
  onSubmit,
  onNameChange,
  onDescChange,
  onPriceChange,
  onVehicleTypeChange,
}: PlanFormModalProps) {
  if (!open) return null

  return (
    <Modal onClose={onClose}>
      <ModalHeader
        title={
          editingPlan
            ? `Configure Subscription Plan #${editingPlan.planId}`
            : 'Define New Subscription Tier'
        }
        close={onClose}
      />
      <form onSubmit={onSubmit}>
        <div className="modal-body p-4">
          {formError && (
            <div className="alert alert-danger small mb-3" role="alert">
              {formError}
            </div>
          )}
          <div className="mb-3">
            <label htmlFor="plName" className="form-label fw-semibold small text-dark">
              Plan Name / Title <span className="text-danger">*</span>
            </label>
            <input
              id="plName"
              type="text"
              className="form-control"
              placeholder="Enter plan name..."
              value={name}
              onChange={e => onNameChange(e.target.value)}
              required
            />
          </div>

          <div className="mb-3">
            <label htmlFor="plDesc" className="form-label fw-semibold small text-dark">
              Plan Description & Privileges
            </label>
            <textarea
              id="plDesc"
              className="form-control"
              rows={2}
              placeholder="Enter plan description..."
              value={desc}
              onChange={e => onDescChange(e.target.value)}
            />
          </div>

          <div className="row g-3 mb-3">
            <div className="col-6">
              <label htmlFor="plPrice" className="form-label fw-semibold small text-dark">
                Tariff Price (VND) <span className="text-danger">*</span>
              </label>
              <div className="input-group">
                <span className="input-group-text bg-light">₫</span>
                <input
                  id="plPrice"
                  type="number"
                  className="form-control text-end fw-bold text-success"
                  value={price}
                  onChange={e => onPriceChange(e.target.value)}
                  min="1"
                  required
                />
              </div>
            </div>
            <div className="col-6">
              <label htmlFor="plVehicle" className="form-label fw-semibold small text-dark">
                Target Vehicle Category
              </label>
              <select
                id="plVehicle"
                className="form-select"
                value={vehicleTypeId}
                onChange={e => onVehicleTypeChange(e.target.value)}
                disabled={!!editingPlan}
              >
                {vehicleTypes.map(vt => (
                  <option key={vt.vehicleTypeId} value={vt.vehicleTypeId}>
                    {vt.typeName}
                  </option>
                ))}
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
            className="btn btn-primary px-4 d-flex align-items-center gap-2"
          >
            {submitting ? (
              <span className="spinner-border spinner-border-sm" role="status" />
            ) : (
              <i className="bi bi-save2-fill" />
            )}
            <span>Save Plan Tier</span>
          </button>
        </div>
      </form>
    </Modal>
  )
}
