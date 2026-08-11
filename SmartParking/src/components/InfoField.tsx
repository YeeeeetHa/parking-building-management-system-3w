interface InfoFieldProps {
  label: string;
  value?: string | number | null;
  /** Use a dash instead of showing nothing for empty values. Default true. */
  dashFallback?: boolean;
}

/**
 * Read-only label-value pair. Standardizes InfoItem (BookingQrPage)
 * and InfoRow (TrackPage) into a single component.
 */
export default function InfoField({
  label,
  value,
  dashFallback = true,
}: InfoFieldProps) {
  const display =
    value != null && String(value).trim() !== ""
      ? String(value)
      : dashFallback
        ? "-"
        : "";

  return (
    <div
      style={{
        border: "1px solid #e2e8f0",
        borderRadius: "10px",
        padding: "12px 14px",
        background: "#ffffff",
      }}
    >
      <div
        style={{
          color: "#64748b",
          fontSize: "11px",
          fontWeight: 700,
          textTransform: "uppercase",
          letterSpacing: "0.04em",
        }}
      >
        {label}
      </div>
      <div style={{ fontWeight: 600, marginTop: "2px" }}>{display}</div>
    </div>
  );
}
