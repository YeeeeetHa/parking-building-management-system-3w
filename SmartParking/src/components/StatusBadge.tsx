export interface StatusBadgeMapping {
  /** CSS class(es) to apply. */
  className: string;
  /** Display label. */
  label: string;
  /** Optional inline styles. */
  style?: React.CSSProperties;
}

interface StatusBadgeProps {
  /** The status key to look up in the mapping. */
  status: string;
  /** A record mapping status keys to badge props. */
  mapping: Record<string, StatusBadgeMapping>;
  /** Fallback mapping used when status isn't found. */
  fallback?: StatusBadgeMapping;
}

/**
 * Reusable status badge component.
 * Standardizes the 5+ competing status-to-badge mapper functions found in
 * BookingPage, ParkingManagementPage, VehicleTrackingPage,
 * CustomerFeedbackPage, and RefundExceptionsPage.
 */
export default function StatusBadge({
  status,
  mapping,
  fallback = { className: "bg-secondary", label: status },
}: StatusBadgeProps) {
  const key = String(status ?? "").trim().toLowerCase();
  const match = mapping[key] || mapping[status] || fallback;

  return (
    <span className={`badge ${match.className}`} style={match.style}>
      {match.label}
    </span>
  );
}

/**
 * Helper to build a mapping from an array of config objects.
 * Usage:
 *   const MAPPING = buildStatusMapping([
 *     { keys: ['active', 'pending'], className: 'bg-primary', label: 'Active' },
 *     { keys: ['canceled'], className: 'bg-danger', label: 'Canceled' },
 *   ]);
 */
export function buildStatusMapping(
  entries: { keys: string[]; className: string; label: string; style?: React.CSSProperties }[],
): Record<string, StatusBadgeMapping> {
  const mapping: Record<string, StatusBadgeMapping> = {};
  for (const entry of entries) {
    for (const key of entry.keys) {
      mapping[key.toLowerCase()] = {
        className: entry.className,
        label: entry.label,
        style: entry.style,
      };
    }
  }
  return mapping;
}
