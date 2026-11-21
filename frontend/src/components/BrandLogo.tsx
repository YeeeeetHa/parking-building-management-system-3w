import { Link } from "react-router-dom";
import styles from "./BrandLogo.module.css";

interface BrandLogoProps {
  /** URL the logo links to. Defaults to "/". */
  to?: string;
  /** Whether to render as a plain div instead of a Link. */
  asDiv?: boolean;
}

/**
 * Reusable brand logo with icon, name, and subtitle.
 * Replaces the duplicated brand markup across NavBar, BookingQrPage,
 * TrackPage, FeedbackPage, HomePage, AccessDeniedPage, etc.
 */
export default function BrandLogo({ to = "/", asDiv = false }: BrandLogoProps) {
  const content = (
    <>
      <div className={styles.brandIcon}>P</div>
      <div>
        <div className={styles.brandName}>SmartParking</div>
        <div className={styles.brandSub}>Convenience Parking</div>
      </div>
    </>
  );

  if (asDiv) {
    return (
      <div className="d-flex align-items-center gap-2 text-decoration-none">
        {content}
      </div>
    );
  }

  return (
    <Link
      to={to}
      className="d-flex align-items-center gap-2 text-decoration-none"
    >
      {content}
    </Link>
  );
}
