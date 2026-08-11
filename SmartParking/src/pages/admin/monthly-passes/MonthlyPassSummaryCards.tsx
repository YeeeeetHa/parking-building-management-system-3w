/**
 * MonthlyPassSummaryCards — KPI summary cards for the monthly passes dashboard.
 * Displays active subscription count, total revenue, and total record count.
 */
export default function MonthlyPassSummaryCards({
  activeCount,
  totalRevenue,
  totalRecords,
}: {
  activeCount: number
  totalRevenue: number
  totalRecords: number
}) {
  return (
    <div className="row g-3 mb-4">
      <div className="col-md-4">
        <div className="card shadow-sm border-0 rounded-4 p-3 bg-primary bg-opacity-10">
          <div className="d-flex align-items-center justify-content-between">
            <div>
              <h6 className="text-uppercase text-primary fw-bold small mb-1">Active Subscriptions</h6>
              <h3 className="mb-0 fw-bold">{activeCount}</h3>
            </div>
            <div className="fs-1 text-primary"><i className="bi bi-upc-scan"></i></div>
          </div>
        </div>
      </div>

      <div className="col-md-4">
        <div className="card shadow-sm border-0 rounded-4 p-3 bg-success bg-opacity-10">
          <div className="d-flex align-items-center justify-content-between">
            <div>
              <h6 className="text-uppercase text-success fw-bold small mb-1">Total Subscription Revenue</h6>
              <h3 className="mb-0 fw-bold">{totalRevenue.toLocaleString()} VND</h3>
            </div>
            <div className="fs-1 text-success"><i className="bi bi-cash-stack"></i></div>
          </div>
        </div>
      </div>

      <div className="col-md-4">
        <div className="card shadow-sm border-0 rounded-4 p-3 bg-info bg-opacity-10">
          <div className="d-flex align-items-center justify-content-between">
            <div>
              <h6 className="text-uppercase text-info fw-bold small mb-1">Total Pass Records</h6>
              <h3 className="mb-0 fw-bold">{totalRecords}</h3>
            </div>
            <div className="fs-1 text-info"><i className="bi bi-folder-check"></i></div>
          </div>
        </div>
      </div>
    </div>
  )
}
