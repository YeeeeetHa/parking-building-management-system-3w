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
  showRevenueSource?: boolean
}

export default function AnalyticsFilterBar({
  filters,
  loading,
  options,
  onChange,
  onReset,
  onSubmit,
  showRevenueSource = true,
}: Props) {
  const floors = (options?.floors || []).filter(
    (floor) => !filters.buildingId || String(floor.buildingId ?? '') === filters.buildingId,
  )
  const visibleFloorIds = new Set(floors.map((floor) => String(floor.id)))
  const areas = (options?.areas || []).filter(
    (area) => filters.floorId
      ? String(area.floorId ?? '') === filters.floorId
      : !filters.buildingId || visibleFloorIds.has(String(area.floorId ?? '')),
  )

  function update(key: keyof AnalyticsFilters, value: string) {
    const next = { ...filters, [key]: value }
    if (key === 'buildingId') {
      next.floorId = ''
      next.areaId = ''
    }
    if (key === 'floorId' && next.areaId) {
      const selectedArea = options?.areas.find((area) => String(area.id) === next.areaId)
      if (selectedArea && String(selectedArea.floorId ?? '') !== value) next.areaId = ''
    }
    onChange(next)
  }

  function toggleAllTimes() {
    const next = { ...filters, allTimes: !filters.allTimes }
    onChange(next)
    onSubmit(next)
  }

  return (
    <section className="sp-card sp-filter-panel">
      <div className={`sp-filter-single-row ${showRevenueSource ? 'with-source' : 'without-source'}`}>
          <FilterSelect
            className="sp-filter-field"
            label="Building"
            value={filters.buildingId}
            onChange={(value) => update('buildingId', value)}
          >
            <option value="">All buildings</option>
            {(options?.buildings || []).map((option) => (
              <option key={option.id} value={option.id}>{option.name}</option>
            ))}
          </FilterSelect>

          <FilterSelect
            className="sp-filter-field"
            label="Floor"
            value={filters.floorId}
            onChange={(value) => update('floorId', value)}
          >
            <option value="">All floors</option>
            {floors.map((option) => (
              <option key={option.id} value={option.id}>{option.name}</option>
            ))}
          </FilterSelect>

          <FilterSelect
            className="sp-filter-field"
            label="Zone"
            value={filters.areaId}
            onChange={(value) => update('areaId', value)}
          >
            <option value="">All zones</option>
            {areas.map((option) => (
              <option key={option.id} value={option.id}>{option.name}</option>
            ))}
          </FilterSelect>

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

          {showRevenueSource && (
            <FilterSelect
              className="sp-filter-field"
              label="Revenue Source"
              value={filters.revenueSource}
              onChange={(value) => update('revenueSource', value)}
            >
              <option value="">All sources</option>
              {(options?.revenueSources || []).map((source) => (
                <option key={source} value={source}>{source.replaceAll('_', ' ')}</option>
              ))}
            </FilterSelect>
          )}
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

      {!options?.buildingSupported && options?.buildingNote && (
        <p className="sp-filter-note">
          <i className="bi bi-info-circle me-1" />{options.buildingNote}
        </p>
      )}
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
      <label className="form-label small fw-semibold text-uppercase text-muted">{label}</label>
      <input
        type="date"
        className="form-control"
        disabled={disabled}
        value={value}
        onChange={(event) => onChange(event.target.value)}
      />
    </div>
  )
}

function FilterSelect({
  children,
  className = 'col-12 col-md-3 col-xl-2 sp-filter-field',
  disabled = false,
  label,
  onChange = () => undefined,
  value,
}: {
  children: ReactNode
  className?: string
  disabled?: boolean
  label: string
  onChange?: (value: string) => void
  value: string
}) {
  return (
    <div className={className}>
      <label className="form-label small fw-semibold text-uppercase text-muted">{label}</label>
      <select
        className="form-select"
        disabled={disabled}
        value={value}
        onChange={(event) => onChange(event.target.value)}
      >
        {children}
      </select>
    </div>
  )
}
