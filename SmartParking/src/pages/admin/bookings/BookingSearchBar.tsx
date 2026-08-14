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
          <option value="id">ID</option>
          <option value="vehicleType">Vehicle Type</option>
          <option value="paymentMethod">Payment Method</option>
          <option value="date">Date</option>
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
        ) : searchType === 'vehicleType' ? (
          <select
            className="form-select border-secondary-subtle"
            value={searchText}
            onChange={e => onSearchTextChange(e.target.value)}
            aria-label="Filter by vehicle type"
          >
            <option value="">All Types</option>
            <option value="motorbike">Motorbike</option>
            <option value="sedan">Sedan</option>
            <option value="suv">SUV</option>
            <option value="truck">Truck</option>
          </select>
        ) : searchType === 'paymentMethod' ? (
          <select
            className="form-select border-secondary-subtle"
            value={searchText}
            onChange={e => onSearchTextChange(e.target.value)}
            aria-label="Filter by payment method"
          >
            <option value="">All Methods</option>
            <option value="cash">Cash</option>
            <option value="vnpay">VNPay</option>
            <option value="vnpay_sandbox">VNPay Sandbox</option>
          </select>
        ) : searchType === 'date' ? (
          <input
            type="date"
            className="form-control border-secondary-subtle"
            value={searchText}
            onChange={e => onSearchTextChange(e.target.value)}
          />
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
