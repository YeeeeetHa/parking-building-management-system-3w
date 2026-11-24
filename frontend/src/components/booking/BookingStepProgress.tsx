import styles from "./bookingComponents.module.css";

interface BookingStepProgressProps {
  currentStep: number;
  labels?: readonly string[];
}

export default function BookingStepProgress({
  currentStep,
  labels = ["SCHEDULE", "DETAILS", "CONFIRM"],
}: BookingStepProgressProps) {
  return (
    <div className={styles.stepWizard}>
      {labels.map((label, i) => {
        const step = i + 1;
        return (
          <span key={step} style={{ display: "contents" }}>
            <div className={styles.stepItem}>
              <div
                className={`${styles.stepPill} ${
                  currentStep > step
                    ? styles.stepPillDone
                    : currentStep === step
                      ? styles.stepPillActive
                      : styles.stepPillPending
                }`}
              >
                {currentStep > step ? (
                  <i className="bi bi-check" style={{ fontSize: 12 }} />
                ) : (
                  step
                )}
              </div>
              <small
                className={`${styles.stepLabel} ${
                  currentStep === step ? styles.stepLabelActive : styles.stepLabelMuted
                }`}
              >
                {label}
              </small>
            </div>
            {step < labels.length && (
              <div
                className={`${styles.stepLine} ${
                  currentStep > step ? styles.stepLineDone : ""
                }`}
              />
            )}
          </span>
        );
      })}
    </div>
  );
}
