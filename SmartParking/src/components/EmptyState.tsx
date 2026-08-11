interface EmptyStateProps {
  /** Message to display. Defaults to "No data found." */
  message?: string;
  /** If true, renders as a table row (for data tables). */
  tableRow?: boolean;
  /** Column span when used as a table row. */
  colSpan?: number;
  /** Optional Bootstrap icon class (e.g. "bi-inbox"). */
  icon?: string;
}

/**
 * Reusable empty state message.
 * Supports inline, centered, and table-row modes.
 */
export default function EmptyState({
  message = "No data found.",
  tableRow = false,
  colSpan = 1,
  icon = "bi-inbox",
}: EmptyStateProps) {
  if (tableRow) {
    return (
      <tr>
        <td colSpan={colSpan} className="text-center text-muted py-4">
          {icon && <i className={`bi ${icon} me-2`} />}
          {message}
        </td>
      </tr>
    );
  }

  return (
    <div
      className="text-center text-muted py-5"
      role="status"
      aria-live="polite"
    >
      {icon && (
        <i
          className={`bi ${icon} d-block mb-2`}
          style={{ fontSize: "2rem" }}
          aria-hidden="true"
        />
      )}
      <span>{message}</span>
    </div>
  );
}
