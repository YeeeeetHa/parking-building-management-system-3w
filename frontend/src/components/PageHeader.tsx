import type { ReactNode } from "react";

interface PageHeaderProps {
  title: string;
  description?: string;
  /** Action buttons / elements placed on the right side of the header. */
  action?: ReactNode;
  /** Additional class names for the wrapper. */
  className?: string;
}

/**
 * Consistent page header (h1 + optional subtitle + optional action).
 * Replaces the duplicated header pattern across 15+ pages.
 */
export default function PageHeader({
  title,
  description,
  action,
  className = "",
}: PageHeaderProps) {
  return (
    <header
      className={`d-flex justify-content-between align-items-center flex-wrap gap-3 mb-4 sp-account-safe-header ${className}`}
    >
      <div>
        <h1 className="h3 fw-bold text-dark m-0">{title}</h1>
        {description && (
          <p className="small text-muted m-0">{description}</p>
        )}
      </div>
      {action && <div className="sp-page-header-action">{action}</div>}
    </header>
  );
}
