import { useState } from 'react'
import { translatePlanName } from '../../../utils/monthlyPassI18n'
import { formatPaymentMethodLabel } from '../../../utils/paymentMethod'
import type { MonthlyPassRecord } from '../../../types/monthlyPass'
import { AdminPagination, ThSort, useTableSort } from '../adminShared'

const PASS_PAGE_SIZE_OPTIONS = [10, 25, 50]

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
  page: number
  pageSize: number
  total: number
  totalPages: number
  processingId: number | null
  onSearchChange: (value: string) => void
  onFilterChange: (value: string) => void
  onVehicleTypeFilterChange: (value: string) => void
  onPaymentMethodFilterChange: (value: string) => void
  onStartDateFilterChange: (value: string) => void
  onEndDateFilterChange: (value: string) => void
  onMinPriceFilterChange: (value: string) => void
  onMaxPriceFilterChange: (value: string) => void
  onPageChange: (page: number) => void
  onPageSizeChange: (size: number) => void
  onRefresh: () => void
  onDeactivate: (pass: MonthlyPassRecord) => void
}

/**
 * PassesTable — Filterable table of issued monthly pass subscriptions with associated customer info.
 * Row content is intentionally scaled down (0.78rem base) so the table fits the page without horizontal overflow.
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
  page,
  pageSize,
  total,
  totalPages,
  processingId,
  onSearchChange,
  onFilterChange,
  onVehicleTypeFilterChange,
  onPaymentMethodFilterChange,
  onStartDateFilterChange,
  onEndDateFilterChange,
  onMinPriceFilterChange,
  onMaxPriceFilterChange,
  onPageChange,
  onPageSizeChange,
  onRefresh,
  onDeactivate,
}: PassesTableProps) {
  const [showAdvanced, setShowAdvanced] = useState(false)
  const { sortedItems: sortedPasses, sortKey, sortDir, handleSort } = useTableSort(passes, 'createdAt', 'desc')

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
                <option value="VNPay_Sandbox">VNPay</option>
              </select>
            </div>

            <div className="col-12 col-md-6">
              <label className="form-label small fw-semibold text-secondary mb-1">VALIDITY PERIOD</label>
              <div className="d-flex align-items-center gap-1">
                <input
                  type="date"
                  className="form-control form-control-sm"
                  value={startDateFilter}
                  onChange={e => onStartDateFilterChange(e.target.value)}
                  title="Pass validity start date"
                />
                <span className="text-muted small fw-bold px-1" style={{ fontSize: '0.75rem' }}>→</span>
                <input
                  type="date"
                  className="form-control form-control-sm"
                  value={endDateFilter}
                  onChange={e => onEndDateFilterChange(e.target.value)}
                  title="Pass validity end date"
                />
              </div>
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
        {loading && passes.length === 0 ? (
          <div className="text-center py-5">
            <div className="spinner-border text-primary" role="status"></div>
            <p className="text-muted mt-2 small">Loading pass database…</p>
          </div>
        ) : passes.length > 0 ? (
          <>
          <div className="table-responsive position-relative">
            {loading && (
              <div className="sp-customer-table-overlay" aria-hidden="true">
                <div className="spinner-border spinner-border-sm text-primary" role="status"></div>
              </div>
            )}
            {/*
              Row font scaled to 0.78rem so all columns fit without a horizontal scrollbar.
              Icons use bi-* at the same font size; badge sizes are explicitly constrained.
            */}
            <table className="table table-hover align-middle mb-0 sp-monthly-table" style={{ fontSize: '0.78rem' }}>
              <thead className="table-light text-uppercase text-secondary" style={{ fontSize: '0.68rem' }}>
                <tr>
                  <ThSort label="Pass Code" sortKey="passCode" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} className="ps-3 py-2" />
                  <ThSort label="Customer Details" sortKey="customerName" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} className="py-2" />
                  <ThSort label="License Plate" sortKey="licensePlate" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} className="py-2" />
                  <ThSort label="Vehicle Type" sortKey="vehicleType" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} className="py-2" />
                  <ThSort label="Validity Period" sortKey="startDate" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} className="py-2" />
                  <ThSort label="Amount Paid" sortKey="price" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} className="py-2" />
                  <ThSort label="Gateway" sortKey="paymentMethod" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} className="py-2" />
                  <ThSort label="Status" sortKey="status" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} className="py-2" />
                  <th className="text-end pe-3 py-2">Actions</th>
                </tr>
              </thead>
              <tbody>
                {sortedPasses.map(p => (
                  <tr key={p.passId}>
                    {/* Pass Code — monospace, compact */}
                    <td className="ps-3 font-monospace fw-bold" style={{ fontSize: '0.73rem', whiteSpace: 'nowrap' }}>{p.passCode}</td>

                    {/* Customer Details — two-line stacked layout */}
                    <td>
                      <div className="d-flex flex-column">
                        <span className="fw-semibold text-dark" style={{ fontSize: '0.78rem', lineHeight: 1.3 }}>{p.customerName || 'Walk-In Customer'}</span>
                        {p.customerEmail && (
                          <span className="text-muted" style={{ fontSize: '0.68rem' }}>
                            <i className="bi bi-envelope me-1" style={{ fontSize: '0.65rem' }}></i>
                            {p.customerEmail}
                          </span>
                        )}
                      </div>
                    </td>

                    {/* License Plate — dark badge, tighter sizing */}
                    <td>
                      <span
                        className="badge bg-dark font-monospace text-warning px-2 py-1"
                        style={{ fontSize: '0.72rem', letterSpacing: '0.03em' }}
                      >
                        {p.licensePlate}
                      </span>
                      {(p.model || p.color) && (
                        <div className="text-muted mt-1" style={{ fontSize: '0.65rem' }}>
                          {p.model || ''}{p.model && p.color ? ' • ' : ''}{p.color || ''}
                        </div>
                      )}
                    </td>

                    {/* Vehicle Type */}
                    <td className="text-secondary" style={{ whiteSpace: 'nowrap' }}>{translatePlanName('', p.vehicleType)}</td>

                    {/* Validity Period — compact two-date display */}
                    <td className="text-muted" style={{ whiteSpace: 'nowrap' }}>
                      <div>{p.startDate ? p.startDate.split(' ')[0] : 'N/A'}</div>
                      <div className="text-muted" style={{ fontSize: '0.68rem' }}>➔ <strong>{p.endDate ? p.endDate.split(' ')[0] : 'N/A'}</strong></div>
                    </td>

                    {/* Amount Paid */}
                    <td className="fw-bold text-success" style={{ whiteSpace: 'nowrap' }}>
                      {(p.amountPaid || 0).toLocaleString()} VND
                    </td>

                    {/* Gateway */}
                    <td>
                      <span className="badge bg-secondary bg-opacity-10 text-secondary border px-2 py-1" style={{ fontSize: '0.68rem' }}>
                        {formatPaymentMethodLabel(p.paymentMethod, 'Direct')}
                      </span>
                    </td>

                    {/* Status */}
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
                        } rounded-pill px-2 py-1`}
                        style={{ fontSize: '0.68rem' }}
                      >
                        {p.status}
                      </span>
                    </td>

                    {/* Actions */}
                    <td className="text-end pe-3">
                      {p.status.toUpperCase() === 'ACTIVE' || p.status.toUpperCase() === 'PENDING_APPROVAL' || p.status.toUpperCase() === 'PENDING_PAYMENT' ? (
                        <button
                          onClick={() => onDeactivate(p)}
                          className="btn btn-outline-danger btn-sm rounded-pill"
                          style={{ fontSize: '0.7rem', padding: '2px 10px' }}
                          disabled={processingId === p.passId}
                          title="Revoke subscription access"
                        >
                          <i className="bi bi-x-circle me-1" style={{ fontSize: '0.68rem' }}></i>
                          {processingId === p.passId ? 'Revoking…' : 'Deactivate'}
                        </button>
                      ) : (
                        <span className="badge bg-secondary text-white px-2 py-1 rounded-pill" style={{ fontSize: '0.68rem' }}>
                          Terminated
                        </span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="px-4 py-3 border-top">
            <AdminPagination
              page={page}
              pageSize={pageSize}
              total={total}
              totalPages={totalPages}
              pageSizeOptions={PASS_PAGE_SIZE_OPTIONS}
              summaryLabel="passes"
              onPageChange={onPageChange}
              onPageSizeChange={onPageSizeChange}
            />
          </div>
          </>
        ) : (
          <>
          <div className="text-center py-5 text-muted">
            <i className="bi bi-upc-scan fs-1 d-block mb-2 text-secondary"></i>
            No monthly pass records found matching your filter criteria.
          </div>
          <div className="px-4 py-3 border-top">
            <AdminPagination
              page={page}
              pageSize={pageSize}
              total={total}
              totalPages={totalPages}
              pageSizeOptions={PASS_PAGE_SIZE_OPTIONS}
              summaryLabel="passes"
              onPageChange={onPageChange}
              onPageSizeChange={onPageSizeChange}
            />
          </div>
          </>
        )}
      </div>
    </div>
  )
}

