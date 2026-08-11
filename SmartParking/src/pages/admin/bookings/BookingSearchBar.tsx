import { Link } from 'react-router-dom'
import { STATUS_FILTER_OPTIONS } from '../../../utils/bookingAdminUtils'

interface BookingSearchBarProps {
  searchType: string
  searchText: string
  onSearchTypeChange: (value: string) => void
  onSearchTextChange: (value: string) => void
  onRefresh: () => void
}

/**
 * BookingSearchBar — Search type selector + input/select + refresh + Create Booking link.
 */
export default function BookingSearchBar({
  searchType,
  searchText,
  onSearchTypeChange,
  onSearchTextChange,
  onRefresh,
}: BookingSearchBarProps) {
  return (
    <div className="d-flex gap-2">
      <div className="input-group input-group-sm bg-white" style={{ width: '350px' }}>
        <select
          className="form-select border-secondary-subtle"
          style={{ maxWidth: '120px' }}
          value={searchType}
          onChange={e => {
            onSearchTypeChange(e.target.value)
            onSearchTextChange('')
          }}
        >
          <option value="plate">Plate</option>
          <option value="name">Name</option>
          <option value="slot">Slot</option>
          <option value="status">Status</option>
        </select>
        {searchType === 'status' ? (
          <select
            className="form-select border-secondary-subtle"
            value={searchText}
            onChange={e => onSearchTextChange(e.target.value)}
            aria-label="Filter by booking status"
          >
            {STATUS_FILTER_OPTIONS.map(option => (
              <option key={option.label} value={option.value}>
                {option.label}
              </option>
            ))}
          </select>
        ) : (
          <input
            type="text"
            className="form-control border-secondary-subtle"
            placeholder="Search..."
            value={searchText}
            onChange={e => onSearchTextChange(e.target.value)}
          />
        )}
      </div>
      <button className="btn btn-sm btn-light border" onClick={onRefresh} title="Refresh Table">
        <i className="bi bi-arrow-clockwise" />
      </button>
      <Link
        to="/staff/book"
        className="btn btn-sm btn-primary fw-semibold d-flex align-items-center gap-1"
      >
        <i className="bi bi-plus-lg" /> Create Booking
      </Link>
    </div>
  )
}
