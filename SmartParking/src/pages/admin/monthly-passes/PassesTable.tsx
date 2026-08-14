import { useState } from 'react'
import { translatePlanName } from '../../../utils/monthlyPassI18n'
import type { MonthlyPassRecord } from '../../../types/monthlyPass'

interface PassesTableProps {
  passes: MonthlyPassRecord[]
  loading: boolean
  searchTerm: string
  statusFilter: string
  vehicleTypeFilter: string
  paymentMethodFilter: string
  startDateFilter: string
  endDateFilter: string
  minPriceFilter: string
  maxPriceFilter: string
  processingId: number | null
  onSearchChange: (value: string) => void
  onFilterChange: (value: string) => void
  onVehicleTypeFilterChange: (value: string) => void
  onPaymentMethodFilterChange: (value: string) => void
  onStartDateFilterChange: (value: string) => void
  onEndDateFilterChange: (value: string) => void
  onMinPriceFilterChange: (value: string) => void
  onMaxPriceFilterChange: (value: string) => void
  onRefresh: () => void
  onDeactivate: (pass: MonthlyPassRecord) => void
}

/**
 * PassesTable — Filterable table of issued monthly pass subscriptions with associated customer info.
 */
export default function PassesTable({
  passes,
  loading,
  searchTerm,
  statusFilter,
  vehicleTypeFilter,
  paymentMethodFilter,
  startDateFilter,
  endDateFilter,
  minPriceFilter,
  maxPriceFilter,
  processingId,
  onSearchChange,
  onFilterChange,
  onVehicleTypeFilterChange,
  onPaymentMethodFilterChange,
  onStartDateFilterChange,
  onEndDateFilterChange,
  onMinPriceFilterChange,
  onMaxPriceFilterChange,
  onRefresh,
  onDeactivate,
}: PassesTableProps) {
  const [showAdvanced, setShowAdvanced] = useState(false)

  return (
    <div className="card shadow-sm border-0 rounded-4 mb-4 sp-monthly-table-card">
      {/* ── Toolbar ──────────────────────────────────────────────────── */}
      <div className="card-body p-3 border-bottom sp-monthly-toolbar">
        <div className="d-flex flex-wrap gap-3 w-100 align-items-center justify-content-between">
          <div className="input-group sp-monthly-search flex-grow-1" style={{ maxWidth: '450px' }}>
            <span className="input-group-text bg-white border-end-0">
              <i className="bi bi-search text-muted"></i>
            </span>
            <input
              type="text"
              className="form-control border-start-0 ps-0"
              placeholder="Search code, plate, customer info..."
              value={searchTerm}
              onChange={e => onSearchChange(e.target.value)}
            />
            <button
              className={`btn ${showAdvanced ? 'btn-secondary text-white' : 'btn-outline-secondary'}`}
              type="button"
              onClick={() => setShowAdvanced(!showAdvanced)}
              title="Toggle Advanced Filters"
            >
              <i className="bi bi-funnel-fill me-1"></i> Filters
            </button>
          </div>

          <div className="sp-monthly-filter-actions d-flex align-items-center flex-wrap gap-2">
            <div className="sp-monthly-status-filters btn-group">
              <button
                className={`btn btn-sm ${statusFilter === 'ALL' ? 'btn-dark' : 'btn-outline-secondary'} rounded-start-pill px-3`}
                onClick={() => onFilterChange('ALL')}
              >
                All
              </button>
              <button
                className={`btn btn-sm ${statusFilter === 'ACTIVE' ? 'btn-success text-white' : 'btn-outline-secondary'} px-3`}
                onClick={() => onFilterChange('ACTIVE')}
              >
                Active
              </button>
              <button
                className={`btn btn-sm ${statusFilter === 'PENDING_APPROVAL' ? 'btn-warning text-dark' : 'btn-outline-secondary'} px-3`}
                onClick={() => onFilterChange('PENDING_APPROVAL')}
              >
                Pending approval
              </button>
              <button
                className={`btn btn-sm ${statusFilter === 'PENDING_PAYMENT' ? 'btn-info text-white' : 'btn-outline-secondary'} px-3`}
                onClick={() => onFilterChange('PENDING_PAYMENT')}
              >
                Unpaid
              </button>
              <button
                className={`btn btn-sm ${statusFilter === 'CANCELLED' ? 'btn-danger text-white' : 'btn-outline-secondary'} rounded-end-pill px-3`}
                onClick={() => onFilterChange('CANCELLED')}
              >
                Cancelled
              </button>
            </div>
            <button
              onClick={onRefresh}
              disabled={loading}
              className="btn btn-outline-secondary btn-sm rounded-pill px-3 d-inline-flex align-items-center gap-1"
            >
              <i className="bi bi-arrow-clockwise"></i> Refresh
            </button>
          </div>
        </div>

        {/* Collapsible Advanced Filters Panel */}
        {showAdvanced && (
          <div className="row g-3 mt-2 p-3 bg-light rounded-3 border animate__animated animate__fadeIn">
            <div className="col-12 col-md-3">
              <label className="form-label small fw-semibold text-secondary mb-1">Vehicle Type</label>
              <select
                className="form-select form-select-sm"
                value={vehicleTypeFilter}
                onChange={e => onVehicleTypeFilterChange(e.target.value)}
              >
                <option value="ALL">All Types</option>
                <option value="Motorbike">Motorbike</option>
                <option value="Sedan">Sedan</option>
                <option value="SUV">SUV</option>
                <option value="Truck">Truck</option>
              </select>
            </div>

            <div className="col-12 col-md-3">
              <label className="form-label small fw-semibold text-secondary mb-1">Payment Method</label>
              <select
                className="form-select form-select-sm"
                value={paymentMethodFilter}
                onChange={e => onPaymentMethodFilterChange(e.target.value)}
              >
                <option value="ALL">All Methods</option>
                <option value="CASH">Cash</option>
                <option value="VNPAY">VNPay</option>
                <option value="VNPay_Sandbox">VNPay Sandbox</option>
              </select>
            </div>

            <div className="col-12 col-md-3">
              <label className="form-label small fw-semibold text-secondary mb-1">Validity Start Date</label>
              <input
                type="date"
                className="form-control form-control-sm"
                value={startDateFilter}
                onChange={e => onStartDateFilterChange(e.target.value)}
              />
            </div>

            <div className="col-12 col-md-3">
              <label className="form-label small fw-semibold text-secondary mb-1">Validity End Date</label>
              <input
                type="date"
                className="form-control form-control-sm"
                value={endDateFilter}
                onChange={e => onEndDateFilterChange(e.target.value)}
              />
            </div>

            <div className="col-12 col-md-6">
              <label className="form-label small fw-semibold text-secondary mb-1">Price Range (Min - Max)</label>
              <div className="input-group input-group-sm">
                <input
                  type="number"
                  className="form-control"
                  placeholder="Min Price"
                  value={minPriceFilter}
                  onChange={e => onMinPriceFilterChange(e.target.value)}
                />
                <span className="input-group-text bg-white">to</span>
                <input
                  type="number"
                  className="form-control"
                  placeholder="Max Price"
                  value={maxPriceFilter}
                  onChange={e => onMaxPriceFilterChange(e.target.value)}
                />
              </div>
            </div>
            
            <div className="col-12 text-end">
              <button
                type="button"
                className="btn btn-sm btn-link text-decoration-none text-secondary"
                onClick={() => {
                  onVehicleTypeFilterChange('ALL')
                  onPaymentMethodFilterChange('ALL')
                  onStartDateFilterChange('')
                  onEndDateFilterChange('')
                  onMinPriceFilterChange('')
                  onMaxPriceFilterChange('')
                }}
              >
                Reset Advanced Filters
              </button>
            </div>
          </div>
        )}
      </div>

      {/* ── Table body ───────────────────────────────────────────────── */}
      <div className="card-body p-0">
        {loading ? (
          <div className="text-center py-5">
            <div className="spinner-border text-primary" role="status"></div>
            <p className="text-muted mt-2 small">Loading pass database…</p>
          </div>
        ) : passes.length > 0 ? (
          <div className="table-responsive">
            <table className="table table-hover align-middle mb-0 sp-monthly-table">
              <thead className="table-light text-uppercase small text-secondary">
                <tr>
                  <th className="ps-4 py-3">Pass Code</th>
                  <th className="py-3">Customer Details</th>
                  <th className="py-3">License Plate</th>
                  <th className="py-3">Vehicle Type</th>
                  <th className="py-3">Validity Period</th>
                  <th className="py-3">Amount Paid</th>
                  <th className="py-3">Gateway</th>
                  <th className="py-3">Status</th>
                  <th className="text-end pe-4 py-3">Actions</th>
                </tr>
              </thead>
              <tbody>
                {passes.map(p => (
                  <tr key={p.passId}>
                    <td className="ps-4 font-monospace fw-bold">{p.passCode}</td>
                    <td>
                      <div className="d-flex flex-column">
                        <span className="fw-semibold text-dark fs-7">{p.customerName || 'Walk-In Customer'}</span>
                        {p.customerPhone && (
                          <span className="text-muted" style={{ fontSize: '11px' }}>
                            <i className="bi bi-telephone me-1"></i>
                            {p.customerPhone}
                          </span>
                        )}
                        {p.customerEmail && (
                          <span className="text-muted" style={{ fontSize: '11px' }}>
                            <i className="bi bi-envelope me-1"></i>
                            {p.customerEmail}
                          </span>
                        )}
                      </div>
                    </td>
                    <td>
                      <span className="badge bg-dark font-monospace fs-6 text-warning px-2 py-1">
                        {p.licensePlate}
                      </span>
                      {(p.model || p.color) && (
                        <div className="text-muted mt-1" style={{ fontSize: '11px' }}>
                          {p.model || ''}{p.model && p.color ? ' • ' : ''}{p.color || ''}
                        </div>
                      )}
                    </td>
                    <td className="text-secondary">{translatePlanName('', p.vehicleType)}</td>
                    <td className="small text-muted">
                      {p.startDate ? p.startDate.split(' ')[0] : 'N/A'} ➔{' '}
                      <strong>{p.endDate ? p.endDate.split(' ')[0] : 'N/A'}</strong>
                    </td>
                    <td className="fw-bold text-success">
                      {(p.amountPaid || 0).toLocaleString()} VND
                    </td>
                    <td>
                      <span className="badge bg-secondary bg-opacity-10 text-secondary border px-2 py-1">
                        {p.paymentMethod || 'DIRECT'}
                      </span>
                    </td>
                    <td>
                      <span
                        className={`badge ${
                          p.status.toUpperCase() === 'ACTIVE'
                            ? 'bg-success bg-opacity-10 text-success border border-success border-opacity-25'
                            : p.status.toUpperCase() === 'PENDING_APPROVAL'
                            ? 'bg-warning bg-opacity-10 text-warning border border-warning border-opacity-25'
                            : p.status.toUpperCase() === 'PENDING_PAYMENT'
                            ? 'bg-info bg-opacity-10 text-info border border-info border-opacity-25'
                            : 'bg-danger bg-opacity-10 text-danger border border-danger border-opacity-25'
                        } rounded-pill px-3 py-1`}
                      >
                        {p.status}
                      </span>
                    </td>
                    <td className="text-end pe-4">
                      {p.status.toUpperCase() === 'ACTIVE' || p.status.toUpperCase() === 'PENDING_APPROVAL' || p.status.toUpperCase() === 'PENDING_PAYMENT' ? (
                        <button
                          onClick={() => onDeactivate(p)}
                          className="btn btn-outline-danger btn-sm rounded-pill px-3"
                          disabled={processingId === p.passId}
                          title="Revoke subscription access"
                        >
                          <i className="bi bi-x-circle me-1"></i>
                          {processingId === p.passId ? 'Revoking…' : 'Deactivate'}
                        </button>
                      ) : (
                        <span className="badge bg-secondary text-white px-3 py-1 rounded-pill">
                          Terminated
                        </span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <div className="text-center py-5 text-muted">
            <i className="bi bi-upc-scan fs-1 d-block mb-2 text-secondary"></i>
            No monthly pass records found matching your filter criteria.
          </div>
        )}
      </div>
    </div>
  )
}
