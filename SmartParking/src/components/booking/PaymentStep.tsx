import type { MonthlyPassEligibility } from "../../types/booking";
import { formatVnd } from "../../utils/bookingUtils";
import CaptchaWidget from "./CaptchaWidget";
import styles from "./bookingComponents.module.css";

interface PaymentStepProps {
  selectedSlotCode: string | null;
  selectedAreaCode: string | null;
  customerName: string;
  licensePlate: string;
  arrivalTime: string;
  departureTime: string;
  billedHours: number;
  billedNights: number;
  loadingQuote: boolean;
  quoteAmount: number | null;
  monthlyPassEligibility: MonthlyPassEligibility | null;
  paymentMethod: "Cash" | "VNPay";
  setPaymentMethod: (v: "Cash" | "VNPay") => void;
  captchaEnabled: boolean;
  captchaQuestion: string;
  captchaAnswer: string;
  setCaptchaAnswer: (v: string) => void;
  loadCaptcha: () => Promise<void>;
  alertMsg: string;
  submitting: boolean;
  checkingMonthlyPass: boolean;
  onBack: () => void;
  onSubmit: () => void;
}

export default function PaymentStep({
  selectedSlotCode,
  selectedAreaCode,
  customerName,
  licensePlate,
  arrivalTime,
  departureTime,
  billedHours,
  billedNights,
  loadingQuote,
  quoteAmount,
  monthlyPassEligibility,
  paymentMethod,
  setPaymentMethod,
  captchaEnabled,
  captchaQuestion,
  captchaAnswer,
  setCaptchaAnswer,
  loadCaptcha,
  alertMsg,
  submitting,
  checkingMonthlyPass,
  onBack,
  onSubmit,
}: PaymentStepProps) {
  const isMonthlyPass = monthlyPassEligibility?.eligible;

  return (
    <div className={styles.confirmWrap}>
      <div className={`${styles.formCard} ${styles.paymentCard}`}>
        <h2 className="fw-bold mb-1" style={{ fontSize: "1.2rem" }}>
          {isMonthlyPass ? "Confirm Booking" : "Payment"}
        </h2>
        <p className="text-muted mb-3" style={{ fontSize: "0.8rem" }}>
          {isMonthlyPass
            ? "Review your booking. Your active monthly pass covers the full amount."
            : "Review your booking and choose how to pay."}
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
          <div className={styles.summaryRow}>
            <span className="text-muted">Billed Duration</span>
            <strong>
              {loadingQuote
                ? "Calculating..."
                : billedHours > 0
                  ? `${billedHours} hour${billedHours !== 1 ? "s" : ""}${
                      billedNights > 0
                        ? ` · ${billedNights} overnight${billedNights !== 1 ? "s" : ""}`
                        : ""
                    }`
                  : "-"}
            </strong>
          </div>
          <div className={styles.summaryTotal}>
            <span className="fw-semibold">Amount Due</span>
            <strong className="text-success" style={{ fontSize: "1rem" }}>
              {isMonthlyPass
                ? formatVnd(0)
                : loadingQuote
                  ? "Calculating..."
                  : quoteAmount !== null
                    ? (paymentMethod === "VNPay" && quoteAmount < 10000 && quoteAmount > 0)
                      ? formatVnd(10000)
                      : formatVnd(quoteAmount)
                    : "Unavailable"}
            </strong>
          </div>
          {paymentMethod === "VNPay" && quoteAmount !== null && quoteAmount < 10000 && quoteAmount > 0 && (
            <div className="text-warning small text-end mt-1" style={{ fontSize: "0.75rem", fontWeight: 500 }}>
              <i className="bi bi-info-circle me-1"></i> Adjusted to VNPay minimum limit (10,000 VND)
            </div>
          )}
        </div>

        {isMonthlyPass ? (
          <div className="alert alert-success mb-4" role="status">
            <div className="fw-semibold">
              <i className="bi bi-patch-check-fill me-2" />
              Monthly pass {monthlyPassEligibility?.passCode} applied
            </div>
            <div className="small mt-1">
              License plate {licensePlate} is covered, so no payment is required
              {monthlyPassEligibility?.endDate
                ? ` (pass valid until ${new Date(monthlyPassEligibility.endDate).toLocaleDateString("vi-VN")}).`
                : "."}
            </div>
          </div>
        ) : (
          <>
            {/* Payment method */}
            <div className={styles.sectionLabel}>Pay With</div>
            <div className={styles.paymentMethods}>
              <label className={`${styles.payTab} ${paymentMethod === "VNPay" ? styles.payTabActive : ""}`}>
                <input
                  type="radio"
                  name="payMethod"
                  value="VNPay"
                  checked={paymentMethod === "VNPay"}
                  onChange={() => setPaymentMethod("VNPay")}
                  className={styles.payRadio}
                />
                <div className={styles.payContent}>
                  <span className={styles.payTitle}>
                    <i className="bi bi-credit-card" style={{ color: "#d97706" }} />
                    VNPay Sandbox
                  </span>
                  <span className={styles.payDescription}>Pay online using the configured VNPay test gateway</span>
                </div>
              </label>
              <label className={`${styles.payTab} ${paymentMethod === "Cash" ? styles.payTabActive : ""}`}>
                <input
                  type="radio"
                  name="payMethod"
                  value="Cash"
                  checked={paymentMethod === "Cash"}
                  onChange={() => setPaymentMethod("Cash")}
                  className={styles.payRadio}
                />
                <div className={styles.payContent}>
                  <span className={styles.payTitle}>
                    <i className="bi bi-shop" style={{ color: "#0f766e" }} />
                    Pay at Counter
                  </span>
                  <span className={styles.payDescription}>Reserve now and pay parking staff at the counter</span>
                </div>
              </label>
            </div>
          </>
        )}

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
            disabled={submitting || loadingQuote || checkingMonthlyPass}
            onClick={onSubmit}
          >
            {submitting && <span className={styles.spinnerSm} />}
            <span style={{ display: submitting ? "none" : "inline" }}>
              <i className={`bi ${paymentMethod === "Cash" ? "bi-shop" : "bi-credit-card"} me-1`} />
              {isMonthlyPass
                ? "Confirm Booking"
                : paymentMethod === "Cash"
                  ? "Reserve & Pay at Counter"
                  : "Continue to VNPay Sandbox"}
            </span>
          </button>
        </div>
      </div>
    </div>
  );
}
