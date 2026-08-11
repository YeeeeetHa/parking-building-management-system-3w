interface StepProgressProps {
  /** Total number of steps. */
  totalSteps: number;
  /** Current active step (1-based). */
  currentStep: number;
  /** Visual variant. "dots" = circles, "bars" = horizontal bars. Default "bars". */
  variant?: "dots" | "bars";
}

/**
 * Step progress indicator used in multi-step flows (forgot password, etc.).
 * Replaces duplicated step indicators in ForgotPasswordPage and
 * AccountPasswordResetPage.
 */
export default function StepProgress({
  totalSteps,
  currentStep,
  variant = "bars",
}: StepProgressProps) {
  if (variant === "dots") {
    return (
      <div className="d-flex justify-content-center gap-2 mb-4">
        {Array.from({ length: totalSteps }, (_, i) => (
          <div
            key={i}
            style={{
              width: "12px",
              height: "12px",
              borderRadius: "50%",
              background: currentStep >= i + 1 ? "var(--sp-primary, #0f766e)" : "#e2e8f0",
              transition: "background 0.3s",
            }}
          />
        ))}
      </div>
    );
  }

  return (
    <div
      className="d-grid gap-2 mb-4"
      style={{ gridTemplateColumns: `repeat(${totalSteps}, 1fr)` }}
    >
      {Array.from({ length: totalSteps }, (_, i) => (
        <div
          key={i}
          style={{
            height: "5px",
            borderRadius: "999px",
            background: currentStep >= i + 1 ? "var(--sp-primary, #0f766e)" : "#e2e8f0",
            transition: "background 0.3s",
          }}
        />
      ))}
    </div>
  );
}
