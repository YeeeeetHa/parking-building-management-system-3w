import type { AnalyticsFilters } from './analytics'
import { Button } from '../../components/reusable'

type Props = {
  filters: AnalyticsFilters
  loading: boolean
  onChange: (filters: AnalyticsFilters) => void
  onReset: () => void
  onSubmit: (filters?: AnalyticsFilters) => void
}

export default function AnalyticsFilterBar({
  filters,
  loading,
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
          <Button
            variant="unstyled"
            fullWidth
            className={`btn sp-filter-all-times ${filters.allTimes ? 'active' : ''}`}
            aria-pressed={filters.allTimes}
            disabled={loading}
            onClick={toggleAllTimes}
            icon="bi-infinity"
            iconClassName="me-1"
          >
            All times
          </Button>
        </div>
        <div className="sp-filter-field sp-filter-apply-group">
          <div className="sp-filter-reload-wrapper">
            <Button
              variant="link"
              className="p-0 sp-filter-reload-link"
              disabled={loading}
              onClick={onReset}
              aria-label="Reset filters"
              title="Reset filters"
              icon="bi-arrow-counterclockwise"
              iconClassName="me-1"
            >
              Reset
            </Button>
          </div>
          <Button
            variant="unstyled"
            fullWidth
            className="btn sp-filter-apply"
            disabled={loading}
            onClick={() => onSubmit()}
            icon="bi-funnel-fill"
            iconClassName="me-1"
          >
            {loading ? '...' : 'Apply Filters'}
          </Button>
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
