import type { ReactNode } from "react";
import LoadingSpinner from "./LoadingSpinner";
import EmptyState from "./EmptyState";

/* ── Interfaces ───────────────────────── */

interface DataTableColumn<T> {
  /** Column header text. */
  header: string;
  /** Optional class for the <th>. */
  headerClass?: string;
  /** Render function for the cell. Receives the row and its index. */
  render: (row: T, index: number) => ReactNode;
  /** Optional class for the <td>. */
  cellClass?: string;
  /** Text alignment (default "start"). */
  align?: "start" | "center" | "end";
}

interface DataTableProps<T> {
  /** Column definitions. */
  columns: DataTableColumn<T>[];
  /** Array of data rows. */
  data: T[];
  /** Whether data is currently loading. */
  loading?: boolean;
  /** Loading message. */
  loadingMessage?: string;
  /** Empty state message. */
  emptyMessage?: string;
  /** Empty state icon. */
  emptyIcon?: string;
  /** Unique key extractor for each row (for React keys). */
  keyExtractor: (row: T, index: number) => string | number;
  /** Optional top toolbar (search, buttons, etc.). */
  toolbar?: ReactNode;
  /** Optional extra class for the wrapper. */
  className?: string;
  /** If true, the table rows are hoverable. Default true. */
  hoverable?: boolean;
}

/* ── Component ───────────────────────── */

/**
 * Standardized data table handling generic rendering logic alongside built-in loading and empty states.
 * Replaces the duplicated table patterns across management and reporting pages.
 */
export default function DataTable<T>({
  columns,
  data,
  loading = false,
  loadingMessage = "Loading data...",
  emptyMessage = "No data found.",
  emptyIcon,
  keyExtractor,
  toolbar,
  className = "",
  hoverable = true,
}: DataTableProps<T>) {
  // Counts total columns to correctly span indicator rows
  const colSpan = columns.length;

  /* ── Render ───────────────────────── */
  return (
    // Outer card container wrapping the table layout
    <div className={`sp-card p-4 ${className}`}>
      
      {/* Renders toolbar controls above the table if provided */}
      {toolbar && (
        <div className="d-flex justify-content-between align-items-center mb-3">
          {toolbar}
        </div>
      )}

      {/* Wrapping layer preventing layout overflow issues with tables */}
      <div className="sp-table-wrap">
        <table
          className={`table align-middle mb-0 ${hoverable ? "table-hover" : ""}`}
        >
          {/* Table column headers row */}
          <thead className="table-light">
            <tr>
              {columns.map((col, i) => (
                <th
                  key={i}
                  className={`py-3 fw-semibold border-bottom-0 text-${col.align || "start"} ${col.headerClass || ""}`}
                >
                  {col.header}
                </th>
              ))}
            </tr>
          </thead>
          
          {/* Table body content */}
          <tbody className="border-top-0">
            {/* Renders a full-width spinner row when data is being fetched */}
            {loading && (
              <LoadingSpinner
                tableRow
                colSpan={colSpan}
                text={loadingMessage}
              />
            )}
            
            {/* Renders a full-width placeholder row when no records exist and fetching is complete */}
            {!loading && data.length === 0 && (
              <EmptyState
                tableRow
                colSpan={colSpan}
                message={emptyMessage}
                icon={emptyIcon}
              />
            )}
            
            {/* Iterates through records rendering table rows when data is available */}
            {!loading &&
              data.map((row, index) => (
                <tr key={keyExtractor(row, index)}>
                  {/* Iterates through defined columns rendering cell contents */}
                  {columns.map((col, colIndex) => (
                    <td
                      key={colIndex}
                      className={`text-${col.align || "start"} ${col.cellClass || ""}`}
                    >
                      {col.render(row, index)}
                    </td>
                  ))}
                </tr>
              ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}
