import type { ReactNode } from "react";
import LoadingSpinner from "./LoadingSpinner";
import EmptyState from "./EmptyState";

/* ── Interfaces ───────────────────────── */

export interface DataTableColumn<T> {
  /** Column header text. */
  header: string;
  /** Optional sort key to enable clicking header to sort. */
  sortKey?: string;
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

export interface DataTableProps<T> {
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
  /** Current active sort key. */
  currentSortKey?: string;
  /** Current active sort direction. */
  currentSortDir?: 'asc' | 'desc';
  /** Callback when a sortable column header is clicked. */
  onSort?: (key: string) => void;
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
  currentSortKey,
  currentSortDir,
  onSort,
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
              {columns.map((col, i) => {
                const isSortable = Boolean(col.sortKey && onSort)
                const isActive = isSortable && currentSortKey === col.sortKey
                const justifyClass = col.align === 'end' ? 'justify-content-end' : col.align === 'center' ? 'justify-content-center' : 'justify-content-start'

                return (
                  <th
                    key={i}
                    style={{
                      padding: '0.42rem 0.55rem',
                      fontSize: '0.67rem',
                      fontWeight: 700,
                      letterSpacing: '0.02em',
                      color: isActive ? '#0d6efd' : '#64748b',
                      whiteSpace: 'nowrap',
                      cursor: isSortable ? 'pointer' : 'default',
                      userSelect: isSortable ? 'none' : 'auto',
                      ...col.style,
                    }}
                    className={`border-bottom text-${col.align || "start"} ${isSortable ? 'th-sortable' : ''} ${isActive ? 'th-sort-active' : ''} ${col.headerClass || ""}`.trim()}
                    onClick={isSortable ? () => onSort!(col.sortKey!) : undefined}
                    title={isSortable ? `Sort by ${col.header} (${isActive && currentSortDir === 'asc' ? 'descending' : 'ascending'})` : undefined}
                  >
                    <div className={`d-inline-flex align-items-center gap-1 ${justifyClass} w-100`}>
                      <span>{col.header}</span>
                      {isSortable && (
                        <span className={`sp-sort-triangles ${isActive ? (currentSortDir === 'asc' ? 'sort-asc' : 'sort-desc') : ''}`} aria-hidden="true">
                          <span className="sp-tri sp-tri-up" />
                          <span className="sp-tri sp-tri-down" />
                        </span>
                      )}
                    </div>
                  </th>
                )
              })}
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

