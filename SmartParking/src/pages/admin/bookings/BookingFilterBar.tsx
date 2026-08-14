import { useEffect, useState } from 'react'
import type { ReactNode } from 'react'
import {
  BOOKING_PAYMENT_METHOD_OPTIONS,
  BOOKING_VEHICLE_TYPE_OPTIONS,
  type BookingFilters,
} from '../../../utils/bookingAdminUtils'

interface BookingFilterBarProps {
  filters: BookingFilters
  onChange: (filters: BookingFilters) => void
  onReset: () => void
}

/**
 * BookingFilterBar — Dashboard-style filter panel for the bookings ledger.
 * Edits are drafted locally and committed through the Apply Filters button,
 * mirroring the /admin/dashboard filter box.
 */
export default function BookingFilterBar({ filters, onChange, onReset }: BookingFilterBarProps) {
  const [draft, setDraft] = useState<BookingFilters>(filters)

  useEffect(() => {
    setDraft(filters)
  }, [filters])

  const update = (key: keyof BookingFilters, value: string) => {
    setDraft(prev => ({ ...prev, [key]: value }))
  }

  const handleReset = () => {
    setDraft({ vehicleType: '', paymentMethod: '', status: '', dateFrom: '', dateTo: '' })
    onReset()
  }

  return (
    <section className="sp-card sp-filter-panel">
      <div className="sp-filter-grid d-flex flex-column gap-3">
        <div className="row align-items-end g-3">
          <FilterSelect
            className="col-12 col-sm-6 col-md-4 col-xl"
            label="Vehicle Type"
            value={draft.vehicleType}
            onChange={value => update('vehicleType', value)}
          >
            {BOOKING_VEHICLE_TYPE_OPTIONS.map(option => (
              <option key={option.value || 'all'} value={option.value}>{option.label}</option>
            ))}
          </FilterSelect>

          <FilterSelect
            className="col-12 col-sm-6 col-md-4 col-xl"
            label="Payment Method"
            value={draft.paymentMethod}
            onChange={value => update('paymentMethod', value)}
          >
            {BOOKING_PAYMENT_METHOD_OPTIONS.map(option => (
              <option key={option.value || 'all'} value={option.value}>{option.label}</option>
            ))}
          </FilterSelect>

          <FilterInput
            className="col-12 col-sm-6 col-md-4 col-xl-3"
            label="Start Date"
            value={draft.dateFrom}
            onChange={value => update('dateFrom', value)}
          />
          <FilterInput
            className="col-12 col-sm-6 col-md-4 col-xl-3"
            label="End Date"
            value={draft.dateTo}
            onChange={value => update('dateTo', value)}
          />

          <div className="col-12 col-sm-6 col-md-4 col-xl-2 sp-filter-field d-flex align-items-end gap-2">
            <button
              type="button"
              className="btn sp-filter-apply flex-grow-1"
              onClick={() => onChange(draft)}
            >
              <i className="bi bi-funnel-fill me-1" /> Apply Filters
            </button>
            <button
              type="button"
              className="btn btn-outline-secondary"
              onClick={handleReset}
              title="Reset filters"
            >
              <i className="bi bi-arrow-counterclockwise" />
            </button>
          </div>
        </div>
      </div>
    </section>
  )
}

function FilterInput({
  className = 'col-12 col-md-3 col-xl-2 sp-filter-field',
  label,
  value,
  onChange,
}: {
  className?: string
  label: string
  value: string
  onChange: (value: string) => void
}) {
  return (
    <div className={className}>
      <label className="form-label small fw-semibold text-uppercase text-muted">{label}</label>
      <input
        type="date"
        className="form-control"
        value={value}
        onChange={event => onChange(event.target.value)}
      />
    </div>
  )
}

function FilterSelect({
  children,
  className = 'col-12 col-md-3 col-xl-2 sp-filter-field',
  label,
  value,
  onChange,
}: {
  children: ReactNode
  className?: string
  label: string
  value: string
  onChange: (value: string) => void
}) {
  return (
    <div className={className}>
      <label className="form-label small fw-semibold text-uppercase text-muted">{label}</label>
      <select
        className="form-select"
        value={value}
        onChange={event => onChange(event.target.value)}
      >
        {children}
      </select>
    </div>
  )
}
