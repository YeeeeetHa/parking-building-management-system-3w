interface LoadingSpinnerProps {
  /** Text shown beside the spinner. Defaults to "Loading...". */
  text?: string;
  /** If true, renders as a table row (for data tables). */
  tableRow?: boolean;
  /** Column span when used as a table row. */
  colSpan?: number;
}

/**
 * Reusable loading indicator.
 * Supports inline text mode and table-row mode.
 */
export default function LoadingSpinner({
  text = "Loading...",
  tableRow = false,
  colSpan = 1,
}: LoadingSpinnerProps) {
  if (tableRow) {
    return (
      <tr>
        <td colSpan={colSpan} className="text-center text-muted py-4">
          <div
            className="spinner-border spinner-border-sm text-success me-2"
            role="status"
          />
          {text}
        </td>
      </tr>
    );
  }

  return (
    <div className="d-flex align-items-center gap-2 text-muted">
      <div
        className="spinner-border spinner-border-sm text-success"
        role="status"
      />
      <span>{text}</span>
    </div>
  );
}
