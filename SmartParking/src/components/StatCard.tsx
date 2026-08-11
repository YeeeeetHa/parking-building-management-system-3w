interface StatCardProps {
  label: string;
  value: string | number;
  /** Optional Bootstrap icon class (e.g. "bi-layers"). */
  icon?: string;
  /** Text color for the value (e.g. "text-success", "text-danger"). */
  color?: string;
  /** Optional subtitle shown below the value. */
  subtitle?: string;
  /** Bootstrap column class. Defaults to "col-md-3". */
  colClass?: string;
}

/**
 * Reusable KPI / stat card.
 * Standardizes the 3 competing stat-card implementations found in:
 * DashboardPage, ParkingManagementPage, StaffManagementPage,
 * StaffDashboardPage, ReportPage.
 */
export default function StatCard({
  label,
  value,
  icon,
  color = "",
  subtitle,
  colClass = "col-md-3",
}: StatCardProps) {
  return (
    <div className={colClass}>
      <div className="bg-card-custom p-4 h-100 d-flex flex-column position-relative overflow-hidden">
        <span className="small text-muted fw-bold text-uppercase">
          {label}
          {icon && <i className={`bi ${icon} ms-1`} />}
        </span>
        <h3
          className={`fs-2 fw-bold my-2 text-break ${color}`}
          style={!color ? { color: "var(--sp-primary, #0f766e)" } : undefined}
        >
          {value}
        </h3>
        {subtitle && (
          <div className="mt-auto">
            <span className="small text-muted-custom">{subtitle}</span>
          </div>
        )}
      </div>
    </div>
  );
}
