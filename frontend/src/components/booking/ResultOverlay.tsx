import { Link } from "react-router-dom";
import styles from "./bookingComponents.module.css";

interface ResultOverlayProps {
  overlay: { type: "success" | "failure"; title: string; msg: string } | null;
}

export default function ResultOverlay({ overlay }: ResultOverlayProps) {
  if (!overlay) return null;

  return (
    <div className={`${styles.resultOverlay} ${styles.resultOverlayShow}`}>
      <div
        className={`${styles.resultIcon} ${
          overlay.type === "success" ? styles.resultIconSuccess : styles.resultIconFailure
        }`}
      >
        <i
          className={`bi ${
            overlay.type === "success" ? "bi-check-circle-fill" : "bi-x-circle-fill"
          }`}
        />
      </div>
      <p className="fw-bold fs-5 mb-0 text-dark">{overlay.title}</p>
      <small className="text-muted text-center" style={{ maxWidth: 320 }}>
        {overlay.msg}
      </small>
      <div className="d-flex gap-2 mt-2">
        <Link to="/" className="btn btn-sm btn-outline-secondary">
          Back to Home
        </Link>
        <Link to="/customer/track" className="btn btn-sm text-white" style={{ background: "var(--sp-primary)" }}>
          Track My Booking
        </Link>
      </div>
    </div>
  );
}
