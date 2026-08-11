import type { ReactNode } from "react";

interface FormCardProps {
  children: ReactNode;
  /** Additional class names. */
  className?: string;
  /** Content max-width. Default "540px". */
  maxWidth?: string;
}

/**
 * White rounded card container with consistent shadow.
 * Replaces the duplicated card styles in BookPage.module.css (.formCard),
 * FeedbackPage.module.css (.feedbackCard), TrackPage.module.css (.lookupCard),
 * and BookingQrPage.module.css (.qrCard).
 */
export default function FormCard({
  children,
  className = "",
  maxWidth = "540px",
}: FormCardProps) {
  return (
    <div
      className={className}
      style={{
        background: "#fff",
        borderRadius: "16px",
        boxShadow: "0 4px 24px rgba(0, 0, 0, 0.07)",
        padding: "1.75rem",
        maxWidth,
        margin: "0 auto",
      }}
    >
      {children}
    </div>
  );
}
