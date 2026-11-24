import type { ReactNode } from 'react'
import type {
  AnalyticsFilterOptions,
  AnalyticsFilters,
} from './analytics'

type Props = {
  filters: AnalyticsFilters
  loading: boolean
  options: AnalyticsFilterOptions | null
  onChange: (filters: AnalyticsFilters) => void
  onReset: () => void
  onSubmit: (filters?: AnalyticsFilters) => void
}

export default function AnalyticsFilterBar({
  filters,
  loading,
  options,
  onChange,
  onReset,
  onSubmit,
}: Props) {
  function update(key: keyof AnalyticsFilters, value: string) {
    onChange({ ...filters, [key]: value })
  }

  function toggleAllTimes() {
    const next = { ...filters, allTimes: !filters.allTimes }
    onChange(next)
    onSubmit(next)
  }

  return (
    <section className="sp-card sp-filter-panel">
      <div className="sp-filter-single-row without-source">
        <FilterSelect
          className="sp-filter-field"
          label="Vehicle Type"
          value={filters.vehicleTypeId}
          onChange={(value) => update('vehicleTypeId', value)}
        >
          <option value="">All vehicle types</option>
          {(options?.vehicleTypes || []).map((option) => (
            <option key={option.id} value={option.id}>{option.name}</option>
          ))}
        </FilterSelect>

        <FilterInput
          className="sp-filter-field"
          disabled={filters.allTimes}
          label="Start Date"
          value={filters.startDate}
          onChange={(value) => update('startDate', value)}
        />
        <FilterInput
          className="sp-filter-field"
          disabled={filters.allTimes}
          label="End Date"
          value={filters.endDate}
          onChange={(value) => update('endDate', value)}
        />
        <div className="sp-filter-field sp-filter-button-field">
          <button
            type="button"
            className={`btn sp-filter-all-times w-100 ${filters.allTimes ? 'active' : ''}`}
            aria-pressed={filters.allTimes}
            disabled={loading}
            onClick={toggleAllTimes}
          >
            <i className="bi bi-infinity me-1" />All times
          </button>
        </div>
        <div className="sp-filter-field sp-filter-apply-group">
          <div className="sp-filter-reload-wrapper">
            <button
              type="button"
              className="btn btn-link p-0 sp-filter-reload-link"
              disabled={loading}
              onClick={onReset}
              aria-label="Reset filters"
              title="Reset filters"
            >
              <i className="bi bi-arrow-counterclockwise me-1" />Reset
            </button>
          </div>
          <button type="button" className="btn sp-filter-apply w-100" disabled={loading} onClick={() => onSubmit()}>
            <i className="bi bi-funnel-fill me-1" />
            {loading ? '...' : 'Apply Filters'}
          </button>
        </div>
      </div>
    </section>
  )
}

function FilterInput({
  className = 'col-12 col-md-3 col-xl-2 sp-filter-field',
  disabled = false,
  label,
  value,
  onChange,
}: {
  className?: string
  disabled?: boolean
  label: string
  value: string
  onChange: (value: string) => void
}) {
  return (
    <div className={className}>
      <label className="sp-filter-label">{label}</label>
      <input
        className="form-control form-control-sm"
        disabled={disabled}
        type="date"
        value={value}
        onChange={(event) => onChange(event.target.value)}
      />
    </div>
  )
}

function FilterSelect({
  className = 'col-12 col-md-3 col-xl-2 sp-filter-field',
  label,
  value,
  onChange,
  children,
}: {
  className?: string
  label: string
  value: string
  onChange: (value: string) => void
  children: ReactNode
}) {
  return (
    <div className={className}>
      <label className="sp-filter-label">{label}</label>
      <select
        className="form-select form-select-sm"
        value={value}
        onChange={(event) => onChange(event.target.value)}
      >
        {children}
      </select>
    </div>
  )
}
