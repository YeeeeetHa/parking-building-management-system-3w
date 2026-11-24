import CaptchaWidget from "./CaptchaWidget";
import styles from "./bookingComponents.module.css";

interface ConfirmBookingStepProps {
  selectedSlotCode: string | null;
  selectedAreaCode: string | null;
  customerName: string;
  licensePlate: string;
  arrivalTime: string;
  departureTime: string;
  captchaEnabled: boolean;
  captchaQuestion: string;
  captchaAnswer: string;
  setCaptchaAnswer: (v: string) => void;
  loadCaptcha: () => Promise<void>;
  alertMsg: string;
  submitting: boolean;
  onBack: () => void;
  onSubmit: () => void;
}

export default function ConfirmBookingStep({
  selectedSlotCode,
  selectedAreaCode,
  customerName,
  licensePlate,
  arrivalTime,
  departureTime,
  captchaEnabled,
  captchaQuestion,
  captchaAnswer,
  setCaptchaAnswer,
  loadCaptcha,
  alertMsg,
  submitting,
  onBack,
  onSubmit,
}: ConfirmBookingStepProps) {
  return (
    <div className={styles.confirmWrap}>
      <div className={`${styles.formCard} ${styles.paymentCard}`}>
        <h2 className="fw-bold mb-1" style={{ fontSize: "1.2rem" }}>
          Confirm Booking
        </h2>
        <p className="text-muted mb-3" style={{ fontSize: "0.8rem" }}>
          Review your booking details before confirming.
        </p>

        {/* Booking summary */}
        <div className={styles.sectionLabel}>Booking Summary</div>
        <div className={styles.summaryBox}>
          <div className={styles.summaryRow}>
            <span className="text-muted">Slot</span>
            <strong>{selectedSlotCode}</strong>
          </div>
          <div className={styles.summaryRow}>
            <span className="text-muted">Zone</span>
            <strong>{selectedAreaCode}</strong>
          </div>
          <div className={styles.summaryRow}>
            <span className="text-muted">Name</span>
            <strong>{customerName}</strong>
          </div>
          <div className={styles.summaryRow}>
            <span className="text-muted">Plate</span>
            <strong>{licensePlate}</strong>
          </div>
          <div className={styles.summaryRow}>
            <span className="text-muted">Arrival</span>
            <strong>{new Date(arrivalTime).toLocaleString("vi-VN")}</strong>
          </div>
          <div className={styles.summaryRow}>
            <span className="text-muted">Departure</span>
            <strong>{new Date(departureTime).toLocaleString("vi-VN")}</strong>
          </div>
        </div>

        {/* CAPTCHA */}
        {captchaEnabled && (
          <CaptchaWidget
            question={captchaQuestion}
            answer={captchaAnswer}
            onAnswerChange={setCaptchaAnswer}
            onRefresh={loadCaptcha}
          />
        )}

        {alertMsg && <div className="alert alert-danger mb-3" role="alert">{alertMsg}</div>}

        <div className={styles.paymentActions}>
          <button className={`btn btn-outline-secondary ${styles.paymentBack}`} onClick={onBack}>
            <i className="bi bi-arrow-left me-1" />
            Back
          </button>
          <button
            className={styles.btnSubmit}
            disabled={submitting}
            onClick={onSubmit}
          >
            {submitting && <span className={styles.spinnerSm} />}
            <span style={{ display: submitting ? "none" : "inline" }}>
              <i className="bi bi-check-circle me-1" />
              Confirm Booking
            </span>
          </button>
        </div>
      </div>
    </div>
  );
}
