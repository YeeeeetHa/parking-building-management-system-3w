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
  /** Optional inline CSS style for cell/column sizing. */
  style?: React.CSSProperties;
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
    <div className={`w-100 ${className}`}>
      {toolbar && (
        <div className="d-flex justify-content-between align-items-center mb-3">
          {toolbar}
        </div>
      )}

      <div className="sp-table-wrap w-100 border-0 rounded-0">
        <table
          className={`table table-hover w-100 align-middle mb-0 ${hoverable ? "table-hover" : ""}`}
        >
          <thead className="table-light">
            <tr>
              {columns.map((col, i) => (
                <th
                  key={i}
                  style={{
                    padding: '0.42rem 0.55rem',
                    fontSize: '0.67rem',
                    fontWeight: 700,
                    letterSpacing: '0.02em',
                    color: '#64748b',
                    whiteSpace: 'nowrap',
                    ...col.style,
                  }}
                  className={`border-bottom text-${col.align || "start"} ${col.headerClass || ""}`}
                >
                  {col.header}
                </th>
              ))}
            </tr>
          </thead>
          
          <tbody className="border-top-0">
            {loading && (
              <LoadingSpinner
                tableRow
                colSpan={colSpan}
                text={loadingMessage}
              />
            )}
            
            {!loading && data.length === 0 && (
              <EmptyState
                tableRow
                colSpan={colSpan}
                message={emptyMessage}
                icon={emptyIcon}
              />
            )}
            
            {!loading &&
              data.map((row, index) => (
                <tr key={keyExtractor(row, index)}>
                  {columns.map((col, colIndex) => (
                    <td
                      key={colIndex}
                      style={{
                        padding: '0.45rem 0.65rem',
                        fontSize: '0.8rem',
                        verticalAlign: 'middle',
                        ...col.style,
                      }}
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

