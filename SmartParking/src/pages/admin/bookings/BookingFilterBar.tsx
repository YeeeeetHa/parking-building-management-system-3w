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
}

/**
 * BookingFilterBar — Dashboard-style filter panel for the bookings ledger.
 * Edits are drafted locally and committed through the Apply Filters button,
 * mirroring the /admin/dashboard filter box.
 */
export default function BookingFilterBar({ filters, onChange }: BookingFilterBarProps) {
  const [draft, setDraft] = useState<BookingFilters>(filters)

  useEffect(() => {
    setDraft(filters)
  }, [filters])

  const update = (key: keyof BookingFilters, value: string) => {
    setDraft(prev => ({ ...prev, [key]: value }))
  }

  return (
    <section className="sp-card p-3 mb-3 border bg-white rounded-3 shadow-sm" style={{ overflow: 'visible' }}>
      <div className="row g-2 align-items-end">
        <FilterSelect
          className="col-12 col-sm-6 col-md-3 col-xl"
          label="Vehicle Type"
          value={draft.vehicleType}
          onChange={value => update('vehicleType', value)}
        >
          {BOOKING_VEHICLE_TYPE_OPTIONS.map(option => (
            <option key={option.value || 'all'} value={option.value}>{option.label}</option>
          ))}
        </FilterSelect>

        <FilterSelect
          className="col-12 col-sm-6 col-md-3 col-xl"
          label="Payment Method"
          value={draft.paymentMethod}
          onChange={value => update('paymentMethod', value)}
        >
          {BOOKING_PAYMENT_METHOD_OPTIONS.map(option => (
            <option key={option.value || 'all'} value={option.value}>{option.label}</option>
          ))}
        </FilterSelect>

        <div className="col-12 col-sm-12 col-md-6 col-xl-4">
          <label className="form-label mb-1 text-uppercase text-muted" style={{ fontSize: '0.68rem', fontWeight: 700, letterSpacing: '0.03em' }}>BOOKING DATE</label>
          <div className="d-flex align-items-center gap-1">
            <input
              type="date"
              className="form-control form-control-sm"
              style={{ fontSize: '0.78rem', height: '31px' }}
              value={draft.dateFrom}
              onChange={e => update('dateFrom', e.target.value)}
              title="Booking schedule start date"
            />
            <span className="text-muted small fw-bold px-1" style={{ fontSize: '0.75rem' }}>→</span>
            <input
              type="date"
              className="form-control form-control-sm"
              style={{ fontSize: '0.78rem', height: '31px' }}
              value={draft.dateTo}
              onChange={e => update('dateTo', e.target.value)}
              title="Booking schedule end date"
            />
          </div>
        </div>

        <div className="col-12 col-sm-6 col-md-3 col-xl-auto d-flex align-items-end">
          <button
            type="button"
            className="btn btn-sm text-white px-3 fw-semibold d-flex align-items-center justify-content-center gap-1"
            style={{ backgroundColor: '#0f766e', borderColor: '#0f766e', height: '31px', fontSize: '0.78rem', whiteSpace: 'nowrap' }}
            onClick={() => onChange(draft)}
          >
            <i className="bi bi-funnel-fill" /> Apply Filters
          </button>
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
      <label className="form-label mb-1 text-uppercase text-muted" style={{ fontSize: '0.68rem', fontWeight: 700, letterSpacing: '0.03em' }}>{label}</label>
      <input
        type="date"
        className="form-control form-control-sm"
        style={{ fontSize: '0.78rem', height: '31px' }}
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
      <label className="form-label mb-1 text-uppercase text-muted" style={{ fontSize: '0.68rem', fontWeight: 700, letterSpacing: '0.03em' }}>{label}</label>
      <select
        className="form-select form-select-sm"
        style={{ fontSize: '0.78rem', height: '31px' }}
        value={value}
        onChange={event => onChange(event.target.value)}
      >
        {children}
      </select>
    </div>
  )
}
