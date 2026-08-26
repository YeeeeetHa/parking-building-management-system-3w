import { Link } from "react-router-dom";
import { escapeHtml } from "../../utils/bookingUtils";
import styles from "./bookingComponents.module.css";

interface ResultOverlayProps {
  overlay: { type: "success" | "failure"; title: string; msg: string } | null;
  qrTicket: { ticketId: string; qrText: string; slot?: string } | null;
  onCloseQr: () => void;
}

export default function ResultOverlay({ overlay, qrTicket, onCloseQr }: ResultOverlayProps) {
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

      {qrTicket && (
        <div className={styles.qrOverlay}>
          <div className={styles.qrCard}>
            <h4 className="mb-2 text-success">
              <i className="bi bi-check-circle-fill" /> Payment Successful
            </h4>
            <p className="text-muted small mb-3">
              Show this QR code to staff for both check-in and check-out.
            </p>
            <div className="d-flex justify-content-center mb-3">
              <canvas
                ref={(c) => {
                  if (c && qrTicket.qrText) {
                    const ctx = c.getContext("2d");
                    if (ctx) {
                      c.width = 200;
                      c.height = 200;
                      ctx.fillStyle = '#1A1A1A';
                      ctx.fillRect(0, 0, 200, 200);
                      ctx.fillStyle = "#fff";
                      ctx.font = "600 11px monospace";
                      ctx.textAlign = "center";
                      ctx.fillText("QR: Ticket #" + qrTicket.ticketId, 100, 100);
                    }
                  }
                }}
              />
            </div>
            <div className="small text-muted mb-2">
              Ticket #{qrTicket.ticketId}
              {qrTicket.slot ? " - Slot " + qrTicket.slot : ""}
            </div>
            <code className="d-block small text-break bg-light border rounded p-2 mb-3">
              {escapeHtml(qrTicket.qrText)}
            </code>
            <button
              className="btn btn-outline-secondary w-100 fw-semibold"
              onClick={onCloseQr}
            >
              Done
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
